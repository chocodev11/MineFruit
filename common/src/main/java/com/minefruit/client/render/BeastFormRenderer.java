package com.minefruit.client.render;

import com.minefruit.MineFruit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtil;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Beast forms; fire and eyes shine where a form has a glow mask. The Ironward Aura only tints the beast itself and lets plates of armor
 * grow out of it, which are in bones that start with "armor_".
 */
public class BeastFormRenderer extends GeoReplacedEntityRenderer<AbstractClientPlayer, BeastFormAnimatable> {
    private static final float HALO = 2.0f / 16;
    private static final float BACK = 0.12f;            // little, so the light of a plate falls on the beast around it
    /** Smaller plates and the tips of horns get no light of their own. */
    private static final double HALO_VOLUME = 5.0;
    private static final int TINT = 122;                // brightness of the beast under the aura, before its colour is added

    private static final ResourceLocation LIGHT = MineFruit.id("textures/form/buddha_light.png");
    private static final float LIGHT_SIZE = 1.3f;       // from its middle to the edge, a little more than the wheel
    private static final float LIGHT_FRONT = 0.13f;      // just before the hub

    private enum Pass { SKIN, GLOW, METAL, HALO }

    /** A cube of the model with the turn it has inside its bone. */
    private record Box(Matrix4f turn, Vector3f from, Vector3f to) {
    }

    private record Plates(HakiPart metal, List<Box> boxes) {
    }

    /** The skin without the armor, and the parts of it that shine; those are null without a glow mask. */
    private record Body(Map<GeoBone, BoneMesh> skin, @Nullable Map<GeoBone, BoneMesh> light, @Nullable RenderType glow) {
    }

    private final Map<BakedGeoModel, Body> bodies = new IdentityHashMap<>();
    private Body body;
    private int tint;
    private final Map<GeoBone, Plates> armor = new IdentityHashMap<>();
    private Pass pass = Pass.SKIN;
    private Vector3f lean;
    private @Nullable Matrix4f wheel;                   // where the wheel of the Buddha is in this frame
    private int bone;                                   // counts the lights, so they do not all flicker alike

    public BeastFormRenderer(EntityRendererProvider.Context context, BeastFormAnimatable animatable) {
        super(context, new BeastFormModel(), animatable);
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, BeastFormAnimatable form, BakedGeoModel model, @Nullable RenderType renderType, MultiBufferSource source,
                               @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
                if (buffer != null && wheel != null) {
                    light(wheel, source.getBuffer(RenderType.eyes(LIGHT)), getCurrentEntity().tickCount + partialTick);
                }
                wheel = null;
            }
        });
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, BeastFormAnimatable form, BakedGeoModel model, @Nullable RenderType renderType, MultiBufferSource source,
                               @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
                if (buffer == null || body.glow == null) {
                    return;
                }
                pass = Pass.GLOW;
                reRender(model, poseStack, source, form, body.glow, source.getBuffer(body.glow), partialTick, packedLight, packedOverlay, -1);
                pass = Pass.SKIN;
            }
        });
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, BeastFormAnimatable form, BakedGeoModel model, @Nullable RenderType renderType, MultiBufferSource source,
                               @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
                if (buffer == null || strength() <= 0.0f) {
                    return;
                }
                bone = 0;
                lean = look().lean(partialTick);
                pass = Pass.METAL;
                RenderType metal = HakiShaders.metal(getTextureLocation(form));
                reRender(model, poseStack, source, form, metal, source.getBuffer(metal), partialTick, packedLight, packedOverlay, -1);
                if (HakiShaders.halos()) {
                    pass = Pass.HALO;
                    RenderType halo = HakiShaders.halo(HakiShaders.ROUND);
                    reRender(model, poseStack, source, form, halo, HakiShaders.halo(source, HakiShaders.ROUND), partialTick, packedLight, packedOverlay, -1);
                }
                pass = Pass.SKIN;
            }
        });
    }

    @Override
    public void preRender(PoseStack poseStack, BeastFormAnimatable form, BakedGeoModel model, @Nullable MultiBufferSource buffers, @Nullable VertexConsumer buffer,
                          boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, form, model, buffers, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
        body = bodies.computeIfAbsent(model, m -> {
            ResourceLocation skin = getTextureLocation(form);
            ResourceLocation mask = skin.withPath(path -> path.replace(".png", "_glowmask.png"));
            boolean shines = Minecraft.getInstance().getResourceManager().getResource(mask).isPresent();
            Map<GeoBone, BoneMesh> meshes = BoneMesh.bake(m);
            meshes.entrySet().removeIf(entry -> {
                GeoBone bone = entry.getKey();
                if (!bone.getName().startsWith("armor_")) {
                    return false;
                }
                armor.put(bone, new Plates(new HakiPart(entry.getValue().corners(), entry.getValue().normals(), true), boxes(bone)));
                return true;
            });
            return new Body(meshes, shines ? BoneMesh.bake(m, skin) : null, shines ? RenderType.eyes(mask) : null);
        });
        int haki = look().color().rgb;
        tint = FastColor.ARGB32.lerp(strength(), -1, FastColor.ARGB32.color(TINT + (haki >> 16 & 255) / 3, TINT + (haki >> 8 & 255) / 3, TINT + (haki & 255) / 3));
    }

    private HakiLooks.Look look() {
        return HakiLooks.get(getCurrentEntity().getUUID());
    }

    /** The beast has no place where the aura could start, so it comes on as a whole, at every tier. */
    private float strength() {
        HakiLooks.Look look = look();
        float full = Math.max(look.from(), look.to());
        return full > 0.0f ? Math.min(1.0f, look.reach() / full) : 0.0f;
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
        if (bone.isHidden()) {
            return;
        }
        if (pass == Pass.SKIN || pass == Pass.GLOW) {
            BoneMesh mesh = (pass == Pass.GLOW ? body.light : body.skin).get(bone);
            if (bone.getName().equals("wheel")) {
                wheel = poseStack.last().pose().translate(bone.getPivotX() / 16, bone.getPivotY() / 16, bone.getPivotZ() / 16, new Matrix4f());
                mesh.draw(poseStack.last(), buffer, false, LightTexture.FULL_BRIGHT, packedOverlay, colour);
            } else if (mesh != null) {
                mesh.draw(poseStack.last(), buffer, pass == Pass.GLOW, packedLight, packedOverlay, pass == Pass.GLOW ? colour : FastColor.ARGB32.multiply(colour, tint));
            }
            return;
        }
        Plates plates = armor.get(bone);
        if (plates == null) {
            return;
        }
        HakiLooks.Look look = look();
        float size = Mth.lerp(strength(), 0.6f, 1.0f);
        RenderUtil.translateToPivotPoint(poseStack, bone);
        poseStack.scale(size, size, size);
        RenderUtil.translateAwayFromPivotPoint(poseStack, bone);
        if (pass == Pass.METAL) {
            boolean plain = HakiShaders.plain();
            float passed = Mth.lerp(strength(), 0.0f, 16.0f);
            plates.metal.draw(poseStack.last(), buffer, (x, y) -> passed, true, 0.5f + 0.5f * look.flare(false), packedLight, packedOverlay, plain ? HakiShaders.steel(look.color()) : look.color().rgb, plain);
            return;
        }
        float scale = getCurrentEntity().getScale();
        for (Box box : plates.boxes) {
            HakiHalo.box(poseStack.last().pose().mul(box.turn, new Matrix4f()), buffer, box.from.x, box.from.y, box.from.z, box.to.x, box.to.y, box.to.z,
                    HALO * scale * (1.0f + 0.7f * look.flare(false)), lean, BACK * scale, this.bone++ & 63, Math.round((200 + 55 * look.flare(false)) * strength()) << 24 | look.color().rgb);
        }
    }

    /**
     * One light in the middle of the wheel, which breathes slowly. It lies flat before the side that the camera sees, so no spoke cuts it;
     * the more the wheel is seen from its edge, the more a second one that faces the camera takes over.
     */
    private void light(Matrix4f wheel, VertexConsumer buffer, float age) {
        Quaternionf camera = Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation();
        float facing = wheel.getColumn(2, new Vector3f()).normalize().dot(camera.transform(new Vector3f(0, 0, 1)));
        float side = Math.signum(facing);
        float power = 225 + 30 * Mth.sin(age * 0.08f);
        float flat = Mth.sqrt(Math.abs(facing));
        glow(buffer, wheel.translate(0, 0, LIGHT_FRONT * side, new Matrix4f()), LIGHT_SIZE * side, LIGHT_SIZE, power * flat);
        glow(buffer, new Matrix4f().translation(wheel.getTranslation(new Vector3f())).rotate(camera), LIGHT_SIZE * getCurrentEntity().getScale(), LIGHT_SIZE * getCurrentEntity().getScale(), power * (1 - flat));
    }

    private static void glow(VertexConsumer buffer, Matrix4f pose, float x, float y, float power) {
        int colour = FastColor.ARGB32.color(Math.round(power), Math.round(power), Math.round(power));
        for (int i = 0; i < 4; i++) {
            float u = i == 0 || i == 3 ? 0 : 1;
            float v = i < 2 ? 1 : 0;
            buffer.addVertex(pose, (2 * u - 1) * x, (1 - 2 * v) * y, 0).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        }
    }

    @Override
    public VertexConsumer checkAndRefreshBuffer(boolean isReRender, VertexConsumer buffer, MultiBufferSource bufferSource, RenderType renderType) {
        return pass == Pass.SKIN ? super.checkAndRefreshBuffer(isReRender, buffer, bufferSource, renderType) : buffer;
    }

    private static List<Box> boxes(GeoBone bone) {
        List<Box> out = new ArrayList<>();
        for (GeoCube cube : bone.getCubes()) {
            if (cube.size().x * cube.size().y * cube.size().z < HALO_VOLUME) {
                continue;
            }
            PoseStack turn = new PoseStack();
            RenderUtil.translateToPivotPoint(turn, cube);
            RenderUtil.rotateMatrixAroundCube(turn, cube);
            RenderUtil.translateAwayFromPivotPoint(turn, cube);
            Vector3f from = new Vector3f(Float.MAX_VALUE);
            Vector3f to = new Vector3f(-Float.MAX_VALUE);
            for (GeoQuad quad : cube.quads()) {
                if (quad != null) {
                    for (GeoVertex corner : quad.vertices()) {
                        from.min(corner.position());
                        to.max(corner.position());
                    }
                }
            }
            out.add(new Box(turn.last().pose(), from, to));
        }
        return out;
    }
}

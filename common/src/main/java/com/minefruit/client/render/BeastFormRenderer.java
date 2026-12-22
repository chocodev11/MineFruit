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
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.IdentityHashMap;
import java.util.Map;

/** Beast forms; fire and eyes shine where a form has a glow mask. */
public class BeastFormRenderer extends GeoReplacedEntityRenderer<AbstractClientPlayer, BeastFormAnimatable> {
    private static final ResourceLocation LIGHT = MineFruit.id("textures/form/buddha_light.png");
    private static final float LIGHT_SIZE = 1.3f;       // from its middle to the edge, a little more than the wheel
    private static final float LIGHT_FRONT = 0.13f;      // just before the hub

    /** The skin, and the parts of it that shine; those are null without a glow mask. */
    private record Body(Map<GeoBone, BoneMesh> skin, @Nullable Map<GeoBone, BoneMesh> light, @Nullable RenderType glow) {
    }

    private final Map<BakedGeoModel, Body> bodies = new IdentityHashMap<>();
    private Body body;
    private boolean glowing;
    private @Nullable Matrix4f wheel;                   // where the wheel of the Buddha is in this frame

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
                glowing = true;
                reRender(model, poseStack, source, form, body.glow, source.getBuffer(body.glow), partialTick, packedLight, packedOverlay, -1);
                glowing = false;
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
            return new Body(BoneMesh.bake(m), shines ? BoneMesh.bake(m, skin) : null, shines ? RenderType.eyes(mask) : null);
        });
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
        if (bone.isHidden()) {
            return;
        }
        BoneMesh mesh = (glowing ? body.light : body.skin).get(bone);
        if (bone.getName().equals("wheel")) {
            wheel = poseStack.last().pose().translate(bone.getPivotX() / 16, bone.getPivotY() / 16, bone.getPivotZ() / 16, new Matrix4f());
            mesh.draw(poseStack.last(), buffer, false, LightTexture.FULL_BRIGHT, packedOverlay, colour);
        } else {
            mesh.draw(poseStack.last(), buffer, glowing, packedLight, packedOverlay, colour);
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
        return glowing ? buffer : super.checkAndRefreshBuffer(isReRender, buffer, bufferSource, renderType);
    }
}

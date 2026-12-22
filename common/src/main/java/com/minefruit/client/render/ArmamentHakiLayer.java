package com.minefruit.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.Map;

/** Ironward Aura on the body: skin, clothes and armor turn into black metal, from the fists on. */
public class ArmamentHakiLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
    private static final PlayerModelPart[] CLOTHES = {PlayerModelPart.HAT, PlayerModelPart.JACKET, PlayerModelPart.RIGHT_SLEEVE,
            PlayerModelPart.LEFT_SLEEVE, PlayerModelPart.RIGHT_PANTS_LEG, PlayerModelPart.LEFT_PANTS_LEG};
    private static final int LIMBS = 6;
    private static final Vector3f LEAN = new Vector3f();
    private static final float HALO = 3.2f / 16;

    /** Boxes of the bare limbs: from x, y, z and to x, y, z. Arms of the slim model are a pixel narrower. */
    private static final float[][] BOXES = {{-4, -8, -4, 4, 0, 4}, {-4, 0, -2, 4, 12, 2}, {-3, -2, -2, 1, 10, 2}, {-1, -2, -2, 3, 10, 2},
            {-2, 0, -2, 2, 12, 2}, {-2, 0, -2, 2, 12, 2}};

    /** Limbs in the order head, torso, right arm, left arm, right leg, left leg. */
    private final ModelPart[] skin;
    private final ModelPart[] clothes;
    private final ModelPart[] innerArmor;
    private final ModelPart[] outerArmor;
    private final ModelPart helmetTop;
    private final boolean slim;
    private final Map<ModelPart, HakiPart> parts = new IdentityHashMap<>();

    public ArmamentHakiLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, EntityRendererProvider.Context context, boolean slim) {
        super(parent);
        PlayerModel<AbstractClientPlayer> model = parent.getModel();
        HumanoidModel<?> outer = new HumanoidModel<>(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM_OUTER_ARMOR : ModelLayers.PLAYER_OUTER_ARMOR));
        skin = limbs(model);
        clothes = new ModelPart[]{model.hat, model.jacket, model.rightSleeve, model.leftSleeve, model.rightPants, model.leftPants};
        innerArmor = limbs(new HumanoidModel<>(context.bakeLayer(slim ? ModelLayers.PLAYER_SLIM_INNER_ARMOR : ModelLayers.PLAYER_INNER_ARMOR)));
        outerArmor = limbs(outer);
        helmetTop = outer.hat;
        this.slim = slim;
    }

    private static ModelPart[] limbs(HumanoidModel<?> model) {
        return new ModelPart[]{model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        HakiLooks.Look look = HakiLooks.get(player.getUUID());
        float reach = look.reach();
        if (reach <= 0.0f || player.isInvisible() || player.isSpectator()) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(player, 0.0f);
        ResourceLocation texture = player.getSkin().texture();
        flatClothes(poseStack, buffer, player, texture, reach, packedLight, overlay);
        Coat coat = new Coat(poseStack, player, look, packedLight, overlay, HakiShaders.plain());
        coat.out = buffer.getBuffer(HakiShaders.metal(texture));
        for (int limb = 0; limb < LIMBS; limb++) {
            if (begun(limb, reach) && skin[limb].visible) {
                coat.draw(limb, part(skin[limb]), true);
                if (player.isModelPartShown(CLOTHES[limb])) {
                    coat.draw(limb, part(clothes[limb]), false);
                }
            }
        }
        for (EquipmentSlot slot : ARMOR) {
            if (!(player.getItemBySlot(slot).getItem() instanceof ArmorItem item) || item.getEquipmentSlot() != slot) {
                continue;
            }
            for (ArmorMaterial.Layer layer : item.getMaterial().value().layers()) {
                coat.out = buffer.getBuffer(HakiShaders.metal(layer.texture(slot == EquipmentSlot.LEGS)));
                for (int limb = 0; limb < LIMBS; limb++) {
                    if ((covered(slot) >> limb & 1) != 0 && begun(limb, reach) && skin[limb].visible) {
                        coat.draw(limb, part((slot == EquipmentSlot.LEGS ? innerArmor : outerArmor)[limb]), false);
                        if (slot == EquipmentSlot.HEAD) {
                            coat.draw(limb, part(helmetTop), false);
                        }
                    }
                }
            }
        }
        if (HakiShaders.halos()) {
            Vector3f lean = look.lean(partialTick);
            coat.out = HakiShaders.halo(buffer, HakiShaders.ROUND);
            for (int limb = 0; limb < LIMBS; limb++) {
                if (begun(limb, reach) && skin[limb].visible) {
                    coat.halo(limb, HALO * player.getScale(), lean);
                }
            }
        }
        // mods that turn the clothes into solid pixels draw them after this layer on every limb that shows, which would hide the metal
        for (int limb = 0; limb < LIMBS; limb++) {
            skin[limb].visible &= !begun(limb, reach);
        }
    }

    /** Draws the bare arm in first person with its coat, or nothing while the aura is off. */
    public boolean renderHand(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player, ModelPart arm) {
        HakiLooks.Look look = HakiLooks.get(player.getUUID());
        if (look.reach() <= 0.0f) {
            return false;
        }
        int limb = arm == skin[2] ? 2 : 3;
        ResourceLocation texture = player.getSkin().texture();
        boolean sleeve = player.isModelPartShown(CLOTHES[limb]);
        arm.render(poseStack, buffer.getBuffer(RenderType.entitySolid(texture)), packedLight, OverlayTexture.NO_OVERLAY);
        if (sleeve) {
            clothes[limb].visible = true;
            clothes[limb].copyFrom(arm);
            clothes[limb].render(poseStack, buffer.getBuffer(RenderType.entityTranslucent(texture)), packedLight, OverlayTexture.NO_OVERLAY);
        }
        Coat coat = new Coat(poseStack, player, look, packedLight, OverlayTexture.NO_OVERLAY, HakiShaders.plain());
        coat.out = buffer.getBuffer(HakiShaders.metal(texture));
        coat.draw(limb, part(arm), true);
        if (sleeve) {
            coat.draw(limb, part(clothes[limb]), false);
        }
        if (HakiShaders.halos()) {
            coat.out = HakiShaders.halo(buffer, HakiShaders.ROUND);
            coat.halo(limb, HALO * 0.6f, new Vector3f(0.0f, 0.03f, 0.0f));
        }
        return true;
    }

    private HakiPart part(ModelPart part) {
        return parts.computeIfAbsent(part, HakiPart::of);
    }

    /** Clothes that another mod keeps from being drawn still have to show where the coat has not come yet. */
    private void flatClothes(PoseStack poseStack, MultiBufferSource buffer, AbstractClientPlayer player, ResourceLocation texture, float reach, int light, int overlay) {
        for (int limb = 0; limb < LIMBS; limb++) {
            if (begun(limb, reach) && !done(limb, reach) && skin[limb].visible && !clothes[limb].visible && player.isModelPartShown(CLOTHES[limb])) {
                poseStack.pushPose();
                skin[limb].translateAndRotate(poseStack);
                part(clothes[limb]).draw(poseStack.last(), buffer.getBuffer(RenderType.entityTranslucent(texture)), HakiPart.Front.PASSED, false, 0.0f, light, overlay, -1, true);
                poseStack.popPose();
            }
        }
    }

    /**
     * How far the border of the aura has passed a height of a limb, in pixels. It climbs from the fist to the elbow at a reach of 0.5
     * and over the shoulder at 1, then goes up to the crown and down to the hip until 2, and down the legs from there.
     */
    private static float passed(int limb, float reach, float y) {
        return switch (limb) {
            case 0 -> y - 4 + 20 * (reach - 1);
            case 1 -> 20 * (reach - 1) - 4 - y;
            case 2, 3 -> y - (reach < 0.5f ? 10 - 12 * reach : 4 - 20 * (reach - 0.5f));
            default -> 20 * (reach - 2) - 4 - y;
        };
    }

    private static boolean begun(int limb, float reach) {
        return passed(limb, reach, BOXES[limb][limb == 0 || limb == 2 || limb == 3 ? 4 : 1]) > 0;
    }

    private static boolean done(int limb, float reach) {
        return passed(limb, reach, BOXES[limb][limb == 0 || limb == 2 || limb == 3 ? 1 : 4]) > 4;
    }

    /** Limbs that a piece of armor covers, as bits. */
    private static int covered(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> 0b000001;
            case CHEST -> 0b001110;
            case LEGS -> 0b110010;
            default -> 0b110000;
        };
    }

    /** One pass over the limbs of a player. */
    private final class Coat {
        private final PoseStack poseStack;
        private final int rgb;
        private final int steel;
        private final float reach;
        private final float flare;
        private final float armFlare;
        private final float blaze;
        private final float armBlaze;
        private final int seed;
        private final int light;
        private final int overlay;
        private final boolean plain;
        private VertexConsumer out;

        private Coat(PoseStack poseStack, AbstractClientPlayer player, HakiLooks.Look look, int light, int overlay, boolean plain) {
            this.poseStack = poseStack;
            this.rgb = look.color().rgb;
            this.steel = HakiShaders.steel(look.color());
            this.reach = look.reach();
            this.flare = look.flare(false);
            this.armFlare = look.flare(true);
            this.blaze = look.blaze(false);
            this.armBlaze = look.blaze(true);
            this.seed = (player.getId() & 31) * LIMBS;
            this.light = light;
            this.overlay = overlay;
            this.plain = plain;
        }

        private float flare(int limb) {
            return limb == 2 || limb == 3 ? armFlare : flare;
        }

        private void draw(int limb, HakiPart part, boolean solid) {
            // without its shader the coat has no border and covers a limb as a whole
            if (plain && passed(limb, reach, (BOXES[limb][1] + BOXES[limb][4]) / 2) < 0) {
                return;
            }
            poseStack.pushPose();
            skin[limb].translateAndRotate(poseStack);
            part.draw(poseStack.last(), out, (x, y) -> passed(limb, reach, y), solid, flare(limb), light, overlay, plain ? steel : rgb, plain);
            poseStack.popPose();
        }

        private void halo(int limb, float width, Vector3f lean) {
            float[] box = BOXES[limb];
            float y0 = box[1];
            float y1 = box[4];
            // the light ends a little behind the ragged border
            float at = passed(limb, reach, 0);
            if (limb == 0 || limb == 2 || limb == 3) {
                y0 = Math.max(y0, 2 - at);
            } else {
                y1 = Math.min(y1, at - 2);
            }
            if (y1 - y0 < 0.5f) {
                return;
            }
            float x0 = slim && limb == 2 ? box[0] + 1 : box[0];
            float x1 = slim && limb == 3 ? box[3] - 1 : box[3];
            float burning = limb == 2 || limb == 3 ? armBlaze : blaze;
            poseStack.pushPose();
            skin[limb].translateAndRotate(poseStack);
            HakiHalo.box(poseStack.last().pose(), out, x0 / 16, y0 / 16, box[2] / 16, x1 / 16, y1 / 16, box[5] / 16,
                    width * (1.0f + 0.7f * flare(limb) + 1.5f * burning), lean.add(0.0f, 1.4f * width * burning, 0.0f, LEAN), 0.28f, seed + limb,
                    Math.round(200 + 55 * Math.max(flare(limb), burning)) << 24 | rgb, burning);
            poseStack.popPose();
        }
    }
}

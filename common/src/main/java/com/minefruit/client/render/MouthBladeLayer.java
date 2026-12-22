package com.minefruit.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** The middle blade of a three sword set is held between the teeth. */
public class MouthBladeLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final float SIZE = 1.7f;
    private static final float GRIP = 0.328f;           // from the middle of the model down to the grip

    public MouthBladeLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack stack = player.getMainHandItem();
        if (MultiBlade.blades(stack) < 3 || player.isInvisible()) {
            return;
        }
        poseStack.pushPose();
        getParentModel().head.translateAndRotate(poseStack);
        poseStack.translate(0.0f, -1.6f / 16, -4.7f / 16);
        poseStack.mulPose(Axis.ZP.rotationDegrees(82.0f));
        poseStack.scale(SIZE, SIZE, SIZE);
        poseStack.translate(0.0f, GRIP, 0.0f);
        HakiBlade.hold(player, stack);
        Minecraft.getInstance().getItemRenderer().renderStatic(MultiBlade.single(stack, 2), ItemDisplayContext.NONE, packedLight,
                OverlayTexture.NO_OVERLAY, poseStack, buffer, player.level(), player.getId());
        HakiBlade.release();
        poseStack.popPose();
    }
}

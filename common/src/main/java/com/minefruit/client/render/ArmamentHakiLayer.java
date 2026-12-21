package com.minefruit.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.minefruit.client.ClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

public class ArmamentHakiLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public ArmamentHakiLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !player.getUUID().equals(mc.player.getUUID()) || !ClientState.armActive) {
            return;
        }
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(player.getSkin().texture()));
        int tint = 0xE61C0D2E;
        this.getParentModel().rightArm.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, tint);
        this.getParentModel().leftArm.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, tint);
        this.getParentModel().rightSleeve.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, tint);
        this.getParentModel().leftSleeve.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, tint);
    }
}

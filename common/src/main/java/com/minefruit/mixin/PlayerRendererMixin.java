package com.minefruit.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.minefruit.client.render.ArmamentHakiLayer;
import com.minefruit.client.render.BeastFormRenderer;
import com.minefruit.client.render.ClientFormCache;
import com.minefruit.client.render.MouthBladeLayer;
import com.minefruit.client.render.MultiBlade;
import com.minefruit.client.render.SenseEyes;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin extends LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    @Unique
    private EntityRendererProvider.Context minefruit$rendererCtx;
    @Unique
    private ArmamentHakiLayer minefruit$haki;

    private PlayerRendererMixin(EntityRendererProvider.Context context, PlayerModel<AbstractClientPlayer> model, float shadowRadius) {
        super(context, model, shadowRadius);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void minefruit$onInit(EntityRendererProvider.Context context, boolean useSlimModel, CallbackInfo ci) {
        this.minefruit$rendererCtx = context;
        this.minefruit$haki = new ArmamentHakiLayer((PlayerRenderer) (Object) this, context, useSlimModel);
        this.addLayer(this.minefruit$haki);
        this.addLayer(new SenseEyes((PlayerRenderer) (Object) this));
        this.addLayer(new MouthBladeLayer((PlayerRenderer) (Object) this));
    }

    @Inject(method = "renderHand", cancellable = true, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
    private void minefruit$coatHand(PoseStack poseStack, MultiBufferSource buffer, int light, AbstractClientPlayer player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
        if (this.minefruit$haki.renderHand(poseStack, buffer, light, player, arm)) {
            ci.cancel();
        }
    }

    @Inject(method = "getArmPose", at = @At("HEAD"), cancellable = true)
    private static void minefruit$holdSecondBlade(AbstractClientPlayer player, InteractionHand hand, CallbackInfoReturnable<HumanoidModel.ArmPose> cir) {
        if (hand == InteractionHand.OFF_HAND && MultiBlade.fillsOffHand(player)) {
            cir.setReturnValue(HumanoidModel.ArmPose.ITEM);
        }
    }

    @Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true)
    private void minefruit$renderForm(AbstractClientPlayer player, float entityYaw, float partialTicks,
                                      PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        if (!ClientFormCache.hasForm(player.getUUID()) || this.minefruit$rendererCtx == null) {
            return;
        }
        BeastFormRenderer formRenderer = ClientFormCache.getOrCreateRenderer(player.getUUID(), this.minefruit$rendererCtx);
        if (formRenderer != null) {
            formRenderer.render(player, entityYaw, partialTicks, poseStack, buffer, packedLight);
            ci.cancel();
        }
    }
}

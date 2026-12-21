package com.minefruit.mixin;

import com.minefruit.client.FollowCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow
    @Final
    Minecraft minecraft;

    @Inject(method = "pick(F)V", at = @At("HEAD"))
    private void minefruit$aimPick(float partialTick, CallbackInfo ci) {
        FollowCamera.beginPick();
    }

    @Inject(method = "pick(F)V", at = @At("RETURN"))
    private void minefruit$endPick(float partialTick, CallbackInfo ci) {
        FollowCamera.endPick();
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void minefruit$steadyView(PoseStack poseStack, float partialTick, CallbackInfo ci) {
        if (FollowCamera.active()) {
            ci.cancel();
        }
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void minefruit$rushFov(Camera camera, float partialTick, boolean useFovSetting, CallbackInfoReturnable<Double> cir) {
        if (useFovSetting && FollowCamera.rush() > 0.01f) {
            cir.setReturnValue(cir.getReturnValueD() * (1.0 + 0.16 * FollowCamera.rush() * this.minecraft.options.fovEffectScale().get()));
        }
    }
}

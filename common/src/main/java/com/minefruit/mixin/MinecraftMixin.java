package com.minefruit.mixin;

import com.minefruit.client.ClickAttack;
import com.minefruit.client.FollowCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    @Final
    public Options options;

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void minefruit$faceTarget(CallbackInfo ci) {
        if (this.options.keyAttack.isDown() || this.options.keyUse.isDown()) {
            FollowCamera.face();
        }
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void minefruit$strike(CallbackInfoReturnable<Boolean> cir) {
        if (ClickAttack.press((Minecraft) (Object) this)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void minefruit$keepStriking(boolean down, CallbackInfo ci) {
        if (ClickAttack.hold((Minecraft) (Object) this, down)) {
            ci.cancel();
        }
    }
}

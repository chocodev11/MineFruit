package com.minefruit.mixin;

import com.minefruit.client.FollowCamera;
import com.minefruit.client.Movement;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void minefruit$steer(boolean slow, float factor, CallbackInfo ci) {
        FollowCamera.steer((Input) (Object) this);
        Movement.tick((Input) (Object) this);
    }
}

package com.minefruit.mixin;

import com.minefruit.client.ClientState;
import com.minefruit.client.FollowCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
    private void minefruit$observationGlow(CallbackInfoReturnable<Boolean> cir) {
        if (!ClientState.obsActive) {
            return;
        }
        Entity self = (Entity) (Object) this;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && self != mc.player && self instanceof LivingEntity
                && self.level().isClientSide() && self.distanceToSqr(mc.player) <= 32.0 * 32.0) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void minefruit$turnCamera(double dx, double dy, CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player && FollowCamera.turn(dx, dy)) {
            ci.cancel();
        }
    }
}

package com.minefruit.mixin;

import com.minefruit.client.FollowCamera;
import com.minefruit.client.render.Senses;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
    private void minefruit$observationGlow(CallbackInfoReturnable<Boolean> cir) {
        if (Senses.sees((Entity) (Object) this)) {
            cir.setReturnValue(true);
        }
    }

    /** Only the outline of the game asks for this, which takes over where the own one does not work. */
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void minefruit$observationColor(CallbackInfoReturnable<Integer> cir) {
        Entity self = (Entity) (Object) this;
        if (Senses.sees(self)) {
            cir.setReturnValue(Senses.color(self));
        }
    }

    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void minefruit$turnCamera(double dx, double dy, CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player && FollowCamera.turn(dx, dy)) {
            ci.cancel();
        }
    }
}

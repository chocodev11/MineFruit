package com.minefruit.mixin;

import com.minefruit.pvp.PvpManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "canHarmPlayer", at = @At("RETURN"), cancellable = true)
    private void minefruit$keepPeace(Player other, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (cir.getReturnValueZ() && other != self && other instanceof ServerPlayer attacker && !PvpManager.allows(self, attacker)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "hurt", at = @At("RETURN"))
    private void minefruit$startFight(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (cir.getReturnValueZ() && self.isAlive() && source.getEntity() instanceof ServerPlayer attacker && attacker != self) {
            PvpManager.handleHit(attacker, self);
        }
    }
}

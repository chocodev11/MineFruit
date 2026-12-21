package com.minefruit.mixin;

import com.minefruit.client.render.MultiBlade;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Unique
    private boolean minefruit$left;

    /** Twin blades strike with one hand after the other. */
    @ModifyVariable(method = "swing", at = @At("HEAD"), argsOnly = true)
    private InteractionHand minefruit$alternate(InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !MultiBlade.fillsOffHand((LocalPlayer) (Object) this)) {
            return hand;
        }
        minefruit$left = !minefruit$left;
        return minefruit$left ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }
}

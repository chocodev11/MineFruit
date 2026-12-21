package com.minefruit.mixin;

import com.minefruit.fruit.FruitTrait;
import com.minefruit.level.StatMath;
import com.minefruit.skill.SkillEngine;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Shadow
    protected boolean jumping;

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float minefruit$scaleDamage(float amount, DamageSource source) {
        if (SkillEngine.isApplyingSkillDamage()) {
            return amount;
        }
        return StatMath.applyCombatScaling((LivingEntity) (Object) this, source, amount);
    }

    /** The Spider Fruit climbs like one: jump against a wall and keep pushing. */
    @Inject(method = "onClimbable", at = @At("RETURN"), cancellable = true)
    private void minefruit$climbWalls(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && (Object) this instanceof Player player && player.horizontalCollision && (this.jumping || !player.onGround())
                && !player.isSpectator() && !player.getAbilities().flying && FruitTrait.has(player, FruitTrait.WALL_CLIMB)) {
            cir.setReturnValue(true);
        }
    }
}

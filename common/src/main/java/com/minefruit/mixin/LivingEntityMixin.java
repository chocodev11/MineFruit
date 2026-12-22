package com.minefruit.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.minefruit.fruit.FruitTrait;
import com.minefruit.haki.HakiManager;
import com.minefruit.level.StatMath;
import com.minefruit.skill.SkillEngine;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Shadow
    protected boolean jumping;
    @Unique
    private float minefruit$pierced;    // share of what is left behind the armor that went through untouched

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float minefruit$scaleDamage(float amount, DamageSource source) {
        if (SkillEngine.isApplyingSkillDamage()) {
            return amount;
        }
        return StatMath.applyCombatScaling((LivingEntity) (Object) this, source, amount);
    }

    @Inject(method = "hurt", at = @At("RETURN"))
    private void minefruit$hakiSparks(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && source.getEntity() instanceof ServerPlayer attacker && attacker == source.getDirectEntity()) {
            HakiManager.strikeSparks(attacker, (LivingEntity) (Object) this);
        }
    }

    @WrapOperation(method = "getDamageAfterArmorAbsorb", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterAbsorb(Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/world/damagesource/DamageSource;FF)F"))
    private float minefruit$pierceArmor(LivingEntity entity, float damage, DamageSource source, float armor, float toughness, Operation<Float> original) {
        float through = damage * SkillEngine.armorPierce(source);
        float left = through + original.call(entity, damage - through, source, armor, toughness);
        this.minefruit$pierced = left > 0.0f ? through / left : 0.0f;
        return left;
    }

    /** Resistance has already reduced both parts here, so it still protects from everything. */
    @WrapOperation(method = "getDamageAfterMagicAbsorb", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterMagicAbsorb(FF)F"))
    private float minefruit$pierceProtection(float damage, float protection, Operation<Float> original, DamageSource source, float amount) {
        float through = SkillEngine.armorPierce(source) > 0.0f ? damage * this.minefruit$pierced : 0.0f;
        return through + original.call(damage - through, protection);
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

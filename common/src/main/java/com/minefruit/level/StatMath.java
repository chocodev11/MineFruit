package com.minefruit.level;

import com.minefruit.data.BloxSavedData;
import com.minefruit.data.PlayerData;
import com.minefruit.haki.HakiManager;
import com.minefruit.skill.ClickCombat;
import com.minefruit.sword.BloxSwordTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

public final class StatMath {
    private static final double SCALE_PIVOT = 300.0;

    private StatMath() {
    }

    public static double damageMult(int stat) {
        int s = Math.max(0, stat);
        return 1.0 + (2.0 * s) / (s + SCALE_PIVOT);
    }

    public static double defenseReduction(int stat) {
        int s = Math.max(0, stat);
        return (0.6 * s) / (s + SCALE_PIVOT);
    }

    /** Share of the hunger a dash or sky jump costs; melee training is what gives stamina. */
    public static double energyUse(int stat) {
        int s = Math.max(0, stat);
        return 1.0 - (0.5 * s) / (s + SCALE_PIVOT);
    }

    /** Player stats only raise weapon hits: magic, thorns or explosions of other mods keep their own numbers. */
    public static float applyCombatScaling(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0.0f || victim.level().isClientSide()) {
            return amount;
        }
        var server = victim.level().getServer();
        if (server == null) {
            return amount;
        }

        BloxSavedData saved = BloxSavedData.get(server);
        double scaled = amount;

        boolean ranged = source.is(DamageTypeTags.IS_PROJECTILE);
        if ((ranged || source.is(DamageTypeTags.IS_PLAYER_ATTACK)) && source.getEntity() instanceof ServerPlayer attacker) {
            PlayerData atkData = saved.getOrCreate(attacker.getUUID());
            int statIndex;
            if (ranged) {
                statIndex = PlayerData.STAT_RANGED;
            } else if (BloxSwordTag.isSword(attacker.getMainHandItem())) {
                statIndex = PlayerData.STAT_SWORD;
            } else {
                statIndex = PlayerData.STAT_MELEE;
            }
            scaled *= damageMult(atkData.getStat(statIndex));
            scaled *= HakiManager.attackMultiplier(attacker) * ClickCombat.share();
        }

        if (victim instanceof ServerPlayer defender) {
            PlayerData defData = saved.getOrCreate(defender.getUUID());
            scaled *= (1.0 - defenseReduction(defData.getStat(PlayerData.STAT_DEFENSE)));
        }

        return (float) Math.max(0.0, scaled);
    }
}

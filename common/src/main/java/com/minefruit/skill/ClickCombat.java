package com.minefruit.skill;

import com.minefruit.data.BloxSavedData;
import com.minefruit.data.DefinitionRegistry;
import com.minefruit.data.FruitDef;
import com.minefruit.data.SkillDef;
import com.minefruit.form.FormManager;
import com.minefruit.fx.Vfx;
import com.minefruit.fx.VfxStep;
import com.minefruit.mixin.LivingEntityAccessor;
import com.minefruit.net.ModNetworking;
import com.minefruit.pvp.PvpManager;
import com.minefruit.sword.BloxSwordItem;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Left click attacks with a fruit, a sword or in beast form: combos of short swings, free of cooldowns and mastery gates. */
public final class ClickCombat {
    /** Slot of a click in a CastContext. */
    public static final int SLOT = -1;
    public static final int COMBO_PAUSE_TICKS = 12;
    private static final int EARLY_TICKS = 2;           // packets do not arrive evenly

    private record Combo(String source, int step, long next) {
    }

    private static final Map<UUID, Combo> COMBOS = new HashMap<>();
    private static double share = 1.0;

    private ClickCombat() {
    }

    /** Ticks from one strike to the next; swords follow their attack speed. */
    public static int length(Player player, int ticks) {
        return ticks > 0 ? ticks : Math.max(6, Math.round(player.getCurrentItemAttackStrengthDelay()));
    }

    /** What the running strike does compared to a plain hit of the weapon. */
    public static double share() {
        return share;
    }

    public static void handle(ServerPlayer player, int step) {
        MinecraftServer server = player.getServer();
        if (server == null || !player.isAlive() || player.isSpectator() || player.isUsingItem() || PvpManager.isStunned(player)) {
            return;
        }
        SkillSource source = SkillEngine.resolveSource(player, BloxSavedData.get(server).getOrCreate(player.getUUID()));
        List<SkillDef> clicks = source == null ? List.of() : clicks(player, source);
        if (clicks.isEmpty()) {
            return;
        }
        long now = server.overworld().getGameTime();
        Combo last = COMBOS.get(player.getUUID());
        if (last != null && now < last.next - EARLY_TICKS) {
            return;
        }
        boolean chained = last != null && last.source.equals(source.id()) && now <= last.next + COMBO_PAUSE_TICKS + EARLY_TICKS
                && step == (last.step + 1) % clicks.size();
        int strike = chained ? step : 0;
        SkillDef skill = clicks.get(strike);
        int length = length(player, skill.cooldownTicks());
        COMBOS.put(player.getUUID(), new Combo(source.id(), strike, (last == null ? now : Math.max(now, last.next)) + length));

        ServerLevel level = player.serverLevel();
        CastContext ctx = SkillEngine.context(player, source, SLOT, skill);
        ModNetworking.broadcastPlayAnim(player, skill.pose(), length);
        Vfx.once(ctx, VfxStep.When.CAST, player.position().add(0, player.getBbHeight() * 0.5, 0), player.getLookAngle());
        if (skill.primitive().equals("strike")) {
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.45f, 1.6f - length * 0.045f);
        }

        int[] left = {Math.max(1, Math.round(length * (float) skill.param("hit", 0.42)))};
        SkillEngine.scheduleTask(player.getUUID(), () -> {
            if (!player.isAlive() || player.level() != level || player.getMainHandItem() != source.stack()) {
                return false;
            }
            if (--left[0] > 0) {
                return true;
            }
            SkillPrimitives.REGISTRY.get(skill.primitive()).cast(ctx);
            return false;
        });
    }

    private static List<SkillDef> clicks(ServerPlayer player, SkillSource source) {
        if (source.fruit()) {
            FruitDef fruit = DefinitionRegistry.getFruit(source.id());
            return FormManager.isTransformed(player.getUUID()) ? fruit.formClicks() : fruit.clicks();
        }
        return isSword(source) ? DefinitionRegistry.getSwordClicks(source.id()) : List.of();
    }

    private static boolean isSword(SkillSource source) {
        return !source.fruit() && source.stack().getItem() instanceof BloxSwordItem;
    }

    /** Lands a strike on one target; returns whether it hurt. */
    static boolean hit(CastContext ctx, LivingEntity target, float damage) {
        if (!isSword(ctx.source) || !(ctx.caster instanceof ServerPlayer player)) {
            return SkillEngine.dealSkillDamage(ctx, target, damage);
        }
        openGuard(target);
        // a vanilla hit at full charge, so enchantments, criticals and other mods see a normal sword; the arc replaces the sweep
        float before = target.getHealth() + target.getAbsorptionAmount();
        boolean sprinting = player.isSprinting();
        boolean grounded = player.onGround();
        ((LivingEntityAccessor) player).minefruit$setAttackStrengthTicker(100);
        player.setSprinting(false);
        player.setOnGround(false);
        share = ctx.skill.param("share", 1.0);
        try {
            player.attack(target);
        } finally {
            share = 1.0;
            player.setOnGround(grounded);
            player.setSprinting(sprinting);
        }
        float dealt = before - target.getHealth() - target.getAbsorptionAmount();
        if (dealt <= 0.0f) {
            return false;
        }
        SkillEngine.train(ctx, dealt);
        return true;
    }

    /** Fast strikes would be lost in the half second a target is safe after a hit. */
    static void openGuard(LivingEntity target) {
        target.invulnerableTime = Math.min(target.invulnerableTime, 10);
    }

    public static void clearPlayer(UUID playerId) {
        COMBOS.remove(playerId);
    }
}

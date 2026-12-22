package com.minefruit.pvp;

import com.minefruit.bounty.BountyManager;
import com.minefruit.data.BloxSavedData;
import com.minefruit.data.MineFruitConfig;
import com.minefruit.data.PlayerData;
import com.minefruit.net.ModNetworking;
import com.minefruit.skill.SkillEngine;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Fights between players: who may hurt whom, who is in combat, who gets the kill and who is stunned. */
public final class PvpManager {
    private static final int STUN_PAUSE_TICKS = 40;     // nobody is stunned twice in a row
    private static final int ZONE_CHECK_TICKS = 10;

    /** The last player who hit this one, null for somebody who only attacked. */
    private record Fight(UUID hitBy, long until) {
    }

    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();
    private static final Map<UUID, Long> STUN_READY_TICK = new HashMap<>();
    private static final Set<UUID> SHELTERED = new HashSet<>();

    private PvpManager() {
    }

    /** For effects that do not go through a hit, such as knockback: false between players who cannot hurt each other. */
    public static boolean canHarm(LivingEntity attacker, LivingEntity target) {
        return !(attacker instanceof Player rival && target instanceof Player victim) || victim.canHarmPlayer(rival);
    }

    /** Personal switch and safe zones, on top of the vanilla rules for PvP and teams. */
    public static boolean allows(ServerPlayer victim, ServerPlayer attacker) {
        BloxSavedData saved = BloxSavedData.get(victim.server);
        if (MineFruitConfig.get().allowPvpToggle
                && !(saved.getOrCreate(victim.getUUID()).pvp && saved.getOrCreate(attacker.getUUID()).pvp)) {
            return false;
        }
        return !isSheltered(saved, victim) && !isSheltered(saved, attacker);
    }

    /** Running into a safe zone does not end a fight. */
    private static boolean isSheltered(BloxSavedData saved, ServerPlayer player) {
        return !FIGHTS.containsKey(player.getUUID()) && inSafeZone(saved.safeZones(), player);
    }

    private static boolean inSafeZone(List<SafeZone> zones, ServerPlayer player) {
        for (SafeZone zone : zones) {
            if (zone.contains(player)) {
                return true;
            }
        }
        return false;
    }

    public static void handleHit(ServerPlayer attacker, ServerPlayer victim) {
        int ticks = MineFruitConfig.get().combatTagSeconds * 20;
        if (ticks <= 0) {
            return;
        }
        long until = victim.server.overworld().getGameTime() + ticks;
        join(victim, attacker.getUUID(), until);
        join(attacker, null, until);
    }

    private static void join(ServerPlayer player, UUID hitBy, long until) {
        Fight running = FIGHTS.get(player.getUUID());
        if (running == null) {
            player.displayClientMessage(Component.translatable("message.minefruit.fight_start").withStyle(ChatFormatting.RED), true);
        }
        FIGHTS.put(player.getUUID(), new Fight(hitBy == null && running != null ? running.hitBy : hitBy, until));
    }

    /** Who gets the bounty when the player burns, falls or leaves in the middle of a fight; null when nobody does. */
    private static ServerPlayer lastAttacker(ServerPlayer player) {
        Fight fight = FIGHTS.get(player.getUUID());
        return fight == null || fight.hitBy == null ? null : player.server.getPlayerList().getPlayer(fight.hitBy);
    }

    public static void handleDeath(ServerPlayer victim, Entity direct) {
        ServerPlayer killer = direct instanceof ServerPlayer player && player != victim ? player : lastAttacker(victim);
        if (killer != null) {
            BountyManager.handlePlayerKill(killer, victim);
        }
        endFight(victim.getUUID());
    }

    /** Leaving a fight counts as losing it. A server that shuts down sends everybody away, which is nobody's fault. */
    public static void handleQuit(ServerPlayer player) {
        ServerPlayer hunter = lastAttacker(player);
        if (hunter != null && player.server.isRunning()) {
            hunter.sendSystemMessage(Component.translatable("message.minefruit.fight_left", player.getDisplayName()).withStyle(ChatFormatting.GOLD));
            BountyManager.handlePlayerKill(hunter, player);
        }
        endFight(player.getUUID());
        SHELTERED.remove(player.getUUID());
        long now = player.server.overworld().getGameTime();
        STUN_READY_TICK.values().removeIf(ready -> ready <= now);
    }

    /** The winner may leave right away: a beaten player no longer gets a kill for that. */
    private static void endFight(UUID loser) {
        FIGHTS.remove(loser);
        FIGHTS.replaceAll((id, fight) -> loser.equals(fight.hitBy) ? new Fight(null, fight.until) : fight);
    }

    public static void stun(ServerPlayer player, double seconds) {
        long now = player.server.overworld().getGameTime();
        int ticks = (int) (seconds * 20);
        if (ticks <= 0 || now < STUN_READY_TICK.getOrDefault(player.getUUID(), 0L)) {
            return;
        }
        STUN_READY_TICK.put(player.getUUID(), now + ticks + STUN_PAUSE_TICKS);
        player.addEffect(new MobEffectInstance(ModEffects.stun(), ticks, 0, false, false, true));
        SkillEngine.stopFlight(player.getUUID());
    }

    public static boolean isStunned(LivingEntity entity) {
        return entity.hasEffect(ModEffects.stun());
    }

    public static void handleToggle(ServerPlayer player) {
        if (!MineFruitConfig.get().allowPvpToggle) {
            player.displayClientMessage(Component.translatable("message.minefruit.pvp_forced").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (FIGHTS.containsKey(player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.minefruit.pvp_in_fight").withStyle(ChatFormatting.RED), true);
            return;
        }
        BloxSavedData saved = BloxSavedData.get(player.server);
        PlayerData data = saved.getOrCreate(player.getUUID());
        data.pvp = !data.pvp;
        saved.markChanged();
        player.displayClientMessage(Component.translatable(data.pvp ? "message.minefruit.pvp_on" : "message.minefruit.pvp_off")
                .withStyle(data.pvp ? ChatFormatting.RED : ChatFormatting.GREEN), true);
        ModNetworking.syncPlayerData(player, data);
    }

    public static void tickServer(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        FIGHTS.entrySet().removeIf(entry -> {
            if (now < entry.getValue().until) {
                return false;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.minefruit.fight_end").withStyle(ChatFormatting.GREEN), true);
            }
            return true;
        });

        BloxSavedData saved = BloxSavedData.get(server);
        if (now % ZONE_CHECK_TICKS != 0 || saved.safeZones().isEmpty() && SHELTERED.isEmpty()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean sheltered = isSheltered(saved, player);
            if (sheltered ? SHELTERED.add(player.getUUID()) : SHELTERED.remove(player.getUUID())) {
                player.displayClientMessage(Component.translatable(sheltered ? "message.minefruit.zone_enter" : "message.minefruit.zone_leave")
                        .withStyle(sheltered ? ChatFormatting.GREEN : ChatFormatting.RED), true);
            }
        }
    }

    public static void reset() {
        FIGHTS.clear();
        STUN_READY_TICK.clear();
        SHELTERED.clear();
    }
}

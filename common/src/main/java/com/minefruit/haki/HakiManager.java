package com.minefruit.haki;

import com.minefruit.data.BloxSavedData;
import com.minefruit.data.PlayerData;
import com.minefruit.net.ModNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class HakiManager {
    public static final int TYPE_OBS = 0;
    public static final int TYPE_ARM = 1;
    public static final int TYPE_CON = 2;
    public static final int TYPE_SKY = 3;

    private static final int OBS_MAX_DODGES = 3;
    private static final long OBS_WINDOW_TICKS = 600L; // 30s
    private static final long CON_COOLDOWN_TICKS = 2400L; // 120s
    private static final long CON_BUFF_TICKS = 100L; // 5s

    private static final Map<UUID, Long> OBS_WINDOW_START = new HashMap<>();
    private static final Map<UUID, Integer> OBS_DODGES_USED = new HashMap<>();
    private static final Map<UUID, Long> CON_READY_TICK = new HashMap<>();
    private static final Map<UUID, Long> CON_BUFF_UNTIL = new HashMap<>();

    private HakiManager() {
    }

    public static boolean unlock(PlayerData data, int type) {
        return switch (type) {
            case TYPE_OBS -> {
                if (data.obsTier >= 3) yield false;
                data.obsTier++;
                data.markDirty();
                yield true;
            }
            case TYPE_ARM -> {
                if (data.armTier >= 3) yield false;
                data.armTier++;
                data.markDirty();
                yield true;
            }
            case TYPE_CON -> {
                if (data.conTier >= 1) yield false;
                data.conTier = 1;
                data.markDirty();
                yield true;
            }
            case TYPE_SKY -> {
                if (data.skyTier >= 3) yield false;
                data.skyTier++;
                data.markDirty();
                yield true;
            }
            default -> false;
        };
    }

    public static void handleToggle(ServerPlayer player, int type) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        BloxSavedData saved = BloxSavedData.get(server);
        PlayerData data = saved.getOrCreate(player.getUUID());
        long now = server.overworld().getGameTime();

        switch (type) {
            case TYPE_OBS -> {
                if (data.obsTier <= 0) {
                    player.displayClientMessage(Component.translatable("message.minefruit.haki_locked").withStyle(ChatFormatting.RED), true);
                    return;
                }
                data.obsActive = !data.obsActive;
                data.markDirty();
                saved.markChanged();
                player.displayClientMessage(Component.translatable(
                        data.obsActive ? "message.minefruit.obs_on" : "message.minefruit.obs_off").withStyle(ChatFormatting.AQUA), true);
            }
            case TYPE_ARM -> {
                if (data.armTier <= 0) {
                    player.displayClientMessage(Component.translatable("message.minefruit.haki_locked").withStyle(ChatFormatting.RED), true);
                    return;
                }
                data.armActive = !data.armActive;
                data.markDirty();
                saved.markChanged();
                player.displayClientMessage(Component.translatable(
                        data.armActive ? "message.minefruit.arm_on" : "message.minefruit.arm_off").withStyle(ChatFormatting.DARK_PURPLE), true);
                if (data.armActive) {
                    player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 0.8f, 0.7f);
                }
            }
            case TYPE_CON -> {
                if (data.conTier <= 0) {
                    player.displayClientMessage(Component.translatable("message.minefruit.haki_locked").withStyle(ChatFormatting.RED), true);
                    return;
                }
                boolean creative = player.getAbilities().instabuild;
                long ready = CON_READY_TICK.getOrDefault(player.getUUID(), 0L);
                if (!creative && now < ready) {
                    long secs = Math.max(1L, (ready - now) / 20L);
                    player.displayClientMessage(Component.translatable("message.minefruit.con_cooldown", secs).withStyle(ChatFormatting.RED), true);
                    return;
                }
                if (!creative) {
                    CON_READY_TICK.put(player.getUUID(), now + CON_COOLDOWN_TICKS);
                }
                CON_BUFF_UNTIL.put(player.getUUID(), now + CON_BUFF_TICKS);
                triggerConqueror(player);
            }
            default -> {
                return;
            }
        }
        ModNetworking.syncPlayerData(player, data);
    }

    private static void triggerConqueror(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 center = player.position().add(0, 1.0, 0);
        level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.4f, 0.5f);
        level.playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.9f, 0.6f);
        for (int i = 0; i < 32; i++) {
            double a = (Math.PI * 2.0 * i) / 32.0;
            level.sendParticles(ParticleTypes.CRIMSON_SPORE,
                    center.x + Math.cos(a) * 6.0, center.y, center.z + Math.sin(a) * 6.0,
                    4, 0.5, 0.5, 0.5, 0.05);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    center.x + Math.cos(a) * 11.0, center.y + 0.3, center.z + Math.sin(a) * 11.0,
                    2, 0.3, 0.2, 0.3, 0.05);
        }
        AABB box = player.getBoundingBox().inflate(12.0);
        List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive());
        for (LivingEntity e : victims) {
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 1));
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
            Vec3 away = e.position().subtract(player.position());
            if (away.lengthSqr() > 1.0e-4) {
                Vec3 n = away.normalize();
                e.push(n.x * 1.1, 0.35, n.z * 1.1);
                e.hurtMarked = true;
            }
        }
        player.displayClientMessage(Component.translatable("message.minefruit.con_burst").withStyle(ChatFormatting.RED), true);
    }

    public static boolean hasArmament(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }
        PlayerData data = BloxSavedData.get(server).getOrCreate(player.getUUID());
        return data.armTier > 0 && data.armActive;
    }

    public static double attackMultiplier(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return 1.0;
        }
        PlayerData data = BloxSavedData.get(server).getOrCreate(player.getUUID());
        double mult = 1.0;
        if (data.armTier > 0 && data.armActive) {
            mult += 0.25 * Math.min(3, data.armTier);
            data.armXp++;
            BloxSavedData.get(server).markChanged();
            if (data.armTier < 3 && data.armXp >= data.armTier * 120) {
                data.armTier++;
                data.armXp = 0;
                data.markDirty();
                player.sendSystemMessage(Component.translatable("message.minefruit.arm_tier_up", data.armTier).withStyle(ChatFormatting.DARK_PURPLE));
            }
        }
        long now = server.overworld().getGameTime();
        if (now < CON_BUFF_UNTIL.getOrDefault(player.getUUID(), 0L)) {
            mult *= 2.0;
        }
        return mult;
    }

    public static boolean tryObservationDodge(ServerPlayer victim) {
        MinecraftServer server = victim.getServer();
        if (server == null) {
            return false;
        }
        PlayerData data = BloxSavedData.get(server).getOrCreate(victim.getUUID());
        if (data.obsTier <= 0 || !data.obsActive) {
            return false;
        }
        long now = server.overworld().getGameTime();
        UUID uuid = victim.getUUID();
        long start = OBS_WINDOW_START.getOrDefault(uuid, -OBS_WINDOW_TICKS);
        int used = OBS_DODGES_USED.getOrDefault(uuid, 0);
        if (now - start >= OBS_WINDOW_TICKS) {
            start = now;
            used = 0;
        }
        if (used >= OBS_MAX_DODGES) {
            return false;
        }
        OBS_WINDOW_START.put(uuid, start);
        OBS_DODGES_USED.put(uuid, used + 1);

        // Sidestep slightly and emit crisp dodge particles.
        Vec3 right = victim.getLookAngle().cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() > 1.0e-4) {
            Vec3 step = right.normalize().scale((used % 2 == 0 ? 1 : -1) * 0.75);
            victim.setDeltaMovement(step.x, 0.15, step.z);
            victim.hurtMarked = true;
        }
        victim.serverLevel().sendParticles(ParticleTypes.CLOUD, victim.getX(), victim.getY() + 1.0, victim.getZ(), 10, 0.3, 0.5, 0.3, 0.05);
        victim.serverLevel().playSound(null, victim.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5f, 1.8f);
        data.obsXp++;
        BloxSavedData.get(server).markChanged();
        if (data.obsTier < 3 && data.obsXp >= data.obsTier * 50) {
            data.obsTier++;
            data.obsXp = 0;
            data.markDirty();
            victim.sendSystemMessage(Component.translatable("message.minefruit.obs_tier_up", data.obsTier).withStyle(ChatFormatting.AQUA));
        }
        return true;
    }

    public static void clearPlayer(UUID uuid) {
        OBS_WINDOW_START.remove(uuid);
        OBS_DODGES_USED.remove(uuid);
        CON_READY_TICK.remove(uuid);
        CON_BUFF_UNTIL.remove(uuid);
    }
}

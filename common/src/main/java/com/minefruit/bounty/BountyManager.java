package com.minefruit.bounty;

import com.minefruit.data.BloxSavedData;
import com.minefruit.data.PlayerData;
import com.minefruit.net.BountyTopPayload;
import com.minefruit.net.ModNetworking;
import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BountyManager {
    public static final String OBJECTIVE_NAME = "minefruit_bounty";

    private BountyManager() {
    }

    public static void ensureObjective(MinecraftServer server) {
        Scoreboard sb = server.getScoreboard();
        Objective obj = sb.getObjective(OBJECTIVE_NAME);
        if (obj == null) {
            obj = sb.addObjective(
                    OBJECTIVE_NAME,
                    ObjectiveCriteria.DUMMY,
                    Component.literal("Bounty").withStyle(ChatFormatting.GOLD),
                    ObjectiveCriteria.RenderType.INTEGER,
                    true,
                    null
            );
        }
        sb.setDisplayObjective(DisplaySlot.LIST, obj);
    }

    public static void syncScoreboard(ServerPlayer player, long bounty) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        ensureObjective(server);
        Objective obj = server.getScoreboard().getObjective(OBJECTIVE_NAME);
        if (obj != null) {
            int capped = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, bounty));
            server.getScoreboard().getOrCreatePlayerScore(ScoreHolder.forNameOnly(player.getScoreboardName()), obj).set(capped);
        }
    }

    public static void setBounty(MinecraftServer server, UUID uuid, long value, ServerPlayer online) {
        BloxSavedData saved = BloxSavedData.get(server);
        PlayerData data = saved.getOrCreate(uuid);
        data.bounty = Math.max(0L, value);
        data.rank = BountyCalc.rankFor(data.bounty);
        data.markDirty();
        saved.markChanged();
        if (online != null) {
            syncScoreboard(online, data.bounty);
            ModNetworking.syncPlayerData(online, data);
        }
    }

    public static void addBossBounty(ServerPlayer player, long amount) {
        MinecraftServer server = player.getServer();
        if (server == null || amount <= 0L) {
            return;
        }
        BloxSavedData saved = BloxSavedData.get(server);
        PlayerData data = saved.getOrCreate(player.getUUID());
        setBounty(server, player.getUUID(), data.bounty + amount, player);
        player.sendSystemMessage(Component.translatable("message.minefruit.bounty_gain", amount, data.bounty)
                .withStyle(ChatFormatting.GOLD));
    }

    public static void handlePlayerKill(ServerPlayer killer, ServerPlayer victim) {
        MinecraftServer server = killer.getServer();
        if (server == null || killer == victim) {
            return;
        }
        BloxSavedData saved = BloxSavedData.get(server);
        PlayerData kData = saved.getOrCreate(killer.getUUID());
        PlayerData vData = saved.getOrCreate(victim.getUUID());

        long now = server.overworld().getGameTime();
        String vKey = victim.getUUID().toString();
        Long last = kData.lastKillAt.get(vKey);
        long elapsed = last == null ? -1L : Math.max(0L, now - last);
        int kills = kData.killLog.getOrDefault(vKey, 0);
        if (elapsed >= BountyCalc.FARM_WINDOW_TICKS) {
            kills = 0;
        }
        boolean sameTeam = killer.getTeam() != null && killer.getTeam().equals(victim.getTeam());
        long gain = BountyCalc.computeGain(vData.bounty, kData.level, vData.level, kills, elapsed, sameTeam);
        if (gain <= 0L) {
            return;
        }
        long loss = BountyCalc.computeLoss(vData.bounty);
        kData.killLog.put(vKey, kills + 1);
        kData.lastKillAt.put(vKey, now);
        setBounty(server, killer.getUUID(), kData.bounty + gain, killer);
        setBounty(server, victim.getUUID(), vData.bounty - loss, victim);

        killer.sendSystemMessage(Component.translatable("message.minefruit.bounty_gain", gain, kData.bounty)
                .withStyle(ChatFormatting.GOLD));
        victim.sendSystemMessage(Component.translatable("message.minefruit.bounty_loss", loss, vData.bounty)
                .withStyle(ChatFormatting.RED));
    }

    public static List<BountyTopPayload.Entry> topEntries(MinecraftServer server, int limit) {
        BloxSavedData saved = BloxSavedData.get(server);
        List<Map.Entry<UUID, PlayerData>> sorted = new ArrayList<>(saved.all().entrySet());
        sorted.sort(Comparator.comparingLong((Map.Entry<UUID, PlayerData> e) -> e.getValue().bounty).reversed());
        List<BountyTopPayload.Entry> result = new ArrayList<>();
        for (Map.Entry<UUID, PlayerData> e : sorted) {
            if (result.size() >= limit) {
                break;
            }
            String name = server.getProfileCache().get(e.getKey()).map(GameProfile::getName)
                    .orElseGet(() -> e.getKey().toString().substring(0, 8));
            result.add(new BountyTopPayload.Entry(name, e.getValue().bounty, e.getValue().rank));
        }
        return result;
    }
}

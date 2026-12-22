package com.minefruit.net;

import com.minefruit.bounty.BountyManager;
import com.minefruit.data.BloxSavedData;
import com.minefruit.data.PlayerData;
import com.minefruit.haki.HakiManager;
import com.minefruit.pvp.PvpManager;
import com.minefruit.saoule.FemmeSaouleEntity;
import com.minefruit.saoule.SaouleMemory;
import com.minefruit.skill.ClickCombat;
import com.minefruit.skill.Mobility;
import com.minefruit.skill.SkillEngine;
import com.minefruit.style.StyleManager;
import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import dev.architectury.utils.Env;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

public final class ModNetworking {
    private ModNetworking() {
    }

    public static void initCommon() {
        if (Platform.getEnvironment() == Env.SERVER) {
            NetworkManager.registerS2CPayloadType(SyncPlayerDataPayload.TYPE, SyncPlayerDataPayload.CODEC);
            NetworkManager.registerS2CPayloadType(SyncCooldownPayload.TYPE, SyncCooldownPayload.CODEC);
            NetworkManager.registerS2CPayloadType(BountyTopPayload.TYPE, BountyTopPayload.CODEC);
            NetworkManager.registerS2CPayloadType(FormPayload.TYPE, FormPayload.CODEC);
            NetworkManager.registerS2CPayloadType(HakiLookPayload.TYPE, HakiLookPayload.CODEC);
            NetworkManager.registerS2CPayloadType(DodgePayload.TYPE, DodgePayload.CODEC);
            NetworkManager.registerS2CPayloadType(PlayAnimPayload.TYPE, PlayAnimPayload.CODEC);
            NetworkManager.registerS2CPayloadType(FxPayload.TYPE, FxPayload.CODEC);
            NetworkManager.registerS2CPayloadType(FxStopPayload.TYPE, FxStopPayload.CODEC);
            NetworkManager.registerS2CPayloadType(VfxPayload.TYPE, VfxPayload.CODEC);
            NetworkManager.registerS2CPayloadType(SaouleLinePayload.TYPE, SaouleLinePayload.CODEC);
        }

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, CastSkillPayload.TYPE, CastSkillPayload.CODEC,
                (payload, context) -> context.queue(() -> {
                    if (context.getPlayer() instanceof ServerPlayer player) {
                        SkillEngine.handleCast(player, payload.slot());
                    }
                }));

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, ClickAttackPayload.TYPE, ClickAttackPayload.CODEC,
                (payload, context) -> context.queue(() -> {
                    if (context.getPlayer() instanceof ServerPlayer player) {
                        ClickCombat.handle(player, payload.step());
                    }
                }));

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, MovePayload.TYPE, MovePayload.CODEC,
                (payload, context) -> context.queue(() -> {
                    if (context.getPlayer() instanceof ServerPlayer player) {
                        Mobility.handle(player, payload.jump(), payload.course());
                    }
                }));

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, AllocateStatPayload.TYPE, AllocateStatPayload.CODEC,
                (payload, context) -> context.queue(() -> {
                    if (!(context.getPlayer() instanceof ServerPlayer player)) {
                        return;
                    }
                    int stat = payload.stat();
                    int amount = payload.amount();
                    if (stat < 0 || stat >= PlayerData.STAT_COUNT || amount <= 0 || amount > 100) {
                        return;
                    }
                    MinecraftServer server = player.getServer();
                    if (server == null) {
                        return;
                    }
                    BloxSavedData saved = BloxSavedData.get(server);
                    PlayerData data = saved.getOrCreate(player.getUUID());
                    int spend = Math.min(amount, data.unspent);
                    if (spend <= 0) {
                        return;
                    }
                    data.unspent -= spend;
                    data.stats[stat] += spend;
                    data.markDirty();
                    saved.markChanged();
                    syncPlayerData(player, data);
                }));

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, ToggleHakiPayload.TYPE, ToggleHakiPayload.CODEC,
                (payload, context) -> context.queue(() -> {
                    if (context.getPlayer() instanceof ServerPlayer player) {
                        HakiManager.handleToggle(player, payload.hakiType());
                    }
                }));

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, SetHakiColorPayload.TYPE, SetHakiColorPayload.CODEC,
                (payload, context) -> context.queue(() -> {
                    if (context.getPlayer() instanceof ServerPlayer player) {
                        HakiManager.setColor(player, payload.color());
                    }
                }));

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, TogglePvpPayload.TYPE, TogglePvpPayload.CODEC,
                (payload, context) -> context.queue(() -> {
                    if (context.getPlayer() instanceof ServerPlayer player) {
                        PvpManager.handleToggle(player);
                    }
                }));

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, SetStylePayload.TYPE, SetStylePayload.CODEC,
                (payload, context) -> context.queue(() -> {
                    if (context.getPlayer() instanceof ServerPlayer player) {
                        StyleManager.handleSetStyle(player, payload.styleId());
                    }
                }));

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, RequestBountyTopPayload.TYPE, RequestBountyTopPayload.CODEC,
                (payload, context) -> context.queue(() -> {
                    if (context.getPlayer() instanceof ServerPlayer player && player.getServer() != null) {
                        NetworkManager.sendToPlayer(player, new BountyTopPayload(BountyManager.topEntries(player.getServer(), 10)));
                    }
                }));

        NetworkManager.registerReceiver(NetworkManager.Side.C2S, SaouleAnswerPayload.TYPE, SaouleAnswerPayload.CODEC,
                (payload, context) -> context.queue(() -> {
                    if (!(context.getPlayer() instanceof ServerPlayer player) || !(player.level().getEntity(payload.entityId()) instanceof FemmeSaouleEntity npc)
                            || !player.canInteractWithEntity(npc.getBoundingBox(), 4.0)) {
                        return;
                    }
                    SaouleMemory memory = SaouleMemory.get(player.server);
                    if (payload.buy()) {
                        memory.buy(player, npc);
                    } else {
                        memory.talk(player, npc);
                    }
                }));
    }

    public static void syncPlayerData(ServerPlayer player, PlayerData data) {
        data.dirty = false;
        NetworkManager.sendToPlayer(player, SyncPlayerDataPayload.from(data));
        HakiManager.showLook(player, data);
    }

    public static void flushDirty(MinecraftServer server) {
        BloxSavedData saved = BloxSavedData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PlayerData data = saved.getOrCreate(player.getUUID());
            if (data.dirty) {
                syncPlayerData(player, data);
            }
        }
    }

    public static void sendCooldown(ServerPlayer player, String sourceId, int slot, int remaining, int total) {
        NetworkManager.sendToPlayer(player, new SyncCooldownPayload(sourceId, slot, remaining, total));
    }

    public static void sendFormTo(ServerPlayer viewer, UUID targetUuid, String formId) {
        NetworkManager.sendToPlayer(viewer, new FormPayload(targetUuid, formId == null ? "" : formId));
    }

    public static void broadcastForm(ServerPlayer target, String formId) {
        FormPayload payload = new FormPayload(target.getUUID(), formId == null ? "" : formId);
        NetworkManager.sendToPlayers(target.serverLevel().players(), payload);
    }

    /** Swings (ticks above 0) are already running on the client of the player who made them. */
    public static void broadcastPlayAnim(ServerPlayer target, String animName, int ticks) {
        PlayAnimPayload payload = new PlayAnimPayload(target.getUUID(), animName, ticks);
        NetworkManager.sendToPlayers(target.serverLevel().getPlayers(viewer -> ticks == 0 || viewer != target), payload);
    }
}

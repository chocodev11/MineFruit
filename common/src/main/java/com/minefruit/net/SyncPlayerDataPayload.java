package com.minefruit.net;

import com.minefruit.MineFruit;
import com.minefruit.data.PlayerData;
import com.minefruit.level.LevelCurve;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;
import java.util.Map;

public record SyncPlayerDataPayload(
        int level,
        long xp,
        long xpNeeded,
        int unspent,
        int melee,
        int defense,
        int sword,
        int ranged,
        int fruit,
        String activeStyle,
        int activeStyleMastery,
        Map<String, Integer> unlockedStyles,
        int obsTier,
        int armTier,
        int conTier,
        int skyTier,
        boolean obsActive,
        boolean armActive,
        boolean pvp,
        long bounty,
        String rank
) implements CustomPacketPayload {
    public static final Type<SyncPlayerDataPayload> TYPE = new Type<>(MineFruit.id("sync_player_data"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncPlayerDataPayload> CODEC =
            StreamCodec.of(SyncPlayerDataPayload::encode, SyncPlayerDataPayload::decode);

    public static SyncPlayerDataPayload from(PlayerData data) {
        return new SyncPlayerDataPayload(
                data.level,
                data.xp,
                LevelCurve.xpForNext(data.level),
                data.unspent,
                data.getStat(PlayerData.STAT_MELEE),
                data.getStat(PlayerData.STAT_DEFENSE),
                data.getStat(PlayerData.STAT_SWORD),
                data.getStat(PlayerData.STAT_RANGED),
                data.getStat(PlayerData.STAT_FRUIT),
                data.activeStyle,
                data.getStyleMastery(data.activeStyle),
                Map.copyOf(data.styles),
                data.obsTier,
                data.armTier,
                data.conTier,
                data.skyTier,
                data.obsActive,
                data.armActive,
                data.pvp,
                data.bounty,
                data.rank
        );
    }

    private static void encode(RegistryFriendlyByteBuf buf, SyncPlayerDataPayload p) {
        buf.writeVarInt(p.level);
        buf.writeVarLong(p.xp);
        buf.writeVarLong(p.xpNeeded);
        buf.writeVarInt(p.unspent);
        buf.writeVarInt(p.melee);
        buf.writeVarInt(p.defense);
        buf.writeVarInt(p.sword);
        buf.writeVarInt(p.ranged);
        buf.writeVarInt(p.fruit);
        buf.writeUtf(p.activeStyle, 64);
        buf.writeVarInt(p.activeStyleMastery);
        buf.writeVarInt(p.unlockedStyles.size());
        for (Map.Entry<String, Integer> e : p.unlockedStyles.entrySet()) {
            buf.writeUtf(e.getKey(), 64);
            buf.writeVarInt(e.getValue());
        }
        buf.writeVarInt(p.obsTier);
        buf.writeVarInt(p.armTier);
        buf.writeVarInt(p.conTier);
        buf.writeVarInt(p.skyTier);
        buf.writeBoolean(p.obsActive);
        buf.writeBoolean(p.armActive);
        buf.writeBoolean(p.pvp);
        buf.writeVarLong(p.bounty);
        buf.writeUtf(p.rank, 64);
    }

    private static SyncPlayerDataPayload decode(RegistryFriendlyByteBuf buf) {
        int level = buf.readVarInt();
        long xp = buf.readVarLong();
        long xpNeeded = buf.readVarLong();
        int unspent = buf.readVarInt();
        int melee = buf.readVarInt();
        int defense = buf.readVarInt();
        int sword = buf.readVarInt();
        int ranged = buf.readVarInt();
        int fruit = buf.readVarInt();
        String activeStyle = buf.readUtf(64);
        int activeStyleMastery = buf.readVarInt();
        int styleCount = Math.min(32, buf.readVarInt());
        Map<String, Integer> unlocked = new HashMap<>(styleCount);
        for (int i = 0; i < styleCount; i++) {
            unlocked.put(buf.readUtf(64), buf.readVarInt());
        }
        int obsTier = buf.readVarInt();
        int armTier = buf.readVarInt();
        int conTier = buf.readVarInt();
        int skyTier = buf.readVarInt();
        boolean obsActive = buf.readBoolean();
        boolean armActive = buf.readBoolean();
        boolean pvp = buf.readBoolean();
        long bounty = buf.readVarLong();
        String rank = buf.readUtf(64);
        return new SyncPlayerDataPayload(
                level, xp, xpNeeded, unspent, melee, defense, sword, ranged, fruit,
                activeStyle, activeStyleMastery, unlocked,
                obsTier, armTier, conTier, skyTier, obsActive, armActive,
                pvp, bounty, rank
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

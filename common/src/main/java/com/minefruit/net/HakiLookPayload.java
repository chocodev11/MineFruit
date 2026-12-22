package com.minefruit.net;

import com.minefruit.MineFruit;
import com.minefruit.data.PlayerData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

/** What everybody sees of a player's Ironward Aura, and whether the Farsight Aura makes the eyes glow. */
public record HakiLookPayload(UUID playerId, boolean active, int tier, int color, boolean sensing) implements CustomPacketPayload {
    public static final Type<HakiLookPayload> TYPE = new Type<>(MineFruit.id("haki_look"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HakiLookPayload> CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeUUID(p.playerId);
                        buf.writeBoolean(p.active);
                        buf.writeVarInt(p.tier);
                        buf.writeVarInt(p.color);
                        buf.writeBoolean(p.sensing);
                    },
                    buf -> new HakiLookPayload(buf.readUUID(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean())
            );

    public static HakiLookPayload of(UUID playerId, PlayerData data) {
        return new HakiLookPayload(playerId, data.armActive && data.armTier > 0, data.armTier, data.armColor, data.obsActive && data.obsTier > 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

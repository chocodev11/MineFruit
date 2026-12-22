package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A player has stepped aside with the Farsight Aura. How many dodges are used up, and the ticks until they are back, is only told to that player. */
public record DodgePayload(int playerId, boolean stepped, int used, int refill) implements CustomPacketPayload {
    public static final Type<DodgePayload> TYPE = new Type<>(MineFruit.id("dodge"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DodgePayload> CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeVarInt(p.playerId);
                        buf.writeBoolean(p.stepped);
                        buf.writeVarInt(p.used);
                        buf.writeVarInt(p.refill);
                    },
                    buf -> new DodgePayload(buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

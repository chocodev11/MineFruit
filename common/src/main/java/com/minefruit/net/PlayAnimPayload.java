package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

/** A swing of ticks length, or with 0 a cast pose that brings its own timing. */
public record PlayAnimPayload(UUID playerId, String animName, int ticks) implements CustomPacketPayload {
    public static final Type<PlayAnimPayload> TYPE = new Type<>(MineFruit.id("play_anim"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayAnimPayload> CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeUUID(p.playerId);
                        buf.writeUtf(p.animName, 64);
                        buf.writeVarInt(p.ticks);
                    },
                    buf -> new PlayAnimPayload(buf.readUUID(), buf.readUtf(64), buf.readVarInt())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

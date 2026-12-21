package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Ends a running effect group early, e.g. a projectile that hit something. */
public record FxStopPayload(int group, Vec3 at) implements CustomPacketPayload {
    public static final Type<FxStopPayload> TYPE = new Type<>(MineFruit.id("fx_stop"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FxStopPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.group);
                buf.writeVec3(p.at);
            },
            buf -> new FxStopPayload(buf.readVarInt(), buf.readVec3())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Dash (jump 0) or the n-th jump in the air; course is the heading in degrees. */
public record MovePayload(int jump, float course) implements CustomPacketPayload {
    public static final Type<MovePayload> TYPE = new Type<>(MineFruit.id("move"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MovePayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, MovePayload::jump,
                    ByteBufCodecs.FLOAT, MovePayload::course,
                    MovePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

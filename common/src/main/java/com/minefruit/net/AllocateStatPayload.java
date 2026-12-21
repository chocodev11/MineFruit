package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record AllocateStatPayload(int stat, int amount) implements CustomPacketPayload {
    public static final Type<AllocateStatPayload> TYPE = new Type<>(MineFruit.id("allocate_stat"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AllocateStatPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, AllocateStatPayload::stat,
                    ByteBufCodecs.VAR_INT, AllocateStatPayload::amount,
                    AllocateStatPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

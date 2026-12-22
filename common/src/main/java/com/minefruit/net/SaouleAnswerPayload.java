package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player buys a cup, or wants to hear more. */
public record SaouleAnswerPayload(int entityId, boolean buy) implements CustomPacketPayload {
    public static final Type<SaouleAnswerPayload> TYPE = new Type<>(MineFruit.id("saoule_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SaouleAnswerPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, SaouleAnswerPayload::entityId,
                    ByteBufCodecs.BOOL, SaouleAnswerPayload::buy,
                    SaouleAnswerPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Left click with a fruit, a sword or in beast form; step is the strike of the combo the client already plays. */
public record ClickAttackPayload(int step) implements CustomPacketPayload {
    public static final Type<ClickAttackPayload> TYPE = new Type<>(MineFruit.id("click_attack"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ClickAttackPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ClickAttackPayload::step,
                    ClickAttackPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

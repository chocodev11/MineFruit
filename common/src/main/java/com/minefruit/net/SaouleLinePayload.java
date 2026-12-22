package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What Femme Saoule says, and what the next cup costs this player. */
public record SaouleLinePayload(int entityId, Component line, int price) implements CustomPacketPayload {
    public static final Type<SaouleLinePayload> TYPE = new Type<>(MineFruit.id("saoule_line"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SaouleLinePayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, SaouleLinePayload::entityId,
                    ComponentSerialization.TRUSTED_STREAM_CODEC, SaouleLinePayload::line,
                    ByteBufCodecs.VAR_INT, SaouleLinePayload::price,
                    SaouleLinePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

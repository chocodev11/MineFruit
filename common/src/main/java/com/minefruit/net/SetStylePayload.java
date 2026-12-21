package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SetStylePayload(String styleId) implements CustomPacketPayload {
    public static final Type<SetStylePayload> TYPE = new Type<>(MineFruit.id("set_style"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetStylePayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.stringUtf8(64), SetStylePayload::styleId, SetStylePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

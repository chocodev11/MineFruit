package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record TogglePvpPayload() implements CustomPacketPayload {
    public static final Type<TogglePvpPayload> TYPE = new Type<>(MineFruit.id("toggle_pvp"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TogglePvpPayload> CODEC =
            StreamCodec.unit(new TogglePvpPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

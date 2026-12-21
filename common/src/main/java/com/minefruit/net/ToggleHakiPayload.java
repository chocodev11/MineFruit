package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ToggleHakiPayload(int hakiType) implements CustomPacketPayload {
    public static final Type<ToggleHakiPayload> TYPE = new Type<>(MineFruit.id("toggle_haki"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ToggleHakiPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, ToggleHakiPayload::hakiType, ToggleHakiPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SetHakiColorPayload(int color) implements CustomPacketPayload {
    public static final Type<SetHakiColorPayload> TYPE = new Type<>(MineFruit.id("set_haki_color"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetHakiColorPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SetHakiColorPayload::color, SetHakiColorPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

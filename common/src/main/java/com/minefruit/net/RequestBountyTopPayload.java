package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record RequestBountyTopPayload() implements CustomPacketPayload {
    public static final Type<RequestBountyTopPayload> TYPE = new Type<>(MineFruit.id("request_bounty_top"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RequestBountyTopPayload> CODEC =
            StreamCodec.unit(new RequestBountyTopPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

public record FormPayload(UUID playerId, String formId) implements CustomPacketPayload {
    public static final Type<FormPayload> TYPE = new Type<>(MineFruit.id("form_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FormPayload> CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeUUID(p.playerId);
                        buf.writeUtf(p.formId, 64);
                    },
                    buf -> new FormPayload(buf.readUUID(), buf.readUtf(64))
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

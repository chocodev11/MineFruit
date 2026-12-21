package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SyncCooldownPayload(String sourceId, int slot, int remainingTicks, int totalTicks)
        implements CustomPacketPayload {
    public static final Type<SyncCooldownPayload> TYPE = new Type<>(MineFruit.id("sync_cooldown"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncCooldownPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.stringUtf8(64), SyncCooldownPayload::sourceId,
                    ByteBufCodecs.VAR_INT, SyncCooldownPayload::slot,
                    ByteBufCodecs.VAR_INT, SyncCooldownPayload::remainingTicks,
                    ByteBufCodecs.VAR_INT, SyncCooldownPayload::totalTicks,
                    SyncCooldownPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

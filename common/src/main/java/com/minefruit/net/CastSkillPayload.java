package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record CastSkillPayload(int slot) implements CustomPacketPayload {
    public static final Type<CastSkillPayload> TYPE = new Type<>(MineFruit.id("cast_skill"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CastSkillPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, CastSkillPayload::slot,
                    CastSkillPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

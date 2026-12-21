package com.minefruit.fx;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public final class FxParticleType extends ParticleType<FxParticleOptions> {
    public final FxShape shape;
    private final MapCodec<FxParticleOptions> codec;
    private final StreamCodec<RegistryFriendlyByteBuf, FxParticleOptions> streamCodec;

    public FxParticleType(FxShape shape) {
        super(false);
        this.shape = shape;
        this.codec = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.INT.fieldOf("color").forGetter(FxParticleOptions::color),
                Codec.FLOAT.fieldOf("scale").forGetter(FxParticleOptions::scale)
        ).apply(i, (c, s) -> new FxParticleOptions(this, c, s)));
        this.streamCodec = StreamCodec.composite(
                ByteBufCodecs.INT, FxParticleOptions::color,
                ByteBufCodecs.FLOAT, FxParticleOptions::scale,
                (c, s) -> new FxParticleOptions(this, c, s));
    }

    @Override
    public MapCodec<FxParticleOptions> codec() {
        return codec;
    }

    @Override
    public StreamCodec<? super RegistryFriendlyByteBuf, FxParticleOptions> streamCodec() {
        return streamCodec;
    }
}

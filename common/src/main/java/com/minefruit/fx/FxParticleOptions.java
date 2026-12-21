package com.minefruit.fx;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;

public record FxParticleOptions(FxParticleType type, int color, float scale) implements ParticleOptions {
    @Override
    public ParticleType<?> getType() {
        return type;
    }
}

package com.minefruit.fx;

import com.minefruit.MineFruit;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;

import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class FxParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(MineFruit.MOD_ID, Registries.PARTICLE_TYPE);
    public static final Map<FxShape, RegistrySupplier<FxParticleType>> TYPES = new EnumMap<>(FxShape.class);

    // minefruit:<shape>[#RRGGBB][@scale], e.g. minefruit:ember#FF8A24@1.5
    private static final Pattern NAME = Pattern.compile("^minefruit:([a-z_]+)(?:#([0-9A-Fa-f]{6}))?(?:@([0-9]+(?:\\.[0-9]+)?))?$");

    static {
        for (FxShape shape : FxShape.values()) {
            TYPES.put(shape, PARTICLES.register(shape.id, () -> new FxParticleType(shape)));
        }
    }

    private FxParticles() {
    }

    public static void init() {
        PARTICLES.register();
    }

    /** Returns the tinted custom particle for a skill particle string, or null when the name is not a custom one. */
    public static ParticleOptions parse(String name) {
        Matcher m = NAME.matcher(name);
        if (!m.matches()) {
            return null;
        }
        FxShape shape = FxShape.byId(m.group(1));
        if (shape == null) {
            return null;
        }
        int color = m.group(2) == null ? 0xFFFFFF : Integer.parseInt(m.group(2), 16);
        float scale = m.group(3) == null ? 1.0f : Float.parseFloat(m.group(3));
        return new FxParticleOptions(TYPES.get(shape).get(), color, scale);
    }
}

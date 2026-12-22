package com.minefruit.skill;

import com.minefruit.data.SkillDef;
import com.minefruit.fx.FxParticles;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class CastContext {
    /** A player or a boss. */
    public final LivingEntity caster;
    public final ServerLevel level;
    public final SkillSource source;
    public final int slot;
    public final SkillDef skill;
    public final double statMult;
    /** Players this cast has already hit. */
    final Set<UUID> struck = new HashSet<>();

    public CastContext(LivingEntity caster,
                       ServerLevel level,
                       SkillSource source,
                       int slot,
                       SkillDef skill,
                       double statMult) {
        this.caster = caster;
        this.level = level;
        this.source = source;
        this.slot = slot;
        this.skill = skill;
        this.statMult = statMult;
    }

    public static ParticleOptions resolveParticle(String name) {
        if (name != null && !name.isEmpty()) {
            ParticleOptions custom = FxParticles.parse(name);
            if (custom != null) {
                return custom;
            }
            ResourceLocation id = name.contains(":")
                    ? ResourceLocation.tryParse(name)
                    : ResourceLocation.withDefaultNamespace(name);
            if (id != null && BuiltInRegistries.PARTICLE_TYPE.containsKey(id)) {
                Object type = BuiltInRegistries.PARTICLE_TYPE.get(id);
                if (type instanceof ParticleOptions opts) {
                    return opts;
                }
            }
        }
        return ParticleTypes.CRIT;
    }
}

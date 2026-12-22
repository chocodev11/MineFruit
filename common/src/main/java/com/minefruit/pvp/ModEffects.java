package com.minefruit.pvp;

import com.minefruit.MineFruit;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(MineFruit.MOD_ID, Registries.MOB_EFFECT);

    /** No walking, jumping, dashing or fighting; the client of the player holds the keys back. */
    private static final RegistrySupplier<MobEffect> STUN = EFFECTS.register(
            "stun",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0xFFD75E) {
            }
    );

    /** Sinks in water and cannot swim, see SeaCurse. */
    private static final RegistrySupplier<MobEffect> SEA_CURSE = EFFECTS.register(
            "sea_curse",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0x226CBE) {
            }
    );

    private ModEffects() {
    }

    public static void init() {
        EFFECTS.register();
    }

    /** Entities keep their effects under the holder of the registry, which is not the supplier. */
    public static Holder<MobEffect> stun() {
        return BuiltInRegistries.MOB_EFFECT.wrapAsHolder(STUN.get());
    }

    public static Holder<MobEffect> seaCurse() {
        return BuiltInRegistries.MOB_EFFECT.wrapAsHolder(SEA_CURSE.get());
    }
}

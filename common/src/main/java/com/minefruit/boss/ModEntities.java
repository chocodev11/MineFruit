package com.minefruit.boss;

import com.minefruit.MineFruit;
import com.minefruit.saoule.FemmeSaouleEntity;
import dev.architectury.registry.level.entity.EntityAttributeRegistry;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(MineFruit.MOD_ID, Registries.ENTITY_TYPE);

    public static final RegistrySupplier<EntityType<BloxBossEntity>> BLOX_BOSS = ENTITIES.register(
            "blox_boss",
            () -> EntityType.Builder.of(BloxBossEntity::new, MobCategory.MONSTER)
                    .sized(0.95f, 2.2f)
                    .build("blox_boss")
    );

    public static final RegistrySupplier<EntityType<FemmeSaouleEntity>> FEMME_SAOULE = ENTITIES.register(
            "femme_saoule",
            () -> EntityType.Builder.of(FemmeSaouleEntity::new, MobCategory.MISC)
                    .sized(0.8f, 2.1f)
                    .fireImmune()
                    .clientTrackingRange(4)
                    .updateInterval(Integer.MAX_VALUE)
                    .build("femme_saoule")
    );

    private ModEntities() {
    }

    public static void init() {
        ENTITIES.register();
        EntityAttributeRegistry.register(BLOX_BOSS, BloxBossEntity::createAttributes);
    }
}

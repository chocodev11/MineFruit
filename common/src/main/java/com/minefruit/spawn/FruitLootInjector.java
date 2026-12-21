package com.minefruit.spawn;

import com.minefruit.MineFruit;
import dev.architectury.event.events.common.LootEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;

import java.util.Set;

/** Adds the loot table minefruit:chests/X to the vanilla chest X; what is inside comes from tools/sources.py. */
public final class FruitLootInjector {
    public static final Set<String> CHESTS = Set.of(
            "abandoned_mineshaft",
            "ancient_city",
            "bastion_other",
            "bastion_treasure",
            "buried_treasure",
            "desert_pyramid",
            "end_city_treasure",
            "igloo_chest",
            "jungle_temple",
            "nether_bridge",
            "pillager_outpost",
            "ruined_portal",
            "shipwreck_supply",
            "shipwreck_treasure",
            "simple_dungeon",
            "stronghold_corridor",
            "stronghold_crossing",
            "stronghold_library",
            "trial_chambers/reward",
            "trial_chambers/reward_ominous",
            "underwater_ruin_big",
            "underwater_ruin_small",
            "village/village_armorer",
            "village/village_cartographer",
            "village/village_fisher",
            "village/village_weaponsmith",
            "woodland_mansion"
    );

    private FruitLootInjector() {
    }

    public static void init() {
        LootEvent.MODIFY_LOOT_TABLE.register((key, context, builtin) -> {
            ResourceLocation id = key.location();
            if (!builtin || !id.getNamespace().equals("minecraft") || !id.getPath().startsWith("chests/")
                    || !CHESTS.contains(id.getPath().substring("chests/".length()))) {
                return;
            }
            context.addPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(ResourceKey.create(
                    Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(MineFruit.MOD_ID, id.getPath())))));
        });
    }
}

package com.minefruit.trade;

import com.minefruit.fruit.FruitId;
import com.minefruit.fruit.ModItems;
import com.minefruit.style.StyleId;
import com.minefruit.sword.BloxSword;
import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.InteractionEvent;
import dev.architectury.event.events.common.LifecycleEvent;
import dev.architectury.registry.level.entity.trade.TradeRegistry;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.Optional;
import java.util.function.Supplier;

public final class ModTrades {
    private ModTrades() {
    }

    public static void init() {
        // Register after registries finish populating (NeoForge constructs mods before RegisterEvent).
        LifecycleEvent.SETUP.register(ModTrades::registerTrades);

        // Guarantee every Wandering Trader encountered carries the Fruit Gacha trades.
        InteractionEvent.INTERACT_ENTITY.register((player, entity, hand) -> {
            if (!entity.level().isClientSide() && entity instanceof WanderingTrader trader) {
                ensureGachaOffers(trader);
            }
            return EventResult.pass();
        });
    }

    private static VillagerTrades.ItemListing offer(Supplier<MerchantOffer> factory) {
        return (entity, random) -> factory.get();
    }

    private static MerchantOffer mysteryFruit() {
        return new MerchantOffer(
                new ItemCost(Items.EMERALD, 24),
                Optional.empty(),
                new ItemStack(ModItems.MYSTERY_FRUIT.get()),
                3, 10, 0.05f
        );
    }

    private static MerchantOffer rareMysteryFruit() {
        return new MerchantOffer(
                new ItemCost(Items.EMERALD, 32),
                Optional.of(new ItemCost(Items.DIAMOND, 4)),
                new ItemStack(ModItems.RARE_MYSTERY_FRUIT.get()),
                1, 20, 0.05f
        );
    }

    private static void registerTrades() {
        TradeRegistry.registerTradeForWanderingTrader(false,
                offer(ModTrades::mysteryFruit)
        );
        TradeRegistry.registerTradeForWanderingTrader(true,
                offer(ModTrades::rareMysteryFruit)
        );

        // Villagers trade low-tier starter fruits ("trai dom") and recycle duplicates.
        TradeRegistry.registerVillagerTrade(VillagerProfession.FARMER, 1,
                offer(() -> new MerchantOffer(
                        new ItemCost(Items.EMERALD, 8),
                        Optional.empty(),
                        new ItemStack(ModItems.getFruitItem(FruitId.ROCKET)),
                        3, 4, 0.05f
                )),
                offer(() -> new MerchantOffer(
                        new ItemCost(Items.EMERALD, 8),
                        Optional.empty(),
                        new ItemStack(ModItems.getFruitItem(FruitId.SPIN)),
                        3, 4, 0.05f
                ))
        );

        TradeRegistry.registerVillagerTrade(VillagerProfession.FARMER, 2,
                offer(() -> new MerchantOffer(
                        new ItemCost(Items.EMERALD, 12),
                        Optional.empty(),
                        new ItemStack(ModItems.getFruitItem(FruitId.BOMB)),
                        2, 6, 0.05f
                ))
        );

        TradeRegistry.registerVillagerTrade(VillagerProfession.CLERIC, 2,
                offer(() -> new MerchantOffer(
                        new ItemCost(ModItems.getFruitItem(FruitId.ROCKET), 1),
                        Optional.empty(),
                        new ItemStack(Items.EMERALD, 3),
                        6, 4, 0.05f
                )),
                offer(() -> new MerchantOffer(
                        new ItemCost(ModItems.getFruitItem(FruitId.SPIN), 1),
                        Optional.empty(),
                        new ItemStack(Items.EMERALD, 3),
                        6, 4, 0.05f
                )),
                offer(() -> new MerchantOffer(
                        new ItemCost(ModItems.getFruitItem(FruitId.BOMB), 1),
                        Optional.empty(),
                        new ItemStack(Items.EMERALD, 4),
                        6, 5, 0.05f
                ))
        );

        TradeRegistry.registerVillagerTrade(VillagerProfession.CLERIC, 3,
                offer(() -> new MerchantOffer(
                        new ItemCost(Items.EMERALD, 24),
                        Optional.empty(),
                        new ItemStack(ModItems.getFruitItem(FruitId.FLAME)),
                        2, 10, 0.05f
                )),
                offer(() -> new MerchantOffer(
                        new ItemCost(Items.EMERALD, 24),
                        Optional.empty(),
                        new ItemStack(ModItems.getFruitItem(FruitId.ICE)),
                        2, 10, 0.05f
                ))
        );

        TradeRegistry.registerVillagerTrade(VillagerProfession.CLERIC, 4,
                offer(() -> new MerchantOffer(
                        new ItemCost(Items.EMERALD, 12),
                        Optional.empty(),
                        new ItemStack(ModItems.FRAGMENT.get()),
                        6, 15, 0.05f
                ))
        );

        // Craftsmen sell what belongs to their work; sea arts and pirate blades come from fishermen.
        TradeRegistry.registerVillagerTrade(VillagerProfession.WEAPONSMITH, 3,
                offer(() -> new MerchantOffer(
                        new ItemCost(Items.EMERALD, 20),
                        Optional.empty(),
                        new ItemStack(ModItems.getSwordItem(BloxSword.KATANA)),
                        2, 10, 0.05f
                ))
        );
        TradeRegistry.registerVillagerTrade(VillagerProfession.FISHERMAN, 4,
                offer(() -> new MerchantOffer(
                        new ItemCost(Items.EMERALD, 24),
                        Optional.empty(),
                        new ItemStack(ModItems.getSwordItem(BloxSword.CUTLASS)),
                        2, 15, 0.05f
                ))
        );
        TradeRegistry.registerVillagerTrade(VillagerProfession.FISHERMAN, 5,
                offer(() -> new MerchantOffer(
                        new ItemCost(Items.EMERALD, 40),
                        Optional.of(new ItemCost(Items.NAUTILUS_SHELL)),
                        new ItemStack(ModItems.SCROLLS.get(StyleId.WATER_KUNG_FU).get()),
                        1, 30, 0.05f
                ))
        );
        TradeRegistry.registerVillagerTrade(VillagerProfession.CARTOGRAPHER, 5,
                offer(() -> new MerchantOffer(
                        new ItemCost(Items.EMERALD, 40),
                        Optional.of(new ItemCost(Items.SPYGLASS)),
                        new ItemStack(ModItems.OBSERVATION_MANUAL.get()),
                        1, 30, 0.05f
                ))
        );
        TradeRegistry.registerVillagerTrade(VillagerProfession.FLETCHER, 5,
                offer(() -> new MerchantOffer(
                        new ItemCost(Items.EMERALD, 40),
                        Optional.of(new ItemCost(Items.RABBIT_FOOT)),
                        new ItemStack(ModItems.SKYJUMP_MANUAL.get()),
                        1, 30, 0.05f
                ))
        );
        TradeRegistry.registerVillagerTrade(VillagerProfession.ARMORER, 5,
                offer(() -> new MerchantOffer(
                        new ItemCost(Items.EMERALD, 48),
                        Optional.of(new ItemCost(Items.DIAMOND, 4)),
                        new ItemStack(ModItems.ARMAMENT_MANUAL.get()),
                        1, 30, 0.05f
                ))
        );
    }

    private static void ensureGachaOffers(WanderingTrader trader) {
        MerchantOffers offers = trader.getOffers();
        boolean hasStandard = false;
        boolean hasRare = false;
        for (MerchantOffer offer : offers) {
            ItemStack result = offer.getResult();
            if (result.is(ModItems.MYSTERY_FRUIT.get())) {
                hasStandard = true;
            } else if (result.is(ModItems.RARE_MYSTERY_FRUIT.get())) {
                hasRare = true;
            }
        }
        if (!hasStandard) {
            offers.add(mysteryFruit());
        }
        if (!hasRare) {
            offers.add(rareMysteryFruit());
        }
    }
}

package com.minefruit.fruit;

import com.minefruit.MineFruit;
import com.minefruit.block.ModBlocks;
import com.minefruit.boss.BossEggItem;
import com.minefruit.boss.BossId;
import com.minefruit.haki.HakiUnlockItem;
import com.minefruit.saoule.OblivionWineItem;
import com.minefruit.style.StyleId;
import com.minefruit.style.StyleScrollItem;
import com.minefruit.sword.BloxSword;
import com.minefruit.sword.BloxSwordItem;
import dev.architectury.registry.CreativeTabRegistry;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.Map;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(MineFruit.MOD_ID, Registries.ITEM);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(MineFruit.MOD_ID, Registries.CREATIVE_MODE_TAB);

    public static final Map<FruitId, RegistrySupplier<FruitItem>> FRUITS = new EnumMap<>(FruitId.class);
    public static final Map<BloxSword, RegistrySupplier<BloxSwordItem>> SWORDS = new EnumMap<>(BloxSword.class);
    public static final Map<StyleId, RegistrySupplier<StyleScrollItem>> SCROLLS = new EnumMap<>(StyleId.class);
    public static final Map<BossId, RegistrySupplier<BossEggItem>> BOSS_EGGS = new EnumMap<>(BossId.class);

    static {
        for (FruitId fruit : FruitId.values()) {
            FRUITS.put(fruit, ITEMS.register(
                    fruit.itemRegistryName(),
                    () -> new FruitItem(fruit, new Item.Properties())
            ));
        }
        for (BloxSword sword : BloxSword.values()) {
            SWORDS.put(sword, ITEMS.register(
                    sword.id,
                    () -> new BloxSwordItem(sword, new Item.Properties())
            ));
        }
        for (StyleId style : StyleId.ALL) {
            if (style.needsScroll) {
                SCROLLS.put(style, ITEMS.register(
                        style.scrollItemName(),
                        () -> new StyleScrollItem(style.id, new Item.Properties())
                ));
            }
        }
        for (BossId boss : BossId.ALL) {
            BOSS_EGGS.put(boss, ITEMS.register(
                    boss.eggItemName(),
                    () -> new BossEggItem(boss, new Item.Properties())
            ));
        }
    }

    public static final RegistrySupplier<MysteryFruitItem> MYSTERY_FRUIT = ITEMS.register(
            "mystery_fruit", () -> new MysteryFruitItem(false, new Item.Properties()));
    public static final RegistrySupplier<MysteryFruitItem> RARE_MYSTERY_FRUIT = ITEMS.register(
            "rare_mystery_fruit", () -> new MysteryFruitItem(true, new Item.Properties()));

    public static final RegistrySupplier<Item> FRAGMENT = ITEMS.register(
            "fragment", () -> new Item(new Item.Properties().stacksTo(64)));
    public static final RegistrySupplier<BlockItem> AWAKENING_ALTAR_ITEM = ITEMS.register(
            "awakening_altar", () -> new BlockItem(ModBlocks.AWAKENING_ALTAR.get(), new Item.Properties()));

    public static final RegistrySupplier<HakiUnlockItem> OBSERVATION_MANUAL = ITEMS.register(
            "observation_manual", () -> new HakiUnlockItem(HakiUnlockItem.TYPE_OBS, new Item.Properties()));
    public static final RegistrySupplier<HakiUnlockItem> ARMAMENT_MANUAL = ITEMS.register(
            "armament_manual", () -> new HakiUnlockItem(HakiUnlockItem.TYPE_ARM, new Item.Properties()));
    public static final RegistrySupplier<HakiUnlockItem> CONQUEROR_CREST = ITEMS.register(
            "conqueror_crest", () -> new HakiUnlockItem(HakiUnlockItem.TYPE_CON, new Item.Properties()));

    public static final RegistrySupplier<HakiUnlockItem> SKYJUMP_MANUAL = ITEMS.register(
            "skyjump_manual", () -> new HakiUnlockItem(HakiUnlockItem.TYPE_SKY, new Item.Properties()));

    public static final RegistrySupplier<OblivionWineItem> OBLIVION_WINE = ITEMS.register(
            "oblivion_wine", () -> new OblivionWineItem(new Item.Properties()));

    public static final RegistrySupplier<CreativeModeTab> MINEFRUIT_TAB = TABS.register(
            "minefruit_tab",
            () -> CreativeTabRegistry.create(builder -> {
                builder.title(Component.translatable("itemGroup.minefruit"));
                builder.icon(() -> new ItemStack(FRUITS.get(FruitId.DRAGON).get()));
                builder.displayItems((params, output) -> {
                    output.accept(MYSTERY_FRUIT.get());
                    output.accept(RARE_MYSTERY_FRUIT.get());
                    output.accept(FRAGMENT.get());
                    output.accept(AWAKENING_ALTAR_ITEM.get());
                    output.accept(OBSERVATION_MANUAL.get());
                    output.accept(ARMAMENT_MANUAL.get());
                    output.accept(CONQUEROR_CREST.get());
                    output.accept(SKYJUMP_MANUAL.get());
                    output.accept(OBLIVION_WINE.get());
                    for (FruitId fruit : FruitId.values()) {
                        output.accept(FRUITS.get(fruit).get());
                    }
                    for (BloxSword sword : BloxSword.values()) {
                        output.accept(SWORDS.get(sword).get());
                    }
                    for (RegistrySupplier<StyleScrollItem> scroll : SCROLLS.values()) {
                        output.accept(scroll.get());
                    }
                    for (RegistrySupplier<BossEggItem> egg : BOSS_EGGS.values()) {
                        output.accept(egg.get());
                    }
                });
            })
    );

    private ModItems() {
    }

    public static FruitItem getFruitItem(FruitId id) {
        return FRUITS.get(id).get();
    }

    public static BloxSwordItem getSwordItem(BloxSword id) {
        return SWORDS.get(id).get();
    }

    public static void init() {
        ITEMS.register();
        TABS.register();
    }
}

package com.minefruit.client.render;

import com.minefruit.boss.BossEggItem;
import com.minefruit.fruit.FruitItem;
import com.minefruit.fruit.MysteryFruitItem;
import com.minefruit.style.StyleScrollItem;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

/** Fruits, scrolls and boss eggs are flat pictures in the inventory and sculptures in the world. */
public final class HeldModel {
    private static final ItemStack HELD = new ItemStack(Items.STICK);

    static {
        HELD.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(1));
    }

    private HeldModel() {
    }

    /** The sculpture is an override of the flat model, so the game loads it by itself. */
    public static BakedModel pick(ItemStack stack, ItemDisplayContext context, BakedModel flat) {
        return context != ItemDisplayContext.GUI && isSculpted(stack.getItem()) ? flat.getOverrides().resolve(flat, HELD, null, null, 0) : flat;
    }

    private static boolean isSculpted(Item item) {
        return item instanceof FruitItem || item instanceof MysteryFruitItem || item instanceof StyleScrollItem || item instanceof BossEggItem;
    }
}

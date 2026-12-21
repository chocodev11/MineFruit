package com.minefruit.client.render;

import com.minefruit.sword.BloxSwordItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

import java.util.HashMap;
import java.util.Map;

/** Twin and triple swords are one item; in the hands each blade is drawn on its own. */
public final class MultiBlade {
    private static final Map<Item, ItemStack[]> STACKS = new HashMap<>();

    private MultiBlade() {
    }

    public static int blades(ItemStack stack) {
        return stack.getItem() instanceof BloxSwordItem sword ? sword.getSword().blades : 1;
    }

    /** The free hand holds the second blade of the set in the main hand. */
    public static boolean fillsOffHand(LivingEntity entity) {
        return blades(entity.getMainHandItem()) > 1 && entity.getOffhandItem().isEmpty();
    }

    /** What the off hand shows; held is the stack that vanilla or another mod wants to draw there. */
    public static ItemStack inOffHand(LivingEntity entity, ItemStack held) {
        return held.isEmpty() && fillsOffHand(entity) ? entity.getMainHandItem() : held;
    }

    public static ItemStack inHand(LivingEntity entity, ItemStack stack, boolean leftArm) {
        int blades = blades(stack);
        if (blades == 1) {
            return stack;
        }
        boolean main = leftArm == (entity.getMainArm() == HumanoidArm.LEFT);
        return single(stack, main ? 1 : blades);
    }

    /** Stand-in stack that shows only one blade, counted from 1. */
    public static ItemStack single(ItemStack stack, int blade) {
        ItemStack[] shown = STACKS.computeIfAbsent(stack.getItem(), item -> new ItemStack[8]);
        int slot = blade * 2 + (stack.hasFoil() ? 1 : 0);
        if (shown[slot] == null) {
            shown[slot] = new ItemStack(stack.getItem());
            shown[slot].set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(blade));
            shown[slot].set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, stack.hasFoil());
        }
        return shown[slot];
    }
}

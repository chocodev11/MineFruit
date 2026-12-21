package com.minefruit.sword;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

public final class BloxSwordTag {
    private BloxSwordTag() {
    }

    public static boolean isSword(ItemStack stack) {
        return stack.getItem() instanceof SwordItem;
    }
}

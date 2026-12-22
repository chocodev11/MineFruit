package com.minefruit.fruit;

import com.minefruit.data.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class FruitItem extends Item {
    private final FruitId fruitId;

    public FruitItem(FruitId fruitId, Properties properties) {
        super(properties.stacksTo(1)
                .component(ModComponents.MASTERY.get(), 0)
                .component(ModComponents.AWAKENED.get(), false));
        this.fruitId = fruitId;
    }

    public FruitId getFruitId() {
        return fruitId;
    }

    public static int getMastery(ItemStack stack) {
        Integer value = stack.get(ModComponents.MASTERY.get());
        return value == null ? 0 : Math.max(0, value);
    }

    public static void addMastery(ItemStack stack, int delta) {
        if (delta <= 0) {
            return;
        }
        int next = Math.min(600, getMastery(stack) + delta);
        stack.set(ModComponents.MASTERY.get(), next);
    }

    public static boolean isAwakened(ItemStack stack) {
        Boolean value = stack.get(ModComponents.AWAKENED.get());
        return Boolean.TRUE.equals(value);
    }

    @Override
    public Component getName(ItemStack stack) {
        return super.getName(stack).copy().withStyle(fruitId.rarity.color);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(
                "tooltip.minefruit.rarity",
                Component.translatable("rarity.minefruit." + fruitId.rarity.name().toLowerCase())
                        .withStyle(fruitId.rarity.color)
        ).withStyle(ChatFormatting.GRAY));
        if (fruitId.logia) {
            tooltip.add(Component.translatable("tooltip.minefruit.logia").withStyle(ChatFormatting.AQUA));
        }
        Component trait = FruitTrait.describe(stack);
        if (trait != null) {
            tooltip.add(trait.copy().withStyle(ChatFormatting.GREEN));
        }
        tooltip.add(Component.translatable("tooltip.minefruit.sea_curse").withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.translatable("tooltip.minefruit.mastery", getMastery(stack))
                .withStyle(ChatFormatting.YELLOW));
        if (isAwakened(stack)) {
            tooltip.add(Component.translatable("tooltip.minefruit.awakened").withStyle(ChatFormatting.GOLD));
        }
        tooltip.add(controls(5));
    }

    /** How to fight with a fruit or a sword, with the keys the player has set. */
    public static Component controls(int skills) {
        MutableComponent keys = Component.keybind("key.minefruit.skill_0");
        for (int i = 1; i < skills; i++) {
            keys.append("/").append(Component.keybind("key.minefruit.skill_" + i));
        }
        return Component.translatable("tooltip.minefruit.controls", keys).withStyle(ChatFormatting.DARK_GRAY);
    }
}

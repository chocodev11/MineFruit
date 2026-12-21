package com.minefruit.sword;

import com.minefruit.data.ModComponents;
import com.minefruit.fruit.FruitItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class BloxSwordItem extends SwordItem {
    private final BloxSword sword;

    public BloxSwordItem(BloxSword sword, Properties properties) {
        super(
                Tiers.NETHERITE,
                properties.attributes(SwordItem.createAttributes(Tiers.NETHERITE, Math.round(sword.damage - 5.0f), sword.speed))
                        .stacksTo(1)
                        .durability(0)
                        .component(ModComponents.MASTERY.get(), 0)
                        .component(ModComponents.AWAKENED.get(), false)
        );
        this.sword = sword;
    }

    public BloxSword getSword() {
        return sword;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return false;
    }

    @Override
    public Component getName(ItemStack stack) {
        return super.getName(stack).copy().withStyle(sword.hasUltimate ? ChatFormatting.GOLD : ChatFormatting.AQUA);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Integer mastery = stack.get(ModComponents.MASTERY.get());
        tooltip.add(Component.translatable("tooltip.minefruit.mastery", mastery == null ? 0 : mastery)
                .withStyle(ChatFormatting.YELLOW));
        tooltip.add(FruitItem.controls(sword.hasUltimate ? 3 : 2));
    }
}

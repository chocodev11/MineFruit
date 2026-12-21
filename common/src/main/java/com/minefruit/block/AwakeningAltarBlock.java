package com.minefruit.block;

import com.minefruit.data.DefinitionRegistry;
import com.minefruit.data.FruitDef;
import com.minefruit.data.ModComponents;
import com.minefruit.fruit.FruitItem;
import com.minefruit.fruit.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class AwakeningAltarBlock extends Block {
    public AwakeningAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
            return ItemInteractionResult.SUCCESS;
        }
        if (!(stack.getItem() instanceof FruitItem fruitItem)) {
            player.displayClientMessage(Component.translatable("message.minefruit.awaken_hold_fruit")
                    .withStyle(ChatFormatting.YELLOW), true);
            return ItemInteractionResult.CONSUME;
        }
        if (FruitItem.isAwakened(stack)) {
            player.displayClientMessage(Component.translatable("message.minefruit.awaken_already")
                    .withStyle(ChatFormatting.GRAY), true);
            return ItemInteractionResult.CONSUME;
        }
        FruitDef def = DefinitionRegistry.getFruit(fruitItem.getFruitId().id);
        if (def == null || !def.awakenable()) {
            player.displayClientMessage(Component.translatable("message.minefruit.awaken_not_supported")
                    .withStyle(ChatFormatting.RED), true);
            return ItemInteractionResult.CONSUME;
        }

        int cost = Math.max(1, def.awakenCostFragments());
        Item fragmentItem = ModItems.FRAGMENT.get();
        int available = countItem(player, fragmentItem);
        if (!player.getAbilities().instabuild && available < cost) {
            player.displayClientMessage(Component.translatable("message.minefruit.awaken_need_fragments", cost, available)
                    .withStyle(ChatFormatting.RED), true);
            return ItemInteractionResult.CONSUME;
        }

        if (!player.getAbilities().instabuild) {
            consumeItem(player, fragmentItem, cost);
        }
        stack.set(ModComponents.AWAKENED.get(), true);
        serverLevel.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 40, 0.5, 0.6, 0.5, 0.2);
        serverLevel.playSound(null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.7f, 1.3f);
        player.sendSystemMessage(Component.translatable("message.minefruit.awaken_success", stack.getHoverName())
                .withStyle(ChatFormatting.GOLD));
        return ItemInteractionResult.SUCCESS;
    }

    private static int countItem(Player player, Item item) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(item)) {
                total += s.getCount();
            }
        }
        return total;
    }

    private static void consumeItem(Player player, Item item, int amount) {
        int left = amount;
        for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(item)) {
                int take = Math.min(left, s.getCount());
                s.shrink(take);
                left -= take;
            }
        }
    }
}

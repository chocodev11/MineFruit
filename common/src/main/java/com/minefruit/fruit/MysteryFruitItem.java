package com.minefruit.fruit;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class MysteryFruitItem extends Item {
    private final boolean rarePlus;

    public MysteryFruitItem(boolean rarePlus, Properties properties) {
        super(properties.stacksTo(16));
        this.rarePlus = rarePlus;
    }

    @Override
    public Component getName(ItemStack stack) {
        return super.getName(stack).copy().withStyle(rarePlus ? ChatFormatting.AQUA : ChatFormatting.LIGHT_PURPLE);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(
                rarePlus ? "tooltip.minefruit.gacha_rare" : "tooltip.minefruit.gacha"
        ).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.minefruit.gacha_use").withStyle(ChatFormatting.YELLOW));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }

        FruitId rolled = FruitRarity.pickWeighted(serverLevel.getRandom(), rarePlus);
        ItemStack reward = new ItemStack(ModItems.getFruitItem(rolled));
        stack.shrink(1);

        if (!serverPlayer.getInventory().add(reward)) {
            serverPlayer.drop(reward, false);
        }

        boolean highTier = rolled.rarity == FruitRarity.LEGENDARY || rolled.rarity == FruitRarity.MYTHICAL;
        serverLevel.sendParticles(
                highTier ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.FIREWORK,
                serverPlayer.getX(), serverPlayer.getY() + 1.1, serverPlayer.getZ(),
                highTier ? 40 : 20, 0.5, 0.5, 0.5, 0.15
        );
        serverLevel.playSound(
                null,
                serverPlayer.blockPosition(),
                highTier ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS,
                0.9f,
                highTier ? 1.0f : 1.25f
        );

        serverPlayer.sendSystemMessage(Component.translatable("message.minefruit.gacha_rolled", reward.getHoverName())
                .withStyle(ChatFormatting.GOLD));
        if (highTier && serverLevel.getServer() != null) {
            serverLevel.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable(
                            "message.minefruit.gacha_broadcast",
                            serverPlayer.getDisplayName(),
                            reward.getHoverName()
                    ).withStyle(ChatFormatting.GOLD),
                    false
            );
        }

        return InteractionResultHolder.consume(stack);
    }
}

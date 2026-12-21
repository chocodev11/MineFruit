package com.minefruit.haki;

import com.minefruit.data.BloxSavedData;
import com.minefruit.data.PlayerData;
import com.minefruit.net.ModNetworking;
import com.minefruit.skill.Mobility;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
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

public class HakiUnlockItem extends Item {
    public static final int TYPE_OBS = 0;
    public static final int TYPE_ARM = 1;
    public static final int TYPE_CON = 2;
    public static final int TYPE_SKY = 3;

    private final int hakiType;

    public HakiUnlockItem(int hakiType, Properties properties) {
        super(properties.stacksTo(1));
        this.hakiType = hakiType;
    }

    @Override
    public Component getName(ItemStack stack) {
        ChatFormatting color = switch (hakiType) {
            case TYPE_OBS -> ChatFormatting.AQUA;
            case TYPE_ARM -> ChatFormatting.DARK_PURPLE;
            case TYPE_SKY -> ChatFormatting.WHITE;
            default -> ChatFormatting.RED;
        };
        return super.getName(stack).copy().withStyle(color);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.minefruit.haki_unlock_" + hakiType).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.minefruit.scroll_use").withStyle(ChatFormatting.YELLOW));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        MinecraftServer server = serverPlayer.getServer();
        if (server == null) {
            return InteractionResultHolder.fail(stack);
        }
        BloxSavedData saved = BloxSavedData.get(server);
        PlayerData data = saved.getOrCreate(serverPlayer.getUUID());
        boolean unlocked = HakiManager.unlock(data, hakiType);
        if (!unlocked) {
            serverPlayer.sendSystemMessage(Component.translatable("message.minefruit.haki_already_max").withStyle(ChatFormatting.YELLOW));
            return InteractionResultHolder.fail(stack);
        }
        saved.markChanged();
        ModNetworking.syncPlayerData(serverPlayer, data);
        if (!serverPlayer.getAbilities().instabuild) {
            stack.shrink(1);
        }
        level.playSound(null, serverPlayer.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9f, 1.2f);
        serverPlayer.sendSystemMessage(Component.translatable("message.minefruit.haki_unlocked_" + hakiType, Mobility.airJumps(data.skyTier))
                .withStyle(ChatFormatting.GOLD));
        return InteractionResultHolder.consume(stack);
    }
}

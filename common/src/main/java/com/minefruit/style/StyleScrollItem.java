package com.minefruit.style;

import com.minefruit.data.BloxSavedData;
import com.minefruit.data.DefinitionRegistry;
import com.minefruit.data.PlayerData;
import com.minefruit.data.StyleDef;
import com.minefruit.net.ModNetworking;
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

public class StyleScrollItem extends Item {
    private final String styleId;

    public StyleScrollItem(String styleId, Properties properties) {
        super(properties.stacksTo(1));
        this.styleId = styleId;
    }

    @Override
    public Component getName(ItemStack stack) {
        return super.getName(stack).copy().withStyle(ChatFormatting.GOLD);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        StyleDef def = DefinitionRegistry.getStyle(styleId);
        if (def != null && !def.prereqs().isEmpty()) {
            for (StyleDef.Prereq pre : def.prereqs()) {
                tooltip.add(Component.translatable("tooltip.minefruit.prereq", Component.translatable("style.minefruit." + pre.style()), pre.mastery())
                        .withStyle(ChatFormatting.GRAY));
            }
        }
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
        if (StyleManager.unlockWithPrereqs(serverPlayer, data, styleId)) {
            saved.markChanged();
            ModNetworking.syncPlayerData(serverPlayer, data);
            if (!serverPlayer.getAbilities().instabuild) {
                stack.shrink(1);
            }
            level.playSound(null, serverPlayer.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1.1f);
            return InteractionResultHolder.consume(stack);
        }
        return InteractionResultHolder.fail(stack);
    }
}

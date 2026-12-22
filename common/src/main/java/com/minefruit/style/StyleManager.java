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

public final class StyleManager {
    private StyleManager() {
    }

    public static boolean meetsPrereqs(PlayerData data, StyleDef def) {
        for (StyleDef.Prereq pre : def.prereqs()) {
            if (!data.hasStyle(pre.style()) || data.getStyleMastery(pre.style()) < pre.mastery()) {
                return false;
            }
        }
        return true;
    }

    public static boolean unlockWithPrereqs(ServerPlayer player, PlayerData data, String styleId) {
        StyleDef def = DefinitionRegistry.getStyle(styleId);
        if (def == null) {
            return false;
        }
        Component name = Component.translatable("style.minefruit." + styleId);
        if (data.hasStyle(styleId)) {
            player.sendSystemMessage(Component.translatable("message.minefruit.style_owned", name)
                    .withStyle(ChatFormatting.YELLOW));
            return false;
        }
        if (!meetsPrereqs(data, def)) {
            player.sendSystemMessage(Component.translatable("message.minefruit.style_prereq_fail", name)
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        data.styles.put(styleId, 0);
        data.activeStyle = styleId;
        data.markDirty();
        player.sendSystemMessage(Component.translatable("message.minefruit.style_unlocked", name)
                .withStyle(ChatFormatting.GOLD));
        return true;
    }

    public static void handleSetStyle(ServerPlayer player, String styleId) {
        MinecraftServer server = player.getServer();
        if (server == null || styleId == null || styleId.isEmpty()) {
            return;
        }
        BloxSavedData saved = BloxSavedData.get(server);
        PlayerData data = saved.getOrCreate(player.getUUID());
        if (!data.hasStyle(styleId)) {
            player.displayClientMessage(Component.translatable("message.minefruit.style_locked").withStyle(ChatFormatting.RED), true);
            return;
        }
        data.activeStyle = styleId;
        data.markDirty();
        saved.markChanged();
        ModNetworking.syncPlayerData(player, data);
    }
}

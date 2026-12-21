package com.minefruit.mixin;

import com.minefruit.data.BloxSavedData;
import com.minefruit.data.MineFruitConfig;
import com.minefruit.data.PlayerData;
import com.minefruit.level.LevelCurve;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "giveExperiencePoints", at = @At("TAIL"))
    private void minefruit$onGiveExperiencePoints(int points, CallbackInfo ci) {
        if (points <= 0) {
            return;
        }
        Player self = (Player) (Object) this;
        if (!(self instanceof ServerPlayer serverPlayer)) {
            return;
        }
        var server = serverPlayer.getServer();
        if (server == null) {
            return;
        }
        long gain = Math.round(points * Math.max(0.0, MineFruitConfig.get().xpRatio));
        if (gain <= 0L) {
            return;
        }
        BloxSavedData saved = BloxSavedData.get(server);
        PlayerData data = saved.getOrCreate(serverPlayer.getUUID());
        int levelsGained = LevelCurve.addXp(data, gain);
        saved.markChanged();
        if (levelsGained > 0) {
            serverPlayer.displayClientMessage(Component.translatable(
                    "message.minefruit.level_up",
                    data.level,
                    data.unspent
            ).withStyle(ChatFormatting.GOLD), true);
            serverPlayer.level().playSound(
                    null,
                    serverPlayer.blockPosition(),
                    SoundEvents.PLAYER_LEVELUP,
                    SoundSource.PLAYERS,
                    0.8f,
                    1.2f
            );
        }
    }
}

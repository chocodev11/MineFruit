package com.minefruit.data;

import com.minefruit.form.FormManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Everything is unlocked in creative; the real progress is put aside and comes back when the player leaves it. */
public final class CreativeProgress {
    private CreativeProgress() {
    }

    public static void tickServer(MinecraftServer server) {
        BloxSavedData saved = BloxSavedData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PlayerData data = saved.getOrCreate(player.getUUID());
            boolean creative = player.getAbilities().instabuild;
            if (creative == (data.survival != null)) {
                continue;
            }
            if (creative) {
                data.enterCreative();
            } else {
                data.leaveCreative();
                if (FormManager.isTransformed(player.getUUID())) {
                    FormManager.clear(player);
                }
            }
            data.markDirty();
            saved.markChanged();
        }
    }
}

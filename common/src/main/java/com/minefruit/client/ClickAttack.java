package com.minefruit.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.minefruit.MineFruit;
import com.minefruit.client.render.ClientFormCache;
import com.minefruit.client.render.SwingPose;
import com.minefruit.net.ClickAttackPayload;
import com.minefruit.pvp.PvpManager;
import com.minefruit.skill.ClickCombat;
import com.minefruit.sword.BloxSwordItem;
import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Takes the attack key while a fruit, a sword or a beast form fights with its own combo; everything else stays vanilla. */
public final class ClickAttack {
    private static final boolean BETTER_COMBAT = Platform.isModLoaded("bettercombat");    // plays the swords itself, from their weapon_attributes
    private static final int BUFFER_MS = 300;

    /** Stroke and ticks as in clicks.json; 0 ticks follow the attack speed of the weapon. */
    private record Strike(String pose, int ticks) {
    }

    private static Map<String, Strike[]> combos;
    private static String lastSource = "";
    private static int step;
    private static long readyAt;
    private static long pressedAt;

    private ClickAttack() {
    }

    /** A click; returns whether it is ours. */
    public static boolean press(Minecraft mc) {
        String source = source(mc);
        if (source == null) {
            return false;
        }
        pressedAt = Util.getMillis();
        strike(mc.player, source);
        return true;
    }

    /** Every tick, down while the key is held; returns whether vanilla must not mine. */
    public static boolean hold(Minecraft mc, boolean down) {
        String source = source(mc);
        if (source == null) {
            return false;
        }
        mc.gameMode.stopDestroyBlock();
        if (down || Util.getMillis() - pressedAt < BUFFER_MS) {
            strike(mc.player, source);
        }
        return true;
    }

    private static String source(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator() || player.isHandsBusy() || player.isUsingItem() || !NetworkManager.canServerReceive(ClickAttackPayload.TYPE)) {
            return null;
        }
        HitResult aim = mc.hitResult;
        if (aim != null && aim.getType() == HitResult.Type.BLOCK && player.isShiftKeyDown()) {
            return null;                                        // sneaking mines as usual
        }
        if (aim instanceof EntityHitResult hit && !(hit.getEntity() instanceof LivingEntity) && !(hit.getEntity() instanceof EnderDragonPart)) {
            return null;                                        // boats, item frames, end crystals
        }
        MineFruitHud.Source source = MineFruitHud.source(mc);
        if (source == null || source.form().isEmpty() && BETTER_COMBAT && player.getMainHandItem().getItem() instanceof BloxSwordItem) {
            return null;
        }
        if (combos == null) {
            load(mc);
        }
        String id = source.form().isEmpty() ? source.id() : source.id() + "#form";
        return combos.containsKey(id) ? id : null;
    }

    private static void strike(LocalPlayer player, String source) {
        long now = Util.getMillis();
        if (now < readyAt || PvpManager.isStunned(player)) {
            return;
        }
        Strike[] combo = combos.get(source);
        boolean chained = source.equals(lastSource) && now <= readyAt + ClickCombat.COMBO_PAUSE_TICKS * 50L;
        step = chained ? (step + 1) % combo.length : 0;
        lastSource = source;
        pressedAt = 0;
        Strike strike = combo[step];
        int ticks = ClickCombat.length(player, strike.ticks);
        readyAt = Math.max(readyAt, now - 50) + ticks * 50L;    // this runs once per tick, so the part of a tick that was lost is given back
        FollowCamera.face();
        if (ClientFormCache.hasForm(player.getUUID())) {
            ClientFormCache.triggerAnim(player, strike.pose);
        } else {
            SwingPose.start(player, strike.pose, ticks);
        }
        NetworkManager.sendToServer(new ClickAttackPayload(step));
    }

    private static void load(Minecraft mc) {
        combos = new HashMap<>();
        try (var in = mc.getResourceManager().open(MineFruit.id("clicks.json"));
             var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                JsonArray rows = entry.getValue().getAsJsonArray();
                Strike[] combo = new Strike[rows.size()];
                for (int i = 0; i < combo.length; i++) {
                    JsonArray row = rows.get(i).getAsJsonArray();
                    combo[i] = new Strike(row.get(0).getAsString(), row.get(1).getAsInt());
                }
                combos.put(entry.getKey(), combo);
            }
        } catch (IOException | RuntimeException e) {
            MineFruit.LOGGER.warn("Could not read clicks.json, left click stays vanilla", e);
        }
    }
}

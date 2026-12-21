package com.minefruit.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.minefruit.haki.HakiManager;
import com.minefruit.net.CastSkillPayload;
import com.minefruit.net.ToggleHakiPayload;
import dev.architectury.event.EventResult;
import dev.architectury.event.events.client.ClientRawInputEvent;
import dev.architectury.event.events.client.ClientTickEvent;
import dev.architectury.networking.NetworkManager;
import dev.architectury.registry.client.keymappings.KeyMappingRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.function.Predicate;

public final class ModKeybinds {
    public static final String CATEGORY = "key.category.minefruit";

    public static final KeyMapping[] SKILL_KEYS = new KeyMapping[]{
            new KeyMapping("key.minefruit.skill_0", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY),
            new KeyMapping("key.minefruit.skill_1", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY),
            new KeyMapping("key.minefruit.skill_2", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, CATEGORY),
            new KeyMapping("key.minefruit.skill_3", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY),
            new KeyMapping("key.minefruit.skill_4", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY)
    };

    public static final KeyMapping HAKI_ARM = new KeyMapping(
            "key.minefruit.haki_arm", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY
    );
    public static final KeyMapping HAKI_OBS = new KeyMapping(
            "key.minefruit.haki_obs", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY
    );
    public static final KeyMapping HAKI_CON = new KeyMapping(
            "key.minefruit.haki_con", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY
    );
    public static final KeyMapping DASH = new KeyMapping(
            "key.minefruit.dash", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Q, CATEGORY
    );
    public static final KeyMapping OPEN_MENU = new KeyMapping(
            "key.minefruit.open_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY
    );
    public static final KeyMapping CAMERA = new KeyMapping(
            "key.minefruit.camera", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, CATEGORY
    );

    private static final KeyMapping[] ACTIONS = {
            SKILL_KEYS[0], SKILL_KEYS[1], SKILL_KEYS[2], SKILL_KEYS[3], SKILL_KEYS[4], HAKI_ARM, HAKI_OBS, HAKI_CON, DASH, OPEN_MENU
    };

    private ModKeybinds() {
    }

    public static void init() {
        for (KeyMapping mapping : ACTIONS) {
            KeyMappingRegistry.register(mapping);
        }
        KeyMappingRegistry.register(CAMERA);

        ClientRawInputEvent.MOUSE_CLICKED_PRE.register((minecraft, button, action, mods) ->
                take(minecraft, key -> key.matchesMouse(button), action) ? EventResult.interruptFalse() : EventResult.pass());
        ClientRawInputEvent.MOUSE_SCROLLED.register((minecraft, x, y) -> FollowCamera.scroll(minecraft, y));

        ClientTickEvent.CLIENT_POST.register(minecraft -> {
            ClientState.tickCooldowns();
            FollowCamera.tick();
            for (KeyMapping key : ACTIONS) {
                while (key.consumeClick()) {                    // clicked by a controller mod instead of the keyboard
                    use(minecraft, key, true);
                }
            }
        });
    }

    /**
     * Called with every key and mouse button before vanilla and other mods get it. Vanilla hands a key to one mapping only, so a
     * shared key is taken here while it does something for MineFruit, and left to the others when it does not.
     */
    public static boolean take(Minecraft minecraft, Predicate<KeyMapping> pressed, int action) {
        if (action == GLFW.GLFW_RELEASE) {
            if (pressed.test(CAMERA)) {
                CAMERA.setDown(false);
                if (minecraft.screen == null) {
                    FollowCamera.lockKey(false);
                }
            }
            return false;
        }
        boolean press = action == GLFW.GLFW_PRESS;
        boolean taken = false;
        for (KeyMapping key : ACTIONS) {
            taken |= pressed.test(key) && use(minecraft, key, press);
        }
        if (pressed.test(CAMERA) && usable(minecraft) && FollowCamera.enabled()) {
            taken = true;
            if (press) {
                CAMERA.setDown(true);
                FollowCamera.lockKey(true);
            }
        }
        return taken;
    }

    /** F3 shortcuts stay vanilla, and a server without the mod does not know the packets. */
    private static boolean usable(Minecraft minecraft) {
        return minecraft.player != null && minecraft.screen == null
                && !InputConstants.isKeyDown(minecraft.getWindow().getWindow(), GLFW.GLFW_KEY_F3)
                && NetworkManager.canServerReceive(CastSkillPayload.TYPE);
    }

    /** Returns whether the key means something right now; it only acts on a fresh press, not while the key repeats. */
    private static boolean use(Minecraft minecraft, KeyMapping key, boolean press) {
        if (!usable(minecraft) || minecraft.player.isSpectator() && key != OPEN_MENU) {
            return false;
        }
        int slot = Arrays.asList(SKILL_KEYS).indexOf(key);
        if (slot >= 0 && !MineFruitHud.hasSkill(minecraft, slot) || key == DASH && !Movement.canDash(minecraft)) {
            return false;
        }
        if (!press) {
            return true;
        }
        if (slot >= 0) {
            FollowCamera.face();
            MineFruitHud.pressed(slot);
            NetworkManager.sendToServer(new CastSkillPayload(slot));
        } else if (key == DASH) {
            Movement.dash(minecraft.player);
        } else if (key == OPEN_MENU) {
            minecraft.setScreen(new MineFruitMenuScreen());
        } else {
            NetworkManager.sendToServer(new ToggleHakiPayload(key == HAKI_ARM ? HakiManager.TYPE_ARM : key == HAKI_OBS ? HakiManager.TYPE_OBS : HakiManager.TYPE_CON));
        }
        return true;
    }
}

package com.minefruit.client;

import com.minefruit.client.Ui.Size;
import com.minefruit.client.fx.FxTextures;
import com.minefruit.client.render.ClientFormCache;
import com.minefruit.client.render.Senses;
import com.minefruit.data.MineFruitConfig;
import com.minefruit.data.ModComponents;
import com.minefruit.fruit.FruitId;
import com.minefruit.fruit.FruitItem;
import com.minefruit.haki.HakiManager;
import com.minefruit.sword.BloxSwordItem;
import dev.architectury.event.events.client.ClientGuiEvent;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.Locale;

/** Player card top left (hudX and hudY in the config), skill cards bottom right and the cursor of the follow camera. */
public final class MineFruitHud {
    private static final int ROW_W = 122;
    private static final int ROW_H = 18;
    private static final int GAP = 2;
    private static final int HEAD = 24;
    private static final int MARGIN = 6;
    public static final int PANEL = ROW_W + MARGIN;

    private static float shownXp;
    private static float shownMastery;
    private static String shownSource = "";
    private static long sourceSince;
    private static final boolean[] COOLING = new boolean[5];
    private static final long[] READY_SINCE = new long[5];
    private static final long[] PRESSED_SINCE = new long[5];

    /** What the five skill keys cast right now. */
    record Source(String id, String form, Component name, int accent, int mastery) {
    }

    private MineFruitHud() {
    }

    public static void init() {
        ClientGuiEvent.RENDER_HUD.register(MineFruitHud::render);
    }

    static void pressed(int slot) {
        PRESSED_SINCE[slot] = Util.getMillis();
    }

    /** Whether a skill key casts something with what the player holds. */
    static boolean hasSkill(Minecraft mc, int slot) {
        Source source = source(mc);
        return source != null && slot < SkillUi.masteryReqs(source.id).length;
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator() || mc.screen instanceof MineFruitMenuScreen || mc.screen instanceof SaouleScreen) {
            return;
        }
        Ui.batched(g, () -> draw(g, mc, Math.min(1.0f, delta.getRealtimeDeltaTicks() * 0.25f)));
    }

    private static void draw(GuiGraphics g, Minecraft mc, float step) {
        if (!mc.getDebugOverlay().showDebugScreen() && !(mc.screen instanceof ChatScreen)) {
            playerCard(g, mc, step);
        }
        Source source = source(mc);
        if (source != null) {
            skills(g, source, step);
        }
        if (FollowCamera.active() && mc.screen == null) {
            String cursor = FollowCamera.isLocked() ? "cursor_lock" : "cursor";
            int x = g.guiWidth() / 2;
            int y = g.guiHeight() / 2;
            Ui.glyph(g, cursor, x - 6, y - 6, 13, 0x60000000);
            Ui.glyph(g, cursor, x - 6, y - 6, 12, mc.crosshairPickEntity != null ? 0xFFFF6B6B : 0xE6FFFFFF);
        }
    }

    private static void playerCard(GuiGraphics g, Minecraft mc, float step) {
        int w = 124;
        MineFruitConfig config = MineFruitConfig.get();
        int left = config.hudX < 0 ? g.guiWidth() - w + config.hudX : config.hudX;
        int top = config.hudY < 0 ? g.guiHeight() - 69 + config.hudY : config.hudY;     // the card and two auras under it
        Ui.card(g, left, top, w, 33);
        int x = left + 8;
        int end = left + w - 8;
        String level = "Lv. " + ClientState.level;
        Ui.text(g, level, x, top + 5, Size.NORMAL, Ui.WHITE);
        if (ClientState.unspent > 0) {
            String points = "+" + ClientState.unspent;
            int px = x + 4 + Ui.width(level, Size.NORMAL);
            int pw = Ui.width(points, Size.SMALL) + 8;
            Ui.round(g, px, top + 4, pw, 11, Ui.WHITE);
            Ui.text(g, points, px + 4, top + 5, Size.SMALL, Ui.INK);
        }
        Ui.right(g, ClientState.rank, end, top + 5, Size.SMALL, Ui.MUTED);

        float xp = ClientState.xpNeeded > 0 ? Math.min(1.0f, ClientState.xp / (float) ClientState.xpNeeded) : 1.0f;
        shownXp = xp < shownXp - 0.02f ? xp : Mth.lerp(step, shownXp, xp);
        Ui.bar(g, x, top + 17, w - 16, 3, shownXp, Ui.WHITE);
        Ui.text(g, ClientState.xp + " / " + ClientState.xpNeeded, x, top + 22, Size.SMALL, Ui.MUTED);
        Ui.right(g, String.format(Locale.ROOT, "%,d", ClientState.bounty), end, top + 22, Size.SMALL, 0xFF000000 | Ui.GOLD);

        int y = top + 37;
        if (ClientState.armActive) {
            y = aura(g, "armor", left, y, 0);
        }
        if (ClientState.obsActive) {
            aura(g, "sense", left, y, HakiManager.dodges(ClientState.obsTier));
        }
    }

    /** Name of an aura, only while it is switched on, and a dot for every dodge it has. Used ones fill up again. */
    private static int aura(GuiGraphics g, String name, int x, int y, int dodges) {
        Component label = Component.translatable("aura.minefruit." + name);
        int width = Ui.width(label, Size.SMALL);
        Ui.row(g, x, y, width + 16 + (dodges == 0 ? 0 : dodges * 7 + 3), 13);
        Ui.text(g, label, x + 8, y + 2, Size.SMALL, Ui.WHITE);
        for (int i = 0; i < dodges; i++) {
            int dot = x + width + 13 + i * 7;
            boolean left = i < dodges - ClientState.dodgesUsed();
            Ui.round(g, dot, y + 4, 5, 5, left ? 0xFF000000 | Senses.COLOR : 0x38FFFFFF);
            if (!left) {
                Ui.roundPart(g, dot, y + 4, 5, 5, ClientState.dodgeRefill(), 0x90000000 | Senses.COLOR);
            }
        }
        return y + 16;
    }

    private static String keyName(KeyMapping key) {
        String name = key.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
        return name.length() > 4 ? name.substring(0, 4) : name;
    }

    /** Beast form first, then the held fruit or sword, then the fighting style of the empty hand. */
    static Source source(Minecraft mc) {
        ItemStack held = mc.player.getMainHandItem();
        String form = ClientFormCache.getForm(mc.player.getUUID());
        if (!form.isEmpty()) {
            String id = form.equals("dragon_east") ? "dragon" : form;
            return new Source(id, form, Component.translatable("item.minefruit." + id + "_fruit"), accent(FruitId.byId(id)),
                    held.getItem() instanceof FruitItem ? FruitItem.getMastery(held) : 100);
        }
        if (held.getItem() instanceof FruitItem fruit) {
            return new Source(fruit.getFruitId().id, "", held.getHoverName(), accent(fruit.getFruitId()), FruitItem.getMastery(held));
        }
        if (held.getItem() instanceof BloxSwordItem sword) {
            return new Source(sword.getSword().id, "", held.getHoverName(), Ui.vivid(sword.getSword().bladeColor), held.getOrDefault(ModComponents.MASTERY.get(), 0));
        }
        if (held.isEmpty()) {
            return new Source(ClientState.activeStyle, "", Component.translatable("style.minefruit." + ClientState.activeStyle), Ui.ACCENT, ClientState.activeStyleMastery);
        }
        return null;
    }

    /** Main colour of a fruit, or its second one where the main colour is nearly black. */
    private static int accent(FruitId fruit) {
        int rgb = fruit.primaryColor;
        int brightest = Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255));
        return Ui.vivid(brightest < 96 ? fruit.accentColor : rgb);
    }

    private static void skills(GuiGraphics g, Source source, float step) {
        long now = Util.getMillis();
        if (!source.id.equals(shownSource)) {
            shownSource = source.id;
            sourceSince = now;
            shownMastery = 0;
            Arrays.fill(COOLING, false);
            Arrays.fill(READY_SINCE, 0);
        }
        FxTextures.prepare(source.id);
        int[] needs = SkillUi.masteryReqs(source.id);
        int height = HEAD + needs.length * (ROW_H + GAP);
        int x = g.guiWidth() - PANEL;
        boolean narrow = x < g.guiWidth() / 2 + 95;             // the hotbar and the bars above it reach this far
        int y = g.guiHeight() - height - (narrow ? 50 : MARGIN);

        int slide = slide(now, 0);
        Ui.card(g, x + slide, y, ROW_W, HEAD);
        String mastery = String.valueOf(source.mastery);
        Ui.right(g, mastery, x + slide + ROW_W - 8, y + 5, Size.SMALL, Ui.MUTED);
        Ui.fitted(g, Component.literal(source.name.getString()), x + slide + 8, y + 5, ROW_W - 20 - Ui.width(mastery, Size.SMALL), Size.NORMAL, Ui.WHITE);
        shownMastery = Mth.lerp(step, shownMastery, Math.min(1.0f, source.mastery / 100.0f));
        Ui.bar(g, x + slide + 8, y + 17, ROW_W - 16, 3, shownMastery, source.accent);

        int first = y + HEAD + GAP;
        for (int i = 0; i < needs.length; i++) {
            Ui.row(g, rowX(x, i, now), first + i * (ROW_H + GAP), ROW_W, ROW_H);
        }
        for (int i = 0; i < needs.length; i++) {
            skillRow(g, source, i, needs[i], rowX(x, i, now), first + i * (ROW_H + GAP), now);
        }
    }

    /** A row jumps to the side for a moment when its key is pressed. */
    private static int rowX(int x, int slot, long now) {
        return x + slide(now, slot + 1) - (now - PRESSED_SINCE[slot] < 110 ? 4 : 0);
    }

    /** Cards come in from the side one after the other when the source changes. */
    private static int slide(long now, int index) {
        float t = Mth.clamp((now - sourceSince - index * 28) / 220.0f, 0.0f, 1.0f);
        float left = 1 - t;
        return Math.round(left * left * left * (ROW_W + 12));
    }

    private static void skillRow(GuiGraphics g, Source source, int slot, int need, int x, int y, long now) {
        boolean locked = source.mastery < need && !Minecraft.getInstance().player.getAbilities().instabuild;
        float cooling = ClientState.cooldownFraction(source.id, slot);
        if (COOLING[slot] && cooling <= 0) {
            READY_SINCE[slot] = now;
        }
        COOLING[slot] = cooling > 0;
        boolean ready = !locked && cooling <= 0;

        if (cooling > 0) {                                      // refills from the left
            Ui.roundPart(g, x, y, ROW_W, ROW_H, 1 - cooling, Ui.alpha(source.accent, 0.28f));
        }
        float flash = 1 - (now - READY_SINCE[slot]) / 350.0f;
        if (flash > 0) {
            Ui.round(g, x, y, ROW_W, ROW_H, Ui.alpha(0xFFFFFF, flash * 0.45f));
        }
        Ui.key(g, keyName(ModKeybinds.SKILL_KEYS[slot]), x + 4, y + 3, ready ? 0xFF000000 | source.accent : 0x33FFFFFF, ready ? onAccent(source.accent) : Ui.MUTED);

        int end = x + ROW_W - 7;
        if (locked || cooling > 0) {
            String note = locked ? String.valueOf(need)
                    : String.format(Locale.ROOT, "%.1f", ClientState.remainingTicks(source.id, slot) / 20.0f);
            Ui.right(g, note, end, y + 5, Size.SMALL, locked ? 0xFF000000 | Ui.BAD : Ui.WHITE);
            end -= Ui.width(note, Size.SMALL) + 4;
        }
        String names = !source.form.isEmpty() && slot > 0 ? source.form : source.id;
        Ui.fitted(g, Component.translatable("skill.minefruit." + names + "." + slot), x + 22, y + 5, end - x - 22, Size.NORMAL, ready ? Ui.WHITE : locked ? Ui.FAINT : Ui.MUTED);
    }

    private static int onAccent(int rgb) {
        return (rgb >> 16 & 255) * 3 + (rgb >> 8 & 255) * 6 + (rgb & 255) > 1700 ? Ui.INK : 0xFFFFFFFF;
    }
}

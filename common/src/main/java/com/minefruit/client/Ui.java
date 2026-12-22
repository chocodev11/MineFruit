package com.minefruit.client;

import com.minefruit.MineFruit;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/** Shared look of the HUD and the menu: dark rounded cards, one solid accent colour, smooth text. */
public final class Ui {
    public static final int ACCENT = 0x2F6BFF;
    public static final int BAD = 0xFF5C6C;
    public static final int GOLD = 0xFFC24B;
    public static final int WHITE = 0xFFF3F6FB;
    public static final int MUTED = 0xFF93A1B3;
    public static final int FAINT = 0xFF5F6C7D;
    public static final int INK = 0xFF10151F;                // text on white or on a light colour

    private static final ResourceLocation CARD = MineFruit.id("ui/card");
    private static final ResourceLocation ROW = MineFruit.id("ui/row");
    private static final ResourceLocation SHADOW = MineFruit.id("ui/shadow");
    private static final ResourceLocation ROUND = MineFruit.id("ui/round");
    private static final ResourceLocation PILL = MineFruit.id("ui/pill");

    /** Text sizes; the last line of a letter sits 7 pixels below y in all of them. */
    public enum Size {
        TITLE("ui_title_"), NORMAL("ui_"), SMALL("ui_small_");

        private final Style[] styles = new Style[6];

        Size(String file) {
            for (int i = 0; i < styles.length; i++) {
                styles[i] = Style.EMPTY.withFont(MineFruit.id(file + (i + 1)));
            }
        }

        private Style style() {
            return styles[Mth.clamp((int) Minecraft.getInstance().getWindow().getGuiScale(), 1, styles.length) - 1];
        }
    }

    private Ui() {
    }

    public static void card(GuiGraphics g, int x, int y, int w, int h) {
        sprite(g, SHADOW, x - 6, y - 5, w + 12, h + 12, -1);
        sprite(g, CARD, x, y, w, h, -1);
    }

    public static void row(GuiGraphics g, int x, int y, int w, int h) {
        sprite(g, ROW, x, y, w, h, -1);
    }

    public static void round(GuiGraphics g, int x, int y, int w, int h, int argb) {
        sprite(g, ROUND, x, y, w, h, argb);
    }

    public static void sprite(GuiGraphics g, ResourceLocation id, int x, int y, int w, int h, int argb) {
        RenderSystem.enableBlend();                             // plain sprites are drawn with whatever blending was left on
        RenderSystem.defaultBlendFunc();
        g.setColor(FastColor.ARGB32.red(argb) / 255.0f, FastColor.ARGB32.green(argb) / 255.0f, FastColor.ARGB32.blue(argb) / 255.0f, FastColor.ARGB32.alpha(argb) / 255.0f);
        g.blitSprite(id, x, y, w, h);
        g.setColor(1, 1, 1, 1);
    }

    public static void glyph(GuiGraphics g, String name, int x, int y, int size, int argb) {
        sprite(g, MineFruit.id("glyph/" + name), x, y, size, size, argb);
    }

    public static void bar(GuiGraphics g, int x, int y, int w, int h, float fraction, int rgb) {
        sprite(g, PILL, x, y, w, h, 0x2EFFFFFF);
        if (fraction > 0) {
            sprite(g, PILL, x, y, Math.max(h, Math.round(w * Math.min(1, fraction))), h, 0xFF000000 | rgb);
        }
    }

    /** Small rounded key with its letter. */
    public static void key(GuiGraphics g, String letter, int x, int y, int background, int color) {
        int w = Math.max(13, width(letter, Size.SMALL) + 7);
        round(g, x, y, w, 12, background);
        text(g, letter, x + w / 2.0f - width(letter, Size.SMALL) / 2.0f, y + 2, Size.SMALL, color);
    }

    public static Component styled(Component text, Size size) {
        return text.copy().withStyle(size.style());
    }

    public static int width(String text, Size size) {
        return font().width(Component.literal(text).withStyle(size.style()));
    }

    public static int width(Component text, Size size) {
        return font().width(styled(text, size));
    }

    public static void text(GuiGraphics g, String text, float x, int y, Size size, int argb) {
        g.drawString(font(), Component.literal(text).withStyle(size.style()), Math.round(x), y, argb, false);
    }

    public static void text(GuiGraphics g, Component text, float x, int y, Size size, int argb) {
        g.drawString(font(), styled(text, size), Math.round(x), y, argb, false);
    }

    /** Cuts the text with an ellipsis when it is wider than the space for it. */
    public static void fitted(GuiGraphics g, Component text, int x, int y, int space, Size size, int argb) {
        if (width(text, size) <= space) {
            text(g, text, x, y, size, argb);
            return;
        }
        String plain = text.getString();
        int end = plain.length();
        while (end > 1 && width(plain.substring(0, end) + "…", size) > space) {
            end--;
        }
        text(g, plain.substring(0, end).stripTrailing() + "…", x, y, size, argb);
    }

    public static void right(GuiGraphics g, String text, int x, int y, Size size, int argb) {
        text(g, text, x - width(text, size), y, size, argb);
    }

    public static void centered(GuiGraphics g, Component text, int x, int y, Size size, int argb) {
        text(g, text, x - width(text, size) / 2.0f, y, size, argb);
    }

    /** Colour of a power, lifted until it can be read on the dark cards. */
    public static int vivid(int rgb) {
        int r = rgb >> 16 & 255;
        int gr = rgb >> 8 & 255;
        int b = rgb & 255;
        float light = (0.30f * r + 0.59f * gr + 0.11f * b) / 255.0f;
        float lift = Mth.clamp((0.46f - light) / 0.75f, 0.0f, 0.6f);
        return (int) (r + (255 - r) * lift) << 16 | (int) (gr + (255 - gr) * lift) << 8 | (int) (b + (255 - b) * lift);
    }

    public static int alpha(int rgb, float alpha) {
        return Mth.clamp((int) (alpha * 255), 0, 255) << 24 | rgb & 0xFFFFFF;
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }
}

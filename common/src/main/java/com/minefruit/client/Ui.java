package com.minefruit.client;

import com.minefruit.MineFruit;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.GuiSpriteManager;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.gui.GuiSpriteScaling;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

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
        private final List<Runnable> waiting = new ArrayList<>();

        Size(String file) {
            for (int i = 0; i < styles.length; i++) {
                styles[i] = Style.EMPTY.withFont(MineFruit.id(file + (i + 1)));
            }
        }

        private Style style() {
            return styles[Mth.clamp((int) Minecraft.getInstance().getWindow().getGuiScale(), 1, styles.length) - 1];
        }
    }

    private static final ByteBufferBuilder MEMORY = new ByteBufferBuilder(8192);
    private static BufferBuilder run;                           // sprites of one colour that share a draw call
    private static int runColor;
    private static boolean batching;

    private Ui() {
    }

    /** Draws a view that shows on every frame with a few draw calls: its sprites in order, then all of its text on top. */
    public static void batched(GuiGraphics g, Runnable view) {
        batching = true;
        view.run();
        batching = false;
        endRun();
        g.drawManaged(() -> {
            for (Size size : Size.values()) {
                size.waiting.forEach(Runnable::run);
                size.waiting.clear();
            }
        });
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

    /** Left part of a round field, as wide as the fraction says. */
    public static void roundPart(GuiGraphics g, int x, int y, int w, int h, float fraction, int argb) {
        sprite(g, ROUND, x, y, w, h, argb, x + Math.round(w * fraction));
    }

    public static void sprite(GuiGraphics g, ResourceLocation id, int x, int y, int w, int h, int argb) {
        sprite(g, id, x, y, w, h, argb, x + w);
    }

    /**
     * Stretches the middle of a nine slice sprite, which is flat in all sheets of the mod. The game repeats it instead, with a
     * draw call for every few pixels.
     */
    private static void sprite(GuiGraphics g, ResourceLocation id, int x, int y, int w, int h, int argb, int edge) {
        if (run != null && argb != runColor) {
            endRun();
        }
        if (run == null) {
            run = new BufferBuilder(MEMORY, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            runColor = argb;
        }
        GuiSpriteManager sprites = Minecraft.getInstance().getGuiSprites();
        TextureAtlasSprite sprite = sprites.getSprite(id);
        Matrix4f pose = g.pose().last().pose();
        if (sprites.getSpriteScaling(sprite) instanceof GuiSpriteScaling.NineSlice slice) {
            int left = Math.min(slice.border().left(), w / 2);
            int right = Math.min(slice.border().right(), w / 2);
            int top = Math.min(slice.border().top(), h / 2);
            int bottom = Math.min(slice.border().bottom(), h / 2);
            int[] xs = {x, x + left, x + w - right, x + w};
            int[] ys = {y, y + top, y + h - bottom, y + h};
            float[] us = {0, (float) left / slice.width(), 1 - (float) right / slice.width(), 1};
            float[] vs = {0, (float) top / slice.height(), 1 - (float) bottom / slice.height(), 1};
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) {
                    quad(pose, sprite, xs[i], xs[i + 1], ys[j], ys[j + 1], us[i], us[i + 1], vs[j], vs[j + 1], edge);
                }
            }
        } else {
            quad(pose, sprite, x, x + w, y, y + h, 0, 1, 0, 1, edge);
        }
        if (!batching) {
            endRun();
        }
    }

    private static void quad(Matrix4f pose, TextureAtlasSprite sprite, int x0, int x1, int y0, int y1, float u0, float u1, float v0, float v1, int edge) {
        int end = Math.min(x1, edge);
        if (end <= x0 || y1 <= y0) {
            return;
        }
        float left = sprite.getU(u0);
        float right = sprite.getU(Mth.lerp((float) (end - x0) / (x1 - x0), u0, u1));
        float top = sprite.getV(v0);
        float bottom = sprite.getV(v1);
        run.addVertex(pose, x0, y0, 0).setUv(left, top);
        run.addVertex(pose, x0, y1, 0).setUv(left, bottom);
        run.addVertex(pose, end, y1, 0).setUv(right, bottom);
        run.addVertex(pose, end, y0, 0).setUv(right, top);
    }

    private static void endRun() {
        MeshData mesh = run == null ? null : run.build();
        run = null;
        if (mesh == null) {
            return;
        }
        RenderSystem.enableBlend();                             // plain sprites are drawn with whatever blending was left on
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, Minecraft.getInstance().getGuiSprites().getSprite(CARD).atlasLocation());
        RenderSystem.setShaderColor(FastColor.ARGB32.red(runColor) / 255.0f, FastColor.ARGB32.green(runColor) / 255.0f, FastColor.ARGB32.blue(runColor) / 255.0f, FastColor.ARGB32.alpha(runColor) / 255.0f);
        BufferUploader.drawWithShader(mesh);
        RenderSystem.setShaderColor(1, 1, 1, 1);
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
        text(g, Component.literal(text), x, y, size, argb);
    }

    public static void text(GuiGraphics g, Component text, float x, int y, Size size, int argb) {
        Component line = styled(text, size);
        if (batching) {                                         // one size after the other, a change of the font costs a draw call
            size.waiting.add(() -> g.drawString(font(), line, Math.round(x), y, argb, false));
        } else {
            g.drawString(font(), line, Math.round(x), y, argb, false);
        }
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

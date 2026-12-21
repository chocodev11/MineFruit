package com.minefruit.client.fx;

import com.minefruit.MineFruit;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Colours the grey effect sheets on demand, one texture per (sheet, primary, secondary). */
public final class FxTextures {
    private record Key(String sheet, int c1, int c2) {
    }

    /** Decoded sheet, alpha in the high byte and grey in the low byte of every pixel. */
    record Sheet(int width, int height, short[] pixels) {
        static final Sheet EMPTY = new Sheet(1, 1, new short[1]);
    }

    private static final Map<Key, ResourceLocation> CACHE = new HashMap<>();
    private static final Map<Long, int[]> RAMPS = new HashMap<>();
    private static Map<String, Sheet> sheets = Map.of();

    private FxTextures() {
    }

    public static ResourceLocation get(String sheet, int c1, int c2) {
        return CACHE.computeIfAbsent(new Key(sheet, c1, c2), FxTextures::bake);
    }

    /** Frames of a vertical flipbook sheet. */
    static int frames(String sheet) {
        Sheet img = sheets.getOrDefault(sheet, Sheet.EMPTY);
        return Math.max(1, img.height / img.width);
    }

    /** Reads a sheet off the render thread, so the first cast of a skill only has to colour it. */
    static Sheet decode(Resource resource) throws IOException {
        try (InputStream in = resource.open(); NativeImage img = NativeImage.read(in)) {
            short[] pixels = new short[img.getWidth() * img.getHeight()];
            for (int i = 0; i < pixels.length; i++) {
                int abgr = img.getPixelRGBA(i % img.getWidth(), i / img.getWidth());
                pixels[i] = (short) (abgr >>> 16 & 0xFF00 | abgr & 255);
            }
            return new Sheet(img.getWidth(), img.getHeight(), pixels);
        }
    }

    static void use(Map<String, Sheet> loaded) {
        clear();
        sheets = loaded;
    }

    /** Drops every coloured texture, so a resource reload or a long session does not keep old ones. */
    public static void clear() {
        CACHE.values().forEach(Minecraft.getInstance().getTextureManager()::release);
        CACHE.clear();
        RAMPS.clear();
    }

    private static ResourceLocation bake(Key key) {
        ResourceLocation id = MineFruit.id("fx_baked/%s_%06x_%06x".formatted(key.sheet, key.c1, key.c2));
        Sheet sheet = sheets.get(key.sheet);
        if (sheet == null) {
            MineFruit.LOGGER.warn("Missing effect sheet {}", key.sheet);
            sheet = Sheet.EMPTY;
        }
        NativeImage img = new NativeImage(sheet.width, sheet.height, false);
        int[] ramp = ramp(key.c1, key.c2);
        for (int i = 0; i < sheet.pixels.length; i++) {
            int c = ramp[sheet.pixels[i] & 255];
            img.setPixelRGBA(i % sheet.width, i / sheet.width, (sheet.pixels[i] & 0xFF00) << 16 | (c & 255) << 16 | c & 0xFF00 | c >> 16);
        }
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(img));
        return id;
    }

    /** 256 RGB tones from near black over the saturated primary and the secondary colour to near white. */
    static int[] ramp(int c1, int c2) {
        return RAMPS.computeIfAbsent((long) c1 << 24 | c2, k -> {
            int[] stops = {mix(c1, 0x0A0510, 0.88f), mix(c1, 0x1E0A28, 0.42f), c1, c2, mix(c2, 0xFFFFFF, 0.7f)};
            float[] at = {0.0f, 0.3f, 0.56f, 0.8f, 1.0f};
            int[] out = new int[256];
            for (int i = 0; i < 256; i++) {
                float t = i / 255.0f;
                int s = 0;
                while (s < 3 && t > at[s + 1]) {
                    s++;
                }
                out[i] = mix(stops[s], stops[s + 1], Math.min(1.0f, (t - at[s]) / (at[s + 1] - at[s])));
            }
            return out;
        });
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int s = 0; s <= 16; s += 8) {
            int ca = a >> s & 255;
            out |= Math.round(ca + ((b >> s & 255) - ca) * t) << s;
        }
        return out;
    }
}

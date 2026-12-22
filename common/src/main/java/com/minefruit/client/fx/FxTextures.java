package com.minefruit.client.fx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.minefruit.MineFruit;
import com.minefruit.fx.FxKind;
import com.minefruit.fx.MeshStep;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/** Colours the grey effect sheets on demand, one texture per (sheet, primary, secondary). */
public final class FxTextures {
    private record Key(String sheet, int c1, int c2) {
    }

    /**
     * Decoded sheet, alpha in the high byte and grey in the low byte of every pixel. Crops holds the box u0 v0 u1 v1 around the
     * pixels that are left of a frame when it is drawn with a given alpha.
     */
    record Sheet(int width, int height, short[] pixels, float[] crops) {
        private static final int LEVELS = 20;
        static final Sheet EMPTY = of(1, 1, new short[1]);

        static Sheet of(int width, int height, short[] pixels) {
            int frames = Math.max(1, height / width);
            int rows = height / frames;
            float[] crops = new float[frames * LEVELS * 4];
            for (int i = 0; i < frames * LEVELS; i++) {
                int from = i / LEVELS * rows * width;
                int least = i % LEVELS * 255;
                int x0 = width, y0 = rows, x1 = 0, y1 = 0;
                for (int p = 0; p < rows * width; p++) {
                    if ((pixels[from + p] >>> 8 & 255) * LEVELS >= least) {
                        x0 = Math.min(x0, p % width);
                        x1 = Math.max(x1, p % width + 1);
                        y0 = Math.min(y0, p / width);
                        y1 = Math.max(y1, p / width + 1);
                    }
                }
                if (x1 > 0) {
                    crops[i * 4] = (float) x0 / width;
                    crops[i * 4 + 1] = (float) y0 / rows;
                    crops[i * 4 + 2] = (float) x1 / width;
                    crops[i * 4 + 3] = (float) y1 / rows;
                }
            }
            return new Sheet(width, height, pixels, crops);
        }

        /** Frames of a vertical flipbook sheet. */
        int frames() {
            return Math.max(1, height / width);
        }

        /** Index of the box in crops; alpha is at least FxCanvas.CUT. */
        int crop(int frame, float alpha) {
            return (frame * LEVELS + Math.min(LEVELS - 1, (int) (FxCanvas.CUT / alpha * LEVELS))) * 4;
        }
    }

    private static final Map<Key, ResourceLocation> CACHE = new HashMap<>();
    private static final Map<Long, int[]> RAMPS = new HashMap<>();
    private static final Set<String> PREPARED = new HashSet<>();
    private static final Queue<Key> WAITING = new ArrayDeque<>();
    private static Map<String, Sheet> sheets = Map.of();

    private FxTextures() {
    }

    public static ResourceLocation get(String sheet, int c1, int c2) {
        return CACHE.computeIfAbsent(new Key(sheet, c1, c2), FxTextures::bake);
    }

    static Sheet sheet(String name) {
        return sheets.getOrDefault(name, Sheet.EMPTY);
    }

    /** Lines up the textures of a fruit, sword or style, so its first cast does not have to colour all of them in one frame. */
    public static void prepare(String source) {
        if (!PREPARED.add(source)) {
            return;
        }
        Util.backgroundExecutor().execute(() -> {
            Set<Key> keys = new LinkedHashSet<>();
            for (String folder : List.of("fruits", "swords", "styles")) {
                try (InputStream in = MineFruit.class.getResourceAsStream("/data/minefruit/%s/%s.json".formatted(folder, source))) {
                    if (in != null) {
                        collect(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)), keys);
                    }
                } catch (IOException e) {
                    MineFruit.LOGGER.warn("Could not read the effects of {}", source, e);
                }
            }
            Minecraft.getInstance().execute(() -> WAITING.addAll(keys));
        });
    }

    private static void collect(JsonElement json, Set<Key> out) {
        if (json instanceof JsonArray list) {
            list.forEach(e -> collect(e, out));
        } else if (json instanceof JsonObject obj) {
            obj.asMap().forEach((name, value) -> {
                if (!name.equals("mesh")) {
                    collect(value, out);
                    return;
                }
                for (MeshStep step : MeshStep.parseAll(value.getAsJsonArray())) {
                    boolean model = step.kind() == FxKind.PROP || step.kind() == FxKind.SPIKES || step.tex().startsWith("prop_");
                    int colon = step.tex().indexOf(':');
                    if (model ? colon >= 0 : !step.tex().isEmpty()) {
                        out.add(new Key(step.tex().substring(colon + 1), step.c1(), step.c2()));
                    }
                    step.kind().sheets.forEach(sheet -> out.add(new Key(sheet, step.c1(), step.c2())));
                }
            });
        }
    }

    /** Colours the next texture in line. */
    static void tick() {
        Key next = WAITING.poll();
        if (next != null) {
            CACHE.computeIfAbsent(next, FxTextures::bake);
        }
    }

    /** Reads a sheet off the render thread, so the first cast of a skill only has to colour it. */
    static Sheet decode(Resource resource) throws IOException {
        try (InputStream in = resource.open(); NativeImage img = NativeImage.read(in)) {
            short[] pixels = new short[img.getWidth() * img.getHeight()];
            for (int i = 0; i < pixels.length; i++) {
                int abgr = img.getPixelRGBA(i % img.getWidth(), i / img.getWidth());
                pixels[i] = (short) (abgr >>> 16 & 0xFF00 | abgr & 255);
            }
            return Sheet.of(img.getWidth(), img.getHeight(), pixels);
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
        PREPARED.clear();
        WAITING.clear();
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

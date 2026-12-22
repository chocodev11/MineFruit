package com.minefruit.client.render;

import com.minefruit.MineFruit;
import com.minefruit.haki.HakiColor;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.architectury.event.events.client.ClientReloadShadersEvent;
import dev.architectury.platform.Platform;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.FogType;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.SequencedMap;
import java.util.function.Function;

/**
 * The shaders of the Ironward Aura and the Farsight Aura, and how much of them the settings of the game allow. The game only finds shader files
 * in its own namespace.
 */
public final class HakiShaders {
    /** Distance around a point, for the halo of a box; see minefruit_haki_halo.fsh. */
    static final ResourceLocation ROUND = MineFruit.id("haki/round");
    private static final int ROUND_SIZE = 64;
    /** Noise and arcs; the shaders would need several times as long to work them out. */
    static final ResourceLocation NOISE = MineFruit.id("haki/noise");
    private static final int NOISE_SIZE = 256;
    private static final int CELLS = 16;
    private static final int ARCS = 9;

    private static final RenderStateShard.TransparencyStateShard PREMULTIPLIED = new RenderStateShard.TransparencyStateShard("minefruit_haki", () -> {
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
    }, () -> {
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
    });

    /** In front of the armor, which itself stands a little in front of the skin; mods that sort the draw calls may draw it later. */
    private static final RenderStateShard.LayeringStateShard OVER_ARMOR = new RenderStateShard.LayeringStateShard("minefruit_haki", () -> {
        RenderSystem.getModelViewStack().pushMatrix().scale(0.9995f);
        RenderSystem.applyModelViewMatrix();
    }, () -> {
        RenderSystem.getModelViewStack().popMatrix();
        RenderSystem.applyModelViewMatrix();
    });

    private static final Function<ResourceLocation, RenderType> METAL = Util.memoize(texture -> metal(texture,
            new RenderStateShard.ShaderStateShard(HakiShaders::metal), withNoise(texture, false)));
    private static final Function<ResourceLocation, RenderType> PLAIN_METAL = Util.memoize(texture -> metal(texture,
            RenderStateShard.RENDERTYPE_ARMOR_CUTOUT_NO_CULL_SHADER, new RenderStateShard.TextureStateShard(texture, false, false)));

    private static final Function<ResourceLocation, RenderType> HALO = Util.memoize(sheet -> RenderType.create("minefruit_haki_halo",
            DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 4096, false, true, RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> HakiShaders.halo))
                    .setTextureState(withNoise(sheet, true))
                    .setTransparencyState(PREMULTIPLIED)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false)));

    private static final RenderType EYE = RenderType.create("minefruit_sense_eye", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> HakiShaders.eye))
                    .setTransparencyState(PREMULTIPLIED)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false));
    private static final RenderType PLAIN_EYE = RenderType.entityTranslucentEmissive(ResourceLocation.withDefaultNamespace("textures/misc/white.png"));

    /** Light of everybody in the world waits here. Clouds would cover it, and so would the bodies that some mods draw all at once. */
    private static final SequencedMap<RenderType, ByteBufferBuilder> LIGHTS = new LinkedHashMap<>();
    private static final MultiBufferSource.BufferSource WAITING = MultiBufferSource.immediateWithBuffers(LIGHTS, new ByteBufferBuilder(256));
    private static boolean world;
    private static boolean wet;

    private static ShaderInstance metal;
    private static ShaderInstance halo;
    private static ShaderInstance eye;
    static ShaderInstance body;
    static ShaderInstance wave;
    static ShaderInstance light;
    static ShaderInstance grade;
    static ShaderInstance ghost;
    private static boolean plain;
    private static int detail = 1;
    private static Method packInUse;
    private static Object iris;

    private HakiShaders() {
    }

    public static void init() {
        ClientReloadShadersEvent.EVENT.register((provider, sink) -> {
            try {
                sink.registerShader(new ShaderInstance(provider, "minefruit_haki_metal", DefaultVertexFormat.NEW_ENTITY), shader -> metal = shader);
                sink.registerShader(new ShaderInstance(provider, "minefruit_haki_halo", DefaultVertexFormat.NEW_ENTITY), shader -> halo = shader);
                sink.registerShader(new ShaderInstance(provider, "minefruit_sense_eye", DefaultVertexFormat.NEW_ENTITY), shader -> eye = shader);
                sink.registerShader(new ShaderInstance(provider, "minefruit_sense_body", DefaultVertexFormat.POSITION_TEX_COLOR), shader -> body = shader);
                sink.registerShader(new ShaderInstance(provider, "minefruit_sense_wave", DefaultVertexFormat.POSITION), shader -> wave = shader);
                sink.registerShader(new ShaderInstance(provider, "minefruit_sense_light", DefaultVertexFormat.POSITION), shader -> light = shader);
                sink.registerShader(new ShaderInstance(provider, "minefruit_sense_grade", DefaultVertexFormat.POSITION), shader -> grade = shader);
                sink.registerShader(new ShaderInstance(provider, "minefruit_ghost", DefaultVertexFormat.POSITION_TEX_COLOR), shader -> ghost = shader);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        if (Platform.isModLoaded("iris")) {
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                iris = api.getMethod("getInstance").invoke(null);
                packInUse = api.getMethod("isShaderPackInUse");
            } catch (ReflectiveOperationException e) {
                MineFruit.LOGGER.warn("Could not ask Iris about shader packs", e);
            }
        }
    }

    static void tick() {
        try {
            plain = packInUse != null && (boolean) packInUse.invoke(iris);
        } catch (ReflectiveOperationException e) {
            plain = false;
        }
        detail = Minecraft.getInstance().options.graphicsMode().get().getId();
    }

    /** A shader pack replaces the shaders of the game and shuts out all others, so the aura has to do with those of the game. */
    static boolean plain() {
        return plain;
    }

    private static RenderStateShard.EmptyTextureStateShard withNoise(ResourceLocation texture, boolean blur) {
        return RenderStateShard.MultiTextureStateShard.builder().add(texture, blur, false).add(NOISE, true, false).build();
    }

    /** Blades can be so thin that their two sides would shine through each other, so only one of them is drawn. */
    private static RenderType metal(ResourceLocation texture, RenderStateShard.ShaderStateShard shader, RenderStateShard.EmptyTextureStateShard textures) {
        return RenderType.create("minefruit_haki_metal", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 4096, false, false, RenderType.CompositeState.builder()
                .setShaderState(shader)
                .setTextureState(textures)
                .setLightmapState(RenderStateShard.LIGHTMAP)
                .setCullState(texture.equals(InventoryMenu.BLOCK_ATLAS) ? RenderStateShard.CULL : RenderStateShard.NO_CULL)
                .setLayeringState(OVER_ARMOR)
                // a coated weapon is not drawn in any other way, so its outline has to come from the coat
                .createCompositeState(texture.equals(InventoryMenu.BLOCK_ATLAS)));
    }

    private static ShaderInstance metal() {
        metal.safeGetUniform("Detail").set((float) detail);
        return metal;
    }

    static RenderType metal(ResourceLocation texture) {
        return plain ? PLAIN_METAL.apply(texture) : METAL.apply(texture);
    }

    static RenderType halo(ResourceLocation sheet) {
        return plain ? RenderType.entityTranslucentEmissive(sheet) : HALO.apply(sheet);
    }

    /** The surface of water is drawn before the clouds and would hide a halo behind it. */
    static VertexConsumer halo(MultiBufferSource buffers, ResourceLocation sheet) {
        return light(buffers, halo(sheet), !wet);
    }

    static VertexConsumer eye(MultiBufferSource buffers) {
        return light(buffers, plain ? PLAIN_EYE : EYE, true);
    }

    private static VertexConsumer light(MultiBufferSource buffers, RenderType type, boolean waits) {
        if (!world || plain || !waits) {
            return buffers.getBuffer(type);
        }
        LIGHTS.computeIfAbsent(type, key -> new ByteBufferBuilder(key.bufferSize()));
        return WAITING.getBuffer(type);
    }

    /** Before an entity of the world is drawn, and not one of a screen. */
    public static void collect(Entity entity) {
        world = true;
        wet = entity.isInWater() || Minecraft.getInstance().gameRenderer.getMainCamera().getFluidInCamera() != FogType.NONE;
    }

    /** After everything else in the world. */
    public static void draw() {
        world = false;
        WAITING.endBatch();
    }

    /** What the graphics setting allows: 0 for fast, 1 for fancy and 2 for fabulous. */
    static int detail() {
        return detail;
    }

    /** Whether there is light around the metal. The inventory looks at things in parallel lines, so there is no outline to find. */
    static boolean halos() {
        return detail > 0 && HakiHalo.possible();
    }

    /** How bright sudden light may be, from 0 to 1. */
    static float flashes() {
        return Minecraft.getInstance().options.hideLightningFlash().get() ? 0.3f : 1.0f;
    }

    /** Colour of the metal without its shader. */
    static int steel(HakiColor color) {
        int out = 0xFF000000;
        for (int s = 0; s <= 16; s += 8) {
            out |= Math.round(34 + (color.rgb >> s & 255) * 0.2f) << s;
        }
        return out;
    }

    static void bake() {
        bakeRound();
        bakeNoise();
    }

    private static void bakeRound() {
        NativeImage image = new NativeImage(ROUND_SIZE, ROUND_SIZE, false);
        for (int i = 0; i < ROUND_SIZE * ROUND_SIZE; i++) {
            float x = i % ROUND_SIZE / (ROUND_SIZE - 1.0f);
            float y = i / ROUND_SIZE / (ROUND_SIZE - 1.0f);
            image.setPixelRGBA(i % ROUND_SIZE, i / ROUND_SIZE, nearness((float) Math.sqrt(x * x + y * y)));
        }
        Minecraft.getInstance().getTextureManager().register(ROUND, new DynamicTexture(image));
    }

    /** Red is smooth noise. Green tells how far the next arc is, 4 pixels to either side, on a sheet that covers 100 pixels of a model. */
    private static void bakeNoise() {
        float[] bend = new float[NOISE_SIZE * NOISE_SIZE];
        for (int i = 0; i < bend.length; i++) {
            float x = cell(i % NOISE_SIZE);
            float y = cell(i / NOISE_SIZE);
            bend[i] = noise(x, y, 1) * 0.75f + noise(x, y, 3) * 0.22f + noise(x, y, 7) * 0.08f;
        }
        NativeImage image = new NativeImage(NOISE_SIZE, NOISE_SIZE, false);
        float dots = NOISE_SIZE / 100.0f;
        for (int i = 0; i < bend.length; i++) {
            int x = i % NOISE_SIZE;
            int row = i - x;
            // arcs run down the sheet side by side, and the noise only bends them, so they never close to a ring
            float path = (float) ARCS * x / NOISE_SIZE + bend[i];
            float dx = (float) ARCS / NOISE_SIZE + (bend[row + (x + 1) % NOISE_SIZE] - bend[row + (x + NOISE_SIZE - 1) % NOISE_SIZE]) * 0.5f;
            float dy = (bend[(i + NOISE_SIZE) % bend.length] - bend[(i + bend.length - NOISE_SIZE) % bend.length]) * 0.5f;
            float away = (path - Math.round(path)) / Math.max((float) Math.sqrt(dx * dx + dy * dy) * dots, 0.03f);
            int arc = Math.round(Mth.clamp(127.5f + away * 127.5f / 4, 0.0f, 255.0f));
            image.setPixelRGBA(x, i / NOISE_SIZE, 0xFF000000 | arc << 8 | Math.round(255 * noise(cell(x), cell(i / NOISE_SIZE), 1)));
        }
        Minecraft.getInstance().getTextureManager().register(NOISE, new DynamicTexture(image));
    }

    private static float cell(int dot) {
        return dot * (float) CELLS / NOISE_SIZE;
    }

    /** Smooth noise from 0 to 1 that repeats at the borders of the sheet; finer has that many times more cells. */
    private static float noise(float x, float y, int finer) {
        int cells = CELLS * finer;
        int ix = (int) (x * finer);
        int iy = (int) (y * finer);
        float fx = (float) Mth.smoothstep(x * finer - ix);
        float fy = (float) Mth.smoothstep(y * finer - iy);
        return Mth.lerp(fy, Mth.lerp(fx, hash(ix, iy, cells), hash(ix + 1, iy, cells)), Mth.lerp(fx, hash(ix, iy + 1, cells), hash(ix + 1, iy + 1, cells)));
    }

    private static float hash(int x, int y, int cells) {
        int h = Mth.murmurHash3Mixer(x % cells + y % cells * 1619 + cells * 31337);
        return (h & 0xFFFF) / 65535.0f;
    }

    /** Pixel of a halo sheet for a distance from 0 at the body to 1 where the light ends. */
    static int nearness(float distance) {
        float near = Math.max(0.0f, 1.0f - distance);
        return Math.round(255 * near * near) << 24 | 0xFFFFFF;
    }
}

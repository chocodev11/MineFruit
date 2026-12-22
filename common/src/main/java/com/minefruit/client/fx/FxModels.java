package com.minefruit.client.fx;

import com.minefruit.MineFruit;
import com.minefruit.client.fx.FxCanvas.Pass;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.Map;

/**
 * Smooth animated effect models (assets/minefruit/fx_models/*.bin, written by tools/art/fxmodels.py). Vertices carry a material
 * and a tone, the two skill colours dye them, and the shape keys are blended every frame.
 */
public final class FxModels {
    private static final ResourceLocation BLANK = MineFruit.id("textures/fx/blank.png");
    private static final int LIT = 4;
    /** Height of a pixel per block of distance on a full HD screen; a thinner rim is not worth its vertices. */
    private static final float PIXEL = 0.0013f;
    private static Map<String, Model> models = Map.of();
    private static float[] scratch = new float[0];
    private static int[] colors = new int[0];
    private static int[] lights = new int[0];

    /** Period is the loop time in ticks; 0 marks a shape that plays once over the life of the effect. */
    record Model(int period, int frames, int[] quads, byte[] mat, byte[] tone, float[] uv, float[] key) {
        static final Model EMPTY = new Model(1, 1, new int[0], new byte[0], new byte[0], new float[0], new float[0]);
    }

    private FxModels() {
    }

    static Model decode(Resource resource) throws IOException {
        try (var in = new DataInputStream(new BufferedInputStream(resource.open()))) {
            int verts = in.readUnsignedShort();
            int[] quads = new int[in.readUnsignedShort() * 4];
            int frames = in.readUnsignedByte();
            int period = in.readUnsignedByte();
            byte[] mat = new byte[verts];
            byte[] tone = new byte[verts];
            float[] uv = new float[verts * 2];
            for (int i = 0; i < verts; i++) {
                mat[i] = in.readByte();
                tone[i] = in.readByte();
                uv[i * 2] = in.readShort() / 1024.0f;
                uv[i * 2 + 1] = in.readShort() / 1024.0f;
            }
            float[] key = new float[frames * verts * 6];
            for (int i = 0; i < key.length; i += 6) {
                for (int k = 0; k < 3; k++) {
                    key[i + k] = in.readShort() / 8192.0f;
                }
                for (int k = 3; k < 6; k++) {
                    key[i + k] = in.readByte() / 127.0f;
                }
            }
            for (int i = 0; i < quads.length; i++) {
                quads[i] = in.readUnsignedShort();
            }
            return new Model(period, frames, quads, mat, tone, uv, key);
        }
    }

    static void use(Map<String, Model> loaded) {
        models = loaded;
    }

    /**
     * Draws "model" or "model:surface"; a surface wraps the main material in one of the moving element sheets.
     *
     * @param time  age in ticks, drives looping shapes and the surface flow
     * @param t     progress 0..1 of the effect, drives shapes that play once
     * @param outline thickness of the rim in blocks, 0 for none
     */
    static void emit(FxCanvas cv, String ref, Matrix4f pose, float time, float t, int c1, int c2, float outline) {
        int colon = ref.indexOf(':');
        Model m = models.getOrDefault(colon < 0 ? ref : ref.substring(0, colon), Model.EMPTY);
        int verts = m.mat.length;
        if (verts == 0) {
            return;
        }
        if (scratch.length < verts * 6) {
            scratch = new float[verts * 6];
            colors = new int[verts];
            lights = new int[verts];
        }
        shape(m, pose, time, t);
        int[] ramp = FxTextures.ramp(c1, c2);
        int[] second = FxTextures.ramp(c2, 0xFFFFFF);
        int[] neutral = FxTextures.ramp(0x8A90A2, 0xE6EAF4);
        for (int i = 0; i < verts; i++) {
            int p = i * 6;
            float nx = scratch[p + 3];
            float ny = scratch[p + 4];
            float nz = scratch[p + 5];
            float light = 0.5f + 0.5f * (0.25f * nx + 0.90f * ny - 0.35f * nz);
            float near = Mth.invSqrt(scratch[p] * scratch[p] + scratch[p + 1] * scratch[p + 1] + scratch[p + 2] * scratch[p + 2] + 1.0e-6f);
            float facing = Math.abs((nx * scratch[p] + ny * scratch[p + 1] + nz * scratch[p + 2]) * near);
            float rim = Math.max(0.0f, 0.55f - facing);
            int mat = m.mat[i];
            int shade = (mat & LIT) != 0 ? 172 : Mth.clamp((int) (72 + 118 * light + 130 * rim) + m.tone[i], 0, 255);
            int[] from = (mat & 3) == 0 ? ramp : (mat & 3) == 1 ? neutral : second;
            colors[i] = 0xFF000000 | from[shade];
            int grey = Mth.clamp((int) (255 * (0.66f + 0.34f * light + 0.5f * rim)) + m.tone[i], 60, 255);
            lights[i] = 0xFF000000 | grey << 16 | grey << 8 | grey;
        }
        BufferBuilder plain = cv.layer(BLANK, Pass.SOLID);
        BufferBuilder skin = colon < 0 ? null : cv.layer(FxTextures.get(ref.substring(colon + 1), c1, c2), Pass.SOLID);
        float flow = time * 0.035f;
        for (int q = 0; q < m.quads.length; q += 4) {
            boolean wrapped = skin != null && m.mat[m.quads[q]] == 0;
            BufferBuilder out = wrapped ? skin : plain;
            for (int k = 0; k < 4; k++) {
                int i = m.quads[q + k];
                out.addVertex(scratch[i * 6], scratch[i * 6 + 1], scratch[i * 6 + 2])
                        .setUv(m.uv[i * 2], m.uv[i * 2 + 1] + flow).setColor(wrapped ? lights[i] : colors[i]);
            }
        }
        float far = Mth.sqrt(pose.m30() * pose.m30() + pose.m31() * pose.m31() + pose.m32() * pose.m32());
        if (cv.halo && outline > far * PIXEL) {
            rim(m, plain, outline, 0xFF000000 | second[170]);
        }
    }

    /** Blends the two nearest shape keys and moves them into camera space: x y z and the normal per vertex. */
    private static void shape(Model m, Matrix4f pose, float time, float t) {
        float at = m.period == 0 ? Mth.clamp(t, 0.0f, 1.0f) * (m.frames - 1) : time / m.period % 1.0f * m.frames;
        int f0 = Math.min((int) at, m.frames - 1);
        int f1 = m.period == 0 ? Math.min(f0 + 1, m.frames - 1) : (f0 + 1) % m.frames;
        float mix = at - f0;
        int verts = m.mat.length;
        float inv = Mth.invSqrt(pose.m00() * pose.m00() + pose.m01() * pose.m01() + pose.m02() * pose.m02());
        for (int i = 0; i < verts; i++) {
            int a = (f0 * verts + i) * 6;
            int b = (f1 * verts + i) * 6;
            float x = Mth.lerp(mix, m.key[a], m.key[b]);
            float y = Mth.lerp(mix, m.key[a + 1], m.key[b + 1]);
            float z = Mth.lerp(mix, m.key[a + 2], m.key[b + 2]);
            float nx = Mth.lerp(mix, m.key[a + 3], m.key[b + 3]) * inv;
            float ny = Mth.lerp(mix, m.key[a + 4], m.key[b + 4]) * inv;
            float nz = Mth.lerp(mix, m.key[a + 5], m.key[b + 5]) * inv;
            int o = i * 6;
            scratch[o] = pose.m00() * x + pose.m10() * y + pose.m20() * z + pose.m30();
            scratch[o + 1] = pose.m01() * x + pose.m11() * y + pose.m21() * z + pose.m31();
            scratch[o + 2] = pose.m02() * x + pose.m12() * y + pose.m22() * z + pose.m32();
            scratch[o + 3] = pose.m00() * nx + pose.m10() * ny + pose.m20() * nz;
            scratch[o + 4] = pose.m01() * nx + pose.m11() * ny + pose.m21() * nz;
            scratch[o + 5] = pose.m02() * nx + pose.m12() * ny + pose.m22() * nz;
        }
    }

    /** Inflated copy with its faces turned inside out, so only a bright edge shows around the model. */
    private static void rim(Model m, BufferBuilder out, float width, int color) {
        for (int q = 0; q < m.quads.length; q += 4) {
            for (int k = 3; k >= 0; k--) {
                int p = m.quads[q + k] * 6;
                out.addVertex(scratch[p] + scratch[p + 3] * width, scratch[p + 1] + scratch[p + 4] * width, scratch[p + 2] + scratch[p + 5] * width)
                        .setUv(0, 0).setColor(color);
            }
        }
    }
}

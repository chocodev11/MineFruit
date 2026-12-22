package com.minefruit.client.fx;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Collects the effect geometry of one frame per texture and draws it in three passes: solid props, blended, additive glow. */
final class FxCanvas {
    enum Pass { SOLID, BLEND, GLOW }

    private record Layer(ResourceLocation tex, Pass pass) {
    }

    /** The shader drops every pixel below this alpha, so nothing fainter has to be drawn at all. */
    static final float CUT = 0.1f;
    private static final int MAX_LAYERS = 96;
    private static final float NEAR = 0.6f;
    private static final float FADE = 3.0f;
    private static final Vector3f SCRATCH = new Vector3f();
    private static final float[] QUAD = new float[4 * 6];
    private static int corners;

    private final Map<Layer, ByteBufferBuilder> memory = new HashMap<>();
    private final Map<Layer, BufferBuilder> open = new LinkedHashMap<>();
    final Vector3f camRight = new Vector3f();
    final Vector3f camUp = new Vector3f();
    /** Second, softer layer around the shapes; off with minimal particles. */
    boolean halo;

    BufferBuilder layer(ResourceLocation tex, Pass pass) {
        return open.computeIfAbsent(new Layer(tex, pass), k -> new BufferBuilder(
                memory.computeIfAbsent(k, ignored -> new ByteBufferBuilder(8192)), VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR));
    }

    void flush() {
        if (open.isEmpty()) {
            return;
        }
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        for (Pass pass : Pass.values()) {
            RenderSystem.depthMask(pass == Pass.SOLID);
            if (pass == Pass.SOLID) {
                RenderSystem.enableCull();
            } else {
                RenderSystem.disableCull();
            }
            if (pass == Pass.GLOW) {
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            } else {
                RenderSystem.defaultBlendFunc();
            }
            for (Map.Entry<Layer, BufferBuilder> e : open.entrySet()) {
                if (e.getKey().pass != pass) {
                    continue;
                }
                MeshData mesh = e.getValue().build();
                if (mesh != null) {
                    RenderSystem.setShaderTexture(0, e.getKey().tex);
                    BufferUploader.drawWithShader(mesh);
                }
            }
        }
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        open.clear();
        if (memory.size() > MAX_LAYERS) {
            memory.values().forEach(ByteBufferBuilder::close);
            memory.clear();
        }
    }

    static int white(float alpha) {
        return Math.round(Mth.clamp(alpha, 0.0f, 1.0f) * 255) << 24 | 0xFFFFFF;
    }

    /** Surface of revolution around local y. Rows run bottom to top; u wraps around, v climbs with the rows. */
    static void revolve(BufferBuilder b, Matrix4f m, float[] rad, float[] ys, float[] alpha, int seg,
                        float uRep, float uOff, float vRep, float vOff, float twist) {
        int rows = rad.length;
        for (int j = 0; j + 1 < rows; j++) {
            float a0 = alpha[j];
            float a1 = alpha[j + 1];
            if (a0 < CUT && a1 < CUT) {
                continue;
            }
            float v0 = vOff - vRep * j / (rows - 1);
            float v1 = vOff - vRep * (j + 1) / (rows - 1);
            for (int i = 0; i < seg; i++) {
                float t0 = (float) i / seg;
                float t1 = (float) (i + 1) / seg;
                point(b, m, rad[j], ys[j], t0 + twist * j, uRep * t0 + uOff, v0, a0);
                point(b, m, rad[j], ys[j], t1 + twist * j, uRep * t1 + uOff, v0, a0);
                point(b, m, rad[j + 1], ys[j + 1], t1 + twist * (j + 1), uRep * t1 + uOff, v1, a1);
                point(b, m, rad[j + 1], ys[j + 1], t0 + twist * (j + 1), uRep * t0 + uOff, v1, a1);
            }
        }
    }

    private static void point(BufferBuilder b, Matrix4f m, float r, float y, float turn, float u, float v, float a) {
        float ang = turn * Mth.TWO_PI;
        vertex(b, m, Mth.cos(ang) * r, y, Mth.sin(ang) * r, u, v, a);
    }

    private static float clear(Vector3f p) {
        return Mth.clamp((p.length() - NEAR) / FADE, 0.0f, 1.0f);
    }

    /**
     * One corner of a quad, the quad is written with its fourth. Large surfaces turn clear where they pass close to the camera, so
     * the fight stays readable from inside them.
     */
    static void vertex(BufferBuilder b, Matrix4f m, float x, float y, float z, float u, float v, float a) {
        Vector3f p = m.transformPosition(x, y, z, SCRATCH);
        int at = corners * 6;
        QUAD[at] = p.x;
        QUAD[at + 1] = p.y;
        QUAD[at + 2] = p.z;
        QUAD[at + 3] = u;
        QUAD[at + 4] = v;
        QUAD[at + 5] = a * clear(p);
        if (++corners < 4) {
            return;
        }
        corners = 0;
        if (QUAD[5] < CUT && QUAD[11] < CUT && QUAD[17] < CUT && QUAD[23] < CUT) {
            return;
        }
        for (int i = 0; i < QUAD.length; i += 6) {
            b.addVertex(QUAD[i], QUAD[i + 1], QUAD[i + 2]).setUv(QUAD[i + 3], QUAD[i + 4]).setColor(white(QUAD[i + 5]));
        }
    }

    static void sphere(BufferBuilder b, Matrix4f m, float r, float uOff, float vOff, float alpha) {
        int rows = 9;
        float[] rad = new float[rows];
        float[] ys = new float[rows];
        float[] al = new float[rows];
        for (int j = 0; j < rows; j++) {
            float p = Mth.PI * j / (rows - 1);
            rad[j] = Mth.sin(p) * r;
            ys[j] = -Mth.cos(p) * r;
            al[j] = alpha;
        }
        revolve(b, m, rad, ys, al, 14, 3.0f, uOff, 1.5f, vOff, 0.0f);
    }

    /** Quad facing the camera around a camera-relative point, cut down to the visible part of the frame. */
    void billboard(BufferBuilder b, float x, float y, float z, float half, float roll, FxTextures.Sheet sheet, int frame, float alpha) {
        if (alpha < CUT) {
            return;
        }
        float c = Mth.cos(roll) * half;
        float s = Mth.sin(roll) * half;
        int crop = sheet.crop(frame, alpha);
        float u0 = sheet.crops()[crop];
        float v0 = sheet.crops()[crop + 1];
        float u1 = sheet.crops()[crop + 2];
        float v1 = sheet.crops()[crop + 3];
        float left = 2 * u0 - 1;
        float right = 2 * u1 - 1;
        float top = 1 - 2 * v0;
        float bottom = 1 - 2 * v1;
        v0 = (frame + v0) / sheet.frames();
        v1 = (frame + v1) / sheet.frames();
        int col = white(alpha);
        corner(b, x, y, z, left * c - bottom * s, left * s + bottom * c).setUv(u0, v1).setColor(col);
        corner(b, x, y, z, right * c - bottom * s, right * s + bottom * c).setUv(u1, v1).setColor(col);
        corner(b, x, y, z, right * c - top * s, right * s + top * c).setUv(u1, v0).setColor(col);
        corner(b, x, y, z, left * c - top * s, left * s + top * c).setUv(u0, v0).setColor(col);
    }

    private VertexConsumer corner(BufferBuilder b, float x, float y, float z, float r, float u) {
        return b.addVertex(x + camRight.x * r + camUp.x * u, y + camRight.y * r + camUp.y * u, z + camRight.z * r + camUp.z * u);
    }

    /** Keeps big sprites from covering the screen when the camera stands inside an effect. */
    static float nearFade(float x, float y, float z, float half) {
        return Mth.clamp((Mth.sqrt(x * x + y * y + z * z) - half * 0.6f - 0.3f) / (half * 1.6f), 0.0f, 1.0f);
    }

    /** Ribbon segment between two camera-relative points, turned to face the camera. */
    static void ribbon(BufferBuilder b, Vector3f p0, Vector3f p1, float w0, float w1, float u0, float u1, float a0, float a1) {
        a0 *= clear(p0);
        a1 *= clear(p1);
        if (a0 < CUT && a1 < CUT) {
            return;
        }
        Vector3f side = new Vector3f(p1).sub(p0).cross(new Vector3f(p0).add(p1));
        if (side.lengthSquared() < 1.0e-8f) {
            return;
        }
        side.normalize();
        b.addVertex(p0.x - side.x * w0, p0.y - side.y * w0, p0.z - side.z * w0).setUv(u0, 1).setColor(white(a0));
        b.addVertex(p1.x - side.x * w1, p1.y - side.y * w1, p1.z - side.z * w1).setUv(u1, 1).setColor(white(a1));
        b.addVertex(p1.x + side.x * w1, p1.y + side.y * w1, p1.z + side.z * w1).setUv(u1, 0).setColor(white(a1));
        b.addVertex(p0.x + side.x * w0, p0.y + side.y * w0, p0.z + side.z * w0).setUv(u0, 0).setColor(white(a0));
    }
}

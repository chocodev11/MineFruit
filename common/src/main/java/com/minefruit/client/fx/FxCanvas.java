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

    private static final int MAX_LAYERS = 96;
    private static final float NEAR = 0.6f;
    private static final float FADE = 3.0f;
    private static final Vector3f SCRATCH = new Vector3f();

    private final Map<Layer, ByteBufferBuilder> memory = new HashMap<>();
    private final Map<Layer, BufferBuilder> open = new LinkedHashMap<>();
    final Vector3f camRight = new Vector3f();
    final Vector3f camUp = new Vector3f();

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
            if (a0 <= 0.004f && a1 <= 0.004f) {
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

    /** Large surfaces turn clear where they pass close to the camera, so the fight stays readable from inside them. */
    static void vertex(BufferBuilder b, Matrix4f m, float x, float y, float z, float u, float v, float a) {
        Vector3f p = m.transformPosition(x, y, z, SCRATCH);
        b.addVertex(p.x, p.y, p.z).setUv(u, v).setColor(white(a * clear(p)));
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

    /** Quad facing the camera around a camera-relative point; frame picks the row of a vertical flipbook. */
    void billboard(BufferBuilder b, float x, float y, float z, float half, float roll, int frame, int frames, float alpha) {
        float c = Mth.cos(roll) * half;
        float s = Mth.sin(roll) * half;
        float v0 = (float) frame / frames;
        float v1 = (frame + 1.0f) / frames;
        int col = white(alpha);
        corner(b, x, y, z, -c + s, -s - c).setUv(0, v1).setColor(col);
        corner(b, x, y, z, c + s, s - c).setUv(1, v1).setColor(col);
        corner(b, x, y, z, c - s, s + c).setUv(1, v0).setColor(col);
        corner(b, x, y, z, -c - s, -s + c).setUv(0, v0).setColor(col);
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
        Vector3f side = new Vector3f(p1).sub(p0).cross(new Vector3f(p0).add(p1));
        if (side.lengthSquared() < 1.0e-8f) {
            return;
        }
        side.normalize();
        a0 *= clear(p0);
        a1 *= clear(p1);
        b.addVertex(p0.x - side.x * w0, p0.y - side.y * w0, p0.z - side.z * w0).setUv(u0, 1).setColor(white(a0));
        b.addVertex(p1.x - side.x * w1, p1.y - side.y * w1, p1.z - side.z * w1).setUv(u1, 1).setColor(white(a1));
        b.addVertex(p1.x + side.x * w1, p1.y + side.y * w1, p1.z + side.z * w1).setUv(u1, 0).setColor(white(a1));
        b.addVertex(p0.x + side.x * w0, p0.y + side.y * w0, p0.z + side.z * w0).setUv(u0, 0).setColor(white(a0));
    }
}

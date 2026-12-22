package com.minefruit.client.render;

import com.minefruit.MineFruit;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtil;

import java.io.IOException;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The cubes of one bone as plain numbers. GeckoLib turns every cube with a matrix of its own on every frame, twice for a glowing
 * model; here the turns are done once, and each pass keeps only the faces that have pixels in it.
 */
final class BoneMesh {
    private static final int BASE = 1;
    private static final int GLOW = 2;
    /** Normal, then position and uv of four corners, then the axes on which the normal of a flat cube has to stay positive. */
    private static final int FACE = 3 + 4 * 5 + 1;

    private final float[] base;
    private final float[] glow;

    private BoneMesh(float[] base, float[] glow) {
        this.base = base;
        this.glow = glow;
    }

    static Map<GeoBone, BoneMesh> bake(BakedGeoModel model, ResourceLocation texture) {
        Map<GeoBone, BoneMesh> out = new IdentityHashMap<>();
        bake(model.topLevelBones(), Skin.read(texture), out);
        return out;
    }

    /** For a model without a glow mask. */
    static Map<GeoBone, BoneMesh> bake(BakedGeoModel model) {
        Map<GeoBone, BoneMesh> out = new IdentityHashMap<>();
        bake(model.topLevelBones(), new Skin(1, 1, new byte[]{BASE}), out);
        return out;
    }

    private static void bake(List<GeoBone> bones, Skin skin, Map<GeoBone, BoneMesh> out) {
        for (GeoBone bone : bones) {
            FloatArrayList base = new FloatArrayList();
            FloatArrayList glow = new FloatArrayList();
            for (GeoCube cube : bone.getCubes()) {
                add(cube, skin, base, glow);
            }
            out.put(bone, new BoneMesh(base.toFloatArray(), glow.toFloatArray()));
            bake(bone.getChildBones(), skin, out);
        }
    }

    private static void add(GeoCube cube, Skin skin, FloatArrayList base, FloatArrayList glow) {
        PoseStack turn = new PoseStack();
        RenderUtil.translateToPivotPoint(turn, cube);
        RenderUtil.rotateMatrixAroundCube(turn, cube);
        RenderUtil.translateAwayFromPivotPoint(turn, cube);
        boolean flatX = cube.size().x() == 0;
        boolean flatY = cube.size().y() == 0;
        boolean flatZ = cube.size().z() == 0;
        int upright = (flatY || flatZ ? 1 : 0) | (flatX || flatZ ? 2 : 0) | (flatX || flatY ? 4 : 0);
        for (GeoQuad quad : cube.quads()) {
            if (quad == null) {
                continue;
            }
            float[] face = new float[FACE];
            Vector3f v = turn.last().normal().transform(new Vector3f(quad.normal()));
            face[0] = v.x;
            face[1] = v.y;
            face[2] = v.z;
            int i = 3;
            for (GeoVertex corner : quad.vertices()) {
                turn.last().pose().transformPosition(corner.position(), v);
                face[i++] = v.x;
                face[i++] = v.y;
                face[i++] = v.z;
                face[i++] = corner.texU();
                face[i++] = corner.texV();
            }
            face[i] = upright;
            int passes = skin.passes(quad.vertices());
            if ((passes & BASE) != 0) {
                base.addElements(base.size(), face);
            }
            if ((passes & GLOW) != 0) {
                glow.addElements(glow.size(), face);
            }
        }
    }

    /** Position in pixels and uv for each corner of the base faces. */
    float[] corners() {
        float[] out = new float[base.length / FACE * 20];
        for (int i = 0; i < out.length; i++) {
            out[i] = base[i / 20 * FACE + 3 + i % 20] * (i % 5 < 3 ? 16 : 1);
        }
        return out;
    }

    /** Three numbers for each base face. */
    float[] normals() {
        float[] out = new float[base.length / FACE * 3];
        for (int i = 0; i < out.length; i++) {
            out[i] = base[i / 3 * FACE + i % 3];
        }
        return out;
    }

    void draw(PoseStack.Pose pose, VertexConsumer out, boolean glowing, int light, int overlay, int colour) {
        float[] f = glowing ? glow : base;
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        float m00 = m.m00(), m01 = m.m01(), m02 = m.m02();
        float m10 = m.m10(), m11 = m.m11(), m12 = m.m12();
        float m20 = m.m20(), m21 = m.m21(), m22 = m.m22();
        float m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
        for (int at = 0; at < f.length; at += FACE) {
            float nx = n.m00 * f[at] + n.m10 * f[at + 1] + n.m20 * f[at + 2];
            float ny = n.m01 * f[at] + n.m11 * f[at + 1] + n.m21 * f[at + 2];
            float nz = n.m02 * f[at] + n.m12 * f[at + 1] + n.m22 * f[at + 2];
            int upright = (int) f[at + FACE - 1];
            if (upright != 0) {
                nx = (upright & 1) != 0 ? Math.abs(nx) : nx;
                ny = (upright & 2) != 0 ? Math.abs(ny) : ny;
                nz = (upright & 4) != 0 ? Math.abs(nz) : nz;
            }
            for (int p = at + 3; p < at + 23; p += 5) {
                float x = f[p];
                float y = f[p + 1];
                float z = f[p + 2];
                out.addVertex(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31, m02 * x + m12 * y + m22 * z + m32,
                        colour, f[p + 3], f[p + 4], overlay, light, nx, ny, nz);
            }
        }
    }

    /** Which pixels each pass shows: GeckoLib cuts the pixels of the glow mask out of the base texture. */
    private record Skin(int width, int height, byte[] pixels) {
        static Skin read(ResourceLocation texture) {
            ResourceManager files = Minecraft.getInstance().getResourceManager();
            ResourceLocation mask = texture.withPath(path -> path.replace(".png", "_glowmask.png"));
            try (var baseFile = files.open(texture); var maskFile = files.open(mask);
                 NativeImage base = NativeImage.read(baseFile); NativeImage glow = NativeImage.read(maskFile)) {
                byte[] pixels = new byte[base.getWidth() * base.getHeight()];
                for (int i = 0; i < pixels.length; i++) {
                    int x = i % base.getWidth();
                    int y = i / base.getWidth();
                    pixels[i] = (byte) (glow.getPixelRGBA(x, y) != 0 ? GLOW : base.getPixelRGBA(x, y) >>> 24 != 0 ? BASE : 0);
                }
                return new Skin(base.getWidth(), base.getHeight(), pixels);
            } catch (IOException e) {
                MineFruit.LOGGER.warn("Could not read {} with its glow mask, every face is drawn in both passes", texture, e);
                return new Skin(1, 1, new byte[]{BASE | GLOW});
            }
        }

        int passes(GeoVertex[] corners) {
            float u0 = 1, v0 = 1, u1 = 0, v1 = 0;
            for (GeoVertex c : corners) {
                u0 = Math.min(u0, c.texU());
                v0 = Math.min(v0, c.texV());
                u1 = Math.max(u1, c.texU());
                v1 = Math.max(v1, c.texV());
            }
            int right = Mth.clamp(Mth.ceil(u1 * width - 0.01f), 1, width);
            int bottom = Mth.clamp(Mth.ceil(v1 * height - 0.01f), 1, height);
            int found = 0;
            for (int y = Mth.clamp(Mth.floor(v0 * height + 0.01f), 0, bottom - 1); y < bottom; y++) {
                for (int x = Mth.clamp(Mth.floor(u0 * width + 0.01f), 0, right - 1); x < right; x++) {
                    found |= pixels[y * width + x];
                }
            }
            return found;
        }
    }
}

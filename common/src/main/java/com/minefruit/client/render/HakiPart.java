package com.minefruit.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Faces of a model that the metal shader can draw: it wants to know the place of every point on its face and the size of the face. */
final class HakiPart {
    /** Normal and half the size of the face, then position, uv and place on the face for four corners. Sizes are in pixels. */
    private static final int FACE = 5 + 4 * 7;
    private static final float EVERYWHERE = 16.0f;

    /** Tells how far the border of the aura has passed a point of the model, in pixels. */
    interface Front {
        Front PASSED = (x, y) -> EVERYWHERE;

        float at(float x, float y);
    }

    private static int made;

    private final float[] faces;
    private final int number = made++ & 7;              // so the arcs do not run alike on all parts

    /** Corners are x, y, z, u and v; sizes stay 0 for a model of many small pieces, which gets no light on its edges. */
    HakiPart(float[] corners, float[] normals, boolean sized) {
        faces = new float[normals.length / 3 * FACE];
        for (int i = 0; i < normals.length / 3; i++) {
            int f = i * FACE;
            int c = i * 20;
            System.arraycopy(normals, i * 3, faces, f, 3);
            float w = sized ? length(corners, c, c + 5) * 0.5f : 0.0f;
            float h = sized ? length(corners, c + 5, c + 10) * 0.5f : 0.0f;
            faces[f + 3] = w;
            faces[f + 4] = h;
            for (int k = 0; k < 4; k++) {
                int p = f + 5 + k * 7;
                System.arraycopy(corners, c + k * 5, faces, p, 5);
                faces[p + 5] = sized ? k == 1 || k == 2 ? w : -w : corners[c + k * 5];
                faces[p + 6] = sized ? k > 1 ? h : -h : corners[c + k * 5 + 1];
            }
        }
    }

    private static float length(float[] corners, int a, int b) {
        return Vector3f.distance(corners[a], corners[a + 1], corners[a + 2], corners[b], corners[b + 1], corners[b + 2]);
    }

    static HakiPart of(ModelPart part) {
        Corners corners = new Corners();
        // the first box of the part itself
        part.visit(new PoseStack(), (pose, path, index, cube) -> {
            if (corners.normals.isEmpty()) {
                cube.compile(new PoseStack().last(), corners, 0, 0, -1);
            }
        });
        return new HakiPart(corners.places.toFloatArray(), corners.normals.toFloatArray(), true);
    }

    /**
     * Flare goes from 0 to 1. A solid part has no holes, so the sides that face away from the camera can be left out.
     */
    void draw(PoseStack.Pose pose, VertexConsumer out, Front front, boolean solid, float flare, int light, int overlay, int rgb, boolean plain) {
        Matrix4f m = pose.pose();
        Vector3f at = new Vector3f();
        Vector3f normal = new Vector3f();
        // block light and sky light from 0 to 15, one after the other in the two halves
        int bits = (light >> 4 & 15) << 8 | (light >> 20 & 15) << 24 | Math.round(flare * 15) << 28 | number << 13 | (overlay == OverlayTexture.NO_OVERLAY ? 0 : 1 << 12);
        boolean cull = solid && HakiHalo.possible();
        for (int f = 0; f < faces.length; f += FACE) {
            pose.normal().transform(normal.set(faces[f], faces[f + 1], faces[f + 2]));
            if (cull && m.transformPosition(faces[f + 5] / 16, faces[f + 6] / 16, faces[f + 7] / 16, at).dot(normal) > 0) {
                continue;
            }
            int size = bits | Math.min(255, Math.round(faces[f + 3] * 4)) | Math.min(255, Math.round(faces[f + 4] * 4)) << 16;
            for (int p = f + 5; p < f + FACE; p += 7) {
                m.transformPosition(faces[p] / 16, faces[p + 1] / 16, faces[p + 2] / 16, at);
                if (plain) {
                    out.addVertex(at.x, at.y, at.z, rgb, faces[p + 3], faces[p + 4], overlay, light, normal.x, normal.y, normal.z);
                    continue;
                }
                int passed = Mth.clamp(Math.round(127 + front.at(faces[p], faces[p + 1]) * 8), 0, 255);
                out.addVertex(at.x, at.y, at.z, passed << 24 | rgb & 0xFFFFFF, faces[p + 3], faces[p + 4],
                        Math.round(faces[p + 5] * 64) & 0xFFFF | Math.round(faces[p + 6] * 64) << 16, size, normal.x, normal.y, normal.z);
            }
        }
    }

    /** Takes down what a box draws. */
    private static final class Corners implements VertexConsumer {
        private final FloatArrayList places = new FloatArrayList();
        private final FloatArrayList normals = new FloatArrayList();

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            if (places.size() % 20 == 0) {
                normals.addElements(normals.size(), new float[]{nx, ny, nz});
            }
            places.addElements(places.size(), new float[]{x * 16, y * 16, z * 16, u, v});
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            throw new UnsupportedOperationException();
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }
}

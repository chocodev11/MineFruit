package com.minefruit.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Soft light around the outline of a box as the camera sees it. Each edge between a side that faces the camera and one that does not
 * gets a strip that turns towards the camera, and each corner of the outline a round piece between two strips.
 */
final class HakiHalo {
    /** Ends of the twelve edges, as numbers of corners, and the two sides that meet there. */
    private static final int[][] EDGES = {
            {0, 1, 2, 4}, {2, 3, 3, 4}, {4, 5, 2, 5}, {6, 7, 3, 5},
            {0, 2, 0, 4}, {1, 3, 1, 4}, {4, 6, 0, 5}, {5, 7, 1, 5},
            {0, 4, 0, 2}, {1, 5, 1, 2}, {2, 6, 0, 3}, {3, 7, 1, 3}};
    private static final float SHEET_EDGE = 0.5f / 64;
    /** From here on the light is too small to see and fades out, in blocks. */
    private static final float FAR = 40.0f;
    private static final float GONE = 52.0f;

    private static final Vector3f[] CORNERS = new Vector3f[8];
    private static final Vector3f[] OUTWARDS = new Vector3f[8];     // of the first strip that ends at a corner
    private static final boolean[] VISIBLE = new boolean[6];
    private static final Vector3f MIDDLE = new Vector3f();
    private static final Vector3f LEAN = new Vector3f();
    private static final Vector3f OUT = new Vector3f();
    private static final Vector3f TIP = new Vector3f();
    private static final Vector3f SCRATCH = new Vector3f();
    private static final Vector3f NEXT = new Vector3f();
    private static final Vector3f ACROSS = new Vector3f();          // of the picture, to the right and up
    private static final Vector3f UPWARDS = new Vector3f();
    private static float blaze;

    static {
        for (int i = 0; i < 8; i++) {
            CORNERS[i] = new Vector3f();
            OUTWARDS[i] = new Vector3f();
        }
    }

    private HakiHalo() {
    }

    /** Whether the picture is drawn from a point, so there is an outline to find. */
    static boolean possible() {
        return RenderSystem.getVertexSorting() != VertexSorting.ORTHOGRAPHIC_Z;
    }

    /** Colour of the light at a distance, clear when there is nothing left to see. */
    static int fade(int argb, float distance) {
        return distance <= FAR ? argb : Math.round((argb >>> 24) * Math.max(0.0f, (GONE - distance) / (GONE - FAR))) << 24 | argb & 0xFFFFFF;
    }

    /** Sizes are in blocks. The tips of the light are moved by the lean, like flames in the wind. Back pushes the light away from the camera, so it stays behind the parts of the body next to it. */
    static void box(Matrix4f m, VertexConsumer out, float x0, float y0, float z0, float x1, float y1, float z1, float width, Vector3f lean, float back, int number, int color) {
        box(m, out, x0, y0, z0, x1, y1, z1, width, lean, back, number, color, 0.0f);
    }

    /** With a blaze of up to 1 the light turns into flames with a sharp outline. */
    static void box(Matrix4f m, VertexConsumer out, float x0, float y0, float z0, float x1, float y1, float z1, float width, Vector3f lean, float back, int number, int color, float blaze) {
        HakiHalo.blaze = blaze;
        MIDDLE.zero();
        for (int i = 0; i < 8; i++) {
            m.transformPosition((i & 1) == 0 ? x0 : x1, (i & 2) == 0 ? y0 : y1, (i & 4) == 0 ? z0 : z1, CORNERS[i]);
            MIDDLE.add(CORNERS[i]);
            OUTWARDS[i].zero();
        }
        MIDDLE.div(8);
        float distance = MIDDLE.length();
        int argb = fade(color, distance);
        if (distance < 0.3f || argb >>> 24 == 0) {
            return;
        }
        LEAN.set(lean);
        if (blaze > 0.0f) {
            MIDDLE.cross(0.0f, 1.0f, 0.0f, ACROSS).normalize().cross(MIDDLE, UPWARDS).normalize();
        }
        for (int side = 0; side < 6; side++) {
            // the middle of a side is as far from the middle of the box as half of two opposite corners
            SCRATCH.set(CORNERS[side % 2 << side / 2]).sub(CORNERS[(1 - side % 2) << side / 2]).normalize();
            VISIBLE[side] = SCRATCH.dot(CORNERS[side % 2 << side / 2]) < 0;
        }
        float push = 1 + back / distance;
        for (int[] edge : EDGES) {
            if (VISIBLE[edge[2]] == VISIBLE[edge[3]]) {
                continue;
            }
            Vector3f a = CORNERS[edge[0]];
            Vector3f b = CORNERS[edge[1]];
            b.sub(a, OUT).cross(SCRATCH.set(a).add(b)).normalize();
            if (OUT.dot(SCRATCH.mul(0.5f).sub(MIDDLE)) < 0) {
                OUT.negate();
            }
            int length = Math.round(a.distance(b) * 1024);
            int from = number << 22;
            point(out, a, null, width, push, 0, 0, from, argb);
            point(out, b, null, width, push, 0, 0, from | length, argb);
            point(out, b, OUT, width, push, 1, 0, from | length, argb);
            point(out, a, OUT, width, push, 1, 0, from, argb);
            corner(out, edge[0], width, push, from, argb);
            corner(out, edge[1], width, push, from | length, argb);
        }
    }

    /** Closes the gap at a corner once both of its strips are known. */
    private static void corner(VertexConsumer out, int corner, float width, float push, int along, int argb) {
        Vector3f first = OUTWARDS[corner];
        if (first.lengthSquared() == 0) {
            first.set(OUT);
            return;
        }
        float cos = first.dot(OUT);
        if (cos > 0.999f || cos < -0.9f) {
            return;
        }
        first.add(OUT, TIP).div(1 + cos);
        float sin = (float) Math.sqrt(1 - cos * cos);
        // the turn is spread over the quarter of a circle that the sheet holds
        point(out, CORNERS[corner], null, width, push, 0, 0, along, argb);
        point(out, CORNERS[corner], first, width, push, 1, 0, along, argb);
        point(out, CORNERS[corner], TIP, width, push, 1, sin / (1 + cos), along, argb);
        if (cos >= 0) {
            point(out, CORNERS[corner], OUT, width, push, cos, sin, along, argb);
        } else {
            NEXT.set(OUT);
            point(out, CORNERS[corner], NEXT, width, push, 0, 1, along, argb);
        }
    }

    private static void point(VertexConsumer out, Vector3f from, Vector3f way, float width, float push, float u, float v, int along, int argb) {
        SCRATCH.set(from);
        if (way != null) {
            SCRATCH.fma(width, way).add(LEAN);
        }
        // place in the picture in 1/32 pixels; both directions stand at a right angle to the one of the middle, so it is at 0
        int spot = blaze > 0.0f ? Math.round(SCRATCH.dot(ACROSS) * 512) & 0xFFFF | Math.round(SCRATCH.dot(UPWARDS) * 512) << 16 : 0;
        SCRATCH.mul(push);
        if (HakiShaders.plain()) {
            out.addVertex(SCRATCH.x, SCRATCH.y, SCRATCH.z, argb, inSheet(u), inSheet(v), OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, 0, 1, 0);
        } else {
            out.addVertex(SCRATCH.x, SCRATCH.y, SCRATCH.z, argb, inSheet(u), inSheet(v), along, spot, blaze, 0, 0);
        }
    }

    private static float inSheet(float at) {
        return Math.max(SHEET_EDGE, Math.min(1 - SHEET_EDGE, at));
    }
}

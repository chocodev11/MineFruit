package com.minefruit.client.render;

import com.minefruit.MineFruit;
import com.minefruit.sword.BloxSwordItem;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TieredItem;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** From the second tier on, the Ironward Aura also coats the weapon in the hand. */
public final class HakiBlade {
    private static final float HALO = 2.6f;             // width of the light in pixels
    private static final float BACK = 0.05f;
    private static final int DOTS = 4;                  // of a halo sheet for each pixel of the model

    /** The metal, and a sheet with the light around the outline that stands in the middle of the blade. Places are in pixels. */
    private record Mesh(HakiPart metal, boolean upright, float x0, float y0, float x1, float y1, float z, ResourceLocation halo) {
        /** Way from the grip to a point along the blade: pictures of weapons lie across, sculptures stand. */
        float along(float x, float y) {
            return upright ? y - y0 : (x - x0 + y - y0) * 0.7f;
        }
    }

    private static final Map<BakedModel, Mesh> MESHES = new IdentityHashMap<>();
    private static HakiLooks.Look held;                 // aura on the weapon that is being drawn, null for all other items

    private HakiBlade() {
    }

    /** Items drawn from now on until release belong to this hand. */
    public static void hold(LivingEntity entity, ItemStack stack) {
        HakiLooks.Look look = HakiLooks.get(entity.getUUID());
        held = look.reach() > 0.7f && isWeapon(stack) ? look : null;
    }

    public static void release() {
        held = null;
    }

    private static boolean isWeapon(ItemStack stack) {
        return stack.getItem() instanceof BloxSwordItem || stack.getItem() instanceof TieredItem || stack.getItem() instanceof ProjectileWeaponItem
                || stack.getItem() instanceof MaceItem;
    }

    /** Draws the coat of a model and tells whether it hides all of the model. */
    public static boolean coat(BakedModel model, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (held == null) {
            return false;
        }
        Mesh mesh = MESHES.computeIfAbsent(model, HakiBlade::bake);
        float spread = Mth.clamp((held.reach() - 0.7f) / 0.3f, 0.0f, 1.0f);
        boolean plain = HakiShaders.plain();
        float border = Mth.lerp(spread, 0.0f, mesh.along(mesh.x1, mesh.y1) + 16.0f);
        mesh.metal.draw(poseStack.last(), buffers.getBuffer(HakiShaders.metal(InventoryMenu.BLOCK_ATLAS)), (x, y) -> border - mesh.along(x, y), false, held.flare(true), light, overlay,
                plain ? HakiShaders.steel(held.color()) : held.color().rgb, plain);
        if (HakiShaders.halos()) {
            VertexConsumer out = HakiShaders.halo(buffers, mesh.halo);
            int argb = Math.round((200 + 55 * held.flare(true)) * spread) << 24 | held.color().rgb;
            corner(mesh, poseStack.last(), out, 0, 0, argb);
            corner(mesh, poseStack.last(), out, 1, 0, argb);
            corner(mesh, poseStack.last(), out, 1, 1, argb);
            corner(mesh, poseStack.last(), out, 0, 1, argb);
        }
        return plain || spread == 1.0f;
    }

    private static void corner(Mesh mesh, PoseStack.Pose pose, VertexConsumer out, int u, int v, int argb) {
        float x = u == 0 ? mesh.x0 - HALO : mesh.x1 + HALO;
        float y = v == 0 ? mesh.y0 - HALO : mesh.y1 + HALO;
        Vector3f at = pose.pose().transformPosition(x / 16, y / 16, mesh.z / 16, new Vector3f());
        // thin blades lie in the same plane, so the light has to be a little behind
        at.mul(1 + BACK / at.length());
        out.addVertex(at.x, at.y, at.z, HakiHalo.fade(argb, at.length()), u, v, HakiShaders.plain() ? OverlayTexture.NO_OVERLAY : Math.round(mesh.along(x, y) * 64) & 0xFFFF, LightTexture.FULL_BRIGHT, 0, 1, 0);
    }

    private static Mesh bake(BakedModel model) {
        List<BakedQuad> quads = new ArrayList<>(model.getQuads(null, null, RandomSource.create(42L)));
        for (Direction side : Direction.values()) {
            quads.addAll(model.getQuads(null, side, RandomSource.create(42L)));
        }
        float[] corners = new float[quads.size() * 20];
        float[] normals = new float[quads.size() * 3];
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        float[] low = {1000, 1000, 1000};
        float[] high = {-1000, -1000, -1000};
        for (int i = 0; i < quads.size(); i++) {
            int[] data = quads.get(i).getVertices();
            int stride = data.length / 4;
            int c = i * 20;
            for (int p = 0; p < 20; p++) {
                int k = p % 5;
                corners[c + p] = Float.intBitsToFloat(data[p / 5 * stride + (k < 3 ? k : k + 1)]) * (k < 3 ? 16 : 1);
                if (k < 3) {
                    low[k] = Math.min(low[k], corners[c + p]);
                    high[k] = Math.max(high[k], corners[c + p]);
                }
            }
            a.set(corners[c + 10] - corners[c], corners[c + 11] - corners[c + 1], corners[c + 12] - corners[c + 2]);
            b.set(corners[c + 15] - corners[c + 5], corners[c + 16] - corners[c + 6], corners[c + 17] - corners[c + 7]);
            a.cross(b).normalize();
            normals[i * 3] = a.x;
            normals[i * 3 + 1] = a.y;
            normals[i * 3 + 2] = a.z;
        }
        ResourceLocation sheet = MineFruit.id("haki/blade_" + MESHES.size());
        Minecraft.getInstance().getTextureManager().register(sheet, new DynamicTexture(halo(quads, corners, low, high)));
        return new Mesh(new HakiPart(corners, normals, false), model.isGui3d(), low[0], low[1], high[0], high[1], (low[2] + high[2]) / 2, sheet);
    }

    /** Distance from the outline of the model as it looks from the side. */
    private static NativeImage halo(List<BakedQuad> quads, float[] corners, float[] low, float[] high) {
        int width = Mth.ceil((high[0] - low[0] + 2 * HALO) * DOTS);
        int height = Mth.ceil((high[1] - low[1] + 2 * HALO) * DOTS);
        float dotX = (high[0] - low[0] + 2 * HALO) / width;
        float dotY = (high[1] - low[1] + 2 * HALO) / height;
        float[] far = new float[width * height];
        Arrays.fill(far, 1000.0f);
        for (int i = 0; i < quads.size(); i++) {
            fill(far, width, height, corners, i * 20, quads.get(i).getSprite(), low[0] - HALO, low[1] - HALO, dotX, dotY);
        }
        // one sweep down and one up hand the distance on from dot to dot
        for (int i = 0; i < far.length; i++) {
            spread(far, width, i, -1);
        }
        for (int i = far.length - 1; i >= 0; i--) {
            spread(far, width, i, 1);
        }
        NativeImage image = new NativeImage(width, height, false);
        for (int i = 0; i < far.length; i++) {
            image.setPixelRGBA(i % width, i / width, HakiShaders.nearness(far[i] / DOTS / HALO));
        }
        return image;
    }

    private static void spread(float[] far, int width, int i, int way) {
        int x = i % width;
        for (int dx = -1; dx <= 1; dx++) {
            int from = i + way * width + dx;
            if (x + dx >= 0 && x + dx < width && from >= 0 && from < far.length) {
                far[i] = Math.min(far[i], far[from] + (dx == 0 ? 1.0f : 1.414f));
            }
        }
        if (x + way >= 0 && x + way < width) {
            far[i] = Math.min(far[i], far[i + way] + 1.0f);
        }
    }

    /** Marks the dots that a face hides, apart from its clear pixels. */
    private static void fill(float[] far, int width, int height, float[] f, int c, TextureAtlasSprite sprite, float left, float bottom, float dotX, float dotY) {
        // every face is a parallelogram, so two of its sides lead to each point
        float ax = f[c + 5] - f[c], ay = f[c + 6] - f[c + 1], bx = f[c + 15] - f[c], by = f[c + 16] - f[c + 1];
        float area = ax * by - ay * bx;
        if (Math.abs(area) < 1.0e-3f) {
            return;
        }
        float x0 = Math.min(Math.min(f[c], f[c + 5]), Math.min(f[c + 10], f[c + 15]));
        float x1 = Math.max(Math.max(f[c], f[c + 5]), Math.max(f[c + 10], f[c + 15]));
        float y0 = Math.min(Math.min(f[c + 1], f[c + 6]), Math.min(f[c + 11], f[c + 16]));
        float y1 = Math.max(Math.max(f[c + 1], f[c + 6]), Math.max(f[c + 11], f[c + 16]));
        int right = Math.min(width - 1, (int) ((x1 - left) / dotX));
        int top = Math.min(height - 1, (int) ((y1 - bottom) / dotY));
        for (int j = Math.max(0, (int) ((y0 - bottom) / dotY)); j <= top; j++) {
            for (int i = Math.max(0, (int) ((x0 - left) / dotX)); i <= right; i++) {
                float x = left + (i + 0.5f) * dotX - f[c];
                float y = bottom + (j + 0.5f) * dotY - f[c + 1];
                float s = (x * by - y * bx) / area;
                float t = (y * ax - x * ay) / area;
                if (s < 0 || s > 1 || t < 0 || t > 1) {
                    continue;
                }
                float u = (Mth.lerp(s, f[c + 3], f[c + 8]) + t * (f[c + 18] - f[c + 3]) - sprite.getU0()) / (sprite.getU1() - sprite.getU0());
                float v = (Mth.lerp(s, f[c + 4], f[c + 9]) + t * (f[c + 19] - f[c + 4]) - sprite.getV0()) / (sprite.getV1() - sprite.getV0());
                int w = sprite.contents().width();
                int h = sprite.contents().height();
                if (!sprite.contents().isTransparent(0, Mth.clamp((int) (u * w), 0, w - 1), Mth.clamp((int) (v * h), 0, h - 1))) {
                    far[j * width + i] = 0.0f;
                }
            }
        }
    }

    /** A resource reload makes new models. */
    static void clear() {
        MESHES.clear();
    }
}

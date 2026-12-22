package com.minefruit.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

/** The eyes of a player glow while the Farsight Aura is on. */
public class SenseEyes extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final int SKIN_SIZE = 64;
    private static final long LOADING = 1500L;          // a skin may still be on its way to the graphics card when it is first used

    /** The eye on the left half of the face, in pixels from its corner; the other one mirrors it. Raised when the hat layer covers it, also a thick one. */
    private record Eye(int x0, int x1, int y0, int y1, boolean raised) {
        private static final Eye USUAL = new Eye(1, 3, 4, 5, true);
    }

    private static final class Skin {
        private final long seen = Util.getMillis();
        private Eye eye;
    }

    private static final Map<ResourceLocation, Skin> SKINS = new HashMap<>();

    public SenseEyes(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        Eye eye = eye(player.getSkin().texture());        // looked up long before it glows, see LOADING
        float light = HakiLooks.get(player.getUUID()).eyes();
        if (light <= 0.0f || player.isInvisible() || player.isSpectator()) {
            return;
        }
        boolean plain = HakiShaders.plain();
        // light spreads from the eyes to the side
        float wide = plain || HakiShaders.detail() == 0 ? 0.0f : 3.0f;
        float high = plain || HakiShaders.detail() == 0 ? 0.0f : 2.0f;
        float z = (eye.raised && player.isModelPartShown(PlayerModelPart.HAT) ? -4.8f : -4.06f) / 16;
        float w = (eye.x1 - eye.x0) * 0.5f;
        float h = (eye.y1 - eye.y0) * 0.5f;
        int color = Math.round(Math.min(1.0f, light) * 255) << 24 | Senses.COLOR;
        poseStack.pushPose();
        getParentModel().head.translateAndRotate(poseStack);
        VertexConsumer out = HakiShaders.eye(buffer);
        for (int side = -1; side <= 1; side += 2) {
            float x = (4 - eye.x0 - w) * side;
            float y = eye.y0 + h - 8;
            for (int corner = 0; corner < 4; corner++) {
                float dx = (corner == 1 || corner == 2 ? -1 : 1) * (w + wide);
                float dy = (corner > 1 ? 1 : -1) * (h + high);
                out.addVertex(poseStack.last(), (x + dx) / 16, (y + dy) / 16, z).setColor(color).setUv(dx * side, dy)
                        .setOverlay(plain ? OverlayTexture.NO_OVERLAY : Math.round(w * 16) | Math.round(h * 16) << 16)
                        .setLight(LightTexture.FULL_BRIGHT).setNormal(poseStack.last(), 0, 0, -1);
            }
        }
        poseStack.popPose();
    }

    private static Eye eye(ResourceLocation texture) {
        Skin skin = SKINS.computeIfAbsent(texture, key -> new Skin());
        if (skin.eye == null && Util.getMillis() - skin.seen > LOADING) {
            skin.eye = find(texture);
        }
        return skin.eye == null ? Eye.USUAL : skin.eye;
    }

    private static Eye find(ResourceLocation texture) {
        RenderSystem.bindTexture(Minecraft.getInstance().getTextureManager().getTexture(texture).getId());
        if (GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH) != SKIN_SIZE
                || GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT) != SKIN_SIZE) {
            return Eye.USUAL;
        }
        try (NativeImage image = new NativeImage(SKIN_SIZE, SKIN_SIZE, false)) {
            image.downloadTexture(0, false);
            return find(image);
        }
    }

    /**
     * Eyes differ from the skin between them on both sides of the face, and mostly have a white and a dark half. Hair and brows differ
     * too, but not within themselves.
     */
    private static Eye find(NativeImage image) {
        int[][] face = new int[8][8];
        for (int i = 0; i < 64; i++) {
            int hat = image.getPixelRGBA(40 + i % 8, 8 + i / 8);
            face[i / 8][i % 8] = hat >>> 24 > 127 ? hat : image.getPixelRGBA(8 + i % 8, 8 + i / 8);
        }
        float[] scores = new float[8];
        int row = 4;
        for (int y = 2; y < 7; y++) {
            int[] line = face[y];
            float parts = Math.min(apart(line[1], line[2]), apart(line[6], line[5]));
            scores[y] = differs(line, 1) + differs(line, 2) + parts - 1.5f * apart(line[3], line[4]);
            if (scores[y] > scores[row]) {
                row = y;
            }
        }
        if (scores[row] < 0.35f) {
            return Eye.USUAL;
        }
        int y0 = scores[row - 1] > scores[row] * 0.7f ? row - 1 : row;
        int y1 = y0 == row && scores[row + 1] > scores[row] * 0.7f ? row + 1 : row;
        float outer = differs(face[row], 1);
        float inner = differs(face[row], 2);
        int x0 = outer < inner * 0.3f ? 2 : 1;
        int x1 = inner < outer * 0.3f ? 1 : 2;
        return new Eye(x0, x1 + 1, y0, y1 + 1, image.getPixelRGBA(40 + x0, 8 + row) >>> 24 > 127 || image.getPixelRGBA(40 + x1, 8 + row) >>> 24 > 127);
    }

    /** How much a pixel and its mirror image differ from the bridge of the nose. */
    private static float differs(int[] line, int x) {
        return Math.min(apart(line[x], line[3]), apart(line[7 - x], line[4]));
    }

    private static float apart(int a, int b) {
        return (Math.abs((a & 255) - (b & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a >> 16 & 255) - (b >> 16 & 255))) / 765.0f;
    }

    static void clear() {
        SKINS.clear();
    }
}

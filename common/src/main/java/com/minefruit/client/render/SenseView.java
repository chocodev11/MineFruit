package com.minefruit.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws what the Farsight Aura notices. The bodies are drawn once more into a picture of their own, which knows what the world hides of
 * them, and a single pass turns that picture into light on the screen. The images that players leave behind go the same way. Nothing runs while
 * there is nothing to show.
 */
public final class SenseView {
    private static final float NEAR = 0.05f;                // see GameRenderer.getProjectionMatrix
    private static final float GLOW = 8.0f / 1080;          // width of the light around a body, in heights of the screen
    private static final float MIDDLE_GRADE = 0.3f;         // how much colour the world loses in the middle and at the edge of the screen
    private static final float EDGE_GRADE = 0.75f;

    private static final FaceCatcher CAUGHT = new FaceCatcher();
    private static final List<AABB> BOUNDS = new ArrayList<>();
    private static RenderTarget picture;

    private SenseView() {
    }

    /** Whether this pass draws an entity, so it does not need the outline of the game. */
    public static boolean shows(Entity entity) {
        return Senses.sees(entity) && !HakiShaders.plain() && Minecraft.getInstance().levelRenderer.entityTarget() != null;
    }

    public static MultiBufferSource watch(Entity entity, MultiBufferSource drawn) {
        if (!shows(entity)) {
            return drawn;
        }
        int strength = Math.round(Senses.strength((LivingEntity) entity) * 255);
        if (strength == 0) {
            return drawn;
        }
        BOUNDS.add(entity.getBoundingBoxForCulling().inflate(1.0 + entity.getBbWidth() * 0.5));
        return CAUGHT.around(drawn, strength << 24 | Senses.color(entity));
    }

    /** At the end of the world, before the hand is drawn. */
    public static void finish(Camera camera, Matrix4f view, Matrix4f projection, float partialTick) {
        Ghosts.prepare(camera, partialTick, BOUNDS);
        float wave = HakiShaders.detail() > 0 && !HakiShaders.plain() ? Senses.wave() : -1.0f;
        float flash = HakiShaders.plain() ? 0.0f : Senses.flash();
        float grade = HakiShaders.detail() > 0 && !HakiShaders.plain() ? Senses.grade() : 0.0f;
        boolean nothing = BOUNDS.isEmpty() && wave < 0 && flash <= 0.002f;
        if (nothing && grade <= 0.01f) {
            return;
        }
        List<FaceCatcher.Faces> bodies = CAUGHT.take();
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = mc.getMainRenderTarget();
        int smaller = HakiShaders.detail() == 0 ? 2 : 1;
        prepare(main.width / smaller, main.height / smaller);
        Matrix4f toScreen = projection.mul(view, new Matrix4f());
        Vec3 middle = mc.player.getPosition(partialTick).add(0, mc.player.getBbHeight() * 0.5, 0).subtract(camera.getPosition());
        for (ShaderInstance shader : new ShaderInstance[]{HakiShaders.wave, HakiShaders.grade}) {
            shader.safeGetUniform("ToWorld").set(toScreen.invert(new Matrix4f()));
            shader.safeGetUniform("Middle").set((float) middle.x, (float) middle.y, (float) middle.z);
            shader.safeGetUniform("Radius").set(wave);
        }
        if (grade > 0.01f) {
            grade(main, grade);
        }
        if (nothing) {
            return;
        }

        RenderSystem.depthMask(true);
        picture.clear(Minecraft.ON_OSX);
        picture.bindWrite(true);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        if (wave >= 0) {
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            setColor(Senses.waveStrength());
            RenderSystem.setShaderTexture(1, HakiShaders.NOISE);
            screen(HakiShaders.wave, main.getDepthTextureId());
            RenderSystem.depthMask(true);
        }

        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(515);
        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix().set(view);
        RenderSystem.applyModelViewMatrix();
        ShaderInstance body = HakiShaders.body;
        for (ShaderInstance shader : new ShaderInstance[]{body, HakiShaders.ghost}) {
            shader.safeGetUniform("Size").set((float) picture.width, (float) picture.height);
            shader.safeGetUniform("Planes").set(NEAR, mc.gameRenderer.getDepthFar());
        }
        RenderSystem.setShader(() -> body);
        RenderSystem.setShaderTexture(1, main.getDepthTextureId());
        for (FaceCatcher.Faces faces : bodies) {
            RenderSystem.setShaderTexture(0, faces.texture());
            BufferUploader.drawWithShader(faces.mesh());
        }
        Ghosts.draw(camera, view, projection);
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();

        main.bindWrite(true);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        float reach = Math.max(2.5f, GLOW * picture.height);
        if (wave < 0 && flash <= 0.002f) {
            frame(camera.getPosition(), toScreen, main, Math.round(reach * smaller * 2.5f) + 2);
        }
        ShaderInstance light = HakiShaders.light;
        light.safeGetUniform("Size").set((float) picture.width, (float) picture.height);
        light.safeGetUniform("Reach").set(reach);
        light.safeGetUniform("Detail").set((float) HakiShaders.detail());
        setColor(flash);
        RenderSystem.setShaderTexture(1, HakiShaders.NOISE);
        screen(light, picture.getColorTextureId());

        RenderSystem.disableScissor();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        BOUNDS.clear();
    }

    /** Takes some colour out of the world, so whatever is noticed stands out. The picture is free at that time and as large as the screen. */
    private static void grade(RenderTarget main, float amount) {
        float deep = Math.max(0.0f, amount - 1.0f);
        float settled = Math.min(1.0f, amount);
        HakiShaders.grade.safeGetUniform("Amount").set(Mth.lerp(deep, MIDDLE_GRADE * settled, 0.9f), Mth.lerp(deep, EDGE_GRADE * settled, 1.0f));
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        picture.bindWrite(true);
        RenderSystem.setShaderTexture(1, main.getDepthTextureId());
        screen(HakiShaders.grade, main.getColorTextureId());
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, picture.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height, GL30.GL_COLOR_BUFFER_BIT, GL30.GL_NEAREST);
        main.bindWrite(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
    }

    private static void prepare(int width, int height) {
        if (picture == null) {
            picture = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            picture.setClearColor(0.0f, 0.0f, 0.0f, 0.0f);
        } else if (picture.width != width || picture.height != height) {
            picture.resize(width, height, Minecraft.ON_OSX);
        }
    }

    private static void setColor(float strength) {
        RenderSystem.setShaderColor((Senses.COLOR >> 16 & 255) / 255.0f, (Senses.COLOR >> 8 & 255) / 255.0f, (Senses.COLOR & 255) / 255.0f, strength);
    }

    /** Covers the screen, or the part of it that the scissor leaves. */
    private static void screen(ShaderInstance shader, int texture) {
        BufferBuilder corners = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        corners.addVertex(-1, -1, 0).addVertex(1, -1, 0).addVertex(1, 1, 0).addVertex(-1, 1, 0);
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, texture);
        BufferUploader.drawWithShader(corners.buildOrThrow());
    }

    /** Limits drawing to the part of the screen around the bodies. */
    private static void frame(Vec3 camera, Matrix4f toScreen, RenderTarget main, int margin) {
        float left = 1, bottom = 1, right = -1, top = -1;
        Vector4f at = new Vector4f();
        for (AABB box : BOUNDS) {
            for (int i = 0; i < 8; i++) {
                toScreen.transform(at.set((float) (((i & 1) == 0 ? box.minX : box.maxX) - camera.x), (float) (((i & 2) == 0 ? box.minY : box.maxY) - camera.y),
                        (float) (((i & 4) == 0 ? box.minZ : box.maxZ) - camera.z), 1.0f));
                if (at.w < NEAR) {
                    return;     // reaches behind the camera
                }
                left = Math.min(left, at.x / at.w);
                right = Math.max(right, at.x / at.w);
                bottom = Math.min(bottom, at.y / at.w);
                top = Math.max(top, at.y / at.w);
            }
        }
        int x0 = Math.max(0, (int) ((left + 1) * 0.5f * main.width) - margin);
        int y0 = Math.max(0, (int) ((bottom + 1) * 0.5f * main.height) - margin);
        int x1 = Math.min(main.width, (int) ((right + 1) * 0.5f * main.width) + margin);
        int y1 = Math.min(main.height, (int) ((top + 1) * 0.5f * main.height) + margin);
        RenderSystem.enableScissor(x0, y0, Math.max(0, x1 - x0), Math.max(0, y1 - y0));
    }
}

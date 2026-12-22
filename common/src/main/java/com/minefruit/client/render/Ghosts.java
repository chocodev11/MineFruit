package com.minefruit.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** Images of players that stay behind for a moment and crumble. SenseView puts them on the screen. */
final class Ghosts {
    private static final int MOST = 24;

    private record Wanted(AbstractClientPlayer player, int color, float strength, long life) {
    }

    private record Skin(int texture, VertexBuffer faces) {
    }

    private record Ghost(List<Skin> skins, AABB bounds, Vec3 camera, int color, float strength, long since, long life) {
        private float age() {
            return (Util.getMillis() - since) / (float) life;
        }

        private void close() {
            skins.forEach(skin -> skin.faces.close());
        }
    }

    private static final List<Wanted> WANTED = new ArrayList<>();
    private static final List<Ghost> GHOSTS = new ArrayList<>();
    private static final FaceCatcher CAUGHT = new FaceCatcher();

    private Ghosts() {
    }

    /** The image is taken with the next frame, before the player has moved on. */
    static void leave(AbstractClientPlayer player, int color, float strength, long life) {
        if (!HakiShaders.plain() && !player.isInvisible() && !player.isSpectator() && GHOSTS.size() + WANTED.size() < MOST) {
            WANTED.add(new Wanted(player, color, strength, life));
        }
    }

    /** Takes the images that are due and forgets the old ones; the bounds of those that are left are added to the list. */
    static void prepare(Camera camera, float partialTick, List<AABB> bounds) {
        GHOSTS.removeIf(ghost -> {
            if (ghost.age() < 1.0f) {
                return false;
            }
            ghost.close();
            return true;
        });
        WANTED.forEach(wanted -> take(wanted, camera.getPosition(), partialTick));
        WANTED.clear();
        GHOSTS.forEach(ghost -> bounds.add(ghost.bounds));
    }

    static void draw(Camera camera, Matrix4f view, Matrix4f projection) {
        if (GHOSTS.isEmpty()) {
            return;
        }
        RenderSystem.setShaderTexture(2, HakiShaders.NOISE);
        ShaderInstance shader = HakiShaders.ghost;
        for (Ghost ghost : GHOSTS) {
            float age = ghost.age();
            Vec3 way = ghost.camera.subtract(camera.getPosition());
            Matrix4f place = view.translate((float) way.x, (float) way.y, (float) way.z, new Matrix4f());
            shader.safeGetUniform("Age").set(age);
            RenderSystem.setShaderColor((ghost.color >> 16 & 255) / 255.0f, (ghost.color >> 8 & 255) / 255.0f, (ghost.color & 255) / 255.0f,
                    ghost.strength * Math.min(1.0f, age * 8.0f) * (1.0f - age * age));
            for (Skin skin : ghost.skins) {
                RenderSystem.setShaderTexture(0, skin.texture);
                skin.faces.bind();
                skin.faces.drawWithShader(place, projection, shader);
            }
        }
        VertexBuffer.unbind();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static void take(Wanted wanted, Vec3 camera, float partialTick) {
        AbstractClientPlayer player = wanted.player;
        Vec3 at = player.getPosition(partialTick).subtract(camera);
        Minecraft.getInstance().getEntityRenderDispatcher().render(player, at.x, at.y, at.z, Mth.lerp(partialTick, player.yRotO, player.getYRot()), partialTick,
                new PoseStack(), CAUGHT.around(null, -1), LightTexture.FULL_BRIGHT);
        List<Skin> skins = new ArrayList<>();
        for (FaceCatcher.Faces faces : CAUGHT.take()) {
            VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
            buffer.bind();
            buffer.upload(faces.mesh());
            skins.add(new Skin(faces.texture(), buffer));
        }
        VertexBuffer.unbind();
        GHOSTS.add(new Ghost(skins, player.getBoundingBox().inflate(1.5), camera, wanted.color, wanted.strength, Util.getMillis(), wanted.life));
    }

    static void clear() {
        WANTED.clear();
        GHOSTS.forEach(Ghost::close);
        GHOSTS.clear();
    }
}

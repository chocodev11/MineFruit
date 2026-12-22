package com.minefruit.client.fx;

import com.minefruit.client.CameraShake;
import com.minefruit.fx.FxKind;
import com.minefruit.fx.MeshStep;
import com.minefruit.net.FxPayload;
import com.minefruit.net.FxStopPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Runs the mesh effects. Each loader calls render() from its own world render event. */
public final class FxRenderer {
    private static final int MAX_ACTIVE = 400;
    private static final List<Fx> ACTIVE = new ArrayList<>();
    private static final FxCanvas CANVAS = new FxCanvas();
    private static ClientLevel level;

    private FxRenderer() {
    }

    public static void spawn(FxPayload p) {
        ClientLevel now = Minecraft.getInstance().level;
        if (now == null) {
            return;
        }
        enter(now);
        for (MeshStep step : p.steps()) {
            if (step.kind() == FxKind.SHAKE) {
                CameraShake.add(p.pos(), step);
            } else if (ACTIVE.size() < MAX_ACTIVE) {
                ACTIVE.add(new Fx(now, p, step));
            }
        }
    }

    public static void stop(FxStopPayload p) {
        for (Fx fx : ACTIVE) {
            if (fx.group == p.group()) {
                fx.stop(p.at());
            }
        }
    }

    public static void tick(Minecraft mc) {
        enter(mc.level);
        FxTextures.tick();
        if (!mc.isPaused()) {
            CameraShake.tick();
        }
        if (!ACTIVE.isEmpty() && !mc.isPaused()) {
            ACTIVE.removeIf(fx -> !fx.tick(level));
        }
    }

    private static void enter(ClientLevel now) {
        if (now != level) {
            ACTIVE.clear();
            CameraShake.clear();
            level = now;
        }
    }

    public static void render(Camera camera, Frustum frustum, float partialTick) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        Vec3 cam = camera.getPosition();
        CANVAS.camRight.set(camera.getLeftVector()).negate();
        CANVAS.camUp.set(camera.getUpVector());
        CANVAS.halo = Minecraft.getInstance().options.particles().get() != ParticleStatus.MINIMAL;
        PoseStack pose = new PoseStack();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        for (Fx fx : ACTIVE) {
            fx.render(CANVAS, level, cam, frustum, partialTick, pose, buffers);
        }
        buffers.endBatch();
        CANVAS.flush();
    }

    /** Forgets running effects and coloured textures when the player leaves. */
    public static void clear() {
        ACTIVE.clear();
        FxTextures.clear();
    }
}

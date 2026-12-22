package com.minefruit.client;

import com.minefruit.fx.MeshStep;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Trembling of the view when something heavy comes down. Follows the "Damage Tilt" option of the game, so it can be turned off there. */
public final class CameraShake {
    private static final float MOST = 2.5f;
    private static final List<Quake> QUAKES = new ArrayList<>();
    private static int time;

    private record Quake(Vec3 at, float reach, float degrees, int start, int life) {
    }

    private CameraShake() {
    }

    public static void add(Vec3 at, MeshStep step) {
        QUAKES.add(new Quake(at, step.num(MeshStep.SIZE, 24), step.num(MeshStep.WIDTH, 1), time, (int) step.num(MeshStep.LIFE, 12)));
    }

    public static void tick() {
        time++;
        QUAKES.removeIf(q -> time - q.start >= q.life);
    }

    public static void clear() {
        QUAKES.clear();
    }

    /** Degrees at this place, fading with time and distance. */
    public static float strength(Vec3 eye, float partialTick) {
        float sum = 0;
        for (Quake q : QUAKES) {
            float left = Mth.clamp(1.0f - (time - q.start + partialTick) / q.life, 0.0f, 1.0f);
            sum += q.degrees * left * left * Math.max(0.0f, 1.0f - (float) eye.distanceTo(q.at) / q.reach);
        }
        return sum == 0 ? 0 : Math.min(MOST, sum) * Minecraft.getInstance().options.damageTiltStrength().get().floatValue();
    }

    public static float wave(float partialTick, float speed) {
        float t = (time + partialTick) * speed;
        return Mth.sin(t) * 0.65f + Mth.sin(t * 1.73f + 1.1f) * 0.35f;
    }
}

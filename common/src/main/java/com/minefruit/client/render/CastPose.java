package com.minefruit.client.render;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What the body does during a cast: short keyed poses laid over the vanilla player animation. */
public final class CastPose {
    private static final float BLEND_IN = 1.5f;
    private static final float BLEND_OUT = 4.0f;

    /** Keys: tick, right arm x y z, left arm x y z, turn of the shoulders, right leg, left leg; degrees. Aimed arms follow the look. */
    private record Pose(boolean aimed, boolean legs, float[]... keys) {
        float length() {
            return keys[keys.length - 1][0];
        }
    }

    private record Running(Pose pose, int start) {
    }

    private static final Map<String, Pose> POSES = Map.ofEntries(
            Map.entry("punch", new Pose(true, false, k(0, 35, 0, 12, -60, 20, 0, 30), k(2, 40, 0, 14, -75, 24, 0, 34), k(4, -94, -6, 0, 30, 0, -14, -34), k(12, -90, -4, 0, 25, 0, -12, -28))),
            Map.entry("flurry", new Pose(true, false, k(0, 30, 0, 12, -90, 8, 0, 30), k(2, -94, -8, 0, 30, 0, -12, -30), k(4, 30, 0, 12, -94, 8, 0, 30), k(6, -94, -8, 0, 30, 0, -12, -30),
                    k(8, 30, 0, 12, -94, 8, 0, 30), k(10, -94, -8, 0, 30, 0, -12, -30), k(12, 30, 0, 12, -94, 8, 0, 30), k(16, -94, -8, 0, 30, 0, -12, -30), k(20, -60, -8, 0, 10, 0, -10, -15))),
            Map.entry("push", new Pose(true, false, k(0, 15, -30, 10, -30, 55, 0, 38), k(3, 20, -34, 10, -30, 58, 0, 42), k(5, -92, -14, 0, -92, 14, 0, 0), k(18, -88, -12, 0, -88, 12, 0, 0))),
            Map.entry("slam", new Pose(false, true, k(0, -150, 0, 14, -150, 0, -14, 0, 0, 0), k(4, -186, 0, -8, -186, 0, 8, 0, -10, 10), k(6, -40, -12, 0, -40, 12, 0, 0, -42, 30), k(14, -34, -10, 0, -34, 10, 0, 0, -38, 28))),
            Map.entry("hammer", new Pose(false, true, k(0, -120, 0, 10, -120, 0, -10, 0, 10, -10), k(4, -190, 0, -10, -190, 0, 10, 0, 35, 20), k(12, -190, 0, -10, -190, 0, 10, 0, 35, 20),
                    k(14, -40, -12, 0, -40, 12, 0, 0, -42, 30), k(20, -34, -10, 0, -34, 10, 0, 0, -38, 28))),
            Map.entry("raise", new Pose(false, false, k(0, 25, 0, 16, 10, 0, -10, 18), k(2, 20, 0, 18, 14, 0, -12, 20), k(6, -158, -6, 4, 18, 0, -24, -16), k(15, -152, -6, 4, 16, 0, -22, -14))),
            Map.entry("call", new Pose(false, false, k(0, -90, 0, 10, 10, 0, -10, 0), k(3, -180, 0, 4, 14, 0, -20, 10), k(9, -184, 0, 4, 14, 0, -20, 12), k(12, -58, -8, 0, 24, 0, -18, -24), k(18, -50, -8, 0, 20, 0, -16, -20))),
            Map.entry("sweep", new Pose(true, false, k(0, -100, 62, 0, -20, 0, -20, 40), k(2, -104, 70, 0, -20, 0, -24, 46), k(5, -80, -64, 0, 30, 0, -26, -42), k(12, -66, -70, 0, 26, 0, -22, -36))),
            Map.entry("rush", new Pose(true, false, k(0, 30, 0, 14, -40, 0, 0, 26), k(2, -96, -6, 0, 52, 0, -16, -30), k(13, -94, -6, 0, 50, 0, -16, -28))),
            Map.entry("pull", new Pose(true, false, k(0, -88, 20, 10, -88, -20, -10, 0), k(3, -92, 32, 10, -92, -32, -10, 0), k(7, -48, -34, 16, -48, 34, -16, 0), k(16, -44, -32, 16, -44, 32, -16, 0))),
            Map.entry("power", new Pose(false, true, k(0, -70, -52, 0, -70, 52, 0, 0, 0, 0), k(5, -84, -58, 0, -84, 58, 0, 0, 0, 0), k(7, 14, 0, 52, 14, 0, -52, 0, -16, 16), k(18, 10, 0, 46, 10, 0, -46, 0, -14, 14))),
            Map.entry("snap", new Pose(false, false, k(0, -60, -20, 0, 10, 0, -10, 0), k(2, -138, -38, 0, 14, 0, -12, -10), k(10, -134, -38, 0, 12, 0, -10, -8))),
            Map.entry("clench", new Pose(false, false, k(0, -30, -10, 8, 8, 0, -8, 8), k(4, -88, -46, 4, 18, 0, -14, 16), k(10, -96, -50, 4, 20, 0, -16, 18), k(13, 24, 0, 30, 16, 0, -26, -10),
                    k(22, 12, 0, 16, 10, 0, -14, -4))),
            Map.entry("kick", new Pose(false, true, k(0, 10, 0, 30, -30, 0, -30, -20, 46, -10), k(2, 14, 0, 40, -40, 0, -40, -26, 54, -14), k(5, 40, 0, 46, -64, 0, -30, 30, -108, 12), k(8, 40, 0, 46, -64, 0, -30, 30, -104, 12), k(15, 20, 0, 30, -30, 0, -20, 10, -20, 6))));

    private static final Map<UUID, Running> RUNNING = new HashMap<>();

    private CastPose() {
    }

    private static float[] k(float... v) {
        return v;
    }

    public static void start(AbstractClientPlayer player, String name) {
        Pose pose = POSES.get(name);
        if (pose == null) {
            return;
        }
        SwingPose.stop(player.getUUID());
        HakiLooks.strike(player.getUUID());
        RUNNING.put(player.getUUID(), new Running(pose, player.tickCount));
        player.yBodyRot = player.getYHeadRot();
    }

    static boolean busy(UUID id, float age) {
        Running now = RUNNING.get(id);
        return now != null && age - now.start < now.pose.length();
    }

    static void stop(UUID id) {
        RUNNING.remove(id);
    }

    public static void clear() {
        RUNNING.clear();
    }

    public static void apply(HumanoidModel<?> model, UUID id, float age, float headYaw, float headPitch) {
        Running now = RUNNING.get(id);
        if (now == null) {
            return;
        }
        Pose pose = now.pose;
        float t = age - now.start;
        if (t < 0 || t >= pose.length()) {
            RUNNING.remove(id);
            return;
        }
        float w = Math.min(1.0f, Math.min((t + 0.5f) / BLEND_IN, (pose.length() - t) / BLEND_OUT));
        int i = 0;
        while (i + 2 < pose.keys.length && t >= pose.keys[i + 1][0]) {
            i++;
        }
        float[] a = pose.keys[i];
        float[] b = pose.keys[i + 1];
        float q = Mth.clamp((t - a[0]) / (b[0] - a[0]), 0.0f, 1.0f);
        q = q * q * (3.0f - 2.0f * q);

        float yaw = pose.aimed ? headYaw : 0;
        float pitch = pose.aimed ? headPitch : 0;
        turn(model.rightArm, w, Mth.lerp(q, a[1], b[1]) + pitch, Mth.lerp(q, a[2], b[2]) + yaw, Mth.lerp(q, a[3], b[3]));
        turn(model.leftArm, w, Mth.lerp(q, a[4], b[4]) + pitch, Mth.lerp(q, a[5], b[5]) + yaw, Mth.lerp(q, a[6], b[6]));
        float body = Mth.lerp(w, model.body.yRot, Mth.lerp(q, a[7], b[7]) * Mth.DEG_TO_RAD);
        model.body.yRot = body;
        model.rightArm.x = -5.0f * Mth.cos(body);
        model.rightArm.z = 5.0f * Mth.sin(body);
        model.leftArm.x = 5.0f * Mth.cos(body);
        model.leftArm.z = -5.0f * Mth.sin(body);
        if (pose.legs) {
            model.rightLeg.xRot = Mth.lerp(w, model.rightLeg.xRot, Mth.lerp(q, a[8], b[8]) * Mth.DEG_TO_RAD);
            model.leftLeg.xRot = Mth.lerp(w, model.leftLeg.xRot, Mth.lerp(q, a[9], b[9]) * Mth.DEG_TO_RAD);
        }
    }

    private static void turn(ModelPart part, float w, float x, float y, float z) {
        part.xRot = Mth.lerp(w, part.xRot, x * Mth.DEG_TO_RAD);
        part.yRot = Mth.lerp(w, part.yRot, y * Mth.DEG_TO_RAD);
        part.zRot = Mth.lerp(w, part.zRot, z * Mth.DEG_TO_RAD);
    }
}

package com.minefruit.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.minefruit.MineFruit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Swings of the left click, dash and sky jump: whole body, blade in the wrist and the hands of the first person view. The strokes come
 * from assets/minefruit/swings.json (tools/skills/clicks.py), are written for a right-handed player and stretch to the length of the attack.
 */
public final class SwingPose {
    private static final float BLEND_IN = 2.0f;
    private static final float FADE = 5.0f;
    private static final int BODY = 0;
    private static final int HAND = 1;
    private static final int OFF_HAND = 2;
    // where the fingers hold an item: in the right hand of the first person view, and below the right shoulder of the model (blocks)
    private static final float[] VIEW_GRIP = {0.49f, -0.57f, -0.66f};
    private static final float[] ARM_GRIP = {-1 / 16.0f, 10 / 16.0f, -2 / 16.0f};

    /** Keys per part: time 0..1 and then the values listed in clicks.py; bare strokes hit with the free hand. */
    private record Stroke(float[][][] keys, boolean bare) {
    }

    /** before is the swing that was cut short, cut the tick it had reached. */
    private record Swing(Stroke stroke, int start, float length, Swing before, float cut) {
        boolean over(float t) {
            return t < -1 || t > length + FADE;
        }

        float weight(float t) {
            float in = before == null ? Mth.clamp((t + 0.5f) / BLEND_IN, 0.0f, 1.0f)
                    : Mth.lerp(Mth.clamp(t / BLEND_IN, 0.0f, 1.0f), before.weight(cut), 1.0f);
            return t <= length ? in : in * (1.0f - smooth((t - length) / FADE));
        }

        float[] sample(int part, float t) {
            float[] now = at(stroke.keys[part], t / length);
            if (before != null && t < BLEND_IN) {
                float[] old = at(before.stroke.keys[part], cut / before.length);
                for (int i = 0; i < now.length; i++) {
                    now[i] = Mth.lerp(Math.max(0.0f, t / BLEND_IN), old[i], now[i]);
                }
            }
            return now;
        }
    }

    private static final Map<UUID, Swing> RUNNING = new HashMap<>();
    private static Map<String, Stroke> strokes;

    // the body that was posed last, for the items its layers draw right after it
    private static UUID shownId;
    private static float[] shown;
    private static float shownWeight;

    private SwingPose() {
    }

    public static void start(AbstractClientPlayer player, String name, int ticks) {
        if (strokes == null) {
            load();
        }
        Stroke stroke = strokes.get(name);
        if (stroke == null) {
            return;
        }
        CastPose.stop(player.getUUID());
        HakiLooks.strike(player.getUUID());
        Swing last = running(player.getUUID(), player.tickCount);
        float cut = last == null ? 0 : player.tickCount - last.start;
        Swing before = last == null ? null : new Swing(last.stroke, last.start, last.length, null, 0);
        RUNNING.put(player.getUUID(), new Swing(stroke, player.tickCount, ticks, before, cut));
        player.yBodyRot = player.getYHeadRot();
    }

    static boolean busy(UUID id, float age) {
        return running(id, age) != null;
    }

    static void stop(UUID id) {
        RUNNING.remove(id);
    }

    public static void clear() {
        RUNNING.clear();
    }

    private static Swing running(UUID id, float age) {
        Swing swing = RUNNING.get(id);
        if (swing != null && swing.over(age - swing.start)) {
            RUNNING.remove(id);
            return null;
        }
        return swing;
    }

    /** Third person, laid over the vanilla pose. */
    public static void apply(HumanoidModel<?> model, AbstractClientPlayer player, float age, float headYaw, float headPitch, float walk) {
        model.head.x = 0;                                       // vanilla never moves these, so it does not put them back either
        model.head.z = 0;
        model.body.x = 0;
        model.body.z = 0;
        shownId = null;
        Swing swing = running(player.getUUID(), age);
        if (swing == null) {
            return;
        }
        float t = age - swing.start;
        float w = swing.weight(t);
        float[] v = swing.sample(BODY, t);
        if (player.getMainArm() == HumanoidArm.LEFT) {
            v = new float[]{v[3], -v[4], -v[5], v[0], -v[1], -v[2], -v[6], v[7], v[9], v[8], v[12], -v[13], v[10], -v[11]};
        }
        shownId = player.getUUID();
        shown = v;
        shownWeight = w;

        turn(model.rightArm, w, v[0] + headPitch, v[1] + headYaw, v[2]);
        turn(model.leftArm, w, v[3] + headPitch, v[4] + headYaw, v[5]);
        boolean standing = !model.crouching && !model.riding && model.swimAmount == 0 && !player.isFallFlying();
        float yaw = Mth.lerp(w, model.body.yRot, v[6] * Mth.DEG_TO_RAD);
        float lean = standing ? w * v[7] * Mth.DEG_TO_RAD : 0;
        float sinYaw = Mth.sin(yaw);
        float cosYaw = Mth.cos(yaw);
        // the hips stay above the feet while neck and shoulders go forward
        float ahead = -12 * Mth.sin(lean);
        float down = 12 - 12 * Mth.cos(lean);
        float shoulders = ahead + 2 * Mth.sin(lean);
        model.body.yRot = yaw;
        model.rightArm.x = shoulders * sinYaw - 5 * cosYaw;
        model.rightArm.z = shoulders * cosYaw + 5 * sinYaw;
        model.leftArm.x = shoulders * sinYaw + 5 * cosYaw;
        model.leftArm.z = shoulders * cosYaw - 5 * sinYaw;
        if (!standing) {
            return;
        }
        model.body.xRot += lean;
        model.rightArm.y += down;
        model.leftArm.y += down;
        model.body.x = ahead * sinYaw;
        model.body.y += down;
        model.body.z = ahead * cosYaw;
        model.head.x = model.body.x;
        model.head.y += down;
        model.head.z = model.body.z;
        model.hat.copyFrom(model.head);
        float legs = w * (1.0f - Math.min(1.0f, walk * 1.6f));
        model.rightLeg.xRot = Mth.lerp(legs, model.rightLeg.xRot, v[8] * Mth.DEG_TO_RAD);
        model.leftLeg.xRot = Mth.lerp(legs, model.leftLeg.xRot, v[9] * Mth.DEG_TO_RAD);
    }

    /** Turns the item in the wrist; called in the space of the arm. */
    public static void grip(Entity entity, HumanoidArm arm, PoseStack pose) {
        if (!entity.getUUID().equals(shownId)) {
            return;
        }
        boolean right = arm == HumanoidArm.RIGHT;
        float x = right ? ARM_GRIP[0] : -ARM_GRIP[0];
        pose.translate(x, ARM_GRIP[1], ARM_GRIP[2]);
        pose.mulPose(Axis.YP.rotationDegrees(shown[right ? 11 : 13] * shownWeight));
        pose.mulPose(Axis.XP.rotationDegrees(shown[right ? 10 : 12] * shownWeight));
        pose.translate(-x, -ARM_GRIP[1], -ARM_GRIP[2]);
    }

    /** First person: moves the hand and what it holds; returns whether it is a free hand that hits and has to be seen. */
    public static boolean view(AbstractClientPlayer player, InteractionHand hand, float partialTick, PoseStack pose) {
        float age = player.tickCount + partialTick;
        Swing swing = running(player.getUUID(), age);
        if (swing == null) {
            return false;
        }
        float t = age - swing.start;
        float w = swing.weight(t);
        boolean main = hand == InteractionHand.MAIN_HAND;
        float[] v = swing.sample(main ? HAND : OFF_HAND, t);
        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
        float side = leftHanded ? -w : w;
        float x = main == leftHanded ? -VIEW_GRIP[0] : VIEW_GRIP[0];
        pose.translate(x + v[0] * side, VIEW_GRIP[1] + v[1] * w, VIEW_GRIP[2] + v[2] * w);
        pose.mulPose(Axis.ZP.rotationDegrees(v[5] * side));
        pose.mulPose(Axis.YP.rotationDegrees(v[4] * side));
        pose.mulPose(Axis.XP.rotationDegrees(v[3] * w));
        pose.mulPose(Axis.YP.rotationDegrees(v[6] * side));
        pose.translate(-x, -VIEW_GRIP[1], -VIEW_GRIP[2]);
        return !main && swing.stroke.bare;
    }

    private static void turn(ModelPart part, float w, float x, float y, float z) {
        part.xRot = Mth.lerp(w, part.xRot, x * Mth.DEG_TO_RAD);
        part.yRot = Mth.lerp(w, part.yRot, y * Mth.DEG_TO_RAD);
        part.zRot = Mth.lerp(w, part.zRot, z * Mth.DEG_TO_RAD);
    }

    private static float smooth(float t) {
        float q = Mth.clamp(t, 0.0f, 1.0f);
        return q * q * (3.0f - 2.0f * q);
    }

    /** Values between the two keys around t, without the time. */
    private static float[] at(float[][] keys, float t) {
        int i = 0;
        while (i + 2 < keys.length && t >= keys[i + 1][0]) {
            i++;
        }
        float[] a = keys[i];
        float[] b = keys[i + 1];
        float q = smooth((t - a[0]) / (b[0] - a[0]));
        float[] out = new float[a.length - 1];
        for (int k = 0; k < out.length; k++) {
            out[k] = Mth.lerp(q, a[k + 1], b[k + 1]);
        }
        return out;
    }

    private static void load() {
        strokes = new HashMap<>();
        try (var in = Minecraft.getInstance().getResourceManager().open(MineFruit.id("swings.json"));
             var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                JsonObject stroke = entry.getValue().getAsJsonObject();
                strokes.put(entry.getKey(), new Stroke(new float[][][]{keys(stroke, "body"), keys(stroke, "hand"), keys(stroke, "off")}, stroke.has("bare")));
            }
        } catch (IOException | RuntimeException e) {
            MineFruit.LOGGER.warn("Could not read swings.json, left click attacks have no animation", e);
        }
    }

    private static float[][] keys(JsonObject stroke, String part) {
        JsonArray rows = stroke.getAsJsonArray(part);
        float[][] keys = new float[rows.size()][];
        for (int i = 0; i < keys.length; i++) {
            JsonArray row = rows.get(i).getAsJsonArray();
            keys[i] = new float[row.size()];
            for (int k = 0; k < keys[i].length; k++) {
                keys[i][k] = row.get(k).getAsFloat();
            }
        }
        return keys;
    }
}

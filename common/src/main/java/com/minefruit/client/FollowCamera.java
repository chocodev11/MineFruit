package com.minefruit.client;

import com.minefruit.data.MineFruitConfig;
import dev.architectury.event.EventResult;
import dev.architectury.platform.Platform;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Third person view that replaces the vanilla back view: the mouse orbits the camera, the player turns to where they run and
 * looks at the crosshair only while fighting. Alt locks the player to the crosshair, Alt + wheel zooms.
 */
public final class FollowCamera {
    private static final float NEAREST = 1.6f;
    private static final float FARTHEST = 20.0f;
    private static final double AIM_RANGE = 96.0;
    private static final int FACE_TICKS = 14;
    // other camera mods own the third person view when they are installed
    private static final boolean AVAILABLE = List.of("shouldersurfing", "leawind_third_person", "betterthirdperson").stream().noneMatch(Platform::isModLoaded);

    private static float yaw;
    private static float pitch;
    private static float zoom;
    private static float distance;
    private static float shoulder;
    private static float rush;
    private static Vec3 pivot = Vec3.ZERO;
    private static Vec3 eye = Vec3.ZERO;
    private static long lastFrame;
    private static boolean running;
    private static boolean locked;
    private static boolean zoomed;
    private static int faceTicks;
    private static float keptYaw;
    private static float keptPitch;

    private FollowCamera() {
    }

    public static boolean enabled() {
        return AVAILABLE && MineFruitConfig.get().followCamera;
    }

    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return enabled() && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK
                && mc.player != null && mc.getCameraEntity() == mc.player && !mc.player.isSpectator() && !mc.player.isSleeping() && !mc.player.isDeadOrDying();
    }

    public static float yaw() {
        return yaw;
    }

    public static float pitch() {
        return pitch;
    }

    /** Widens the view while the player is fast, 0..1. */
    public static float rush() {
        return running ? rush : 0;
    }

    /** The camera sits inside the player, for example with the back against a wall. */
    public static boolean inside(Entity entity) {
        return distance < 0.9f * entity.getBbHeight() / 1.8f;
    }

    /** Called before every frame with the point between the eyes; returns whether the follow camera draws this frame. */
    public static boolean frame(Entity entity, Vec3 eyes) {
        if (!active()) {
            running = false;
            return false;
        }
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) * 1.0e-9f);
        lastFrame = now;
        eye = eyes;
        float scale = Minecraft.getInstance().player.getScale();
        Vec3 target = eyes.add(0, 0.7 * scale, 0);
        if (!running) {                                         // coming out of first person, the camera pulls back from the head
            running = true;
            yaw = entity.getYRot();
            pitch = entity.getXRot();
            distance = 0.5f;
            shoulder = 0;
            zoom = MineFruitConfig.get().cameraDistance;
        }
        if (pivot.distanceToSqr(target) > 12 * 12) {
            pivot = target;
        }
        double level = ease(dt, 20);
        pivot = new Vec3(Mth.lerp(level, pivot.x, target.x), Mth.lerp(ease(dt, 13), pivot.y, target.y), Mth.lerp(level, pivot.z, target.z));
        shoulder = Mth.lerp(ease(dt, 9), shoulder, locked ? 0.75f * scale : 0);
        distance = Mth.lerp(ease(dt, 8), distance, zoom * Mth.lerp(0.75f, 1.0f, scale));
        double speed = entity.position().subtract(entity.xo, entity.yo, entity.zo).horizontalDistance();
        rush = Mth.lerp(ease(dt, 7), rush, Mth.clamp((float) (speed - 0.35) * 1.4f, 0.0f, 1.0f));
        return true;
    }

    private static float ease(float dt, float speed) {
        return 1.0f - (float) Math.exp(-dt * speed);
    }

    /** Camera position for this frame, kept out of walls. */
    public static Vec3 place(BlockGetter level, Entity entity, Vec3 forward, Vec3 left) {
        Vec3 root = clip(level, entity, eye, pivot.subtract(left.scale(shoulder)), 0.15);
        double free = distance;
        for (int i = 0; i < 8; i++) {
            Vec3 from = root.add(((i & 1) * 2 - 1) * 0.12, ((i >> 1 & 1) * 2 - 1) * 0.12, ((i >> 2 & 1) * 2 - 1) * 0.12);
            HitResult hit = level.clip(new ClipContext(from, from.subtract(forward.scale(distance)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
            if (hit.getType() != HitResult.Type.MISS) {
                free = Math.min(free, hit.getLocation().distanceTo(from));
            }
        }
        distance = (float) free;                                // jumps in at once and eases back out
        return root.subtract(forward.scale(free));
    }

    private static Vec3 clip(BlockGetter level, Entity entity, Vec3 from, Vec3 to, double gap) {
        HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
        if (hit.getType() == HitResult.Type.MISS) {
            return to;
        }
        Vec3 way = hit.getLocation().subtract(from);
        double len = way.length();
        return len <= gap ? from : from.add(way.scale((len - gap) / len));
    }

    /** Mouse movement; true when it turned the camera instead of the player. */
    public static boolean turn(double dx, double dy) {
        if (!running || !active()) {
            return false;
        }
        yaw += (float) dx * 0.15f;
        pitch = Mth.clamp(pitch + (float) dy * 0.15f, -89.0f, 89.0f);
        return true;
    }

    public static EventResult scroll(Minecraft mc, double amount) {
        if (mc.screen != null || !ModKeybinds.CAMERA.isDown() || !enabled()) {
            return EventResult.pass();
        }
        zoomed = true;
        if (active()) {
            zoom = Mth.clamp(zoom * (float) Math.pow(0.86, amount), NEAREST * 0.8f, FARTHEST);
            if (zoom < NEAREST) {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            } else {
                MineFruitConfig.get().cameraDistance = zoom;
            }
        } else if (amount < 0 && mc.options.getCameraType().isFirstPerson()) {
            MineFruitConfig.get().cameraDistance = 3.0f;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        return EventResult.interruptFalse();
    }

    /** A short press toggles the lock, a press used for zooming does not. */
    public static void lockKey(boolean down) {
        if (down) {
            zoomed = false;
        } else if (!zoomed && active()) {
            locked = !locked;
        }
    }

    public static boolean isLocked() {
        return locked;
    }

    public static void tick() {
        LocalPlayer player = Minecraft.getInstance().player;
        // a skill that threw the player into the air steers with the crosshair until it lands
        if (faceTicks > 0 && (player == null || player.onGround() || faceTicks > 2)) {
            faceTicks--;
        }
    }

    /** Turns the player to the crosshair before a hit, a use or a skill, and tells the server at once. */
    public static void face() {
        if (!running || !active()) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        faceTicks = FACE_TICKS;
        float before = player.getYRot();
        float tilt = player.getXRot();
        aim(player);
        if (before != player.getYRot() || tilt != player.getXRot()) {
            player.connection.send(new ServerboundMovePlayerPacket.Rot(player.getYRot(), player.getXRot(), player.onGround()));
        }
    }

    /** Vanilla picks its target along the player's eyes, so they look at the crosshair for that moment. */
    public static void beginPick() {
        if (running && active()) {
            LocalPlayer player = Minecraft.getInstance().player;
            keptYaw = player.getYRot();
            keptPitch = player.getXRot();
            aim(player);
        }
    }

    public static void endPick() {
        if (running && active()) {
            Minecraft.getInstance().player.setYRot(keptYaw);
            Minecraft.getInstance().player.setXRot(keptPitch);
        }
    }

    private static void aim(LocalPlayer player) {
        Vec3 forward = Vec3.directionFromRotation(pitch, yaw);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 from = camera.add(forward.scale(Math.max(0, eye.subtract(camera).dot(forward))));
        Vec3 to = from.add(forward.scale(AIM_RANGE));
        HitResult block = player.level().clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        Vec3 target = block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, from, target, new AABB(from, target).inflate(1.0),
                e -> !e.isSpectator() && e.isPickable(), from.distanceToSqr(target));
        if (hit != null) {
            target = hit.getLocation();
        }
        Vec3 way = target.subtract(player.getEyePosition());
        float wantYaw = yaw;
        float wantPitch = pitch;
        if (way.lengthSqr() > 1.5 && way.dot(forward) > 0) {
            wantYaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0f;
            wantPitch = (float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
        }
        player.setYRot(player.getYRot() + Mth.wrapDegrees(wantYaw - player.getYRot()));
        player.setXRot(wantPitch);
    }

    /** Turns WASD from "relative to the player" into "relative to the screen". */
    public static void steer(Input input) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!running || !active() || player.input != input) {
            return;
        }
        float ahead = input.forwardImpulse;
        float aside = input.leftImpulse;
        boolean moving = ahead != 0 || aside != 0;
        float course = yaw - (float) Mth.atan2(aside, ahead) * Mth.RAD_TO_DEG;
        if (locked || faceTicks > 0 || player.isUsingItem() || player.isFallFlying() || player.isSwimming() || player.isPassenger() || player.getAbilities().flying) {
            aim(player);
        } else if (moving) {
            player.setYRot(player.getYRot() + Mth.wrapDegrees(course - player.getYRot()) * 0.55f);
            player.setXRot(player.getXRot() * 0.6f);
        }
        if (moving) {
            float off = (player.getYRot() - course) * Mth.DEG_TO_RAD;
            float strength = Math.max(Math.abs(ahead), Math.abs(aside));
            input.forwardImpulse = Mth.cos(off) * strength;
            input.leftImpulse = Mth.sin(off) * strength;
        }
    }
}

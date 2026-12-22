package com.minefruit.client;

import com.minefruit.client.render.ClientFormCache;
import com.minefruit.client.render.SwingPose;
import com.minefruit.net.MovePayload;
import com.minefruit.pvp.PvpManager;
import com.minefruit.skill.Mobility;
import dev.architectury.networking.NetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.phys.Vec3;

/** Dash and sky jump of the own player; the server takes the hunger they cost and shows them to the others. */
public final class Movement {
    private static final int DASH_TICKS = 5;
    private static final double DASH_SPEED = 0.9;
    private static final double JUMP_SPEED = 0.58;
    private static final double JUMP_PUSH = 0.15;
    private static final int FLIGHT_TAP_TICKS = 8;              // two jumps within this time toggle creative flight

    private static int dashTicks;
    private static int cooldown;
    private static Vec3 way = Vec3.ZERO;
    private static int jumps;
    private static boolean jumpHeld;
    private static int sinceJump;

    private Movement() {
    }

    /** On a key shared with dropping items the dash needs something of MineFruit in the hand, and sneaking still drops it. */
    static boolean canDash(Minecraft mc) {
        LocalPlayer player = mc.player;
        return !player.isPassenger() && !player.isFallFlying() && !player.isSleeping()
                && (!ModKeybinds.DASH.same(mc.options.keyDrop) || !player.isShiftKeyDown() && MineFruitHud.hasSkill(mc, 0));
    }

    static void dash(LocalPlayer player) {
        if (cooldown > 0 || PvpManager.isStunned(player) || !fed(player)) {
            return;
        }
        cooldown = Mobility.DASH_COOLDOWN_TICKS;
        dashTicks = DASH_TICKS;
        move(player, 0, "dash", Mobility.DASH_POSE_TICKS);
    }

    /** Called when the keys of this tick are known, right before the player moves. */
    public static void tick(Input input) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.input != input) {
            return;
        }
        if (cooldown > 0) {
            cooldown--;
        }
        if (PvpManager.isStunned(player)) {
            input.forwardImpulse = 0;
            input.leftImpulse = 0;
            input.jumping = false;
            dashTicks = 0;
        }
        if (dashTicks > 0) {
            dashTicks--;
            double speed = dashTicks > 0 ? DASH_SPEED : DASH_SPEED * 0.35;
            player.setDeltaMovement(way.x * speed, player.onGround() ? -0.08 : 0, way.z * speed);     // pressed to the floor, or it would not climb steps
        }

        boolean pressed = input.jumping && !jumpHeld;
        jumpHeld = input.jumping;
        sinceJump++;
        if (player.onGround() || player.isInWater() || player.isInLava() || player.onClimbable()) {
            jumps = 0;
        } else if (pressed && jumps < Mobility.airJumps(ClientState.skyTier)
                && !(player.getAbilities().mayfly && sinceJump < FLIGHT_TAP_TICKS) && airborne(player) && fed(player)) {
            jumps++;
            dashTicks = 0;
            Vec3 speed = player.getDeltaMovement();
            move(player, jumps, "hop", Mobility.JUMP_POSE_TICKS);
            Vec3 push = input.forwardImpulse == 0 && input.leftImpulse == 0 ? Vec3.ZERO : way.scale(JUMP_PUSH);
            player.setDeltaMovement(speed.x + push.x, JUMP_SPEED, speed.z + push.z);
            player.resetFallDistance();
        }
        if (pressed) {
            sinceJump = 0;
        }
    }

    /** Elytra open with the same key, and a press just before landing means the next normal jump. */
    private static boolean airborne(LocalPlayer player) {
        return !player.getAbilities().flying && !player.isPassenger() && !player.isFallFlying() && !player.isSpectator()
                && !(player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ElytraItem)
                && (player.getDeltaMovement().y > 0 || player.level().noCollision(player, player.getBoundingBox().move(0, -0.5, 0)));
    }

    private static boolean fed(LocalPlayer player) {
        if (Mobility.hasEnergy(player)) {
            return true;
        }
        player.displayClientMessage(Component.translatable("message.minefruit.too_hungry").withStyle(ChatFormatting.RED), true);
        return false;
    }

    private static void move(LocalPlayer player, int jump, String pose, int poseTicks) {
        Input input = player.input;
        float course = player.getYRot() - (float) Mth.atan2(input.leftImpulse, input.forwardImpulse) * Mth.RAD_TO_DEG;
        if (input.forwardImpulse == 0 && input.leftImpulse == 0 && FollowCamera.active()) {
            course = FollowCamera.yaw();
        }
        way = Vec3.directionFromRotation(0, course);
        if (!ClientFormCache.hasForm(player.getUUID())) {
            SwingPose.start(player, pose, poseTicks);
        }
        NetworkManager.sendToServer(new MovePayload(jump, course));
    }
}

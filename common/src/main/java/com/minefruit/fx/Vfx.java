package com.minefruit.fx;

import com.minefruit.data.SkillDef;
import com.minefruit.net.VfxPayload;
import com.minefruit.skill.CastContext;
import com.minefruit.skill.SkillEngine;
import dev.architectury.networking.NetworkManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Plays the data-driven particle layers (SkillDef.vfx) at the moments the skill primitives report. */
public final class Vfx {
    // clients drop particles more than 32 blocks from the camera; the rest is the reach of a shape and the third person view
    private static final double VIEW_SQR = 64.0 * 64.0;

    private Vfx() {
    }

    /** One-shot moment (cast, impact); honours each step's delay with a single task per call. */
    public static void once(CastContext ctx, VfxStep.When when, Vec3 pos, Vec3 forward) {
        FxMesh.play(ctx.level, ctx.skill, when, pos, forward,
                when == VfxStep.When.CAST ? FxMesh.Motion.cast(ctx.caster) : FxMesh.Motion.NONE);
        List<VfxStep> now = new ArrayList<>();
        List<VfxStep> delayed = new ArrayList<>();
        for (VfxStep step : ctx.skill.vfx()) {
            if (step.when() == when) {
                (step.num("delay", 0) <= 0 ? now : delayed).add(step);
            }
        }
        send(ctx.level, now, pos, forward, 0);
        if (delayed.isEmpty()) {
            return;
        }
        int[] age = {0};
        SkillEngine.scheduleTask(ctx.caster.getUUID(), () -> {
            age[0]++;
            send(ctx.level, delayed.stream().filter(step -> (int) step.num("delay", 0) == age[0]).toList(), pos, forward, 0);
            return ctx.caster.isAlive() && age[0] < 40;
        });
    }

    /** Recurring moment (path, tick); age counts ticks since the skill started. */
    public static void repeat(CastContext ctx, VfxStep.When when, Vec3 pos, Vec3 forward, int age) {
        List<VfxStep> due = new ArrayList<>();
        for (VfxStep step : ctx.skill.vfx()) {
            if (step.when() != when) {
                continue;
            }
            int every = Math.max(1, (int) step.num("every", when == VfxStep.When.PATH ? 2 : 4));
            int a = age - (int) step.num("delay", 0);
            if (a >= 0 && a % every == 0) {
                due.add(step);
            }
        }
        send(ctx.level, due, pos, forward, age);
    }

    /** Immediate emission with no timing filter (beam sample points). */
    public static void now(CastContext ctx, VfxStep.When when, Vec3 pos, Vec3 forward) {
        emitAt(ctx.level, ctx.skill, when, pos, forward);
    }

    /** Stateless emission usable by both players and bosses without a CastContext. */
    public static void emitAt(ServerLevel level, SkillDef skill, VfxStep.When when, Vec3 pos, Vec3 forward) {
        send(level, skill.vfx().stream().filter(step -> step.when() == when).toList(), pos, forward, 0);
    }

    public static boolean has(SkillDef skill, VfxStep.When when) {
        for (VfxStep step : skill.vfx()) {
            if (step.when() == when) {
                return true;
            }
        }
        return false;
    }

    private static void send(ServerLevel level, List<VfxStep> steps, Vec3 pos, Vec3 forward, int age) {
        if (steps.isEmpty()) {
            return;
        }
        VfxPayload payload = new VfxPayload(pos, forward, age, steps);
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(pos) < VIEW_SQR) {
                NetworkManager.sendToPlayer(viewer, payload);
            }
        }
    }
}

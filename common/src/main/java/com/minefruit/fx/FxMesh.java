package com.minefruit.fx;

import com.minefruit.data.SkillDef;
import com.minefruit.net.FxPayload;
import com.minefruit.net.FxStopPayload;
import dev.architectury.networking.NetworkManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Server side of the mesh effects: sends the matching "mesh" layers of a skill to everyone nearby. */
public final class FxMesh {
    private static final double VIEW_SQR = 112.0 * 112.0;
    private static int lastGroup;

    /** How a layer moves: free flight, a ray of fixed length, or glued to an entity. Life 0 keeps each layer's own life. */
    public record Motion(Vec3 vel, float gravity, int life, float len, int entityId) {
        public static final Motion NONE = new Motion(Vec3.ZERO, 0, 0, 0, -1);

        public static Motion fly(Vec3 vel, double gravity, int life) {
            return new Motion(vel, (float) gravity, life, 0, -1);
        }

        public static Motion hold(int life) {
            return new Motion(Vec3.ZERO, 0, life, 0, -1);
        }

        public static Motion ray(double len) {
            return new Motion(Vec3.ZERO, 0, 0, (float) len, -1);
        }

        /** Cast moment: only the attached kinds (aura, wings, trail) follow the caster. */
        public static Motion cast(Entity caster) {
            return follow(caster, 0);
        }

        public static Motion follow(Entity entity, int life) {
            return new Motion(Vec3.ZERO, 0, life, 0, entity.getId());
        }
    }

    private FxMesh() {
    }

    /** Returns the group id that stop() takes, or 0 when the skill has no layer for this moment. */
    public static int play(ServerLevel level, SkillDef skill, VfxStep.When when, Vec3 pos, Vec3 dir, Motion motion) {
        List<MeshStep> steps = null;
        for (MeshStep step : skill.mesh()) {
            if (step.when() == when) {
                if (steps == null) {
                    steps = new ArrayList<>(4);
                }
                steps.add(step);
            }
        }
        if (steps == null) {
            return 0;
        }
        int group = ++lastGroup;
        Vec3 forward = dir.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, 1) : dir.normalize();
        FxPayload payload = new FxPayload(group, pos, forward, motion, steps);
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(pos) < VIEW_SQR) {
                NetworkManager.sendToPlayer(viewer, payload);
            }
        }
        return group;
    }

    public static void stop(ServerLevel level, int group, Vec3 at) {
        if (group == 0) {
            return;
        }
        FxStopPayload payload = new FxStopPayload(group, at);
        for (ServerPlayer viewer : level.players()) {
            NetworkManager.sendToPlayer(viewer, payload);
        }
    }
}

package com.minefruit.boss;

import com.minefruit.data.BossDef;
import com.minefruit.data.BossDef.Hit;
import com.minefruit.data.BossDef.Move;
import com.minefruit.data.SkillDef;
import com.minefruit.fx.Vfx;
import com.minefruit.fx.VfxStep;
import com.minefruit.skill.CastContext;
import com.minefruit.skill.SkillPrimitive;
import com.minefruit.skill.SkillPrimitives;
import com.minefruit.skill.SkillSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Chases the target and plays the boss's own moves: turn and wind up, strike on the beats of the animation, recover. */
public class BossFightGoal extends Goal {
    /** The animation blends in for this long before its first frame. */
    private static final int BLEND = 2;

    private final BloxBossEntity boss;
    private long[] readyAt = {};
    private final Set<Integer> opened = new HashSet<>();
    private int last = -1;
    private int playing = -1;
    private int tick;
    private int pause = 10;
    private int repath;
    private Vec3 aim = Vec3.ZERO;

    public BossFightGoal(BloxBossEntity boss) {
        this.boss = boss;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = boss.getTarget();
        return target != null && target.isAlive() && boss.getBossDef() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return playing >= 0 || canUse();
    }

    @Override
    public void stop() {
        playing = -1;
        boss.getNavigation().stop();
        boss.setAggressive(false);
    }

    @Override
    public void start() {
        boss.setAggressive(true);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        List<Move> moves = boss.getBossDef().moves();
        LivingEntity target = boss.getTarget();
        if (playing >= 0) {
            play(moves.get(playing), target);
            return;
        }
        if (target == null) {
            return;
        }
        boss.getLookControl().setLookAt(target, 30.0f, 30.0f);
        double distance = Math.sqrt(boss.distanceToSqr(target)) - boss.getBbWidth() * 0.5;
        if (distance < 1.6) {
            boss.getNavigation().stop();
        } else if (--repath <= 0) {
            repath = 6;
            boss.getNavigation().moveTo(target, distance > 9.0 ? 1.2 : 1.0);
        }
        if (--pause <= 0) {
            int next = choose(moves, distance, boss.getSensing().hasLineOfSight(target));
            if (next >= 0) {
                begin(moves.get(next), next, target);
            }
        }
    }

    private int choose(List<Move> moves, double distance, boolean sees) {
        if (readyAt.length != moves.size()) {
            readyAt = new long[moves.size()];
            for (int i = 0; i < moves.size() && opened.size() < boss.ruinPhase(); i++) {       // before the world was loaded again
                if (moves.get(i).opener()) {
                    opened.add(i);
                    boss.enrage();
                }
            }
        }
        double hp = boss.getHealth() / boss.getMaxHealth();
        long now = boss.level().getGameTime();
        int total = 0;
        int chosen = -1;
        int again = -1;
        for (int i = 0; i < moves.size(); i++) {
            Move move = moves.get(i);
            if (hp > move.hpBelow()) {
                continue;
            }
            if (move.opener()) {
                if (!opened.contains(i)) {
                    return i;
                }
                continue;
            }
            if (!sees || readyAt[i] > now || distance < move.min() || distance > move.max()) {
                continue;
            }
            if (i == last) {
                again = i;
                continue;
            }
            total += move.weight();
            if (boss.getRandom().nextInt(total) < move.weight()) {
                chosen = i;
            }
        }
        return chosen >= 0 ? chosen : again;
    }

    private void begin(Move move, int index, LivingEntity target) {
        playing = index;
        last = index;
        tick = -BLEND;
        aim = target.position();
        if (move.opener()) {
            opened.add(index);
            boss.enrage();
        }
        boss.getNavigation().stop();
        boss.triggerAnim("action", "move_" + index);
    }

    private void play(Move move, LivingEntity target) {
        if (target != null && tick <= move.turn()) {
            aim = target.position().add(0, target.getBbHeight() * 0.4, 0);
            boss.lookTowards(aim, 24.0f);
        }
        if (boss.level() instanceof ServerLevel level) {
            for (Hit hit : move.hits()) {
                if (hit.tick() == tick) {
                    strike(level, hit.skill());
                }
            }
        }
        if (++tick > move.length()) {
            boolean angry = boss.isEnraged();
            readyAt[playing] = boss.level().getGameTime() + (angry ? move.cooldown() * 3L / 4 : move.cooldown());
            pause = (angry ? 3 : 8) + boss.getRandom().nextInt(8);
            playing = -1;
        }
    }

    private void strike(ServerLevel level, SkillDef skill) {
        boolean aimed = skill.intParam("atTarget", 0) > 0;
        boss.lookTowards(aimed || skill.primitive().equals("sky_drop") ? floorBelow(level, aim) : aim, 360.0f);
        if (aimed && skill.primitive().equals("aoe_burst") && boss.position().distanceToSqr(aim) > 5.0) {
            boss.setDeltaMovement(boss.getDeltaMovement().add(Vec3.directionFromRotation(0.0f, boss.getYRot()).scale(0.45)));
        }
        CastContext ctx = new CastContext(boss, level, new SkillSource(boss.getBossId(), false, false, 0, List.of(), ItemStack.EMPTY), 0, skill, 1.0);
        SkillPrimitive primitive = SkillPrimitives.REGISTRY.get(skill.primitive());
        Vfx.once(ctx, VfxStep.When.CAST, aimed && primitive == null ? aim : boss.position().add(0, boss.getBbHeight() * 0.45, 0), boss.getLookAngle());
        if (primitive != null) {
            primitive.cast(ctx);
        } else if (skill.primitive().equals("ruin")) {
            boss.breakArena(skill.intParam("phase", 1));
        }
    }

    private Vec3 floorBelow(ServerLevel level, Vec3 point) {
        return level.clip(new ClipContext(point, point.add(0, -8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss)).getLocation();
    }
}

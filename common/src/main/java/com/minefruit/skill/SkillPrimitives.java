package com.minefruit.skill;

import com.minefruit.fx.FxMesh;
import com.minefruit.fx.FxMesh.Motion;
import com.minefruit.fx.Vfx;
import com.minefruit.fx.VfxStep;
import com.minefruit.haki.HakiManager;
import com.minefruit.pvp.PvpManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class SkillPrimitives {
    public static final Map<String, SkillPrimitive> REGISTRY = Map.ofEntries(
            Map.entry("projectile", SkillPrimitives::projectile),
            Map.entry("beam", SkillPrimitives::beam),
            Map.entry("aoe_burst", SkillPrimitives::aoeBurst),
            Map.entry("dash", SkillPrimitives::dash),
            Map.entry("zone", SkillPrimitives::zone),
            Map.entry("barrage", SkillPrimitives::barrage),
            Map.entry("buff", SkillPrimitives::buff),
            Map.entry("teleport", SkillPrimitives::teleport),
            Map.entry("pull_push", SkillPrimitives::pullPush),
            Map.entry("flight", SkillPrimitives::flight),
            Map.entry("heal", SkillPrimitives::heal),
            Map.entry("pillar", SkillPrimitives::pillar),
            Map.entry("sky_drop", SkillPrimitives::skyDrop),
            Map.entry("leap_slam", SkillPrimitives::leapSlam),
            Map.entry("twin_wave", SkillPrimitives::twinWave),
            Map.entry("blink_strike", SkillPrimitives::blinkStrike),
            Map.entry("transform", SkillPrimitives::transform),
            Map.entry("strike", SkillPrimitives::strike)
    );

    private SkillPrimitives() {
    }

    public static boolean exists(String id) {
        return REGISTRY.containsKey(id);
    }

    private static Vec3 raycastTarget(CastContext ctx, double maxRange) {
        Vec3 start = ctx.caster.getEyePosition();
        Vec3 end = start.add(ctx.caster.getLookAngle().scale(maxRange));
        BlockHitResult hit = ctx.level.clip(new ClipContext(
                start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster
        ));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    private static LivingEntity findAimedEntity(CastContext ctx, double maxRange, double width) {
        Vec3 start = ctx.caster.getEyePosition();
        Vec3 dir = ctx.caster.getLookAngle().normalize();
        Vec3 end = raycastTarget(ctx, maxRange);
        double length = start.distanceTo(end);
        LivingEntity best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (double d = 1.5; d <= length; d += 1.2) {
            Vec3 p = start.add(dir.scale(d));
            for (LivingEntity e : findTargets(ctx.level, ctx.caster, p, width)) {
                double distSq = e.distanceToSqr(start);
                if (distSq < bestDistSq) {
                    bestDistSq = distSq;
                    best = e;
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    private static List<LivingEntity> findTargets(ServerLevel level, LivingEntity owner, Vec3 center, double radius) {
        AABB box = new AABB(
                center.x - radius, center.y - radius, center.z - radius,
                center.x + radius, center.y + radius, center.z + radius
        );
        double rSq = radius * radius;
        return level.getEntitiesOfClass(LivingEntity.class, box, e ->
                e != owner && !(owner instanceof Enemy && e instanceof Enemy) && e.isAlive() && !e.isSpectator()
                        // measured to the nearest height of the body: from the feet, a shot at the head of a player missed
                        && e.distanceToSqr(center.x, e.getY() + center.y - Mth.clamp(center.y, e.getY(), e.getBoundingBox().maxY), center.z) <= rSq
                        && PvpManager.canHarm(owner, e)
        );
    }

    /** The swing of a click: everything in the arc in front of the caster. Peaceful bystanders are only hit when aimed at. */
    private static void strike(CastContext ctx) {
        double range = ctx.skill.param("range", 3.5);
        double edge = Math.cos(Math.toRadians(ctx.skill.param("angle", 120.0) * 0.5));
        float damage = (float) ctx.skill.param("damage", 3.0);
        double push = ctx.skill.param("knockback", 0.2);
        double lift = ctx.skill.param("knockUp", 0.0);

        Vec3 eye = ctx.caster.getEyePosition();
        Vec3 look = ctx.caster.getLookAngle();
        List<LivingEntity> reached = new ArrayList<>();
        LivingEntity aimed = null;
        double best = -2.0;
        for (LivingEntity e : ctx.level.getEntitiesOfClass(LivingEntity.class, ctx.caster.getBoundingBox().inflate(range), e ->
                e != ctx.caster && e.isAlive() && !e.isSpectator() && !e.isPassengerOfSameVehicle(ctx.caster)
                        && !(e instanceof OwnableEntity pet && ctx.caster.getUUID().equals(pet.getOwnerUUID())) && PvpManager.canHarm(ctx.caster, e))) {
            AABB box = e.getBoundingBox();
            Vec3 at = eye.add(look.scale(Math.min(range, eye.distanceTo(box.getCenter()))));
            Vec3 way = new Vec3(Mth.clamp(at.x, box.minX, box.maxX), Mth.clamp(at.y, box.minY, box.maxY), Mth.clamp(at.z, box.minZ, box.maxZ)).subtract(eye);
            double far = way.length();
            double facing = far < 0.7 ? 1.0 : way.dot(look) / far;
            if (far > range || facing < edge || !ctx.caster.hasLineOfSight(e)) {
                continue;
            }
            reached.add(e);
            if (facing > best) {
                best = facing;
                aimed = e;
            }
        }

        int shown = 0;
        for (LivingEntity target : reached) {
            boolean foe = target instanceof Enemy || target instanceof Player || target instanceof Mob mob && mob.getTarget() == ctx.caster;
            if (target != aimed && !foe || !ClickCombat.hit(ctx, target, damage)) {
                continue;
            }
            double weight = 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            target.push(look.x * push * weight, lift * weight, look.z * push * weight);
            target.hurtMarked = true;
            if (shown++ < 4) {
                Vfx.once(ctx, VfxStep.When.IMPACT, target.getBoundingBox().getCenter(), look);
            }
        }
    }

    private static void applyKnockback(CastContext ctx, LivingEntity target, Vec3 dir, double strength, double knockUp) {
        if (strength <= 0.0 && knockUp <= 0.0 || target instanceof ServerPlayer player && HakiManager.isDodging(player)) {
            return;
        }
        Vec3 norm = dir.lengthSqr() < 1.0e-4 ? new Vec3(0, 0.35, 0) : dir.normalize();
        double lift = Math.max(knockUp, norm.y * strength + 0.18);
        if (target instanceof ServerPlayer && ctx.caster instanceof ServerPlayer) {
            lift = Math.max(0.0, lift - Math.max(0.0, target.getDeltaMovement().y));     // the hits of one skill would add up to a flight, and the fall to most of the health
        }
        target.push(norm.x * strength, lift, norm.z * strength);
        target.hurtMarked = true;
    }

    private static void spawnProjectileTask(CastContext ctx, Vec3 startPos, Vec3 dir) {
        double speed = Math.max(0.25, ctx.skill.param("speed", 1.9));
        double maxRange = Math.max(4.0, ctx.skill.param("range", 28.0));
        double radius = Math.max(0.9, ctx.skill.param("radius", 2.1));
        double gravity = ctx.skill.param("gravity", 0.0);
        float damage = (float) ctx.skill.param("damage", 6.0);
        double knockback = ctx.skill.param("knockback", 0.6);
        double knockUp = ctx.skill.param("knockUp", 0.2);

        final Vec3[] pos = {startPos};
        final Vec3[] vel = {dir.normalize().scale(speed)};
        final double[] traveled = {0.0};
        final int[] age = {0};
        int fx = FxMesh.play(ctx.level, ctx.skill, VfxStep.When.PATH, startPos, vel[0],
                Motion.fly(vel[0], gravity, (int) Math.ceil(maxRange / speed) + 2));

        SkillEngine.scheduleTask(ctx.caster.getUUID(), () -> {
            if (!ctx.caster.isAlive() || ctx.caster.level() != ctx.level) {
                return false;
            }
            Vec3 prev = pos[0];
            vel[0] = vel[0].add(0, -gravity, 0);
            Vec3 next = prev.add(vel[0]);
            pos[0] = next;
            traveled[0] += vel[0].length();

            Vfx.repeat(ctx, VfxStep.When.PATH, next, vel[0], age[0]++);

            BlockHitResult blockHit = ctx.level.clip(new ClipContext(
                    prev, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster
            ));
            boolean exploded = blockHit.getType() != HitResult.Type.MISS;
            Vec3 hitPos = exploded ? blockHit.getLocation() : next;

            if (!exploded && !findTargets(ctx.level, ctx.caster, hitPos, Math.min(1.6, radius)).isEmpty()) {
                exploded = true;
            }

            if (exploded || traveled[0] >= maxRange) {
                FxMesh.stop(ctx.level, fx, hitPos);
                Vfx.once(ctx, VfxStep.When.IMPACT, hitPos, vel[0]);
                ctx.level.playSound(null, hitPos.x, hitPos.y, hitPos.z,
                        SoundEvents.GENERIC_EXPLODE.value(), ctx.caster.getSoundSource(), ctx.slot == ClickCombat.SLOT ? 0.2f : 0.65f, ctx.slot == ClickCombat.SLOT ? 1.8f : 1.2f);
                for (LivingEntity target : findTargets(ctx.level, ctx.caster, hitPos, radius)) {
                    SkillEngine.dealSkillDamage(ctx, target, damage);
                    applyKnockback(ctx, target, target.position().subtract(hitPos), knockback, knockUp);
                }
                return false;
            }
            return true;
        });
    }

    private static void projectile(CastContext ctx) {
        Vec3 look = ctx.caster.getLookAngle();
        Vec3 start = ctx.caster.getEyePosition().add(look.scale(0.9));
        ctx.level.playSound(null, ctx.caster.blockPosition(), SoundEvents.BLAZE_SHOOT, ctx.caster.getSoundSource(), ctx.slot == ClickCombat.SLOT ? 0.25f : 0.8f, ctx.slot == ClickCombat.SLOT ? 1.6f : 1.1f);
        spawnProjectileTask(ctx, start, look);
    }

    private static void beam(CastContext ctx) {
        double range = Math.max(4.0, ctx.skill.param("range", 28.0));
        double width = Math.max(0.8, ctx.skill.param("width", 1.8));
        boolean pierce = ctx.skill.intParam("pierce", 1) > 0;
        float damage = (float) ctx.skill.param("damage", 10.0);
        double knockback = ctx.skill.param("knockback", 0.9);
        double knockUp = ctx.skill.param("knockUp", 0.2);

        Vec3 start = ctx.caster.getEyePosition();
        Vec3 dir = ctx.caster.getLookAngle().normalize();
        Vec3 end = raycastTarget(ctx, range);
        double length = start.distanceTo(end);

        Vec3 muzzle = start.add(dir.scale(0.9)).add(0, -0.35, 0);
        FxMesh.play(ctx.level, ctx.skill, VfxStep.When.PATH, muzzle, end.subtract(muzzle), Motion.ray(muzzle.distanceTo(end)));
        ctx.level.playSound(null, ctx.caster.blockPosition(), SoundEvents.BEACON_ACTIVATE, ctx.caster.getSoundSource(), 0.8f, 1.7f);
        Set<UUID> hit = new HashSet<>();
        double step = 0.7;
        for (double d = 0.8; d <= length; d += step) {
            Vec3 p = start.add(dir.scale(d));
            Vfx.now(ctx, VfxStep.When.PATH, p, dir);

            List<LivingEntity> targets = findTargets(ctx.level, ctx.caster, p, width);
            for (LivingEntity target : targets) {
                if (hit.add(target.getUUID())) {
                    SkillEngine.dealSkillDamage(ctx, target, damage);
                    applyKnockback(ctx, target, dir, knockback, knockUp);
                    if (!pierce) {
                        Vfx.once(ctx, VfxStep.When.IMPACT, target.position().add(0, 0.9, 0), dir);
                        return;
                    }
                }
            }
        }
        Vfx.once(ctx, VfxStep.When.IMPACT, end, dir);
        ctx.level.playSound(null, end.x, end.y, end.z, SoundEvents.GENERIC_EXPLODE.value(), ctx.caster.getSoundSource(), 0.55f, 1.5f);
    }

    private static void aoeBurst(CastContext ctx) {
        double radius = Math.max(1.5, ctx.skill.param("radius", 5.0));
        boolean atTarget = ctx.skill.intParam("atTarget", 0) > 0;
        double range = Math.max(4.0, ctx.skill.param("range", 22.0));
        float damage = (float) ctx.skill.param("damage", 10.0);
        double knockback = ctx.skill.param("knockback", 1.3);
        double knockUp = ctx.skill.param("knockUp", 0.35);

        Vec3 center = atTarget ? raycastTarget(ctx, range) : ctx.caster.position().add(0, 0.9, 0);
        ctx.level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), ctx.caster.getSoundSource(), 0.9f, 0.95f);

        Vfx.once(ctx, VfxStep.When.IMPACT, center, ctx.caster.getLookAngle());

        for (LivingEntity target : findTargets(ctx.level, ctx.caster, center, radius)) {
            SkillEngine.dealSkillDamage(ctx, target, damage);
            applyKnockback(ctx, target, target.position().subtract(center), knockback, knockUp);
        }
    }

    private static void dash(CastContext ctx) {
        double speed = Math.max(0.6, ctx.skill.param("speed", 1.9));
        int duration = Math.max(2, Math.min(30, ctx.skill.intParam("duration", 10)));
        double radius = Math.max(1.2, ctx.skill.param("radius", 2.4));
        float damage = (float) ctx.skill.param("damage", 7.0);
        double knockUp = ctx.skill.param("knockUp", 0.25);

        Vec3 dir = ctx.caster.getLookAngle().normalize();
        Vec3 velocity = new Vec3(dir.x * speed, Math.max(-0.2, dir.y * speed * 0.65 + 0.14), dir.z * speed);
        ctx.caster.setDeltaMovement(velocity);
        ctx.caster.hurtMarked = true;
        ctx.caster.resetFallDistance();
        ctx.level.playSound(null, ctx.caster.blockPosition(), SoundEvents.PHANTOM_FLAP, ctx.caster.getSoundSource(), 0.8f, 1.4f);

        FxMesh.play(ctx.level, ctx.skill, VfxStep.When.PATH, ctx.caster.position(), dir, Motion.follow(ctx.caster, duration + 4));
        Set<UUID> hit = new HashSet<>();
        final int[] left = {duration};
        SkillEngine.scheduleTask(ctx.caster.getUUID(), () -> {
            if (!ctx.caster.isAlive() || ctx.caster.level() != ctx.level || left[0]-- <= 0) {
                return false;
            }
            SkillEngine.carried(ctx.caster);
            if (ctx.caster instanceof Mob) {        // a boss charges on instead of sliding to a halt
                ctx.caster.setDeltaMovement(velocity.x, Math.min(0.0, ctx.caster.getDeltaMovement().y), velocity.z);
            }
            Vfx.repeat(ctx, VfxStep.When.PATH, ctx.caster.position().add(0, 0.8, 0), dir, duration - left[0]);
            for (LivingEntity target : findTargets(ctx.level, ctx.caster, ctx.caster.position().add(0, 0.8, 0), radius)) {
                if (hit.add(target.getUUID())) {
                    SkillEngine.dealSkillDamage(ctx, target, damage);
                    applyKnockback(ctx, target, dir, 1.0, knockUp);
                    Vfx.once(ctx, VfxStep.When.IMPACT, target.position().add(0, 0.9, 0), dir);
                }
            }
            return true;
        });
    }

    private static void zone(CastContext ctx) {
        double radius = Math.max(2.0, ctx.skill.param("radius", 5.5));
        int duration = Math.max(20, Math.min(200, ctx.skill.intParam("duration", 90)));
        int interval = Math.max(4, ctx.skill.intParam("interval", 10));
        boolean atTarget = ctx.skill.intParam("atTarget", 0) > 0;
        double range = Math.max(4.0, ctx.skill.param("range", 24.0));
        float damage = (float) ctx.skill.param("damage", 4.5);

        Vec3 center = atTarget ? raycastTarget(ctx, range) : ctx.caster.position();
        Vec3 look = ctx.caster.getLookAngle();
        ctx.level.playSound(null, center.x, center.y, center.z, SoundEvents.FIRECHARGE_USE, ctx.caster.getSoundSource(), 0.9f, 0.85f);
        FxMesh.play(ctx.level, ctx.skill, VfxStep.When.TICK, center, look, Motion.hold(duration));

        final int[] age = {0};
        SkillEngine.scheduleTask(ctx.caster.getUUID(), () -> {
            if (!ctx.caster.isAlive() || ctx.caster.level() != ctx.level || age[0] >= duration) {
                return false;
            }
            Vfx.repeat(ctx, VfxStep.When.TICK, center.add(0, 0.2, 0), look, age[0]);
            if (age[0] % interval == 0) {
                Vfx.once(ctx, VfxStep.When.IMPACT, center.add(0, 0.4, 0), look);
                for (LivingEntity target : findTargets(ctx.level, ctx.caster, center, radius)) {
                    SkillEngine.dealSkillDamage(ctx, target, damage);
                }
            }
            age[0]++;
            return true;
        });
    }

    private static void barrage(CastContext ctx) {
        int count = Math.max(2, Math.min(12, ctx.skill.intParam("count", 6)));
        int interval = Math.max(1, ctx.skill.intParam("interval", 3));
        double spread = Math.max(0.0, ctx.skill.param("spread", 0.08));
        RandomSource random = ctx.level.getRandom();

        final int[] age = {0};
        final int[] fired = {0};
        SkillEngine.scheduleTask(ctx.caster.getUUID(), () -> {
            if (!ctx.caster.isAlive() || ctx.caster.level() != ctx.level || fired[0] >= count) {
                return false;
            }
            if (age[0] % interval == 0) {
                Vec3 look = ctx.caster.getLookAngle();
                Vec3 dir = look.add(
                        (random.nextDouble() - 0.5) * 2.0 * spread,
                        (random.nextDouble() - 0.5) * 2.0 * spread,
                        (random.nextDouble() - 0.5) * 2.0 * spread
                );
                Vec3 start = ctx.caster.getEyePosition().add(look.scale(0.8));
                ctx.level.playSound(null, ctx.caster.blockPosition(), SoundEvents.BLAZE_SHOOT, ctx.caster.getSoundSource(), 0.45f, 1.3f + random.nextFloat() * 0.3f);
                spawnProjectileTask(ctx, start, dir);
                fired[0]++;
            }
            age[0]++;
            return fired[0] < count;
        });
    }

    private static void buff(CastContext ctx) {
        int duration = Math.max(20, ctx.skill.intParam("duration", 160));
        int amplifier = Math.max(0, Math.min(4, ctx.skill.intParam("amplifier", 0)));
        Holder<MobEffect> effect = resolveEffect(ctx.skill.effect());

        ctx.caster.addEffect(new MobEffectInstance(effect, duration, amplifier, false, true, true));
        ctx.level.playSound(null, ctx.caster.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, ctx.caster.getSoundSource(), 0.9f, 1.2f);
    }

    private static Holder<MobEffect> resolveEffect(String name) {
        if (name == null || name.isEmpty()) {
            return MobEffects.DAMAGE_BOOST;
        }
        return switch (name.toLowerCase()) {
            case "speed" -> MobEffects.MOVEMENT_SPEED;
            case "resistance" -> MobEffects.DAMAGE_RESISTANCE;
            case "strength" -> MobEffects.DAMAGE_BOOST;
            case "regeneration" -> MobEffects.REGENERATION;
            case "absorption" -> MobEffects.ABSORPTION;
            case "jump" -> MobEffects.JUMP;
            case "fire_resistance" -> MobEffects.FIRE_RESISTANCE;
            default -> {
                ResourceLocation id = name.contains(":")
                        ? ResourceLocation.tryParse(name)
                        : ResourceLocation.withDefaultNamespace(name);
                if (id != null) {
                    var holder = BuiltInRegistries.MOB_EFFECT.getHolder(id);
                    if (holder.isPresent()) {
                        yield holder.get();
                    }
                }
                yield MobEffects.DAMAGE_BOOST;
            }
        };
    }

    private static void teleport(CastContext ctx) {
        double distance = Math.max(2.0, Math.min(36.0, ctx.skill.param("distance", 16.0)));
        Vec3 dest = findSafeBlinkTarget(ctx, distance);
        ctx.level.playSound(null, ctx.caster.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, ctx.caster.getSoundSource(), 0.85f, 1.3f);
        ctx.caster.teleportTo(ctx.level, dest.x, dest.y, dest.z, Set.of(), ctx.caster.getYRot(), ctx.caster.getXRot());
        ctx.caster.resetFallDistance();
        Vfx.once(ctx, VfxStep.When.IMPACT, dest.add(0, 0.9, 0), ctx.caster.getLookAngle());
    }

    private static Vec3 findSafeBlinkTarget(CastContext ctx, double distance) {
        Vec3 start = ctx.caster.getEyePosition();
        Vec3 look = ctx.caster.getLookAngle().normalize();
        Vec3 end = start.add(look.scale(distance));
        BlockHitResult hit = ctx.level.clip(new ClipContext(
                start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ctx.caster
        ));
        Vec3 dest = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation().subtract(look.scale(0.8));
        BlockPos feet = BlockPos.containing(dest);
        if (!ctx.level.getBlockState(feet).isAir()) {
            dest = dest.add(0, 1.2, 0);
        }
        return dest;
    }

    private static void pullPush(CastContext ctx) {
        double radius = Math.max(2.0, ctx.skill.param("radius", 8.0));
        double strength = Math.max(0.2, ctx.skill.param("strength", 1.4));
        boolean pull = ctx.skill.intParam("pull", 0) > 0;
        float damage = (float) ctx.skill.param("damage", 6.0);
        double knockUp = ctx.skill.param("knockUp", 0.35);

        Vec3 center = ctx.caster.position().add(0, 0.9, 0);
        ctx.level.playSound(null, ctx.caster.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, ctx.caster.getSoundSource(), 0.6f, pull ? 1.5f : 0.8f);
        Vfx.once(ctx, VfxStep.When.IMPACT, center, ctx.caster.getLookAngle());

        for (LivingEntity target : findTargets(ctx.level, ctx.caster, center, radius)) {
            if (damage > 0.0f) {
                SkillEngine.dealSkillDamage(ctx, target, damage);
            }
            Vec3 delta = pull ? center.subtract(target.position()) : target.position().subtract(center);
            applyKnockback(ctx, target, delta, strength, knockUp);
        }
    }

    private static void flight(CastContext ctx) {
        UUID playerId = ctx.caster.getUUID();
        if (SkillEngine.stopFlight(playerId)) {
            ctx.level.playSound(null, ctx.caster.blockPosition(), SoundEvents.PHANTOM_FLAP, ctx.caster.getSoundSource(), 0.5f, 0.8f);
            return;
        }
        double speed = Math.max(0.3, Math.min(2.0, ctx.skill.param("speed", 1.0)));
        int duration = Math.max(20, Math.min(600, ctx.skill.intParam("duration", 220)));
        SkillEngine.startFlight(ctx, speed, duration);
        ctx.level.playSound(null, ctx.caster.blockPosition(), SoundEvents.PHANTOM_FLAP, ctx.caster.getSoundSource(), 0.7f, 1.5f);
    }

    private static void heal(CastContext ctx) {
        float amount = (float) (ctx.skill.param("amount", 6.0) * Math.min(2.0, 0.75 + 0.25 * ctx.statMult));
        ctx.caster.heal(amount);
        ctx.level.playSound(null, ctx.caster.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, ctx.caster.getSoundSource(), 0.8f, 1.1f);
    }

    /** Erupting towering spiral column (Flame Pillar, Magma Eruption, Heavenly Column). */
    private static void pillar(CastContext ctx) {
        double range = Math.max(4.0, ctx.skill.param("range", 24.0));
        double radius = Math.max(2.0, ctx.skill.param("radius", 3.8));
        double height = Math.max(4.0, Math.min(18.0, ctx.skill.param("height", 11.0)));
        int count = Math.max(1, Math.min(4, ctx.skill.intParam("count", 1)));
        int duration = Math.max(10, Math.min(50, ctx.skill.intParam("duration", 24)));
        float damage = (float) ctx.skill.param("damage", 12.0);
        double knockUp = ctx.skill.param("knockUp", 0.9);

        Vec3 base = ctx.skill.intParam("atTarget", 1) > 0 ? raycastTarget(ctx, range) : ctx.caster.position();
        RandomSource random = ctx.level.getRandom();
        for (int c = 0; c < count; c++) {
            double ox = count == 1 ? 0.0 : (random.nextDouble() - 0.5) * 8.0;
            double oz = count == 1 ? 0.0 : (random.nextDouble() - 0.5) * 8.0;
            Vec3 center = base.add(ox, 0, oz);
            ctx.level.playSound(null, center.x, center.y, center.z, SoundEvents.BLAZE_AMBIENT, ctx.caster.getSoundSource(), 1.0f, 0.7f);

            Set<UUID> hit = new HashSet<>();
            final int[] tick = {0};
            SkillEngine.scheduleTask(ctx.caster.getUUID(), () -> {
                if (!ctx.caster.isAlive() || ctx.caster.level() != ctx.level || tick[0] >= duration) {
                    return false;
                }
                if (tick[0] == 0) {
                    Vfx.once(ctx, VfxStep.When.IMPACT, center, ctx.caster.getLookAngle());
                    FxMesh.play(ctx.level, ctx.skill, VfxStep.When.TICK, center, ctx.caster.getLookAngle(), Motion.hold(duration));
                }
                Vfx.repeat(ctx, VfxStep.When.TICK, center, ctx.caster.getLookAngle(), tick[0]);
                double progress = (tick[0] + 1) / (double) duration;
                double curH = height * progress;
                if (tick[0] % 4 == 0) {
                    for (LivingEntity target : findTargets(ctx.level, ctx.caster, center.add(0, curH * 0.4, 0), radius)) {
                        boolean firstHit = hit.add(target.getUUID());
                        if (firstHit || tick[0] % 12 == 0) {
                            SkillEngine.dealSkillDamage(ctx, target, firstHit ? damage : damage * 0.5f);
                            applyKnockback(ctx, target, new Vec3(0, 1, 0), 0.15, knockUp);
                        }
                    }
                }
                tick[0]++;
                return true;
            });
        }
    }

    /** Telegraphed sky meteor / light rain / bomb drop from above target area. */
    private static void skyDrop(CastContext ctx) {
        double range = Math.max(4.0, ctx.skill.param("range", 28.0));
        double radius = Math.max(2.0, ctx.skill.param("radius", 5.5));
        int count = Math.max(1, Math.min(8, ctx.skill.intParam("count", 1)));
        int interval = Math.max(3, ctx.skill.intParam("interval", 6));
        double skyHeight = Math.max(10.0, Math.min(26.0, ctx.skill.param("skyHeight", 18.0)));
        float damage = (float) ctx.skill.param("damage", 15.0);
        double knockback = ctx.skill.param("knockback", 1.5);
        double knockUp = ctx.skill.param("knockUp", 0.55);
        double slant = ctx.skill.param("slant", 0.0);

        Vec3 targetBase = raycastTarget(ctx, range);
        Vec3 look = ctx.caster.getLookAngle();
        Vec3 sky = new Vec3(-look.x * slant * skyHeight, skyHeight, -look.z * slant * skyHeight);
        int fall = (int) Math.ceil(skyHeight / 1.8);
        RandomSource random = ctx.level.getRandom();

        for (int i = 0; i < count; i++) {
            double spreadR = count == 1 ? 0.0 : radius * 0.8;
            double ox = (random.nextDouble() - 0.5) * 2.0 * spreadR;
            double oz = (random.nextDouble() - 0.5) * 2.0 * spreadR;
            Vec3 landing = targetBase.add(ox, 0, oz);
            int delay = i * interval;
            final int[] tick = {0};
            FxMesh.play(ctx.level, ctx.skill, VfxStep.When.TICK, landing, look, Motion.hold(delay + fall));

            SkillEngine.scheduleTask(ctx.caster.getUUID(), () -> {
                if (!ctx.caster.isAlive() || ctx.caster.level() != ctx.level) {
                    return false;
                }
                Vfx.repeat(ctx, VfxStep.When.TICK, landing.add(0, 0.2, 0), look, tick[0]);
                int falling = tick[0]++ - delay;
                if (falling < 0) {
                    return true;
                }
                if (falling == 0) {
                    FxMesh.play(ctx.level, ctx.skill, VfxStep.When.PATH, landing.add(sky), sky.scale(-1), Motion.fly(sky.scale(-1.0 / fall), 0, fall));
                }
                Vfx.repeat(ctx, VfxStep.When.PATH, landing.add(sky.scale(1.0 - (double) falling / fall)), sky.scale(-1), falling);
                if (falling >= fall) {
                    double impactR = count == 1 ? radius : Math.max(2.6, radius * 0.55);
                    Vfx.once(ctx, VfxStep.When.IMPACT, landing.add(0, 0.4, 0), look);
                    ctx.level.playSound(null, landing.x, landing.y, landing.z,
                            SoundEvents.GENERIC_EXPLODE.value(), ctx.caster.getSoundSource(), 1.0f, count == 1 ? 0.7f : 1.1f);
                    for (LivingEntity target : findTargets(ctx.level, ctx.caster, landing.add(0, 0.8, 0), impactR)) {
                        SkillEngine.dealSkillDamage(ctx, target, damage);
                        applyKnockback(ctx, target, target.position().subtract(landing), knockback, knockUp);
                    }
                    return false;
                }
                return true;
            });
        }
    }

    /** Launches caster upward and slams down with an explosive shockwave ring (Rocket Crash, Heavenly Stomp, Self-Destruct). */
    private static void leapSlam(CastContext ctx) {
        double radius = Math.max(2.5, ctx.skill.param("radius", 6.5));
        float damage = (float) ctx.skill.param("damage", 14.0);
        double knockback = ctx.skill.param("knockback", 1.7);
        double knockUp = ctx.skill.param("knockUp", 0.65);

        Vec3 lookH = new Vec3(ctx.caster.getLookAngle().x, 0, ctx.caster.getLookAngle().z);
        Vec3 forward = lookH.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 0) : lookH.normalize().scale(0.85);
        ctx.caster.setDeltaMovement(forward.x, 0.95, forward.z);
        ctx.caster.hurtMarked = true;
        ctx.caster.resetFallDistance();
        ctx.level.playSound(null, ctx.caster.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, ctx.caster.getSoundSource(), 0.9f, 0.75f);

        int fx = FxMesh.play(ctx.level, ctx.skill, VfxStep.When.PATH, ctx.caster.position(), lookH, Motion.follow(ctx.caster, 45));
        final int[] tick = {0};
        final boolean[] slamming = {false};
        SkillEngine.scheduleTask(ctx.caster.getUUID(), () -> {
            if (!ctx.caster.isAlive() || ctx.caster.level() != ctx.level || tick[0] > 45) {
                return false;
            }
            SkillEngine.carried(ctx.caster);
            if (!slamming[0] && tick[0] >= 8) {
                slamming[0] = true;
                ctx.caster.setDeltaMovement(forward.x * 0.5, -1.6, forward.z * 0.5);
                ctx.caster.hurtMarked = true;
            }
            Vfx.repeat(ctx, VfxStep.When.PATH, ctx.caster.position().add(0, 0.5, 0), ctx.caster.getLookAngle(), tick[0]);

            if (slamming[0] && (ctx.caster.onGround() || tick[0] >= 22)) {
                Vec3 center = ctx.caster.position().add(0, 0.4, 0);
                FxMesh.stop(ctx.level, fx, center);
                Vfx.once(ctx, VfxStep.When.IMPACT, center, lookH);
                ctx.level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), ctx.caster.getSoundSource(), 1.0f, 0.65f);
                for (LivingEntity target : findTargets(ctx.level, ctx.caster, center, radius)) {
                    SkillEngine.dealSkillDamage(ctx, target, damage);
                    applyKnockback(ctx, target, target.position().subtract(center), knockback, knockUp);
                }
                return false;
            }
            tick[0]++;
            return true;
        });
    }

    /** Advancing twin tsunami / ice surge / cyclone wave fronts across terrain. */
    private static void twinWave(CastContext ctx) {
        double speed = Math.max(0.4, ctx.skill.param("speed", 1.1));
        int duration = Math.max(10, Math.min(45, ctx.skill.intParam("duration", 24)));
        double width = Math.max(2.0, ctx.skill.param("width", 4.5));
        float damage = (float) ctx.skill.param("damage", 13.0);
        double knockback = ctx.skill.param("knockback", 1.6);
        double knockUp = ctx.skill.param("knockUp", 0.55);

        Vec3 lookH = new Vec3(ctx.caster.getLookAngle().x, 0, ctx.caster.getLookAngle().z);
        Vec3 forward = lookH.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : lookH.normalize();
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        boolean dual = ctx.skill.intParam("dual", 1) > 0;

        ctx.level.playSound(null, ctx.caster.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, ctx.caster.getSoundSource(), 0.8f, 0.65f);
        Set<UUID> hit = new HashSet<>();
        final int[] tick = {0};
        final Vec3 origin = ctx.caster.position().add(0, 0.6, 0);
        for (int w = dual ? -1 : 0; w <= (dual ? 1 : 0); w += 2) {
            FxMesh.play(ctx.level, ctx.skill, VfxStep.When.PATH, origin.add(forward.scale(2.0)).add(side.scale(w * width * 0.65)), forward,
                    Motion.fly(forward.scale(speed), 0, duration));
        }

        SkillEngine.scheduleTask(ctx.caster.getUUID(), () -> {
            if (!ctx.caster.isAlive() || ctx.caster.level() != ctx.level || tick[0] >= duration) {
                return false;
            }
            double dist = 2.0 + tick[0] * speed;
            Vec3 front = origin.add(forward.scale(dist));
            int count = dual ? 2 : 1;
            for (int w = 0; w < count; w++) {
                double lateral = dual ? (w == 0 ? -width * 0.65 : width * 0.65) : 0.0;
                Vec3 waveCenter = front.add(side.scale(lateral));
                Vfx.repeat(ctx, VfxStep.When.PATH, waveCenter.add(0, 0.2, 0), forward, tick[0]);
                for (LivingEntity target : findTargets(ctx.level, ctx.caster, waveCenter, width * 0.85)) {
                    if (hit.add(target.getUUID())) {
                        SkillEngine.dealSkillDamage(ctx, target, damage);
                        applyKnockback(ctx, target, forward, knockback, knockUp);
                    }
                }
            }
            tick[0]++;
            return true;
        });
    }

    /** Instant teleport onto aimed enemy/spot followed by explosive kick/slash AoE (Light Reflection Kick). */
    private static void blinkStrike(CastContext ctx) {
        double distance = Math.max(4.0, Math.min(32.0, ctx.skill.param("distance", 22.0)));
        double radius = Math.max(2.0, ctx.skill.param("radius", 4.5));
        float damage = (float) ctx.skill.param("damage", 13.0);
        double knockback = ctx.skill.param("knockback", 1.8);
        double knockUp = ctx.skill.param("knockUp", 0.45);

        LivingEntity aimed = findAimedEntity(ctx, distance, 2.5);
        Vec3 dest = aimed != null ? aimed.position().subtract(ctx.caster.getLookAngle().scale(1.1)) : findSafeBlinkTarget(ctx, distance);

        ctx.caster.teleportTo(ctx.level, dest.x, dest.y, dest.z, Set.of(), ctx.caster.getYRot(), ctx.caster.getXRot());
        ctx.caster.resetFallDistance();

        Vec3 hitCenter = aimed != null ? aimed.position().add(0, 0.9, 0) : dest.add(0, 0.9, 0);
        ctx.level.playSound(null, hitCenter.x, hitCenter.y, hitCenter.z, SoundEvents.PLAYER_ATTACK_CRIT, ctx.caster.getSoundSource(), 1.0f, 1.25f);
        ctx.level.playSound(null, hitCenter.x, hitCenter.y, hitCenter.z, SoundEvents.GENERIC_EXPLODE.value(), ctx.caster.getSoundSource(), 0.7f, 1.6f);

        Vec3 dir = ctx.caster.getLookAngle();
        Vfx.once(ctx, VfxStep.When.IMPACT, hitCenter, dir);
        for (LivingEntity target : findTargets(ctx.level, ctx.caster, hitCenter, radius)) {
            SkillEngine.dealSkillDamage(ctx, target, damage);
            applyKnockback(ctx, target, dir, knockback, knockUp);
        }
    }

    /** Beast form transformation (dual-form fruits like Dragon swap West/East with Shift+Z). */
    private static void transform(CastContext ctx) {
        if (!(ctx.caster instanceof ServerPlayer player)) {
            return;
        }
        double scale = Math.max(1.2, Math.min(3.5, ctx.skill.param("scale", 2.0)));
        double reachBonus = Math.max(0.5, Math.min(6.0, ctx.skill.param("reachBonus", 3.0)));
        int duration = Math.max(100, Math.min(2400, ctx.skill.intParam("duration", 1200)));
        com.minefruit.data.FruitDef def = com.minefruit.data.DefinitionRegistry.getFruitForForm(ctx.source.id());
        String targetForm = ctx.source.id();
        boolean dual = false;
        boolean useAlt = false;
        if (def != null && def.form() != null) {
            targetForm = def.form().model();
            if (!def.form().altModel().isEmpty()) {
                dual = true;
                if (ctx.caster.isShiftKeyDown()) {
                    targetForm = def.form().altModel();
                    useAlt = true;
                }
            }
        }
        boolean active = com.minefruit.form.FormManager.toggle(player, targetForm, scale, reachBonus, duration);
        if (active) {
            Vfx.once(ctx, VfxStep.When.IMPACT, ctx.caster.position().add(0, 0.9, 0), ctx.caster.getLookAngle());
            ctx.level.playSound(null, ctx.caster.blockPosition(), SoundEvents.TOTEM_USE, ctx.caster.getSoundSource(), 0.85f, 0.9f);
            if (dual) {
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.translatable(useAlt ? "message.minefruit.form_east" : "message.minefruit.form_west")
                                .withStyle(net.minecraft.ChatFormatting.GREEN),
                        true
                );
            }
        }
    }
}

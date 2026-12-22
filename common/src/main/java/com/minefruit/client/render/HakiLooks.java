package com.minefruit.client.render;

import com.minefruit.client.fx.FxRenderer;
import com.minefruit.fx.FxKind;
import com.minefruit.fx.FxMesh;
import com.minefruit.fx.FxParticles;
import com.minefruit.fx.MeshStep;
import com.minefruit.fx.VfxStep;
import com.minefruit.haki.HakiColor;
import com.minefruit.net.FxPayload;
import com.minefruit.net.HakiLookPayload;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** How the Ironward Aura of each player looks right now. */
public final class HakiLooks {
    /** How far the aura reaches at each tier: up to the elbow, the whole arm, then torso, head and legs as well. */
    private static final float[] REACH = {0.0f, 0.5f, 1.0f, 3.6f};
    private static final double EMBER_RANGE = 48.0;
    private static final float RISE = 0.09f;            // of the light, which burns upwards like a flame, in blocks
    private static final float REST = 0.22f;            // of the flames around a body that is coated from head to toe, once they have died down
    private static final long HOT = 450L;               // how long they burn at their highest, in milliseconds
    private static final float LONGEST_TRAIL = 0.8f;
    private static final float DASH = 0.85f * 1.3f;     // from this speed on fabulous graphics leave images of the player behind

    /**
     * The reach grows from the fist, where it is 0, over the shoulder at 1 and the hip at 2 down to the feet at 3 and a bit further, so
     * no border stays on them.
     */
    public record Look(HakiColor color, boolean active, float from, float to, long since, Motion motion) {
        private static final Look NONE = new Look(HakiColor.VIOLET, false, 0.0f, 0.0f, 0L, new Motion());

        /** The aura comes on in surges and goes out faster than it came. */
        public float reach() {
            float t = Mth.clamp((Util.getMillis() - since) / time(), 0.0f, 1.0f);
            float part = active ? t * (2.0f - t) + 0.04f * Mth.sin(t * 6.0f * Mth.PI) * (1.0f - t) : t * t * (3.0f - 2.0f * t);
            return Mth.lerp(part, from, to);
        }

        private float time() {
            float way = Math.abs(to - from);
            return active ? 140.0f + 150.0f * way : 120.0f + 110.0f * way;
        }

        /** How brightly the aura flares up, from 0 to 1: when it has just come on, and in the arms with every strike. */
        float flare(boolean arm) {
            long now = Util.getMillis();
            float struck = fading(now - motion.struck, 380.0f) * (arm ? 0.8f : 0.3f);
            // where flames burn the metal stays dark in front of them
            float settled = active && from < to ? fading(Math.abs(now - since - time()), 420.0f) * (to < REACH[3] ? 1.0f : 0.35f) : 0.0f;
            return HakiShaders.flashes() * Math.max(struck, settled);
        }

        /** How high the flames burn, from 0 to 1. Only the last tier has them: first in the arms, then all over the body, where they stay as a low fire. */
        float blaze(boolean arm) {
            if (Math.max(from, to) < REACH[3]) {
                return 0.0f;
            }
            if (!active) {
                return REST * Mth.clamp(reach() / REACH[3], 0.0f, 1.0f);
            }
            float rest = REST + (arm ? 0.3f * fading(Util.getMillis() - motion.struck, 380.0f) : 0.0f);
            if (from >= to) {
                return rest;
            }
            float after = Util.getMillis() - since - time();
            float early = arm ? 0.6f : 0.35f;
            float high = after < 0.0f ? early * Math.min(1.0f, 3.0f * (1.0f + after / time()))
                    : after < HOT ? Mth.lerp(Math.min(1.0f, after / 80.0f), early, 1.0f) : fading(after - HOT, 1100.0f);
            return Math.max(rest, high * (0.5f + 0.5f * HakiShaders.flashes()));
        }

        private static float fading(float age, float length) {
            float left = Math.max(0.0f, 1.0f - age / length);
            return left * left;
        }

        /** Light in the eyes, from 0 to 1, while the Farsight Aura is on. */
        float eyes() {
            float age = Util.getMillis() - motion.sensingSince;
            return motion.sensing ? Math.min(1.0f, age / 160.0f) * (0.8f + 0.2f * fading(age, 900.0f)) : Math.max(0.0f, 0.8f - age / 250.0f);
        }

        /** Where the tips of the light are carried, away from the way the player moves. */
        Vector3f lean(float partialTick) {
            return motion.lastTrail.lerp(motion.trail, partialTick, new Vector3f()).add(0.0f, RISE, 0.0f);
        }
    }

    private static final class Motion {
        private final Vector3f trail = new Vector3f();
        private final Vector3f lastTrail = new Vector3f();
        private long struck = -1000L;
        private boolean settled = true;
        private boolean sensing;
        private long sensingSince = -1000L;
    }

    private static final ParticleOptions[] EMBERS = Arrays.stream(HakiColor.values()).map(color -> FxParticles.parse("minefruit:ember#%06X@0.7".formatted(color.rgb)))
            .toArray(ParticleOptions[]::new);
    private static final Map<UUID, Look> LOOKS = new HashMap<>();

    private HakiLooks() {
    }

    public static Look get(UUID playerId) {
        return LOOKS.getOrDefault(playerId, Look.NONE);
    }

    public static void set(HakiLookPayload p) {
        Look last = LOOKS.get(p.playerId());
        float to = p.active() ? REACH[Mth.clamp(p.tier(), 0, 3)] : 0.0f;
        // somebody who comes into view with the aura on does not switch it on again
        Look look = new Look(HakiColor.of(p.color()), p.active(), last == null ? to : last.reach(), to,
                last != null && last.to == to ? last.since : Util.getMillis(), last == null ? new Motion() : last.motion);
        LOOKS.put(p.playerId(), look);
        if (p.sensing() != look.motion.sensing) {
            look.motion.sensing = p.sensing();
            look.motion.sensingSince = Util.getMillis();
        }
        if (last != null && p.active() && last.to < to) {
            look.motion.settled = false;
            if (Minecraft.getInstance().level == null || !(Minecraft.getInstance().level.getPlayerByUUID(p.playerId()) instanceof AbstractClientPlayer player)) {
                return;
            }
            if (to == REACH[3] && seen(Minecraft.getInstance(), player)) {
                whirl(player, look.color.rgb);
            }
            if (!last.active && !CastPose.busy(p.playerId(), player.tickCount) && !SwingPose.busy(p.playerId(), player.tickCount) && !ClientFormCache.hasForm(p.playerId())) {
                CastPose.start(player, "clench");
            }
        }
    }

    /** Whether there is anything to see of the light around a player. */
    private static boolean seen(Minecraft mc, AbstractClientPlayer player) {
        return !player.isInvisible() && !player.isSpectator() && (player != mc.player || !mc.options.getCameraType().isFirstPerson())
                && player.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) < EMBER_RANGE * EMBER_RANGE;
    }

    /** White wind that races around a player while the last tier spreads over the body, and sparks that rise in it. */
    private static void whirl(AbstractClientPlayer player, int rgb) {
        play(player, player.position(),
                mesh(FxKind.ARCS, "", 0xDDE6F4, 0xFFFFFF, MeshStep.SIZE, 1.15f, MeshStep.LEN, 170, MeshStep.LIFE, 19, MeshStep.PLIFE, 6, MeshStep.N, 11, MeshStep.WIDTH, 0.09f,
                        MeshStep.RISE, 1.2f, MeshStep.Y, -0.7f, MeshStep.FLOW, 1, MeshStep.INK, 0, MeshStep.ALPHA, 0.85f),
                mesh(FxKind.EMIT, "ember", rgb, FastColor.ARGB32.lerp(0.35f, rgb, 0xFFFFFF), MeshStep.SIZE, 0.9f, MeshStep.LEN, 0.24f, MeshStep.LIFE, 12, MeshStep.PLIFE, 14, MeshStep.RATE, 2.2f, MeshStep.WIDTH, 0.05f,
                        MeshStep.RISE, 0.05f, MeshStep.FLARE, 0.9f, MeshStep.FLOW, 1, MeshStep.STRETCH, 1.2f, MeshStep.Y, 0.2f));
    }

    /** The moment the last tier has spread over the whole body. */
    private static void burst(AbstractClientPlayer player, int rgb, boolean seen) {
        play(player, player.position(),
                mesh(FxKind.RING, "", 0xDDE6F4, 0xFFFFFF, MeshStep.SIZE, 3.4f, MeshStep.LIFE, 9, MeshStep.WIDTH, 0.35f, MeshStep.LEN, 0.3f, MeshStep.ALPHA, 0.8f),
                mesh(FxKind.SHAKE, "", 0, 0, MeshStep.SIZE, 9, MeshStep.WIDTH, 0.7f, MeshStep.LIFE, 9));
        if (seen) {
            play(player, player.position().add(0, player.getBbHeight() * 0.55, 0),
                    mesh(FxKind.EMIT, "ember", rgb, FastColor.ARGB32.lerp(0.35f, rgb, 0xFFFFFF), MeshStep.SIZE, 0.5f, MeshStep.LEN, 0.3f, MeshStep.LIFE, 1, MeshStep.PLIFE, 20, MeshStep.N, 30, MeshStep.WIDTH, 0.06f,
                            MeshStep.DRAG, 0.12f, MeshStep.RISE, 0.006f, MeshStep.STRETCH, 1.6f));
        }
    }

    private static void play(AbstractClientPlayer player, Vec3 at, MeshStep... steps) {
        FxRenderer.spawn(new FxPayload(-1, at, new Vec3(0, 0, 1), FxMesh.Motion.follow(player, 0), List.of(steps)));
    }

    /** Values are pairs of a key and a number. */
    private static MeshStep mesh(FxKind kind, String tex, int c1, int c2, float... values) {
        float[] num = new float[MeshStep.FOLLOW + 1];
        Arrays.fill(num, Float.NaN);
        num[MeshStep.FOLLOW] = kind == FxKind.RING ? 0 : 1;
        for (int i = 0; i < values.length; i += 2) {
            num[(int) values[i]] = values[i + 1];
        }
        return new MeshStep(VfxStep.When.CAST, kind, tex, c1, c2, false, num);
    }

    /** The aura flares up in the arms of a player who strikes. */
    static void strike(UUID playerId) {
        Look look = LOOKS.get(playerId);
        if (look != null) {
            look.motion.struck = Util.getMillis();
        }
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        HakiShaders.tick();
        Senses.tick();
        for (AbstractClientPlayer player : mc.level.players()) {
            Look look = get(player.getUUID());
            float reach = look.reach();
            if (reach <= 0.0f) {
                continue;
            }
            Motion motion = look.motion;
            motion.lastTrail.set(motion.trail);
            Vector3f way = new Vector3f((float) (player.xo - player.getX()), (float) (player.yo - player.getY()), (float) (player.zo - player.getZ())).mul(1.3f);
            boolean seen = seen(mc, player);
            if (seen && look.active && HakiShaders.detail() == 2 && way.lengthSquared() > DASH * DASH) {
                Ghosts.leave(player, look.color.rgb, 0.55f, 300L);
            }
            motion.trail.lerp(way.length() > LONGEST_TRAIL ? way.normalize(LONGEST_TRAIL) : way, 0.45f);
            if (player.swinging && player.swingTime == 0) {
                strike(player.getUUID());
            }
            boolean spreading = look.active && reach != look.to;
            boolean settles = !spreading && !motion.settled;
            motion.settled |= settles;
            if (settles && look.active && look.to == REACH[3] && !player.isSpectator()) {
                burst(player, look.color.rgb, seen);
            }
            if (seen) {
                embers(mc, player, look, reach, spreading, settles);
            }
        }
    }

    /** Embers rise from the coated parts of the body, and fly off all at once when the aura has spread as far as it goes. */
    private static void embers(Minecraft mc, AbstractClientPlayer player, Look look, float reach, boolean spreading, boolean burst) {
        RandomSource random = player.getRandom();
        ParticleOptions ember = EMBERS[look.color.ordinal()];
        float yaw = player.yBodyRot * Mth.DEG_TO_RAD;
        for (int i = burst ? 14 : spreading ? 3 : random.nextInt(reach > 1.0f ? 3 : 4) == 0 ? 1 : 0; i > 0; i--) {
            double side = (random.nextBoolean() ? 0.36 : -0.36) * (reach > 1.0f && !spreading ? random.nextDouble() : 1.0) * player.getScale();
            double height = spreading ? 0.4 + 0.35 * reach : reach > 1.0f ? random.nextDouble() * 0.9 : 0.42;
            double speed = burst ? 0.09 : 0.012;
            mc.level.addParticle(ember, player.getX() + Mth.cos(yaw) * side + random.nextGaussian() * 0.08, player.getY(Math.min(height, 1.0)),
                    player.getZ() + Mth.sin(yaw) * side + random.nextGaussian() * 0.08,
                    random.nextGaussian() * speed, 0.03 + random.nextDouble() * (burst ? 0.09 : 0.03), random.nextGaussian() * speed);
        }
    }

    public static void clear() {
        LOOKS.clear();
        SenseEyes.clear();
        Ghosts.clear();
    }

    /** Resources have changed, and with them the models of the weapons. */
    public static void reload() {
        HakiBlade.clear();
        HakiShaders.bake();
    }
}

package com.minefruit.client.fx;

import com.minefruit.client.fx.FxCanvas.Pass;
import com.minefruit.fx.FxKind;
import com.minefruit.fx.MeshStep;
import com.minefruit.net.FxPayload;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Deque;

import static com.minefruit.fx.MeshStep.*;

/** One running mesh effect. Geometry is rebuilt every frame from age and seed, so only motion is ticked. */
final class Fx {
    private static final int TRAIL_POINTS = 14;
    private static final int BLACK = 0x07040C;
    private static final int BLACK_EDGE = 0x2A2238;
    // largest size of a model per block of distance, so nothing near the camera hides the fight
    private static final float CLOSE = 0.52f;
    // side view of a breaking wave: forward, up
    private static final float[][] WAVE = {{-1.15f, 0}, {-0.45f, 0.55f}, {0.02f, 0.98f}, {0.42f, 1.0f}, {0.5f, 0.72f}, {0.12f, 0.45f}, {0.0f, 0}};

    final int group;
    private final MeshStep step;
    private final FxKind kind;
    private int entityId;
    private final float rayLen;
    private final int seed;
    private final int delay;
    private final Vector3f fwd;
    private final Vector3f side = new Vector3f();
    private final Vector3f up = new Vector3f();
    private final float gravity;
    private final Deque<Vec3> trail = new ArrayDeque<>();
    private final FxEmitter bits;
    private Vec3 pos;
    private Vec3 prev;
    private Vec3 vel;
    private int age;
    private int life;
    private BlockState[] ground;
    private int groundLight;

    Fx(ClientLevel level, FxPayload p, MeshStep step) {
        this.group = p.group();
        this.step = step;
        this.kind = step.kind();
        this.entityId = p.motion().life() > 0 || kind.attached() || step.num(FOLLOW, 0) > 0 ? p.motion().entityId() : -1;
        this.bits = kind == FxKind.EMIT ? new FxEmitter(step) : null;
        this.vel = p.motion().vel();
        this.gravity = p.motion().gravity();
        this.rayLen = p.motion().len();
        this.seed = level.random.nextInt(1 << 20);
        this.delay = (int) step.num(DELAY, 0);
        this.life = Math.max(1, (int) step.num(LIFE, p.motion().life() > 0 ? p.motion().life() : 12));
        this.fwd = p.dir().toVector3f();
        aim();
        Vec3 at = p.pos();
        if (entityId < 0) {
            at = at.add(new Vec3(fwd).scale(step.num(FWD, 0))).add(new Vec3(side).scale(step.num(SIDE, 0)));
            if (kind.grounded()) {
                at = floor(level, at);
            }
            at = at.add(0, step.num(Y, 0), 0);
        }
        this.pos = at;
        this.prev = at;
        if (kind == FxKind.DEBRIS) {
            sampleGround(level);
        }
    }

    /** Rebuilds the side and up axes after fwd changed. */
    private void aim() {
        side.set(0, 1, 0);
        if (Math.abs(fwd.y) > 0.95f) {
            side.set(1, 0, 0);
        }
        side.cross(fwd).normalize();
        fwd.cross(side, up).normalize();
    }

    private static Vec3 floor(ClientLevel level, Vec3 at) {
        BlockHitResult hit = level.clip(new ClipContext(at.add(0, 1.5, 0), at.add(0, -7, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? at : hit.getLocation();
    }

    private void sampleGround(ClientLevel level) {
        ground = new BlockState[8];
        float r = step.num(SIZE, 4) * 0.7f;
        for (int i = 0; i < ground.length; i++) {
            float a = Mth.TWO_PI * i / ground.length;
            ground[i] = level.getBlockState(BlockPos.containing(pos.x + Mth.cos(a) * r, pos.y - 0.5, pos.z + Mth.sin(a) * r));
        }
        groundLight = LevelRenderer.getLightColor(level, BlockPos.containing(pos.x, pos.y + 1, pos.z));
    }

    /** Returns false when the effect is over. */
    boolean tick(ClientLevel level) {
        age++;
        prev = pos;
        if (age > delay && vel != Vec3.ZERO) {
            pos = pos.add(vel);
            vel = vel.add(0, -gravity, 0);
            if (kind.grounded()) {
                pos = floor(level, pos);
            }
        }
        Entity e = entityId < 0 ? null : level.getEntity(entityId);
        if (entityId >= 0 && e == null) {
            return false;
        }
        if (e != null && age > delay && step.num(FOLLOW, 0) < 0) {      // left behind on the floor by the runner
            pos = floor(level, e.position().add(new Vec3(side).scale(step.num(SIDE, 0))));
            prev = pos;
            entityId = -1;
            e = null;
        }
        if (bits != null) {
            emit(level, e);
            return age < delay + life || !bits.isEmpty();
        }
        if (e != null && kind != FxKind.SLASH && e.position().distanceToSqr(e.xo, e.yo, e.zo) > 0.02) {
            fwd.set((float) (e.getX() - e.xo), (float) (e.getY() - e.yo), (float) (e.getZ() - e.zo)).normalize();
            aim();
        }
        if (kind == FxKind.TRAIL) {
            trail.addFirst(e == null ? pos : e.position().add(0, e.getBbHeight() * 0.5, 0));
            if (trail.size() > TRAIL_POINTS) {
                trail.removeLast();
            }
        }
        return age < delay + life;
    }

    private void emit(ClientLevel level, Entity e) {
        Vec3 at = e == null ? pos : e.position().add(fwd.x * step.num(SIDE, 0), step.num(Y, e.getBbHeight() * 0.5f), fwd.z * step.num(SIDE, 0));
        bits.tick(at);
        int since = age - delay - 1;
        float share = switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1.0f;
            case DECREASED -> 0.5f;
            case MINIMAL -> 0.25f;
        };
        float rate = step.num(RATE, 0) * share;
        if (since == 0) {
            bits.emit(level.random, at, fwd, Mth.ceil((int) step.num(N, 0) * share));
        }
        if (rate > 0 && since >= 0 && since < life) {
            bits.emit(level.random, at, fwd, (int) (rate * (since + 1)) - (int) (rate * since));
        }
    }

    /** Pulls the remaining life down to a short fade; a flying effect ends where the server says it hit. */
    void stop(Vec3 at) {
        if (vel.lengthSqr() > 0) {
            pos = at;
            vel = Vec3.ZERO;
        }
        life = Math.min(life, Math.max(1, age - delay + 3));
    }

    private float rnd(int i) {
        int h = (seed + i * 374761393) * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return (h >>> 8 & 0xFFFF) / 65535.0f;
    }

    private static float easeOut(float t) {
        float q = 1.0f - Mth.clamp(t, 0.0f, 1.0f);
        return 1.0f - q * q * q;
    }

    /** Overshoots a little before it settles. */
    private static float easeBack(float t) {
        float q = Mth.clamp(t, 0.0f, 1.0f) - 1.0f;
        return 1.0f + 2.7f * q * q * q + 1.7f * q * q;
    }

    private float fadeEdges(float t) {
        return step.num(ALPHA, 1) * Math.min(1.0f, Math.min(t * 8.0f, (1.0f - t) * 4.0f));
    }

    private BufferBuilder layer(FxCanvas cv, String tex, Pass pass) {
        return cv.layer(FxTextures.get(tex, step.c1(), step.c2()), pass);
    }

    /** Local frame: x = side, y = up, z = forward. */
    private Matrix4f frame(Vector3f o) {
        return new Matrix4f(side.x, side.y, side.z, 0, up.x, up.y, up.z, 0, fwd.x, fwd.y, fwd.z, 0, o.x, o.y, o.z, 1);
    }

    /** Local frame whose y axis runs along the effect direction, for beams (+1) and tails (-1). */
    private Matrix4f shaft(Vector3f o, float sign) {
        return new Matrix4f(side.x, side.y, side.z, 0, fwd.x * sign, fwd.y * sign, fwd.z * sign, 0,
                up.x * -sign, up.y * -sign, up.z * -sign, 0, o.x, o.y, o.z, 1);
    }

    /** Box around everything the effect draws from its point, rather too big than too small. */
    private AABB bounds(Vec3 at) {
        float size = step.num(SIZE, 5);
        float len = step.num(LEN, 12);
        if (kind == FxKind.BEAM || kind == FxKind.BOLT) {
            boolean sky = kind == FxKind.BOLT && step.num(RISE, 0) > 0;
            float reach = !sky && rayLen > 0 ? rayLen : len;
            return new AABB(at, sky ? at.add(0, reach, 0) : at.add(new Vec3(fwd).scale(reach))).inflate(size * 5 + step.num(WIDTH, 0) + reach * 0.25);
        }
        double side = 1 + step.num(WIDTH, 0) + switch (kind) {
            case DOME, RING, STREAKS, ARCS, SHOWER -> size * 1.2;
            case SLASH, DECAL, DISC, WINGS -> size * 1.7 * Math.max(1, step.num(GROW, 1));
            case ORB -> size * 6 + step.num(LEN, 0) * 1.2;
            case PROP -> size * 1.8 + step.num(LEN, 0);
            case PILLAR -> size * 1.7 * Math.max(1, step.num(FLARE, 1));
            case SPIKES -> size + step.num(WIDTH, 1.6f) * 1.5 + step.num(LEN, 0) * 1.1;
            case DEBRIS -> size * Math.max(1.0, 0.1 * life) + 3;
            case WAVE -> size * 1.5 + len * 1.2;
            default -> size * 2.6;
        };
        double high = switch (kind) {
            case PILLAR, SHOWER, AURA, WAVE -> len * 1.2;
            case ARCS -> step.num(RISE, 0);
            default -> 0;
        };
        return new AABB(at.x - side, at.y - side, at.z - side, at.x + side, at.y + side + high, at.z + side);
    }

    void render(FxCanvas cv, ClientLevel level, Vec3 cam, Frustum view, float pt, PoseStack blockPose, MultiBufferSource buffers) {
        if (bits != null) {
            if (!bits.visible(view)) {
                return;
            }
            BufferBuilder out = layer(cv, step.tex(), step.glow() ? Pass.GLOW : Pass.BLEND);
            bits.render(cv, out, FxTextures.sheet(step.tex()), cam, pt);
            return;
        }
        float time = age - delay + pt;
        if (time < 0) {
            return;
        }
        float t = Math.min(1.0f, time / life);
        Vec3 at = prev.lerp(pos, pt);
        Entity e = entityId < 0 ? null : level.getEntity(entityId);
        float yaw = 0;
        if (e != null) {
            double lift = kind == FxKind.PROP || kind == FxKind.ORB || kind == FxKind.DOME || kind == FxKind.SLASH || kind == FxKind.ARCS || kind == FxKind.DISC || kind == FxKind.STREAKS ? e.getBbHeight() * 0.55 : 0;
            at = e.getPosition(pt).add(0, lift + step.num(Y, 0), 0).add(new Vec3(fwd).scale(step.num(FWD, 0)));
            if ((kind == FxKind.PROP || kind == FxKind.ORB) && firstPerson(e)) {
                at = at.add(fwd.x * 2.4, fwd.y * 2.4 - 1.1, fwd.z * 2.4);   // in front of the camera instead of around it
            }
            yaw = e instanceof LivingEntity le ? Mth.rotLerp(pt, le.yBodyRotO, le.yBodyRot) : e.getViewYRot(pt);
        }
        if (kind != FxKind.TRAIL && !view.isVisible(bounds(at))) {
            return;
        }
        Vector3f o = at.subtract(cam).toVector3f();
        switch (kind) {
            case ORB -> orb(cv, o, time, t);
            case PROP -> prop(cv, o, time, t);
            case BEAM -> beam(cv, o, time, t);
            case RING -> ring(cv, o, time, t);
            case DOME -> dome(cv, o, time, t);
            case SLASH -> slash(cv, o, t);
            case PILLAR -> pillar(cv, o, time, t);
            case DECAL -> decal(cv, o, time, t);
            case BOLT -> bolt(cv, o, time, t);
            case SPIKES -> spikes(cv, o, time);
            case DEBRIS -> debris(o, time, blockPose, buffers);
            case FLASH -> flash(cv, o, t);
            case TRAIL -> trail(cv, cam);
            case AURA -> aura(cv, o, e, time, t);
            case WAVE -> wave(cv, o, time, t);
            case WINGS -> wings(cv, o, yaw, time, t);
            case SHOWER -> shower(cv, o, time, t);
            case EMIT -> throw new IllegalStateException("particles are drawn above");
            case ARCS -> arcs(cv, o, time);
            case STREAKS -> streaks(cv, o, t);
            case DISC -> disc(cv, o, yaw, time, t);
        }
    }

    private static boolean firstPerson(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        return e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    private boolean moving() {
        return entityId >= 0 || vel != Vec3.ZERO;
    }

    private void orb(FxCanvas cv, Vector3f o, float time, float t) {
        float r = step.num(SIZE, 0.6f) * (moving() ? Math.min(1.0f, 0.4f + time * 0.3f) : easeBack(t * 5) * Math.min(1.0f, (1 - t) * 5));
        float spin = time * 0.06f;
        Matrix4f m = frame(o).rotateY(time * 0.25f).rotateX(0.5f);
        BufferBuilder body = layer(cv, step.tex(), Pass.BLEND);
        BufferBuilder haze = layer(cv, step.tex(), Pass.GLOW);
        float tail = step.num(LEN, moving() ? r * 5 : 0);
        if (tail > 0) {
            FxCanvas.revolve(body, shaft(o, -1), new float[]{r * 0.96f, r * 0.8f, r * 0.5f, r * 0.12f}, new float[]{0, tail * 0.25f, tail * 0.6f, tail},
                    new float[]{0.95f, 0.8f, 0.45f, 0}, 10, 2, spin, tail * 0.5f, time * 0.22f, 0.04f);
            if (cv.halo) {
                FxCanvas.revolve(haze, shaft(o, -1), new float[]{r * 1.25f, r, r * 0.2f}, new float[]{0, tail * 0.4f, tail * 1.15f},
                        new float[]{0.28f, 0.2f, 0}, 10, 2, -spin, tail * 0.5f, time * 0.3f, 0);
            }
        }
        FxCanvas.sphere(body, m, r, spin, spin, 1);
        if (cv.halo) {
            FxCanvas.sphere(haze, m, r * 1.28f, -spin * 2, spin, 0.28f);
            glow(cv, o, r * 2.8f, 0.32f);
        }
    }

    private void prop(FxCanvas cv, Vector3f o, float time, float t) {
        Vector3f at = new Vector3f(fwd).mul(step.num(LEN, 0) * easeOut(t * 1.6f)).add(o);
        float s = Math.min(step.num(SIZE, 1), at.length() * CLOSE) * (moving() ? Math.min(1.0f, 0.5f + time * 0.25f) : easeBack(time / 4.0f)) * Math.min(1.0f, (life - time) / 3.0f);
        if (s <= 0.01f) {
            return;
        }
        Matrix4f m = frame(at)
                .rotateX((step.num(PITCH, 0) + step.num(RISE, 0) * time) * Mth.DEG_TO_RAD)
                .rotateY(step.num(FLARE, 0) * time * Mth.DEG_TO_RAD)
                .rotateZ((step.num(TILT, 0) + step.num(SPIN, 0) * time) * Mth.DEG_TO_RAD)
                .scale(s);
        FxModels.emit(cv, step.tex(), m, time, t * 1.6f, step.c1(), step.c2(), step.glow() ? 0.02f + s * 0.012f : 0);
        if (step.glow() && cv.halo) {
            glow(cv, at, s * 1.1f, 0.2f);
        }
    }

    private void beam(FxCanvas cv, Vector3f o, float time, float t) {
        float reach = (rayLen > 0 ? rayLen : step.num(LEN, 12)) * easeOut(time / 3.0f);
        float w = step.num(SIZE, 0.6f) * Math.min(1.0f, time / 1.5f) * Math.min(1.0f, (1 - t) * 3.0f) * (1.0f + 0.07f * Mth.sin(time * 2.6f));
        Matrix4f m = shaft(o, 1);
        float[] ys = {0, reach * 0.06f, reach * 0.5f, reach * 0.96f, reach};
        float flow = time * 0.35f;
        FxCanvas.revolve(layer(cv, step.tex(), Pass.BLEND), m, new float[]{w * 0.35f, w, w, w, w * 0.5f}, ys,
                new float[]{0.9f, 0.95f, 0.95f, 0.95f, 0.8f}, 12, 2, time * 0.05f, reach * 0.4f, flow, 0.05f);
        if (cv.halo) {
            FxCanvas.revolve(layer(cv, step.tex(), Pass.GLOW), m, new float[]{w * 0.5f, w * 1.45f, w * 1.35f, w * 1.45f, w * 0.6f}, ys,
                    new float[]{0.15f, 0.28f, 0.28f, 0.28f, 0}, 12, 2, -time * 0.08f, reach * 0.25f, flow * 1.6f, -0.08f);
        }
        FxCanvas.revolve(layer(cv, "glow_core", Pass.BLEND), m, new float[]{w * 0.2f, w * 0.55f, w * 0.55f, w * 0.55f, 0}, ys,
                new float[]{1, 1, 1, 1, 1}, 10, 1, 0, 1, 0, 0);
        int rings = (int) step.num(N, 0);
        if (rings > 0) {
            BufferBuilder rb = layer(cv, "shock", Pass.BLEND);
            for (int i = 0; i < rings; i++) {
                float y = reach * (((i + 0.5f) / rings + time * 0.02f) % 1.0f);
                float r = w * (1.6f + 0.5f * Mth.sin(time * 0.5f + i));
                FxCanvas.revolve(rb, m, new float[]{r * 0.75f, r * 1.25f}, new float[]{y, y + 0.1f}, new float[]{0.9f, 0.9f}, 16, 3, time * 0.1f, 1, 0, 0);
            }
        }
        if (cv.halo) {
            glow(cv, o, w * 2.6f, 0.7f);
            glow(cv, new Vector3f(fwd).mul(reach).add(o), w * 3.4f, 0.8f);
        }
    }

    /** Soft round light around a point. */
    private void glow(FxCanvas cv, Vector3f at, float half, float alpha) {
        cv.billboard(layer(cv, "glow", Pass.GLOW), at.x, at.y, at.z, half, 0, FxTextures.sheet("glow"), 0, alpha);
    }

    private void ring(FxCanvas cv, Vector3f o, float time, float t) {
        float size = step.num(SIZE, 5);
        float r = size * (0.12f + 0.88f * easeOut(t * 1.15f));
        float band = step.num(WIDTH, size * 0.34f) * (1 - t * 0.55f);
        float a = step.num(ALPHA, 1) * Math.min(1.0f, (1 - t) * 2.2f);
        String tex = step.tex().isEmpty() ? "shock" : step.tex();
        Matrix4f m = new Matrix4f().translation(o.x, o.y + 0.07f, o.z).rotateY(step.num(SPIN, 0) * time * Mth.DEG_TO_RAD);
        float uRep = Math.max(4, Math.round(size * 2));
        FxCanvas.revolve(layer(cv, tex, step.glow() ? Pass.GLOW : Pass.BLEND), m, new float[]{Math.max(0, r - band), r}, new float[]{0, 0},
                new float[]{a, a}, 32, uRep, 0, 1, 1, 0);
        float lip = step.num(LEN, 0.9f) * (1 - t * 0.7f);
        if (lip > 0.02f) {
            FxCanvas.revolve(layer(cv, tex, Pass.BLEND), m, new float[]{r, r + lip * 0.25f, r + lip * 0.7f}, new float[]{0, lip * 0.6f, lip},
                    new float[]{a, a * 0.8f, 0}, 32, uRep, time * 0.02f, 1, 1, 0);
        }
    }

    /** GROW 1 (default) bursts outward and fades, GROW 0 opens quickly and stays for its whole life. */
    private void dome(FxCanvas cv, Vector3f o, float time, float t) {
        boolean burst = step.num(GROW, 1) > 0;
        float r = step.num(SIZE, 5) * (burst ? easeOut(t * 1.3f) : easeOut(time / 6.0f));
        float a = step.num(ALPHA, 0.75f) * Math.min(1.0f, (1 - t) * (burst ? 1.8f : 8.0f)) * (o.length() < r * 1.1f ? 0.45f : 1);
        Matrix4f m = new Matrix4f().translation(o).rotateY(step.num(SPIN, 3) * time * Mth.DEG_TO_RAD);
        float flow = time * 0.03f;
        FxCanvas.sphere(layer(cv, step.tex(), step.glow() ? Pass.GLOW : Pass.BLEND), m, r, flow, flow, a);
        if (cv.halo) {
            FxCanvas.sphere(layer(cv, step.tex(), Pass.GLOW), m.rotateY(1.3f), r * 1.04f, -flow, flow * 2, a * 0.4f);
        }
    }

    private void slash(FxCanvas cv, Vector3f o, float t) {
        boolean flying = vel != Vec3.ZERO;
        float r = step.num(SIZE, 3) * (flying ? 1 : 0.82f + 0.18f * easeOut(t * 2));
        float width = step.num(WIDTH, r * 0.42f);
        float arc = step.num(LEN, 170) * Mth.DEG_TO_RAD;
        float sign = step.num(SPIN, 1) < 0 ? -1 : 1;
        Matrix4f m = frame(o).rotateZ(step.num(TILT, 20) * Mth.DEG_TO_RAD).rotateX(-step.num(PITCH, 0) * Mth.DEG_TO_RAD);
        if (flying) {
            m.translate(0, 0, -r * 0.6f);
        }
        float head = flying ? 1 : easeOut(t / 0.4f);
        float tail = flying ? 0 : easeIn((t - 0.25f) / 0.75f);
        float a = step.num(ALPHA, 1) * (flying ? Math.min(1.0f, (1 - t) * 4) : 1);
        stroke(cv, m, r, arc, width, sign, tail, head, a, false);
    }

    private static float easeIn(float t) {
        float q = Mth.clamp(t, 0.0f, 1.0f);
        return q * q;
    }

    /** A blade stroke: ink shadow, body and a thin white hot edge, visible between tail and head. */
    private void stroke(FxCanvas cv, Matrix4f m, float r, float arc, float width, float sign, float tail, float head, float a, boolean ink) {
        if (head - tail < 0.02f) {
            return;
        }
        BufferBuilder dark = cv.layer(FxTextures.get("slash", BLACK, BLACK_EDGE), Pass.BLEND);
        if (ink) {
            crescent(dark, m, r, arc, width, sign, tail, head, a);
            return;
        }
        crescent(dark, m, r * 0.965f, arc, width * 1.25f, sign, tail, head, a * 0.55f);
        crescent(layer(cv, "slash", Pass.BLEND), m, r, arc, width, sign, tail, head, a);
        if (cv.halo) {
            crescent(layer(cv, "slash", Pass.GLOW), m, r * 1.03f, arc, width * 0.8f, sign, tail, head, a * 0.35f);
        }
    }

    /** Crescent in the local xz plane whose width swells in the middle of the visible part. */
    private static void crescent(BufferBuilder b, Matrix4f m, float r, float arc, float width, float sign, float tail, float head, float alpha) {
        int seg = Math.max(4, (int) (arc * (head - tail) * 6));
        for (int i = 0; i < seg; i++) {
            crescentEdge(b, m, r, arc, width, sign, tail, head, (float) i / seg, alpha, true);
            crescentEdge(b, m, r, arc, width, sign, tail, head, (float) (i + 1) / seg, alpha, false);
        }
    }

    private static void crescentEdge(BufferBuilder b, Matrix4f m, float r, float arc, float width, float sign, float tail, float head, float q, float a, boolean outerFirst) {
        float u = Mth.lerp(q, tail, head);
        float th = (u - 0.5f) * arc * sign;
        float w = width * (float) Math.pow(Math.max(0.0, Math.sin(Math.PI * Math.pow(q, 1.5))), 0.75) * Math.min(1.0f, (head - tail) * 2.5f);
        float s = Mth.sin(th);
        float c = Mth.cos(th);
        for (int k = 0; k < 2; k++) {
            boolean outer = outerFirst == (k == 0);
            float rr = outer ? r : r - w;
            FxCanvas.vertex(b, m, s * rr, outer ? 0 : w * 0.32f, c * rr, u, outer ? 1 : 0, a);
        }
    }

    /** Strokes in random planes, one after the other; FLOW 1 keeps them nearly level like a whirlwind. */
    private void arcs(FxCanvas cv, Vector3f o, float time) {
        int n = (int) step.num(N, 5);
        float size = step.num(SIZE, 3);
        float arc = step.num(LEN, 200) * Mth.DEG_TO_RAD;
        float sweep = step.num(PLIFE, 9);
        float gap = n <= 1 ? 0 : Math.max(0, life - sweep) / (n - 1);
        float ink = step.num(INK, 0.25f);
        float high = step.num(RISE, 0);
        boolean level = step.num(FLOW, 0) > 0;
        for (int i = 0; i < n; i++) {
            float q = (time - gap * i) / sweep;
            if (q <= 0 || q >= 1) {
                continue;
            }
            float r = size * (0.55f + 0.5f * rnd(i * 7 + 1));
            float lean = level ? (rnd(i * 7 + 2) - 0.5f) * 0.5f : (rnd(i * 7 + 2) - 0.5f) * Mth.PI * 1.5f;
            Matrix4f m = new Matrix4f().translation(o.x, o.y + high * rnd(i * 7 + 5), o.z)
                    .rotateY(rnd(i * 7 + 3) * Mth.TWO_PI).rotateZ(lean).rotateY(time * 0.12f);
            stroke(cv, m, r, arc, step.num(WIDTH, r * 0.22f) * (0.6f + 0.8f * rnd(i * 7 + 4)), rnd(i * 7 + 6) > 0.5f || level ? 1 : -1,
                    easeIn((q - 0.2f) / 0.8f), easeOut(q * 2.2f), step.num(ALPHA, 1), rnd(i * 7) < ink);
        }
    }

    /** Needles of light leaving the point in every direction; PITCH above 0 keeps them over the floor. */
    private void streaks(FxCanvas cv, Vector3f o, float t) {
        float len = step.num(SIZE, 4);
        float width = step.num(WIDTH, 0.10f + len * 0.035f);
        float ink = step.num(INK, 0.25f);
        BufferBuilder body = layer(cv, "spike", Pass.BLEND);
        BufferBuilder glow = layer(cv, "spike", Pass.GLOW);
        BufferBuilder dark = cv.layer(FxTextures.get("spike", BLACK, BLACK_EDGE), Pass.BLEND);
        for (int i = 0; i < (int) step.num(N, 14); i++) {
            float yaw = rnd(i * 5) * Mth.TWO_PI;
            float up = step.num(PITCH, 0) > 0 ? rnd(i * 5 + 1) * step.num(PITCH, 0) : rnd(i * 5 + 1) * 2 - 1;
            float flat = Mth.sqrt(Math.max(0.05f, 1 - up * up));
            float reach = len * (0.45f + 0.65f * rnd(i * 5 + 2));
            float from = reach * easeIn(t * 1.05f);
            float to = reach * easeOut(t * 2.4f);
            if (to - from < 0.02f) {
                continue;
            }
            Vector3f dir = new Vector3f(Mth.cos(yaw) * flat, up, Mth.sin(yaw) * flat);
            Vector3f a = new Vector3f(dir).mul(from).add(o);
            Vector3f mid = new Vector3f(dir).mul(Mth.lerp(0.3f, from, to)).add(o);
            Vector3f b = new Vector3f(dir).mul(to).add(o);
            float w = width * (0.6f + 0.8f * rnd(i * 5 + 3)) * (1 - t * t);
            boolean black = rnd(i * 5 + 4) < ink;
            FxCanvas.ribbon(black ? dark : body, a, mid, 0, w, 0, 0.3f, 1, 1);
            FxCanvas.ribbon(black ? dark : body, mid, b, w, 0, 0.3f, 1, 1, 1);
            if (!black && cv.halo) {
                FxCanvas.ribbon(glow, a, b, w * 1.6f, 0, 0, 1, 0.35f, 0.1f);
            }
        }
    }

    /** PITCH 0 lies flat, 90 stands facing the cast direction; FLOW 1 turns it to the camera. */
    private void disc(FxCanvas cv, Vector3f o, float yaw, float time, float t) {
        float s = step.num(SIZE, 2) * easeBack(time / 5.0f) * Mth.lerp(t, 1, step.num(GROW, 1));
        float a = fadeEdges(t);
        float roll = step.num(SPIN, 0) * time * Mth.DEG_TO_RAD + (step.num(FLOW, 0) > 0 ? 0 : rnd(1) * Mth.TWO_PI);
        FxTextures.Sheet sheet = FxTextures.sheet(step.tex());
        int frame = (int) (time * 0.5f) % sheet.frames();
        BufferBuilder out = layer(cv, step.tex(), step.glow() ? Pass.GLOW : Pass.BLEND);
        if (step.num(FLOW, 0) > 0) {
            cv.billboard(out, o.x, o.y, o.z, s, roll, sheet, frame, a);
            return;
        }
        Matrix4f m = new Matrix4f().translation(o).rotateY(entityId >= 0 ? -yaw * Mth.DEG_TO_RAD : (float) Mth.atan2(fwd.x, fwd.z))
                .rotateX(step.num(PITCH, 0) * Mth.DEG_TO_RAD).rotateZ(step.num(TILT, 0) * Mth.DEG_TO_RAD).rotateY(roll);
        flat(out, m, s, sheet, frame, a);
    }

    private void pillar(FxCanvas cv, Vector3f o, float time, float t) {
        float h = step.num(LEN, 10) * easeOut(time / Math.max(3.0f, life * 0.25f));
        float end = Math.min(1.0f, (1 - t) * 4.0f);
        float r = step.num(SIZE, 2.4f) * (0.35f + 0.65f * easeOut(time / 5.0f)) * end;
        float flare = step.num(FLARE, 1.0f);
        float a = step.num(ALPHA, 1) * end * Mth.clamp((Mth.sqrt(o.x * o.x + o.z * o.z) - r) / (r + 3), 0.35f, 1.0f);   // clearer the closer the camera is
        int rows = 8;
        float[] rad = new float[rows];
        float[] thin = new float[rows];
        float[] wide = new float[rows];
        float[] ys = new float[rows];
        float[] solid = new float[rows];
        float[] soft = new float[rows];
        for (int j = 0; j < rows; j++) {
            float q = (float) j / (rows - 1);
            rad[j] = r * Mth.lerp(q * q, 1.0f, flare) * (1.0f + 0.10f * Mth.sin(time * 0.7f + j * 1.7f));
            thin[j] = rad[j] * 0.55f;
            wide[j] = rad[j] * 1.22f;
            ys[j] = h * q;
            solid[j] = a * Math.min(1.0f, (1 - q) * 3.5f);
            soft[j] = solid[j] * 0.16f;
        }
        Matrix4f m = new Matrix4f().translation(o).rotateY(step.num(SPIN, 10) * time * Mth.DEG_TO_RAD);
        float flow = time * 0.16f;
        FxCanvas.revolve(layer(cv, step.tex(), Pass.BLEND), m, rad, ys, solid, 18, 4, 0, h * 0.30f, flow, 0.035f);
        if (cv.halo) {
            FxCanvas.revolve(layer(cv, step.tex(), Pass.GLOW), m, wide, ys, soft, 18, 3, 0.4f, h * 0.22f, flow * 1.4f, 0.06f);
            FxCanvas.revolve(layer(cv, "glow_core", Pass.GLOW), m, thin, ys, soft, 12, 1, 0, 1, 0, 0);
        }
        int bands = (int) step.num(N, 0);
        if (bands > 0) {
            BufferBuilder sb = layer(cv, "slash", Pass.BLEND);
            for (int i = 0; i < bands; i++) {
                float q = ((i + 0.5f) / bands + time * 0.012f) % 1.0f;
                float br = r * Mth.lerp(q * q, 1.0f, flare) * (1.35f + 0.25f * rnd(i));
                Matrix4f bm = new Matrix4f().translation(o.x, o.y + h * q, o.z).rotateY(time * (0.35f + 0.2f * rnd(i + 9)) + i * 2.1f)
                        .rotateX((rnd(i + 4) - 0.5f) * 0.5f);
                crescent(sb, bm, br, 4.2f, br * 0.28f, 1, 0, 1, a * 0.9f);
            }
        }
    }

    private void decal(FxCanvas cv, Vector3f o, float time, float t) {
        float r = step.num(SIZE, 4) * easeBack(time / 5.0f);
        float a = fadeEdges(t);
        BufferBuilder body = layer(cv, step.tex(), Pass.BLEND);
        FxTextures.Sheet sheet = FxTextures.sheet(step.tex());
        int frame = (int) (time * 0.4f) % sheet.frames();
        float spin = step.num(SPIN, 0);
        Matrix4f m = new Matrix4f().translation(o.x, o.y + 0.045f + 0.01f * rnd(1), o.z)
                .rotateY(spin == 0 ? rnd(2) * Mth.TWO_PI : spin * time * Mth.DEG_TO_RAD);
        flat(body, m, r, sheet, frame, a);
        if (step.glow() && cv.halo) {
            flat(layer(cv, step.tex(), Pass.GLOW), m.translate(0, 0.012f, 0), r, sheet, frame, a * 0.45f);
        }
    }

    private static void flat(BufferBuilder b, Matrix4f m, float r, FxTextures.Sheet sheet, int frame, float a) {
        if (a < FxCanvas.CUT) {
            return;
        }
        int crop = sheet.crop(frame, a);
        float u0 = sheet.crops()[crop];
        float v0 = sheet.crops()[crop + 1];
        float u1 = sheet.crops()[crop + 2];
        float v1 = sheet.crops()[crop + 3];
        float left = r * (2 * u0 - 1);
        float right = r * (2 * u1 - 1);
        float back = r * (2 * v0 - 1);
        float front = r * (2 * v1 - 1);
        v0 = (frame + v0) / sheet.frames();
        v1 = (frame + v1) / sheet.frames();
        int col = FxCanvas.white(a);
        b.addVertex(m, left, 0, back).setUv(u0, v0).setColor(col);
        b.addVertex(m, left, 0, front).setUv(u0, v1).setColor(col);
        b.addVertex(m, right, 0, front).setUv(u1, v1).setColor(col);
        b.addVertex(m, right, 0, back).setUv(u1, v0).setColor(col);
    }

    /** RISE 1 strikes down from the sky, otherwise the arcs run along the cast direction. */
    private void bolt(FxCanvas cv, Vector3f o, float time, float t) {
        boolean sky = step.num(RISE, 0) > 0;
        float len = !sky && rayLen > 0 ? rayLen : step.num(LEN, 10);
        float w = step.num(SIZE, 0.16f) * Math.min(1.0f, (1 - t) * 2.5f);
        float spread = step.num(WIDTH, 0);
        int flick = (int) (time / 2.0f);
        int joints = Mth.clamp((int) (len * 0.9f), 5, 18);
        BufferBuilder body = layer(cv, "streak", Pass.BLEND);
        BufferBuilder glow = layer(cv, "streak", Pass.GLOW);
        Vector3f axis = sky ? new Vector3f(0, -1, 0) : fwd;
        for (int k = 0; k < (int) step.num(N, 1); k++) {
            float ang = Mth.TWO_PI * rnd(k * 31 + 5);
            float off = spread * rnd(k * 17 + 3);
            Vector3f start = new Vector3f(o).add(Mth.cos(ang) * off, sky ? len : 0, Mth.sin(ang) * off);
            Vector3f last = start;
            for (int i = 1; i <= joints; i++) {
                float q = (float) i / joints;
                float j = i == joints ? 0 : len * 0.14f;
                int s = k * 101 + i * 7 + flick * 1009;
                Vector3f next = new Vector3f(axis).mul(len * q).add(start).add((rnd(s) - 0.5f) * j, (rnd(s + 1) - 0.5f) * j, (rnd(s + 2) - 0.5f) * j);
                FxCanvas.ribbon(body, last, next, w, w, q, q + 0.1f, 1, 1);
                if (cv.halo) {
                    FxCanvas.ribbon(glow, last, next, w * 2.6f, w * 2.6f, q, q + 0.1f, 0.22f, 0.22f);
                }
                if (rnd(s + 3) > 0.72f) {
                    Vector3f twig = new Vector3f(next).add((rnd(s + 4) - 0.5f) * len * 0.3f, (rnd(s + 5) - 0.6f) * len * 0.2f, (rnd(s + 6) - 0.5f) * len * 0.3f);
                    FxCanvas.ribbon(body, next, twig, w * 0.6f, 0.01f, q, q + 0.1f, 1, 0.6f);
                }
                last = next;
            }
        }
    }

    /** Props bursting out of the floor: a ring around the point, a marching line when LEN is set, or an upright cage with FLOW 1. */
    private void spikes(FxCanvas cv, Vector3f o, float time) {
        int n = (int) step.num(N, 10);
        float size = step.num(SIZE, 4);
        float w = step.num(WIDTH, 1.6f);
        float line = step.num(LEN, 0);
        boolean cage = step.num(FLOW, 0) > 0;
        float heading = (float) Mth.atan2(fwd.x, fwd.z);
        float dx = Mth.sin(heading);
        float dz = Mth.cos(heading);
        for (int i = 0; i < n; i++) {
            float q = (float) i / n;
            float wait = line > 0 ? q * Math.min(10, life * 0.35f) : (i % 3) * 1.2f;
            float grow = easeBack((time - wait) / 4.0f) * Math.min(1.0f, (life - time) / 4.0f);
            float x;
            float z;
            float dir;
            float lean = 14 + 20 * rnd(i * 5);
            if (line > 0) {
                float d = line * (q + 0.06f);
                float s = (rnd(i * 3) - 0.5f) * size;
                x = dx * d - dz * s;
                z = dz * d + dx * s;
                dir = heading;
            } else if (cage) {
                dir = Mth.TWO_PI * q;
                x = Mth.sin(dir) * size;
                z = Mth.cos(dir) * size;
                lean = 0;
            } else {
                boolean inner = i % 3 == 0;
                float a = Mth.TWO_PI * (q + rnd(i) * 0.04f);
                float r = size * (inner ? 0.4f : 0.78f + 0.2f * rnd(i * 7));
                x = Mth.cos(a) * r;
                z = Mth.sin(a) * r;
                dir = (float) Mth.atan2(x, z);
                lean *= inner ? 0.4f : 1;
            }
            if (cage) {                                         // a bar next to the camera sinks back into the floor
                grow *= Mth.clamp(Mth.sqrt((o.x + x) * (o.x + x) + (o.z + z) * (o.z + z)) * 0.5f - 0.6f, 0.0f, 1.0f);
            }
            if (time < wait || grow <= 0.01f) {
                continue;
            }
            float s = cage ? w : w * (0.7f + 0.55f * rnd(i * 11)) * (line > 0 ? 0.7f + 0.6f * q : 1);
            s = cage ? s : Math.min(s, Mth.sqrt((o.x + x) * (o.x + x) + o.y * o.y + (o.z + z) * (o.z + z)) * CLOSE * 0.8f);
            Matrix4f m = new Matrix4f().translation(o.x + x, o.y + s * 0.5f * (2 * grow - 1), o.z + z)
                    .rotateY(dir).rotateX(lean * Mth.DEG_TO_RAD).rotateY(rnd(i * 13) * 6).scale(s);
            FxModels.emit(cv, step.tex(), m, time + i * 3, 1, step.c1(), step.c2(), step.glow() ? 0.02f + s * 0.01f : 0);
        }
    }

    /** Broken slabs of the real ground in a ring plus small chunks thrown outward. */
    private void debris(Vector3f o, float time, PoseStack pose, MultiBufferSource buffers) {
        int n = (int) step.num(N, 14);
        float size = step.num(SIZE, 4);
        float w = step.num(WIDTH, 0.75f);
        BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
        for (int i = 0; i < n + n / 2; i++) {
            BlockState state = ground[i % ground.length];
            if (state.getRenderShape() != RenderShape.MODEL) {
                continue;
            }
            float a = Mth.TWO_PI * (i + rnd(i) * 0.5f) / n;
            boolean loose = i >= n;
            float s = w * (loose ? 0.45f : 0.75f + 0.5f * rnd(i * 3));
            float out = loose ? size * (0.05f + 0.05f * rnd(i * 5)) * time : size;
            float y = loose ? (0.35f + 0.25f * rnd(i * 7)) * time - 0.035f * time * time
                    : s * (easeBack(time / 4.0f) * Math.min(1.0f, (life - time) / 5.0f) * 0.9f - 0.75f);
            if (y < -s) {
                continue;
            }
            float x = Mth.cos(a) * out;
            float z = Mth.sin(a) * out;
            pose.pushPose();
            pose.translate(o.x + x, o.y + y, o.z + z);
            pose.mulPose(new Quaternionf().rotateY((float) Mth.atan2(x, z)).rotateX(loose ? time * 0.4f : 0.6f).rotateY(rnd(i * 9) * 1.5f));
            pose.scale(s, s, s);
            pose.translate(-0.5f, -0.5f, -0.5f);
            blocks.renderSingleBlock(state, pose, buffers, groundLight, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    private void flash(FxCanvas cv, Vector3f o, float t) {
        BufferBuilder body = layer(cv, step.tex(), Pass.BLEND);
        FxTextures.Sheet sheet = FxTextures.sheet(step.tex());
        int frames = sheet.frames();
        float s = step.num(SIZE, 2) * (0.7f + 0.5f * easeOut(t * 1.5f));
        float tilt = step.num(TILT, -1);
        float near = FxCanvas.nearFade(o.x, o.y, o.z, s);
        cv.billboard(body, o.x, o.y, o.z, s, tilt < 0 ? rnd(3) * Mth.TWO_PI : tilt * Mth.DEG_TO_RAD, sheet, Math.min(frames - 1, (int) (t * frames)), near * Math.min(1.0f, (1 - t) * 3));
        if (cv.halo) {
            glow(cv, o, s * 1.5f, near * 0.4f * (1 - t));
        }
    }

    private void trail(FxCanvas cv, Vec3 cam) {
        float w = step.num(SIZE, 0.35f);
        int lanes = Math.max(1, (int) step.num(N, 3));
        float spread = lanes == 1 ? 0 : step.num(WIDTH, 0.55f);
        BufferBuilder body = layer(cv, step.tex().isEmpty() ? "streak" : step.tex(), Pass.BLEND);
        BufferBuilder glow = layer(cv, "streak", Pass.GLOW);
        for (int k = 0; k < lanes; k++) {
            float lift = lanes == 1 ? 0 : ((float) k / (lanes - 1) - 0.5f) * 2 * spread;
            float lat = (k % 2 == 0 ? 0.3f : -0.3f) * spread;
            Vector3f last = null;
            int i = 0;
            for (Vec3 p : trail) {
                Vector3f q = p.subtract(cam).toVector3f().add(side.x * lat, lift, side.z * lat);
                if (last != null) {
                    float a0 = 1 - (i - 1.0f) / trail.size();
                    float a1 = 1 - (float) i / trail.size();
                    float near = FxCanvas.nearFade(q.x, q.y, q.z, 2.5f);
                    FxCanvas.ribbon(body, last, q, w * a0, w * a1, 1 - a0, 1 - a1, a0 * near, a1 * near);
                    if (cv.halo) {
                        FxCanvas.ribbon(glow, last, q, w * 2 * a0, w * 2 * a1, 1 - a0, 1 - a1, a0 * near * 0.25f, a1 * near * 0.25f);
                    }
                }
                last = q;
                i++;
            }
        }
    }

    private void aura(FxCanvas cv, Vector3f o, Entity owner, float time, float t) {
        float r = step.num(SIZE, 0.9f);
        float h = step.num(LEN, 2.6f);
        float a = fadeEdges(t) * 0.8f;
        // in first person the shell would cover the screen, so its owner only keeps the part below the chest
        if (owner != null && firstPerson(owner)) {
            h = Math.min(h, 1.0f);
            a *= 0.6f;
        }
        float sway = 0.08f * Mth.sin(time * 0.5f);
        float[] ys = {0, h * 0.3f, h * 0.65f, h};
        Matrix4f m = new Matrix4f().translation(o).rotateY(time * 0.06f);
        FxCanvas.revolve(layer(cv, step.tex(), Pass.BLEND), m, new float[]{r, r * 1.15f, r * (0.95f + sway), r * 0.45f}, ys,
                new float[]{a * 0.85f, a * 0.7f, a * 0.35f, 0}, 14, 4, 0, h * 0.6f, time * 0.12f, 0.02f);
        if (cv.halo) {
            FxCanvas.revolve(layer(cv, step.tex(), Pass.GLOW), m, new float[]{r * 1.2f, r * 1.35f, r * 1.1f, r * 0.6f}, ys,
                    new float[]{a * 0.4f, a * 0.35f, a * 0.15f, 0}, 14, 3, 0.3f, h * 0.5f, time * 0.18f, -0.02f);
        }
        for (int i = 0; i < (int) step.num(N, 6); i++) {
            float q = (time * 0.035f + rnd(i)) % 1.0f;
            float ang = rnd(i * 3) * Mth.TWO_PI + time * 0.05f;
            glow(cv, new Vector3f(o).add(Mth.cos(ang) * r * 1.2f, q * h * 1.2f, Mth.sin(ang) * r * 1.2f), 0.16f * (1 - q), a);
        }
    }

    private void wave(FxCanvas cv, Vector3f o, float time, float t) {
        float end = Math.min(1.0f, (1 - t) * 5.0f);
        float half = step.num(SIZE, 3);
        float h = step.num(LEN, 2.6f) * easeOut(time / 5.0f) * end;
        float a = step.num(ALPHA, 1) * end;
        Matrix4f m = new Matrix4f().translation(o).rotateY((float) Mth.atan2(fwd.x, fwd.z));
        BufferBuilder body = layer(cv, step.tex(), Pass.BLEND);
        BufferBuilder glow = layer(cv, step.tex(), Pass.GLOW);
        int cols = 12;
        float flow = time * 0.12f;
        for (int i = 0; i < cols; i++) {
            for (int j = 0; j + 1 < WAVE.length; j++) {
                float x0 = -1 + 2.0f * i / cols;
                float x1 = -1 + 2.0f * (i + 1) / cols;
                waveQuad(body, m, half, h, x0, x1, j, flow, a, time);
                if (cv.halo && j >= 2 && j < 5) {
                    waveQuad(glow, m, half, h * 1.04f, x0, x1, j, flow * 1.5f, a * 0.4f, time);
                }
            }
        }
    }

    private static void waveQuad(BufferBuilder b, Matrix4f m, float half, float h, float x0, float x1, int row, float flow, float a, float time) {
        for (int k = 0; k < 4; k++) {
            float x = k == 0 || k == 3 ? x0 : x1;
            int j = k < 2 ? row : row + 1;
            float edge = 1 - x * x * x * x;
            float y = WAVE[j][1] * h * edge * (0.85f + 0.15f * Mth.sin(x * 7 + time * 0.6f));
            float z = WAVE[j][0] * h * edge - x * x * half * 0.4f;
            FxCanvas.vertex(b, m, x * half, y, z, x * half * 0.5f, j * 0.35f + flow, a * Math.min(1.0f, edge * 2.5f));
        }
    }

    private void wings(FxCanvas cv, Vector3f o, float yaw, float time, float t) {
        float s = step.num(SIZE, 2.2f) * easeBack(time / 6.0f);
        float a = fadeEdges(t);
        float flap = Mth.sin(time * 0.35f) * 0.42f;
        BufferBuilder body = layer(cv, step.tex(), Pass.BLEND);
        BufferBuilder glow = layer(cv, step.tex(), Pass.GLOW);
        for (int sign = -1; sign <= 1; sign += 2) {
            Matrix4f m = new Matrix4f().translation(o.x, o.y + 1.15f, o.z).rotateY(-yaw * Mth.DEG_TO_RAD)
                    .translate(sign * 0.12f, 0, -0.28f).rotateY(sign * (0.55f + flap * 0.4f)).rotateZ(sign * flap);
            wing(body, m, sign * s, s, a);
            if (cv.halo) {
                wing(glow, m, sign * s, s, a * 0.35f);
            }
        }
    }

    private static void wing(BufferBuilder b, Matrix4f m, float reach, float s, float a) {
        if (a < FxCanvas.CUT) {
            return;
        }
        int col = FxCanvas.white(a);
        b.addVertex(m, 0, -s * 0.45f, 0).setUv(0, 1).setColor(col);
        b.addVertex(m, reach, -s * 0.45f, 0).setUv(1, 1).setColor(col);
        b.addVertex(m, reach, s * 0.55f, 0).setUv(1, 0).setColor(col);
        b.addVertex(m, 0, s * 0.55f, 0).setUv(0, 0).setColor(col);
    }

    /** Falling streaks, or falling props when the sheet is a prop. */
    private void shower(FxCanvas cv, Vector3f o, float time, float t) {
        float size = step.num(SIZE, 5);
        float h = step.num(LEN, 9);
        float a = fadeEdges(t);
        boolean model = step.tex().startsWith("prop_");
        float w = step.num(WIDTH, model ? 0.6f : 0.09f);
        BufferBuilder b = model ? null : layer(cv, step.tex().isEmpty() ? "streak" : step.tex(), Pass.BLEND);
        for (int i = 0; i < (int) step.num(N, 24); i++) {
            float q = (time * (0.06f + 0.03f * rnd(i * 3)) + rnd(i)) % 1.0f;
            float ang = rnd(i * 5) * Mth.TWO_PI;
            float r = Mth.sqrt(rnd(i * 7)) * size;
            Vector3f p = new Vector3f(o.x + Mth.cos(ang) * r, o.y + h * (1 - q), o.z + Mth.sin(ang) * r);
            if (model) {
                float s = w * Math.min(1.0f, Math.min(q * 8, (1 - q) * 8)) * Math.min(1.0f, a * 2);
                FxModels.emit(cv, step.tex().substring(5), new Matrix4f().translation(p).rotateY(ang)
                        .rotateX((step.num(PITCH, 0) + step.num(RISE, 0) * time) * Mth.DEG_TO_RAD).scale(s), time + i * 5, 1, step.c1(), step.c2(), 0);
            } else {
                FxCanvas.ribbon(b, p, new Vector3f(p).add(0, h * 0.16f, 0), w, w * 0.4f, 0, 1, a, 0);
            }
        }
    }
}

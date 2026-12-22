package com.minefruit.client.fx;

import com.minefruit.fx.MeshStep;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static com.minefruit.fx.MeshStep.*;

/** The sprite particles of one EMIT layer. They live in world space, so a moving source leaves a trail behind. */
final class FxEmitter {
    private static final int MAX = 220;
    /** FLOW values. */
    private static final int ORBIT = 1;
    private static final int GATHER = 2;
    private static final int FIELD = 3;

    private static final class Bit {
        double x, y, z, xo, yo, zo;
        float vx, vy, vz;
        float size, roll, turn;
        int age, life;
    }

    private final MeshStep step;
    private final List<Bit> bits = new ArrayList<>();

    FxEmitter(MeshStep step) {
        this.step = step;
    }

    boolean isEmpty() {
        return bits.isEmpty();
    }

    void emit(RandomSource rnd, Vec3 at, Vector3f fwd, int count) {
        float spread = step.num(SIZE, 0.4f);
        float speed = step.num(LEN, 0.15f);
        int flow = (int) step.num(FLOW, 0);
        for (int i = 0; i < count && bits.size() < MAX; i++) {
            float yaw = rnd.nextFloat() * Mth.TWO_PI;
            float up = rnd.nextFloat() * 2 - 1;
            float flat = Mth.sqrt(1 - up * up);
            Vector3f dir = new Vector3f(Mth.cos(yaw) * flat, up, Mth.sin(yaw) * flat);
            if (step.num(PITCH, 0) > 0) {                       // only the upper half, lifted by that much
                dir.y = Math.abs(dir.y) * step.num(PITCH, 0);
                dir.normalize();
            }
            if (flow == FIELD) {                                // anywhere over a disc, straight up or down
                dir.set(Mth.cos(yaw), 0, Mth.sin(yaw));
            }
            float r = spread * (flow == 0 || flow == FIELD ? Mth.sqrt(rnd.nextFloat()) : 0.75f + 0.25f * rnd.nextFloat());
            Bit b = new Bit();
            float h = flow == ORBIT || flow == FIELD ? step.num(FLARE, 0) * rnd.nextFloat() : dir.y * r;
            b.x = b.xo = at.x + dir.x * r;
            b.y = b.yo = at.y + h;
            b.z = b.zo = at.z + dir.z * r;
            float v = speed * (0.5f + 0.8f * rnd.nextFloat());
            if (flow == ORBIT) {
                dir.set(-dir.z, 0, dir.x).normalize();
            } else if (flow == GATHER) {
                dir.negate();
            } else if (flow == FIELD) {
                dir.set(0, 1, 0);
            }
            float push = step.num(FWD, 0);
            b.vx = dir.x * v + fwd.x * push;
            b.vy = dir.y * v + fwd.y * push;
            b.vz = dir.z * v + fwd.z * push;
            b.size = step.num(WIDTH, 0.5f) * (0.65f + 0.7f * rnd.nextFloat());
            b.roll = rnd.nextFloat() * Mth.TWO_PI;
            b.turn = step.num(SPIN, 2) * (rnd.nextFloat() * 2 - 1) * Mth.DEG_TO_RAD;
            b.life = Math.max(2, Math.round(step.num(PLIFE, 12) * (0.7f + 0.6f * rnd.nextFloat())));
            bits.add(b);
        }
    }

    void tick(Vec3 center) {
        float drag = 1 - step.num(DRAG, 0.12f);
        float rise = step.num(RISE, 0);
        boolean orbit = (int) step.num(FLOW, 0) == ORBIT;
        bits.removeIf(b -> {
            b.xo = b.x;
            b.yo = b.y;
            b.zo = b.z;
            if (orbit) {                                        // keep turning around the source
                double dx = b.x - center.x;
                double dz = b.z - center.z;
                float w = step.num(LEN, 0.15f);
                b.x = center.x + dx * Mth.cos(w) - dz * Mth.sin(w);
                b.z = center.z + dz * Mth.cos(w) + dx * Mth.sin(w);
                b.y += rise;
            } else {
                b.vy += rise;
                b.vx *= drag;
                b.vy *= drag;
                b.vz *= drag;
                b.x += b.vx;
                b.y += b.vy;
                b.z += b.vz;
            }
            b.roll += b.turn;
            return ++b.age >= b.life;
        });
    }

    boolean visible(Frustum view) {
        if (bits.isEmpty()) {
            return false;
        }
        double back = 1 + step.num(STRETCH, 0);                 // a spark is drawn back beyond its last position
        double x0 = Double.MAX_VALUE, y0 = x0, z0 = x0, x1 = -x0, y1 = x1, z1 = x1;
        for (Bit b : bits) {
            double x = b.x + (b.xo - b.x) * back;
            double y = b.y + (b.yo - b.y) * back;
            double z = b.z + (b.zo - b.z) * back;
            x0 = Math.min(x0, Math.min(x, b.x));
            y0 = Math.min(y0, Math.min(y, b.y));
            z0 = Math.min(z0, Math.min(z, b.z));
            x1 = Math.max(x1, Math.max(x, b.x));
            y1 = Math.max(y1, Math.max(y, b.y));
            z1 = Math.max(z1, Math.max(z, b.z));
        }
        return view.isVisible(new AABB(x0, y0, z0, x1, y1, z1).inflate(step.num(WIDTH, 0.5f) * 2 * Math.max(1, step.num(GROW, 1))));
    }

    void render(FxCanvas cv, BufferBuilder out, FxTextures.Sheet sheet, Vec3 cam, float pt) {
        int frames = sheet.frames();
        float grow = step.num(GROW, 1);
        float stretch = step.num(STRETCH, 0);
        float alpha = step.num(ALPHA, 1);
        for (Bit b : bits) {
            float t = Math.min(1, (b.age + pt) / b.life);
            float x = (float) (Mth.lerp(pt, b.xo, b.x) - cam.x);
            float y = (float) (Mth.lerp(pt, b.yo, b.y) - cam.y);
            float z = (float) (Mth.lerp(pt, b.zo, b.z) - cam.z);
            float s = b.size * Mth.lerp(t, 1, grow);
            float near = FxCanvas.nearFade(x, y, z, s);
            if (stretch > 0) {                                  // a spark drawn along its own path
                float thin = s * (1 - t * t);
                Vector3f head = new Vector3f(x, y, z);
                Vector3f tail = new Vector3f((float) (x - (b.x - b.xo) * stretch), (float) (y - (b.y - b.yo) * stretch), (float) (z - (b.z - b.zo) * stretch));
                FxCanvas.ribbon(out, tail, head, 0, thin, 0, 1, alpha * near, alpha * near);
                continue;
            }
            int frame = Math.min(frames - 1, (int) (t * frames));
            float a = near * alpha * (frames > 1 ? Math.min(1, (1 - t) * 6) : Math.min(1, Math.min(t * 8, (1 - t) * 3)));
            cv.billboard(out, x, y, z, s, b.roll + b.turn * pt, sheet, frame, a);
        }
    }
}

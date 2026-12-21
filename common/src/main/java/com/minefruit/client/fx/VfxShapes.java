package com.minefruit.client.fx;

import com.minefruit.fx.VfxStep;
import com.minefruit.net.VfxPayload;
import com.minefruit.skill.CastContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Places the particles of the vfx layers. The server only sends which layers play where, not every single particle. */
public final class VfxShapes {
    private static final Map<String, ParticleOptions> PARTICLES = new HashMap<>();

    private VfxShapes() {
    }

    public static void play(VfxPayload payload) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        for (VfxStep step : payload.steps()) {
            emit(level, step, payload.pos(), payload.dir(), Math.max(0, payload.age() - (int) step.num("delay", 0)));
        }
    }

    private static void put(ClientLevel level, ParticleOptions p, Vec3 at, Vec3 vel) {
        level.addParticle(p, at.x, at.y, at.z, vel.x, vel.y, vel.z);
    }

    private static Vec3 randomDir(RandomSource rnd) {
        Vec3 v = new Vec3(rnd.nextGaussian(), rnd.nextGaussian(), rnd.nextGaussian());
        return v.lengthSqr() < 1.0e-6 ? new Vec3(0, 1, 0) : v.normalize();
    }

    private static void emit(ClientLevel level, VfxStep step, Vec3 pos, Vec3 forward, int age) {
        ParticleOptions p = PARTICLES.computeIfAbsent(step.particle(), CastContext::resolveParticle);
        RandomSource rnd = level.getRandom();
        int n = (int) Math.max(1, Math.min(48, step.num("n", 12)));
        Vec3 f = forward.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, 1) : forward.normalize();
        Vec3 worldUp = Math.abs(f.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = f.cross(worldUp).normalize();
        Vec3 up = right.cross(f).normalize();
        boolean slash = step.kind() == VfxStep.Kind.SLASH;
        Vec3 o = pos.add(f.scale(step.num("fwd", slash ? 2.0 : 0.0))).add(0, step.num("y", 0), 0);
        double spin = Math.toRadians(step.num("spin", 0) * age);

        switch (step.kind()) {
            case PUFF -> {
                double r = step.num("r", 1);
                double spd = step.num("spd", 0.05);
                for (int i = 0; i < n; i++) {
                    Vec3 d = randomDir(rnd);
                    put(level, p, o.add(d.scale(Math.cbrt(rnd.nextDouble()) * r)), d.scale(spd));
                }
            }
            case RING -> {
                double r = step.num("r", 2);
                double spd = step.num("spd", 0.15);
                double rise = step.num("up", 0);
                boolean fill = step.num("fill", 0) > 0;
                int rings = fill ? 3 : 1;
                int per = Math.max(3, n / rings);
                for (int k = 0; k < rings; k++) {
                    double rr = fill ? r * (0.45 + 0.275 * k) : r;
                    for (int i = 0; i < per; i++) {
                        double a = Math.PI * 2.0 * i / per + spin + k * 0.5;
                        Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
                        put(level, p, o.add(d.scale(rr)), d.scale(spd).add(0, rise, 0));
                    }
                }
            }
            case SPHERE -> {
                double r = step.num("r", 1.5);
                double spd = step.num("spd", 0.1);
                for (int i = 0; i < n; i++) {
                    double phi = Math.acos(1.0 - 2.0 * (i + 0.5) / n);
                    double theta = Math.PI * (1.0 + Math.sqrt(5.0)) * i + spin;
                    Vec3 d = new Vec3(Math.sin(phi) * Math.cos(theta), Math.cos(phi), Math.sin(phi) * Math.sin(theta));
                    put(level, p, o.add(d.scale(r)), d.scale(spd));
                }
            }
            case COLUMN -> {
                double r = step.num("r", 1);
                double h = step.num("h", 4);
                double rise = step.num("up", 0.1);
                for (int i = 0; i < n; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2.0;
                    double rr = Math.sqrt(rnd.nextDouble()) * r;
                    put(level, p, o.add(Math.cos(a) * rr, rnd.nextDouble() * h, Math.sin(a) * rr), new Vec3(0, rise, 0));
                }
            }
            case HELIX -> {
                boolean alongFwd = "fwd".equals(step.axis());
                Vec3 axis = alongFwd ? f : new Vec3(0, 1, 0);
                Vec3 a1 = alongFwd ? right : new Vec3(1, 0, 0);
                Vec3 a2 = alongFwd ? up : new Vec3(0, 0, 1);
                double r = step.num("r", 1);
                double len = step.num("len", 4);
                double turns = step.num("turns", 2);
                int strands = (int) Math.max(1, Math.min(4, step.num("strands", 1)));
                double spd = step.num("spd", 0);
                int per = Math.max(2, n / strands);
                for (int s = 0; s < strands; s++) {
                    for (int i = 0; i < per; i++) {
                        double t = per == 1 ? 0 : (double) i / (per - 1);
                        double a = t * turns * Math.PI * 2.0 + Math.PI * 2.0 * s / strands + spin;
                        Vec3 at = o.add(axis.scale(t * len)).add(a1.scale(Math.cos(a) * r)).add(a2.scale(Math.sin(a) * r));
                        put(level, p, at, axis.scale(spd));
                    }
                }
            }
            case CONE -> {
                double len = step.num("len", 6);
                double half = Math.toRadians(step.num("ang", 25));
                double spd = step.num("spd", 0.4);
                for (int i = 0; i < n; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2.0;
                    double t = Math.tan(half) * Math.sqrt(rnd.nextDouble());
                    Vec3 d = f.add(right.scale(Math.cos(a) * t)).add(up.scale(Math.sin(a) * t)).normalize();
                    put(level, p, o.add(d.scale(rnd.nextDouble() * len * 0.3)), d.scale(spd * (0.6 + rnd.nextDouble() * 0.6)));
                }
            }
            case LINE -> {
                double len = step.num("len", 8);
                double spd = step.num("spd", 0);
                for (int i = 0; i < n; i++) {
                    put(level, p, o.add(f.scale(n == 1 ? 0 : len * i / (n - 1))), f.scale(spd));
                }
            }
            case SLASH -> {
                double r = step.num("r", 2.5);
                double arc = Math.toRadians(step.num("ang", 120));
                double tilt = Math.toRadians(step.num("tilt", 0));
                double spd = step.num("spd", 0.2);
                Vec3 side = right.scale(Math.cos(tilt)).add(up.scale(Math.sin(tilt)));
                Vec3 centre = o.subtract(f.scale(r));
                for (int i = 0; i < n; i++) {
                    double th = n == 1 ? 0 : -arc / 2.0 + arc * i / (n - 1);
                    Vec3 radial = f.scale(Math.cos(th)).add(side.scale(Math.sin(th)));
                    Vec3 tangent = f.scale(-Math.sin(th)).add(side.scale(Math.cos(th)));
                    put(level, p, centre.add(radial.scale(r)), tangent.scale(spd));
                }
            }
            case STAR -> {
                int rays = (int) Math.max(2, Math.min(16, step.num("rays", 6)));
                double r = step.num("r", 3);
                double spd = step.num("spd", 0);
                boolean flat = "up".equals(step.axis());
                int per = Math.max(1, n / rays);
                for (int k = 0; k < rays; k++) {
                    double a = Math.PI * 2.0 * k / rays + spin;
                    Vec3 d = flat ? new Vec3(Math.cos(a), 0, Math.sin(a))
                            : right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                    for (int i = 1; i <= per; i++) {
                        put(level, p, o.add(d.scale(r * i / per)), d.scale(spd));
                    }
                }
            }
            case WINGS -> {
                double span = step.num("r", 3);
                int feathers = 4;
                int perWing = Math.max(feathers, n / 2);
                double flap = step.num("spin", 0) != 0 ? Math.sin(age * 0.5) * 8.0 : 0.0;
                Vec3 root = o.subtract(f.scale(0.35));
                for (int side = -1; side <= 1; side += 2) {
                    for (int i = 0; i < perWing; i++) {
                        int feather = i % feathers;
                        double reach = span * ((i / feathers) + 1.0) / Math.ceil(perWing / (double) feathers);
                        double ang = Math.toRadians(20.0 + feather * 22.0 + flap);
                        Vec3 d = right.scale(side * Math.cos(ang)).add(up.scale(Math.sin(ang))).subtract(f.scale(0.35)).normalize();
                        put(level, p, root.add(d.scale(reach)), Vec3.ZERO);
                    }
                }
            }
            case RAIN -> {
                double r = step.num("r", 4);
                double h = step.num("h", 8);
                double fall = step.num("spd", -0.5);
                for (int i = 0; i < n; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2.0;
                    double rr = Math.sqrt(rnd.nextDouble()) * r;
                    put(level, p, o.add(Math.cos(a) * rr, h * (0.5 + rnd.nextDouble() * 0.5), Math.sin(a) * rr), new Vec3(0, fall, 0));
                }
            }
        }
    }
}

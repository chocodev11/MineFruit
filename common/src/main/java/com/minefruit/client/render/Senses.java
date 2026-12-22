package com.minefruit.client.render;

import com.minefruit.client.ClientState;
import com.minefruit.fx.FxParticles;
import com.minefruit.net.DodgePayload;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** Whom the Farsight Aura of the player at this computer notices, and how strongly. */
public final class Senses {
    public static final int COLOR = 0x7FD8FF;
    private static final int FOE = 0xFF3448;
    private static final int FRIEND = 0x4AB4FF;
    private static final double RANGE = 32.0;
    private static final float WAVE_SPEED = 0.042f;         // blocks per millisecond
    private static final long PULSE = 2600L;                // a weaker wave runs through everybody this often
    private static final long CLOSING = 220L;
    private static final long GHOST = 520L;
    private static final float DEEP = 450.0f;               // the world stays deep in colour for this long, and then settles
    private static final float SETTLING = 900.0f;

    private static boolean on;
    private static boolean awake;                           // on, or only just switched off
    private static long since = -CLOSING;
    private static long dodged = -10_000L;

    private Senses() {
    }

    static void tick() {
        long now = Util.getMillis();
        if (ClientState.obsActive != on) {
            on = ClientState.obsActive;
            since = now;
        }
        awake = on || now - since < CLOSING;
    }

    public static boolean sees(Entity entity) {
        LocalPlayer player = Minecraft.getInstance().player;
        return awake && player != null && entity != player && entity instanceof LivingEntity && !(entity instanceof ArmorStand) && !entity.isSpectator()
                && entity.level().isClientSide() && entity.distanceToSqr(player) <= RANGE * RANGE;
    }

    /** Red for whoever may attack the player, blue for all others. */
    public static int color(Entity entity) {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean foe = entity instanceof Player ? ClientState.pvp && !entity.isAlliedTo(player) : entity instanceof Enemy || entity instanceof Mob mob && mob.isAggressive();
        return foe ? FOE : FRIEND;
    }

    /** From 0, not reached by the wave yet, to 1. Everybody lights up when a wave passes, and when they strike. */
    static float strength(LivingEntity entity) {
        float distance = entity.distanceTo(Minecraft.getInstance().player);
        long now = Util.getMillis();
        float reached = now - since - distance / WAVE_SPEED;
        if (!on) {
            return 0.55f * Math.max(0.0f, 1.0f - (now - since) / (float) CLOSING);
        }
        if (reached < 0) {
            return 0.0f;
        }
        float edge = Math.min(1.0f, (float) (RANGE - distance) / 3.0f);
        float lit = reached < PULSE ? 0.45f * fading(reached, 700.0f) : 0.18f * fading(reached % PULSE, 600.0f);
        return Math.min(1.0f, 0.55f + lit + (entity.swinging ? 0.3f : 0.0f)) * edge;
    }

    /** How far the wave has come, in blocks, or less than 0 when none is on its way. */
    static float wave() {
        float radius = (Util.getMillis() - since) * WAVE_SPEED;
        return on && radius < RANGE * 1.25f ? radius : -1.0f;
    }

    static float waveStrength() {
        return Math.min(1.0f, (float) (RANGE * 1.25f - wave()) / 12.0f);
    }

    /** Light at the edge of the screen, from 0 to 1. */
    static float flash() {
        long now = Util.getMillis();
        float flash = Math.max(fading(now - dodged, 420.0f), on ? 0.45f * fading(now - since, 620.0f) : 0.0f);
        Options options = Minecraft.getInstance().options;
        return flash * options.screenEffectScale().get().floatValue() * HakiShaders.flashes();
    }

    /** How deep the world is in the colour of the aura: from 0, not at all, over 1, settled, to 2 right after switching it on. */
    static float grade() {
        float age = Util.getMillis() - since;
        float grade = on ? 2.0f - Mth.clamp((age - DEEP) / SETTLING, 0.0f, 1.0f) : Math.max(0.0f, 1.0f - age / CLOSING);
        return grade * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
    }

    private static float fading(float age, float length) {
        float left = Math.max(0.0f, 1.0f - age / length);
        return left * left;
    }

    /** Somebody has stepped aside: an image of them stays behind for a moment. */
    public static void dodge(DodgePayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        boolean own = p.playerId() == mc.player.getId();
        if (own) {
            ClientState.applyDodges(p.used(), p.refill());
        }
        if (!p.stepped() || !(mc.level.getEntity(p.playerId()) instanceof AbstractClientPlayer player)) {
            return;
        }
        if (own) {
            dodged = Util.getMillis();
            if (mc.options.getCameraType().isFirstPerson()) {
                return;
            }
        }
        Ghosts.leave(player, COLOR, 1.0f, GHOST);
        ParticleOptions ember = FxParticles.parse("minefruit:ember#%06X@0.7".formatted(COLOR));
        RandomSource random = player.getRandom();
        for (int i = 0; i < 8; i++) {
            mc.level.addParticle(ember, player.getRandomX(0.6), player.getRandomY(), player.getRandomZ(0.6),
                    random.nextGaussian() * 0.03, 0.02 + random.nextDouble() * 0.05, random.nextGaussian() * 0.03);
        }
    }
}

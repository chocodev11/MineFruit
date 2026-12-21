package com.minefruit.client;

import com.minefruit.fx.FxParticleOptions;
import com.minefruit.fx.FxShape;
import dev.architectury.registry.client.particle.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;

/** Full-bright tinted sprite particle driven by an FxShape table. */
public final class FxParticle extends TextureSheetParticle {
    private final FxShape shape;
    private final float baseSize;
    private final float spinDir;

    private FxParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                       FxParticleOptions options, SpriteSet sprites) {
        super(level, x, y, z);
        this.shape = options.type().shape;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.hasPhysics = false;
        this.gravity = shape.gravity;
        this.friction = shape.friction;
        this.lifetime = shape.lifeMin + random.nextInt(shape.lifeMax - shape.lifeMin + 1);
        this.baseSize = shape.size * options.scale();
        this.quadSize = baseSize;
        this.rCol = ((options.color() >> 16) & 0xFF) / 255.0f;
        this.gCol = ((options.color() >> 8) & 0xFF) / 255.0f;
        this.bCol = (options.color() & 0xFF) / 255.0f;
        this.spinDir = random.nextBoolean() ? 1.0f : -1.0f;
        this.roll = shape.randomRoll ? random.nextFloat() * Mth.TWO_PI : 0.0f;
        this.oRoll = roll;
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        oRoll = roll;
        roll += shape.spin * spinDir;
        float t = (float) age / lifetime;
        quadSize = baseSize * Mth.lerp(t, 1.0f, shape.endScale);
        alpha = t < shape.fadeStart ? 1.0f : Math.max(0.0f, 1.0f - (t - shape.fadeStart) / (1.0f - shape.fadeStart));
    }

    @Override
    public int getLightColor(float partialTick) {
        return 0xF000F0;
    }

    @Override
    public ParticleRenderType getRenderType() {
        // the only sheet both loaders draw that keeps soft edges; Fabric skips custom render types
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static void init() {
        for (var entry : com.minefruit.fx.FxParticles.TYPES.entrySet()) {
            ParticleProviderRegistry.register(entry.getValue(),
                    (ParticleProviderRegistry.DeferredParticleProvider<FxParticleOptions>) sprites -> new Provider(sprites));
        }
    }

    private record Provider(SpriteSet sprites) implements ParticleProvider<FxParticleOptions> {
        @Override
        public Particle createParticle(FxParticleOptions options, ClientLevel level,
                                       double x, double y, double z, double dx, double dy, double dz) {
            return new FxParticle(level, x, y, z, dx, dy, dz, options, sprites);
        }
    }
}

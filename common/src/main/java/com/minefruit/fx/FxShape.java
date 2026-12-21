package com.minefruit.fx;

/** Custom tintable particle shapes. Timing and motion live here so server (ids) and client (behaviour) share one table. */
public enum FxShape {
    EMBER("ember", 3, 14, 26, 0.17f, 0.3f, -0.012f, 0.92f, 0.45f, 0.0f, false),
    SPARK("spark", 2, 6, 10, 0.22f, 0.1f, 0.0f, 0.82f, 0.3f, 0.0f, false),
    MOTE("mote", 2, 16, 28, 0.24f, 0.6f, 0.0f, 0.94f, 0.5f, 0.0f, false),
    SHARD("shard", 3, 14, 24, 0.24f, 0.7f, 0.35f, 0.96f, 0.6f, 0.25f, true),
    WISP("wisp", 3, 18, 30, 0.3f, 0.4f, -0.02f, 0.93f, 0.4f, 0.18f, true),
    PETAL("petal", 2, 24, 40, 0.22f, 0.9f, 0.08f, 0.9f, 0.7f, 0.1f, true),
    PUFF("puff", 3, 20, 34, 0.5f, 2.6f, -0.02f, 0.9f, 0.3f, 0.02f, true),
    RING("ring", 1, 8, 12, 0.5f, 6.0f, 0.0f, 1.0f, 0.2f, 0.0f, false),
    SLASH("slash", 2, 5, 8, 1.1f, 1.5f, 0.0f, 0.8f, 0.2f, 0.0f, true),
    BURST("burst", 1, 5, 8, 0.35f, 3.2f, 0.0f, 1.0f, 0.3f, 0.0f, false);

    public final String id;
    public final int frames;
    public final int lifeMin;
    public final int lifeMax;
    public final float size;
    public final float endScale;
    public final float gravity;
    public final float friction;
    public final float fadeStart;
    public final float spin;
    public final boolean randomRoll;

    FxShape(String id, int frames, int lifeMin, int lifeMax, float size, float endScale, float gravity, float friction,
            float fadeStart, float spin, boolean randomRoll) {
        this.id = id;
        this.frames = frames;
        this.lifeMin = lifeMin;
        this.lifeMax = lifeMax;
        this.size = size;
        this.endScale = endScale;
        this.gravity = gravity;
        this.friction = friction;
        this.fadeStart = fadeStart;
        this.spin = spin;
        this.randomRoll = randomRoll;
    }

    public static FxShape byId(String id) {
        for (FxShape s : values()) {
            if (s.id.equals(id)) {
                return s;
            }
        }
        return null;
    }
}

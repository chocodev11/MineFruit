package com.minefruit.fx;

/** Client-side mesh effects. The ordinal travels in FxPayload. */
public enum FxKind {
    ORB, PROP, BEAM, RING, DOME, SLASH, PILLAR, DECAL, BOLT, SPIKES, DEBRIS, FLASH, TRAIL, AURA, WAVE, WINGS, SHOWER,
    /** Sprite particles: one burst of n, or rate per tick for the whole life. */
    EMIT,
    /** Blade strokes sweeping around a point. */
    ARCS,
    /** Spikes of light (and ink) shooting out of a point. */
    STREAKS,
    /** One spinning sprite lying in any plane: wind swirls, halos, gates. */
    DISC,
    /** Shakes the view: size is how far it is felt, width how many degrees. */
    SHAKE;

    /** Effects that ride on the caster even when the rest of the layer set stays where it was cast. */
    public boolean attached() {
        return this == AURA || this == WINGS || this == TRAIL;
    }

    /** Effects that belong on the floor are snapped down to it when they spawn. */
    public boolean grounded() {
        return this == RING || this == PILLAR || this == DECAL || this == SPIKES || this == DEBRIS || this == WAVE;
    }
}

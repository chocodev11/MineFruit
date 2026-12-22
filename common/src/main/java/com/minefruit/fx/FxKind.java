package com.minefruit.fx;

import java.util.List;

/** Client-side mesh effects. The ordinal travels in FxPayload. */
public enum FxKind {
    ORB("glow"), PROP("glow"), BEAM("glow", "glow_core", "shock"), RING("shock"), DOME, SLASH("slash"), PILLAR("glow_core", "slash"), DECAL,
    BOLT("streak"), SPIKES, DEBRIS, FLASH("glow"), TRAIL("streak"), AURA("glow"), WAVE, WINGS, SHOWER("streak"),
    /** Sprite particles: one burst of n, or rate per tick for the whole life. */
    EMIT,
    /** Blade strokes sweeping around a point. */
    ARCS("slash"),
    /** Spikes of light (and ink) shooting out of a point. */
    STREAKS("spike"),
    /** One spinning sprite lying in any plane: wind swirls, halos, gates. */
    DISC,
    /** Shakes the view: size is how far it is felt, width how many degrees. */
    SHAKE;

    /** Sheets it may draw in the colours of its step besides the one the step names. */
    public final List<String> sheets;

    FxKind(String... sheets) {
        this.sheets = List.of(sheets);
    }

    /** Effects that ride on the caster even when the rest of the layer set stays where it was cast. */
    public boolean attached() {
        return this == AURA || this == WINGS || this == TRAIL;
    }

    /** Effects that belong on the floor are snapped down to it when they spawn. */
    public boolean grounded() {
        return this == RING || this == PILLAR || this == DECAL || this == SPIKES || this == DEBRIS || this == WAVE;
    }
}

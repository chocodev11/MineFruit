package com.minefruit.style;

import java.util.List;

public enum StyleId {
    COMBAT("combat", false),
    DARK_STEP("dark_step", true),
    ELECTRIC("electric", true),
    WATER_KUNG_FU("water_kung_fu", true),
    DRAGON_BREATH("dragon_breath", true),
    SUPERHUMAN("superhuman", true),
    DEATH_STEP("death_step", true),
    SHARKMAN_KARATE("sharkman_karate", true),
    ELECTRIC_CLAW("electric_claw", true),
    DRAGON_TALON("dragon_talon", true),
    GODHUMAN("godhuman", true),
    SANGUINE_ART("sanguine_art", true);

    public static final List<StyleId> ALL = List.of(values());

    public final String id;
    public final boolean needsScroll;

    StyleId(String id, boolean needsScroll) {
        this.id = id;
        this.needsScroll = needsScroll;
    }

    public String scrollItemName() {
        return id + "_scroll";
    }
}

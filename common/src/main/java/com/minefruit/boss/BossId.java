package com.minefruit.boss;

import java.util.List;

public enum BossId {
    GORILLA_KING("gorilla_king", 0x2B2D38, 0xB06A18),
    YETI("yeti", 0xC4CCE8, 0x35B4F0),
    BOBBY("bobby", 0x2C2F72, 0xD0304F),
    FISHMAN_LORD("fishman_lord", 0x2D6F93, 0xD6B654),
    CURSED_CAPTAIN("cursed_captain", 0x33506E, 0x7A3434),
    MAGMA_ADMIRAL("magma_admiral", 0x2E2A2E, 0xF2B24C),
    DON_SWAN("don_swan", 0x7A35B8, 0xF2D054),
    CHIEF_WARDEN("chief_warden", 0x4F5570, 0xA8B0C8),
    SOUL_REAPER("soul_reaper", 0x2D1A38, 0xB8B494),
    ORDER("order", 0xD4ECF2, 0x2F6FD6),
    RIP_INDRA("rip_indra", 0xF0ECF4, 0x9070B8);

    public static final List<BossId> ALL = List.of(values());

    public final String id;
    public final int eggColor;
    public final int spotColor;

    BossId(String id, int eggColor, int spotColor) {
        this.id = id;
        this.eggColor = eggColor;
        this.spotColor = spotColor;
    }

    public String eggItemName() {
        return id + "_spawn_egg";
    }
}

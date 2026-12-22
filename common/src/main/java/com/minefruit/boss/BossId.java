package com.minefruit.boss;

import java.util.List;

public enum BossId {
    GORILLA_KING("gorilla_king"),
    YETI("yeti"),
    BOBBY("bobby"),
    FISHMAN_LORD("fishman_lord"),
    CURSED_CAPTAIN("cursed_captain"),
    MAGMA_ADMIRAL("magma_admiral"),
    DON_SWAN("don_swan"),
    CHIEF_WARDEN("chief_warden"),
    SOUL_REAPER("soul_reaper"),
    ORDER("order"),
    RIP_INDRA("rip_indra");

    public static final List<BossId> ALL = List.of(values());

    public final String id;

    BossId(String id) {
        this.id = id;
    }

    public String eggItemName() {
        return id + "_spawn_egg";
    }
}

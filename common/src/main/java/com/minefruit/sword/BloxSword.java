package com.minefruit.sword;

import java.util.HashMap;
import java.util.Map;

public enum BloxSword {
    KATANA("katana", 5.5f, -2.4f, 0xCBD5E1, 0x334155, false),
    CUTLASS("cutlass", 5.5f, -2.3f, 0xD1D5DB, 0xB45309, false),
    POLE("pole", 7.0f, -2.5f, 0x38BDF8, 0xFACC15, false),
    SABER("saber", 8.0f, -2.4f, 0xFBBF24, 0x1E293B, false),
    DARK_BLADE("dark_blade", 10.5f, -2.3f, 0x10B981, 0x111827, true),
    SHISUI("shisui", 9.0f, -2.2f, 0xA855F7, 0xE2E8F0, false),
    SADDI("saddi", 9.0f, -2.3f, 0xEF4444, 0x334155, false),
    WANDO("wando", 9.0f, -2.2f, 0xF8FAFC, 0x0EA5E9, false),
    TUSHITA("tushita", 10.0f, -2.1f, 0xFDE047, 0xF43F5E, true),
    HALLOW_SCYTHE("hallow_scythe", 10.5f, -2.6f, 0xFB923C, 0x1F2937, true),
    DUAL_KATANA("dual_katana", 7.5f, -2.0f, 0x94A3B8, 0x0F172A, false, 2),
    TRUE_TRIPLE_KATANA("true_triple_katana", 11.5f, -2.1f, 0xF59E0B, 0x3B0764, true, 3);

    private static final Map<String, BloxSword> BY_ID = new HashMap<>();

    static {
        for (BloxSword s : values()) {
            BY_ID.put(s.id, s);
        }
    }

    public final String id;
    public final float damage;
    public final float speed;
    public final int bladeColor;
    public final int hiltColor;
    public final boolean hasUltimate;
    /** One blade per hand, the third one between the teeth. */
    public final int blades;

    BloxSword(String id, float damage, float speed, int bladeColor, int hiltColor, boolean hasUltimate) {
        this(id, damage, speed, bladeColor, hiltColor, hasUltimate, 1);
    }

    BloxSword(String id, float damage, float speed, int bladeColor, int hiltColor, boolean hasUltimate, int blades) {
        this.id = id;
        this.damage = damage;
        this.speed = speed;
        this.bladeColor = bladeColor;
        this.hiltColor = hiltColor;
        this.hasUltimate = hasUltimate;
        this.blades = blades;
    }

    public static BloxSword byId(String id) {
        return BY_ID.get(id);
    }
}

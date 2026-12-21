package com.minefruit.fruit;

import java.util.HashMap;
import java.util.Map;

public enum FruitId {
    // Common (7)
    ROCKET("rocket", FruitRarity.COMMON, false, false, 0x8C96A4, 0xE65C2E),
    SPIN("spin", FruitRarity.COMMON, false, false, 0x4ECDC4, 0xC7F9CC),
    BLADE("blade", FruitRarity.COMMON, false, false, 0xB8C2D1, 0xE2E8F0),
    SPRING("spring", FruitRarity.COMMON, false, false, 0x9CA3AF, 0x38BDF8),
    BOMB("bomb", FruitRarity.COMMON, false, false, 0x3D434F, 0xFF9F1C),
    SMOKE("smoke", FruitRarity.COMMON, true, false, 0xD1D5DB, 0x6B7280),
    SPIKE("spike", FruitRarity.COMMON, false, false, 0x64748B, 0xF8FAFC),

    // Uncommon (6)
    FLAME("flame", FruitRarity.UNCOMMON, true, false, 0xF26A1B, 0xFFD24C),
    ICE("ice", FruitRarity.UNCOMMON, true, false, 0x62D6FF, 0xE8FAFF),
    SAND("sand", FruitRarity.UNCOMMON, true, false, 0xE2C07A, 0xA67B3D),
    DARK("dark", FruitRarity.UNCOMMON, true, false, 0x2D1B4E, 0x8B5CF6),
    EAGLE("eagle", FruitRarity.UNCOMMON, false, true, 0xD9A05B, 0xFFF7E0),
    DIAMOND("diamond", FruitRarity.UNCOMMON, false, false, 0x7CE8FF, 0xFFFFFF),

    // Rare (6)
    LIGHT("light", FruitRarity.RARE, true, false, 0xFFF275, 0xFFFFFF),
    RUBBER("rubber", FruitRarity.RARE, false, false, 0xF472B6, 0xFDE047),
    GHOST("ghost", FruitRarity.RARE, false, false, 0xA5F3FC, 0x38BDF8),
    MAGMA("magma", FruitRarity.RARE, true, false, 0xB82914, 0xFF7B00),
    QUAKE("quake", FruitRarity.RARE, false, false, 0xE8EEF5, 0x5B9BD5),
    SPIDER("spider", FruitRarity.RARE, false, false, 0xE5E7EB, 0xEC4899),

    // Legendary (11)
    BUDDHA("buddha", FruitRarity.LEGENDARY, false, true, 0xF5B82E, 0xFFF3B0),
    LOVE("love", FruitRarity.LEGENDARY, false, false, 0xFB7185, 0xFFF1F2),
    CREATION("creation", FruitRarity.LEGENDARY, false, false, 0x60A5FA, 0xE0F2FE),
    SOUND("sound", FruitRarity.LEGENDARY, false, false, 0xFACC15, 0xA855F7),
    PHOENIX("phoenix", FruitRarity.LEGENDARY, false, true, 0x38BDF8, 0xFDE047),
    PORTAL("portal", FruitRarity.LEGENDARY, false, false, 0x6366F1, 0x67E8F9),
    LIGHTNING("lightning", FruitRarity.LEGENDARY, true, false, 0x3B82F6, 0xE0F2FE),
    PAIN("pain", FruitRarity.LEGENDARY, false, false, 0xF43F5E, 0xFBCFE8),
    BLIZZARD("blizzard", FruitRarity.LEGENDARY, true, false, 0xBAE6FD, 0xFFFFFF),
    GRAVITY("gravity", FruitRarity.LEGENDARY, false, false, 0x7C3AED, 0xC4B5FD),
    MAMMOTH("mammoth", FruitRarity.LEGENDARY, false, true, 0x92623A, 0xFDE68A),

    // Mythical (11)
    TREX("trex", FruitRarity.MYTHICAL, false, true, 0x3F8C46, 0xF59E0B),
    DOUGH("dough", FruitRarity.MYTHICAL, true, false, 0xF5EFE6, 0xEAB308),
    SHADOW("shadow", FruitRarity.MYTHICAL, false, false, 0x1E1B2E, 0xC084FC),
    VENOM("venom", FruitRarity.MYTHICAL, false, false, 0x7E22CE, 0xE879F9),
    GAS("gas", FruitRarity.MYTHICAL, true, false, 0x5EEAD4, 0xA855F7),
    SPIRIT("spirit", FruitRarity.MYTHICAL, false, false, 0xF97316, 0x60A5FA),
    TIGER("tiger", FruitRarity.MYTHICAL, false, true, 0xEA580C, 0xFEF08A),
    YETI("yeti", FruitRarity.MYTHICAL, false, true, 0xE0F2FE, 0x0EA5E9),
    KITSUNE("kitsune", FruitRarity.MYTHICAL, false, true, 0x2563EB, 0x93C5FD),
    CONTROL("control", FruitRarity.MYTHICAL, false, false, 0x06B6D4, 0xECFEFF),
    DRAGON("dragon", FruitRarity.MYTHICAL, false, true, 0xDC2626, 0xFBBF24);

    private static final Map<String, FruitId> BY_ID = new HashMap<>();

    static {
        for (FruitId f : values()) {
            BY_ID.put(f.id, f);
        }
    }

    public final String id;
    public final FruitRarity rarity;
    public final boolean logia;
    public final boolean beast;
    public final int primaryColor;
    public final int accentColor;

    FruitId(String id, FruitRarity rarity, boolean logia, boolean beast, int primaryColor, int accentColor) {
        this.id = id;
        this.rarity = rarity;
        this.logia = logia;
        this.beast = beast;
        this.primaryColor = primaryColor;
        this.accentColor = accentColor;
    }

    public String itemRegistryName() {
        return id + "_fruit";
    }

    public static FruitId byId(String id) {
        return BY_ID.get(id);
    }
}

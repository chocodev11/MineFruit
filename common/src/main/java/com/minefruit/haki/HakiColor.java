package com.minefruit.haki;

import java.util.Locale;

/** Colours of the Ironward Aura. Saved and sent by position, so new ones go to the end. */
public enum HakiColor {
    VIOLET(0x9A4DFF), RED(0xFF2238), ORANGE(0xFF7A1C), GOLD(0xFFC430), GREEN(0x2BFF6A), BLUE(0x2A8CFF), PINK(0xFF4FC3), WHITE(0xE6EEFF);

    private static final HakiColor[] ALL = values();

    public final int rgb;

    HakiColor(int rgb) {
        this.rgb = rgb;
    }

    public String key() {
        return "haki_color.minefruit." + name().toLowerCase(Locale.ROOT);
    }

    /** Clients send the number, so anything can come in here. */
    public static HakiColor of(int index) {
        return index >= 0 && index < ALL.length ? ALL[index] : VIOLET;
    }
}

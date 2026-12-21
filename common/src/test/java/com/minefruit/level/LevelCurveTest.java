package com.minefruit.level;

import com.minefruit.data.PlayerData;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LevelCurveTest {
    @Test
    void computesExpectedThresholdAndMultiLevelUp() {
        assertEquals(22L, LevelCurve.xpForNext(1, 300));
        assertEquals(24L, LevelCurve.xpForNext(2, 300));
        assertEquals(0L, LevelCurve.xpForNext(300, 300));

        PlayerData data = new PlayerData();
        int gained = LevelCurve.addXp(data, 50L, 300, 3);
        assertEquals(2, gained);
        assertEquals(3, data.level);
        assertEquals(4L, data.xp);
        assertEquals(6, data.unspent);
    }

    @Test
    void capsAtMaxLevelAndIgnoresNonPositiveXp() {
        PlayerData data = new PlayerData();
        data.level = 9;
        assertEquals(0, LevelCurve.addXp(data, 0L, 10, 3));
        assertEquals(0, LevelCurve.addXp(data, -50L, 10, 3));

        int gained = LevelCurve.addXp(data, 9999L, 10, 3);
        assertEquals(1, gained);
        assertEquals(10, data.level);
        assertEquals(0L, data.xp);
        assertEquals(3, data.unspent);
    }

    @Test
    void statMathBoundsHold() {
        assertEquals(1.0, StatMath.damageMult(0), 1e-9);
        assertEquals(2.0, StatMath.damageMult(300), 1e-9);
        assertEquals(0.0, StatMath.defenseReduction(0), 1e-9);
        assertEquals(0.3, StatMath.defenseReduction(300), 1e-9);
    }
}

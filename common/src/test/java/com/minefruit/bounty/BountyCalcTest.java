package com.minefruit.bounty;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BountyCalcTest {
    @Test
    void appliesAntiFarmRulesAndLevelScaling() {
        assertEquals(0L, BountyCalc.computeGain(50000L, 100, 100, 0, 20000L, true));
        assertEquals(0L, BountyCalc.computeGain(50000L, 100, 49, 0, 20000L, false));
        assertEquals(0L, BountyCalc.computeGain(50000L, 100, 100, 0, 1000L, false));

        long normal = BountyCalc.computeGain(50000L, 100, 100, 0, BountyCalc.COOLDOWN_TICKS + 1, false);
        assertEquals(5000L, normal);
        long halved = BountyCalc.computeGain(50000L, 100, 100, 3, BountyCalc.COOLDOWN_TICKS + 1, false);
        assertEquals(2500L, halved);

        long floor = BountyCalc.computeGain(0L, 100, 100, 0, -1L, false);
        assertEquals(100L, floor);
        assertEquals(2500L, BountyCalc.computeLoss(50000L));
        assertTrue(BountyCalc.rankFor(3000000L).equals("Emperor"));
    }
}

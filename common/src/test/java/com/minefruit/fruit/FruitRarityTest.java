package com.minefruit.fruit;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FruitRarityTest {
    @Test
    void rarePlusNeverRollsCommon() {
        RandomSource random = RandomSource.create(42L);
        for (int i = 0; i < 500; i++) {
            FruitId rolled = FruitRarity.pickWeighted(random, true);
            assertTrue(rolled.rarity != FruitRarity.COMMON, "rarePlus rolled common: " + rolled);
        }
    }

    @Test
    void tierWeightsStayBalancedAcrossFruitCounts() {
        RandomSource random = RandomSource.create(1234L);
        int common = 0;
        int uncommon = 0;
        int rare = 0;
        int legendary = 0;
        int mythical = 0;
        int trials = 10000;
        for (int i = 0; i < trials; i++) {
            switch (FruitRarity.pickWeighted(random, false).rarity) {
                case COMMON -> common++;
                case UNCOMMON -> uncommon++;
                case RARE -> rare++;
                case LEGENDARY -> legendary++;
                case MYTHICAL -> mythical++;
            }
        }
        // All 5 tiers populated: exact weights 38 / 28 / 18 / 11 / 5.
        assertEquals(0.38, common / (double) trials, 0.03);
        assertEquals(0.28, uncommon / (double) trials, 0.03);
        assertEquals(0.18, rare / (double) trials, 0.03);
        assertEquals(0.11, legendary / (double) trials, 0.025);
        assertEquals(0.05, mythical / (double) trials, 0.02);
    }
}

package com.minefruit.data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MineFruitConfigTest {
    @TempDir
    Path tempDir;

    @Test
    void writesDefaultsWhenMissingAndReadsModifications() throws IOException {
        Path configFile = tempDir.resolve("config").resolve("minefruit.json");
        MineFruitConfig created = MineFruitConfig.load(configFile);

        assertTrue(Files.exists(configFile));
        assertEquals(300, created.maxLevel);
        assertEquals(3, created.statPointsPerLevel);
        assertEquals(1.0, created.xpRatio);
        assertEquals(30, created.naturalSpawnIntervalMinutes);
        assertEquals(3, created.maxActiveNaturalFruits);
        assertEquals(24000, created.naturalFruitDespawnTicks);
        assertFalse(created.announceNaturalSpawnCoords);
        assertTrue(created.disableBetterCombatInForm);
        assertEquals(72000, created.bossRespawnTicks);
        assertEquals(6, created.bountyRanks.size());
        assertEquals(2500000L, created.bountyRanks.get("Emperor"));

        String edited = Files.readString(configFile, StandardCharsets.UTF_8)
                .replace("\"maxLevel\": 300", "\"maxLevel\": 500")
                .replace("\"announceNaturalSpawnCoords\": false", "\"announceNaturalSpawnCoords\": true");
        Files.writeString(configFile, edited, StandardCharsets.UTF_8);

        MineFruitConfig reloaded = MineFruitConfig.load(configFile);
        assertEquals(500, reloaded.maxLevel);
        assertTrue(reloaded.announceNaturalSpawnCoords);
        assertEquals(6, reloaded.bountyRanks.size());
    }
}

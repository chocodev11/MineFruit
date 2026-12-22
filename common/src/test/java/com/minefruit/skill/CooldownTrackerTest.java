package com.minefruit.skill;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CooldownTrackerTest {
    @Test
    void tracksPerSourceAndSlotAndSurvivesLogout() {
        CooldownTracker tracker = new CooldownTracker();
        UUID player = UUID.randomUUID();
        UUID other = UUID.randomUUID();

        assertTrue(tracker.isReady(player, "flame", 0, 100));
        tracker.start(player, "flame", 0, 100, 45);

        assertFalse(tracker.isReady(player, "flame", 0, 120));
        assertEquals(25, tracker.remaining(player, "flame", 0, 120));
        assertEquals(45, tracker.total(player, "flame", 0));

        assertTrue(tracker.isReady(player, "flame", 1, 120));
        assertTrue(tracker.isReady(player, "light", 0, 120));
        assertTrue(tracker.isReady(other, "flame", 0, 120));
        assertTrue(tracker.isReady(player, "flame", 0, 145));

        tracker.dropFinished(120);
        assertEquals(25, tracker.remaining(player, "flame", 0, 120));
        tracker.dropFinished(145);
        assertTrue(tracker.of(player).isEmpty());
    }
}

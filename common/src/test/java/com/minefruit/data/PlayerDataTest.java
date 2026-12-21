package com.minefruit.data;

import com.minefruit.style.StyleId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PlayerDataTest {
    @Test
    void creativeGivesTheProgressBack() {
        PlayerData data = new PlayerData();
        data.level = 12;
        data.xp = 34L;
        data.unspent = 5;
        data.stats[PlayerData.STAT_SWORD] = 28;
        data.styles.put("electric", 77);
        data.activeStyle = "electric";
        data.armTier = 1;
        data.armXp = 40;
        var before = data.toTag();

        data.enterCreative();
        assertEquals(StyleId.ALL.size(), data.styles.size());
        assertEquals(PlayerData.MAX_MASTERY, data.getStyleMastery("godhuman"));
        data.activeStyle = "godhuman";
        data.stats[PlayerData.STAT_FRUIT] += 100;
        data.armActive = true;

        // the world is saved and loaded again while the player is in creative
        PlayerData loaded = PlayerData.fromTag(data.toTag());
        assertEquals("godhuman", loaded.activeStyle);
        loaded.leaveCreative();
        assertNull(loaded.survival);
        assertEquals(before, loaded.toTag());
    }
}

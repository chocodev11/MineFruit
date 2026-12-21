package com.minefruit.level;

import com.minefruit.data.MineFruitConfig;
import com.minefruit.data.PlayerData;

public final class LevelCurve {
    private static int cachedMaxLevel = -1;
    private static long[] xpTable = new long[0];

    private LevelCurve() {
    }

    private static void ensureTable(int maxLevel) {
        if (cachedMaxLevel == maxLevel && xpTable.length == maxLevel + 1) {
            return;
        }
        long[] table = new long[Math.max(2, maxLevel + 1)];
        for (int level = 1; level <= maxLevel; level++) {
            table[level] = 20L + 2L * level;
        }
        xpTable = table;
        cachedMaxLevel = maxLevel;
    }

    public static long xpForNext(int level) {
        int maxLevel = Math.max(1, MineFruitConfig.get().maxLevel);
        return xpForNext(level, maxLevel);
    }

    public static long xpForNext(int level, int maxLevel) {
        int clampedMax = Math.max(1, maxLevel);
        ensureTable(clampedMax);
        if (level < 1) {
            return xpTable[1];
        }
        if (level >= clampedMax) {
            return 0L;
        }
        return xpTable[level];
    }

    /** Adds Blox XP and returns the number of levels gained. */
    public static int addXp(PlayerData data, long amount) {
        MineFruitConfig cfg = MineFruitConfig.get();
        return addXp(data, amount, Math.max(1, cfg.maxLevel), Math.max(0, cfg.statPointsPerLevel));
    }

    public static int addXp(PlayerData data, long amount, int maxLevel, int pointsPerLevel) {
        if (amount <= 0L || data.level >= maxLevel) {
            return 0;
        }
        data.xp += amount;
        int gained = 0;
        while (data.level < maxLevel) {
            long needed = xpForNext(data.level, maxLevel);
            if (needed <= 0L || data.xp < needed) {
                break;
            }
            data.xp -= needed;
            data.level++;
            data.unspent += pointsPerLevel;
            gained++;
        }
        if (data.level >= maxLevel) {
            data.xp = 0L;
        }
        data.markDirty();
        return gained;
    }
}

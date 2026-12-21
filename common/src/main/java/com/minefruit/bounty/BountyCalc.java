package com.minefruit.bounty;

import com.minefruit.data.MineFruitConfig;

import java.util.Map;

public final class BountyCalc {
    public static final long COOLDOWN_TICKS = 10L * 60L * 20L; // 10 minutes
    public static final long FARM_WINDOW_TICKS = 60L * 60L * 20L; // 1 hour

    private BountyCalc() {
    }

    public static long computeGain(long victimBounty,
                                   int killerLevel,
                                   int victimLevel,
                                   int killsInHour,
                                   long timeSinceLastKill,
                                   boolean sameTeam) {
        if (sameTeam) {
            return 0L;
        }
        if (killerLevel > 0 && victimLevel < killerLevel * 0.5) {
            return 0L;
        }
        if (timeSinceLastKill >= 0L && timeSinceLastKill < COOLDOWN_TICKS) {
            return 0L;
        }
        double levelFactor = killerLevel <= 0 ? 1.0 : Math.max(0.25, Math.min(2.0, victimLevel / (double) killerLevel));
        long base = Math.max(100L, Math.round(victimBounty * 0.10));
        long gain = Math.round(base * levelFactor);
        if (killsInHour >= 3) {
            gain /= 2L;
        }
        return Math.max(0L, gain);
    }

    public static long computeLoss(long victimBounty) {
        return Math.max(0L, Math.round(victimBounty * 0.05));
    }

    public static String rankFor(long bounty) {
        Map<String, Long> ranks = MineFruitConfig.get().bountyRanks;
        String chosen = "Rookie";
        long bestThreshold = -1L;
        for (Map.Entry<String, Long> entry : ranks.entrySet()) {
            long threshold = entry.getValue();
            if (bounty >= threshold && threshold >= bestThreshold) {
                chosen = entry.getKey();
                bestThreshold = threshold;
            }
        }
        return chosen;
    }
}

package com.minefruit.client;

import com.minefruit.client.render.ClientFormCache;
import com.minefruit.net.BountyTopPayload;
import com.minefruit.net.SyncCooldownPayload;
import com.minefruit.net.SyncPlayerDataPayload;
import com.minefruit.skill.CooldownTracker;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class ClientState {
    private static final class CooldownClient {
        int remaining;
        final int total;

        CooldownClient(int remaining, int total) {
            this.remaining = remaining;
            this.total = Math.max(1, total);
        }
    }

    public static int level = 1;
    public static long xp = 0L;
    public static long xpNeeded = 22L;
    public static int unspent = 0;
    public static int[] stats = new int[5];
    public static String activeStyle = "combat";
    public static int activeStyleMastery = 0;
    public static Map<String, Integer> unlockedStyles = new HashMap<>(Map.of("combat", 0));

    public static int obsTier = 0;
    public static int armTier = 0;
    public static int conTier = 0;
    public static int skyTier = 0;
    public static boolean obsActive = false;
    public static boolean armActive = false;

    public static boolean pvp = true;
    public static long bounty = 0L;
    public static String rank = "Rookie";
    public static List<BountyTopPayload.Entry> bountyTop = List.of();

    private static final Map<String, CooldownClient> COOLDOWNS = new HashMap<>();

    private ClientState() {
    }

    public static void applyPlayerData(SyncPlayerDataPayload p) {
        level = p.level();
        xp = p.xp();
        xpNeeded = p.xpNeeded();
        unspent = p.unspent();
        stats[0] = p.melee();
        stats[1] = p.defense();
        stats[2] = p.sword();
        stats[3] = p.ranged();
        stats[4] = p.fruit();
        activeStyle = p.activeStyle();
        activeStyleMastery = p.activeStyleMastery();
        unlockedStyles = new HashMap<>(p.unlockedStyles());
        obsTier = p.obsTier();
        armTier = p.armTier();
        conTier = p.conTier();
        skyTier = p.skyTier();
        obsActive = p.obsActive();
        armActive = p.armActive();
        pvp = p.pvp();
        bounty = p.bounty();
        rank = p.rank();
    }

    public static void applyCooldown(SyncCooldownPayload p) {
        String k = CooldownTracker.key(p.sourceId(), p.slot());
        if (p.remainingTicks() <= 0) {
            COOLDOWNS.remove(k);
        } else {
            COOLDOWNS.put(k, new CooldownClient(p.remainingTicks(), p.totalTicks()));
        }
    }

    public static void tickCooldowns() {
        Iterator<Map.Entry<String, CooldownClient>> it = COOLDOWNS.entrySet().iterator();
        while (it.hasNext()) {
            CooldownClient cd = it.next().getValue();
            cd.remaining--;
            if (cd.remaining <= 0) {
                it.remove();
            }
        }
    }

    public static int remainingTicks(String sourceId, int slot) {
        CooldownClient cd = COOLDOWNS.get(CooldownTracker.key(sourceId, slot));
        return cd == null ? 0 : cd.remaining;
    }

    public static float cooldownFraction(String sourceId, int slot) {
        CooldownClient cd = COOLDOWNS.get(CooldownTracker.key(sourceId, slot));
        if (cd == null || cd.remaining <= 0) {
            return 0.0f;
        }
        return Math.min(1.0f, cd.remaining / (float) cd.total);
    }

    public static void reset() {
        level = 1;
        xp = 0L;
        xpNeeded = 22L;
        unspent = 0;
        stats = new int[5];
        activeStyle = "combat";
        activeStyleMastery = 0;
        unlockedStyles = new HashMap<>(Map.of("combat", 0));
        obsTier = 0;
        armTier = 0;
        conTier = 0;
        skyTier = 0;
        obsActive = false;
        armActive = false;
        pvp = true;
        bounty = 0L;
        rank = "Rookie";
        bountyTop = List.of();
        COOLDOWNS.clear();
        ClientFormCache.clear();
    }
}

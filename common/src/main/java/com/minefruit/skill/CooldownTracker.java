package com.minefruit.skill;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CooldownTracker {
    public record Entry(long readyTick, int totalTicks) {
    }

    private final Map<UUID, Map<String, Entry>> cooldowns = new HashMap<>();

    public static String key(String sourceId, int slot) {
        return sourceId + "#" + slot;
    }

    public boolean isReady(UUID playerId, String sourceId, int slot, long nowTick) {
        return remaining(playerId, sourceId, slot, nowTick) <= 0;
    }

    public int remaining(UUID playerId, String sourceId, int slot, long nowTick) {
        Map<String, Entry> map = cooldowns.get(playerId);
        if (map == null) {
            return 0;
        }
        Entry entry = map.get(key(sourceId, slot));
        if (entry == null) {
            return 0;
        }
        long diff = entry.readyTick() - nowTick;
        return diff <= 0L ? 0 : (int) Math.min(Integer.MAX_VALUE, diff);
    }

    public int total(UUID playerId, String sourceId, int slot) {
        Map<String, Entry> map = cooldowns.get(playerId);
        if (map == null) {
            return 0;
        }
        Entry entry = map.get(key(sourceId, slot));
        return entry == null ? 0 : entry.totalTicks();
    }

    public void start(UUID playerId, String sourceId, int slot, long nowTick, int durationTicks) {
        if (durationTicks <= 0) {
            return;
        }
        cooldowns.computeIfAbsent(playerId, ignored -> new HashMap<>())
                .put(key(sourceId, slot), new Entry(nowTick + durationTicks, durationTicks));
    }

    public Map<String, Entry> of(UUID playerId) {
        return cooldowns.getOrDefault(playerId, Map.of());
    }

    /** Players keep their cooldowns when they leave, or coming back would reset them. */
    public void dropFinished(long nowTick) {
        cooldowns.values().removeIf(map -> {
            map.values().removeIf(entry -> entry.readyTick() <= nowTick);
            return map.isEmpty();
        });
    }

    public void clear() {
        cooldowns.clear();
    }
}

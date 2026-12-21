package com.minefruit.boss;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

public final class BossSavedData extends SavedData {
    private static final String NAME = "minefruit_bosses";
    private static final Factory<BossSavedData> FACTORY = new Factory<>(
            BossSavedData::new,
            BossSavedData::load,
            null
    );

    // Key: "dimension|structureId|startChunkX|startChunkZ" -> lastSpawnTick (or respawnReadyTick)
    private final Map<String, Long> respawnReadyAt = new HashMap<>();

    public static BossSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public boolean canSpawn(String key, long nowTick) {
        Long readyAt = respawnReadyAt.get(key);
        return readyAt == null || nowTick >= readyAt;
    }

    public void markSpawned(String key, long nowTick, int respawnTicks) {
        respawnReadyAt.put(key, nowTick + Math.max(1200, respawnTicks));
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag map = new CompoundTag();
        for (Map.Entry<String, Long> entry : respawnReadyAt.entrySet()) {
            map.putLong(entry.getKey(), entry.getValue());
        }
        tag.put("respawnReadyAt", map);
        return tag;
    }

    private static BossSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        BossSavedData data = new BossSavedData();
        CompoundTag map = tag.getCompound("respawnReadyAt");
        for (String key : map.getAllKeys()) {
            data.respawnReadyAt.put(key, map.getLong(key));
        }
        return data;
    }
}

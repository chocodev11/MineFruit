package com.minefruit.spawn;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

public final class SpawnSavedData extends SavedData {
    private static final String NAME = "minefruit_spawns";
    private static final Factory<SpawnSavedData> FACTORY = new Factory<>(
            SpawnSavedData::new,
            SpawnSavedData::load,
            null
    );

    private final List<Long> spawnTicks = new ArrayList<>();

    public static SpawnSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public int pruneAndCount(long nowTick, long despawnTicks) {
        int before = spawnTicks.size();
        spawnTicks.removeIf(tick -> nowTick - tick >= despawnTicks);
        if (spawnTicks.size() != before) {
            setDirty();
        }
        return spawnTicks.size();
    }

    public void recordSpawn(long nowTick) {
        spawnTicks.add(nowTick);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        long[] arr = new long[spawnTicks.size()];
        for (int i = 0; i < spawnTicks.size(); i++) {
            arr[i] = spawnTicks.get(i);
        }
        tag.putLongArray("spawnTicks", arr);
        return tag;
    }

    private static SpawnSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        SpawnSavedData data = new SpawnSavedData();
        for (long tick : tag.getLongArray("spawnTicks")) {
            data.spawnTicks.add(tick);
        }
        return data;
    }
}

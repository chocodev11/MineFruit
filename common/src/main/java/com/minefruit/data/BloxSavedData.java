package com.minefruit.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BloxSavedData extends SavedData {
    private static final String NAME = "minefruit_players";
    private static final Factory<BloxSavedData> FACTORY = new Factory<>(
            BloxSavedData::new,
            BloxSavedData::load,
            null
    );

    private final Map<UUID, PlayerData> players = new HashMap<>();

    public static BloxSavedData get(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public PlayerData getOrCreate(UUID uuid) {
        PlayerData data = players.get(uuid);
        if (data == null) {
            data = new PlayerData();
            players.put(uuid, data);
            setDirty();
        }
        return data;
    }

    public void markChanged() {
        setDirty();
    }

    public Map<UUID, PlayerData> all() {
        return players;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag mapTag = new CompoundTag();
        for (Map.Entry<UUID, PlayerData> entry : players.entrySet()) {
            mapTag.put(entry.getKey().toString(), entry.getValue().toTag());
        }
        tag.put("players", mapTag);
        return tag;
    }

    private static BloxSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        BloxSavedData data = new BloxSavedData();
        CompoundTag mapTag = tag.getCompound("players");
        for (String key : mapTag.getAllKeys()) {
            try {
                UUID uuid = UUID.fromString(key);
                data.players.put(uuid, PlayerData.fromTag(mapTag.getCompound(key)));
            } catch (IllegalArgumentException ignored) {
                // Skip malformed UUID entries rather than failing world load.
            }
        }
        return data;
    }
}

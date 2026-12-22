package com.minefruit.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.minefruit.MineFruit;
import dev.architectury.platform.Platform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class MineFruitConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static MineFruitConfig instance = new MineFruitConfig();

    public int maxLevel = 300;
    public int statPointsPerLevel = 3;
    public double xpRatio = 1.0;
    public int naturalSpawnIntervalMinutes = 30;
    public int maxActiveNaturalFruits = 3;
    public int naturalFruitDespawnTicks = 24000;
    public boolean announceNaturalSpawnCoords = false;
    public boolean disableBetterCombatInForm = true;
    public int bossRespawnTicks = 72000;
    /** The halls of the strongest bosses break during the fight and are repaired after it; without this, or with mobGriefing off, only the effects show. */
    public boolean bossBreaksArena = true;
    /** Whoever holds a fruit or wears its form sinks and drowns in deep water. */
    public boolean fruitsDrown = true;
    /** Share of its damage a skill does to players, who have 20 health and not the hundreds of a boss. */
    public double pvpSkillDamage = 0.35;
    /** Share of a skill hit on a player that armor and Protection do not reduce. */
    public double pvpArmorPierce = 0.3;
    /** Like pvpSkillDamage, for plain hits with a sword of the mod; at 0.75 the best ones beat a netherite sword. */
    public double pvpSwordDamage = 0.75;
    /** How much of the bonus from stats, auras and forms counts against players. */
    public double pvpStatBonus = 0.25;
    /** Skills that freeze stun twice as long; 0 turns stuns off. */
    public double pvpStunSeconds = 0.5;
    public int combatTagSeconds = 15;
    public boolean allowPvpToggle = true;
    public boolean followCamera = true;
    public float cameraDistance = 5.0f;
    /** Corner of the player card; negative values count from the right and the bottom edge. */
    public int hudX = 6;
    public int hudY = 6;
    public Map<String, Long> bountyRanks = defaultBountyRanks();

    public static Map<String, Long> defaultBountyRanks() {
        Map<String, Long> ranks = new LinkedHashMap<>();
        ranks.put("Rookie", 0L);
        ranks.put("Outlaw", 5000L);
        ranks.put("Pirate", 25000L);
        ranks.put("Corsair", 100000L);
        ranks.put("Warlord", 500000L);
        ranks.put("Emperor", 2500000L);
        return ranks;
    }

    public static MineFruitConfig get() {
        return instance;
    }

    public static MineFruitConfig load() {
        return load(Platform.getConfigFolder().resolve("minefruit.json"));
    }

    public static MineFruitConfig load(Path path) {
        if (!Files.exists(path)) {
            MineFruitConfig defaults = new MineFruitConfig();
            try {
                Path parent = path.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Files.writeString(path, GSON.toJson(defaults) + "\n", StandardCharsets.UTF_8);
            } catch (IOException e) {
                MineFruit.LOGGER.error("Failed to write default config to {}", path, e);
            }
            instance = defaults;
            return defaults;
        }

        try {
            String raw = Files.readString(path, StandardCharsets.UTF_8);
            MineFruitConfig loaded = GSON.fromJson(raw, MineFruitConfig.class);
            if (loaded == null) {
                MineFruit.LOGGER.error("Config at {} parsed as null; using defaults", path);
                loaded = new MineFruitConfig();
            } else if (loaded.bountyRanks == null || loaded.bountyRanks.isEmpty()) {
                loaded.bountyRanks = defaultBountyRanks();
            }
            instance = loaded;
            return loaded;
        } catch (IOException | JsonParseException e) {
            MineFruit.LOGGER.error("Failed to load config from {}; using defaults", path, e);
            MineFruitConfig defaults = new MineFruitConfig();
            instance = defaults;
            return defaults;
        }
    }
}

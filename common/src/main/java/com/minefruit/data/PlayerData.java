package com.minefruit.data;

import com.minefruit.style.StyleId;
import net.minecraft.nbt.CompoundTag;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.IntStream;

public final class PlayerData {
    public static final int STAT_MELEE = 0;
    public static final int STAT_DEFENSE = 1;
    public static final int STAT_SWORD = 2;
    public static final int STAT_RANGED = 3;
    public static final int STAT_FRUIT = 4;
    public static final int STAT_COUNT = 5;

    public static final String DEFAULT_STYLE = "combat";
    public static final int MAX_MASTERY = 600;

    public int level = 1;
    public long xp = 0L;
    public int unspent = 0;
    public int[] stats = new int[STAT_COUNT];

    public Map<String, Integer> styles = new HashMap<>();
    public String activeStyle = DEFAULT_STYLE;

    public int obsTier = 0;
    public int obsXp = 0;
    public int armTier = 0;
    public int armXp = 0;
    public int conTier = 0;
    public int conXp = 0;
    /** Sky jump manuals read, 0 to 3. */
    public int skyTier = 0;

    public boolean obsActive = false;
    public boolean armActive = false;
    /** Position in HakiColor. */
    public int armColor = 0;

    /** Whether the player takes part in PvP. */
    public boolean pvp = true;

    public long bounty = 0L;
    public String rank = "Rookie";
    public Map<String, Integer> killLog = new HashMap<>();
    public Map<String, Long> lastKillAt = new HashMap<>();

    public String formId = "";
    public long formUntil = 0L;

    /** Progress from before the player went into creative, null outside of it. */
    public CompoundTag survival;

    public transient boolean dirty = false;

    public PlayerData() {
        styles.put(DEFAULT_STYLE, 0);
    }

    public int getStat(int index) {
        return (index < 0 || index >= STAT_COUNT) ? 0 : stats[index];
    }

    public int spentPoints() {
        return IntStream.of(stats).sum();
    }

    /** Takes all spent points back and returns how many there were. */
    public int refundStats() {
        int spent = spentPoints();
        unspent += spent;
        Arrays.fill(stats, 0);
        return spent;
    }

    public int getStyleMastery(String styleId) {
        return styles.getOrDefault(styleId, 0);
    }

    public boolean hasStyle(String styleId) {
        return styles.containsKey(styleId);
    }

    public void addStyleMastery(String styleId, int delta) {
        if (delta <= 0) {
            return;
        }
        styles.put(styleId, Math.min(MAX_MASTERY, styles.getOrDefault(styleId, 0) + delta));
        dirty = true;
    }

    public void markDirty() {
        dirty = true;
    }

    /** Puts the progress aside and unlocks everything. */
    public void enterCreative() {
        survival = progressTag();
        MineFruitConfig config = MineFruitConfig.get();
        level = config.maxLevel;
        xp = 0L;
        unspent = Math.max(0, (config.maxLevel - 1) * config.statPointsPerLevel - spentPoints());
        for (StyleId style : StyleId.ALL) {
            styles.put(style.id, MAX_MASTERY);
        }
        obsTier = 3;
        armTier = 3;
        conTier = 1;
        skyTier = 3;
    }

    public void leaveCreative() {
        readProgress(survival);
        survival = null;
    }

    /** Level, stats, styles and auras: what a visit to creative leaves untouched. */
    private CompoundTag progressTag() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("level", level);
        tag.putLong("xp", xp);
        tag.putInt("unspent", unspent);
        tag.putIntArray("stats", stats.clone());

        CompoundTag stylesTag = new CompoundTag();
        for (Map.Entry<String, Integer> e : styles.entrySet()) {
            stylesTag.putInt(e.getKey(), e.getValue());
        }
        tag.put("styles", stylesTag);
        tag.putString("activeStyle", activeStyle);

        tag.putInt("obsTier", obsTier);
        tag.putInt("obsXp", obsXp);
        tag.putInt("armTier", armTier);
        tag.putInt("armXp", armXp);
        tag.putInt("conTier", conTier);
        tag.putInt("conXp", conXp);
        tag.putInt("skyTier", skyTier);
        tag.putBoolean("obsActive", obsActive);
        tag.putBoolean("armActive", armActive);
        return tag;
    }

    public CompoundTag toTag() {
        CompoundTag tag = progressTag();
        if (survival != null) {
            tag.put("survival", survival);
        }

        tag.putInt("armColor", armColor);
        tag.putBoolean("pvp", pvp);
        tag.putLong("bounty", bounty);
        tag.putString("rank", rank);

        CompoundTag killsTag = new CompoundTag();
        for (Map.Entry<String, Integer> e : killLog.entrySet()) {
            killsTag.putInt(e.getKey(), e.getValue());
        }
        tag.put("killLog", killsTag);

        CompoundTag lastKillTag = new CompoundTag();
        for (Map.Entry<String, Long> e : lastKillAt.entrySet()) {
            lastKillTag.putLong(e.getKey(), e.getValue());
        }
        tag.put("lastKillAt", lastKillTag);

        tag.putString("formId", formId);
        tag.putLong("formUntil", formUntil);
        return tag;
    }

    private void readProgress(CompoundTag tag) {
        level = Math.max(1, tag.getInt("level"));
        xp = Math.max(0L, tag.getLong("xp"));
        unspent = Math.max(0, tag.getInt("unspent"));

        stats = new int[STAT_COUNT];
        int[] savedStats = tag.getIntArray("stats");
        for (int i = 0; i < Math.min(STAT_COUNT, savedStats.length); i++) {
            stats[i] = Math.max(0, savedStats[i]);
        }

        styles.clear();
        CompoundTag stylesTag = tag.getCompound("styles");
        for (String key : stylesTag.getAllKeys()) {
            styles.put(key, Math.max(0, stylesTag.getInt(key)));
        }
        styles.putIfAbsent(DEFAULT_STYLE, 0);

        String savedStyle = tag.getString("activeStyle");
        activeStyle = savedStyle.isEmpty() ? DEFAULT_STYLE : savedStyle;

        obsTier = tag.getInt("obsTier");
        obsXp = tag.getInt("obsXp");
        armTier = tag.getInt("armTier");
        armXp = tag.getInt("armXp");
        conTier = tag.getInt("conTier");
        conXp = tag.getInt("conXp");
        skyTier = tag.getInt("skyTier");
        obsActive = tag.getBoolean("obsActive");
        armActive = tag.getBoolean("armActive");
    }

    public static PlayerData fromTag(CompoundTag tag) {
        PlayerData data = new PlayerData();
        data.readProgress(tag);
        if (tag.contains("survival")) {
            data.survival = tag.getCompound("survival");
        }

        data.armColor = tag.getInt("armColor");
        data.pvp = !tag.contains("pvp") || tag.getBoolean("pvp");
        data.bounty = Math.max(0L, tag.getLong("bounty"));
        String savedRank = tag.getString("rank");
        data.rank = savedRank.isEmpty() ? "Rookie" : savedRank;

        if (tag.contains("killLog")) {
            CompoundTag killsTag = tag.getCompound("killLog");
            for (String key : killsTag.getAllKeys()) {
                data.killLog.put(key, Math.max(0, killsTag.getInt(key)));
            }
        }
        if (tag.contains("lastKillAt")) {
            CompoundTag lastKillTag = tag.getCompound("lastKillAt");
            for (String key : lastKillTag.getAllKeys()) {
                data.lastKillAt.put(key, Math.max(0L, lastKillTag.getLong(key)));
            }
        }

        data.formId = tag.getString("formId");
        data.formUntil = tag.getLong("formUntil");
        return data;
    }
}

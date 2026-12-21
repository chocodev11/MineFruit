package com.minefruit.fruit;

import net.minecraft.ChatFormatting;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public enum FruitRarity {
    COMMON(38, ChatFormatting.GRAY),
    UNCOMMON(28, ChatFormatting.GREEN),
    RARE(18, ChatFormatting.AQUA),
    LEGENDARY(11, ChatFormatting.LIGHT_PURPLE),
    MYTHICAL(5, ChatFormatting.RED);

    public final int weight;
    public final ChatFormatting color;

    FruitRarity(int weight, ChatFormatting color) {
        this.weight = weight;
        this.color = color;
    }

    public static FruitId pickWeighted(RandomSource random) {
        return pickWeighted(random, false);
    }

    /** Rolls a rarity tier by exact tier weight first, then picks uniformly within that tier. */
    public static FruitId pickWeighted(RandomSource random, boolean rarePlus) {
        Map<FruitRarity, List<FruitId>> byRarity = new EnumMap<>(FruitRarity.class);
        for (FruitId fruit : FruitId.values()) {
            if (rarePlus && fruit.rarity == COMMON) {
                continue;
            }
            byRarity.computeIfAbsent(fruit.rarity, ignored -> new ArrayList<>()).add(fruit);
        }
        if (byRarity.isEmpty()) {
            return FruitId.values()[0];
        }

        int totalWeight = 0;
        for (FruitRarity r : byRarity.keySet()) {
            totalWeight += rarePlus ? rarePlusWeight(r) : r.weight;
        }
        int roll = random.nextInt(totalWeight);
        int acc = 0;
        for (Map.Entry<FruitRarity, List<FruitId>> entry : byRarity.entrySet()) {
            acc += rarePlus ? rarePlusWeight(entry.getKey()) : entry.getKey().weight;
            if (roll < acc) {
                List<FruitId> pool = entry.getValue();
                return pool.get(random.nextInt(pool.size()));
            }
        }
        return FruitId.values()[0];
    }

    private static int rarePlusWeight(FruitRarity rarity) {
        return switch (rarity) {
            case UNCOMMON -> 40;
            case RARE -> 32;
            case LEGENDARY -> 20;
            case MYTHICAL -> 8;
            case COMMON -> 0;
        };
    }
}

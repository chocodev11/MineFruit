package com.minefruit.data;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.minefruit.MineFruit;
import dev.architectury.registry.ReloadListenerRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

public final class DefinitionRegistry {
    private static final Gson GSON = new Gson();
    private static volatile Map<String, FruitDef> fruits = Map.of();
    private static volatile Map<String, StyleDef> styles = Map.of();
    private static volatile Map<String, List<SkillDef>> swords = Map.of();
    private static volatile Map<String, List<SkillDef>> swordClicks = Map.of();
    private static volatile Map<String, SkillDef> moves = Map.of();
    private static volatile Map<String, BossDef> bosses = Map.of();

    private DefinitionRegistry() {
    }

    public static void init() {
        register("fruits", "fruit_definitions", FruitDef::fromJson, m -> fruits = m);
        register("styles", "style_definitions", StyleDef::fromJson, m -> styles = m);
        register("swords", "sword_definitions",
                (id, obj) -> SkillDef.parseSlots(obj.getAsJsonArray("slots")),
                m -> swords = m);
        register("swords", "sword_clicks",
                (id, obj) -> SkillDef.parseSlots(obj.getAsJsonArray("click")),
                m -> swordClicks = m);
        register("moves", "move_definitions", (id, obj) -> SkillDef.fromJson(obj), m -> moves = m);
        register("bosses", "boss_definitions", BossDef::fromJson, m -> bosses = m);
    }

    private static <T> void register(String folder,
                                     String listenerName,
                                     BiFunction<String, JsonObject, T> parser,
                                     java.util.function.Consumer<Map<String, T>> setter) {
        ReloadListenerRegistry.register(
                PackType.SERVER_DATA,
                new SimpleJsonResourceReloadListener(GSON, folder) {
                    @Override
                    protected void apply(Map<ResourceLocation, JsonElement> elements,
                                         ResourceManager resourceManager,
                                         ProfilerFiller profiler) {
                        Map<String, T> loaded = new HashMap<>();
                        for (Map.Entry<ResourceLocation, JsonElement> entry : elements.entrySet()) {
                            if (!MineFruit.MOD_ID.equals(entry.getKey().getNamespace())) {
                                continue;
                            }
                            String id = entry.getKey().getPath();
                            try {
                                loaded.put(id, parser.apply(id, entry.getValue().getAsJsonObject()));
                            } catch (RuntimeException e) {
                                MineFruit.LOGGER.error("Failed to load {} definition '{}'", folder, id, e);
                            }
                        }
                        setter.accept(Collections.unmodifiableMap(loaded));
                        MineFruit.LOGGER.info("Loaded {} {} definitions", loaded.size(), folder);
                    }
                },
                MineFruit.id(listenerName)
        );
    }

    public static FruitDef getFruit(String id) {
        return fruits.get(id);
    }

    public static FruitDef getFruitForForm(String formId) {
        FruitDef direct = fruits.get(formId);
        if (direct != null) {
            return direct;
        }
        for (FruitDef def : fruits.values()) {
            FruitDef.FormSpec form = def.form();
            if (form != null && (formId.equals(form.model()) || (!form.altModel().isEmpty() && formId.equals(form.altModel())))) {
                return def;
            }
        }
        return null;
    }

    public static StyleDef getStyle(String id) {
        return styles.get(id);
    }

    public static List<SkillDef> getSwordSkills(String id) {
        return swords.get(id);
    }

    public static List<SkillDef> getSwordClicks(String id) {
        return swordClicks.getOrDefault(id, List.of());
    }

    /** Looks of dash and skyjump. */
    public static SkillDef getMove(String id) {
        return moves.get(id);
    }

    public static BossDef getBoss(String id) {
        return bosses.get(id);
    }

    public static Map<String, FruitDef> allFruits() {
        return fruits;
    }

    public static Map<String, StyleDef> allStyles() {
        return styles;
    }

    public static Map<String, List<SkillDef>> allSwords() {
        return swords;
    }

    public static Map<String, BossDef> allBosses() {
        return bosses;
    }
}

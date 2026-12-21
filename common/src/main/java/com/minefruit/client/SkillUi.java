package com.minefruit.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.minefruit.MineFruit;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Per-source mastery requirements for the skill list, read from assets/minefruit/skills_ui.json (generated with the skill data). */
public final class SkillUi {
    private static final int[] FALLBACK = {0, 0, 0, 0, 0};
    private static Map<String, int[]> requirements;

    private SkillUi() {
    }

    public static int[] masteryReqs(String sourceId) {
        if (requirements == null) {
            load();
        }
        return requirements.getOrDefault(sourceId, FALLBACK);
    }

    private static void load() {
        requirements = new HashMap<>();
        try (var in = Minecraft.getInstance().getResourceManager().open(MineFruit.id("skills_ui.json"));
             var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                JsonArray arr = entry.getValue().getAsJsonArray();
                int[] reqs = new int[arr.size()];
                for (int i = 0; i < reqs.length; i++) {
                    reqs[i] = arr.get(i).getAsInt();
                }
                requirements.put(entry.getKey(), reqs);
            }
        } catch (IOException | RuntimeException e) {
            MineFruit.LOGGER.warn("Could not read skills_ui.json, skill list shows no mastery requirements", e);
        }
    }
}

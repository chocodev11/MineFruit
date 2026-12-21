package com.minefruit.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record FruitDef(
        String id,
        String passive,
        boolean logia,
        boolean awakenable,
        int awakenCostFragments,
        List<SkillDef> slots,
        Map<Integer, SkillDef> awakenedOverrides,
        Map<Integer, SkillDef> altFormOverrides,
        FormSpec form,
        List<SkillDef> clicks,
        List<SkillDef> formClicks
) {
    public record FormSpec(String model, String altModel, double scale, int durationTicks, double reachBonus) {
    }

    public SkillDef slot(int index, boolean awakened) {
        return slot(index, awakened, false);
    }

    public SkillDef slot(int index, boolean awakened, boolean altForm) {
        if (altForm && altFormOverrides.containsKey(index)) {
            return altFormOverrides.get(index);
        }
        if (awakened && awakenedOverrides.containsKey(index)) {
            return awakenedOverrides.get(index);
        }
        if (index < 0 || index >= slots.size()) {
            return null;
        }
        return slots.get(index);
    }

    private static List<SkillDef> clicks(JsonObject obj, String key) {
        return obj.has(key) ? SkillDef.parseSlots(obj.getAsJsonArray(key)) : List.of();
    }

    public static FruitDef fromJson(String id, JsonObject obj) {
        if (!obj.has("slots") || !obj.get("slots").isJsonArray()) {
            throw new IllegalArgumentException("Fruit '" + id + "' missing 'slots' array");
        }
        List<SkillDef> slots = SkillDef.parseSlots(obj.getAsJsonArray("slots"));
        String passive = obj.has("passive") ? obj.get("passive").getAsString() : "none";
        boolean logia = "logia".equalsIgnoreCase(passive);
        boolean awakenable = obj.has("awakenable") && obj.get("awakenable").getAsBoolean();
        int cost = obj.has("awakenCostFragments") ? obj.get("awakenCostFragments").getAsInt() : 0;

        Map<Integer, SkillDef> overrides = new HashMap<>();
        if (obj.has("awakened") && obj.getAsJsonObject("awakened").has("slotOverrides")) {
            JsonObject ov = obj.getAsJsonObject("awakened").getAsJsonObject("slotOverrides");
            for (Map.Entry<String, JsonElement> e : ov.entrySet()) {
                overrides.put(Integer.parseInt(e.getKey()), SkillDef.fromJson(e.getValue().getAsJsonObject()));
            }
        }

        Map<Integer, SkillDef> altOverrides = new HashMap<>();
        if (obj.has("altFormOverrides") && obj.get("altFormOverrides").isJsonObject()) {
            JsonObject ov = obj.getAsJsonObject("altFormOverrides");
            for (Map.Entry<String, JsonElement> e : ov.entrySet()) {
                altOverrides.put(Integer.parseInt(e.getKey()), SkillDef.fromJson(e.getValue().getAsJsonObject()));
            }
        }

        FormSpec form = null;
        if (obj.has("form") && obj.get("form").isJsonObject()) {
            JsonObject f = obj.getAsJsonObject("form");
            String model = f.has("model") ? f.get("model").getAsString() : id;
            String altModel = f.has("altModel") ? f.get("altModel").getAsString() : "";
            double scale = f.has("scale") ? f.get("scale").getAsDouble() : 1.8;
            int duration = f.has("duration") ? f.get("duration").getAsInt() : 1200;
            double reachBonus = f.has("reachBonus") ? f.get("reachBonus").getAsDouble() : 2.5;
            form = new FormSpec(model, altModel, scale, duration, reachBonus);
        }
        return new FruitDef(id, passive, logia, awakenable, cost, slots, overrides, altOverrides, form, clicks(obj, "click"), clicks(obj, "formClick"));
    }
}

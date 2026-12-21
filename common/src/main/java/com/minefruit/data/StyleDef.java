package com.minefruit.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

public record StyleDef(
        String id,
        List<Prereq> prereqs,
        String scrollItem,
        List<SkillDef> slots,
        double basePunchDamage
) {
    public record Prereq(String style, int mastery) {
    }

    public SkillDef slot(int index) {
        if (index < 0 || index >= slots.size()) {
            return null;
        }
        return slots.get(index);
    }

    public static StyleDef fromJson(String id, JsonObject obj) {
        if (!obj.has("slots") || !obj.get("slots").isJsonArray()) {
            throw new IllegalArgumentException("Style '" + id + "' missing 'slots' array");
        }
        List<Prereq> prereqs = new ArrayList<>();
        if (obj.has("prereqs") && obj.get("prereqs").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("prereqs");
            for (JsonElement el : arr) {
                JsonObject p = el.getAsJsonObject();
                prereqs.add(new Prereq(p.get("style").getAsString(), p.get("mastery").getAsInt()));
            }
        }
        String scrollItem = obj.has("scrollItem") ? obj.get("scrollItem").getAsString() : "";
        List<SkillDef> slots = SkillDef.parseSlots(obj.getAsJsonArray("slots"));
        double punch = obj.has("basePunchDamage") ? obj.get("basePunchDamage").getAsDouble() : 2.0;
        return new StyleDef(id, prereqs, scrollItem, slots, punch);
    }
}

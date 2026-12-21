package com.minefruit.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.minefruit.fx.MeshStep;
import com.minefruit.fx.VfxStep;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record SkillDef(
        String primitive,
        Map<String, Double> params,
        String particle,
        String secondaryParticle,
        String effect,
        String pose,
        int cooldownTicks,
        int masteryReq,
        List<VfxStep> vfx,
        List<MeshStep> mesh
) {
    public double param(String key, double fallback) {
        return params.getOrDefault(key, fallback);
    }

    public int intParam(String key, int fallback) {
        return (int) Math.round(params.getOrDefault(key, (double) fallback));
    }

    /** The same skill cast by a bigger body: the hit and its effect grow together. */
    public SkillDef grown(float f) {
        Map<String, Double> wide = new HashMap<>(params);
        for (String key : List.of("radius", "width", "height")) {
            wide.computeIfPresent(key, (k, v) -> v * f);
        }
        return new SkillDef(primitive, wide, particle, secondaryParticle, effect, pose, cooldownTicks, masteryReq, vfx, mesh.stream().map(m -> m.grown(f)).toList());
    }

    public static SkillDef fromJson(JsonObject obj) {
        if (!obj.has("primitive")) {
            throw new IllegalArgumentException("Skill definition missing 'primitive'");
        }
        String primitive = obj.get("primitive").getAsString();
        Map<String, Double> params = new HashMap<>();
        String particle = "";
        String secondaryParticle = "";
        String effect = "";
        if (obj.has("params") && obj.get("params").isJsonObject()) {
            JsonObject pObj = obj.getAsJsonObject("params");
            for (Map.Entry<String, JsonElement> entry : pObj.entrySet()) {
                JsonElement val = entry.getValue();
                if (val.isJsonPrimitive() && val.getAsJsonPrimitive().isNumber()) {
                    params.put(entry.getKey(), val.getAsDouble());
                } else if (val.isJsonPrimitive() && val.getAsJsonPrimitive().isString()) {
                    switch (entry.getKey()) {
                        case "particle" -> particle = val.getAsString();
                        case "secondaryParticle" -> secondaryParticle = val.getAsString();
                        case "effect" -> effect = val.getAsString();
                        default -> {
                        }
                    }
                }
            }
        }
        String pose = obj.has("pose") ? obj.get("pose").getAsString() : "";
        int cooldown = obj.has("cooldown") ? obj.get("cooldown").getAsInt() : 60;
        int masteryReq = obj.has("masteryReq") ? obj.get("masteryReq").getAsInt() : 0;
        List<VfxStep> vfx = obj.has("vfx") ? VfxStep.parseAll(obj.getAsJsonArray("vfx")) : List.of();
        List<MeshStep> mesh = obj.has("mesh") ? MeshStep.parseAll(obj.getAsJsonArray("mesh")) : List.of();
        return new SkillDef(primitive, params, particle, secondaryParticle, effect, pose, cooldown, masteryReq, vfx, mesh);
    }

    public static List<SkillDef> parseSlots(JsonArray arr) {
        List<SkillDef> slots = new ArrayList<>(arr.size());
        for (JsonElement el : arr) {
            slots.add(fromJson(el.getAsJsonObject()));
        }
        return slots;
    }
}

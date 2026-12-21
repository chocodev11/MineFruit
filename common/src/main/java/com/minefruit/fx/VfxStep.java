package com.minefruit.fx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One visual layer of a skill: a shape of particles emitted at a given moment of the cast. */
public record VfxStep(When when, Kind kind, String particle, String axis, Map<String, Double> num) {
    public enum When { CAST, PATH, TICK, IMPACT }

    public enum Kind { PUFF, RING, SPHERE, COLUMN, HELIX, CONE, LINE, SLASH, STAR, WINGS, RAIN }

    // what the shapes read; the rest only matters to the server
    private static final List<String> KEYS = List.of("n", "r", "spd", "delay", "ang", "len", "h", "tilt", "rays", "up", "y", "spin",
            "turns", "strands", "fill", "fwd");

    public double num(String key, double fallback) {
        return num.getOrDefault(key, fallback);
    }

    public static VfxStep fromJson(JsonObject obj) {
        When when = When.valueOf(obj.get("when").getAsString().toUpperCase(Locale.ROOT));
        Kind kind = Kind.valueOf(obj.get("shape").getAsString().toUpperCase(Locale.ROOT));
        String particle = obj.get("p").getAsString();
        String axis = "";
        Map<String, Double> num = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
            JsonElement v = e.getValue();
            if (!v.isJsonPrimitive()) {
                continue;
            }
            if (v.getAsJsonPrimitive().isNumber()) {
                num.put(e.getKey(), v.getAsDouble());
            } else if (e.getKey().equals("axis")) {
                axis = v.getAsString();
            }
        }
        return new VfxStep(when, kind, particle, axis, num);
    }

    public static List<VfxStep> parseAll(JsonArray arr) {
        List<VfxStep> steps = new ArrayList<>(arr.size());
        for (JsonElement el : arr) {
            steps.add(fromJson(el.getAsJsonObject()));
        }
        return steps;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeByte(kind.ordinal());
        buf.writeUtf(particle);
        buf.writeUtf(axis);
        int mask = 0;
        for (int i = 0; i < KEYS.size(); i++) {
            if (num.containsKey(KEYS.get(i))) {
                mask |= 1 << i;
            }
        }
        buf.writeVarInt(mask);
        for (String key : KEYS) {
            if (num.containsKey(key)) {
                buf.writeFloat(num.get(key).floatValue());
            }
        }
    }

    public static VfxStep read(FriendlyByteBuf buf) {
        Kind kind = Kind.values()[buf.readByte()];
        String particle = buf.readUtf();
        String axis = buf.readUtf();
        int mask = buf.readVarInt();
        Map<String, Double> num = new HashMap<>();
        for (int i = 0; i < KEYS.size(); i++) {
            if ((mask & 1 << i) != 0) {
                num.put(KEYS.get(i), (double) buf.readFloat());
            }
        }
        return new VfxStep(When.CAST, kind, particle, axis, num);
    }
}

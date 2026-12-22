package com.minefruit.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The boss lives in a vanilla structure and, if it has one, in the hall of its own arena. */
public record BossDef(
        String id,
        String structure,
        @Nullable String arena,
        double health,
        double armor,
        double damage,
        double speed,
        double scale,
        String nav,
        List<Move> moves,
        String lootTable,
        int xp,
        long bounty,
        int respawnTicks,
        @Nullable Ruin ruin
) {
    /**
     * One attack: an animation and the skills it sets off on the way. The boss follows its target until the turn tick and then
     * strikes where the target stood. Opener moves are played once, as soon as the health is low enough, and start the second phase.
     */
    public record Move(String id, double min, double max, double hpBelow, int weight, int cooldown, int length, int turn, boolean opener, List<Hit> hits) {
    }

    public record Hit(int tick, SkillDef skill) {
    }

    /**
     * How the hall breaks. Open: the boss leaves only the floor of it, otherwise the ceiling caves in. The floor is the height of its blocks in
     * the template; a part that stays is a box (x, y, z twice) or a ball (x, y, z, radius); fall is the hit and the look of what comes down.
     */
    public record Ruin(boolean open, int floor, List<int[]> stay, SkillDef fall) {
    }

    public static BossDef fromJson(String id, JsonObject obj) {
        String structure = obj.get("structure").getAsString();
        String arena = obj.has("arena") ? obj.get("arena").getAsString() : null;
        double health = obj.get("health").getAsDouble();
        double armor = obj.has("armor") ? obj.get("armor").getAsDouble() : 0.0;
        double damage = obj.get("damage").getAsDouble();
        double speed = obj.has("speed") ? obj.get("speed").getAsDouble() : 0.3;
        double scale = obj.has("scale") ? obj.get("scale").getAsDouble() : 1.0;
        String nav = obj.has("nav") ? obj.get("nav").getAsString() : "ground";
        String lootTable = obj.get("lootTable").getAsString();
        int xp = obj.has("xp") ? obj.get("xp").getAsInt() : 100;
        long bounty = obj.has("bounty") ? obj.get("bounty").getAsLong() : 500L;
        int respawnTicks = obj.has("respawnTicks") ? obj.get("respawnTicks").getAsInt() : 72000;

        List<Move> moves = new ArrayList<>();
        for (JsonElement el : obj.getAsJsonArray("moves")) {
            JsonObject mo = el.getAsJsonObject();
            List<Hit> hits = new ArrayList<>();
            for (JsonElement hit : mo.getAsJsonArray("hits")) {
                JsonObject ho = hit.getAsJsonObject();
                hits.add(new Hit(ho.get("t").getAsInt(), SkillDef.fromJson(ho.getAsJsonObject("skill"))));
            }
            moves.add(new Move(
                    mo.get("id").getAsString(),
                    mo.has("min") ? mo.get("min").getAsDouble() : 0.0,
                    mo.get("max").getAsDouble(),
                    mo.has("hpBelow") ? mo.get("hpBelow").getAsDouble() : 1.0,
                    mo.has("weight") ? mo.get("weight").getAsInt() : 1,
                    mo.get("cooldown").getAsInt(),
                    mo.get("length").getAsInt(),
                    mo.get("turn").getAsInt(),
                    mo.has("opener"),
                    hits));
        }
        return new BossDef(id, structure, arena, health, armor, damage, speed, scale, nav, moves, lootTable, xp, bounty, respawnTicks,
                obj.has("ruin") ? ruin(obj.getAsJsonObject("ruin")) : null);
    }

    private static Ruin ruin(JsonObject obj) {
        List<int[]> stay = new ArrayList<>();
        for (JsonElement el : obj.getAsJsonArray("stay")) {
            stay.add(el.getAsJsonArray().asList().stream().mapToInt(JsonElement::getAsInt).toArray());
        }
        return new Ruin(obj.has("open"), obj.get("floor").getAsInt(), stay, SkillDef.fromJson(obj.getAsJsonObject("fall")));
    }
}

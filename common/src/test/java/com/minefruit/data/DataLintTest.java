package com.minefruit.data;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.minefruit.skill.SkillPrimitives;
import com.minefruit.spawn.FruitLootInjector;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataLintTest {
    private static final Gson GSON = new Gson();
    private static final Path DATA_DIR = Path.of("src/main/resources/data/minefruit");
    private static final Path ASSETS_DIR = Path.of("src/main/resources/assets/minefruit");

    @Test
    void validatesAllGeneratedDataAndRigs() throws IOException {
        assertEquals(41, lintSkillsDir(DATA_DIR.resolve("fruits"), "fruit", 5));
        assertEquals(12, lintSkillsDir(DATA_DIR.resolve("styles"), "style", 5));
        assertEquals(12, lintSkillsDir(DATA_DIR.resolve("swords"), "sword", 2));
        assertEquals(12, countJsonFiles(DATA_DIR.resolve("weapon_attributes")));
        assertEquals(41 + 12 + 11 - 1, lintClicks());
        assertEquals(11, lintBosses(DATA_DIR.resolve("bosses")));
        assertEquals(11, countJsonFiles(DATA_DIR.resolve("loot_table/bosses")));
        for (String chest : FruitLootInjector.CHESTS) {
            assertTrue(Files.exists(DATA_DIR.resolve("loot_table/chests/" + chest + ".json")), "no loot for chest " + chest);
        }
        assertEquals(11, countJsonFiles(ASSETS_DIR.resolve("geo/boss")));
        assertEquals(11, countJsonFiles(ASSETS_DIR.resolve("geo/form")));

        JsonObject dragonObj = GSON.fromJson(Files.readString(DATA_DIR.resolve("fruits/dragon.json"), StandardCharsets.UTF_8), JsonObject.class);
        FruitDef dragon = FruitDef.fromJson("dragon", dragonObj);
        assertEquals("dragon_east", dragon.form().altModel());
        assertTrue(!dragon.altFormOverrides().isEmpty(), "dragon missing altFormOverrides");
    }

    private int countJsonFiles(Path dir) throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return (int) s.filter(p -> p.toString().endsWith(".json")).count();
        }
    }

    private int lintSkillsDir(Path dir, String kind, int minSlots) throws IOException {
        int count = 0;
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String name = file.getFileName().toString().replace(".json", "");
                JsonObject obj = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), JsonObject.class);
                List<SkillDef> slots = switch (kind) {
                    case "fruit" -> FruitDef.fromJson(name, obj).slots();
                    case "style" -> StyleDef.fromJson(name, obj).slots();
                    default -> SkillDef.parseSlots(obj.getAsJsonArray("slots"));
                };
                assertTrue(slots.size() >= minSlots, file + " fewer slots than " + minSlots);
                int prevMastery = -1;
                for (int i = 0; i < slots.size(); i++) {
                    SkillDef slot = slots.get(i);
                    assertTrue(SkillPrimitives.exists(slot.primitive()), file + " unknown primitive: " + slot.primitive());
                    assertTrue(slot.cooldownTicks() >= 0, file + " negative cooldown");
                    assertTrue(slot.masteryReq() >= 0, file + " negative masteryReq");
                    if (i < 4) {
                        assertTrue(slot.masteryReq() >= prevMastery, file + " slot " + i + " mastery not ascending");
                        prevMastery = slot.masteryReq();
                    }
                }
                count++;
            }
        }
        return count;
    }

    /** Every combo of the client list must match the server data, and every stroke needs an animation. */
    private int lintClicks() throws IOException {
        JsonObject combos = GSON.fromJson(Files.readString(ASSETS_DIR.resolve("clicks.json"), StandardCharsets.UTF_8), JsonObject.class);
        JsonObject swings = GSON.fromJson(Files.readString(ASSETS_DIR.resolve("swings.json"), StandardCharsets.UTF_8), JsonObject.class);
        for (String id : combos.keySet()) {
            boolean form = id.endsWith("#form");
            String name = id.replace("#form", "");
            boolean sword = Files.exists(DATA_DIR.resolve("swords/" + name + ".json"));
            JsonObject obj = GSON.fromJson(Files.readString(DATA_DIR.resolve((sword ? "swords/" : "fruits/") + name + ".json"), StandardCharsets.UTF_8), JsonObject.class);
            FruitDef fruit = sword ? null : FruitDef.fromJson(name, obj);
            List<SkillDef> clicks = sword ? SkillDef.parseSlots(obj.getAsJsonArray("click")) : form ? fruit.formClicks() : fruit.clicks();
            assertEquals(combos.getAsJsonArray(id).size(), clicks.size(), id + " combo length differs");
            for (int i = 0; i < clicks.size(); i++) {
                SkillDef click = clicks.get(i);
                assertTrue(SkillPrimitives.exists(click.primitive()), id + " unknown primitive: " + click.primitive());
                assertEquals(combos.getAsJsonArray(id).get(i).getAsJsonArray().get(0).getAsString(), click.pose(), id + " stroke differs");
                assertEquals(combos.getAsJsonArray(id).get(i).getAsJsonArray().get(1).getAsInt(), click.cooldownTicks(), id + " length differs");
                assertTrue(form ? click.pose().equals("click_" + i) : swings.has(click.pose()), id + " has no animation " + click.pose());
            }
        }
        return combos.size();
    }

    private int lintBosses(Path dir) throws IOException {
        int count = 0;
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String name = file.getFileName().toString().replace(".json", "");
                JsonObject obj = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), JsonObject.class);
                BossDef def = BossDef.fromJson(name, obj);
                assertTrue(def.health() > 0 && def.damage() > 0 && !def.structure().isEmpty());
                assertEquals(obj.has("ruin") ? 2 : 1, def.moves().stream().filter(BossDef.Move::opener).count(), file + " has the wrong number of openers");
                assertTrue(def.moves().stream().anyMatch(m -> m.min() == 0.0 && !m.opener()), file + " has no move at close range");
                for (BossDef.Move move : def.moves()) {
                    for (BossDef.Hit hit : move.hits()) {
                        String primitive = hit.skill().primitive();
                        assertTrue(primitive.equals("telegraph") || primitive.equals("ruin") || SkillPrimitives.exists(primitive), file + " unknown boss primitive: " + primitive);
                        assertTrue(hit.tick() >= 0 && hit.tick() <= move.length(), file + " hit outside of " + move.id());
                    }
                }
                count++;
            }
        }
        return count;
    }
}

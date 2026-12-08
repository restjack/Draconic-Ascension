package dev.restjack.draconicascension.chaoscrop;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** The Chaos Crux and Chaos Planter Feeder keep their stored OP when broken (a missing loot function only shows in game). */
class ChaosCropFilesTest {
    private static String read(String path) throws Exception {
        try (InputStream in = ChaosCropFilesTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "missing " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void lootTablesCopyStoredOp() throws Exception {
        for (String id : new String[]{"chaos_crux", "chaos_feeder"}) {
            String loot = read("data/draconicascension/loot_table/blocks/" + id + ".json");
            assertTrue(loot.contains("\"minecraft:copy_components\"") && loot.contains("\"draconicascension:chaos_crop_data\"")
                    && loot.contains("\"source\": \"block_entity\""), "loot table of " + id + " copies the stored OP");
        }
        assertTrue(read("assets/draconicascension/lang/en_us.json").contains("\"tooltip.draconicascension.chaos_crop.stored\""));
    }

    /** H1: in the repo, only the listed DA recipes make Chaos Essence, and the filter keeps every one of ours. */
    @Test
    void onlyOurListedRecipesMakeChaosEssence() throws Exception {
        Set<String> allowed = Set.of("draconicascension:chaos_crop/planter_chaos_seeds");
        Path data = Path.of("src/main/resources/data");
        List<String> makers = new ArrayList<>(), dropped = new ArrayList<>();
        try (Stream<Path> files = Files.walk(data)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                Path rel = data.relativize(p);
                if (rel.getNameCount() < 3 || !rel.getName(1).toString().equals("recipe")) continue;
                String path = rel.subpath(2, rel.getNameCount()).toString().replace('\\', '/');
                String id = rel.getName(0) + ":" + path.substring(0, path.length() - ".json".length());
                JsonElement json = JsonParser.parseString(Files.readString(p));
                String type = json.getAsJsonObject().has("type") ? json.getAsJsonObject().get("type").getAsString() : "";
                if (ChaosRecipeFilter.outputs(json, ChaosRecipeFilter.ESSENCE, false)) makers.add(id);
                if (ChaosRecipeFilter.shouldRemove(id, type, json)) dropped.add(id);
            }
        }
        assertEquals(allowed, Set.copyOf(makers), "recipes that output Chaos Essence");
        assertTrue(dropped.isEmpty(), "the filter would drop our own recipes: " + dropped);
    }
}

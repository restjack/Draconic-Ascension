package dev.restjack.draconicascension.chaoscrop;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** The Chaos Crux and Chaos Feeder keep their stored OP when broken (a missing loot function only shows in game). */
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
}

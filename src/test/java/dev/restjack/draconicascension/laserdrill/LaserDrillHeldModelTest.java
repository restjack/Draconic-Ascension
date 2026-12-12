package dev.restjack.draconicascension.laserdrill;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #411: every held drill model keeps its hand-set "display" block (how the shaft sits in first person).
 * tools/make_laser_drill.py used to drop it; now it keeps it (and its --self-test checks the same thing).
 */
class LaserDrillHeldModelTest {
    private static final String[] DRILLS = {"drake", "wyvern", "draconic", "chaotic", "creative"};

    private static JsonObject read(String path) throws Exception {
        try (InputStream in = LaserDrillHeldModelTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "missing " + path);
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void everyHeldModelHasItsDisplayBlock() throws Exception {
        JsonObject chaotic = read("assets/draconicascension/models/item/chaotic_laser_drill_held.json").getAsJsonObject("display");
        for (String tier : DRILLS) {
            String id = tier + "_laser_drill_held";
            JsonObject model = read("assets/draconicascension/models/item/" + id + ".json");
            assertTrue(model.has("display"), id + " lost its display block");
            JsonObject display = model.getAsJsonObject("display");
            assertTrue(display.has("firstperson_righthand") && display.has("firstperson_lefthand"), id + " first person display");
            assertEquals("draconicascension:item/" + tier + "_laser_drill_shaft",
                    model.getAsJsonObject("textures").get("layer0").getAsString(), id + " shaft texture");
            if (tier.equals("creative")) {
                assertEquals(chaotic, display, "the Creative drill's display is the Chaotic one's");
            }
        }
    }
}

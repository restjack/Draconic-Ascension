package dev.restjack.draconicascension.pedestal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The pedestal's and the tablet's guide pages show all four tiers in both formats, and the Patchouli fusion pages match
 * the recipe files (a stale page only shows in game).
 */
class PedestalFilesTest {
    private static final String[] KINDS = {"pedestal", "tablet"};

    private static String read(String path) throws Exception {
        try (InputStream in = PedestalFilesTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "missing " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static JsonObject json(String path) throws Exception {
        return JsonParser.parseString(read(path)).getAsJsonObject();
    }

    @Test
    void bothGuidesShowEveryTier() throws Exception {
        for (String kind : KINDS) {
            String md = read("assets/draconicevolution/guides/draconicevolution/guide/equipment/dislocator_" + kind + ".md");
            JsonArray pages = json("assets/draconicevolution/patchouli_books/guide/en_us/entries/equipment/dislocator_" + kind + ".json")
                    .getAsJsonArray("pages");
            for (String tier : PedestalLogic.TIER_NAMES) {
                String id = "draconicascension:" + tier + "_dislocator_" + kind;
                assertTrue(md.contains(id), "GuideME " + kind + " page shows " + id);
                boolean shown = false;
                for (JsonElement e : pages) {
                    JsonObject p = e.getAsJsonObject();
                    String type = p.get("type").getAsString();
                    if (type.equals("patchouli:crafting") && p.get("recipe").getAsString().equals("draconicascension:" + kind + "/" + tier + "_dislocator_" + kind))
                        shown = true;
                    if (type.equals("draconicevolution:fusion") && p.get("result").getAsString().equals(id)) shown = true;
                }
                assertTrue(shown, "Patchouli " + kind + " page shows " + id);
            }
            assertFalse(pages.toString().contains("see JEI"), kind + ": the fusion tiers are in the book now");
        }
    }

    @Test
    void fusionPagesMatchTheRecipes() throws Exception {
        for (String kind : KINDS) {
            JsonArray pages = json("assets/draconicevolution/patchouli_books/guide/en_us/entries/equipment/dislocator_" + kind + ".json")
                    .getAsJsonArray("pages");
            int fusion = 0;
            for (JsonElement e : pages) {
                JsonObject p = e.getAsJsonObject();
                if (!p.get("type").getAsString().equals("draconicevolution:fusion")) continue;
                fusion++;
                String result = p.get("result").getAsString();
                JsonObject r = json("data/draconicascension/recipe/" + kind + "/" + result.substring(result.indexOf(':') + 1) + ".json");
                assertEquals(r.get("catalyst").getAsString(), p.get("catalyst").getAsString(), result + " catalyst");
                List<String> want = new ArrayList<>(), got = new ArrayList<>();
                for (JsonElement i : r.getAsJsonArray("ingredients")) want.add(i.getAsJsonObject().get("ingredient").getAsString());
                for (int i = 0; i < 12; i++) if (p.has("has_i" + i) && p.get("has_i" + i).getAsBoolean()) got.add(p.get("i" + i).getAsString());
                assertEquals(want, got, result + " ingredients");
                long op = r.get("totalEnergy").getAsLong();
                String tier = r.get("techLevel").getAsString();
                String info = p.get("info").getAsString();
                assertTrue(info.startsWith(Character.toUpperCase(tier.charAt(0)) + tier.substring(1) + " injectors"), result + " injector tier: " + info);
                assertTrue(info.contains(String.format(java.util.Locale.ROOT, "%,dM OP", op / 1_000_000)), result + " OP: " + info);
            }
            assertEquals(3, fusion, kind + ": a fusion page for Wyvern, Draconic and Chaotic");
        }
    }
}

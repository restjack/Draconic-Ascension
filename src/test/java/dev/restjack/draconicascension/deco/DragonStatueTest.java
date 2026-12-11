package dev.restjack.draconicascension.deco;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Issue #372: the Dragon Busts and Dragon Heads. Their hit boxes turn with the facing and stay inside the block, a new
 * one faces the right way, a statue on a Trophy Pedestal sits and faces the player who put it there (an old pedestal
 * save loads facing north), and the files tools/make_deco_statues.py writes: four facings, glowing eyes, own textures,
 * horns that grow with the tier, the recipes behind the decorative switch.
 */
class DragonStatueTest {
    private static final Path RES = Path.of("src/main/resources");
    private static final Path ASSETS = RES.resolve("assets/draconicascension");
    private static final Path RECIPES = RES.resolve("data/draconicascension/recipe/deco");
    /** 2D data values: 0 south, 1 west, 2 north, 3 east. */
    private static final int SOUTH = 0, WEST = 1, NORTH = 2, EAST = 3;

    @Test
    void boxesTurnWithTheFacing() {
        for (boolean wall : new boolean[] {false, true}) {
            double[][] north = DragonStatueRules.boxes(wall, NORTH);
            assertArrayEquals(wall ? DragonStatueRules.HEAD : DragonStatueRules.BUST, north, "north is the model as built");
            for (int f = 0; f < 4; f++)
                for (double[] b : DragonStatueRules.boxes(wall, f)) {
                    for (int k = 0; k < 6; k++) assertTrue(b[k] >= 0 && b[k] <= 16, "inside the block: " + java.util.Arrays.toString(b));
                    assertTrue(b[0] < b[3] && b[1] < b[4] && b[2] < b[5], "a real box");
                }
        }
        // the wall head's plaque is on the south side when it faces north, and against the wall it hangs on otherwise
        assertEquals(16, DragonStatueRules.boxes(true, NORTH)[0][5], "facing north: plaque at the south edge");
        assertEquals(0, DragonStatueRules.boxes(true, SOUTH)[0][2], "facing south: plaque at the north edge");
        assertEquals(0, DragonStatueRules.boxes(true, EAST)[0][0], "facing east: plaque at the west edge");
        assertEquals(16, DragonStatueRules.boxes(true, WEST)[0][3], "facing west: plaque at the east edge");
        // the bust's snout reaches the side it faces
        assertEquals(15.5, DragonStatueRules.boxes(false, EAST)[2][3], 1e-9, "facing east: the snout reaches x 15.5");
        assertEquals(15.5, DragonStatueRules.boxes(false, SOUTH)[2][5], 1e-9, "facing south: the snout reaches z 15.5");
    }

    @Test
    void fourTurnsComeBack() {
        double[] b = {1, 2, 3, 7, 8, 9};
        double[] t = b;
        for (int i = 0; i < 4; i++) t = DragonStatueRules.turnClockwise(t);
        assertArrayEquals(b, t);
        assertArrayEquals(new double[] {7, 2, 1, 13, 8, 7}, DragonStatueRules.turnClockwise(b), "north side goes east");
    }

    @Test
    void placing() {
        assertEquals(EAST, DragonStatueRules.placeFacing(true, EAST, WEST), "a head on the east side of a block faces east");
        assertEquals(NORTH, DragonStatueRules.placeFacing(true, NORTH, NORTH), "whichever way the player looks");
        assertEquals(SOUTH, DragonStatueRules.placeFacing(true, -1, NORTH), "a head on the floor looks back at the player");
        for (int f = 0; f < 4; f++) {
            assertEquals((f + 2) % 4, DragonStatueRules.placeFacing(false, f, f), "a bust always looks back at the player");
            assertEquals((f + 2) % 4, DragonStatueRules.placeFacing(false, -1, f));
        }
    }

    @Test
    void seatedOnThePedestal() {
        assertTrue(TrophyPedestalRules.seats(true));
        assertFalse(TrophyPedestalRules.seats(false), "every other item floats as before");
        assertEquals(NORTH, TrophyPedestalRules.faceOf(null), "old pedestal save: north");
        assertEquals(NORTH, TrophyPedestalRules.faceOf(7), "a bad value: north");
        assertEquals(WEST, TrophyPedestalRules.faceOf(WEST));
        assertEquals(SOUTH, TrophyPedestalRules.faceFor(NORTH), "put by a player looking north: faces south, at them");
        assertEquals(EAST, TrophyPedestalRules.faceFor(WEST));
        assertEquals(0, TrophyPedestalRules.seatYaw(NORTH), 1e-6, "the model already faces north");
        assertEquals(90, TrophyPedestalRules.seatYaw(WEST), 1e-6, "counter-clockwise from above: north to west");
        assertEquals(180, TrophyPedestalRules.seatYaw(SOUTH), 1e-6);
        assertEquals(270, TrophyPedestalRules.seatYaw(EAST), 1e-6);
        assertEquals(15F / 16F, TrophyPedestalRules.PLATE_TOP, 1e-6, "the pedestal model's top plate ends at 15 px");
        assertTrue(TrophyPedestalRules.SEAT_SCALE > 0.5F && TrophyPedestalRules.SEAT_SCALE <= 1F);
    }

    private static JsonObject json(Path p) throws IOException {
        assertTrue(Files.exists(p), "missing " + p);
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    @Test
    void filesForEveryTier() throws IOException {
        Map<String, Integer> turn = Map.of("north", 0, "east", 90, "south", 180, "west", 270);
        int lastHorns = 0;
        for (String t : DecoIds.TIERS) {
            int horns = 0;
            for (String kind : List.of("bust", "head")) {
                String id = DecoIds.ids(t).get(kind), model = "draconicascension:block/deco/" + id;
                assertEquals(t + "_dragon_" + kind, id);
                JsonObject variants = json(ASSETS.resolve("blockstates/" + id + ".json")).getAsJsonObject("variants");
                assertEquals(8, variants.size(), id + ": four facings, jaw shut and open (#377)");
                turn.forEach((f, y) -> {
                    for (String open : List.of("false", "true")) {
                        JsonObject v = variants.getAsJsonObject("facing=" + f + ",open=" + open);
                        assertEquals(open.equals("true") ? model + "_open" : model, v.get("model").getAsString(), id + " " + f + " " + open);
                        assertEquals((int) y, v.has("y") ? v.get("y").getAsInt() : 0, id + " " + f);
                    }
                });
                JsonObject itemModel = json(ASSETS.resolve("items/" + id + ".json")).getAsJsonObject("model");
                assertEquals(model, itemModel.getAsJsonObject("fallback").get("model").getAsString(), id + " item: shut");
                assertEquals("open", itemModel.get("block_state_property").getAsString(), id + " item: open on the pedestal (#377)");
                assertTrue(itemModel.toString().contains(model + "_open\""), id + " item: the open model");
                assertOpenJaw(id, json(ASSETS.resolve("models/block/deco/" + id + ".json")), json(ASSETS.resolve("models/block/deco/" + id + "_open.json")));
                JsonObject m = json(ASSETS.resolve("models/block/deco/" + id + ".json"));
                JsonObject tex = m.getAsJsonObject("textures");
                for (var e : tex.entrySet()) {
                    String ref = e.getValue().getAsString();
                    assertTrue(ref.startsWith("draconicascension:block/deco/"), id + ": DA's own art only, " + ref);
                    assertTrue(Files.exists(ASSETS.resolve("textures/" + ref.substring("draconicascension:".length()) + ".png")), ref);
                }
                assertEquals("draconicascension:block/deco/dragon_eye_" + t, tex.get("eye").getAsString());
                JsonArray els = m.getAsJsonArray("elements");
                int eyes = 0, hornEls = 0;
                for (JsonElement el : els) {
                    JsonObject e = el.getAsJsonObject();
                    String faces = e.getAsJsonObject("faces").toString();
                    if (faces.contains("\"#eye\"")) {
                        eyes++;
                        assertEquals(15, e.get("light_emission").getAsInt(), id + ": the eyes glow");
                    }
                    if (faces.contains("\"#horn\"")) hornEls++;
                }
                assertEquals(2, eyes, id + ": two eyes");
                if (kind.equals("bust")) horns = hornEls;
                else assertEquals(horns, hornEls, id + ": the head has the bust's horns");
            }
            assertTrue(horns > lastHorns, t + ": the horns grow with the tier (" + horns + " horn parts)");
            lastHorns = horns;
            JsonObject head = json(RECIPES.resolve(t + "_dragon_head.json")), bust = json(RECIPES.resolve(t + "_dragon_bust.json"));
            assertEquals("minecraft:bone_block", head.getAsJsonObject("key").get("B").getAsString());
            assertEquals("draconicascension:" + t + "_dragon_head", bust.getAsJsonObject("key").get("H").getAsString(), "a bust is a head on a plinth");
            for (JsonObject r : List.of(head, bust)) assertTrue(r.toString().contains("\"key\":\"decorative\""), "behind the decorative switch");
        }
    }

    /**
     * #377: the open model is the shut one with only the lower jaw turned down about the x axis (snout to the north:
     * a negative angle drops its front), everything else the same.
     */
    private static void assertOpenJaw(String id, JsonObject shut, JsonObject open) {
        assertEquals(shut.get("textures"), open.get("textures"), id + ": same textures");
        JsonArray a = shut.getAsJsonArray("elements"), b = open.getAsJsonArray("elements");
        assertEquals(a.size(), b.size(), id + ": same parts");
        int moved = 0;
        for (int i = 0; i < a.size(); i++) {
            if (a.get(i).equals(b.get(i))) continue;
            moved++;
            JsonObject jaw = b.get(i).getAsJsonObject();
            assertEquals(a.get(i).getAsJsonObject().get("from"), jaw.get("from"), id + ": the jaw keeps its box");
            JsonObject rot = jaw.getAsJsonObject("rotation");
            assertEquals("x", rot.get("axis").getAsString(), id + ": the jaw turns about x");
            assertTrue(rot.get("angle").getAsDouble() < 0, id + ": the jaw's front drops");
            assertTrue(jaw.getAsJsonObject("faces").has("up"), id + ": the inside of the mouth shows");
        }
        assertEquals(1, moved, id + ": only the jaw moves");
    }

    @Test
    void jawRules() {
        assertTrue(DragonStatueRules.openOnSignal(true), "a new signal opens the jaw at once");
        assertFalse(DragonStatueRules.openOnSignal(false), "no signal: shut");
        assertTrue(DragonStatueRules.nextOpen(true, false));
        assertFalse(DragonStatueRules.nextOpen(true, true), "powered: it swaps");
        assertFalse(DragonStatueRules.nextOpen(false, true));
        assertFalse(DragonStatueRules.nextOpen(false, false), "unpowered: always shut");
        int n = DragonStatueRules.JAW_TICKS;
        assertTrue(DragonStatueRules.jawOpenAt(0) && DragonStatueRules.jawOpenAt(n - 1), "on a pedestal: open for JAW_TICKS");
        assertFalse(DragonStatueRules.jawOpenAt(n) || DragonStatueRules.jawOpenAt(2L * n - 1), "then shut as long");
        assertTrue(DragonStatueRules.jawOpenAt(2L * n), "and open again");
        assertTrue(DragonStatueRules.GROWL_VOLUME > 0 && DragonStatueRules.GROWL_VOLUME <= 0.5F, "the growl is quiet");
    }

    /** #381: the JEI pages, the tooltip and the guide say a redstone signal moves the jaw (#377). */
    @Test
    void textNamesTheRedstoneJaw() throws IOException {
        JsonObject lang = json(ASSETS.resolve("lang/en_us.json"));
        for (String k : List.of("jei.draconicascension.info.dragon_bust", "jei.draconicascension.info.dragon_head")) {
            String t = lang.get(k).getAsString();
            assertTrue(t.contains("redstone signal") && t.contains("jaw"), k + ": names the redstone jaw");
            assertTrue(t.contains("Statue growl"), k + ": names the option that mutes the growl");
        }
        String tip = lang.get("tooltip.draconicascension.deco.statue").getAsString();
        assertTrue(tip.contains("redstone signal") && tip.contains("jaw"), "the tooltip names the redstone jaw");
        String guide = Files.readString(RES.resolve("assets/draconicevolution/guides/draconicevolution/guide/machines/decorative_blocks.md"));
        String part = guide.substring(guide.indexOf("## Dragon busts and heads"));
        assertTrue(part.contains("redstone signal") && part.contains("jaw") && part.contains("Statue growl"), "the guide names the redstone jaw");
    }
}

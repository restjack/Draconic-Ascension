package dev.restjack.draconicascension.deco;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Issue #67: every decorative block id (DecoIds, the same list tools/make_deco_blocks.py writes) has its blockstate,
 * item definition, loot table, name, pickaxe tag and recipe; every model and texture they name exists.
 */
class DecoFilesTest {
    private static final Path RES = Path.of("src/main/resources");
    private static final Path ASSETS = RES.resolve("assets/draconicascension");
    private static final Path DATA = RES.resolve("data");
    private static final Pattern REF = Pattern.compile("\"draconicascension:(block/[a-z0-9_/]+)\"");

    private static List<String> ids() {
        List<String> out = new ArrayList<>();
        for (String t : DecoIds.TIERS) out.addAll(DecoIds.ids(t).values());
        out.addAll(DecoIds.rainbowIds().values());
        return out;
    }

    private static String read(Path p) throws IOException {
        assertTrue(Files.exists(p), "missing " + RES.relativize(p));
        return Files.readString(p);
    }

    @Test
    void twentyThreeBlocksPerTier() {
        assertEquals(94, ids().size(), "23 per tier (#298: the door, #349: the trapdoor) and the two rainbow lights");
        assertEquals(94, new HashSet<>(ids()).size(), "duplicate ids");
    }

    @Test
    void everyBlockHasItsFiles() throws IOException {
        String lang = read(ASSETS.resolve("lang/en_us.json"));
        String pickaxe = read(DATA.resolve("minecraft/tags/block/mineable/pickaxe.json"));
        Set<String> recipeResults = new HashSet<>();
        try (Stream<Path> files = Files.walk(DATA.resolve("draconicascension/recipe/deco"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                JsonObject r = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
                recipeResults.add(r.getAsJsonObject("result").get("id").getAsString());
            }
        }
        for (String id : ids()) {
            read(ASSETS.resolve("blockstates/" + id + ".json"));
            read(ASSETS.resolve("items/" + id + ".json"));
            read(DATA.resolve("draconicascension/loot_table/blocks/" + id + ".json"));
            assertTrue(lang.contains("\"block.draconicascension." + id + "\""), id + " name");
            assertTrue(pickaxe.contains("\"draconicascension:" + id + "\""), id + " pickaxe tag");
            if (dev.restjack.draconicascension.Migrations.hidden(id))
                assertFalse(recipeResults.contains("draconicascension:" + id), id + " is hidden (#129): no recipe makes it");
            else assertTrue(recipeResults.contains("draconicascension:" + id), id + " has no recipe");
        }
    }

    @Test
    void shapeTagsListTheirBlocks() throws IOException {
        for (String t : DecoIds.TIERS) {
            var id = DecoIds.ids(t);
            assertTrue(read(DATA.resolve("minecraft/tags/block/walls.json")).contains(id.get("wall")));
            assertTrue(read(DATA.resolve("minecraft/tags/block/fences.json")).contains(id.get("fence")));
            assertTrue(read(DATA.resolve("minecraft/tags/block/fence_gates.json")).contains(id.get("gate")));
            assertTrue(read(DATA.resolve("minecraft/tags/block/doors.json")).contains(id.get("door")), id.get("door"));
            assertTrue(read(DATA.resolve("minecraft/tags/item/doors.json")).contains(id.get("door")), id.get("door"));
            assertTrue(read(DATA.resolve("minecraft/tags/block/trapdoors.json")).contains(id.get("trapdoor")), id.get("trapdoor"));
            assertTrue(read(DATA.resolve("minecraft/tags/item/trapdoors.json")).contains(id.get("trapdoor")), id.get("trapdoor"));
            for (String k : List.of("polished_stairs", "brick_stairs", "tile_stairs"))
                assertTrue(read(DATA.resolve("minecraft/tags/block/stairs.json")).contains(id.get(k)), id.get(k));
            for (String k : List.of("polished_slab", "brick_slab", "tile_slab")) {
                assertTrue(read(DATA.resolve("minecraft/tags/block/slabs.json")).contains(id.get(k)), id.get(k));
                assertTrue(read(DATA.resolve("draconicascension/loot_table/blocks/" + id.get(k) + ".json")).contains("\"double\""),
                        id.get(k) + ": a double slab drops two");
            }
        }
    }

    /** Every model a blockstate or item names exists, and every texture a model names exists. */
    @Test
    void everyReferenceResolves() throws IOException {
        List<String> missing = new ArrayList<>();
        Set<String> models = new HashSet<>();
        for (String id : ids()) {
            for (Path p : List.of(ASSETS.resolve("blockstates/" + id + ".json"), ASSETS.resolve("items/" + id + ".json"))) {
                Matcher m = REF.matcher(read(p));
                while (m.find()) models.add(m.group(1));
            }
        }
        for (String model : models) {
            Path p = ASSETS.resolve("models/" + model + ".json");
            if (!Files.exists(p)) {
                missing.add("model " + model);
                continue;
            }
            JsonObject json = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
            for (var e : json.getAsJsonObject("textures").entrySet()) {
                String v = e.getValue().getAsString();
                if (v.startsWith("#")) continue;
                assertTrue(v.startsWith("draconicascension:block/deco/"), model + ": " + v);
                if (!Files.exists(ASSETS.resolve("textures/" + v.substring("draconicascension:".length()) + ".png"))) missing.add(model + " -> " + v);
            }
        }
        assertTrue(missing.isEmpty(), "missing:\n" + String.join("\n", missing));
    }

    /** The rainbow light's colour fades: its crystal textures are animated, interpolated between frames. */
    @Test
    void rainbowTexturesFade() throws IOException {
        for (String name : List.of("crystal", "crystal_top", "accent", "plinth"))
            for (String state : List.of("", "_off")) {
                Path png = ASSETS.resolve("textures/block/deco/light/" + name + "_rainbow" + state + ".png");
                assertTrue(Files.exists(png), "missing " + png);
                JsonObject anim = JsonParser.parseString(read(Path.of(png + ".mcmeta"))).getAsJsonObject().getAsJsonObject("animation");
                assertTrue(anim.get("interpolate").getAsBoolean(), png + " fades");
            }
    }

    /**
     * #298: every Crystal Door state (facing, half, hinge, open, powered) has a look: the half's own model, the handle
     * side (a / b) as vanilla's door UVs; only the lower half drops (one door); the recipe makes 3.
     */
    /**
     * #349: every Crystal Trapdoor state (facing, half, open) has a look: the one open model turned shut (x 270 at the
     * bottom, x 90 at the top) and to the facing (y); it drops itself; the recipe makes 2, behind the decorative switch.
     */
    @Test
    void trapdoorsHaveEveryState() throws IOException {
        Map<String, Integer> y = Map.of("north", 0, "east", 90, "south", 180, "west", 270);
        for (String t : DecoIds.TIERS) {
            String trapdoor = DecoIds.ids(t).get("trapdoor");
            JsonObject variants = JsonParser.parseString(read(ASSETS.resolve("blockstates/" + trapdoor + ".json"))).getAsJsonObject().getAsJsonObject("variants");
            assertEquals(4 * 2 * 2, variants.size(), trapdoor + ": facing, half, open (powered and waterlogged do not change the look)");
            for (String facing : y.keySet())
                for (String half : List.of("bottom", "top"))
                    for (String open : List.of("false", "true")) {
                        String key = "facing=" + facing + ",half=" + half + ",open=" + open;
                        JsonObject v = variants.getAsJsonObject(key);
                        assertNotNull(v, trapdoor + " " + key);
                        assertEquals("draconicascension:block/deco/" + trapdoor, v.get("model").getAsString(), trapdoor + " " + key);
                        int x = open.equals("true") ? 0 : half.equals("bottom") ? 270 : 90;
                        assertEquals(x, v.has("x") ? v.get("x").getAsInt() : 0, trapdoor + " " + key + " x");
                        assertEquals((int) y.get(facing), v.has("y") ? v.get("y").getAsInt() : 0, trapdoor + " " + key + " y");
                    }
            String loot = read(DATA.resolve("draconicascension/loot_table/blocks/" + trapdoor + ".json"));
            assertTrue(loot.contains("\"draconicascension:" + trapdoor + "\"") && !loot.contains("block_state_property"), trapdoor + ": drops itself");
            JsonObject recipe = JsonParser.parseString(read(DATA.resolve("draconicascension/recipe/deco/" + trapdoor + ".json"))).getAsJsonObject();
            assertEquals(2, recipe.getAsJsonObject("result").get("count").getAsInt(), trapdoor + " recipe makes 2");
            assertTrue(recipe.toString().contains("\"key\":\"decorative\""), trapdoor + ": behind the decorative switch");
        }
    }

    @Test
    void doorsHaveEveryState() throws IOException {
        for (String t : DecoIds.TIERS) {
            String door = DecoIds.ids(t).get("door");
            JsonObject variants = JsonParser.parseString(read(ASSETS.resolve("blockstates/" + door + ".json"))).getAsJsonObject().getAsJsonObject("variants");
            assertEquals(4 * 2 * 2 * 2, variants.size(), door + ": facing, half, hinge, open (powered does not change the look)");
            for (String facing : List.of("north", "south", "west", "east"))
                for (String half : List.of("lower", "upper"))
                    for (String hinge : List.of("left", "right"))
                        for (String open : List.of("false", "true")) {
                            String key = "facing=" + facing + ",half=" + half + ",hinge=" + hinge + ",open=" + open;
                            assertTrue(variants.has(key), door + " " + key);
                            String side = hinge.equals("left") == open.equals("false") ? "a" : "b";
                            assertEquals("draconicascension:block/deco/" + door + (half.equals("lower") ? "_bottom_" : "_top_") + side,
                                    variants.getAsJsonObject(key).get("model").getAsString(), door + " " + key);
                        }
            String loot = read(DATA.resolve("draconicascension/loot_table/blocks/" + door + ".json"));
            assertTrue(loot.contains("\"half\": \"lower\""), door + ": only the lower half drops");
            JsonObject recipe = JsonParser.parseString(read(DATA.resolve("draconicascension/recipe/deco/" + door + ".json"))).getAsJsonObject();
            assertEquals(3, recipe.getAsJsonObject("result").get("count").getAsInt(), door + " recipe makes 3");
            assertTrue(recipe.toString().contains("\"key\":\"decorative\""), door + ": behind the decorative switch");
        }
    }

    /**
     * #311: every crystal gate state has a look, including up / down (stacked gates): the single gate's own model when
     * neither is joined, else the bottom, middle or top piece of the same open / in_wall look; every model exists.
     */
    @Test
    void stackedGatesHaveTheirPieces() throws IOException {
        for (String t : DecoIds.TIERS) {
            String gate = DecoIds.ids(t).get("gate");
            JsonObject variants = JsonParser.parseString(read(ASSETS.resolve("blockstates/" + gate + ".json"))).getAsJsonObject().getAsJsonObject("variants");
            assertEquals(4 * 2 * 2 * 2 * 2, variants.size(), gate + ": facing, in_wall, open, down, up");
            for (String facing : List.of("north", "south", "west", "east"))
                for (String wall : List.of("false", "true"))
                    for (String open : List.of("false", "true"))
                        for (String down : List.of("false", "true"))
                            for (String up : List.of("false", "true")) {
                                String key = "facing=" + facing + ",in_wall=" + wall + ",open=" + open + ",down=" + down + ",up=" + up;
                                assertTrue(variants.has(key), gate + " " + key);
                                String model = variants.getAsJsonObject(key).get("model").getAsString();
                                String piece = down.equals("true") ? (up.equals("true") ? "_middle" : "_top") : (up.equals("true") ? "_bottom" : "");
                                String want = "draconicascension:block/deco/" + gate + (wall.equals("true") ? "_wall" : "")
                                        + (open.equals("true") ? "_open" : "") + piece;
                                assertEquals(want, model, gate + " " + key);
                                assertTrue(Files.exists(ASSETS.resolve("models/block/deco/" + model.substring(model.lastIndexOf('/') + 1) + ".json")), model);
                            }
        }
    }

    /** Emissive overlays need their own element: the glowing parts of a model carry light_emission 15. */
    @Test
    void glowingPartsAreEmissive() throws IOException {
        for (String t : DecoIds.TIERS) {
            var id = DecoIds.ids(t);
            for (String model : List.of(id.get("rune"), id.get("lamp") + "_on", id.get("lantern"), id.get("trim") + "_node",
                    id.get("pedestal"), id.get("fence") + "_post", id.get("wall") + "_post")) {
                JsonObject json = JsonParser.parseString(read(ASSETS.resolve("models/block/deco/" + model + ".json"))).getAsJsonObject();
                boolean glow = false;
                for (JsonElement e : json.getAsJsonArray("elements"))
                    glow |= e.getAsJsonObject().has("light_emission") && e.getAsJsonObject().get("light_emission").getAsInt() == 15;
                assertTrue(glow, model + " has no glowing element");
            }
        }
        for (String key : LightShapes.KEYS) {
            assertTrue(read(ASSETS.resolve("models/block/deco/light/" + key + ".json")).contains("\"light_emission\": 15"), key + " has no glowing element");
            assertFalse(read(ASSETS.resolve("models/block/deco/light/" + key + "_off.json")).contains("light_emission"), key + ": the off look must not glow");
        }
    }

    /** #129: lamps and lanterns have a variant per redstone mode (and signal); the light, lamp and lantern loot keep a changed mode. */
    @Test
    void everyLightHasItsModes() throws IOException {
        for (String t : DecoIds.TIERS) {
            var id = DecoIds.ids(t);
            // #71: the lamps are multipart now (lit and off looks per mode and signal): DecoJoinFilesTest checks every state
            for (String lamp : List.of(id.get("lamp"), id.get("inv_lamp")))
                assertTrue(read(ASSETS.resolve("blockstates/" + lamp + ".json")).contains("\"mode\": \"always_on\""), lamp);
            String lantern = read(ASSETS.resolve("blockstates/" + id.get("lantern") + ".json"));
            for (String h : List.of("false", "true")) {
                String end = h.equals("false") ? ",down=false,up=false\"" : "\""; // #71: standing lanterns also key their pillar sides
                assertTrue(lantern.contains("\"hanging=" + h + ",mode=always_on" + end), "lantern " + h);
                for (String mode : List.of("with_signal", "without_signal"))
                    for (String pw : List.of("false", "true"))
                        assertTrue(lantern.contains("\"hanging=" + h + ",mode=" + mode + ",powered=" + pw + end), "lantern " + h + " " + mode + " " + pw);
            }
            for (String fam : List.of("light", "lamp", "lantern")) {
                String loot = read(DATA.resolve("draconicascension/loot_table/blocks/" + id.get(fam) + ".json"));
                assertTrue(loot.contains("\"mode\""), id.get(fam) + " loot keeps a changed mode");
            }
            for (String model : List.of(id.get("lantern") + "_off", id.get("lantern") + "_hanging_off"))
                assertFalse(read(ASSETS.resolve("models/block/deco/" + model + ".json")).contains("light_emission"), model + ": the off look must not glow");
        }
    }

    /** Every crystal light shape: a name, a model per tier (lit and off), a blockstate variant per facing, mode and signal, an item case. */
    @Test
    void everyLightShapeIsWired() throws IOException {
        assertEquals(36, LightShapes.COUNT);
        assertEquals("cube", LightShapes.KEYS.get(LightShapes.DEFAULT));
        assertEquals("14", LightShapes.label(LightShapes.DEFAULT), "the cube is form 14 in the mockups");
        assertEquals("A", LightShapes.label(0));
        String lang = read(ASSETS.resolve("lang/en_us.json"));
        for (String t : DecoIds.LIGHT_TIERS) {
            var id = t.equals(DecoIds.RAINBOW) ? DecoIds.rainbowIds() : DecoIds.ids(t);
            for (String light : List.of(id.get("light"), id.get("inv_light"))) {
                String states = read(ASSETS.resolve("blockstates/" + light + ".json"));
                String item = read(ASSETS.resolve("items/" + light + ".json"));
                assertTrue(read(DATA.resolve("draconicascension/loot_table/blocks/" + light + ".json")).contains("minecraft:copy_state"), light + " loot keeps the shape");
                for (int n = 0; n < LightShapes.COUNT; n++) {
                    String key = LightShapes.KEYS.get(n);
                    for (String f : List.of("up", "down", "north", "south", "east", "west")) {
                        assertTrue(states.contains("\"facing=" + f + ",mode=always_on,shape=" + n + "\""), light + " " + f + " always on " + n);
                        for (String mode : List.of("with_signal", "without_signal"))
                            for (String pw : List.of("false", "true"))
                                assertTrue(states.contains("\"facing=" + f + ",mode=" + mode + ",powered=" + pw + ",shape=" + n + "\""), light + " " + f + " " + mode + " " + pw + " " + n);
                    }
                    assertTrue(item.contains("\"when\": \"" + n + "\""), light + " item has no case for shape " + n);
                    assertTrue(states.contains("deco/light/" + t + "/" + key + "\""), light + " never uses " + key);
                }
            }
        }
        for (int n = 0; n < LightShapes.COUNT; n++)
            assertTrue(lang.contains("\"" + LightShapes.nameKey(n) + "\""), LightShapes.nameKey(n));
    }
}

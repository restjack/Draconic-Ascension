package dev.restjack.draconicascension.deco;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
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
import org.junit.jupiter.api.Test;

/**
 * #224 / #361: the Decorative Crystal's files (tools/make_deco_blocks.py): name, tag, loot that keeps the choices, the
 * cheap recipe behind the switch; the blockstate holds only the base (the renderer draws every crystal, #361); every
 * model and texture it names exists, in the HD packs too; the hitboxes stay inside the block.
 */
class DecoCrystalFilesTest {
    private static final Path RES = Path.of("src/main/resources");
    private static final Path ASSETS = RES.resolve("assets/draconicascension");
    private static final Path DATA = RES.resolve("data");
    private static final String ID = DecoCrystalLook.ID;
    private static final List<String> STYLES = DecoCrystalLook.STYLES, TIERS = List.of(DecoIds.TIERS);
    /** The blockstate's x / y turn per facing (make_deco_blocks.py's FACING_ROT; DecoCrystalBlock.turn). */
    private static final Map<String, int[]> ROT = Map.of("up", new int[]{0, 0}, "down", new int[]{180, 0}, "north", new int[]{90, 0},
            "south", new int[]{90, 180}, "east", new int[]{90, 90}, "west", new int[]{90, 270});

    private static String read(Path p) throws IOException {
        assertTrue(Files.exists(p), "missing " + p);
        return Files.readString(p);
    }

    private static JsonObject json(Path p) throws IOException {
        return JsonParser.parseString(read(p)).getAsJsonObject();
    }

    /** A model reference "draconicascension:block/..." as its file. */
    private static Path model(String ref) {
        return ASSETS.resolve("models/" + ref.substring("draconicascension:".length()) + ".json");
    }

    @Test
    void nameTagLootRecipe() throws IOException {
        assertTrue(read(ASSETS.resolve("lang/en_us.json")).contains("\"block.draconicascension." + ID + "\": \"Decorative Crystal\""));
        assertTrue(read(ASSETS.resolve("lang/en_us.json")).contains("\"jei.draconicascension.info." + ID + "\""), "JEI page");
        assertTrue(read(DATA.resolve("minecraft/tags/block/mineable/pickaxe.json")).contains("\"draconicascension:" + ID + "\""));
        JsonObject loot = json(DATA.resolve("draconicascension/loot_table/blocks/" + ID + ".json"));
        JsonArray pools = loot.getAsJsonArray("pools");
        assertEquals(1, pools.size(), "one pool");
        JsonArray entries = pools.get(0).getAsJsonObject().getAsJsonArray("entries");
        assertEquals(1, entries.size(), "one entry: only the Decorative Crystal drops");
        JsonObject entry = entries.get(0).getAsJsonObject();
        assertEquals("draconicascension:" + ID, entry.get("name").getAsString());
        JsonObject copy = entry.getAsJsonArray("functions").get(0).getAsJsonObject();
        assertEquals("minecraft:copy_state", copy.get("function").getAsString());
        Set<String> copied = new HashSet<>();
        copy.getAsJsonArray("properties").forEach(e -> copied.add(e.getAsString()));
        assertEquals(Set.of("style", "tier", "base", "tilted", "light", "motion"), copied, "every choice but the facing");
        JsonObject recipe = json(DATA.resolve("draconicascension/recipe/deco/" + ID + ".json"));
        assertTrue(recipe.toString().contains("\"key\":\"decorative\""), "behind the decorative switch");
        assertTrue(recipe.toString().contains("minecraft:amethyst_shard"), "cheap: amethyst shards");
        assertEquals(2, recipe.getAsJsonObject("result").get("count").getAsInt());
    }

    /**
     * #361: the blockstate holds only the base (a part per tier and facing when {@code base} is on) and, for a floating
     * crystal, a part with no faces that names its break particle; the crystal itself is the renderer's, in every state.
     */
    @Test
    void blockstateHoldsOnlyTheBase() throws IOException {
        JsonArray parts = json(ASSETS.resolve("blockstates/" + ID + ".json")).getAsJsonArray("multipart");
        for (String motion : List.of("still", "spin", "bob"))
            for (String style : STYLES)
                for (String tier : TIERS)
                    for (String tilted : List.of("false", "true"))
                        for (String base : List.of("false", "true"))
                            for (var facing : ROT.entrySet()) {
                                Map<String, String> state = Map.of("motion", motion, "style", style, "tier",
                                        tier, "tilted", tilted, "base", base, "facing", facing.getKey());
                                List<JsonObject> applied = new ArrayList<>();
                                for (JsonElement e : parts) {
                                    JsonObject when = e.getAsJsonObject().getAsJsonObject("when");
                                    if (when.entrySet().stream().allMatch(w -> w.getValue().getAsString().equals(state.get(w.getKey()))))
                                        applied.add(e.getAsJsonObject().getAsJsonObject("apply"));
                                }
                                assertEquals(1, applied.size(), "one part " + state);
                                JsonObject a = applied.get(0);
                                String m = a.get("model").getAsString();
                                if (base.equals("true")) {
                                    assertEquals("draconicascension:block/deco/crystal/base_" + tier, m, "base model " + state);
                                    assertEquals(facing.getValue()[0], a.has("x") ? a.get("x").getAsInt() : 0, "x " + state);
                                    assertEquals(facing.getValue()[1], a.has("y") ? a.get("y").getAsInt() : 0, "y " + state);
                                } else {
                                    assertEquals("draconicascension:block/deco/crystal/particle_" + tier, m, "particle part " + state);
                                }
                            }
    }

    /**
     * Every model the blockstate and the item name exists, with its textures (in both HD packs too); the floating part
     * has no faces; the item is the base and the look's special renderer per tier; the Chaos style's model is the Chaos
     * Summoning Crystal's own prism and tip; no OBJ is left in the deco crystal models (#361).
     */
    @Test
    void everyReferenceResolves() throws IOException {
        Set<String> refs = new HashSet<>();
        for (JsonElement e : json(ASSETS.resolve("blockstates/" + ID + ".json")).getAsJsonArray("multipart"))
            refs.add(e.getAsJsonObject().getAsJsonObject("apply").get("model").getAsString());
        assertEquals(TIERS.size() * 2, refs.size(), "a base and a particle part per tier");
        refs.add("draconicascension:block/deco/crystal/chaos");
        for (String ref : refs) {
            JsonObject model = json(model(ref));
            assertFalse(model.has("loader"), ref + ": a plain block model");
            for (var t : model.getAsJsonObject("textures").entrySet()) {
                String tex = t.getValue().getAsString();
                if (tex.startsWith("#")) continue;
                String path = "textures/" + tex.substring("draconicascension:".length()) + ".png";
                assertTrue(Files.exists(ASSETS.resolve(path)), ref + ": " + tex);
                for (String pack : List.of("src/hdpack", "src/hdpack64"))
                    assertTrue(Files.exists(Path.of(pack, "assets/draconicascension", path)), ref + ": " + tex + " in " + pack);
            }
            if (ref.contains("/particle_")) assertFalse(model.has("elements"), ref + ": no faces, only the particle");
        }
        JsonObject chaos = json(model("draconicascension:block/deco/crystal/chaos"));
        JsonObject real = json(ASSETS.resolve("models/block/chaos_summoning_crystal.json"));
        JsonArray realEls = real.getAsJsonArray("elements");
        assertEquals(List.of(realEls.get(1), realEls.get(2)), chaos.getAsJsonArray("elements").asList(), "the real prism and tip, no base");
        assertEquals(real.getAsJsonObject("textures").get("crystal"), chaos.getAsJsonObject("textures").get("crystal"), "its own texture");
        // #368: the Chaos icon's lift shell wraps exactly the prism's two boxes
        JsonArray chaosEls = chaos.getAsJsonArray("elements");
        assertEquals(DecoStaticGeo.CHAOS_BOXES.length, chaosEls.size());
        for (int e = 0; e < chaosEls.size(); e++) {
            JsonObject el = chaosEls.get(e).getAsJsonObject();
            for (int a = 0; a < 3; a++) {
                assertEquals(el.getAsJsonArray("from").get(a).getAsFloat(), DecoStaticGeo.CHAOS_BOXES[e][a], 1e-6, "chaos box " + e + " from " + a);
                assertEquals(el.getAsJsonArray("to").get(a).getAsFloat(), DecoStaticGeo.CHAOS_BOXES[e][3 + a], 1e-6, "chaos box " + e + " to " + a);
            }
        }
        String item = read(ASSETS.resolve("items/" + ID + ".json"));
        for (String tier : TIERS) assertTrue(item.contains("\"draconicascension:block/deco/crystal/base_" + tier + "\""), "the item's base in " + tier);
        assertTrue(item.contains("\"type\": \"draconicascension:decorative_crystal\""), "the item draws the look with its special renderer");
        // #367: per tier, the GUI (slots, the picker's buttons) shows the crystal alone fitted to the icon; elsewhere base + crystal
        for (JsonElement c : json(ASSETS.resolve("items/" + ID + ".json")).getAsJsonObject("model").getAsJsonArray("cases")) {
            JsonObject byContext = c.getAsJsonObject().getAsJsonObject("model");
            assertEquals("minecraft:display_context", byContext.get("property").getAsString());
            JsonObject gui = byContext.getAsJsonArray("cases").get(0).getAsJsonObject();
            assertEquals("gui", gui.get("when").getAsString());
            JsonObject icon = gui.getAsJsonObject("model");
            assertEquals("minecraft:special", icon.get("type").getAsString(), "the icon is the look only, no base model");
            assertTrue(icon.getAsJsonObject("model").get("fit").getAsBoolean(), "fitted to the icon");
            assertEquals("minecraft:composite", byContext.getAsJsonObject("fallback").get("type").getAsString(), "in hand and on the ground: base + crystal");
        }
        try (var files = Files.list(ASSETS.resolve("models/block/deco/crystal"))) {
            for (Path f : files.toList()) {
                String n = f.getFileName().toString();
                assertTrue(n.endsWith(".json"), "no OBJ or material left: " + n);
                assertTrue(n.startsWith("base_") || n.startsWith("particle_") || n.equals("chaos.json"), "nothing else: " + n);
            }
        }
    }

    @Test
    void lightStepsAndKeys() {
        assertEquals(4, DecoCrystalLook.LIGHT_LEVELS.length);
        assertEquals(10, DecoCrystalLook.LIGHT_LEVELS[DecoCrystalLook.DEFAULT_LIGHT]);
        assertEquals(15, DecoCrystalLook.LIGHT_LEVELS[DecoCrystalLook.LIGHT_LEVELS.length - 1]);
        assertEquals(List.of("rift", "field", "weave", "celestial", "conductor", "chaos", "ward", "solar", "catalyst"), STYLES,
                "tools/make_deco_blocks.py's CRYSTAL_STYLES; old keys first, in their old order");
        for (int s = 0; s < STYLES.size(); s++) {
            double[] b = DecoCrystalLook.box(s, false), t = DecoCrystalLook.box(s, true);
            assertTrue(b[3] - b[0] < 16 && b[4] - b[1] < 16, STYLES.get(s) + ": the hitbox is the crystal, not the block");
            for (double v : t) assertTrue(v >= 0 && v <= 16, STYLES.get(s) + " tilted: inside the block");
        }
    }
}

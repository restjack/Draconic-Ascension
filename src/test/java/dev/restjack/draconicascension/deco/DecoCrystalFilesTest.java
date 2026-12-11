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
 * #224: the Decorative Crystal's files (tools/make_deco_blocks.py, tools/deco_crystal_mesh.py): name, tag, loot that
 * keeps the choices, the cheap recipe behind the switch; a look for every still state and none for a moving one (its
 * renderer draws it); every model, OBJ, material and texture it names exists, in the HD packs too; and every mesh fits
 * the hitbox {@link DecoCrystalLook#box}.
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

    /** One crystal part for every still style, tier, tilt and facing (none while moving), and a base part per tier and facing. */
    @Test
    void everyStillStateHasItsLook() throws IOException {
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
                                long crystals = applied.stream().filter(a -> a.get("model").getAsString().contains("/crystal/" + style + "_")).count();
                                long bases = applied.stream().filter(a -> a.get("model").getAsString().contains("/crystal/base_")).count();
                                assertEquals(motion.equals("still") ? 1 : 0, crystals, "crystal part " + state);
                                assertEquals(base.equals("true") ? 1 : 0, bases, "base part " + state);
                                assertEquals(crystals + bases, applied.size(), "nothing else " + state);
                                for (JsonObject a : applied) {
                                    String m = a.get("model").getAsString();
                                    if (m.contains("/crystal/" + style + "_"))
                                        assertEquals("draconicascension:block/deco/crystal/" + style + "_" + tier
                                                + (tilted.equals("true") ? "_tilted" : ""), m, "crystal model " + state);
                                    else
                                        assertEquals("draconicascension:block/deco/crystal/base_" + tier, m, "base model " + state);
                                    assertEquals(facing.getValue()[0], a.has("x") ? a.get("x").getAsInt() : 0, "x " + state);
                                    assertEquals(facing.getValue()[1], a.has("y") ? a.get("y").getAsInt() : 0, "y " + state);
                                }
                            }
    }

    /** Every model the blockstate and the item name exists; OBJ, material and texture too, also in both HD packs. */
    @Test
    void everyReferenceResolves() throws IOException {
        Set<String> refs = new HashSet<>();
        for (JsonElement e : json(ASSETS.resolve("blockstates/" + ID + ".json")).getAsJsonArray("multipart"))
            refs.add(e.getAsJsonObject().getAsJsonObject("apply").get("model").getAsString());
        var m = java.util.regex.Pattern.compile("\"(draconicascension:block/deco/crystal/[a-z_]+)\"").matcher(read(ASSETS.resolve("items/" + ID + ".json")));
        int itemRefs = 0;
        while (m.find()) {
            assertTrue(refs.contains(m.group(1)), "the item shows a block look: " + m.group(1));
            itemRefs++;
        }
        assertTrue(itemRefs >= STYLES.size() * TIERS.size(), "the item has a look per style and tier");
        assertEquals(STYLES.size() * TIERS.size() * 2 + TIERS.size(), refs.size());
        for (String ref : refs) {
            JsonObject model = json(model(ref));
            for (var t : model.getAsJsonObject("textures").entrySet()) {
                String tex = t.getValue().getAsString();
                if (tex.startsWith("#")) continue;
                String path = "textures/" + tex.substring("draconicascension:".length()) + ".png";
                assertTrue(Files.exists(ASSETS.resolve(path)), ref + ": " + tex);
                for (String pack : List.of("src/hdpack", "src/hdpack64"))
                    assertTrue(Files.exists(Path.of(pack, "assets/draconicascension", path)), ref + ": " + tex + " in " + pack);
            }
            if (!model.has("loader")) {
                assertTrue(ref.contains("/base_"), "only the bases are element models: " + ref);
                continue;
            }
            assertEquals("neoforge:obj", model.get("loader").getAsString());
            assertEquals("minecraft:block/block", model.get("parent").getAsString(), "display transforms for the item");
            String obj = read(ASSETS.resolve(model.get("model").getAsString().substring("draconicascension:".length())));
            assertTrue(obj.contains("\nusemtl crystal\n"), ref + ": NeoForge's OBJ loader draws nothing without a material");
            String mtl = read(ASSETS.resolve(model.get("mtl_override").getAsString().substring("draconicascension:".length())));
            assertTrue(mtl.contains("newmtl crystal") && mtl.contains("map_Kd #crystal") && mtl.contains("Kd "), ref + ": material");
            assertTrue(model.getAsJsonObject("textures").has("crystal"), ref + ": #crystal texture");
        }
    }

    /**
     * Every vertex of every mesh is inside its style's hitbox (straight and tilted), the faces have 3 or 4 corners (the
     * OBJ loader makes quads), and each face's corners are in range.
     */
    @Test
    void meshesFitTheirHitbox() throws IOException {
        for (int s = 0; s < STYLES.size(); s++)
            for (boolean tilted : new boolean[]{false, true}) {
                String name = STYLES.get(s) + (tilted ? "_tilted" : "");
                double[] box = DecoCrystalLook.box(s, tilted);
                List<double[]> v = new ArrayList<>();
                int faces = 0;
                for (String line : read(ASSETS.resolve("models/block/deco/crystal/" + name + ".obj")).split("\n")) {
                    String[] p = line.trim().split("\\s+");
                    if (p[0].equals("v")) v.add(new double[]{Double.parseDouble(p[1]) * 16, Double.parseDouble(p[2]) * 16, Double.parseDouble(p[3]) * 16});
                    if (p[0].equals("f")) {
                        faces++;
                        assertTrue(p.length == 4 || p.length == 5, name + ": a face of 3 or 4 corners: " + line);
                        for (int i = 1; i < p.length; i++) {
                            String[] idx = p[i].split("/");
                            assertEquals(4, idx.length, name + ": v/vt/vn/vc: " + line);
                            assertTrue(Integer.parseInt(idx[0]) <= v.size(), name + ": vertex defined first: " + line);
                        }
                    }
                }
                assertTrue(faces >= 12, name + ": " + faces + " faces");
                for (double[] p : v)
                    for (int a = 0; a < 3; a++)
                        assertTrue(p[a] >= box[a] - 0.01 && p[a] <= box[a + 3] + 0.01,
                                name + ": vertex " + p[0] + ", " + p[1] + ", " + p[2] + " outside the hitbox on axis " + a);
            }
    }

    @Test
    void lightStepsAndKeys() {
        assertEquals(4, DecoCrystalLook.LIGHT_LEVELS.length);
        assertEquals(10, DecoCrystalLook.LIGHT_LEVELS[DecoCrystalLook.DEFAULT_LIGHT]);
        assertEquals(15, DecoCrystalLook.LIGHT_LEVELS[DecoCrystalLook.LIGHT_LEVELS.length - 1]);
        assertEquals(List.of("rift", "field", "weave", "celestial", "conductor", "chaos"), STYLES, "tools/deco_crystal_mesh.py's STYLES");
        for (int s = 0; s < STYLES.size(); s++) {
            double[] b = DecoCrystalLook.box(s, false), t = DecoCrystalLook.box(s, true);
            assertTrue(b[3] - b[0] < 16 && b[4] - b[1] < 16, STYLES.get(s) + ": the hitbox is the crystal, not the block");
            for (double v : t) assertTrue(v >= 0 && v <= 16, STYLES.get(s) + " tilted: inside the block");
        }
    }
}

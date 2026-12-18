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
    void thirtyBlocksPerTier() {
        assertEquals(150, ids().size(), "37 per tier (#298: the door, #349: the trapdoor, #354: four stone walls, #355: pillar and capital, #356: glyph tile, #364: base, #371: two glass, #372: bust and head, #373: pipe, #378: clear glass) and the two rainbow lights");
        assertEquals(150, new HashSet<>(ids()).size(), "duplicate ids");
    }

    /**
     * #378: Clear Crystal Glass of each tier: the stonecutter turns 1 Crystal Glass into 1 clear and back, behind the
     * decorative switch; loot (itself), pickaxe and impermeable tags, name and JEI text; its item shows the lone block.
     */
    @Test
    void clearCrystalGlassCutsBothWays() throws IOException {
        String pickaxe = read(DATA.resolve("minecraft/tags/block/mineable/pickaxe.json"));
        String impermeable = read(DATA.resolve("minecraft/tags/block/impermeable.json"));
        String lang = read(ASSETS.resolve("lang/en_us.json"));
        Path recipes = DATA.resolve("draconicascension/recipe/deco");
        assertTrue(lang.contains("\"jei.draconicascension.info.clear_crystal_glass\""), "JEI text");
        for (String t : DecoIds.TIERS) {
            var id = DecoIds.ids(t);
            String clear = id.get("clear_glass"), glass = id.get("glass");
            for (String[] way : List.of(new String[]{glass, clear}, new String[]{clear, glass})) {
                JsonObject cut = json(recipes.resolve(way[1] + "_from_" + way[0] + "_stonecutting.json"));
                assertEquals("minecraft:stonecutting", cut.get("type").getAsString(), way[1]);
                assertEquals("draconicascension:" + way[0], cut.get("ingredient").getAsString(), way[1]);
                assertEquals("draconicascension:" + way[1], cut.getAsJsonObject("result").get("id").getAsString());
                assertEquals(1, cut.getAsJsonObject("result").get("count").getAsInt(), way[1] + ": one for one");
                assertTrue(cut.toString().contains("\"key\":\"decorative\""), way[1] + ": behind the decorative switch");
            }
            assertTrue(read(DATA.resolve("draconicascension/loot_table/blocks/" + clear + ".json")).contains("\"draconicascension:" + clear + "\""), clear + " drops itself");
            assertTrue(pickaxe.contains("\"draconicascension:" + clear + "\""), clear + " pickaxe tag");
            assertTrue(impermeable.contains("\"draconicascension:" + clear + "\""), clear + " impermeable tag");
            assertTrue(lang.contains("\"block.draconicascension." + clear + "\""), clear + " name");
            assertTrue(read(ASSETS.resolve("models/block/deco/" + clear + ".json")).contains("block/deco/clear_crystal_glass_" + t + "\""), clear + " item model");
        }
    }

    /**
     * #356: the Glyph Tile of each tier: per rune a carved base model (Polished Stone sides) always, and a glow overlay
     * (tint index 0, light 15, no shade, top face only) only while it gets a signal (1-15) or is stepped on; each glow
     * texture is a slow blended animation; the item shows the first rune unlit; loot, pickaxe tag, name; 4 Polished Stone
     * round Redstone Dust make 4, behind the decorative switch; no stonecutter recipe (it holds redstone).
     */
    @Test
    void glyphTilesHaveEveryRuneGlowAndRecipe() throws IOException {
        String pickaxe = read(DATA.resolve("minecraft/tags/block/mineable/pickaxe.json"));
        String lang = read(ASSETS.resolve("lang/en_us.json"));
        Path recipes = DATA.resolve("draconicascension/recipe/deco");
        List<String> levels = new ArrayList<>();
        for (int p = 1; p <= 15; p++) levels.add(String.valueOf(p));
        for (String t : DecoIds.TIERS) {
            var id = DecoIds.ids(t);
            String gid = id.get("glyph"), m = "draconicascension:block/deco/" + gid;
            var parts = json(ASSETS.resolve("blockstates/" + gid + ".json")).getAsJsonArray("multipart");
            assertEquals(2 * GlyphRules.RUNE_KEYS.length, parts.size(), gid + ": a base and a glow per rune");
            for (int r = 0; r < GlyphRules.RUNE_KEYS.length; r++) {
                String rune = GlyphRules.RUNE_KEYS[r];
                JsonObject base = parts.get(2 * r).getAsJsonObject(), glow = parts.get(2 * r + 1).getAsJsonObject();
                assertEquals("{\"rune\":\"" + r + "\"}", base.getAsJsonObject("when").toString(), gid + " " + rune);
                assertEquals(m + "_" + rune, base.getAsJsonObject("apply").get("model").getAsString());
                assertEquals(m + "_" + rune + "_glow", glow.getAsJsonObject("apply").get("model").getAsString());
                var and = glow.getAsJsonObject("when").getAsJsonArray("AND");
                assertEquals("{\"rune\":\"" + r + "\"}", and.get(0).toString(), gid + " " + rune + " glow");
                var or = and.get(1).getAsJsonObject().getAsJsonArray("OR");
                assertEquals("{\"pressed\":\"true\"}", or.get(0).toString(), gid + ": lit while stepped on");
                assertEquals(String.join("|", levels), or.get(1).getAsJsonObject().get("power").getAsString(), gid + ": lit for every signal 1-15, never 0");
                JsonObject bm = json(ASSETS.resolve("models/block/deco/" + gid + "_" + rune + ".json"));
                assertEquals("draconicascension:block/deco/glyph_" + rune + "_" + t, bm.getAsJsonObject("textures").get("top").getAsString());
                assertEquals("draconicascension:block/deco/polished_" + t, bm.getAsJsonObject("textures").get("side").getAsString());
                JsonObject gm = json(ASSETS.resolve("models/block/deco/" + gid + "_" + rune + "_glow.json"));
                assertEquals("draconicascension:block/deco/glyph_glow_" + rune + "_" + t, gm.getAsJsonObject("textures").get("glow").getAsString());
                var els = gm.getAsJsonArray("elements");
                assertEquals(1, els.size());
                JsonObject e = els.get(0).getAsJsonObject();
                assertEquals(15, e.get("light_emission").getAsInt(), gid + " glow is emissive");
                assertFalse(e.get("shade").getAsBoolean());
                assertEquals(Set.of("up"), e.getAsJsonObject("faces").keySet(), gid + ": the glow is on the top only");
                assertEquals(0, e.getAsJsonObject("faces").getAsJsonObject("up").get("tintindex").getAsInt(), gid + ": tinted by signal");
                JsonObject anim = json(ASSETS.resolve("textures/block/deco/glyph_glow_" + rune + "_" + t + ".png.mcmeta")).getAsJsonObject("animation");
                assertTrue(anim.get("interpolate").getAsBoolean() && anim.get("frametime").getAsInt() >= 4, gid + ": a slow, smooth pulse");
                assertTrue(lang.contains("\"" + GlyphRules.runeKey(r) + "\""), "rune name " + rune);
            }
            assertTrue(read(ASSETS.resolve("items/" + gid + ".json")).contains(gid + "_ember\""), gid + " item: the first rune, unlit");
            assertTrue(read(DATA.resolve("draconicascension/loot_table/blocks/" + gid + ".json")).contains("\"draconicascension:" + gid + "\""));
            assertTrue(pickaxe.contains("\"draconicascension:" + gid + "\""), gid + " pickaxe");
            assertTrue(lang.contains("\"block.draconicascension." + gid + "\": \"" + Character.toUpperCase(t.charAt(0)) + t.substring(1) + " Glyph Tile\""));
            JsonObject craft = json(recipes.resolve(gid + ".json"));
            assertEquals("[\" P \",\"PRP\",\" P \"]", craft.get("pattern").toString(), gid);
            assertEquals("draconicascension:" + id.get("polished"), craft.getAsJsonObject("key").get("P").getAsString());
            assertEquals("minecraft:redstone", craft.getAsJsonObject("key").get("R").getAsString());
            assertEquals(4, craft.getAsJsonObject("result").get("count").getAsInt(), gid + " makes 4");
            assertTrue(craft.toString().contains("\"key\":\"decorative\""), gid + ": behind the decorative switch");
            assertFalse(Files.exists(recipes.resolve(gid + "_from_" + id.get("polished") + "_stonecutting.json")), gid + ": no free redstone from the stonecutter");
        }
    }

    /**
     * #363: the rune squares' big textures (tools/make_deco_glyphs.py): per tier, rune and size a top of 16n x 16n and
     * a glow of two blended frames (bright, dim) of 40 ticks, the same 4-second breath as the single tile's pulse.
     */
    @Test
    void glyphSquaresHaveTheirBigTextures() throws IOException {
        Path dir = ASSETS.resolve("textures/block/deco/glyph_square");
        for (String t : DecoIds.TIERS)
            for (String rune : GlyphRules.RUNE_KEYS)
                for (int n : GlyphRules.SIZES) {
                    String k = rune + "_" + t + "_" + n;
                    assertArrayEquals(new int[]{16 * n, 16 * n}, pngSize(dir.resolve(k + ".png")), k);
                    assertArrayEquals(new int[]{16 * n, 32 * n}, pngSize(dir.resolve("glow_" + k + ".png")), "glow_" + k + ": two frames");
                    JsonObject anim = json(dir.resolve("glow_" + k + ".png.mcmeta")).getAsJsonObject("animation");
                    assertTrue(anim.get("interpolate").getAsBoolean(), k);
                    assertEquals(40, anim.get("frametime").getAsInt(), k + ": 80 ticks a breath, as the single tile");
                }
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(DecoIds.TIERS.length * GlyphRules.RUNE_KEYS.length * GlyphRules.SIZES.length * 3, files.count(), "no stray files");
        }
    }

    private static int[] pngSize(Path p) throws IOException {
        assertTrue(Files.exists(p), "missing " + p);
        byte[] b = Files.readAllBytes(p);
        java.nio.ByteBuffer h = java.nio.ByteBuffer.wrap(b, 16, 8);
        return new int[]{h.getInt(), h.getInt()};
    }

    /** #356: runes cycle both ways and wrap; the glow follows the signal (pressed is full); the tint rises from dim to full. */
    @Test
    void glyphRules() {
        int n = GlyphRules.RUNE_KEYS.length;
        assertEquals(6, n);
        assertEquals(1, GlyphRules.stepRune(0, 1));
        assertEquals(0, GlyphRules.stepRune(n - 1, 1), "next wraps to the first");
        assertEquals(n - 1, GlyphRules.stepRune(0, -1), "back wraps to the last");
        for (int r = 0; r < n; r++) assertEquals(r, GlyphRules.stepRune(GlyphRules.stepRune(r, 1), -1), "back undoes next");
        assertEquals(0, GlyphRules.glow(0, false), "no signal: unlit");
        assertEquals(1, GlyphRules.glow(1, false));
        assertEquals(8, GlyphRules.glow(8, false));
        assertEquals(15, GlyphRules.glow(15, false));
        assertEquals(15, GlyphRules.glow(0, true), "stepped on: full");
        assertEquals(15, GlyphRules.glow(3, true));
        int prev = -1;
        for (int l = 1; l <= 15; l++) {
            int tint = GlyphRules.glowTint(l), g = tint & 0xFF;
            assertEquals(0xFF000000, tint & 0xFF000000, "opaque tint");
            assertEquals(g, (tint >> 8) & 0xFF);
            assertEquals(g, (tint >> 16) & 0xFF, "a grey: the texture keeps its tier colour");
            assertTrue(g > prev, "brighter for a stronger signal at " + l);
            prev = g;
        }
        assertEquals(102, GlyphRules.glowTint(1) & 0xFF, "signal 1 at 40 %");
        assertEquals(255, GlyphRules.glowTint(15) & 0xFF, "signal 15 at full");
    }

    private static JsonObject json(Path p) throws IOException {
        return JsonParser.parseString(read(p)).getAsJsonObject();
    }

    /**
     * #355: the Stone Pillar of each tier: a look for every axis and part, turned like a log so the model's top ends at
     * the positive end of the axis; the parts use the cap texture at the ends of a run only; it drops itself, has the
     * pickaxe tag and a name; 2 Polished Stone stacked make 2; the stonecutter makes 1 from 1 Polished Stone.
     */
    @Test
    void pillarsHaveEveryLookAndRecipe() throws IOException {
        Map<String, String> turn = Map.of("x", "x=90,y=90", "y", "x=0,y=0", "z", "x=270,y=0");
        String pickaxe = read(DATA.resolve("minecraft/tags/block/mineable/pickaxe.json"));
        String lang = read(ASSETS.resolve("lang/en_us.json"));
        Path recipes = DATA.resolve("draconicascension/recipe/deco");
        for (String t : DecoIds.TIERS) {
            var id = DecoIds.ids(t);
            String pillar = id.get("pillar"), polished = "draconicascension:" + id.get("polished");
            JsonObject variants = json(ASSETS.resolve("blockstates/" + pillar + ".json")).getAsJsonObject("variants");
            assertEquals(3 * 4, variants.size(), pillar + ": axis x part");
            for (String axis : List.of("x", "y", "z"))
                for (String part : List.of("single", "bottom", "middle", "top")) {
                    JsonObject v = variants.getAsJsonObject("axis=" + axis + ",part=" + part);
                    assertNotNull(v, pillar + " " + axis + " " + part);
                    assertEquals("draconicascension:block/deco/" + pillar + "_" + part, v.get("model").getAsString());
                    String rot = "x=" + (v.has("x") ? v.get("x").getAsInt() : 0) + ",y=" + (v.has("y") ? v.get("y").getAsInt() : 0);
                    assertEquals(turn.get(axis), rot, pillar + " " + axis + " turn");
                }
            for (String part : List.of("single", "bottom", "middle", "top")) {
                JsonObject m = json(ASSETS.resolve("models/block/deco/" + pillar + "_" + part + ".json"));
                assertEquals("draconicascension:block/deco/pillar_side_" + t, m.getAsJsonObject("textures").get("side").getAsString());
                assertEquals("draconicascension:block/deco/pillar_cap_" + t, m.getAsJsonObject("textures").get("cap").getAsString());
                String els = m.getAsJsonArray("elements").toString();
                assertEquals(part.equals("middle"), !els.contains("\"#cap\""), pillar + " " + part + ": caps only at the ends of a run");
                assertEquals(part.equals("single") ? 2 : 1, m.getAsJsonArray("elements").size(), pillar + " " + part);
            }
            assertTrue(read(ASSETS.resolve("items/" + pillar + ".json")).contains(pillar + "_single"), pillar + " item shows both caps");
            assertTrue(read(DATA.resolve("draconicascension/loot_table/blocks/" + pillar + ".json")).contains("\"draconicascension:" + pillar + "\""));
            assertTrue(pickaxe.contains("\"draconicascension:" + pillar + "\""), pillar + " pickaxe");
            assertTrue(lang.contains("\"block.draconicascension." + pillar + "\": \"" + Character.toUpperCase(t.charAt(0)) + t.substring(1) + " Stone Pillar\""));
            JsonObject craft = json(recipes.resolve(pillar + ".json"));
            assertEquals("[\"P\",\"P\"]", craft.get("pattern").toString(), pillar);
            assertEquals(polished, craft.getAsJsonObject("key").get("P").getAsString());
            assertEquals(2, craft.getAsJsonObject("result").get("count").getAsInt(), pillar + " makes 2");
            assertTrue(craft.toString().contains("\"key\":\"decorative\""), pillar + ": behind the decorative switch");
            JsonObject cut = json(recipes.resolve(pillar + "_from_" + id.get("polished") + "_stonecutting.json"));
            assertEquals(polished, cut.get("ingredient").getAsString());
            assertEquals(1, cut.getAsJsonObject("result").get("count").getAsInt());
        }
    }

    /**
     * #355: the Stone Capital of each tier: a full block core always, the overhang on each side while that side is
     * open (false), a corner while both its sides are open; the overhang reaches past the block but never its top plane
     * (no flicker against a block over the next one); the item shows every part; loot, tag, name; 3 Polished Stone
     * Slabs over a pillar make 2; the stonecutter makes 1 from 1 Polished Stone.
     */
    @Test
    void capitalsHaveEveryPartAndRecipe() throws IOException {
        String pickaxe = read(DATA.resolve("minecraft/tags/block/mineable/pickaxe.json"));
        Path recipes = DATA.resolve("draconicascension/recipe/deco");
        for (String t : DecoIds.TIERS) {
            var id = DecoIds.ids(t);
            String cap = id.get("capital"), m = "draconicascension:block/deco/" + cap;
            var parts = json(ASSETS.resolve("blockstates/" + cap + ".json")).getAsJsonArray("multipart");
            assertEquals(1 + 4 + 4, parts.size(), cap + ": core, four sides, four corners");
            assertFalse(parts.get(0).getAsJsonObject().has("when"), cap + ": the core is always there");
            assertEquals(m, parts.get(0).getAsJsonObject().getAsJsonObject("apply").get("model").getAsString());
            Map<String, Integer> y = Map.of("north", 0, "east", 90, "south", 180, "west", 270);
            Set<String> sides = new HashSet<>(), corners = new HashSet<>();
            for (int i = 1; i < parts.size(); i++) {
                JsonObject part = parts.get(i).getAsJsonObject(), when = part.getAsJsonObject("when"), apply = part.getAsJsonObject("apply");
                int rot = apply.has("y") ? apply.get("y").getAsInt() : 0;
                for (var e : when.entrySet()) assertEquals("false", e.getValue().getAsString(), cap + ": overhang only on open sides");
                if (when.size() == 1) {
                    String side = when.keySet().iterator().next();
                    assertEquals(m + "_overhang", apply.get("model").getAsString());
                    assertEquals((int) y.get(side), rot, cap + " " + side);
                    sides.add(side);
                } else {
                    assertEquals(m + "_corner", apply.get("model").getAsString());
                    assertEquals(2, when.size());
                    corners.add(String.join(",", new java.util.TreeSet<>(when.keySet())) + "@" + rot);
                }
            }
            assertEquals(Set.of("north", "east", "south", "west"), sides, cap);
            assertEquals(Set.of("north,west@0", "east,north@90", "east,south@180", "south,west@270"), corners, cap + ": the north-west corner turned");
            for (String part : List.of("_overhang", "_corner", "_inventory", "")) {
                JsonObject model = json(ASSETS.resolve("models/block/deco/" + cap + part + ".json"));
                double min = 0, maxY = 0;
                for (JsonElement e : model.getAsJsonArray("elements")) {
                    var from = e.getAsJsonObject().getAsJsonArray("from");
                    var to = e.getAsJsonObject().getAsJsonArray("to");
                    min = Math.min(min, Math.min(from.get(0).getAsDouble(), from.get(2).getAsDouble()));
                    if (from.get(0).getAsDouble() < 0 || from.get(2).getAsDouble() < 0 || to.get(0).getAsDouble() > 16 || to.get(2).getAsDouble() > 16)
                        maxY = Math.max(maxY, to.get(1).getAsDouble());
                }
                if (part.isEmpty()) assertEquals(1, model.getAsJsonArray("elements").size(), cap + ": the core is one full block");
                else {
                    assertEquals(-2, min, 0.01, cap + part + ": the abacus reaches 2 px out");
                    assertTrue(maxY < 16, cap + part + ": the overhang stays under the top plane");
                }
            }
            assertTrue(read(ASSETS.resolve("items/" + cap + ".json")).contains(cap + "_inventory"), cap + " item");
            assertEquals(1 + 4 * 2 + 4 * 2, json(ASSETS.resolve("models/block/deco/" + cap + "_inventory.json")).getAsJsonArray("elements").size(),
                    cap + ": the item shows the core and every overhang and corner");
            assertTrue(read(DATA.resolve("draconicascension/loot_table/blocks/" + cap + ".json")).contains("\"draconicascension:" + cap + "\""));
            assertTrue(pickaxe.contains("\"draconicascension:" + cap + "\""), cap + " pickaxe");
            JsonObject craft = json(recipes.resolve(cap + ".json"));
            assertEquals("[\"SSS\",\" P \"]", craft.get("pattern").toString(), cap);
            assertEquals("draconicascension:" + id.get("polished_slab"), craft.getAsJsonObject("key").get("S").getAsString());
            assertEquals("draconicascension:" + id.get("pillar"), craft.getAsJsonObject("key").get("P").getAsString());
            assertEquals(2, craft.getAsJsonObject("result").get("count").getAsInt(), cap + " makes 2");
            JsonObject cut = json(recipes.resolve(cap + "_from_" + id.get("polished") + "_stonecutting.json"));
            assertEquals("draconicascension:" + id.get("polished"), cut.get("ingredient").getAsString());
            assertEquals(1, cut.getAsJsonObject("result").get("count").getAsInt());
        }
    }

    /**
     * #364: the Stone Base of each tier, the capital upside down: the same multipart (core always, an overhang on each
     * open side, a corner where two open sides meet); its own side texture, the pillar end on top and the capital's top
     * underneath; the overhang reaches 2 px out at the bottom but ends 1 px above the floor (no flicker against the block
     * under the next one) and stays under the pillar's flutes; the item shows every part; loot, tag, name; a pillar
     * over 3 Polished Stone Slabs makes 2; the stonecutter makes 1 from 1 Polished Stone.
     */
    @Test
    void basesHaveEveryPartAndRecipe() throws IOException {
        String pickaxe = read(DATA.resolve("minecraft/tags/block/mineable/pickaxe.json"));
        String lang = read(ASSETS.resolve("lang/en_us.json"));
        Path recipes = DATA.resolve("draconicascension/recipe/deco");
        for (String t : DecoIds.TIERS) {
            var id = DecoIds.ids(t);
            String base = id.get("base"), m = "draconicascension:block/deco/" + base;
            var parts = json(ASSETS.resolve("blockstates/" + base + ".json")).getAsJsonArray("multipart");
            assertEquals(1 + 4 + 4, parts.size(), base + ": core, four sides, four corners");
            assertEquals(m, parts.get(0).getAsJsonObject().getAsJsonObject("apply").get("model").getAsString());
            assertFalse(parts.get(0).getAsJsonObject().has("when"), base + ": the core is always there");
            Map<String, Integer> y = Map.of("north", 0, "east", 90, "south", 180, "west", 270);
            Set<String> sides = new HashSet<>(), corners = new HashSet<>();
            for (int i = 1; i < parts.size(); i++) {
                JsonObject part = parts.get(i).getAsJsonObject(), when = part.getAsJsonObject("when"), apply = part.getAsJsonObject("apply");
                int rot = apply.has("y") ? apply.get("y").getAsInt() : 0;
                for (var e : when.entrySet()) assertEquals("false", e.getValue().getAsString(), base + ": overhang only on open sides");
                if (when.size() == 1) {
                    String side = when.keySet().iterator().next();
                    assertEquals(m + "_overhang", apply.get("model").getAsString());
                    assertEquals((int) y.get(side), rot, base + " " + side);
                    sides.add(side);
                } else {
                    assertEquals(m + "_corner", apply.get("model").getAsString());
                    corners.add(String.join(",", new java.util.TreeSet<>(when.keySet())) + "@" + rot);
                }
            }
            assertEquals(Set.of("north", "east", "south", "west"), sides, base);
            assertEquals(Set.of("north,west@0", "east,north@90", "east,south@180", "south,west@270"), corners, base + ": the north-west corner turned");
            JsonObject core = json(ASSETS.resolve("models/block/deco/" + base + ".json"));
            JsonObject tex = core.getAsJsonObject("textures");
            assertEquals("draconicascension:block/deco/base_side_" + t, tex.get("side").getAsString(), base + ": its own sides");
            assertEquals("draconicascension:block/deco/capital_top_" + t, tex.get("top").getAsString());
            assertEquals("draconicascension:block/deco/pillar_end_" + t, tex.get("end").getAsString());
            assertTrue(Files.exists(ASSETS.resolve("textures/block/deco/base_side_" + t + ".png")), base + " side texture");
            assertEquals(1, core.getAsJsonArray("elements").size(), base + ": the core is one full block");
            JsonObject faces = core.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces");
            assertEquals("#end", faces.getAsJsonObject("up").get("texture").getAsString(), base + ": the pillar end on top");
            assertEquals("#top", faces.getAsJsonObject("down").get("texture").getAsString(), base + ": the capital's top underneath");
            for (String part : List.of("_overhang", "_corner", "_inventory")) {
                JsonObject model = json(ASSETS.resolve("models/block/deco/" + base + part + ".json"));
                double min = 0, lowY = 16, highY = 0;
                for (JsonElement e : model.getAsJsonArray("elements")) {
                    var from = e.getAsJsonObject().getAsJsonArray("from");
                    var to = e.getAsJsonObject().getAsJsonArray("to");
                    min = Math.min(min, Math.min(from.get(0).getAsDouble(), from.get(2).getAsDouble()));
                    if (from.get(0).getAsDouble() < 0 || from.get(2).getAsDouble() < 0 || to.get(0).getAsDouble() > 16 || to.get(2).getAsDouble() > 16) {
                        lowY = Math.min(lowY, from.get(1).getAsDouble());
                        highY = Math.max(highY, to.get(1).getAsDouble());
                    }
                }
                assertEquals(-2, min, 0.01, base + part + ": the plinth reaches 2 px out");
                assertEquals(1, lowY, 0.01, base + part + ": the overhang ends 1 px above the floor");
                assertTrue(highY <= 12, base + part + ": the overhang stays under the flutes, got " + highY);
            }
            assertTrue(read(ASSETS.resolve("items/" + base + ".json")).contains(base + "_inventory"), base + " item");
            assertEquals(1 + 4 * 2 + 4 * 2, json(ASSETS.resolve("models/block/deco/" + base + "_inventory.json")).getAsJsonArray("elements").size(),
                    base + ": the item shows the core and every overhang and corner");
            assertTrue(read(DATA.resolve("draconicascension/loot_table/blocks/" + base + ".json")).contains("\"draconicascension:" + base + "\""));
            assertTrue(pickaxe.contains("\"draconicascension:" + base + "\""), base + " pickaxe");
            assertTrue(lang.contains("\"block.draconicascension." + base + "\": \"" + Character.toUpperCase(t.charAt(0)) + t.substring(1) + " Stone Base\""), base + " name");
            JsonObject craft = json(recipes.resolve(base + ".json"));
            assertEquals("[\" P \",\"SSS\"]", craft.get("pattern").toString(), base + ": the capital's recipe upside down");
            assertEquals("draconicascension:" + id.get("polished_slab"), craft.getAsJsonObject("key").get("S").getAsString());
            assertEquals("draconicascension:" + id.get("pillar"), craft.getAsJsonObject("key").get("P").getAsString());
            assertEquals(2, craft.getAsJsonObject("result").get("count").getAsInt(), base + " makes 2");
            assertTrue(craft.toString().contains("\"key\":\"decorative\""), base + ": behind the decorative switch");
            JsonObject cut = json(recipes.resolve(base + "_from_" + id.get("polished") + "_stonecutting.json"));
            assertEquals("draconicascension:" + id.get("polished"), cut.get("ingredient").getAsString());
            assertEquals(1, cut.getAsJsonObject("result").get("count").getAsInt());
        }
    }

    /**
     * #354: each building set (polished, brick, tile, chiseled) has a plain wall: vanilla wall models with the set's own texture,
     * the wall tags, a loot table that drops itself, 6 blocks in two rows make 6, and the stonecutter makes 1 from 1.
     */
    @Test
    void everySetHasAWall() throws IOException {
        String blockWalls = read(DATA.resolve("minecraft/tags/block/walls.json"));
        String itemWalls = read(DATA.resolve("minecraft/tags/item/walls.json"));
        Path recipes = DATA.resolve("draconicascension/recipe/deco");
        for (String t : DecoIds.TIERS) {
            var id = DecoIds.ids(t);
            for (String[] set : List.of(new String[] {"polished", "polished", "polished"}, new String[] {"brick", "bricks", "bricks"},
                    new String[] {"tile", "tiles", "tiles"}, new String[] {"chiseled", "chiseled", "chiseled"})) {
                String wall = id.get(set[0] + "_wall"), base = id.get(set[1]), tex = "draconicascension:block/deco/" + set[2] + "_" + t;
                assertTrue(blockWalls.contains("\"draconicascension:" + wall + "\""), wall + " block walls tag");
                assertTrue(itemWalls.contains("\"draconicascension:" + wall + "\""), wall + " item walls tag");
                JsonObject loot = JsonParser.parseString(read(DATA.resolve("draconicascension/loot_table/blocks/" + wall + ".json"))).getAsJsonObject();
                JsonObject entry = loot.getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject();
                assertEquals("draconicascension:" + wall, entry.get("name").getAsString(), wall + " drops itself");
                for (String part : List.of("_post", "_side", "_side_tall", "_inventory")) {
                    JsonObject m = JsonParser.parseString(read(ASSETS.resolve("models/block/deco/" + wall + part + ".json"))).getAsJsonObject();
                    String parent = part.equals("_inventory") ? "wall_inventory" : "template_wall" + part;
                    assertEquals("minecraft:block/" + parent, m.get("parent").getAsString(), wall + part);
                    assertEquals(tex, m.getAsJsonObject("textures").get("wall").getAsString(), wall + part + ": the set's own texture");
                }
                assertTrue(read(ASSETS.resolve("blockstates/" + wall + ".json")).contains("\"multipart\""), wall + " blockstate");
                JsonObject craft = JsonParser.parseString(read(recipes.resolve(wall + ".json"))).getAsJsonObject();
                assertEquals("[\"XXX\",\"XXX\"]", craft.get("pattern").toString(), wall + " pattern");
                assertEquals("draconicascension:" + base, craft.getAsJsonObject("key").get("X").getAsString(), wall + " key");
                assertEquals(6, craft.getAsJsonObject("result").get("count").getAsInt(), wall + " makes 6");
                JsonObject cut = JsonParser.parseString(read(recipes.resolve(wall + "_from_" + base + "_stonecutting.json"))).getAsJsonObject();
                assertEquals("draconicascension:" + base, cut.get("ingredient").getAsString(), wall + " stonecutter");
                assertEquals(1, cut.getAsJsonObject("result").get("count").getAsInt(), wall + " stonecutter makes 1");
            }
            // every DA wall, the Crystal Wall too, has a stonecutter recipe: 1 stone block of its tier to 1 wall
            for (String k : List.of("polished_wall", "brick_wall", "tile_wall", "chiseled_wall", "wall")) {
                String wall = id.get(k);
                boolean found = false;
                try (Stream<Path> files = Files.list(recipes)) {
                    for (Path p : files.filter(f -> f.getFileName().toString().startsWith(wall + "_from_")).toList()) {
                        JsonObject r = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
                        found |= r.get("type").getAsString().equals("minecraft:stonecutting") && r.getAsJsonObject("result").get("count").getAsInt() == 1
                                && r.get("ingredient").getAsString().startsWith("draconicascension:") && r.get("ingredient").getAsString().contains(t);
                    }
                }
                assertTrue(found, wall + ": no stonecutter recipe of 1 block to 1 wall");
            }
            // the Crystal Wall no longer shares the brick wall's shape: it takes an Amethyst Shard
            JsonObject crystal = JsonParser.parseString(read(recipes.resolve(id.get("wall") + ".json"))).getAsJsonObject();
            assertNotEquals("[\"XXX\",\"XXX\"]", crystal.get("pattern").toString(), id.get("wall") + " must not clash with the brick wall");
        }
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
            assertTrue(read(ASSETS.resolve("blockstates/" + id.get("lamp") + ".json")).contains("\"mode\": \"always_on\""), id.get("lamp"));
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
                String states = read(ASSETS.resolve("blockstates/" + id.get("light") + ".json")); // #552: the old one has one look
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

    /**
     * #552: the old inverted lights and lamps (#129) become the plain block on chunk load (MigrationsTest, the
     * deco_old_inverted_* GameTests), so their blockstate is one look for every state (the dark cube light, the lit
     * lamp, as each was with no signal), not the full set: it kept about 1 MB out of the jar.
     */
    @Test
    void oldInvertedBlocksHaveOneLook() throws IOException {
        int n = 0;
        for (String t : DecoIds.LIGHT_TIERS) {
            var id = t.equals(DecoIds.RAINBOW) ? DecoIds.rainbowIds() : DecoIds.ids(t);
            Map<String, String> look = new java.util.LinkedHashMap<>();
            look.put(id.get("inv_light"), "draconicascension:block/deco/light/" + t + "/cube_off");
            if (id.containsKey("inv_lamp")) look.put(id.get("inv_lamp"), "draconicascension:block/deco/" + id.get("lamp") + "_on");
            for (var e : look.entrySet()) {
                assertNotNull(dev.restjack.draconicascension.Migrations.block(e.getKey()), e.getKey() + " is converted on load");
                JsonObject variants = json(ASSETS.resolve("blockstates/" + e.getKey() + ".json")).getAsJsonObject("variants");
                assertEquals(Set.of(""), variants.keySet(), e.getKey() + ": one variant for every state");
                String model = variants.getAsJsonObject("").get("model").getAsString();
                assertEquals(e.getValue(), model, e.getKey());
                assertTrue(Files.isRegularFile(ASSETS.resolve("models/" + model.substring(model.indexOf(':') + 1) + ".json")), model);
                n++;
            }
        }
        assertEquals(9, n, "five old lights and four old lamps");
    }
}

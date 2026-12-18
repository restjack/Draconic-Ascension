package dev.restjack.draconicascension.deco;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.deco.DecoJoin.Piece;
import dev.restjack.draconicascension.deco.DecoJoin.Side;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Issue #71: every joining blockstate (tools/make_deco_connect.py) gives, for every state, exactly the pieces
 * {@link DecoJoin} asks for: each of the 24 face quarters once, with the right textures in the right order, the glow
 * layers glowing. All sides false is the old look. The lantern pillar variants name the right piece.
 */
class DecoJoinFilesTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/draconicascension");
    private static final String MOD = "draconicascension:";
    private static final Map<String, JsonObject> MODELS = new HashMap<>();
    /** Lamp looks: mode and signal, and whether that is lit (LightMode). */
    private static final List<String[]> LAMP_STATES = List.of(new String[]{"always_on", "false", "lit"}, new String[]{"always_on", "true", "lit"},
            new String[]{"with_signal", "false", "off"}, new String[]{"with_signal", "true", "lit"},
            new String[]{"without_signal", "false", "lit"}, new String[]{"without_signal", "true", "off"});

    private static JsonObject json(Path p) throws IOException {
        assertTrue(Files.exists(p), "missing " + p);
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    private static JsonObject model(String ref) {
        return MODELS.computeIfAbsent(ref, r -> {
            try {
                return json(ASSETS.resolve("models/" + r.substring(MOD.length()) + ".json"));
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });
    }

    /** A multipart condition against a state (property -> value); "a|b" values, AND / OR lists. */
    static boolean matches(JsonObject when, Map<String, String> state) {
        if (when.has("AND") || when.has("OR")) {
            boolean and = when.has("AND");
            for (JsonElement e : when.getAsJsonArray(and ? "AND" : "OR")) {
                boolean m = matches(e.getAsJsonObject(), state);
                if (and && !m) return false;
                if (!and && m) return true;
            }
            return and;
        }
        for (var e : when.entrySet()) {
            String have = state.get(e.getKey());
            assertNotNull(have, "the condition names an unknown property " + e.getKey());
            if (!List.of(e.getValue().getAsString().split("\\|")).contains(have)) return false;
        }
        return true;
    }

    /** "face du dv" -> [texture refs, with "*" after a glowing one], from the parts that apply. */
    private static Map<String, List<String>> quarters(JsonArray parts, Map<String, String> state) {
        return quarters(parts, state, 0);
    }

    /**
     * The same, with {@code variant}: the entry a part with a list of models (#220: the rune stone's tile veins)
     * draws. The game seeds every part of a block with the same number, so equal lists pick the same entry.
     */
    private static Map<String, List<String>> quarters(JsonArray parts, Map<String, String> state, int variant) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (JsonElement el : parts) {
            JsonObject part = el.getAsJsonObject();
            if (part.has("when") && !matches(part.getAsJsonObject("when"), state)) continue;
            JsonElement apply = part.get("apply");
            JsonObject m = model((apply.isJsonArray() ? apply.getAsJsonArray().get(variant) : apply).getAsJsonObject().get("model").getAsString());
            JsonObject tex = m.getAsJsonObject("textures");
            for (JsonElement ee : m.getAsJsonArray("elements")) {
                JsonObject e = ee.getAsJsonObject();
                int[] from = ints(e.getAsJsonArray("from")), to = ints(e.getAsJsonArray("to"));
                boolean glow = e.has("light_emission") && e.get("light_emission").getAsInt() == 15;
                for (var f : e.getAsJsonObject("faces").entrySet()) {
                    Side face = Side.valueOf(f.getKey().toUpperCase());
                    String ref = tex.get(f.getValue().getAsJsonObject().get("texture").getAsString().substring(1)).getAsString();
                    out.computeIfAbsent(quarterKey(face, from, to), k -> new ArrayList<>()).add(ref + (glow ? "*" : ""));
                }
            }
        }
        return out;
    }

    private static int[] ints(JsonArray a) {
        return new int[]{a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()};
    }

    private static int axis(Side s) {
        return switch (s) {
            case WEST, EAST -> 0;
            case DOWN, UP -> 1;
            case NORTH, SOUTH -> 2;
        };
    }

    /** Which quarter a flat element on {@code face} is: "face du dv". */
    private static String quarterKey(Side face, int[] from, int[] to) {
        int k = axis(face), plane = face.ordinal() % 2 == 0 ? 0 : 16;
        assertTrue(from[k] == plane && to[k] == plane, face + " quarter off its face plane");
        Side[][] ax = DecoJoin.axes(face);
        StringBuilder key = new StringBuilder(face.name());
        for (Side[] pair : ax) {
            int a = axis(pair[0]);
            assertTrue(to[a] - from[a] == 8, face + ": not a quarter");
            key.append(' ').append(from[a] == 0 ? pair[0] : pair[1]);
        }
        return key.toString();
    }

    private static String piece(String old, Piece p) {
        return switch (p) {
            case OLD, CORNER -> MOD + "block/deco/" + old;
            case U -> MOD + "block/deco/join/" + old + "_u";
            case V -> MOD + "block/deco/join/" + old + "_v";
            case MIDDLE -> MOD + "block/deco/join/" + old + "_m";
        };
    }

    private static Map<String, String> state(int mask) {
        Map<String, String> s = new HashMap<>();
        for (Side side : Side.values()) s.put(side.key(), String.valueOf(DecoJoin.joined(mask, side)));
        return s;
    }

    interface Expect {
        List<String> layers(Piece p, Map<String, String> state);
    }

    private static void check(String block, List<Map<String, String>> extra, boolean ownFrame, Expect expect) throws IOException {
        check(block, extra, ownFrame, 0, expect);
    }

    private static void check(String block, List<Map<String, String>> extra, boolean ownFrame, int variant, Expect expect) throws IOException {
        JsonArray parts = json(ASSETS.resolve("blockstates/" + block + ".json")).getAsJsonArray("multipart");
        for (Map<String, String> x : extra)
            for (int mask = 0; mask < 64; mask++) {
                Map<String, String> state = state(mask);
                state.putAll(x);
                Map<String, List<String>> got = quarters(parts, state, variant);
                assertEquals(24, got.size(), block + " " + state + ": every face quarter once");
                for (Side face : Side.values())
                    for (Side du : DecoJoin.axes(face)[0])
                        for (Side dv : DecoJoin.axes(face)[1]) {
                            Piece p = DecoJoin.piece(mask, face, du, dv, ownFrame);
                            assertEquals(expect.layers(p, state), got.get(face + " " + du + " " + dv), block + " " + state + " " + face + " " + du + " " + dv + " (" + p + ")");
                        }
            }
    }

    @Test
    void lampsFollowTheRules() throws IOException {
        List<Map<String, String>> modes = new ArrayList<>();
        Map<String, Boolean> lit = new HashMap<>();
        for (String[] m : LAMP_STATES) {
            modes.add(Map.of("mode", m[0], "lit", m[1]));
            lit.put(m[0] + m[1], m[2].equals("lit"));
        }
        for (String t : DecoIds.TIERS)
            for (String block : List.of(DecoIds.ids(t).get("lamp"))) // #552: the old inverted lamp has one look (DecoFilesTest)
                check(block, modes, true, (p, s) -> lit.get(s.get("mode") + s.get("lit"))
                        ? List.of(piece("lamp_base_" + t, p), piece("lamp_glow_" + t, p) + "*")
                        : List.of(piece("lamp_off_" + t, p)));
    }

    /** The joined rune stone's tile veins come in this many variants (#220, make_deco_connect.TILE_VARIANTS). */
    static final int RUNE_TILES = 4;

    /** #220: a lone face keeps the old veins; a joined face draws tile variant k (k picked once per block). */
    @Test
    void runeStoneFollowsTheRules() throws IOException {
        for (String t : DecoIds.TIERS)
            for (int k = 0; k < RUNE_TILES; k++) {
                final int variant = k;
                check(DecoIds.ids(t).get("rune"), List.of(Map.of()), false, variant, (p, s) -> {
                    List<String> l = new ArrayList<>(List.of(MOD + "block/deco/rune_stone_" + t, MOD + "block/deco/"
                            + (p == Piece.OLD ? "rune_veins_" + t : "join/rune_veins_" + t + "_" + variant) + "*"));
                    String frame = MOD + "block/deco/join/rune_frame_" + t;
                    switch (p) {
                        case CORNER -> l.add(frame);
                        case U -> l.add(frame + "_u");
                        case V -> l.add(frame + "_v");
                        default -> { } // the old look and the middle: no frame
                    }
                    return l;
                });
            }
    }

    /**
     * #220: every part of a rune stone that lists models lists the tile variants 0..3 in order with the same weight,
     * so the game's shared seed gives all quarters of one block the same variant (a vein never breaks inside a block).
     */
    @Test
    void runeTileListsAreAlike() throws IOException {
        for (String t : DecoIds.TIERS) {
            int lists = 0;
            for (JsonElement el : json(ASSETS.resolve("blockstates/" + DecoIds.ids(t).get("rune") + ".json")).getAsJsonArray("multipart")) {
                JsonElement apply = el.getAsJsonObject().get("apply");
                if (!apply.isJsonArray()) continue;
                lists++;
                JsonArray a = apply.getAsJsonArray();
                assertEquals(RUNE_TILES, a.size(), t + ": one model per tile variant");
                for (int k = 0; k < a.size(); k++) {
                    JsonObject v = a.get(k).getAsJsonObject();
                    assertEquals(1, v.has("weight") ? v.get("weight").getAsInt() : 1, t + ": equal weights");
                    assertTrue(Files.readString(ASSETS.resolve("models/" + v.get("model").getAsString().substring(MOD.length()) + ".json"))
                            .contains("block/deco/join/rune_veins_" + t + "_" + k + "\""), t + ": entry " + k + " draws tile " + k);
                }
            }
            assertEquals(12 * 4, lists, t + ": every joined piece (corner, u, v, middle) of the 12 quarter pairs");
        }
    }

    @Test
    void polishedStoneFollowsTheRules() throws IOException {
        for (String t : DecoIds.TIERS)
            check(DecoIds.ids(t).get("polished"), List.of(Map.of()), true, (p, s) -> List.of(piece("polished_" + t, p)));
    }

    /** #371: Crystal Glass and Tinted Crystal Glass (and #378 Clear Crystal Glass) follow the polished stone rule (the lone block has its own frame). */
    @Test
    void crystalGlassFollowsTheRules() throws IOException {
        for (String t : DecoIds.TIERS) {
            check(DecoIds.ids(t).get("glass"), List.of(Map.of()), true, (p, s) -> List.of(piece("crystal_glass_" + t, p)));
            check(DecoIds.ids(t).get("tinted_glass"), List.of(Map.of()), true, (p, s) -> List.of(piece("tinted_crystal_glass_" + t, p)));
            check(DecoIds.ids(t).get("clear_glass"), List.of(Map.of()), true, (p, s) -> List.of(piece("clear_crystal_glass_" + t, p))); // #378
        }
    }

    /** All sides false draws the textures of the old single-block model on every face. */
    @Test
    void singleIsTheOldLook() throws IOException {
        for (String t : DecoIds.TIERS) {
            JsonArray parts = json(ASSETS.resolve("blockstates/" + DecoIds.ids(t).get("rune") + ".json")).getAsJsonArray("multipart");
            JsonObject old = model(MOD + "block/deco/" + DecoIds.ids(t).get("rune"));
            List<String> oldLayers = new ArrayList<>();
            for (JsonElement e : old.getAsJsonArray("elements")) {
                String key = e.getAsJsonObject().getAsJsonObject("faces").getAsJsonObject("north").get("texture").getAsString().substring(1);
                oldLayers.add(old.getAsJsonObject("textures").get(key).getAsString() + (e.getAsJsonObject().has("light_emission") ? "*" : ""));
            }
            for (List<String> q : quarters(parts, state(0)).values()) assertEquals(oldLayers, q, t + " rune stone");
        }
    }

    @Test
    void lanternPillars() throws IOException {
        for (String t : DecoIds.TIERS) {
            String id = DecoIds.ids(t).get("lantern");
            JsonObject variants = json(ASSETS.resolve("blockstates/" + id + ".json")).getAsJsonObject("variants");
            for (String[] m : LAMP_STATES) {
                if (m[0].equals("always_on") && m[1].equals("true")) continue;
                String key = "mode=" + m[0] + (m[0].equals("always_on") ? "" : ",powered=" + m[1]);
                String off = m[2].equals("lit") ? "" : "_off";
                assertEquals(MOD + "block/deco/" + id + "_hanging" + off,
                        variants.getAsJsonObject("hanging=true," + key).get("model").getAsString(), "hanging lanterns never join");
                for (boolean down : new boolean[]{false, true})
                    for (boolean up : new boolean[]{false, true}) {
                        DecoJoin.Stack s = DecoJoin.stack(down, up);
                        String want = MOD + "block/deco/" + id + (s == DecoJoin.Stack.SINGLE ? "" : "_stack_" + s.name().toLowerCase()) + off;
                        String k = "hanging=false," + key + ",down=" + down + ",up=" + up;
                        assertTrue(variants.has(k), id + " has no variant " + k);
                        assertEquals(want, variants.getAsJsonObject(k).get("model").getAsString(), id + " " + k);
                        String text = Files.readString(ASSETS.resolve("models/" + want.substring(MOD.length()) + ".json"));
                        assertEquals(off.isEmpty(), text.contains("\"light_emission\": 15"), want + ": lit glows, off does not");
                    }
            }
            assertEquals(25, variants.size(), id + ": 5 hanging keys and 20 standing ones");
        }
    }

    /**
     * #221: the inside-corner quarter models the client model loads (deco.client.InnerCornerModel): for every joining
     * block, look and quarter pair, a model with exactly that quarter of both faces of the axis, drawing the "_i"
     * piece (lamps lit and unlit, polished stone, Crystal Glass; the rune stone only its frame), and the texture exists at 16x.
     */
    @Test
    void insideCornerModels() throws IOException {
        for (String t : DecoIds.TIERS) {
            var id = DecoIds.ids(t);
            Map<String, List<String>> looks = new LinkedHashMap<>();
            looks.put(id.get("lamp") + "/on/", List.of("join/lamp_base_" + t + "_i", "join/lamp_glow_" + t + "_i*"));
            looks.put(id.get("lamp") + "/off/", List.of("join/lamp_off_" + t + "_i"));
            looks.put(id.get("rune") + "/", List.of("join/rune_frame_" + t + "_i"));
            looks.put(id.get("polished") + "/", List.of("join/polished_" + t + "_i"));
            looks.put(id.get("glass") + "/", List.of("join/crystal_glass_" + t + "_i")); // #371
            looks.put(id.get("tinted_glass") + "/", List.of("join/tinted_crystal_glass_" + t + "_i"));
            looks.put(id.get("clear_glass") + "/", List.of("join/clear_crystal_glass_" + t + "_i")); // #378
            for (var look : looks.entrySet()) {
                for (DecoJoin.Pair pair : DecoJoin.PAIRS) {
                    JsonArray parts = new JsonArray();
                    JsonObject part = new JsonObject(), apply = new JsonObject();
                    apply.addProperty("model", MOD + "block/deco/join/" + look.getKey() + pair.modelName() + "_i");
                    part.add("apply", apply);
                    parts.add(part);
                    Map<String, List<String>> got = quarters(parts, Map.of());
                    List<String> want = look.getValue().stream().map(r -> MOD + "block/deco/" + r).toList();
                    Side[] faces = switch (pair.axis()) {
                        case "y" -> new Side[]{Side.DOWN, Side.UP};
                        case "z" -> new Side[]{Side.NORTH, Side.SOUTH};
                        default -> new Side[]{Side.WEST, Side.EAST};
                    };
                    assertEquals(2, got.size(), look.getKey() + pair.modelName() + ": the quarter on both faces only");
                    for (Side face : faces) assertEquals(want, got.get(face + " " + pair.du() + " " + pair.dv()), look.getKey() + pair.modelName() + " " + face);
                }
                for (String ref : look.getValue())
                    assertTrue(Files.exists(ASSETS.resolve("textures/block/deco/" + ref.replace("*", "") + ".png")), ref);
            }
        }
    }

    /** The evaluator itself. */
    @Test
    void conditionsWork() {
        JsonObject c = JsonParser.parseString("{\"AND\":[{\"OR\":[{\"mode\":\"always_on\"},{\"mode\":\"with_signal\",\"lit\":\"true\"}]},{\"north\":\"true|false\"}]}").getAsJsonObject();
        assertTrue(matches(c, Map.of("mode", "always_on", "lit", "false", "north", "true")));
        assertTrue(matches(c, Map.of("mode", "with_signal", "lit", "true", "north", "false")));
        assertFalse(matches(c, Map.of("mode", "with_signal", "lit", "false", "north", "false")));
    }
}

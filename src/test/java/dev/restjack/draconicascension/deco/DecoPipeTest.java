package dev.restjack.draconicascension.deco;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Issue #373: the Decorative Pipes. The join rules ({@link PipeJoin}): every one of the 729 link sets gets the right
 * shape, the collar shows for all but a straight run, the hit boxes stay in the block and reach the linked sides. The
 * files tools/make_deco_pipes.py writes: the multipart blockstate picks exactly the middle, arms and flanges the rules
 * say for every link set, the glow line is emissive, the textures exist at 16x, 32x and 64x, the recipe is behind the
 * decorative switch, and the tooltip and JEI page say it carries nothing.
 */
class DecoPipeTest {
    private static final Path RES = Path.of("src/main/resources");
    private static final Path ASSETS = RES.resolve("assets/draconicascension");
    private static final String[] SIDES = {"down", "up", "north", "south", "west", "east"};
    private static final String[] VALUES = {"none", "pipe", "machine"};

    private static int[] links(String... sideValue) {
        int[] out = new int[6];
        for (int i = 0; i < sideValue.length; i += 2)
            out[List.of(SIDES).indexOf(sideValue[i])] = List.of(VALUES).indexOf(sideValue[i + 1]);
        return out;
    }

    @Test
    void shapesByExample() {
        assertEquals(PipeJoin.Shape.NODE, PipeJoin.shape(links()));
        assertEquals(PipeJoin.Shape.END, PipeJoin.shape(links("west", "pipe")));
        assertEquals(PipeJoin.Shape.END, PipeJoin.shape(links("down", "machine")), "an end into a machine");
        assertEquals(PipeJoin.Shape.STRAIGHT, PipeJoin.shape(links("west", "pipe", "east", "pipe")));
        assertEquals(PipeJoin.Shape.STRAIGHT, PipeJoin.shape(links("up", "pipe", "down", "machine")), "a riser out of a machine");
        assertEquals(PipeJoin.Shape.CORNER, PipeJoin.shape(links("west", "pipe", "south", "pipe")));
        assertEquals(PipeJoin.Shape.CORNER, PipeJoin.shape(links("north", "pipe", "up", "pipe")), "up and round");
        assertEquals(PipeJoin.Shape.T, PipeJoin.shape(links("west", "pipe", "east", "pipe", "up", "pipe")));
        assertEquals(PipeJoin.Shape.CROSS, PipeJoin.shape(links("west", "pipe", "east", "pipe", "north", "pipe", "south", "pipe")));
        assertEquals(PipeJoin.Shape.CROSS, PipeJoin.shape(links("west", "pipe", "east", "pipe", "up", "pipe", "down", "pipe")), "a cross on a wall");
        assertEquals(PipeJoin.Shape.JUNCTION, PipeJoin.shape(links("west", "pipe", "north", "pipe", "up", "pipe")), "three at right angles");
        assertEquals(PipeJoin.Shape.JUNCTION, PipeJoin.shape(links("west", "pipe", "east", "pipe", "north", "pipe", "up", "pipe")), "four, not flat");
        int[] all = {1, 1, 1, 1, 1, 1};
        assertEquals(PipeJoin.Shape.JUNCTION, PipeJoin.shape(all));
    }

    /** Counts over every link set: 2 ways a side can be linked, so a shape of n sides comes 2^n times per side choice. */
    @Test
    void everyLinkSetHasOneShape() {
        Map<PipeJoin.Shape, Integer> count = new EnumMap<>(PipeJoin.Shape.class);
        for (int k = 0; k < 729; k++) {
            int[] l = PipeJoin.links(k);
            assertEquals(k, PipeJoin.index(l), "index round trip");
            for (int v : l) assertTrue(v >= 0 && v <= 2);
            count.merge(PipeJoin.shape(l), 1, Integer::sum);
            assertEquals(PipeJoin.shape(l) != PipeJoin.Shape.STRAIGHT, PipeJoin.collar(l), "the collar shows for every shape but a straight run");
        }
        assertEquals(1, count.get(PipeJoin.Shape.NODE));
        assertEquals(6 * 2, count.get(PipeJoin.Shape.END));
        assertEquals(3 * 4, count.get(PipeJoin.Shape.STRAIGHT));
        assertEquals(12 * 4, count.get(PipeJoin.Shape.CORNER));
        assertEquals(3 * 4 * 8, count.get(PipeJoin.Shape.T), "an opposite pair (3) and one of the 4 sides off it");
        assertEquals(3 * 16, count.get(PipeJoin.Shape.CROSS), "two opposite pairs (3 ways)");
        assertEquals(729, count.values().stream().mapToInt(Integer::intValue).sum());
    }

    @Test
    void theSamePipeComesFirst() {
        assertEquals(PipeJoin.PIPE, PipeJoin.link(true, false));
        assertEquals(PipeJoin.PIPE, PipeJoin.link(true, true));
        assertEquals(PipeJoin.MACHINE, PipeJoin.link(false, true));
        assertEquals(PipeJoin.NONE, PipeJoin.link(false, false));
        for (int s = 0; s < 6; s++) assertEquals(s, PipeJoin.opposite(PipeJoin.opposite(s)));
        assertEquals(1, PipeJoin.opposite(0), "down - up");
        assertEquals(3, PipeJoin.opposite(2), "north - south");
        assertEquals(5, PipeJoin.opposite(4), "west - east");
    }

    @Test
    void boxesStayInTheBlockAndReachTheLinkedSides() {
        for (int k = 0; k < 729; k++) {
            int[] l = PipeJoin.links(k);
            List<double[]> boxes = PipeJoin.boxes(l);
            int arms = 0, flanges = 0;
            for (int v : l) {
                if (v != PipeJoin.NONE) arms++;
                if (v == PipeJoin.MACHINE) flanges++;
            }
            assertEquals(1 + arms + flanges, boxes.size());
            for (double[] b : boxes) {
                for (double v : b) assertTrue(v >= 0 && v <= 16, java.util.Arrays.toString(b));
                assertTrue(b[0] < b[3] && b[1] < b[4] && b[2] < b[5]);
            }
            double mid = PipeJoin.collar(l) ? PipeJoin.COLLAR_LO : PipeJoin.TUBE_LO;
            assertEquals(mid, boxes.getFirst()[0], "the middle");
        }
        // the arm towards each side touches that side of the block; a flange is wider than the tube and 2 deep
        int[][] axis = {{1, 0}, {1, 1}, {2, 0}, {2, 1}, {0, 0}, {0, 1}}; // (axis, at the far end)
        for (int s = 0; s < 6; s++) {
            double[] arm = PipeJoin.arm(s), flange = PipeJoin.flange(s);
            int a = axis[s][0];
            assertEquals(axis[s][1] == 1 ? 16 : 0, axis[s][1] == 1 ? arm[a + 3] : arm[a], 0, "arm " + SIDES[s]);
            assertEquals(2, flange[a + 3] - flange[a], 0, "flange depth " + SIDES[s]);
            int o = (a + 1) % 3;
            assertTrue(flange[o] < arm[o] && flange[o + 3] > arm[o + 3], "the flange is wider than the tube");
        }
    }

    // ---------------------------------------------------------------- the files

    private static JsonObject json(Path p) throws IOException {
        assertTrue(Files.exists(p), "missing " + p);
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    /** True when a multipart "when" matches the link set. */
    private static boolean matches(JsonObject when, int[] l) {
        if (when.has("OR")) {
            for (JsonElement e : when.getAsJsonArray("OR")) if (matches(e.getAsJsonObject(), l)) return true;
            return false;
        }
        for (var e : when.entrySet()) {
            int side = List.of(SIDES).indexOf(e.getKey());
            assertTrue(side >= 0, "unknown property " + e.getKey());
            if (!List.of(e.getValue().getAsString().split("\\|")).contains(VALUES[l[side]])) return false;
        }
        return true;
    }

    @Test
    void blockstatePicksThePartsTheRulesSay() throws IOException {
        for (String t : DecoIds.TIERS) {
            String id = DecoIds.ids(t).get("pipe");
            var parts = json(ASSETS.resolve("blockstates/" + id + ".json")).getAsJsonArray("multipart");
            for (int k = 0; k < 729; k++) {
                int[] l = PipeJoin.links(k);
                List<String> got = new ArrayList<>();
                for (JsonElement p : parts) {
                    JsonObject part = p.getAsJsonObject();
                    if (matches(part.getAsJsonObject("when"), l)) got.add(part.getAsJsonObject("apply").get("model").getAsString());
                }
                String pre = "draconicascension:block/deco/" + id + "_";
                List<String> want = new ArrayList<>();
                if (PipeJoin.collar(l)) want.add(pre + "collar");
                else for (int s = 0; s < 6; s++) if (l[s] != PipeJoin.NONE) {
                    want.add(pre + "core_" + "yzx".charAt(s / 2));
                    break;
                }
                for (int s = 0; s < 6; s++) {
                    if (l[s] != PipeJoin.NONE) want.add(pre + "arm_" + SIDES[s]);
                    if (l[s] == PipeJoin.MACHINE) want.add(pre + "flange_" + SIDES[s]);
                }
                assertEquals(want.stream().sorted().toList(), got.stream().sorted().toList(), id + " " + java.util.Arrays.toString(l));
            }
        }
    }

    @Test
    void modelsTexturesAndGlow() throws IOException {
        for (String t : DecoIds.TIERS) {
            String id = DecoIds.ids(t).get("pipe");
            for (String part : List.of("core_x", "core_y", "core_z", "collar", "arm_down", "arm_up", "arm_north", "arm_south", "arm_west",
                    "arm_east", "flange_down", "flange_up", "flange_north", "flange_south", "flange_west", "flange_east", "inventory")) {
                JsonObject m = json(ASSETS.resolve("models/block/deco/" + id + "_" + part + ".json"));
                boolean glows = false;
                for (JsonElement e : m.getAsJsonArray("elements")) {
                    JsonObject el = e.getAsJsonObject();
                    boolean glowTex = el.getAsJsonObject("faces").toString().contains("#glow");
                    if (glowTex) {
                        assertTrue(el.has("light_emission"), id + "_" + part + ": the tier line glows");
                        glows = true;
                    }
                }
                assertEquals(part.startsWith("core") || part.startsWith("arm") || part.equals("inventory"), glows, id + "_" + part + " has a tier line");
            }
            JsonObject item = json(ASSETS.resolve("items/" + id + ".json"));
            assertEquals("draconicascension:block/deco/" + id + "_inventory", item.getAsJsonObject("model").get("model").getAsString());
            for (String tex : List.of("pipe", "pipe_v", "pipe_joint", "pipe_flange", "pipe_glow"))
                for (Path root : List.of(RES, Path.of("src/hdpack"), Path.of("src/hdpack64")))
                    assertTrue(Files.exists(root.resolve("assets/draconicascension/textures/block/deco/" + tex + "_" + t + ".png")), root + " " + tex + "_" + t);
        }
    }

    @Test
    void recipeLangAndTooltipSayDecoration() throws IOException {
        for (String t : DecoIds.TIERS) {
            String id = DecoIds.ids(t).get("pipe");
            JsonObject r = json(RES.resolve("data/draconicascension/recipe/deco/" + id + ".json"));
            assertTrue(r.toString().contains("\"key\":\"decorative\""), id + ": behind the decorative switch");
            assertEquals(8, r.getAsJsonObject("result").get("count").getAsInt(), id + " makes 8");
            json(RES.resolve("data/draconicascension/loot_table/blocks/" + id + ".json"));
        }
        JsonObject lang = json(ASSETS.resolve("lang/en_us.json"));
        assertEquals("Drake Decorative Pipe", lang.get("block.draconicascension.drake_decorative_pipe").getAsString());
        String tip = lang.get("tooltip.draconicascension.deco.pipe").getAsString();
        assertTrue(tip.startsWith("Decoration only") && tip.contains("carries no energy, items or fluids"), tip);
        assertTrue(lang.get("jei.draconicascension.info.decorative_pipe").getAsString().contains("carries no energy"), "the JEI page says it too");
    }
}

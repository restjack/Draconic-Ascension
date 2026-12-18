package dev.restjack.draconicascension.bench;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** #382: the per-kind check's kinds and layouts, and the inventory in docs/PERF-INVENTORY.md. */
class PerfPlanTest {
    static final Path BLOCKSTATES = Path.of("src/main/resources/assets/draconicascension/blockstates");
    static final Path DOC = Path.of("docs/PERF-INVENTORY.md");
    static final Path SCRIPT = Path.of("tools/run_server_bench.py");

    static Set<String> blockIds() throws IOException {
        try (Stream<Path> files = Files.list(BLOCKSTATES)) {
            Set<String> ids = new TreeSet<>();
            files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .forEach(n -> ids.add(n.substring(0, n.length() - ".json".length())));
            return ids;
        }
    }

    @Test
    void kindsHaveUniqueNamesAndTheBaselineFirst() {
        List<String> names = PerfPlan.names();
        assertEquals("baseline", names.get(0));
        assertEquals(names.size(), new HashSet<>(names).size(), "kind names must be unique: " + names);
        for (String n : names) assertTrue(n.matches("[a-z0-9_]+"), n);
        for (PerfPlan.Kind k : PerfPlan.kinds()) {
            assertFalse(k.what().isBlank(), k.name());
            if (k.name().equals("baseline")) assertEquals(0, PerfPlan.layout(k).size());
            else if (k.work().quarries()) assertEquals(PerfPlan.QUARRY_JOBS.size(), k.count(), k.name()); // #591
            else assertEquals(PerfPlan.COUNT, k.count(), k.name());
        }
    }

    @Test
    void theIssuesKindsAreThere() {
        for (String n : List.of("statues", "statues_powered", "statues_on_pedestals", "rift_crystals", "weave", "rift_chargers", "rift_tanks",
                "rift_vaults", "fusion_conductors", "solar_crystals", "celestial_manipulators", "launch_pads", "elevators", "glyph_squares",
                "joined_glass", "pipes", "lance_beams"))
            assertTrue(PerfPlan.names().contains(n), n);
        PerfPlan.Kind lance = PerfPlan.kinds().stream().filter(k -> k.name().equals("lance_beams")).findFirst().orElseThrow();
        assertTrue(lance.client() && !lance.server(), "lance beams are drawn on the client only");
    }

    @Test
    void everyLayoutNamesRealBlocks() throws IOException {
        Set<String> ids = blockIds();
        Pattern da = Pattern.compile("draconicascension:([a-z0-9_]+)");
        List<String> bad = new ArrayList<>();
        for (PerfPlan.Kind k : PerfPlan.kinds())
            for (PerfPlan.Placed p : PerfPlan.layout(k)) {
                assertFalse(p.block().contains("{tier}") || p.block().contains("{tech}"), p.block());
                Matcher m = da.matcher(p.block());
                if (m.lookingAt() && !ids.contains(m.group(1))) bad.add(k.name() + ": " + p.block());
            }
        assertTrue(bad.isEmpty(), "kinds name DA ids that are no block: " + bad);
    }

    @Test
    void unitsNeverShareABlock() {
        for (PerfPlan.Kind k : PerfPlan.kinds()) {
            Set<String> seen = new HashSet<>();
            for (Set<String> f : PerfPlan.footprints(k))
                for (String xz : f) assertTrue(seen.add(xz), k.name() + ": two units on " + xz);
            Set<String> cells = new HashSet<>();
            for (PerfPlan.Placed p : PerfPlan.layout(k)) assertTrue(cells.add(p.x() + "," + p.y() + "," + p.z()), k.name() + " places twice at " + p);
        }
    }

    @Test
    void spacingTwoIsTheCrystalBenchsRings() {
        List<int[]> spots = PerfPlan.positions(2, BenchPlan.MAX_CRYSTALS);
        List<BenchPlan.Crystal> crystals = BenchPlan.layout(BenchPlan.MAX_CRYSTALS);
        for (int i = 0; i < crystals.size(); i++) {
            assertEquals(crystals.get(i).x(), spots.get(i)[0], "x of " + i);
            assertEquals(crystals.get(i).z(), spots.get(i)[1], "z of " + i);
        }
        // wider spacing moves the rings ahead so none is behind the camera
        for (int s : new int[]{3, 4, 5}) for (int[] q : PerfPlan.positions(s, PerfPlan.COUNT)) assertTrue(q[1] >= 1, "spacing " + s + " z " + q[1]);
    }

    @Test
    void unitsTurnVariantsThenTiers() {
        PerfPlan.Kind statues = PerfPlan.kinds().stream().filter(k -> k.name().equals("statues")).findFirst().orElseThrow();
        assertEquals("draconicascension:drake_dragon_bust[facing=north]", statues.unit(0).get(1).block());
        assertEquals("draconicascension:drake_dragon_head[facing=north]", statues.unit(1).get(1).block());
        assertEquals("draconicascension:wyvern_dragon_bust[facing=north]", statues.unit(2).get(1).block());
        PerfPlan.Kind rift = PerfPlan.kinds().stream().filter(k -> k.name().equals("rift_crystals")).findFirst().orElseThrow();
        assertTrue(rift.unit(0).get(0).block().startsWith("draconicascension:creative_rift_crystal"), "the first Rift unit feeds the channel");
        assertEquals("draconicascension:wyvern_rift_crystal{tech_level:1b,rc_set:{mode:1}}", rift.unit(1).get(0).block());
        int[] spot = PerfPlan.positions(rift.spacing(), 1).get(0);
        assertEquals("setblock " + (10 + spot[0]) + " 64 " + (20 + spot[1]) + " draconicascension:creative_rift_crystal{tech_level:3b,rc_set:{mode:0}}",
                PerfPlan.commands(rift, 10, 64, 20).get(0));
    }

    static PerfPlan.Kind kind(String name) {
        return PerfPlan.kinds().stream().filter(k -> k.name().equals(name)).findFirst().orElseThrow();
    }

    /** #591: the working-quarry kinds: 4 to 8 Chaotic quarries, one restoring, in the three looks; only Full on the server. */
    @Test
    void workingQuarryKinds() {
        PerfPlan.Kind full = kind("quarries_working"), light = kind("quarries_working_light"), off = kind("quarries_working_off");
        assertTrue(full.client() && full.server(), "Full runs on the client and the server");
        assertTrue(light.client() && !light.server() && off.client() && !off.server(), "Light and Off are client only (the look is drawn there)");
        assertEquals("FULL", full.work().quarryLook());
        assertEquals("LIGHT", light.work().quarryLook());
        assertEquals("OFF", off.work().quarryLook());
        assertNull(kind("quarries").work().quarryLook(), "the formed, idle kind is not at work");
        int n = PerfPlan.QUARRY_JOBS.size();
        assertTrue(n >= 4 && n <= 8, "4 to 8 quarries: " + n);
        assertTrue(PerfPlan.QUARRY_JOBS.stream().anyMatch(PerfPlan.QuarryJob::restore), "one restores");
        assertTrue(PerfPlan.QUARRY_JOBS.stream().anyMatch(j -> !j.restore()), "the rest mine");
        for (PerfPlan.Kind k : List.of(full, light, off)) {
            assertEquals(n, k.count());
            List<PerfPlan.Placed> l = PerfPlan.layout(k);
            assertEquals(n * 10, l.size(), "a controller, 8 casings and the crystal each");
            for (PerfPlan.QuarryJob j : PerfPlan.QUARRY_JOBS) {
                assertTrue(l.contains(new PerfPlan.Placed(j.x(), 0, j.z(), "draconicascension:chaotic_quarry_controller")), "controller at " + j);
                assertTrue(l.contains(new PerfPlan.Placed(j.x(), 1, j.z(), "draconicascension:quarry_crystal")), "crystal at " + j);
            }
        }
        // the areas (with the pit's wall ring) touch no multiblock, no chest and no other area; all ahead of the camera
        Set<String> taken = new HashSet<>();
        for (PerfPlan.Placed p : PerfPlan.layout(full)) taken.add(p.x() + "," + p.z());
        for (PerfPlan.QuarryJob j : PerfPlan.QUARRY_JOBS) {
            if (j.restore()) for (int[] c : PerfPlan.QUARRY_CHESTS) assertTrue(taken.add((j.x() + c[0]) + "," + (j.z() + c[2])), "a chest on a part: " + j);
            assertEquals(j.areaX() + PerfPlan.QUARRY_SIDE / 2, j.x(), "the controller faces the area's middle");
            assertEquals(j.areaZ() - 3, j.z(), "the controller's casings one block off the area");
            assertTrue(j.z() - 1 >= 1, "ahead of the camera: " + j);
        }
        for (PerfPlan.QuarryJob j : PerfPlan.QUARRY_JOBS) {
            int[] a = PerfPlan.quarryArea(j);
            for (int x = a[0]; x <= a[3]; x++)
                for (int z = a[2]; z <= a[5]; z++) assertTrue(taken.add(x + "," + z), "area of " + j + " overlaps at " + x + "," + z);
        }
        // the box holds every area, up to the highest mound
        int[] b = PerfPlan.box(full);
        for (PerfPlan.QuarryJob j : PerfPlan.QUARRY_JOBS) {
            int[] a = PerfPlan.quarryArea(j);
            assertTrue(b[0] <= a[0] && b[2] <= a[2] && b[3] >= a[3] && b[5] >= a[5] && b[4] >= PerfPlan.QUARRY_MAX_HIGH - 1, "box holds " + j);
        }
        int[] all = PerfPlan.allBox();
        assertTrue(all[0] <= b[0] && all[2] <= b[2] && all[3] >= b[3] && all[5] >= b[5], "the server force-loads it");
    }

    @Test
    void quarryHeightLastsTheStep() {
        // default Chaotic: 16 blocks a second, three heads 2x: 32 a second, 64 s: 2,048 blocks, 8 layers of 256
        assertEquals(8, PerfPlan.quarryHeight(32));
        assertEquals(PerfPlan.QUARRY_MIN_HIGH, PerfPlan.quarryHeight(1));
        assertEquals(PerfPlan.QUARRY_MAX_HIGH, PerfPlan.quarryHeight(4096));
        for (double bps : new double[]{12, 32, 60})
            assertTrue(PerfPlan.quarryHeight(bps) * 256 / bps >= BenchPlan.WARMUP_SECONDS + BenchPlan.RECORD_SECONDS, "lasts at " + bps);
        // the restoring pit's stone fits its chests at the highest
        assertTrue(PerfPlan.QUARRY_CHESTS.size() * 27 * 64 >= PerfPlan.QUARRY_SIDE * PerfPlan.QUARRY_SIDE * PerfPlan.QUARRY_MAX_HIGH);
    }

    @Test
    void selectAddsTheBaselineAndRefusesUnknownKinds() {
        assertEquals(PerfPlan.kinds().stream().filter(PerfPlan.Kind::client).count(), PerfPlan.select("all", false).size());
        assertEquals(PerfPlan.kinds().stream().filter(PerfPlan.Kind::server).count(), PerfPlan.select("", true).size());
        assertEquals(List.of("baseline", "weave", "pipes"), PerfPlan.select("weave, pipes", false).stream().map(PerfPlan.Kind::name).toList());
        assertEquals(List.of("baseline", "weave"), PerfPlan.select("baseline,weave", true).stream().map(PerfPlan.Kind::name).toList());
        assertThrows(IllegalArgumentException.class, () -> PerfPlan.select("lance_beams", true), "client-only kind on the server");
        assertEquals(List.of("baseline", "quarries_working"), PerfPlan.select("quarries_working", true).stream().map(PerfPlan.Kind::name).toList()); // #591
        assertThrows(IllegalArgumentException.class, () -> PerfPlan.select("quarries_working_light", true), "Light is client only");
        assertThrows(IllegalArgumentException.class, () -> PerfPlan.select("nope", false));
    }

    @Test
    void skipReasonsAreGiven() {
        PerfPlan.SKIPPED.forEach((k, why) -> assertTrue(why.length() > 20, "SKIPPED " + k + " needs a reason"));
        for (String kind : PerfPlan.ITEM_KINDS.values()) assertTrue(PerfPlan.names().contains(kind), kind);
        assertNotNull(PerfPlan.skipReason("dislocator_pedestal_portal"));
        assertEquals("lance_beams", PerfPlan.itemKind("wyvern_chaos_lance"));
    }

    @Test
    void theScriptKnowsEveryKind() throws IOException {
        // tools/run_server_bench.py (used by run_client_bench.py) reads the kind names from PerfPlan.java (KIND_RE); --only refuses names it does not know
        String src = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/bench/PerfPlan.java"), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("(?:\\bkind|new Kind)\\(\"([a-z0-9_]+)\"").matcher(src);
        List<String> found = new ArrayList<>();
        while (m.find()) found.add(m.group(1));
        assertEquals(PerfPlan.names(), found, "every kind is made with kind(\"name\", ...) or new Kind(\"name\", ...), in order");
        assertTrue(Files.readString(SCRIPT, StandardCharsets.UTF_8).contains("KIND_RE"));
    }

    /** The made file's rows: a row that draws or ticks has a kind or a skip reason (the GameTest that makes it checks the same). */
    @Test
    void inventoryRowsAreCovered() throws IOException {
        assertTrue(Files.isRegularFile(DOC), DOC + " is missing: the GameTest perf_inventory_current makes it");
        List<String> rows = Files.readAllLines(DOC, StandardCharsets.UTF_8).stream().filter(l -> l.startsWith("| `")).toList();
        Set<String> ids = blockIds();
        long blockRows = rows.stream().filter(r -> ids.contains(r.substring(3, r.indexOf('`', 3)))).count();
        assertTrue(blockRows >= ids.size(), "every block has a row (" + blockRows + " of " + ids.size() + ")");
        List<String> bad = new ArrayList<>();
        for (String r : rows) {
            String[] c = r.split("\\|");
            String draws = c[2].trim(), ticks = c[3].trim(), bench = c[4].trim();
            if (bench.startsWith("yes: ")) {
                for (String k : bench.substring(5).split(", ")) if (!PerfPlan.names().contains(k)) bad.add(r + " (no kind " + k + ")");
            } else if (!bench.startsWith("skipped: ") && !(draws.equals("-") && ticks.equals("-"))) bad.add(r);
        }
        assertTrue(bad.isEmpty(), "rows that draw or tick with no bench kind or skip reason:\n  " + String.join("\n  ", bad));
    }
}

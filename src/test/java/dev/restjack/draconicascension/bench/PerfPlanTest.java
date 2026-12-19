package dev.restjack.draconicascension.bench;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
            else if (k.work() == PerfPlan.Work.DE) assertEquals(DePlan.scene(k).units(), k.count(), k.name()); // #518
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
        PerfPlan.Kind noBreak = kind("quarries_working_nobreak"); // #592
        assertTrue(noBreak.client() && !noBreak.server(), "the step without break particles is client only");
        assertEquals("FULL", noBreak.work().quarryLook());
        assertFalse(noBreak.work().breakParticles());
        assertTrue(full.work().breakParticles() && light.work().breakParticles() && off.work().breakParticles());
        // #592: each area is one whole chunk, on both benches' origins (the client's 0, 0 and the server's), so no piece change
        assertEquals(0, Math.floorMod(PerfPlan.SERVER_ORIGIN_X, 16));
        assertEquals(0, Math.floorMod(PerfPlan.SERVER_ORIGIN_Z, 16));
        assertEquals(16, PerfPlan.QUARRY_SIDE);
        for (PerfPlan.QuarryJob j : PerfPlan.QUARRY_JOBS) {
            if (j.restore()) { // the pit over part chunks, so Restore only fills it up to its wall (level ground)
                assertNotEquals(0, Math.floorMod(j.areaX(), 16), "the pit straddles chunks: " + j);
                continue;
            }
            assertEquals(0, Math.floorMod(j.areaX(), 16), "on a chunk edge: " + j);
            assertEquals(0, Math.floorMod(j.areaZ(), 16), "on a chunk edge: " + j);
        }
        for (PerfPlan.Kind k : List.of(full, light, off, noBreak)) {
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

    // ------------------------------------------------------------------ #518: Draconic Evolution scenes

    @Test
    void draconicKindsAreThereAndSelectable() {
        List<String> want = new ArrayList<>();
        for (int n : DePlan.NETWORK_SIZES) {
            want.add("de_crystals_" + n);
            want.add("de_crystals_" + n + "_working");
        }
        want.addAll(List.of("de_energy_core", "de_energy_core_working", "de_reactor", "de_reactor_running", "de_fusion", "de_fusion_working",
                "de_generators", "de_generators_working", "de_generator_sinks", "de_generator_sinks_gpushell", "de_generators_working_plain",
                "de_vs_da_crystals", "de_crystals_only_200", "da_crystals_only_200"));
        Set<String> clientOnly = Set.of("de_generator_sinks_gpushell", "de_vs_da_crystals", "de_crystals_only_200", "da_crystals_only_200");
        assertEquals(want, new ArrayList<>(DePlan.SCENES.keySet()), "the scenes, in run order");
        for (String n : want) {
            PerfPlan.Kind k = kind(n);
            assertEquals(PerfPlan.Work.DE, k.work(), n);
            assertTrue(k.client(), n + " runs on the client");
            assertEquals(!clientOnly.contains(n), k.server(), n + ": every Draconic kind but the side-by-side and one-sided ones runs on the server");
            assertTrue(k.variants().isEmpty(), n + ": its layout is DePlan's, so the DA-only checks (perf_kinds_place, perf_net_traffic) leave it out");
            assertFalse(PerfPlan.layout(k).isEmpty(), n);
        }
        // --only picks them like any other kind; the baseline still runs first
        assertEquals(List.of("baseline", "de_crystals_200_working", "de_reactor_running"),
                PerfPlan.select("de_crystals_200_working,de_reactor_running", true).stream().map(PerfPlan.Kind::name).toList());
        assertEquals(List.of("baseline", "de_vs_da_crystals"), PerfPlan.select("de_vs_da_crystals", false).stream().map(PerfPlan.Kind::name).toList());
        assertThrows(IllegalArgumentException.class, () -> PerfPlan.select("de_vs_da_crystals", true), "the side-by-side scene is client only");
        assertEquals(List.of("baseline", "de_crystals_only_200", "da_crystals_only_200"),
                PerfPlan.select("de_crystals_only_200,da_crystals_only_200", false).stream().map(PerfPlan.Kind::name).toList());
        assertThrows(IllegalArgumentException.class, () -> PerfPlan.select("da_crystals_only_200", true), "the one-sided scenes are client only");
        assertThrows(IllegalArgumentException.class, () -> DePlan.scene(kind("weave")));
        // their DA scaffolding (sources, sinks, the side-by-side Rift Crystals) covers no inventory row
        for (List<String> kinds : PerfPlan.covered().values()) for (String k : kinds) assertFalse(k.startsWith("de_"), k);
    }

    @Test
    void crystalNetworksAreLinkedAsDraconicAllows() {
        for (int n : DePlan.NETWORK_SIZES)
            for (boolean working : new boolean[]{false, true}) {
                List<DePlan.Crystal> net = DePlan.network(n, working);
                assertEquals(n, net.size());
                int[] roles = new int[DePlan.Role.values().length];
                for (int i = 0; i < n; i++) {
                    DePlan.Crystal c = net.get(i);
                    roles[c.role().ordinal()]++;
                    assertFalse(c.links().isEmpty(), "crystal " + i + " of " + n + " has no link");
                    int max = c.role() == DePlan.Role.RELAY ? 16 : 3; // Wyvern: relays 16 links, I/O 3 (wireless, 1 used here)
                    assertTrue(c.links().size() <= max, "crystal " + i + ": " + c.links().size() + " links");
                    for (int j : c.links()) {
                        assertTrue(net.get(j).links().contains(i), "link " + i + "-" + j + " is on both ends");
                        DePlan.Crystal o = net.get(j);
                        double d = Math.sqrt(Math.pow(c.x() - o.x(), 2) + Math.pow(c.z() - o.z(), 2));
                        assertTrue(d <= DePlan.MAX_LINK_LENGTH, "link " + i + "-" + j + " is " + d + " long");
                        if (c.role() != DePlan.Role.RELAY) assertEquals(DePlan.Role.RELAY, o.role(), "an I/O or wireless crystal links to a relay");
                    }
                    assertEquals(working && c.role() == DePlan.Role.WIRELESS, c.receiver() != null, "a receiver only on a working wireless crystal");
                }
                assertEquals(n * 3 / 5, roles[DePlan.Role.RELAY.ordinal()], "relays");
                assertEquals(n / 5, roles[DePlan.Role.WIRELESS.ordinal()], "wireless");
                assertEquals(n / 10, roles[DePlan.Role.IO_IN.ordinal()], "In crystals");
                assertEquals(n / 10, roles[DePlan.Role.IO_OUT.ordinal()], "Out crystals");
                // one network: every crystal reaches every other
                Set<Integer> seen = new HashSet<>(List.of(0));
                List<Integer> todo = new ArrayList<>(List.of(0));
                while (!todo.isEmpty()) for (int j : net.get(todo.removeLast()).links()) if (seen.add(j)) todo.add(j);
                assertEquals(n, seen.size(), "crystals reached from the first of " + n);
            }
    }

    @Test
    void crystalNetworkLayoutsPutSourcesAndSinksOnlyWhenWorking() {
        for (int n : DePlan.NETWORK_SIZES) {
            List<PerfPlan.Placed> idle = PerfPlan.layout(kind("de_crystals_" + n)), work = PerfPlan.layout(kind("de_crystals_" + n + "_working"));
            assertEquals(0, idle.stream().filter(p -> p.block().equals(DePlan.SOURCE) || p.block().equals(DePlan.SINK)).count(), "idle " + n);
            assertEquals(n / 10, work.stream().filter(p -> p.block().equals(DePlan.SOURCE)).count(), "sources under the In crystals of " + n);
            assertEquals(n / 10 + n / 5, work.stream().filter(p -> p.block().equals(DePlan.SINK)).count(), "sinks of " + n);
            for (List<PerfPlan.Placed> l : List.of(idle, work)) {
                assertEquals(n, l.stream().filter(p -> p.block().matches("draconicevolution:wyvern_(relay|io|wireless)_crystal\\{tech_level:1b}")).count());
                for (PerfPlan.Placed p : l) assertTrue(p.z() >= 1, "nothing behind the camera: " + p);
            }
        }
    }

    @Test
    void generatorScenesSplitTheSinksFromTheGenerators() {
        // #518 follow-up: de_generators_working minus de_generator_sinks is the working generators' own cost
        String gen = "draconicevolution:generator[facing=north]";
        Map<String, Map<String, Long>> count = new LinkedHashMap<>();
        for (String n : List.of("de_generators", "de_generators_working", "de_generator_sinks", "de_generators_working_plain")) {
            Map<String, Long> c = new LinkedHashMap<>();
            for (PerfPlan.Placed p : PerfPlan.layout(kind(n))) c.merge((p.y() == 0 ? "under " : "") + p.block(), 1L, Long::sum);
            count.put(n, c);
        }
        long g = DePlan.GENERATORS;
        assertEquals(Map.of("under " + DePlan.POST, g, gen, g), count.get("de_generators"));
        assertEquals(Map.of("under " + DePlan.SINK, g, gen, g), count.get("de_generators_working"));
        assertEquals(Map.of("under " + DePlan.SINK, g), count.get("de_generator_sinks"), "the same sinks, no generator");
        assertEquals(Map.of("under " + DePlan.PLAIN_SINK, g, gen, g), count.get("de_generators_working_plain"), "a capacitor under each");
        assertFalse(DePlan.PLAIN_SINK.startsWith(DePlan.DA), "the plain sink is Draconic's capacitor (no block renderer), not a DA core");
        // the sinks stand where the working scene's do
        List<PerfPlan.Placed> work = PerfPlan.layout(kind("de_generators_working")).stream().filter(p -> p.y() == 0).toList();
        assertEquals(work, PerfPlan.layout(kind("de_generator_sinks")));
        for (String n : List.of("de_generator_sinks", "de_generators_working_plain")) {
            DePlan.Scene s = DePlan.scene(kind(n));
            assertTrue(s.working(), n);
            assertEquals(DePlan.GENERATORS, s.units(), n);
        }
    }

    @Test
    void draconicScenesFitTheirBoxes() {
        for (DePlan.Scene s : DePlan.SCENES.values()) {
            int[] b = DePlan.box(s);
            assertTrue(b[1] >= 0, s.name() + ": the box never reaches into the ground");
            for (PerfPlan.Placed p : DePlan.layout(s))
                assertTrue(p.x() > b[0] && p.x() < b[3] && p.y() >= b[1] && p.y() < b[4] && p.z() > b[2] && p.z() < b[5], s.name() + ": " + p + " in its box");
            int[] all = PerfPlan.allBox();
            for (int i = 0; i < 3; i++) assertTrue(all[i] <= b[i] && all[i + 3] >= b[i + 3], s.name() + " is in the server's force-loaded box");
        }
        DePlan.Scene core = DePlan.SCENES.get("de_energy_core");
        int[] b = DePlan.box(core);
        assertTrue(b[1] <= DePlan.CORE[1] - DePlan.SHELL && b[4] >= DePlan.CORE[1] + DePlan.SHELL, "the core's shell is in the box");
        assertTrue(DePlan.STABILIZER_DIST > DePlan.SHELL && DePlan.STABILIZER_DIST <= 16, "stabilizers outside the shell, in Draconic's reach");
        for (int[] g : DePlan.pylonGlass()) assertTrue(g[1] < b[4], "the pylon glass is in the box");
    }

    @Test
    void fusionCoresNeverReachEachOthersInjectors() {
        // a core takes every injector on its three-wide cross (within the injector range) that faces it
        List<int[]> u = DePlan.FUSION_UNITS;
        for (int a = 0; a < u.size(); a++)
            for (int b = 0; b < u.size(); b++) {
                if (a == b) continue;
                for (Object[] j : DePlan.INJECTORS) {
                    int x = u.get(a)[0] + (int) j[0], z = u.get(a)[1] + (int) j[1];
                    boolean onCross = Math.abs(x - u.get(b)[0]) <= 1 || Math.abs(z - u.get(b)[1]) <= 1;
                    assertFalse(onCross, "an injector of core " + a + " is on core " + b + "'s cross");
                }
            }
    }

    @Test
    void theSideBySideSceneHasAsManyOfEach() {
        List<PerfPlan.Placed> l = PerfPlan.layout(kind("de_vs_da_crystals"));
        long de = l.stream().filter(p -> p.block().startsWith("draconicevolution:") && p.block().contains("_crystal")).count();
        long da = l.stream().filter(p -> p.block().matches("draconicascension:[a-z]+_rift_crystal.*")).count();
        assertEquals(DePlan.SIDE_BY_SIDE, de);
        assertEquals(DePlan.SIDE_BY_SIDE, da);
        for (PerfPlan.Placed p : l) {
            if (p.block().startsWith("draconicevolution:") && p.block().contains("_crystal")) assertTrue(p.x() < 0, "Draconic's on the left: " + p);
            if (p.block().contains("_rift_crystal")) assertTrue(p.x() > 0, "DA's on the right: " + p);
        }
        assertEquals(1, l.stream().filter(p -> p.block().startsWith("draconicascension:creative_rift_crystal")).count(), "one Creative feeder");
        assertTrue(DePlan.SCENES.get("de_vs_da_crystals").bind(), "PerfWorld.bind puts the Rift Crystals on one channel");
    }

    @Test
    void theOneSidedScenesAreEachSideOfTheSideBySideOneAtTwoHundred() {
        List<PerfPlan.Placed> mixed = PerfPlan.layout(kind("de_vs_da_crystals"));
        List<PerfPlan.Placed> de = PerfPlan.layout(kind("de_crystals_only_200")), da = PerfPlan.layout(kind("da_crystals_only_200"));
        java.util.function.Predicate<PerfPlan.Placed> isDe = p -> p.block().startsWith("draconicevolution:") && p.block().contains("_crystal");
        java.util.function.Predicate<PerfPlan.Placed> isDa = p -> p.block().matches("draconicascension:[a-z]+_rift_crystal.*");
        assertEquals(DePlan.ONE_SIDE, de.stream().filter(isDe).count(), "Draconic crystals");
        assertEquals(0, de.stream().filter(isDa).count(), "no Rift Crystal on the Draconic side");
        assertEquals(DePlan.ONE_SIDE, da.stream().filter(isDa).count(), "Rift Crystals");
        assertEquals(0, da.stream().filter(p -> p.block().startsWith("draconicevolution:")).count(), "nothing of Draconic's on the DA side");
        for (PerfPlan.Placed p : de) assertTrue(p.x() < 0 && p.z() >= 1, "Draconic's on the left: " + p);
        for (PerfPlan.Placed p : da) assertTrue(p.x() > 0 && p.z() >= 1, "DA's on the right: " + p);
        // the same grid as the side-by-side scene: same start, same step, same pieces
        List<PerfPlan.Placed> mixedDa = mixed.stream().filter(isDa).toList(), onlyDa = da.stream().filter(isDa).toList();
        assertEquals(mixedDa.get(0).x(), onlyDa.get(0).x(), "the DA side starts at the same spot");
        assertEquals(mixedDa.get(0).z(), onlyDa.get(0).z());
        assertEquals(DePlan.CRYSTAL_STEP, onlyDa.get(1).x() - onlyDa.get(0).x(), "the same spacing");
        assertEquals(mixedDa.get(0).block(), onlyDa.get(0).block(), "one Creative feeder first");
        assertEquals(1, da.stream().filter(p -> p.block().startsWith("draconicascension:creative_rift_crystal")).count(), "one Creative feeder");
        assertEquals(mixedDa.get(1).block(), onlyDa.get(1).block(), "the rest Out, as in the side-by-side scene");
        int maxDeX = de.stream().filter(isDe).mapToInt(PerfPlan.Placed::x).max().orElseThrow();
        assertEquals(mixed.stream().filter(isDe).mapToInt(PerfPlan.Placed::x).max().orElseThrow(), maxDeX, "the DE side ends at the same column");
        List<DePlan.Crystal> net = DePlan.leftNetwork(DePlan.ONE_SIDE);
        assertEquals(DePlan.ONE_SIDE, net.size());
        for (DePlan.Crystal c : net) for (int j : c.links()) {
            DePlan.Crystal o = net.get(j);
            assertTrue(Math.hypot(c.x() - o.x(), c.z() - o.z()) <= DePlan.MAX_LINK_LENGTH, "links in Draconic's reach");
        }
        assertEquals(DePlan.ONE_SIDE / 10, de.stream().filter(p -> p.block().equals(DePlan.SOURCE)).count(), "a working network: sources");
        assertFalse(DePlan.SCENES.get("de_crystals_only_200").bind(), "no Rift Crystal to bind");
        assertTrue(DePlan.SCENES.get("da_crystals_only_200").bind(), "PerfWorld.bind puts the Rift Crystals on one channel");
        assertTrue(DePlan.SCENES.get("de_crystals_only_200").working() && DePlan.SCENES.get("da_crystals_only_200").working());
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

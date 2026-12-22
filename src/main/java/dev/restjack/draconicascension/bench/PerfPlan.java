package dev.restjack.draconicascension.bench;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dev tool (#382): the per-kind performance check, with no Minecraft classes so it is unit tested. Each {@link Kind} is
 * 200 of one heavy DA block (or group), built as {@code setblock} lines around the bench's rings ({@link #positions}).
 * The client FPS bench ({@code bench.client.ClientBench}, {@code -Pbench_perf}) measures each kind's frames; the
 * dedicated-server check ({@code bench.ServerBench}, {@code -Pserver_bench}) measures its server tick (MSPT). Both
 * build a kind with {@code bench.PerfWorld}. How to run them: docs/BENCH.md, "Per-kind check (#382)".
 * <p>
 * docs/PERF-INVENTORY.md lists every DA block and item, whether it draws or ticks, and which kind covers it; it is
 * made by the GameTest {@code perf_inventory_current}, which fails when a block or item that ticks or has a block
 * entity renderer is neither in a kind ({@link #covered}) nor in {@link #SKIPPED} with a reason.
 */
public final class PerfPlan {
    private PerfPlan() {}

    /** Client: the kinds to measure ("all" or a comma list), set by {@code -Pbench_perf=<kinds>}. */
    public static final String PROPERTY = "draconicascension.bench.perf";
    /** Dedicated server: the kinds to measure ("all" or a comma list), set by {@code -Pserver_bench=<kinds>}. */
    public static final String SERVER_PROPERTY = "draconicascension.serverbench";
    public static final String ALL = "all";

    /** Units per kind. */
    public static final int COUNT = 200;
    /** Server check: ticks of warm-up and of recording per kind (the client uses BenchPlan's seconds). */
    public static final int SERVER_WARMUP_TICKS = 200, SERVER_RECORD_TICKS = 600;
    /** Server check: the layouts are built round this block column (its chunks are force-loaded), on the ground. */
    public static final int SERVER_ORIGIN_X = 0, SERVER_ORIGIN_Z = 0;

    static final String DA = "draconicascension:";
    public static final List<String> T4 = List.of("drake", "wyvern", "draconic", "chaotic");
    public static final List<String> T5 = List.of("drake", "wyvern", "draconic", "chaotic", "creative");
    public static final List<String> TW = List.of("wyvern", "draconic", "chaotic", "creative");
    static final List<String> NO_TIER = List.of("");

    /** One block of a unit: offset from the unit's spot, and a setblock block argument ({@code {tier}}, {@code {tech}} filled in). */
    public record Part(int dx, int dy, int dz, String block) {}

    /** What a kind needs after its blocks are placed. */
    public enum Work {
        /** Nothing: placed and left alone. */
        NONE,
        /** As {@code /da devshowcase bind} does: one Rift channel, Weave links and sides, owners (bench player or a fake one). */
        BIND,
        /** Client only: Chaos Lance beams fired again and again, one per unit, no blocks. */
        LANCE_BEAMS,
        /**
         * #591: Crystal Quarries at work ({@link #QUARRY_JOBS}): each gets its ground, modules, full buffer and job from
         * {@code PerfWorld.work}. The client draws them in the swarm look Full, Light or Off for this run only.
         */
        QUARRIES_FULL, QUARRIES_LIGHT, QUARRIES_OFF,
        /** #592: as {@link #QUARRIES_FULL}, with no break particles, so their share of the frame shows. */
        QUARRIES_NO_BREAK,
        /**
         * #518: a Draconic Evolution scene ({@link DePlan}): its own layout, set up by {@code BenchDraconic} (links,
         * forming, fuel, the reactor's start). Measure only; nothing in Draconic changes.
         */
        DE;

        /** True for the working-quarry kinds (#591). */
        public boolean quarries() {
            return this == QUARRIES_FULL || this == QUARRIES_LIGHT || this == QUARRIES_OFF || this == QUARRIES_NO_BREAK;
        }

        /** #592: false for the working-quarry step that shows no break particles. */
        public boolean breakParticles() {
            return this != QUARRIES_NO_BREAK;
        }

        /** #591: the swarm look ("FULL", "LIGHT", "OFF", as {@code QuarryFrame.Look}) a working-quarry kind is drawn in; null for the rest. */
        public String quarryLook() {
            if (this == QUARRIES_NO_BREAK) return "FULL";
            return quarries() ? name().substring("QUARRIES_".length()) : null;
        }
    }

    /**
     * #591: one working quarry of the {@code quarries_working} kinds: its controller spot ({@code x}, {@code z}, relative
     * as in {@link #layout}) and the {@value #QUARRY_SIDE} x {@value #QUARRY_SIDE} area north of it (low corner
     * {@code areaX}, {@code areaZ}) that it works. A miner digs a stone mound there; {@code restore}: a Restore-only fill
     * of a walled pit there instead (the teal swarm).
     */
    public record QuarryJob(int x, int z, int areaX, int areaZ, boolean restore) {}

    /** #591: the side of a working quarry's area, and the gap from its casings to the area. */
    public static final int QUARRY_SIDE = 16;
    /**
     * #591: six Chaotic quarries in two rows of three ahead of the camera, the middle one of the near row restoring. Each
     * controller sits 3 blocks south of its area (its casings 1 block off it), so the camera looks past it at the work.
     * #592: each miner's area is one whole chunk (its corner on a multiple of {@value #QUARRY_SIDE} from the origin,
     * which both benches put on a chunk corner), so its job is one piece and no piece change falls in a recording. The
     * restoring pit stays where #591 put it, over four part chunks: on whole chunks of a flat world the world seed's
     * ground matches and Restore only has nothing to fill (it takes level ground, the pit's wall, only where the seed
     * check fails).
     */
    public static final List<QuarryJob> QUARRY_JOBS = quarryJobs();

    private static List<QuarryJob> quarryJobs() {
        List<QuarryJob> out = new ArrayList<>();
        for (int row = 0; row < 2; row++)
            for (int col = -1; col <= 1; col++) {
                boolean restore = row == 0 && col == 0;
                // #592: the miners on whole chunks; the pit where #591 put it, over part chunks (see above)
                int ax = restore ? -8 : 2 * QUARRY_SIDE * col, az = restore ? 12 : QUARRY_SIDE + 2 * QUARRY_SIDE * row;
                out.add(new QuarryJob(ax + QUARRY_SIDE / 2, az - 3, ax, az, restore));
            }
        return List.copyOf(out);
    }

    /** #591: seconds of work each mound (or pit) holds at the quarry's speed: more than a bench step (the client's 10 + 30 s, the server's 40 s). */
    public static final int QUARRY_SECONDS = 64;
    /** #591: a mound's (or pit's) height in blocks is held to this range, whatever the speed. */
    public static final int QUARRY_MIN_HIGH = 4, QUARRY_MAX_HIGH = 20;

    /** #591: the mound (or pit) height that keeps a quarry mining {@code blocksPerSecond} busy for {@link #QUARRY_SECONDS}. */
    public static int quarryHeight(double blocksPerSecond) {
        double layers = Math.ceil(Math.max(0, blocksPerSecond) * QUARRY_SECONDS / (QUARRY_SIDE * QUARRY_SIDE));
        return (int) Math.max(QUARRY_MIN_HIGH, Math.min(QUARRY_MAX_HIGH, layers));
    }

    /** #591: the restoring quarry's chests (offsets from its controller, beside its casings away from the area). */
    public static final List<int[]> QUARRY_CHESTS = List.of(new int[]{-2, 0, 0}, new int[]{2, 0, 0}, new int[]{0, 0, -2});

    /**
     * One measured kind: {@code count} units on the rings with {@code spacing} blocks between spots. Unit {@code i} is
     * {@code variants[i % variants]} in tier {@code tiers[(i / variants) % tiers]}; {@code first}, when not null,
     * replaces unit 0 (the Rift kind's Creative feeder). {@code client} / {@code server}: which checks run it.
     */
    public record Kind(String name, String what, int spacing, List<String> tiers, List<List<Part>> variants, List<Part> first,
                       Work work, boolean client, boolean server) {
        public int count() {
            if (work.quarries()) return QUARRY_JOBS.size(); // #591
            if (work == Work.DE) return DePlan.scene(this).units(); // #518
            return variants.isEmpty() ? (work == Work.LANCE_BEAMS ? COUNT : 0) : COUNT;
        }

        /** The parts of unit {@code i}, tier filled in. */
        public List<Part> unit(int i) {
            if (variants.isEmpty()) return List.of();
            if (i == 0 && first != null) return first;
            List<Part> v = variants.get(i % variants.size());
            String tier = tiers.get((i / variants.size()) % tiers.size());
            List<Part> out = new ArrayList<>(v.size());
            for (Part p : v) out.add(new Part(p.dx, p.dy, p.dz, fill(p.block, tier)));
            return out;
        }
    }

    /** {@code {tier}} and {@code {tech}} (Draconic Evolution's tech level: Drake 0 to Chaotic and Creative 3) in a block argument. */
    static String fill(String block, String tier) {
        int tech = switch (tier) {
            case "wyvern" -> 1;
            case "draconic" -> 2;
            case "chaotic", "creative" -> 3;
            default -> 0;
        };
        return block.replace("{tier}", tier).replace("{tech}", tech + "b");
    }

    private static Part p(int dx, int dy, int dz, String block) {
        return new Part(dx, dy, dz, block);
    }

    /** A one-block unit. */
    private static List<List<Part>> one(String block) {
        return List.of(List.of(p(0, 0, 0, block)));
    }

    private static Kind kind(String name, String what, int spacing, List<String> tiers, List<List<Part>> variants, Work work) {
        return new Kind(name, what, spacing, tiers, variants, null, work, true, true);
    }

    private static List<Part> glassWall(String block) {
        List<Part> out = new ArrayList<>();
        for (int y = 0; y < 3; y++) for (int x = 0; x < 3; x++) out.add(p(x, y, 0, block));
        return out;
    }

    private static final String STATUE = "[facing=north]", STATUE_ON = "[facing=north,powered=true,open=true]";

    /**
     * #596 follow-up: the end of a client kind's name that draws the Compact Energy Core's see-through shell from GPU
     * buffers for that kind only ({@code LookConfig.benchCoreGpuShell}, the config file is never changed), to compare
     * with the kind of the same name without it.
     */
    public static final String GPU_SHELL = "_gpushell";

    /** #596 follow-up: true for a kind that turns the core's GPU shell on for its run ({@link #GPU_SHELL}). */
    public static boolean gpuShell(Kind k) {
        return k.client() && k.name().endsWith(GPU_SHELL);
    }

    /**
     * #596 / the default-on switch: what a kind sets "GPU shell" to for its run ({@code LookConfig.benchCoreGpuShell}).
     * True for a {@link #GPU_SHELL} kind; false for the kind it is compared with (the same name without the end), so the
     * pair still compares off and on now that the setting is on by default; null (follow the setting) for every other kind.
     */
    public static Boolean benchGpuShell(Kind k) {
        if (gpuShell(k)) return Boolean.TRUE;
        String twin = k.name() + GPU_SHELL;
        return kinds().stream().anyMatch(o -> o.name().equals(twin) && gpuShell(o)) ? Boolean.FALSE : null;
    }

    /** Every kind, in run order: the empty baseline first. */
    public static List<Kind> kinds() {
        List<Kind> k = new ArrayList<>();
        k.add(kind("baseline", "nothing placed: the empty world", 2, NO_TIER, List.of(), Work.NONE));
        k.add(kind("statues", "Dragon Busts and Heads on a stone brick post, no signal", 2, T4, List.of(
                List.of(p(0, 0, 0, "minecraft:stone_bricks"), p(0, 1, 0, DA + "{tier}_dragon_bust" + STATUE)),
                List.of(p(0, 0, 0, "minecraft:stone_bricks"), p(0, 1, 0, DA + "{tier}_dragon_head" + STATUE))), Work.NONE));
        k.add(kind("statues_powered", "the same on a redstone block: the jaw opens and shuts every 10 ticks (a block state "
                + "change, so a chunk re-mesh)", 2, T4, List.of(
                List.of(p(0, 0, 0, "minecraft:redstone_block"), p(0, 1, 0, DA + "{tier}_dragon_bust" + STATUE_ON)),
                List.of(p(0, 0, 0, "minecraft:redstone_block"), p(0, 1, 0, DA + "{tier}_dragon_head" + STATUE_ON))), Work.NONE));
        k.add(kind("statues_on_pedestals", "Trophy Pedestals with a Dragon Bust on them (drawn by the pedestal's renderer)", 2, T4,
                one(DA + "{tier}_trophy_pedestal{item:{id:\"" + DA + "{tier}_dragon_bust\",count:1},spin:0b,face:2}"), Work.NONE));
        k.add(new Kind("rift_crystals", "Rift Crystals (portal ring and disc) on one channel: one Creative feeding, the rest Out",
                2, T4, one(DA + "{tier}_rift_crystal{tech_level:{tech},rc_set:{mode:1}}"),
                List.of(p(0, 0, 0, DA + "creative_rift_crystal{tech_level:3b,rc_set:{mode:0}}")), Work.BIND, true, true));
        String lever = "minecraft:lever[face=floor,facing=east,powered=true]";
        k.add(kind("weave", "Weave I/O (lever on, red In), Relays and Taps on lamps (red Out), linked in a chain per tier: beams "
                + "and traffic; Creative I/O and Relays (there is no Creative Tap) in every fifth and sixth spot", 3, T4, List.of(
                        List.of(p(0, 0, 0, lever), p(1, 0, 0, DA + "{tier}_weave_io")),
                        List.of(p(0, 0, 0, DA + "{tier}_weave_relay")),
                        List.of(p(0, 0, 0, "minecraft:redstone_lamp"), p(0, 1, 0, DA + "{tier}_weave_tap[facing=down]")),
                        List.of(p(0, 0, 0, DA + "{tier}_weave_relay")),
                        List.of(p(0, 0, 0, lever), p(1, 0, 0, DA + "creative_weave_io")),
                        List.of(p(0, 0, 0, DA + "creative_weave_relay"))), Work.BIND));
        k.add(kind("rift_chargers", "Rift Chargers, not linked", 2, T5, one(DA + "{tier}_rift_charger"), Work.NONE));
        k.add(kind("rift_tanks", "Rift Tanks on one public colour", 2, T4, one(DA + "{tier}_rift_tank{tank:{c:[I;14,14,11],scope:0}}"), Work.NONE));
        k.add(kind("rift_vaults", "Rift Vaults on one public key (their particles too)", 2, T5,
                one(DA + "{tier}_rift_vault[facing=north]{rv:{key:\"public/14.14.11\"}}"), Work.NONE));
        k.add(kind("fusion_conductors", "Fusion Conductors, idle", 2, NO_TIER, one(DA + "fusion_conductor"), Work.NONE));
        k.add(kind("solar_crystals", "Solar Crystals in the sun, not linked", 2, T5, one(DA + "{tier}_solar_crystal{tech_level:{tech}}"), Work.NONE));
        k.add(kind("celestial_manipulators", "Celestial Manipulators, idle", 2, TW, one(DA + "{tier}_celestial_manipulator"), Work.NONE));
        k.add(kind("launch_pads", "Launch Pads aimed south", 2, T5, one(DA + "{tier}_launch_pad[facing=south]"), Work.NONE));
        k.add(kind("elevators", "Elevator Crystal pairs, the second 4 up", 2, T5,
                List.of(List.of(p(0, 0, 0, DA + "{tier}_elevator_crystal"), p(0, 4, 0, DA + "{tier}_elevator_crystal"))), Work.NONE));
        List<Part> glyph = new ArrayList<>(List.of(p(0, 0, 0, DA + "{tier}_stone_glyph_tile[rune=2]"), p(1, 0, 0, DA + "{tier}_stone_glyph_tile"),
                p(0, 0, 1, DA + "{tier}_stone_glyph_tile"), p(1, 0, 1, DA + "{tier}_stone_glyph_tile"), p(0, 0, 2, "minecraft:redstone_block")));
        k.add(kind("glyph_squares", "2x2 Glyph squares lit by a redstone block at their south edge", 4, T4, List.of(glyph), Work.NONE));
        k.add(kind("joined_glass", "3x3 windows of Crystal Glass, Clear Crystal Glass and Tinted Crystal Glass (joined faces)", 5, T4, List.of(
                glassWall(DA + "{tier}_crystal_glass"), glassWall(DA + "{tier}_clear_crystal_glass"), glassWall(DA + "{tier}_tinted_crystal_glass")),
                Work.NONE));
        k.add(kind("pipes", "Decorative Pipe runs of three (two ends and a straight)", 5, T4, List.of(List.of(
                p(0, 0, 0, DA + "{tier}_decorative_pipe[east=pipe]"), p(1, 0, 0, DA + "{tier}_decorative_pipe[west=pipe,east=pipe]"),
                p(2, 0, 0, DA + "{tier}_decorative_pipe[west=pipe]"))), Work.NONE));
        k.add(new Kind("lance_beams", "Chaos Lance beams: one per unit, fired again as each fades (client only; the Laser "
                + "Drill's held beam is the same Rift beam effect)", 2, T4, List.of(), null, Work.LANCE_BEAMS, true, false));
        // the rest of the blocks that tick or draw, so every one is measured once (#382 "every DA block")
        k.add(kind("field_crystals", "Field Crystals, not linked", 2, T5, one(DA + "{tier}_field_crystal{tech_level:{tech}}"), Work.NONE));
        k.add(kind("ward_crystals", "Ward Crystals, not linked", 2, T5, one(DA + "{tier}_ward_crystal{tech_level:{tech}}"), Work.NONE));
        k.add(kind("rift_magnets", "Rift Magnets, not linked", 2, T4, one(DA + "{tier}_rift_magnet"), Work.NONE));
        k.add(kind("mob_grinders", "Mob Grinders with no mob in reach", 2, TW, one(DA + "{tier}_mob_grinder"), Work.NONE));
        k.add(kind("soul_spawners", "Soul Spawners with no soul", 2, TW, one(DA + "{tier}_soul_spawner"), Work.NONE));
        k.add(kind("compact_generators", "Compact Generators with no fuel", 2, T5, one(DA + "{tier}_compact_generator"), Work.NONE));
        k.add(kind("compact_cores", "Compact Energy Cores, empty", 2, T5, one(DA + "{tier}_compact_energy_core"), Work.NONE));
        k.add(new Kind("compact_cores_gpushell", "the same cores with the Compact Energy Core's GPU shell on for this run "
                + "(client only, #596)", 2, T5, one(DA + "{tier}_compact_energy_core"), null, Work.NONE, true, false));
        k.add(kind("portal_pedestals", "Portal Pedestals, no portal open", 2, T5, one(DA + "{tier}_dislocator_pedestal"), Work.NONE));
        k.add(kind("rift_devices", "Rift Meters, Rift Terminals and Rift Nexuses, on the bench channel", 2, NO_TIER, List.of(
                List.of(p(0, 0, 0, DA + "rift_meter")), List.of(p(0, 0, 0, DA + "rift_terminal")), List.of(p(0, 0, 0, DA + "chaotic_rift_nexus"))),
                Work.BIND));
        k.add(kind("chaos_machines", "Chaos Cruxes, Chaos Feeders and Crystal Catalysts, idle", 2, NO_TIER, List.of(
                List.of(p(0, 0, 0, DA + "chaos_crux")), List.of(p(0, 0, 0, DA + "chaos_feeder")),
                List.of(p(0, 0, 0, DA + "crystal_catalyst{tech_level:1b}"))), Work.NONE));
        k.add(kind("sensors", "Sensors with nothing in reach", 2, T4, one(DA + "{tier}_sensor"), Work.NONE));
        k.add(kind("core_monitors", "Crystal Network Monitors with nothing to watch", 2, NO_TIER, one(DA + "core_monitor"), Work.NONE));
        k.add(kind("enchanters", "Draconic Enchanters, empty", 2, T4, one(DA + "{tier}_enchanter"), Work.NONE)); // #422; #602: Drake
        k.add(kind("repair_stations", "Repair Stations with nothing in the slot (#421)", 2, T4, // #602: Drake
                one(DA + "{tier}_repair_station"), Work.NONE));
        k.add(kind("disenchanters", "Disenchanters with nothing in the slot (#499)", 2, T4, // #602: Drake
                one(DA + "{tier}_disenchanter"), Work.NONE));
        List<Part> quarry = new ArrayList<>(); // #511: a formed Crystal Quarry with no job (its tick checks the 3x3 and idles)
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                quarry.add(p(dx, 0, dz, dx == 0 && dz == 0 ? DA + "{tier}_quarry_controller" : DA + "quarry_casing"));
        quarry.add(p(0, 1, 0, DA + "quarry_crystal"));
        k.add(kind("quarries", "Crystal Quarries, formed, no job (#511; perf_quarry_working measures them mining)", 4, T5, List.of(quarry), Work.NONE));
        // #591: Chaotic quarries really mining (3 heads, a full buffer, everything mined voided by a Filter), one filling a pit (Restore)
        List<List<Part>> chaoticQuarry = List.of(quarry);
        String working = QUARRY_JOBS.size() + " Chaotic Crystal Quarries at work with 2 Extra Heads (3 heads), a full buffer: "
                + (QUARRY_JOBS.size() - 1) + " dig stone mounds (what they mine is voided), one fills a walled pit (Restore)";
        k.add(new Kind("quarries_working", working + "; the swarm look on Full (#591)", 0, List.of("chaotic"), chaoticQuarry, null,
                Work.QUARRIES_FULL, true, true));
        k.add(new Kind("quarries_working_light", working + "; the swarm look on Light (client only, #591)", 0, List.of("chaotic"),
                chaoticQuarry, null, Work.QUARRIES_LIGHT, true, false));
        k.add(new Kind("quarries_working_off", working + "; the swarm look Off: each head's beam only (client only, #591)", 0,
                List.of("chaotic"), chaoticQuarry, null, Work.QUARRIES_OFF, true, false));
        k.add(new Kind("quarries_working_nobreak", working + "; the swarm look on Full with no break particles, to measure their share (client only, #592)",
                0, List.of("chaotic"), chaoticQuarry, null, Work.QUARRIES_NO_BREAK, true, false));
        k.add(kind("chrono_crystals", "Chrono Crystals with nothing in reach (#512; perf_chrono_working measures them speeding up furnaces and crops)",
                2, T5, one(DA + "{tier}_chrono_crystal"), Work.NONE));
        // #518: Draconic Evolution's own blocks (bench/DePlan): crystal networks, an energy core, a reactor, fusion, generators
        String deNet = "Wyvern Relay, I/O and Wireless crystals (3:1:1) on a grid, each linked to its neighbours";
        k.add(new Kind("de_crystals_50", "50 " + deNet + ", no energy (#518)", 0, NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_crystals_50_working", "the same 50, Creative OP Capacitors under the In crystals and Creative Compact "
                + "Cores under the Out crystals and as the wireless receivers: energy flowing (#518)", 0, NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_crystals_100", "100 " + deNet + ", no energy (#518)", 0, NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_crystals_100_working", "the same 100, energy flowing (#518)", 0, NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_crystals_200", "200 " + deNet + ", no energy (#518)", 0, NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_crystals_200_working", "the same 200, energy flowing (#518)", 0, NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_energy_core", "a tier " + DePlan.CORE_TIER + " Energy Core, formed, with 4 stabilizers and 2 pylons, "
                + "nothing in or out (#518)", 0, NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_energy_core_working", "the same core: a Creative OP Capacitor fills it through the In pylon, a Creative "
                + "Compact Core empties it through the Out pylon (#518)", 0, NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_reactor", "a Draconic Reactor, formed and cold (4 stabilizers, an injector fed by a 2M OP/t capacitor, "
                + "5184 fuel; #518)", 0, NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_reactor_running", "the same reactor running, its field held by the injector, nothing drawn from it (#518)",
                0, NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_fusion", DePlan.FUSION_UNITS.size() + " Fusion Crafting Cores with 7 Wyvern injectors each, empty (#518)",
                0, NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_fusion_working", "the same, each crafting 4 Awakened Draconium Blocks, the injectors charged by Creative "
                + "OP Capacitors under them (#518)", 0, NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_generators", DePlan.GENERATORS + " Draconic Generators with no fuel (#518)", 0, NO_TIER, List.of(), null,
                Work.DE, true, true));
        k.add(new Kind("de_generators_working", "the same with coal, each pushing into a Creative Compact Core under it (#518)", 0,
                NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_generator_sinks", "de_generators_working's " + DePlan.GENERATORS + " Creative Compact Cores alone, no "
                + "generator over them: working generators cost de_generators_working minus this (#518)", 0, NO_TIER, List.of(), null,
                Work.DE, true, true));
        k.add(new Kind("de_generator_sinks_gpushell", "the same " + DePlan.GENERATORS + " Creative Compact Cores with the GPU "
                + "shell on for this run (client only, #596)", 0, NO_TIER, List.of(), null, Work.DE, true, false));
        k.add(new Kind("de_generators_working_plain", "the same " + DePlan.GENERATORS + " generators with coal, each pushing into a "
                + "Creative OP Capacitor under it (a sink with no block renderer; #518)", 0, NO_TIER, List.of(), null, Work.DE, true, true));
        k.add(new Kind("de_vs_da_crystals", DePlan.SIDE_BY_SIDE + " Draconic crystals (the de_crystals_100_working network) left of "
                + "the view and " + DePlan.SIDE_BY_SIDE + " DA Rift Crystals on one channel (a Creative feeding, the rest Out) right of "
                + "it, for the FPS overlay (client only, #518)", 0, NO_TIER, List.of(), null, Work.DE, true, false));
        k.add(new Kind("de_crystals_only_200", DePlan.ONE_SIDE + " Draconic crystals only, a working network laid out as "
                + "de_vs_da_crystals' left side (client only, #518)", 0, NO_TIER, List.of(), null, Work.DE, true, false));
        k.add(new Kind("da_crystals_only_200", DePlan.ONE_SIDE + " DA Rift Crystals only, on one channel (a Creative feeding, the "
                + "rest Out), laid out as de_vs_da_crystals' right side (client only, #518)", 0, NO_TIER, List.of(), null, Work.DE, true, false));
        return List.copyOf(k);
    }

    /**
     * Blocks and items that tick or have a renderer but are not in a kind, and why. Keys are regular expressions on
     * the id path; each must match at least one id (the inventory GameTest checks).
     */
    public static final Map<String, String> SKIPPED = skipped();

    private static Map<String, String> skipped() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("decorative_crystal", "measured by the crystal steps of the FPS bench (deco_200_still, deco_200_animated; #365)");
        m.put("companion_charger", "one entity box search a second, and while it holds a seed a little energy a tick; nothing more to measure per block"); // #613
        m.put("dislocator_pedestal_portal", "a portal cell: only a Portal Pedestal with a linked point opens one (no clean way to hold 200 open)");
        m.put(".*rift_lamp", "a lamp: its only tick is the vanilla lamp's short delay when its signal goes off; nothing runs while it stands");
        m.put(".*_(dislocator|rift)_tablet", "ticks only while a player carries it (one player in a bench); no world cost per placed block");
        m.put(".*_shield_gauntlet", "ticks only while a player carries it, and then only drops a stale shield look (#501); no world cost");
        m.put("creative_rift_void_crystal", "the Creative Rift Crystal's Void form as an item; placed it is a creative_rift_crystal (rift_crystals), and "
                + "its item renderer only draws in a hand or an inventory");
        m.put("laser_drill.*|.*_laser_drill", "its beam follows the player holding it: one beam in a bench with one player; lance_beams draws the same Rift beam effect 200 times");
        return m;
    }

    /** The kinds a property value names: "all" (or empty) for every kind of that check; else a comma list of names. */
    public static List<Kind> select(String value, boolean server) {
        List<Kind> all = kinds().stream().filter(k -> server ? k.server : k.client).toList();
        if (value == null || value.isBlank() || value.trim().equalsIgnoreCase(ALL) || value.trim().equals("true")) return all;
        Set<String> want = new LinkedHashSet<>();
        for (String s : value.split(",")) if (!s.isBlank()) want.add(s.trim());
        List<Kind> out = new ArrayList<>();
        if (!want.contains("baseline")) out.add(all.get(0)); // every run measures the empty world first, to compare against
        for (String name : want) {
            Kind k = all.stream().filter(x -> x.name.equals(name)).findFirst().orElse(null);
            if (k == null) throw new IllegalArgumentException("no " + (server ? "server" : "client") + " bench kind " + name);
            out.add(k);
        }
        return out;
    }

    /** The bench ring centre (blocks ahead along +z) for this spacing: BenchPlan's for 2, further out for wider spacing. */
    public static int centerZ(int spacing) {
        if (spacing <= 2) return BenchPlan.CENTER_Z;
        double rMax = 0;
        for (int[] q : rings(spacing, COUNT)) rMax = Math.max(rMax, q[2] / 2.0);
        return Math.max(BenchPlan.CENTER_Z, (int) Math.ceil(rMax) + 3);
    }

    /** Unit spots for this spacing: {x, z} relative to the camera's ground block (z ahead), the inner ring first. */
    public static List<int[]> positions(int spacing, int count) {
        int cz = centerZ(spacing);
        List<int[]> out = new ArrayList<>();
        for (int[] q : rings(spacing, count)) out.add(new int[]{q[0], q[1] + cz});
        return out;
    }

    /**
     * Rings round (0, 0): first radius 1.5 x spacing, then a ring every {@code spacing}, a spot every {@code spacing}
     * along it, every other ring turned half a step: {x, z, 2 x radius}. With spacing 2 these are BenchPlan's rings.
     */
    static List<int[]> rings(int spacing, int count) {
        List<int[]> out = new ArrayList<>(count);
        Set<Long> seen = new HashSet<>();
        for (int ring = 0; out.size() < count; ring++) {
            double r = 1.5 * spacing + ring * spacing;
            int n = (int) Math.floor(2 * Math.PI * r / spacing);
            for (int j = 0; j < n && out.size() < count; j++) {
                double a = 2 * Math.PI * (j + 0.5 * (ring % 2)) / n;
                int x = (int) Math.floor(0.5 + r * Math.cos(a));
                int z = (int) Math.floor(r * Math.sin(a));
                if (!seen.add(((long) x << 32) ^ (z & 0xFFFFFFFFL))) continue;
                out.add(new int[]{x, z, (int) Math.round(2 * r)});
            }
        }
        return out;
    }

    /** A placed block: world-relative x, y, z (y from the ground's top face) and the setblock block argument. */
    public record Placed(int x, int y, int z, String block) {}

    /** A kind's unit spots: {x, z} relative to the camera's ground block; the rings, or the working quarries' own spots (#591). */
    public static List<int[]> spots(Kind k) {
        if (k.work == Work.DE) return List.of(); // #518: DePlan places them
        if (k.work.quarries()) return QUARRY_JOBS.stream().map(j -> new int[]{j.x(), j.z()}).toList();
        return positions(k.spacing, k.count());
    }

    /** Every block a kind places, in order, relative to the camera's ground block (origin x, z) and the ground y 0. */
    public static List<Placed> layout(Kind k) {
        if (k.work == Work.DE) return DePlan.layout(DePlan.scene(k)); // #518
        List<Placed> out = new ArrayList<>();
        List<int[]> spots = spots(k);
        for (int i = 0; i < k.count() && !k.variants.isEmpty(); i++)
            for (Part p : k.unit(i)) out.add(new Placed(spots.get(i)[0] + p.dx, p.dy, spots.get(i)[1] + p.dz, p.block));
        return out;
    }

    /** The {@code setblock} lines for a kind, the ground's top face at {@code y}, the camera's ground block at (x, z). */
    public static List<String> commands(Kind k, int x, int y, int z) {
        List<String> out = new ArrayList<>();
        for (Placed b : layout(k)) out.add("setblock " + (x + b.x) + " " + (y + b.y) + " " + (z + b.z) + " " + b.block);
        return out;
    }

    /**
     * The box a kind's blocks fill: {minX, minY, minZ, maxX, maxY, maxZ}, relative as in {@link #layout}; null when empty.
     * #591: a working-quarry kind's box also holds its work areas ({@link #quarryArea}) and the restoring quarry's chests.
     */
    public static int[] box(Kind k) {
        if (k.work == Work.DE) return DePlan.box(DePlan.scene(k)); // #518: with the shell and glass BenchDraconic adds
        List<Placed> l = new ArrayList<>(layout(k));
        if (l.isEmpty()) return null;
        if (k.work.quarries())
            for (QuarryJob j : QUARRY_JOBS) {
                int[] a = quarryArea(j);
                l.add(new Placed(a[0], a[1], a[2], ""));
                l.add(new Placed(a[3], a[4], a[5], ""));
                if (j.restore) for (int[] c : QUARRY_CHESTS) l.add(new Placed(j.x + c[0], c[1], j.z + c[2], ""));
            }
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Placed p : l) {
            b[0] = Math.min(b[0], p.x);
            b[1] = Math.min(b[1], p.y);
            b[2] = Math.min(b[2], p.z);
            b[3] = Math.max(b[3], p.x);
            b[4] = Math.max(b[4], p.y);
            b[5] = Math.max(b[5], p.z);
        }
        return b;
    }

    /**
     * #591: the blocks a working quarry's area may hold at most, relative as in {@link #layout}: {minX, minY, minZ, maxX,
     * maxY, maxZ}, its ring of one block round it (the restoring pit's wall) and {@link #QUARRY_MAX_HIGH} up.
     */
    public static int[] quarryArea(QuarryJob j) {
        return new int[]{j.areaX - 1, 0, j.areaZ - 1, j.areaX + QUARRY_SIDE, QUARRY_MAX_HIGH - 1, j.areaZ + QUARRY_SIDE};
    }

    /** The box every kind fits in (for the server's force-loaded chunks), relative as in {@link #layout}. */
    public static int[] allBox() {
        int[] all = null;
        for (Kind k : kinds()) {
            int[] b = box(k);
            if (b == null) continue;
            if (all == null) all = b.clone();
            else for (int i = 0; i < 6; i++) all[i] = i < 3 ? Math.min(all[i], b[i]) : Math.max(all[i], b[i]);
        }
        return all;
    }

    private static final Pattern DA_ID = Pattern.compile("draconicascension:([a-z0-9_]+)");

    /** DA block ids (paths) a kind places, every tier. */
    public static Set<String> blockIds(Kind k) {
        Set<String> out = new TreeSet<>();
        for (Placed p : layout(k)) {
            Matcher m = DA_ID.matcher(p.block);
            if (m.lookingAt()) out.add(m.group(1));
        }
        return out;
    }

    /** Every DA block id a kind places, with the kinds that place it. */
    public static Map<String, List<String>> covered() {
        Map<String, List<String>> out = new java.util.TreeMap<>();
        for (Kind k : kinds()) {
            if (k.work == Work.DE) continue; // #518: DA blocks there are sources, sinks or the side-by-side comparison, not what is measured
            for (String id : blockIds(k)) out.computeIfAbsent(id, x -> new ArrayList<>()).add(k.name);
        }
        return out;
    }

    /**
     * What the registries can't show: items that draw a client effect in the world (regex on the id path to what it
     * draws). The inventory adds it to the item's Draws.
     */
    public static final Map<String, String> EFFECTS = Map.of(".*_chaos_lance", "beam (Rift beam effect)", ".*_laser_drill", "beam (Rift beam effect)");

    /** The {@link #EFFECTS} entry for an item id, or null. */
    public static String effect(String id) {
        for (var e : EFFECTS.entrySet()) if (id.matches(e.getKey())) return e.getValue();
        return null;
    }

    /** Item ids (paths, regex) a kind covers that place no block: the lance beams step covers the Chaos Lances. */
    public static final Map<String, String> ITEM_KINDS = Map.of(".*_chaos_lance", "lance_beams");

    /** The kind names, for the scripts' --only check and the docs. */
    public static List<String> names() {
        return kinds().stream().map(Kind::name).toList();
    }

    /** The {@link SKIPPED} reason for an id, or null. */
    public static String skipReason(String id) {
        for (var e : SKIPPED.entrySet()) if (id.matches(e.getKey())) return e.getValue();
        return null;
    }

    /** The {@link ITEM_KINDS} kind for an item id, or null. */
    public static String itemKind(String id) {
        for (var e : ITEM_KINDS.entrySet()) if (id.matches(e.getKey())) return e.getValue();
        return null;
    }

    /** For tests: the spots a kind's units take, as "x,z" keys per unit. */
    static List<Set<String>> footprints(Kind k) {
        List<Set<String>> out = new ArrayList<>();
        List<int[]> spots = spots(k);
        for (int i = 0; i < k.count() && !k.variants.isEmpty(); i++) {
            Set<String> f = new HashSet<>();
            for (Part p : k.unit(i)) f.add((spots.get(i)[0] + p.dx) + "," + (spots.get(i)[1] + p.dz));
            out.add(f);
        }
        return out;
    }
}

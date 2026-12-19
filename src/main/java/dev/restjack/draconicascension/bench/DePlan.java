package dev.restjack.draconicascension.bench;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dev tool (#518): the Draconic Evolution scenes of the per-kind bench, with no Minecraft classes so they are unit
 * tested. Measure only: DE is used as it is, through its public blocks and tiles. Each {@link Scene} is one
 * {@link PerfPlan.Kind} with {@link PerfPlan.Work#DE}: its blocks ({@link #layout}) are plain {@code setblock} lines
 * like every other kind; what a setblock line cannot give (crystal links, the energy core's shell and forming, the
 * pylons' glass, the reactor's start, fusion items, generator fuel) is done by {@code bench.BenchDraconic} on the
 * server thread. Positions are relative to the camera's ground block (x, z; z ahead) and the first air layer (y 0).
 * <p>
 * Energy for the working scenes comes from Draconic's Creative OP Capacitors (their rate set per block in its NBT) and
 * goes into DA's Creative Compact Energy Cores, which never fill. Both are scaffolding: they tick too, and are measured
 * in their own rows of the GameTest.
 */
public final class DePlan {
    private DePlan() {}

    static final String DE = "draconicevolution:";
    static final String DA = PerfPlan.DA;
    /** The stand under a crystal or machine that has no source or sink under it. */
    static final String POST = "minecraft:stone";
    /** A source: Draconic's Creative OP Capacitor at 1M OP/t (its default 1G OP/t is set per block, never in config). */
    static final String SOURCE = DE + "creative_op_capacitor{bc_managed_data:{power_rate:1000000L}}";
    /** A sink that never fills (DA, #181). */
    static final String SINK = DA + "creative_compact_energy_core";

    /** What a scene is. */
    public enum Type {
        CRYSTALS, CORE, REACTOR, FUSION, GENERATORS,
        /** The working generators' sinks alone: no generator over them (#518 follow-up: the sinks' own cost). */
        GENERATOR_SINKS,
        /** Working generators pushing into a sink with no block renderer: a Creative OP Capacitor (#518 follow-up). */
        GENERATORS_PLAIN,
        DE_VS_DA, DE_SIDE, DA_SIDE
    }

    /** One DE kind: {@code units} of its {@code type}, idle or {@code working}; {@code bind}: DA Rift Crystals to bind (client scene). */
    public record Scene(String name, Type type, int units, boolean working, boolean bind) {}

    /** Crystal network sizes (#518: 50 to 200 crystals). */
    public static final List<Integer> NETWORK_SIZES = List.of(50, 100, 200);
    /** Grid step of the crystal networks and generators. */
    public static final int CRYSTAL_STEP = 3, GENERATOR_STEP = 2, GENERATORS = 200;
    /** Crystals on each side of the client scene (DE on the left, DA on the right). */
    public static final int SIDE_BY_SIDE = 100;
    /** Crystals in each one-sided client scene (follow-up to #518): only DE's side, or only DA's, with the same spacing. */
    public static final int ONE_SIDE = 200;

    private static Map<String, Scene> scenes() {
        Map<String, Scene> m = new LinkedHashMap<>();
        for (int n : NETWORK_SIZES) {
            put(m, new Scene("de_crystals_" + n, Type.CRYSTALS, n, false, false));
            put(m, new Scene("de_crystals_" + n + "_working", Type.CRYSTALS, n, true, false));
        }
        put(m, new Scene("de_energy_core", Type.CORE, 1, false, false));
        put(m, new Scene("de_energy_core_working", Type.CORE, 1, true, false));
        put(m, new Scene("de_reactor", Type.REACTOR, 1, false, false));
        put(m, new Scene("de_reactor_running", Type.REACTOR, 1, true, false));
        put(m, new Scene("de_fusion", Type.FUSION, FUSION_UNITS.size(), false, false));
        put(m, new Scene("de_fusion_working", Type.FUSION, FUSION_UNITS.size(), true, false));
        put(m, new Scene("de_generators", Type.GENERATORS, GENERATORS, false, false));
        put(m, new Scene("de_generators_working", Type.GENERATORS, GENERATORS, true, false));
        put(m, new Scene("de_generator_sinks", Type.GENERATOR_SINKS, GENERATORS, true, false));
        put(m, new Scene("de_generator_sinks_gpushell", Type.GENERATOR_SINKS, GENERATORS, true, false)); // #596: GPU shell on
        put(m, new Scene("de_generators_working_plain", Type.GENERATORS_PLAIN, GENERATORS, true, false));
        put(m, new Scene("de_vs_da_crystals", Type.DE_VS_DA, 2 * SIDE_BY_SIDE, true, true));
        put(m, new Scene("de_crystals_only_200", Type.DE_SIDE, ONE_SIDE, true, false));
        put(m, new Scene("da_crystals_only_200", Type.DA_SIDE, ONE_SIDE, true, true));
        return m;
    }

    private static void put(Map<String, Scene> m, Scene s) {
        m.put(s.name, s);
    }

    /** The scene of a DE kind; throws for any other kind. */
    public static Scene scene(PerfPlan.Kind k) {
        Scene s = SCENES.get(k.name());
        if (s == null || k.work() != PerfPlan.Work.DE) throw new IllegalArgumentException("not a DE bench kind: " + k.name());
        return s;
    }

    // ------------------------------------------------------------------ crystal networks

    /** A crystal's job in a network. */
    public enum Role { RELAY, IO_IN, IO_OUT, WIRELESS }

    /**
     * One crystal of a network: its spot (y 1, on whatever stands at y 0 under it), its role, and the crystals it links
     * to (indexes; each link is listed on both ends). {@code receiver}: for a wireless crystal, the spot of its one
     * receiver (a sink, working networks only), else null.
     */
    public record Crystal(int x, int y, int z, Role role, List<Integer> links, int[] receiver) {}

    /** The Wyvern tier (tech level 1): relays link up to 16, I/O up to 3, range 64; every link here is shorter than 10. */
    public static final String TIER = "wyvern";
    public static final int MAX_LINK_LENGTH = 10;

    /**
     * A network of {@code n} Wyvern crystals on a square grid {@value #CRYSTAL_STEP} apart, starting {@code z0} ahead and
     * {@code x0} across (low corner). Every fifth crystal (index 2 of 5) is an I/O crystal (In and Out turn about per
     * group of five), index 4 of 5 a wireless crystal, the rest relays. Each relay links to the next relay of its row and
     * the relay below it (when that is a relay); each I/O and wireless crystal links to the relay beside it in its row.
     */
    public static List<Crystal> network(int n, int x0, int z0, int cols, boolean working) {
        List<Crystal> out = new ArrayList<>(n);
        List<List<Integer>> links = new ArrayList<>();
        for (int i = 0; i < n; i++) links.add(new ArrayList<>());
        for (int i = 0; i < n; i++) {
            Role r = role(i);
            if (r != Role.RELAY) { // the relay beside it in its row (both neighbours are relays; one is in the row)
                int j = i % cols > 0 ? i - 1 : i + 1;
                if (j < n && role(j) == Role.RELAY) link(links, i, j);
                else if (i - cols >= 0 && role(i - cols) == Role.RELAY) link(links, i, i - cols);
                continue;
            }
            int row = i / cols;
            for (int j = i + 1; j < n && j / cols == row; j++)
                if (role(j) == Role.RELAY) {
                    link(links, i, j);
                    break;
                }
            if (i + cols < n && role(i + cols) == Role.RELAY) link(links, i, i + cols);
        }
        for (int i = 0; i < n; i++) {
            int x = x0 + (i % cols) * CRYSTAL_STEP, z = z0 + (i / cols) * CRYSTAL_STEP;
            int[] rx = role(i) == Role.WIRELESS && working ? new int[]{x + 1, 0, z} : null;
            out.add(new Crystal(x, 1, z, role(i), List.copyOf(links.get(i)), rx));
        }
        return out;
    }

    private static void link(List<List<Integer>> links, int a, int b) {
        if (!links.get(a).contains(b)) links.get(a).add(b);
        if (!links.get(b).contains(a)) links.get(b).add(a);
    }

    /** The role of crystal {@code i}: see {@link #network}. */
    public static Role role(int i) {
        return switch (i % 5) {
            case 2 -> (i / 5) % 2 == 0 ? Role.IO_IN : Role.IO_OUT;
            case 4 -> Role.WIRELESS;
            default -> Role.RELAY;
        };
    }

    /** Grid columns for a network of {@code n}. */
    public static int columns(int n) {
        return (int) Math.ceil(Math.sqrt(n));
    }

    /** The bench network of {@code n} crystals, centred ahead of the camera. */
    public static List<Crystal> network(int n, boolean working) {
        int cols = columns(n);
        return network(n, -((cols - 1) * CRYSTAL_STEP) / 2, 4, cols, working);
    }

    /** The DE network of the client scene: {@link #SIDE_BY_SIDE} crystals, left of the camera's line. */
    public static List<Crystal> leftNetwork() {
        return leftNetwork(SIDE_BY_SIDE);
    }

    /** A working network of {@code n} crystals laid out as the client scene's left side (its right edge 3 left of the camera). */
    public static List<Crystal> leftNetwork(int n) {
        int cols = columns(n);
        return network(n, -3 - (cols - 1) * CRYSTAL_STEP, 4, cols, true);
    }

    /** The block a crystal of this role is. */
    static String crystalBlock(Role r) {
        String type = switch (r) {
            case RELAY -> "relay";
            case IO_IN, IO_OUT -> "io";
            case WIRELESS -> "wireless";
        };
        return DE + TIER + "_" + type + "_crystal{tech_level:1b}";
    }

    /** What stands under a crystal: a source under an In crystal and a sink under an Out crystal when working, else stone. */
    static String under(Crystal c, boolean working) {
        if (!working) return POST;
        return switch (c.role) {
            case IO_IN -> SOURCE;
            case IO_OUT -> SINK;
            default -> POST;
        };
    }

    private static void network(List<PerfPlan.Placed> out, List<Crystal> net, boolean working) {
        for (Crystal c : net) {
            out.add(new PerfPlan.Placed(c.x, 0, c.z, under(c, working)));
            out.add(new PerfPlan.Placed(c.x, c.y, c.z, crystalBlock(c.role)));
            if (c.receiver != null) out.add(new PerfPlan.Placed(c.receiver[0], c.receiver[1], c.receiver[2], SINK));
        }
    }

    // ------------------------------------------------------------------ energy core

    /** The Energy Core's tier: 4 (a 5x5x5 shell of Draconium and Redstone blocks, normal stabilizers). */
    public static final int CORE_TIER = 4;
    /** The core's spot, its stabilizers' distance (round the y axis) and the shell's reach round the core. */
    public static final int[] CORE = {0, 4, 16};
    public static final int STABILIZER_DIST = 6, SHELL = 2;
    /** Two pylons ahead of the core, each with glass on top ({@code BenchDraconic} puts it there): In (west) and Out (east). */
    public static final int[] PYLON_IN = {-4, 0, 7}, PYLON_OUT = {4, 0, 7};

    private static void core(List<PerfPlan.Placed> out, boolean working) {
        int x = CORE[0], y = CORE[1], z = CORE[2];
        out.add(new PerfPlan.Placed(x, y, z, DE + "energy_core"));
        for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}})
            out.add(new PerfPlan.Placed(x + d[0] * STABILIZER_DIST, y, z + d[1] * STABILIZER_DIST, DE + "energy_core_stabilizer"));
        out.add(new PerfPlan.Placed(PYLON_IN[0], PYLON_IN[1], PYLON_IN[2], DE + "energy_pylon"));
        out.add(new PerfPlan.Placed(PYLON_OUT[0], PYLON_OUT[1], PYLON_OUT[2], DE + "energy_pylon"));
        if (working) {
            out.add(new PerfPlan.Placed(PYLON_IN[0] - 1, PYLON_IN[1], PYLON_IN[2], SOURCE));
            out.add(new PerfPlan.Placed(PYLON_OUT[0] + 1, PYLON_OUT[1], PYLON_OUT[2], SINK));
        }
    }

    // ------------------------------------------------------------------ reactor

    /** The reactor core's spot; stabilizers 6 away round the y axis facing it, an injector 6 above facing down. */
    public static final int[] REACTOR = {0, 6, 18};
    public static final int REACTOR_DIST = 6;
    /** Fuel: 4 blocks of Awakened Draconium (5184), as the reactor showcase (da:reactor_test). */
    public static final double REACTOR_FUEL = 5184;
    /** The injector's Creative OP Capacitor rate: 2M OP/t, as the reactor showcase (its default 1G OP/t is too much). */
    public static final long REACTOR_FIELD_RATE = 2_000_000L;

    private static void reactor(List<PerfPlan.Placed> out) {
        int x = REACTOR[0], y = REACTOR[1], z = REACTOR[2], d = REACTOR_DIST;
        out.add(new PerfPlan.Placed(x, y, z, DE + "reactor_core{bc_managed_data:{reactable_fuel:" + REACTOR_FUEL + "d}}"));
        // Draconic's saved facing (bc_managed_data.facing): 0 down, 2 north, 3 south, 4 west, 5 east
        out.add(new PerfPlan.Placed(x, y, z - d, DE + "reactor_stabilizer{bc_managed_data:{facing:{value:3b}}}"));
        out.add(new PerfPlan.Placed(x, y, z + d, DE + "reactor_stabilizer{bc_managed_data:{facing:{value:2b}}}"));
        out.add(new PerfPlan.Placed(x - d, y, z, DE + "reactor_stabilizer{bc_managed_data:{facing:{value:5b}}}"));
        out.add(new PerfPlan.Placed(x + d, y, z, DE + "reactor_stabilizer{bc_managed_data:{facing:{value:4b}}}"));
        out.add(new PerfPlan.Placed(x, y + d, z, DE + "reactor_injector{bc_managed_data:{facing:{value:0b}}}"));
        out.add(new PerfPlan.Placed(x, y + d + 1, z, DE + "creative_op_capacitor{bc_managed_data:{power_rate:" + REACTOR_FIELD_RATE + "L}}"));
    }

    // ------------------------------------------------------------------ fusion

    /**
     * Fusion Crafting Cores on a diagonal ahead, each with seven Wyvern injectors (three each side facing in, one behind).
     * A core takes every injector facing it on its three-wide cross within the injector range, so no core sits on another
     * one's cross (10 apart across, 6 ahead): in a straight row each core took its neighbour's injectors and stopped its craft.
     */
    public static final List<int[]> FUSION_UNITS = List.of(new int[]{-15, 10}, new int[]{-5, 16}, new int[]{5, 22}, new int[]{15, 28});
    /** Injector spots round a core (dx, dz, facing). */
    public static final List<Object[]> INJECTORS = List.of(new Object[]{-3, -1, "east"}, new Object[]{-3, 0, "east"},
            new Object[]{-3, 1, "east"}, new Object[]{3, -1, "west"}, new Object[]{3, 0, "west"}, new Object[]{3, 1, "west"},
            new Object[]{0, -3, "south"});

    private static void fusion(List<PerfPlan.Placed> out, boolean working) {
        for (int[] u : FUSION_UNITS) {
            out.add(new PerfPlan.Placed(u[0], 0, u[1], POST));
            out.add(new PerfPlan.Placed(u[0], 1, u[1], DE + "crafting_core"));
            for (Object[] j : INJECTORS) {
                int x = u[0] + (int) j[0], z = u[1] + (int) j[1];
                out.add(new PerfPlan.Placed(x, 0, z, working ? SOURCE : POST)); // a working injector charges from the capacitor under it
                out.add(new PerfPlan.Placed(x, 1, z, DE + "wyvern_crafting_injector[facing=" + j[2] + "]"));
            }
        }
    }

    // ------------------------------------------------------------------ generators

    /** Generator spots: 20 to a row, {@value #GENERATOR_STEP} apart, from 4 ahead. */
    public static List<int[]> generatorSpots() {
        List<int[]> out = new ArrayList<>();
        int cols = 20;
        for (int i = 0; i < GENERATORS; i++) out.add(new int[]{-19 + (i % cols) * GENERATOR_STEP, 4 + (i / cols) * GENERATOR_STEP});
        return out;
    }

    private static void generators(List<PerfPlan.Placed> out, boolean working) {
        generators(out, working ? SINK : POST, true); // a working generator pushes into the sink under it
    }

    /**
     * A sink with no block renderer: Draconic's Creative OP Capacitor takes up to its rate from any side (and its own push
     * goes nowhere: a generator takes no energy). Under a working generator it stands in for {@link #SINK}, whose
     * renderer (DA's Compact Core: sphere, shell and rings each frame, never the cached mesh as the Creative core is held
     * half full) was most of de_generators_working's frame.
     */
    static final String PLAIN_SINK = SOURCE;

    /** {@code under} on each generator spot at y 0, and a generator over it when {@code generator} (else nothing). */
    private static void generators(List<PerfPlan.Placed> out, String under, boolean generator) {
        for (int[] s : generatorSpots()) {
            out.add(new PerfPlan.Placed(s[0], 0, s[1], under));
            if (generator) out.add(new PerfPlan.Placed(s[0], 1, s[1], DE + "generator[facing=north]"));
        }
    }

    // ------------------------------------------------------------------ the client scene

    /** DA's side of the client scene: Rift Crystals on stone posts right of the camera's line; the first one a Creative feeder. */
    public static List<int[]> rightSpots() {
        return rightSpots(SIDE_BY_SIDE);
    }

    /** {@code n} Rift Crystal spots laid out as the client scene's right side (its left edge 3 right of the camera). */
    public static List<int[]> rightSpots(int n) {
        List<int[]> out = new ArrayList<>();
        int cols = columns(n);
        for (int i = 0; i < n; i++) out.add(new int[]{3 + (i % cols) * CRYSTAL_STEP, 4 + (i / cols) * CRYSTAL_STEP});
        return out;
    }

    private static void deVsDa(List<PerfPlan.Placed> out) {
        network(out, leftNetwork(), true);
        riftSide(out, rightSpots());
    }

    private static void riftSide(List<PerfPlan.Placed> out, List<int[]> spots) {
        for (int i = 0; i < spots.size(); i++) {
            int[] s = spots.get(i);
            out.add(new PerfPlan.Placed(s[0], 0, s[1], POST));
            out.add(new PerfPlan.Placed(s[0], 1, s[1], i == 0 ? DA + "creative_rift_crystal{tech_level:3b,rc_set:{mode:0}}"
                    : DA + "wyvern_rift_crystal{tech_level:1b,rc_set:{mode:1}}"));
        }
    }

    // ------------------------------------------------------------------ the plan

    /** Every block the scene places, in order. */
    public static List<PerfPlan.Placed> layout(Scene s) {
        List<PerfPlan.Placed> out = new ArrayList<>();
        switch (s.type) {
            case CRYSTALS -> network(out, network(s.units, s.working), s.working);
            case CORE -> core(out, s.working);
            case REACTOR -> reactor(out);
            case FUSION -> fusion(out, s.working);
            case GENERATORS -> generators(out, s.working);
            case GENERATOR_SINKS -> generators(out, SINK, false); // nothing feeds them: a Creative core holds itself half full anyway
            case GENERATORS_PLAIN -> generators(out, PLAIN_SINK, true);
            case DE_VS_DA -> deVsDa(out);
            case DE_SIDE -> network(out, leftNetwork(s.units), true);
            case DA_SIDE -> riftSide(out, rightSpots(s.units));
        }
        return out;
    }

    /**
     * The box of every block the scene may hold, relative as in {@link #layout}: its layout, the energy core's shell and
     * the pylons' glass ({@code BenchDraconic} puts those), and one block round it all (so the clear sweeps up anything
     * Draconic changed next to its blocks). {minX, minY, minZ, maxX, maxY, maxZ}.
     */
    public static int[] box(Scene s) {
        int[] b = {Integer.MAX_VALUE, 0, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        List<int[]> pts = new ArrayList<>();
        for (PerfPlan.Placed p : layout(s)) pts.add(new int[]{p.x(), p.y(), p.z()});
        if (s.type == Type.CORE) {
            pts.add(new int[]{CORE[0] - SHELL, CORE[1] - SHELL, CORE[2] - SHELL});
            pts.add(new int[]{CORE[0] + SHELL, CORE[1] + SHELL, CORE[2] + SHELL});
            pts.add(new int[]{PYLON_IN[0], PYLON_IN[1] + 1, PYLON_IN[2]});
        }
        for (int[] q : pts)
            for (int i = 0; i < 3; i++) {
                b[i] = Math.min(b[i], q[i]);
                b[i + 3] = Math.max(b[i + 3], q[i]);
            }
        b[0]--;
        b[2]--;
        b[3]++;
        b[4]++;
        b[5]++;
        return b;
    }

    /** The glass spots on top of the pylons (relative). */
    public static List<int[]> pylonGlass() {
        return List.of(new int[]{PYLON_IN[0], PYLON_IN[1] + 1, PYLON_IN[2]}, new int[]{PYLON_OUT[0], PYLON_OUT[1] + 1, PYLON_OUT[2]});
    }

    /** Every DE scene, by kind name, in PerfPlan's run order (last: it reads the constants above). */
    public static final Map<String, Scene> SCENES = scenes();
}

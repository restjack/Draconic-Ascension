package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * #360: the showcase datapack ({@code tools/capture/da_showcase}) places every DA block. {@code /function
 * da:all_showcase}, with the functions it runs, must name each DA block in a {@code setblock} or {@code fill}, so the
 * showcase can't fall behind when a block is added. The block list is the blockstate files, one per registered block
 * (tools/capture_wiki.py uses the same list); ShowcaseGameTests checks on the GameTest server that the two match.
 */
class ShowcaseCoverageTest {
    static final Path FUNCTIONS = Path.of("tools/capture/da_showcase/data/da/function");
    static final Path BLOCKSTATES = Path.of("src/main/resources/assets/draconicascension/blockstates");
    static final String START = "all_showcase";

    /** Blocks the showcase leaves out on purpose, and why. Each must still be a block and still be left out. */
    static final Map<String, String> NOT_SHOWN = Map.of(
            "dislocator_pedestal_portal",
            "the portal a Dislocator Pedestal opens between two linked pedestals; a technical block with no item and no "
                    + "look of its own outside a working pair (capture_wiki.py skips it too)");

    private static final Pattern PLACE = Pattern.compile("\\b(setblock|fill)\\b");
    private static final Pattern DA_ID = Pattern.compile("\\bdraconicascension:([a-z0-9_]+)");
    private static final Pattern CALL = Pattern.compile("\\bfunction\\s+da:([a-z0-9_/]+)");

    /** Every DA block id, from the blockstate file names. */
    static Set<String> blockIds() throws IOException {
        try (Stream<Path> files = Files.list(BLOCKSTATES)) {
            Set<String> ids = new TreeSet<>();
            files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .forEach(n -> ids.add(n.substring(0, n.length() - ".json".length())));
            return ids;
        }
    }

    /** The functions all_showcase runs, itself first, following every {@code function da:...}. */
    static List<String> reachedFunctions() throws IOException {
        return reachedFunctions(START);
    }

    /** The functions {@code start} runs, itself first, following every {@code function da:...}. */
    static List<String> reachedFunctions(String start) throws IOException {
        Set<String> seen = new LinkedHashSet<>();
        Deque<String> todo = new ArrayDeque<>(List.of(start));
        while (!todo.isEmpty()) {
            String f = todo.poll();
            if (!seen.add(f)) continue;
            Path p = FUNCTIONS.resolve(f + ".mcfunction");
            assertTrue(Files.isRegularFile(p), "showcase calls da:" + f + " but " + p + " is missing");
            for (String line : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
                Matcher m = CALL.matcher(line);
                while (m.find()) todo.add(m.group(1));
            }
        }
        return List.copyOf(seen);
    }

    /** DA ids named on setblock / fill lines of the given functions. */
    static Set<String> placedIds(List<String> functions) throws IOException {
        Set<String> placed = new TreeSet<>();
        for (String f : functions) {
            for (String line : Files.readAllLines(FUNCTIONS.resolve(f + ".mcfunction"), StandardCharsets.UTF_8)) {
                if (line.isBlank() || line.stripLeading().startsWith("#") || !PLACE.matcher(line).find()) continue;
                Matcher m = DA_ID.matcher(line);
                while (m.find()) placed.add(m.group(1));
            }
        }
        return placed;
    }

    // ------------------------------------------------------------------ #366: the powered showcase

    static final String POWERED_START = "powered_showcase";
    static final Path SOURCES = Path.of("src/main/java/dev/restjack/draconicascension");

    /**
     * Every block entity class that takes power (it makes an OPStorage, keeps crystal links through a CrystalPort or is
     * a Draconic crystal) and the block ids it serves: each id of the family must be placed by da:powered_showcase.
     */
    static final Map<String, String> POWERED = Map.ofEntries(
            Map.entry("RiftCrystalTile", ".*_rift_crystal"),
            Map.entry("FieldCrystalTile", ".*_field_crystal"),
            Map.entry("WardCrystalTile", ".*_ward_crystal"),
            Map.entry("SolarCrystalTile", ".*_solar_crystal"),
            Map.entry("CatalystTile", "crystal_catalyst"),
            Map.entry("ChargerTile", ".*_rift_charger"),
            Map.entry("MagnetTile", ".*_rift_magnet"),
            Map.entry("PedestalTile", ".*_dislocator_pedestal"),
            Map.entry("MobGrinderTile", ".*_mob_grinder"),
            Map.entry("SoulSpawnerTile", ".*_soul_spawner"),
            Map.entry("CelestialTile", ".*_celestial_manipulator"),
            Map.entry("TankTile", ".*_rift_tank"),
            Map.entry("VaultTile", ".*_rift_vault"),
            Map.entry("NexusTile", ".*_rift_nexus"),
            Map.entry("RiftTerminalTile", "rift_terminal"),
            Map.entry("CompactCoreTile", ".*_compact_energy_core"),
            Map.entry("TileFusionConductor", "fusion_conductor"),
            Map.entry("ChaosCruxTile", "chaos_crux"),
            Map.entry("ChaosFeederTile", "chaos_feeder"),
            Map.entry("LaunchPadTile", ".*_launch_pad"),
            Map.entry("ElevatorTile", ".*_elevator_crystal"));

    /** Power-taking classes the powered showcase leaves out on purpose, and why. */
    static final Map<String, String> NOT_POWERED = Map.of(
            "CompactGeneratorTile", "makes power from fuel and gives it out; it takes none (da:all_showcase has every tier)");

    /** Machines that take no power but are bound by /da devshowcase bind, so they belong in the powered rows too. */
    static final List<String> ALSO_POWERED = List.of(".*_weave_io", ".*_weave_relay", ".*_weave_tap", "rift_meter");

    private static final Pattern TAKES_POWER = Pattern.compile(
            "new\\s+(?:[\\w.]+\\.)?OPStorage\\s*\\(|new\\s+(?:[\\w.]+\\.)?CrystalPort\\s*\\(|extends\\s+TileCrystalBase\\b");
    private static final Pattern CLASS = Pattern.compile("^public\\s+(?:final\\s+)?class\\s+(\\w+)", Pattern.MULTILINE);

    /** The public classes in the mod's sources that take power, by {@link #TAKES_POWER}. */
    static Set<String> powerClasses() throws IOException {
        Set<String> out = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String text = Files.readString(f, StandardCharsets.UTF_8);
                if (!TAKES_POWER.matcher(text).find()) continue;
                Matcher m = CLASS.matcher(text);
                if (m.find()) out.add(m.group(1));
            }
        }
        return out;
    }

    /** The functions powered_showcase runs, itself first. */
    static List<String> reachedPowered() throws IOException {
        return reachedFunctions(POWERED_START);
    }

    @Test
    void everyPowerClassIsListed() throws IOException {
        Set<String> found = powerClasses();
        assertTrue(found.size() > 15, "found only " + found.size() + " classes that take power in " + SOURCES);
        Set<String> unlisted = new TreeSet<>(found);
        unlisted.removeAll(POWERED.keySet());
        unlisted.removeAll(NOT_POWERED.keySet());
        assertTrue(unlisted.isEmpty(), "classes that take power but are in neither POWERED (with their block ids, then place "
                + "them in da:" + POWERED_START + ") nor NOT_POWERED (with a reason):\n  " + String.join("\n  ", unlisted));
        Set<String> stale = new TreeSet<>(POWERED.keySet());
        stale.addAll(NOT_POWERED.keySet());
        stale.removeAll(found);
        assertTrue(stale.isEmpty(), "POWERED / NOT_POWERED name classes that no longer take power: " + stale);
    }

    @Test
    void poweredShowcasePlacesEveryPoweredMachine() throws IOException {
        Set<String> ids = blockIds();
        Set<String> placed = placedIds(reachedPowered());
        Map<String, List<String>> missing = new TreeMap<>();
        List<String> families = new ArrayList<>(POWERED.values());
        families.addAll(ALSO_POWERED);
        for (String family : families) {
            Pattern p = Pattern.compile(family);
            List<String> members = ids.stream().filter(id -> p.matcher(id).matches()).toList();
            assertFalse(members.isEmpty(), "no DA block matches " + family);
            for (String id : members) if (!placed.contains(id)) missing.computeIfAbsent(family, k -> new ArrayList<>()).add(id);
        }
        assertTrue(missing.isEmpty(), "machines that take power but are not in da:" + POWERED_START + " (or " + reachedPowered()
                + "): " + missing);
    }

    @Test
    void poweredShowcaseNamesOnlyRealBlocks() throws IOException {
        Set<String> unknown = new TreeSet<>(placedIds(reachedPowered()));
        unknown.removeAll(blockIds());
        assertTrue(unknown.isEmpty(), "da:" + POWERED_START + " places DA ids that are no block:\n  " + String.join("\n  ", unknown));
    }

    @Test
    void allShowcaseDoesNotRunThePoweredOne() throws IOException {
        // #366: da:all_showcase stays as it was; the powered showcase is its own function
        for (String f : reachedFunctions())
            assertFalse(f.startsWith("powered_"), "da:" + START + " runs da:" + f + "; keep the powered showcase separate");
    }

    @Test
    void allShowcasePlacesEveryBlock() throws IOException {
        Set<String> ids = blockIds();
        assertTrue(ids.size() > 100, "found only " + ids.size() + " blockstate files in " + BLOCKSTATES);
        List<String> reached = reachedFunctions();
        Set<String> placed = placedIds(reached);
        Set<String> missing = new TreeSet<>(ids);
        missing.removeAll(placed);
        missing.removeAll(NOT_SHOWN.keySet());
        assertTrue(missing.isEmpty(), missing.size() + " DA block(s) not placed by da:" + START + " (or " + reached
                + "): add a setblock to the showcase, or a reason to NOT_SHOWN:\n  " + String.join("\n  ", missing));
    }

    @Test
    void showcaseNamesOnlyRealBlocks() throws IOException {
        Set<String> unknown = new TreeSet<>(placedIds(reachedFunctions()));
        unknown.removeAll(blockIds());
        assertTrue(unknown.isEmpty(), "the showcase places DA ids that are no block (typo or removed block):\n  "
                + String.join("\n  ", unknown));
    }

    @Test
    void notShownListIsCurrent() throws IOException {
        Set<String> ids = blockIds();
        Set<String> placed = placedIds(reachedFunctions());
        List<String> stale = new ArrayList<>();
        NOT_SHOWN.forEach((id, why) -> {
            assertFalse(why.isBlank(), "NOT_SHOWN " + id + " needs a reason");
            if (!ids.contains(id)) stale.add(id + " (no longer a block)");
            else if (placed.contains(id)) stale.add(id + " (the showcase places it now)");
        });
        assertTrue(stale.isEmpty(), "stale NOT_SHOWN entries:\n  " + String.join("\n  ", stale));
    }
}

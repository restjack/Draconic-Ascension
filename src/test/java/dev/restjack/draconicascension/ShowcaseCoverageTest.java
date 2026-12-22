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
                Matcher m = DA_ID.matcher(withoutData(line)); // #597: items in a chest's or a quarry's data are no placed block
                while (m.find()) placed.add(m.group(1));
            }
        }
        return placed;
    }

    /** {@code line} with every {...} (block entity data) left out. */
    static String withoutData(String line) {
        StringBuilder out = new StringBuilder();
        int depth = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') depth = Math.max(0, depth - 1);
            else if (depth == 0) out.append(c);
        }
        return out.toString();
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
            Map.entry("ElevatorTile", ".*_elevator_crystal"),
            Map.entry("EnchanterTile", ".*_enchanter"),
            Map.entry("RepairStationTile", ".*_repair_station"),
            Map.entry("DisenchanterTile", ".*_disenchanter"),
            Map.entry("QuarryTile", ".*_quarry_controller"),
            Map.entry("ChronoTile", ".*_chrono_crystal"),
            Map.entry("CompanionChargerTile", "companion_charger"));

    /** Power-taking classes the powered showcase leaves out on purpose, and why. */
    static final Map<String, String> NOT_POWERED = Map.of(
            "CompactGeneratorTile", "makes power from fuel and gives it out; it takes none (da:all_showcase has every tier)",
            "LaserDrillBuiltIn", "#401: an item, not a block; its endless store only pays the Creative Laser Drill's Ender Collection");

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

    // ------------------------------------------------------------------ #369: block data on showcase lines

    /**
     * Every DA block entity class that is a Draconic crystal (it keeps DE's {@code tech_level} in its saved data) and the
     * block ids it serves. In 26.1 {@code setblock} with data loads only the given tag, so a crystal line with data and
     * no {@code tech_level} comes out at tier 0 (Drake) for DE's link count, range and capacity.
     */
    static final Map<String, String> CRYSTAL_TILES = Map.of(
            "RiftCrystalTile", ".*_rift_crystal",
            "FieldCrystalTile", ".*_field_crystal",
            "WardCrystalTile", ".*_ward_crystal",
            "SolarCrystalTile", ".*_solar_crystal",
            "CatalystTile", "crystal_catalyst");

    /** Draconic Evolution's own crystals the showcase may place with data. */
    private static final Pattern DE_CRYSTAL = Pattern.compile("(basic|wyvern|draconic|chaotic)_(relay|io|wireless)_crystal");
    private static final Pattern EXTENDS_CRYSTAL = Pattern.compile("extends\\s+TileCrystalBase\\b");
    /** A block with data on a line: namespace, id, then its {...} (block states in [...] skipped). */
    private static final Pattern BLOCK_WITH_DATA = Pattern.compile("\\b(draconicascension|draconicevolution):([a-z0-9_]+)(?:\\[[^\\]]*\\])?\\{");
    private static final Pattern TECH_LEVEL = Pattern.compile("\\btech_level:(\\d+)b\\b");

    /** The tier a crystal id must save: Drake (DE basic) 0, Wyvern 1, Draconic 2, Chaotic and Creative 3; the Catalyst is Wyvern. */
    static int crystalTier(String id) {
        if (id.equals("crystal_catalyst")) return 1;
        if (id.startsWith("drake_") || id.startsWith("basic_")) return 0;
        if (id.startsWith("wyvern_")) return 1;
        if (id.startsWith("draconic_")) return 2;
        if (id.startsWith("chaotic_") || id.startsWith("creative_")) return 3;
        throw new IllegalArgumentException("no tier for crystal " + id);
    }

    /** The {...} that starts at {@code open} (a '{'), braces matched; strings in the data hold no braces here. */
    static String compound(String line, int open) {
        int depth = 0;
        for (int i = open; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '{') depth++;
            else if (c == '}' && --depth == 0) return line.substring(open, i + 1);
        }
        return line.substring(open);
    }

    @Test
    void crystalTilesAreListed() throws IOException {
        Set<String> found = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String text = Files.readString(f, StandardCharsets.UTF_8);
                if (!EXTENDS_CRYSTAL.matcher(text).find()) continue;
                Matcher m = CLASS.matcher(text);
                if (m.find()) found.add(m.group(1));
            }
        }
        assertEquals(new TreeSet<>(CRYSTAL_TILES.keySet()), found,
                "classes that extend TileCrystalBase must be in CRYSTAL_TILES (with their block ids) so the showcase tier check covers them");
    }

    @Test
    void crystalsPlacedWithDataKeepTheirTier() throws IOException {
        List<Pattern> daCrystals = CRYSTAL_TILES.values().stream().map(Pattern::compile).toList();
        List<String> bad = new ArrayList<>();
        int checked = 0;
        try (Stream<Path> files = Files.list(FUNCTIONS)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".mcfunction")).sorted().toList()) {
                List<String> lines = Files.readAllLines(f, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i);
                    if (line.isBlank() || line.stripLeading().startsWith("#") || !PLACE.matcher(line).find()) continue;
                    Matcher m = BLOCK_WITH_DATA.matcher(line);
                    while (m.find()) {
                        String ns = m.group(1), id = m.group(2);
                        boolean crystal = ns.equals("draconicevolution") ? DE_CRYSTAL.matcher(id).matches()
                                : daCrystals.stream().anyMatch(p -> p.matcher(id).matches());
                        if (!crystal) continue;
                        checked++;
                        Matcher t = TECH_LEVEL.matcher(compound(line, m.end() - 1));
                        int want = crystalTier(id);
                        if (!t.find()) bad.add(f.getFileName() + ":" + (i + 1) + ": " + ns + ":" + id + " has no tech_level (wants " + want + "b)");
                        else if (Integer.parseInt(t.group(1)) != want)
                            bad.add(f.getFileName() + ":" + (i + 1) + ": " + ns + ":" + id + " has tech_level " + t.group(1) + "b, wants " + want + "b");
                    }
                }
            }
        }
        assertTrue(checked > 20, "only " + checked + " crystal lines with data found");
        assertTrue(bad.isEmpty(), "crystals placed with data must carry their tier (setblock data replaces the saved tag):\n  "
                + String.join("\n  ", bad));
    }

    private static final Pattern SETBLOCK_AT = Pattern.compile("^setblock ~(-?\\d*) ~(-?\\d*) ~(-?\\d*) (\\S+)");

    /**
     * #369: the powered showcase's Soul Spawners start off: redstone mode With signal, a local cap of at most 4, and an
     * off lever right beside each (so binding a soul does not fill the area with mobs).
     */
    @Test
    void poweredSpawnersStartOff() throws IOException {
        Map<String, String> at = new TreeMap<>();
        List<String> spawners = new ArrayList<>();
        for (String f : reachedPowered()) {
            for (String line : Files.readAllLines(FUNCTIONS.resolve(f + ".mcfunction"), StandardCharsets.UTF_8)) {
                Matcher m = SETBLOCK_AT.matcher(line.strip());
                if (!m.find()) continue;
                String key = num(m.group(1)) + "," + num(m.group(2)) + "," + num(m.group(3));
                at.put(key, m.group(4));
                if (m.group(4).contains("_soul_spawner")) spawners.add(key);
            }
        }
        assertEquals(4, spawners.size(), "Soul Spawners in da:" + POWERED_START);
        List<String> bad = new ArrayList<>();
        for (String key : spawners) {
            String block = at.get(key);
            if (!block.contains("rs_mode:{value:1b}")) bad.add(block + " at " + key + ": not redstone mode With signal (rs_mode 1)");
            Matcher cap = Pattern.compile("\\bcap:(\\d+)\\b").matcher(block);
            if (!cap.find() || Integer.parseInt(cap.group(1)) < 1 || Integer.parseInt(cap.group(1)) > 4)
                bad.add(block + " at " + key + ": no local cap of 1 to 4");
            String[] c = key.split(",");
            int x = Integer.parseInt(c[0]), y = Integer.parseInt(c[1]), z = Integer.parseInt(c[2]);
            boolean lever = false;
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}}) {
                String there = at.get((x + d[0]) + "," + (y + d[1]) + "," + (z + d[2]));
                if (there != null && there.startsWith("minecraft:lever[") && there.contains("powered=false")) lever = true;
            }
            if (!lever) bad.add(block + " at " + key + ": no off lever beside it");
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    private static int num(String s) {
        return s.isEmpty() ? 0 : Integer.parseInt(s);
    }

    // ------------------------------------------------------------------ #597: every id, the newer areas, the readme

    static final Path ITEMS = Path.of("src/main/resources/assets/draconicascension/items");
    static final Path README = Path.of("tools/capture/da_showcase/README.md");
    static final Path LIBS = Path.of("libs");
    /** The areas #597 added; da:all_showcase runs each of them. */
    static final List<String> NEWER = List.of("quarry_showcase", "quarry_start", "chrono_showcase", "core_showcase", "jewel_showcase",
            "gauntlet_showcase", "kit_new", "de_render_showcase");
    private static final Pattern DE_ID = Pattern.compile("\\bdraconicevolution:([a-z0-9_]+)");

    /** Every DA item id, from the item model definitions (one per registered item, block items included). */
    static Set<String> itemIds() throws IOException {
        try (Stream<Path> files = Files.list(ITEMS)) {
            Set<String> ids = new TreeSet<>();
            files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .forEach(n -> ids.add(n.substring(0, n.length() - ".json".length())));
            return ids;
        }
    }

    /** The ids {@code p} finds on the command lines (comments skipped) of every showcase function, with where. */
    static Map<String, String> idsOnLines(Pattern p) throws IOException {
        Map<String, String> found = new TreeMap<>();
        try (Stream<Path> files = Files.list(FUNCTIONS)) {
            for (Path f : files.filter(x -> x.toString().endsWith(".mcfunction")).sorted().toList()) {
                List<String> lines = Files.readAllLines(f, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i);
                    if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
                    Matcher m = p.matcher(line);
                    while (m.find()) found.putIfAbsent(m.group(1), f.getFileName() + ":" + (i + 1));
                }
            }
        }
        return found;
    }

    @Test
    void everyDaIdIsABlockOrItem() throws IOException {
        Set<String> known = new TreeSet<>(blockIds());
        known.addAll(itemIds());
        assertTrue(itemIds().size() > 100, "found only " + itemIds().size() + " item files in " + ITEMS);
        Map<String, String> ids = idsOnLines(DA_ID);
        List<String> unknown = new ArrayList<>();
        ids.forEach((id, where) -> { if (!known.contains(id)) unknown.add(where + ": draconicascension:" + id); });
        assertTrue(ids.size() > 200, "only " + ids.size() + " DA ids found in the showcase");
        assertTrue(unknown.isEmpty(), "showcase lines name DA ids that are no block and no item:\n  " + String.join("\n  ", unknown));
    }

    @Test
    void everyDeIdIsInTheDeJar() throws IOException {
        Path jar;
        try (Stream<Path> files = Files.isDirectory(LIBS) ? Files.list(LIBS) : Stream.empty()) {
            jar = files.filter(p -> p.getFileName().toString().startsWith("Draconic-Evolution-") && p.toString().endsWith(".jar")).findFirst().orElse(null);
        }
        org.junit.jupiter.api.Assumptions.assumeTrue(jar != null, "no Draconic Evolution jar in libs/");
        Set<String> de = new TreeSet<>();
        try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(jar.toFile())) {
            Pattern entry = Pattern.compile("assets/draconicevolution/(?:blockstates|items)/([a-z0-9_]+)\\.json");
            z.stream().forEach(e -> {
                Matcher m = entry.matcher(e.getName());
                if (m.matches()) de.add(m.group(1));
            });
        }
        assertTrue(de.size() > 50, "only " + de.size() + " ids in " + jar);
        Map<String, String> ids = idsOnLines(DE_ID);
        List<String> unknown = new ArrayList<>();
        ids.forEach((id, where) -> { if (!de.contains(id)) unknown.add(where + ": draconicevolution:" + id); });
        assertTrue(ids.size() > 20, "only " + ids.size() + " DE ids found in the showcase");
        assertTrue(unknown.isEmpty(), "showcase lines name DE ids that are not in " + jar.getFileName() + ":\n  " + String.join("\n  ", unknown));
    }

    @Test
    void allShowcaseRunsTheNewerAreas() throws IOException {
        List<String> reached = reachedFunctions();
        for (String f : NEWER) assertTrue(reached.contains(f), "da:" + START + " does not run da:" + f);
    }

    @Test
    void readmeListsEveryFunction() throws IOException {
        String readme = Files.readString(README, StandardCharsets.UTF_8);
        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.list(FUNCTIONS)) {
            files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".mcfunction")).sorted()
                    .map(n -> n.substring(0, n.length() - ".mcfunction".length()))
                    .filter(n -> !readme.contains("`da:" + n + "`")).forEach(missing::add);
        }
        assertTrue(missing.isEmpty(), README + " does not list: " + missing);
    }
}

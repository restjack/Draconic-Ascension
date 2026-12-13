package dev.restjack.draconicascension.compat;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #460: every CC: Tweaked peripheral's type name and Lua method list, pinned. A script depends on these names, so a
 * rename or a removed method must show up here (add new methods at will, but never rename an old one). Read from the
 * sources: CC: Tweaked is not on the test classpath.
 * <p>
 * The older seven keep their own names (some differ: the Portal Pedestal's {@code getMaxEnergy} and {@code status},
 * the Core Monitor's {@code getStored} / {@code getCapacity} and number tier). The #460 ones share one style: every one
 * has getState, getTier, getEnergy and getEnergyCapacity; names start with get, set or is; the only setter is
 * setRedstoneMode, and it goes through the block's {@code computerRedstone} ({@link ComputerAccess}).
 */
class ComputerMethodsTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");

    /** Type name -> methods, in source order. */
    static final Map<String, List<String>> PINNED = new LinkedHashMap<>();

    static {
        // the older seven (job 09, #59, #80, unofficial-1.17, Core Monitor, Portal Pedestal)
        PINNED.put("compact_energy_core", List.of("getEnergy", "getEnergyCapacity", "getInputRate", "getOutputRate", "getMaxRate",
                "getTier", "getSides", "setSide"));
        PINNED.put("fusion_conductor", List.of("getStatus", "isCrafting", "start", "getLock", "setLock", "getBatch", "setBatch",
                "setAutoCraft", "setPowerInjectors", "getStats"));
        PINNED.put("draconic_monitor", List.of("getWatch", "getChannel", "getReactor", "isLinked", "isLoaded", "getStored", "getCapacity",
                "getPercent", "getInput", "getOutput", "getNet", "getTier", "isActive", "stabilizersValid", "getEta", "getLimits", "setActive"));
        PINNED.put("dislocator_pedestal", List.of("getPoints", "getSpots", "open", "openSpot", "close", "getEnergy", "getMaxEnergy", "status"));
        PINNED.put("rift_magnet", List.of("getState", "isEnabled", "setEnabled", "getRange", "getMaxRange", "setRange", "getBox", "setBox",
                "getEnergy", "getEnergyCapacity", "getXp", "getXpCapacity", "getBuffer", "getStats", "getFilterMode", "setFilterMode",
                "getFilter", "addFilter", "removeFilter", "getChannel", "listChannels", "getChannelInfo", "setChannel"));
        PINNED.put("draconic_sensor", List.of("getSignal", "getValue", "getWatch", "getStatus", "getTier", "getSeen"));
        PINNED.put("weave_crystal", List.of("getChannels", "getChannel", "getNames", "getNetworkName", "getTier",
                "getRedstoneMode", "setRedstoneMode")); // #487: an I/O's Control
        // #460
        PINNED.put("repair_station", List.of("getState", "getTier", "getEnergy", "getEnergyCapacity", "getItems", "getProgress",
                "getRedstoneMode", "setRedstoneMode"));
        PINNED.put("enchanter", List.of("getState", "getTier", "getEnergy", "getEnergyCapacity", "getJob", "getLearned", "getDone", "getItems",
                "getAuto", "getJobList"));
        PINNED.put("compact_generator", List.of("getState", "getTier", "getEnergy", "getEnergyCapacity", "getRate", "getMode", "getFuel",
                "getItems", "getRedstoneMode", "setRedstoneMode"));
        PINNED.put("mob_grinder", List.of("getState", "getTier", "getEnergy", "getEnergyCapacity", "getXp", "getXpCapacity", "getKills",
                "getItems", "getRedstoneMode", "setRedstoneMode"));
        PINNED.put("solar_crystal", List.of("getState", "getTier", "getEnergy", "getEnergyCapacity", "getRate", "getFlow",
                "getRedstoneMode", "setRedstoneMode"));
        PINNED.put("rift_vault", List.of("getState", "getTier", "getName", "getChannelName", "getEnergy", "getEnergyCapacity", "getFill",
                "getItems", "getItemCount"));
        PINNED.put("rift_tank", List.of("getState", "getTier", "getChannelName", "getEnergy", "getEnergyCapacity", "getFluids", "getFill"));
        PINNED.put("rift_charger", List.of("getState", "getTier", "getName", "getEnergy", "getEnergyCapacity", "getSent", "getCardCount",
                "getItems", "getRedstoneMode", "setRedstoneMode")); // #487: the Control
        PINNED.put("ward_crystal", List.of("getState", "isActive", "getTier", "getEnergy", "getEnergyCapacity", "getUpkeep", "getChunks",
                "getFood", "getRedstoneMode"));
        // #499 step 3: the first #460-style peripheral with setters beyond the Control (each checks the owner first)
        PINNED.put("disenchanter", List.of("getState", "getTier", "getEnergy", "getEnergyCapacity", "getXp", "getXpCapacity", "getItems",
                "getEnchantments", "getMode", "getTarget", "getAuto", "getCost", "getFilter", "getRedstoneMode",
                "setMode", "setTarget", "setAuto", "setFilter", "setRedstoneMode"));
    }

    /** The #460 peripherals (generic sources). */
    static final List<String> NEW = List.of("repair_station", "enchanter", "compact_generator", "mob_grinder", "solar_crystal",
            "rift_vault", "rift_tank", "rift_charger", "ward_crystal", "disenchanter");

    /**
     * #494 / #499: every method that changes one of these blocks, each starting with {@code owned(tile)} (the owner check
     * in {@link ComputerAccess#ownerError}). A #460-style peripheral listed here may have setters beyond the Control.
     */
    static final Map<String, List<String>> OWNED_SETTERS = Map.of(
            "compact_energy_core", List.of("setSide"),
            "rift_magnet", List.of("setEnabled", "setRange", "setBox", "setFilterMode", "addFilter", "removeFilter", "setChannel"),
            "disenchanter", List.of("setMode", "setTarget", "setAuto", "setFilter", "setRedstoneMode"));

    /**
     * #463: the older blocks with an item, fluid or energy port are generic sources too (same names as before), since a
     * peripheral capability hides CC's own inventory / fluid_storage / energy_storage methods on its block.
     */
    static final List<String> MOVED = List.of("compact_energy_core", "fusion_conductor", "dislocator_pedestal", "rift_magnet");

    /** The older blocks with no such port: they keep the peripheral capability (there are no CC methods to hide). */
    static final List<String> CAPABILITY = List.of("draconic_monitor", "draconic_sensor", "weave_crystal");

    /** CC: Tweaked's own generic methods: inventory, fluid_storage, then energy_storage. */
    static final List<String> CC_OWN = List.of("size", "list", "getItemDetail", "getItemLimit", "pushItems", "pullItems",
            "tanks", "pushFluid", "pullFluid", "getEnergy", "getEnergyCapacity");

    private static final Pattern TYPE = Pattern.compile("getType\\(\\)\\s*\\{\\s*return \"(\\w+)\"");
    private static final Pattern GENERIC_TYPE = Pattern.compile("PeripheralType\\.ofType\\(\"(\\w+)\"\\)");
    private static final Pattern METHOD = Pattern.compile("@LuaFunction[^\\n]*\\n\\s*public (?:final|static) [\\w.<>, \\[\\]]+? (\\w+)\\(");

    record Peripheral(String rel, String cls, String type, boolean generic, List<String> methods, String code) {}

    static List<Peripheral> peripherals() throws IOException {
        List<Peripheral> out = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.getFileName().toString().matches("Peripheral\\w*\\.java")).sorted().toList()) {
                String code = Files.readString(p).replace("\r", "").replaceAll("(?s)/\\*.*?\\*/", "");
                Matcher t = TYPE.matcher(code), g = GENERIC_TYPE.matcher(code);
                boolean generic = g.find();
                String type = generic ? g.group(1) : t.find() ? t.group(1) : null;
                List<String> methods = new ArrayList<>();
                Matcher m = METHOD.matcher(code);
                while (m.find()) methods.add(m.group(1));
                int annotations = code.split("@LuaFunction", -1).length - 1;
                assertEquals(annotations, methods.size(), p + ": every @LuaFunction method must be read (check the pattern)");
                String name = p.getFileName().toString();
                out.add(new Peripheral(SRC.relativize(p).toString().replace('\\', '/'), name.substring(0, name.length() - 5), type, generic, methods, code));
            }
        }
        return out;
    }

    @Test
    void methodListsArePinned() throws IOException {
        Map<String, List<String>> found = new LinkedHashMap<>();
        for (Peripheral p : peripherals()) {
            assertNotNull(p.type(), p.rel() + ": no type name");
            assertNull(found.put(p.type(), p.methods()), "type name used twice: " + p.type());
        }
        assertEquals(PINNED.keySet(), found.keySet(), "peripheral type names");
        for (var e : PINNED.entrySet()) assertEquals(e.getValue(), found.get(e.getKey()), e.getKey() + " methods");
    }

    @Test
    void newPeripheralsShareOneStyle() throws IOException {
        for (Peripheral p : peripherals()) {
            if (!NEW.contains(p.type())) continue;
            assertTrue(p.generic(), p.type() + " is a generic source (CC's inventory / fluid / energy methods stay)");
            for (String m : List.of("getState", "getTier", "getEnergy", "getEnergyCapacity"))
                assertTrue(p.methods().contains(m), p.type() + " has " + m);
            for (String m : p.methods()) {
                assertTrue(m.matches("(get|set|is)[A-Z]\\w*"), p.type() + "." + m + ": get / set / is names");
                if (m.startsWith("set") && !OWNED_SETTERS.containsKey(p.type()))
                    assertEquals("setRedstoneMode", m, p.type() + ": the only control is the redstone mode");
            }
            if (p.methods().contains("setRedstoneMode"))
                assertTrue(p.code().contains("tile.computerRedstone(mode)"), p.type() + ": setRedstoneMode goes through the block's computerRedstone");
        }
    }

    /** The Enchanter starts and cancels nothing (XP comes from and goes back to a player); the Ward Crystal changes nothing. */
    @Test
    void readOnlyWhereThereIsNoPlayer() {
        for (String t : List.of("enchanter", "rift_vault", "rift_tank", "ward_crystal")) // #487: the Rift Charger's Control is settable
            for (String m : PINNED.get(t)) assertFalse(m.startsWith("set") || m.equals("start") || m.equals("cancel"), t + "." + m);
    }

    @Test
    void everyNewPeripheralIsRegistered() throws IOException {
        String glue = Files.readString(SRC.resolve("compat/DAComputers.java"));
        int sources = glue.indexOf("registerSources()");
        assertTrue(sources > 0, "DAComputers.registerSources");
        for (Peripheral p : peripherals()) {
            if (!p.generic()) continue;
            int at = glue.indexOf("." + p.cls() + "()");
            assertTrue(at > sources, p.cls() + " is registered in DAComputers.registerSources");
        }
        String content = Files.readString(SRC.resolve("DAContent.java"));
        assertTrue(content.contains("isLoaded(\"computercraft\")) e.enqueueWork(() -> dev.restjack.draconicascension.compat.DAComputers.registerSources())"),
                "registerSources runs once at common setup, only with CC: Tweaked");
    }

    @Test
    void olderBlocksWithPortsAreGenericSources() throws IOException {
        List<String> all = new ArrayList<>(NEW);
        all.addAll(MOVED);
        all.addAll(CAPABILITY);
        assertEquals(PINNED.keySet(), new java.util.HashSet<>(all), "every peripheral is in NEW, MOVED or CAPABILITY");
        String glue = Files.readString(SRC.resolve("compat/DAComputers.java"));
        int sources = glue.indexOf("registerSources()");
        for (Peripheral p : peripherals()) {
            if (MOVED.contains(p.type())) {
                assertTrue(p.generic(), p.type() + " is a generic source (#463)");
                assertFalse(p.code().contains("IPeripheral"), p.type() + " is no longer a peripheral capability");
                assertEquals(glue.indexOf("." + p.cls() + "("), glue.lastIndexOf("." + p.cls() + "("), p.cls() + " is registered once");
                assertTrue(glue.indexOf("." + p.cls() + "()") > sources, p.cls() + " is registered in registerSources");
            }
            if (CAPABILITY.contains(p.type())) assertFalse(p.generic(), p.type() + " keeps its peripheral capability");
        }
    }

    /** A block that keeps the peripheral capability must have no item, fluid or energy port (else move it, as #463 did). */
    @Test
    void capabilityBlocksHaveNoPorts() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String rel = SRC.relativize(p).toString().replace('\\', '/');
                String code = Files.readString(p).replace("\r", "");
                boolean own = rel.startsWith("monitor/") || rel.startsWith("sensor/") || rel.startsWith("weave/");
                int at = -1;
                while ((at = code.indexOf("registerBlockEntity(", at + 1)) >= 0) {
                    int end = code.indexOf(';', at);
                    String call = code.substring(at, end < 0 ? code.length() : end);
                    if (call.contains("PeripheralCapability")) continue;
                    boolean tile = call.contains("TILE_CORE_MONITOR") || call.contains("Sensors.TILE") || call.contains("Weave.TILE")
                            || (own && call.contains("TILE.get()"));
                    if (tile) bad.add(rel + ": " + call.lines().findFirst().orElse(""));
                }
                if (own && code.contains("CapabilityOP.registerBlockEntity(")) bad.add(rel + ": CapabilityOP.registerBlockEntity");
            }
        }
        assertTrue(bad.isEmpty(), "a capability-style peripheral block has a port; make it a generic source (#463):\n" + String.join("\n", bad));
    }

    /**
     * Where a DA method has the name of one of CC's own (#463): only getEnergy and getEnergyCapacity. Both read the same
     * store as CC's energy_storage (OP = FE), so a script gets the block's energy whichever one CC picks.
     */
    @Test
    void onlyTheEnergyPairSharesANameWithCc() throws IOException {
        for (Peripheral p : peripherals()) {
            if (!p.generic()) continue;
            for (String m : p.methods())
                if (CC_OWN.contains(m)) assertTrue(m.equals("getEnergy") || m.equals("getEnergyCapacity"), p.type() + "." + m + " hides a CC method");
        }
    }

    @Test
    void redstoneWords() {
        assertEquals("always_on", ComputerAccess.redstoneName(0));
        assertEquals("with_signal", ComputerAccess.redstoneName(1));
        assertEquals("without_signal", ComputerAccess.redstoneName(2));
        assertEquals("always_off", ComputerAccess.redstoneName(3));
        assertEquals("always_on", ComputerAccess.redstoneName(99), "a broken saved code reads as Always on");
        for (int i = 0; i < 4; i++) assertEquals(i, ComputerAccess.redstoneCode(ComputerAccess.redstoneName(i)));
        assertEquals(3, ComputerAccess.redstoneCode(" Always_Off "), "any case, trimmed");
        assertEquals(-1, ComputerAccess.redstoneCode("pulse"), "Pulse is not on these blocks");
        assertEquals(-1, ComputerAccess.redstoneCode(null));
    }

    @Test
    void setRedstoneNeedsAnOwnerAndAKnownWord() {
        java.util.UUID owner = java.util.UUID.randomUUID();
        int[] got = {-1};
        assertEquals(ComputerAccess.NO_OWNER, ComputerAccess.setRedstone(null, "always_off", c -> got[0] = c));
        assertEquals(-1, got[0], "nothing set on a block with no owner");
        assertNotNull(ComputerAccess.setRedstone(owner, "sometimes", c -> got[0] = c));
        assertEquals(-1, got[0], "nothing set for an unknown word");
        assertNull(ComputerAccess.setRedstone(owner, "without_signal", c -> got[0] = c));
        assertEquals(2, got[0]);
    }

    /** #494: a computer changes nothing on a block no player owns; the Compact Core and Rift Magnet setters check it too. */
    @Test
    void ownerErrorRefusesAnUnownedBlock() {
        assertEquals(ComputerAccess.NO_OWNER, ComputerAccess.ownerError(null));
        assertNull(ComputerAccess.ownerError(java.util.UUID.randomUUID()));
    }

    /** #494: every Compact Core, Rift Magnet and (#499) Disenchanter method that changes the block checks the owner first. */
    @Test
    void coreAndMagnetSettersNeedAnOwner() throws IOException {
        Map<String, List<String>> setters = OWNED_SETTERS;
        assertEquals(3, setters.size());
        for (Peripheral p : peripherals()) {
            List<String> want = setters.get(p.type());
            if (want == null) continue;
            assertTrue(p.code().contains("ComputerAccess.ownerError(tile."), p.type() + ": owned() uses ComputerAccess.ownerError");
            for (String m : want) {
                Matcher body = Pattern.compile("public static [\\w.<>, \\[\\]]+? " + m + "\\([^)]*\\)[^{]*\\{\\s*(?:return )?([^;]*);").matcher(p.code());
                assertTrue(body.find(), p.type() + "." + m + " found");
                assertEquals("owned(tile)", body.group(1).trim(), p.type() + "." + m + ": the first line checks the owner");
            }
            for (String m : p.methods())
                if (m.startsWith("set") || m.startsWith("add") || m.startsWith("remove"))
                    assertTrue(want.contains(m), p.type() + "." + m + ": a new setter must be listed here and check the owner");
        }
    }
}

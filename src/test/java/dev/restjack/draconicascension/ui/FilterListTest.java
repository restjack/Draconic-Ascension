package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.riftmagnet.MagnetLogic;
import dev.restjack.draconicascension.sensor.SensorLogic;
import dev.restjack.draconicascension.vault.VaultFilter;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** #120: the shared filter syntax, matching and editing rules, and that saved entries of every block read the same. */
class FilterListTest {
    private static final List<String> SAMPLES = List.of("", " ", "stone", " Stone ", "minecraft:stone", "create:cogwheel", "@create",
            "@Create", "@create:x", "@", "#", "#ores", "#c:ores", "#C:Ores", "#minecraft:logs", "#a:b:c", "#a:b/c", "a:b:c", ":stone",
            "stone:", "bad item", "@a/b", "a/b:c", "#a/b:c", "p:Steve", "P:steve", "e:zombie", "E:minecraft:zombie", "i:stone",
            "i:minecraft:diamond", "minecraft:zombie", "Steve", "Not_A_Player_Name_Too_Long", "x".repeat(65), "#" + "x".repeat(70),
            "@" + "y".repeat(63), "#c:" + "z".repeat(60), "e:nothing", "@mod.name-1", "#forge:ingots/iron");

    @Test
    void typedItemEntries() {
        FilterList.Syntax s = FilterList.ITEMS;
        assertEquals("minecraft:stone", FilterList.parse(" Stone ", s).entry());
        assertEquals("create:cogwheel", FilterList.parse("create:cogwheel", s).entry());
        assertEquals("@create", FilterList.parse("@Create", s).entry());
        assertEquals("#c:ores", FilterList.parse("#ores", s).entry());
        assertEquals("#minecraft:logs", FilterList.parse("#minecraft:logs", s).entry());
        assertEquals(FilterList.Problem.EMPTY, FilterList.parse("  ", s).problem());
        assertEquals(FilterList.Problem.TOO_LONG, FilterList.parse("x".repeat(FilterList.MAX_LENGTH + 1), s).problem());
        for (String bad : List.of("@create:x", "a:b:c", ":stone", "bad item", "#", "@", "#a:b:c"))
            assertEquals(FilterList.Problem.BAD, FilterList.parse(bad, s).problem(), bad);
        assertEquals(FilterList.Problem.NOT_HERE, FilterList.parse("minecraft:stone", FilterList.MODS_AND_TAGS).problem());
        assertEquals(FilterList.Problem.NOT_HERE, FilterList.parse("#c:ores", FilterList.WORLD).problem());
    }

    @Test
    void typedWorldEntries() {
        Predicate<String> mob = Set.of("minecraft:zombie")::contains, item = Set.of("minecraft:stone", "minecraft:diamond")::contains;
        FilterList.Syntax s = FilterList.WORLD;
        assertEquals("p:Steve", FilterList.parse("Steve", s, mob, item).entry());
        assertEquals("p:steve", FilterList.parse("P:steve", s, mob, item).entry());
        assertEquals("e:minecraft:zombie", FilterList.parse("e:zombie", s, mob, item).entry());
        assertEquals("e:minecraft:zombie", FilterList.parse("minecraft:zombie", s, mob, item).entry());
        assertEquals("i:minecraft:stone", FilterList.parse("i:stone", s, mob, item).entry());
        assertNull(FilterList.parse("e:stone", s, mob, item).entry());
        assertNull(FilterList.parse("Not_A_Player_Name_Too_Long", s, mob, item).entry());
    }

    @Test
    void matchingAndTheSwitch() {
        Set<String> tags = Set.of("c:ores");
        List<String> e = List.of("minecraft:cobblestone", "@create", "#c:ores");
        assertTrue(FilterList.matches(e, "minecraft:cobblestone", tags::contains));
        assertTrue(FilterList.matches(e, "create:cogwheel", t -> false));
        assertTrue(FilterList.matches(e, "minecraft:iron_ore", tags::contains));
        assertFalse(FilterList.matches(e, "createaddition:wire", t -> false));
        assertTrue(FilterList.allows(FilterList.Mode.OFF, false));
        assertTrue(FilterList.allows(FilterList.Mode.ALLOW, true));
        assertFalse(FilterList.allows(FilterList.Mode.ALLOW, false));
        assertFalse(FilterList.allows(FilterList.Mode.DENY, true));
        assertEquals(FilterList.Mode.DENY, FilterList.Mode.of(2));
        assertEquals(FilterList.Mode.OFF, FilterList.Mode.of(7));
        // world: an entry narrows only its own kind
        List<String> w = List.of("p:Steve", "e:minecraft:zombie");
        assertTrue(FilterList.passesByKind(w, FilterList.Kind.PLAYER, "steve"));
        assertFalse(FilterList.passesByKind(w, FilterList.Kind.PLAYER, "Alex"));
        assertTrue(FilterList.passesByKind(w, FilterList.Kind.DROPPED, "minecraft:stone"));
    }

    @Test
    void addingAndTheHeldItemPicker() {
        assertEquals(FilterList.Added.ADDED, FilterList.check(List.of("a:b"), "a:c", 2));
        assertEquals(FilterList.Added.ALREADY, FilterList.check(List.of("a:b"), "a:b", 2));
        assertEquals(FilterList.Added.FULL, FilterList.check(List.of("a:b", "a:c"), "a:d", 2));
        assertEquals(List.of("minecraft:iron_ore", "@minecraft", "#c:ores", "#minecraft:iron_ores"),
                FilterList.choices("minecraft:iron_ore", List.of("minecraft:iron_ores", "c:ores"), FilterList.ITEMS));
        assertEquals(List.of("@minecraft", "#c:ores"), FilterList.choices("minecraft:iron_ore", List.of("c:ores"), FilterList.MODS_AND_TAGS));
        assertEquals(List.of(), FilterList.choices("", List.of(), FilterList.ITEMS));
        // #118: the Sensor's world filter adds the held item as a dropped-item entry (no mods or tags)
        assertEquals(List.of("i:minecraft:iron_ore"), FilterList.choices("minecraft:iron_ore", List.of("c:ores"), FilterList.WORLD));
    }

    @Test
    void kindPrefixesOnlyOnWorldFilters() {
        assertEquals(FilterList.Kind.ITEM, FilterList.kind("e:thing", FilterList.ITEMS));
        assertEquals(FilterList.Kind.MOB, FilterList.kind("e:minecraft:zombie", FilterList.WORLD));
        assertEquals("c:ores", FilterList.value("#c:ores", FilterList.ITEMS));
        assertEquals("Steve", FilterList.value("p:Steve"));
    }

    // ------------------------------------------------------------------ old saves read the same (#120 changed no saved shape)

    @Test
    void vaultChipsReadAsBefore() {
        for (String raw : SAMPLES) assertEquals(oldVaultChip(raw), VaultFilter.chip(raw), raw);
        VaultFilter old = new VaultFilter(true, List.of("minecraft:stone"), List.of("#c:ores", "@create", "#forge:ingots/iron"));
        assertEquals(List.of("#c:ores", "@create", "#forge:ingots/iron"), old.chips);
        assertTrue(old.listed("create:cog", "create", List.of()));
        assertTrue(old.listed("x:y", "x", List.of("forge:ingots/iron")));
        assertFalse(old.allows("minecraft:stone", "minecraft", List.of()));
        assertTrue(old.allows("minecraft:dirt", "minecraft", List.of()));
        assertEquals(FilterList.Mode.DENY, old.mode());
    }

    @Test
    void sensorEntriesReadAsBefore() {
        Predicate<String> mob = Set.of("minecraft:zombie")::contains, item = Set.of("minecraft:stone", "minecraft:diamond")::contains;
        for (String raw : SAMPLES) assertEquals(oldSensor(raw, mob, item), SensorLogic.normalize(raw, mob, item), raw);
    }

    @Test
    void magnetSavedEntriesStayAndTypedOnesMatchTheVault() {
        // the load path is the old reader: every entry an old magnet saved reads back the same
        for (String raw : SAMPLES) {
            String saved = MagnetLogic.normalize(raw);
            if (saved != null) assertEquals(saved, MagnetLogic.normalize(saved), raw);
        }
        assertEquals("#minecraft:logs", MagnetLogic.normalize("#minecraft:logs"));
        // newly typed: the shared syntax ("#ores" is "#c:ores", like the Vault)
        assertEquals("#c:ores", MagnetLogic.entry("#ores"));
        assertEquals("minecraft:stone", MagnetLogic.entry("Stone"));
        // typed entries the old reader also took come out the same, apart from bare tags
        for (String raw : SAMPLES) {
            String now = MagnetLogic.entry(raw), old = MagnetLogic.normalize(raw);
            if (now != null && !raw.strip().matches("#[^:]+")) assertEquals(old, now, raw);
        }
    }

    // the readers as they were before #120

    private static String oldVaultChip(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.length() < 2 || s.length() > VaultFilter.CHIP_MAX) return null;
        char kind = s.charAt(0);
        String body = s.substring(1);
        if (kind == '@') return ns(body) ? s : null;
        if (kind != '#') return null;
        if (!body.contains(":")) body = "c:" + body;
        int colon = body.indexOf(':');
        String n = body.substring(0, colon), path = body.substring(colon + 1);
        if (!ns(n) || !path.matches("[a-z0-9_./-]+")) return null;
        return "#" + n + ":" + path;
    }

    private static boolean ns(String s) {
        return s.matches("[a-z0-9_.-]+");
    }

    private static final Pattern PLAYER = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    private static String oldSensor(String raw, Predicate<String> isEntity, Predicate<String> isItem) {
        if (raw == null) return null;
        String s = raw.strip();
        if (s.isEmpty() || s.length() > SensorLogic.ENTRY_MAX) return null;
        String low = s.toLowerCase(Locale.ROOT);
        if (low.startsWith("p:")) return player(s.substring(2).strip());
        if (low.startsWith("e:")) {
            String id = id(low.substring(2).strip());
            return id != null && isEntity.test(id) ? "e:" + id : null;
        }
        if (low.startsWith("i:")) {
            String id = id(low.substring(2).strip());
            return id != null && isItem.test(id) ? "i:" + id : null;
        }
        if (s.indexOf(':') < 0) return player(s);
        String id = id(low);
        if (id == null) return null;
        if (isEntity.test(id)) return "e:" + id;
        if (isItem.test(id)) return "i:" + id;
        return null;
    }

    private static String player(String name) {
        return PLAYER.matcher(name).matches() ? "p:" + name : null;
    }

    private static String id(String s) {
        String id = s.indexOf(':') < 0 ? "minecraft:" + s : s;
        return ID.matcher(id).matches() ? id : null;
    }
}

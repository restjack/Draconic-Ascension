package dev.restjack.draconicascension.riftmagnet;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.ui.BreakTimes;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MagnetLogicTest {
    private static final Path RECIPES = Path.of("src/main/resources/data/draconicascension/recipe");

    /** #121: the magnet counts on the DA tier scale, the same numbers as the break table and the Rift tiers. */
    @Test
    void tiersUseTheDaScale() {
        assertEquals(List.of("drake", "wyvern", "draconic", "chaotic"), MagnetLogic.TIER_NAMES);
        assertEquals(BreakTimes.TIER_NAMES.subList(0, 4), MagnetLogic.TIER_NAMES);
        assertEquals(List.of(RiftLogic.TIER_NAMES).subList(0, 4), MagnetLogic.TIER_NAMES, "magnet tier = Rift tier for channel draws");
        assertEquals(BreakTimes.DRAKE, MagnetLogic.DRAKE);
        assertEquals(BreakTimes.CHAOTIC, MagnetLogic.CHAOTIC);
    }

    /** #145 / #121: the tier passed to the Rift is the magnet's own; before #121 a Wyvern magnet (code 0) drew as Drake. */
    @Test
    void drawsFromTheRiftAsItsOwnTier() {
        assertEquals(RiftLogic.DRAKE, MagnetLogic.riftTier(MagnetLogic.DRAKE));
        assertEquals(RiftLogic.WYVERN, MagnetLogic.riftTier(MagnetLogic.WYVERN));
        assertEquals(RiftLogic.DRACONIC, MagnetLogic.riftTier(MagnetLogic.DRACONIC));
        assertEquals(RiftLogic.CHAOTIC, MagnetLogic.riftTier(MagnetLogic.CHAOTIC));
        assertNotEquals(RiftLogic.CREATIVE, MagnetLogic.riftTier(99), "never more than Chaotic");
    }

    /** #121: the tier is the block id, never a saved int, so the old ids keep their tier (MIGRATIONS.md, way 2). */
    @Test
    void oldIdsKeepTheirTier() {
        assertEquals(MagnetLogic.WYVERN, MagnetLogic.tierOfId("wyvern_rift_magnet"));
        assertEquals(MagnetLogic.DRACONIC, MagnetLogic.tierOfId("draconic_rift_magnet"));
        assertEquals(MagnetLogic.CHAOTIC, MagnetLogic.tierOfId("chaotic_rift_magnet"));
        assertEquals(MagnetLogic.DRAKE, MagnetLogic.tierOfId("drake_rift_magnet"), "Drake is a new id");
        assertEquals(-1, MagnetLogic.tierOfId("rift_magnet"));
        assertEquals(BreakTimes.FAMILIES.stream().filter(f -> f.suffix().equals("rift_magnet")).findFirst().orElseThrow().ids(),
                MagnetLogic.TIER_NAMES.stream().map(t -> t + "_rift_magnet").toList(), "break table has all four");
        assertTrue(MagnetLogic.canUpgrade(MagnetLogic.DRAKE));
        assertTrue(MagnetLogic.canUpgrade(MagnetLogic.DRACONIC));
        assertFalse(MagnetLogic.canUpgrade(MagnetLogic.CHAOTIC));
    }

    private static JsonObject recipe(String path) throws IOException {
        return JsonParser.parseString(Files.readString(RECIPES.resolve(path))).getAsJsonObject();
    }

    /** #121: Drake on a crafting table in the Drake gadgets' pattern, Draconic's Magnet in the middle; Wyvern fuses from Drake. */
    @Test
    void drakeRecipeAndWyvernCatalyst() throws IOException {
        JsonObject drake = recipe("gadgets/drake_rift_magnet.json"), core = recipe("gadgets/drake_compact_energy_core.json");
        assertEquals("minecraft:crafting_shaped", drake.get("type").getAsString());
        assertEquals(core.get("pattern").toString().replace('R', 'H').replace('E', 'M'), drake.get("pattern").toString(),
                "same pattern as the Drake Compact Energy Core and Generator");
        assertEquals("draconicevolution:magnet", drake.getAsJsonObject("key").get("M").getAsString(), "Draconic's Magnet in the middle");
        for (String k : List.of("I", "C")) assertEquals(core.getAsJsonObject("key").get(k), drake.getAsJsonObject("key").get(k), "key " + k);
        assertEquals("draconicascension:drake_rift_magnet", drake.getAsJsonObject("result").get("id").getAsString());
        assertTrue(drake.toString().contains("\"key\":\"gadgets\""), "behind the gadgets switch");
        assertEquals("draconicascension:drake_rift_magnet", recipe("gadgets/wyvern_rift_magnet.json").get("catalyst").getAsString(),
                "Wyvern fuses from the Drake magnet");
    }

    @Test
    void normalizesEntries() {
        assertEquals("minecraft:stone", MagnetLogic.normalize(" Stone "));
        assertEquals("create:cogwheel", MagnetLogic.normalize("create:cogwheel"));
        assertEquals("@create", MagnetLogic.normalize("@Create"));
        assertEquals("#c:ores", MagnetLogic.normalize("#c:ores"));
        assertEquals("#minecraft:logs", MagnetLogic.normalize("#logs"));
        assertNull(MagnetLogic.normalize(""));
        assertNull(MagnetLogic.normalize("@create:x"));
        assertNull(MagnetLogic.normalize("a:b:c"));
        assertNull(MagnetLogic.normalize(":stone"));
        assertNull(MagnetLogic.normalize("bad item"));
        assertNull(MagnetLogic.normalize("#"));
        assertNull(MagnetLogic.normalize("x".repeat(MagnetLogic.ENTRY_MAX + 1)));
    }

    @Test
    void filterMatchesItemModAndTag() {
        Set<String> tags = Set.of("c:ores", "minecraft:logs");
        List<String> entries = List.of("minecraft:cobblestone", "@create", "#c:ores");
        assertTrue(MagnetLogic.matches(entries, "minecraft:cobblestone", tags::contains));
        assertTrue(MagnetLogic.matches(entries, "create:cogwheel", t -> false));
        assertTrue(MagnetLogic.matches(entries, "minecraft:iron_ore", tags::contains));
        assertFalse(MagnetLogic.matches(entries, "minecraft:dirt", t -> false));
        assertFalse(MagnetLogic.matches(entries, "createaddition:wire", t -> false)); // a longer mod id is a different mod
    }

    @Test
    void filterModes() {
        assertTrue(MagnetLogic.allowed(MagnetLogic.FILTER_OFF, false));
        assertTrue(MagnetLogic.allowed(MagnetLogic.FILTER_ALLOW, true));
        assertFalse(MagnetLogic.allowed(MagnetLogic.FILTER_ALLOW, false));
        assertFalse(MagnetLogic.allowed(MagnetLogic.FILTER_DENY, true));
        assertTrue(MagnetLogic.allowed(MagnetLogic.FILTER_DENY, false));
    }

    @Test
    void throwCooldown() {
        assertTrue(MagnetLogic.thrownRecently(true, 10, 60));
        assertFalse(MagnetLogic.thrownRecently(true, 60, 60));
        assertFalse(MagnetLogic.thrownRecently(false, 0, 60)); // mob drops: at once
    }

    @Test
    void boxClamp() {
        int[] r = {20, 3, 0}, o = {0, 7, -9};
        MagnetLogic.clampBox(r, o, 8);
        assertArrayEquals(new int[]{8, 3, 0}, r); // radius capped at reach
        assertArrayEquals(new int[]{0, 5, -8}, o); // offset pulled in so offset +- radius stays within 8
        int[] r2 = {-2, 8, 8}, o2 = {0, 1, -1};
        MagnetLogic.clampBox(r2, o2, 8);
        assertArrayEquals(new int[]{0, 8, 8}, r2);
        assertArrayEquals(new int[]{0, 0, 0}, o2); // a full-reach axis can't be moved
        int[] box = dev.restjack.draconicascension.fieldcrystal.FieldLogic.box(new int[]{2, 1, 0}, new int[]{3, -1, 0});
        assertArrayEquals(new int[]{1, -2, 0, 5, 0, 0}, box);
    }

    @Test
    void oldRangeMigrates() {
        assertArrayEquals(new int[]{5, 5, 5}, MagnetLogic.radiusFromRange(5, 16));
        assertArrayEquals(new int[]{8, 8, 8}, MagnetLogic.radiusFromRange(30, 8)); // above the tier: full reach
        assertEquals("17x17x17", MagnetLogic.size(MagnetLogic.radiusFromRange(8, 8)));
    }

    @Test
    void boxUpkeepFollowsVolume() {
        int[] full = {8, 8, 8};
        assertEquals(4913, MagnetLogic.volume(full));
        assertEquals(MagnetLogic.upkeep(256, 1, 8), MagnetLogic.upkeep(256, 1, 8, full)); // full box = the old full-range cost
        assertEquals(256L * 3 * 4, MagnetLogic.upkeep(256, 3, 32, new int[]{32, 32, 32}));
        assertEquals(1, MagnetLogic.upkeep(256, 1, 8, new int[]{0, 0, 0})); // one block: at least 1 OP/t
        assertEquals((long) Math.ceil(256 * 17 * 17 * 3 / 4913.0), MagnetLogic.upkeep(256, 1, 8, new int[]{8, 1, 8})); // a flat layer
        assertTrue(MagnetLogic.upkeep(256, 2, 16, new int[]{4, 4, 4}) < MagnetLogic.upkeep(256, 2, 16, new int[]{16, 16, 16}));
        assertEquals(0, MagnetLogic.upkeep(0, 3, 32, new int[]{32, 32, 32})); // free when the config cost is 0
    }

    @Test
    void costs() {
        assertEquals(256, MagnetLogic.upkeep(256, 1, 8));
        assertEquals(256, MagnetLogic.upkeep(256, 1, 3)); // a small range still pays the base
        assertEquals(256L * 3 * 4, MagnetLogic.upkeep(256, 3, 32));
        assertEquals(256L * 2 * 2, MagnetLogic.upkeep(256, MagnetLogic.DRACONIC, 16), "Draconic upkeep unchanged by #121");
        assertEquals(128, MagnetLogic.upkeep(256, MagnetLogic.DRAKE, 4), "Drake pays half the base (#121)");
        assertEquals(1, MagnetLogic.upkeep(1, MagnetLogic.DRAKE, 4), "rounded up: never free unless the base is 0");
        assertEquals(0, MagnetLogic.upkeep(0, MagnetLogic.DRAKE, 4));
        assertEquals(5, MagnetLogic.affordable(1000, 200, 64));
        assertEquals(64, MagnetLogic.affordable(1_000_000, 200, 64));
        assertEquals(0, MagnetLogic.affordable(199, 200, 64));
        assertEquals(64, MagnetLogic.affordable(0, 0, 64)); // free when the config cost is 0
    }

    @Test
    void redstone() {
        assertTrue(MagnetLogic.redstoneAllows(MagnetLogic.RS_IGNORE, false));
        assertTrue(MagnetLogic.redstoneAllows(MagnetLogic.RS_HIGH, true));
        assertFalse(MagnetLogic.redstoneAllows(MagnetLogic.RS_HIGH, false));
        assertTrue(MagnetLogic.redstoneAllows(MagnetLogic.RS_LOW, false));
    }

    // ------------------------------------------------------------------ M2: claims and wards

    @Test
    void ownedMagnetSkipsOtherTeamsClaimsAndWards() {
        assertFalse(MagnetLogic.forbidden(true, true, false, false, false, false), "wild chunk");
        assertFalse(MagnetLogic.forbidden(true, true, true, true, false, false), "own team's claim");
        assertTrue(MagnetLogic.forbidden(true, true, true, false, false, false), "another team's claim");
        assertFalse(MagnetLogic.forbidden(true, true, false, false, true, false), "own team's ward");
        assertTrue(MagnetLogic.forbidden(true, true, false, false, true, true), "a foreign ward");
        assertTrue(MagnetLogic.forbidden(true, true, true, true, true, true), "own claim but a foreign ward");
    }

    @Test
    void unownedMagnetSkipsEveryClaimedOrWardedChunk() {
        assertFalse(MagnetLogic.forbidden(true, false, false, false, false, false), "wild chunk");
        assertTrue(MagnetLogic.forbidden(true, false, true, false, false, false), "any claim");
        assertTrue(MagnetLogic.forbidden(true, false, false, false, true, false), "any active ward");
    }

    @Test
    void serverConfigOffAllowsEverything() {
        assertFalse(MagnetLogic.forbidden(false, false, true, false, true, true));
        assertFalse(MagnetLogic.forbidden(false, true, true, false, true, true));
    }
}

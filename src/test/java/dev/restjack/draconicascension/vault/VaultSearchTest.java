package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The search box: name, @mod, #tag, mixed queries, case. */
class VaultSearchTest {
    static final VaultSearch.Entry OAK = new VaultSearch.Simple("Oak Log", "minecraft:oak_log", "minecraft", "Minecraft",
            List.of("minecraft:logs", "minecraft:oak_logs", "minecraft:logs_that_burn"));
    static final VaultSearch.Entry INGOT = new VaultSearch.Simple("Draconium Ingot", "draconicevolution:draconium_ingot", "draconicevolution",
            "Draconic Evolution", List.of("c:ingots", "c:ingots/draconium"));
    static final VaultSearch.Entry STONE = new VaultSearch.Simple("Stone", "minecraft:stone", "minecraft", "Minecraft", List.of("c:stones"));

    static boolean m(String q, VaultSearch.Entry e) {
        return VaultSearch.parse(q).matches(e);
    }

    @Test
    void emptyMatchesEverything() {
        assertTrue(VaultSearch.parse("").isEmpty());
        assertTrue(VaultSearch.parse("   ").isEmpty());
        assertTrue(VaultSearch.parse(null).isEmpty());
        assertTrue(m("", OAK));
        assertTrue(VaultSearch.parse("@").isEmpty(), "a lone @ is no filter yet");
        assertTrue(VaultSearch.parse("#").isEmpty());
    }

    @Test
    void name() {
        assertTrue(m("oak", OAK));
        assertTrue(m("log", OAK));
        assertFalse(m("oak", STONE));
        assertTrue(m("oak_log", OAK), "the id matches too");
    }

    @Test
    void mod() {
        assertTrue(m("@minecraft", OAK));
        assertFalse(m("@minecraft", INGOT));
        assertTrue(m("@draconic", INGOT), "part of the id");
        assertTrue(m("@evolution", INGOT), "part of the display name");
    }

    @Test
    void tag() {
        assertTrue(m("#logs", OAK));
        assertTrue(m("#c:ingots", INGOT));
        assertTrue(m("#ingots/draconium", INGOT));
        assertFalse(m("#logs", STONE));
    }

    @Test
    void mixedQueriesNeedEveryPart() {
        assertTrue(m("@minecraft #logs oak", OAK));
        assertFalse(m("@minecraft #logs stone", OAK));
        assertFalse(m("@draconic #logs", OAK));
        assertTrue(m("draconium @draconic #ingots", INGOT));
        assertFalse(m("oak log birch", OAK), "every word must match");
    }

    @Test
    void caseDoesNotMatter() {
        assertTrue(m("OAK", OAK));
        assertTrue(m("@MineCraft", OAK));
        assertTrue(m("#LOGS", OAK));
        VaultSearch.Query q = VaultSearch.parse("  Oak   @MC  #Logs ");
        assertEquals(List.of("oak"), q.words());
        assertEquals(List.of("mc"), q.mods());
        assertEquals(List.of("logs"), q.tags());
    }

    /** #281: a vanilla item matches @minecraft by its id's namespace, also when the mod list gives no display name. */
    @Test
    void vanillaModByIdAlone() {
        VaultSearch.Entry sword = new VaultSearch.Simple("Diamond Sword", "minecraft:diamond_sword", "minecraft", "minecraft", List.of());
        assertTrue(m("@minecraft", sword));
        assertTrue(m("@mine", sword), "part of the mod id");
        assertTrue(m("@minecraft sword", sword));
        assertFalse(m("@minecraft #swords", sword), "no tags known: a # part matches nothing");
    }

    /** #281: "N found" counts filled slots that match; empty slots (kept or not) are not counted. */
    @Test
    void foundCount() {
        VaultSearch.Entry[] slots = {OAK, STONE, null, INGOT, OAK, null};
        java.util.function.IntPredicate filled = i -> slots[i] != null;
        assertEquals(4, VaultSearch.count(slots.length, filled, i -> true), "every filled slot");
        assertEquals(3, VaultSearch.count(slots.length, filled, i -> slots[i] != null && VaultSearch.parse("@minecraft").matches(slots[i])));
        assertEquals(2, VaultSearch.count(slots.length, filled, i -> slots[i] != null && VaultSearch.parse("@minecraft #logs").matches(slots[i])));
        assertEquals(0, VaultSearch.count(slots.length, filled, i -> slots[i] != null && VaultSearch.parse("@nomod").matches(slots[i])));
        assertEquals(0, VaultSearch.count(slots.length, filled, i -> i == 2 || i == 5), "an empty slot that matches is not counted");
        assertEquals(0, VaultSearch.count(0, filled, i -> true));
    }

    /**
     * #281: the screen export runs at the title screen, where items have no tags, so its old query "@minecraft #logs"
     * found nothing. Its query now has no tag part and finds the sample's logs.
     */
    @Test
    void exportQueryFindsLogsWithoutTags() {
        String[] ids = {"cobblestone", "stone", "oak_log", "birch_log", "spruce_log", "iron_ingot", "diamond", "diamond_sword"};
        java.util.List<VaultSearch.Entry> vanilla = new java.util.ArrayList<>();
        for (String id : ids) vanilla.add(new VaultSearch.Simple(id.replace('_', ' '), "minecraft:" + id, "minecraft", "Minecraft", List.of()));
        String q = dev.restjack.draconicascension.vault.client.VaultShots.SEARCH;
        assertFalse(q.contains("#"), "no tags at the title screen");
        assertEquals(0, VaultSearch.count(vanilla.size(), i -> true, i -> VaultSearch.parse("@minecraft #logs").matches(vanilla.get(i))));
        assertEquals(3, VaultSearch.count(vanilla.size(), i -> true, i -> VaultSearch.parse(q).matches(vanilla.get(i))));
        assertEquals(1, VaultSearch.parse(q).mods().size(), "the shot shows a mod part");
    }
}

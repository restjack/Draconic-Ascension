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
}

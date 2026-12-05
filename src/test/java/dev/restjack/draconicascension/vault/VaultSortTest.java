package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Run 2f: the six sort orders, their badges, and a sort through the model (pins and memory stay). */
class VaultSortTest {
    /** Keys are "mod:name"; the display name is the part after the colon. */
    private static final VaultSort.Info<String> INFO = new VaultSort.Info<>() {
        @Override public String name(String k) { return k.substring(k.indexOf(':') + 1); }
        @Override public String mod(String k) { return k.substring(0, k.indexOf(':')); }
        @Override public String id(String k) { return k; }
    };
    private static final Map<String, Long> TOTALS = Map.of("minecraft:stone", 500L, "minecraft:apple", 3L, "zmod:bolt", 40L, "amod:cog", 40L);

    private static List<String> sorted(VaultSort.Order o) {
        List<String> l = new ArrayList<>(TOTALS.keySet());
        l.sort(VaultSort.comparator(o, INFO, TOTALS));
        return l;
    }

    @Test
    void eachOrder() {
        assertEquals(List.of("minecraft:apple", "zmod:bolt", "amod:cog", "minecraft:stone"), sorted(VaultSort.Order.NAME_AZ));
        assertEquals(List.of("minecraft:stone", "amod:cog", "zmod:bolt", "minecraft:apple"), sorted(VaultSort.Order.NAME_ZA));
        assertEquals(List.of("minecraft:stone", "zmod:bolt", "amod:cog", "minecraft:apple"), sorted(VaultSort.Order.COUNT_DESC), "ties by name");
        assertEquals(List.of("minecraft:apple", "zmod:bolt", "amod:cog", "minecraft:stone"), sorted(VaultSort.Order.COUNT_ASC));
        assertEquals(List.of("amod:cog", "minecraft:apple", "minecraft:stone", "zmod:bolt"), sorted(VaultSort.Order.MOD_AZ));
        assertEquals(List.of("zmod:bolt", "minecraft:apple", "minecraft:stone", "amod:cog"), sorted(VaultSort.Order.MOD_ZA), "names stay A-Z within a mod");
    }

    @Test
    void badgesAndIds() {
        String[] badges = {"A↓", "Z↓", "9↓", "1↓", "@↓", "@↑"};
        VaultSort.Order[] all = VaultSort.Order.values();
        assertEquals(6, all.length);
        for (int i = 0; i < all.length; i++) {
            assertEquals(badges[i], all[i].badge);
            assertSame(all[i], VaultSort.Order.of(i));
            assertSame(all[i], VaultSort.Order.of(all[i].id));
        }
        assertSame(VaultSort.Order.NAME_AZ, VaultSort.Order.of(99));
        assertSame(VaultSort.Order.NAME_AZ, VaultSort.Order.of("nope"));
    }

    @Test
    void modelSortKeepsPinsAndMemory() {
        VaultModel<String> m = new VaultModel<>(new VaultModel.Items<>() {
            @Override public int maxStack(String k) { return 64; }
            @Override public long bytes(String k) { return 10; }
        }, 6, 2, 1 << 20, 1 << 16);
        m.set(0, "zmod:bolt", 5);
        m.set(1, "minecraft:stone", 100);
        m.set(2, "amod:cog", 7);
        m.set(3, "minecraft:apple", 2);
        m.setPinned(2, true);
        assertTrue(m.sort(VaultSort.comparator(VaultSort.Order.COUNT_DESC, INFO, m.totals())));
        assertEquals("minecraft:stone", m.key(0));
        assertEquals("zmod:bolt", m.key(1));
        assertEquals("amod:cog", m.key(2), "pinned slot stays");
        assertEquals("minecraft:apple", m.key(3));
        assertEquals(114, m.totalItems());
    }
}

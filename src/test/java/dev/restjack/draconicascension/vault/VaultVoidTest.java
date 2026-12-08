package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Run 2g: the Void card's list, modes, quick picks, Keep enchanted, the tray and the day count. */
class VaultVoidTest {
    static VaultVoid.Item item(String id, int maxStack, boolean damaged, boolean enchanted, String... tags) {
        return new VaultVoid.Item(id, id.substring(0, id.indexOf(':')), List.of(tags), maxStack, damaged, enchanted);
    }

    @Test
    void defaults() {
        VaultVoid.Setup d = VaultVoid.Setup.DEFAULT;
        assertEquals(VaultVoid.ALWAYS, d.mode());
        assertFalse(d.unstackable(), "quick picks off by default");
        assertFalse(d.damaged());
        assertTrue(d.keepEnchanted(), "Keep enchanted on by default");
        assertTrue(d.idle(), "an empty card destroys nothing");
        assertFalse(VaultVoid.listed(d, item("minecraft:iron_sword", 1, true, false)));
    }

    @Test
    void listTagsModsAndQuickPicks() {
        VaultVoid.Setup s = VaultVoid.Setup.DEFAULT.withItem(0, "minecraft:rotten_flesh").withChip("#c:armors").withChip("@quark");
        assertTrue(VaultVoid.listed(s, item("minecraft:rotten_flesh", 64, false, false)));
        assertTrue(VaultVoid.listed(s, item("minecraft:iron_helmet", 1, false, false, "c:armors")));
        assertTrue(VaultVoid.listed(s, item("quark:thing", 64, false, false)));
        assertFalse(VaultVoid.listed(s, item("quarkoddities:thing", 64, false, false)), "a longer mod id is another mod (FilterList, #130)");
        assertFalse(VaultVoid.listed(s, item("minecraft:cobblestone", 64, false, false)));
        assertFalse(VaultVoid.listed(s, item("minecraft:iron_helmet", 1, false, true, "c:armors")), "Keep enchanted wins");
        assertTrue(VaultVoid.listed(s.withFlag(2, false), item("minecraft:iron_helmet", 1, false, true, "c:armors")));
        VaultVoid.Setup q = VaultVoid.Setup.DEFAULT.withFlag(0, true).withFlag(1, true);
        assertTrue(VaultVoid.listed(q, item("minecraft:bow", 1, false, false)), "anything that doesn't stack");
        assertTrue(VaultVoid.listed(q.withFlag(0, false), item("minecraft:bow", 1, true, false)), "damaged items");
        assertFalse(VaultVoid.listed(q, item("minecraft:stone", 64, false, false)));
        assertTrue(s.usesTags());
    }

    @Test
    void modes() {
        VaultVoid.Setup always = VaultVoid.Setup.DEFAULT, full = always.withMode(VaultVoid.WHEN_FULL);
        assertEquals(64, VaultVoid.destroyed(always, true, 64, 64), "Always: as soon as pipes bring them in");
        assertEquals(0, VaultVoid.destroyed(full, true, 64, 64), "Only when full: everything fits");
        assertEquals(24, VaultVoid.destroyed(full, true, 64, 40), "the rest that doesn't fit");
        assertEquals(0, VaultVoid.destroyed(always, false, 64, 0), "not listed");
    }

    @Test
    void setupLimits() {
        VaultVoid.Setup s = VaultVoid.Setup.DEFAULT;
        for (int i = 0; i < 12; i++) s = s.withItem(99, "minecraft:item" + i);
        assertEquals(VaultVoid.ITEMS, s.items().size(), "9 items");
        assertSame(s, s.withItem(0, "minecraft:item3"), "already listed");
        assertEquals("minecraft:item1", s.withoutItem(0).items().get(0));
        assertEquals(List.of("#c:armors"), VaultVoid.Setup.DEFAULT.withChip("#armors").chips(), "a bare tag gets c:");
        assertSame(VaultVoid.Setup.DEFAULT, VaultVoid.Setup.DEFAULT.withChip("armors"), "not a chip");
    }

    @Test
    void trayKeepsTheLastNineForFiveMinutes() {
        VaultVoid.Tray<String> t = new VaultVoid.Tray<>();
        long keep = 300_000;
        for (int i = 0; i < 11; i++) t.add("item" + i, 1, 1000 + i);
        assertEquals(9, t.entries(2000, keep).size());
        assertEquals("item10", t.entries(2000, keep).get(0).item(), "newest first");
        t.add("item5", 3, 3000);
        assertEquals("item5", t.get(0).item());
        assertEquals(4, t.get(0).count(), "the same item adds to its entry");
        assertEquals(2, t.take(0, 2));
        assertEquals(2, t.get(0).count());
        assertEquals(2, t.take(0, 64));
        assertNotEquals("item5", t.get(0).item(), "taken in full");
        t.putBack(0, "item5", 1, 3000);
        assertEquals("item5", t.get(0).item());
        assertTrue(t.entries(1000 + keep + 3000, keep).isEmpty(), "gone after 5 minutes");
    }

    @Test
    void destroyedTodayResetsOnANewDay() {
        VaultVoid.Day d = new VaultVoid.Day();
        d.add(100, 20_000);
        d.add(50, 20_000);
        assertEquals(150, d.count(20_000));
        assertEquals(0, d.count(20_001), "real midnight, server time");
        d.add(7, 20_001);
        assertEquals(7, d.count(20_001));
    }
}

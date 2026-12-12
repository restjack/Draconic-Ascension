package dev.restjack.draconicascension.enchanter;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** #434: the Enchanter's learned library and its pay-over-time job (plain Java), and the block always dropping. */
class EnchanterLibraryTest {
    @Test
    void aBookRaisesButNeverCombines() {
        EnchanterLibrary l = EnchanterLibrary.EMPTY.learnAll(Map.of("minecraft:sharpness", 3, "minecraft:unbreaking", 2));
        assertEquals(3, l.level("minecraft:sharpness"));
        assertEquals(2, l.size());
        assertSame(l, l.learn("minecraft:sharpness", 3), "the same level: nothing new");
        assertSame(l, l.learn("minecraft:sharpness", 2), "a lower book: nothing new");
        assertEquals(3, l.learn("minecraft:sharpness", 3).level("minecraft:sharpness"), "two III books do not make IV");
        EnchanterLibrary up = l.learn("minecraft:sharpness", 5);
        assertEquals(5, up.level("minecraft:sharpness"), "a higher book raises it");
        assertEquals(1, l.raisedIn(up));
        assertEquals(3, l.level("minecraft:sharpness"), "the old library is unchanged");
        assertEquals(0, l.level("minecraft:thorns"));
        assertFalse(l.knows("minecraft:thorns"));
        assertSame(l, l.learn("minecraft:thorns", 0), "level 0 teaches nothing");
        assertEquals(255, EnchanterLibrary.EMPTY.learn("x:y", 9999).level("x:y"), "held to the game's top");
        assertEquals(1, EnchanterLibrary.EMPTY.learn("Minecraft:Thorns", 1).level("minecraft:thorns"), "ids are lower case");
    }

    @Test
    void encodeRoundTrips() {
        EnchanterLibrary l = EnchanterLibrary.of(Map.of("minecraft:thorns", 3, "minecraft:sharpness", 7, "somemod:zap", 1));
        assertEquals("minecraft:sharpness=7,minecraft:thorns=3,somemod:zap=1", l.encode());
        assertEquals(l, EnchanterLibrary.decode(l.encode()));
        assertSame(EnchanterLibrary.EMPTY, EnchanterLibrary.decode(""));
        assertEquals(Map.of("a:b", 2), EnchanterLibrary.decode("a:b=2,bad,=3,c:d=x,e:f=0").levels(), "bad parts are skipped");
    }

    @Test
    void anUpgradeKeepsTheHigherOfBoth() {
        EnchanterLibrary a = EnchanterLibrary.of(Map.of("minecraft:sharpness", 5, "minecraft:thorns", 1));
        EnchanterLibrary b = EnchanterLibrary.of(Map.of("minecraft:thorns", 3, "minecraft:mending", 1));
        EnchanterLibrary both = a.with(b);
        assertEquals(Map.of("minecraft:sharpness", 5, "minecraft:thorns", 3, "minecraft:mending", 1), both.levels());
    }

    @Test
    void aJobTakesWhatTheBufferHolds() {
        EnchanterJob j = EnchanterJob.enchant("minecraft:sharpness", 6, 576_000_000L, 480);
        assertTrue(j.active());
        assertEquals(0, j.percent());
        assertEquals(128_000_000L, j.take(128_000_000L), "a full Draconic buffer");
        j = j.pay(j.take(128_000_000L));
        assertEquals(448_000_000L, j.remaining());
        assertEquals(22, j.percent());
        assertFalse(j.paidUp());
        assertEquals(448_000_000L, j.take(Long.MAX_VALUE), "never more than what is left");
        j = j.pay(j.take(Long.MAX_VALUE));
        assertTrue(j.paidUp());
        assertEquals(100, j.percent());
        assertEquals(0, j.take(1000), "paid up: takes nothing");
        assertEquals(480, j.xp(), "the XP taken stays on the job (for a refund)");
    }

    @Test
    void idleAndFreeJobs() {
        assertFalse(EnchanterJob.IDLE.active());
        assertEquals(-1, EnchanterJob.IDLE.fraction(), "the bar hides");
        assertEquals(0, EnchanterJob.IDLE.take(100));
        assertFalse(new EnchanterJob(7, "x", 3, 10, 5, 1).active(), "an unknown kind (a bad save) is idle");
        EnchanterJob free = EnchanterJob.merge(0, 0);
        assertTrue(free.paidUp(), "a free merge finishes at once");
        assertEquals(1.0, free.fraction());
        assertEquals(10, new EnchanterJob(EnchanterJob.ENCHANT, "x", 1, 10, 99, 0).paid(), "paid held to the total");
    }

    @Test
    void theBlockAlwaysDropsWithItsData() throws IOException {
        for (String t : EnchanterLogic.TIER_NAMES) {
            String loot = Files.readString(Path.of("src/main/resources/data/draconicascension/loot_table/blocks/" + t + "_enchanter.json"));
            assertTrue(loot.contains("\"draconicascension:enchanter_data\"") && loot.contains("copy_components"), t + ": the drop keeps its data");
            assertFalse(loot.contains("survives_explosion"), t + ": an explosion drops it too (its library is on the item)");
        }
    }
}

package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Migrations (#145). The table checks guard every future line; the rest is the template for a removal's own test:
 * copy a case, swap the fake data for the real old save, and keep the "nothing lost" check.
 */
class MigrationsTest {
    // DA tier scale, as in RiftLogic / VaultLogic
    static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;

    @Test
    void blockMovesAreValid() {
        for (var e : Migrations.blocks().entrySet()) {
            String old = e.getKey(), to = e.getValue().to();
            assertFalse(Renames.table().containsKey(old), old + " is in Renames and in Migrations");
            assertNotEquals(old, to, old + " moves to itself");
            if (to.contains(":")) continue; // another mod's block: checked in game by LoadMigrations.moved
            assertNull(Migrations.block(to), old + " moves to a block that is itself moved");
            assertFalse(Renames.table().containsKey(to), old + " moves to an old (renamed) name");
        }
    }

    @Test
    void stateLinesParse() {
        assertEquals(Map.of("mode", "off_with_signal", "lit", "true"), Migrations.parseState("mode=off_with_signal", "lit=true"));
        assertThrows(IllegalArgumentException.class, () -> Migrations.parseState("mode"));
        assertThrows(IllegalArgumentException.class, () -> Migrations.parseState("=x"));
        assertThrows(IllegalArgumentException.class, () -> Migrations.parseState("a=1", "a=2"));
    }

    /** Template, setting to setting: an old watch list 0..5 loses "energy level" (5); it loads as the default (0). */
    @Test
    void removedSettingLoadsAsItsNewValue() {
        int count = 5, fallback = 0, energyLevel = 5;
        assertEquals(0, Migrations.setting(energyLevel, count, fallback, energyLevel, 0), "the removed value maps to its new one");
        for (int kept = 0; kept < count; kept++) assertEquals(kept, Migrations.setting(kept, count, fallback), "kept values keep their number");
        assertEquals(fallback, Migrations.setting(42, count, fallback), "a broken value loads as the fallback");
        assertEquals(fallback, Migrations.setting(-1, count, fallback));
    }

    /** Template, removed slot: items go into the kept slots; what does not fit comes back to drop. None vanish. */
    @Test
    void removedSlotItemsAreNeverLost() {
        // fake inventory: 2 kept slots of up to 64, "stacks" are counts (0 = empty)
        int[] kept = {60, 0};
        List<Integer> removed = List.of(10, 0, 64, 64);
        int before = kept[0] + kept[1] + removed.stream().mapToInt(Integer::intValue).sum();
        List<Integer> left = Migrations.rehome(removed, n -> {
            for (int s = 0; s < kept.length && n > 0; s++) {
                int put = Math.min(64 - kept[s], n);
                kept[s] += put;
                n -= put;
            }
            return n;
        }, n -> n == 0);
        assertArrayEquals(new int[]{64, 64}, kept, "kept slots filled first");
        int after = kept[0] + kept[1] + left.stream().mapToInt(Integer::intValue).sum();
        assertEquals(before, after, "nothing lost: kept + dropped = before");
        assertEquals(List.of(6, 64), new ArrayList<>(left), "what did not fit is handed back to drop");
    }

    /** Tier rule: a Wyvern-based ladder (Compact Core, Rift Magnet) gains Drake as a new int; saved 0..2 keep their tier. */
    @Test
    void newLowerTierKeepsSavedInts() {
        int[] before = {WYVERN, DRACONIC, CHAOTIC};
        int[] after = {WYVERN, DRACONIC, CHAOTIC, DRAKE};
        for (int saved = 0; saved < before.length; saved++)
            assertEquals(Migrations.tierOf(saved, before), Migrations.tierOf(saved, after), "saved " + saved + " keeps its tier");
        assertEquals(3, Migrations.codeOf(DRAKE, after), "Drake is saved as the next free int");
        assertEquals(-1, Migrations.codeOf(DRAKE, before), "no Drake before");
        for (int tier = DRAKE; tier <= CHAOTIC; tier++) assertEquals(tier, Migrations.tierOf(Migrations.codeOf(tier, after), after), "round trip");
        assertEquals(WYVERN, Migrations.tierOf(9, after), "a broken int reads as what 0 always meant");
    }
}

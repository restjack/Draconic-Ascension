package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Run 2d, the audit fixes in the pure model and logic: findings 2, 4, 6, 9 and 11. (1, 3 and 5: VaultSlotCacheTest.) */
class VaultAuditTest {
    static VaultModel<String> model(int slots, int mult, long channel, long item) {
        return new VaultModel<>(VaultModelTest.ITEMS, slots, mult, channel, item);
    }

    static VaultModel<String> model(int slots, int mult) {
        return model(slots, mult, VaultLogic.DEFAULT_CHANNEL_BYTES, VaultLogic.DEFAULT_ITEM_BYTES);
    }

    // ------------------------------------------------------------------ finding 2: put applies the rules

    @Test
    void putClampsToCapacityAndSaysHowManyItTook() {
        VaultModel<String> m = model(2, 2);
        assertEquals(128, m.put(0, "stone", 200));
        assertEquals(128, m.count(0));
        assertEquals(50, m.put(0, "stone", 50), "the same item, fewer: taken as is");
        assertEquals(1, m.put(1, "sword", 3), "tools one a slot");
        assertEquals(0, m.put(0, null, 0));
        assertTrue(m.isEmpty(0));
    }

    @Test
    void putKeepsAnOverCapacityCountButNeverRaisesIt() {
        VaultModel<String> m = model(1, 4);
        m.put(0, "stone", 256);
        m.setLimits(2, VaultLogic.DEFAULT_CHANNEL_BYTES, VaultLogic.DEFAULT_ITEM_BYTES); // config lowered: capacity 128
        assertEquals(256, m.put(0, "stone", 256), "nothing is deleted");
        assertEquals(256, m.put(0, "stone", 300), "but it can't grow");
        assertEquals(200, m.put(0, "stone", 200), "and it can be taken from");
    }

    @Test
    void putRefusesMemoryBudgetAndLockedSlots() {
        VaultModel<String> m = model(3, 2, 120, 64 << 10);
        assertTrue(m.setMemory(0, "stone"));
        assertEquals(0, m.put(0, "dirt", 10), "kept for stone");
        assertTrue(m.isEmpty(0));
        assertEquals(0, m.put(1, "big", 1), "over the item limit");
        assertEquals(10, m.put(1, "dirt", 10));
        // the budget is 120 bytes: stone's memory (50) and dirt (50) are in; a third kind is not
        assertEquals(0, m.put(2, "sand", 1));
        assertTrue(m.isEmpty(2));
        assertEquals(10, m.put(1, "sand", 10), "replacing dirt frees its bytes first");
        m.lock(2, 3, 1);
        assertEquals(-1, m.put(2, "dirt", 1), "locked: can't change");
        assertEquals(3, m.count(2));
        assertEquals(-1, m.put(9, "dirt", 1), "no such slot");
    }

    // ------------------------------------------------------------------ finding 4: memories pay into the data budget

    @Test
    void slotMemoryPaysIntoTheBudget() {
        VaultModel<String> m = model(4, 2, 150, 64 << 10);
        assertNull(m.memoryRefusal(0, "stone"));
        assertTrue(m.setMemory(0, "stone"));
        assertTrue(m.setMemory(1, "dirt"));
        assertTrue(m.setMemory(2, "sand"));
        assertEquals(150, m.bytesUsed());
        assertEquals("channel_full_data", m.memoryRefusal(3, "gravel"));
        assertFalse(m.setMemory(3, "gravel"));
        assertEquals(0, m.insert(3, "gravel", 1, false), "the memories fill the budget for items too");
        assertTrue(m.setMemory(2, "gravel"), "re-keeping a slot frees its old memory first");
        assertTrue(m.setMemory(2, null));
        assertEquals(100, m.bytesUsed());
        assertEquals("item_too_big", m.memoryRefusal(3, "big"), "a memory is held to the item limit");
        m.insert(3, "stone", 1, false);
        assertEquals("busy", m.memoryRefusal(3, "dirt"), "another item is in it");
    }

    // ------------------------------------------------------------------ finding 9: corrupt slot index on load

    @Test
    void corruptSlotIndexIsCappedAndABadEntry() {
        VaultModel<String> m = model(60, 2);
        assertEquals(-1, m.loadTarget(2_000_000_000), "a huge index is a bad entry");
        assertEquals(-1, m.loadTarget(VaultLogic.MAX_SLOTS));
        assertEquals(-1, m.loadTarget(-1));
        assertEquals(60, m.size(), "and grows nothing");
        assertEquals(5, m.loadTarget(5));
        assertEquals(VaultLogic.MAX_SLOTS - 1, m.loadTarget(VaultLogic.MAX_SLOTS - 1), "the last slot allowed");
        assertEquals(VaultLogic.MAX_SLOTS, m.size());
        m.set(5, "stone", 3);
        m.set(VaultLogic.MAX_SLOTS - 1, "stone", 3);
        assertEquals(-1, m.loadTarget(5), "a second entry for a slot with no room left at the end: bad entry");
        VaultModel<String> n = model(4, 2);
        n.set(1, "stone", 1);
        assertEquals(4, n.loadTarget(1), "a second entry for a slot goes to a new slot at the end");
        assertEquals(5, n.size());
        assertTrue(VaultLogic.savedSlotOk(0));
        assertFalse(VaultLogic.savedSlotOk(4096));
        assertTrue(VaultLogic.MAX_SLOTS > 15 * 40, "above the config's largest channel");
    }

    // ------------------------------------------------------------------ finding 6: export default (run 2f: the In default)

    @Test
    void newPersonalAndTeamVaultsCantBeEmptiedByPipes() {
        // the export switch is gone (run 2f): new Personal and Team vaults start with every side on In instead
        for (VaultKey.Scope s : new VaultKey.Scope[]{VaultKey.Scope.PERSONAL, VaultKey.Scope.TEAM}) {
            assertFalse(VaultLogic.mayExtract(VaultLogic.defaultMode(s)), s + ": a hopper under it can't take out");
            assertTrue(VaultLogic.mayInsert(VaultLogic.defaultMode(s), true), s + ": it can still put in");
        }
        assertTrue(VaultLogic.mayExtract(VaultLogic.defaultMode(VaultKey.Scope.PUBLIC)));
    }

    // ------------------------------------------------------------------ finding 11: the look's clock

    @Test
    void lookClockKeepsFractionsOnAnOldWorld() {
        long old = 1_000_000_000_007L; // a long-lived world
        float t = VaultLogic.lookTime(old, 0.25F);
        assertEquals(old % VaultLogic.LOOK_WRAP + 0.25F, t, 1e-3);
        assertEquals(t + 0.5F, VaultLogic.lookTime(old, 0.75F), 1e-3, "a partial tick still moves it");
        assertEquals(0, VaultLogic.LOOK_WRAP % 20, "whole pulses");
        assertEquals(0, VaultLogic.LOOK_WRAP % 32, "whole swirl loops");
        assertEquals(3.5F, VaultLogic.since(old + 3, old, 0.5F), 1e-6);
        assertEquals(0F, VaultLogic.since(old, old + 5, 0.5F), "never negative");
        assertTrue(VaultLogic.since(old, Long.MIN_VALUE / 2, 0) >= 1000, "never set: long ago");
        // the old float maths lost the half tick
        assertNotEquals((float) old + 0.5F - (float) (old - 3), 3.5F);
    }
}

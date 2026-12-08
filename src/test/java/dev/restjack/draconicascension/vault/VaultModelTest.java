package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** The channel inventory: capacity, grow-only size, data budget, pick-up clamp, and a random dupe/loss check. */
class VaultModelTest {
    /** "sword" and "pick" don't stack, "pearl" stacks to 16, "big" is 70 KB, everything else stacks to 64 and costs 50 bytes. */
    static final VaultModel.Items<String> ITEMS = new VaultModel.Items<>() {
        @Override public int maxStack(String k) { return k.equals("sword") || k.equals("pick") ? 1 : k.equals("pearl") ? 16 : 64; }
        @Override public long bytes(String k) { return k.equals("big") ? 70_000 : 50; }
    };

    static VaultModel<String> model(int slots, int mult) {
        return new VaultModel<>(ITEMS, slots, mult, VaultLogic.DEFAULT_CHANNEL_BYTES, VaultLogic.DEFAULT_ITEM_BYTES);
    }

    @Test
    void capacityUsesTheMultiplierButToolsStayOne() {
        VaultModel<String> m = model(4, 8);
        assertEquals(512, m.capacity("stone"));
        assertEquals(128, m.capacity("pearl"));
        assertEquals(1, m.capacity("sword"));
        assertEquals(512, m.insert(0, "stone", 600, false));
        assertEquals(1, m.insert(1, "sword", 5, false));
        assertEquals(0, m.insert(1, "sword", 1, false), "one sword per slot");
        assertEquals(0, m.insert(0, "dirt", 1, false), "a slot holds one kind");
    }

    /**
     * Run 2g (the owner, 2026-12-05): a slot holds one stack without a card; the stack cards give 4 / 16 / 64 / 1,024 stacks.
     * Reference: Chaotic + Chaotic Stack = 180 x 65,536 = 11,796,480 items, double 23,592,960; tools stay 1 a slot.
     */
    @Test
    void tierCapacities() {
        long[] withCard = {60L * 256, 90L * 1024, 135L * 4096, 180L * 65_536};
        for (int t = 0; t < VaultLogic.TIERS; t++) {
            VaultModel<String> bare = model(VaultLogic.DEFAULT_SLOTS[t], 1);
            assertEquals(64, bare.capacity("stone"), "one stack without a card");
            VaultModel<String> m = model(VaultLogic.DEFAULT_SLOTS[t], VaultLogic.DEFAULT_STACK_CARD[t]);
            assertEquals(64L * VaultLogic.DEFAULT_STACK_CARD[t], m.capacity("stone"), VaultLogic.TIER_NAMES[t]);
            assertEquals(1, m.capacity("sword"), "tools stay 1 a slot");
            assertEquals(withCard[t], VaultLogic.DEFAULT_SLOTS[t] * (long) m.capacity("stone"), VaultLogic.TIER_NAMES[t] + " holds");
        }
        assertEquals(11_796_480L, withCard[3]);
        assertEquals(23_592_960L, 2 * withCard[3], "a Chaotic double");
        // a Drake vault with its card (15,360) is fine; a Wyvern one holds more than the 260-slot Draconium Chest (16,640)
        assertTrue(withCard[VaultLogic.WYVERN] > 260 * 64);
    }

    /** A config raise (or the new defaults) on an existing channel: nothing moves, slots just take more. */
    @Test
    void higherMultiplierGrowsExistingSlots() {
        VaultModel<String> m = model(2, 8);
        m.insert(0, "stone", 512, false);
        assertEquals(0, m.insert(0, "stone", 1, false), "full at x8");
        m.setLimits(16, VaultLogic.DEFAULT_CHANNEL_BYTES, VaultLogic.DEFAULT_ITEM_BYTES);
        assertEquals(512, m.count(0), "nothing moves");
        assertEquals(1024, m.capacity("stone"));
        assertEquals(512, m.insert(0, "stone", 600, false), "room for 512 more");
        assertEquals(1024, m.count(0));
        assertEquals(64, m.pickup(0, 1024), "a pick-up is still one normal stack");
        assertEquals(1, m.usedSlots(), "the data budget pays per slot, not per item");
    }

    @Test
    void simulateChangesNothing() {
        VaultModel<String> m = model(3, 2);
        m.insert("stone", 100, false);
        var before = m.snapshot();
        assertEquals(284, m.insert("stone", 1000, true));
        assertEquals(50, m.extract("stone", 50, true));
        assertEquals(10, m.extract(0, "stone", 10, true));
        assertArrayEquals(before.counts(), m.snapshot().counts());
        assertArrayEquals(before.keys(), m.snapshot().keys());
        assertEquals(100, m.totalItems());
    }

    @Test
    void insertFillsMatchingSlotsFirst() {
        VaultModel<String> m = model(3, 1);
        m.insert(2, "stone", 10, false);
        assertEquals(60, m.insert("stone", 60, false));
        assertEquals(64, m.count(2));
        assertEquals(6, m.count(0));
        assertNull(m.key(1));
    }

    @Test
    void sizeOnlyGrows() {
        VaultModel<String> m = model(60, 1);
        m.insert(59, "stone", 5, false);
        assertFalse(m.grow(30));
        assertEquals(60, m.size());
        assertTrue(m.grow(90));
        assertEquals(90, m.size());
        assertEquals(5, m.count(59), "no slot moves when it grows");
        assertEquals(60, VaultLogic.effectiveSlots(60, VaultLogic.DRAKE, new int[]{30, 90, 135, 180}), "a lower config keeps the slots");
        assertEquals(90, VaultLogic.effectiveSlots(60, VaultLogic.WYVERN, VaultLogic.DEFAULT_SLOTS));
    }

    @Test
    void lowerMultiplierKeepsOverCapacityCounts() {
        VaultModel<String> m = model(2, 8);
        m.insert(0, "stone", 500, false);
        m.setLimits(1, VaultLogic.DEFAULT_CHANNEL_BYTES, VaultLogic.DEFAULT_ITEM_BYTES);
        assertEquals(500, m.count(0), "nothing is deleted");
        assertEquals(0, m.insert(0, "stone", 1, false), "over capacity: no more goes in");
        assertEquals(100, m.extract(0, "stone", 100, false), "but it can be emptied");
        assertEquals(400, m.count(0));
    }

    @Test
    void dataBudgetRefusesNewSlots() {
        VaultModel<String> m = new VaultModel<>(ITEMS, 10, 1, 120, 64 * 1024);
        assertEquals(1, m.insert("a", 1, false));
        assertEquals(1, m.insert("b", 1, false));
        assertEquals("channel_full_data", m.budgetRefusal("c"));
        assertEquals(0, m.insert("c", 1, false));
        assertEquals(10, m.insert("a", 10, false), "more of a kind already there still fits");
        assertFalse(m.mayPlace(5, "c"));
        assertTrue(m.mayPlace(0, "a"), "the slot that holds it");
        assertFalse(m.mayPlace(5, "a"), "a new slot pays again");
        VaultModel<String> n = model(10, 1);
        assertEquals("item_too_big", n.budgetRefusal("big"));
        assertEquals(0, n.insert("big", 1, false));
        m.extract("b", 1, false);
        assertNull(m.budgetRefusal("c"), "emptying a slot frees its budget");
    }

    @Test
    void pickupIsClampedToTheItemsMaxStack() {
        VaultModel<String> m = model(3, 8);
        m.insert(0, "stone", 512, false);
        m.insert(1, "pearl", 128, false);
        assertEquals(64, m.pickup(0, 512));
        assertEquals(64, m.pickup(0, 256), "right-click half is clamped too");
        assertEquals(16, m.pickup(1, 128));
        assertEquals(3, m.pickup(1, 3));
        assertEquals(0, m.pickup(2, 64));
    }

    @Test
    void lockedSlotsStayPut() {
        VaultModel<String> m = model(3, 1);
        m.lock(1, 7, 300);
        assertEquals(0, m.insert(1, "stone", 5, false));
        assertEquals(0, m.extract(1, "stone", 5, false));
        m.set(1, "stone", 3);
        assertTrue(m.isLocked(1));
        assertEquals(7, m.count(1));
        assertEquals(1, m.usedSlots());
        assertEquals(300, m.bytesUsed());
        m.insert("stone", 100, false);
        assertEquals(64, m.count(0));
        assertEquals(36, m.count(2), "inserts skip the locked slot");
    }

    @Test
    void setEmptiesAndRefills() {
        VaultModel<String> m = model(2, 1);
        m.set(0, "stone", 40);
        assertEquals(40, m.count(0));
        m.set(0, null, 0);
        assertTrue(m.isEmpty(0));
        assertEquals(0, m.bytesUsed());
    }

    @Test
    void fillAndComparator() {
        VaultModel<String> m = model(60, 1);
        assertEquals(0, VaultLogic.comparator(m.usedSlots(), m.size()));
        m.insert(0, "stone", 1, false);
        assertEquals(1, VaultLogic.comparator(m.usedSlots(), m.size()));
        for (int i = 1; i < 60; i++) m.insert(i, "dirt", 1, false);
        assertEquals(15, VaultLogic.comparator(m.usedSlots(), m.size()));
        assertEquals(100, VaultLogic.fillPercent(m.usedSlots(), m.size()));
        assertEquals(50, VaultLogic.fillPercent(30, 60));
        assertEquals(8, VaultLogic.comparator(30, 60));
    }

    @Test
    void snapshotRestoreUndoesEverything() {
        VaultModel<String> m = model(5, 2);
        m.insert("stone", 200, false);
        var s = m.snapshot();
        m.extract("stone", 150, false);
        m.insert("sword", 1, false);
        m.grow(10);
        m.restore(s);
        assertEquals(Map.of("stone", 200L), m.totals());
        assertEquals(5, m.size());
    }

    /**
     * Random inserts, extracts, sets, transactions that roll back, grows and multiplier changes: the model's totals
     * always match a plain tally of what went in and came out (no dupe, no loss), and no slot ever holds two kinds.
     */
    @Test
    void randomSequenceNeverDupesOrLoses() {
        List<String> kinds = List.of("stone", "dirt", "pearl", "sword", "pick", "gold");
        for (long seed = 1; seed <= 40; seed++) {
            Random r = new Random(seed);
            VaultModel<String> m = model(8 + r.nextInt(20), 1 + r.nextInt(16));
            Map<String, Long> tally = new HashMap<>();
            for (int step = 0; step < 2000; step++) {
                String k = kinds.get(r.nextInt(kinds.size()));
                int amount = 1 + r.nextInt(1200);
                switch (r.nextInt(11)) {
                    case 0, 1 -> tally.merge(k, (long) m.insert(k, amount, false), Long::sum);
                    case 2 -> tally.merge(k, (long) m.insert(r.nextInt(m.size()), k, amount, false), Long::sum);
                    case 3, 4 -> tally.merge(k, -(long) m.extract(k, amount, false), Long::sum);
                    case 5 -> {
                        int slot = r.nextInt(m.size());
                        String have = m.key(slot);
                        if (have != null) tally.merge(have, -(long) m.extract(slot, have, m.pickup(slot, amount), false), Long::sum);
                    }
                    case 6 -> {
                        // a transaction that rolls back
                        var snap = m.snapshot();
                        m.insert(k, amount, false);
                        m.extract(kinds.get(r.nextInt(kinds.size())), amount, false);
                        m.restore(snap);
                    }
                    case 7 -> {
                        // a click: take what the cursor may hold, put it back into the same slot by set()
                        int slot = r.nextInt(m.size());
                        String have = m.key(slot);
                        if (have != null) {
                            int take = m.pickup(slot, amount);
                            int left = m.count(slot) - take;
                            m.set(slot, have, left);
                            m.set(slot, have, left + take);
                        }
                    }
                    case 9 -> m.sort(Comparator.naturalOrder());
                    case 10 -> {
                        int slot = r.nextInt(m.size());
                        if (r.nextBoolean()) m.setMemory(slot, r.nextBoolean() ? null : m.key(slot) != null ? m.key(slot) : k);
                        else m.setPinned(slot, r.nextBoolean());
                    }
                    default -> {
                        if (r.nextBoolean()) m.grow(m.size() + r.nextInt(5));
                        else m.setLimits(1 + r.nextInt(16), VaultLogic.DEFAULT_CHANNEL_BYTES, VaultLogic.DEFAULT_ITEM_BYTES);
                    }
                }
                for (int i = 0; i < m.size(); i++) {
                    assertTrue(m.count(i) >= 0);
                    assertEquals(m.key(i) == null, m.count(i) == 0, "seed " + seed + " slot " + i);
                }
            }
            Map<String, Long> want = new HashMap<>();
            tally.forEach((k, v) -> { if (v != 0) want.put(k, v); });
            assertEquals(want, new HashMap<>(m.totals()), "seed " + seed);
        }
    }

    // ------------------------------------------------------------------ run 2b: sort, fill existing, slot memory, no-sort

    @Test
    void sortSkipsMemoryAndNoSortSlotsAndMovesEveryItemOnce() {
        VaultModel<String> m = model(10, 1);
        m.insert(0, "stone", 10, false);
        m.insert(1, "dirt", 64, false);
        m.insert(2, "stone", 30, false);
        m.insert(3, "gold", 5, false);   // no-sort
        m.setPinned(3, true);
        m.insert(4, "dirt", 3, false);   // memory: kept for dirt
        m.setMemory(4, "dirt");
        m.insert(6, "sword", 1, false);
        m.insert(7, "dirt", 20, false);
        m.setMemory(9, "pearl");         // empty, kept for pearls
        Map<String, Long> before = m.totals();
        var snap = m.snapshot();

        assertTrue(m.sort(Comparator.naturalOrder()));

        assertEquals(before, m.totals(), "totals unchanged");
        assertEquals(snap.counts()[3], m.count(3), "no-sort slot untouched");
        assertEquals("gold", m.key(3));
        assertEquals("dirt", m.key(4), "memory slot untouched");
        assertEquals(3, m.count(4));
        assertNull(m.key(9), "empty memory slot stays empty");
        assertEquals("pearl", m.memory(9));
        // sortable slots 0, 1, 2, 5, 6, 7, 8 now hold: dirt 64, dirt 20, stone 40, sword, then empty
        assertEquals("dirt", m.key(0));
        assertEquals(64, m.count(0));
        assertEquals("dirt", m.key(1));
        assertEquals(20, m.count(1));
        assertEquals("stone", m.key(2));
        assertEquals(40, m.count(2));
        assertEquals("sword", m.key(5));
        assertNull(m.key(6));
        assertNull(m.key(7));
        assertFalse(m.sort(Comparator.naturalOrder()), "a sorted channel stays as it is");
    }

    @Test
    void sortKeepsOverCapacitySlotsWhole() {
        VaultModel<String> m = model(4, 8);
        m.insert(0, "stone", 500, false);
        m.insert(2, "stone", 300, false);
        m.setLimits(1, VaultLogic.DEFAULT_CHANNEL_BYTES, VaultLogic.DEFAULT_ITEM_BYTES); // now 64 a slot
        assertTrue(m.sort(Comparator.naturalOrder()));
        assertEquals(800, m.totalItems());
        assertEquals(500, m.count(0), "chunk = the biggest slot it had, so it still fits");
        assertEquals(300, m.count(1));
        assertNull(m.key(2));
    }

    @Test
    void lockedSlotsAreNotSorted() {
        VaultModel<String> m = model(4, 1);
        m.lock(0, 7, 100);
        m.insert(3, "stone", 5, false);
        m.sort(Comparator.naturalOrder());
        assertTrue(m.isLocked(0));
        assertEquals(7, m.count(0));
        assertEquals("stone", m.key(1));
        assertEquals(12, m.totalItems());
    }

    @Test
    void fillExistingOnlyTopsUpWhatIsThere() {
        VaultModel<String> m = model(5, 1);
        m.insert(1, "stone", 60, false);
        m.setMemory(3, "dirt");
        assertEquals(4, m.insertExisting("stone", 10, true));
        assertEquals(4, m.insertExisting("stone", 10, false), "only the room left in the stone slot");
        assertEquals(64, m.count(1));
        assertEquals(0, m.insertExisting("gold", 10, false), "nothing holds gold: no new slot");
        assertEquals(64, m.insertExisting("dirt", 100, true), "an empty slot kept for dirt counts as existing");
        assertEquals(64, m.insertExisting("dirt", 100, false));
        assertEquals("dirt", m.key(3));
        assertEquals(128, m.totalItems());
    }

    @Test
    void memorySlotsTakeOnlyTheirItemAndAreFilledFirst() {
        VaultModel<String> m = model(4, 1);
        m.setMemory(2, "dirt");
        assertEquals(0, m.insert(2, "stone", 5, false), "kept for dirt");
        assertFalse(m.mayPlace(2, "stone"));
        assertTrue(m.mayPlace(2, "dirt"));
        assertEquals(0, m.capacity(2, "stone"));
        assertEquals(10, m.insert("stone", 10, false));
        assertNull(m.key(2), "stone went round the dirt slot");
        assertEquals("stone", m.key(0));
        assertEquals(70, m.insert("dirt", 70, false));
        assertEquals(64, m.count(2), "dirt goes to its kept slot before a plain empty one");
        assertEquals("dirt", m.key(1));
        assertEquals(6, m.count(1));
        // emptied, the slot stays kept
        m.extract(2, "dirt", 64, false);
        assertNull(m.key(2));
        assertEquals("dirt", m.memory(2));
        // a simulated insert sees the kept slot too, and only for its own item
        m.insert(3, "gold", 64, false);
        assertEquals(64 - 10, m.insert("stone", 64, true), "stone: only room in its own slot");
        assertEquals(58 + 64, m.insert("dirt", 200, true));
    }

    @Test
    void memoryCannotBeSetOverAnotherItem() {
        VaultModel<String> m = model(2, 1);
        m.insert(0, "stone", 5, false);
        assertFalse(m.setMemory(0, "dirt"));
        assertTrue(m.setMemory(0, "stone"));
        assertTrue(m.setMemory(0, null));
        assertNull(m.memory(0));
        m.setPinned(1, true);
        assertTrue(m.pinned(1));
        m.grow(4);
        assertTrue(m.pinned(1), "grow keeps the slot settings");
        assertFalse(m.pinned(3));
    }

    /** Run 2f: pipes never take from a pinned slot; a player's hand (extract without the flag) still may. */
    @Test
    void pipesSkipPinnedSlots() {
        VaultModel<String> m = new VaultModel<>(new VaultModel.Items<>() {
            @Override public int maxStack(String k) { return 64; }
            @Override public long bytes(String k) { return 1; }
        }, 4, 1, 1 << 20, 1 << 16);
        m.set(0, "stone", 10);
        m.set(1, "stone", 20);
        m.setPinned(1, true);
        assertEquals(10, m.extract("stone", 50, true, true), "simulated: only the unpinned slot");
        assertEquals(10, m.extract("stone", 50, false, true));
        assertEquals(20, m.count(1), "the pinned slot is untouched");
        assertEquals(0, m.extract("stone", 5, false, true), "only pinned stone left");
        assertEquals(5, m.extract("stone", 5, false), "by hand it still comes out");
        assertEquals(15, m.count(1));
    }
}

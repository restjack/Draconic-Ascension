package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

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
            VaultModel<String> m = model(8 + r.nextInt(20), 1 + r.nextInt(8));
            Map<String, Long> tally = new HashMap<>();
            for (int step = 0; step < 2000; step++) {
                String k = kinds.get(r.nextInt(kinds.size()));
                int amount = 1 + r.nextInt(600);
                switch (r.nextInt(9)) {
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
                    default -> {
                        if (r.nextBoolean()) m.grow(m.size() + r.nextInt(5));
                        else m.setLimits(1 + r.nextInt(8), VaultLogic.DEFAULT_CHANNEL_BYTES, VaultLogic.DEFAULT_ITEM_BYTES);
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
}

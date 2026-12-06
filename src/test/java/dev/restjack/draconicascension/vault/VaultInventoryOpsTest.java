package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Run 2f: Deposit, Fill existing, Restock, Ctrl+Shift-click and the scroll wheel, with locked slots. Nothing made or lost. */
class VaultInventoryOpsTest {
    /** 36 slots; "tool" items stack to 1, the rest to 64. */
    static final class Inv implements VaultInventoryOps.Player<String> {
        final String[] keys = new String[36];
        final int[] counts = new int[36];

        Inv put(int slot, String k, int c) {
            keys[slot] = k;
            counts[slot] = c;
            return this;
        }

        @Override public String key(int slot) { return keys[slot]; }
        @Override public int count(int slot) { return keys[slot] == null ? 0 : counts[slot]; }
        @Override public int maxStack(String k) { return k.startsWith("tool") ? 1 : 64; }
        @Override public void set(int slot, String k, int c) {
            keys[slot] = c <= 0 ? null : k;
            counts[slot] = Math.max(0, c);
        }

        long total(String k) {
            long n = 0;
            for (int i = 0; i < 36; i++) if (k.equals(keys[i])) n += counts[i];
            return n;
        }
    }

    /** A channel over the real model: 10 slots, x2. */
    static final class Chan implements VaultInventoryOps.Store<String> {
        final VaultModel<String> m = new VaultModel<>(new VaultModel.Items<>() {
            @Override public int maxStack(String k) { return k.startsWith("tool") ? 1 : 64; }
            @Override public long bytes(String k) { return 1; }
        }, 10, 2, 1 << 20, 1 << 16);

        @Override public int insert(String k, int n, boolean existingOnly) {
            return existingOnly ? m.insertExisting(k, n, false) : m.insert(k, n, false);
        }

        @Override public int extract(String k, int n) {
            return m.extract(k, n, false);
        }

        long total(String k) {
            return m.totals().getOrDefault(k, 0L);
        }
    }

    @Test
    void depositSkipsHotbarAndLockedSlots() {
        Inv p = new Inv().put(0, "stone", 64).put(9, "stone", 64).put(10, "dirt", 30).put(20, "sand", 5);
        Chan c = new Chan();
        long mask = VaultInventoryOps.lock(0, 20, true);
        assertEquals(94, VaultInventoryOps.deposit(p, c, mask));
        assertEquals(64, p.count(0), "hotbar stays");
        assertEquals(5, p.count(20), "locked stays");
        assertNull(p.key(9));
        assertEquals(64, c.total("stone"));
        assertEquals(30, c.total("dirt"));
    }

    @Test
    void fillExistingOnlyTopsUpWhatIsThere() {
        Inv p = new Inv().put(9, "stone", 10).put(10, "dirt", 10);
        Chan c = new Chan();
        c.m.insert("stone", 1, false);
        assertEquals(10, VaultInventoryOps.fillExisting(p, c, 0));
        assertEquals(11, c.total("stone"));
        assertEquals(0, c.total("dirt"));
        assertEquals(10, p.count(10));
        assertEquals(0, VaultInventoryOps.fillExisting(new Inv().put(9, "stone", 5), c, VaultInventoryOps.lock(0, 9, true)), "locked");
    }

    @Test
    void restockTopsUpHotbarStacks() {
        Inv p = new Inv().put(0, "stone", 10).put(1, "dirt", 64).put(2, "sand", 1).put(9, "stone", 1);
        Chan c = new Chan();
        c.m.insert("stone", 100, false);
        c.m.insert("sand", 5, false);
        assertEquals(54 + 5, VaultInventoryOps.restock(p, c));
        assertEquals(64, p.count(0));
        assertEquals(6, p.count(2), "as much as the vault has");
        assertEquals(1, p.count(9), "main inventory untouched");
        assertEquals(46, c.total("stone"));
    }

    @Test
    void moveAllBothWays() {
        Inv p = new Inv().put(0, "stone", 64).put(9, "stone", 64).put(11, "stone", 3).put(12, "dirt", 1);
        Chan c = new Chan();
        long mask = VaultInventoryOps.lock(0, 0, true);
        assertEquals(67, VaultInventoryOps.moveAllIn(p, c, "stone", mask));
        assertEquals(64, p.count(0), "locked hotbar stack stays");
        assertEquals(67, c.total("stone"));
        assertEquals(1, p.count(12));
        long before = p.total("stone") + c.total("stone");
        assertEquals(67, VaultInventoryOps.moveAllOut(p, c, "stone"));
        assertEquals(0, c.total("stone"));
        assertEquals(before, p.total("stone"));
    }

    @Test
    void moveAllOutStopsWhenThePlayerIsFull() {
        Inv p = new Inv();
        for (int i = 0; i < 36; i++) p.put(i, "dirt", 64);
        p.put(5, "stone", 60);
        Chan c = new Chan();
        c.m.insert("stone", 100, false);
        assertEquals(4, VaultInventoryOps.room(p, "stone"));
        assertEquals(4, VaultInventoryOps.moveAllOut(p, c, "stone"));
        assertEquals(96, c.total("stone"));
        assertEquals(64, p.count(5));
    }

    @Test
    void giveFillsMainBeforeHotbar() {
        Inv p = new Inv().put(0, "stone", 60);
        assertEquals(0, VaultInventoryOps.give(p, "stone", 70));
        assertEquals(64, p.count(0), "the stack of it first");
        assertEquals(64, p.count(9), "then the main inventory");
        assertEquals(2, p.count(10));
    }

    @Test
    void wheelMovesOneItem() {
        Inv p = new Inv().put(3, "stone", 2);
        Chan c = new Chan();
        assertEquals(1, VaultInventoryOps.oneIn(p, c, 3));
        assertEquals(1, VaultInventoryOps.oneIn(p, c, 3));
        assertNull(p.key(3));
        assertEquals(0, VaultInventoryOps.oneIn(p, c, 3), "empty slot");
        p.put(3, "stone", 1);
        assertEquals(1, VaultInventoryOps.oneOut(p, c, 3));
        assertEquals(2, p.count(3));
        assertEquals(1, c.total("stone"));
        assertEquals(0, VaultInventoryOps.oneOut(new Inv().put(0, "tool_sword", 1), c, 0), "a full stack takes no more");
    }

    @Test
    void randomMovesNeverMakeOrLoseItems() {
        java.util.Random r = new java.util.Random(7);
        String[] kinds = {"stone", "dirt", "tool_pick", "sand"};
        for (int run = 0; run < 200; run++) {
            Inv p = new Inv();
            Chan c = new Chan();
            for (int i = 0; i < 36; i++) if (r.nextInt(3) == 0) {
                String k = kinds[r.nextInt(kinds.length)];
                p.put(i, k, k.startsWith("tool") ? 1 : 1 + r.nextInt(64));
            }
            Map<String, Long> before = new HashMap<>();
            for (String k : kinds) before.put(k, p.total(k) + c.total(k));
            for (int step = 0; step < 20; step++) {
                long mask = r.nextLong() & ((1L << 36) - 1);
                String k = kinds[r.nextInt(kinds.length)];
                switch (r.nextInt(7)) {
                    case 0 -> VaultInventoryOps.deposit(p, c, mask);
                    case 1 -> VaultInventoryOps.fillExisting(p, c, mask);
                    case 2 -> VaultInventoryOps.restock(p, c);
                    case 3 -> VaultInventoryOps.moveAllIn(p, c, k, mask);
                    case 4 -> VaultInventoryOps.moveAllOut(p, c, k);
                    case 5 -> VaultInventoryOps.oneIn(p, c, r.nextInt(36));
                    default -> VaultInventoryOps.oneOut(p, c, r.nextInt(36));
                }
                for (String kk : kinds) assertEquals((long) before.get(kk), p.total(kk) + c.total(kk), "run " + run + " step " + step + " " + kk);
            }
        }
    }

    @Test
    void lockMask() {
        long m = VaultInventoryOps.lock(0, 35, true);
        assertTrue(VaultInventoryOps.locked(m, 35));
        assertFalse(VaultInventoryOps.locked(m, 34));
        assertEquals(0, VaultInventoryOps.lock(m, 35, false));
        assertEquals(m, VaultInventoryOps.lock(m, 36, true), "outside the 36 slots");
    }
}

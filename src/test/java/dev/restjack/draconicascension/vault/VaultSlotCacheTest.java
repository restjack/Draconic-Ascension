package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Audit findings 1, 2, 3 and 5 (run 2d): a vault slot's stack in a menu. These replay vanilla 26.1.2's click order
 * (AbstractContainerMenu.doClick, PICKUP): {@code clicked = slot.getItem()}, the tutorial hook's second
 * {@code slot.getItem()}, then NeoForge's ItemStackedOnOtherEvent and {@code clicked.overrideOtherStackedOnMe(...)},
 * where BundleItem calls {@code slot.allowModification()} (a third {@code getItem()}) and changes {@code clicked} in
 * place, and last {@code slot.setChanged()}. Totals (channel plus cursor plus given back) are checked every time.
 */
class VaultSlotCacheTest {
    /** An item key: an item name and, for a bundle, the diamonds inside (a component). */
    record Key(String item, int inside) {}

    /** A mutable stack, like ItemStack. */
    static final class Stack {
        static final Stack EMPTY = new Stack(null, 0, 0);
        String item;
        int inside, count;

        Stack(String item, int inside, int count) {
            this.item = item;
            this.inside = inside;
            this.count = count;
        }

        boolean isEmpty() {
            return this == EMPTY || item == null || count <= 0;
        }

        /** Diamonds in this stack, counting a bundle's contents. */
        long diamonds() {
            if (isEmpty()) return 0;
            return item.equals("diamond") ? count : (long) inside * count;
        }
    }

    static final VaultSlotCache.Stacks<Key, Stack> STACKS = new VaultSlotCache.Stacks<>() {
        @Override public Stack empty() { return Stack.EMPTY; }
        @Override public Stack make(Key k, int count) { return new Stack(k.item(), k.inside(), count); }
        @Override public Stack copy(Stack s) { return s.isEmpty() ? Stack.EMPTY : new Stack(s.item, s.inside, s.count); }
        @Override public boolean matches(Stack a, Stack b) {
            if (a.isEmpty() || b.isEmpty()) return a.isEmpty() && b.isEmpty();
            return a.item.equals(b.item) && a.inside == b.inside && a.count == b.count;
        }
        @Override public Key key(Stack s) { return s.isEmpty() ? null : new Key(s.item, s.inside); }
        @Override public int count(Stack s) { return s.count; }
        @Override public int maxStack(Key k) { return k.item().equals("bundle") || k.item().equals("sword") ? 1 : 64; }
    };

    /** Bundles and swords don't stack; "big" is over the 64 KB item limit; the rest stack to 64 and cost 50 bytes. */
    static final VaultModel.Items<Key> ITEMS = new VaultModel.Items<>() {
        @Override public int maxStack(Key k) { return STACKS.maxStack(k); }
        @Override public long bytes(Key k) { return k.item().equals("big") ? 70_000 : 50; }
    };

    /** One channel and the menu's slots on it (x2, so a slot holds 128 diamonds). */
    static final class Rig {
        final VaultModel<Key> model;
        final List<VaultSlotCache<Key, Stack>> slots = new ArrayList<>();
        /** What the slots gave back to the player (refused items). */
        final List<Stack> givenBack = new ArrayList<>();
        Stack cursor = Stack.EMPTY;

        Rig(int size, int mult) {
            model = new VaultModel<>(ITEMS, size, mult, VaultLogic.DEFAULT_CHANNEL_BYTES, VaultLogic.DEFAULT_ITEM_BYTES);
            for (int i = 0; i < size; i++) {
                int slot = i;
                slots.add(new VaultSlotCache<>(STACKS, new VaultSlotCache.Store<>() {
                    @Override public Key key() { return model.key(slot); }
                    @Override public int count() { return model.count(slot); }
                    @Override public int put(Key k, int c) { return model.put(slot, k, c); }
                }));
            }
        }

        VaultSlotCache<Key, Stack> slot(int i) {
            return slots.get(i);
        }

        /** Vanilla's {@code slot.setChanged()}: refused items go back to the player. */
        void setChanged(int i) {
            giveBack(slot(i).flush());
        }

        void giveBack(Stack s) {
            if (!s.isEmpty()) givenBack.add(s);
        }

        /** Diamonds in the channel, on the cursor and given back. */
        long diamonds() {
            long n = cursor.diamonds();
            for (int i = 0; i < model.size(); i++) {
                Key k = model.key(i);
                if (k != null) n += k.item().equals("diamond") ? model.count(i) : (long) k.inside() * model.count(i);
            }
            for (Stack s : givenBack) n += s.diamonds();
            return n;
        }

        /** BundleItem's {@code slot.allowModification(player)}: mayPickup and mayPlace(getItem()). */
        boolean allowModification(int i) {
            Stack it = slot(i).get();
            Key k = STACKS.key(it);
            return slot(i).hasItem() && k != null && model.mayPlace(i, k);
        }

        /**
         * doClick, PICKUP, on a vault slot holding a bundle, in vanilla's order: {@code clicked = getItem()}, the tutorial
         * hook's {@code getItem()}, BundleItem.overrideOtherStackedOnMe (allowModification, then the in-place change),
         * then {@code setChanged()}. Bundles hold up to 64 diamonds here.
         */
        void bundleClick(int i, boolean primary) {
            Stack clicked = slot(i).get();
            Stack carried = cursor;
            slot(i).get(); // player.updateTutorialInventoryAction(carried, slot.getItem(), action)
            assertEquals("bundle", clicked.item);
            if (primary && !carried.isEmpty() && carried.item.equals("diamond")) {
                // left-click with a stack: the bundle takes what fits, out of the cursor stack itself
                if (allowModification(i)) {
                    int n = Math.min(carried.count, 64 - clicked.inside);
                    carried.count -= n;
                    if (carried.count <= 0) cursor = Stack.EMPTY;
                    clicked.inside += n;
                }
            } else if (!primary && carried.isEmpty()) {
                // right-click with an empty cursor: the bundle hands out what it holds
                if (allowModification(i) && clicked.inside > 0) {
                    cursor = new Stack("diamond", 0, clicked.inside);
                    clicked.inside = 0;
                }
            }
            setChanged(i);
        }

        /**
         * doClick, PICKUP, right-click (SECONDARY) with a bundle on the cursor over a filled vault slot, in vanilla's order.
         * The carried bundle's overrideStackedOnOther only acts on SECONDARY over an empty slot, and a slot bundle's
         * overrideOtherStackedOnMe only on SECONDARY with an empty cursor, so both return false; then the plain click:
         * mayPickup, a different item that mayPlace refuses (no swap), and not the same item (no take). Last setChanged().
         */
        void carriedBundleRightClick(int i) {
            Stack clicked = slot(i).get();
            Stack carried = cursor;
            slot(i).get(); // the tutorial hook
            assertEquals("bundle", carried.item);
            assertFalse(clicked.isEmpty(), "a filled slot");
            Key ck = STACKS.key(carried);
            if (slot(i).hasItem()) {
                if (model.mayPlace(i, ck)) fail("the vault would take the carried bundle: not the case under test");
                assertNotEquals(ck, STACKS.key(clicked), "not the same item and components: no take");
            }
            setChanged(i);
        }
    }

    @Test
    void sameInstanceWhileTheStoreIsUnchanged() {
        Rig r = new Rig(2, 2);
        r.model.put(0, new Key("diamond", 0), 100);
        Stack a = r.slot(0).get();
        assertSame(a, r.slot(0).get(), "every read in one click sees one stack");
        assertSame(a, r.slot(0).get(), "and a tick later, unchanged: no new stack (finding 3)");
        r.model.extract(0, new Key("diamond", 0), 1, false);
        Stack b = r.slot(0).get();
        assertNotSame(a, b, "the channel changed: a fresh stack");
        assertEquals(99, b.count);
        assertSame(Stack.EMPTY, r.slot(1).get());
    }

    /** The dupe: right-click a vault bundle of 64 diamonds with an empty cursor. */
    @Test
    void bundleRightClickWithEmptyCursorMovesNotCopies() {
        Rig r = new Rig(4, 2);
        r.model.put(0, new Key("bundle", 64), 1);
        assertEquals(64, r.diamonds());
        r.bundleClick(0, false);
        assertEquals(64, r.cursor.count, "the diamonds are on the cursor");
        assertEquals(new Key("bundle", 0), r.model.key(0), "and the bundle in the vault is empty");
        assertEquals(1, r.model.count(0));
        assertEquals(64, r.diamonds(), "no dupe");
        assertTrue(r.givenBack.isEmpty());
    }

    /**
     * The owner's decision (2026-12-05): a right-click with a bundle on the cursor over a filled vault slot takes nothing. The
     * slot's item, the bundle's contents and the totals stay as they were; nothing is given back.
     */
    @Test
    void carriedBundleRightClickOnFilledSlotTakesNothing() {
        Rig r = new Rig(4, 2);
        r.model.put(0, new Key("diamond", 0), 100);
        r.model.put(1, new Key("bundle", 64), 1);
        for (int slot : new int[] {0, 1}) {
            Key before = r.model.key(slot);
            int count = r.model.count(slot);
            r.cursor = new Stack("bundle", 10, 1);
            long total = r.diamonds();
            r.carriedBundleRightClick(slot);
            assertEquals(before, r.model.key(slot), "the slot's item is unchanged");
            assertEquals(count, r.model.count(slot));
            assertEquals(new Key("bundle", 10), STACKS.key(r.cursor), "the carried bundle's contents are unchanged");
            assertEquals(1, r.cursor.count);
            assertEquals(total, r.diamonds(), "nothing made or lost");
            assertTrue(r.givenBack.isEmpty(), "nothing given back");
            assertFalse(r.slot(slot).pending(), "no in-place change waiting");
        }
        assertEquals(164, r.model.count(0) + (long) r.model.key(1).inside());
    }

    /** The loss: left-click a vault bundle while holding a stack. */
    @Test
    void bundleLeftClickWithStackKeepsTheItems() {
        Rig r = new Rig(4, 2);
        r.model.put(0, new Key("bundle", 10), 1);
        r.cursor = new Stack("diamond", 0, 32);
        assertEquals(42, r.diamonds());
        r.bundleClick(0, true);
        assertTrue(r.cursor.isEmpty(), "the stack went into the bundle");
        assertEquals(new Key("bundle", 42), r.model.key(0), "the bundle the vault holds has them");
        assertEquals(42, r.diamonds(), "no loss");

        // a second click with more than fits: the rest stays on the cursor
        r.cursor = new Stack("diamond", 0, 40);
        r.bundleClick(0, true);
        assertEquals(18, r.cursor.count);
        assertEquals(new Key("bundle", 64), r.model.key(0));
        assertEquals(82, r.diamonds());
    }

    /**
     * Any stacked-on-me override (an ItemStackedOnOtherEvent handler, another mod's item): it grows the clicked stack in
     * place past the slot's capacity, taking from the cursor. The channel keeps what fits, the rest goes back.
     */
    @Test
    void stackedOnMeOverrideOverCapacityGivesTheRestBack() {
        Rig r = new Rig(2, 2);
        r.model.put(0, new Key("diamond", 0), 100);
        r.cursor = new Stack("diamond", 0, 64);
        assertEquals(164, r.diamonds());
        Stack clicked = r.slot(0).get();
        r.slot(0).get(); // tutorial hook
        // the handler: everything on the cursor onto the clicked stack, in place
        clicked.count += r.cursor.count;
        r.cursor = Stack.EMPTY;
        r.setChanged(0);
        assertEquals(128, r.model.count(0), "a x2 slot holds 128");
        assertEquals(1, r.givenBack.size());
        assertEquals(36, r.givenBack.get(0).count, "the rest goes back to the player");
        assertEquals(164, r.diamonds());
    }

    /** An in-place change into an item over the data limit, or one slot memory refuses: all of it goes back. */
    @Test
    void stackedOnMeOverrideTheChannelRefusesGoesBackWhole() {
        Rig r = new Rig(2, 2);
        r.model.put(0, new Key("bundle", 5), 1);
        Stack clicked = r.slot(0).get();
        clicked.item = "big"; // an item too big for the data budget
        r.setChanged(0);
        assertTrue(r.model.isEmpty(0), "the old bundle became the refused item: nothing stays behind");
        assertEquals(1, r.givenBack.size());
        assertEquals("big", r.givenBack.get(0).item);

        r.model.put(1, new Key("bundle", 5), 1);
        assertTrue(r.model.setMemory(1, new Key("bundle", 5)));
        Stack kept = r.slot(1).get();
        kept.inside = 6; // another bundle now: the slot is kept for the old one
        r.setChanged(1);
        assertTrue(r.model.isEmpty(1));
        assertEquals(new Key("bundle", 5), r.model.memory(1), "the memory stays");
        assertEquals(6, r.givenBack.get(1).inside);
    }

    /** A stack changed in place after the channel changed underneath (a pipe): the stale change is dropped. */
    @Test
    void staleInPlaceChangeIsDropped() {
        Rig r = new Rig(2, 2);
        r.model.put(0, new Key("diamond", 0), 100);
        Stack held = r.slot(0).get();
        r.model.extract(0, new Key("diamond", 0), 40, false); // a pipe took 40 (another menu, a hopper)
        held.count = 120;
        r.setChanged(0);
        assertEquals(60, r.model.count(0), "the pipe's change stands; the stale stack is not written");
        assertTrue(r.givenBack.isEmpty());
    }

    @Test
    void unchangedFlushWritesNothingAndKeepsTheInstance() {
        Rig r = new Rig(1, 2);
        r.model.put(0, new Key("diamond", 0), 100);
        Stack a = r.slot(0).get();
        assertFalse(r.slot(0).pending());
        r.setChanged(0);
        assertSame(a, r.slot(0).get());
        a.count = 90; // a change in place that fits: written, and the same stack stays handed out
        assertTrue(r.slot(0).pending());
        r.setChanged(0);
        assertEquals(90, r.model.count(0));
        assertSame(a, r.slot(0).get());
        assertFalse(r.slot(0).pending());
        a.count = 0; // emptied in place
        r.setChanged(0);
        assertTrue(r.model.isEmpty(0));
        assertTrue(r.slot(0).get().isEmpty());
    }

    /** Finding 2: a direct set() (another mod, no mayPlace first) goes through the rules; the refused part comes back. */
    @Test
    void setAppliesTheRulesAndReturnsTheRest() {
        Rig r = new Rig(3, 2);
        Stack rest = r.slot(0).set(new Stack("diamond", 0, 200));
        assertEquals(128, r.model.count(0));
        assertEquals(72, rest.count);
        assertTrue(r.slot(1).set(new Stack("big", 0, 1)).count == 1, "over the item data limit: all back");
        assertTrue(r.model.isEmpty(1));
        assertTrue(r.model.setMemory(2, new Key("diamond", 0)));
        assertEquals(1, r.slot(2).set(new Stack("sword", 0, 1)).count, "kept for diamonds: the sword comes back");
        assertTrue(r.model.isEmpty(2));
        assertTrue(r.slot(0).set(Stack.EMPTY).isEmpty());
        assertTrue(r.model.isEmpty(0));
        // a locked slot can't change: all back, nothing changed
        r.model.lock(2, 3, 10);
        assertEquals(5, r.slot(2).set(new Stack("diamond", 0, 5)).count);
        assertEquals(3, r.model.count(2));
    }

    @Test
    void takeAndAddFollowTheRules() {
        Rig r = new Rig(2, 16);
        r.model.put(0, new Key("diamond", 0), 1000);
        Stack t = r.slot(0).take(1000);
        assertEquals(64, t.count, "one pick-up is one normal stack");
        assertEquals(936, r.model.count(0));
        assertEquals(88, r.slot(0).add(new Key("diamond", 0), 100), "up to 1024");
        assertEquals(0, r.slot(0).add(new Key("sword", 0), 1), "another item: nothing");
        assertEquals(1, r.slot(1).add(new Key("sword", 0), 5), "a sword is one a slot");
    }

    /**
     * Finding 5: vanilla's QUICK_MOVE runs {@code clicked = quickMoveStack(...)} again while {@code clicked} is not empty
     * and is still the slot's item. One shift-click on a x16 slot of 1,024 must move exactly one normal stack.
     */
    @Test
    void shiftClickMovesExactlyOneNormalStack() {
        Rig r = new Rig(1, 16);
        r.model.put(0, new Key("diamond", 0), 1024);
        List<Stack> inventory = new ArrayList<>();
        int[] calls = {0};
        java.util.function.Supplier<Stack> quickMoveStack = () -> {
            calls[0]++;
            return r.slot(0).quickMoveOut(s -> s.count, inventory::add); // an inventory with plenty of room
        };
        Stack clicked = quickMoveStack.get();
        while (!clicked.isEmpty() && r.slot(0).get().item != null && r.slot(0).get().item.equals(clicked.item)) clicked = quickMoveStack.get();
        assertEquals(1, calls[0], "the loop stops after one");
        assertEquals(1, inventory.size());
        assertEquals(64, inventory.get(0).count, "exactly one normal stack");
        assertEquals(960, r.model.count(0));

        // only what the inventory takes leaves the vault
        Stack none = r.slot(0).quickMoveOut(s -> 10, inventory::add);
        assertTrue(none.isEmpty());
        assertEquals(10, inventory.get(1).count);
        assertEquals(950, r.model.count(0));
        assertTrue(r.slot(0).quickMoveOut(s -> 0, inventory::add).isEmpty());
        assertEquals(950, r.model.count(0), "a full inventory takes nothing");
    }

    /** Random clicks, in-place changes, pipes and sets on a few slots: the diamonds are never more or fewer. */
    @Test
    void randomSequenceNeverDupesOrLoses() {
        Random rnd = new Random(1924);
        for (int run = 0; run < 50; run++) {
            Rig r = new Rig(4, 2);
            r.model.put(0, new Key("bundle", 30), 1);
            r.model.put(1, new Key("diamond", 0), 100);
            r.model.put(2, new Key("bundle", 0), 1);
            long total = r.diamonds(), piped = 0;
            for (int step = 0; step < 300; step++) {
                int i = rnd.nextInt(4);
                Key k = r.model.key(i);
                switch (rnd.nextInt(7)) {
                    case 0 -> {
                        if (k != null && k.item().equals("bundle")) r.bundleClick(i, rnd.nextBoolean());
                    }
                    case 1 -> { // pick up
                        if (r.cursor.isEmpty()) r.cursor = r.slot(i).take(rnd.nextInt(80) + 1);
                    }
                    case 2 -> { // put some of the cursor down
                        if (!r.cursor.isEmpty()) {
                            int added = r.slot(i).add(STACKS.key(r.cursor), Math.min(r.cursor.count, rnd.nextInt(80) + 1));
                            r.cursor.count -= added;
                            if (r.cursor.count <= 0) r.cursor = Stack.EMPTY;
                        }
                    }
                    case 3 -> { // a pipe takes some out (counted apart)
                        if (k != null && k.item().equals("diamond")) piped += r.model.extract(i, k, rnd.nextInt(20) + 1, false);
                    }
                    case 4 -> { // an in-place grow from the cursor, then setChanged
                        Stack st = r.slot(i).get();
                        if (!st.isEmpty() && st.item.equals("diamond") && !r.cursor.isEmpty() && r.cursor.item.equals("diamond")) {
                            st.count += r.cursor.count;
                            r.cursor = Stack.EMPTY;
                            r.setChanged(i);
                        }
                    }
                    case 5 -> { // an in-place change, then the channel changes before setChanged (stale: dropped)
                        Stack st = r.slot(i).get();
                        if (!st.isEmpty() && st.item.equals("diamond") && st.count > 1) {
                            piped += r.model.extract(i, k, 1, false);
                            st.count = 1; // never written: the channel changed underneath
                            r.setChanged(i);
                        }
                    }
                    default -> r.slot(i).get(); // a sync
                }
                assertEquals(total, r.diamonds() + piped, "run " + run + " step " + step);
            }
            for (int i = 0; i < 4; i++) {
                Key k = r.model.key(i);
                if (k != null) assertTrue(r.model.count(i) <= r.model.capacity(k), "never over capacity");
            }
        }
    }
}

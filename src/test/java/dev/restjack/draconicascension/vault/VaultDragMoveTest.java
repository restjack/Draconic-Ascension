package dev.restjack.draconicascension.vault;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #297: Shift + drag gathers each slot once per drag and sends small batches; middle click sorts. */
class VaultDragMoveTest {
    @Test
    void eachSlotOncePerDrag() {
        VaultDragMove d = new VaultDragMove();
        assertFalse(d.offer(3, 0), "no drag yet");
        d.start();
        assertTrue(d.offer(3, 0));
        assertFalse(d.offer(3, 5), "back over the same slot");
        assertTrue(d.offer(4, 5));
        assertArrayEquals(new int[]{3, 4}, d.finish());
        assertFalse(d.active());
        d.start();
        assertTrue(d.offer(3, 10), "a new drag starts fresh");
    }

    /** Vanilla's first shift-click, or another mod's drag (Mouse Tweaks): whoever comes first moves the slot, once. */
    @Test
    void foreignClicksAndOursNeverBothMoveASlot() {
        VaultDragMove d = new VaultDragMove();
        assertTrue(d.foreignClick(7), "no drag: every click goes ahead");
        assertTrue(d.foreignClick(7));
        d.start();
        assertTrue(d.foreignClick(7), "vanilla's first click on the pressed slot");
        assertFalse(d.offer(7, 0), "so the drag skips it");
        assertTrue(d.offer(8, 0));
        assertFalse(d.foreignClick(8), "the drag has it: another mod's click on it is dropped");
        assertFalse(d.foreignClick(7), "a second foreign click on the same slot is dropped too");
        assertArrayEquals(new int[]{8}, d.finish());
        assertTrue(d.foreignClick(8), "after the drag, clicks are normal again");
    }

    @Test
    void batchesByCountOrAge() {
        VaultDragMove d = new VaultDragMove();
        d.start();
        d.offer(0, 1000);
        assertEquals(0, d.due(1000).length, "one slot, just now: wait");
        assertEquals(0, d.due(1000 + VaultDragMove.SEND_AFTER_MS - 1).length);
        assertArrayEquals(new int[]{0}, d.due(1000 + VaultDragMove.SEND_AFTER_MS), "old enough");
        assertEquals(0, d.due(5000).length, "nothing waiting");
        for (int i = 1; i <= VaultDragMove.SEND_AT; i++) d.offer(i, 6000);
        assertEquals(VaultDragMove.SEND_AT, d.due(6000).length, "a full batch goes at once");
        assertEquals(0, d.finish().length);
    }

    @Test
    void pathCoversSlotsBetweenFrames() {
        List<double[]> p = VaultDragMove.path(0, 0, 40, 0);
        assertEquals(10, p.size());
        assertArrayEquals(new double[]{40, 0}, p.getLast(), 1e-9, "ends at the mouse");
        for (int i = 1; i < p.size(); i++) assertTrue(p.get(i)[0] - p.get(i - 1)[0] <= VaultDragMove.STEP + 1e-9, "no gap a slot fits in");
        assertEquals(1, VaultDragMove.path(5, 5, 5, 5).size(), "no move: the point alone");
    }

    @Test
    void serverKeepsEachSlotOnceInRange() {
        assertArrayEquals(new int[]{4, 2, 9}, VaultDragMove.distinct(new int[]{4, 2, 4, -1, 9, 50, 2}, 10));
        int[] many = new int[200];
        for (int i = 0; i < many.length; i++) many[i] = i;
        assertEquals(VaultDragMove.MAX_BATCH, VaultDragMove.distinct(many, 500).length, "capped");
    }

    /** Picked for the owner: creative keeps vanilla's pick on an item; survival sorts anywhere over the grid. */
    @Test
    void middleClickSorts() {
        assertTrue(VaultLogic.middleClickSorts(true, false, false, true, false), "survival, on an item");
        assertTrue(VaultLogic.middleClickSorts(true, false, false, false, true), "survival, holding an item");
        assertTrue(VaultLogic.middleClickSorts(true, false, true, false, false), "creative, an empty spot");
        assertFalse(VaultLogic.middleClickSorts(true, false, true, true, false), "creative, on an item: vanilla picks it");
        assertFalse(VaultLogic.middleClickSorts(true, false, true, false, true), "creative, holding: vanilla spreads copies");
        assertFalse(VaultLogic.middleClickSorts(false, false, false, false, false), "not over the grid");
        assertFalse(VaultLogic.middleClickSorts(true, true, false, false, false), "settings page open");
    }
}

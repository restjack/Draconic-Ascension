package dev.restjack.draconicascension.tank;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Rift Tank rules (#11): sides and modes, rates, costs, numbers. */
class TankLogicTest {
    private static final TankLogic.Tuning U = TankLogic.DEFAULT;

    @Test
    void sidesAndDrainMode() {
        assertTrue(TankLogic.mayInsert(TankLogic.IN, TankLogic.NORMAL));
        assertTrue(TankLogic.mayInsert(TankLogic.BOTH, TankLogic.NORMAL));
        assertFalse(TankLogic.mayInsert(TankLogic.OUT, TankLogic.NORMAL));
        assertFalse(TankLogic.mayInsert(TankLogic.BOTH, TankLogic.DRAIN), "drain only takes nothing in");
        assertTrue(TankLogic.mayExtract(TankLogic.OUT));
        assertTrue(TankLogic.mayExtract(TankLogic.BOTH));
        assertFalse(TankLogic.mayExtract(TankLogic.IN));
        assertFalse(TankLogic.mayExtract(TankLogic.OFF));
    }

    @Test
    void slotsOpenPerTier() {
        // #259: Drake 1 card slot, Wyvern 2, Draconic 3, Chaotic 4; the upgrade slot below Chaotic only
        for (int t = 0; t < TankLogic.TIERS; t++) {
            int open = 0;
            for (int j = 0; j < TankLogic.CARD_SLOTS; j++) if (TankLogic.cardSlotOpen(U, t, j)) open++;
            assertEquals(t + 1, open, "card slots at tier " + t);
            assertTrue(TankLogic.cardSlotOpen(U, t, 0), "the first card slot is always open");
        }
        assertFalse(TankLogic.cardSlotOpen(U, TankLogic.CHAOTIC, 4), "only four card slots in the menu");
        assertFalse(TankLogic.cardSlotOpen(U, TankLogic.DRAKE, -1));
        assertTrue(TankLogic.upgradeSlotOpen(TankLogic.DRAKE));
        assertTrue(TankLogic.upgradeSlotOpen(TankLogic.DRACONIC));
        assertFalse(TankLogic.upgradeSlotOpen(TankLogic.CHAOTIC), "no tier above Chaotic");
        TankLogic.Tuning big = new TankLogic.Tuning(U.fluids(), U.mbPerFluid(), new int[]{9, 9, 9, 9}, U.maxRate(), U.crossCost(), U.buffer(),
                U.opPerBucket(), U.pushInterval());
        assertTrue(TankLogic.cardSlotOpen(big, TankLogic.DRAKE, 3), "a config past 4 still opens the four slots there are");
    }

    @Test
    void aClosedSlotStaysUsableWhileItHoldsAnItem() {
        assertTrue(TankLogic.slotShown(true, false));
        assertTrue(TankLogic.slotShown(false, true), "a card left in a slot the tier lacks can still be taken out");
        assertFalse(TankLogic.slotShown(false, false));
    }

    @Test
    void ratesStayInTheTiersRange() {
        assertEquals(TankLogic.RATE_STEP, TankLogic.rate(0, 500));
        assertEquals(500, TankLogic.rate(99_999, 500));
        assertEquals(750, TankLogic.rate(750, 1000));
    }

    @Test
    void onlyTheTopTiersCrossDimensions() {
        assertFalse(U.crosses(TankLogic.DRAKE));
        assertFalse(U.crosses(TankLogic.WYVERN));
        assertTrue(U.crosses(TankLogic.DRACONIC));
        assertTrue(U.crosses(TankLogic.CHAOTIC));
        assertEquals(0, TankLogic.crossCost(U, TankLogic.DRACONIC, 1000, false), "free at home");
        assertEquals(2000, TankLogic.crossCost(U, TankLogic.DRACONIC, 1000, true));
        assertEquals(1000, TankLogic.crossCost(U, TankLogic.CHAOTIC, 1000, true));
    }

    @Test
    void pushCostRoundsUpPerBucket() {
        assertEquals(0, TankLogic.pushCost(U, 0));
        assertEquals(1, TankLogic.pushCost(U, 1));
        assertEquals(100, TankLogic.pushCost(U, 1000));
        assertEquals(150, TankLogic.pushCost(U, 1500));
    }

    @Test
    void comparatorAndPercent() {
        assertEquals(0, TankLogic.comparator(0, 1000));
        assertEquals(1, TankLogic.comparator(1, 1000));
        assertEquals(15, TankLogic.comparator(1000, 1000));
        assertEquals(1, TankLogic.percent(1, 1_000_000), "a drop shows as 1%");
        assertEquals(100, TankLogic.percent(1000, 1000));
        assertEquals(0, TankLogic.percent(0, 1000));
    }

    @Test
    void amountsInEachUnit() {
        assertEquals("182,400 mB", TankLogic.amount(182_400, TankLogic.UNIT_MB));
        assertEquals("182 B", TankLogic.amount(182_400, TankLogic.UNIT_B));
        assertEquals("1.5 B", TankLogic.amount(1_500, TankLogic.UNIT_B));
        assertEquals("0.18 kB", TankLogic.amount(182_400, TankLogic.UNIT_KB));
    }

    @Test
    void tiersGrow() {
        for (int t = 1; t < TankLogic.TIERS; t++) {
            assertTrue(U.fluids(t) > U.fluids(t - 1));
            assertTrue(U.capacity(t) > U.capacity(t - 1));
            assertTrue(U.cardSlots()[t] >= U.cardSlots()[t - 1]);
        }
        assertEquals(U.capacity(TankLogic.DRAKE) / TankLogic.MB_PER_POINT, TankLogic.xpCap(U, TankLogic.DRAKE));
    }

    @Test
    void statusOrder() {
        assertEquals(TankLogic.ST_NOT_LINKED, TankLogic.status(true, false, true, false, false, false));
        assertEquals(TankLogic.ST_OWNER_LEFT, TankLogic.status(true, true, false, false, false, false));
        assertEquals(TankLogic.ST_NO_POWER, TankLogic.status(true, true, true, true, false, false));
        assertEquals(TankLogic.ST_FULL, TankLogic.status(true, true, true, false, false, true));
        assertEquals(TankLogic.ST_READY, TankLogic.status(true, true, true, true, true, false));
    }

    @Test
    void alertTriggers() {
        assertTrue(TankLogic.alertBad(true, 90, 95));
        assertFalse(TankLogic.alertBad(true, 90, 50));
        assertTrue(TankLogic.alertBad(false, 10, 5));
        assertFalse(TankLogic.alertBad(false, 10, 50));
    }

    @Test
    void emptyHistorySaysWhy() {
        // #287: the 1 h box was grey and blank; it now says why
        assertEquals("not_linked", TankLogic.historyNote(false, new int[0][]));
        assertEquals("empty", TankLogic.historyNote(true, new int[0][]));
        assertEquals("empty", TankLogic.historyNote(true, new int[][]{new int[TankLogic.SAMPLES], new int[TankLogic.SAMPLES]}));
        int[] some = new int[TankLogic.SAMPLES];
        some[59] = 3;
        assertNull(TankLogic.historyNote(true, new int[][]{new int[TankLogic.SAMPLES], some}));
    }

    // #386: the level history marks the world data changed only when it really changes

    /** Runs {@code count} samples with the same levels from position {@code at}; how many said "save again". */
    private static int samples(byte[][] h, int at, int[] pct, int count) {
        int dirty = 0;
        for (int k = 0; k < count; k++) if (TankLogic.writeSample(h, (at + k) % TankLogic.SAMPLES, pct)) dirty++;
        return dirty;
    }

    @Test
    void idleHistoryStaysClean() {
        byte[][] h = TankLogic.historyRows(new byte[0][], 3);
        assertEquals(0, samples(h, 0, new int[]{0, 0, 0}, 3 * TankLogic.SAMPLES), "an empty idle channel never saves");
        int[] steady = {40, 100, 7};
        // the first hour rewrites the graph, then nothing changes any more
        assertEquals(TankLogic.SAMPLES, samples(h, 5, steady, TankLogic.SAMPLES));
        assertEquals(0, samples(h, 5, steady, 2 * TankLogic.SAMPLES + 7), "a steady channel saves again");
    }

    @Test
    void changedLevelIsSaved() {
        byte[][] h = TankLogic.historyRows(new byte[0][], 2);
        samples(h, 0, new int[]{10, 20}, TankLogic.SAMPLES);
        assertTrue(TankLogic.writeSample(h, 0, new int[]{10, 21}), "a new level is not saved");
        assertEquals(21, h[1][0]);
        // the same level again over a mixed row: the row's order follows the saved position, so it still saves
        assertTrue(TankLogic.writeSample(h, 1, new int[]{10, 20}));
        assertTrue(TankLogic.writeSample(h, 2, new int[]{10, 20}));
    }

    @Test
    void historyRowsGrowAndKeepOldRows() {
        byte[][] h = TankLogic.historyRows(new byte[0][], 1);
        h[0][3] = 50;
        assertSame(h, TankLogic.historyRows(h, 1), "a fitting history is kept as is");
        byte[][] g = TankLogic.historyRows(h, 3);
        assertNotSame(h, g);
        assertEquals(3, g.length);
        assertSame(h[0], g[0]);
        assertEquals(TankLogic.SAMPLES, g[2].length);
    }

    /** #462: the look splits into the settings part and the fill, and merges back to the same look. */
    @Test
    void lookSplitsAndMerges() {
        String full = "{\"k\":[1,-1,-1],\"l\":true,\"ly\":[{\"f\":\"minecraft:lava\",\"h\":600},{\"f\":\"minecraft:water\",\"h\":250}],"
                + "\"rip\":true,\"n\":\"Main\",\"pct\":85,\"cap\":64000,\"used\":2,\"slots\":4,\"peers\":[[1,0,0]],\"st\":0,\"beam\":true,\"t\":1}";
        var o = com.google.gson.JsonParser.parseString(full).getAsJsonObject();
        String[] s = TankLogic.splitLook(o);
        assertEquals("600,250|1|85|2", s[1]);
        assertFalse(s[0].contains("\"h\"") || s[0].contains("pct") || s[0].contains("rip"), s[0]);
        assertEquals(o, com.google.gson.JsonParser.parseString(TankLogic.mergeLook(s[0], s[1])));
        // the fill moves, the look stays the same string
        o.getAsJsonArray("ly").get(0).getAsJsonObject().addProperty("h", 610);
        o.addProperty("pct", 86);
        assertEquals(s[0], TankLogic.splitLook(o)[0]);
        // not linked: no fill
        var off = com.google.gson.JsonParser.parseString("{\"k\":[-1,-1,-1],\"l\":false,\"st\":1,\"beam\":true,\"t\":0}").getAsJsonObject();
        String[] n = TankLogic.splitLook(off);
        assertEquals("", n[1]);
        assertEquals(off, com.google.gson.JsonParser.parseString(TankLogic.mergeLook(n[0], n[1])));
        assertEquals("", TankLogic.mergeLook("", "1|0|0|0"));
    }

    @Test
    void alertClearNeedsTheMargin() {
        // #650: 2 points past the mark
        assertFalse(TankLogic.alertClear(true, 90, 89));
        assertTrue(TankLogic.alertClear(true, 90, 88));
        assertFalse(TankLogic.alertClear(false, 10, 11));
        assertTrue(TankLogic.alertClear(false, 10, 12));
    }

    @Test
    void xpTakeKeepsPointsAboveTheIntLimit() {
        long big = 5_000_000_000L;
        int now = Integer.MAX_VALUE;
        // Take 100 points: only 100 go
        assertEquals(big - 100, TankLogic.xpAfter(big, now, now - 100));
        // Take all the screen sees: the rest above the int limit stays
        assertEquals(big - Integer.MAX_VALUE, TankLogic.xpAfter(big, now, 0));
        // Small channels work as before
        assertEquals(30, TankLogic.xpAfter(50, 50, 30));
        assertEquals(80, TankLogic.xpAfter(50, 50, 80));
        assertEquals(0, TankLogic.xpAfter(10, 10, 0));
    }

    @Test
    void sortMovesSlotNumbers() {
        int[] to = {2, 0, 1}; // slot 0 went to 2, 1 to 0, 2 to 1
        assertEquals(0, TankLogic.movedSlot(0, to, true), "0 = none stays");
        assertEquals(3, TankLogic.movedSlot(1, to, true));
        assertEquals(1, TankLogic.movedSlot(2, to, true));
        assertEquals(9, TankLogic.movedSlot(9, to, true), "past the slots stays");
        assertEquals(2, TankLogic.movedSlot(0, to, false));
        assertEquals(1, TankLogic.movedSlot(2, to, false));
        assertEquals(3, TankLogic.movedSlot(3, to, false), "the XP row (one past the slots) stays");
        byte[] r0 = {0}, r1 = {1}, r2 = {2};
        byte[][] moved = TankLogic.movedRows(new byte[][]{r0, r1, r2}, to);
        assertSame(r1, moved[0]);
        assertSame(r2, moved[1]);
        assertSame(r0, moved[2]);
    }

    @Test
    void bucketCardFollowsItsFluid() {
        TankStore<String> s = new TankStore<>(3, 1000);
        s.fill(0, "water", 100, false);
        s.fill(1, "lava", 900, false);
        assertEquals(1, TankLogic.cardSlot(s, 1, "lava"::equals), "still there");
        s.sort();
        assertEquals(0, TankLogic.cardSlot(s, 1, "lava"::equals), "Sort moved the lava to slot 0");
        assertEquals(1, TankLogic.cardSlot(s, 1, null), "a card set before the fix keeps its number");
        assertEquals(2, TankLogic.cardSlot(s, 2, "milk"::equals), "a fluid not in the tank keeps the number");
    }

    @Test
    void upgradeTakesSettingsAndPower() {
        // #676
        TankStore<String> s = new TankStore<>(2, 1000);
        assertTrue(TankLogic.slotSettingsNew(s), "a new store has no slot settings");
        s.fill(0, "water", 500, false);
        assertTrue(TankLogic.slotSettingsNew(s), "fluid alone is not a setting");
        s.setOverflow(1, TankLogic.VOID);
        assertFalse(TankLogic.slotSettingsNew(s), "an overflow mode is a setting");
        s.setOverflow(1, TankLogic.STOP);
        s.toggleLock(0);
        assertFalse(TankLogic.slotSettingsNew(s), "a lock is a setting");
        assertEquals(1_600_000, TankLogic.opMoved(1_600_000, 0, 6_400_000), "all of it fits");
        assertEquals(400_000, TankLogic.opMoved(1_600_000, 6_000_000, 6_400_000), "up to the new pool's cap");
        assertEquals(0, TankLogic.opMoved(500, 7_000_000, 6_400_000), "a pool already over its cap takes nothing");
        assertEquals(0, TankLogic.opMoved(0, 0, 6_400_000));
    }

    @Test
    void awayFromHome() {
        // #678: the cost the Bucket Card, Cauldron mode and JEI fill pay, as pipes do
        assertTrue(TankLogic.away(true, "minecraft:overworld", "minecraft:the_nether", false));
        assertFalse(TankLogic.away(true, "minecraft:overworld", "minecraft:overworld", false), "at home");
        assertFalse(TankLogic.away(false, "minecraft:overworld", "minecraft:the_nether", false), "a one-dimension tier");
        assertFalse(TankLogic.away(true, "", "minecraft:the_nether", false), "no home yet");
        assertFalse(TankLogic.away(true, "minecraft:overworld", "minecraft:the_nether", true), "a Rift Nexus link");
        assertTrue(TankLogic.affords(0, 0), "nothing to pay");
        assertFalse(TankLogic.affords(1999, 2000));
        assertTrue(TankLogic.affords(2000, 2000));
    }
}

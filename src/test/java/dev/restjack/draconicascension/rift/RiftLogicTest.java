package dev.restjack.draconicascension.rift;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static dev.restjack.draconicascension.rift.RiftLogic.*;
import static org.junit.jupiter.api.Assertions.*;

class RiftLogicTest {
    private static final Tuning T = Tuning.DEFAULT;

    private static End at(String dim, long x, int tier) {
        return new End(dim, x, 64, 0, tier, false);
    }

    private static End up(String dim, long x, int tier) {
        return new End(dim, x, 64, 0, tier, true);
    }

    // ------------------------------------------------------------------ reach + fees

    @Test
    void reachFollowsTiers() {
        assertTrue(reaches(T, at("o", 0, WYVERN), at("o", 2000, WYVERN)));
        assertFalse(reaches(T, at("o", 0, WYVERN), at("o", 2001, WYVERN)));
        assertTrue(reaches(T, at("o", 0, DRACONIC), at("o", 1_000_000, DRACONIC)));
        // both ends' limits apply: a Wyvern can't reach a far Draconic
        assertFalse(reaches(T, at("o", 0, WYVERN), at("o", 5000, DRACONIC)));
        assertFalse(reaches(T, at("o", 0, DRACONIC), at("n", 0, CHAOTIC)));
        assertTrue(reaches(T, at("o", 0, CHAOTIC), at("n", 0, CHAOTIC)));
        assertTrue(reaches(T, up("o", 0, WYVERN), at("n", 0, CHAOTIC)), "Dimensional upgrade crosses");
        assertFalse(reaches(T, at("o", 0, DRAKE), at("o", 501, DRAKE)));
    }

    @Test
    void feeRisesWithDistanceAndDimension() {
        // tier multipliers (default): Drake 1, Wyvern 0.75, Draconic 0.5, Chaotic 0.25; a pair pays the mean of both ends
        assertEquals(2.0, feePct(T, at("o", 0, DRAKE), at("o", 0, DRAKE), 0, false), 1e-9);
        assertEquals(1.0, feePct(T, at("o", 0, DRACONIC), at("o", 0, DRACONIC), 0, false), 1e-9);
        assertEquals(2.0, feePct(T, at("o", 0, DRACONIC), at("o", 4000, DRACONIC), 0, false), 1e-9);
        assertEquals(3.0, feePct(T, at("o", 0, DRACONIC), at("o", 900_000, DRACONIC), 0, false), 1e-9, "capped");
        assertEquals(2.0, feePct(T, at("o", 0, CHAOTIC), at("n", 0, CHAOTIC), 0, false), 1e-9);
        assertEquals(6.0, feePct(T, up("o", 0, WYVERN), at("n", 0, CHAOTIC), 0, false), 1e-9, "upgrade costs more: 8 x 1.5 x mean(0.75, 0.25)");
        assertEquals(0.0, feePct(T, at("o", 0, CREATIVE), at("n", 0, WYVERN), 0, false), 1e-9);
        assertEquals(1.5, feePct(T, at("o", 0, DRAKE), at("o", 0, DRACONIC), 0, false), 1e-9, "mixed tiers: mean of 1 and 0.5");
        double b = feePct(T, at("o", 0, DRAKE), at("o", 0, DRAKE), 0, false), w = feePct(T, at("o", 0, WYVERN), at("o", 0, WYVERN), 0, false),
                d = feePct(T, at("o", 0, DRACONIC), at("o", 0, DRACONIC), 0, false), c = feePct(T, at("o", 0, CHAOTIC), at("o", 0, CHAOTIC), 0, false);
        assertTrue(b > w && w > d && d > c && c > 0, "higher tier = lower fee");
        assertEquals(6.0, feePct(T, at("o", 0, CHAOTIC), at("n", 0, CHAOTIC), 0, true), 1e-9, "surge +4");
        assertEquals(1.5, feePct(T, at("o", 0, DRACONIC), at("o", 0, DRACONIC), 1, false), 1e-9, "player charge x1.5");
    }

    @Test
    void feeRoundingNeverFree() {
        assertEquals(1, feeOf(10, 2.0, 0, FEE_PERCENT), "a tiny transfer still pays 1 OP");
        assertEquals(2_000, feeOf(100_000, 2.0, 0, FEE_PERCENT));
        assertEquals(0, feeOf(100, 0, 0, FEE_PERCENT));
        assertEquals(100, feeOf(1_000, 2.0, 100, FEE_FLAT));
        assertEquals(50, feeOf(50, 2.0, 100, FEE_FLAT));
        for (long net : new long[]{1, 7, 99, 1000, 123_456_789}) for (double p : new double[]{0, 2, 7.5, 12}) {
            long g = grossFor(net, p, 0, FEE_PERCENT);
            assertTrue(g - feeOf(g, p, 0, FEE_PERCENT) >= net, "gross " + g + " delivers " + net + " at " + p);
            assertTrue(g - 1 - feeOf(g - 1, p, 0, FEE_PERCENT) < net, "gross is the smallest");
        }
    }

    @Test
    void loopsLosePower() {
        // power sent round a loop of crystals shrinks every pass
        long v = 1_000_000;
        for (int i = 0; i < 50; i++) {
            long next = v - feeOf(v, 2.0, 0, FEE_PERCENT);
            assertTrue(next < v);
            v = next;
        }
    }

    // ------------------------------------------------------------------ ledger

    private static final Fees F = fees(T, false);

    @Test
    void priorityServesHighestFirst() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 1_000));
        List<Sink> snk = List.of(new Sink(2, at("o", 0, DRACONIC), 800, 1, false, 0), new Sink(3, at("o", 0, DRACONIC), 800, 5, false, 0));
        Plan p = plan(src, snk, BAL_PRIORITY, 0, List.of(), F);
        assertEquals(800, p.received()[1], "priority 5 filled");
        assertTrue(p.received()[0] > 0 && p.received()[0] < 800, "priority 1 gets what is left");
        assertEquals(1_000, p.totalTaken(), "the source is used up");
        assertConserved(src, p, 0);
    }

    @Test
    void overflowOnlyGetsLeftovers() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 1_000));
        List<Sink> snk = List.of(new Sink(2, at("o", 0, DRACONIC), 500, 0, true, 0), new Sink(3, at("o", 0, DRACONIC), 500, 0, false, 0));
        Plan p = plan(src, snk, BAL_PRIORITY, 0, List.of(), F);
        assertEquals(500, p.received()[1]);
        assertTrue(p.received()[0] > 0 && p.received()[0] < 500, "overflow gets the rest");
        assertConserved(src, p, 0);
    }

    @Test
    void evenSplitsAndLowestFirst() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 1_020));
        List<Sink> snk = List.of(new Sink(2, at("o", 0, DRACONIC), 10_000, 0, false, 0.9), new Sink(3, at("o", 0, DRACONIC), 10_000, 0, false, 0.1));
        Plan even = plan(src, snk, BAL_EVEN, 0, List.of(), F);
        assertTrue(Math.abs(even.received()[0] - even.received()[1]) <= 30, "even: " + even.received()[0] + " / " + even.received()[1]);
        Plan low = plan(src, snk, BAL_LOWEST, 0, List.of(), F);
        assertEquals(0, low.received()[0]);
        assertTrue(low.received()[1] > 900, "lowest % first");
        assertConserved(src, even, 0);
        assertConserved(src, low, 0);
    }

    /** #306: under Lowest % first a void (fill about 0) takes a share, then counts as full: normal outputs fill too. */
    @Test
    void lowestFirstVoidsTakeAShare() {
        End c = at("o", 0, CREATIVE);
        List<Source> src = List.of(new Source(1, c, 1_000_000));
        long unlimited = 1_000_000_000_000L;
        List<Sink> snk = List.of(new Sink(2, c, unlimited, 0, false, 0, true), new Sink(3, c, unlimited, 0, false, 0, true),
                new Sink(4, c, 100_000, 0, false, 0.5), new Sink(5, c, 100_000, 0, false, 0.2));
        Plan p = plan(src, snk, BAL_LOWEST, 0, List.of(), F);
        long[] r = p.received();
        assertEquals(100_000, r[2], "a normal output fills");
        assertEquals(100_000, r[3], "the other normal output fills");
        assertTrue(r[0] >= 250_000 && r[1] >= 250_000, "both voids eat at least their share: " + r[0] + " / " + r[1]);
        assertEquals(1_000_000, r[0] + r[1] + r[2] + r[3] + p.fees(), "the whole supply is used, once");
        assertConserved(src, p, 0);
        // short supply: each void stops at its share, the emptiest normal output gets the rest
        src = List.of(new Source(1, c, 1_000));
        snk = List.of(new Sink(2, c, unlimited, 0, false, 0, true), new Sink(3, c, unlimited, 0, false, 0, true),
                new Sink(4, c, 1_000, 0, false, 0.5), new Sink(5, c, 1_000, 0, false, 0.2));
        p = plan(src, snk, BAL_LOWEST, 0, List.of(), F);
        r = p.received();
        assertTrue(r[0] <= 250 && r[1] <= 250, "voids stop at a share: " + r[0] + " / " + r[1]);
        assertTrue(r[3] >= 500, "the emptiest normal output gets the rest: " + r[3]);
        assertConserved(src, p, 0);
    }

    @Test
    void roundRobinRotates() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 110));
        List<Sink> snk = List.of(new Sink(2, at("o", 0, DRACONIC), 100, 0, false, 0), new Sink(3, at("o", 0, DRACONIC), 100, 0, false, 0));
        assertEquals(100, plan(src, snk, BAL_RR, 0, List.of(), F).received()[0]);
        assertEquals(100, plan(src, snk, BAL_RR, 1, List.of(), F).received()[1]);
    }

    @Test
    void neverSendsToItselfAndRespectsReach() {
        List<Source> src = List.of(new Source(7, at("o", 0, WYVERN), 1_000));
        List<Sink> self = List.of(new Sink(7, at("o", 0, WYVERN), 1_000, 0, false, 0));
        assertEquals(0, plan(src, self, BAL_PRIORITY, 0, List.of(), F).totalNet());
        List<Sink> far = List.of(new Sink(8, at("o", 9_000, WYVERN), 1_000, 0, false, 0));
        assertEquals(0, plan(src, far, BAL_PRIORITY, 0, List.of(), F).totalNet());
    }

    @Test
    void inputsDrainEvenly() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 1_000), new Source(2, at("o", 0, DRACONIC), 1_000));
        List<Sink> snk = List.of(new Sink(3, at("o", 0, DRACONIC), 1_000, 0, false, 0));
        Plan p = plan(src, snk, BAL_PRIORITY, 0, List.of(), F);
        assertTrue(Math.abs(p.taken()[0] - p.taken()[1]) <= 20, p.taken()[0] + " vs " + p.taken()[1]);
        assertConserved(src, p, 0);
    }

    private static Store store(int id, End at, long have, long room) {
        return new Store(id, at, have, room);
    }

    @Test
    void storeFillsFromSurplusAndCoversShortfall() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 1_000));
        End core = at("o", 0, DRACONIC);
        double pct = F.pct(src.get(0).end(), core);
        Plan fill = plan(src, List.of(), BAL_PRIORITY, 0, List.of(store(0, core, 0, 600)), F);
        assertEquals(600, fill.toStore());
        assertEquals(600 + feeOf(fill.taken()[0], pct, 0, FEE_PERCENT), fill.taken()[0], "the fill leg pays the pair's fee (M3)");
        assertConserved(src, fill, 0);
        // no crystal source: the store feeds the sink, after crystals ran dry
        List<Sink> snk = List.of(new Sink(3, at("o", 0, DRACONIC), 500, 0, false, 0));
        Plan cover = plan(List.of(), snk, BAL_PRIORITY, 0, List.of(store(0, core, 10_000, 0)), F);
        assertEquals(500, cover.received()[0]);
        assertEquals(500 + feeOf(cover.fromStore(), F.pct(core, snk.get(0).end()), 0, FEE_PERCENT), cover.fromStore());
        Plan both = plan(src, snk, BAL_PRIORITY, 0, List.of(store(0, core, 10_000, 0)), F);
        assertEquals(0, both.fromStore(), "crystal power is used before the store");
    }

    /** M3: a store has a place and a tier. Reach and the cross-dimension rule apply to both legs. */
    @Test
    void storeFollowsReach() {
        List<Sink> snk = List.of(new Sink(3, at("o", 0, WYVERN), 500, 0, false, 0));
        // a Wyvern core 3,000 blocks away is out of reach (2,000), both ways
        Plan far = plan(List.of(), snk, BAL_PRIORITY, 0, List.of(store(0, at("o", 3_000, WYVERN), 10_000, 10_000)), F);
        assertEquals(0, far.totalNet());
        assertEquals(0, far.fromStore());
        List<Source> src = List.of(new Source(1, at("o", 0, WYVERN), 1_000));
        Plan farFill = plan(src, List.of(), BAL_PRIORITY, 0, List.of(store(0, at("o", 3_000, WYVERN), 0, 10_000)), F);
        assertEquals(0, farFill.toStore());
        assertEquals(0, farFill.taken()[0]);
        // within 2,000 it works
        Plan near = plan(List.of(), snk, BAL_PRIORITY, 0, List.of(store(0, at("o", 1_500, WYVERN), 10_000, 0)), F);
        assertEquals(500, near.received()[0]);
        // two stores: only the reachable one gives, the other keeps its power
        Plan two = plan(List.of(), snk, BAL_PRIORITY, 0,
                List.of(store(0, at("o", 3_000, WYVERN), 10_000, 0), store(1, at("o", 100, WYVERN), 10_000, 0)), F);
        assertEquals(500, two.received()[0]);
        assertEquals(0, two.storeOut()[0]);
        assertTrue(two.storeOut()[1] > 500);
        assertTrue(two.moves().stream().allMatch(m -> m.fromStore() == 1));
        // and a source fills only the store it reaches
        Plan fillTwo = plan(src, List.of(), BAL_PRIORITY, 0,
                List.of(store(0, at("o", 3_000, WYVERN), 0, 10_000), store(1, at("o", 100, WYVERN), 0, 10_000)), F);
        assertEquals(0, fillTwo.storeIn()[0]);
        assertTrue(fillTwo.storeIn()[1] > 900);
        assertConserved(src, fillTwo, 0);
    }

    /** M3: a store in another dimension needs a tier (or end) that may cross, like a crystal. */
    @Test
    void storeCrossDimensionRule() {
        List<Sink> wyv = List.of(new Sink(3, at("o", 0, WYVERN), 500, 0, false, 0));
        List<Sink> cha = List.of(new Sink(3, at("o", 0, CHAOTIC), 500, 0, false, 0));
        // Wyvern and Draconic cores stay in their dimension
        assertEquals(0, plan(List.of(), cha, BAL_PRIORITY, 0, List.of(store(0, at("n", 0, DRACONIC), 10_000, 0)), F).totalNet());
        // a Chaotic core crosses, but only to an end that may cross too
        assertEquals(0, plan(List.of(), wyv, BAL_PRIORITY, 0, List.of(store(0, at("n", 0, CHAOTIC), 10_000, 0)), F).totalNet());
        Plan p = plan(List.of(), cha, BAL_PRIORITY, 0, List.of(store(0, at("n", 0, CHAOTIC), 10_000, 0)), F);
        assertEquals(500, p.received()[0]);
        List<Sink> wyvUp = List.of(new Sink(3, up("o", 0, WYVERN), 500, 0, false, 0));
        assertEquals(500, plan(List.of(), wyvUp, BAL_PRIORITY, 0, List.of(store(0, at("n", 0, CHAOTIC), 10_000, 0)), F).totalNet(),
                "the Dimensional upgrade lets the crystal end cross");
        // filling across dimensions follows the same rule
        List<Source> src = List.of(new Source(1, at("o", 0, CHAOTIC), 1_000));
        assertTrue(plan(src, List.of(), BAL_PRIORITY, 0, List.of(store(0, at("n", 0, CHAOTIC), 0, 500)), F).toStore() > 0);
        assertEquals(0, plan(src, List.of(), BAL_PRIORITY, 0, List.of(store(0, at("n", 0, DRACONIC), 0, 500)), F).toStore());
    }

    /** M3: store power pays the pair's fee (distance, cross-dimension, tiers), not a flat base fee. */
    @Test
    void storePaysPairFee() {
        List<Sink> snk = List.of(new Sink(3, at("o", 0, CHAOTIC), 10_000, 0, false, 0));
        End near = at("o", 0, CHAOTIC), far = at("o", 5_000, CHAOTIC), other = at("n", 0, CHAOTIC);
        Plan a = plan(List.of(), snk, BAL_PRIORITY, 0, List.of(store(0, near, 1_000_000, 0)), F);
        Plan b = plan(List.of(), snk, BAL_PRIORITY, 0, List.of(store(0, far, 1_000_000, 0)), F);
        Plan c = plan(List.of(), snk, BAL_PRIORITY, 0, List.of(store(0, other, 1_000_000, 0)), F);
        assertEquals(feeOf(a.fromStore(), F.pct(near, snk.get(0).end()), 0, FEE_PERCENT), a.fees());
        assertEquals(feeOf(c.fromStore(), F.pct(other, snk.get(0).end()), 0, FEE_PERCENT), c.fees());
        assertTrue(a.fees() < b.fees(), "distance costs more");
        assertTrue(b.fees() < c.fees(), "crossing costs the most");
        // a Creative core pays nothing
        assertEquals(0, plan(List.of(), snk, BAL_PRIORITY, 0, List.of(store(0, at("n", 0, CREATIVE), 1_000_000, 0)), F).fees());
        // flat model: the cross amount per move
        Fees flat = fees(flat(), false);
        Plan d = plan(List.of(), snk, BAL_PRIORITY, 0, List.of(store(0, other, 1_000_000, 0)), flat);
        assertEquals(T.flatCross() * d.moves().size(), d.fees());
    }

    /** M3: crystal-to-crystal plans are the same with or without an unreachable store on the channel. */
    @Test
    void storeLeavesCrystalPlansAlone() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 1_000), new Source(2, at("o", 50, DRACONIC), 700));
        List<Sink> snk = List.of(new Sink(3, at("o", 10, DRACONIC), 800, 1, false, 0), new Sink(4, at("o", 20, DRACONIC), 600, 5, false, 0));
        for (int bal = 0; bal < 4; bal++) {
            Plan a = plan(src, snk, bal, 0, List.of(), F);
            Plan b = plan(src, snk, bal, 0, List.of(store(0, at("n", 0, WYVERN), 50_000, 50_000)), F);
            assertEquals(a.moves(), b.moves());
            assertArrayEquals(a.taken(), b.taken());
            assertArrayEquals(a.received(), b.received());
            assertEquals(0, b.fromStore());
            assertEquals(0, b.toStore());
        }
    }

    /** Random channels: nothing is ever made or lost, only fees leave (#25). */
    @Test
    void fuzzConservation() {
        Random r = new Random(42);
        for (int n = 0; n < 2_000; n++) {
            List<Source> src = new ArrayList<>();
            List<Sink> snk = new ArrayList<>();
            int ns = r.nextInt(5), nk = r.nextInt(5);
            String[] dims = {"o", "n", "e"};
            for (int i = 0; i < ns; i++)
                src.add(new Source(i, new End(dims[r.nextInt(3)], r.nextInt(6000), 64, 0, 1 + r.nextInt(4), r.nextBoolean()), r.nextInt(2_000_000)));
            for (int i = 0; i < nk; i++)
                snk.add(new Sink(r.nextInt(8), new End(dims[r.nextInt(3)], r.nextInt(6000), 64, 0, 1 + r.nextInt(4), r.nextBoolean()), r.nextInt(2_000_000),
                        r.nextInt(5), r.nextInt(4) == 0, r.nextDouble()));
            List<Store> stores = new ArrayList<>();
            long store = 0;
            int nst = r.nextInt(3);
            for (int k = 0; k < nst; k++) {
                long have = r.nextBoolean() ? r.nextInt(5_000_000) : 0, room = r.nextBoolean() ? r.nextInt(5_000_000) : 0;
                stores.add(new Store(k, new End(dims[r.nextInt(3)], r.nextInt(6000), 64, 0, 1 + r.nextInt(4), false), have, room));
                store += have;
            }
            Tuning t = r.nextBoolean() ? T : flat();
            Plan p = plan(src, snk, r.nextInt(4), r.nextInt(10), stores, fees(t, r.nextBoolean()));
            assertConserved(src, p, store);
            for (int i = 0; i < snk.size(); i++) assertTrue(p.received()[i] <= snk.get(i).want(), "never more than wanted");
            for (int k = 0; k < nst; k++) {
                assertTrue(p.storeIn()[k] <= stores.get(k).room(), "never more than a store holds");
                assertTrue(p.storeOut()[k] <= stores.get(k).have(), "never more than a store has");
            }
            for (Move m : p.moves()) {
                End from = m.source() >= 0 ? src.get(m.source()).end() : stores.get(m.fromStore()).end();
                End to = m.sink() >= 0 ? snk.get(m.sink()).end() : stores.get(m.toStore()).end();
                assertTrue(reaches(t, from, to), "every move is within reach (M3)");
            }
            // a short delivery: everything not delivered comes back
            long[] acc = new long[snk.size()];
            for (int i = 0; i < acc.length; i++) acc[i] = r.nextInt(3) == 0 ? p.received()[i] / 2 : p.received()[i];
            long[] sacc = new long[nst];
            for (int k = 0; k < nst; k++) sacc[k] = r.nextInt(3) == 0 ? p.storeIn()[k] / 3 : p.storeIn()[k];
            Refund f = refund(p, src.size(), acc, sacc);
            long back = java.util.Arrays.stream(f.toSource()).sum() + f.toStore();
            long accepted = java.util.Arrays.stream(acc).sum() + java.util.Arrays.stream(sacc).sum();
            long gross = p.moves().stream().mapToLong(Move::gross).sum();
            assertEquals(gross, accepted + f.feeKept() + back, "refund conserves");
            for (int i = 0; i < src.size(); i++) assertTrue(f.toSource()[i] <= p.taken()[i], "refund fits where it came from");
            for (int k = 0; k < nst; k++) assertTrue(f.toStores()[k] <= p.storeOut()[k], "a store gets back only what it gave");
        }
    }

    /** #25: a receiver unloads (or is broken) mid-transfer and takes nothing: every OP goes back, no fee is kept. */
    @Test
    void unloadedReceiverLosesNothing() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 5_000), new Source(2, at("o", 900, DRACONIC), 7_000));
        List<Sink> snk = List.of(new Sink(3, at("o", 50, DRACONIC), 9_000, 0, false, 0));
        Plan p = plan(src, snk, BAL_PRIORITY, 0, List.of(new Store(0, at("o", 20, DRACONIC), 3_000, 0)), F);
        Refund f = refund(p, src.size(), new long[]{0});
        assertEquals(0, f.feeKept());
        assertEquals(p.taken()[0], f.toSource()[0]);
        assertEquals(p.taken()[1], f.toSource()[1]);
        assertEquals(p.fromStore(), f.toStore());
    }

    @Test
    void voidCapAndUnlimited() {
        assertEquals(1_000, voidBuffer(1_000));
        assertEquals(VOID_UNLIMITED, voidBuffer(0));
        assertEquals(400, voidAccept(1_000, 600, 900), "only the rest of the cap this tick");
        assertEquals(0, voidAccept(1_000, 1_000, 5), "cap reached");
        assertEquals(0, voidAccept(1_000, 1_500, 5), "never negative");
        assertEquals(5_000_000_000L, voidAccept(0, 123, 5_000_000_000L), "unlimited takes everything");
        assertEquals(0, voidAccept(0, 0, -3));
        // a tick: several offers never exceed the cap
        long cap = 10_000, taken = 0;
        for (long offer : new long[]{4_000, 4_000, 4_000, 4_000}) taken += voidAccept(cap, taken, offer);
        assertEquals(cap, taken);
        assertEquals(0, voidComparator(0, 1_000));
        assertEquals(15, voidComparator(1_000, 1_000));
        assertEquals(1, voidComparator(1, 0));
        assertEquals(15, voidComparator(1_000_000_000, 0));
        assertEquals(Long.MAX_VALUE, addCapped(Long.MAX_VALUE - 5, 10), "total never wraps");
        assertEquals(15, addCapped(5, 10));
    }

    /** #302: the capacity a void shows DE makes DE's pass send exactly the asked amount. */
    @Test
    void deCapacityGivesExactAmount() {
        assertEquals(1, deCapacityFor(0), "closed: shown as a full 1 OP buffer");
        assertEquals(1, deCapacityFor(-5));
        Random r = new Random(302);
        for (int i = 0; i < 20_000; i++) {
            long x = i < 1_000 ? i + 1 : 1 + (long) (r.nextDouble() * (Integer.MAX_VALUE - 2L));
            assertEquals(x, deSends(deCapacityFor(x)), "x " + x);
        }
        assertEquals(Integer.MAX_VALUE - 1L, deSends(deCapacityFor(Long.MAX_VALUE / 4)), "stops at DE's int");
    }

    /** #302: equal shares in link order; the last void takes the rest, so the total is all the sender has. */
    @Test
    void voidSharesAddUp() {
        assertEquals(0, voidShare(0, 4));
        assertEquals(25, voidShare(100, 4));
        assertEquals(26, voidShare(101, 4), "rounded up");
        assertEquals(100, voidShare(100, 1), "the last takes the rest");
        assertEquals(100, voidShare(100, 0));
        // a relay pass over 4 voids, as DE runs it: each takes its share of what is left
        for (long have : new long[]{12_000_000, 7, 1, 16_000_003}) {
            long left = have;
            long[] got = new long[4];
            for (int k = 0; k < 4; k++) {
                long s = Math.min(left, deSends(deCapacityFor(voidShare(left, 4 - k))));
                got[k] = s;
                left -= s;
            }
            assertEquals(0, left, "all of " + have + " eaten");
            for (long g : got) assertTrue(g >= have / 4 - 1 && g <= have / 4 + 1 || have < 4, "even: " + java.util.Arrays.toString(got));
        }
    }

    /** The void's typed limit uses the shared number input (#88, #128); "0", "unlimited" and "max" mean no limit. */
    @Test
    void voidTypedValues() {
        assertEquals(2_500, typedCap("2500"));
        assertEquals(10_000, typedCap("10k"));
        assertEquals(2_500_000, typedCap("2.5M"));
        assertEquals(1_000_000_000, typedCap(" 1 G "));
        assertEquals(1_000, typedCap("1,000"));
        assertEquals(0, typedCap("unlimited"));
        assertEquals(0, typedCap("Unlimited"), "the box shows Unlimited: typing it back changes nothing");
        assertEquals(0, typedCap("∞"));
        assertEquals(0, typedCap("max"));
        assertEquals(0, typedCap("0"));
        assertEquals(0, typedCap("99999999t"), "beyond the unlimited size is unlimited");
        assertEquals(-1, typedCap("lots"));
        assertEquals(-1, typedCap("-5"));
        assertEquals(-1, typedCap(""));
        assertEquals(1_000, VOID_INPUT.step(false, false), "steps of 1k OP/t");
        assertEquals(8, VOID_PRESETS.length);
        assertEquals(0, VOID_PRESETS[7], "last preset is unlimited");
    }

    private static long typedCap(String text) {
        return voidCapOf(VOID_INPUT.typed(text));
    }

    /** #128: an old Creative Rift Void Crystal (no switch saved, the void's totals there) loads in Void mode; a new save says it. */
    @Test
    void creativeSourceVoidSwitch() {
        assertTrue(loadsAsVoid(false, false, true), "old void: no switch, totals saved -> Void");
        assertFalse(loadsAsVoid(false, false, false), "old Creative Rift Crystal: no switch, no totals -> Source");
        assertTrue(loadsAsVoid(true, true, false), "saved Void");
        assertFalse(loadsAsVoid(true, false, true), "saved Source wins over leftover totals");
        assertEquals(MODE_OUT, switchMode(true), "Void takes from its channel");
        assertEquals(MODE_IN, switchMode(false), "Source fills its channel");
        int[] none = {0, FACE_PUSH, 0, 0, 0, 0};
        voidSides(none);
        assertArrayEquals(new int[]{FACE_PULL, FACE_PULL, FACE_PULL, FACE_PULL, FACE_PULL, FACE_PULL}, none, "no pull side: every side pulls");
        int[] some = {FACE_PULL, FACE_PUSH, 0, 0, 0, 0};
        voidSides(some);
        assertArrayEquals(new int[]{FACE_PULL, FACE_PUSH, 0, 0, 0, 0}, some, "sides the player set stay");
    }

    private static Tuning flat() {
        Tuning d = T;
        return new Tuning(d.rate(), d.range(), d.crossDim(), d.bufferTicks(), FEE_FLAT, d.feeBasePct(), d.feePerKPct(), d.feeMaxSamePct(), d.feeCrossPct(),
                d.upgradeFeeMult(), d.flatSame(), d.flatCross(), d.tierFeeMult(), d.purposeMult(), d.surgeMult(), d.surgeSeconds(),
                d.surgeCooldown(), d.surgeFeePct(), d.chunkLoading(), d.chunkLoadCost(), d.perPlayer(), d.perTeam(), d.workLimit(), d.idleTicks(),
                d.alarmDefaultPct());
    }

    private static void assertConserved(List<Source> src, Plan p, long store) {
        long taken = p.totalTaken();
        long gross = p.moves().stream().mapToLong(Move::gross).sum();
        long net = p.moves().stream().mapToLong(Move::net).sum();
        assertEquals(taken + p.fromStore(), gross, "taken + store out == sent");
        assertEquals(net, p.totalNet() + p.toStore(), "net == received + store in");
        for (Move m : p.moves()) assertEquals(m.gross(), m.fee() + m.net());
        assertEquals(gross, net + p.fees());
        for (int i = 0; i < src.size(); i++) assertTrue(p.taken()[i] <= src.get(i).available(), "never more than a source has");
        assertTrue(p.fromStore() <= store);
    }

    // ------------------------------------------------------------------ the rest

    @Test
    void sendReceiveSettlesAtHalf() {
        assertEquals(30, bothAvailable(80, 100));
        assertEquals(0, bothWant(80, 100));
        assertEquals(20, bothWant(30, 100));
        assertEquals(0, bothAvailable(30, 100));
    }

    @Test
    void rateAndSurge() {
        assertEquals(256_000, effectiveRate(T, WYVERN, 0, false));
        assertEquals(1_000, effectiveRate(T, WYVERN, 1_000, false));
        assertEquals(256_000, effectiveRate(T, WYVERN, 9_000_000, false), "never above the cap");
        assertEquals(512_000, effectiveRate(T, WYVERN, 0, true));
        int[] s = {3, 5};
        assertTrue(!canSurge(s[0], s[1]));
        s = surgeTick(s[0], s[1]);
        s = surgeTick(s[0], s[1]);
        s = surgeTick(s[0], s[1]);
        assertArrayEquals(new int[]{0, 5}, s, "boost ends, cooldown starts");
        for (int i = 0; i < 5; i++) s = surgeTick(s[0], s[1]);
        assertTrue(canSurge(s[0], s[1]));
    }

    /** #153: the last second of a surge still reads as surging (seconds round up). */
    @Test
    void surgeSecondsRoundUp() {
        assertEquals(0, secondsLeft(0));
        assertEquals(0, secondsLeft(-3));
        assertEquals(1, secondsLeft(1), "the last tick still shows 1s");
        assertEquals(1, secondsLeft(19));
        assertEquals(1, secondsLeft(20));
        assertEquals(2, secondsLeft(21));
        assertEquals(30, secondsLeft(600), "a fresh 30 s surge reads 30");
    }

    @Test
    void rolesAndVisibility() {
        assertEquals(Role.OWNER, roleOf(true, false, false, null, VIS_PRIVATE, false));
        assertEquals(Role.NONE, roleOf(false, false, false, null, VIS_PRIVATE, true), "private: owner + allow list only");
        assertEquals(Role.MEMBER, roleOf(false, false, false, Role.MEMBER, VIS_PRIVATE, false), "allow list");
        assertEquals(Role.MEMBER, roleOf(false, false, false, null, VIS_TEAM, true));
        assertEquals(Role.NONE, roleOf(false, false, false, null, VIS_TEAM, false));
        assertEquals(Role.MEMBER, roleOf(false, false, false, null, VIS_PUBLIC, false), "public: anyone joins");
        assertEquals(Role.NONE, roleOf(false, false, false, Role.NONE, VIS_PUBLIC, false), "blocked, even on a public channel");
        assertEquals(Role.MANAGER, roleOf(false, true, true, Role.MANAGER, VIS_PRIVATE, true));
        assertEquals(Role.MEMBER, roleOf(false, true, true, null, VIS_PRIVATE, true), "team channel: team members");
        assertEquals(Role.NONE, roleOf(false, true, true, Role.NONE, VIS_PRIVATE, true), "blocked team member");
        // #26: left the team -> no access, nothing else changes
        assertEquals(Role.NONE, roleOf(false, false, true, null, VIS_PRIVATE, false));
        assertTrue(Role.MANAGER.manage && !Role.MEMBER.manage && Role.MEMBER.send && Role.MEMBER.receive && !Role.NONE.view);
        assertEquals(4, Role.values().length, "Owner, Manager, Member (+ None)");
        // roles are saved by name
        assertEquals(Role.NONE, Role.saved("none"), "saved by name");
        assertEquals(Role.MANAGER, Role.saved("manager"));
        assertEquals(Role.MEMBER, Role.saved("?"), "unknown reads as Member");
    }

    @Test
    void redstoneComparatorCore() {
        assertTrue(redstoneAllows(RS_IGNORE, false));
        assertTrue(redstoneAllows(RS_HIGH, true) && !redstoneAllows(RS_HIGH, false));
        assertTrue(redstoneAllows(RS_LOW, false) && !redstoneAllows(RS_LOW, true));
        assertEquals(0, comparator(0, 100));
        assertEquals(1, comparator(1, 100));
        assertEquals(15, comparator(100, 100));
    }

    @Test
    void savedDataVersions() {
        assertArrayEquals(new int[]{1, 2, 3}, migrationSteps(0), "unversioned data runs every step");
        assertArrayEquals(new int[]{2, 3}, migrationSteps(1), "#93: saves from before the log removal run step 2");
        assertArrayEquals(new int[]{3}, migrationSteps(2), "#95: saves from before the chat alert removal run step 3");
        assertArrayEquals(new int[0], migrationSteps(DATA_VERSION));
        assertArrayEquals(new int[0], migrationSteps(DATA_VERSION + 5), "newer save: read as-is");
    }

    @Test
    void textHelpers() {
        assertEquals("Channel", cleanName("  "));
        assertEquals("Base", cleanName("Base §"), "section signs are dropped");
        assertEquals(32, cleanName("x".repeat(80)).length());
    }

    @Test
    void historyShifts() {
        long[] h = new long[3];
        h = pushSample(h, 1);
        h = pushSample(h, 2);
        assertArrayEquals(new long[]{0, 1, 2}, h);
    }

    // ------------------------------------------------------------------ M4: claim check

    /** The tile's timer: phase 0..19 from the position, second() when it wraps; the claim counter starts at 0 on load. */
    @Test
    void everyPhaseChecksClaimsTwentyTimesPerHundredSeconds() {
        for (int phase = 0; phase < 20; phase++) {
            int timer = phase, counter = 0, checks = 0, firstCheckTick = -1;
            for (int tick = 0; tick < 2_000; tick++) {
                if (++timer >= 20) {
                    timer = 0;
                    if (RiftLogic.claimCheckDue(counter++)) {
                        checks++;
                        if (firstCheckTick < 0) firstCheckTick = tick;
                    }
                }
            }
            assertEquals(20, checks, "phase " + phase);
            assertTrue(firstCheckTick < 20, "phase " + phase + " checks on its first second");
        }
    }

    @Test
    void firstSecondAfterLoadAlwaysChecks() {
        assertTrue(RiftLogic.claimCheckDue(0));
        for (int c = 1; c < RiftLogic.CLAIM_CHECK_SECONDS; c++) assertFalse(RiftLogic.claimCheckDue(c));
        assertTrue(RiftLogic.claimCheckDue(RiftLogic.CLAIM_CHECK_SECONDS));
        assertTrue(RiftLogic.claimCheckDue(Integer.MIN_VALUE + 3)); // wrapped counter stays sane
    }

    @Test
    void chunkLoadNeedsABufferThatPays() { // audit L20
        Tuning t = Tuning.DEFAULT;
        long cost = t.chunkLoadCost(); // 5,000 OP/t = 100,000 a second
        assertFalse(canChunkLoad(DRAKE, t.buffer(DRAKE), cost)); // 8,192 < 100,000
        assertTrue(canChunkLoad(WYVERN, t.buffer(WYVERN), cost));
        assertTrue(canChunkLoad(CREATIVE, 0, cost));
        assertTrue(canChunkLoad(DRAKE, 100_000, cost));
        assertFalse(canChunkLoad(DRAKE, 99_999, cost));
        assertTrue(canChunkLoad(DRAKE, 0, 0)); // free in the config
    }

    @Test
    void belowPctMatchesTheOldSumAndDoesNotOverflow() { // audit L24
        Random r = new Random(7);
        for (int i = 0; i < 20_000; i++) {
            long cap = r.nextInt(1_000_000) + 1, have = r.nextInt(1_100_000) - 50_000;
            int pct = r.nextInt(101);
            assertEquals(pct > 0 && have * 100 < cap * pct, belowPct(have, cap, pct), have + "/" + cap + " " + pct + "%");
        }
        long big = Long.MAX_VALUE / 2; // have * 100 overflowed here
        assertFalse(belowPct(big, big, 50));
        assertTrue(belowPct(big / 4, big, 50));
        assertFalse(belowPct(Long.MAX_VALUE, Long.MAX_VALUE, 99));
        assertTrue(belowPct(Long.MAX_VALUE - 1, Long.MAX_VALUE, 100));
        assertFalse(belowPct(0, 0, 50));
        assertFalse(belowPct(0, 100, 0));
    }

    @Test
    void rolesAreCapped() { // audit L27
        assertTrue(roomForRole(false, 0));
        assertTrue(roomForRole(false, MAX_ROLES - 1));
        assertFalse(roomForRole(false, MAX_ROLES));
        assertTrue(roomForRole(true, MAX_ROLES)); // a listed player may still change role
        assertEquals(256, MAX_ROLES);
    }

    @Test
    void cleanNameWithOwnEmpty() { // audit L24: the charger name
        assertEquals("", cleanName("\u00a7\u0001 \u00a7", "")); // section signs and control characters go
        assertEquals("cBase", cleanName("\u00a7cBase", "")); // the code letter stays, without its sign it formats nothing
        assertEquals("", cleanName(null, ""));
        assertEquals("Channel", cleanName("  "));
    }

    // ------------------------------------------------------------------ #90: wireless redstone removed

    /** Old saves: Off, Send and Give all load as Off (the setting is gone); only an old Give must tell its neighbours. */
    @Test
    void oldWirelessLoadsAsOff() {
        assertEquals("wr", OLD_WIRELESS_KEY, "the key old crystals and items were saved with");
        assertFalse(oldWirelessGave(OLD_WIRELESS_OFF));
        assertFalse(oldWirelessGave(OLD_WIRELESS_SEND), "a Send crystal gave no redstone");
        assertTrue(oldWirelessGave(OLD_WIRELESS_GIVE), "a Give crystal powered its neighbours");
        assertFalse(oldWirelessGave(9), "a broken value is just Off");
        assertFalse(oldWirelessGave(-1));
    }
}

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
        Plan p = plan(src, snk, BAL_PRIORITY, 0, 0, 0, F, 2.0);
        assertEquals(800, p.received()[1], "priority 5 filled");
        assertTrue(p.received()[0] > 0 && p.received()[0] < 800, "priority 1 gets what is left");
        assertEquals(1_000, p.totalTaken(), "the source is used up");
        assertConserved(src, p, 0);
    }

    @Test
    void overflowOnlyGetsLeftovers() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 1_000));
        List<Sink> snk = List.of(new Sink(2, at("o", 0, DRACONIC), 500, 0, true, 0), new Sink(3, at("o", 0, DRACONIC), 500, 0, false, 0));
        Plan p = plan(src, snk, BAL_PRIORITY, 0, 0, 0, F, 2.0);
        assertEquals(500, p.received()[1]);
        assertTrue(p.received()[0] > 0 && p.received()[0] < 500, "overflow gets the rest");
        assertConserved(src, p, 0);
    }

    @Test
    void evenSplitsAndLowestFirst() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 1_020));
        List<Sink> snk = List.of(new Sink(2, at("o", 0, DRACONIC), 10_000, 0, false, 0.9), new Sink(3, at("o", 0, DRACONIC), 10_000, 0, false, 0.1));
        Plan even = plan(src, snk, BAL_EVEN, 0, 0, 0, F, 2.0);
        assertTrue(Math.abs(even.received()[0] - even.received()[1]) <= 30, "even: " + even.received()[0] + " / " + even.received()[1]);
        Plan low = plan(src, snk, BAL_LOWEST, 0, 0, 0, F, 2.0);
        assertEquals(0, low.received()[0]);
        assertTrue(low.received()[1] > 900, "lowest % first");
        assertConserved(src, even, 0);
        assertConserved(src, low, 0);
    }

    @Test
    void roundRobinRotates() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 110));
        List<Sink> snk = List.of(new Sink(2, at("o", 0, DRACONIC), 100, 0, false, 0), new Sink(3, at("o", 0, DRACONIC), 100, 0, false, 0));
        assertEquals(100, plan(src, snk, BAL_RR, 0, 0, 0, F, 2.0).received()[0]);
        assertEquals(100, plan(src, snk, BAL_RR, 1, 0, 0, F, 2.0).received()[1]);
    }

    @Test
    void neverSendsToItselfAndRespectsReach() {
        List<Source> src = List.of(new Source(7, at("o", 0, WYVERN), 1_000));
        List<Sink> self = List.of(new Sink(7, at("o", 0, WYVERN), 1_000, 0, false, 0));
        assertEquals(0, plan(src, self, BAL_PRIORITY, 0, 0, 0, F, 2.0).totalNet());
        List<Sink> far = List.of(new Sink(8, at("o", 9_000, WYVERN), 1_000, 0, false, 0));
        assertEquals(0, plan(src, far, BAL_PRIORITY, 0, 0, 0, F, 2.0).totalNet());
    }

    @Test
    void inputsDrainEvenly() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 1_000), new Source(2, at("o", 0, DRACONIC), 1_000));
        List<Sink> snk = List.of(new Sink(3, at("o", 0, DRACONIC), 1_000, 0, false, 0));
        Plan p = plan(src, snk, BAL_PRIORITY, 0, 0, 0, F, 2.0);
        assertTrue(Math.abs(p.taken()[0] - p.taken()[1]) <= 20, p.taken()[0] + " vs " + p.taken()[1]);
        assertConserved(src, p, 0);
    }

    @Test
    void storeFillsFromSurplusAndCoversShortfall() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 1_000));
        Plan fill = plan(src, List.of(), BAL_PRIORITY, 0, 0, 600, F, 2.0);
        assertEquals(600, fill.toStore());
        assertEquals(600, fill.taken()[0]);
        // no crystal source: the store feeds the sink, after crystals ran dry
        List<Sink> snk = List.of(new Sink(3, at("o", 0, DRACONIC), 500, 0, false, 0));
        Plan cover = plan(List.of(), snk, BAL_PRIORITY, 0, 10_000, 0, F, 2.0);
        assertEquals(500, cover.received()[0]);
        assertEquals(500 + feeOf(cover.fromStore(), 2.0, 0, FEE_PERCENT), cover.fromStore());
        Plan both = plan(src, snk, BAL_PRIORITY, 0, 10_000, 0, F, 2.0);
        assertEquals(0, both.fromStore(), "crystal power is used before the store");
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
            long store = r.nextBoolean() ? r.nextInt(5_000_000) : 0, room = r.nextBoolean() ? r.nextInt(5_000_000) : 0;
            Tuning t = r.nextBoolean() ? T : flat();
            Plan p = plan(src, snk, r.nextInt(4), r.nextInt(10), store, room, fees(t, r.nextBoolean()), 2.0);
            assertConserved(src, p, store);
            for (int i = 0; i < snk.size(); i++) assertTrue(p.received()[i] <= snk.get(i).want(), "never more than wanted");
            assertTrue(p.toStore() <= room);
            // a short delivery: everything not delivered comes back
            long[] acc = new long[snk.size()];
            for (int i = 0; i < acc.length; i++) acc[i] = r.nextInt(3) == 0 ? p.received()[i] / 2 : p.received()[i];
            Refund f = refund(p, src.size(), acc);
            long back = java.util.Arrays.stream(f.toSource()).sum() + f.toStore();
            long accepted = java.util.Arrays.stream(acc).sum();
            long gross = p.moves().stream().mapToLong(Move::gross).sum();
            assertEquals(gross, accepted + f.feeKept() + back, "refund conserves");
            for (int i = 0; i < src.size(); i++) assertTrue(f.toSource()[i] <= p.taken()[i], "refund fits where it came from");
        }
    }

    /** #25: a receiver unloads (or is broken) mid-transfer and takes nothing: every OP goes back, no fee is kept. */
    @Test
    void unloadedReceiverLosesNothing() {
        List<Source> src = List.of(new Source(1, at("o", 0, DRACONIC), 5_000), new Source(2, at("o", 900, DRACONIC), 7_000));
        List<Sink> snk = List.of(new Sink(3, at("o", 50, DRACONIC), 9_000, 0, false, 0));
        Plan p = plan(src, snk, BAL_PRIORITY, 0, 3_000, 0, F, 2.0);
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

    @Test
    void voidTypedValues() {
        assertEquals(2_500, parseOp("2500"));
        assertEquals(10_000, parseOp("10k"));
        assertEquals(2_500_000, parseOp("2.5M"));
        assertEquals(1_000_000_000, parseOp(" 1 G "));
        assertEquals(1_000, parseOp("1,000 OP/t"));
        assertEquals(0, parseOp("unlimited"));
        assertEquals(0, parseOp("0"));
        assertEquals(0, parseOp("99999999t"), "beyond the unlimited size is unlimited");
        assertEquals(-1, parseOp("lots"));
        assertEquals(-1, parseOp("-5"));
        assertEquals(-1, parseOp(""));
        assertEquals(8, VOID_PRESETS.length);
        assertEquals(0, VOID_PRESETS[7], "last preset is unlimited");
    }

    private static Tuning flat() {
        Tuning d = T;
        return new Tuning(d.rate(), d.range(), d.crossDim(), d.bufferTicks(), FEE_FLAT, d.feeBasePct(), d.feePerKPct(), d.feeMaxSamePct(), d.feeCrossPct(),
                d.upgradeFeeMult(), d.flatSame(), d.flatCross(), d.tierFeeMult(), d.purposeMult(), d.surgeMult(), d.surgeSeconds(),
                d.surgeCooldown(), d.surgeFeePct(), d.chunkLoading(), d.chunkLoadCost(), d.perPlayer(), d.perTeam(), d.workLimit(), d.idleTicks(),
                d.logSize(), d.alarmDefaultPct());
    }

    private static void assertConserved(List<Source> src, Plan p, long store) {
        long taken = p.totalTaken();
        long gross = p.moves().stream().mapToLong(Move::gross).sum();
        assertEquals(taken + p.fromStore(), gross + p.toStore(), "taken + store out == sent + store in");
        for (Move m : p.moves()) assertEquals(m.gross(), m.fee() + m.net());
        assertEquals(gross, p.totalNet() + p.fees());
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
        assertTrue(coreMayGive(50, 60, 100) && !coreMayGive(50, 50, 100));
        assertTrue(coreMayTake(30, 20, 100) && !coreMayTake(30, 40, 100) && coreMayTake(100, 100, 100));
    }

    @Test
    void savedDataVersions() {
        assertArrayEquals(new int[]{1}, migrationSteps(0), "unversioned data runs every step");
        assertArrayEquals(new int[0], migrationSteps(DATA_VERSION));
        assertArrayEquals(new int[0], migrationSteps(DATA_VERSION + 5), "newer save: read as-is");
    }

    @Test
    void textHelpers() {
        assertEquals("256k", shortNumber(256_000));
        assertEquals("8.00M", shortNumber(8_000_000));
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
}

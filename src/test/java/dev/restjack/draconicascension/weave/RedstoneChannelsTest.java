package dev.restjack.draconicascension.weave;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #80: the redstone card's rules without a game (strongest wins, Invert, threshold, toggle, pulse, delay, clock guard). */
class RedstoneChannelsTest {
    private static final RedstoneChannels.Out PLAIN = new RedstoneChannels.Out(false, 0, false, 0, 0);

    private static int feed(RedstoneChannels.Out s, RedstoneChannels.State st, int strength, long now) {
        RedstoneChannels.feed(s, st, strength, now, 0);
        return st.output;
    }

    @Test
    void strongestWinsAndInInverts() {
        int[] ch = new int[16];
        RedstoneChannels.offer(ch, 14, 5);
        RedstoneChannels.offer(ch, 14, 12);
        RedstoneChannels.offer(ch, 14, 7);
        RedstoneChannels.offer(ch, 99, 15); // no such colour: ignored
        assertEquals(12, ch[14]);
        assertEquals(0, ch[0]);
        assertEquals(15, RedstoneChannels.in(0, true));
        assertEquals(3, RedstoneChannels.in(12, true));
        assertEquals(15, RedstoneChannels.in(99, false));
    }

    @Test
    void plainFollowsInvertAndThreshold() {
        var st = new RedstoneChannels.State();
        assertEquals(9, feed(PLAIN, st, 9, 0));
        assertEquals(0, feed(PLAIN, st, 0, 1));
        var inv = new RedstoneChannels.Out(true, 0, false, 0, 0);
        assertEquals(15, feed(inv, new RedstoneChannels.State(), 0, 0));
        var th = new RedstoneChannels.Out(false, 8, false, 0, 0);
        var s2 = new RedstoneChannels.State();
        assertEquals(0, feed(th, s2, 7, 0));
        assertEquals(15, feed(th, s2, 8, 1));
        assertEquals(15, feed(th, s2, 15, 2));
    }

    @Test
    void toggleFlipsOnRisingEdges() {
        var s = new RedstoneChannels.Out(false, 0, true, 0, 0);
        var st = new RedstoneChannels.State();
        assertEquals(0, feed(s, st, 0, 0));
        assertEquals(15, feed(s, st, 10, 1));
        assertEquals(15, feed(s, st, 15, 2), "stronger, still on: no edge");
        assertEquals(15, feed(s, st, 0, 3), "falling edge keeps it");
        assertEquals(0, feed(s, st, 4, 4), "next rising edge flips back");
    }

    @Test
    void delayWaitsAndPulseEnds() {
        var d = new RedstoneChannels.Out(false, 0, false, 0, 4);
        var st = new RedstoneChannels.State();
        assertEquals(0, feed(d, st, 15, 10));
        assertEquals(14, st.nextWake());
        assertFalse(RedstoneChannels.tick(d, st, 13));
        assertTrue(RedstoneChannels.tick(d, st, 14));
        assertEquals(15, st.output);

        var p = new RedstoneChannels.Out(false, 0, false, 5, 0);
        var ps = new RedstoneChannels.State();
        assertEquals(0, feed(p, ps, 0, 0), "first reading starts no pulse");
        assertEquals(15, feed(p, ps, 15, 1));
        assertEquals(6, ps.nextWake());
        assertTrue(RedstoneChannels.tick(p, ps, 6));
        assertEquals(0, ps.output, "pulse over though the signal stays");
        assertEquals(15, feed(p, ps, 0, 20), "turning off pulses too");
        assertEquals(-1, new RedstoneChannels.State().nextWake());
    }

    @Test
    void clockGuardHoldsFastChanges() {
        var st = new RedstoneChannels.State();
        int limit = 4;
        for (int i = 0; i < 4; i++) RedstoneChannels.feed(PLAIN, st, i % 2 == 0 ? 15 : 0, 100 + i, limit);
        assertEquals(0, st.output);
        assertFalse(st.held);
        RedstoneChannels.feed(PLAIN, st, 15, 104, limit);
        assertTrue(st.held, "5th change in a second is held");
        assertEquals(0, st.output);
        assertEquals(120, st.nextWake());
        RedstoneChannels.tick(PLAIN, st, 120);
        assertFalse(st.held);
        assertEquals(15, feed(PLAIN, st, 15, 120), "next second lets it through");
    }

    @Test
    void settingsAreClamped() {
        var s = new RedstoneChannels.Out(false, 99, false, -3, 1000);
        assertEquals(15, s.threshold());
        assertEquals(0, s.pulse());
        assertEquals(RedstoneChannels.MAX_DELAY, s.delay());
    }

    @Test
    void tiersAllowColoursInOrder() {
        var u = WeaveLogic.DEFAULT;
        assertTrue(WeaveLogic.colourAllowed(u, WeaveLogic.DRAKE, 14), "red on Drake");
        assertFalse(WeaveLogic.colourAllowed(u, WeaveLogic.DRAKE, 0), "white needs Wyvern");
        assertTrue(WeaveLogic.colourAllowed(u, WeaveLogic.WYVERN, 0));
        assertEquals(11, WeaveLogic.nextColour(u, WeaveLogic.DRAKE, 14, 1));
        assertEquals(4, WeaveLogic.nextColour(u, WeaveLogic.DRAKE, 14, -1), "wraps within the tier");
        assertEquals(4, WeaveLogic.nextColour(u, WeaveLogic.DRAKE, 0, 0), "a colour above the tier falls back to the tier's last");
        assertTrue(WeaveLogic.linkInRange(u, WeaveLogic.CHAOTIC, WeaveLogic.DRAKE, 16 * 16));
        assertFalse(WeaveLogic.linkInRange(u, WeaveLogic.CHAOTIC, WeaveLogic.DRAKE, 17 * 17), "the shorter range counts");
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int d : WeaveLogic.ORDER) assertTrue(seen.add(d));
        assertEquals(16, seen.size());
    }

    /** #187: an Out's power level gives that level while on; Same (0) passes the strength. */
    @Test
    void powerLevel() {
        var p8 = new RedstoneChannels.Out(false, 0, false, 0, 0, 8);
        var st = new RedstoneChannels.State();
        assertEquals(8, feed(p8, st, 15, 0));
        assertEquals(8, feed(p8, st, 3, 1));
        assertEquals(0, feed(p8, st, 0, 2));
        assertEquals(8, feed(new RedstoneChannels.Out(true, 0, false, 0, 0, 8), new RedstoneChannels.State(), 0, 0), "Invert, then the level");
        var tog = new RedstoneChannels.Out(false, 0, true, 0, 0, 5);
        var s2 = new RedstoneChannels.State();
        assertEquals(5, feed(tog, s2, 15, 0), "toggle on at the level");
        assertEquals(15, new RedstoneChannels.Out(false, 0, false, 0, 0, 99).power(), "clamped to 15");
        assertEquals(0, new RedstoneChannels.Out(false, 0, false, 0, 0, -3).power());
        assertEquals(15, PLAIN.onLevel());
    }
}

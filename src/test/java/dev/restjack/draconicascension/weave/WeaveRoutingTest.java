package dev.restjack.draconicascension.weave;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** #69: the order an In card tries its ends, and Stock room; #305: how a move is shared between them. */
class WeaveRoutingTest {
    record End(String name, int prio, double dist) {}

    private static List<String> order(List<End> ends, boolean rr, int turn) {
        return WeaveLogic.order(ends, End::prio, End::dist, rr, turn).stream().map(End::name).toList();
    }

    @Test
    void priorityThenNearest() {
        var ends = List.of(new End("far", 0, 100), new End("near", 0, 4), new End("high", 5, 900), new End("low", -2, 1));
        assertEquals(List.of("high", "near", "far", "low"), order(ends, false, 0));
    }

    @Test
    void roundRobinTurnsWithinOnePriority() {
        var ends = List.of(new End("a", 0, 1), new End("b", 0, 2), new End("c", 0, 3), new End("top", 1, 50));
        assertEquals(List.of("top", "a", "b", "c"), order(ends, true, 0));
        assertEquals(List.of("top", "b", "c", "a"), order(ends, true, 1));
        assertEquals(List.of("top", "c", "a", "b"), order(ends, true, 5));
    }

    /** #305: what each end got from one move of {@code budget}; {@code room} is how much each end still takes. */
    private static long[] spread(List<End> ends, long[] room, long budget, boolean rr, int turn) {
        List<End> order = WeaveLogic.order(ends, End::prio, End::dist, rr, turn);
        long[] got = new long[ends.size()];
        long moved = WeaveLogic.spread(order, End::prio, budget, rr, (e, offer) -> {
            int i = ends.indexOf(e);
            long n = Math.min(offer, room[i] - got[i]);
            got[i] += n;
            return n;
        });
        assertEquals(java.util.Arrays.stream(got).sum(), moved, "spread returns what went");
        return got;
    }

    private static final long NEVER_FULL = Long.MAX_VALUE / 4;

    @Test
    void neverFullNearestNoLongerTakesItAll() {
        var ends = List.of(new End("void", 0, 1), new End("a", 0, 4), new End("b", 0, 9), new End("c", 0, 16));
        long[] got = spread(ends, new long[]{NEVER_FULL, 1000, 1000, 1000}, 20_000, false, 0);
        // 5,000 each; the cores take only 1,000, so the 12,000 left goes to the nearest end that still takes: the void
        assertArrayEquals(new long[]{17_000, 1000, 1000, 1000}, got);
        assertEquals(20_000, java.util.Arrays.stream(got).sum());
    }

    @Test
    void sharesThenNearestFirst() {
        var ends = List.of(new End("far", 0, 100), new End("near", 0, 4));
        // 10 over 2 ends: 5 each; the far one only takes 2, so the 3 left go to the near one in the next round
        assertArrayEquals(new long[]{2, 8}, spread(ends, new long[]{2, 100}, 10, false, 0));
        // an odd budget: equal shares, the 1 left goes to the nearest
        assertArrayEquals(new long[]{3, 4}, spread(ends, new long[]{100, 100}, 7, false, 0));
        // a budget smaller than the number of ends: 1 each, nearest first
        var four = List.of(new End("a", 0, 1), new End("b", 0, 2), new End("c", 0, 3), new End("d", 0, 4));
        assertArrayEquals(new long[]{1, 1, 1, 0}, spread(four, new long[]{9, 9, 9, 9}, 3, false, 0));
    }

    @Test
    void higherPriorityStillFirst() {
        var ends = List.of(new End("low", 0, 1), new End("high1", 5, 50), new End("high2", 5, 60));
        // the high ends share the move; the low end only gets what they could not take
        assertArrayEquals(new long[]{0, 10, 10}, spread(ends, new long[]{100, 100, 100}, 20, false, 0));
        assertArrayEquals(new long[]{12, 3, 5}, spread(ends, new long[]{100, 3, 5}, 20, false, 0));
    }

    @Test
    void roundRobinUnchanged() {
        var ends = List.of(new End("a", 0, 1), new End("b", 0, 2), new End("c", 0, 3));
        // round-robin offers the whole rest to the end whose turn it is, as before
        assertArrayEquals(new long[]{20, 0, 0}, spread(ends, new long[]{100, 100, 100}, 20, true, 0));
        assertArrayEquals(new long[]{0, 20, 0}, spread(ends, new long[]{100, 100, 100}, 20, true, 1));
        assertArrayEquals(new long[]{0, 5, 15}, spread(ends, new long[]{100, 5, 100}, 20, true, 1));
    }

    @Test
    void stockRoom() {
        assertEquals(10, WeaveLogic.stockRoom(64, 54));
        assertEquals(0, WeaveLogic.stockRoom(64, 80));
        assertEquals(32, WeaveLogic.perMove(false, 2));
        assertEquals(64000, WeaveLogic.perMove(true, 9));
    }
}

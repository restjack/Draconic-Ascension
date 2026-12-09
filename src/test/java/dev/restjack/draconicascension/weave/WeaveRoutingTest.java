package dev.restjack.draconicascension.weave;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** #69: the order an In card tries its ends, and Stock room. */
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

    @Test
    void stockRoom() {
        assertEquals(10, WeaveLogic.stockRoom(64, 54));
        assertEquals(0, WeaveLogic.stockRoom(64, 80));
        assertEquals(32, WeaveLogic.perMove(false, 2));
        assertEquals(64000, WeaveLogic.perMove(true, 9));
    }
}

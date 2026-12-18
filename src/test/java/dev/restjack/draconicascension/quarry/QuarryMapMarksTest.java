package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** #583: the quarry on the map: colour by state, the outline, and who gets which quarries. */
class QuarryMapMarksTest {
    @Test
    void everyStateHasAKind() {
        assertEquals(QuarryMapMarks.Kind.MINING, QuarryMapMarks.kind(QuarryMath.State.RUNNING));
        assertEquals(QuarryMapMarks.Kind.MINING, QuarryMapMarks.kind(QuarryMath.State.LOADING));
        assertEquals(QuarryMapMarks.Kind.RESTORING, QuarryMapMarks.kind(QuarryMath.State.RESTORING));
        assertEquals(QuarryMapMarks.Kind.DONE, QuarryMapMarks.kind(QuarryMath.State.FINISHED));
        assertEquals(QuarryMapMarks.Kind.IDLE, QuarryMapMarks.kind(QuarryMath.State.IDLE));
        assertEquals(QuarryMapMarks.Kind.IDLE, QuarryMapMarks.kind(QuarryMath.State.STOPPED));
        for (QuarryMath.State s : List.of(QuarryMath.State.NO_POWER, QuarryMath.State.OUTPUT_FULL, QuarryMath.State.REDSTONE,
                QuarryMath.State.NO_BLOCKS, QuarryMath.State.OWNER_AWAY, QuarryMath.State.BORDER))
            assertEquals(QuarryMapMarks.Kind.WAITING, QuarryMapMarks.kind(s), s.name());
        for (QuarryMath.State s : QuarryMath.State.values()) assertNotNull(QuarryMapMarks.kind(s));
    }

    @Test
    void kindsHaveTheirOwnColours() {
        assertEquals(QuarryFrame.PURPLE, QuarryMapMarks.Kind.MINING.rgb()); // the same violet as the Beacon
        assertEquals(QuarryFrame.GREEN, QuarryMapMarks.Kind.DONE.rgb());
        long distinct = java.util.Arrays.stream(QuarryMapMarks.Kind.values()).mapToInt(QuarryMapMarks.Kind::rgb).distinct().count();
        assertEquals(QuarryMapMarks.Kind.values().length, distinct);
    }

    @Test
    void areaFromBoundsAndCornersOnOuterEdges() {
        int[] area = QuarryMapMarks.area(new int[]{10, -20, 5, 25, 60, 20});
        assertArrayEquals(new int[]{10, 5, 25, 20}, area);
        int[][] c = QuarryMapMarks.corners(area);
        assertArrayEquals(new int[]{10, 5}, c[0]);
        assertArrayEquals(new int[]{26, 5}, c[1]);
        assertArrayEquals(new int[]{26, 21}, c[2]);
        assertArrayEquals(new int[]{10, 21}, c[3]);
        assertNull(QuarryMapMarks.area(null));
        assertNull(QuarryMapMarks.area(new int[]{1, 2}));
        // a single block is one block wide, not a point
        int[][] one = QuarryMapMarks.corners(new int[]{3, 3, 3, 3});
        assertEquals(1, one[1][0] - one[0][0]);
    }

    @Test
    void lookChangesOnlyWithKindOrArea() {
        var a = new QuarryMapMarks.Mark("minecraft:overworld", 7L, QuarryMath.State.RUNNING.ordinal(), new int[]{0, 0, 15, 15});
        var b = new QuarryMapMarks.Mark("minecraft:overworld", 7L, QuarryMath.State.LOADING.ordinal(), new int[]{0, 0, 15, 15});
        var c = new QuarryMapMarks.Mark("minecraft:overworld", 7L, QuarryMath.State.FINISHED.ordinal(), new int[]{0, 0, 15, 15});
        var d = new QuarryMapMarks.Mark("minecraft:overworld", 7L, QuarryMath.State.RUNNING.ordinal(), new int[]{0, 0, 31, 15});
        assertEquals(a.look(), b.look()); // both mining
        assertNotEquals(a.look(), c.look());
        assertNotEquals(a.look(), d.look());
        assertEquals("minecraft:overworld|7", a.key());
        assertNull(new QuarryMapMarks.Mark("d", 1, 0, new int[]{1}).area()); // a broken area draws no outline
    }

    @Test
    void onlyShownQuarriesThePlayerMaySee() {
        UUID me = UUID.randomUUID(), other = UUID.randomUUID();
        List<QuarryMapMarks.Entry> board = List.of(
                new QuarryMapMarks.Entry(new QuarryMapMarks.Mark("b", 2, 1, null), me, true),
                new QuarryMapMarks.Entry(new QuarryMapMarks.Mark("a", 9, 1, null), me, true),
                new QuarryMapMarks.Entry(new QuarryMapMarks.Mark("a", 3, 1, null), me, false), // switched off
                new QuarryMapMarks.Entry(new QuarryMapMarks.Mark("a", 4, 1, null), other, true), // someone else's
                new QuarryMapMarks.Entry(new QuarryMapMarks.Mark("a", 5, 1, null), null, true)); // no owner
        List<QuarryMapMarks.Mark> mine = QuarryMapMarks.visible(board, me::equals);
        assertEquals(List.of("a|9", "b|2"), mine.stream().map(QuarryMapMarks.Mark::key).toList());
    }

    @Test
    void atMostMax() {
        UUID me = UUID.randomUUID();
        List<QuarryMapMarks.Entry> board = new ArrayList<>();
        for (int i = 0; i < QuarryMapMarks.MAX + 10; i++) board.add(new QuarryMapMarks.Entry(new QuarryMapMarks.Mark("a", i, 1, null), me, true));
        assertEquals(QuarryMapMarks.MAX, QuarryMapMarks.visible(board, u -> true).size());
    }
}

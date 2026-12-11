package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.weave.WeaveLinkChannels.End;
import dev.restjack.draconicascension.weave.WeaveLinkChannels.Strand;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #188: which channels cross each link, and which way. */
class WeaveLinkChannelsTest {
    private static final int RED = 14, BLUE = 11, GREEN = 13;

    private static End in(int type, int colour) {
        return new End(type, colour, true);
    }

    private static End out(int type, int colour) {
        return new End(type, colour, false);
    }

    @Test
    void chainCarriesInToOut() {
        // io(0) - relay(1) - tap(2); io takes red items in, tap gives red items out
        List<List<Strand>> s = WeaveLinkChannels.compute(3, new int[][]{{0, 1}, {1, 2}},
                List.of(List.of(in(WeaveSides.ITEMS, RED)), List.of(), List.of(out(WeaveSides.ITEMS, RED))));
        assertEquals(List.of(new Strand(WeaveSides.ITEMS, RED, true, false)), s.get(0));
        assertEquals(List.of(new Strand(WeaveSides.ITEMS, RED, true, false)), s.get(1));
    }

    @Test
    void reversedLinkFlowsBackward() {
        List<List<Strand>> s = WeaveLinkChannels.compute(2, new int[][]{{1, 0}},
                List.of(List.of(in(WeaveSides.FLUIDS, BLUE)), List.of(out(WeaveSides.FLUIDS, BLUE))));
        assertEquals(List.of(new Strand(WeaveSides.FLUIDS, BLUE, false, true)), s.get(0));
    }

    @Test
    void noOutNoStrand() {
        List<List<Strand>> s = WeaveLinkChannels.compute(2, new int[][]{{0, 1}},
                List.of(List.of(in(WeaveSides.ITEMS, RED)), List.of(in(WeaveSides.ITEMS, RED))));
        assertTrue(s.get(0).isEmpty(), "two Ins and no Out: nothing crosses");
    }

    @Test
    void colourAndTypeMustMatch() {
        List<List<Strand>> s = WeaveLinkChannels.compute(2, new int[][]{{0, 1}},
                List.of(List.of(in(WeaveSides.ITEMS, RED), in(WeaveSides.REDSTONE, GREEN)),
                        List.of(out(WeaveSides.ITEMS, BLUE), out(WeaveSides.FLUIDS, GREEN))));
        assertTrue(s.get(0).isEmpty());
    }

    @Test
    void branchOnlyCarriesWhatItNeeds() {
        // io(0) - relay(1) - tap(2), relay(1) - factory(3); io: red items In; tap: red items Out; factory: blue redstone Out, io: blue redstone In
        List<List<Strand>> s = WeaveLinkChannels.compute(4, new int[][]{{0, 1}, {1, 2}, {1, 3}},
                List.of(List.of(in(WeaveSides.ITEMS, RED), in(WeaveSides.REDSTONE, BLUE)), List.of(),
                        List.of(out(WeaveSides.ITEMS, RED)), List.of(out(WeaveSides.REDSTONE, BLUE))));
        assertEquals(List.of(new Strand(WeaveSides.ITEMS, RED, true, false), new Strand(WeaveSides.REDSTONE, BLUE, true, false)), s.get(0),
                "items before redstone");
        assertEquals(List.of(new Strand(WeaveSides.ITEMS, RED, true, false)), s.get(1));
        assertEquals(List.of(new Strand(WeaveSides.REDSTONE, BLUE, true, false)), s.get(2));
    }

    @Test
    void energyNeverCrossesLinks() {
        // #228: Weave energy is local (a crystal's sides and threads), so links show items, fluids and redstone only
        List<List<Strand>> s = WeaveLinkChannels.compute(2, new int[][]{{0, 1}},
                List.of(List.of(in(WeaveSides.REDSTONE, RED), in(WeaveSides.ENERGY, RED), in(WeaveSides.FLUIDS, RED), in(WeaveSides.ITEMS, RED)),
                        List.of(out(WeaveSides.REDSTONE, RED), out(WeaveSides.ENERGY, RED), out(WeaveSides.FLUIDS, RED), out(WeaveSides.ITEMS, RED))));
        assertEquals(List.of(WeaveSides.ITEMS, WeaveSides.FLUIDS, WeaveSides.REDSTONE), s.get(0).stream().map(Strand::type).toList());
    }

    @Test
    void energyOnlyNetworkHasEmptyLinks() {
        // #228: an old save with energy In on one crystal and Out on the next, through a relay: nothing on either link
        List<List<Strand>> s = WeaveLinkChannels.compute(3, new int[][]{{0, 1}, {1, 2}},
                List.of(List.of(in(WeaveSides.ENERGY, RED)), List.of(), List.of(out(WeaveSides.ENERGY, RED))));
        assertTrue(s.get(0).isEmpty());
        assertTrue(s.get(1).isEmpty());
        // on a loop too
        List<List<Strand>> loop = WeaveLinkChannels.compute(3, new int[][]{{0, 1}, {1, 2}, {2, 0}},
                List.of(List.of(in(WeaveSides.ENERGY, RED)), List.of(), List.of(out(WeaveSides.ENERGY, RED))));
        for (List<Strand> l : loop) assertTrue(l.isEmpty());
    }

    @Test
    void onlyItemsFluidsAndRedstoneCrossLinks() {
        assertTrue(WeaveLinkChannels.crossesLinks(WeaveSides.ITEMS));
        assertTrue(WeaveLinkChannels.crossesLinks(WeaveSides.FLUIDS));
        assertTrue(WeaveLinkChannels.crossesLinks(WeaveSides.REDSTONE));
        assertFalse(WeaveLinkChannels.crossesLinks(WeaveSides.ENERGY));
        assertFalse(WeaveLinkChannels.crossesLinks(-1));
        assertFalse(WeaveLinkChannels.crossesLinks(WeaveSides.TYPES));
    }

    @Test
    void unknownTypeNeverCrosses() {
        List<List<Strand>> s = WeaveLinkChannels.compute(2, new int[][]{{0, 1}},
                List.of(List.of(in(WeaveSides.TYPES, RED)), List.of(out(WeaveSides.TYPES, RED))));
        assertTrue(s.get(0).isEmpty());
    }

    @Test
    void bothWays() {
        List<List<Strand>> s = WeaveLinkChannels.compute(2, new int[][]{{0, 1}},
                List.of(List.of(in(WeaveSides.ITEMS, RED), out(WeaveSides.ITEMS, RED)), List.of(in(WeaveSides.ITEMS, RED), out(WeaveSides.ITEMS, RED))));
        assertEquals(List.of(new Strand(WeaveSides.ITEMS, RED, true, true)), s.get(0));
        assertEquals(3, s.get(0).getFirst().flags());
        assertEquals(s.get(0).getFirst(), Strand.of(WeaveSides.ITEMS, RED, 3));
    }

    @Test
    void sameCrystalOnlyStaysHome() {
        // In and Out of one channel on the same I/O: nothing crosses to the relay
        List<List<Strand>> s = WeaveLinkChannels.compute(2, new int[][]{{0, 1}},
                List.of(List.of(in(WeaveSides.ITEMS, RED), out(WeaveSides.ITEMS, RED)), List.of()));
        assertTrue(s.get(0).isEmpty());
    }

    @Test
    void loopShowsBothWays() {
        // a triangle 0-1-2-0; In on 0, Out on 2: every link is on the loop
        List<List<Strand>> s = WeaveLinkChannels.compute(3, new int[][]{{0, 1}, {1, 2}, {2, 0}},
                List.of(List.of(in(WeaveSides.ITEMS, RED)), List.of(), List.of(out(WeaveSides.ITEMS, RED))));
        for (List<Strand> l : s) assertEquals(List.of(new Strand(WeaveSides.ITEMS, RED, true, true)), l);
    }

    @Test
    void colourOrderFollowsTheJewels() {
        List<End> ins = List.of(in(WeaveSides.ITEMS, BLUE), in(WeaveSides.ITEMS, RED), in(WeaveSides.ITEMS, GREEN));
        List<End> outs = List.of(out(WeaveSides.ITEMS, GREEN), out(WeaveSides.ITEMS, BLUE), out(WeaveSides.ITEMS, RED));
        List<Strand> l = WeaveLinkChannels.compute(2, new int[][]{{0, 1}}, List.of(ins, outs)).get(0);
        assertEquals(List.of(RED, BLUE, GREEN), l.stream().map(Strand::colour).toList()); // ORDER: 14, 11, 13
    }

    @Test
    void manyChannels() {
        List<End> ins = new java.util.ArrayList<>(), outs = new java.util.ArrayList<>();
        for (int c = 0; c < 16; c++) {
            ins.add(in(WeaveSides.REDSTONE, c));
            outs.add(out(WeaveSides.REDSTONE, c));
        }
        List<Strand> l = WeaveLinkChannels.compute(2, new int[][]{{0, 1}}, List.of(ins, outs)).get(0);
        assertEquals(16, l.size());
        assertTrue(l.size() > WeaveLinkChannels.MAX_DRAWN, "the renderer draws 8 and \"+8\"");
    }
}

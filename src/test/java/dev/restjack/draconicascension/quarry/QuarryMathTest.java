package dev.restjack.draconicascension.quarry;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #511 parts 1 and 2: the Crystal Quarry's numbers, lane, box and tunnel shapes, presets, estimate and cursor (no game needed). */
class QuarryMathTest {
    private static final QuarryMath.Tuning U = QuarryMath.Tuning.DEFAULT;

    @Test
    void tierNumbersAsDecided() {
        assertArrayEquals(new double[]{1, 2, 6, 16, 48}, U.speed()); // #572
        assertArrayEquals(new long[]{5_000, 4_000, 3_200, 2_500, 0}, U.opPerBlock());
        assertArrayEquals(new int[]{1, 1, 2, 3, 3}, U.laneWidth());
        assertArrayEquals(new int[]{1, 1, 2, 3, 3}, QuarryMath.HEADS);
        assertEquals(144, U.maxChunks());
        assertFalse(U.onlyOwnerOnline());
    }

    @Test
    void costHasTheDistanceFee() {
        assertEquals(5_000, QuarryMath.cost(U, QuarryMath.DRAKE, 0));
        assertEquals(5_100, QuarryMath.cost(U, QuarryMath.DRAKE, 1));
        assertEquals(6_000, QuarryMath.cost(U, QuarryMath.DRAKE, 10)); // +2% a chunk
        assertEquals(2_750, QuarryMath.cost(U, QuarryMath.CHAOTIC, 10)); // +1% a chunk
        assertEquals(0, QuarryMath.cost(U, QuarryMath.CREATIVE, 50));
        assertEquals(3, QuarryMath.distance(-3, 2)); // chunks away: the larger of the two
    }

    @Test
    void laneStartsNextToTheControllerAndGoesOut() {
        QuarryMath.Lane north = new QuarryMath.Lane(QuarryMath.NORTH, 1, 3);
        assertEquals(3, north.total());
        assertArrayEquals(new int[]{0, -1}, north.offset(0));
        assertArrayEquals(new int[]{0, -3}, north.offset(2));
        QuarryMath.Lane east = new QuarryMath.Lane(QuarryMath.EAST, 1, 2);
        assertArrayEquals(new int[]{1, 0}, east.offset(0));
        assertArrayEquals(new int[]{2, 0}, east.offset(1));
    }

    @Test
    void wideLaneIsCentred() {
        QuarryMath.Lane l = new QuarryMath.Lane(QuarryMath.NORTH, 3, 2);
        assertEquals(6, l.total());
        // the first row across: west, middle, east (centred on the controller's chunk)
        assertArrayEquals(new int[]{-1, -1}, l.offset(0));
        assertArrayEquals(new int[]{0, -1}, l.offset(1));
        assertArrayEquals(new int[]{1, -1}, l.offset(2));
        assertArrayEquals(new int[]{1, -2}, l.offset(5));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < l.total(); i++) assertTrue(seen.add(l.offset(i)[0] + "," + l.offset(i)[1]), "each chunk once");
        // even width: the extra chunk on the right
        QuarryMath.Lane two = new QuarryMath.Lane(QuarryMath.NORTH, 2, 1);
        assertArrayEquals(new int[]{0, -1}, two.offset(0));
        assertArrayEquals(new int[]{1, -1}, two.offset(1));
    }

    @Test
    void capCountsTheWholeArea() {
        assertEquals(144, QuarryMath.maxLength(U, QuarryMath.DRAKE));
        assertEquals(48, QuarryMath.maxLength(U, QuarryMath.CHAOTIC));
        assertTrue(QuarryMath.fits(U, new QuarryMath.Lane(QuarryMath.NORTH, 3, 48)));
        assertFalse(QuarryMath.fits(U, new QuarryMath.Lane(QuarryMath.NORTH, 3, 49)));
    }

    /**
     * #532: an old Lane with Turn at the end (3 wide, 2 long, north: out over chunks x -1..1, back over x 2..4) loads as
     * the Box of whole chunks it covered, placed by hand, from the world's top down to the lane's floor.
     */
    @Test
    void turnLaneBecomesTheBoxItCovered() {
        QuarryMath.Spec lane = QuarryMath.Spec.DEFAULT.withLane(QuarryMath.NORTH, 2, QuarryMath.FLOOR_BEDROCK);
        QuarryMath.Spec b = QuarryMath.turnBox(lane, 3, 5, 70, 9, -64, 319);
        assertEquals(QuarryMath.BOX, b.mode());
        assertEquals(QuarryMath.SIDE_MARKED, b.side());
        assertEquals(-16 - 5, b.bx());
        assertEquals(-32 - 9, b.bz());
        assertEquals(96, b.bw());
        assertEquals(32, b.bl());
        assertEquals(-64 - 70, b.by());
        assertEquals(319 - 70, b.boxTop());
        QuarryMath.Plan p = QuarryMath.plan(b, U, QuarryMath.CHAOTIC, 5, 70, 9, -64, 319);
        assertEquals(12, p.chunks(), "the same 12 chunks as the lane out and back");
        // east, 1 wide, 3 long, floor Y 10: chunks x 1..3, z 0..1
        QuarryMath.Spec e = QuarryMath.turnBox(lane.withLane(QuarryMath.EAST, 3, 10), 1, 0, 64, 0, -64, 319);
        assertArrayEquals(new int[]{16, 10 - 64, 0, 48, 319 - 10 + 1, 32}, new int[]{e.bx(), e.by(), e.bz(), e.bw(), e.bh(), e.bl()});
    }

    /**
     * #540: a Turn lane whose Box would be wider than the tier allows (Drake: 1 wide, 4 long, so 32 x 64 against a 32
     * side) stays the plain Lane rather than load as a Box every Start refuses; one that fits becomes its Box.
     */
    @Test
    void turnLaneTooWideStaysALane() {
        QuarryMath.Spec lane = QuarryMath.Spec.DEFAULT.withLane(QuarryMath.NORTH, 4, QuarryMath.FLOOR_BEDROCK);
        int side = QuarryMath.boxSide(U, QuarryMath.DRAKE);
        QuarryMath.Spec kept = QuarryMath.unturn(lane, 1, side, 5, 70, 9, -64, 319);
        assertEquals(QuarryMath.LANE, kept.mode(), "too wide: still a Lane");
        assertEquals(lane, kept);
        QuarryMath.Spec one = QuarryMath.unturn(lane.withLane(QuarryMath.NORTH, 1, QuarryMath.FLOOR_BEDROCK), 1, side, 5, 70, 9, -64, 319);
        assertEquals(QuarryMath.BOX, one.mode(), "1 long: 32 x 16, it fits");
        assertNull(QuarryMath.refusal(one, QuarryMath.plan(one, U, QuarryMath.DRAKE, 5, 70, 9, -64, 319), U, QuarryMath.DRAKE));
    }

    /** #540: a box far from the controller is refused (box_far); a corner sent far out never overflows a sum. */
    @Test
    void boxDistanceIsCapped() {
        int range = QuarryMath.boxRange(U, QuarryMath.DRAKE);
        assertEquals(QuarryMath.boxSide(U, QuarryMath.DRAKE) + QuarryMath.GAP, range);
        QuarryMath.Spec near = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).withBox(QuarryMath.SIDE_MARKED, range, -5, -3, 16, 6, 16);
        assertEquals(range, QuarryMath.boxDistance(near));
        assertNull(QuarryMath.refusal(near, QuarryMath.plan(near, U, QuarryMath.DRAKE, 0, 64, 0, -64, 319), U, QuarryMath.DRAKE));
        QuarryMath.Spec far = near.withBox(QuarryMath.SIDE_MARKED, -range - 16, -5, 0, 16, 6, 16);
        assertEquals(range + 1, QuarryMath.boxDistance(far), "west of it: from its east edge");
        assertEquals("box_far", QuarryMath.refusal(far, QuarryMath.plan(far, U, QuarryMath.DRAKE, 0, 64, 0, -64, 319), U, QuarryMath.DRAKE));
        QuarryMath.Spec over = near.withBox(QuarryMath.SIDE_MARKED, -8, -5, -8, 16, 6, 16);
        assertEquals(0, QuarryMath.boxDistance(over), "round the controller");
        QuarryMath.Spec huge = near.withBox(QuarryMath.SIDE_MARKED, Integer.MAX_VALUE - 3, -5, Integer.MIN_VALUE + 2, 16, 6, Integer.MAX_VALUE);
        assertEquals(QuarryMath.BOX_LIMIT, huge.bx());
        assertEquals(-QuarryMath.BOX_LIMIT, huge.bz());
        assertEquals(QuarryMath.BOX_LIMIT, huge.bl());
        QuarryMath.Spec farOnly = huge.withBox(QuarryMath.SIDE_MARKED, huge.bx(), -5, huge.bz(), 16, 6, 16);
        assertEquals("box_far", QuarryMath.refusal(farOnly, QuarryMath.plan(farOnly, U, QuarryMath.DRAKE, 29_999_000, 64, 29_999_000, -64, 319), U, QuarryMath.DRAKE));
    }

    /** #540: Drain only belongs to the job: a copy with it keeps everything else; Lane, Box and Tunnel changes keep it. */
    @Test
    void drainGoesWithTheSpec() {
        QuarryMath.Spec d = QuarryMath.Spec.DEFAULT.withDrain(true);
        assertTrue(d.drain());
        assertFalse(QuarryMath.Spec.DEFAULT.drain());
        assertEquals(QuarryMath.Spec.DEFAULT, d.withDrain(false));
        assertTrue(d.withMode(QuarryMath.BOX).withLane(QuarryMath.EAST, 3, 10).resized(8, 8, 8).onSide(QuarryMath.SOUTH).drain());
    }

    @Test
    void cursorGoesTopDownLayerByLayer() {
        QuarryMath.Cursor c = new QuarryMath.Cursor();
        assertTrue(c.begin(5, 4));
        List<Integer> ys = new ArrayList<>();
        boolean done = false;
        int steps = 0;
        while (!done) {
            ys.add(c.y);
            done = c.advance(4);
            steps++;
        }
        assertEquals(2 * QuarryMath.CELLS, steps, "two layers of 256 blocks");
        assertEquals(5, ys.get(0));
        assertEquals(4, ys.get(ys.size() - 1));
        assertEquals(1, c.index, "on to the next chunk");
        assertFalse(c.started());
        assertFalse(c.begin(3, 4), "nothing above the floor: skipped to the next chunk");
        assertEquals(2, c.index);
    }

    @Test
    void floorAndStates() {
        assertEquals(-64, QuarryMath.floor(QuarryMath.FLOOR_BEDROCK, -64, 319));
        assertEquals(-64, QuarryMath.floor(-200, -64, 319));
        assertEquals(12, QuarryMath.floor(12, -64, 319));
        assertEquals(2, QuarryMath.loadedChunks(QuarryMath.State.RUNNING));
        assertEquals(1, QuarryMath.loadedChunks(QuarryMath.State.NO_POWER));
        assertEquals(1, QuarryMath.loadedChunks(QuarryMath.State.OUTPUT_FULL));
        assertEquals(0, QuarryMath.loadedChunks(QuarryMath.State.FINISHED));
        assertEquals(0, QuarryMath.loadedChunks(QuarryMath.State.OWNER_AWAY));
        for (QuarryMath.State s : QuarryMath.State.values()) assertEquals(s, QuarryMath.State.of(s.ordinal()));
    }

    // ------------------------------------------------------------------ part 2

    private static QuarryMath.Plan plan(QuarryMath.Spec s) {
        return QuarryMath.plan(s, U, QuarryMath.DRAKE, 0, 64, 0, -64, 319);
    }

    @Test
    void boxSidesAndForgottenDefaults() {
        assertArrayEquals(new int[]{32, 64, 128, 192, 192}, U.boxSide());
        assertEquals(7, U.forgottenDays());
        // #519: the cap counts the chunks a box touches: the tier's largest box fits when it lines up with chunks
        QuarryMath.Spec big = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).withBox(QuarryMath.SIDE_MARKED, 0, -10, 0, 192, 10, 192);
        QuarryMath.Plan p = QuarryMath.plan(big, U, QuarryMath.CHAOTIC, 0, 64, 0, -64, 319);
        assertEquals(144, p.chunks());
        assertEquals(144, p.total());
        assertNull(QuarryMath.refusal(big, p, U, QuarryMath.CHAOTIC));
        assertEquals("box_too_wide", QuarryMath.refusal(big, p, U, QuarryMath.DRACONIC));
        assertEquals("too_big", QuarryMath.refusal(big, p, U.withCap(100), QuarryMath.CHAOTIC));
        // off the grid it touches 13 x 13 chunks: over the cap
        QuarryMath.Spec off = big.withBox(QuarryMath.SIDE_MARKED, 5, -10, 5, 192, 10, 192);
        QuarryMath.Plan o = QuarryMath.plan(off, U, QuarryMath.CHAOTIC, 0, 64, 0, -64, 319);
        assertEquals(169, o.chunks(), "it touches 13 x 13 chunks");
        assertEquals(169, o.total());
        assertEquals("too_big", QuarryMath.refusal(off, o, U, QuarryMath.CHAOTIC));
    }

    @Test
    void boxSitsOnItsSideCentred() {
        assertArrayEquals(new int[]{-12, -26}, QuarryMath.placeBox(QuarryMath.NORTH, 25, 25));
        assertArrayEquals(new int[]{2, -12}, QuarryMath.placeBox(QuarryMath.EAST, 25, 25));
        assertArrayEquals(new int[]{-12, 2}, QuarryMath.placeBox(QuarryMath.SOUTH, 25, 25));
        assertArrayEquals(new int[]{-26, -12}, QuarryMath.placeBox(QuarryMath.WEST, 25, 25));
        QuarryMath.Spec s = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).onSide(QuarryMath.EAST).resized(25, 25, 25);
        assertEquals(0, s.boxTop(), "resizing keeps the top");
        assertEquals(-24, s.by());
        QuarryMath.Spec marked = s.withBox(QuarryMath.SIDE_MARKED, 7, 3, -9, 4, 5, 6).resized(10, 5, 10);
        assertEquals(7, marked.bx(), "placed by hand: the corner stays");
        assertEquals(-9, marked.bz());
    }

    @Test
    void boxExtentsAndOrder() {
        // 20 x 4 x 20 from (2, 60, 2): chunks 0..1 by 0..1, rows going south (marked boxes), west to east across
        QuarryMath.Spec s = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).withBox(QuarryMath.SIDE_MARKED, 2, -4, 2, 20, 4, 20);
        QuarryMath.Plan p = plan(s);
        assertEquals(4, p.total());
        assertEquals(4, p.chunks());
        // #519: a 16 x 16 box off the chunk grid touches 4 chunks, and that is what the estimate and the cap count
        QuarryMath.Plan sq = plan(QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).withBox(QuarryMath.SIDE_MARKED, 3, -16, 5, 16, 16, 16));
        assertEquals(4, sq.total());
        assertEquals(4, sq.chunks(), "the same count as the job's pieces");
        QuarryMath.Plan al = plan(QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).withBox(QuarryMath.SIDE_MARKED, 16, -16, 16, 16, 16, 16));
        assertEquals(1, al.chunks(), "lined up with the grid: one chunk");
        QuarryMath.Part a = p.part(0), b = p.part(1), c = p.part(2);
        assertEquals(new QuarryMath.Part(0, 0, 2, 2, 15, 15, 63, 60), a);
        assertEquals(new QuarryMath.Part(1, 0, 16, 2, 21, 15, 63, 60), b);
        assertEquals(new QuarryMath.Part(0, 1, 2, 16, 15, 21, 63, 60), c);
        assertArrayEquals(new int[]{2, 60, 2, 21, 63, 21}, p.bounds());
        int cells = 0;
        for (int i = 0; i < p.total(); i++) cells += p.part(i).cells();
        assertEquals(400, cells, "every column once");
        // a box on the north side: the row next to the quarry first
        QuarryMath.Plan n = plan(QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).onSide(QuarryMath.NORTH).resized(16, 4, 30));
        assertTrue(n.part(0).cz() > n.part(n.total() - 1).cz(), "nearest row first");
    }

    @Test
    void presetShapes() {
        QuarryMath.Spec s = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).onSide(QuarryMath.EAST).resized(10, 8, 12);
        // the depth Y: 10 below the quarry
        s = s.withBox(s.side(), s.bx(), -10, s.bz(), s.bw(), s.boxTop() + 11, s.bl());
        QuarryMath.Spec flat = QuarryMath.preset(s, QuarryMath.FLATTEN, 64, 319);
        // #586: a shortcut to the Flatten shape, the same footprint, level just under the depth Y
        assertEquals(QuarryMath.FLAT, flat.mode(), "the Flatten shape");
        assertEquals(-11, flat.by(), "level one under the depth Y");
        assertEquals(s.bh(), flat.bh(), "the box's height kept for going back");
        assertEquals(QuarryMath.EAST, flat.side(), "on its side");
        assertEquals(s.bx(), flat.bx());
        assertEquals(s.bz(), flat.bz());
        QuarryMath.Plan fp = QuarryMath.plan(flat, QuarryMath.Tuning.DEFAULT, QuarryMath.WYVERN, 0, 64, 0, -64, 319);
        assertEquals(319, fp.bounds()[4], "mined from the sky");
        assertEquals(64 - 11 + 1, fp.bounds()[1], "down to just above the level");
        QuarryMath.Spec sky = QuarryMath.preset(s, QuarryMath.CLEAR_SKY, 64, 319);
        assertEquals(-4, sky.bx(), "centred on the quarry");
        assertEquals(-5, sky.bz());
        assertEquals(319 - 64, sky.boxTop());
        QuarryMath.Spec base = QuarryMath.preset(s, QuarryMath.BASEMENT, 64, 319);
        assertEquals(-1, base.boxTop(), "from just under the quarry");
        assertEquals(s.bh(), base.bh(), "its height kept");
        assertEquals(QuarryMath.GAP, base.bx(), "just past the casings");
        assertEquals(-1, base.bz(), "flush with the multiblock's corner");
        assertEquals(QuarryMath.SIDE_MARKED, base.side());
    }

    @Test
    void aboveTheController() {
        QuarryMath.Spec s = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).withBox(QuarryMath.NORTH, -2, 3, -20, 5, 6, 5);
        QuarryMath.Plan p = plan(s);
        assertEquals(64 + 8, p.part(0).top());
        assertEquals(64 + 3, p.part(0).bottom());
    }

    /** #538: a Box's Start after moves its near side out and keeps it centred; a tunnel's torches are counted. */
    @Test
    void boxStartAfterAndTunnelLights() {
        assertArrayEquals(new int[]{-4, -2 - 5 - 12 + 1}, QuarryMath.placeBox(QuarryMath.NORTH, 10, 12, 5));
        assertArrayEquals(QuarryMath.placeBox(QuarryMath.EAST, 10, 12), QuarryMath.placeBox(QuarryMath.EAST, 10, 12, 0));
        assertArrayEquals(new int[]{2 + 7, -5}, QuarryMath.placeBox(QuarryMath.EAST, 10, 12, 7));
        QuarryMath.Spec s = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).withStart(5, false, 0, 0).onSide(QuarryMath.SOUTH);
        assertEquals(2 + 5, s.bz(), "on its side, 5 out");
        assertEquals(2 + 5, s.resized(4, s.bh(), 4).bz(), "resized: still 5 out");
        QuarryMath.Spec t = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.TUNNEL).withTunnel(3, 16, 0, true);
        assertEquals(2, QuarryMath.lightsIn(t), "16 long: torches at 4 and 12 blocks in");
    }

    /** #537: Start after moves the tunnel out along its way; a marked start puts it anywhere; the lights move with it. */
    @Test
    void tunnelStartAfterAndMarked() {
        QuarryMath.Spec t = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.TUNNEL).withLane(QuarryMath.NORTH, 4, 0).withTunnel(3, 10, 20, true)
                .withStart(24, false, 0, 0);
        assertArrayEquals(new int[]{-1, -(2 + 24 + 9), 1, -(2 + 24)}, QuarryMath.tunnelRect(t), "24 out, north");
        assertTrue(QuarryMath.lightAt(t, 2 + 24 + 4), "the first light 4 blocks into the tunnel");
        assertFalse(QuarryMath.lightAt(t, 2 + 24 + 5));
        QuarryMath.Spec m = t.withLane(QuarryMath.EAST, 4, 0).withStart(24, true, 30, -7);
        assertArrayEquals(new int[]{30, -8, 39, -6}, QuarryMath.tunnelRect(m), "from the marked block, east; Start after not used");
        assertTrue(QuarryMath.lightAt(m, 4));
        assertEquals(QuarryMath.BOX_SIDE[QuarryMath.DRAKE], QuarryMath.tunnelRange(U, QuarryMath.DRAKE));
    }

    @Test
    void tunnelShape() {
        QuarryMath.Spec t = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.TUNNEL).withLane(QuarryMath.EAST, 4, 0).withTunnel(5, 40, -10, true);
        assertArrayEquals(new int[]{2, -2, 41, 2}, QuarryMath.tunnelRect(t));
        QuarryMath.Plan p = plan(t);
        // x 2..41 crosses chunks 0, 1, 2; z -2..2 crosses chunks -1 and 0
        assertEquals(6, p.total());
        assertEquals(6, p.chunks(), "a tunnel counts the chunks it touches");
        assertEquals(0, p.part(0).cx(), "nearest first");
        assertEquals(2, p.part(5).cx());
        assertEquals(54, p.part(0).bottom());
        assertEquals(58, p.part(0).top(), "5 high");
        QuarryMath.Spec west = t.withLane(QuarryMath.WEST, 4, 0).withTunnel(3, 10, 0, true);
        assertArrayEquals(new int[]{-11, -1, -2, 1}, QuarryMath.tunnelRect(west));
        assertEquals(QuarryMath.TUNNEL_MAX, t.withTunnel(20, 5, 0, true).tsize());
        assertEquals(QuarryMath.TUNNEL_MIN, t.withTunnel(1, 5, 0, true).tsize());
        assertTrue(QuarryMath.lightAt(t, 6));
        assertTrue(QuarryMath.lightAt(t, 14));
        assertFalse(QuarryMath.lightAt(t, 7));
    }

    @Test
    void cursorWalksAPiece() {
        QuarryMath.Cursor c = new QuarryMath.Cursor();
        c.shape(new QuarryMath.Part(0, 0, 4, 6, 6, 7, 10, 10));
        assertTrue(c.begin(10, 10));
        List<String> seen = new ArrayList<>();
        boolean done = false;
        while (!done) {
            seen.add(c.localX() + "," + c.localZ());
            done = c.advance(10);
        }
        assertEquals(List.of("4,6", "5,6", "6,6", "4,7", "5,7", "6,7"), seen, "x then z, inside the piece");
    }

    @Test
    void estimateAndForgotten() {
        QuarryMath.Spec s = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).withBox(QuarryMath.SIDE_MARKED, 2, -4, 2, 10, 4, 10);
        QuarryMath.Estimate e = QuarryMath.estimate(plan(s), U, QuarryMath.DRAKE, 0, 64, 0);
        assertEquals(400, e.blocks());
        assertEquals(400L * 5_000, e.op(), "all in the controller's chunk: no fee");
        assertEquals(400, e.seconds(), "1 block a second (#572)");
        long day = 86_400_000L;
        assertFalse(QuarryMath.forgotten(10 * day, 4 * day, 7));
        assertTrue(QuarryMath.forgotten(11 * day, 4 * day, 7));
        assertFalse(QuarryMath.forgotten(100 * day, 4 * day, 0), "0: never");
        assertEquals(1, QuarryMath.colour(QuarryMath.State.FORGOTTEN));
        assertEquals(0, QuarryMath.loadedChunks(QuarryMath.State.FORGOTTEN), "it lets every chunk go");
    }

    /** #514: what the crystal shows in each state; every state has one. */
    @Test
    void crystalGlowByState() {
        assertEquals(QuarryMath.GLOW_WORKING, QuarryMath.glow(QuarryMath.State.RUNNING));
        assertEquals(QuarryMath.GLOW_WORKING, QuarryMath.glow(QuarryMath.State.LOADING));
        assertEquals(QuarryMath.GLOW_WORKING, QuarryMath.glow(QuarryMath.State.RESTORING));
        assertEquals(QuarryMath.GLOW_DONE, QuarryMath.glow(QuarryMath.State.FINISHED));
        assertEquals(QuarryMath.GLOW_IDLE, QuarryMath.glow(QuarryMath.State.IDLE));
        assertEquals(QuarryMath.GLOW_IDLE, QuarryMath.glow(QuarryMath.State.STOPPED));
        assertEquals(QuarryMath.GLOW_IDLE, QuarryMath.glow(QuarryMath.State.FEATURE_OFF));
        for (QuarryMath.State st : new QuarryMath.State[]{QuarryMath.State.NO_POWER, QuarryMath.State.OUTPUT_FULL, QuarryMath.State.PROTECTED,
                QuarryMath.State.BORDER, QuarryMath.State.OWNER_AWAY, QuarryMath.State.FORGOTTEN, QuarryMath.State.NO_BLOCKS})
            assertEquals(QuarryMath.GLOW_WAITING, QuarryMath.glow(st), st.key());
    }

    /** #515: the comparator: 0 no job, 15 done, 1 to 14 by the job's percent; a redstone pause keeps only its own chunk. */
    @Test
    void comparatorAndRedstonePause() {
        assertEquals(0, QuarryMath.comparator(false, false, 0));
        assertEquals(15, QuarryMath.comparator(false, true, 100));
        assertEquals(1, QuarryMath.comparator(true, false, 0));
        assertEquals(8, QuarryMath.comparator(true, false, 50));
        assertEquals(14, QuarryMath.comparator(true, false, 99));
        assertEquals(1, QuarryMath.loadedChunks(QuarryMath.State.REDSTONE));
        assertTrue(QuarryMath.State.REDSTONE.waiting());
        assertEquals(QuarryMath.GLOW_WAITING, QuarryMath.glow(QuarryMath.State.REDSTONE));
    }

    // ------------------------------------------------------------------ #516: liquids

    @Test
    void liquidStepFreezesWithNoModule() {
        assertEquals(QuarryMath.LiquidStep.ICE, QuarryMath.liquidStep(QuarryMath.Liquid.WATER, false, false, false));
        assertEquals(QuarryMath.LiquidStep.ICE, QuarryMath.liquidStep(QuarryMath.Liquid.WATER_PLANT, false, false, false));
        assertEquals(QuarryMath.LiquidStep.OBSIDIAN, QuarryMath.liquidStep(QuarryMath.Liquid.LAVA_SOURCE, false, false, false));
        assertEquals(QuarryMath.LiquidStep.COBBLE, QuarryMath.liquidStep(QuarryMath.Liquid.LAVA_FLOWING, false, false, false));
        assertEquals(QuarryMath.LiquidStep.DRAIN, QuarryMath.liquidStep(QuarryMath.Liquid.WATERLOGGED, false, false, false));
        assertEquals(QuarryMath.LiquidStep.NONE, QuarryMath.liquidStep(QuarryMath.Liquid.OTHER, true, true, false), "modded fluids: as before");
        assertEquals(QuarryMath.LiquidStep.NONE, QuarryMath.liquidStep(QuarryMath.Liquid.NONE, true, true, true));
    }

    @Test
    void liquidStepModulesFirstButNotOnTheWall() {
        assertEquals(QuarryMath.LiquidStep.POWER, QuarryMath.liquidStep(QuarryMath.Liquid.LAVA_SOURCE, true, true, false), "Lava to Power first");
        assertEquals(QuarryMath.LiquidStep.VOID, QuarryMath.liquidStep(QuarryMath.Liquid.LAVA_SOURCE, false, true, false));
        assertEquals(QuarryMath.LiquidStep.VOID, QuarryMath.liquidStep(QuarryMath.Liquid.LAVA_FLOWING, true, true, false));
        assertEquals(QuarryMath.LiquidStep.COBBLE, QuarryMath.liquidStep(QuarryMath.Liquid.LAVA_FLOWING, true, false, false), "Lava to Power takes sources only");
        assertEquals(QuarryMath.LiquidStep.VOID, QuarryMath.liquidStep(QuarryMath.Liquid.WATER, true, true, false));
        assertEquals(QuarryMath.LiquidStep.DRAIN, QuarryMath.liquidStep(QuarryMath.Liquid.WATERLOGGED, true, true, false));
        // on the area's edge with liquid outside, the liquid is made solid and kept, never pumped away
        assertEquals(QuarryMath.LiquidStep.ICE, QuarryMath.liquidStep(QuarryMath.Liquid.WATER, true, true, true));
        assertEquals(QuarryMath.LiquidStep.OBSIDIAN, QuarryMath.liquidStep(QuarryMath.Liquid.LAVA_SOURCE, true, true, true));
        assertEquals(QuarryMath.LiquidStep.COBBLE, QuarryMath.liquidStep(QuarryMath.Liquid.LAVA_FLOWING, true, true, true));
        for (QuarryMath.LiquidStep st : QuarryMath.LiquidStep.values())
            assertEquals(st == QuarryMath.LiquidStep.ICE || st == QuarryMath.LiquidStep.OBSIDIAN || st == QuarryMath.LiquidStep.COBBLE
                    || st == QuarryMath.LiquidStep.DRAIN, st.solid(), st.name());
    }

    @Test
    void solidifyCostIsAPercentOfABlock() {
        assertEquals(5_100, QuarryMath.solidifyCost(5_100, 100));
        assertEquals(2_550, QuarryMath.solidifyCost(5_100, 50));
        assertEquals(0, QuarryMath.solidifyCost(5_100, 0));
        assertEquals(0, QuarryMath.solidifyCost(0, 100), "Creative stays free");
        assertTrue(QuarryMath.solidifyCost(Long.MAX_VALUE / 2, 1000) > 0, "no overflow");
        assertEquals(100, QuarryMath.SOLIDIFY_PERCENT);
        assertEquals(100, QuarryModules.Effects.DEFAULT.solidifyPercent());
        assertEquals(40, QuarryModules.Effects.DEFAULT.withSolidify(40).solidifyPercent());
    }

    @Test
    void skipLayerGoesToTheNextLayer() {
        QuarryMath.Cursor c = new QuarryMath.Cursor();
        assertTrue(c.begin(10, 9));
        c.advance(9);
        assertFalse(c.skipLayer(9));
        assertEquals(9, c.y);
        assertEquals(0, c.cell);
        assertTrue(c.skipLayer(9), "the last layer: the chunk is done");
        assertEquals(1, c.index);
    }

    @Test
    void headsShareAPieceInStrips() { // #520 option 2
        QuarryMath.Part chunk = new QuarryMath.Part(2, -1, 32, -16, 47, -1, 80, 10);
        assertSame(chunk, QuarryMath.strip(chunk, 0, 1), "one head: the whole piece");
        assertNull(QuarryMath.strip(chunk, 1, 1));
        // three heads on a chunk: north to south strips of 5, 5 and 6 rows, each the chunk's full width
        int[][] want = {{-16, -12}, {-11, -7}, {-6, -1}};
        int cells = 0;
        for (int h = 0; h < 3; h++) {
            QuarryMath.Part s = QuarryMath.strip(chunk, h, 3);
            assertNotNull(s);
            assertEquals(32, s.x0());
            assertEquals(47, s.x1());
            assertEquals(want[h][0], s.z0());
            assertEquals(want[h][1], s.z1());
            assertEquals(2, s.cx());
            assertEquals(-1, s.cz());
            assertEquals(80, s.top());
            assertEquals(10, s.bottom());
            cells += s.cells();
        }
        assertEquals(chunk.cells(), cells, "the strips cover the piece once");
        // a piece wider than long is cut west to east
        QuarryMath.Part wide = new QuarryMath.Part(0, 0, 0, 4, 9, 6, 70, 60);
        assertEquals(new QuarryMath.Part(0, 0, 0, 4, 4, 6, 70, 60), QuarryMath.strip(wide, 0, 2));
        assertEquals(new QuarryMath.Part(0, 0, 5, 4, 9, 6, 70, 60), QuarryMath.strip(wide, 1, 2));
        // a piece two blocks long gives two strips: the third head has none
        QuarryMath.Part thin = new QuarryMath.Part(0, 0, 0, 0, 1, 0, 70, 60);
        assertNotNull(QuarryMath.strip(thin, 1, 3));
        assertNull(QuarryMath.strip(thin, 2, 3));
    }

    @Test
    void chunkBordersInsideAnArea() { // #523
        assertArrayEquals(new int[0], QuarryMath.chunkBorders(0, 15), "one whole chunk: none inside");
        assertArrayEquals(new int[]{16}, QuarryMath.chunkBorders(0, 31));
        assertArrayEquals(new int[]{16, 32}, QuarryMath.chunkBorders(5, 40), "off the grid");
        assertArrayEquals(new int[]{-16, 0}, QuarryMath.chunkBorders(-20, 3), "below zero");
        assertArrayEquals(new int[0], QuarryMath.chunkBorders(16, 16), "one block on a border's edge");
        assertArrayEquals(new int[]{16}, QuarryMath.chunkBorders(15, 16), "two blocks across a border");
    }

    /** #588: a loose item is picked up only once its pickup delay is over and it has lain a few seconds. */
    @org.junit.jupiter.api.Test
    void pickUpLooseItems() {
        org.junit.jupiter.api.Assertions.assertTrue(QuarryMath.pickable(false, QuarryMath.PICKUP_AGE));
        org.junit.jupiter.api.Assertions.assertFalse(QuarryMath.pickable(true, 1000), "a player just threw it");
        org.junit.jupiter.api.Assertions.assertFalse(QuarryMath.pickable(false, QuarryMath.PICKUP_AGE - 1), "only just dropped");
        org.junit.jupiter.api.Assertions.assertTrue(QuarryMath.PICKUP_TICKS <= 20, "about once a second or more often");
    }
}

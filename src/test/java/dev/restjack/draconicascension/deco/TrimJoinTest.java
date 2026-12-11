package dev.restjack.draconicascension.deco;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.deco.DecoJoin.Side;
import dev.restjack.draconicascension.deco.TrimJoin.Kind;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** #295, #312: how each side of an energy trim joins (flat, inside and outside corners), and the floor-model sides per facing. */
class TrimJoinTest {
    /** Trims around the one at (0, 0, 0), by offset. */
    private static final class World implements TrimJoin.Around {
        final Map<String, Side> trims = new HashMap<>();

        World put(int x, int y, int z, Side facing) {
            trims.put(x + "," + y + "," + z, facing);
            return this;
        }

        @Override
        public Side facingAt(int dx, int dy, int dz) {
            return trims.get(dx + "," + dy + "," + dz);
        }
    }

    @Test
    void aLoneTrimJoinsNothing() {
        for (Side f : Side.values())
            for (Side d : Side.values()) assertEquals(Kind.NONE, TrimJoin.kind(f, d, new World()));
    }

    @Test
    void trimsOnTheSameFaceJoinFlat() {
        World w = new World().put(1, 0, 0, Side.UP);
        assertEquals(Kind.FLAT, TrimJoin.kind(Side.UP, Side.EAST, w));
        assertEquals(Kind.NONE, TrimJoin.kind(Side.UP, Side.WEST, w));
        assertEquals(Kind.NONE, TrimJoin.kind(Side.NORTH, Side.EAST, w), "a floor trim beside a wall trim is no corner");
    }

    @Test
    void floorToWallInsideCorner() {
        // a floor trim here, the wall to the south; the wall trim one block up faces north (away from the wall)
        World floor = new World().put(0, 1, 0, Side.NORTH);
        assertEquals(Kind.INNER, TrimJoin.kind(Side.UP, Side.SOUTH, floor), "the floor trim bends up the wall");
        for (Side d : new Side[]{Side.NORTH, Side.WEST, Side.EAST}) assertEquals(Kind.NONE, TrimJoin.kind(Side.UP, d, floor));
        // seen from the wall trim: the floor trim is right below it and faces up, back at it: a plain arm down
        World wall = new World().put(0, -1, 0, Side.UP);
        assertEquals(Kind.FLAT, TrimJoin.kind(Side.NORTH, Side.DOWN, wall), "the wall trim's arm runs down to the bend");
        assertTrue(TrimJoin.flat(Side.NORTH, Side.DOWN, Side.UP));
    }

    @Test
    void wallToFloorInsideCorner() {
        // the other way round: the wall trim here bends onto the floor; the floor trim is in front of it, one block north
        World wall = new World().put(0, 0, -1, Side.UP);
        assertEquals(Kind.INNER, TrimJoin.kind(Side.NORTH, Side.DOWN, wall));
        World floor = new World().put(0, 0, 1, Side.NORTH);
        assertEquals(Kind.FLAT, TrimJoin.kind(Side.UP, Side.SOUTH, floor));
    }

    @Test
    void wallToCeilingAndWallToWall() {
        // ceiling trim (faces down), the wall to the east; the wall trim below it faces west
        assertEquals(Kind.INNER, TrimJoin.kind(Side.DOWN, Side.EAST, new World().put(0, -1, 0, Side.WEST)));
        // a vertical inside corner: a trim on a wall facing south, the other wall to the east (its trim faces west)
        assertEquals(Kind.INNER, TrimJoin.kind(Side.SOUTH, Side.EAST, new World().put(0, 0, 1, Side.WEST)));
        assertEquals(Kind.FLAT, TrimJoin.kind(Side.WEST, Side.NORTH, new World().put(0, 0, -1, Side.SOUTH)));
    }

    @Test
    void aSameFaceJoinWinsOverACorner() {
        World w = new World().put(0, 0, 1, Side.UP).put(0, 1, 0, Side.NORTH);
        assertEquals(Kind.FLAT, TrimJoin.kind(Side.UP, Side.SOUTH, w));
    }

    @Test
    void overABlockEdge() {
        // #312: a trim on top of a block, a trim on its south side (one block south and one down) facing south
        assertEquals(Kind.OUTER, TrimJoin.kind(Side.UP, Side.SOUTH, new World().put(0, -1, 1, Side.SOUTH)));
        // seen from the side trim: the top trim is one up and one north, facing up
        assertEquals(Kind.OUTER, TrimJoin.kind(Side.SOUTH, Side.UP, new World().put(0, 1, -1, Side.UP)));
        // under a ceiling block's edge, a trim on its underside and one on its west side
        assertEquals(Kind.OUTER, TrimJoin.kind(Side.DOWN, Side.WEST, new World().put(-1, 1, 0, Side.WEST)));
        // a trim on the side facing another way is no corner
        assertEquals(Kind.NONE, TrimJoin.kind(Side.UP, Side.SOUTH, new World().put(0, -1, 1, Side.NORTH)));
    }

    @Test
    void roundAPillar() {
        // a trim on a pillar's north face (faces north) and one on its east face (faces east)
        assertEquals(Kind.OUTER, TrimJoin.kind(Side.NORTH, Side.EAST, new World().put(1, 0, 1, Side.EAST)));
        assertEquals(Kind.OUTER, TrimJoin.kind(Side.EAST, Side.NORTH, new World().put(-1, 0, -1, Side.NORTH)));
    }

    @Test
    void exactlyOneTrimOfAnOutsideCornerDrawsTheCap() {
        for (Side f : Side.values())
            for (Side d : Side.values()) {
                if (!TrimJoin.inPlane(f, d)) continue;
                // the other trim of the corner faces d, and its side towards this one is f
                assertNotEquals(TrimJoin.cap(f, d), TrimJoin.cap(d, f), f + " " + d);
            }
        assertTrue(TrimJoin.cap(Side.UP, Side.SOUTH), "the top trim caps the edge");
        assertFalse(TrimJoin.cap(Side.SOUTH, Side.UP));
    }

    @Test
    void neverOutOfItsPlane() {
        World w = new World().put(0, 1, 0, Side.UP).put(0, -1, 0, Side.UP);
        assertEquals(Kind.NONE, TrimJoin.kind(Side.UP, Side.UP, w));
        assertEquals(Kind.NONE, TrimJoin.kind(Side.UP, Side.DOWN, w));
    }

    @Test
    void floorModelSidesTurnOntoEveryFace() {
        assertEquals(Side.NORTH, TrimJoin.turn(Side.UP, Side.NORTH), "the floor model is not turned");
        assertEquals(Side.SOUTH, TrimJoin.turn(Side.DOWN, Side.NORTH), "x 180 flips north and south");
        assertEquals(Side.DOWN, TrimJoin.turn(Side.NORTH, Side.NORTH), "x 90 turns up to north, and north down");
        assertEquals(Side.UP, TrimJoin.turn(Side.NORTH, Side.SOUTH));
        for (Side f : Side.values())
            for (Side w : Side.values()) {
                if (!TrimJoin.inPlane(f, w)) continue;
                Side local = TrimJoin.local(f, w);
                assertEquals(w, TrimJoin.turn(f, local), f + " " + w);
            }
        assertThrows(IllegalArgumentException.class, () -> TrimJoin.local(Side.UP, Side.UP));
    }
}

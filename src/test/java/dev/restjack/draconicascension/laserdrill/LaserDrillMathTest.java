package dev.restjack.draconicascension.laserdrill;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.laserdrill.LaserDrillMath.P;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** #375 part 1: the Crystal Laser Drill's numbers, area, break times and size cap. */
class LaserDrillMathTest {
    private static final LaserDrillMath.Tuning U = LaserDrillMath.Tuning.DEFAULT;

    @Test
    void numbersPerTierAsThePlanSays() {
        int[] width = {3, 5, 7, 9}, range = {12, 16, 24, 32};
        long[] cost = {600, 900, 1_400, 2_000}, cap = {1_000_000, 4_000_000, 16_000_000, 64_000_000};
        for (int t = 0; t < 4; t++) {
            assertEquals(width[t], 2 * LaserDrillMath.maxRadius(U, t) + 1, "width, tier " + t);
            assertEquals(range[t], LaserDrillMath.range(U, t));
            assertEquals(cost[t], LaserDrillMath.cost(U, t, false));
            assertEquals(0, LaserDrillMath.cost(U, t, true), "creative is free");
            assertEquals(cap[t], LaserDrillMath.capacity(U, t));
            assertEquals(cap[t] / 100, LaserDrillMath.receive(U, t), "fills in 100 ticks");
        }
        assertArrayEquals(new int[]{2, 3, 4, 5}, LaserDrillMath.GRID);
        assertEquals(LaserDrillMath.CHAOTIC, LaserDrillMath.tier(99));
        assertEquals(0, LaserDrillMath.tier(-3));
    }

    @Test
    void sizeComesFromTheAoeModuleCappedByTier() {
        assertEquals(0, LaserDrillMath.radius(U, 0, 0, -1), "no AOE module: 1x1");
        assertEquals(1, LaserDrillMath.radius(U, 0, 1, -1), "Draconium AOE in a Drake drill: 3x3");
        assertEquals(1, LaserDrillMath.radius(U, 0, 5, -1), "a Drake drill stays at 3x3");
        assertEquals(4, LaserDrillMath.radius(U, 3, 5, -1), "Chaotic AOE (11x11) capped to 9x9");
        assertEquals(2, LaserDrillMath.radius(U, 3, 5, 2), "the grid slider picks a smaller one");
        assertEquals(1, LaserDrillMath.radius(U, 1, 1, 3), "the slider can't pass the module");
        LaserDrillMath.Tuning even = new LaserDrillMath.Tuning(new int[]{4, 4, 4, 4}, U.range(), U.speed(), U.energyPerBlock(),
                U.capacity(), U.receive(), U.ticksPerHardness(), false);
        assertEquals(1, LaserDrillMath.maxRadius(even, 0), "an even width rounds down");
    }

    @Test
    void breakTicksFollowHardnessSpeedAndModules() {
        assertEquals(9, LaserDrillMath.breakTicks(U, 0, 1.5F, 0), "stone at Drake");
        assertEquals(18, LaserDrillMath.breakTicks(U, 0, 3F, 0), "deepslate at Drake");
        assertEquals(300, LaserDrillMath.breakTicks(U, 0, 50F, 0), "obsidian at Drake: 15 s");
        assertEquals(75, LaserDrillMath.breakTicks(U, 3, 50F, 0), "obsidian at Chaotic: 3.75 s");
        assertEquals(120, LaserDrillMath.breakTicks(U, 0, 50F, 1.5), "a Chaotic Speed module: x2.5");
        assertEquals(LaserDrillMath.MIN_TICKS, LaserDrillMath.breakTicks(U, 0, 0F, 0), "instant blocks still take a moment");
        assertEquals(LaserDrillMath.MIN_TICKS, LaserDrillMath.breakTicks(U, 3, 0.5F, 8), "never below the floor");
        assertTrue(LaserDrillMath.breakTicks(U, 1, 1.5F, 0) < LaserDrillMath.breakTicks(U, 0, 1.5F, 0), "Wyvern is faster");
    }

    @Test
    void crackStages() {
        assertEquals(0, LaserDrillMath.stage(0, 10));
        assertEquals(4, LaserDrillMath.stage(4.5, 10));
        assertEquals(9, LaserDrillMath.stage(9.99, 10));
        assertEquals(9, LaserDrillMath.stage(50, 10));
        assertEquals(9, LaserDrillMath.stage(1, 0));
    }

    @Test
    void areaIsCentredInTheFacePlane() {
        P hit = new P(10, 64, -5);
        List<P> one = LaserDrillMath.area(hit, 1, true, 0, 1);
        assertEquals(List.of(hit), one, "1x1 is the hit block");

        List<P> top = LaserDrillMath.area(hit, 1, true, 1, 1);
        assertEquals(9, top.size());
        assertEquals(hit, top.getFirst(), "hit block first");
        for (P p : top) {
            assertEquals(64, p.y(), "top face: one layer at the hit height");
            assertTrue(Math.abs(p.x() - 10) <= 1 && Math.abs(p.z() + 5) <= 1);
        }
        assertEquals(9, new HashSet<>(top).size(), "no repeats");

        // a wall facing north (z negative): the square is in x and y, depth goes +z, into the wall
        List<P> wall = LaserDrillMath.area(hit, 2, false, 2, 3);
        assertEquals(75, wall.size());
        Set<Integer> zs = new HashSet<>();
        for (P p : wall) {
            zs.add(p.z());
            assertTrue(Math.abs(p.x() - 10) <= 2 && Math.abs(p.y() - 64) <= 2);
        }
        assertEquals(Set.of(-5, -4, -3), zs);

        // a face pointing east (x positive): depth goes -x
        Set<Integer> xs = new HashSet<>();
        for (P p : LaserDrillMath.area(hit, 0, true, 1, 2)) xs.add(p.x());
        assertEquals(Set.of(10, 9), xs);
    }
}

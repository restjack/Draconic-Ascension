package dev.restjack.draconicascension.bench;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #223: the FPS bench's crystal rings and steps. */
class BenchPlanTest {
    private static final int DEFAULT_RANGE = 48; // LookConfig.ANIMATED_RANGE_DEFAULT

    @Test
    void stepsAre0To200ThenTheFarLook() {
        List<BenchPlan.Step> steps = BenchPlan.steps();
        assertEquals(List.of(0, 50, 100, 200, 200, 200), steps.stream().map(BenchPlan.Step::crystals).toList());
        for (int i = 0; i < 4; i++) assertNull(steps.get(i).animatedRange(), "config range for " + steps.get(i).name());
        assertEquals(0, steps.get(4).animatedRange());
        // #260: the first five follow "Batched draws"; the last is crystals_200 with it off
        for (int i = 0; i < 5; i++) assertNull(steps.get(i).batchedDraws(), "config batching for " + steps.get(i).name());
        assertEquals(new BenchPlan.Step("crystals_200_unbatched", 200, null, false), steps.get(5));
        assertEquals(steps.size(), steps.stream().map(BenchPlan.Step::name).distinct().count());
    }

    @Test
    void layoutHasTheAskedCountAndNoSharedBlock() {
        for (int n : new int[]{0, 1, 50, 100, 200}) {
            List<BenchPlan.Crystal> l = BenchPlan.layout(n);
            assertEquals(n, l.size());
            Set<Long> spots = new HashSet<>();
            for (BenchPlan.Crystal c : l) assertTrue(spots.add(((long) c.x() << 32) ^ (c.z() & 0xFFFFFFFFL)), "two crystals on " + c);
        }
        assertThrows(IllegalArgumentException.class, () -> BenchPlan.layout(201));
    }

    @Test
    void smallerStepsAreThePrefixOfTheBigOne() {
        List<BenchPlan.Crystal> all = BenchPlan.layout(200);
        for (int n : new int[]{50, 100}) assertEquals(all.subList(0, n), BenchPlan.layout(n));
    }

    @Test
    void everyStepMixesTheFourKinds() {
        for (int n : new int[]{50, 100, 200}) {
            Map<BenchPlan.Kind, Integer> count = new EnumMap<>(BenchPlan.Kind.class);
            for (BenchPlan.Crystal c : BenchPlan.layout(n)) count.merge(c.kind(), 1, Integer::sum);
            assertEquals(4, count.size(), "kinds at " + n);
            int min = count.values().stream().min(Integer::compare).orElseThrow();
            int max = count.values().stream().max(Integer::compare).orElseThrow();
            assertTrue(max - min <= 1, "uneven mix at " + n + ": " + count);
        }
        Map<BenchPlan.Kind, Integer> at200 = new EnumMap<>(BenchPlan.Kind.class);
        for (BenchPlan.Crystal c : BenchPlan.layout(200)) at200.merge(c.kind(), 1, Integer::sum);
        assertEquals(Map.of(BenchPlan.Kind.RIFT, 50, BenchPlan.Kind.FIELD, 50, BenchPlan.Kind.SOLAR, 50, BenchPlan.Kind.DECORATIVE, 50), at200);
    }

    @Test
    void tiersAndSpinsTakeTurns() {
        List<BenchPlan.Crystal> l = BenchPlan.layout(200);
        Set<Integer> tiers = new HashSet<>();
        int spinning = 0, deco = 0;
        for (BenchPlan.Crystal c : l) {
            tiers.add(c.tier());
            if (c.kind() == BenchPlan.Kind.DECORATIVE) {
                deco++;
                if (c.spins()) spinning++;
            } else assertFalse(c.spins(), "only Decorative crystals spin");
        }
        assertEquals(Set.of(0, 1, 2, 3), tiers);
        assertEquals(deco / 2, spinning);
    }

    @Test
    void blockIds() {
        assertEquals("drake_rift_crystal", new BenchPlan.Crystal(0, 0, BenchPlan.Kind.RIFT, 0, false).blockId());
        assertEquals("wyvern_field_crystal", new BenchPlan.Crystal(0, 0, BenchPlan.Kind.FIELD, 1, false).blockId());
        assertEquals("chaotic_solar_crystal", new BenchPlan.Crystal(0, 0, BenchPlan.Kind.SOLAR, 3, false).blockId());
        assertEquals("decorative_crystal", new BenchPlan.Crystal(0, 0, BenchPlan.Kind.DECORATIVE, 2, true).blockId());
    }

    @Test
    void everyCrystalIsWithinTheDefaultAnimatedRange() {
        for (BenchPlan.Crystal c : BenchPlan.layout(200)) {
            double d = BenchPlan.distance(c);
            assertTrue(d <= BenchPlan.MAX_DISTANCE && d < DEFAULT_RANGE, c + " is " + d + " blocks away");
            assertTrue(d > 3, c + " is too close to the camera");
        }
    }

    @Test
    void everyCrystalIsInViewOfTheFixedCamera() {
        for (BenchPlan.Crystal c : BenchPlan.layout(200)) assertTrue(BenchPlan.inView(c, 0.9), c + " is out of view");
    }

    @Test
    void theProjectionSeesWhatIsAheadAndNotWhatIsBehind() {
        // the look direction lands in the middle of the screen
        double p = Math.toRadians(BenchPlan.PITCH);
        double[] mid = BenchPlan.project(0.5, BenchPlan.EYE_HEIGHT - 10 * Math.sin(p), 0.5 + 10 * Math.cos(p));
        assertNotNull(mid);
        assertEquals(0, mid[0], 1e-9);
        assertEquals(0, mid[1], 1e-9);
        assertNull(BenchPlan.project(0.5, BenchPlan.EYE_HEIGHT, -10), "behind the camera");
        // a block far to the side or behind is not in view
        assertFalse(BenchPlan.inView(new BenchPlan.Crystal(60, 22, BenchPlan.Kind.RIFT, 0, false), 1));
        assertFalse(BenchPlan.inView(new BenchPlan.Crystal(0, -20, BenchPlan.Kind.RIFT, 0, false), 1));
        // looking along +z, a block at +x shows on the left (Minecraft: east is left when facing south)
        assertTrue(BenchPlan.project(5.5, 0.5, 22.5)[0] < 0);
    }
}

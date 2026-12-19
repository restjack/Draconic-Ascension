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
        List<BenchPlan.Step> steps = BenchPlan.steps().subList(0, 6); // the steps before #365 come first, as they were
        assertEquals(List.of(0, 50, 100, 200, 200, 200), steps.stream().map(BenchPlan.Step::crystals).toList());
        for (BenchPlan.Step s : steps) assertEquals(BenchPlan.Mix.MIXED, s.mix(), s.name());
        for (int i = 0; i < 4; i++) assertNull(steps.get(i).animatedRange(), "config range for " + steps.get(i).name());
        assertEquals(0, steps.get(4).animatedRange());
        // #260: the first five follow "Batched draws"; the last is crystals_200 with it off
        for (int i = 0; i < 5; i++) assertNull(steps.get(i).batchedDraws(), "config batching for " + steps.get(i).name());
        assertEquals(new BenchPlan.Step("crystals_200_unbatched", 200, null, false), steps.get(5));
        assertEquals(BenchPlan.steps().size(), BenchPlan.steps().stream().map(BenchPlan.Step::name).distinct().count());
    }

    @Test
    void theDecoAndRealSplitSteps() { // #365
        List<BenchPlan.Step> steps = BenchPlan.steps();
        assertEquals(13, steps.size());
        assertEquals(new BenchPlan.Step("crystals_200_real_only", 200, null, null, BenchPlan.Mix.REAL_ONLY), steps.get(6));
        assertEquals(new BenchPlan.Step("deco_200_still", 200, null, null, BenchPlan.Mix.DECO_STILL), steps.get(7));
        assertEquals(new BenchPlan.Step("deco_200_animated", 200, null, null, BenchPlan.Mix.DECO_ANIMATED), steps.get(8));
        assertEquals(new BenchPlan.Step("deco_200_animated_far", 200, 0, null, BenchPlan.Mix.DECO_ANIMATED), steps.get(9));
    }

    @Test
    void theGpuSteelSteps() { // #359: the steps before keep the config's switches; the last three set them
        List<BenchPlan.Step> steps = BenchPlan.steps();
        for (int i = 0; i < 10; i++) {
            assertNull(steps.get(i).gpuSteel(), steps.get(i).name());
            assertNull(steps.get(i).gpuGlass(), steps.get(i).name());
        }
        // "GPU glass" is on by default (#431, 2026-12-18): the steps set it off, so each still compares against the default
        assertEquals(new BenchPlan.Step("crystals_200_steel_cpu", 200, null, null, BenchPlan.Mix.MIXED, false, false), steps.get(10));
        assertEquals(new BenchPlan.Step("crystals_200_far_steel_cpu", 200, 0, null, BenchPlan.Mix.MIXED, false, false), steps.get(11));
        assertEquals(new BenchPlan.Step("crystals_200_far_glass_cpu", 200, 0, null, BenchPlan.Mix.MIXED, true, false), steps.get(12));
        // the shot run: the far 200, steel on, off, glass on; #431: steel on with the Solar glass on the card
        List<BenchPlan.Step> shots = BenchPlan.shotSteps();
        assertEquals(List.of("shot_steel_gpu", "shot_steel_cpu", "shot_glass_gpu", "shot_solar_glass_gpu"), shots.stream().map(BenchPlan.Step::name).toList());
        for (BenchPlan.Step s : shots) {
            assertEquals(200, s.crystals());
            assertEquals(0, s.animatedRange(), "far look: no shader, so the shots differ by the switch only");
            assertEquals(BenchPlan.Mix.MIXED, s.mix());
        }
        assertEquals(List.of(true, false, true, true), shots.stream().map(BenchPlan.Step::gpuSteel).toList());
        assertEquals(List.of(false, false, true, false), shots.stream().map(BenchPlan.Step::gpuGlass).toList());
        // #431: the steel pair keeps the Solar glass on the old path (an exact match); the measured steps follow the rule
        assertEquals(java.util.Arrays.asList(false, false, null, true), shots.stream().map(BenchPlan.Step::solarGlass).toList());
        for (BenchPlan.Step s : steps) assertNull(s.solarGlass(), s.name());
    }

    @Test
    void theCloseShotSeesTheInnerRing() { // #359: the close camera has the first ring's crystals in view
        double[] eye = BenchPlan.CLOSE_EYE;
        double pitch = Math.toRadians(BenchPlan.CLOSE_PITCH);
        int seen = 0;
        for (BenchPlan.Crystal c : BenchPlan.layout(12)) {
            double vx = c.x() + 0.5 - eye[0], vy = 0.5 - eye[1], vz = c.z() + 0.5 - eye[2];
            double depth = vy * -Math.sin(pitch) + vz * Math.cos(pitch);
            assertTrue(depth > 2, c + " too close to the close camera");
            double up = vy * Math.cos(pitch) + vz * Math.sin(pitch);
            double t = Math.tan(Math.toRadians(BenchPlan.FOV / 2.0));
            if (Math.abs(up / depth) < t && Math.abs(vx / depth) < t * BenchPlan.WIDTH / BenchPlan.HEIGHT) seen++;
        }
        assertTrue(seen >= 8, "only " + seen + " of the first 12 crystals in the close shot");
    }

    @Test
    void spotsFollowTheMix() { // #365
        List<BenchPlan.Crystal> all = BenchPlan.layout(200);
        // mixed: the layout's first N, air after
        List<BenchPlan.Crystal> mixed = BenchPlan.spots(new BenchPlan.Step("m", 100, null, null));
        assertEquals(200, mixed.size());
        assertEquals(all.subList(0, 100), mixed.subList(0, 100));
        assertTrue(mixed.subList(100, 200).stream().allMatch(c -> c == null));
        // real only: the mixed 200 without the Decorative ones, which become air
        List<BenchPlan.Crystal> real = BenchPlan.spots(BenchPlan.steps().get(6));
        for (int i = 0; i < 200; i++)
            assertEquals(all.get(i).kind() == BenchPlan.Kind.DECORATIVE ? null : all.get(i), real.get(i), "spot " + i);
        assertEquals(150, BenchPlan.crystals(BenchPlan.steps().get(6)).size());
        // deco only: every spot Decorative, at the same place and tier, all Still or all Animated
        for (int k = 7; k <= 9; k++) {
            BenchPlan.Step s = BenchPlan.steps().get(k);
            List<BenchPlan.Crystal> deco = BenchPlan.spots(s);
            for (int i = 0; i < 200; i++) {
                BenchPlan.Crystal c = deco.get(i), spot = all.get(i);
                assertEquals(new BenchPlan.Crystal(spot.x(), spot.z(), BenchPlan.Kind.DECORATIVE, spot.tier(), s.mix() == BenchPlan.Mix.DECO_ANIMATED), c,
                        s.name() + " spot " + i);
            }
            assertEquals(200, BenchPlan.crystals(s).size());
        }
        // the mixed 200 is the layout
        assertEquals(all, BenchPlan.crystals(BenchPlan.steps().get(3)));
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

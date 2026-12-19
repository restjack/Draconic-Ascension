package dev.restjack.draconicascension.bench;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Dev tool (#223): the plan of the client FPS bench, with no Minecraft classes so it is unit tested. The client half is
 * {@code bench.client.ClientBench}; how to run it is in docs/BENCH.md.
 * <p>
 * The bench stands the player still in a superflat world, {@link #EYE_HEIGHT} blocks over the ground, looking along +z
 * ({@link #YAW}) and down by {@link #PITCH}. Crystals sit on the ground in rings around a point {@link #CENTER_Z} blocks
 * ahead: the inner ring first, so each step's crystals are the first N of {@link #layout}. The kinds take turns (Rift,
 * Field, Solar, Decorative), so a mixed step holds about a quarter of each; the tier turns every four crystals. The
 * #365 steps fill the same spots with real crystals only or Decorative crystals only ({@link Mix}).
 * All of them are within {@link #MAX_DISTANCE} of the camera (under the default "Animated range" of 48) and in view
 * at {@link #FOV} on a {@link #WIDTH} x {@link #HEIGHT} window.
 */
public final class BenchPlan {
    private BenchPlan() {}

    /** The system property that turns the bench on ({@code -Pbench} in Gradle sets it for runClient). */
    public static final String PROPERTY = "draconicascension.bench";
    /** The commit the run was built from, set by tools/run_client_bench.py ({@code -Pbench_commit}). */
    public static final String COMMIT_PROPERTY = "draconicascension.bench.commit";
    /** The bench's world folder in saves/ (deleted and made again each run). */
    public static final String WORLD = "da-bench";

    public static final int WIDTH = 1600, HEIGHT = 900;
    public static final int FOV = 70;
    public static final int RENDER_DISTANCE = 12;
    public static final int WARMUP_SECONDS = 10, RECORD_SECONDS = 30;
    /** Longest wait for the client to see a step's blocks before the warm-up starts anyway. */
    public static final int PLACE_TIMEOUT_SECONDS = 20;

    /** Camera: eye height over the ground's top face, yaw (Minecraft: 0 looks along +z) and pitch (down is positive). */
    public static final double EYE_HEIGHT = 10;
    public static final float YAW = 0F, PITCH = 28F;
    /** The camera stands over block (0, 0); the rings' centre is this far ahead along +z. */
    public static final int CENTER_Z = 22;
    /** First ring radius, the step between rings, and the space along a ring (blocks). */
    public static final double FIRST_RADIUS = 3, RING_STEP = 2, SPACING = 2;
    /** Every crystal is at most this far from the camera (block centre), well inside the default range of 48. */
    public static final double MAX_DISTANCE = 44;

    public static final int MAX_CRYSTALS = 200;

    /** The kinds of crystal the bench places, in turn. */
    public enum Kind { RIFT, FIELD, SOLAR, DECORATIVE }

    /** Tier names shared by the Rift, Field and Solar crystals (block ids {@code <tier>_rift_crystal} and so on). */
    public static final String[] TIERS = {"drake", "wyvern", "draconic", "chaotic"};

    /**
     * One crystal: block (x, z) on the ground, relative to the block under the camera; its kind and tier (0-3); for a
     * Decorative crystal (style Rift), whether it spins: every other one has the Animated look (its block entity
     * renderer), the rest the Still look (in the chunk mesh since #365).
     */
    public record Crystal(int x, int z, Kind kind, int tier, boolean spins) {
        /** The block id path in the draconicascension namespace. */
        public String blockId() {
            return switch (kind) {
                case RIFT -> TIERS[tier] + "_rift_crystal";
                case FIELD -> TIERS[tier] + "_field_crystal";
                case SOLAR -> TIERS[tier] + "_solar_crystal";
                case DECORATIVE -> "decorative_crystal";
            };
        }
    }

    /**
     * Which crystals a step places on its spots (#365). {@code MIXED}: the four kinds in turn, as {@link #layout} gives
     * them (every other Decorative crystal Animated). {@code REAL_ONLY}: the same, with the Decorative spots left empty,
     * so the real crystals' cost is seen alone. {@code DECO_STILL} / {@code DECO_ANIMATED}: every spot a Decorative
     * crystal (style Rift, tier as the spot's), all Still or all Animated, so the Decorative crystals' cost is seen alone.
     */
    public enum Mix { MIXED, REAL_ONLY, DECO_STILL, DECO_ANIMATED }

    /**
     * One measured step on the first {@code crystals} spots of the rings, filled as {@code mix} says. {@code animatedRange}
     * null keeps the player's config value; a number is set for the bench only (the far-look steps use 0, under the
     * config's minimum of 16). {@code batchedDraws} (#260) likewise: null keeps the config value, false draws each crystal
     * on its own as before batching. {@code gpuSteel} and {@code gpuGlass} (#359) likewise: "GPU steel" and "GPU glass"
     * for this step, null to keep the config value. {@code solarGlass} (#431): the Solar Crystal's glass on the card for
     * this step, null to follow its rule ({@code LookConfig.solarGpuGlass}: on with "GPU steel" or "GPU glass").
     */
    public record Step(String name, int crystals, Integer animatedRange, Boolean batchedDraws, Mix mix, Boolean gpuSteel, Boolean gpuGlass,
                       Boolean solarGlass) {
        /** A step that leaves the Solar glass to its rule (the steps before #431). */
        public Step(String name, int crystals, Integer animatedRange, Boolean batchedDraws, Mix mix, Boolean gpuSteel, Boolean gpuGlass) {
            this(name, crystals, animatedRange, batchedDraws, mix, gpuSteel, gpuGlass, null);
        }

        /** A step with the four kinds mixed (the steps before #365). */
        public Step(String name, int crystals, Integer animatedRange, Boolean batchedDraws) {
            this(name, crystals, animatedRange, batchedDraws, Mix.MIXED);
        }

        /** A step that keeps "GPU steel" and "GPU glass" as the config has them (the steps before #359). */
        public Step(String name, int crystals, Integer animatedRange, Boolean batchedDraws, Mix mix) {
            this(name, crystals, animatedRange, batchedDraws, mix, null, null);
        }
    }

    /**
     * The steps in order: 0, 50, 100 and 200 crystals, then 200 with the far look only, then 200 again with "Batched draws"
     * off (#260), so one run gives the numbers before and after batching. (The far look has no batched path.) Then the
     * #365 split, so deco and real crystal costs are seen apart: the 200 spots with only the real crystals (150), then
     * 200 Decorative crystals all Still (chunk mesh), all Animated (block renderer), and all Animated past
     * "Animated range" (the frozen static look). Then the #359 pair: the mixed 200, near and far, with "GPU steel" and
     * "GPU glass" off (the whole old path, every part written every frame), against {@code crystals_200} and
     * {@code crystals_200_far}; and the far 200 with "GPU steel" on and "GPU glass" off (the other see-through parts
     * written every frame again; the Solar glass follows "GPU steel"), against {@code crystals_200_far}: "GPU glass" is on
     * by default since 2026-12-18, so this step is the glass-off side of the pair (before, {@code crystals_200_far_glass_gpu}
     * was the glass-on side).
     */
    public static List<Step> steps() {
        return List.of(new Step("crystals_0", 0, null, null), new Step("crystals_50", 50, null, null), new Step("crystals_100", 100, null, null),
                new Step("crystals_200", 200, null, null), new Step("crystals_200_far", 200, 0, null),
                new Step("crystals_200_unbatched", 200, null, false),
                new Step("crystals_200_real_only", 200, null, null, Mix.REAL_ONLY),
                new Step("deco_200_still", 200, null, null, Mix.DECO_STILL),
                new Step("deco_200_animated", 200, null, null, Mix.DECO_ANIMATED),
                new Step("deco_200_animated_far", 200, 0, null, Mix.DECO_ANIMATED),
                new Step("crystals_200_steel_cpu", 200, null, null, Mix.MIXED, false, false),
                new Step("crystals_200_far_steel_cpu", 200, 0, null, Mix.MIXED, false, false),
                new Step("crystals_200_far_glass_cpu", 200, 0, null, Mix.MIXED, true, false));
    }

    /** The system property for the shot run ({@code -Pbench_shots}; tools/run_client_bench.py --shots), #359. */
    public static final String SHOTS_PROPERTY = "draconicascension.bench.shots";

    /**
     * #359: the side-by-side shots instead of the measured steps: the mixed 200 in the far look (no shader, so nothing
     * but the switch differs between two shots), with the clock stood still. "GPU steel" on, then off (the old path),
     * then "GPU glass" on as well. The first two keep the Solar glass on the old path, so they still show the steel
     * parts alone (an exact match); #431 adds {@code shot_solar_glass_gpu}: "GPU steel" on with the Solar shell and gems
     * on the card, "GPU glass" off, so its in-game check covers the Solar glass parts. Each is shot from the bench camera ({@code <name>_wide.png}) and from
     * {@link #CLOSE_EYE} ({@code <name>_close.png}) in {@code screenshots/} of the game folder.
     */
    public static List<Step> shotSteps() {
        return List.of(new Step("shot_steel_gpu", 200, 0, null, Mix.MIXED, true, false, false),
                new Step("shot_steel_cpu", 200, 0, null, Mix.MIXED, false, false, false),
                new Step("shot_glass_gpu", 200, 0, null, Mix.MIXED, true, true),
                new Step("shot_solar_glass_gpu", 200, 0, null, Mix.MIXED, true, false, true));
    }

    /** The close shot's camera (#359): eye x, height over the ground, z; it looks along +z and down by {@link #CLOSE_PITCH}. */
    public static final double[] CLOSE_EYE = {0.5, 3.0, 13.5};
    public static final float CLOSE_PITCH = 18F;

    /**
     * What a step puts on each of the {@link #MAX_CRYSTALS} spots of {@link #layout}, in its order: a crystal, or null
     * for air (a spot past the step's count, or a Decorative spot of a {@code REAL_ONLY} step).
     */
    public static List<Crystal> spots(Step step) {
        List<Crystal> all = layout(MAX_CRYSTALS), out = new ArrayList<>(all.size());
        for (int i = 0; i < all.size(); i++) {
            Crystal c = all.get(i);
            out.add(i >= step.crystals() ? null : switch (step.mix()) {
                case MIXED -> c;
                case REAL_ONLY -> c.kind() == Kind.DECORATIVE ? null : c;
                case DECO_STILL -> new Crystal(c.x(), c.z(), Kind.DECORATIVE, c.tier(), false);
                case DECO_ANIMATED -> new Crystal(c.x(), c.z(), Kind.DECORATIVE, c.tier(), true);
            });
        }
        return out;
    }

    /** The crystals a step places (its {@link #spots} without the air). */
    public static List<Crystal> crystals(Step step) {
        return spots(step).stream().filter(java.util.Objects::nonNull).toList();
    }

    /** The first {@code count} crystals of the rings (at most {@link #MAX_CRYSTALS}). */
    public static List<Crystal> layout(int count) {
        if (count < 0 || count > MAX_CRYSTALS) throw new IllegalArgumentException("count " + count);
        List<Crystal> out = new ArrayList<>(count);
        Set<Long> seen = new HashSet<>();
        for (int ring = 0; out.size() < count; ring++) {
            double r = FIRST_RADIUS + ring * RING_STEP;
            int n = (int) Math.floor(2 * Math.PI * r / SPACING);
            for (int j = 0; j < n && out.size() < count; j++) {
                double a = 2 * Math.PI * (j + 0.5 * (ring % 2)) / n; // every other ring turned half a step
                int x = (int) Math.floor(0.5 + r * Math.cos(a));
                int z = (int) Math.floor(CENTER_Z + r * Math.sin(a));
                if (!seen.add(((long) x << 32) ^ (z & 0xFFFFFFFFL))) continue;
                int i = out.size();
                Kind kind = Kind.values()[i % 4];
                out.add(new Crystal(x, z, kind, (i / 4) % 4, kind == Kind.DECORATIVE && (i / 4) % 2 == 1));
            }
        }
        return out;
    }

    /** Distance (blocks) from the camera eye to the centre of a crystal's block. */
    public static double distance(Crystal c) {
        double dx = c.x(), dy = 0.5 - EYE_HEIGHT, dz = c.z(); // eye over (0.5, 0.5); the block's centre at (x + 0.5, z + 0.5)
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Where a point (relative to the camera's ground block corner, y 0 = the ground's top face) lands on screen, as
     * {x, y} from -1 to 1 for a point in view (a perspective camera at {@link #FOV} vertical, aspect WIDTH / HEIGHT),
     * or null behind the camera.
     */
    public static double[] project(double px, double py, double pz) {
        double vx = px - 0.5, vy = py - EYE_HEIGHT, vz = pz - 0.5; // eye over the block's centre
        double yaw = Math.toRadians(YAW), pitch = Math.toRadians(PITCH);
        // Minecraft's look vector for yaw / pitch, and the camera's right and up
        double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw); // right is -x when looking along +z
        double ux = -Math.sin(yaw) * Math.sin(pitch), uy = Math.cos(pitch), uz = Math.cos(yaw) * Math.sin(pitch);
        double depth = vx * fx + vy * fy + vz * fz;
        if (depth <= 0.05) return null;
        double t = Math.tan(Math.toRadians(FOV / 2.0)), aspect = (double) WIDTH / HEIGHT;
        double sx = (vx * rx + vz * rz) / (depth * t * aspect);
        double sy = (vx * ux + vy * uy + vz * uz) / (depth * t);
        return new double[]{sx, sy};
    }

    /** True when all eight corners of the crystal's block land inside {@code margin} of the screen (1 = the edge). */
    public static boolean inView(Crystal c, double margin) {
        for (int k = 0; k < 8; k++) {
            double[] p = project(c.x() + (k & 1), (k >> 1) & 1, c.z() + ((k >> 2) & 1));
            if (p == null || Math.abs(p[0]) > margin || Math.abs(p[1]) > margin) return false;
        }
        return true;
    }
}

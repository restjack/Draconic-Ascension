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
 * Field, Solar, Decorative), so every step holds about a quarter of each; the tier turns every four crystals.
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
     * Decorative crystal (style Rift), whether it spins: every other one has the Animated look, the rest the Still look
     * (both drawn by its block entity renderer since #361; Still is one frozen frame in the far look).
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
     * One measured step. {@code animatedRange} null keeps the player's config value; a number is set for the bench
     * only (the far-look step uses 0, under the config's minimum of 16). {@code batchedDraws} (#260) likewise: null keeps
     * the config value, false draws each crystal on its own as before batching.
     */
    public record Step(String name, int crystals, Integer animatedRange, Boolean batchedDraws) {}

    /**
     * The steps in order: 0, 50, 100 and 200 crystals, then 200 with the far look only, then 200 again with "Batched draws"
     * off (#260), so one run gives the numbers before and after batching. (The far look has no batched path.)
     */
    public static List<Step> steps() {
        return List.of(new Step("crystals_0", 0, null, null), new Step("crystals_50", 50, null, null), new Step("crystals_100", 100, null, null),
                new Step("crystals_200", 200, null, null), new Step("crystals_200_far", 200, 0, null),
                new Step("crystals_200_unbatched", 200, null, false));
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

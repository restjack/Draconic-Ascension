package dev.restjack.draconicascension.laserdrill;

import org.jetbrains.annotations.Nullable;

/**
 * #469: which box the Laser Drill's Restore area outline shows in the world (the maths; the drawing is the client's
 * {@code RestoreAreaMarks}). Everything comes from the drill's own {@code laser_drill_restore_area} component, which the
 * server already syncs to the client, and the synced {@code restoreAreaMaxSide} config, so there is no packet.
 * <ul>
 *   <li>A running job: its whole box, in the tier colour.</li>
 *   <li>Only the first corner marked and Area on: the box from the first corner to the block the player aims at (just
 *       the corner when the aim is on no block). When a side is wider than {@code restoreAreaMaxSide} the box is cut to
 *       the largest one that fits, towards the aim, and drawn red ({@link Box#tooBig}): the server would refuse it.</li>
 *   <li>Nothing for a box in another dimension, or a first corner while Area is off.</li>
 * </ul>
 */
public final class LaserAreaPreview {
    private LaserAreaPreview() {}

    /** A box of whole blocks, inclusive; {@code tooBig}: the corners asked for a wider box than the limit. */
    public record Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean tooBig) {
        static Box of(LaserRestore.Corner a, LaserRestore.Corner b, boolean tooBig) {
            return new Box(Math.min(a.x(), b.x()), Math.min(a.y(), b.y()), Math.min(a.z(), b.z()),
                    Math.max(a.x(), b.x()), Math.max(a.y(), b.y()), Math.max(a.z(), b.z()), tooBig);
        }

        /** The widest side in columns (x or z), as {@link LaserRestore#side}. */
        public int side() {
            return Math.max(maxX - minX, maxZ - minZ) + 1;
        }
    }

    /** {@code to} moved towards {@code from} until it is at most {@code max} blocks from it (counting both ends). */
    static int clamp(int from, int to, int max) {
        int m = Math.max(1, max) - 1;
        return from + Math.max(-m, Math.min(m, to - from));
    }

    /**
     * The preview between the first corner and the aimed block ({@code aim} null: just the corner). Too wide: cut to
     * {@code maxSide} on x and z (height is free, as on the server) and marked {@link Box#tooBig}.
     */
    public static Box preview(LaserRestore.Corner first, LaserRestore.@Nullable Corner aim, int maxSide) {
        if (aim == null) return Box.of(first, first, false);
        if (LaserRestore.fits(first, aim, maxSide)) return Box.of(first, aim, false);
        LaserRestore.Corner cut = new LaserRestore.Corner(clamp(first.x(), aim.x(), maxSide), aim.y(), clamp(first.z(), aim.z(), maxSide));
        return Box.of(first, cut, true);
    }

    /** A running job's whole box. */
    public static Box job(LaserRestore.Area job) {
        return new Box(job.minX(), job.minY(), job.minZ(), job.maxX(), job.maxY(), job.maxZ(), false);
    }

    /**
     * What the drill shows now: its job's box, else (Area on) the preview from its first corner, else nothing. Only in
     * the dimension {@code dim} the box was marked in.
     */
    public static @Nullable Box shown(LaserRestore.@Nullable Area area, boolean areaOn, String dim, LaserRestore.@Nullable Corner aim, int maxSide) {
        if (area == null || !area.dim().equals(dim)) return null;
        if (area.running()) return job(area);
        return areaOn ? preview(area.a(), aim, maxSide) : null;
    }
}

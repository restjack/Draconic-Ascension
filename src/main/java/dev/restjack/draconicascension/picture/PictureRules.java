package dev.restjack.draconicascension.picture;

/**
 * Job 08, the pure rules for point pictures (snapshots of a point's far side, kept on the player's computer): when a
 * picture is old or the point has moved, when an arrival takes a new one, the short wait before it is taken, the crop
 * that fills a box without stretching, the day/night tint and the slice of the picture each portal cell shows.
 */
public final class PictureRules {
    private PictureRules() {}

    public static final long DAY_MS = 86_400_000L;
    /** A point more than this far (blocks) from where its picture was taken has moved. */
    public static final double MOVED_BLOCKS = 2;
    /** Arrival: wait at least this long (ticks) so the far side has drawn, at most this long, and stay this close. */
    public static final int ARRIVAL_MIN_TICKS = 30, NOW_MIN_TICKS = 2, MAX_TICKS = 200;
    public static final double STAY_BLOCKS = 3;
    /** Picture shape (width : height). */
    public static final int ASPECT_W = 3, ASPECT_H = 2;

    public static final int WAIT = 0, TAKE = 1, GIVE_UP = 2;

    /** Older than {@code staleDays} (0 = never old). */
    public static boolean old(long takenAt, long now, int staleDays) {
        return staleDays > 0 && takenAt > 0 && now - takenAt > staleDays * DAY_MS;
    }

    /** The point is now somewhere else than where the picture was taken (another dimension, or more than 2 blocks). */
    public static boolean moved(String picDim, int px, int py, int pz, String dim, int x, int y, int z) {
        if (picDim == null || picDim.isEmpty() || dim == null || dim.isEmpty()) return false;
        if (!picDim.equals(dim)) return true;
        double dx = px - x, dy = py - y, dz = pz - z;
        return dx * dx + dy * dy + dz * dz > MOVED_BLOCKS * MOVED_BLOCKS;
    }

    /** Arriving at a point takes a picture when it has none, Refresh is on, or the point moved. Never only for age. */
    public static boolean takeOnArrival(boolean has, boolean refresh, boolean moved) {
        return !has || refresh || moved;
    }

    /**
     * One client tick of a pending picture. {@code ticks}: since it was asked for. {@code inDim}: the player is in the
     * point's dimension. {@code distSq}: from where they landed (or stood). {@code firstPerson} and {@code rendered}
     * (every chunk section around has been drawn, as vanilla's world icon checks).
     */
    public static int step(int ticks, int minTicks, boolean inDim, double distSq, boolean firstPerson, boolean rendered) {
        if (ticks >= MAX_TICKS) return GIVE_UP;
        if (!inDim) return WAIT;
        if (distSq > STAY_BLOCKS * STAY_BLOCKS) return GIVE_UP;
        if (ticks < minTicks) return WAIT;
        return firstPerson && rendered ? TAKE : WAIT;
    }

    /** Picture height for a width (3:2), at least 2. */
    public static int height(int width) {
        return Math.max(2, width * ASPECT_H / ASPECT_W);
    }

    /** The middle part of a {@code srcW x srcH} frame that has the picture's shape: {x, y, w, h}. */
    public static int[] centre(int srcW, int srcH) {
        if ((long) srcW * ASPECT_H > (long) srcH * ASPECT_W) {
            int w = srcH * ASPECT_W / ASPECT_H;
            return new int[]{(srcW - w) / 2, 0, w, srcH};
        }
        int h = srcW * ASPECT_H / ASPECT_W;
        return new int[]{0, (srcH - h) / 2, srcW, h};
    }

    /**
     * Texture coordinates {u0, u1, v0, v1} (0-1) so a {@code picW x picH} picture covers a {@code boxW x boxH} box
     * without stretching: the middle is kept, the sides (or top and bottom) are cut.
     */
    public static float[] cover(double picW, double picH, double boxW, double boxH) {
        if (picW <= 0 || picH <= 0 || boxW <= 0 || boxH <= 0) return new float[]{0, 1, 0, 1};
        double pic = picW / picH, box = boxW / boxH;
        if (box < pic) {
            float f = (float) (box / pic);
            return new float[]{0.5F - f / 2, 0.5F + f / 2, 0, 1};
        }
        float f = (float) (pic / box);
        return new float[]{0, 1, 0.5F - f / 2, 0.5F + f / 2};
    }

    /**
     * Brightness for a picture: darker when it is night now and was day when it was taken. Darkness is the level's sky
     * darkness (0 day, 11 night). Only when both the picture's and the viewer's dimensions have a sky; 0.4-1.
     */
    public static float tint(boolean picSky, int darkThen, boolean nowSky, int darkNow) {
        if (!picSky || !nowSky) return 1F;
        float now = 1F - 0.6F * Math.clamp(darkNow, 0, 11) / 11F, then = 1F - 0.6F * Math.clamp(darkThen, 0, 11) / 11F;
        return Math.clamp(now / then, 0.4F, 1F);
    }

    /**
     * Texture U at a point across one portal cell: {@code a} is 0-1 along the world's + direction inside the cell,
     * {@code col} / {@code w} the cell's column from the viewer's left, {@code flipped} as {@code PortalFace.flipped},
     * {@code u0} / {@code u1} the crop.
     */
    public static float u(float a, int col, int w, boolean flipped, float u0, float u1) {
        float f = flipped ? (col + 1 - a) / Math.max(1, w) : (col + a) / Math.max(1, w);
        return u0 + (u1 - u0) * f;
    }

    /** Texture V at height {@code b} (0 bottom - 1 top) of a cell in row {@code row} (from the bottom) of {@code h}. */
    public static float v(float b, int row, int h, float v0, float v1) {
        float up = (row + b) / Math.max(1, h);
        return v1 - (v1 - v0) * up;
    }
}

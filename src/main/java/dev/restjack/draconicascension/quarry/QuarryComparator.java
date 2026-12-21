package dev.restjack.draconicascension.quarry;

/**
 * #520 option 8: what a comparator on the Crystal Quarry (the controller or any casing) reads, a per-quarry setting in
 * Quarry settings:
 * <ul>
 *   <li>{@link #JOB} Job progress (the default, as since #515): 0 with no job, 1 to 14 for the job percent, 15 done
 *       ({@link QuarryMath#comparator}).</li>
 *   <li>{@link #STORE} Power store: the energy store's fill, as vanilla containers read: 0 when empty, else
 *       {@code 1 + floor(stored / size * 14)}, so 1 to 14 while it holds some and 15 only when it is full
 *       ({@link #store}).</li>
 * </ul>
 */
public final class QuarryComparator {
    private QuarryComparator() {}

    public static final int JOB = 0, STORE = 1;
    /** Lang key parts, by mode ({@code screen.draconicascension.quarry.comparator.<key>}). */
    public static final String[] KEYS = {"job", "store"};

    /** A saved or sent mode kept to a known one (anything else: Job progress). */
    public static int load(int mode) {
        return mode == STORE ? STORE : JOB;
    }

    /** The store's reading: 0 empty (or no store), 15 only when full, 1 to 14 between, like a vanilla container. */
    public static int store(long stored, long size) {
        if (stored <= 0 || size <= 0) return 0;
        if (stored >= size) return 15;
        return Math.min(14, 1 + (int) Math.floor((double) stored / size * 14));
    }

    /** The reading in {@code mode}: the job's ({@link QuarryMath#comparator}) or the store's. */
    public static int signal(int mode, boolean job, boolean finished, int percent, long stored, long size) {
        return load(mode) == STORE ? store(stored, size) : QuarryMath.comparator(job, finished, percent);
    }
}

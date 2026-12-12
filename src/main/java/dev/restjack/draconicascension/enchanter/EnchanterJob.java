package dev.restjack.draconicascension.enchanter;

/**
 * #434: one Enchanter job paid over time. Pressing Enchant (or Merge book) takes the XP points at once and starts a
 * job; the station then takes OP from its buffer each tick until {@link #paid} reaches {@link #total}, and only then
 * changes the item. So a step can cost more than the buffer holds. Plain Java (unit-tested), immutable.
 * <p>
 * {@code kind} {@link #ENCHANT} ({@code id} at {@code level}) or {@link #MERGE} (the book in the Book slot; id empty,
 * level 0). {@code xp}: the XP points already taken, given back if the job is cancelled. #435 builds its job list on
 * this.
 */
public record EnchanterJob(int kind, String id, int level, long total, long paid, long xp) {
    public static final int NONE = 0, ENCHANT = 1, MERGE = 2;
    public static final EnchanterJob IDLE = new EnchanterJob(NONE, "", 0, 0, 0, 0);

    public EnchanterJob {
        id = id == null ? "" : id;
        total = Math.max(0, total);
        paid = Math.max(0, Math.min(paid, total));
        xp = Math.max(0, xp);
        if (kind != ENCHANT && kind != MERGE) {
            kind = NONE;
            id = "";
            level = 0;
            total = paid = xp = 0;
        }
    }

    public static EnchanterJob enchant(String id, int level, long op, long xp) {
        return new EnchanterJob(ENCHANT, id, level, op, 0, xp);
    }

    public static EnchanterJob merge(long op, long xp) {
        return new EnchanterJob(MERGE, "", 0, op, 0, xp);
    }

    public boolean active() {
        return kind != NONE;
    }

    /** OP still to pay. */
    public long remaining() {
        return total - paid;
    }

    /** Fully paid: the item can change now. */
    public boolean paidUp() {
        return active() && paid >= total;
    }

    /** How much of {@code available} OP this tick takes: all of it, up to what is left. */
    public long take(long available) {
        return active() ? Math.max(0, Math.min(available, remaining())) : 0;
    }

    /** The job after paying {@code op} more. */
    public EnchanterJob pay(long op) {
        return op <= 0 ? this : new EnchanterJob(kind, id, level, total, paid + op, xp);
    }

    /** 0 to 1; 1 for a free job; -1 when idle (the screen's bar hides). */
    public double fraction() {
        if (!active()) return -1;
        return total <= 0 ? 1 : (double) paid / total;
    }

    /** Whole percent paid, 0 to 100 (100 only when paid up). */
    public int percent() {
        if (!active()) return 0;
        if (paidUp()) return 100;
        return (int) Math.min(99, Math.floor(fraction() * 100));
    }
}

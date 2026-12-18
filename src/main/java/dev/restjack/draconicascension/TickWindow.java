package dev.restjack.draconicascension;

/**
 * #587: a rolling one-second sum by game tick ({@link GameTickIO}): what was added in each of the last {@link #SPAN}
 * whole ticks, averaged a tick. The tick in progress is left out until it is over. One fixed array, nothing allocated.
 */
public final class TickWindow {
    /** Ticks averaged over (one second); one more slot holds the tick in progress. */
    public static final int SPAN = 20;
    private final long[] slots = new long[SPAN + 1];
    private int last;
    private boolean any;

    /** Adds {@code amount} (ignored when not above 0) at game tick {@code tick}. Saturates at {@link Long#MAX_VALUE}. */
    public void add(long amount, int tick) {
        if (amount <= 0) return;
        roll(tick);
        any = true;
        int i = slot(tick);
        slots[i] = slots[i] > Long.MAX_VALUE - amount ? Long.MAX_VALUE : slots[i] + amount;
    }

    /** The amount a tick over the {@link #SPAN} whole ticks before {@code tick}. */
    public long average(int tick) {
        if (!any) return 0;
        roll(tick);
        int skip = slot(tick);
        long sum = 0;
        for (int i = 0; i < slots.length; i++) {
            if (i == skip) continue;
            sum = sum > Long.MAX_VALUE - slots[i] ? Long.MAX_VALUE : sum + slots[i];
        }
        return sum / SPAN;
    }

    private static int slot(int tick) {
        return Math.floorMod(tick, SPAN + 1);
    }

    /** Clears the slots of the ticks since the last one seen, up to {@code tick} (all of them after a long gap or a reset). */
    private void roll(int tick) {
        if (!any) {
            last = tick;
            return;
        }
        int gap = tick - last;
        if (gap == 0) return;
        if (gap < 0 || gap > SPAN) java.util.Arrays.fill(slots, 0);
        else for (int t = last + 1; t <= tick; t++) slots[slot(t)] = 0;
        last = tick;
    }
}

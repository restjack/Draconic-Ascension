package dev.restjack.draconicascension;

/**
 * #426: a block's once-a-second timer, started at a phase from its position so that many blocks placed on the same tick
 * do their second's work on different ticks (the server bench saw one tick of 12-18 ms when 200 did it at once).
 * {@link #soon} asks for the next tick's run (a channel change) without moving the phase: the old way set the timer to
 * 19, which put every block changed on one tick (a bind, a paste) in step for good. Plain Java, tested.
 */
public final class SecondClock {
    /** Ticks in a second. */
    public static final int PERIOD = 20;

    private int timer;
    private boolean soon;

    /** A timer whose phase comes from {@code hash} (a block position's {@code hashCode()}). */
    public SecondClock(int hash) {
        timer = phase(hash);
    }

    /** The start phase for {@code hash}, 0 to {@link #PERIOD} - 1. */
    public static int phase(int hash) {
        return Math.floorMod(hash, PERIOD);
    }

    /** Run the second's work on the next tick as well, keeping the phase. */
    public void soon() {
        soon = true;
    }

    /** One tick: true when the second's work is due (its phase came round, or {@link #soon} was asked). */
    public boolean tick() {
        boolean due = ++timer >= PERIOD;
        if (due) timer = 0;
        if (soon) {
            soon = false;
            return true;
        }
        return due;
    }
}

package dev.restjack.draconicascension.weave;

/**
 * The redstone card's logic (#80), plain Java: a colour's strength is the strongest In card on it (like dust), worked
 * out once per network from the In cards only, so it never feeds back round the Weave. An Out card turns that strength
 * into its output: Invert, then a threshold (on at N, gives 15), then toggle (flip on each rising edge) or pulse (one
 * pulse of N ticks on each on / off change), then a delay. One pending change per card: a change inside the delay
 * replaces the one waiting (short blips inside the delay are dropped). A clock guard holds a card that changes more
 * than {@code limit} times in one second (20 ticks) until the next second.
 */
public final class RedstoneChannels {
    private RedstoneChannels() {}

    public static final int MAX_DELAY = 40, MAX_PULSE = 40;

    /** Strongest wins: offer one In card's strength to its colour. */
    public static void offer(int[] channels, int colour, int strength) {
        if (colour >= 0 && colour < channels.length) channels[colour] = Math.max(channels[colour], Math.clamp(strength, 0, 15));
    }

    /** What an In card puts on its colour. */
    public static int in(int reading, boolean invert) {
        int r = Math.clamp(reading, 0, 15);
        return invert ? 15 - r : r;
    }

    /**
     * An Out card's settings. threshold 0 = off (passes the strength); pulse 0 = steady output; delay in ticks; power
     * (#187) 0 = the strength as it is, 1..15 = that level whenever the output is on.
     */
    public record Out(boolean invert, int threshold, boolean toggle, int pulse, int delay, int power) {
        public Out {
            threshold = Math.clamp(threshold, 0, 15);
            pulse = Math.clamp(pulse, 0, MAX_PULSE);
            delay = Math.clamp(delay, 0, MAX_DELAY);
            power = Math.clamp(power, 0, 15);
        }

        public Out(boolean invert, int threshold, boolean toggle, int pulse, int delay) {
            this(invert, threshold, toggle, pulse, delay, 0);
        }

        /** The level given while on (toggle and pulse): the power level, or 15. */
        public int onLevel() {
            return power > 0 ? power : 15;
        }
    }

    /** Runtime of one Out card. Saved with the I/O so outputs, toggles and waits survive a reload. */
    public static final class State {
        public int output, target = -1, lastLevel;
        public boolean toggled, held;
        public long pendingAt = -1, pulseEnd = -1, window = Long.MIN_VALUE;
        public int pendingValue, changes;

        /** The tick {@link #tick} must run next, or -1. */
        public long nextWake() {
            long w = -1;
            for (long t : new long[]{pendingAt, pulseEnd, held ? window + 20 : -1})
                if (t >= 0 && (w < 0 || t < w)) w = t;
            return w;
        }
    }

    /** The strength after Invert and the threshold. */
    public static int level(int strength, Out s) {
        int v = s.invert() ? 15 - Math.clamp(strength, 0, 15) : Math.clamp(strength, 0, 15);
        if (s.threshold() > 0) v = v >= s.threshold() ? 15 : 0;
        return s.power() > 0 && v > 0 ? s.power() : v;
    }

    /**
     * The colour's strength is now {@code strength}. Updates the card's target, starts a delay or pulse, and applies it
     * at once when there is no delay. {@code clockLimit} changes per second (0 = no guard). Returns the tick to wake up
     * for (see {@link State#nextWake}).
     */
    public static long feed(Out s, State st, int strength, long now, int clockLimit) {
        int lv = level(strength, s);
        boolean rising = lv > 0 && st.lastLevel <= 0;
        int t = s.toggle() ? ((st.toggled ^ rising) ? s.onLevel() : 0) : lv;
        if (t == st.target) {
            st.lastLevel = lv;
            return st.nextWake();
        }
        if (!guard(st, now, clockLimit)) return st.nextWake(); // held: lastLevel stays, so the change is seen again later
        if (s.toggle() && rising) st.toggled = !st.toggled;
        st.lastLevel = lv;
        int prev = st.target;
        st.target = t;
        if (s.pulse() > 0) {
            if (prev >= 0 && (t > 0) != (prev > 0)) {
                st.pendingAt = now + s.delay();
                st.pendingValue = s.onLevel();
            }
        } else {
            st.pendingAt = now + s.delay();
            st.pendingValue = t;
        }
        tick(s, st, now);
        return st.nextWake();
    }

    /** Applies a due change or ends a pulse. True when the output changed. */
    public static boolean tick(Out s, State st, long now) {
        int before = st.output;
        if (st.pendingAt >= 0 && now >= st.pendingAt) {
            st.output = st.pendingValue;
            st.pendingAt = -1;
            if (s.pulse() > 0 && st.output > 0) st.pulseEnd = now + s.pulse();
        }
        if (st.pulseEnd >= 0 && now >= st.pulseEnd) {
            st.output = 0;
            st.pulseEnd = -1;
        }
        if (st.held && now >= st.window + 20) st.held = false;
        return st.output != before;
    }

    /** Counts a change in this second; false (and held) once there were more than {@code limit}. */
    static boolean guard(State st, long now, int limit) {
        if (limit <= 0) return true;
        if (now >= st.window + 20 || now < st.window) {
            st.window = now;
            st.changes = 0;
            st.held = false;
        }
        if (st.changes >= limit) {
            st.held = true;
            return false;
        }
        st.changes++;
        return true;
    }
}

package dev.restjack.draconicascension.weave;

import java.util.List;

/**
 * Weave logic cards (#670), plain Java so they can be unit-tested. A logic card sits in a Weave I/O's logic slot and
 * works on the network's redstone channels only: it reads one or two input colours and writes one output colour (15 on,
 * 0 off), which joins the colour's strength like an In side (strongest wins). The gates: AND, OR, XOR, NOT, Timer
 * (on for half its period, an optional enable colour), Counter (counts rising edges, on at its target, an optional
 * reset colour), Compare (the input's strength against a number or a second colour) and Latch (set and reset colours;
 * reset wins).
 * <p>{@link #pass} runs the cards of a network once per network pass in a fixed order. A card reads the colours as
 * they are at its turn (the cards before it this pass, the cards after it from the last pass), so a chain in order
 * settles in one pass and a loop settles on the next pass (the pass says so, and the network runs again next tick).
 * A card whose output would change more than the clock limit times in one second is held until the next second, so a
 * loop can never update every tick for long. Only the first {@code cap} cards of a network run each pass.
 */
public final class WeaveGates {
    private WeaveGates() {}

    public enum Gate {
        AND, OR, XOR, NOT, TIMER, COUNTER, COMPARE, LATCH;

        /** Lang and save id: "and", "timer". */
        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public static Gate byId(String id) {
            for (Gate g : values()) if (g.id().equals(id)) return g;
            return AND;
        }

        /** Takes a second colour (B): AND, OR and XOR need it; Timer (enable), Counter (reset), Compare (other) and Latch (reset) may. */
        public boolean usesB() {
            return this != NOT;
        }

        /** B can be left empty (none). */
        public boolean bOptional() {
            return this == TIMER || this == COUNTER || this == COMPARE || this == LATCH;
        }

        /** Has a number: the Timer's period, the Counter's target, the Compare's value. */
        public boolean hasNumber() {
            return this == TIMER || this == COUNTER || this == COMPARE;
        }

        /** Keeps state between passes (saved with the I/O). */
        public boolean stateful() {
            return this == TIMER || this == COUNTER || this == LATCH;
        }
    }

    /** No colour (an optional B left empty). */
    public static final int NONE = -1;
    public static final int TIMER_MIN = 2, TIMER_MAX = 1200, COUNT_MAX = 1000;
    /** Compare ops, in the screen's order. */
    public static final int GT = 0, GE = 1, EQ = 2, LE = 3, LT = 4, OPS = 5;
    public static final String[] OP_SIGNS = {">", ">=", "=", "<=", "<"};
    /** Logic slots on a Weave I/O by tier, Drake..Chaotic (a Creative I/O reads Chaotic). A Weave Tap and a Relay have none. */
    public static final int[] SLOTS = {2, 4, 6, 8};
    /** The default cap of logic cards run per network per pass (server config {@code logicCardsPerPass}). */
    public static final int DEFAULT_CAP = 64, CAP_MAX = 1024;
    public static final int ON = 15;

    public static int slots(int tier) {
        return SLOTS[WeaveLogic.tier(tier)];
    }

    public static int defaultNumber(Gate g) {
        return switch (g) {
            case TIMER -> 20;
            case COUNTER -> 4;
            case COMPARE -> 8;
            default -> 0;
        };
    }

    public static int clampNumber(Gate g, int n) {
        return switch (g) {
            case TIMER -> Math.clamp(n, TIMER_MIN, TIMER_MAX);
            case COUNTER -> Math.clamp(n, 1, COUNT_MAX);
            case COMPARE -> Math.clamp(n, 0, 15);
            default -> 0;
        };
    }

    /**
     * A card's settings (kept on the card item): the gate, input colours A and B (dye ids; B {@link #NONE} when empty),
     * the output colour, the number (Timer period in ticks, Counter target, Compare value) and the Compare op.
     */
    public record Settings(Gate gate, int a, int b, int out, int n, int op) {
        public static final Settings DEFAULT = new Settings(Gate.AND, 14, 11, 13, 0, GE);

        public Settings {
            a = Math.clamp(a, 0, 15);
            b = gate.usesB() ? Math.clamp(b, gate.bOptional() ? NONE : 0, 15) : NONE;
            out = Math.clamp(out, 0, 15);
            n = clampNumber(gate, n);
            op = Math.floorMod(op, OPS);
        }

        /** Another gate: colours stay (B gets a colour when the new gate needs one), the number goes to that gate's default. */
        public Settings withGate(Gate g) {
            int nb = b;
            if (g.usesB() && !g.bOptional() && nb < 0) nb = a == 11 ? 14 : 11;
            return new Settings(g, a, nb, out, defaultNumber(g), op);
        }

        public Settings withA(int c) { return new Settings(gate, c, b, out, n, op); }
        public Settings withB(int c) { return new Settings(gate, a, c, out, n, op); }
        public Settings withOut(int c) { return new Settings(gate, a, b, c, n, op); }
        public Settings withNumber(int v) { return new Settings(gate, a, b, out, v, op); }
        public Settings withOp(int v) { return new Settings(gate, a, b, out, n, v); }

        /** Every colour this card uses (inputs and output), as a bit mask. */
        public int mask() {
            int m = 1 << a | 1 << out;
            if (b >= 0) m |= 1 << b;
            return m;
        }
    }

    /** A card's runtime, saved with the I/O: its output, what it read last, the count, the latch, the timer's start and the clock guard. */
    public static final class State {
        public int output, count, readA, readB;
        public boolean lastA, latch, held;
        /** Not run this pass: over the network's cap (or the switch is off). Not saved. */
        public boolean capped;
        public long start = -1, window = Long.MIN_VALUE;
        public int changes;

        public void reset() {
            output = count = readA = readB = 0;
            lastA = latch = held = capped = false;
            start = -1;
            window = Long.MIN_VALUE;
            changes = 0;
        }
    }

    /** One logic slot's card. */
    public static final class Card {
        public Settings s;
        public final State st = new State();
        /** #685: the card's id for the Logic view (not saved; never reused while the server runs), so a click names it, not its slot. */
        public final int id = IDS.incrementAndGet();
        private static final java.util.concurrent.atomic.AtomicInteger IDS = new java.util.concurrent.atomic.AtomicInteger();

        public Card(Settings s) {
            this.s = s;
        }
    }

    /** #685: the first {@code n} colours in channel order, those not in {@code used} first. */
    public static int[] spare(int n, int used) {
        int[] r = new int[Math.max(0, Math.min(n, WeaveLogic.ORDER.length))];
        int k = 0;
        for (int pass = 0; pass < 2; pass++)
            for (int j = 0; j < r.length; j++) {
                int c = WeaveLogic.ORDER[j];
                if (((used >> c & 1) == 0) == (pass == 0)) r[k++] = c;
            }
        return r;
    }

    /**
     * #685: {@code s} with each colour that is not {@code allowed} moved to the next of {@code spare} (one colour always
     * moves to the same one, so two ends on one colour stay together). B's "none" stays.
     */
    public static Settings fit(Settings s, java.util.function.IntPredicate allowed, int[] spare) {
        int[] to = new int[16];
        java.util.Arrays.fill(to, -1);
        int[] next = {0};
        java.util.function.IntUnaryOperator move = c -> {
            if (c < 0 || allowed.test(c) || spare.length == 0) return c;
            if (to[c] < 0) to[c] = spare[Math.min(next[0]++, spare.length - 1)];
            return to[c];
        };
        int a = move.applyAsInt(s.a()), b = move.applyAsInt(s.b()), out = move.applyAsInt(s.out());
        return new Settings(s.gate(), a, b, out, s.n(), s.op());
    }

    // ------------------------------------------------------------------ the gates

    public static boolean gate(Gate g, boolean a, boolean b) {
        return switch (g) {
            case AND -> a && b;
            case OR -> a || b;
            case XOR -> a ^ b;
            case NOT -> !a;
            default -> false;
        };
    }

    public static boolean compare(int op, int x, int y) {
        return switch (op) {
            case GT -> x > y;
            case GE -> x >= y;
            case EQ -> x == y;
            case LE -> x <= y;
            default -> x < y;
        };
    }

    /** Ticks a Timer stays on in each period: half of it (at least one). */
    public static int timerOn(int period) {
        return Math.max(1, period / 2);
    }

    /** A Timer started at {@code start} is on at {@code now}: the first half of each period. */
    public static boolean timerLit(int period, long start, long now) {
        return Math.floorMod(now - start, period) < timerOn(period);
    }

    /** The next tick a Timer started at {@code start} turns on or off. */
    public static long timerNext(int period, long start, long now) {
        long p = Math.floorMod(now - start, period);
        int on = timerOn(period);
        return now + (p < on ? on - p : period - p);
    }

    /**
     * One card's step with input strengths {@code a} and {@code b} (b 0 when the card has none): updates its state and
     * its output. True when the output changed. A Timer is never held: its own period bounds how often it changes.
     */
    public static boolean step(Settings s, State st, int a, int b, long now, int clockLimit) {
        a = Math.clamp(a, 0, 15);
        b = s.b() < 0 ? 0 : Math.clamp(b, 0, 15);
        st.readA = a;
        st.readB = b;
        boolean on = a > 0, second = b > 0, want;
        switch (s.gate()) {
            case TIMER -> {
                boolean enabled = s.b() < 0 || second;
                if (!enabled) {
                    st.start = -1;
                    want = false;
                } else {
                    if (st.start < 0) st.start = now;
                    want = timerLit(s.n(), st.start, now);
                }
            }
            case COUNTER -> {
                if (second) st.count = 0; // reset wins
                else if (on && !st.lastA) st.count = Math.min(s.n(), st.count + 1);
                want = st.count >= s.n();
            }
            case COMPARE -> want = compare(s.op(), a, s.b() >= 0 ? b : s.n());
            case LATCH -> {
                if (second) st.latch = false; // reset wins
                else if (on) st.latch = true;
                want = st.latch;
            }
            default -> want = gate(s.gate(), on, second);
        }
        st.lastA = on;
        int v = want ? ON : 0;
        if (v == st.output) return false;
        if (s.gate() != Gate.TIMER && !guard(st, now, clockLimit)) return false;
        st.output = v;
        return true;
    }

    /** Counts an output change in this second; false (and held) once there were {@code limit} already (0 = no guard). */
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

    /** The tick this card must run again by itself (a Timer's next turn, a held card's next second), or -1. */
    public static long nextWake(Settings s, State st, long now) {
        long w = -1;
        if (s.gate() == Gate.TIMER && st.start >= 0) w = timerNext(s.n(), st.start, now);
        if (st.held) {
            long h = Math.max(now + 1, st.window + 20);
            w = w < 0 ? h : Math.min(w, h);
        }
        return w;
    }

    // ------------------------------------------------------------------ one network pass

    /**
     * Runs {@code cards} (in their fixed order) on {@code ch}: the colours from the network's In sides and threads; on
     * return it also holds the cards' outputs (strongest wins). Cards past {@code cap} don't run and give 0
     * ({@link State#capped}). Returns true when a card's inputs changed after its turn (a loop, or a card that feeds an
     * earlier one): the network should run again next tick.
     */
    public static boolean pass(List<Card> cards, int[] ch, long now, int cap, int clockLimit) {
        if (cards.isEmpty()) return false;
        int[] base = ch.clone();
        int n = cards.size();
        for (int k = 0; k < n; k++) {
            State st = cards.get(k).st;
            st.capped = k >= cap;
            if (st.capped) st.output = 0;
            else RedstoneChannels.offer(ch, cards.get(k).s.out(), st.output);
        }
        for (Card c : cards) {
            if (c.st.capped) continue;
            if (step(c.s, c.st, ch[c.s.a()], c.s.b() >= 0 ? ch[c.s.b()] : 0, now, clockLimit)) ch[c.s.out()] = strength(cards, base, c.s.out());
        }
        for (Card c : cards) {
            if (c.st.capped) continue;
            if (ch[c.s.a()] != c.st.readA || (c.s.b() >= 0 ? ch[c.s.b()] : 0) != c.st.readB) return true;
        }
        return false;
    }

    /** Colour {@code colour}'s strength: its In sides' and every running card's output on it. */
    private static int strength(List<Card> cards, int[] base, int colour) {
        int v = base[colour];
        for (Card c : cards) if (!c.st.capped && c.s.out() == colour) v = Math.max(v, c.st.output);
        return v;
    }

    /** All outputs off (the switch is off): true when one was on. */
    public static boolean off(List<Card> cards) {
        boolean was = false;
        for (Card c : cards) {
            was |= c.st.output > 0;
            c.st.output = 0;
            c.st.capped = true;
        }
        return was;
    }
}

package dev.restjack.draconicascension.quarry;

/**
 * #511 part 3: the Crystal Quarry's animation, the plain maths (no game classes, so it is unit tested). The client draws
 * it ({@code quarry.client.QuarryFrameFx}); the server only sends the small state it needs ({@link QuarryTile}: the piece
 * being mined, how far it is in {@value #FILL_STEPS} steps, a low-power flag, each head's block, and ore and finish
 * events).
 * <p>
 * #521: the client draws the "Swarm" look ({@link QuarrySwarm}) in place of the old frame (pylons, rails, gantry, scan,
 * fold and walk), whose maths is gone; this class keeps the shared numbers: the sync gaps, the colours, the Beacon's
 * colour ({@link #beaconRgb}) and the finish beacon's {@value #BEACON_TICKS} ticks.
 */
public final class QuarryFrame {
    private QuarryFrame() {}

    /** Client setting "Quarry animation": FULL (default), LIGHT (no sparks, a plain link arc home, #558) or OFF (each head's beam only). */
    public enum Look {
        FULL, LIGHT, OFF;

        public static final Look DEFAULT = FULL;

        /** The extras (Full only): sparks, ore flash, finish beam. */
        public boolean extras() {
            return this == FULL;
        }
    }

    // ------------------------------------------------------------------ server: what it sends, and how often

    /** Piece progress is sent in this many steps (0 to this), so a working quarry syncs it a few times a piece. */
    public static final int FILL_STEPS = 16;
    /** Fewest ticks between two progress or power-flag updates of one quarry (a fast Creative quarry would change it every tick). */
    public static final int SYNC_GAP = 40;
    /** Fewest ticks between two ore flashes of one quarry; ores found in between show no flash. */
    public static final int ORE_GAP = 10;
    /** Ore flashes go to players this close (blocks) to the ore. */
    public static final double FX_RANGE = 128;

    /**
     * #526: each head's block goes to the players near at most every this many ticks, and only when one changed (a
     * working quarry: 4 small packets a second); a head that mined nothing for {@value #HEAD_IDLE} ticks has none.
     */
    public static final int HEAD_GAP = 5, HEAD_IDLE = 40;
    /** #526: no block for this head (idle, waiting, or done). */
    public static final long NO_HEAD = Long.MIN_VALUE;
    /** #526: a mined block's break effect and sound, at most once every this many ticks a head (the style guide's repeat gap). */
    public static final int BREAK_GAP = 10;
    /** #526: break effects go to players this close (blocks) to the block. */
    public static final double BREAK_RANGE = 48;

    /**
     * #526: the block each of {@code heads} heads shows now: the last it mined ({@code at}, {@link #NO_HEAD} for none) if
     * it mined it within {@link #HEAD_IDLE} ticks of {@code now} ({@code when}: the game time it did), else none.
     */
    public static long[] headBlocks(long[] at, long[] when, int heads, long now) {
        long[] out = new long[Math.max(0, Math.min(heads, Math.min(at.length, when.length)))];
        for (int h = 0; h < out.length; h++) out[h] = at[h] != NO_HEAD && now - when[h] <= HEAD_IDLE && now >= when[h] ? at[h] : NO_HEAD;
        return out;
    }

    /**
     * #557: which heads' block break effect rides in this heads update, so the particles and sound play on the very block
     * the beams aim at: per head, the state id of the block it last mined ({@code state}, 0 none) when that head has a
     * block in this update ({@code at}) and its last break effect ({@code sent}) is {@link #BREAK_GAP} ticks old; else 0.
     */
    public static int[] breaksWith(long[] at, int[] state, long[] sent, long now) {
        int[] out = new int[at.length];
        for (int h = 0; h < at.length; h++)
            if (at[h] != NO_HEAD && h < state.length && h < sent.length && state[h] != 0 && due(now, sent[h], BREAK_GAP)) out[h] = state[h];
        return out;
    }

    /** #557: how far a head's beam point goes toward its block each client tick (a share of what is left). */
    public static final double AIM_EASE = 0.6;
    /** #557: closer than this (blocks) the beam point is on its block. */
    public static final double AIM_SNAP = 0.05;

    /**
     * #557: one client tick of a head's beam point, {@code from} toward {@code to} (one axis): {@link #AIM_EASE} of the
     * way, so it glides from block to block yet is on the new block (within a tenth of a block for a jump of up to 8)
     * before the next update {@link #HEAD_GAP} ticks later; on it once within {@link #AIM_SNAP}.
     */
    public static double aimStep(double from, double to) {
        double d = to - from;
        return Math.abs(d) <= AIM_SNAP ? to : from + d * AIM_EASE;
    }

    /** Is an event or update {@code gap} ticks after the last one ({@code last}; {@link Long#MIN_VALUE}: never) due at {@code now}? */
    public static boolean due(long now, long last, int gap) {
        return last == Long.MIN_VALUE || now - last >= gap || now < last;
    }

    /**
     * How far a piece is, 0 to {@link #FILL_STEPS}: the layers done from {@code top} down to {@code bottom}, the layer at
     * {@code y} counted by its cells done ({@code cell} of {@code cells}). Not started ({@code top} below {@code bottom}): 0.
     */
    public static int fillStep(int top, int bottom, int y, int cell, int cells) {
        int layers = top - bottom + 1;
        if (layers <= 0 || cells <= 0) return 0;
        double done = (top - y) + Math.max(0, Math.min(cells, cell)) / (double) cells;
        return Math.max(0, Math.min(FILL_STEPS, (int) Math.floor(done / layers * FILL_STEPS)));
    }

    /**
     * Low power, with a gap so the flag does not flicker: low below {@value #LOW_SECONDS} seconds of mining in store,
     * back to normal above twice that. Free (Creative, {@code cost} 0) is never low.
     */
    public static boolean lowPower(boolean wasLow, long stored, long cost, double blocksPerSecond) {
        if (cost <= 0) return false;
        double second = cost * Math.max(0.05, blocksPerSecond);
        return wasLow ? stored < second * LOW_SECONDS * 2 : stored < second * LOW_SECONDS;
    }

    public static final int LOW_SECONDS = 5;

    // ------------------------------------------------------------------ client: colours

    /** The Swarm's colours: working (DA purple), low power (orange), finished (green); and the beams' laser colour. */
    public static final int PURPLE = 0x9A4DFF, ORANGE = 0xFF8A1A, GREEN = 0x4DFF6A, LASER = 0xFF5A2A;

    /** #574: a head putting land back (Restore): teal, apart from mining's purple, low power's amber and done's green. */
    public static final int TEAL = 0x2EE6C8;

    /**
     * #574: the colour of one head's shards, beams and arc: teal while it puts land back, else the swarm's colour
     * {@code base} ({@link QuarrySwarm#rgb}); finished and low power keep theirs, so green and amber still read.
     */
    public static int headRgb(int base, boolean restoring, boolean low, boolean finishing) {
        return restoring && !low && !finishing ? TEAL : base;
    }

    /** #574: the head's own beam in Off and a put-back block's beam: teal while restoring, else the laser colour. */
    public static int laserRgb(boolean restoring) {
        return restoring ? TEAL : LASER;
    }

    /** #574: the heads are at work (their beams show): mining, or putting land back. */
    public static boolean working(QuarryMath.State s) {
        return s == QuarryMath.State.RUNNING || s == QuarryMath.State.RESTORING;
    }

    /** #535: the Beacon's red, for a problem. */
    public static final int RED = 0xFF3A3A;

    /**
     * #535: the Beacon's colour in state {@code s}, #521's status colours: violet while it works, amber while it waits
     * (low power, no power, waiting for blocks, stopped, a redstone pause), red for a problem (blocked, storage full),
     * green when the job is done.
     */
    public static int beaconRgb(QuarryMath.State s, boolean lowPower) {
        return switch (s) {
            case FINISHED -> GREEN;
            case OUTPUT_FULL, PROTECTED, BORDER, FEATURE_OFF, NOT_FORMED -> RED;
            case RUNNING, LOADING, RESTORING -> lowPower ? ORANGE : PURPLE;
            default -> ORANGE;
        };
    }

    // ------------------------------------------------------------------ client: the finish beacon and easing

    /** On finish the beacon shows this many ticks. */
    public static final int BEACON_TICKS = 200;

    /** Smooth 0..1 (ease in and out). */
    public static float ease(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }
}

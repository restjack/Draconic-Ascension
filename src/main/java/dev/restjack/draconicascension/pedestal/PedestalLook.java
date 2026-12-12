package dev.restjack.draconicascension.pedestal;

/**
 * #429: the Portal Pedestal's idle look. While no portal is open or loading, the pedestal draws a simpler look (no
 * turning Advanced Dislocator, only the thin floor ring line); the full look fades back in over {@link #FADE_TICKS}
 * when a portal starts loading, and fades out the same way when the last one closes. Plain maths (no Minecraft), so it
 * is unit-tested ({@code PedestalLookTest}); the client tile keeps the fade's start, the renderer asks {@link #amount}.
 */
public final class PedestalLook {
    /** The fade, in ticks (half a second). */
    public static final int FADE_TICKS = 10;
    /** No change seen since the tile was loaded: the look is settled (no fade). */
    public static final double SETTLED = Double.NEGATIVE_INFINITY;

    private PedestalLook() {}

    /**
     * How much of the full look shows: 0 idle, 1 full. {@code active} is "a portal is open or loading" (the synced
     * flags), {@code start} the fade's start ({@link #start}) and {@code now} the game time in ticks (partial ticks in).
     */
    public static float amount(boolean active, double start, double now) {
        float f = start == SETTLED ? 1 : (float) Math.clamp((now - start) / FADE_TICKS, 0, 1);
        return active ? f : 1 - f;
    }

    /**
     * The fade's start after a sync. {@code first}: the tile's first sync since it was loaded (its old flags are only
     * defaults), so the look is settled at once, with no fade on chunk load. A change starts a fade from wherever the
     * look is now, so opening and closing quickly never jumps; no change keeps {@code old}.
     */
    public static double start(boolean first, boolean was, boolean active, double old, double now) {
        if (first) return SETTLED;
        if (was == active) return old;
        float a = amount(was, old, now);
        return now - (active ? a : 1 - a) * FADE_TICKS;
    }

    /** The Dislocator's size while it fades: an eased 0-1 (smoothstep), so it grows in and shrinks away softly. */
    public static float ease(float amount) {
        float x = Math.clamp(amount, 0, 1);
        return x * x * (3 - 2 * x);
    }
}

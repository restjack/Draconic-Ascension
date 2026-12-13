package dev.restjack.draconicascension.fusion;

/**
 * The Fusion Conductor crystal's slow pulse (#70 leftovers; since #174 only the far / "Animated crystals" off look, the
 * crystal shader draws it up close): DA's facet texture in place of an animated shader, so the
 * crystal breathes from grey 0.82 to white and back about every 8 seconds. Stepped, so the renderer keeps
 * {@link #STEPS} cached copies of the crystal instead of one per frame. Pure maths (no client classes) for the unit test.
 */
public final class ConductorPulse {
    /** Brightness steps; each is one cached copy of the crystal. */
    public static final int STEPS = 8;

    private ConductorPulse() {}

    /** 0.82 .. 1.0 in {@link #STEPS} steps; {@code time} in ticks. */
    public static float of(float time) {
        int step = Math.round((float) (Math.sin(time / 25F) * 0.5 + 0.5) * (STEPS - 1));
        return 0.82F + 0.18F * step / (STEPS - 1);
    }
}

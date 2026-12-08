package dev.restjack.draconicascension.client;

import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.solar.SolarLogic;
import dev.restjack.draconicascension.ward.WardLogic;

/**
 * The status glow in a crystal's core (#97, owner's rule 2026-12-07). Every crystal keeps its tier colour, the same as
 * the held item, whatever it is doing. Its state shows only as a small glow in its core: <b>steady</b> while it runs,
 * <b>pulsing amber</b> while its power is low, <b>none</b> while it is off. Jade says the same in words (the #138
 * status lines). Items never glow: they show the placed crystal's idle look.
 * <p>
 * One mapping per crystal block turns its synced state into a {@link Glow}, and {@link #argb} gives the colour to draw;
 * {@link StatusGlowRenderer} draws it. Plain Java (no Minecraft classes): unit tested.
 */
public final class StatusGlow {
    private StatusGlow() {}

    /** What the core shows. */
    public enum Glow {
        /** Off, stopped or not linked: no glow. */
        NONE,
        /** Running: a steady glow in a light tint of the crystal's colour. */
        STEADY,
        /** Power is low: a pulsing amber glow. */
        LOW
    }

    /** The low-power amber (the status box's "waiting" colour family). */
    public static final int AMBER = 0xFFAA20;
    /** Steady glow strength and the low pulse's range (alpha 0..1); the pulse takes {@value #PULSE_SECONDS} s. */
    static final float STEADY_ALPHA = 0.6F, LOW_MIN = 0.15F, LOW_MAX = 0.8F, PULSE_SECONDS = 1.25F;

    // ------------------------------------------------------------------ state -> glow, one per crystal

    /** Ward Crystal: running = steady, low power = amber, down (no power) or off = none. */
    public static Glow ward(int state) {
        return switch (state) {
            case WardLogic.RUN -> Glow.STEADY;
            case WardLogic.LOW -> Glow.LOW;
            default -> Glow.NONE;
        };
    }

    /**
     * Field Crystal, as its status line reads ({@code FieldLogic.status}): stopped by redstone = none; buffer empty =
     * amber while a link could feed it, none with no link; otherwise steady.
     */
    public static Glow field(boolean redstoneStop, boolean empty, boolean linked) {
        if (redstoneStop) return Glow.NONE;
        if (empty) return linked ? Glow.LOW : Glow.NONE;
        return Glow.STEADY;
    }

    /** Solar Crystal: steady while it makes power (day, night floor, dark rate); none when idle or stopped. It uses no power, so never amber. */
    public static Glow solar(int status) {
        return switch (status) {
            case SolarLogic.RUN, SolarLogic.NIGHT, SolarLogic.DARK -> Glow.STEADY;
            default -> Glow.NONE;
        };
    }

    /**
     * Rift Crystal and Void: offline (no channel, no access, switched off, redstone) = none; online but starved of power
     * ("no power", "buffer empty", "no input") = amber; any other online state = steady. The Void always runs.
     */
    public static Glow rift(boolean online, String status) {
        if ("void".equals(status)) return Glow.STEADY;
        if (!online || "forbidden".equals(status)) return Glow.NONE;
        return switch (status == null ? "" : status) {
            case "no_power", "empty", "no_input" -> Glow.LOW;
            default -> Glow.STEADY;
        };
    }

    /** Crystal Network Monitor: steady while linked to a network (Jade: "N crystals ..."), none when not linked. Uses no power. */
    public static Glow monitor(boolean linked) {
        return linked ? Glow.STEADY : Glow.NONE;
    }

    /** Crystal Weave: steady while any colour is on, none when idle. Uses no power. */
    public static Glow weave(boolean anyOn) {
        return anyOn ? Glow.STEADY : Glow.NONE;
    }

    /**
     * Portal Pedestal orb (#167, {@code PedestalLogic.powerState}): filling = steady, low (less than one opening stored) =
     * amber, not linked (nothing feeds it) = none. The orb keeps its tier colour in every state.
     */
    public static Glow pedestal(int powerState) {
        return switch (powerState) {
            case PedestalLogic.FILLING -> Glow.STEADY;
            case PedestalLogic.LOW -> Glow.LOW;
            default -> Glow.NONE;
        };
    }

    // ------------------------------------------------------------------ look

    /** Glow strength at this time (seconds): 0 for none, fixed for steady, a smooth pulse for low. */
    public static float alpha(Glow glow, float seconds) {
        return switch (glow) {
            case NONE -> 0F;
            case STEADY -> STEADY_ALPHA;
            case LOW -> {
                float wave = 0.5F + 0.5F * (float) Math.sin(seconds * Math.PI * 2 / PULSE_SECONDS);
                yield LOW_MIN + (LOW_MAX - LOW_MIN) * wave;
            }
        };
    }

    /** Glow colour (0xRRGGBB): a light tint of the crystal's own colour when steady, amber when low, 0 for none. */
    public static int rgb(Glow glow, int crystalRgb) {
        return switch (glow) {
            case NONE -> 0;
            case STEADY -> mix(crystalRgb & 0xFFFFFF, 0xFFFFFF, 0.5F);
            case LOW -> AMBER;
        };
    }

    /**
     * The colour to draw (ARGB, the same way the Pedestal's halo takes it); 0 = draw nothing. Call during extraction and
     * keep the result in the render state.
     */
    public static int argb(Glow glow, int crystalRgb, float seconds) {
        float a = alpha(glow, seconds);
        if (a <= 0.01F) return 0;
        return Math.round(a * 255) << 24 | rgb(glow, crystalRgb);
    }

    /** Float RGB (0..1, as the crystal shaders take it) to 0xRRGGBB. */
    public static int pack(float r, float g, float b) {
        return channel(r) << 16 | channel(g) << 8 | channel(b);
    }

    private static int channel(float f) {
        return Math.round(255 * Math.max(0F, Math.min(1F, f)));
    }

    static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | bl;
    }
}

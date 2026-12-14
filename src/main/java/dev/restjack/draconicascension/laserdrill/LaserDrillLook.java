package dev.restjack.draconicascension.laserdrill;

import java.util.List;
import java.util.Random;

/**
 * The Crystal Laser Drill's look in numbers (#375 part 5), plain Java so it is unit tested: where the crystal and its two
 * rings sit on the item and how fast they turn, how the held beam sways and swells with movement, the Chaotic drill's
 * red arcs, the area outline's box and the hum's pitch and volume. The client classes ({@code client/LaserDrillItemRenderer},
 * {@code client/DrillBeams}, {@code client/DrillMarks}, {@code client/DrillHum}) only draw what this works out; they
 * read the time through {@code ScreenClock} and hand it in.
 */
public final class LaserDrillLook {
    private LaserDrillLook() {}

    // ------------------------------------------------------------------ the item: a floating crystal in two crossed rings

    /** The head's centre in item space (the 16x icon's pixel 11.5, 4.5; the flat item is 0..1 in x and y, z 0.5). */
    public static final float HEAD_X = 11.5F / 16F, HEAD_Y = 1F - 4.5F / 16F, HEAD_Z = 0.5F;
    /** The shaft runs corner to corner, bottom left to top right: the rings turn about this line. */
    public static final float AXIS_X = (float) Math.sqrt(0.5), AXIS_Y = (float) Math.sqrt(0.5), AXIS_Z = 0F;
    /** Crystal size (the Rift Crystal's model scale; a placed Rift Crystal is 0.22). */
    public static final float CRYSTAL_SCALE = 0.085F;
    /** The two steel rings: outer radius, band width and half height (item units), the outer one first. */
    public static final float[] RING_OUTER = {0.215F, 0.032F, 0.012F}, RING_INNER = {0.185F, 0.026F, 0.010F};
    /** Ring turn in radians a tick: idle in the hand, and the extra while drilling (at full spin). */
    public static final float RING_IDLE = 0.05F, RING_DRILLING = 0.5F;
    /** Crystal turn in radians a tick (against the rings), idle and the extra while drilling. */
    public static final float CRYSTAL_IDLE = 0.035F, CRYSTAL_DRILLING = 0.12F;
    /** Bob: up and down along the shaft, this far (item units) over this many ticks. */
    public static final float BOB = 0.018F, BOB_TICKS = 60F;
    /** Spin-up: the share of the way to full (or no) drilling spin made each tick (about half a second either way). */
    public static final float SPIN_EASE = 0.2F;

    /** The spin factor one tick on: towards 1 while drilling, towards 0 when not; snaps at the ends. */
    public static float spinUp(float spin, boolean drilling) {
        float next = spin + ((drilling ? 1F : 0F) - spin) * SPIN_EASE;
        if (next > 0.995F) return 1F;
        return next < 0.005F ? 0F : next;
    }

    /** The extra ring turn gathered in one tick at spin factor {@code spin}. */
    public static float extraTurn(float spin) {
        return RING_DRILLING * spin;
    }

    /** Ring angle (radians): the idle turn at time {@code t} (ticks) plus the extra gathered while drilling. */
    public static float ringAngle(float t, float extra) {
        return wrap(t * RING_IDLE + extra);
    }

    /** Crystal angle (radians): turns slowly the other way, a little faster while drilling. */
    public static float crystalAngle(float t, float extra) {
        return wrap(-t * CRYSTAL_IDLE - extra * (CRYSTAL_DRILLING / RING_DRILLING));
    }

    /** Bob along the shaft (item units) at time {@code t} (ticks). */
    public static float bob(float t) {
        return BOB * (float) Math.sin(t * Math.PI * 2 / BOB_TICKS);
    }

    /** An angle in [0, 2 pi), so a long-running turn keeps its float precision. */
    public static float wrap(float a) {
        float two = (float) (Math.PI * 2);
        float r = a % two;
        return r < 0 ? r + two : r;
    }

    /** The Chaotic drill's black steel rings; the other tiers plain steel (-1). */
    /** #401: the Creative drill's beam, sparks and crystal; #503: the shared Creative pink (was a cool white). */
    public static final int CREATIVE_RGB = dev.restjack.draconicascension.ui.CreativeLook.RGB;

    public static int ringTint(int tier) {
        return tier >= LaserDrillMath.CHAOTIC ? 0xFF3C3842 : -1;
    }

    // ------------------------------------------------------------------ the beam

    /** Beam half-width before sway (part 1 drew 0.06; the spec wants a thick beam). */
    public static final float BEAM_WIDTH = 0.1F;
    /** The start lags this far (blocks) per degree the look turned in a tick, at most {@link #MAX_LAG}. */
    public static final float LAG_PER_DEGREE = 0.006F, MAX_LAG = 0.14F;
    /** Sway eases this share of the way each tick. */
    public static final float SWAY_EASE = 0.3F;

    /** How far the beam's start lags behind a turn of {@code degrees} in one tick (blocks, against the turn). */
    public static float lag(float degrees) {
        return clamp(-degrees * LAG_PER_DEGREE, -MAX_LAG, MAX_LAG) + 0F; // + 0: no -0 for a still look
    }

    /** How much the beam is moving, 0..1: turning (degrees a tick) counts most, walking (blocks a tick) the rest. */
    public static float motion(float turnDegrees, float speed) {
        return clamp(Math.abs(turnDegrees) / 30F, 0F, 1F) * 0.6F + clamp(speed / 0.3F, 0F, 1F) * 0.4F;
    }

    /** {@code current} a share {@code ease} of the way to {@code target}. */
    public static float ease(float current, float target, float ease) {
        return current + (target - current) * ease;
    }

    /** Beam half-width: a slow hum of +-10% (each player out of step) and up to 35% thicker while moving. */
    public static float beamWidth(float t, int player, float motion) {
        return BEAM_WIDTH * (1F + 0.1F * (float) Math.sin(t * 0.9F + player) + 0.35F * clamp(motion, 0F, 1F));
    }

    // ------------------------------------------------------------------ Chaotic arcs

    /** Arcs at a time, their kinks, their reach (blocks) and how often (ticks) they jump to a new shape. */
    public static final int ARCS = 3, ARC_KINKS = 5, ARC_TICKS = 2;
    public static final float ARC_REACH = 0.6F;

    /**
     * The Chaotic drill's small red arcs at the hit point: {@link #ARCS} jagged lines, each {@code ARC_KINKS + 1} points
     * (x, y, z offsets from the hit, blocks) going out from the hit in a random direction on the hit side
     * ({@code nx, ny, nz}, the face normal), kinked sideways. The same seed gives the same arcs, so every frame between
     * two jumps draws the same shape.
     */
    public static float[][] arcs(long seed, float nx, float ny, float nz) {
        Random r = new Random(seed * 0x9E3779B97F4A7C15L);
        float[][] out = new float[ARCS][(ARC_KINKS + 1) * 3];
        for (int a = 0; a < ARCS; a++) {
            float dx, dy, dz, len;
            do {
                dx = r.nextFloat() * 2 - 1;
                dy = r.nextFloat() * 2 - 1;
                dz = r.nextFloat() * 2 - 1;
                len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            } while (len < 0.2F || len > 1F);
            dx /= len;
            dy /= len;
            dz /= len;
            float side = dx * nx + dy * ny + dz * nz;
            if (side < 0) { // out of the face, not into the block
                dx -= 2 * side * nx;
                dy -= 2 * side * ny;
                dz -= 2 * side * nz;
            }
            float reach = ARC_REACH * (0.5F + 0.5F * r.nextFloat());
            for (int k = 1; k <= ARC_KINKS; k++) { // point 0 is the hit itself (0, 0, 0)
                float f = (float) k / ARC_KINKS, j = 0.12F * reach;
                out[a][k * 3] = dx * reach * f + (r.nextFloat() * 2 - 1) * j;
                out[a][k * 3 + 1] = dy * reach * f + (r.nextFloat() * 2 - 1) * j;
                out[a][k * 3 + 2] = dz * reach * f + (r.nextFloat() * 2 - 1) * j;
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ outline

    /** The box around blocks: {min x, min y, min z, max x, max y, max z} (block corners, max is the far corner), or null. */
    public static int[] bounds(List<LaserDrillMath.P> blocks) {
        if (blocks.isEmpty()) return null;
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (LaserDrillMath.P q : blocks) {
            b[0] = Math.min(b[0], q.x());
            b[1] = Math.min(b[1], q.y());
            b[2] = Math.min(b[2], q.z());
            b[3] = Math.max(b[3], q.x() + 1);
            b[4] = Math.max(b[4], q.y() + 1);
            b[5] = Math.max(b[5], q.z() + 1);
        }
        return b;
    }

    /** #406: the locked outline: fully solid and a third of the way to white, so it reads as held. */
    public static int lockedOutline(int rgb) {
        int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
        r += (0xFF - r) / 3;
        g += (0xFF - g) / 3;
        b += (0xFF - b) / 3;
        return 0xFF << 24 | r << 16 | g << 8 | b;
    }

    /** The outline's alpha: soft while only held, bright while drilling. */
    public static int outlineAlpha(boolean drilling) {
        return drilling ? 0xE0 : 0x70;
    }

    // ------------------------------------------------------------------ hum

    /** The hum's pitch by tier: deeper for Drake, higher up to Chaotic. */
    public static float humPitch(int tier) {
        return 0.7F + 0.12F * Math.max(0, Math.min(tier, LaserDrillMath.CHAOTIC));
    }

    /** The hum's volume at the drill's volume setting (0 to 100): soft (at most 0.4), silent at 0. */
    public static float humVolume(int volume) {
        return 0.4F * clamp(volume / (float) LaserDrillMath.MAX_VOLUME, 0F, 1F);
    }

    static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : v > hi ? hi : v;
    }
}

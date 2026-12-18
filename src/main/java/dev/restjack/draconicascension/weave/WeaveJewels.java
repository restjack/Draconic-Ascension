package dev.restjack.draconicascension.weave;

import java.util.Arrays;

/**
 * #565: what the Weave I/O's 16 channel jewels show. Plain Java (no Minecraft), so a unit test can check it.
 * <ul>
 *     <li><b>Dark:</b> no side, thread or link of this I/O uses that colour.</li>
 *     <li><b>Lit:</b> a side or thread is set to that colour, or a link of this I/O carries it.</li>
 *     <li><b>Pulse:</b> something moved on that colour here in the last second (items, fluids or energy through an
 *     end of this I/O, or its redstone colour switching).</li>
 *     <li><b>Grey:</b> every jewel, while the I/O's Control stops it. The I/O needs no power, so there is no
 *     "no power" state.</li>
 * </ul>
 * The server sends two masks to the client: the "use" word (16 colour bits plus {@link #OFF}) and the traffic mask.
 * Both are worked out only every {@link #STEP} ticks ({@link #due}) and sent only when they change, so a busy I/O
 * sends at most two small values every half second, and an idle one nothing.
 */
public final class WeaveJewels {
    private WeaveJewels() {}

    /** Ticks between two updates of the masks (the throttle). */
    public static final int STEP = 10;
    /** A colour counts as busy for this many ticks after it last moved (one second). */
    public static final int WINDOW = 20;
    /** Bit in the use word: the I/O is stopped (every jewel grey). */
    public static final int OFF = 1 << 16;
    /** Ticks one pulse takes on the client. */
    public static final float PULSE_TICKS = 12F;

    /** What one jewel shows. */
    public enum Look { SOCKET, GREY, DARK, LIT, PULSE }

    /** The masks are worked out on this tick (spread over the ticks by the block's position, like the moves). */
    public static boolean due(long now, long seed) {
        return Math.floorMod(now + seed, STEP) == 0;
    }

    /** The use word: the colours a side, thread or link uses, plus {@link #OFF} while the I/O is stopped. */
    public static int useWord(int sideMask, int linkMask, boolean off) {
        return (sideMask | linkMask) & 0xFFFF | (off ? OFF : 0);
    }

    /**
     * Jewel {@code slot} (0..15, in {@link WeaveLogic#ORDER}) for colour {@code dye}: an empty socket past the tier's
     * {@code colours}, else grey while stopped, dark when unused, pulsing when busy, lit otherwise.
     */
    public static Look look(int slot, int dye, int colours, int useWord, int traffic) {
        if (slot >= colours) return Look.SOCKET;
        if ((useWord & OFF) != 0) return Look.GREY;
        if ((useWord >> dye & 1) == 0) return Look.DARK;
        return (traffic >> dye & 1) != 0 ? Look.PULSE : Look.LIT;
    }

    /** The pulse's strength at {@code ticks} (client time): 0..1, a smooth wave. */
    public static float pulse(float ticks) {
        return 0.5F + 0.5F * (float) Math.sin(ticks * Math.PI * 2 / PULSE_TICKS);
    }

    /** When each colour last moved, on one I/O (server only; not saved). */
    public static final class Traffic {
        private final long[] last = new long[16];

        public Traffic() {
            Arrays.fill(last, Long.MIN_VALUE / 2);
        }

        /** Something moved on colour {@code dye} at tick {@code now}. */
        public void note(int dye, long now) {
            if (dye >= 0 && dye < 16) last[dye] = now;
        }

        /** Every colour that moved in redstone: each bit of {@code changed} switched at {@code now}. */
        public void noteAll(int changed, long now) {
            for (int i = 0; i < 16; i++) if ((changed >> i & 1) != 0) last[i] = now;
        }

        /** The colours that moved in the last {@link #WINDOW} ticks before {@code now}. */
        public int mask(long now) {
            int m = 0;
            for (int i = 0; i < 16; i++) if (now - last[i] < WINDOW) m |= 1 << i;
            return m;
        }
    }
}

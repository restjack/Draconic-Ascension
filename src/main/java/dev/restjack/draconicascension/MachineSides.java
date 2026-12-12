package dev.restjack.draconicascension;

import dev.restjack.draconicascension.ui.SideControl;

/**
 * #436: the six sides of a machine that pipes feed and empty (first the Repair Station; meant for the Enchanter, #435,
 * and later machines too). Each side is Off, In, Out or Both, saved as the Rift Vault's codes ({@link SideControl#VAULT}:
 * 0 off, 1 in, 2 out, 3 both), two bits a side in one int, by world side (0 down, 1 up, 2 north, 3 south, 4 west,
 * 5 east, as {@code Direction.get3DDataValue()}).
 * <p>
 * {@link #ALL_BOTH} is the default, so a machine saved before it had sides (pipes in and out on every side) loads
 * working as before. Plain Java, so {@code MachineSidesTest} can check it; the pipe views are {@link SidedItems}.
 */
public final class MachineSides {
    private MachineSides() {}

    /** The saved codes: the Rift Vault's table. */
    public static final SideControl TABLE = SideControl.VAULT;
    public static final int OFF = 0, IN = 1, OUT = 2, BOTH = 3;
    /** Every side Both: the default, and how an old machine loads. */
    public static final int ALL_BOTH = 0xFFF;
    /** Every side Off. */
    public static final int ALL_OFF = 0;

    /** The code of {@code side} (0 to 5) in {@code packed}. */
    public static int code(int packed, int side) {
        return side < 0 || side > 5 ? OFF : (packed >>> (side * 2)) & 3;
    }

    /** {@code packed} with {@code side} set to {@code code} (a broken code: Off). */
    public static int with(int packed, int side, int code) {
        if (side < 0 || side > 5) return load(packed);
        int c = code >= 0 && code <= 3 ? code : OFF;
        return load((packed & ~(3 << (side * 2))) | (c << (side * 2)));
    }

    /** A saved value read back: only the twelve side bits. */
    public static int load(int saved) {
        return saved & ALL_BOTH;
    }

    /** Pipes may put things in on {@code side}. */
    public static boolean mayIn(int packed, int side) {
        return TABLE.mode(code(packed, side)).in();
    }

    /** Pipes may take things out on {@code side}. */
    public static boolean mayOut(int packed, int side) {
        return TABLE.mode(code(packed, side)).out();
    }

    /** The six codes, for the sides picker. */
    public static int[] codes(int packed) {
        int[] c = new int[6];
        for (int i = 0; i < 6; i++) c[i] = code(packed, i);
        return c;
    }
}

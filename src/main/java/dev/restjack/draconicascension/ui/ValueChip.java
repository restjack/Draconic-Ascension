package dev.restjack.draconicascension.ui;

/**
 * A setting's value chip (#473, the Laser Drill's settings strip): a small filled box under a setting's name with its
 * value in it. Green for on, grey for off or none, purple for a choice (a mode, a size, a volume). Plain Java: the
 * colours and the chip width; the screen draws it.
 */
public final class ValueChip {
    private ValueChip() {}

    /** What the chip says: on, off / none, or one of several choices. */
    public enum Kind { ON, OFF, CHOICE }

    /** Chip fills (ARGB), by {@link Kind}; a dimmed (locked or unusable) tile's chip is {@link #DIMMED}. */
    public static final int ON_FILL = 0xFF2E8B3A, OFF_FILL = 0xFF5A5A62, CHOICE_FILL = 0xFF7A4FC0, DIMMED = 0xFF3A3A40;
    /** The text on a chip (white, or grey on a dimmed chip). */
    public static final int TEXT = 0xFFFFFFFF, DIM_TEXT = 0xFFA0A0AC;

    /** The fill of a chip of this kind; dimmed chips are all one grey. */
    public static int fill(Kind kind, boolean dimmed) {
        if (dimmed) return DIMMED;
        return switch (kind) {
            case ON -> ON_FILL;
            case OFF -> OFF_FILL;
            case CHOICE -> CHOICE_FILL;
        };
    }

    /** The chip's width around a text {@code textWidth} wide, with {@code pad} on each side, never wider than {@code max}. */
    public static int width(int textWidth, int pad, int max) {
        return Math.min(max, textWidth + 2 * pad);
    }

    /** The kind of an on / off value. */
    public static Kind of(boolean on) {
        return on ? Kind.ON : Kind.OFF;
    }
}

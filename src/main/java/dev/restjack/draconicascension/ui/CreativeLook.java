package dev.restjack.draconicascension.ui;

/**
 * The one Creative look for every Creative block (#503, {@link CreativeTier}): a fifth look index after Drake .. Chaotic
 * and one colour, the Creative Rift Crystal's pink, for its glow, beam, ring, outline and particles. Plain Java (no
 * Minecraft classes), so tests and server code can use it ({@code CreativeLookTest}).
 */
public final class CreativeLook {
    private CreativeLook() {}

    /**
     * #503: the Creative look index, a fifth look after Drake (0), Wyvern (1), Draconic (2) and Chaotic (3). Only the
     * colour changes: a Creative block still runs on {@link CreativeTier#TIER} (Chaotic) numbers.
     */
    public static final int LOOK = 4;
    /**
     * #503: THE Creative colour (0xRRGGBB), the Creative Rift Crystal's pink. Every Creative block's glow, beam, ring,
     * outline and particles use it; nothing else keeps its own copy.
     */
    public static final int RGB = 0xFF6FB0;
    /** #503: the light and dark shades of {@link #RGB}, for looks that use three shades ({@code LookGeo.LITE / DARK}). */
    public static final int LITE = 0xFFC6E2, DARK = 0x3E0A24;

    /** #503: the look index: {@link #LOOK} for a Creative block, else its tier's own look. */
    public static int look(boolean creative, int tierLook) {
        return creative ? LOOK : tierLook;
    }

    /** #503: whether a block / item id path is a Creative one ({@code creative_<family>}, {@link CreativeTier#PREFIX}). */
    public static boolean is(String path) {
        return path.startsWith(CreativeTier.PREFIX);
    }

    /** #503: the glow colour (0xRRGGBB): {@link #RGB} for a Creative block, else {@code tierRgb}. */
    public static int rgb(boolean creative, int tierRgb) {
        return creative ? RGB : tierRgb;
    }
}

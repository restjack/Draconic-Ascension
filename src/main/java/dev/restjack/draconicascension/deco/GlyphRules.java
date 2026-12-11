package dev.restjack.draconicascension.deco;

/**
 * #356: the Glyph Tile's plain rules (no game classes, so unit tests run them): the runes, how they cycle, the glow
 * level and its client tint. {@link GlyphTileBlock} uses them.
 */
public final class GlyphRules {
    private GlyphRules() {}

    /** The rune shapes, in cycle order (lang key {@code rune.draconicascension.glyph.<key>}; art in tools/make_deco_glyphs.py). */
    public static final String[] RUNE_KEYS = {"ember", "claw", "wing", "eye", "crown", "star"};

    /** The rune after {@code steps} (1 = next, -1 = back), wrapping round. */
    public static int stepRune(int rune, int steps) {
        return Math.floorMod(rune + steps, RUNE_KEYS.length);
    }

    /** The glow level and block light: the signal it gets, or 15 while someone stands on it. 0 = unlit. */
    public static int glow(int power, boolean pressed) {
        return pressed ? 15 : Math.max(0, Math.min(15, power));
    }

    /**
     * The tint of the glow overlay at a glow level (ARGB, a grey): level 1 at 40 % of the texture's brightness, rising
     * evenly to 100 % at 15. Level 0 has no overlay (the model leaves it out); it returns the level-1 grey.
     */
    public static int glowTint(int level) {
        int l = Math.max(1, Math.min(15, level));
        int g = Math.round(255 * (0.4F + 0.6F * (l - 1) / 14F));
        return 0xFF000000 | g << 16 | g << 8 | g;
    }

    /** The lang key of a rune's name. */
    public static String runeKey(int rune) {
        return "rune.draconicascension.glyph." + RUNE_KEYS[rune];
    }
}

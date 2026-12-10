package dev.restjack.draconicascension.ui;

/**
 * The house tier colours on screens (#251): Drake blue, Wyvern purple, Draconic orange, Chaotic red. One palette for the
 * Crystal Network Map, the Catalyst, the Rift list and the Rift Vault (its accent, trim and motes). Lighter and text
 * shades are worked out from the base here, so a screen never keeps its own copy. Plain Java ({@code TierColoursTest}).
 * <p>
 * World models keep their own look colours ({@code LookGeo.C}, the Rift crystal's DE colours).
 */
public final class TierColours {
    private TierColours() {}

    /** Tier index: 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic. */
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;
    /** The base colour per tier (ARGB, opaque). */
    private static final int[] BASE = {0xFF3A7DFF, 0xFF9B4DFF, 0xFFFF8A2A, 0xFFD0202A};
    /** How far {@link #lite} moves toward white. */
    public static final float LITE_MIX = 0.45F;
    /** The darkest card a tier colour is drawn on as text in the dark theme ({@code FlatButton.cardFill()} dark). */
    public static final int DARK_CARD = 0xFF353844;

    /** A tier number clamped to 0 .. 3. */
    public static int index(int tier) {
        return Math.max(0, Math.min(BASE.length - 1, tier));
    }

    /** The tier's colour (ARGB): bars, edges, map squares, fills. */
    public static int argb(int tier) {
        return BASE[index(tier)];
    }

    /** The tier's colour without alpha (0xRRGGBB), for particles and tints. */
    public static int rgb(int tier) {
        return argb(tier) & 0xFFFFFF;
    }

    /** A lighter shade (ARGB): highlights, motes, second-line text on the dark list box. */
    public static int lite(int tier) {
        return mix(argb(tier), 0xFFFFFFFF, LITE_MIX);
    }

    /**
     * The tier colour as text or a thin line in this theme. Dark: lightened toward white until it reads on
     * {@link #DARK_CARD}. Light: darkened by {@link ListColours#on(int, boolean)} until it reads on the light box.
     */
    public static int text(int tier, boolean dark) {
        int c = argb(tier);
        if (!dark) return ListColours.on(c, false);
        for (int step = 0; step <= 20; step++) {
            int m = mix(c, 0xFFFFFFFF, step / 20F);
            if (ListColours.contrast(m, DARK_CARD) >= ListColours.MIN_CONTRAST) return m;
        }
        return 0xFFFFFFFF;
    }

    /** {@code a} moved toward {@code b} by {@code t} (0 .. 1), each channel and alpha. */
    public static int mix(int a, int b, float t) {
        int out = 0;
        for (int s = 0; s < 32; s += 8) {
            int x = (a >>> s) & 0xFF, y = (b >>> s) & 0xFF;
            out |= Math.round(x + (y - x) * t) << s;
        }
        return out;
    }
}

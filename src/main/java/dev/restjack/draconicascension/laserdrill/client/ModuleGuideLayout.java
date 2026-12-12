package dev.restjack.draconicascension.laserdrill.client;

import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.TierColours;

/**
 * #405: where the module guide goes next to Draconic's module screen and how wide it is, and its text colours for both
 * themes. Plain Java (the tests check it in both fonts, {@code ModuleGuideLayoutTest}).
 * <p>
 * The guide takes the side with room: left of the window first (Draconic puts its info panel on the right; the Curios
 * column, when there is one, is on the left and the guide goes left of it), else right of everything on the right, else
 * it opens over the window, closed until the button opens it. At 1080p (GUI scale 4: 480 wide) next to the Chaotic
 * drill's 8x8 window (218 wide) the left has 131, so the guide is {@link #MIN_W} or more wide there.
 */
public final class ModuleGuideLayout {
    private ModuleGuideLayout() {}

    /** Widest and narrowest the guide is drawn beside the window. */
    public static final int MAX_W = 176, MIN_W = 126;
    /** Gap to the window, and the least room left at the screen's edge. */
    public static final int GAP = 2, EDGE = 2;
    /** Inside the guide: border, the scrollbar's width and its gap, the title band's height. */
    public static final int PAD = 4, SCROLL_W = 6, TITLE_H = 14;
    /** A row's inside padding, the icon (16) and its gap. */
    public static final int ROW_PAD = 1, ICON = 16, ICON_GAP = 2;
    /**
     * The class name of Draconic's "supported modules" icon in the module window's right column: the guide finds the
     * window by it (by name, so a Draconic without it only means no guide) and puts its button under it.
     */
    public static final String DE_ICON_CLASS = "SupportedModulesIcon";
    /** Draconic's module window at 8x8 (ModularItemGui): 218 wide, 240 high. */
    public static final int DE_8X8_W = 218, DE_8X8_H = 240;

    public enum Side {LEFT, RIGHT, OVER}

    /** Where the guide goes and its width. */
    public record Place(Side side, int width) {}

    /**
     * @param screenW   the screen's GUI width
     * @param leftEdge  the left edge of what is drawn left of (or at) the window: the window, or the Curios column
     * @param rightEdge the right edge of what is drawn right of (or at) the window: the window, or the info panel
     * @param windowW   the window's width (for the guide drawn over it)
     */
    public static Place place(double screenW, double leftEdge, double rightEdge, double windowW) {
        int left = (int) Math.floor(leftEdge - GAP - EDGE);
        if (left >= MIN_W) return new Place(Side.LEFT, Math.min(MAX_W, left));
        int right = (int) Math.floor(screenW - rightEdge - GAP - EDGE);
        if (right >= MIN_W) return new Place(Side.RIGHT, Math.min(MAX_W, right));
        return new Place(Side.OVER, (int) Math.max(40, Math.min(MAX_W, windowW - 2 * PAD)));
    }

    /** The list's width (inside the border, less the scrollbar). */
    public static int listW(int width) {
        return width - 2 * PAD - SCROLL_W - 1;
    }

    /** Room for a full-width line in a row (description, power, status). */
    public static int textW(int width) {
        return listW(width) - 2 * ROW_PAD;
    }

    /** Room for the name beside the icon. */
    public static int nameW(int width) {
        return textW(width) - ICON - ICON_GAP;
    }

    /** The title's room (the band above the list). */
    public static int titleW(int width) {
        return width - 2 * PAD;
    }

    // ### colours (0xRRGGBB, the panel's background is Brandon's Core's themed one: C6C6C6 light, 3C3C3C dark)

    /** The background fill per theme (Brandon's Core Palette.BG.fill). */
    public static int background(boolean dark) {
        return dark ? 0x3C3C3C : 0xC6C6C6;
    }

    /** Names, the title and group headers. */
    public static int strong(boolean dark) {
        return dark ? 0xFFFFFF : 0x000000;
    }

    /** Body text: tiers, what it does, power (Brandon's Core Palette.BG.text). */
    public static int body(boolean dark) {
        return dark ? 0xAFB1B3 : 0x111111;
    }

    /** "In the drill". */
    public static int fitted(boolean dark) {
        return dark ? 0x6FD36F : 0x0D5C0D;
    }

    /** "In your inventory". */
    public static int carried(boolean dark) {
        return dark ? 0x7FB2FF : 0x1A4F99;
    }

    /** "Needs a better drill". */
    public static int warn(boolean dark) {
        return dark ? 0xFFA0A0 : 0x8A1F1F;
    }

    /** A thin line under a group header (ARGB). */
    public static int rule(boolean dark) {
        return dark ? 0xFF5B5B5B : 0xFF8B8B8B;
    }

    /** Least contrast of text on the guide's background (as {@code ListColours.MIN_CONTRAST}). */
    public static final double MIN_CONTRAST = 4.5;

    /**
     * A tier word's colour: the house tier colour ({@code TierColours.text}), moved toward black (light) or white (dark)
     * until it reads on the guide's background.
     */
    public static int tier(int tier, boolean dark) {
        int c = TierColours.text(tier, dark) | 0xFF000000, bg = 0xFF000000 | background(dark);
        for (int step = 0; step <= 20; step++) {
            int m = TierColours.mix(c, dark ? 0xFFFFFFFF : 0xFF000000, step / 20F);
            if (ListColours.contrast(m, bg) >= MIN_CONTRAST) return m & 0xFFFFFF;
        }
        return strong(dark);
    }

    /** The fill of the row under the pointer (ARGB, both themes). */
    public static final int HOVER = 0x30FFFFFF;
}

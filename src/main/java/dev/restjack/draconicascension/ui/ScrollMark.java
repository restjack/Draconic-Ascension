package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import org.jetbrains.annotations.Nullable;

/**
 * Scroll mark (#179): the thin see-through bar at the right edge of a hand-drawn list that shows which rows are in view.
 * Shared by the Portal Pedestal's Portals, Points and Add pages and the Portal Tablet's Points page, which each had the
 * same few lines. Drawn only when the list has more rows than fit. Lists made with Brandon's Core's {@code GuiList} use
 * its {@code vanillaScrollBar} instead. {@link #place} is plain logic ({@code ScrollMarkTest}); {@link #draw} is client only.
 */
public final class ScrollMark {
    private ScrollMark() {}

    /** The mark's colour: half see-through white. */
    public static final int COLOUR = 0x80FFFFFF;
    /** The mark is never shorter than this, so a long list still shows a mark that can be seen. */
    public static final double MIN_LENGTH = 8;

    /**
     * Where the mark sits on a track {@code track} px tall: {offset from the track top, length}, or null when all
     * {@code total} rows fit in the {@code shown} rows (no mark). The length is the shown share of the track (at least
     * {@link #MIN_LENGTH}); the offset moves from 0 at the top to {@code track - length} at the last scroll step.
     */
    public static double @Nullable [] place(double track, int shown, int total, int scroll) {
        if (total <= shown || shown <= 0) return null;
        double length = Math.max(MIN_LENGTH, track * shown / total);
        int last = total - shown;
        double at = (track - length) * Math.max(0, Math.min(scroll, last)) / last;
        return new double[]{at, length};
    }

    /**
     * #253: true when a scroll bar's slider ({@code length} px) fills its {@code track}: everything fits, nothing scrolls,
     * so {@link FlatButton#scrollBar} draws no bar. Half a pixel of slack for rounding.
     */
    public static boolean fits(double length, double track) {
        return track <= 0 || length >= track - 0.5;
    }

    /**
     * Draws the mark for a list of {@code shown} rows of {@code rowH} px whose first row is at {@code top}; {@code x} and
     * {@code width} are the mark's column (1 or 2 px at the list's right edge). Nothing when all rows fit.
     */
    public static void draw(GuiRender r, double x, double top, double width, double rowH, int shown, int total, int scroll) {
        double[] p = place(shown * rowH, shown, total, scroll);
        if (p != null) r.rect(x, top + p[0], width, p[1], COLOUR);
    }

    /**
     * #214 (#196): the mark in the flat look (style guide 1b "Lists"): a 2 px bar in the flat edge colour, no
     * track, so it reads on both themes' list boxes. {@code x} is the bar's left edge. Nothing when all rows fit.
     */
    public static void drawFlat(GuiRender r, double x, double top, double rowH, int shown, int total, int scroll) {
        double[] p = place(shown * rowH, shown, total, scroll);
        if (p != null) r.rect(x, top + p[0], 2, p[1], FlatButton.edge());
    }
}

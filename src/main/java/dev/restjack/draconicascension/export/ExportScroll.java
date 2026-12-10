package dev.restjack.draconicascension.export;

/**
 * #296: where a scrolled page must stand so that one part of it shows whole in a screen export shot (the Rift Vault
 * remote page's "Channel name in title" row sits below the part that shows at GUI scale 2 and 3). Works on the page's
 * own numbers, so the shot stays right when the page or the scale changes. No Minecraft classes, so it is unit tested.
 */
public final class ExportScroll {
    private ExportScroll() {}

    /** Space kept above the part, in GUI pixels. */
    public static final double MARGIN = 2;

    /**
     * The scroll position (0 top, 1 bottom, as Brandon's Core's {@code GuiScrolling} takes it) that shows the part at
     * {@code top} (from the page's top) on a page {@code total} tall seen through a view {@code view} tall. The part
     * goes to the view's top when it can, else the page scrolls to its end; a page that fits the view stays at 0.
     */
    public static double toShow(double top, double total, double view) {
        double hidden = total - view;
        if (hidden <= 0) return 0;
        double offset = Math.clamp(top - MARGIN, 0, hidden);
        return offset / hidden;
    }
}

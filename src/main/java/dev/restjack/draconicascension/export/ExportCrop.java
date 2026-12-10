package dev.restjack.draconicascension.export;

import java.util.List;

/**
 * Where the screen export crops each picture (#282). No Minecraft classes, so it is unit tested. The area is the block
 * window, widened on the right by a side-button tab (#86), and grown to hold every open Settings or Info window, which
 * may be taller than the block window (#232). Then a margin, the GUI scale, and the frame's edges.
 */
public final class ExportCrop {
    /** A rectangle in GUI pixels (left, top, right, bottom). */
    public record Box(double x0, double y0, double x1, double y1) {}

    /** A shown child that ends at most this far right of the block window is a side tab, so it is in the picture. */
    public static final double TAB_REACH = 40;

    private ExportCrop() {}

    /**
     * The area to keep, in GUI pixels: {@code root} (the block window), its shown children that stick out on the right
     * by at most {@link #TAB_REACH} (only the right edge moves), and each open side {@code windows} (every edge).
     */
    public static Box area(Box root, List<Box> shown, List<Box> windows) {
        double x0 = root.x0(), y0 = root.y0(), x1 = root.x1(), y1 = root.y1();
        for (Box c : shown) if (c.x1() <= root.x1() + TAB_REACH) x1 = Math.max(x1, c.x1());
        for (Box w : windows) {
            x0 = Math.min(x0, w.x0());
            y0 = Math.min(y0, w.y0());
            x1 = Math.max(x1, w.x1());
            y1 = Math.max(y1, w.y1());
        }
        return new Box(x0, y0, x1, y1);
    }

    /**
     * The crop in frame pixels, {@code {left, top, right, bottom}} (right and bottom exclusive): {@code area} plus
     * {@code margin} GUI pixels each side, times {@code scale}, kept inside a {@code width} x {@code height} frame.
     */
    public static int[] pixels(Box area, int margin, int scale, int width, int height) {
        int x0 = (int) Math.round((area.x0() - margin) * scale), y0 = (int) Math.round((area.y0() - margin) * scale);
        int x1 = (int) Math.round((area.x1() + margin) * scale), y1 = (int) Math.round((area.y1() + margin) * scale);
        return new int[]{Math.max(0, x0), Math.max(0, y0), Math.min(width, x1), Math.min(height, y1)};
    }
}

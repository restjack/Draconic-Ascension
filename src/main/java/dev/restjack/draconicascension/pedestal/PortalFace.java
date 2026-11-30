package dev.restjack.draconicascension.pedestal;

/**
 * Job 08: how a portal is looked at, and where each cell sits in it, so the far side's picture can be cut into one
 * slice per cell. Pure (no Minecraft classes); the server works it out when it places the cells and the cell keeps it.
 * Directions use Minecraft's horizontal 2D values: 0 south, 1 west, 2 north, 3 east.
 */
public final class PortalFace {
    private PortalFace() {}

    public static final int SOUTH = 0, WEST = 1, NORTH = 2, EAST = 3;

    /**
     * Which way the viewer looks at the portal's front: from {@code from} (the pedestal, or where the tablet's opener
     * stood) towards the portal's centre. {@code spansX}: the cells line up along X (the portal faces north / south).
     */
    public static int look(boolean spansX, double fromX, double fromZ, double centreX, double centreZ) {
        if (spansX) return centreZ >= fromZ ? SOUTH : NORTH;
        return centreX >= fromX ? EAST : WEST;
    }

    /** True when the world's + direction along the portal runs to the viewer's left (looking south or west). */
    public static boolean flipped(int look) {
        return look == SOUTH || look == WEST;
    }

    /**
     * One cell: {column from the viewer's left, row from the bottom, width, height}. {@code along} is the cell's X (or
     * Z) and {@code minAlong} / {@code maxAlong} the portal's ends; same for Y.
     */
    public static int[] cell(int along, int y, int minAlong, int maxAlong, int minY, int maxY, int look) {
        int w = Math.max(1, maxAlong - minAlong + 1), h = Math.max(1, maxY - minY + 1);
        int col = flipped(look) ? maxAlong - along : along - minAlong;
        return new int[]{Math.clamp(col, 0, w - 1), Math.clamp(y - minY, 0, h - 1), w, h};
    }
}

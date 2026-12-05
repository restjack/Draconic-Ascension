package dev.restjack.draconicascension.vault;

/**
 * The Rift Vault screen's layout in GUI pixels, kept pure so it can be unit-tested (run 2e). The screen reads every
 * position from a {@link Layout}; nothing here touches Minecraft.
 * <p>
 * Top band: the grid zone, then the channel box (the info panel), then a column of 7 buttons. Run 2e lets a player hide
 * the channel box: the window is then {@code INFO_W + GAP} narrower and the buttons sit right after the grid zone. Two
 * things put the panel's room back while the box stays hidden:
 * <ul>
 *     <li>the settings tab, when the grid zone alone is narrower than the settings page ({@link #SETTINGS_W}); the tab
 *     covers that room as it always did;</li>
 *     <li>the crafting 3x3, which sits right of the inventory and needs {@link #CRAFT_RIGHT} pixels: the window is never
 *     narrower than that while the 3x3 shows (the room goes between the grid and the buttons).</li>
 * </ul>
 */
public final class VaultLayout {
    private VaultLayout() {}

    public static final int PAD = 6, GRID_X = PAD, GRID_Y = 18, BAR = 10, GAP = 4, INFO_W = 144, BUTTON = 18, BUTTONS = 7,
            SIDE_H = BUTTONS * BUTTON, STATUS_H = 12, BOTTOM_H = 92, INV_W = 162, INV_H = 76, CRAFT_X = GRID_X + INV_W + 8,
            CRAFT_W = 186, CRAFT_H = 91, MIN_ZONE = 270, SCREEN_MARGIN = 4, SEARCH_W = 140, HEADER_RIGHT = 24, THEME = 12;
    /** The settings page's width as designed (15 columns' zone + the channel box): its rows need up to about 400. */
    public static final int SETTINGS_W = MIN_ZONE + GAP + INFO_W;
    /** Right edge of the window while the crafting 3x3 shows. */
    public static final int CRAFT_RIGHT = CRAFT_X + CRAFT_W + PAD;
    /** Height the window adds around the grid band. */
    public static final int CHROME_H = GRID_Y + GAP + STATUS_H + GAP + BOTTOM_H + GAP;

    public record Rect(int x, int y, int w, int h) {
        public int right() {
            return x + w;
        }

        public int bottom() {
            return y + h;
        }

        public boolean overlaps(Rect o) {
            return x < o.right() && o.x < right() && y < o.bottom() && o.y < bottom();
        }

        public boolean inside(int width, int height) {
            return x >= 0 && y >= 0 && right() <= width && bottom() <= height;
        }
    }

    /** Width the window adds around the grid zone: pads, the buttons, and the channel box's room when it is there. */
    public static int chromeW(boolean panelArea) {
        return PAD + GAP + (panelArea ? INFO_W + GAP : 0) + BUTTON + PAD;
    }

    /** Grid zone: the grid plus its scroll bar when it scrolls, never narrower than 15 columns. */
    public static int zoneW(VaultLogic.Grid g) {
        return Math.max(MIN_ZONE, g.columns() * 18 + (g.scrolls() ? BAR : 0));
    }

    /** Most columns a window {@code screenW} wide can hold (never fewer than 15: the window then may not fit). */
    public static int maxColumns(int screenW, boolean panelArea) {
        return Math.max(VaultLogic.COLUMNS, (screenW - 2 * SCREEN_MARGIN - chromeW(panelArea) - BAR) / 18);
    }

    /** Most rows a window {@code screenH} high can show. */
    public static int maxRows(int screenH) {
        return (screenH - 2 * SCREEN_MARGIN - CHROME_H) / 18;
    }

    /** Does the channel box's room take part in the layout? When it shows, or the settings page needs the room. */
    public static boolean panelArea(boolean shown, boolean settings, int zoneW) {
        return shown || settings && zoneW < SETTINGS_W;
    }

    /**
     * Every part of the screen.
     *
     * @param info  the channel box is drawn ({@code infoRect} is set whenever {@code panelArea} is, but only drawn then)
     * @param bar   the scroll bar, or null when the grid doesn't scroll
     */
    public record Layout(int zoneW, int topH, int width, int height, boolean panelArea, boolean info, Rect title, Rect search, Rect theme,
                         Rect grid, Rect bar, Rect infoRect, Rect buttons, Rect settings, Rect status, Rect inventory, Rect craft) {
        public Rect button(int index) {
            return new Rect(buttons.x(), buttons.y() + index * BUTTON, BUTTON, BUTTON);
        }

        public int statusY() {
            return status.y();
        }

        public int bottomY() {
            return status.bottom() + GAP;
        }
    }

    /**
     * The layout for a grid.
     *
     * @param shown    the player's setting: show the channel box
     * @param settings the settings tab is open
     * @param craft    the crafting 3x3 shows
     */
    public static Layout of(VaultLogic.Grid grid, boolean shown, boolean settings, boolean craft) {
        int zone = zoneW(grid);
        int topH = Math.max(SIDE_H, grid.visibleRows() * 18);
        boolean area = panelArea(shown, settings, zone);
        int width = zone + chromeW(area);
        if (craft) width = Math.max(width, CRAFT_RIGHT);
        int height = topH + CHROME_H;
        int buttonsX = width - PAD - BUTTON;
        Rect title = new Rect(GRID_X, 4, width - GRID_X - SEARCH_W - HEADER_RIGHT - 8, 10);
        Rect search = new Rect(width - HEADER_RIGHT - SEARCH_W, 2, SEARCH_W, 12);
        Rect theme = new Rect(width - 21, 3, THEME, THEME);
        Rect gridR = new Rect(GRID_X, GRID_Y, grid.columns() * 18, grid.visibleRows() * 18);
        Rect bar = grid.scrolls() ? new Rect(GRID_X + grid.columns() * 18 + 2, GRID_Y, 8, grid.visibleRows() * 18) : null;
        Rect info = area ? new Rect(GRID_X + zone + GAP, GRID_Y, INFO_W, topH) : null;
        Rect buttons = new Rect(buttonsX, GRID_Y, BUTTON, BUTTONS * BUTTON);
        Rect page = new Rect(GRID_X, GRID_Y, buttonsX - GAP - GRID_X, topH);
        int statusY = GRID_Y + topH + GAP;
        Rect status = new Rect(GRID_X, statusY, width - 2 * PAD, STATUS_H);
        int bottomY = statusY + STATUS_H + GAP;
        Rect inv = new Rect(GRID_X, bottomY, INV_W, INV_H + 11);
        Rect craftR = new Rect(CRAFT_X, bottomY, CRAFT_W, CRAFT_H);
        return new Layout(zone, topH, width, height, area, shown && area, title, search, theme, gridR, bar, info, buttons, page, status, inv, craftR);
    }
}

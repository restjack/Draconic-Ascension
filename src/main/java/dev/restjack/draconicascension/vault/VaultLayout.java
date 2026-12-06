package dev.restjack.draconicascension.vault;

/**
 * The Rift Vault screen's layout in GUI pixels, kept pure so it can be unit-tested (run 2e, redone in run 2f). The
 * screen reads every position from a {@link Layout}; nothing here touches Minecraft.
 * <p>
 * Compact vanilla layout (Eli, 2026-12-05: "more compact, remove all the wasted space"):
 * <ul>
 *     <li>Header, one line: the title (channel name or tier) with three colour dots and the scope after it; the
 *     viewers and the search box on the right. A thin fill bar the width of the window under it.</li>
 *     <li>Top band: the grid, full width. The settings page covers it; it scrolls, and the band is at least
 *     {@link #SETTINGS_MIN_H} high while it is open (when the window allows).</li>
 *     <li>An optional status line (the player's choice; pop-up hints are the default).</li>
 *     <li>Bottom row, no label: armour column, player model, offhand, the 3x9 and the hotbar, then the 6 buttons as a
 *     3x2 block (settings, sort, fill / deposit, restock, pin). The crafting 3x3 (when on) sits right of them; the
 *     window widens for it.</li>
 * </ul>
 */
public final class VaultLayout {
    private VaultLayout() {}

    public static final int PAD = 7, GAP = 4, BAR = 10, BUTTON = 18, BUTTON_STEP = 19, BUTTONS = 6, BUTTON_COLS = 3,
            STATUS_H = 12, SCREEN_MARGIN = 4, MIN_ZONE = 270;
    /** Header: one text line, then the fill bar; the grid starts below. */
    public static final int TITLE_Y = 5, FILL_Y = 15, FILL_H = 2, GRID_Y = 19;
    public static final int SEARCH_W = 120, SEARCH_H = 12, SEARCH_Y = 3, VIEWERS_W = 64;
    /** Bottom row: 3x9 (54) + 4 + hotbar (18); armour, the model and the offhand left of it, the buttons right. */
    public static final int INV_W = 162, INV_H = 76, BOTTOM_H = INV_H, ARMOUR_W = 18, MODEL_W = 50, MODEL_H = 72, CRAFT_W = 110,
            CRAFT_H = 86;
    /** Settings page: the band is at least this high while it is open (fewer when the window is too short). */
    public static final int SETTINGS_MIN_H = 160;
    /** Left edge of the 3x9: after the armour column, the model and the offhand. */
    public static final int INV_X = PAD + ARMOUR_W + 1 + MODEL_W + 1 + 18 + 4;
    /** Left edge of the 3x2 buttons. */
    public static final int BUTTONS_X = INV_X + INV_W + GAP;
    /** Right edge of the bottom row (the buttons' right edge). */
    public static final int BOTTOM_RIGHT = BUTTONS_X + BUTTON_COLS * BUTTON_STEP - 1;
    /** Height the window adds around the top band (without the status line). */
    public static final int CHROME_H = GRID_Y + GAP + BOTTOM_H + PAD;
    /** Width the window adds around the grid zone: the two pads. */
    public static final int CHROME_W = 2 * PAD;
    /** Right edge of the window while the crafting 3x3 shows. */
    public static final int CRAFT_RIGHT = BOTTOM_RIGHT + GAP + CRAFT_W + PAD;
    /** Narrowest window: the bottom row. */
    public static final int MIN_W = BOTTOM_RIGHT + PAD;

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

        public boolean contains(double px, double py) {
            return px >= x && px < right() && py >= y && py < bottom();
        }
    }

    /** Grid zone: the grid plus its scroll bar when it scrolls, never narrower than 15 columns. */
    public static int zoneW(VaultLogic.Grid g) {
        return Math.max(MIN_ZONE, g.columns() * 18 + (g.scrolls() ? BAR : 0));
    }

    /** Most columns a window {@code screenW} wide can hold (never fewer than 15: the window then may not fit). */
    public static int maxColumns(int screenW) {
        return Math.max(VaultLogic.COLUMNS, (screenW - 2 * SCREEN_MARGIN - CHROME_W - BAR) / 18);
    }

    /** Most grid rows a window {@code screenH} high can show. */
    public static int maxRows(int screenH, boolean status) {
        return (screenH - 2 * SCREEN_MARGIN - CHROME_H - (status ? STATUS_H + GAP : 0)) / 18;
    }

    /** The settings page's height: at least {@link #SETTINGS_MIN_H} when the screen has room, never below the band. */
    public static int settingsH(int bandH, int screenH, boolean status) {
        int room = screenH - 2 * SCREEN_MARGIN - CHROME_H - (status ? STATUS_H + GAP : 0);
        return Math.max(bandH, Math.min(SETTINGS_MIN_H, room));
    }

    /**
     * Every part of the screen.
     *
     * @param bar    the grid's scroll bar, or null when the grid doesn't scroll
     * @param status the status line, or null when the player turned it off
     */
    public record Layout(int zoneW, int topH, int width, int height, Rect title, Rect fill, Rect search, Rect viewers, Rect grid, Rect bar,
                         Rect buttons, Rect settings, Rect status, Rect armour, Rect model, Rect offhand, Rect inventory,
                         Rect hotbar, Rect craft, Rect toast) {
        /** Button {@code index} of the 3x2 block, row by row. */
        public Rect button(int index) {
            return new Rect(buttons.x() + index % BUTTON_COLS * BUTTON_STEP, buttons.y() + index / BUTTON_COLS * BUTTON_STEP, BUTTON, BUTTON);
        }

        /** Top of the bottom row. */
        public int bottomY() {
            return armour.y();
        }
    }

    /**
     * The layout for a grid.
     *
     * @param settingsH the settings page's height when it is open ({@link #settingsH}), else 0
     * @param status    the status line shows
     * @param craft     the crafting 3x3 shows
     */
    public static Layout of(VaultLogic.Grid grid, int settingsH, boolean status, boolean craft) {
        int zone = zoneW(grid);
        int topH = Math.max(grid.visibleRows() * 18, settingsH);
        int width = Math.max(zone + CHROME_W, MIN_W);
        if (craft) width = Math.max(width, CRAFT_RIGHT);
        Rect search = new Rect(width - PAD - SEARCH_W, SEARCH_Y, SEARCH_W, SEARCH_H);
        Rect viewers = new Rect(search.x() - 4 - VIEWERS_W, TITLE_Y - 1, VIEWERS_W, 10);
        Rect title = new Rect(PAD, TITLE_Y, viewers.x() - 4 - PAD, 9);
        Rect fill = new Rect(PAD, FILL_Y, width - 2 * PAD, FILL_H);
        Rect gridR = new Rect(PAD, GRID_Y, grid.columns() * 18, grid.visibleRows() * 18);
        Rect bar = grid.scrolls() ? new Rect(PAD + grid.columns() * 18 + 2, GRID_Y, 8, grid.visibleRows() * 18) : null;
        Rect settings = new Rect(PAD, GRID_Y, width - 2 * PAD, topH);
        int y = GRID_Y + topH + GAP;
        Rect statusR = null;
        if (status) {
            statusR = new Rect(PAD, y, width - 2 * PAD, STATUS_H);
            y += STATUS_H + GAP;
        }
        Rect armour = new Rect(PAD, y, ARMOUR_W, 72);
        Rect model = new Rect(armour.right() + 1, y, MODEL_W, MODEL_H);
        Rect offhand = new Rect(model.right() + 1, y + 54, 18, 18);
        Rect inv = new Rect(INV_X, y, INV_W, 54);
        Rect hotbar = new Rect(INV_X, y + 58, INV_W, 18);
        Rect buttons = new Rect(BUTTONS_X, y, BOTTOM_RIGHT - BUTTONS_X, 2 * BUTTON_STEP - 1);
        Rect craftR = new Rect(BOTTOM_RIGHT + GAP, y, CRAFT_W, CRAFT_H);
        int height = y + (craft ? CRAFT_H : BOTTOM_H) + PAD;
        Rect toast = new Rect(PAD + 20, height - PAD - 14, width - 2 * PAD - 40, 14);
        return new Layout(zone, topH, width, height, title, fill, search, viewers, gridR, bar, buttons, settings, statusR, armour, model, offhand,
                inv, hotbar, craftR, toast);
    }
}

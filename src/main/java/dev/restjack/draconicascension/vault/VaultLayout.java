package dev.restjack.draconicascension.vault;

/**
 * The Rift Vault screen's layout in GUI pixels, kept pure so it can be unit-tested (run 2e, redone in run 2f). The
 * screen reads every position from a {@link Layout}; nothing here touches Minecraft.
 * <p>
 * Run 2f ("Forged" skin, docs/jobs/19-run-2f-2g.md):
 * <ul>
 *     <li>Header: the title (channel name or tier) with three colour dots, the tier under it in the accent colour, a
 *     thin fill bar; on the right the search box, and left of it the heads of other players viewing.</li>
 *     <li>Top band: the grid (full width: the info panel is gone), and a column of 6 buttons: settings, sort, fill
 *     existing, deposit, restock, pin. The settings page covers the grid; it scrolls, and the band is at least
 *     {@link #SETTINGS_MIN_H} high while it is open (when the window allows).</li>
 *     <li>An optional status line (the player's choice; pop-up hints are the default).</li>
 *     <li>Bottom: the player area as in the survival inventory: armour column, player model, offhand, then the 3x9 and
 *     the hotbar. The crafting 3x3 (when on) sits to the right; the window widens for it.</li>
 * </ul>
 */
public final class VaultLayout {
    private VaultLayout() {}

    public static final int PAD = 8, GAP = 4, BAR = 10, BUTTON = 18, BUTTON_STEP = 19, BUTTONS = 6,
            SIDE_H = BUTTONS * BUTTON_STEP - 1, STATUS_H = 12, SCREEN_MARGIN = 4, MIN_ZONE = 270;
    /** Header rows: title, tier line, fill bar; the grid starts below. */
    public static final int TITLE_Y = 6, TIER_Y = 16, FILL_Y = 26, FILL_W = 120, FILL_H = 3, GRID_Y = 32;
    public static final int SEARCH_W = 130, SEARCH_H = 14, SEARCH_Y = 7, VIEWERS_W = 64;
    /** Player area: label row, 3x9 (54) + 4 + hotbar (18); armour and the model beside it. */
    public static final int INV_LABEL = 10, INV_W = 162, INV_H = 76, BOTTOM_H = INV_LABEL + INV_H, ARMOUR_W = 18, MODEL_W = 50,
            MODEL_H = 72, CRAFT_W = 110;
    /** Settings page: the band is at least this high while it is open (fewer when the window is too short). */
    public static final int SETTINGS_MIN_H = 160;
    /** Height the window adds around the top band (without the status line). */
    public static final int CHROME_H = GRID_Y + GAP + BOTTOM_H + PAD;
    /** Width the window adds around the grid zone: pads, the gap and the buttons. */
    public static final int CHROME_W = PAD + GAP + BUTTON + PAD;
    /** Left edge of the 3x9: after the armour column, the model and the offhand. */
    public static final int INV_X = PAD + ARMOUR_W + 3 + MODEL_W + 3 + 18 + 6;
    /** Right edge of the window while the crafting 3x3 shows. */
    public static final int CRAFT_RIGHT = INV_X + INV_W + 8 + CRAFT_W + PAD;
    /** Narrowest window. */
    public static final int MIN_W = MIN_ZONE + CHROME_W;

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
                         Rect buttons, Rect settings, Rect status, Rect armour, Rect model, Rect offhand, Rect invLabel, Rect inventory,
                         Rect hotbar, Rect craft, Rect toast) {
        public Rect button(int index) {
            return new Rect(buttons.x(), buttons.y() + index * BUTTON_STEP, BUTTON, BUTTON);
        }

        /** Top of the player area. */
        public int bottomY() {
            return invLabel.y();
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
        int topH = Math.max(SIDE_H, Math.max(grid.visibleRows() * 18, settingsH));
        int width = zone + CHROME_W;
        if (craft) width = Math.max(width, CRAFT_RIGHT);
        int buttonsX = width - PAD - BUTTON;
        Rect search = new Rect(buttonsX + BUTTON - SEARCH_W, SEARCH_Y, SEARCH_W, SEARCH_H);
        Rect viewers = new Rect(search.x() - 4 - VIEWERS_W, SEARCH_Y + 2, VIEWERS_W, 10);
        Rect title = new Rect(PAD, TITLE_Y, viewers.x() - 4 - PAD, 20);
        Rect fill = new Rect(PAD, FILL_Y, FILL_W, FILL_H);
        Rect gridR = new Rect(PAD, GRID_Y, grid.columns() * 18, grid.visibleRows() * 18);
        Rect bar = grid.scrolls() ? new Rect(PAD + grid.columns() * 18 + 2, GRID_Y, 8, grid.visibleRows() * 18) : null;
        Rect buttons = new Rect(buttonsX, GRID_Y, BUTTON, SIDE_H);
        Rect settings = new Rect(PAD, GRID_Y, buttonsX - GAP - PAD, topH);
        int y = GRID_Y + topH + GAP;
        Rect statusR = null;
        if (status) {
            statusR = new Rect(PAD, y, width - 2 * PAD, STATUS_H);
            y += STATUS_H + GAP;
        }
        int slotsY = y + INV_LABEL;
        Rect armour = new Rect(PAD, slotsY, ARMOUR_W, 72);
        Rect model = new Rect(armour.right() + 3, slotsY, MODEL_W, MODEL_H);
        Rect offhand = new Rect(model.right() + 3, slotsY + 54, 18, 18);
        Rect label = new Rect(PAD, y, INV_X + INV_W - PAD, INV_LABEL);
        Rect inv = new Rect(INV_X, slotsY, INV_W, 54);
        Rect hotbar = new Rect(INV_X, slotsY + 58, INV_W, 18);
        Rect craftR = new Rect(INV_X + INV_W + 8, y, CRAFT_W, BOTTOM_H);
        int height = y + BOTTOM_H + PAD;
        Rect toast = new Rect(PAD + 20, height - PAD - 14, width - 2 * PAD - 40, 14);
        return new Layout(zone, topH, width, height, title, fill, search, viewers, gridR, bar, buttons, settings, statusR, armour, model, offhand,
                label, inv, hotbar, craftR, toast);
    }
}

package dev.restjack.draconicascension.vault;

/**
 * The Rift Vault screen's layout in GUI pixels, kept pure so it can be unit-tested (run 2e, redone in run 2f). The
 * screen reads every position from a {@link Layout}; nothing here touches Minecraft.
 * <p>
 * Compact vanilla layout (the owner, 2026-12-05), Sophisticated Storage style:
 * <ul>
 *     <li>Header, one line: the title (channel name or tier); the search field on the right while it is open. The
 *     scope, colours and fill bar live on the settings page.</li>
 *     <li>Top band: the grid, full width. The settings page covers it; it scrolls, and the band is at least
 *     {@link #SETTINGS_MIN_H} high while it is open (when the window allows).</li>
 *     <li>An optional status line (the player's choice; pop-up hints are the default).</li>
 *     <li>Bottom row, centred on a narrower lower panel joined under the top one (no empty sides): the 3x9 and the
 *     hotbar, the crafting 3x3 (when on) right of them.</li>
 *     <li>A tab on the window's right edge holding the 7 buttons in a column (settings, sort, fill, deposit, restock,
 *     pin, search).</li>
 * </ul>
 */
public final class VaultLayout {
    private VaultLayout() {}

    public static final int PAD = 7, GAP = 4, BAR = 10, BUTTON = 18, BUTTON_STEP = 19, BUTTONS = 7,
            STATUS_H = 12, SCREEN_MARGIN = 4, MIN_ZONE = 270;
    /** Header: one text line; the grid starts below. */
    public static final int TITLE_Y = 6, GRID_Y = 17;
    /**
     * #250: the pop-up hint: its text is the pop-up's width less this, in at most this many lines (it grows up 10 px a
     * line); a longer message ends in "..." on the last line.
     */
    public static final int TOAST_PAD = 16, TOAST_LINES = 3;
    /** #250: px between a settings row's label column and its values. */
    public static final int LABEL_GAP = 5;
    public static final int SEARCH_W = 120, SEARCH_H = 12, SEARCH_Y = 3;
    /** Bottom row: 3x9 (54) + 4 + hotbar (18); the crafting 3x3 right of it. */
    public static final int INV_W = 162, INV_H = 76, BOTTOM_H = INV_H, CRAFT_W = 110, CRAFT_H = 96;
    /** Band to the 3x9, as in a vanilla chest: room for the "Inventory" label, which sits {@link #INV_LABEL} above it. */
    public static final int INV_GAP = 16, INV_LABEL = 11;
    /** The button tab: 4 px under the panel's edge, then the buttons with 1 px each side and the tab's 4 px frame. */
    public static final int TAB_W = 24, TAB_OVERLAP = 4, TAB_PAD = 4;
    /** Settings page: the band is at least this high while it is open (fewer when the window is too short). */
    public static final int SETTINGS_MIN_H = 160;
    /** Height the window adds around the top band (without the status line). */
    public static final int CHROME_H = GRID_Y + INV_GAP + BOTTOM_H + PAD;
    /** Width the panel adds around the grid zone: the two pads. */
    public static final int CHROME_W = 2 * PAD;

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

    /** #250: where a card's values start, from its left edge: the widest label (px) plus {@link #LABEL_GAP}. */
    public static int valueColumn(int... labelWidths) {
        int w = 0;
        for (int l : labelWidths) w = Math.max(w, l);
        return w + LABEL_GAP;
    }

    /** Grid zone: the grid plus its scroll bar when it scrolls, never narrower than 15 columns. */
    public static int zoneW(VaultLogic.Grid g) {
        return Math.max(MIN_ZONE, g.columns() * 18 + (g.scrolls() ? BAR : 0));
    }

    /** Most columns a window {@code screenW} wide can hold (never fewer than 15: the window then may not fit). */
    public static int maxColumns(int screenW) {
        return Math.max(VaultLogic.COLUMNS, (screenW - 2 * SCREEN_MARGIN - CHROME_W - TAB_W - BAR) / 18);
    }

    /** Height the band may take in a window {@code screenH} high (the crafting 3x3 is taller than the inventory). */
    private static int room(int screenH, boolean status, boolean craft) {
        return screenH - 2 * SCREEN_MARGIN - CHROME_H - (status ? STATUS_H + GAP : 0) - (craft ? CRAFT_H - BOTTOM_H : 0);
    }

    /** Most grid rows a window {@code screenH} high can show. */
    public static int maxRows(int screenH, boolean status, boolean craft) {
        return room(screenH, status, craft) / 18;
    }

    /** The settings page's height: at least {@link #SETTINGS_MIN_H} when the screen has room, never below the band. */
    public static int settingsH(int bandH, int screenH, boolean status, boolean craft) {
        return Math.max(bandH, Math.min(SETTINGS_MIN_H, room(screenH, status, craft)));
    }

    /**
     * Every part of the screen. {@code panelW} is the main panel; the button tab sits right of it, up to {@code width}.
     *
     * @param bar    the grid's scroll bar, or null when the grid doesn't scroll
     * @param status the status line, or null when the player turned it off
     */
    public record Layout(int zoneW, int topH, int panelW, int topPanelH, int width, int height, Rect title, Rect search, Rect grid, Rect bar,
                         Rect tab, Rect buttons, Rect settings, Rect status, Rect lower, Rect inventory, Rect hotbar, Rect craft, Rect toast) {
        /** Button {@code index} of the column, top down. */
        public Rect button(int index) {
            return new Rect(buttons.x(), buttons.y() + index * BUTTON_STEP, BUTTON, BUTTON);
        }

        /** How many buttons the tab holds now (one while the settings page is open). */
        public int shownButtons() {
            return (buttons.h() + 1) / BUTTON_STEP;
        }

        /** Top of the bottom row. */
        public int bottomY() {
            return inventory.y();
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
        int bottomW = INV_W + (craft ? GAP + CRAFT_W : 0);
        int panelW = Math.max(zone, bottomW) + CHROME_W;
        int width = panelW + TAB_W;
        Rect search = new Rect(panelW - PAD - SEARCH_W, SEARCH_Y, SEARCH_W, SEARCH_H);
        Rect title = new Rect(PAD, TITLE_Y, panelW - 2 * PAD, 9);
        Rect gridR = new Rect(PAD, GRID_Y, grid.columns() * 18, grid.visibleRows() * 18);
        Rect bar = grid.scrolls() ? new Rect(PAD + grid.columns() * 18 + 2, GRID_Y, 8, grid.visibleRows() * 18) : null;
        Rect settings = new Rect(PAD, GRID_Y, panelW - 2 * PAD, topH);
        // the settings page shows only its own button: the tab shrinks to it
        int shown = settingsH > 0 ? 1 : BUTTONS;
        Rect buttons = new Rect(panelW + 1, GRID_Y, BUTTON, shown * BUTTON_STEP - 1);
        Rect tab = new Rect(panelW - TAB_OVERLAP, GRID_Y - TAB_PAD, width - panelW + TAB_OVERLAP, buttons.h() + 2 * TAB_PAD);
        int y = GRID_Y + topH + GAP;
        Rect statusR = null;
        if (status) {
            statusR = new Rect(PAD, y, panelW - 2 * PAD, STATUS_H);
            y += STATUS_H + GAP;
        }
        // the top panel ends a pad below the band; the lower panel (just the bottom row and its pads) is joined under it
        int topPanelH = y - GAP + PAD;
        y += INV_GAP - GAP;
        int invX = (panelW - bottomW) / 2;
        Rect inv = new Rect(invX, y, INV_W, 54);
        Rect hotbar = new Rect(invX, y + 58, INV_W, 18);
        Rect craftR = new Rect(inv.right() + GAP, y, CRAFT_W, CRAFT_H);
        int height = Math.max(y + (craft ? CRAFT_H : BOTTOM_H) + PAD, tab.bottom());
        Rect lower = new Rect(invX - PAD, topPanelH - 4, bottomW + 2 * PAD, height - topPanelH + 4);
        Rect toast = new Rect(lower.x() + 4, height - PAD - 14, lower.w() - 8, 14);
        return new Layout(zone, topH, panelW, topPanelH, width, height, title, search, gridR, bar, tab, buttons, settings, statusR,
                lower, inv, hotbar, craftR, toast);
    }
}

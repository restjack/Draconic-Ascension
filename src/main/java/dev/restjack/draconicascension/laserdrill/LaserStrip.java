package dev.restjack.draconicascension.laserdrill;

import java.util.ArrayList;
import java.util.List;

/**
 * #473: the Laser Drill's settings strip above the hotbar (hold V), which replaced the V wheel. Plain Java, so unit
 * tests can check it: the tabs, which tiles each tab has, the layout in GUI pixels, where the strip sits, the
 * scroll / number-key moves and what each tile sends. The client view is {@code laserdrill.client.LaserDrillStrip}.
 * <p>
 * Five numbered tabs: 1 Dig (Mode, Size, Length in Tunnel mode, Floor), 2 Items (Filter, Magnet, Chest, Tank, Fill,
 * Light), 3 Restore (while a Restore module is fitted: Restore on / off, Material, Topsoil, Layers, Mine ores, Plants,
 * Trees, Flowing, Area, Keep fill (#479), Take out), 4 Modules (one tile per module kind the drill can switch) and 5 Sound (Hum, Volume,
 * Sounds on / off, and Undo while the server keeps digs). Depth and Range are gone (always one layer a swing, always the
 * full reach): see {@link LaserDrillMath.Settings#clamped()}.
 */
public final class LaserStrip {
    private LaserStrip() {}

    // ------------------------------------------------------------------ tabs

    public static final int DIG = 0, ITEMS = 1, RESTORE = 2, MODULES = 3, SOUND = 4, TABS = 5;
    /** Lang names: {@code screen.draconicascension.laser_drill_wheel.tab.<name>}. */
    public static final String[] TAB_NAMES = {"dig", "items", "restore", "modules", "sound"};

    // ------------------------------------------------------------------ tiles

    /** Tile ids. A module kind on the Modules tab is {@link #MODULE} plus its place in the drill's switchable kinds. */
    public static final int MODE = 0, SIZE = 1, LENGTH = 2, FLOOR = 3, FILTER = 4, MAGNET = 5, CHEST = 6, TANK = 7, FILL = 8, LIGHT = 9,
            RESTORE_ON = 10, OPTION = 11, TAKE_OUT = OPTION + LaserRestore.OPTIONS, HUM = TAKE_OUT + 1, VOLUME = HUM + 1, SOUNDS = VOLUME + 1,
            UNDO = SOUNDS + 1, MODULE = 100;
    /**
     * The Restore tab's options in the order the owner asked for (#473): Material, Topsoil, Layers, Mine ores, Plants,
     * Trees, Flowing, Area; #479: Keep fill last, next to Take out (both are about the store).
     */
    public static final int[] RESTORE_ORDER = {LaserRestore.OPT_MATERIAL, LaserRestore.OPT_TOPSOIL, LaserRestore.OPT_LAYERS, LaserRestore.OPT_MINE,
            LaserRestore.OPT_PLANTS, LaserRestore.OPT_TREES, LaserRestore.OPT_FLOWING, LaserRestore.OPT_AREA, LaserRestore.OPT_KEEP};

    /**
     * The tiles of {@code tab}, in order.
     *
     * @param tunnel   the drill is in Tunnel mode (the Length tile shows)
     * @param restore  a Restore module is fitted (on or off): the Restore tab has tiles
     * @param modules  how many module kinds the drill can switch (the Modules tab's tiles)
     * @param undo     the server keeps digs to undo (the config's undo is on): the Undo tile shows
     */
    public static List<Integer> tiles(int tab, boolean tunnel, boolean restore, int modules, boolean undo) {
        List<Integer> out = new ArrayList<>();
        switch (tab) {
            case DIG -> {
                out.add(MODE);
                out.add(SIZE);
                if (tunnel) out.add(LENGTH);
                out.add(FLOOR);
            }
            case ITEMS -> out.addAll(List.of(FILTER, MAGNET, CHEST, TANK, FILL, LIGHT));
            case RESTORE -> {
                if (restore) {
                    out.add(RESTORE_ON);
                    for (int o : RESTORE_ORDER) out.add(OPTION + o);
                    out.add(TAKE_OUT);
                }
            }
            case MODULES -> {
                for (int i = 0; i < modules; i++) out.add(MODULE + i);
            }
            case SOUND -> {
                out.addAll(List.of(HUM, VOLUME, SOUNDS));
                if (undo) out.add(UNDO);
            }
            default -> {}
        }
        return out;
    }

    /** The setting ({@code LaserDrillMath.K_*}) a tile sends in {@code LaserDrillNet.Set}, or -1 for one that sends something else. */
    public static int key(int tile) {
        return switch (tile) {
            case MODE -> LaserDrillMath.K_MODE;
            case SIZE -> LaserDrillMath.K_SIZE;
            case LENGTH -> LaserDrillMath.K_LENGTH;
            case FLOOR -> LaserDrillMath.K_FLOOR;
            case FILTER -> LaserDrillMath.K_FILTER;
            case MAGNET -> LaserDrillMath.K_MAGNET;
            case CHEST -> LaserDrillMath.K_CHEST;
            case TANK -> LaserDrillMath.K_TANK;
            case FILL -> LaserDrillMath.K_FILL;
            case LIGHT -> LaserDrillMath.K_LIGHT;
            case HUM -> LaserDrillMath.K_HUM;
            case VOLUME -> LaserDrillMath.K_VOLUME;
            case SOUNDS -> LaserDrillMath.K_MUTE;
            default -> -1;
        };
    }

    /** The Restore option ({@code LaserRestore.OPT_*}) of a tile, or -1. */
    public static int option(int tile) {
        return tile >= OPTION && tile < OPTION + LaserRestore.OPTIONS ? tile - OPTION : -1;
    }

    /** The place in the drill's switchable module kinds of a Modules tab tile, or -1. */
    public static int moduleIndex(int tile) {
        return tile >= MODULE ? tile - MODULE : -1;
    }

    /** The module kind (a {@link LaserDrillMath#SWITCHABLE} type name) a tile needs fitted, or null: Size the AOE module, the Items tiles theirs. */
    public static String needsModule(int tile) {
        if (tile == RESTORE_ON) return "laser_restore";
        int key = key(tile);
        return key < 0 ? null : LaserDrillMath.sliceModule(key);
    }

    /** The tile's lang name ({@code screen.draconicascension.laser_drill_wheel.<name>}); null for a module kind (its own name). */
    public static String name(int tile) {
        if (tile >= MODULE) return null;
        if (option(tile) >= 0) return "restore." + LaserRestore.OPTION_KEYS[option(tile)];
        return switch (tile) {
            case RESTORE_ON -> "restore";
            case TAKE_OUT -> "take_out";
            case SOUNDS -> "sounds";
            case UNDO -> "undo";
            default -> LaserDrillMath.KEY_NAMES[key(tile)];
        };
    }

    /**
     * 437c: is a Restore tile locked for this drill (its tier is too low; the Creative drill has every one)? Locked
     * tiles are drawn dimmed with a lock and the info line names the tier they need ({@link LaserRestore#needs}).
     */
    public static boolean locked(int tile, int tier, boolean creative) {
        int o = option(tile);
        return o >= 0 && !LaserRestore.allowed(tier, creative, o);
    }

    // ------------------------------------------------------------------ moving

    /** Scroll (no Shift): the next or previous tile, wrapping; 0 when the tab has none. */
    public static int move(int selected, int count, int dir) {
        return count <= 0 ? 0 : Math.floorMod(selected + Integer.signum(dir), count);
    }

    /** Shift + scroll: the next or previous tab, wrapping. */
    public static int tab(int tab, int dir) {
        return Math.floorMod(tab + Integer.signum(dir), TABS);
    }

    /** A number key (1 to 5) while V is held: that tab (0 to 4); -1 for any other number. */
    public static int tabOfNumber(int number) {
        return number >= 1 && number <= TABS ? number - 1 : -1;
    }

    /** The selected tile of a tab whose tile count changed (a mode change, a module taken out): kept in range. */
    public static int keep(int selected, int count) {
        return count <= 0 ? 0 : Math.max(0, Math.min(count - 1, selected));
    }

    /** The first tile shown when a tab has more tiles than {@link #SHOWN}: as before, moved just enough to show the selected one. */
    public static int first(int first, int selected, int count) {
        int max = Math.max(0, count - SHOWN);
        int f = Math.max(0, Math.min(max, first));
        if (selected < f) f = selected;
        if (selected >= f + SHOWN) f = selected - SHOWN + 1;
        return Math.max(0, Math.min(max, f));
    }

    /** A number value one step on, wrapping past the ends (a click only goes one way, so 100% goes on to 0%). */
    public static int cycle(int value, int min, int max, int step, int dir) {
        int next = value + Integer.signum(dir) * step;
        if (next > max) return min;
        if (next < min) return max;
        return next;
    }

    // ------------------------------------------------------------------ layout (GUI pixels)

    /** The strip's size; the smallest game window (320 x 240 GUI pixels) has room for it. */
    public static final int W = 300, PAD = 3, TAB_H = 18, TILE_W = 46, TILE_H = 38, PITCH = TILE_W + 2, INFO_LINES = 3, LINE = 9;
    /** Where the rows start, from the strip's top. #474: the info line sits 1 px under the tiles, to make room for a third line. */
    public static final int TILES_Y = PAD + TAB_H + 1, INFO_Y = TILES_Y + TILE_H + 1;
    /** #474: the last info line's empty bottom pixel row (a font line is 9 px, its letters 8) counts as part of the bottom gap. */
    public static final int H = INFO_Y + INFO_LINES * LINE - 1 + PAD;
    /** Tiles shown at once; a tab with more scrolls along (small arrows say there are more). */
    public static final int SHOWN = (W - 2 * PAD + 2) / PITCH;
    /** The tiles' left edge: the row centred in the strip. */
    public static final int TILES_X = (W - (SHOWN * PITCH - 2)) / 2;
    /** A tab: number, icon and a gap; the open tab adds its name. */
    public static final int TAB_W = 30, TAB_NAME_GAP = 3;
    /** Inside a tile: icon top, name line, value chip. */
    public static final int ICON_Y = 2, NAME_Y = 19, CHIP_Y = 28, CHIP_H = 9, CHIP_PAD = 3;
    /** Room for a tile's name, and for its value inside the chip. */
    public static final int NAME_ROOM = TILE_W - 2, CHIP_ROOM = TILE_W - 2 - 2 * CHIP_PAD;
    /** Room for the info lines. */
    public static final int INFO_ROOM = W - 2 * PAD - 2;
    /** Space kept above the hotbar for hearts, armour and the XP bar; space kept under the crosshair. */
    public static final int ABOVE_HOTBAR = 50, UNDER_CROSSHAIR = 10, HOTBAR = 22;

    /** The open tab's width with its name ({@code nameWidth} pixels), the others {@link #TAB_W}. */
    public static int tabWidth(boolean open, int nameWidth) {
        return open ? TAB_W + nameWidth + TAB_NAME_GAP : TAB_W;
    }

    /** Room left on the tab row, right of the tabs, for the energy and store lines (the open tab's name is {@code nameWidth}). */
    public static int topRightRoom(int nameWidth) {
        return W - 2 * PAD - (TABS - 1) * (TAB_W + 1) - tabWidth(true, nameWidth) - 4;
    }

    /** The strip's left edge on a screen {@code width} wide: centred, like the hotbar. */
    public static int left(int width) {
        return (width - W) / 2;
    }

    /**
     * The strip's top on a screen {@code height} high: just above the hotbar, hearts and XP bar; on a small screen it
     * moves down over the hearts rather than up to the crosshair, but never onto the hotbar.
     */
    public static int top(int height) {
        int wanted = height - ABOVE_HOTBAR - H;
        int lowest = height - HOTBAR - H;
        return Math.min(lowest, Math.max(wanted, height / 2 + UNDER_CROSSHAIR));
    }

    /** The tile under the point (x, y) relative to the strip, as a place in the row shown (0 to {@link #SHOWN} - 1), or -1. */
    public static int tileAt(double x, double y) {
        if (y < TILES_Y || y >= TILES_Y + TILE_H || x < TILES_X) return -1;
        int i = (int) ((x - TILES_X) / PITCH);
        return i < SHOWN && x - TILES_X - i * PITCH < TILE_W ? i : -1;
    }

    // ------------------------------------------------------------------ tile pictures

    /** #474: a picture cell: empty, a block the beam digs (red), an ore it takes (teal), a block that stays (grey). */
    public static final int CELL_EMPTY = 0, CELL_DIG = 1, CELL_ORE = 2, CELL_STAYS = 3;
    /** The colours of {@link #CELL_EMPTY}, {@link #CELL_DIG}, {@link #CELL_ORE} and {@link #CELL_STAYS}. */
    public static final int[] CELL_COLOURS = {0, 0xFFE0453A, 0xFF35D6C4, 0xFF7C7C86};
    /** The Mode picture: {@code MODE_GRID} x {@code MODE_GRID} cells of {@code MODE_CELL} pixels (15 px in the 16 px icon spot). */
    public static final int MODE_GRID = 5, MODE_CELL = 3;

    /**
     * #474: the Mode tile's picture, row by row ({@link #CELL_DIG} red, {@link #CELL_ORE} teal, {@link #CELL_STAYS} grey).
     * Area: every block dug, a full red square; Ore only: scattered ores in stone that stays; Vein: a connected chain of
     * ore in stone that stays; Tunnel: a small dug square in the middle. Any other mode draws as Area.
     */
    public static int[] modePicture(int mode) {
        final int d = CELL_DIG, o = CELL_ORE, s = CELL_STAYS;
        return switch (mode) {
            case LaserDrillMath.ORE -> new int[]{
                    s, s, s, o, s,
                    s, o, s, s, s,
                    s, s, s, s, o,
                    o, s, s, s, s,
                    s, s, o, s, s};
            case LaserDrillMath.VEIN -> new int[]{
                    o, s, s, s, s,
                    o, o, s, s, s,
                    s, o, o, s, s,
                    s, s, o, o, s,
                    s, s, s, o, o};
            case LaserDrillMath.TUNNEL -> new int[]{
                    s, s, s, s, s,
                    s, d, d, d, s,
                    s, d, d, d, s,
                    s, d, d, d, s,
                    s, s, s, s, s};
            default -> new int[]{
                    d, d, d, d, d,
                    d, d, d, d, d,
                    d, d, d, d, d,
                    d, d, d, d, d,
                    d, d, d, d, d};
        };
    }

    /** The Size picture's box (16 px, the icon spot) and the most cells a side it draws (the widest square, 15 x 15). */
    public static final int SIZE_BOX = 16, SIZE_CAP = LaserDrillMath.MAX_SIZE;

    /** #474: how many cells a side the Size tile draws for a square {@code width} blocks wide: 1 to {@link #SIZE_CAP}. */
    public static int sizeCells(int width) {
        return Math.max(1, Math.min(SIZE_CAP, width));
    }

    /** #474: one cell's side in whole pixels for {@code cells} a side: the biggest that fits the box (5 px at 3 x 3, 1 px at 9 x 9 and up). */
    public static int sizeCellPixels(int cells) {
        return Math.max(1, SIZE_BOX / sizeCells(cells));
    }

    /**
     * #474: the Size tile's picture, {@link #SIZE_BOX} x {@link #SIZE_BOX} pixels row by row: 0 empty, 1 or 2 a cell
     * (a checker of two shades, so each block of the square shows). The square is {@link #sizeCells} cells a side,
     * centred, in whole pixels so it stays crisp.
     */
    public static int[] sizePicture(int width) {
        int n = sizeCells(width), px = sizeCellPixels(n), side = n * px, from = (SIZE_BOX - side) / 2;
        int[] out = new int[SIZE_BOX * SIZE_BOX];
        for (int y = 0; y < side; y++)
            for (int x = 0; x < side; x++) out[(from + y) * SIZE_BOX + from + x] = ((x / px + y / px) & 1) == 0 ? 1 : 2;
        return out;
    }

    // ------------------------------------------------------------------ info line texts

    /** The strip's lang keys start with this (the V wheel's, kept so old lang files still work). */
    public static final String LANG = "screen.draconicascension.laser_drill_wheel.";

    /**
     * #474: the lang key of what a tile does, the end of its info line. The info line may use the key's {@code .short}
     * or {@code .shorter} form to fit {@link #INFO_LINES}; the tooltip keeps the full text.
     */
    public static String infoKey(int tile, int mode) {
        if (moduleIndex(tile) >= 0) return LANG + "modules.off.info";
        if (tile == MODE) return LANG + "mode." + LaserDrillMath.MODE_NAMES[Math.floorMod(mode, LaserDrillMath.MODES)] + ".info";
        return LANG + name(tile) + ".info";
    }

    /** #474: the lang key of why a tile can't change now (its module is missing, its mode doesn't use it, nothing to undo...). */
    public static String whyKey(int tile, int mode) {
        if (tile == SIZE) return LANG + (mode == LaserDrillMath.VEIN ? "why.vein" : "why.no_aoe");
        if (tile == UNDO) return LANG + "why.no_undo";
        if (tile == TAKE_OUT) return LANG + "restore.store.empty";
        int o = option(tile);
        if (o >= 0) return LANG + "restore.why." + LaserRestore.OPTION_KEYS[o];
        return LANG + switch (tile) {
            case FILTER -> "why.no_filter";
            case MAGNET -> "why.no_magnet";
            case CHEST -> "why.no_link";
            case LIGHT -> "why.no_light";
            case FILL -> "why.no_fill";
            case TANK -> "why.no_tank";
            default -> "why.no_restore";
        };
    }

    /** #474 (437c): the lang key of a locked tile's line: the tier it needs. */
    public static String lockedKey(int tile) {
        return LANG + (LaserRestore.needs(option(tile)) >= LaserRestore.CHAOTIC ? "restore.locked.chaotic" : "restore.locked.draconic");
    }

    // ------------------------------------------------------------------ #478: Restore's preview line

    /**
     * #478: the Restore tab's preview line for {@code r} ({@code area}: the marked box's estimate, {@code percent} how far
     * its count is), longest first, so the strip shows the first that fits: "Fills 42 blocks: 30 Dirt, 8 Stone, 4 Grass
     * Block; you have 120 (store 20, inventory 100, Vault 0). 10 short.", then without the store / inventory / Vault
     * split, then without the kinds. {@code lang} formats a key, {@code block} names a block id ("" for other blocks),
     * {@code num} writes a number.
     */
    public static List<String> planLadder(RestorePlan.Result r, boolean area, int percent, java.util.function.BiFunction<String, Object[], String> lang,
                                          java.util.function.Function<String, String> block, java.util.function.LongFunction<String> num) {
        if (area && percent < 100) return List.of(lang.apply(LANG + "restore.plan.counting", new Object[]{percent}));
        if (r.total() == 0) return List.of(lang.apply(LANG + (area ? "restore.plan.none_area" : "restore.plan.none"), new Object[0]));
        List<String> parts = new ArrayList<>();
        for (RestorePlan.Kind k : RestorePlan.head(r.kinds(), RestorePlan.SHOWN_KINDS))
            parts.add(k.block().isEmpty() ? lang.apply(LANG + "restore.plan.other", new Object[]{num.apply(k.count())})
                    : lang.apply(LANG + "restore.plan.kind", new Object[]{num.apply(k.count()), block.apply(k.block())}));
        int rest = RestorePlan.rest(r.kinds(), RestorePlan.SHOWN_KINDS);
        if (rest > 0) parts.add(lang.apply(LANG + "restore.plan.other", new Object[]{num.apply(rest)}));
        String total = num.apply(r.total());
        String full = lang.apply(LANG + (area ? "restore.plan.area" : "restore.plan.fills"), new Object[]{total, String.join(", ", parts)});
        String bare = lang.apply(LANG + (area ? "restore.plan.area_bare" : "restore.plan.fills_bare"), new Object[]{total});
        String tail;
        String split;
        if (r.free()) {
            tail = split = lang.apply(LANG + "restore.plan.free", new Object[0]);
        } else {
            tail = lang.apply(LANG + "restore.plan.have_total", new Object[]{num.apply(r.have())});
            split = r.vault() ? lang.apply(LANG + "restore.plan.have_vault", new Object[]{num.apply(r.have()), num.apply(r.haveStore()), num.apply(r.haveInventory()), num.apply(r.haveVault())})
                    : lang.apply(LANG + "restore.plan.have", new Object[]{num.apply(r.have()), num.apply(r.haveStore()), num.apply(r.haveInventory())});
        }
        String shortBy = r.isShort() ? lang.apply(LANG + "restore.plan.short", new Object[]{num.apply(r.shortBy())}) : "";
        return List.of(full + split + shortBy, full + tail + shortBy, bare + tail + shortBy);
    }

    /** #478: the short form for the top right of the Restore tab: "Fills 42", or "10 short" when short; "Counting 40%" for a box being counted. */
    public static String planTop(RestorePlan.Result r, boolean area, int percent, java.util.function.BiFunction<String, Object[], String> lang,
                                 java.util.function.LongFunction<String> num) {
        if (area && percent < 100) return lang.apply(LANG + "restore.plan.top_counting", new Object[]{percent});
        if (r.isShort()) return lang.apply(LANG + "restore.plan.top_short", new Object[]{num.apply(r.shortBy())});
        return lang.apply(LANG + "restore.plan.top", new Object[]{num.apply(r.total())});
    }

    /** Blocks one swing takes at most: the square {@code width} wide in Area, Ore only and Tunnel (one layer); one block in Vein. */
    public static long swingBlocks(int mode, int width) {
        return mode == LaserDrillMath.VEIN ? 1 : (long) width * width;
    }
}

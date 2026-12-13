package dev.restjack.draconicascension.laserdrill.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.laserdrill.LaserRestore;
import dev.restjack.draconicascension.laserdrill.LaserStrip;
import dev.restjack.draconicascension.ui.FontWidths;
import dev.restjack.draconicascension.ui.TextTrim;
import dev.restjack.draconicascension.ui.ValueChip;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.ToIntFunction;

import static dev.restjack.draconicascension.laserdrill.LaserStrip.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * #473: the Laser Drill's settings strip ({@link LaserStrip}, drawn by {@code LaserDrillStrip}): which tiles each tab
 * has, the moves (scroll, Shift + scroll, number keys), the tier locks, the layout and where the strip sits, and that
 * every tile's name and value chip fit in both fonts ({@link FontWidths}). Texts are built as {@code LaserDrillStrip}
 * builds them: each lang key, then its {@code .short} and {@code .shorter} forms, the first that fits. Replaces the V
 * wheel's {@code LaserWheelLabelTest}.
 */
class LaserStripTest {
    private static final String T = "screen.draconicascension.laser_drill_wheel.";
    private static final JsonObject LANG;

    static {
        try {
            LANG = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String lang(String key, Object... args) {
        assertTrue(LANG.has(key), "missing " + key);
        return String.format(Locale.ROOT, LANG.get(key).getAsString(), args).replace("{E}", "RF");
    }

    /** As {@code LaserDrillStrip.ladder}: the text, then its .short and .shorter forms the lang has. */
    private static List<String> ladder(String key, Object... args) {
        List<String> out = new ArrayList<>();
        out.add(lang(key, args));
        for (String s : new String[]{".short", ".shorter"}) if (LANG.has(key + s)) out.add(lang(key + s, args));
        return out;
    }

    private record Font(String name, ToIntFunction<String> width) {}

    private static Font[] fonts() {
        return new Font[]{new Font("pixel", FontWidths::pixel), new Font("smooth", FontWidths::smooth)};
    }

    private static boolean fits(ToIntFunction<String> width, List<String> ladder, int room) {
        for (String s : ladder) if (width.applyAsInt(s) <= room) return true;
        return false;
    }

    /** Every tile a drill can show (with the most module kinds), each tab with everything there. */
    private static List<Integer> allTiles() {
        List<Integer> out = new ArrayList<>();
        for (int t = 0; t < TABS; t++) out.addAll(tiles(t, true, true, LaserDrillMath.SWITCHABLE.size(), true));
        return out;
    }

    // ------------------------------------------------------------------ tabs and tiles

    @Test
    void tabsHoldTheOwnersTiles() {
        assertEquals(List.of(MODE, SIZE, FLOOR), tiles(DIG, false, false, 0, false), "Dig: Mode, Size, Floor (no Depth, no Range)");
        assertEquals(List.of(MODE, SIZE, LENGTH, FLOOR), tiles(DIG, true, false, 0, false), "Tunnel mode: its Length too");
        assertEquals(List.of(FILTER, MAGNET, CHEST, TANK, FILL, LIGHT), tiles(ITEMS, false, false, 0, false));
        assertEquals(List.of(), tiles(RESTORE, false, false, 0, false), "no Restore module: an empty tab");
        List<Integer> restore = tiles(RESTORE, false, true, 0, false);
        assertEquals(RESTORE_ON, restore.getFirst(), "#471: Restore on / off first");
        assertEquals(TAKE_OUT, restore.getLast(), "#467: Take out last");
        List<Integer> options = new ArrayList<>();
        for (int o : new int[]{LaserRestore.OPT_MATERIAL, LaserRestore.OPT_TOPSOIL, LaserRestore.OPT_LAYERS, LaserRestore.OPT_MINE,
                LaserRestore.OPT_PLANTS, LaserRestore.OPT_TREES, LaserRestore.OPT_FLOWING, LaserRestore.OPT_AREA, LaserRestore.OPT_KEEP}) options.add(OPTION + o);
        assertEquals(options, restore.subList(1, restore.size() - 1), "the owner's order");
        assertEquals(OPTION + LaserRestore.OPT_KEEP, restore.get(restore.size() - 2), "#479: Keep fill next to Take out");
        assertEquals(List.of(MODULE, MODULE + 1, MODULE + 2), tiles(MODULES, false, false, 3, false));
        assertEquals(List.of(), tiles(MODULES, false, false, 0, false));
        assertEquals(List.of(HUM, VOLUME, SOUNDS), tiles(SOUND, false, false, 0, false));
        assertEquals(List.of(HUM, VOLUME, SOUNDS, UNDO), tiles(SOUND, false, false, 0, true), "#418: Undo while the server keeps digs");
        Set<Integer> seen = new HashSet<>();
        for (int tile : allTiles()) assertTrue(seen.add(tile), "a tile on two tabs: " + tile);
    }

    /** Every setting tile sends its own key; nothing sends Range or a depth any more. */
    @Test
    void tilesSendTheirSettings() {
        Set<Integer> keys = new HashSet<>();
        for (int tile : allTiles()) {
            int key = key(tile);
            if (key >= 0) assertTrue(keys.add(key), "two tiles send " + key);
            assertNotEquals(LaserDrillMath.K_RANGE, key, "Range is retired");
        }
        assertEquals(LaserDrillMath.K_LENGTH, key(LENGTH));
        assertEquals(LaserDrillMath.K_MUTE, key(SOUNDS), "Sounds on / off is mute");
        assertEquals(-1, key(UNDO));
        assertEquals(-1, key(TAKE_OUT));
        assertEquals(LaserRestore.OPT_AREA, option(OPTION + LaserRestore.OPT_AREA));
        assertEquals(LaserRestore.OPT_KEEP, option(OPTION + LaserRestore.OPT_KEEP));
        assertEquals(-1, option(TAKE_OUT), "#479: Take out is not an option");
        assertEquals("restore.keep", name(OPTION + LaserRestore.OPT_KEEP));
        assertFalse(locked(OPTION + LaserRestore.OPT_KEEP, LaserRestore.WYVERN, false), "#479: Keep fill on every drill the module fits");
        assertEquals(-1, option(MODE));
        assertEquals(2, moduleIndex(MODULE + 2));
        assertEquals(-1, moduleIndex(SOUNDS));
        assertEquals("aoe", needsModule(SIZE));
        assertEquals("laser_filter", needsModule(FILTER));
        assertEquals("laser_restore", needsModule(RESTORE_ON));
        assertNull(needsModule(FLOOR));
        assertNull(needsModule(HUM));
    }

    // ------------------------------------------------------------------ moving

    @Test
    void scrollNumberKeysAndShiftScroll() {
        assertEquals(1, move(0, 3, 1));
        assertEquals(0, move(2, 3, 1), "wraps at the end");
        assertEquals(2, move(0, 3, -1), "wraps at the start");
        assertEquals(0, move(0, 0, 1), "an empty tab");
        assertEquals(ITEMS, tab(DIG, 1));
        assertEquals(SOUND, tab(DIG, -1), "Shift + scroll wraps");
        for (int n = 1; n <= 5; n++) assertEquals(n - 1, tabOfNumber(n));
        assertEquals(-1, tabOfNumber(0));
        assertEquals(-1, tabOfNumber(6));
        assertEquals(2, keep(5, 3), "a tile that went: the last one");
        assertEquals(0, keep(4, 0));
    }

    /** A tab with more tiles than fit scrolls along just enough to keep the picked one in view. */
    @Test
    void theRowFollowsThePick() {
        int n = SHOWN + 4;
        assertEquals(0, first(0, SHOWN - 1, n));
        assertEquals(1, first(0, SHOWN, n), "one past the row: moves one");
        assertEquals(n - SHOWN, first(0, n - 1, n), "the last");
        assertEquals(2, first(4, 2, n), "back left");
        assertEquals(0, first(3, 0, SHOWN), "never scrolls a tab that fits");
        for (int f = 0; f < n; f++)
            for (int s = 0; s < n; s++) {
                int got = first(f, s, n);
                assertTrue(s >= got && s < got + SHOWN, "picked " + s + " shown from " + got);
            }
    }

    @Test
    void clicksCycleAndWrap() {
        assertEquals(0, cycle(100, 0, 100, 10, 1), "100% goes on to 0%");
        assertEquals(100, cycle(0, 0, 100, 10, -1));
        assertEquals(60, cycle(50, 0, 100, 10, 1));
        assertEquals(LaserDrillMath.MIN_LENGTH, cycle(LaserDrillMath.MAX_LENGTH, LaserDrillMath.MIN_LENGTH, LaserDrillMath.MAX_LENGTH, LaserDrillMath.LENGTH_STEP, 1));
        assertEquals(0, cycle(4, 0, 4, 1, 1), "Size: past the AOE module's widest back to 1x1");
    }

    // ------------------------------------------------------------------ locks (437c)

    @Test
    void tierLocks() {
        int material = OPTION + LaserRestore.OPT_MATERIAL, plants = OPTION + LaserRestore.OPT_PLANTS, flowing = OPTION + LaserRestore.OPT_FLOWING,
                area = OPTION + LaserRestore.OPT_AREA, mine = OPTION + LaserRestore.OPT_MINE, topsoil = OPTION + LaserRestore.OPT_TOPSOIL;
        assertTrue(locked(material, LaserRestore.WYVERN, false), "Original needs a Draconic drill");
        assertTrue(locked(plants, LaserRestore.WYVERN, false));
        assertTrue(locked(area, LaserRestore.DRACONIC, false), "Area needs a Chaotic drill");
        assertTrue(locked(flowing, LaserRestore.DRACONIC, false));
        assertFalse(locked(mine, LaserRestore.WYVERN, false));
        assertFalse(locked(topsoil, LaserRestore.WYVERN, false));
        assertFalse(locked(plants, LaserRestore.DRACONIC, false));
        for (int tile : allTiles()) {
            assertFalse(locked(tile, LaserRestore.CHAOTIC, false), "a Chaotic drill has every tile: " + tile);
            assertFalse(locked(tile, 0, true), "the Creative drill has every tile: " + tile);
            if (option(tile) < 0) assertFalse(locked(tile, 0, false), "only Restore options lock by tier: " + tile);
        }
        for (String k : new String[]{"restore.locked.draconic", "restore.locked.chaotic"}) assertTrue(lang(T + k).contains("Needs"), k);
    }

    // ------------------------------------------------------------------ #473: old drills

    /** A drill saved with Depth 3 and a short Range loads with one layer and the full reach; every other setting is kept. */
    @Test
    void oldDepthAndRangeLoadAsTheSimpleOnes() {
        LaserDrillMath.Settings old = new LaserDrillMath.Settings(LaserDrillMath.ORE, 3, 40, 12, false, 30, false, true, false, 4,
                LaserDrillMath.TANK_XP, 70, true);
        LaserDrillMath.Settings now = old.clamped();
        assertEquals(LaserDrillMath.DEPTH, now.depth(), "depth 3 reads as 1");
        assertEquals(0, now.range(), "a short range reads as full");
        assertEquals(new LaserDrillMath.Settings(LaserDrillMath.ORE, 1, 40, 0, false, 30, false, true, false, 4, LaserDrillMath.TANK_XP, 70, true), now,
                "mode, length, floor, sounds, magnet, chest, light, fill, tank, hum and mute kept");
        assertEquals(0, LaserDrillMath.Settings.DEFAULT.with(LaserDrillMath.K_RANGE, 8).range(), "a Range change does nothing");
        assertEquals(LaserDrillMath.DEPTH, LaserDrillMath.Settings.DEFAULT.depth());
        assertEquals(LaserDrillMath.Settings.DEFAULT, LaserDrillMath.Settings.DEFAULT.clamped(), "a new drill is unchanged");
    }

    // ------------------------------------------------------------------ layout

    @Test
    void theStripSitsAboveTheHotbarAndUnderTheCrosshair() {
        assertTrue(W <= 320 - 2 * 4, "fits the narrowest game window");
        assertTrue(SHOWN >= 6, "the Items tab's six tiles fit without scrolling");
        assertTrue(TILES_X + SHOWN * PITCH - 2 <= W - PAD, "the row inside the strip");
        assertTrue(INFO_Y >= TILES_Y + TILE_H, "info under the tiles");
        assertTrue(CHIP_Y + CHIP_H <= TILE_H, "the chip inside its tile");
        assertTrue(NAME_Y + LINE <= CHIP_Y + 1, "name above the chip");
        for (int h = 240; h <= 2160; h++) {
            int top = top(h);
            assertTrue(top >= h / 2 + 8, h + ": the strip is clear of the crosshair (top " + top + ")");
            assertTrue(top + H <= h - HOTBAR, h + ": the strip is clear of the hotbar");
        }
        assertEquals((400 - W) / 2, left(400), "centred like the hotbar");
        assertTrue(top(1080) + H <= 1080 - ABOVE_HOTBAR, "on a big screen the hearts and XP bar stay clear too");
    }

    @Test
    void clicksFindTheirTile() {
        for (int i = 0; i < SHOWN; i++) {
            assertEquals(i, tileAt(TILES_X + i * PITCH + 1, TILES_Y + 1));
            assertEquals(i, tileAt(TILES_X + i * PITCH + TILE_W - 1, TILES_Y + TILE_H - 1));
        }
        assertEquals(-1, tileAt(TILES_X + TILE_W + 0.5, TILES_Y + 5), "the gap between tiles");
        assertEquals(-1, tileAt(TILES_X + 5, TILES_Y - 1), "the tab row");
        assertEquals(-1, tileAt(TILES_X + 5, INFO_Y + 1), "the info line");
    }

    @Test
    void tilePictures() {
        Set<String> seen = new HashSet<>();
        for (int m = 0; m < LaserDrillMath.MODES; m++) {
            int[] p = modePicture(m);
            assertEquals(25, p.length);
            assertTrue(seen.add(java.util.Arrays.toString(p)), "each mode its own picture");
        }
        assertEquals(25, swingBlocks(LaserDrillMath.AREA, 5));
        assertEquals(1, swingBlocks(LaserDrillMath.VEIN, 5));
    }

    /** #474: the cells of a 5 x 5 mode picture equal to {@code kind}, as row * 5 + column. */
    private static Set<Integer> cells(int[] p, int kind) {
        Set<Integer> out = new HashSet<>();
        for (int i = 0; i < p.length; i++) if (p[i] == kind) out.add(i);
        return out;
    }

    /** #474: the cells of {@code set} reachable from its first one through side-by-side neighbours. */
    private static Set<Integer> joined(Set<Integer> set) {
        Set<Integer> seen = new HashSet<>();
        java.util.ArrayDeque<Integer> todo = new java.util.ArrayDeque<>();
        todo.add(set.iterator().next());
        while (!todo.isEmpty()) {
            int c = todo.poll();
            if (!set.contains(c) || !seen.add(c)) continue;
            int x = c % MODE_GRID, y = c / MODE_GRID;
            if (x > 0) todo.add(c - 1);
            if (x < MODE_GRID - 1) todo.add(c + 1);
            if (y > 0) todo.add(c - MODE_GRID);
            if (y < MODE_GRID - 1) todo.add(c + MODE_GRID);
        }
        return seen;
    }

    @Test
    void modePicturesShowWhatTheBeamTakes() {
        int all = MODE_GRID * MODE_GRID;
        assertTrue(MODE_GRID * MODE_CELL <= 16, "fits the 16 px icon spot");
        for (int m = 0; m < LaserDrillMath.MODES; m++)
            for (int c : modePicture(m)) assertTrue(c >= CELL_EMPTY && c < CELL_COLOURS.length, "a known cell");
        assertEquals(4, new HashSet<>(java.util.Arrays.stream(CELL_COLOURS).boxed().toList()).size(), "red, teal and grey differ");

        int[] area = modePicture(LaserDrillMath.AREA);
        assertEquals(all, cells(area, CELL_DIG).size(), "Area: the full square is dug");

        int[] ore = modePicture(LaserDrillMath.ORE);
        Set<Integer> ores = cells(ore, CELL_ORE);
        assertTrue(ores.size() >= 4, "Ore only: several ores");
        assertTrue(cells(ore, CELL_DIG).isEmpty(), "Ore only: no stone is dug");
        assertEquals(all, ores.size() + cells(ore, CELL_STAYS).size(), "Ore only: the rest stays");
        for (int c : ores) {
            Set<Integer> mates = new HashSet<>(ores);
            mates.remove(c);
            for (int d : new int[]{c - 1, c + 1, c - MODE_GRID, c + MODE_GRID})
                if (Math.abs(d % MODE_GRID - c % MODE_GRID) <= 1) assertFalse(mates.contains(d), "Ore only: the ores are scattered, not touching (" + c + ")");
        }

        int[] vein = modePicture(LaserDrillMath.VEIN);
        Set<Integer> chain = cells(vein, CELL_ORE);
        assertTrue(chain.size() >= 5, "Vein: a chain of ores");
        assertEquals(chain, joined(chain), "Vein: the ores are one connected chain");
        assertTrue(cells(vein, CELL_DIG).isEmpty(), "Vein: no stone is dug");
        assertEquals(all, chain.size() + cells(vein, CELL_STAYS).size(), "Vein: the rest stays");

        int[] tunnel = modePicture(LaserDrillMath.TUNNEL);
        assertEquals(Set.of(6, 7, 8, 11, 12, 13, 16, 17, 18), cells(tunnel, CELL_DIG), "Tunnel: a small square in the middle is dug");
        assertEquals(all - 9, cells(tunnel, CELL_STAYS).size(), "Tunnel: the ring round it stays");

        assertArrayEquals(area, modePicture(99), "an unknown mode draws as Area");
    }

    @Test
    void sizePictureDrawsTheSquareAtItsSize() {
        assertEquals(LaserDrillMath.MAX_SIZE, SIZE_CAP);
        assertEquals(1, sizeCells(0), "never less than one cell");
        assertEquals(1, sizeCells(1));
        assertEquals(7, sizeCells(7));
        assertEquals(15, sizeCells(15));
        assertEquals(SIZE_CAP, sizeCells(31), "capped at 15 x 15");
        assertEquals(16, sizeCellPixels(1));
        assertEquals(5, sizeCellPixels(3));
        assertEquals(3, sizeCellPixels(5));
        assertEquals(2, sizeCellPixels(7));
        assertEquals(1, sizeCellPixels(9));
        assertEquals(1, sizeCellPixels(15));
        for (int w = 0; w <= 33; w++) {
            int n = sizeCells(w), px = sizeCellPixels(n), side = n * px, from = (SIZE_BOX - side) / 2;
            int[] p = sizePicture(w);
            assertEquals(SIZE_BOX * SIZE_BOX, p.length);
            assertTrue(side <= SIZE_BOX, w + ": fits the box");
            int filled = 0;
            Set<Integer> cellsSeen = new HashSet<>();
            for (int y = 0; y < SIZE_BOX; y++)
                for (int x = 0; x < SIZE_BOX; x++) {
                    int v = p[y * SIZE_BOX + x];
                    boolean in = x >= from && x < from + side && y >= from && y < from + side;
                    assertEquals(in, v != 0, w + ": pixel " + x + "," + y + " in the square");
                    if (!in) continue;
                    filled++;
                    int cx = (x - from) / px, cy = (y - from) / px;
                    cellsSeen.add(cy * n + cx);
                    assertEquals((cx + cy) % 2 == 0 ? 1 : 2, v, w + ": a checker, so each cell shows");
                }
            assertEquals(side * side, filled);
            assertEquals(n * n, cellsSeen.size(), w + ": " + n + " x " + n + " cells");
            assertTrue(from >= 0 && SIZE_BOX - side - 2 * from <= 1, w + ": centred");
        }
    }

    @Test
    void chipColours() {
        Set<Integer> fills = Set.of(ValueChip.fill(ValueChip.Kind.ON, false), ValueChip.fill(ValueChip.Kind.OFF, false), ValueChip.fill(ValueChip.Kind.CHOICE, false));
        assertEquals(3, fills.size(), "green, grey and purple");
        assertEquals(ValueChip.DIMMED, ValueChip.fill(ValueChip.Kind.ON, true));
        assertEquals(30, ValueChip.width(24, 3, 40));
        assertEquals(40, ValueChip.width(60, 3, 40), "never wider than the tile");
    }

    // ------------------------------------------------------------------ texts fit, in both fonts

    /** A tile's names (as {@code LaserDrillStrip.names}). */
    private static List<List<String>> names(int tile) {
        if (moduleIndex(tile) >= 0) {
            List<List<String>> out = new ArrayList<>();
            for (String type : LaserDrillMath.SWITCHABLE) out.add(ladder(T + "module." + type));
            return out;
        }
        return List.of(ladder(T + name(tile)));
    }

    /** Every value a tile's chip can show, at its widest. */
    private static List<List<String>> values(int tile) {
        List<List<String>> out = new ArrayList<>();
        List<String> on = ladder(T + "value.on"), off = ladder(T + "value.off"), none = ladder(T + "value.none");
        int o = option(tile);
        if (o == LaserRestore.OPT_MATERIAL) for (String m : LaserRestore.MATERIAL_KEYS) out.add(ladder(T + "value." + m));
        else if (o == LaserRestore.OPT_LAYERS) for (int l = 1; l <= LaserRestore.MAX_LAYERS; l++) out.add(ladder(T + "value.layers", l));
        else if (o >= 0 || moduleIndex(tile) >= 0) out.addAll(List.of(on, off));
        else switch (tile) {
            case MODE -> {
                for (String m : LaserDrillMath.MODE_NAMES) out.add(ladder(T + "mode." + m));
            }
            case SIZE -> {
                for (int w = 1; w <= LaserDrillMath.MAX_SIZE; w += 2) out.add(ladder(T + "value.size", w, w));
                for (int w = 1; w <= LaserDrillMath.CREATIVE_SIZE; w += 2) out.add(ladder(T + "value.size_max", w, LaserDrillMath.CREATIVE_SIZE));
                out.add(ladder(T + "value.vein", LaserDrillMath.MAX_VEIN));
            }
            case LENGTH -> out.add(ladder(T + "value.length", LaserDrillMath.MAX_LENGTH));
            case FLOOR, FILTER, MAGNET, LIGHT, SOUNDS, RESTORE_ON -> out.addAll(List.of(on, off, none));
            case CHEST -> out.addAll(List.of(on, off, none, ladder(T + "value.unlinked")));
            case TANK -> out.addAll(List.of(off, none, ladder(T + "value.fluids"), ladder(T + "value.fluids_xp"), ladder(T + "value.unlinked")));
            case FILL -> {
                out.addAll(List.of(off, none, on));
                for (String b : new String[]{"Cobblestone", "Cobbled Deepslate", "Stone", "Deepslate", "Netherrack", "Dirt", "Glass"})
                    out.add(List.of(b, lang(T + "value.on")));
            }
            case TAKE_OUT -> out.addAll(List.of(none, ladder(T + "value.blocks", "999,999")));
            case HUM, VOLUME -> out.addAll(List.of(ladder(T + "value.volume", LaserDrillMath.MAX_VOLUME), ladder(T + "value.muted")));
            case UNDO -> out.addAll(List.of(ladder(T + "value.digs", 99), ladder(T + "value.sure"), none));
            default -> fail("no values for tile " + tile);
        }
        return out;
    }

    @Test
    void everyTileNameAndValueFits() {
        for (Font font : fonts())
            for (int tile : allTiles()) {
                for (List<String> n : names(tile)) assertTrue(fits(font.width, n, NAME_ROOM), font.name + ": tile " + tile + " name " + n);
                for (List<String> v : values(tile)) assertTrue(fits(font.width, v, CHIP_ROOM), font.name + ": tile " + tile + " value " + v);
                if (moduleIndex(tile) < 0) lang(T + name(tile) + ".info");
            }
    }

    /** The tab row: five tabs, the open one named, and the energy and store lines at the right, in both fonts. */
    @Test
    void theTabRowFits() {
        for (Font font : fonts()) {
            int widest = 0;
            for (String t : TAB_NAMES) widest = Math.max(widest, font.width.applyAsInt(lang(T + "tab." + t)));
            int room = topRightRoom(widest);
            String where = font.name + ", room " + room;
            assertTrue(fits(font.width, ladder(T + "energy.swing", "99,999,999"), room), where + ": energy a swing");
            assertTrue(fits(font.width, ladder(T + "energy.block", "99,999,999"), room), where + ": energy a block");
            assertTrue(fits(font.width, ladder(T + "value.free"), room), where + ": free");
            assertTrue(fits(font.width, ladder(T + "store.count", "999,999"), room), where + ": store");
        }
    }

    /** The info line's fixed texts fit its lines without a cut. */
    @Test
    void infoLinesFit() {
        List<String> lines = List.of("Click: " + lang(T + "hint.change") + " \u00b7 Scroll: " + lang(T + "hint.move"), lang(T + "why.no_restore"), lang(T + "status.no_modules", "Shift + C"),
                lang(T + "undo.ask", 4096), lang(T + "undo.sent"), lang(T + "undo.cancelled"), lang(T + "why.no_undo"),
                lang(T + "restore.take_out.sent"), lang(T + "restore.store.empty"), lang(T + "why.switched_off"),
                lang(T + "info.line", "Flowing water", "Dirt & stone", lang(T + "restore.locked.chaotic")),
                lang(T + "info.line", "Size", "15x15 (max 15)", lang(T + "why.no_aoe")));
        for (Font font : fonts())
            for (String line : lines) {
                assertTrue(TextTrim.lineCount(font.width, line, INFO_ROOM) <= INFO_LINES, font.name + ": more than " + INFO_LINES + " lines: " + line);
            }
    }

    /** #474: the info line's end texts for a tile, each as its ladder (full, .short, .shorter): what it does, why not, locked, off. */
    private static List<List<String>> whats(int tile) {
        List<List<String>> out = new ArrayList<>();
        Set<String> keys = new java.util.LinkedHashSet<>();
        for (int m = 0; m < LaserDrillMath.MODES; m++) {
            keys.add(infoKey(tile, m));
            keys.add(whyKey(tile, m));
        }
        if (option(tile) >= 0) keys.add(lockedKey(tile));
        if (needsModule(tile) != null) keys.add(T + "why.switched_off");
        for (String k : keys) {
            if (k.startsWith(T + "restore.why.") && !LANG.has(k)) continue; // options that are always usable have no why
            out.add(ladder(k));
        }
        return out;
    }

    /**
     * #474: every info line ("Name: value. What it does") of every tile and value, with each end text (what the tile
     * does, why it can't change, locked, switched off), fits {@link LaserStrip#INFO_LINES} lines in both fonts, using
     * the end text's .short or .shorter form where the full one is too long, as {@code LaserDrillStrip.infoLine}
     * does. Nothing is cut with "...".
     */
    @Test
    void everyInfoTextFits() {
        assertEquals(T, LaserStrip.LANG);
        List<String> bad = new ArrayList<>();
        for (Font font : fonts())
            for (int tile : allTiles()) {
                List<String> names = new ArrayList<>();
                if (moduleIndex(tile) >= 0) for (String type : LaserDrillMath.SWITCHABLE) names.add(lang(T + "module." + type));
                else names.add(lang(T + name(tile)));
                for (String name : names)
                    for (List<String> value : values(tile))
                        for (List<String> what : whats(tile)) {
                            boolean ok = false;
                            for (String w : what)
                                if (TextTrim.lineCount(font.width, lang(T + "info.line", name, value.get(0), w), INFO_ROOM) <= INFO_LINES) {
                                    ok = true;
                                    break;
                                }
                            if (!ok) bad.add(font.name + ": " + lang(T + "info.line", name, value.get(0), what.getLast()));
                        }
            }
        assertTrue(bad.isEmpty(), bad.stream().distinct().count() + " info lines need more than " + INFO_LINES + " lines:\n" + String.join("\n", bad.stream().distinct().toList()));
    }

    /** #474: the info line wraps into its lines and only cuts what is past the last one. */
    @Test
    void infoLineWraps() {
        for (Font font : fonts()) {
            String text = lang(T + "info.line", lang(T + "take_out"), lang(T + "value.blocks", "999,999"), lang(T + "take_out.info"));
            List<String> lines = TextTrim.lines(font.width, text, INFO_ROOM, INFO_LINES);
            assertTrue(lines.size() <= INFO_LINES);
            assertEquals(text, String.join(" ", lines), font.name + ": nothing cut");
            for (String l : lines) assertTrue(font.width.applyAsInt(l) <= INFO_ROOM, font.name + ": " + l);
        }
    }

    // ------------------------------------------------------------------ #478: Restore's preview

    private static List<String> plan(dev.restjack.draconicascension.laserdrill.RestorePlan.Result r, boolean area, int percent) {
        java.util.Map<String, String> names = java.util.Map.of("minecraft:light_gray_terracotta", "Light Gray Terracotta", "minecraft:red_sandstone",
                "Red Sandstone", "minecraft:coarse_dirt", "Coarse Dirt", "minecraft:dirt", "Dirt", "minecraft:stone", "Stone", "minecraft:grass_block", "Grass Block");
        return planLadder(r, area, percent, (k, a) -> lang(k, a), id -> names.getOrDefault(id, id), n -> String.format(Locale.ROOT, "%,d", n));
    }

    private static dev.restjack.draconicascension.laserdrill.RestorePlan.Kind kind(String id, int n) {
        return new dev.restjack.draconicascension.laserdrill.RestorePlan.Kind(id, n);
    }

    /**
     * #478: the preview line reads as the issue asks ("Fills 49 blocks: 30 Dirt, 15 Grass Block, 4 Stone; you have 129
     * (store 20, inventory 109)."), red when short; its last form fits the info line's lines even for the longest
     * block names and numbers, and the top right's short form fits beside the tabs, in both fonts.
     */
    @Test
    void planLineReadsAndFits() {
        var plain = new dev.restjack.draconicascension.laserdrill.RestorePlan.Result(49,
                List.of(kind("minecraft:dirt", 30), kind("minecraft:grass_block", 15), kind("minecraft:stone", 4)), false, 0, 20, 109, 0, false);
        assertEquals("Fills 49 blocks: 30 Dirt, 15 Grass Block, 4 Stone; you have 129 (store 20, inventory 109).", plan(plain, false, 100).getFirst());
        var worst = new dev.restjack.draconicascension.laserdrill.RestorePlan.Result(999_999,
                List.of(kind("minecraft:light_gray_terracotta", 999_999), kind("minecraft:red_sandstone", 999_999), kind("minecraft:coarse_dirt", 999_999),
                        kind("", 999_999)), false, 999_999, 999_999, 999_999, 999_999, true);
        assertTrue(plan(worst, false, 100).getFirst().contains("Vault 999,999") && plan(worst, false, 100).getFirst().endsWith("999,999 short."));
        assertTrue(plan(worst, false, 100).getFirst().contains("999,999 other"), "kinds past the third as other blocks");
        var free = new dev.restjack.draconicascension.laserdrill.RestorePlan.Result(4, List.of(kind("minecraft:dirt", 4)), true, 0, 0, 0, 0, false);
        assertEquals("Fills 4 blocks: 4 Dirt; no blocks needed (Creative).", plan(free, false, 100).getFirst());
        assertEquals("Counting the box: 40%...", plan(worst, true, 40).getFirst());
        assertEquals(lang(T + "restore.plan.none"), plan(dev.restjack.draconicascension.laserdrill.RestorePlan.Result.EMPTY, false, 100).getFirst());
        assertTrue(plan(plain, true, 100).getFirst().startsWith("The box fills about 49 blocks"));
        for (Font font : fonts()) {
            for (var r : List.of(plain, worst, free))
                for (boolean area : new boolean[]{false, true}) {
                    List<String> forms = plan(r, area, 100);
                    assertTrue(TextTrim.lineCount(font.width, forms.getLast(), INFO_ROOM) <= INFO_LINES, font.name + ": " + forms.getLast());
                }
            assertTrue(TextTrim.lineCount(font.width, plan(plain, false, 100).getFirst(), INFO_ROOM) <= INFO_LINES, font.name + ": the full line fits");
            int widest = 0;
            for (String t : TAB_NAMES) widest = Math.max(widest, font.width.applyAsInt(lang(T + "tab." + t)));
            int room = topRightRoom(widest);
            java.util.function.LongFunction<String> num = n -> String.format(Locale.ROOT, "%,d", n);
            for (String top : List.of(planTop(worst, false, 100, (k, a) -> lang(k, a), num), planTop(plain, false, 100, (k, a) -> lang(k, a), num),
                    planTop(worst, true, 99, (k, a) -> lang(k, a), num)))
                assertTrue(font.width.applyAsInt(top) <= room, font.name + ": top right " + top + " in " + room);
        }
        assertEquals("999,999 short", planTop(worst, false, 100, (k, a) -> lang(k, a), n -> String.format(Locale.ROOT, "%,d", n)));
    }
}

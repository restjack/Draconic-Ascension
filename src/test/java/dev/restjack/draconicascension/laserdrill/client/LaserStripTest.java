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
                LaserRestore.OPT_PLANTS, LaserRestore.OPT_TREES, LaserRestore.OPT_FLOWING, LaserRestore.OPT_AREA}) options.add(OPTION + o);
        assertEquals(options, restore.subList(1, restore.size() - 1), "the owner's order");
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
        assertEquals(16, sizeSquare(15, 15), "the widest fills the box");
        assertEquals(2, sizeSquare(1, 15), "1x1 still shows");
        for (int w = 1; w < 15; w += 2) assertTrue(sizeSquare(w, 15) <= sizeSquare(w + 2, 15), "grows with the size");
        assertEquals(25, swingBlocks(LaserDrillMath.AREA, 5));
        assertEquals(1, swingBlocks(LaserDrillMath.VEIN, 5));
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

    /** The info line's fixed texts fit its two lines without a cut. */
    @Test
    void infoLinesFit() {
        List<String> lines = List.of("Click: " + lang(T + "hint.change") + " \u00b7 Scroll: " + lang(T + "hint.move"), lang(T + "why.no_restore"), lang(T + "status.no_modules", "Shift + C"),
                lang(T + "undo.ask", 4096), lang(T + "undo.sent"), lang(T + "undo.cancelled"), lang(T + "why.no_undo"),
                lang(T + "restore.take_out.sent"), lang(T + "restore.store.empty"), lang(T + "why.switched_off"),
                lang(T + "info.line", "Flowing water", "Dirt & stone", lang(T + "restore.locked.chaotic")),
                lang(T + "info.line", "Size", "15x15 (max 15)", lang(T + "why.no_aoe")));
        for (Font font : fonts())
            for (String line : lines) {
                assertTrue(TextTrim.lineCount(font.width, line, INFO_ROOM) <= INFO_LINES, font.name + ": more than two lines: " + line);
            }
    }
}

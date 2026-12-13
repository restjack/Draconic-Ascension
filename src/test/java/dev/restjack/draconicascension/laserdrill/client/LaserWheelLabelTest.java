package dev.restjack.draconicascension.laserdrill.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.ui.FontWidths;
import dev.restjack.draconicascension.ui.WheelLabels;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #398 / #404 / #407: the V wheel's slice labels (and the module page's) ("Range" / "44") and the lines under the wheel fit in both fonts
 * ({@link FontWidths}) at every slice count the wheel can have. The texts are built as {@code LaserDrillWheel} builds
 * them: each lang key, then its {@code .short} and {@code .shorter} forms when the lang has them, the first that fits.
 */
class LaserWheelLabelTest {
    private static final String T = "screen.draconicascension.laser_drill_wheel.";
    /** {@code LaserDrillWheel.W - 8}: the room of the lines under the wheel. */
    private static final int LINE_ROOM = 240 - 8;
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
        return String.format(Locale.ROOT, LANG.get(key).getAsString(), args);
    }

    /** As {@code LaserDrillWheel.ladder}: the text, then its .short and .shorter forms the lang has. */
    private static List<String> ladder(String key, Object... args) {
        List<String> out = new ArrayList<>();
        out.add(lang(key, args));
        for (String s : new String[]{".short", ".shorter"}) if (LANG.has(key + s)) out.add(lang(key + s, args));
        return out;
    }

    /** Every name a slice can show (Depth reads Length in Tunnel mode). */
    private static List<List<String>> names(int key) {
        List<List<String>> out = new ArrayList<>();
        out.add(ladder(T + LaserDrillMath.KEY_NAMES[key]));
        if (key == LaserDrillMath.K_DEPTH) out.add(ladder(T + "length"));
        return out;
    }

    /** Every value a slice can show, at its widest (each with its shorter forms). */
    private static List<List<String>> values(int key) {
        List<List<String>> out = new ArrayList<>();
        List<String> onOff = ladder(T + "value.on"), off = ladder(T + "value.off");
        switch (key) {
            case LaserDrillMath.K_MODE -> {
                for (String m : new String[]{"area", "ore", "vein", "tunnel"}) out.add(ladder(T + "mode." + m));
            }
            case LaserDrillMath.K_SIZE -> {
                for (int w = 1; w <= LaserDrillMath.MAX_SIZE; w += 2) out.add(ladder(T + "value.size", w, w));
                // #412: "5x5 (max 9)" up to the Creative drill's 15x15
                for (int w = 1; w <= LaserDrillMath.CREATIVE_SIZE; w += 2) out.add(ladder(T + "value.size_max", w, LaserDrillMath.CREATIVE_SIZE));
                out.add(ladder(T + "value.vein", LaserDrillMath.MAX_VEIN));
            }
            case LaserDrillMath.K_DEPTH -> {
                out.add(ladder(T + "value.depth", LaserDrillMath.MAX_DEPTH));
                out.add(ladder(T + "value.length", LaserDrillMath.MAX_LENGTH));
                out.add(ladder(T + "value.none"));
            }
            case LaserDrillMath.K_RANGE -> out.add(ladder(T + "value.range", 999));
            case LaserDrillMath.K_FILTER, LaserDrillMath.K_MAGNET, LaserDrillMath.K_LIGHT, LaserDrillMath.K_FLOOR -> {
                out.add(onOff);
                out.add(off);
            }
            case LaserDrillMath.K_CHEST -> {
                out.add(onOff);
                out.add(off);
                out.add(ladder(T + "value.unlinked"));
            }
            case LaserDrillMath.K_TANK -> {
                out.add(off);
                out.add(ladder(T + "value.fluids"));
                out.add(ladder(T + "value.fluids_xp"));
                out.add(ladder(T + "value.unlinked"));
            }
            case LaserDrillMath.K_FILL -> {
                out.add(off);
                // the block's own name (the game's lang, English here), then "on"
                for (String b : new String[]{"Cobblestone", "Cobbled Deepslate", "Stone", "Deepslate", "Netherrack", "Dirt", "Glass"}) {
                    out.add(List.of(b, lang(T + "value.on")));
                }
            }
            case LaserDrillMath.K_MODULES -> {
                out.add(ladder(T + "value.modules", 20, 20));
                out.add(ladder(T + "value.modules", 0, 1));
            }
            case LaserDrillMath.K_VOLUME -> {
                out.add(ladder(T + "value.volume", LaserDrillMath.MAX_VOLUME));
                out.add(ladder(T + "value.muted"));
            }
            case LaserDrillMath.K_UNDO -> { // #418
                out.add(ladder(T + "value.digs", 10));
                out.add(ladder(T + "value.sure"));
                out.add(ladder(T + "value.none"));
            }
            case LaserDrillMath.K_RESTORE -> { // #437
                out.add(ladder(T + "value.dirt_stone"));
                out.add(ladder(T + "value.original"));
                out.add(off); // #471: "Restore off" while the module is switched off
            }
            default -> fail("no values for slice " + key);
        }
        return out;
    }

    private record Font(String name, ToIntFunction<String> width) {
    }

    private static Font[] fonts() {
        return new Font[]{new Font("pixel", FontWidths::pixel), new Font("smooth", FontWidths::smooth)};
    }

    private static boolean fits(ToIntFunction<String> width, List<String> ladder, int room) {
        for (String s : ladder) if (width.applyAsInt(s) <= room) return true;
        return false;
    }

    /**
     * All 2048 slice sets (#404: each module slice there or not; #418 Undo on or off; #437 Restore; #471 Restore fitted
     * but off), in the wheel's order.
     */
    private static List<int[]> layouts() {
        List<int[]> out = new ArrayList<>();
        for (int m = 0; m < 2048; m++)
            out.add(LaserDrillMath.wheelSlices((m & 1) != 0, (m & 2) != 0, (m & 4) != 0, (m & 8) != 0, (m & 16) != 0, (m & 32) != 0,
                    (m & 64) != 0, (m & 128) != 0, (m & 256) != 0, (m & 512) != 0, (m & 1024) != 0));
        return out;
    }

    /** #471: no slice set has more than {@link LaserDrillMath#MAX_SHOWN} slices. */
    @Test
    void noLayoutIsTooFull() {
        for (int[] keys : layouts()) assertTrue(keys.length <= LaserDrillMath.MAX_SHOWN, java.util.Arrays.toString(keys));
    }

    /**
     * #398: on every slice of every slice set, a name and every value fit whole (no "...") without the icon, so the
     * wheel never trims a label; in both fonts.
     */
    @Test
    void everyLabelFitsItsSlice() {
        for (Font font : fonts()) {
            for (int[] keys : layouts()) {
                int n = keys.length;
                for (int i = 0; i < n; i++) {
                    WheelLabels.Room room = WheelLabels.room(n, i, WheelLabels.height(false, 2));
                    String where = font.name + ", " + n + " slices, slice " + i + " (" + LaserDrillMath.KEY_NAMES[keys[i]] + "), room " + room.width();
                    for (List<String> name : names(keys[i])) assertTrue(fits(font.width, name, room.width()), where + ": name " + name);
                    for (List<String> value : values(keys[i])) assertTrue(fits(font.width, value, room.width()), where + ": value " + value);
                }
            }
        }
    }

    /** #398: the full names show where they fit: with no modules (5 slices) every slice shows its icon and full name. */
    @Test
    void fewSlicesShowIconsAndFullNames() {
        int[] keys = LaserDrillMath.wheelSlices(false, false, false, false, false, false, false, false, false);
        for (Font font : fonts()) {
            List<WheelLabels.Text> texts = new ArrayList<>();
            for (int k : keys) texts.add(new WheelLabels.Text(names(k).get(0), values(k).get(0)));
            List<WheelLabels.Label> labels = WheelLabels.layout(font.width, texts);
            for (int i = 0; i < keys.length; i++) {
                assertTrue(labels.get(i).icon(), font.name + ": icons with 5 slices");
                assertEquals(texts.get(i).name().get(0), labels.get(i).name(), font.name + ": full name");
            }
        }
    }

    /**
     * The full Draconic drill (14 slices with #418 Undo; #437 Restore takes Fill's place; #471 Restore off takes Light's,
     * as on the Creative drill): every label whole (some shortened), no icons.
     */
    @Test
    void fullDrillLabelsAreWhole() {
        fullDrillLabelsAreWhole(false, false);
        fullDrillLabelsAreWhole(true, true);
        fullDrillLabelsAreWhole(true, false);
    }

    private static void fullDrillLabelsAreWhole(boolean restore, boolean restoreOn) {
        int[] keys = LaserDrillMath.wheelSlices(true, true, true, true, true, true, true, true, true, restore, restoreOn);
        assertEquals(LaserDrillMath.MAX_SHOWN, keys.length);
        for (Font font : fonts()) {
            // one text per slice: the widest value of each
            List<WheelLabels.Text> one = new ArrayList<>();
            for (int k : keys) {
                List<String> widest = values(k).stream().max(java.util.Comparator.comparingInt(v -> font.width.applyAsInt(v.get(0)))).orElseThrow();
                one.add(new WheelLabels.Text(names(k).get(0), widest));
            }
            List<WheelLabels.Label> labels = WheelLabels.layout(font.width, one);
            for (int i = 0; i < keys.length; i++) {
                assertTrue(WheelLabels.whole(one.get(i), labels.get(i)), font.name + ": " + labels.get(i));
                assertFalse(labels.get(i).icon(), "no room for icons with 14 slices");
            }
        }
    }

    /** #404 and the #400 export: the lines under the wheel fit in one line in both fonts. */
    @Test
    void linesUnderTheWheelFit() {
        String perBlock = lang(T + "value.per_block", "999,999").replace("{E}", "RF");
        List<String> lines = List.of(lang(T + "status.modules", perBlock), lang(T + "status.back", perBlock), "Click: " + lang(T + "hint.toggle") + " \u00b7 Scroll: " + lang(T + "hint.page"),
                lang(T + "status.keys"), lang(T + "status.hint", "Left Alt"), lang(T + "status.no_modules", "Shift + C"),
                lang(T + "status.centre", lang(T + "value.muted")), lang(T + "status.slice", "Range", "999"),
                lang(T + "undo.ask", 4096), lang(T + "undo.sent"), lang(T + "undo.cancelled"), lang(T + "why.no_undo"));
        for (Font font : fonts())
            for (String line : lines) {
                int w = font.width.applyAsInt(line);
                assertTrue(w <= LINE_ROOM, font.name + ": \"" + line + "\" " + w + " px, room " + LINE_ROOM);
            }
    }

    // ------------------------------------------------------------------ #407: the module page

    /** Every module kind a drill can hold: the ones DA can switch, and Draconic's energy storage (always on). */
    private static List<String> moduleKinds() {
        List<String> out = new ArrayList<>(LaserDrillMath.SWITCHABLE);
        out.add("energy_storage");
        return out;
    }

    /** As {@code LaserDrillWheel.kindNames}: the kind's slice name and its shorter forms. */
    private static List<String> kindName(String type) {
        return ladder(T + "module." + type);
    }

    /** As {@code LaserDrillWheel.stateKey}: every state a kind's slice can show. */
    private static List<List<String>> states(String type) {
        return LaserDrillMath.switchable(type) ? List.of(ladder(T + "value.on"), ladder(T + "value.off")) : List.of(ladder(T + "value.always_on"));
    }

    /**
     * #407: every module kind's name and each of its states fit whole on every slice of a module page with 1 to
     * {@link LaserDrillMath#PAGE_SIZE} slices, in both fonts, so the page never trims a name.
     */
    @Test
    void everyModuleNameFitsEveryPageSlice() {
        for (Font font : fonts())
            for (int n = 1; n <= LaserDrillMath.PAGE_SIZE; n++)
                for (int i = 0; i < n; i++) {
                    WheelLabels.Room room = WheelLabels.room(n, i, WheelLabels.height(false, 2));
                    for (String type : moduleKinds()) {
                        String where = font.name + ", " + n + " slices, slice " + i + ", room " + room.width() + ", " + type;
                        assertTrue(fits(font.width, kindName(type), room.width()), where + ": name " + kindName(type));
                        for (List<String> state : states(type)) assertTrue(fits(font.width, state, room.width()), where + ": state " + state);
                    }
                }
    }

    /**
     * #407: a drill holding every kind: each page (in page order, every kind on or always on) lays out whole; a page of
     * one or two kinds keeps the full names and the icons.
     */
    @Test
    void modulePagesLayOutWhole() {
        List<String> all = new ArrayList<>(moduleKinds());
        all.sort(java.util.Comparator.comparingInt(LaserDrillMath::pageOrder));
        for (Font font : fonts()) {
            for (int from = 0; from < all.size(); from += LaserDrillMath.PAGE_SIZE) {
                List<WheelLabels.Text> page = new ArrayList<>();
                for (String type : all.subList(from, Math.min(all.size(), from + LaserDrillMath.PAGE_SIZE)))
                    page.add(new WheelLabels.Text(kindName(type), states(type).get(0)));
                List<WheelLabels.Label> labels = WheelLabels.layout(font.width, page);
                for (int i = 0; i < page.size(); i++) assertTrue(WheelLabels.whole(page.get(i), labels.get(i)), font.name + ": " + labels.get(i));
            }
            for (String type : all) {
                for (int n = 1; n <= 2; n++) {
                    List<WheelLabels.Text> page = new ArrayList<>();
                    for (int k = 0; k < n; k++) page.add(new WheelLabels.Text(kindName(type), states(type).get(0)));
                    WheelLabels.Label l = WheelLabels.layout(font.width, page).get(0);
                    assertTrue(l.icon(), font.name + ", " + n + " x " + type + ": icon");
                    assertEquals(kindName(type).get(0), l.name(), font.name + ", " + n + " x " + type + ": full name");
                }
            }
        }
    }

    /** #407: each name is short (its shortest form at most 6 letters, as the slices' own short names) and the forms get shorter. */
    @Test
    void moduleNamesAreShort() {
        for (String type : moduleKinds()) {
            List<String> forms = kindName(type);
            assertTrue(forms.get(forms.size() - 1).length() <= 6, type + ": " + forms);
            for (int k = 1; k < forms.size(); k++) assertTrue(forms.get(k).length() < forms.get(k - 1).length(), type + ": " + forms);
        }
    }

    // ------------------------------------------------------------------ #437 (437b): the Restore page

    /** Every value a Restore page slice can show. */
    private static List<List<String>> restoreValues(int option) {
        List<List<String>> out = new ArrayList<>();
        switch (option) {
            case dev.restjack.draconicascension.laserdrill.LaserRestore.OPT_MATERIAL -> {
                for (String m : dev.restjack.draconicascension.laserdrill.LaserRestore.MATERIAL_KEYS) out.add(ladder(T + "value." + m));
            }
            case dev.restjack.draconicascension.laserdrill.LaserRestore.OPT_LAYERS -> {
                for (int l = 1; l <= dev.restjack.draconicascension.laserdrill.LaserRestore.MAX_LAYERS; l++) out.add(ladder(T + "value.layers", l));
            }
            default -> {
                out.add(ladder(T + "value.on"));
                out.add(ladder(T + "value.off"));
            }
        }
        return out;
    }

    /** 437b: every Restore page slice's name and values fit whole, in both fonts; the page lays out whole; tips are there. */
    @Test
    void restorePageFits() {
        int n = dev.restjack.draconicascension.laserdrill.LaserRestore.OPTIONS;
        for (Font font : fonts()) {
            List<WheelLabels.Text> page = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                String name = T + "restore." + dev.restjack.draconicascension.laserdrill.LaserRestore.OPTION_KEYS[i];
                lang(name + ".info");
                WheelLabels.Room room = WheelLabels.room(n, i, WheelLabels.height(false, 2));
                assertTrue(fits(font.width, ladder(name), room.width()), font.name + ": name " + ladder(name));
                for (List<String> v : restoreValues(i)) assertTrue(fits(font.width, v, room.width()), font.name + ": " + name + " value " + v);
                List<String> widest = restoreValues(i).stream().max(java.util.Comparator.comparingInt(v -> font.width.applyAsInt(v.get(0)))).orElseThrow();
                page.add(new WheelLabels.Text(ladder(name), widest));
            }
            List<WheelLabels.Label> labels = WheelLabels.layout(font.width, page);
            for (int i = 0; i < n; i++) assertTrue(WheelLabels.whole(page.get(i), labels.get(i)), font.name + ": " + labels.get(i));
            for (String line : List.of(lang(T + "status.restore"), lang(T + "status.restore_store"), lang(T + "modules.back"), lang(T + "status.slice", "Flowing water", "2 layers"))) {
                int w = font.width.applyAsInt(line);
                assertTrue(w <= LINE_ROOM, font.name + ": \"" + line + "\" " + w + " px");
            }
        }
        for (String k : new String[]{"restore.why.layers", "restore.why.trees", "hint.next", "hint.back_value", "hint.restore_page", "hint.material"}) lang(T + k);
    }

    /** #470 ride-along (#467): the Restore page's help line names Shift + click only while the store has blocks. */
    @Test
    void restoreHelpNamesTakeOutOnlyWithAStore() {
        assertEquals(T + "status.restore", LaserDrillMath.restoreHelpKey(0));
        assertEquals(T + "status.restore_store", LaserDrillMath.restoreHelpKey(1));
        assertTrue(lang(T + "status.restore_store").contains("Shift + click"));
        assertFalse(lang(T + "status.restore").contains("Shift"));
    }

    /** #404: the slices of a drill. */
    @Test
    void slicesFollowTheModules() {
        assertArrayEquals(LaserDrillMath.BASIC_SLICES, LaserDrillMath.wheelSlices(false, false, false, false, false, false, false, false, false));
        int[] all = LaserDrillMath.wheelSlices(true, true, true, true, true, true, true, true, true);
        assertEquals(LaserDrillMath.MAX_SHOWN, all.length);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < LaserDrillMath.SLICES; i++) order.add(LaserDrillMath.sliceKey(i));
        List<Integer> noRestore = new ArrayList<>(order), noFill = new ArrayList<>(order);
        noRestore.remove((Integer) LaserDrillMath.K_RESTORE);
        noFill.remove((Integer) LaserDrillMath.K_FILL);
        assertEquals(noRestore, java.util.Arrays.stream(all).boxed().toList(), "the full wheel keeps the old order");
        // #437: with Restore on, Restore shows and Fill (nothing to do while restoring) does not: never more than 14 slices
        assertEquals(noFill, java.util.Arrays.stream(LaserDrillMath.wheelSlices(true, true, true, true, true, true, true, true, true, true)).boxed().toList());
        // #471: a Restore module fitted but off (the Creative drill as made) still shows its slice ("Restore off");
        // on a full wheel Light gives way (its switch is on the Modules page), Fill stays (the drill digs)
        List<Integer> noLight = new ArrayList<>(order);
        noLight.remove((Integer) LaserDrillMath.K_LIGHT);
        assertEquals(noLight, java.util.Arrays.stream(LaserDrillMath.wheelSlices(true, true, true, true, true, true, true, true, true, true, false)).boxed().toList());
        assertEquals(noFill, java.util.Arrays.stream(LaserDrillMath.wheelSlices(true, true, true, true, true, true, true, true, true, true, true)).boxed().toList());
        assertEquals(noRestore, java.util.Arrays.stream(LaserDrillMath.wheelSlices(true, true, true, true, true, true, true, true, true, false, false)).boxed().toList(),
                "no Restore module: no Restore slice");
        // near full (no Undo, 14 with Light): Light gives way too, so slices sit where they do with Restore on
        int[] noUndo = LaserDrillMath.wheelSlices(true, true, true, true, true, true, true, true, false, true, false);
        List<Integer> noUndoList = java.util.Arrays.stream(noUndo).boxed().toList();
        assertTrue(noUndoList.containsAll(List.of(LaserDrillMath.K_RESTORE, LaserDrillMath.K_FILL)) && !noUndoList.contains(LaserDrillMath.K_LIGHT), noUndoList.toString());
        assertEquals(LaserDrillMath.MAX_SHOWN - 1, noUndo.length);
        // room to spare (no Tank, no Undo: 13 with Light): Restore off, Light and Fill all show
        List<Integer> roomy = java.util.Arrays.stream(LaserDrillMath.wheelSlices(true, true, true, true, true, true, false, true, false, true, false)).boxed().toList();
        assertTrue(roomy.containsAll(List.of(LaserDrillMath.K_RESTORE, LaserDrillMath.K_LIGHT, LaserDrillMath.K_FILL)), roomy.toString());
        assertArrayEquals(new int[]{LaserDrillMath.K_MODE, LaserDrillMath.K_DEPTH, LaserDrillMath.K_RANGE, LaserDrillMath.K_FLOOR,
                LaserDrillMath.K_RESTORE, LaserDrillMath.K_VOLUME}, LaserDrillMath.wheelSlices(false, false, false, false, false, false, false, false, false, true, false));
        assertArrayEquals(new int[]{LaserDrillMath.K_MODE, LaserDrillMath.K_SIZE, LaserDrillMath.K_DEPTH, LaserDrillMath.K_RANGE, LaserDrillMath.K_MAGNET,
                        LaserDrillMath.K_FLOOR, LaserDrillMath.K_MODULES, LaserDrillMath.K_VOLUME},
                LaserDrillMath.wheelSlices(true, false, true, false, false, false, false, true, false));
        // #418: Undo sits just before Volume, there while the server keeps digs to undo
        assertArrayEquals(new int[]{LaserDrillMath.K_MODE, LaserDrillMath.K_DEPTH, LaserDrillMath.K_RANGE, LaserDrillMath.K_FLOOR, LaserDrillMath.K_UNDO,
                LaserDrillMath.K_VOLUME}, LaserDrillMath.wheelSlices(false, false, false, false, false, false, false, false, true));
        assertNull(LaserDrillMath.sliceModule(LaserDrillMath.K_UNDO), "Undo needs no module");
        // #437: Restore sits between Undo and Volume, only with a Restore module
        assertArrayEquals(new int[]{LaserDrillMath.K_MODE, LaserDrillMath.K_DEPTH, LaserDrillMath.K_RANGE, LaserDrillMath.K_FLOOR, LaserDrillMath.K_UNDO,
                LaserDrillMath.K_RESTORE, LaserDrillMath.K_VOLUME}, LaserDrillMath.wheelSlices(false, false, false, false, false, false, false, false, true, true));
        assertEquals("laser_restore", LaserDrillMath.sliceModule(LaserDrillMath.K_RESTORE));
        assertEquals("aoe", LaserDrillMath.sliceModule(LaserDrillMath.K_SIZE));
        assertNull(LaserDrillMath.sliceModule(LaserDrillMath.K_RANGE));
        for (int k : LaserDrillMath.BASIC_SLICES) assertNull(LaserDrillMath.sliceModule(k), "basic slices need no module");
        for (int i = 0; i < LaserDrillMath.SLICES; i++) {
            String type = LaserDrillMath.sliceModule(LaserDrillMath.sliceKey(i));
            if (type != null) assertTrue(LaserDrillMath.switchable(type), type + " can be switched off");
        }
    }
}

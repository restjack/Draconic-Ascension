package dev.restjack.draconicascension.gadget.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.FontWidths;
import dev.restjack.draconicascension.ui.TabWidths;
import dev.restjack.draconicascension.weave.WeaveLogic;
import dev.restjack.draconicascension.weave.WeaveSides;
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
 * #324, as {@code ScreenTextFitTest}: the Weave I/O's tab labels, its direction rows and the rate after More, and a
 * can't-take side's "why" line show in full in both fonts (Minecraft's pixel font, and the smooth font as the game
 * draws it at GUI scales 1, 2 and 3, {@link FontWidths#smooth}).
 */
class WeaveIoTextFitTest {
    private static final JsonObject LANG;
    private static final String K = "screen.draconicascension.weave.";
    private static final List<ToIntFunction<String>> FONTS = List.of(FontWidths::pixel, FontWidths::smooth);
    private static final String[] TABS = {"items", "fluids", "energy", "redstone"};

    static {
        try {
            LANG = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String lang(String key, Object... args) {
        assertTrue(LANG.has(K + key), "missing " + K + key);
        return String.format(Locale.ROOT, LANG.get(K + key).getAsString(), args);
    }

    private static String tab(int k, int on, boolean brief) {
        String name = lang("tab." + TABS[k]);
        return on == 0 ? name : name + " " + lang(brief ? "tab.on.short" : "tab.on", on);
    }

    private static TabWidths.Layout layout(ToIntFunction<String> font, int[] on) {
        int[] full = new int[4], brief = new int[4];
        for (int k = 0; k < 4; k++) {
            full[k] = font.applyAsInt(tab(k, on[k], false));
            brief[k] = font.applyAsInt(tab(k, on[k], true));
        }
        return TabWidths.of(full, brief, WeaveIoLayout.TABS_W, WeaveIoLayout.TAB_GAP);
    }

    /** The export's tabs ("Items 1 on", "Fluids", "Energy", "Redstone 1 on") show in full, "on" and all. */
    @Test
    void exportTabsShowInFull() {
        int[] on = {1, 0, 0, 1};
        for (ToIntFunction<String> font : FONTS) {
            TabWidths.Layout l = layout(font, on);
            assertFalse(l.shortLabels(), "the export's tabs need the short labels");
            for (int k = 0; k < 4; k++)
                assertTrue(font.applyAsInt(tab(k, on[k], false)) <= l.widths()[k] - TabWidths.PAD, tab(k, on[k], false) + " is cut");
        }
    }

    /** Any count on any tab (a tab counts the six sides): every tab's label fits its tab, full or short; the row ends before Links. */
    @Test
    void everyTabLabelFits() {
        List<String> bad = new ArrayList<>();
        for (ToIntFunction<String> font : FONTS)
            for (int c = 0; c < 7 * 7 * 7 * 7; c++) {
                int[] on = {c % 7, c / 7 % 7, c / 49 % 7, c / 343 % 7};
                TabWidths.Layout l = layout(font, on);
                int end = l.x(3, WeaveIoLayout.TAB_GAP) + l.widths()[3];
                if (end > WeaveIoLayout.TABS_W) bad.add("the tabs run " + end + " px, room " + WeaveIoLayout.TABS_W);
                for (int k = 0; k < 4; k++) {
                    String text = tab(k, on[k], l.shortLabels());
                    if (font.applyAsInt(text) > l.widths()[k] - TabWidths.PAD) bad.add("\"" + text + "\" in a " + l.widths()[k] + " px tab");
                }
            }
        assertEquals(List.of(), bad.stream().distinct().toList());
    }

    /** The rate after More at every tier and speed: items, fluids, and energy (up to a Creative I/O at the config's top). */
    @Test
    void rateLineFits() {
        List<String> bad = new ArrayList<>();
        for (int tier = 0; tier < 4; tier++)
            for (int sp = 0; sp < WeaveSides.SPEED_DIV.length; sp++) {
                fits(bad, lang("rate", lang("unit.items", WeaveSides.perMove(false, tier, sp))), WeaveIoLayout.rateW(false));
                int mb = WeaveSides.perMove(true, tier, sp);
                String fluid = WeaveSides.buckets(mb) ? lang("unit.b", mb / 1000) : lang("unit.mb", mb);
                fits(bad, lang("rate", fluid), WeaveIoLayout.rateW(false));
            }
        int[][] rows = {WeaveLogic.ENERGY_PER_MOVE, {WeaveLogic.ENERGY_MAX, WeaveLogic.ENERGY_MAX, WeaveLogic.ENERGY_MAX, WeaveLogic.ENERGY_MAX}};
        for (int[] row : rows)
            for (int tier = 0; tier < 4; tier++)
                for (boolean creative : new boolean[]{false, true})
                    for (int sp = 0; sp < WeaveSides.SPEED_DIV.length; sp++) {
                        long n = WeaveSides.perMoveEnergy(WeaveLogic.energyPerMove(row, tier, creative), sp);
                        for (String unit : new String[]{"RF", "OP"}) {
                            String amount = lang("unit.energy", String.format(Locale.ROOT, "%,d", n)).replace("{E}", unit);
                            fits(bad, lang("rate", amount), WeaveIoLayout.rateW(true));
                        }
                    }
        assertEquals(List.of(), bad.stream().distinct().toList());
    }

    /** The direction label's word after its arrow, before the colour chip. */
    @Test
    void directionWordsFit() {
        List<String> bad = new ArrayList<>();
        for (String k : new String[]{"in", "out"}) fits(bad, lang(k), WeaveIoLayout.CHIP - WeaveIoLayout.DIR_X - WeaveIoLayout.DIR_TEXT);
        assertEquals(List.of(), bad);
    }

    /** The parts of a direction row don't overlap, and the rate starts after More on every tab. */
    @Test
    void directionRowPartsInOrder() {
        for (boolean energy : new boolean[]{false, true}) {
            int speed = WeaveIoLayout.x(WeaveIoLayout.SPEED, energy), more = WeaveIoLayout.x(WeaveIoLayout.MORE, energy),
                    rate = WeaveIoLayout.x(WeaveIoLayout.RATE, energy);
            if (!energy) assertTrue(WeaveIoLayout.FILTER + WeaveIoLayout.FILTER_W < speed);
            assertTrue(WeaveIoLayout.CHIP + 12 < (energy ? speed : WeaveIoLayout.FILTER));
            assertTrue(speed + WeaveIoLayout.SPEED_W < more);
            assertTrue(more + WeaveIoLayout.MORE_W < rate);
            assertEquals(WeaveIoLayout.W - 6, rate + WeaveIoLayout.rateW(energy));
        }
    }

    /** A side that can't take the tab's type: "Redstone Lamp · no items" wraps (the pixel font cut it), and each wrapped line fits. */
    @Test
    void cantLineFitsOrWraps() {
        int room = WeaveIoLayout.cantRoom();
        for (ToIntFunction<String> font : FONTS)
            for (String type : new String[]{"items", "fluids", "energy"})
                for (String block : new String[]{"Redstone Lamp", "Grass Block", "Polished Blackstone"}) {
                    String line = lang("row.no_type", block, lang("type." + type));
                    if (SideRowLayout.cantLines(font.applyAsInt(line), room, false) == 1) continue;
                    assertTrue(font.applyAsInt(lang("row.no_type.under", lang("type." + type))) <= room, type);
                }
        assertEquals(2, SideRowLayout.cantLines(FontWidths.pixel(lang("row.no_type", "Redstone Lamp", lang("type.items"))), room, false),
                "the issue's line wraps in the pixel font");
        assertEquals(1, SideRowLayout.cantLines(999, room, true), "an empty side stays one line");
    }

    /**
     * #350: a wrapped can't-take row's block name ("Draconic Compact En..." over "no items" in the 1726cb6 export) fits
     * its line in both fonts for every DA block: it drops its first words ("Compact Energy Core"), and only a name whose
     * last two words still don't fit is cut. The tooltip has the full name.
     */
    @Test
    void cantBlockNameFits() {
        int room = WeaveIoLayout.cantRoom();
        List<String> names = new ArrayList<>();
        for (String k : LANG.keySet())
            if (k.startsWith("block.draconicascension.") && k.indexOf('.', "block.draconicascension.".length()) < 0) names.add(LANG.get(k).getAsString());
        assertTrue(names.size() > 50, "DA's block names");
        List<String> cut = new ArrayList<>();
        for (ToIntFunction<String> font : FONTS)
            for (String name : names) {
                String shown = SideRowLayout.cantName(name, room, font);
                assertTrue(font.applyAsInt(shown) <= room, "\"" + shown + "\" is wider than " + room);
                if (shown.endsWith("...")) cut.add(name);
            }
        assertEquals(List.of(), cut, "names still cut");
        for (ToIntFunction<String> font : FONTS) {
            assertEquals("Compact Energy Core", SideRowLayout.cantName("Draconic Compact Energy Core", room, font), "the issue's name drops its tier");
            assertEquals("Redstone Lamp", SideRowLayout.cantName("Redstone Lamp", room, font), "a name that fits stays whole");
        }
        assertEquals("Ab...", SideRowLayout.cantName("Abcdefgh Ijklmnop", 5, String::length), "two words left and still too wide: cut");
        assertEquals("Cc Dd", SideRowLayout.cantName("Aa Bb Cc Dd", 5, String::length), "drops words from the front, keeps two");
    }

    /** "More", and "More •" when something in it is changed. */
    private static final String[] MORE = {lang("more"), lang("more") + " \u2022"};

    /**
     * #327: Speed shows every speed whole ("Quarter" was cut at 54 px; the button now shows "1/4") and More its label
     * with the change dot, in both fonts; Filter (2 px narrower for More) and the Redstone buttons keep theirs.
     */
    @Test
    void rowButtonLabelsFit() {
        List<String> bad = new ArrayList<>();
        for (ToIntFunction<String> font : FONTS) {
            for (String k : WeaveSides.SPEED_KEYS)
                button(bad, font, lang("speed.btn." + k), WeaveIoLayout.SPEED_W - WeaveIoLayout.MENU_PAD, "Speed");
            for (String m : MORE) button(bad, font, m, WeaveIoLayout.MORE_W - WeaveIoLayout.GLYPH_PAD, "More");
            button(bad, font, lang("filter.short.off"), WeaveIoLayout.FILTER_W - WeaveIoLayout.GLYPH_PAD, "Filter");
            for (int n = 0; n <= WeaveLogic.CARD_FILTER_MAX; n++)
                for (int m = 1; m <= 2; m++)
                    button(bad, font, lang("filter.short", lang("fmo." + m), n), WeaveIoLayout.FILTER_W - WeaveIoLayout.GLYPH_PAD, "Filter");
            for (String r : new String[]{"red.normal", "red.inverted"})
                button(bad, font, lang(r), WeaveIoLayout.FILTER_W - WeaveIoLayout.PAD, "Normal / Inverted");
            button(bad, font, lang("power.same"), WeaveIoLayout.SPEED_W - WeaveIoLayout.PAD, "the power level");
            for (int pw = 1; pw <= WeaveSides.POWER_MAX; pw++)
                button(bad, font, lang("power.n", pw), WeaveIoLayout.SPEED_W - WeaveIoLayout.PAD, "the power level");
        }
        assertEquals(List.of(), bad);
        assertTrue(FontWidths.pixel(lang("speed.quarter")) > WeaveIoLayout.SPEED_W - WeaveIoLayout.MENU_PAD,
                "the issue's cut: the name Quarter does not fit Speed, so the button shows 1/4");
    }

    /** #327: the Speed button's labels say the same as the speed names, in the same order. */
    @Test
    void speedButtonLabelsFollowTheNames() {
        assertEquals(List.of("Max", "1/2", "1/4", "1/16"),
                java.util.Arrays.stream(WeaveSides.SPEED_KEYS).map(k -> lang("speed.btn." + k)).toList());
        for (int sp = 1; sp < WeaveSides.SPEEDS; sp++)
            assertEquals("1/" + WeaveSides.SPEED_DIV[sp], lang("speed.btn." + WeaveSides.SPEED_KEYS[sp]));
    }

    /** The game's English dye names, as {@code WeaveCard.colourName} shows them. */
    private static final String[] DYES = {"White", "Orange", "Magenta", "Light Blue", "Yellow", "Lime", "Pink", "Gray", "Light Gray",
            "Cyan", "Purple", "Blue", "Brown", "Green", "Red", "Black"};

    /**
     * #328: every text the rate's place can show besides the rate fits there: the warnings on items and fluids (86 px; "Vault
     * side blocks it" and "Nothing to pair with" were cut in the pixel font) and Energy, and on Redstone the Out line
     * ("gives 15 now", or a problem in short words) in the same place, and the In line after Normal / Inverted.
     */
    @Test
    void ratePlaceWordsFit() {
        List<String> bad = new ArrayList<>();
        for (String k : new String[]{"rate.vault", "rate.lone"})
            for (boolean energy : new boolean[]{false, true}) fits(bad, lang(k), WeaveIoLayout.rateW(energy));
        String[] problems = {lang("problem.broken.short"), lang("problem.protected.short"), lang("problem.held.short")};
        for (int v = 0; v <= 15; v++) fits(bad, lang("red.out.desc", v), WeaveIoLayout.rateW(false));
        for (String pr : problems) fits(bad, pr, WeaveIoLayout.rateW(false));
        int redIn = WeaveIoLayout.W - 6 - (WeaveIoLayout.FILTER + WeaveIoLayout.FILTER_W + 4);
        for (String c : DYES)
            for (String k : new String[]{"red.in.desc", "red.in.desc.inv"}) fits(bad, lang(k, c), redIn);
        for (String pr : problems) fits(bad, pr, redIn);
        assertEquals(List.of(), bad.stream().distinct().toList());
        for (String old : new String[]{"Vault side blocks it", "Nothing to pair with"})
            assertTrue(FontWidths.pixel(old) > WeaveIoLayout.rateW(false), "the issue's cut: " + old);
    }

    /** The status box's text room: the shared soft box's, in the 288 px box ({@code StatusBox.softTextW}). */
    private static final int STATUS_ROOM = 288 - 7 - 3;

    /** Rows a line takes when the box wraps it at spaces (as the game's {@code Font.split} does). */
    private static int rows(String line, ToIntFunction<String> font) {
        int rows = 1;
        String row = "";
        for (String word : line.split(" ")) {
            String next = row.isEmpty() ? word : row + " " + word;
            if (font.applyAsInt(next) <= STATUS_ROOM || row.isEmpty()) row = next;
            else {
                rows++;
                row = word;
            }
        }
        return rows;
    }

    private static String working(List<String> parts) {
        return "\u2714 " + lang("st.working", String.join(" · ", parts));
    }

    /**
     * #328: the status box's line 1 shows in full. The export's three blocks ("Working: Ore to smelt items in · Spare
     * power energy in · Lights redstone out") were cut at one row; the box now wraps line 1 onto its second row. A line
     * longer than two rows says each type and direction once, without the colours, and that always fits two rows.
     */
    @Test
    void statusLineShowsInFull() {
        String part = lang("st.part", "%s", "%s", "%s");
        List<String> sample = List.of(String.format(part, "Ore to smelt", lang("st.type.items"), "in"),
                String.format(part, "Spare power", lang("st.type.energy"), "in"), String.format(part, "Lights", lang("st.type.redstone"), "out"));
        assertTrue(FontWidths.pixel(working(sample)) > STATUS_ROOM, "the issue's cut: one row is too short");
        for (ToIntFunction<String> font : FONTS) assertTrue(rows(working(sample), font) <= 2, working(sample));
        // the longest short line: every type both ways
        List<String> brief = new ArrayList<>();
        for (String t : new String[]{"items", "fluids", "energy", "redstone"}) brief.add(lang("st.brief.both", lang("st.type." + t)));
        for (ToIntFunction<String> font : FONTS) assertTrue(rows(working(brief), font) <= 2, working(brief));
        for (ToIntFunction<String> font : FONTS)
            for (String d : new String[]{"in", "out"})
                assertTrue(font.applyAsInt(lang("st.brief", lang("st.type.redstone"), d)) < font.applyAsInt(lang("st.brief.both", lang("st.type.redstone"))));
        // the other states stay on one row at big counts
        List<String> one = new ArrayList<>();
        for (String k : new String[]{"st.off", "st.no_links", "st.relay"}) one.add(lang(k));
        for (String k : new String[]{"st.stopped", "st.protected", "st.held"}) one.add(lang(k, 99));
        List<String> bad = new ArrayList<>();
        for (String l : one) fits(bad, "\u231B " + l, STATUS_ROOM);
        assertEquals(List.of(), bad);
    }

    /**
     * #352: the Settings window's Design buttons show their labels whole in the pixel font and in the smooth font at every
     * GUI scale (1 to 6): "Keep colours" beside Copy and Paste, and the "Designs" menu (with its caret). "Keep my colours"
     * and "Saved designs" were cut in the pixel font (export 2d8c335); the tooltips keep those full names.
     */
    @Test
    void designButtonLabelsFit() {
        List<String> bad = new ArrayList<>();
        String[][] buttons = {{lang("design.copy"), "" + WeaveIoLayout.DESIGN_BW, "" + WeaveIoLayout.PAD},
                {lang("design.paste"), "" + WeaveIoLayout.DESIGN_BW, "" + WeaveIoLayout.PAD},
                {lang("design.keep"), "" + WeaveIoLayout.KEEP_W, "" + WeaveIoLayout.PAD},
                {lang("list.open"), "" + WeaveIoLayout.SAVED_W, "" + WeaveIoLayout.CARET_PAD}};
        for (String[] b : buttons) {
            int room = Integer.parseInt(b[1]) - Integer.parseInt(b[2]);
            button(bad, FontWidths::pixel, b[0], room, "the Design row (pixel)");
            for (int scale = 1; scale <= 6; scale++) {
                int sc = scale;
                button(bad, t -> FontWidths.smoothAt(t, sc), b[0], room, "the Design row (smooth, GUI scale " + scale + ")");
            }
        }
        assertEquals(List.of(), bad);
        assertEquals("Keep my colours", lang("design.keep.full"), "the tooltip says it in full");
        assertEquals("Saved designs", lang("list.open.full"), "the tooltip says it in full");
        assertTrue(FontWidths.pixel(lang("design.keep.full")) > WeaveIoLayout.KEEP_W - WeaveIoLayout.PAD, "the issue's cut: Keep my colours");
        assertTrue(FontWidths.pixel(lang("list.open.full")) > WeaveIoLayout.SAVED_W - WeaveIoLayout.CARET_PAD, "the issue's cut: Saved designs");
        assertEquals(WeaveIoLayout.SETTINGS_ROW_W, 2 * (WeaveIoLayout.DESIGN_BW + 2) + WeaveIoLayout.KEEP_W, "Keep colours ends at the row's end");
        String gadget;
        try {
            gadget = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/gadget/client/GadgetView.java"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        assertTrue(gadget.contains("SETTINGS_W = " + (WeaveIoLayout.SETTINGS_ROW_W + 10) + ","), "the Settings window is still SETTINGS_ROW_W + 10 wide");
    }

    private static void button(List<String> bad, ToIntFunction<String> font, String text, int room, String where) {
        if (font.applyAsInt(text) > room) bad.add("\"" + text + "\" is " + font.applyAsInt(text) + " px on " + where + ", room " + room);
    }

    private static void fits(List<String> bad, String text, int room) {
        for (ToIntFunction<String> font : FONTS)
            if (font.applyAsInt(text) > room) bad.add("\"" + text + "\" is " + font.applyAsInt(text) + " px, room " + room);
    }
}

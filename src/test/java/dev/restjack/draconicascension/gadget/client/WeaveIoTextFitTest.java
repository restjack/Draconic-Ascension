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
 * draws it at GUI scales 2 and 3, {@link FontWidths#smooth}).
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

    private static void button(List<String> bad, ToIntFunction<String> font, String text, int room, String where) {
        if (font.applyAsInt(text) > room) bad.add("\"" + text + "\" is " + font.applyAsInt(text) + " px on " + where + ", room " + room);
    }

    private static void fits(List<String> bad, String text, int room) {
        for (ToIntFunction<String> font : FONTS)
            if (font.applyAsInt(text) > room) bad.add("\"" + text + "\" is " + font.applyAsInt(text) + " px, room " + room);
    }
}

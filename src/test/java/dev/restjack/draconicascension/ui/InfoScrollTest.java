package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #232: the Info window ({@code SidePanel#info}) grows to its text up to the screen's height, and text taller than that
 * scrolls. Checks the layout logic ({@link InfoScroll}), and that the longest Info text of every screen fits or scrolls
 * in the pixel font (the wider one) on the smallest screen, 240 px tall.
 */
class InfoScrollTest {
    private static final JsonObject LANG;

    static {
        try {
            LANG = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** SidePanel: the title band, the body's 4 px edge below the text. */
    private static final int TITLE = SidePanel.TITLE, EDGE = 4, SCREEN = 240;

    // ------------------------------------------------------------------ the layout logic

    @Test
    void aWindowThatFitsTheBlockWindowIsCentredUnderItsTitle() {
        // #275: centred in the block window under its title band (it was centred on the whole block window)
        int band = InfoScroll.BAND;
        for (int asked : new int[]{60, 120, 166, 200 - band}) {
            assertEquals(asked, InfoScroll.window(asked, SCREEN));
            assertEquals((int) (20 + band + Math.round((200.0 - band - asked) / 2)), InfoScroll.top(20, 200, asked, SCREEN));
        }
    }

    @Test
    void aTallWindowGrowsToTheScreenAndStaysOnIt() {
        assertEquals(SCREEN - 2 * InfoScroll.EDGE, InfoScroll.window(400, SCREEN));
        assertEquals(220, InfoScroll.window(220, SCREEN), "taller than the block window, but fits the screen: no scroll");
        int h = InfoScroll.window(400, SCREEN);
        assertEquals(InfoScroll.EDGE, InfoScroll.top(20, 200, h, SCREEN), "moved up so the bottom stays on the screen");
        assertEquals(40 + InfoScroll.BAND, InfoScroll.top(40, 180, 220, 300), "under the title band when the screen has room");
        assertEquals(300 - InfoScroll.EDGE - 220, InfoScroll.top(100, 180, 220, 300), "a low block window: kept on the screen");
    }

    /**
     * #275: an Info box never covers the block window's title band (Weave Relay and Compact Core Info did), whenever the
     * screen has room for it below the band. Swept over block windows, Info heights and screens.
     */
    @Test
    void theInfoBoxNeverCoversTheTitleBand() {
        List<String> bad = new ArrayList<>();
        for (int screen : new int[]{240, 270, 360, 480})
            for (int rootH = 120; rootH <= screen; rootH += 7)
                for (int rootTop = 0; rootTop + rootH <= screen; rootTop += 11)
                    for (int asked = 30; asked <= 600; asked += 9) {
                        int h = InfoScroll.window(asked, screen), top = InfoScroll.top(rootTop, rootH, h, screen);
                        if (top < 0 || top + h > screen) bad.add("off the screen: " + screen + "/" + rootTop + "/" + rootH + "/" + h);
                        else if (rootTop + InfoScroll.BAND + h <= screen - InfoScroll.EDGE && top < rootTop + InfoScroll.BAND)
                            bad.add("covers the title: screen " + screen + " block " + rootTop + "+" + rootH + " box " + top + "+" + h);
                    }
        assertEquals(List.of(), bad.subList(0, Math.min(5, bad.size())));
    }

    /**
     * #283: Settings windows (SidePanel#attach without growth, never taller than the block window) use the same title
     * band: they never cover the title when the screen has room below it, and stay on the screen.
     */
    @Test
    void aSettingsWindowNeverCoversTheTitleBand() throws IOException {
        List<String> bad = new ArrayList<>();
        for (int screen : new int[]{240, 270, 360, 480})
            for (int rootH = 120; rootH <= screen; rootH += 7)
                for (int rootTop = 0; rootTop + rootH <= screen; rootTop += 11)
                    for (int asked = 30; asked <= rootH; asked += 5) {
                        int top = InfoScroll.top(rootTop, rootH, asked, screen);
                        if (top < 0 || top + asked > screen) bad.add("off the screen: " + screen + "/" + rootTop + "/" + rootH + "/" + asked);
                        else if (rootTop + InfoScroll.BAND + asked <= screen - InfoScroll.EDGE && top < rootTop + InfoScroll.BAND)
                            bad.add("covers the title: screen " + screen + " block " + rootTop + "+" + rootH + " box " + top + "+" + asked);
                    }
        assertEquals(List.of(), bad.subList(0, Math.min(5, bad.size())));
        String src = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/ui/SidePanel.java"));
        assertTrue(src.contains("top = () -> InfoScroll.top(root.yMin(), root.ySize(), hs.getAsInt(), screenHeight(), whole);"),
                "SidePanel#attach must place every window (Info and Settings) with InfoScroll.top");
    }

    /**
     * #208: Ward Info (240 wide, pixel font: 7 text rows, a 4-row stats card and the Guide row, 168 px) sat centred
     * under the band with its top at 41, cutting the Wards list's header row (y 36 to 44) in half. It now covers the row
     * wholly (top 35); a window whose top misses the row stays where it was; one that cannot move up goes under the row.
     */
    @Test
    void theTopEdgeNeverCutsAKeptRow() throws IOException {
        int[][] header = {{36, 44}};
        int h = SidePanel.TITLE + 4 + InfoHeight.content(InfoHeight.text(new int[]{2, 3, 2}, new boolean[3]), 4) + InfoHeight.GUIDE;
        assertEquals(168, h);
        assertEquals(41, InfoScroll.top(0, 236, h, 480), "the export's case: inside the header row");
        assertEquals(35, InfoScroll.top(0, 236, h, 480, header), "covers the header row");
        assertEquals(135, InfoScroll.top(100, 236, h, 480, header), "the same, the block window lower on the screen");
        assertEquals(InfoScroll.top(0, 236, 140, 480), InfoScroll.top(0, 236, 140, 480, header), "a short window misses the row");
        assertEquals(InfoScroll.top(0, 236, 168, 480), InfoScroll.top(0, 236, 168, 480, null));
        assertEquals(71, InfoScroll.top(0, 236, 120, 480, new int[][]{{14, 70}}), "no room above the row under the band: the window goes under it");
        for (int asked = 30; asked <= 222; asked++) {
            int top = InfoScroll.top(0, 236, asked, 480, header);
            assertTrue(top < 36 || top > 44, "cuts the header at height " + asked + ": top " + top);
            assertTrue(top >= InfoScroll.BAND, "under the band at height " + asked);
        }
        String ward = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/ward/client/WardScreen.java"));
        assertTrue(ward.contains("keepWhole(WARDS_HEADER)"), "Ward Info keeps the Wards list header whole");
    }

    /** #275: the band covers Brandon's Core's heading (4 px down, 8 px high): the Info box's top edge is under it. */
    @Test
    void theBandCoversTheHeading() {
        assertTrue(InfoScroll.BAND >= 4 + 8, "the band must be under the heading's text");
    }

    @Test
    void scrollStaysInRangeAndTheBarFollows() {
        assertEquals(0, InfoScroll.maxScroll(100, 150));
        assertEquals(0, InfoScroll.clamp(30, 100, 150), "text that fits never scrolls");
        assertEquals(50, InfoScroll.maxScroll(200, 150));
        assertEquals(50, InfoScroll.clamp(80, 200, 150));
        assertEquals(0, InfoScroll.clamp(-5, 200, 150));
        assertEquals(0.5, InfoScroll.pos(25, 200, 150), 1e-9);
        assertEquals(25, InfoScroll.scroll(0.5, 200, 150));
        assertEquals(50, InfoScroll.scroll(2, 200, 150));
        assertEquals(0.75, InfoScroll.ratio(200, 150), 1e-9);
        assertEquals(1, InfoScroll.ratio(100, 150), 1e-9);
        assertEquals(10 / 50.0, InfoScroll.step(200, 150), 1e-9, "one wheel notch is one text row");
        assertEquals(0, InfoScroll.step(100, 150), 1e-9);
    }

    // ------------------------------------------------------------------ every screen's Info text

    /** A sample for every %s / %d: a long number, so the texts are at their widest. */
    private static final String VALUE = "88,888,888";
    private static final String NAME = "ABCDEFGHIJKLMNOP"; // a 16-letter player name

    /**
     * One Info window: its export name, the text width ({@code w - 8}), its least text room ({@code minH}) and its
     * paragraphs, longest case. A paragraph spec: a lang key (a short key gets the screen's prefix); "a|b" the longer of
     * two; "a+b" joined by a space; "@key" a "Label: value" line; "!" in front: a bold heading. #256: {@code stats}, the rows
     * of the stats card under the text; every window has the Guide row under the part that scrolls.
     */
    private record Info(String name, int textW, int minH, String prefix, List<String> paras, int stats) {
        Info(String name, int textW, int minH, String prefix, List<String> paras) {
            this(name, textW, minH, prefix, paras, 0);
        }
    }

    private static final String S = "screen.draconicascension.";

    private static final List<Info> INFOS = List.of(
            // #272: the numbers of every Info window are stats card rows (the last number), no more "Label: value" lines
            new Info("core_monitor", 252, 0, S + "core_monitor.", List.of("!info.what", "info.more", "info.start", "info.who|info.no_owner",
                    "info.cc"), 2),
            new Info("rift_tank", 202, 0, S + "rift_tank.", List.of("tooltip.draconicascension.rift_tank.what"), 6),
            new Info("compact_generator", 192, 0, S + "compact_generator.", List.of("tooltip.draconicascension.compact_generator.what",
                    "info.comparator.info"), 4),
            new Info("mob_grinder", 192, 0, S + "mob_grinder.", List.of("tooltip.draconicascension.mob_grinder.what"), 5),
            new Info("solar_crystal", 232, 0, S + "solar_crystal.", List.of("links.help1", "links.help2", "sides.order", "sides.order1",
                    "sides.order2", "sides.order3"), 3),
            new Info("rift_nexus", 212, 0, S + "rift_nexus.", List.of("info.power", "info.vaults", "info.tanks", "info.safe", "info.chunk"), 3),
            new Info("celestial_manipulator", 212, 0, S + "celestial.", List.of("info.what"), 5),
            new Info("fusion_conductor", 192, 0, S + "fusion_conductor.", List.of("info.what"), 5),
            new Info("field_crystal", 232, 0, S + "field_crystal.", List.of("tooltip.draconicascension.field_crystal.what",
                    "tooltip.draconicascension.field_crystal.how", "info.list", "info.max", "info.locate", "info.life"), 4),
            new Info("ward_crystal", 232, 0, S + "ward_crystal.", List.of("info.1", "info.3", "info.5"), 4),
            new Info("rift_charger", 232, 0, S + "rift_charger.", List.of("info.pad", "info.area.text",
                    "info.cards_draconic.text|info.cards_chaotic.text", "info.fee", "info.others"), 3),
            new Info("rift_page", 232, 136, S + "rift_page.", List.of("info.what", "info.pins", "info.failover", "info.privacy", "info.key")),
            new Info("network_map", 232, 120, S + "network_map.", List.of("info.what", "info.list", "info.map", "info.warnings", "info.rate",
                    "info.who")),
            new Info("crystal_catalyst", 232, 0, S + "crystal_catalyst.", List.of("tooltip.draconicascension.crystal_catalyst.what",
                    "info.flow", "info.comparator", "sum.hint", "key.info",
                    "ui.draconicascension.key.right_click+tooltip.draconicascension.crystal_catalyst.use",
                    "ui.draconicascension.key.sneak_right_click+tooltip.draconicascension.crystal_catalyst.use.sneak"), 2),
            // Gadget views: 232 px of text, at least 124 (GadgetView.INFO_H); Weave 280 px, no least height (#275)
            new Info("pedestal", 232, 124, S + "dislocator_pedestal.", List.of("tooltip.draconicascension.dislocator_pedestal.what",
                    "info.start", "info.power", "info.add", "info.open", "info.keys", "computer", "computer.info")),
            new Info("pedestal_wheel", 232, 124, S + "dislocator_pedestal.", List.of("wheel.info")),
            new Info("tablet", 232, 124, S + "dislocator_tablet.", List.of("tooltip.draconicascension.dislocator_tablet.what", "info.open",
                    "info.active", "info.sync", "info.cost", "charge.info", "info.cd"), 1),
            new Info("tablet_wheel", 232, 124, S + "dislocator_tablet.", List.of("wheel.info")),
            new Info("sensor", 232, 124, S + "sensor.", List.of("tooltip.draconicascension.sensor.what",
                    "info.tier.0|info.tier.1|info.tier.2|info.tier.3", "info.edit", "tooltip.draconicascension.sensor.upgrade")),
            new Info("compact_core", 232, 0, S + "compact_core.", List.of("tooltip.draconicascension.compact_core.what", "info.faces",
                    "info.break", "tooltip.draconicascension.compact_core.upgrade"), 2),
            new Info("rift_magnet", 232, 124, S + "rift_magnet.", List.of("tooltip.draconicascension.rift_magnet.what", "info.power",
                    "info.throw", "info.break", "info.claims|info.claims_off", "tooltip.draconicascension.rift_magnet.upgrade")),
            new Info("weave_io", 280, 0, S + "weave.", List.of("info.h.sides+info.io|info.h.sides+info.tap", "info.h.redstone+info.redstone",
                    "info.h.items+info.items", "info.h.fluids+info.fluids", "info.h.energy+info.energy", "info.h.speed+info.speed",
                    "info.h.threads+info.threads"), 5),
            new Info("weave_relay", 280, 0, S + "weave.", List.of("info.relay"), 3));

    @Test
    void everyInfoTextFitsOrScrollsInThePixelFont() {
        int window = InfoScroll.window(Integer.MAX_VALUE, SCREEN), room = window - TITLE - EDGE - InfoHeight.GUIDE;
        List<String> bad = new ArrayList<>(), scrolls = new ArrayList<>();
        for (Info info : INFOS) {
            int need = need(info);
            int asked = TITLE + EDGE + Math.max(info.minH(), need) + InfoHeight.GUIDE; // #256: the Guide row under the text
            int h = InfoScroll.window(asked, SCREEN), body = h - TITLE - EDGE - InfoHeight.GUIDE;
            int max = InfoScroll.maxScroll(need, body);
            if (h > SCREEN - 2 * InfoScroll.EDGE) bad.add(info.name() + ": window " + h + " px is taller than the screen");
            if (body + max < need) bad.add(info.name() + ": " + need + " px of text, " + body + " px room, scrolls only " + max);
            if (max > 0 && h != window) bad.add(info.name() + ": scrolls before it has grown to the screen's height");
            if (max > 0) scrolls.add(info.name() + " " + need + "/" + room);
        }
        assertEquals(List.of(), bad);
        // the four the issue found cut in the pixel font: they all have their whole text now, fitting or scrolling
        for (String n : new String[]{"crystal_catalyst", "network_map", "pedestal", "rift_nexus"})
            assertTrue(INFOS.stream().anyMatch(i -> i.name().equals(n)), n);
        System.out.println("#232 Info windows that scroll at 240 px (pixel font, text/room): " + scrolls);
    }

    /**
     * The scrolling part's height as SidePanel lays it out: pixel-font rows of 10 px, 3 px between paragraphs, 1 after a
     * heading, then the stats card (#256).
     */
    private static int need(Info info) {
        int[] rows = new int[info.paras().size()];
        boolean[] bold = new boolean[rows.length];
        for (int i = 0; i < rows.length; i++) {
            String spec = info.paras().get(i);
            bold[i] = spec.startsWith("!");
            int most = 0;
            for (String alt : spec.replaceFirst("^!", "").split("\\|")) {
                int n = 0;
                for (String part : text(info.prefix(), alt).split("\n", -1)) n += TextTrim.lineCount(FontWidths::pixel, part, info.textW());
                most = Math.max(most, n);
            }
            rows[i] = most;
        }
        return InfoHeight.content(InfoHeight.text(rows, bold), info.stats());
    }

    private static String text(String prefix, String spec) {
        StringBuilder b = new StringBuilder();
        for (String part : spec.split("\\+")) {
            boolean label = part.startsWith("@");
            String key = label ? part.substring(1) : part;
            String full = key.startsWith("tooltip.") || key.startsWith("ui.") || key.startsWith("block.") ? key : prefix + key;
            assertTrue(LANG.has(full), "missing " + full);
            if (!b.isEmpty()) b.append(' ');
            b.append(LANG.get(full).getAsString().replaceAll("%(\\d+\\$)?[sd]", VALUE));
            if (label) b.append(": ").append(part.equals(spec) ? NAME : "");
        }
        return b.toString().replace(": " + " ", ": ");
    }
}

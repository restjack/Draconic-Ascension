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
 * #65 / #79: lang texts drawn in fixed-width spots that neither trim nor wrap fit their room in both text looks
 * (Minecraft's pixel font and the smooth font, {@link FontWidths}). A button's room is its width minus 2 px a side.
 * A new fixed-width spot with a lang text gets a line here; a spot that trims with "..." ({@code Texts.trim}) needs none.
 */
class ScreenTextFitTest {
    private static final JsonObject LANG;

    static {
        try {
            LANG = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A lang key, its room in px and where it is drawn. */
    private record Spot(String key, int room, String where) {
    }

    private static final int BUTTON_PAD = 4;

    private static final List<Spot> SPOTS = List.of(
            // Field Crystal: the default-cap unit and the machine list's column heads (STO_W 70, MAX_W 42, LAST_W 32)
            new Spot("screen.draconicascension.field_crystal.unit", 24, "Field Crystal default cap unit"),
            new Spot("screen.draconicascension.field_crystal.head.stored", 70, "Field Crystal list head"),
            new Spot("screen.draconicascension.field_crystal.head.max", 42, "Field Crystal list head"),
            new Spot("screen.draconicascension.field_crystal.head.last", 32, "Field Crystal list head"),
            // Celestial Manipulator: Stop (40 px button); #213: the weather lock is a word strip (stripsFit), the option
            // toggles are Settings switch rows (their names trim at the window's edge)
            new Spot("screen.draconicascension.celestial.stop", 40 - BUTTON_PAD, "Celestial Stop button"),
            // Mob Grinder: Zone / Filter (36 px), Reset area (60 px)
            new Spot("screen.draconicascension.mob_grinder.zone.button", 36 - BUTTON_PAD, "Mob Grinder Zone button"),
            new Spot("screen.draconicascension.mob_grinder.zone.filter", 36 - BUTTON_PAD, "Mob Grinder Zone button"),
            new Spot("screen.draconicascension.mob_grinder.zone.reset", 60 - BUTTON_PAD, "Mob Grinder Reset button"),
            // Rift Charger: the "Name" label before the name box
            new Spot("screen.draconicascension.rift_charger.name", 28, "Rift Charger name label"),
            // #248: the Charger Settings "Who may charge" label (ACCEPT_LABEL_W) before its pill (stripsFit)
            new Spot("screen.draconicascension.rift_charger.accept", 84, "Rift Charger who-may-charge label"),
            // #248: the Rift Crystal Settings comparator label (CMP_LABEL_W) before its pill (stripsFit)
            new Spot("screen.draconicascension.rift.cmp", 60, "Rift Crystal comparator label"),
            // Monitor Control page: the power card's state word (card 140 px; the tier on its left trims, #175)
            new Spot("screen.draconicascension.core_monitor.card.unloaded", 70, "Monitor power card word"),
            new Spot("screen.draconicascension.core_monitor.card.not_built", 70, "Monitor power card word"),
            // Rift Crystal (#177: these were scaled down to fit before; now full size): the current-channel box (87 px),
            // the Settings rows (theme 70 px, beam 100 px) and the Info page's Guide (100 px)
            new Spot("screen.draconicascension.rift.no_channel", 87, "Rift current-channel box"),
            new Spot("screen.draconicascension.rift.pick_left", 87, "Rift current-channel box"),
            new Spot("screen.draconicascension.rift.pick_left2", 87, "Rift current-channel box"),
            new Spot("screen.draconicascension.rift.vis.0", 87, "Rift current-channel box"),
            new Spot("screen.draconicascension.rift.vis.1", 87, "Rift current-channel box"),
            new Spot("screen.draconicascension.rift.vis.2", 87, "Rift current-channel box"),
            new Spot("screen.draconicascension.rift.new_channel", 95, "Rift New channel label"),
            new Spot("screen.draconicascension.rift.theme", 70, "Rift Settings theme row"),
            new Spot("screen.draconicascension.rift.beam", 100, "Rift Settings beam row"),
            new Spot("screen.draconicascension.rift.help", 100, "Rift Info Guide label"),
            // Channel members list (#177): role words in the 52 px column, trimmed only past that
            new Spot("ui.draconicascension.channel.role.owner", 52, "channel members role column"),
            new Spot("ui.draconicascension.channel.role.member", 52, "channel members role column"),
            new Spot("ui.draconicascension.channel.role.none", 52, "channel members role column"),
            new Spot("ui.draconicascension.channel.role.manager", 52, "channel members role column"),
            new Spot("ui.draconicascension.channel.role.remove", 52, "channel members role column"),
            // Box area rows (Field Crystal, Rift Charger, Rift Magnet, Mob Grinder)
            new Spot("ui.draconicascension.box.rad.short", 20, "box area row label"),
            new Spot("ui.draconicascension.box.off.short", 20, "box area row label"),
            // Weave I/O (#187): the direction rows' labels and buttons, and the More / colour windows' buttons
            new Spot("screen.draconicascension.weave.dir.in", 30, "Weave direction label"),
            new Spot("screen.draconicascension.weave.dir.out", 30, "Weave direction label"),
            new Spot("screen.draconicascension.weave.filter.short.off", 50 - 16, "Weave Filter button (3 px a side and the funnel; #327)"),
            new Spot("screen.draconicascension.weave.red.normal", 50 - BUTTON_PAD, "Weave Normal / Inverted button"),
            new Spot("screen.draconicascension.weave.red.inverted", 50 - BUTTON_PAD, "Weave Normal / Inverted button"),
            new Spot("screen.draconicascension.weave.more", 36 - BUTTON_PAD - 8, "Weave More button (with its dot)"),
            new Spot("screen.draconicascension.weave.keep.on", 50 - BUTTON_PAD, "Weave Keep button"),
            new Spot("screen.draconicascension.weave.keep.off", 50 - BUTTON_PAD, "Weave Keep button"),
            new Spot("screen.draconicascension.weave.tog.off", 60 - BUTTON_PAD, "Weave Toggle button"),
            new Spot("screen.draconicascension.weave.colour.same", 80 - BUTTON_PAD, "Weave Same as linked button"),
            new Spot("screen.draconicascension.weave.filter.held", 40 - BUTTON_PAD, "Weave Held button"),
            new Spot("screen.draconicascension.weave.more.copy", 32 - BUTTON_PAD, "Weave Copy button"),
            new Spot("screen.draconicascension.weave.more.paste", 32 - BUTTON_PAD, "Weave Paste button"),
            new Spot("screen.draconicascension.weave.face.touching", 64 - BUTTON_PAD, "Weave Face button"),
            new Spot("screen.draconicascension.weave.more.pr.hint", 84, "Weave priority hint"),
            new Spot("screen.draconicascension.weave.filter.hint", 118, "Weave filter hint"),
            new Spot("screen.draconicascension.weave.speed.note1", 212, "Weave Speed note"),
            new Spot("ui.draconicascension.sides.scene.hint", dev.restjack.draconicascension.ui.SidesLayout.INLINE - 8, "3D view hint (Weave, #564: the shared square)"),
            new Spot("ui.draconicascension.sides.scene.hint2", dev.restjack.draconicascension.ui.SidesLayout.INLINE - 8, "3D view hint, second line (Weave)"),
            // #212: Compact Generator mode pill (203 px, five parts, 3 px a side), fuel label (36 px)
            new Spot("screen.draconicascension.compact_generator.mode.eco_plus.short", 34, "Generator mode pill"),
            new Spot("screen.draconicascension.compact_generator.mode.eco.short", 34, "Generator mode pill"),
            new Spot("screen.draconicascension.compact_generator.mode.normal.short", 34, "Generator mode pill"),
            new Spot("screen.draconicascension.compact_generator.mode.performance.short", 34, "Generator mode pill"),
            new Spot("screen.draconicascension.compact_generator.mode.performance_plus.short", 34, "Generator mode pill"),
            new Spot("screen.draconicascension.compact_generator.fuel.label", 36, "Generator fuel label"),
            // #212: Compact Energy Core "Every side" label (58 px) and its three buttons (27 px)
            new Spot("screen.draconicascension.compact_core.all.label", 58, "Compact Core every-side label"),
            new Spot("screen.draconicascension.compact_core.all.short.0", 27 - BUTTON_PAD, "Compact Core every-side button"),
            new Spot("screen.draconicascension.compact_core.all.short.1", 27 - BUTTON_PAD, "Compact Core every-side button"),
            new Spot("screen.draconicascension.compact_core.all.short.2", 27 - BUTTON_PAD, "Compact Core every-side button"),
            // #212: Monitor pylon In | Out pill (52 px, two parts), Core on switch row, the Pylons rate-limit names (84 px)
            new Spot("screen.draconicascension.core_monitor.pylon.in", 20, "Monitor pylon In / Out pill"),
            new Spot("screen.draconicascension.core_monitor.pylon.out", 20, "Monitor pylon In / Out pill"),
            new Spot("screen.draconicascension.core_monitor.core_on", 116, "Monitor Core on switch"),
            new Spot("screen.draconicascension.core_monitor.bell", 106, "Monitor bell switch"),
            new Spot("screen.draconicascension.core_monitor.lim.in", 84, "Monitor rate limit name"),
            new Spot("screen.draconicascension.core_monitor.lim.out", 84, "Monitor rate limit name"),
            new Spot("screen.draconicascension.core_monitor.preview", 134, "Monitor tier preview heading"),
            // #278: the Monitor Stats page's four card labels (card (282 - 28) / 4 = 63.5 px, 3 px a side); they trim, but
            // "Average 1 h" was cut to "Average..." in the pixel font, so they must fit whole
            new Spot("screen.draconicascension.core_monitor.stats.avg", 57, "Monitor Stats card label"),
            new Spot("screen.draconicascension.core_monitor.stats.peak_in", 57, "Monitor Stats card label"),
            new Spot("screen.draconicascension.core_monitor.stats.peak_out", 57, "Monitor Stats card label"),
            new Spot("screen.draconicascension.core_monitor.stats.low", 57, "Monitor Stats card label"),
            // Crystal Network Monitor (#211): the number columns' heads
            new Spot("screen.draconicascension.crystal_catalyst.head.charge", 44, "Network Monitor Charge head"),
            new Spot("screen.draconicascension.crystal_catalyst.head.in", 46, "Network Monitor In head"),
            new Spot("screen.draconicascension.crystal_catalyst.head.out", 50, "Network Monitor Out head"),
            new Spot("screen.draconicascension.crystal_catalyst.head.gets", 50, "Network Monitor Gets head"),
            // #214: Portal Pedestal Portals page State column (67 px since #276), "Who can use it" label (92 px) and pill (168 px, three
            // parts, 3 px a side)
            new Spot("screen.draconicascension.dislocator_pedestal.state.empty", 67, "Pedestal State column"),
            new Spot("screen.draconicascension.dislocator_pedestal.state.return", 67, "Pedestal State column"),
            new Spot("screen.draconicascension.dislocator_pedestal.state.back", 67, "Pedestal State column"),
            new Spot("screen.draconicascension.dislocator_pedestal.state.loading", 67, "Pedestal State column"),
            new Spot("screen.draconicascension.dislocator_pedestal.state.closing", 67, "Pedestal State column"),
            new Spot("screen.draconicascension.dislocator_pedestal.state.low", 67, "Pedestal State column"),
            new Spot("screen.draconicascension.dislocator_pedestal.state.held", 67, "Pedestal State column"),
            new Spot("screen.draconicascension.dislocator_pedestal.state.ready", 67, "Pedestal State column"),
            new Spot("screen.draconicascension.dislocator_pedestal.state.no_power", 67, "Pedestal State column"),
            new Spot("screen.draconicascension.dislocator_pedestal.state.cross", 67, "Pedestal State column"),
            new Spot("screen.draconicascension.dislocator_pedestal.toggle.access", 92, "Pedestal Who can use it label"),
            new Spot("screen.draconicascension.dislocator_pedestal.access.private", 50, "Pedestal Who can use it pill"),
            new Spot("screen.draconicascension.dislocator_pedestal.access.team", 50, "Pedestal Who can use it pill"),
            new Spot("screen.draconicascension.dislocator_pedestal.access.public", 50, "Pedestal Who can use it pill"),
            // #207: the Core Monitor's alert ways (name 102 px less the 24 px switch) and their Test button (30 px, 3 px a side)
            new Spot("ui.draconicascension.alerts.chat", 102 - 24, "Monitor alert way"),
            new Spot("ui.draconicascension.alerts.toast", 102 - 24, "Monitor alert way"),
            new Spot("ui.draconicascension.alerts.sound", 102 - 24, "Monitor alert way"),
            new Spot("ui.draconicascension.alerts.team", 102 - 24, "Monitor alert way"),
            new Spot("ui.draconicascension.alerts.test", 30 - 6, "Monitor alert Test button"),
            // #214 (#207): the tablet Settings tier line with its marks (288 px)
            new Spot("screen.draconicascension.dislocator_tablet.tier.line2", 288, "Tablet Settings tier line"));

    @Test
    void fixedWidthTextsFitInBothLooks() {
        List<String> bad = new ArrayList<>();
        for (Spot s : SPOTS) {
            assertTrue(LANG.has(s.key()), "missing " + s.key());
            String text = LANG.get(s.key()).getAsString();
            int px = FontWidths.pixel(text), sm = FontWidths.smooth(text);
            if (Math.max(px, sm) > s.room())
                bad.add(s.where() + ": \"" + text + "\" (" + s.key() + ") is " + px + " px pixel / " + sm + " px smooth, room " + s.room());
        }
        assertEquals(List.of(), bad);
    }

    /**
     * #179: state words drawn with their state icon in front ({@code StatusBox.prefixed}) fit their column, so the word
     * is not cut: the Charger's card rows (58 px) and the Charging page's charger rows (60 px).
     */
    @Test
    void stateWordsWithTheirIconFit() {
        List<String> bad = new ArrayList<>();
        String charger = "screen.draconicascension.rift_charger.card.", page = "screen.draconicascension.rift_page.status.";
        for (String c : new String[]{"charging", "ready", "away", "offline", "refused"})
            fits(bad, charger + c + ".short", dev.restjack.draconicascension.riftcharge.ChargeLogic.cardState(c), 58);
        for (String st : new String[]{"active", "standby", "offline", "no_power", "out_of_range", "not_carried", "refused"})
            fits(bad, page + st + ".short", dev.restjack.draconicascension.riftcharge.ChargeLogic.pageState(st), 60);
        // #210: standby draws the grey idle mark instead of the hourglass
        String idle = LANG.get(page + "icon.idle").getAsString() + " " + LANG.get(page + "standby.short").getAsString();
        if (Math.max(FontWidths.pixel(idle), FontWidths.smooth(idle)) > 60) bad.add("\"" + idle + "\" is wider than 60 px");
        assertEquals(List.of(), bad);
    }

    /** #656: the Monitor Stats Low card's label under a day of samples, at its longest ("Low 59 min"). */
    @Test
    void lowSinceLabelFitsTheStatsCard() {
        String text = LANG.get("screen.draconicascension.core_monitor.stats.low.since").getAsString().replace("%s", NumberFormat.durationShort(59 * 60));
        int w = Math.max(FontWidths.pixel(text), FontWidths.smooth(text));
        assertTrue(w <= 57, "\"" + text + "\" is " + w + " px, room 57");
    }

    /** #210: the Charging page's column heads fit over their columns (state 60, names 180 with a two-digit count, P/B 18, priority 16). */
    @Test
    void chargingPageColumnHeadsFit() {
        String p = "screen.draconicascension.rift_page.";
        String[][] heads = {{"col.state", "60"}, {"head", "180"}, {"col.pb", "18"}, {"col.prio", "16"}};
        for (String[] h : heads) {
            String text = LANG.get(p + h[0]).getAsString().replace("%s", "99");
            int w = Math.max(FontWidths.pixel(text), FontWidths.smooth(text));
            assertTrue(w <= Integer.parseInt(h[1]), "\"" + text + "\" is " + w + " px, room " + h[1]);
        }
    }

    /**
     * #213: word strips ({@link SegmentStrip}) squeeze their parts to the strip's width; each word with its margins must fit
     * without that squeeze in both looks: the Celestial Manipulator's weather lock strip (164 px, {@code LOCK_STRIP_W}) and
     * the Fusion Conductor's "1 item" / "Stack" strip (the switch columns' 121 px).
     */
    @Test
    void stripsFit() {
        List<String> bad = new ArrayList<>();
        String c = "screen.draconicascension.celestial.lock.", f = "screen.draconicascension.fusion_conductor.word.inj.";
        strip(bad, "Celestial weather lock", 164, c + "off", c + "clear", c + "rain", c + "storm");
        strip(bad, "Fusion injector strip", 121, f + "single", f + "stack");
        // #248: ChargerScreen.ACCEPT_PILL_W, RiftScreen CMP_PILL_W
        String ch = "screen.draconicascension.rift_charger.accept.", r = "screen.draconicascension.rift.cmp.";
        strip(bad, "Rift Charger who-may-charge pill", 122, ch + "0", ch + "1", ch + "2");
        strip(bad, "Rift Crystal comparator pill", 164, r + "0", r + "1");
        assertEquals(List.of(), bad);
    }

    /** {@code SegmentStrip.PAD}: the space on each side of a strip's word (the test classpath has no client classes). */
    private static final int STRIP_PAD = 3;

    private static void strip(List<String> bad, String where, int room, String... keys) {
        int px = 0, sm = 0;
        for (String k : keys) {
            assertTrue(LANG.has(k), "missing " + k);
            String t = LANG.get(k).getAsString();
            px += FontWidths.pixel(t) + 2 * STRIP_PAD;
            sm += FontWidths.smooth(t) + 2 * STRIP_PAD;
        }
        if (Math.max(px, sm) > room) bad.add(where + " is " + px + " px pixel / " + sm + " px smooth, room " + room);
    }

    private static void fits(List<String> bad, String key, StatusState state, int room) {
        assertTrue(LANG.has(key), "missing " + key);
        String text = LANG.get(state.icon()).getAsString() + " " + LANG.get(key).getAsString();
        int w = Math.max(FontWidths.pixel(text), FontWidths.smooth(text));
        if (w > room) bad.add("\"" + text + "\" (" + key + ") is " + w + " px, room " + room);
    }

    /** #214: the word tabs (text + 10 px, 2 px apart) fit the 288 px page width in both looks. */
    @Test
    void wordTabsFitTheTopRow() {
        String[][] tabs = {
                {"screen.draconicascension.dislocator_pedestal.tab.", "portals", "points", "add", "power", "settings"},
                {"screen.draconicascension.dislocator_tablet.tab.", "points", "capture", "portal", "settings"}};
        for (String[] t : tabs) {
            int px = 0, sm = 0;
            for (int k = 1; k < t.length; k++) {
                String text = LANG.get(t[0] + t[k]).getAsString();
                px += FontWidths.pixel(text) + 12;
                sm += FontWidths.smooth(text) + 12;
            }
            assertTrue(Math.max(px, sm) <= 288, t[0] + ": " + px + " px pixel / " + sm + " px smooth");
        }
    }

    /**
     * #214: the tablet's Quick wheel key line with the grave key's name (174 px since #207, before the Controls button);
     * #207: "Change in Controls" whole in its button (a flat button keeps 3 px a side), the two never overlap.
     */
    @Test
    void graveKeyLineFits() throws IOException {
        String t = "screen.draconicascension.dislocator_tablet.";
        String text = LANG.get(t + "key.wheel").getAsString().replace("%s", LANG.get(t + "key.grave").getAsString());
        assertTrue(FontWidths.widest(text) <= 174, text + ": " + FontWidths.widest(text));
        String controls = LANG.get(t + "controls").getAsString();
        assertTrue(FontWidths.widest(controls) <= 104 - 6, controls + ": " + FontWidths.widest(controls));
        assertTrue(4 + 174 < 180 && 180 + 104 <= 288 - 4, "key lines, Controls button and the box's edge");
        String page = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/gadget/client/TabletSettingsPage.java"));
        assertTrue(page.contains("KEY_LINE_W = 174, CONTROLS_X = 180, CONTROLS_W = 104"), "TabletSettingsPage layout changed: update this test");
    }

    /** #290: the Weave Relay's notes in Settings wrap in two lines of the 170 px body (SETTINGS_W 180 less 10), both fonts. */
    @Test
    void weaveRelayNotesWrapInTwoLines() throws IOException {
        for (String key : new String[]{"screen.draconicascension.weave.cmp.relay", "screen.draconicascension.weave.design.relay"}) {
            String text = LANG.get(key).getAsString();
            for (java.util.function.ToIntFunction<String> font : List.<java.util.function.ToIntFunction<String>>of(FontWidths::pixel, FontWidths::smooth))
                assertTrue(TextTrim.lineCount(font, text, 170) <= 2, key + " takes more than two lines");
        }
        String view = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/gadget/client/WeaveView.java"));
        assertTrue(view.contains("place(wrapped(body, () -> tk.translate(\"cmp.relay\")), body, 0, y + 12, SETTINGS_W - 10, 18)"));
        assertTrue(view.contains("place(wrapped(body, this::designLine), body, 0, y + 14, SETTINGS_W - 10, 18)"));
    }

    /** #214 (#207): the wheel's middle (50 px, two lines) shows these without "...". */
    @Test
    void wheelCentreWordsFitInTwoLines() {
        List<String> bad = new ArrayList<>();
        for (String key : new String[]{"screen.draconicascension.dislocator_tablet.err.no_cross_dim",
                "screen.draconicascension.dislocator_tablet.wheel.empty", "screen.draconicascension.dislocator_tablet.wheel.cancel",
                "screen.draconicascension.dislocator_pedestal.wheel.empty_spot", "screen.draconicascension.dislocator_pedestal.wheel.add",
                "screen.draconicascension.dislocator_pedestal.wheel.cross", "screen.draconicascension.dislocator_pedestal.wheel.cancel"}) {
            String text = LANG.get(key).getAsString();
            for (java.util.function.ToIntFunction<String> font : List.<java.util.function.ToIntFunction<String>>of(FontWidths::pixel, FontWidths::smooth))
                for (String line : TextTrim.twoLines(font, text, 50))
                    if (line.endsWith(TextTrim.ELLIPSIS)) bad.add(key + ": " + line);
        }
        assertEquals(List.of(), bad);
    }

    /** The smooth widths come from the real font: plain text is narrower than the pixel font's, icons fall back. */
    @Test
    void smoothWidthsAreSane() {
        String sample = "Stored: 1.23M / 4M OP";
        int px = FontWidths.pixel(sample), sm = FontWidths.smooth(sample);
        assertTrue(sm > px / 2 && sm < px, sample + ": " + sm + " smooth vs " + px + " pixel");
        assertEquals(FontWidths.pixel("✔"), FontWidths.smooth("✔"), "a tick is not in Roboto: pixel font");
        assertEquals(FontWidths.pixel("+"), FontWidths.smooth("+"), "+ is skipped by font/ui.json: pixel font");
    }
}

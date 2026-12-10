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
            new Spot("screen.draconicascension.weave.filter.btn.off", 52 - BUTTON_PAD, "Weave Filter button"),
            new Spot("screen.draconicascension.weave.red.normal", 52 - BUTTON_PAD, "Weave Normal / Inverted button"),
            new Spot("screen.draconicascension.weave.red.inverted", 52 - BUTTON_PAD, "Weave Normal / Inverted button"),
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
            new Spot("ui.draconicascension.sides.scene.hint", 104, "3D view hint (Weave)"),
            new Spot("ui.draconicascension.sides.scene.hint2", 104, "3D view hint, second line (Weave)"),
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
            // Crystal Network Monitor (#211): the number columns' heads
            new Spot("screen.draconicascension.crystal_catalyst.head.charge", 44, "Network Monitor Charge head"),
            new Spot("screen.draconicascension.crystal_catalyst.head.in", 46, "Network Monitor In head"),
            new Spot("screen.draconicascension.crystal_catalyst.head.out", 50, "Network Monitor Out head"),
            new Spot("screen.draconicascension.crystal_catalyst.head.gets", 50, "Network Monitor Gets head"));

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
        assertEquals(List.of(), bad);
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

package dev.restjack.draconicascension.monitor;

import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static dev.restjack.draconicascension.monitor.CoreMonitorLogic.Word.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * #123: the Core Monitor's plain rules. The redstone output gives the same numbers as before the shared picker; the
 * screen word picks the worst state first and every word is a lang key; a relink keeps the owner.
 */
class CoreMonitorLogicTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");

    /** The output before #123, copied from the old TileCoreMonitor.updateRedstone. */
    private static int old(int mode, double pct, int alarm, long net, boolean loaded) {
        int out = switch (mode) {
            case 1 -> pct < 0 ? 15 : (int) Math.round(Math.min(100, pct) * 15 / 100);
            case 2 -> pct >= 0 && pct < alarm ? 15 : 0;
            case 3 -> pct >= 100 ? 15 : 0;
            case 4 -> net < 0 ? 15 : 0;
            default -> 0;
        };
        if (!loaded && mode != 1) out = 0;
        return out;
    }

    @Test
    void signalMatchesTheOldOutput() {
        double[] pcts = {-1, 0, 5, 9.9, 10, 33.3, 50, 99.9, 100};
        long[] nets = {-100, 0, 100};
        for (int mode = -1; mode <= 6; mode++)
            for (double pct : pcts)
                for (long net : nets)
                    for (boolean loaded : new boolean[]{true, false}) {
                        int oldMode = mode >= 0 && mode <= 4 ? mode : 0; // a broken mode was "default -> 0" (Off) before too
                        assertEquals(old(oldMode, pct, 10, net, loaded), CoreMonitorLogic.signal(mode, pct, 10, net, loaded),
                                "mode " + mode + " pct " + pct + " net " + net + " loaded " + loaded);
                    }
    }

    @Test
    void notBuiltIsNotNotLoaded() { // #175
        int core = CoreMonitorLogic.WATCH_CORE;
        assertEquals(CoreMonitorLogic.Missing.NOT_LOADED, CoreMonitorLogic.missing(core, true, false, false));
        assertEquals(CoreMonitorLogic.Missing.NOT_BUILT, CoreMonitorLogic.missing(core, true, false, true));
        assertEquals(CoreMonitorLogic.Missing.NONE, CoreMonitorLogic.missing(core, true, true, true), "seen");
        assertEquals(CoreMonitorLogic.Missing.NONE, CoreMonitorLogic.missing(core, false, false, true), "not linked");
        assertEquals(CoreMonitorLogic.Missing.NONE, CoreMonitorLogic.missing(CoreMonitorLogic.WATCH_RIFT, true, false, true), "a channel has no chunk");
        // the words: chunk loaded and no core = NOT BUILT; chunk not loaded = NOT LOADED; a core there but off = INACTIVE
        assertEquals(NOT_BUILT, CoreMonitorLogic.word(core, true, false, true, true, false, false, 5, 10, 0, false, false));
        assertEquals(NOT_LOADED, CoreMonitorLogic.word(core, true, false, false, true, false, false, 5, 10, 0, false, false));
        assertEquals(INACTIVE, CoreMonitorLogic.word(core, true, true, true, true, false, true, 5, 10, 0, false, false));
        assertEquals(NOT_BUILT, CoreMonitorLogic.word(core, true, false, true, true, true, true, 50, 10, 0, true, true), "before paused or ringing");
    }

    @Test
    void wordWorstFirst() {
        assertEquals(NOT_LOADED, CoreMonitorLogic.word(false, false, false, 5, 10, -1));
        assertEquals(INACTIVE, CoreMonitorLogic.word(true, false, false, 5, 10, -1));
        assertEquals(STABILIZER, CoreMonitorLogic.word(true, true, false, 5, 10, -1));
        assertEquals(FULL, CoreMonitorLogic.word(true, true, true, 100, 10, 5));
        assertEquals(LOW, CoreMonitorLogic.word(true, true, true, 5, 10, 5));
        assertEquals(DRAINING, CoreMonitorLogic.word(true, true, true, 50, 10, -5));
        assertEquals(CHARGING, CoreMonitorLogic.word(true, true, true, 50, 10, 5));
        assertEquals(ACTIVE, CoreMonitorLogic.word(true, true, true, 50, 10, 0));
        assertEquals(ACTIVE, CoreMonitorLogic.word(true, true, true, -1, 10, 0), "an unlimited core is never low");
        assertFalse(CHARGING.attention());
        assertTrue(LOW.attention());
        assertEquals(StatusState.STOPPED, LOW.state);
    }

    @Test
    void wordsAreLangKeys() throws IOException {
        String lang = Files.readString(LANG);
        for (CoreMonitorLogic.Word w : CoreMonitorLogic.Word.values()) assertTrue(lang.contains("\"" + w.key + "\""), w.key);
    }

    @Test
    void inWorldTextHasNoHandWrittenEnglish() throws IOException {
        String render = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/monitor/RenderTileCoreMonitor.java"));
        for (String old : new String[]{"\"Full in ", "\"Last seen ", "\"CHARGING\"", "\"Empty in ", "\"NOT LINKED\"", "\"TIER "})
            assertFalse(render.contains(old), old + " is hand-written; use a lang key (#123, #146)");
    }

    @Test
    void relinkKeepsTheOwner() {
        UUID owner = UUID.randomUUID(), mate = UUID.randomUUID();
        assertEquals(owner, CoreMonitorLogic.ownerAfterLink(owner, mate));
        assertEquals(mate, CoreMonitorLogic.ownerAfterLink(null, mate));
    }

    @Test
    void unitsAndDefault() {
        assertEquals("OP", CoreMonitorLogic.UNITS[CoreMonitorLogic.UNIT_DEFAULT]);
        assertEquals(5, CoreMonitorLogic.UNITS.length);
    }

    @Test
    void infoGapShrinksSoTheTextStaysInItsBox() { // #167
        assertEquals(4, CoreMonitorLogic.infoGap(new int[]{9, 45, 36}, 150, 4));   // fits with the full gap
        assertEquals(2, CoreMonitorLogic.infoGap(new int[]{9, 45, 36, 9, 18, 27}, 154, 4)); // 144 of text, 10 px for 5 gaps
        assertEquals(0, CoreMonitorLogic.infoGap(new int[]{9, 45, 36, 9, 18, 27}, 140, 4)); // too tall even without gaps
        assertEquals(4, CoreMonitorLogic.infoGap(new int[]{9}, 5, 4));
    }

    // ------------------------------------------------------------------ #107: the Monitor merge

    private static CoreMonitorLogic.Channel ch(long stored, long cap, long out, int members, int online, boolean hadSource) {
        return new CoreMonitorLogic.Channel(true, true, stored, cap, 0, out, members, online, hadSource);
    }

    @Test
    void watchOfMakesOldAndBrokenSavesAnEnergyCore() {
        assertEquals(CoreMonitorLogic.WATCH_CORE, CoreMonitorLogic.watchOf(0));
        assertEquals(CoreMonitorLogic.WATCH_COMPACT, CoreMonitorLogic.watchOf(1));
        assertEquals(CoreMonitorLogic.WATCH_RIFT, CoreMonitorLogic.watchOf(2));
        assertEquals(CoreMonitorLogic.WATCH_REACTOR, CoreMonitorLogic.watchOf(3)); // #15
        assertEquals("reactor", CoreMonitorLogic.WATCH_IDS[3]);
        // #15: sent / saved word ordinals keep their meaning (reactor words only at the end)
        assertEquals(11, CoreMonitorLogic.Word.PAUSED.ordinal());
        assertEquals(12, CoreMonitorLogic.Word.R_NO_STRUCTURE.ordinal());
        assertEquals(CoreMonitorLogic.WATCH_CORE, CoreMonitorLogic.watchOf(7));
        assertEquals(CoreMonitorLogic.WATCH_CORE, CoreMonitorLogic.watchOf(-1));
    }

    @Test
    void riftAlarmsAsTheMeterHadThem() {
        var c = ch(10, 100, 500, 3, 2, false);
        assertTrue(CoreMonitorLogic.riftBad(CoreMonitorLogic.RiftAlarm.LOW, c, 20, 0, false, false));
        assertFalse(CoreMonitorLogic.riftBad(CoreMonitorLogic.RiftAlarm.LOW, c, 0, 0, false, false), "0 = off");
        assertTrue(CoreMonitorLogic.riftBad(CoreMonitorLogic.RiftAlarm.FLOW, c, 0, 1000, false, false));
        assertFalse(CoreMonitorLogic.riftBad(CoreMonitorLogic.RiftAlarm.FLOW, c, 0, 0, false, false), "0 = off");
        assertTrue(CoreMonitorLogic.riftBad(CoreMonitorLogic.RiftAlarm.OFFLINE, c, 0, 0, true, false), "2 of 3 online");
        assertFalse(CoreMonitorLogic.riftBad(CoreMonitorLogic.RiftAlarm.OFFLINE, c, 0, 0, false, false));
        assertTrue(CoreMonitorLogic.riftBad(CoreMonitorLogic.RiftAlarm.SOURCE, c, 0, 0, false, true));
        assertFalse(CoreMonitorLogic.riftBad(CoreMonitorLogic.RiftAlarm.SOURCE, ch(10, 100, 0, 0, 0, false), 0, 0, false, true), "no members: no source alarm");
        assertFalse(CoreMonitorLogic.riftRinging(c, 0, 0, false, false), "every condition off");
        assertTrue(CoreMonitorLogic.riftRinging(c, 20, 0, false, false));
        var gone = CoreMonitorLogic.Channel.NONE;
        assertFalse(CoreMonitorLogic.riftRinging(gone, 100, 1000, true, true), "a channel not seen rings nothing");
    }

    @Test
    void coreRingsBelowAlarmOrWhenBroken() {
        assertTrue(CoreMonitorLogic.coreRinging(true, true, true, 5, 10));
        assertFalse(CoreMonitorLogic.coreRinging(true, true, true, 50, 10));
        assertTrue(CoreMonitorLogic.coreRinging(true, false, true, 50, 10));
        assertTrue(CoreMonitorLogic.coreRinging(true, true, false, 50, 10));
        assertFalse(CoreMonitorLogic.coreRinging(false, false, false, 5, 10), "not loaded: no alarm");
        assertFalse(CoreMonitorLogic.coreRinging(true, true, true, -1, 10), "unlimited core");
    }

    @Test
    void comparatorReadsFillOrThePickedRiftValue() {
        assertEquals(15, CoreMonitorLogic.comparator(CoreMonitorLogic.WATCH_CORE, 0, -1, null), "unlimited core");
        assertEquals(0, CoreMonitorLogic.comparator(CoreMonitorLogic.WATCH_COMPACT, 0, 0, null));
        assertEquals(15, CoreMonitorLogic.comparator(CoreMonitorLogic.WATCH_CORE, 0, 100, null));
        var c = ch(50, 100, 1, 4, 2, true);
        assertEquals(8, CoreMonitorLogic.comparator(CoreMonitorLogic.WATCH_RIFT, CoreMonitorLogic.CMP_STORE, 0, c));
        assertEquals(1, CoreMonitorLogic.comparator(CoreMonitorLogic.WATCH_RIFT, CoreMonitorLogic.CMP_FLOW, 0, c), "1 OP/t");
        assertEquals(15, CoreMonitorLogic.comparator(CoreMonitorLogic.WATCH_RIFT, CoreMonitorLogic.CMP_FLOW, 0, ch(0, 0, 1_000_000_000L, 0, 0, true)));
        assertEquals(8, CoreMonitorLogic.comparator(CoreMonitorLogic.WATCH_RIFT, CoreMonitorLogic.CMP_MEMBERS, 0, c), "2 of 4");
        assertEquals(0, CoreMonitorLogic.comparator(CoreMonitorLogic.WATCH_RIFT, CoreMonitorLogic.CMP_STORE, 0, CoreMonitorLogic.Channel.NONE));
    }

    @Test
    void joinedListsOnlyNewMembers() {
        assertEquals(java.util.List.of(), CoreMonitorLogic.joined(null, java.util.Set.of("a", "b")), "first check after a load");
        assertEquals(java.util.List.of("c"), CoreMonitorLogic.joined(java.util.Set.of("a", "b"), new java.util.LinkedHashSet<>(java.util.List.of("a", "c"))));
        assertEquals(java.util.List.of(), CoreMonitorLogic.joined(java.util.Set.of("a", "b"), java.util.Set.of("a")), "leaving is not joining");
    }

    @Test
    void oldMeterFacesAnOpenSideThatJoinsNothing() {
        assertEquals(0, CoreMonitorLogic.pickFacing(new boolean[]{true, true, true, true}, new boolean[4]));
        assertEquals(1, CoreMonitorLogic.pickFacing(new boolean[]{false, true, true, true}, new boolean[4]));
        assertEquals(2, CoreMonitorLogic.pickFacing(new boolean[]{true, true, true, true}, new boolean[]{true, true, false, false}));
        assertEquals(1, CoreMonitorLogic.pickFacing(new boolean[4], new boolean[]{true, false, false, false}), "walled in: the first that joins nothing");
        assertEquals(0, CoreMonitorLogic.pickFacing(new boolean[4], new boolean[]{true, true, true, true}));
    }

    @Test
    void oldMeterSettingsMapToTheMonitor() {
        var r = CoreMonitorLogic.fromMeter(2, 1, 30, true, true, true, false, 5000);
        assertEquals(30, r.alarmAt());
        assertTrue(r.bell());
        assertEquals(2, r.redstone());
        assertEquals(dev.restjack.draconicascension.ui.RedstoneOutput.MONITOR.code(dev.restjack.draconicascension.ui.RedstoneOutput.ON_WHILE_ALARM), r.output());
        assertEquals(5, r.output(), "saved code of On while the alarm rings");
        assertEquals(1, r.cmp());
        assertTrue(r.onOffline());
        assertFalse(r.onSource());
        assertEquals(5000, r.flowBelow());
        assertFalse(r.onJoin(), "someone joined starts off");
        assertEquals(0, r.alerts(), "old Meters never chatted");
        var bad = CoreMonitorLogic.fromMeter(99, 9, 300, false, false, false, false, -5);
        assertEquals(0, bad.redstone());
        assertEquals(2, bad.cmp());
        assertEquals(100, bad.alarmAt());
        assertEquals(0, bad.output());
        assertEquals(0, bad.flowBelow());
    }

    @Test
    void riftWordsNameTheChannelState() {
        int r = CoreMonitorLogic.WATCH_RIFT;
        assertEquals(NO_CHANNEL, CoreMonitorLogic.word(r, false, false, false, true, true, 50, 10, 0, false, false));
        assertEquals(NO_CHANNEL, CoreMonitorLogic.word(r, true, false, false, true, true, 50, 10, 0, false, false), "channel gone");
        assertEquals(NO_ACCESS, CoreMonitorLogic.word(r, true, true, false, true, true, 50, 10, 0, false, false));
        assertEquals(ALARM, CoreMonitorLogic.word(r, true, true, true, true, true, 50, 10, 0, true, false));
        assertEquals(PAUSED, CoreMonitorLogic.word(r, true, true, true, true, true, 50, 10, 0, true, true));
        assertEquals(LOW, CoreMonitorLogic.word(r, true, true, true, true, true, 5, 10, -3, true, false));
        assertEquals(ACTIVE, CoreMonitorLogic.word(CoreMonitorLogic.WATCH_COMPACT, true, true, true, false, false, 50, 10, 0, false, false),
                "a Compact Core has no active switch or stabilizers");
        assertEquals(INACTIVE, CoreMonitorLogic.word(CoreMonitorLogic.WATCH_CORE, true, true, true, false, true, 50, 10, 0, true, false));
    }

    @Test
    void ringingSignalOnlyWhileTheAlarmRings() {
        int code = dev.restjack.draconicascension.ui.RedstoneOutput.MONITOR.code(dev.restjack.draconicascension.ui.RedstoneOutput.ON_WHILE_ALARM);
        assertEquals(15, CoreMonitorLogic.signal(code, 50, 10, 0, true, true));
        assertEquals(0, CoreMonitorLogic.signal(code, 50, 10, 0, true, false));
    }

    @Test
    void etaIsMinusOneForAReactor() {
        // #653: a reactor's numbers are saturation, generation and field input, so there is no time to full
        assertEquals(-1, CoreMonitorLogic.eta(CoreMonitorLogic.WATCH_REACTOR, false, 100, 1000, 20));
        assertEquals(-1, CoreMonitorLogic.eta(CoreMonitorLogic.WATCH_REACTOR, false, 100, 1000, -20));
        assertEquals(45.0 / 20, CoreMonitorLogic.eta(CoreMonitorLogic.WATCH_CORE, false, 100, 1000, 20), 1e-9, "900 to go at 20 a tick");
        assertEquals(5.0 / 20, CoreMonitorLogic.eta(CoreMonitorLogic.WATCH_COMPACT, false, 100, 1000, -20), 1e-9, "100 left at 20 a tick");
        assertEquals(-1, CoreMonitorLogic.eta(CoreMonitorLogic.WATCH_CORE, false, 100, 1000, 0), "not changing");
        assertEquals(-1, CoreMonitorLogic.eta(CoreMonitorLogic.WATCH_CORE, true, 100, 1000, 20), "unlimited");
    }

    @Test
    void riftClearNeedsTheMargin() {
        // #650: store alarm 20%, flow alarm 1000 OP/t
        var low = CoreMonitorLogic.RiftAlarm.LOW;
        var flow = CoreMonitorLogic.RiftAlarm.FLOW;
        assertFalse(CoreMonitorLogic.riftClear(low, ch(21, 100, 0, 1, 1, true), 20, 0, false, false));
        assertTrue(CoreMonitorLogic.riftClear(low, ch(22, 100, 0, 1, 1, true), 20, 0, false, false));
        assertFalse(CoreMonitorLogic.riftClear(flow, ch(0, 100, 1010, 1, 1, true), 20, 1000, false, false));
        assertTrue(CoreMonitorLogic.riftClear(flow, ch(0, 100, 1020, 1, 1, true), 20, 1000, false, false));
        assertTrue(CoreMonitorLogic.riftClear(flow, ch(0, 100, 0, 1, 1, true), 20, 0, false, false), "off is clear");
        assertFalse(CoreMonitorLogic.riftClear(low, CoreMonitorLogic.Channel.NONE, 20, 0, false, false), "not seen: nothing known");
        assertTrue(CoreMonitorLogic.riftClear(CoreMonitorLogic.RiftAlarm.OFFLINE, ch(0, 100, 0, 2, 2, true), 20, 0, true, false));
    }

    @Test
    void lowCardSaysHowFarBackUnderADay() {
        // #656: the minute samples start over on a chunk unload or restart, so "Low 24 h" would claim a full day
        assertFalse(CoreMonitorLogic.partialDay(0), "none yet: the card shows -");
        assertTrue(CoreMonitorLogic.partialDay(1));
        assertTrue(CoreMonitorLogic.partialDay(1439));
        assertFalse(CoreMonitorLogic.partialDay(1440), "a full day: Low 24 h");
    }
}

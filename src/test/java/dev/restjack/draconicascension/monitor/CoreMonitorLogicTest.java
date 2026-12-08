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
}

package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static dev.restjack.draconicascension.ui.RedstoneOutput.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * #123 (#98's output half): the shared redstone output. Off is always code 0, the Core Monitor's saved ints keep their
 * meaning (0 Off, 1 Fill level, 2 On below alarm, 3 On while full, 4 On while draining), broken saves load as Off, the
 * levels round like before, and every word and info line is in the lang file.
 */
class RedstoneOutputTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");

    @Test
    void monitorKeepsItsSavedInts() {
        assertEquals(List.of(OFF, FILL_LEVEL, ON_BELOW_ALARM, ON_WHILE_FULL, ON_WHILE_DRAINING, ON_WHILE_ALARM), MONITOR.options()); // #107 added 5
        for (int i = 0; i < MONITOR.size(); i++) assertEquals(i, MONITOR.code(MONITOR.option(i)));
    }

    @Test
    void brokenSavesLoadAsOff() {
        assertEquals(OFF, MONITOR.option(-1));
        assertEquals(OFF, MONITOR.option(6));
        assertEquals(OFF, MONITOR.option(127));
        assertTrue(MONITOR.isOff(99));
        assertFalse(MONITOR.isOff(1));
    }

    @Test
    void stepWrapsBothWays() {
        assertEquals(1, MONITOR.step(0, 1));
        assertEquals(0, MONITOR.step(5, 1));
        assertEquals(5, MONITOR.step(0, -1));
    }

    @Test
    void offComesFirstAndNoOptionTwice() {
        assertThrows(IllegalArgumentException.class, () -> new RedstoneOutput(FILL_LEVEL, OFF));
        assertThrows(IllegalArgumentException.class, () -> new RedstoneOutput(OFF, FILL_LEVEL, FILL_LEVEL));
        Option warnings = own("on_warnings", "x.on_warnings", null, false);
        RedstoneOutput block = new RedstoneOutput(OFF, warnings);
        assertEquals(1, block.code(warnings));
        assertEquals(-1, block.code(FILL_LEVEL));
    }

    @Test
    void levelsRoundLikeTheMonitorDid() {
        for (int pct = 0; pct <= 100; pct++) assertEquals((int) Math.round(pct * 15 / 100D), level(pct / 100D), "pct " + pct);
        assertEquals(0, level(-0.5));
        assertEquals(15, level(2));
        assertEquals(0, level(Double.NaN));
        assertEquals(15, on(true));
        assertEquals(0, on(false));
    }

    @Test
    void wordsAreInTheLangFile() throws IOException {
        String lang = Files.readString(LANG);
        for (String k : List.of(LABEL, LINE, NOW, RedstoneOutputPicker.PICK, "ui.draconicascension.redstone_output.picked")) assertTrue(lang.contains("\"" + k + "\""), k);
        for (Option o : MONITOR.options()) {
            assertTrue(lang.contains("\"" + o.key() + "\""), o.key());
            assertTrue(lang.contains("\"" + o.info() + "\""), o.info());
        }
    }
}

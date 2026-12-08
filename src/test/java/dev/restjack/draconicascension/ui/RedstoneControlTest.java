package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.compactcore.CompactCoreLogic;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.riftmagnet.MagnetLogic;
import dev.restjack.draconicascension.solar.SolarLogic;
import dev.restjack.draconicascension.ward.WardLogic;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

import static dev.restjack.draconicascension.ui.RedstoneControl.Mode.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * #98: one redstone control on every block. Saved ints keep their meaning on each block (old Ignore / Signal / No
 * signal load as Always on / With signal / Without signal), Always off is a new int, broken values load as Always on,
 * the cycle goes in the shared order, and the words and icons exist.
 */
class RedstoneControlTest {
    private static final RedstoneControl S = RedstoneControl.STANDARD, C = RedstoneControl.CONDUCTOR;
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path GUI = Path.of("src/main/resources/assets/draconicascension/textures/gui");

    /** How the blocks ran before #98 (copied from the old code): 0 ignore, 1 only with a signal, 2 only without. */
    private static boolean oldRuns(int mode, boolean signal) {
        return switch (mode) {
            case 1 -> signal;
            case 2 -> !signal;
            default -> true;
        };
    }

    /**
     * One block: its old saved ints mean the same mode now and run the same, its own run check follows the shared
     * table, and the new Always off (3) never runs.
     */
    private static void oldModesKeepTheirMeaning(String block, int ignore, int signal, int noSignal, BiPredicate<Integer, Boolean> runs) {
        assertEquals(ALWAYS_ON, S.mode(S.load(ignore)), block);
        assertEquals(WITH_SIGNAL, S.mode(S.load(signal)), block);
        assertEquals(WITHOUT_SIGNAL, S.mode(S.load(noSignal)), block);
        for (int old : new int[]{ignore, signal, noSignal}) {
            assertEquals(old, S.load(old), block + ": a saved int never changes");
            for (boolean sig : new boolean[]{false, true}) {
                assertEquals(oldRuns(old, sig), runs.test(old, sig), block + " " + old + " signal " + sig);
                assertEquals(oldRuns(old, sig), S.runs(old, sig), block + " shared " + old + " signal " + sig);
            }
        }
        int off = S.code(ALWAYS_OFF);
        assertEquals(3, off);
        assertFalse(runs.test(off, false) || runs.test(off, true), block + ": Always off never runs");
    }

    @Test
    void fieldCrystal() {
        oldModesKeepTheirMeaning("Field Crystal", FieldLogic.RS_IGNORE, FieldLogic.RS_NEED_SIGNAL, FieldLogic.RS_NEED_NO_SIGNAL, FieldLogic::redstoneAllows);
        assertEquals(FieldLogic.RS_ALWAYS_OFF, S.code(ALWAYS_OFF));
    }

    @Test
    void wardCrystal() {
        oldModesKeepTheirMeaning("Ward Crystal", WardLogic.RS_IGNORE, WardLogic.RS_NEED_SIGNAL, WardLogic.RS_NEED_NO_SIGNAL, WardLogic::redstoneAllows);
        assertEquals(WardLogic.RS_ALWAYS_OFF, S.code(ALWAYS_OFF));
    }

    @Test
    void riftCrystalAndDevices() {
        oldModesKeepTheirMeaning("Rift Crystal", RiftLogic.RS_IGNORE, RiftLogic.RS_HIGH, RiftLogic.RS_LOW, RiftLogic::redstoneAllows);
        assertEquals(RiftLogic.RS_ALWAYS_OFF, S.code(ALWAYS_OFF));
    }

    @Test
    void compactCore() {
        oldModesKeepTheirMeaning("Compact Core", CompactCoreLogic.RS_IGNORE, CompactCoreLogic.RS_HIGH, CompactCoreLogic.RS_LOW, CompactCoreLogic::outputAllowed);
        assertEquals(CompactCoreLogic.RS_ALWAYS_OFF, S.code(ALWAYS_OFF));
    }

    @Test
    void riftMagnet() {
        oldModesKeepTheirMeaning("Rift Magnet", MagnetLogic.RS_IGNORE, MagnetLogic.RS_HIGH, MagnetLogic.RS_LOW, MagnetLogic::redstoneAllows);
        assertEquals(MagnetLogic.RS_ALWAYS_OFF, S.code(ALWAYS_OFF));
    }

    @Test
    void solarCrystal() {
        // Solar: "Run when powered" (1) and "Stop when powered" (2); the tile now asks the shared table
        oldModesKeepTheirMeaning("Solar Crystal", SolarLogic.RS_IGNORE, SolarLogic.RS_HIGH, SolarLogic.RS_LOW, S::runs);
        assertEquals(SolarLogic.RS_ALWAYS_OFF, S.code(ALWAYS_OFF));
    }

    @Test
    void generatorAndGrinderUseBrandonsCoreOrder() {
        // Brandon's Core RSMode: 0 always active, 1 active high, 2 active low, 3 never active (GameTest checks canRun)
        assertEquals(List.of(ALWAYS_ON, WITH_SIGNAL, WITHOUT_SIGNAL, ALWAYS_OFF), List.of(S.mode(0), S.mode(1), S.mode(2), S.mode(3)));
    }

    @Test
    void fusionConductorKeepsPulseAtThree() {
        // before #98: 0 ignore, 1 run while powered, 2 run while not powered, 3 one craft per pulse
        assertEquals(List.of(ALWAYS_ON, WITH_SIGNAL, WITHOUT_SIGNAL, PULSE), List.of(C.mode(0), C.mode(1), C.mode(2), C.mode(3)));
        assertEquals(4, C.code(ALWAYS_OFF), "Always off is the Conductor's new 4");
        assertEquals(3, C.load(3), "the old Pulse int is not renumbered");
        assertFalse(C.runs(3, true), "Pulse: the block counts pulses itself");
        assertFalse(S.has(PULSE), "only blocks that run one job at a time offer Pulse");
        assertTrue(C.has(PULSE));
    }

    @Test
    void brokenValuesLoadAsAlwaysOn() {
        for (int bad : new int[]{-1, 4, 99, Integer.MIN_VALUE}) {
            assertEquals(0, S.load(bad));
            assertEquals(ALWAYS_ON, S.mode(bad));
        }
        assertEquals(0, C.load(5));
        assertEquals(4, C.load(4));
    }

    @Test
    void cycleGoesInTheSharedOrder() {
        // click = next, right-click = back, wrapping
        assertEquals(List.of(1, 2, 3, 0), List.of(S.step(0, 1), S.step(1, 1), S.step(2, 1), S.step(3, 1)));
        assertEquals(List.of(3, 0, 1, 2), List.of(S.step(0, -1), S.step(1, -1), S.step(2, -1), S.step(3, -1)));
        // Conductor: Always on, With, Without, Always off (4), Pulse (3)
        List<RedstoneControl.Mode> seen = new ArrayList<>();
        int code = 0;
        for (int i = 0; i < 5; i++) {
            seen.add(C.mode(code));
            code = C.step(code, 1);
        }
        assertEquals(List.of(ALWAYS_ON, WITH_SIGNAL, WITHOUT_SIGNAL, ALWAYS_OFF, PULSE), seen);
        assertEquals(0, code, "five clicks come back to Always on");
        assertEquals(3, C.step(0, -1), "right-click from Always on goes back to Pulse");
    }

    @Test
    void runsTable() {
        for (boolean sig : new boolean[]{false, true}) {
            assertTrue(RedstoneControl.runs(ALWAYS_ON, sig));
            assertFalse(RedstoneControl.runs(ALWAYS_OFF, sig));
            assertFalse(RedstoneControl.runs(PULSE, sig));
        }
        assertTrue(RedstoneControl.runs(WITH_SIGNAL, true) && !RedstoneControl.runs(WITH_SIGNAL, false));
        assertTrue(RedstoneControl.runs(WITHOUT_SIGNAL, false) && !RedstoneControl.runs(WITHOUT_SIGNAL, true));
    }

    @Test
    void badTablesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new RedstoneControl(WITH_SIGNAL, ALWAYS_ON));
        assertThrows(IllegalArgumentException.class, () -> new RedstoneControl(ALWAYS_ON, ALWAYS_ON));
        assertThrows(IllegalArgumentException.class, () -> new RedstoneControl());
        RedstoneControl.Extra a = new RedstoneControl.Extra("a", "k.a", null);
        assertThrows(IllegalArgumentException.class, () -> RedstoneControl.withOwn(PULSE, a), "code 0: Always on or the block's own");
        assertThrows(IllegalArgumentException.class, () -> RedstoneControl.withOwn(a, new RedstoneControl.Extra("a", "k.b", null)));
    }

    /** #122: a block adds its own modes; shared and own mix, saved ints keep their place, the cycle is predictable. */
    @Test
    void blocksAddTheirOwnModes() {
        RedstoneControl.Extra off = new RedstoneControl.Extra("off", "k.off", "k.off.info"),
                strength = new RedstoneControl.Extra("strength", "k.strength", null);
        RedstoneControl c = RedstoneControl.withOwn(off, PULSE, strength, WITH_SIGNAL);
        assertEquals(4, c.size());
        assertEquals(off, c.choice(0));
        assertNull(c.mode(0), "an own mode is not a shared Mode");
        assertEquals(PULSE, c.mode(1));
        assertEquals(2, c.code(strength));
        assertEquals(-1, c.code(ALWAYS_OFF));
        // shown: the default first, then shared in the shared order, then the block's own
        assertEquals(List.of(off, WITH_SIGNAL, PULSE, strength), c.choices());
        assertEquals(List.of(WITH_SIGNAL, PULSE), c.modes());
        assertEquals(3, c.step(0, 1));
        assertEquals(2, c.step(0, -1));
        assertFalse(c.runs(0, true) || c.runs(2, true), "the block acts on its own modes itself");
        assertTrue(c.runs(3, true));
        assertEquals(0, c.load(7));
        assertNull(strength.sprite());
        // the old tables did not change
        assertEquals(List.of(ALWAYS_ON, WITH_SIGNAL, WITHOUT_SIGNAL, ALWAYS_OFF), S.modes());
        assertTrue(S.isDefault(0) && !S.isDefault(1));
    }

    @Test
    void wordsMatchTheStyleGuide() throws IOException {
        String lang = Files.readString(LANG);
        String[][] words = {{"always_on", "Always on"}, {"with_signal", "With signal"}, {"without_signal", "Without signal"},
                {"always_off", "Always off"}, {"pulse", "Pulse"}};
        for (String[] w : words) assertTrue(lang.contains("\"" + RedstoneControl.WORD_PREFIX + w[0] + "\": \"" + w[1] + "\""), w[1]);
        for (RedstoneControl.Mode m : RedstoneControl.Mode.values()) assertTrue(lang.contains("\"" + m.key() + "\""), m.key());
        assertTrue(lang.contains("\"" + RedstoneControl.LABEL + "\": \"Redstone\""));
        assertTrue(lang.contains("\"" + RedstoneControl.LINE + "\": \"Redstone: %s\""));
        assertTrue(lang.contains("\"" + RedstoneControl.PULSE_INFO + "\""));
    }

    @Test
    void everyModeHasItsIcon() {
        for (RedstoneControl.Mode m : RedstoneControl.Mode.values())
            assertTrue(Files.exists(GUI.resolve(m.sprite() + ".png")), m.sprite());
    }
}

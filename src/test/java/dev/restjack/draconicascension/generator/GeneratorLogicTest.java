package dev.restjack.draconicascension.generator;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.generator.GeneratorLogic.*;
import static org.junit.jupiter.api.Assertions.*;

/** Compact Generator maths: output per mode, fuel value, fluid value, throttle. Numbers from the design table. */
class GeneratorLogicTest {
    private static final Tuning T = Tuning.DEFAULT;

    @Test
    void normalOutputPerTier() {
        assertEquals(512, modeOutput(T, DRAKE, NORMAL));
        assertEquals(2_048, modeOutput(T, WYVERN, NORMAL));
        assertEquals(8_192, modeOutput(T, DRACONIC, NORMAL));
        assertEquals(32_768, modeOutput(T, CHAOTIC, NORMAL));
    }

    @Test
    void outputPerMode() {
        assertEquals(128, modeOutput(T, DRAKE, ECO_PLUS));
        assertEquals(256, modeOutput(T, DRAKE, ECO));
        assertEquals(768, modeOutput(T, DRAKE, PERFORMANCE));
        assertEquals(1_024, modeOutput(T, DRAKE, PERFORMANCE_PLUS));
        assertEquals(65_536, modeOutput(T, CHAOTIC, PERFORMANCE_PLUS), "Chaotic Performance Plus");
        assertEquals(65_536, maxExtract(T, CHAOTIC), "push limit = the highest mode");
        assertEquals(1_024, modeOutput(T, DRAKE, 99), "a bad mode index is clamped to the last mode, never throws");
    }

    @Test
    void fuelValuePerItem() {
        long coal = 1_600;
        assertEquals(80_000, opPerFuel(T, DRAKE, NORMAL, coal));
        assertEquals(96_000, opPerFuel(T, WYVERN, NORMAL, coal));
        assertEquals(112_000, opPerFuel(T, DRACONIC, NORMAL, coal));
        assertEquals(128_000, opPerFuel(T, CHAOTIC, NORMAL, coal));
        assertEquals(160_000, opPerFuel(T, DRAKE, ECO_PLUS, coal), "Eco Plus doubles the fuel value");
        assertEquals(40_000, opPerFuel(T, DRAKE, PERFORMANCE_PLUS, coal), "Performance Plus halves it");
        assertEquals(75.0, opPerBurnTick(T, DRAKE, ECO), 1e-9);
        assertEquals(37.5, opPerBurnTick(T, DRAKE, PERFORMANCE), 1e-9);
    }

    @Test
    void drakeBurnsACoalAboutEvery8Seconds() {
        double burnPerTick = modeOutput(T, DRAKE, NORMAL) / opPerBurnTick(T, DRAKE, NORMAL);
        assertEquals(7.8, 1_600 / burnPerTick / 20, 0.05);
    }

    @Test
    void fluidValue() {
        assertEquals(20, fluidBurnPerMb(null, 20_000), "lava from its bucket: 20,000 / 1000");
        assertEquals(35, fluidBurnPerMb(35, 20_000), "the data map wins over the bucket");
        assertEquals(0, fluidBurnPerMb(null, 0), "water: no value");
        assertEquals(0, fluidBurnPerMb(-4, 0));
        assertEquals(1_400, opPerMb(T, DRACONIC, NORMAL, 20), 1e-9);
        assertEquals(1_600, opPerMb(T, CHAOTIC, NORMAL, 20), 1e-9);
        assertEquals(1_400_000, opPerFuel(T, DRACONIC, NORMAL, 20_000), "one lava bucket in a Draconic");
        assertEquals(3, mbFor(41, 20), "rounded up");
        assertEquals(0, mbFor(10, 0));
    }

    @Test
    void lavaUse() {
        // Chaotic Normal: about 25 buckets a minute; Performance Plus about 98.
        double normal = modeOutput(T, CHAOTIC, NORMAL) / opPerMb(T, CHAOTIC, NORMAL, 20) * 20 * 60 / 1000;
        double plus = modeOutput(T, CHAOTIC, PERFORMANCE_PLUS) / opPerMb(T, CHAOTIC, PERFORMANCE_PLUS, 20) * 20 * 60 / 1000;
        assertEquals(24.6, normal, 0.1);
        assertEquals(98.3, plus, 0.1);
    }

    @Test
    void throttleLikeDraconic() {
        assertEquals(1.0, throttle(0, 1000), 1e-9);
        assertEquals(1.0, throttle(750, 1000), 1e-9, "full rate up to 75%");
        assertEquals(0.4, throttle(900, 1000), 1e-9);
        assertEquals(0.0, throttle(1000, 1000), 1e-9);
        assertEquals(0.0, production(T, DRAKE, NORMAL, 1000, 1000), 1e-9, "full: nothing burns");
        assertEquals(512.0, production(T, DRAKE, NORMAL, 0, 1000), 1e-9);
        assertEquals(1.0, production(T, DRAKE, NORMAL, 999_999, 1_000_000), 1e-9, "nearly full: at least 1 OP");
    }

    @Test
    void fuelLeftAndComparator() {
        assertEquals(78, secondsLeft(T, DRAKE, NORMAL, 16_000), "10 coal");
        assertEquals(0, comparator(0, 100));
        assertEquals(1, comparator(1, 1_000_000));
        assertEquals(15, comparator(100, 100));
    }

    /** #117: Out sides, one bit per side; all six on by default (old generators pushed into every side). */
    @Test
    void outSides() {
        assertEquals(0x3F, ALL_FACES);
        for (int f = 0; f < 6; f++) assertTrue(faceOn(ALL_FACES, f), "side " + f + " starts Out");
        int m = toggleFace(ALL_FACES, 2);
        assertFalse(faceOn(m, 2), "north switched Off");
        assertTrue(faceOn(m, 3), "the others stay Out");
        assertEquals(ALL_FACES, toggleFace(m, 2), "switching back");
        assertEquals(m, toggleFace(m, 9), "a bad side index changes nothing");
        assertEquals(m, toggleFace(m, -1));
        assertFalse(faceOn(ALL_FACES, 6));
        assertEquals(0x05, loadFaces(0xC5), "only the six side bits load");
        assertEquals(ALL_FACES, loadFaces(-1), "a saved byte of -1 (all bits) loads as all six");
    }

    /** #212: the screen's state line says why it is idle. */
    @Test
    void stateKeySaysWhyItIsIdle() {
        assertEquals("running", stateKey(true, 100, 0, 1000, 0, false));
        assertEquals("off", stateKey(false, 3070, 0, 1000, 500, false), "#488: the control's word wins over a synced rate");
        assertEquals("off", stateKey(false, 0, 0, 1000, 500, false));
        assertEquals("idle.full", stateKey(true, 0, 1000, 1000, 500, false));
        assertEquals("idle.fuel", stateKey(true, 0, 10, 1000, 0, false));
        assertEquals("idle", stateKey(true, 0, 10, 1000, 0, true), "the Creative generator needs no fuel");
        assertEquals("idle", stateKey(true, 0, 10, 1000, 200, false));
    }
}

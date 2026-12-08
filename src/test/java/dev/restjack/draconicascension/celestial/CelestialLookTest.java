package dev.restjack.draconicascension.celestial;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #72: the pendant's spin by block state, and the client look switch's default. */
class CelestialLookTest {

    @Test
    void idleTurnsSlowly() {
        assertEquals(CelestialLook.IDLE, CelestialLook.degreesPerTick(false, false, false, CelestialLogic.NORMAL_RATE));
        assertTrue(CelestialLook.IDLE > 0 && CelestialLook.IDLE < CelestialLook.FAST);
    }

    @Test
    void skipTurnsFastAndBeatsEverything() {
        assertEquals(CelestialLook.FAST, CelestialLook.degreesPerTick(true, false, false, CelestialLogic.NORMAL_RATE));
        assertEquals(CelestialLook.FAST, CelestialLook.degreesPerTick(true, true, true, 0));
    }

    @Test
    void weatherLockHoldsItStill() {
        assertEquals(0F, CelestialLook.degreesPerTick(false, true, false, CelestialLogic.NORMAL_RATE));
        assertEquals(0F, CelestialLook.degreesPerTick(false, true, true, 6), "the lock wins over the time speed");
    }

    @Test
    void timeSpeedFollowsTheDaySpeed() {
        assertEquals(0F, CelestialLook.degreesPerTick(false, false, true, 0), "day stopped: still");
        assertEquals(CelestialLook.IDLE / 2, CelestialLook.degreesPerTick(false, false, true, 2), 1e-6);
        assertEquals(CelestialLook.IDLE, CelestialLook.degreesPerTick(false, false, true, CelestialLogic.NORMAL_RATE), 1e-6);
        assertEquals(CelestialLook.FAST, CelestialLook.degreesPerTick(false, false, true, 6), 1e-6, "8x is as fast as a skip, no faster");
        // out-of-range saved speeds clamp instead of throwing
        assertEquals(0F, CelestialLook.degreesPerTick(false, false, true, -3));
        assertEquals(CelestialLook.FAST, CelestialLook.degreesPerTick(false, false, true, 99));
        // speed set but not holding (no power, held by another block): idle
        assertEquals(CelestialLook.IDLE, CelestialLook.degreesPerTick(false, false, false, 6));
    }

    @Test
    void easingMovesTowardTheTargetWithoutOvershoot() {
        assertEquals(1.5F, CelestialLook.ease(1.5F, 12F, 0F));
        float one = CelestialLook.ease(1.5F, 12F, 1F);
        assertTrue(one > 1.5F && one < 12F);
        assertEquals(12F, CelestialLook.ease(1.5F, 12F, 20F), 1e-6, "a long frame lands on the target");
        float down = CelestialLook.ease(12F, 0F, 5F);
        assertTrue(down > 0F && down < 12F);
    }

    @Test
    void defaultLookIsThePendant() {
        assertEquals(CelestialLook.Look.PENDANT, CelestialLook.DEFAULT);
    }

    /**
     * NeoForge's config classes are not on the unit-test classpath, so this reads the source: the switch is defined with
     * {@link CelestialLook#DEFAULT}, and every fallback (file not loaded, read error) gives the default too.
     */
    @Test
    void configSwitchDefaultsToThePendant() throws IOException {
        String src = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/LookConfig.java"));
        assertTrue(src.contains("ConfigBuilders.CLIENT"), "the look is a client setting");
        assertTrue(src.contains(".push(\"celestialManipulator\")"), "section named after the block");
        assertTrue(src.contains(".defineEnum(\"look\", CelestialLook.DEFAULT)"), "the switch's default is CelestialLook.DEFAULT");
        String get = src.substring(src.indexOf("public static CelestialLook.Look celestial()"));
        get = get.substring(0, get.indexOf("\n    }\n"));
        assertEquals(2, get.split("CelestialLook\\.DEFAULT", -1).length - 1, "not loaded and read errors fall back to the default");
        String files = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/ConfigFiles.java"));
        assertTrue(files.matches("(?s).*ModConfigSpec CLIENT = build\\([^;]*LookConfig\\.class.*"), "LookConfig is in the client file");
    }

    @Test
    void lookNamesAreSaved() {
        // the config saves the enum by name: never rename
        assertEquals("PENDANT", CelestialLook.Look.PENDANT.name());
        assertEquals("CLASSIC", CelestialLook.Look.CLASSIC.name());
    }
}

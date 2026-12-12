package dev.restjack.draconicascension.showcase;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #409: the picture names {@code /da devshot} takes (tools/capture_de_screens.py sends look-shot names). */
class ShotNameTest {
    @Test
    void captureNamesAreTaken() {
        for (String ok : new String[]{"dark-pixel-gui2-de_generator", "light-pixel-gui3-de_reactor", "a", "0_x-1"})
            assertTrue(ShotName.valid(ok), ok);
    }

    @Test
    void pathsAndOddNamesAreNot() {
        for (String bad : new String[]{null, "", "..", ".x", "-x", "a/b", "a\\b", "A", "a.png", "a b", "x".repeat(101)})
            assertFalse(ShotName.valid(bad), String.valueOf(bad));
    }
}

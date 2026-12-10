package dev.restjack.draconicascension.export;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ExportWindowTest {
    private static final Set<String> SCREEN = Set.of("screen-export.request");
    private static final Set<String> SHAPE = Set.of("shape-export.request");

    @Test
    void hiddenNeedsTheFlagAndARequest() {
        assertTrue(ExportWindow.hidden("1", SCREEN::contains));
        assertTrue(ExportWindow.hidden("true", SHAPE::contains));
        assertTrue(ExportWindow.hidden(" TRUE ", SCREEN::contains));
    }

    @Test
    void noFlagMeansTheVisibleRun() {
        assertFalse(ExportWindow.hidden(null, SCREEN::contains));
        assertFalse(ExportWindow.hidden("", SCREEN::contains));
        assertFalse(ExportWindow.hidden("0", SCREEN::contains));
        assertFalse(ExportWindow.hidden("false", SCREEN::contains));
        assertFalse(ExportWindow.hidden("yes please", SCREEN::contains));
    }

    @Test
    void noRequestMeansNormalPlayEvenWithTheFlag() {
        assertFalse(ExportWindow.hidden("1", name -> false));
        assertFalse(ExportWindow.hidden("1", Set.of("options.txt", "screen-export")::contains));
    }

    @Test
    void hangIsExportOnly() {
        assertEquals("DA_EXPORT_HANG", ExportWindow.HANG_ENV);
        assertTrue(ExportWindow.hang("1", SCREEN::contains));
        assertTrue(ExportWindow.hang("true", SCREEN::contains));
        assertFalse(ExportWindow.hang(null, SCREEN::contains), "no flag: the export runs");
        assertFalse(ExportWindow.hang("0", SCREEN::contains));
        assertFalse(ExportWindow.hang("1", name -> false), "no request file: normal play never hangs");
    }

    @Test
    void captureSizeIsFixed() {
        assertEquals(1280, ExportWindow.WIDTH);
        assertEquals(720, ExportWindow.HEIGHT);
        assertFalse(ExportWindow.needsPin(1280, 720));
        assertTrue(ExportWindow.needsPin(1264, 681), "window clamped by a small screen");
        assertTrue(ExportWindow.needsPin(854, 480), "start size");
        assertTrue(ExportWindow.needsPin(1, 1), "GLFW gives at least 1x1");
        assertTrue(ExportWindow.needsPin(1920, 1080));
    }
}

package dev.restjack.draconicascension.export;

import dev.restjack.draconicascension.export.ExportCrop.Box;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #282: the export picture holds the block window, its side tab and any open Settings / Info window. */
class ExportCropTest {
    private static final Box ROOT = new Box(400, 200, 640, 400);

    @Test
    void blockWindowAloneIsUnchanged() {
        assertEquals(ROOT, ExportCrop.area(ROOT, List.of(), List.of()));
        assertArrayEquals(new int[]{792, 392, 1288, 808}, ExportCrop.pixels(ROOT, 4, 2, 10_000, 10_000));
    }

    @Test
    void sideTabWidensOnlyTheRight() {
        Box tab = new Box(640, 210, 662, 260);
        assertEquals(new Box(400, 200, 662, 400), ExportCrop.area(ROOT, List.of(tab), List.of()));
        // a child far past the right edge (more than a tab) is not a tab
        assertEquals(ROOT, ExportCrop.area(ROOT, List.of(new Box(0, 0, 700, 720)), List.of()));
    }

    @Test
    void infoWindowTallerThanTheBlockWindowIsKept() {
        // rift_nexus_info: the Info window grows past the block window, above and below
        Box info = new Box(390, 150, 650, 470);
        Box area = ExportCrop.area(ROOT, List.of(info), List.of(info));
        assertEquals(new Box(390, 150, 650, 470), area);
        assertArrayEquals(new int[]{772, 292, 1308, 948}, ExportCrop.pixels(area, 4, 2, 10_000, 10_000));
    }

    @Test
    void windowInsideTheBlockWindowChangesNothing() {
        Box settings = new Box(450, 250, 590, 350);
        assertEquals(ROOT, ExportCrop.area(ROOT, List.of(settings), List.of(settings)));
    }

    @Test
    void unionKeepsTabAndWindow() {
        Box tab = new Box(640, 210, 662, 260);
        Box info = new Box(420, 120, 620, 380);
        assertEquals(new Box(400, 120, 662, 400), ExportCrop.area(ROOT, List.of(tab, info), List.of(info)));
    }

    @Test
    void sidesPopupWiderThanTheWindowIsKept() {
        // #439: repair_station_sides: the Sides popup sticks out of the block window on the left and right
        Box sides = new Box(350, 230, 690, 380);
        assertEquals(new Box(350, 200, 690, 400), ExportCrop.area(ROOT, List.of(sides), List.of(sides)));
    }

    @Test
    void cropStaysInsideTheFrame() {
        Box big = new Box(-10, -5, 700, 400);
        assertArrayEquals(new int[]{0, 0, 1280, 720}, ExportCrop.pixels(big, 4, 2, 1280, 720));
        assertArrayEquals(new int[]{0, 0, 1280, 720}, ExportCrop.pixels(new Box(2, 2, 638, 358), 4, 2, 1280, 720));
    }

    @Test
    void scaleThreeRounds() {
        assertArrayEquals(new int[]{11, 14, 34, 41}, ExportCrop.pixels(new Box(7.6, 8.7, 7.3, 9.8), 4, 3, 1280, 720));
    }

    // #409: a full-screen root (Draconic's item config screen) is cropped to what its children cover

    private static final Box SCREEN = new Box(0, 0, 640, 360);

    @Test
    void ordinaryRootIsTheWindow() {
        assertEquals(ROOT, ExportCrop.window(ROOT, List.of(new Box(10, 10, 20, 20)), 640, 360));
    }

    @Test
    void fullScreenRootTakesItsChildren() {
        Box main = new Box(211, 60, 429, 300), curios = new Box(180, 60, 209, 140);
        assertEquals(new Box(180, 60, 429, 300), ExportCrop.window(SCREEN, List.of(main, curios), 640, 360));
    }

    @Test
    void fullScreenRootSkipsEmptyAndFullScreenChildren() {
        Box main = new Box(211, 60, 429, 300);
        List<Box> shown = List.of(main, new Box(0, 0, 640, 360), new Box(5, 5, 5, 30), new Box(-2, -2, 700, 400));
        assertEquals(main, ExportCrop.window(SCREEN, shown, 640, 360));
    }

    @Test
    void fullScreenRootWithNothingElseStays() {
        assertEquals(SCREEN, ExportCrop.window(SCREEN, List.of(), 640, 360));
        assertEquals(SCREEN, ExportCrop.window(SCREEN, List.of(new Box(0, 0, 640, 360)), 640, 360));
    }

    @Test
    void fillsNeedsEveryEdge() {
        assertTrue(ExportCrop.fills(SCREEN, 640, 360));
        assertFalse(ExportCrop.fills(new Box(0, 0, 640, 359), 640, 360));
        assertFalse(ExportCrop.fills(new Box(1, 0, 640, 360), 640, 360));
    }
}

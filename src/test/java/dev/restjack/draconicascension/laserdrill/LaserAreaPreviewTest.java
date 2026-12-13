package dev.restjack.draconicascension.laserdrill;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #469: the Restore area outline's box (first corner + aim, clamping, too big, the running job). */
class LaserAreaPreviewTest {
    private static final String OW = "minecraft:overworld";

    private static LaserRestore.Corner c(int x, int y, int z) {
        return new LaserRestore.Corner(x, y, z);
    }

    @Test
    void cornerAndAimMakeTheBoxEitherWay() {
        LaserAreaPreview.Box b = LaserAreaPreview.preview(c(10, 70, -5), c(2, 60, 3), 64);
        assertEquals(new LaserAreaPreview.Box(2, 60, -5, 10, 70, 3, false), b);
        assertEquals(b, LaserAreaPreview.preview(c(2, 60, 3), c(10, 70, -5), 64), "the same box from either corner");
        assertEquals(9, b.side());
    }

    @Test
    void noAimShowsJustTheCorner() {
        assertEquals(new LaserAreaPreview.Box(1, 2, 3, 1, 2, 3, false), LaserAreaPreview.preview(c(1, 2, 3), null, 64));
    }

    @Test
    void exactlyTheMaxSideFits() {
        LaserAreaPreview.Box b = LaserAreaPreview.preview(c(0, 0, 0), c(63, 5, -63), 64);
        assertFalse(b.tooBig());
        assertEquals(64, b.side());
        assertTrue(LaserRestore.fits(c(0, 0, 0), c(63, 5, -63), 64), "agrees with the server's check");
    }

    @Test
    void tooBigIsCutTowardsTheAimAndRed() {
        LaserAreaPreview.Box b = LaserAreaPreview.preview(c(0, 64, 0), c(100, 10, -200), 64);
        assertTrue(b.tooBig());
        assertFalse(LaserRestore.fits(c(0, 64, 0), c(100, 10, -200), 64), "the server refuses the same corners");
        assertEquals(new LaserAreaPreview.Box(0, 10, -63, 63, 64, 0, true), b, "x and z cut to 64, height left alone");
        assertEquals(64, b.side());
        // one side too wide: only that one is cut
        LaserAreaPreview.Box one = LaserAreaPreview.preview(c(5, 0, 5), c(5, 0, 80), 16);
        assertEquals(new LaserAreaPreview.Box(5, 0, 5, 5, 0, 20, true), one);
        // a limit below 1 counts as 1, as on the server
        assertEquals(new LaserAreaPreview.Box(5, 0, 5, 5, 3, 5, true), LaserAreaPreview.preview(c(5, 0, 5), c(9, 3, 9), 0));
    }

    @Test
    void clampKeepsShortSpans() {
        assertEquals(7, LaserAreaPreview.clamp(3, 7, 64));
        assertEquals(3 + 63, LaserAreaPreview.clamp(3, 500, 64));
        assertEquals(3 - 63, LaserAreaPreview.clamp(3, -500, 64));
    }

    @Test
    void whatTheDrillShows() {
        LaserRestore.Area first = LaserRestore.Area.marked(OW, c(0, 64, 0));
        LaserRestore.Area job = LaserRestore.Area.start(OW, c(0, 64, 0), c(20, 60, 30), 7);
        assertNull(LaserAreaPreview.shown(null, true, OW, c(1, 1, 1), 64), "no corner: nothing");
        assertNull(LaserAreaPreview.shown(first, false, OW, c(5, 64, 5), 64), "Area off: no preview");
        assertNull(LaserAreaPreview.shown(first, true, "minecraft:the_nether", c(5, 64, 5), 64), "another dimension: nothing");
        assertEquals(new LaserAreaPreview.Box(0, 64, 0, 5, 64, 5, false), LaserAreaPreview.shown(first, true, OW, c(5, 64, 5), 64));
        LaserAreaPreview.Box running = new LaserAreaPreview.Box(0, 60, 0, 20, 64, 30, false);
        assertEquals(running, LaserAreaPreview.shown(job, true, OW, c(999, 0, 999), 8), "a job shows its box, not the aim");
        assertEquals(running, LaserAreaPreview.shown(job, false, OW, null, 8), "and still while Area is off");
        assertEquals(running, LaserAreaPreview.job(job));
        assertNull(LaserAreaPreview.shown(job, true, "minecraft:the_end", null, 64));
    }
}

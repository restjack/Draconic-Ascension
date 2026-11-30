package dev.restjack.draconicascension.picture;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.picture.PictureRules.*;
import static org.junit.jupiter.api.Assertions.*;

class PictureRulesTest {
    @Test
    void oldAfterTheStaleDays() {
        long now = 100 * DAY_MS;
        assertFalse(old(now - 13 * DAY_MS, now, 14));
        assertTrue(old(now - 15 * DAY_MS, now, 14));
        assertFalse(old(now - 400 * DAY_MS + 1, now, 0), "0 = never old");
        assertFalse(old(0, now, 14), "no picture is not old");
    }

    @Test
    void movedWhenFartherThanTwoBlocksOrAnotherDimension() {
        assertFalse(moved("minecraft:overworld", 10, 64, 10, "minecraft:overworld", 11, 64, 11));
        assertFalse(moved("minecraft:overworld", 10, 64, 10, "minecraft:overworld", 12, 64, 10));
        assertTrue(moved("minecraft:overworld", 10, 64, 10, "minecraft:overworld", 13, 64, 10));
        assertTrue(moved("minecraft:overworld", 10, 64, 10, "minecraft:the_nether", 10, 64, 10));
        assertFalse(moved("", 0, 0, 0, "minecraft:overworld", 50, 50, 50), "unknown place: not moved");
    }

    @Test
    void arrivalTakesOnlyWhenNeeded() {
        assertTrue(takeOnArrival(false, false, false));
        assertTrue(takeOnArrival(true, true, false));
        assertTrue(takeOnArrival(true, false, true));
        assertFalse(takeOnArrival(true, false, false), "an old picture alone is not retaken");
    }

    @Test
    void arrivalWait() {
        assertEquals(WAIT, step(0, ARRIVAL_MIN_TICKS, true, 0, true, true), "too soon");
        assertEquals(TAKE, step(ARRIVAL_MIN_TICKS, ARRIVAL_MIN_TICKS, true, 0, true, true));
        assertEquals(WAIT, step(50, ARRIVAL_MIN_TICKS, true, 0, false, true), "third person waits");
        assertEquals(WAIT, step(50, ARRIVAL_MIN_TICKS, true, 0, true, false), "chunks still drawing");
        assertEquals(WAIT, step(50, ARRIVAL_MIN_TICKS, false, 1e9, true, true), "still changing dimension");
        assertEquals(GIVE_UP, step(50, ARRIVAL_MIN_TICKS, true, 16, true, true), "walked away");
        assertEquals(GIVE_UP, step(MAX_TICKS, ARRIVAL_MIN_TICKS, true, 0, false, true), "waited too long");
        assertEquals(TAKE, step(NOW_MIN_TICKS, NOW_MIN_TICKS, true, 0, true, true));
    }

    @Test
    void centreCropIsThreeByTwo() {
        assertArrayEquals(new int[]{240, 0, 1440, 960}, centre(1920, 960));
        assertArrayEquals(new int[]{0, 60, 1200, 800}, centre(1200, 920));
        assertArrayEquals(new int[]{0, 0, 1920, 1280}, centre(1920, 1280));
        assertEquals(128, height(192));
        assertEquals(64, height(96));
    }

    @Test
    void coverKeepsTheMiddle() {
        float[] same = cover(192, 128, 72, 48);
        assertArrayEquals(new float[]{0, 1, 0, 1}, same, 1e-6F);
        float[] tall = cover(192, 128, 1, 3); // a 1x3 portal: a narrow strip from the middle
        assertEquals(0.5F - 1F / 9, tall[0], 1e-6F);
        assertEquals(0.5F + 1F / 9, tall[1], 1e-6F);
        assertEquals(0, tall[2], 1e-6F);
        assertEquals(1, tall[3], 1e-6F);
        float[] wide = cover(192, 128, 3, 1); // wider than 3:2: cut top and bottom
        assertEquals(0, wide[0], 1e-6F);
        assertEquals(1, wide[1], 1e-6F);
        assertEquals(0.5F - 0.25F, wide[2], 1e-6F);
        assertEquals(0.5F + 0.25F, wide[3], 1e-6F);
    }

    @Test
    void tintDarkensDayPicturesAtNight() {
        assertEquals(1F, tint(true, 0, true, 0), 1e-6F);
        assertEquals(0.4F, tint(true, 0, true, 11), 1e-6F);
        assertEquals(1F, tint(true, 11, true, 0), 1e-6F, "never brighter than taken");
        assertEquals(1F, tint(false, 0, true, 11), 1e-6F, "no sky in the picture");
        assertEquals(1F, tint(true, 0, false, 11), 1e-6F, "viewer has no sky");
    }

    @Test
    void cellSlices() {
        // 3 wide, not flipped: column 0 gets the left third
        assertEquals(0F, u(0, 0, 3, false, 0, 1), 1e-6F);
        assertEquals(1F / 3, u(1, 0, 3, false, 0, 1), 1e-6F);
        // flipped: the world's + edge of column 0 is its left edge
        assertEquals(1F / 3, u(0, 0, 3, true, 0, 1), 1e-6F);
        assertEquals(0F, u(1, 0, 3, true, 0, 1), 1e-6F);
        // crop is applied
        assertEquals(0.25F, u(0, 0, 1, false, 0.25F, 0.75F), 1e-6F);
        // V: top of the picture (0) at the top of the top row
        assertEquals(0F, v(1, 2, 3, 0, 1), 1e-6F);
        assertEquals(1F, v(0, 0, 3, 0, 1), 1e-6F);
        assertEquals(2F / 3, v(1, 0, 3, 0, 1), 1e-6F);
    }
}

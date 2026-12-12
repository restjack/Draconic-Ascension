package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #408: the first-draw hook's box is never 0 x 0 and always on the screen, since Brandon's Core skips drawing a child
 * whose box misses the screen (the #410 bug), and both Laser Drill screen parts use the one shared hook.
 */
class FirstDrawSpotTest {
    @Test
    void boxIsNotEmpty() {
        assertTrue(FirstDrawSpot.SIZE > 0);
    }

    @Test
    void cornerOnTheScreenStays() {
        assertEquals(131, FirstDrawSpot.at(131, 480));
        assertEquals(0, FirstDrawSpot.at(0, 480));
    }

    @Test
    void cornerOffTheScreenMovesOnIt() {
        // a window bigger than the screen (big GUI scale): its corner is left of or above the screen
        assertEquals(0, FirstDrawSpot.at(-20, 320));
        // never past the far edge either
        assertEquals(320 - FirstDrawSpot.SIZE, FirstDrawSpot.at(400, 320));
        for (double edge : new double[]{-1000, -1, 0, 5.5, 319, 320, 1000}) {
            double at = FirstDrawSpot.at(edge, 320);
            assertTrue(at >= 0 && at + FirstDrawSpot.SIZE <= 320, edge + " -> " + at);
        }
    }

    @Test
    void bothDrillScreenPartsUseTheSharedHook() throws IOException {
        Path dir = Path.of("src/main/java/dev/restjack/draconicascension/laserdrill/client");
        for (String f : new String[]{"DrillConfigHint.java", "DrillModuleGuide.java"}) {
            String src = Files.readString(dir.resolve(f));
            assertTrue(src.contains("new FirstDraw(root, "), f + " uses ui.FirstDraw");
            assertFalse(src.contains("class Pending"), f + " has its own copy of the hook");
        }
    }
}

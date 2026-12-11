package dev.restjack.draconicascension.laserdrill.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * #383: the client tick runs on the title screen too, before any world loads. The drill beams' level check
 * ({@link LevelSwitch}) must hand back no level there, so {@link DrillBeams#tick()} stops instead of reading the missing
 * level (the game crashed about 3 s after launch).
 */
class DrillBeamsTest {
    @Test
    void noLevelAtStartIsNothingToDraw() {
        LevelSwitch<Object> sw = new LevelSwitch<>();
        AtomicInteger changes = new AtomicInteger();
        assertNull(sw.tick(null, changes::incrementAndGet), "title screen: nothing to draw");
        assertNull(sw.tick(null, changes::incrementAndGet));
        assertEquals(0, changes.get(), "no level to no level is not a change");
    }

    @Test
    void enteringAndLeavingAWorldClearsEachTime() {
        LevelSwitch<Object> sw = new LevelSwitch<>();
        AtomicInteger changes = new AtomicInteger();
        Object a = new Object(), b = new Object();
        assertSame(a, sw.tick(a, changes::incrementAndGet));
        assertSame(a, sw.tick(a, changes::incrementAndGet));
        assertEquals(1, changes.get());
        assertSame(b, sw.tick(b, changes::incrementAndGet), "another dimension");
        assertNull(sw.tick(null, changes::incrementAndGet), "back to the title screen");
        assertEquals(3, changes.get());
        sw.reset();
        sw.tick(b, changes::incrementAndGet);
        assertEquals(4, changes.get(), "after a reset the next level counts as new");
    }

    @Test
    void drillBeamsStopsWhenThereIsNoLevel() throws Exception {
        String src = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/laserdrill/client/DrillBeams.java"));
        int tick = src.indexOf("LEVEL.tick(");
        int guard = src.indexOf("if (level == null) return;", tick);
        int read = src.indexOf("level.getGameTime()", tick);
        assertEquals(true, tick > 0 && guard > tick && read > guard, "DrillBeams.tick returns on no level before reading it");
    }
}

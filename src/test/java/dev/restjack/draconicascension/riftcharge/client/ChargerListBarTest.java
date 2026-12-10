package dev.restjack.draconicascension.riftcharge.client;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #283: the Rift Charger's paired-cards scroll bar sits inside its list frame (as Ward Spawns, #280), clear of the rows. */
class ChargerListBarTest {
    @Test
    void theBarIsInsideTheFrameAndTheRowsEndBeforeIt() throws IOException {
        assertEquals(4, ChargerScreen.LIST_BAR_W, "the flat bar's width, as Ward Spawns");
        assertTrue(ChargerScreen.LIST_BAR_IN >= 1, "the bar starts inside the frame's edge");
        assertTrue(ChargerScreen.LIST_BAR_ROOM > ChargerScreen.LIST_BAR_W + ChargerScreen.LIST_BAR_IN, "rows end before the bar");
        String src = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/riftcharge/client/ChargerScreen.java"));
        assertTrue(src.contains("relative(frame.get(RIGHT), -(LIST_BAR_W + LIST_BAR_IN))"), "the bar is placed from the frame's right edge, inside");
        assertFalse(src.contains("relative(frame.get(RIGHT), 1)).constrain(WIDTH, literal(10))"), "the old bar right of the frame");
    }
}

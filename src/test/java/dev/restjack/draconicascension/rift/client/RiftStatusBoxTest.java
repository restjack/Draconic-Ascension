package dev.restjack.draconicascension.rift.client;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #300: the Rift Crystal's status box keeps the crystal's state on every page (as the Rift Tank, #286). */
class RiftStatusBoxTest {
    private static final Path SCREEN = Path.of("src/main/java/dev/restjack/draconicascension/rift/client/RiftScreen.java");

    @Test
    void aPageChangeLeavesTheStateInTheStatusBox() throws IOException {
        String code = Files.readString(SCREEN).replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
        // a tab or side-button click showed "Page: <name>" in the status box for 2 s, over the state
        assertFalse(code.contains("\"msg.page\""), "a page change puts the page name in the status box again");
        assertTrue(code.contains("tab = tb;"), "the page tabs still change the page");
    }
}

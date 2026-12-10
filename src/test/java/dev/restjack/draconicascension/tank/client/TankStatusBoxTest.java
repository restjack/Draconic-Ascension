package dev.restjack.draconicascension.tank.client;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #286: the Rift Tank's status box keeps the tank's state on every page. */
class TankStatusBoxTest {
    private static final Path SCREEN = Path.of("src/main/java/dev/restjack/draconicascension/tank/client/TankScreen.java");

    @Test
    void aTabClickLeavesTheStateInTheStatusBox() throws IOException {
        String code = Files.readString(SCREEN).replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
        // a tab click showed the page name ("Channel") in grey over the red "Not linked" for 2 s
        assertFalse(code.contains("show(tr(\"page.\""), "a tab click puts the page name in the status box again");
        assertTrue(code.contains(".onPress(() -> page = pi)"), "the page tabs only change the page");
    }
}

package dev.restjack.draconicascension.fusion;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #257: status line 1 of the Fusion Conductor is Draconic's own status text, which brings bright green / red parts. The
 * screen paints it in the theme's state colour, so it drops the inner styles first ({@code Texts.unstyled}).
 */
class FusionStatusLineTest {
    private static final Path GUI = Path.of("src/main/java/dev/restjack/draconicascension/fusion/FusionConductorGui.java");
    private static final Path TEXTS = Path.of("src/main/java/dev/restjack/draconicascension/ui/Texts.java");

    @Test
    void statusLineDropsInnerStyles() throws IOException {
        String gui = Files.readString(GUI);
        int at = gui.indexOf("private static Component statusLine(");
        assertTrue(at >= 0, "statusLine not found");
        String body = gui.substring(at, gui.indexOf("\n    }", at));
        assertTrue(body.contains("StatusBox.paint(Texts.unstyled("), "statusLine paints DE's text with its inner colours");
        String texts = Files.readString(TEXTS);
        assertTrue(texts.contains("return Component.literal(text.getString());"), "Texts.unstyled keeps the words only");
    }
}

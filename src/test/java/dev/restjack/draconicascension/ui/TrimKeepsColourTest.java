package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #276: a trimmed cell keeps its colour. "✖ Draconi..." on the Pedestal Portals page was drawn in the row's plain
 * colour, because the list's component trim fell back to the bare words. Minecraft's text classes are not on the unit
 * test path, so this reads the code (as LightThemeColoursTest does).
 */
class TrimKeepsColourTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");

    private static String method(String file, String head) throws IOException {
        String s = Files.readString(SRC.resolve(file));
        int a = s.indexOf(head);
        assertTrue(a >= 0, head + " not found in " + file);
        return s.substring(a, s.indexOf("\n    }", a));
    }

    @Test
    void sharedComponentTrimKeepsTheStyle() throws IOException {
        String trim = method("ui/Texts.java", "public static Component trim(Font font, Component text, int width)");
        assertTrue(trim.contains(".withStyle(text.getStyle())"), "Texts.trim of a component keeps its colour");
    }

    @Test
    void listRowTrimUsesTheStyledTrim() throws IOException {
        String draw = method("gadget/client/PointText.java", "static void drawTrim(GuiRender r, Component text");
        assertTrue(draw.contains("Texts.trim(r.font(), text,"), "the list's component trim goes through Texts.trim");
        assertFalse(draw.contains("getString()"), "trimming must not drop to the bare words (and their plain colour)");
    }
}

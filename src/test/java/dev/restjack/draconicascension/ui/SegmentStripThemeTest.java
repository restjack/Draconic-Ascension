package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #240: the mode pill's unpicked parts follow the theme. Brandon's Core is not on the unit test classpath, so this
 * reads the source: {@link SegmentStrip} takes its fill, hover, edge, dividers and text from {@link FlatButton}'s theme
 * helpers and keeps no colour of its own except the picked part's white text.
 */
class SegmentStripThemeTest {
    private static final Path STRIP = Path.of("src/main/java/dev/restjack/draconicascension/ui/SegmentStrip.java");

    @Test
    void unpickedColoursComeFromFlatButtonsThemeHelpers() throws IOException {
        String s = Files.readString(STRIP);
        for (String call : new String[]{"FlatButton.edge()", "FlatButton.fill(false, false)", "FlatButton.fill(true, false)",
                "FlatButton.divider()", "FlatButton.text(true)", "FlatButton.text(false)"})
            assertTrue(s.contains(call), "SegmentStrip should use " + call);
    }

    @Test
    void noLightOnlyColourIsLeft() throws IOException {
        String s = Files.readString(STRIP);
        Matcher m = Pattern.compile("0x[0-9A-Fa-f]{8}").matcher(s);
        while (m.find()) {
            String c = m.group().toUpperCase();
            // allowed: the picked part's white text and the opaque alpha mask; nothing for the unpicked parts
            assertTrue(c.equals("0XFFFFFFFF") || c.equals("0XFF000000"), "hard-coded colour " + m.group() + " in SegmentStrip");
        }
    }
}

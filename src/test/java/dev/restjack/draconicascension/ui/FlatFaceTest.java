package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Source checks on {@link FlatButton}'s drawn faces (Brandon's Core is not on the unit test classpath). #244: a button
 * with a glyph and no label draws the glyph centred instead of a blank square. #253: the scroll bar hides when nothing scrolls.
 */
class FlatFaceTest {
    private static final Path FLAT = Path.of("src/main/java/dev/restjack/draconicascension/ui/FlatButton.java");

    private static String src() throws IOException {
        return Files.readString(FLAT);
    }

    @Test
    void aGlyphWithNoLabelIsDrawnCentred() throws IOException {
        String s = src();
        int at = s.indexOf("if (label == null)");
        assertTrue(at >= 0, "Face's no-label branch not found");
        String branch = s.substring(at, s.indexOf("return;", at));
        assertTrue(branch.contains("glyph.draw("), "a button with a glyph and no label must draw the glyph (#244)");
        assertTrue(branch.contains("(w - GLYPH_SIZE) / 2.0") && branch.contains("(h - GLYPH_SIZE) / 2.0"), "the glyph is centred (#244)");
        assertFalse(s.contains("if (label == null) return;"), "the no-label branch must not return before drawing the glyph (#244)");
    }

    @Test
    void theScrollBarHidesWhenTheContentFits() throws IOException {
        String s = src();
        int at = s.indexOf("class BarFace");
        String face = s.substring(at, s.indexOf("rounded(", at));
        assertTrue(face.contains("ScrollMark.fits("), "the flat scroll bar must skip drawing when nothing scrolls (#253)");
    }
}

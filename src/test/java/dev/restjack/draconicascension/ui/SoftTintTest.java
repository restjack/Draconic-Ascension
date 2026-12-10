package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #280: the soft status box. Plain words after the state ("· Main Store 3 tanks" on the Rift Tank) take the box's own
 * text colour, which reads on every state's tint, where the list grey did not; and text starts clear of the state bar.
 */
class SoftTintTest {
    /** This Brandon's Core port's {@code Palette.SubItem} fill and text (dark, light; read with javap, as TextInkTest). */
    private static final int DARK_FILL = 0x5E5F66, LIGHT_FILL = 0xBDC6CF, DARK_TEXT = 0xDEE0E2, LIGHT_TEXT = 0x1E2012;

    @Test
    void noTintKeepsTheBox() {
        assertEquals(0xFF000000 | DARK_FILL, SoftTint.fill(DARK_FILL, -1));
        assertEquals(0xFF5D7564, SoftTint.fill(DARK_FILL, 0x55FF55), "the dark Ready box, as in the export");
    }

    @Test
    void boxTextReadsOnEveryTintWhereTheListGreyDoesNot() {
        for (boolean dark : new boolean[]{true, false}) {
            int base = dark ? DARK_FILL : LIGHT_FILL, text = dark ? DARK_TEXT : LIGHT_TEXT;
            for (StatusState s : StatusState.values()) {
                int fill = SoftTint.fill(base, s.colour(dark));
                double box = ListColours.contrast(text, fill), grey = ListColours.contrast(ListColours.dim(dark), fill);
                assertTrue(box >= 3.5, s + (dark ? " dark" : " light") + ": box text " + box);
                assertTrue(box > grey, s + (dark ? " dark" : " light") + ": box text " + box + " vs list grey " + grey);
            }
        }
        // the export's case: the list grey on the dark Ready box is about 1.6:1
        assertTrue(ListColours.contrast(ListColours.dim(true), SoftTint.fill(DARK_FILL, 0x55FF55)) < 2);
    }

    /**
     * #283: every state's colour reads at {@link SoftTint#MIN_TEXT} (4.5:1) on its own tinted box, on both themes (dark was
     * red 1.9, amber 2.8, green 3.8), and keeps its hue: it only moves toward white (dark) or black (light).
     */
    @Test
    void stateColoursReadOnTheirTintAndKeepTheirHue() {
        for (boolean dark : new boolean[]{true, false}) {
            int base = SoftTint.base(dark ? DARK_FILL : LIGHT_FILL, dark), boxText = dark ? DARK_TEXT : LIGHT_TEXT;
            for (StatusState s : StatusState.values()) {
                int rgb = s.colour(dark), fill = SoftTint.fill(base, rgb), text = SoftTint.text(rgb, fill, dark);
                String what = s + (dark ? " dark" : " light");
                assertTrue(ListColours.contrast(text, fill) >= SoftTint.MIN_TEXT, what + ": " + ListColours.contrast(text, fill));
                assertEquals(hue(rgb), hue(text), 6, what + ": hue " + Integer.toHexString(rgb) + " -> " + Integer.toHexString(text));
                assertTrue(ListColours.contrast(boxText, fill) >= SoftTint.MIN_TEXT, what + ": box text " + ListColours.contrast(boxText, fill));
                assertEquals(0xFF000000, text & 0xFF000000, "opaque");
            }
        }
        // the issue's numbers: the plain state colours on the old dark box
        assertTrue(ListColours.contrast(0xFF5555, SoftTint.fill(DARK_FILL, 0xFF5555)) < 2);
        // a colour that already reads is left alone
        assertEquals(0xFFFFFFFF, SoftTint.text(0xFFFFFF, 0x202020, true));
    }

    @Test
    void theDarkBoxIsALittleDarkerTheLightOneIsNot() {
        assertEquals(0xFF000000 | LIGHT_FILL, SoftTint.base(LIGHT_FILL, false));
        int dark = SoftTint.base(DARK_FILL, true);
        assertTrue(ListColours.contrast(dark, 0x000000) < ListColours.contrast(DARK_FILL, 0x000000), "darker");
        assertEquals(SoftTint.mix(DARK_FILL, 0, SoftTint.DARK_SHADE), dark);
    }

    /** Hue in degrees (0 to 360) of 0xRRGGBB. */
    private static double hue(int c) {
        float[] hsb = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
        return hsb[0] * 360;
    }

    /** StatusBox itself, and the Core Monitor's cards, whose text already starts 7 px in ({@code x + 7}). */
    private static final java.util.Set<String> OWN_INSET = java.util.Set.of("StatusBox.java", "CoreMonitorGui.java");

    /** A screen that draws its own text in a soft box starts it at {@code StatusBox.SOFT_TEXT_X}, clear of the bar. */
    @Test
    void softBoxTextStartsClearOfTheBar() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String text = Files.readString(p);
                String name = p.getFileName().toString();
                if (text.contains("StatusBox.soft(") && !OWN_INSET.contains(name) && !text.contains("SOFT_TEXT_X"))
                    bad.add(name);
            }
        }
        assertEquals(List.of(), bad);
        String box = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/ui/StatusBox.java"));
        assertTrue(box.contains("SOFT_TEXT_X = BAR_X + BAR_W + 3"), "3 px between the bar and the text");
    }
}

package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #177: list boxes follow the light / dark theme from one place ({@link ListColours}), every list colour reads on its
 * box, and no screen keeps its own hard-coded list colours or shrinks text to fit.
 */
class ListColoursTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    /** A screen's own list box colour constant: LIST_BG / LIST_EDGE / LIST_TEXT, or the old near-black box value. */
    private static final Pattern OWN_LIST = Pattern.compile("\\b(LIST_BG|LIST_EDGE|LIST_TEXT)\\s*=|\\b\\w+\\s*=\\s*0xFF1A1A1A\\b");
    /** The old fixed text greys as constants (TEXT = 0xFFD0D0D0, DIM = 0xFF8A8A8A). */
    private static final Pattern OWN_TEXT = Pattern.compile("\\b\\w*(TEXT|DIM)\\s*=\\s*0xFF(D0D0D0|8A8A8A)\\b");
    /** Ways a screen shrank text to fit: a scale picked from the width, or the Vault Tablet list's 3/4 size. */
    private static final Pattern SHRINK = Pattern.compile("Math\\.min\\(\\s*(1|base)\\s*,\\s*w\\s*/\\s*tw\\s*\\)|scale\\(SMALL");

    private static List<Path> javaFiles() throws IOException {
        try (Stream<Path> s = Files.walk(SRC)) {
            return s.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
    }

    /** #187: the picked row's text reads on its lilac fill, and the fill is no hover tint (it is solid). */
    @Test
    void pickedRowReads() {
        assertTrue(ListColours.contrast(ListColours.PICKED_TEXT, ListColours.PICKED) >= ListColours.MIN_CONTRAST);
        assertTrue(ListColours.contrast(ListColours.PICKED_DIM, ListColours.PICKED) >= ListColours.MIN_CONTRAST);
        assertEquals(0xFF, ListColours.PICKED >>> 24);
        assertNotEquals(ListColours.PICKED, ListColours.DARK_HOVER);
        assertNotEquals(ListColours.PICKED, ListColours.LIGHT_HOVER);
    }

    @Test
    void darkThemeKeepsTheOldLook() {
        assertEquals(0xFF1A1A1A, ListColours.bg(true));
        assertEquals(0xFF555555, ListColours.edge(true));
        assertEquals(0xFFD0D0D0, ListColours.text(true));
        for (int c : new int[]{0xFF7FD8FF, 0xFF55E055, 0xFFFFC040, 0x80FFFFFF}) assertEquals(c, ListColours.on(c, true));
    }

    @Test
    void textReadsOnTheBoxInBothThemes() {
        for (boolean dark : new boolean[]{true, false}) {
            int bg = ListColours.bg(dark);
            assertTrue(ListColours.contrast(ListColours.text(dark), bg) >= 7, "text, dark " + dark);
            assertTrue(ListColours.contrast(ListColours.dim(dark), bg) >= 4.5, "grey text, dark " + dark);
            assertTrue(ListColours.contrast(ListColours.on(ListColours.VALUE, dark), bg) >= 4.5, "value, dark " + dark);
        }
        assertNotEquals(ListColours.bg(true), ListColours.bg(false), "the box changes with the theme");
    }

    @Test
    void accentsAreDarkenedOnTheLightTheme() {
        // the screens' own accents: flows, tiers, states, gold marks
        int[] accents = {0xFF7FE8DE, 0xFF4FF0E0, 0xFFC890FF, 0xFFFFAA00, 0xFFFFD77A, 0xFF55E055, 0xFF5FD38A, 0xFFFFB040, 0xFFE05555,
                0xFFFF6060, 0xFFC48CFF, 0xFF70D0FF, 0xFFE0A640};
        for (int c : accents) {
            int l = ListColours.on(c, false);
            assertTrue(ListColours.contrast(l, ListColours.LIGHT_BG) >= ListColours.MIN_CONTRAST, Integer.toHexString(c));
            assertEquals(c & 0xFF000000, l & 0xFF000000, "alpha kept");
            // same hue, only darker: every channel scaled down by the same factor
            int r = l >> 16 & 0xFF, g = l >> 8 & 0xFF, b = l & 0xFF, r0 = c >> 16 & 0xFF, g0 = c >> 8 & 0xFF, b0 = c & 0xFF;
            assertTrue(r <= r0 && g <= g0 && b <= b0, "only darker: " + Integer.toHexString(c));
        }
        // greys become the light theme's text or grey text
        assertEquals(ListColours.LIGHT_TEXT, ListColours.on(ListColours.DARK_TEXT, false));
        assertEquals(ListColours.LIGHT_TEXT, ListColours.on(0xFFFFFFFF, false));
        assertEquals(ListColours.LIGHT_DIM, ListColours.on(ListColours.DARK_DIM, false));
        // a colour that already reads is left alone
        assertEquals(0xFF0000AA, ListColours.on(0xFF0000AA, false));
    }

    @Test
    void noScreenKeepsItsOwnListColours() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path p : javaFiles()) {
            String name = SRC.relativize(p).toString().replace('\\', '/');
            if (name.equals("ui/ListColours.java")) continue;
            String t = Files.readString(p);
            if (OWN_LIST.matcher(t).find()) bad.add(name + ": own list box colour");
            if (OWN_TEXT.matcher(t).find()) bad.add(name + ": own fixed text grey");
        }
        assertEquals(List.of(), bad, "use ListColours (bg, edge, text, dim, value, on)");
    }

    @Test
    void noScreenShrinksTextToFit() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path p : javaFiles())
            if (SHRINK.matcher(Files.readString(p)).find()) bad.add(SRC.relativize(p).toString().replace('\\', '/'));
        assertEquals(List.of(), bad, "trim with Texts.trim (full text in the tooltip), never scale text down");
    }

    /** #465: the Enchanter library's learned rows show their level in the plain text colour; missing rows stay grey. */
    @Test
    void litNotesOnlyOnUsableRows() {
        for (boolean dark : new boolean[]{true, false}) {
            assertEquals(ListColours.text(dark), ListColours.note(true, true, dark), "learned row, lit notes");
            assertEquals(ListColours.dim(dark), ListColours.note(false, true, dark), "missing row stays grey");
            assertEquals(ListColours.dim(dark), ListColours.note(true, false, dark), "other lists keep grey notes");
            assertEquals(ListColours.dim(dark), ListColours.note(false, false, dark));
        }
    }
}

package dev.restjack.draconicascension.showcase;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** #409: the look words of {@code /da devlook} and tools/capture_de_screens.py. */
class LookSpecTest {
    @Test
    void wordsParse() {
        assertEquals(new LookSpec(true, false, 2), LookSpec.parse("dark-pixel-gui2"));
        assertEquals(new LookSpec(false, true, 3), LookSpec.parse("light-smooth-gui3"));
        assertEquals(new LookSpec(false, false, 1), LookSpec.parse(" Light-Pixel-GUI1 "));
        assertEquals(new LookSpec(true, true, 6), LookSpec.parse("dark-smooth-gui6"));
    }

    @Test
    void otherWordsDoNot() {
        for (String bad : new String[]{null, "", "dark", "dark-pixel", "dark-pixel-2", "dark-pixel-gui", "dark-pixel-gui0",
                "dark-pixel-gui7", "dark-pixel-gui12", "dim-pixel-gui2", "dark-serif-gui2", "dark-pixel-gui2-x", "reset"})
            assertNull(LookSpec.parse(bad), String.valueOf(bad));
    }

    @Test
    void tokenRoundTrips() {
        for (boolean dark : new boolean[]{true, false})
            for (boolean smooth : new boolean[]{true, false})
                for (int scale = LookSpec.MIN_SCALE; scale <= LookSpec.MAX_SCALE; scale++) {
                    LookSpec look = new LookSpec(dark, smooth, scale);
                    assertEquals(look, LookSpec.parse(look.token()));
                }
        assertEquals("light-smooth-gui3", new LookSpec(false, true, 3).token());
        assertThrows(IllegalArgumentException.class, () -> new LookSpec(true, true, 0));
        assertThrows(IllegalArgumentException.class, () -> new LookSpec(true, true, 7));
    }

    /** The capture script writes the same words (its looks()), so every one it can make must parse here. */
    @Test
    void theCaptureScriptsWordsParse() throws Exception {
        String py = Files.readString(Path.of("tools/capture_de_screens.py"));
        Matcher m = Pattern.compile("THEMES, FONTS, SCALES = \\(\"dark\", \"light\"\\), \\(\"pixel\", \"smooth\"\\), \\((\\d), (\\d)\\)").matcher(py);
        assertTrue(m.find(), "the script's default looks line");
        assertTrue(py.contains("f\"{t}-{f}-gui{s}\""), "the script builds words as <theme>-<font>-gui<scale>");
        for (String t : new String[]{"dark", "light"})
            for (String f : new String[]{"pixel", "smooth"})
                for (int g = 1; g <= 2; g++) assertNotNull(LookSpec.parse(t + "-" + f + "-gui" + m.group(g)));
    }
}

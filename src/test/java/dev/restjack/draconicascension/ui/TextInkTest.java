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
 * #231: vanilla text drawing skips a colour with alpha 0, and Brandon's Core's theme text colours have none, so the
 * Light Shape picker drew no text. Text colours for vanilla calls go through {@link TextInk}.
 */
class TextInkTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    /** A vanilla text call ({@code g.text(font, ...)}) given a Palette text colour directly. */
    private static final Pattern RAW = Pattern.compile("\\.text\\(\\s*(this\\.)?\\w*[fF]ont\\b.*Palette\\.\\w+\\.text\\(\\)");

    @Test
    void opaqueAddsAlphaOnlyWhenThereIsNone() {
        assertEquals(0xFFAFB1B3, TextInk.opaque(0xAFB1B3));
        assertEquals(0xFF000000, TextInk.opaque(0));
        assertEquals(0xFF2E3142, TextInk.opaque(0xFF2E3142));
        assertEquals(0x80FFFFFF, TextInk.opaque(0x80FFFFFF), "a colour with its own alpha keeps it");
    }

    /**
     * The text colours this Brandon's Core port's {@code Palette.BG.text()} and {@code Palette.SubItem.text()} return
     * (light, dark; read with javap; the test classpath has no Brandon's Core): none has alpha, all come out opaque.
     */
    @Test
    void portPaletteTextColoursComeOutOpaque() {
        for (int rgb : new int[]{0x111111, 0xAFB1B3, 0x1E2012, 0xDEE0E2}) {
            assertEquals(0, rgb >>> 24, "the port's colour has no alpha");
            assertEquals(0xFF000000 | rgb, TextInk.opaque(rgb));
        }
    }

    @Test
    void noVanillaTextCallTakesAPaletteColourDirectly() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                List<String> lines = Files.readAllLines(p);
                for (int i = 0; i < lines.size(); i++)
                    if (RAW.matcher(lines.get(i)).find()) bad.add(p.getFileName() + ":" + (i + 1));
            }
        }
        assertEquals(List.of(), bad, "use TextInk.window() / TextInk.box() for vanilla text (#231)");
    }
}

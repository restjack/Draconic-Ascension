package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #568: icon characters on DA screens (ticks, the hourglass, crosses, stars, arrows ...) are drawn from DA's own glyph
 * sheet, not the game's thin fallback glyphs. Every such character used in en_us.json or in a string in the mod's code
 * must be in the sheet, in every DA font (smooth and pixel, each GUI scale), drawn, and as wide at every scale.
 */
class FontIconsTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path CODE = Path.of("src/main/java");
    /** Not icons: text and number characters the fonts draw as letters (Roboto or the pixel font). */
    private static final String TEXT = "·×°µ…±∞²³—–−§‘’“”€£";
    /** Every DA font file: smooth (Roboto) and pixel, GUI scales 1 to 6 (scale 2 is ui.json / pixel.json). */
    private static final String[] FONT_FILES = {"ui_1.json", "ui.json", "ui_3.json", "ui_4.json", "ui_5.json", "ui_6.json",
            "pixel_1.json", "pixel.json", "pixel_3.json", "pixel_4.json", "pixel_5.json", "pixel_6.json"};
    private static final Pattern STRING = Pattern.compile("\"(?:[^\"\\\\\\n]|\\\\.)*\"|'(?:[^'\\\\\\n]|\\\\.)+'");
    private static final Pattern ESCAPE = Pattern.compile("\\\\u+([0-9a-fA-F]{4})");

    private static boolean icon(int cp) {
        return cp > 126 && TEXT.indexOf(cp) < 0 && !Character.isLetterOrDigit(cp) && !Character.isWhitespace(cp)
                && !Character.isSpaceChar(cp);
    }

    /** Icon character -> where it is used first. */
    static Map<Integer, String> usedIcons() throws IOException {
        Map<Integer, String> out = new TreeMap<>();
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (String k : lang.keySet())
            lang.get(k).getAsString().codePoints().filter(FontIconsTest::icon).forEach(c -> out.putIfAbsent(c, "en_us.json " + k));
        try (Stream<Path> files = Files.walk(CODE)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String src = Files.readString(f).replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
                Matcher m = STRING.matcher(src);
                while (m.find()) {
                    Matcher e = ESCAPE.matcher(m.group());
                    StringBuilder lit = new StringBuilder();
                    while (e.find()) e.appendReplacement(lit, Matcher.quoteReplacement(Character.toString(Integer.parseInt(e.group(1), 16))));
                    e.appendTail(lit);
                    String where = CODE.relativize(f).toString();
                    lit.codePoints().filter(FontIconsTest::icon).forEach(c -> out.putIfAbsent(c, where));
                }
            }
        }
        return out;
    }

    private static String name(int cp) {
        return Character.toString(cp) + " (U+" + Integer.toHexString(cp).toUpperCase() + ")";
    }

    @Test
    void everyIconCharacterUsedIsInTheSheet() throws IOException {
        IconSheet.Sheet sheet = IconSheet.of("ui.json");
        assertNotNull(sheet, "font/ui.json starts with the icon sheet");
        Map<Integer, String> used = usedIcons();
        assertTrue(used.containsKey((int) '✔') && used.containsKey((int) '⌛') && used.containsKey((int) '✖'), "the status icons are found");
        TreeSet<String> missing = new TreeSet<>();
        used.forEach((c, where) -> {
            if (!sheet.cells().containsKey(c)) missing.add(name(c) + " in " + where);
        });
        assertTrue(missing.isEmpty(), "icon characters with no glyph in the sheet (add them to tools/make_font_icons.py, or to TEXT "
                + "here if they are text): " + missing);
    }

    @Test
    void everyFontHasTheSameIconsFirst() {
        IconSheet.Sheet two = IconSheet.of("ui.json");
        for (String f : FONT_FILES) {
            IconSheet.Sheet s = IconSheet.of(f);
            assertNotNull(s, f + ": the icon sheet is the first provider (before Roboto and minecraft:default)");
            assertEquals(IconSheet.chars(two), IconSheet.chars(s), f + ": same characters as ui.json");
            assertEquals(8, s.height(), f);
            assertEquals(7, s.ascent(), f + ": on the text baseline");
            int scale = f.contains("_") ? f.charAt(f.indexOf('_') + 1) - '0' : 2;
            assertEquals(8 * scale, s.cell(), f + ": one texel is one screen pixel at GUI scale " + scale);
            assertEquals(two.advances(), s.advances(), f + ": every icon as wide as at GUI scale 2, so text widths do not change with the scale");
        }
    }

    @Test
    void glyphsAreDrawnWhiteInsideTheirCell() {
        for (String f : FONT_FILES) {
            IconSheet.Sheet s = IconSheet.of(f);
            s.cells().forEach((c, cell) -> {
                int solid = 0;
                for (int y = 0; y < cell[3]; y++)
                    for (int x = 0; x < cell[2]; x++) {
                        int argb = s.image().getRGB(cell[0] + x, cell[1] + y);
                        if ((argb >>> 24) < 128) continue;
                        solid++;
                        assertEquals(0xFFFFFF, argb & 0xFFFFFF, f + " " + name(c) + ": white art, tinted to the text colour");
                        assertTrue(y < cell[3] * 7 / 8, f + " " + name(c) + ": art above the baseline (row " + y + ")");
                    }
                assertTrue(solid >= 3, f + " " + name(c) + ": drawn");
                assertTrue(s.advances().get(c) <= 9, f + " " + name(c) + ": no wider than the widest pixel-font glyph");
            });
        }
    }

    @Test
    void statusIconsAreInTheSheet() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        IconSheet.Sheet sheet = IconSheet.of("ui.json");
        for (String k : lang.keySet())
            if (k.startsWith("ui.draconicascension.status.icon.") || k.contains(".status.icon."))
                lang.get(k).getAsString().codePoints().filter(c -> c > 126)
                        .forEach(c -> assertTrue(sheet.cells().containsKey(c), k + ": " + name(c)));
    }
}

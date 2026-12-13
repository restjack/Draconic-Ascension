package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** #103: names that don't fit are trimmed with "..." to the pixel, by one shared trim. */
class TextTrimTest {
    /** Minecraft's default font: advance widths of the ASCII glyphs; anything else counted as 9 (as RiftListLayoutTest). */
    static final ToIntFunction<String> FONT = s -> s.codePoints().map(TextTrimTest::glyph).sum();

    private static int glyph(int c) {
        if (c > 126) return 9;
        return switch (c) {
            case ' ', '"', '(', ')', '*', 'I', '[', ']', 't', '{', '}' -> 4;
            case '!', '\'', ',', '.', ':', ';', 'i', '|' -> 2;
            case '`', 'l' -> 3;
            case '<', '>', 'f', 'k' -> 5;
            case '@', '~' -> 7;
            default -> 6;
        };
    }

    @Test
    void fittingTextIsLeftAlone() {
        assertEquals("RestJack", TextTrim.trim(FONT, "RestJack", 45));
        assertFalse(TextTrim.trimmed(FONT, "RestJack", 45));
        assertEquals("", TextTrim.trim(FONT, "", 0));
        assertEquals("", TextTrim.trim(FONT, null, 10));
    }

    @Test
    void theIssueExample() {
        // "RestJack" is 45 px; the old 44 px owner column cut it to "RestJa..."
        assertTrue(TextTrim.trimmed(FONT, "RestJack", 44));
        assertEquals("RestJa...", TextTrim.trim(FONT, "RestJack", 44));
    }

    @Test
    void trimmedTextNeverOverflows() {
        String name = "Very Long Modded Machine Name (Tier IV)";
        for (int w = 6; w <= FONT.applyAsInt(name) + 5; w++) {
            String t = TextTrim.trim(FONT, name, w);
            assertTrue(FONT.applyAsInt(t) <= w, w + ": " + t);
            assertEquals(FONT.applyAsInt(name) > w, t.endsWith(TextTrim.ELLIPSIS), w + ": " + t);
        }
    }

    @Test
    void trimHeadKeepsTheTailWhole() {
        // #280: the Sensor's Seen row, "Rotten Flesh  4 s ago" in 108 px: the name takes the "...", the time stays whole
        String tail = "  4 s ago";
        for (var font : List.<ToIntFunction<String>>of(FontWidths::pixel, FontWidths::smooth)) {
            for (int w = font.applyAsInt(tail + TextTrim.ELLIPSIS); w <= 140; w++) {
                String head = TextTrim.trimHead(font, "Rotten Flesh", tail, w);
                assertTrue(font.applyAsInt(head + tail) <= w, w + ": " + head + tail);
            }
        }
        assertEquals("Zombie", TextTrim.trimHead(FONT, "Zombie", "  2 s ago", 108), "a name that fits is left alone");
        assertEquals("...", TextTrim.trimHead(FONT, "Zombie", "  2 s ago", 20), "a tail too wide alone leaves the cut mark");
        assertEquals("Zombie", TextTrim.trimHead(FONT, "Zombie", null, 108));
    }

    @Test
    void sensorFilterKindWordsFitTheirRow() {
        // #280: the filter row's second line has 87 px (list box 105, row 103, less 16 for the cross); "Dropped item entry" was cut
        Path lang = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
        var json = com.google.gson.JsonParser.parseString(assertDoesNotThrow(() -> Files.readString(lang))).getAsJsonObject();
        for (String k : List.of("p", "e", "i")) {
            String word = json.get("screen.draconicascension.sensor.filter.row." + k).getAsString();
            assertTrue(FontWidths.widest(word) <= 87, word + " is " + FontWidths.widest(word) + " px");
        }
    }

    @Test
    void takesTheLongestStartThatFits() {
        // "Cobblestone" in 40 px: "..." is 6, so 34 px of name: "Cobble" is 33, "Cobbles" 39
        assertEquals("Cobble...", TextTrim.trim(FONT, "Cobblestone", 40));
    }

    @Test
    void dropsSpacesBeforeTheDots() {
        // "Ab " fits the room, but the space before "..." is dropped
        assertEquals("Ab...", TextTrim.trim(FONT, "Ab cdefgh", 22));
    }

    @Test
    void tooNarrowForAnythingStillShowsTheCut() {
        assertEquals("...", TextTrim.trim(FONT, "Cobblestone", 3));
        assertEquals("...", TextTrim.trim(FONT, "Cobblestone", 0));
    }

    @Test
    void neverSplitsACharacterInTwo() {
        String s = "Ab😀😀😀"; // A b then three emoji (surrogate pairs)
        String t = TextTrim.trim(FONT, s, 30); // room 24: "Ab" (12) + one emoji (9) = 21
        assertEquals("Ab😀...", t);
    }

    @Test
    void twoColumnsBothFit() {
        // name needs 60, owner 45 of 124: the owner gets what it needs, the name the rest
        assertEquals(45, TextTrim.splitRight(124, 60, 45, 60, 30));
        assertEquals(0, TextTrim.splitRight(124, 0, 0, 60, 30));
    }

    @Test
    void twoColumnsTooWideShareInProportion() {
        // 100 + 100 in 124: half each
        assertEquals(62, TextTrim.splitRight(124, 100, 100, 60, 30));
        // a short owner keeps its width only up to its share, but never under its minimum
        assertEquals(30, TextTrim.splitRight(124, 200, 40, 60, 30));
        // a long owner never squeezes the name under its minimum
        assertEquals(64, TextTrim.splitRight(124, 70, 200, 60, 30));
        // a short name needs less than its minimum: the owner may use the rest
        assertEquals(104, TextTrim.splitRight(124, 20, 200, 60, 30));
    }

    /** One trim for every screen: no hand-written pixel trims left outside the shared part. */
    @Test
    void screensUseTheSharedTrim() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String text = Files.readString(p);
                if (text.contains("plainSubstrByWidth")) bad.add(p.getFileName().toString());
            }
        }
        assertEquals(List.of(), bad, "use ui.Texts.trim instead of plainSubstrByWidth");
    }

    @Test
    void twoLinesKeepsTextThatFits() {
        assertArrayEquals(new String[]{"Farm"}, TextTrim.twoLines(FONT, "Farm", 46));
        assertArrayEquals(new String[]{""}, TextTrim.twoLines(FONT, "", 46));
    }

    @Test
    void twoLinesBreaksAtTheBestGap() {
        // #214 (#207): the wheel's "Main Ba..." and "Needs Dra..." now wrap on a word gap
        // the wheel's middle gives 50 px ("Draconic+" is 50)
        String[] l = TextTrim.twoLines(FONT, "Needs Draconic+", 50);
        assertArrayEquals(new String[]{"Needs", "Draconic+"}, l);
        l = TextTrim.twoLines(FONT, "Ocean Monument", 46);
        assertEquals("Ocean", l[0]);
        assertEquals(2, l.length);
        for (String s : l) assertTrue(FONT.applyAsInt(s) <= 46, s);
    }

    @Test
    void twoLinesTrimsTheSecondLineOnly() {
        String[] l = TextTrim.twoLines(FONT, "Main Base far away over the hills", 40);
        assertEquals(2, l.length);
        assertFalse(l[0].endsWith(TextTrim.ELLIPSIS));
        assertTrue(l[1].endsWith(TextTrim.ELLIPSIS));
        for (String s : l) assertTrue(FONT.applyAsInt(s) <= 40, s);
    }

    @Test
    void oneLongWordIsTrimmedOnOneLine() {
        String[] l = TextTrim.twoLines(FONT, "Supercalifragilistic", 40);
        assertEquals(1, l.length);
        assertTrue(l[0].endsWith(TextTrim.ELLIPSIS));
    }

    /** #474: {@code lines} wraps like {@code lineCount} and cuts only past the last line. */
    @Test
    void linesWrapAndCutOnlyPastTheLast() {
        String text = "Main Base far away over the hills and far away";
        for (int max = 1; max <= 6; max++) {
            List<String> l = TextTrim.lines(FONT, text, 40, max);
            int need = TextTrim.lineCount(FONT, text, 40);
            assertEquals(Math.min(need, max), l.size(), "lines " + max);
            for (String s : l) assertTrue(FONT.applyAsInt(s) <= 40, s);
            if (max >= need) assertEquals(text, String.join(" ", l), "nothing cut when it fits");
            else assertTrue(l.getLast().endsWith(TextTrim.ELLIPSIS), "the last line shows the cut");
            for (int i = 0; i < l.size() - 1; i++) assertFalse(l.get(i).endsWith(TextTrim.ELLIPSIS));
        }
        assertEquals(List.of("Farm"), TextTrim.lines(FONT, "Farm", 46, 3));
        assertEquals(List.of(""), TextTrim.lines(FONT, "", 46, 3));
        assertEquals(List.of(""), TextTrim.lines(FONT, null, 46, 3));
        List<String> word = TextTrim.lines(FONT, "Supercalifragilistic", 40, 3);
        assertEquals(TextTrim.lineCount(FONT, "Supercalifragilistic", 40), word.size(), "a long word is broken, as lineCount counts it");
        assertEquals("Supercalifragilistic", String.join("", word));
    }

    /** #213: the flat entity filter's text buttons drop Brandon's Core's "[ ]". */
    @Test
    void unbracketDropsTheBrackets() {
        assertEquals("Include Tamable", TextTrim.unbracket("[ Include Tamable ]"));
        assertEquals("Match All", TextTrim.unbracket(" Match All "));
        assertEquals("[", TextTrim.unbracket("["));
        assertEquals("", TextTrim.unbracket("[]"));
        assertEquals("a [b]", TextTrim.unbracket("a [b]"));
        assertEquals("", TextTrim.unbracket(null));
    }
}

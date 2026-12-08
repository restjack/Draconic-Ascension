package dev.restjack.draconicascension.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.KeyHints.Key;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Issue #104: one format for key hints in tooltips (STYLE-GUIDE.md section 3, "Tooltips"). The helper keeps the order
 * and the "Key: effect" form, and no lang line writes a hint any other way.
 */
class KeyHintsTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path GUIDE = Path.of("docs/ui/STYLE-GUIDE.md");
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");

    /** A hint written by hand: at the start of the text or after ". ", "; ", ", " or " · ", a key word and a colon. */
    private static final Pattern HAND_HINT = Pattern.compile("(?i)(?:^|[.;,·] )(left-click|right-click|click|double-click|shift-click"
            + "|shift-right-click|ctrl-click|ctrl\\+shift-click|alt-click|scroll|wheel|drag|shift|ctrl|right|sneak \\+ right-click"
            + "|shift \\+ right-click)\\s*:");
    /** The old two-hints-in-a-sentence forms the issue names. */
    private static final Pattern OLD_FORMS = Pattern.compile("(?i)click for the next|right-click for the one before|click next, right-click back"
            + "|click / right-click|left-click:");
    /** A hint call in the code with a lang key: {@code .rightClick(P + "row.toggle")}, {@code .click("tooltip.x.use")}. */
    private static final Pattern CALL = Pattern.compile("\\.(click|doubleClick|rightClick|sneakRightClick|shiftClick|shiftRightClick"
            + "|ctrlClick|ctrlShiftClick|scroll|drag|altClick)\\((?:[\\w.]+ \\+ (?:\\([^\"]*)?)?\"([a-z_.]+)\"");

    /** True when the source names a screen's lang segment, like {@code "rift_magnet"} or {@code .rift_magnet.}. */
    private static boolean namesScreen(String text, String segment) {
        return Pattern.compile("[\".]" + Pattern.quote(segment) + "[\".]").matcher(text).find();
    }

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
    }

    /** Lang stand-in for the unit test: the template gets its English text, an effect key stays as it is. */
    private static String fake(String key, Object[] args) {
        for (Key k : Key.values())
            if (k.template().equals(key)) return KeyHints.englishTemplate(k).formatted(args);
        return args.length == 0 ? key : key + Arrays.toString(args);
    }

    // ------------------------------------------------------------------ the helper

    @Test
    void linesComeInTheGuideOrderWhateverTheCallOrder() {
        List<String> lines = KeyHints.of().altClick("lock").shiftClick("ten").rightClick("back").click("next").lines(KeyHintsTest::fake);
        assertEquals(List.of("Click: next", "Right-click: back", "Shift-click: ten", "Alt-click: lock"), lines);
    }

    @Test
    void effectArgumentsReachTheEffect() {
        assertEquals(List.of("Click: " + KeyHints.STEPS + "[1]", "Shift-click: " + KeyHints.STEPS + "[10]"),
                KeyHints.of().shiftClick(KeyHints.STEPS, 10).click(KeyHints.STEPS, 1).lines(KeyHintsTest::fake));
    }

    @Test
    void cycleIsNextAndBack() {
        KeyHints c = KeyHints.cycle();
        assertEquals(List.of(Key.CLICK, Key.RIGHT_CLICK), c.keys());
        assertEquals(List.of("Click: " + KeyHints.NEXT, "Right-click: " + KeyHints.BACK), c.lines(KeyHintsTest::fake));
    }

    @Test
    void oneHintPerKey() {
        assertThrows(IllegalArgumentException.class, () -> KeyHints.of().click("a").click("b"));
        assertTrue(KeyHints.of().isEmpty());
    }

    @Test
    void formatCheck() {
        assertTrue(KeyHints.wellFormed("Shift-click: steps of 10"));
        assertTrue(KeyHints.wellFormed("Ctrl+Shift-click: all of it"));
        assertTrue(KeyHints.wellFormed("Sneak + right-click: show flows in the world"));
        assertEquals(Key.CTRL_SHIFT_CLICK, KeyHints.keyOf("Ctrl+Shift-click: all of it"));
        assertEquals(Key.SHIFT_RIGHT_CLICK, KeyHints.keyOf("Shift-right-click: paste yours"));
        assertFalse(KeyHints.wellFormed("Click: next mode."), "no full stop");
        assertFalse(KeyHints.wellFormed("Click: next. Right-click: back"), "one hint per line");
        assertFalse(KeyHints.wellFormed("Click: next · right-click: back"), "one hint per line");
        assertFalse(KeyHints.wellFormed("Shift: steps of 10"), "Shift-click, not Shift");
        assertFalse(KeyHints.wellFormed("Left-click: next"), "Click, not Left-click");
        assertFalse(KeyHints.wellFormed("Click: "), "an effect");
        assertTrue(KeyHints.wellFormedRow("Shift-click: a stack · Alt-click: lock a slot"));
        assertFalse(KeyHints.wellFormedRow("Alt-click: lock a slot · Shift-click: a stack"), "order");
        assertTrue(KeyHints.inOrder(List.of(Key.CLICK, Key.SCROLL)));
        assertFalse(KeyHints.inOrder(List.of(Key.SCROLL, Key.CLICK)));
    }

    /** The order in the code is the order the style guide writes down. */
    @Test
    void guideListsTheSameOrder() throws IOException {
        String guide = Files.readString(GUIDE).replace("\r\n", "\n");
        Matcher m = Pattern.compile("Key hints always in this order: \\*\\*([^*]+)\\*\\*").matcher(guide);
        assertTrue(m.find(), "STYLE-GUIDE.md lost its key hint order line");
        List<String> words = Arrays.stream(m.group(1).replace("\n", " ").split(",")).map(String::trim).toList();
        assertEquals(Arrays.stream(Key.values()).map(k -> k.word).toList(), words);
    }

    // ------------------------------------------------------------------ the lang file

    @Test
    void everyKeyHasItsTemplate() throws IOException {
        JsonObject l = lang();
        for (Key k : Key.values()) {
            assertTrue(l.has(k.template()), "missing " + k.template());
            assertEquals(KeyHints.englishTemplate(k), l.get(k.template()).getAsString(), k.template());
        }
        for (String shared : List.of(KeyHints.NEXT, KeyHints.BACK, KeyHints.STEPS, KeyHints.LOCATE))
            assertTrue(l.has(shared), "missing " + shared);
    }

    /** A line that writes a key hint itself must be exactly one hint (or a " · " status row) in the guide's form. */
    @Test
    void noHandWrittenHintsInAnotherForm() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : lang().entrySet()) {
            String key = e.getKey(), v = e.getValue().getAsString();
            if (key.startsWith(KeyHints.TEMPLATE_PREFIX)) continue;
            if (OLD_FORMS.matcher(v).find()) bad.add(key + " = " + v);
            else if (HAND_HINT.matcher(v).find() && !KeyHints.wellFormed(v) && !KeyHints.wellFormedRow(v)) bad.add(key + " = " + v);
        }
        assertTrue(bad.isEmpty(), "write key hints as one \"Key: effect\" line through KeyHints (STYLE-GUIDE section 3):\n"
                + String.join("\n", bad));
    }

    /**
     * Every effect the code hands to KeyHints is a short effect: it exists, has no full stop and holds no second hint.
     * Keys built from a prefix are matched by their ending.
     */
    @Test
    void effectsAreShort() throws IOException {
        JsonObject l = lang();
        List<String> bad = new ArrayList<>();
        int seen = 0;
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                String text = Files.readString(p);
                if (!text.contains("KeyHints")) continue;
                Matcher m = CALL.matcher(text);
                while (m.find()) {
                    String k = m.group(2);
                    List<String> hits = l.keySet().stream().filter(x -> x.equals(k) || x.endsWith("." + k)).toList();
                    // a prefix + ending: keep the keys of the screens this file names ("rift_magnet", "...rift_magnet.")
                    List<String> own = hits.stream().filter(h -> h.equals(k) || namesScreen(text, h.split("\\.")[2])).toList();
                    if (hits.isEmpty()) bad.add(p.getFileName() + ": no lang key for " + k);
                    else if (own.isEmpty()) {
                        if (hits.stream().noneMatch(h -> KeyHints.wellFormed("Click: " + l.get(h).getAsString())))
                            bad.add(p.getFileName() + ": " + k + " = " + l.get(hits.getFirst()).getAsString());
                    }
                    for (String h : own) {
                        String v = l.get(h).getAsString();
                        if (!KeyHints.wellFormed("Click: " + v)) bad.add(p.getFileName() + ": " + h + " = " + v);
                    }
                    seen++;
                }
            }
        }
        assertTrue(seen > 30, "found only " + seen + " hint calls; did the call pattern change?");
        assertTrue(bad.isEmpty(), "a hint effect is a short phrase, no full stop:\n" + String.join("\n", bad));
    }
}

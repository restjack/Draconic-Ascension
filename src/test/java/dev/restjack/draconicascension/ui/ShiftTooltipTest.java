package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #447: short item tooltips, details with Shift. The rule of {@link ShiftLines} (behind {@code ShiftTooltip}), and a source scan: every DA item or
 * block item tooltip with more than one line goes through it.
 */
class ShiftTooltipTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");

    private static final String HINT = "Hold Shift for details";

    private static ShiftLines<String> twoDetails() {
        return new ShiftLines<String>().add("what").detail("stats").add("stored").detail("hint");
    }

    @Test
    void withoutShiftShortLinesThenTheHint() {
        assertEquals(List.of("what", "stored", HINT), twoDetails().build(false, HINT));
    }

    @Test
    void withShiftShortLinesThenDetails() {
        assertEquals(List.of("what", "stored", "stats", "hint"), twoDetails().build(true, HINT));
    }

    @Test
    void noDetailsNoHint() {
        ShiftLines<String> t = new ShiftLines<String>().add("what");
        assertEquals(List.of("what"), t.build(false, HINT));
        assertEquals(List.of("what"), t.build(true, HINT));
    }

    @Test
    void oneDetailShowsAsItIs() {
        ShiftLines<String> t = new ShiftLines<String>().add("what").detail("hint");
        assertEquals(List.of("what", "hint"), t.build(false, HINT));
    }

    @Test
    void helpersCanAddToTheDetailList() {
        ShiftLines<String> t = new ShiftLines<String>().add("what");
        t.details().addAll(List.of("free", "testing")); // as CreativeTier.tooltip(tip.details(), ...) does
        assertEquals(List.of("what", HINT), t.build(false, HINT));
        assertEquals(List.of("what", "free", "testing"), t.build(true, HINT));
    }

    @Test
    void hintIsInTheLangFile() throws IOException {
        JsonObject l = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertEquals("Hold Shift for details", l.get(ShiftLines.HINT).getAsString());
    }

    @Test
    void serverAndTestsShowEverything() {
        assertTrue(ShiftLines.shiftDown.getAsBoolean(), "without the client, Shift counts as held");
    }

    private static final Pattern METHOD = Pattern.compile("public void appendHoverText\\(([^)]*)\\)\\s*\\{");

    /** The body of the method whose opening brace ends at {@code open}. */
    private static String body(String s, int open) {
        int d = 0;
        for (int i = open - 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '{') d++;
            else if (c == '}' && --d == 0) return s.substring(open, i);
        }
        throw new IllegalStateException("no end");
    }

    /**
     * Every {@code appendHoverText} in DA's code (items and blocks, whose item tooltip it builds) that adds more than
     * one line builds them with {@code ShiftTooltip} and puts them in the tooltip with {@code into}.
     */
    @Test
    void everyLongerTooltipUsesIt() throws IOException {
        List<String> bad = new ArrayList<>();
        int using = 0;
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                String s = Files.readString(p);
                Matcher m = METHOD.matcher(s);
                while (m.find()) {
                    String[] params = m.group(1).split(",");
                    String out = params[params.length == 2 ? 1 : 3].trim().replaceAll(".*\\s", "");
                    String b = body(s, m.end());
                    String where = SRC.relativize(p).toString().replace('\\', '/') + ":" + (s.substring(0, m.start()).chars().filter(c -> c == '\n').count() + 1);
                    if (b.contains("ShiftTooltip()")) {
                        using++;
                        if (!b.contains(".into(" + out)) bad.add(where + " builds a ShiftTooltip but never adds it");
                        if (Pattern.compile("\\b" + Pattern.quote(out) + "\\.(add|accept|addAll)\\(").matcher(b).find())
                            bad.add(where + " adds lines past its ShiftTooltip");
                        continue;
                    }
                    Matcher add = Pattern.compile("\\b" + Pattern.quote(out) + "\\.(add|accept|addAll)\\(|forEach\\(" + Pattern.quote(out)
                            + "|CreativeTier\\.tooltip\\(|KeyHints\\.").matcher(b);
                    int n = 0;
                    while (add.find()) n++;
                    if (n > 1) bad.add(where + " adds " + n + " lines without ShiftTooltip");
                }
            }
        }
        assertTrue(bad.isEmpty(), "item tooltips not in the short / Shift style (#447): " + bad);
        assertTrue(using >= 40, "expected most DA item tooltips to use ShiftTooltip, found " + using);
    }
}

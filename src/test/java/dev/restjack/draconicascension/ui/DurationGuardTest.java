package dev.restjack.draconicascension.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * #146: every time DA shows goes through {@code NumberFormat.duration} (or durationShort, durationTicks, seconds).
 * Fails on a hand-rolled time in code ("5m", "%.1fh", "6:02", a block's own duration helper) and on a lang line that
 * puts the unit after its number ("%s s", "%ss", "every %s h"): pass the formatted time instead.
 */
class DurationGuardTest {
    private static final Path SRC = Path.of("src/main/java");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");

    /** Code that builds a time by hand. */
    private static final Map<Pattern, String> CODE = new LinkedHashMap<>();
    static {
        CODE.put(Pattern.compile("\\+ ?\" ?(s|m|h|d|sec|secs|min|mins|hr|hrs)\""), "a unit glued to a number");
        CODE.put(Pattern.compile("\"[^\"\\n]*%[-0-9.]*[dfs] ?(s|m|h|d|sec|min|hr)\\b[^\"\\n]*\""), "a unit in a format string");
        CODE.put(Pattern.compile("%02d"), "a clock-style time (m:ss)");
        CODE.put(Pattern.compile("static String (duration|mmss|hms|formatLeft|formatTime|formatDuration)\\("), "a block's own time helper");
        CODE.put(Pattern.compile("formatDuration\\(|formatLeft\\("), "an old time helper");
    }

    /** Known fine hits: file name and the matched text. Times of day are not durations. */
    private static final Set<String> ALLOWED = Set.of(
            "SolarLogic.java: %02d", // clock(): the world time of day, "09:24"
            "CelestialLogic.java: %02d", // the time of day it warps to
            "SensorView.java: %02d", // window hours, "06:00"
            "RiftListLogic.java: + \"s\"", // plural of a word
            "SolarScreen.java: + \" m\"" // a distance in metres
    );

    /** A lang value with a time unit right after a number argument. */
    private static final Pattern LANG_UNIT = Pattern.compile("%(\\d\\$)?s ?(s|sec|secs|seconds?|min|mins|minutes?|h|hrs?|hours?|ticks?)(?![\\w/])");

    @Test
    void noHandRolledTimesInCode() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                if (p.endsWith(Path.of("ui", "NumberFormat.java"))) continue;
                String name = p.getFileName().toString();
                String text = Files.readString(p);
                CODE.forEach((rule, why) -> {
                    Matcher m = rule.matcher(text);
                    while (m.find()) {
                        String hit = name + ": " + m.group();
                        if (ALLOWED.contains(hit)) continue;
                        bad.add(SRC.relativize(p) + ": " + m.group() + "  (" + why + ")");
                    }
                });
            }
        }
        assertEquals(List.of(), bad, "use NumberFormat.duration / durationShort / durationTicks / seconds (#146)");
    }

    @Test
    void noTimeUnitsAfterNumbersInLang() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG, StandardCharsets.UTF_8)).getAsJsonObject();
        List<String> bad = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : lang.entrySet()) {
            String v = e.getValue().getAsString();
            if (LANG_UNIT.matcher(v).find()) bad.add(e.getKey() + " = " + v);
        }
        assertEquals(List.of(), bad, "pass NumberFormat.duration(...) as the argument; the unit comes from it (#146)");
    }
}

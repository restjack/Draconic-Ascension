package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #102: never show a state by colour alone. Each state has its own icon (tick, hourglass, cross) next to its word, and
 * screens outside the {@code ui} package take state colours only through the shared parts that add the icon:
 * {@code StatusBox.paint} (a line), {@code StatusBox.word} (a word that names the state), or {@code StatusBox.argb}
 * with {@code StatusBox.prefixed} / {@code StatusBox.icon} for hand-drawn text.
 */
class StatusColourTest {
    private static final Path SRC = Path.of("src/main/java");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");

    /** The raw colour, without the icon. */
    private static final Pattern RAW = Pattern.compile("StatusBox\\.colour\\(");
    /** A state colour for hand-drawn text: the same file must add the icon. */
    private static final Pattern HAND = Pattern.compile("StatusBox\\.argb\\(|\\.state\\(\\)\\.colour\\(|StatusState\\.[A-Z]+\\.colour\\(");
    private static final Pattern ICON = Pattern.compile("StatusBox\\.(prefixed|icon|paint)\\(");

    /** Screens not moved yet, with the issue that moves them. */
    private static final Set<String> LATER = Set.of(
            "CoreMonitorGui.java" // the Core Monitor is being reworked in #123: its status line gets the icon there
    );

    @Test
    void everyStateHasItsOwnIcon() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        Set<String> icons = new HashSet<>();
        for (StatusState s : StatusState.values()) {
            assertTrue(lang.has(s.icon()), s.icon());
            String icon = lang.get(s.icon()).getAsString();
            assertFalse(icon.isBlank(), s.icon());
            assertTrue(icons.add(icon), "two states share the icon " + icon);
            assertNotEquals(lang.get(s.key()).getAsString(), icon);
        }
        assertEquals(StatusState.WORD_PREFIX + "icon.working", StatusState.WORKING.icon());
    }

    @Test
    void screensDoNotShowAStateByColourAlone() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                if (p.getParent().endsWith(Path.of("draconicascension", "ui"))) continue;
                String name = p.getFileName().toString();
                if (LATER.contains(name)) continue;
                String text = Files.readString(p);
                if (RAW.matcher(text).find()) bad.add(name + ": StatusBox.colour (use paint, word, or argb with prefixed)");
                if (HAND.matcher(text).find() && !ICON.matcher(text).find()) bad.add(name + ": a state colour with no StatusBox.prefixed / icon / paint");
            }
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void laterListStillNeeded() throws IOException {
        // drop a name from LATER once its screen is moved, so the guard covers it again
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> LATER.contains(f.getFileName().toString())).toList())
                assertTrue(RAW.matcher(Files.readString(p)).find() || HAND.matcher(Files.readString(p)).find(),
                        p.getFileName() + " no longer needs its LATER entry");
        }
    }

    @Test
    void catalystAlertsReadAsStates() {
        assertEquals(StatusState.STOPPED, dev.restjack.draconicascension.catalyst.CatalystLogic.alertState(dev.restjack.draconicascension.catalyst.CatalystLogic.BAD));
        assertEquals(StatusState.WAITING, dev.restjack.draconicascension.catalyst.CatalystLogic.alertState(dev.restjack.draconicascension.catalyst.CatalystLogic.WARN));
        assertNull(dev.restjack.draconicascension.catalyst.CatalystLogic.alertState(dev.restjack.draconicascension.catalyst.CatalystLogic.INFO));
    }
}

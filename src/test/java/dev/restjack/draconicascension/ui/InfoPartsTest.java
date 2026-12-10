package dev.restjack.draconicascension.ui;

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
 * #256: every Info window holds the three parts of STYLE-GUIDE "Side buttons": what the block does (its text), its
 * numbers (a {@code StatRows} card, {@code SidePanel#stats}) and the Guide button ({@code SidePanel#guide}). Checks every
 * Info window in the code has the Guide button on a page that exists, and that the four the issue found (Celestial
 * Manipulator, Compact Generator, Fusion Conductor, Compact Core) have text and numbers too.
 */
class InfoPartsTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path GUIDE = Path.of("src/main/resources/assets/draconicevolution/guides/draconicevolution/guide");
    /** A SidePanel Info window being built: {@code <panel>.info(tk|TOOLKIT, root, ...}, with what comes before it in the statement. */
    private static final Pattern INFO = Pattern.compile("([;{}])([^;{}]*?)\\.info\\((?:tk|TOOLKIT),");
    private static final Pattern GUIDE_CALL = Pattern.compile("\\.guide\\((\"(\\w+)\"|lang)\\)");

    private static List<Path> sources() throws IOException {
        try (Stream<Path> files = Files.walk(SRC)) {
            return files.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
    }

    @Test
    void everyInfoWindowHasTheGuideButton() throws IOException {
        List<String> bad = new ArrayList<>();
        int found = 0;
        for (Path p : sources()) {
            if (p.endsWith("SidePanel.java")) continue;
            String text = Files.readString(p);
            Matcher m = INFO.matcher(text);
            while (m.find()) {
                found++;
                String where = SRC.relativize(p) + ": " + m.group(2).strip();
                Matcher g = GUIDE_CALL.matcher(m.group(2));
                if (!g.find()) bad.add(where + " has no .guide(...)");
                else if (g.group(2) != null && GuidePages.page(g.group(2)) == null) bad.add(where + ": no guide page for " + g.group(2));
            }
        }
        assertEquals(List.of(), bad);
        assertTrue(found >= 15, "found only " + found + " Info windows: the pattern no longer matches the code");
    }

    /** The gadget views pass their lang name ({@code GadgetView.lang}) to {@code guide}: each one names a guide page. */
    @Test
    void everyGadgetViewHasAGuidePage() throws IOException {
        Pattern sup = Pattern.compile("super\\((?:pos|BlockPos\\.ZERO), \"(\\w+)\"\\)");
        List<String> names = new ArrayList<>();
        try (Stream<Path> files = Files.list(SRC.resolve("gadget/client"))) {
            for (Path p : files.toList()) {
                Matcher m = sup.matcher(Files.readString(p));
                while (m.find()) names.add(m.group(1));
            }
        }
        assertTrue(names.containsAll(List.of("compact_core", "dislocator_pedestal", "dislocator_tablet", "rift_magnet", "sensor", "weave")), names.toString());
        for (String n : names) assertNotNull(GuidePages.page(n), n);
    }

    @Test
    void everyGuidePageExistsAndOnlyListedPagesOpen() {
        for (String screen : GuidePages.screens()) {
            String page = GuidePages.page(screen);
            assertTrue(Files.exists(GUIDE.resolve(page)), screen + ": " + page);
            assertTrue(GuidePages.known(page));
        }
        assertNull(GuidePages.page("nothing"));
        assertFalse(GuidePages.known(null));
        assertFalse(GuidePages.known("../../secret.md"));
        assertFalse(GuidePages.known("machines/not_a_page.md"));
    }

    /** The four Info windows of the issue: their text, a stats card and the Guide button. */
    @Test
    void theFourIssueScreensHaveAllThreeParts() throws IOException {
        for (String f : List.of("celestial/client/CelestialScreen.java", "generator/client/GeneratorScreen.java",
                "fusion/FusionConductorGui.java", "gadget/client/CompactCoreView.java")) {
            String text = Files.readString(SRC.resolve(f));
            boolean stats = f.contains("CompactCore") ? text.contains("boolean hasInfoStats()") && text.contains("return true;") : text.contains(".stats(");
            assertTrue(stats, f + ": no numbers (stats card) in Info");
            assertTrue(f.contains("CompactCore") ? text.contains("infoTip()") : text.contains("info.what") || text.contains(".what\""), f + ": no what-it-does text in Info");
        }
        String gadget = Files.readString(SRC.resolve("gadget/client/GadgetView.java"));
        assertTrue(gadget.contains("if (hasInfoStats()) info.stats(this::infoStats);"), "GadgetView passes a view's numbers to its Info window");
    }

    @Test
    void contentHeightIsTextThenStatsCard() {
        assertEquals(50, InfoHeight.content(50, 0));
        assertEquals(InfoHeight.ROW * 3 + 6, InfoHeight.stats(3));
        assertEquals(50 + InfoHeight.STATS_GAP + InfoHeight.stats(3), InfoHeight.content(50, 3));
        assertEquals(InfoHeight.stats(2), InfoHeight.content(0, 2), "no text: no gap above the card");
    }

    @Test
    void theGuideWordsAreInTheLangFile() throws IOException {
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        for (String k : List.of("guide", "guide.info", "guide.opening", "guide.no_server"))
            assertTrue(lang.contains("\"ui.draconicascension.side." + k + "\""), k);
    }
}

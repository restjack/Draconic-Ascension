package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #282: {@link ScreenClock} stands still in export mode and is the real time otherwise, and screen code (the ui and
 * client packages, the Gui / Screen classes and the Render* classes, whose item renderers draw in screens) reads the
 * time only through it, so the screen export gives byte-identical shots.
 */
class ScreenClockTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");

    @AfterEach
    void live() {
        ScreenClock.fix(false);
    }

    @Test
    void liveOutsideExportMode() {
        assertFalse(ScreenClock.fixed());
        long before = System.currentTimeMillis();
        long now = ScreenClock.millis();
        assertTrue(now >= before && now <= System.currentTimeMillis());
        assertEquals(123_456_789L, ScreenClock.ticks(123_456_789L));
        assertEquals(77, ScreenClock.ticks(77));
        assertEquals(0.4F, ScreenClock.partialTick(0.4F));
    }

    @Test
    void fixedInExportMode() {
        ScreenClock.fix(true);
        assertTrue(ScreenClock.fixed());
        assertEquals(ScreenClock.FIXED_MILLIS, ScreenClock.millis());
        assertEquals(ScreenClock.FIXED_MILLIS, ScreenClock.millis()); // still, however much real time passes
        assertEquals(ScreenClock.FIXED_TICKS, ScreenClock.ticks(123_456_789L));
        assertEquals(ScreenClock.FIXED_TICKS, ScreenClock.ticks(77));
        assertEquals(0F, ScreenClock.partialTick(0.4F));
        ScreenClock.fix(false);
        assertEquals(77, ScreenClock.ticks(77));
    }

    /** #376: the End-portal starfield's shader time moves in normal play and stands still in export (shot) mode. */
    @Test
    void shaderTime() {
        assertEquals((30_000L % 24000L + 0.5F) / 24000F, ScreenClock.shaderTime(30_000L, 0.5F));
        assertTrue(ScreenClock.shaderTime(1001L, 0.25F) != ScreenClock.shaderTime(1000L, 0.75F));
        ScreenClock.fix(true);
        float still = ScreenClock.shaderTime(1000L, 0.75F);
        assertEquals(ScreenClock.FIXED_TICKS / 24000F, still);
        assertEquals(still, ScreenClock.shaderTime(987_654L, 0.1F));
    }

    /** Raw time sources. A tick source is fine when the same line hands it to {@code ScreenClock.ticks} / {@code partialTick}. */
    private static final Pattern WALL = Pattern.compile("System\\.currentTimeMillis\\(|System\\.nanoTime\\(|Util\\.getMillis\\(|Util\\.getNanos\\(|Blaze3D\\.getTime\\(|glfwGetTime\\(");
    private static final Pattern TICKS = Pattern.compile("TimeKeeper\\.get(Client|Server)Tick\\(|\\.getGameTime\\(\\)|elapsedTicks|getDeltaTracker\\(\\)");
    /**
     * Not drawing code: the picture cache's saved times, the bad-packet log's quiet time. ScreenExport sets the library
     * clocks for the export. The FPS bench (#223) measures real frame times, so it must read the real clock.
     */
    private static final Set<String> EXEMPT = Set.of("ui/ScreenClock.java", "picture/client/PictureStore.java", "client/JsonNetClient.java",
            "monitor/client/ScreenExport.java", "bench/client/ClientBench.java");

    @Test
    void screenCodeReadsTheTimeOnlyThroughScreenClock() throws IOException {
        List<String> bad = new ArrayList<>();
        List<Path> files;
        try (Stream<Path> all = Files.walk(SRC)) {
            files = all.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
        int checked = 0;
        for (Path p : files) {
            String rel = SRC.relativize(p).toString().replace('\\', '/');
            boolean screen = rel.startsWith("ui/") || rel.contains("/client/") || rel.startsWith("client/") || rel.endsWith("Gui.java") || rel.endsWith("Screen.java")
                    || p.getFileName().toString().startsWith("Render");
            if (!screen || EXEMPT.contains(rel)) continue;
            checked++;
            String[] lines = Files.readString(p).split("\r?\n");
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i].strip();
                if (line.startsWith("*") || line.startsWith("//") || line.startsWith("/*")) continue;
                if (WALL.matcher(line).find()) bad.add(rel + ":" + (i + 1) + " " + line);
                else if (TICKS.matcher(line).find() && !line.contains("ScreenClock.ticks(") && !line.contains("ScreenClock.partialTick(")) bad.add(rel + ":" + (i + 1) + " " + line);
            }
        }
        assertTrue(checked > 100, "only " + checked + " screen files found");
        assertEquals(List.of(), bad, "use ScreenClock (#282)");
    }
}

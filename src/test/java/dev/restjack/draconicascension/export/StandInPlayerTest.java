package dev.restjack.draconicascension.export;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #418: every screen-export stand-in player is made by {@code export.client.StandInPlayer.allocate}, which fills the
 * fields a real player never leaves null. A source check: only StandInPlayer may call Unsafe's
 * {@code allocateInstance} on anything that is a player, and its {@code allocate} always runs {@code fill}.
 */
class StandInPlayerTest {
    private static final Path MAIN = Path.of("src/main/java");
    private static final Path STAND_IN = MAIN.resolve("dev/restjack/draconicascension/export/client/StandInPlayer.java");
    /** Classes that allocate something other than a player (a level): FusionShots' FakeLevel. */
    private static final List<String> LEVEL_ONLY = List.of("FusionShots.java");

    @Test
    void onlyStandInPlayerAllocatesWithoutAConstructor() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                if (p.equals(STAND_IN)) continue;
                String text = Files.readString(p);
                if (!text.contains("allocateInstance")) continue;
                if (LEVEL_ONLY.contains(p.getFileName().toString()) && !text.matches("(?s).*allocateInstance[^;]*Player.*")) continue;
                bad.add(MAIN.relativize(p) + ": makes an object with Unsafe; stand-in players come from StandInPlayer.allocate (#418)");
            }
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void allocateFillsThePlayer() throws IOException {
        String text = Files.readString(STAND_IN);
        int start = text.indexOf("public static <T extends Player> T allocate(");
        assertTrue(start >= 0, "StandInPlayer.allocate is gone");
        String body = text.substring(start, text.indexOf("\n    }\n", start));
        assertTrue(body.contains("fill(player)"), "allocate must fill the player");
        int fill = text.indexOf("public static void fill(Player player)");
        assertTrue(fill >= 0, "StandInPlayer.fill is gone");
        String fillBody = text.substring(fill, text.indexOf("\n    }\n", fill));
        assertTrue(fillBody.contains("StandInFields.fill(player, Entity.class"), "fill must run StandInFields up to Entity");
    }

    @Test
    void theExportStandInsUseIt() throws IOException {
        for (String f : List.of("monitor/client/ScreenExport.java", "laserdrill/client/LaserShots.java")) {
            String text = Files.readString(MAIN.resolve("dev/restjack/draconicascension/" + f));
            assertTrue(text.contains("StandInPlayer.allocate("), f + " makes its stand-in player without StandInPlayer.allocate");
        }
    }
}

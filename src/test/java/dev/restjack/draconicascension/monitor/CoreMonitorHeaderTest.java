package dev.restjack.draconicascension.monitor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #159: the Core Monitor header is the title only (#100 rule); the panel size is on the Info page. */
class CoreMonitorHeaderTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path GUI = Path.of("src/main/java/dev/restjack/draconicascension/monitor/CoreMonitorGui.java");
    private static final String P = "screen.draconicascension.core_monitor.";

    @Test
    void headerIsTheTitleOnly() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertEquals("Monitor", lang.get(P + "title").getAsString());
        assertTrue(lang.get(P + "info.row.screen.value").getAsString().contains("%s×%s"), "the size row has width and height");
        String gui = Files.readString(GUI);
        assertTrue(gui.contains("tr(\"title\")"), "the header has no size args");
        // #272: a row of the Info window's stats card
        assertTrue(gui.contains("tr(\"info.row.screen.value\", size[0], size[1])"), "the Info page shows the size");
    }
}

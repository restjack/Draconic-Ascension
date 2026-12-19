package dev.restjack.draconicascension.quarry.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.FontWidths;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #599: with XP off on the server, the Modules page's XP Collector row reads "XP off on this server" across
 * its name and cost columns ({@link QuarryScreen#MOD_OFF_W}), in both fonts, and the tooltip says why.
 */
class QuarryModuleXpOffTextTest {
    private static final String P = "screen.draconicascension.quarry.module.xp_collector";

    @Test
    void offRowText() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        assertEquals("XP off on this server", lang.get(P + ".server_off").getAsString());
        assertTrue(lang.has(P + ".server_off.info"), "the tooltip line");
        String row = lang.get(P + ".server_off").getAsString();
        for (ToIntFunction<String> font : List.<ToIntFunction<String>>of(FontWidths::pixel, FontWidths::smooth))
            assertTrue(font.applyAsInt(row) <= QuarryScreen.MOD_OFF_W, "fits: " + font.applyAsInt(row) + " > " + QuarryScreen.MOD_OFF_W);
    }
}

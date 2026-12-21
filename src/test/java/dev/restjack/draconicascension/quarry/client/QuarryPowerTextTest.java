package dev.restjack.draconicascension.quarry.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.FontWidths;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #520 option 4: the Jobs tab card's power line ("Power None: 888k OP/t, 888k in", the line Jade and the Remote show
 * too) and its low-power warning with the longest store time fit the card's line in both fonts (the smooth font at GUI
 * scales 1 to 3, {@link FontWidths#smooth}).
 */
class QuarryPowerTextTest {
    private static final JsonObject LANG;

    static {
        try {
            LANG = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String lang(String key) {
        assertTrue(LANG.has(key), "missing " + key);
        return LANG.get(key).getAsString();
    }

    @Test
    void cardPowerLinesFit() {
        QuarryJobLayout l = new QuarryJobLayout(QuarryScreen.X, QuarryScreen.CW, QuarryScreen.PAGE_Y, QuarryScreen.BUTTONS_Y);
        int room = l.lines[3].w();
        String info = "info.draconicascension.quarry.";
        List<String> lines = new ArrayList<>();
        for (String level : new String[]{"ok", "low", "none"})
            lines.add(lang(info + "power.line").replace("%1$s", lang(info + "power.level." + level)).replace("%2$s", "888k OP/t").replace("%3$s", "888k"));
        lines.add(lang("screen.draconicascension.quarry.card.warn.power.lasts").replace("%s", "23 h 59 min"));
        lines.add(lang("screen.draconicascension.quarry.card.warn.power"));
        List<String> bad = new ArrayList<>();
        for (ToIntFunction<String> font : List.<ToIntFunction<String>>of(FontWidths::pixel, FontWidths::smooth))
            for (String s : lines) if (font.applyAsInt(s) > room) bad.add("\"" + s + "\": " + font.applyAsInt(s) + " px, room " + room);
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }
}

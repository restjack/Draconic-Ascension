package dev.restjack.draconicascension.fusion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.RedstoneControl;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #114, Fusion Conductor consistency pass: its lang keys live in DA's namespace, every key the screen asks for exists,
 * and the switch words, lock label and batch text fit their places (Minecraft's default font widths, worst cases).
 */
class FusionConductorScreenTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final String K = "screen.draconicascension.fusion_conductor.";
    private static final JsonObject LANG;

    static {
        try {
            LANG = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Minecraft's default font: advance widths of the ASCII glyphs (as RiftListLayoutTest); anything else counted as 9. */
    static int width(String s) {
        int w = 0;
        for (char c : s.toCharArray()) {
            if (c > 126) w += 9;
            else w += switch (c) {
                case ' ', '"', '(', ')', '*', 'I', '[', ']', 't', '{', '}' -> 4;
                case '!', '\'', ',', '.', ':', ';', 'i', '|' -> 2;
                case '`', 'l' -> 3;
                case '<', '>', 'f', 'k' -> 5;
                case '@', '~' -> 7;
                default -> 6;
            };
        }
        return w;
    }

    private static String tr(String key, Object... args) {
        assertTrue(LANG.has(key), "missing " + key);
        return String.format(Locale.ROOT, LANG.get(key).getAsString(), args);
    }

    @Test
    void noFusionConductorKeyLeftInDeNamespace() throws IOException {
        for (String k : LANG.keySet()) {
            assertFalse(k.startsWith("gui.draconicevolution.fusion_conductor"), k);
            assertFalse(k.startsWith("fusion_conductor.draconicevolution"), k);
        }
        for (String f : new String[]{"fusion/FusionConductorGui.java", "fusion/TileFusionConductor.java", "fusion/FusionConductor.java",
                "fusion/FusionShots.java", "compat/DAJade.java"}) {
            String src = Files.readString(SRC.resolve(f));
            assertFalse(src.contains("\"gui.draconicevolution.fusion_conductor"), f);
            assertFalse(src.contains("\"fusion_conductor.draconicevolution."), f);
        }
    }

    /** Every TOOLKIT.translate("...") and LANG + "..." the screen uses has an en_us line. */
    @Test
    void everyScreenKeyExists() throws IOException {
        String gui = Files.readString(SRC.resolve("fusion/FusionConductorGui.java"));
        Matcher m = Pattern.compile("(?:TOOLKIT\\.translate\\(|LANG \\+ )\"([a-z_.]*[a-z_])\"").matcher(gui);
        int n = 0;
        while (m.find()) {
            n++;
            assertTrue(LANG.has(K + m.group(1)), "missing " + K + m.group(1));
        }
        assertTrue(n > 30, "keys found: " + n);
        for (String w : new String[]{"auto_craft", "push_output", "power_injectors", "inj.single", "inj.stack"})
            assertTrue(LANG.has(K + "word." + w), w);
        for (String l : new String[]{"core", "crafting", "empty", "loaded", "foreign", "charge"})
            assertTrue(LANG.has(K + "legend." + l), l);
    }

    @Test
    void switchWordsFitTheirColumns() {
        int col1 = FusionConductorGui.SWITCH_COL1_W - 16 - 3, col2 = FusionConductorGui.SWITCH_COL2_W - 16 - 3;
        for (String w : new String[]{"auto_craft", "power_injectors"}) assertTrue(width(tr(K + "word." + w)) <= col1, w);
        for (RedstoneControl.Mode mode : RedstoneControl.CONDUCTOR.modes())
            assertTrue(width(tr(mode.key())) <= col1, mode.key());
        for (String w : new String[]{"push_output", "inj.single", "inj.stack"}) assertTrue(width(tr(K + "word." + w)) <= col2, w);
        assertTrue(width(tr("ui.draconicascension.locate")) <= col2, "Locate");
        // the two columns sit right of the player inventory (5 + 162 + 5) and end at the right margin
        assertEquals(320 - 5 - (5 + 162 + 5), FusionConductorGui.SWITCH_COL1_W + FusionConductorGui.SWITCH_COL2_W);
    }

    @Test
    void lockLabelAndBatchFit() {
        assertTrue(width(tr(K + "lock.label.any")) <= FusionConductorGui.LOCK_LABEL_W);
        assertTrue(width(tr(K + "lock.label.locked")) <= FusionConductorGui.LOCK_LABEL_W);
        assertTrue(width(tr(K + "lock.none")) <= FusionConductorGui.LOCK_LABEL_W);
        int max = TileFusionConductor.BATCH_MAX;
        assertTrue(width(tr(K + "batch.left_of", max, max)) <= FusionConductorGui.BATCH_TEXT_W, "Batch: max/max");
        assertTrue(width(tr(K + "batch.off")) <= FusionConductorGui.BATCH_TEXT_W);
        // lock (18) + label + batch - text + (12 + 1 + text + 1 + 12) end left of the live view (75 px square at the right)
        int end = 28 + 18 + 3 + FusionConductorGui.LOCK_LABEL_W + 3 + 12 + 1 + FusionConductorGui.BATCH_TEXT_W + 1 + 12;
        assertTrue(end <= 320 - 5 - 75 - 2, "batch row ends at " + end);
    }
}

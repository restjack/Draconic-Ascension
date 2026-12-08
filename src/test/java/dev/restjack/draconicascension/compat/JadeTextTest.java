package dev.restjack.draconicascension.compat;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Jade lines stay on one short row (the owner: the vault's side line ran across the whole top of a 1440p screen). */
class JadeTextTest {
    private static JsonObject lang;

    @BeforeAll
    static void load() throws IOException {
        lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static String tr(String key) {
        assertTrue(lang.has(key), "missing " + key);
        return lang.get(key).getAsString();
    }

    private static final String[] DIRS = {"front", "back", "left", "right", "top", "bottom"};
    private static final String[] MODES = {"off", "insert", "extract", "both"};
    private static final int[] GROUPS = {3, 1, 2, 0};

    private static String sides(int... modes) {
        String[] letters = new String[6], words = new String[4];
        for (int i = 0; i < 6; i++) letters[i] = tr("vault.draconicascension.side." + DIRS[i] + ".short");
        for (int m = 0; m < 4; m++) words[m] = tr("vault.draconicascension.mode." + MODES[m] + ".short");
        return JadeText.compactSides(tr("jade.draconicascension.rift_vault.sides"), modes, letters, words, GROUPS,
                tr("jade.draconicascension.rift_vault.sides.all"));
    }

    @Test
    void sidesAreGroupedByMode() {
        // by relative side (run 2f): front, back, left, right, top, bottom
        assertEquals("Sides: Both (all)", sides(3, 3, 3, 3, 3, 3));
        assertEquals("Sides: Both F B · In L · Out R T · Off Bot", sides(3, 3, 1, 2, 2, 0));
        assertEquals("Sides: Both B · In F", sides(1, 3));
        assertEquals("Sides: Off (all)", sides(0, 0, 0, 0, 0, 0));
    }

    @Test
    void everySideMixFitsOneRow() {
        int[] m = new int[6];
        int longest = 0;
        for (int code = 0; code < 4096; code++) {
            for (int i = 0; i < 6; i++) m[i] = code >> (2 * i) & 3;
            longest = Math.max(longest, sides(m).length());
        }
        assertTrue(longest <= JadeText.MAX_CHARS, "longest side line " + longest);
    }

    @Test
    void fitCutsWithAnEllipsis() {
        assertEquals("Steve", JadeText.fit("Steve", 28));
        assertEquals("ab...", JadeText.fit("abcdefgh", 5), "the shared \"...\" mark, not \"…\" (#153)");
        assertEquals("ab...", JadeText.fit("ab   cdefgh", 6), "trailing spaces dropped before the mark");
        assertEquals("", JadeText.fit(null, 5));
        assertEquals(28, JadeText.fit("x".repeat(40), 28).length());
    }

    /** The vault's lines with the widest values they can get. */
    @Test
    void vaultLinesFitWithWorstCaseValues() {
        Map<String, Object[]> worst = Map.of(
                "jade.draconicascension.rift_vault.channel", new Object[]{"x".repeat(32)},
                "jade.draconicascension.rift_vault.key", new Object[]{"Light Gray/Light Gray/Light Gray", "Personal"},
                "jade.draconicascension.rift_vault.key_owner", new Object[]{JadeText.fit("x".repeat(40), JadeText.NAME_CHARS)},
                "jade.draconicascension.rift_vault.size", new Object[]{"Draconic", 180, 16},
                "jade.draconicascension.rift_vault.fill", new Object[]{180, 180, "100%", "184k"},
                "ui.draconicascension.owner", new Object[]{JadeText.fit("x".repeat(40), JadeText.NAME_CHARS)});
        List<String> wide = new ArrayList<>();
        worst.forEach((k, args) -> {
            String s = String.format(tr(k), args);
            if (s.length() > JadeText.MAX_CHARS) wide.add(s.length() + " " + s);
        });
        for (String k : new String[]{"jade.draconicascension.rift_vault.owner_left", "jade.draconicascension.rift_vault.broken"})
            if (tr(k).length() > JadeText.MAX_CHARS) wide.add(tr(k));
        assertTrue(wide.isEmpty(), "too wide for Jade:\n" + String.join("\n", wide));
    }

    /** Every Jade lang line, with each %s counted as 4 characters (most values are short numbers). */
    @Test
    void jadeLangLinesAreShort() {
        List<String> wide = new ArrayList<>();
        for (String k : lang.keySet()) {
            if (!k.startsWith("jade.")) continue;
            String s = lang.get(k).getAsString().replaceAll("%(\\d\\$)?s", "xxxx").replace("%%", "%");
            if (s.length() > JadeText.MAX_CHARS) wide.add(k + " (" + s.length() + ")");
        }
        assertTrue(wide.isEmpty(), "too wide for Jade:\n" + String.join("\n", wide));
    }
}

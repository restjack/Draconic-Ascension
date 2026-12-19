package dev.restjack.draconicascension.quarry;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.TierColours;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** #603: every formed part's Jade line names the tier, in the tier's colour. */
class QuarryTierTextTest {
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

    private static String word(int tier) {
        return tr("jade.draconicascension.quarry.tier." + QuarryTierText.name(tier));
    }

    @Test
    void theLinesNameEachTier() {
        String part = tr("jade.draconicascension.quarry.part.formed_tier"), controller = tr("jade.draconicascension.quarry.controller.tier");
        String[] words = {"Drake", "Wyvern", "Draconic", "Chaotic", "Creative"};
        for (int t = 0; t < QuarryMath.TIERS; t++) {
            assertEquals(words[t], word(t));
            assertEquals("Part of a " + words[t] + " Crystal Quarry", part.formatted(word(t)));
            assertEquals(words[t] + " Crystal Quarry", controller.formatted(word(t)));
        }
        assertEquals("Not part of a formed Crystal Quarry", tr("jade.draconicascension.quarry.part.loose"), "unformed parts keep their text");
    }

    @Test
    void theTierWordUsesTheSharedPalette() {
        Set<Integer> seen = new HashSet<>();
        for (int t = QuarryMath.DRAKE; t <= QuarryMath.CHAOTIC; t++) {
            int c = QuarryTierText.colour(t);
            assertEquals(TierColours.text(t, true) & 0xFFFFFF, c, "tier " + t);
            assertTrue(ListColours.contrast(0xFF000000 | c, TierColours.DARK_CARD) >= ListColours.MIN_CONTRAST, "tier " + t + " reads on a dark box");
            assertTrue(seen.add(c), "tier " + t + " has its own colour");
        }
        assertEquals(CreativeLook.RGB, QuarryTierText.colour(QuarryMath.CREATIVE), "Creative is the Creative pink");
        assertTrue(seen.add(QuarryTierText.colour(QuarryMath.CREATIVE)));
        assertEquals("drake", QuarryTierText.name(-1));
        assertEquals("creative", QuarryTierText.name(9));
    }
}

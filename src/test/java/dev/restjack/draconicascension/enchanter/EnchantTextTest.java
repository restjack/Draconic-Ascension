package dev.restjack.draconicascension.enchanter;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.Plural;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #433: the Enchanter picker's description keys and rarity words, and their lang lines. */
class EnchantTextTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");

    @Test
    void keys() {
        assertEquals("screen.draconicascension.enchanter.desc.minecraft.sharpness", EnchantText.ownKey("minecraft:sharpness"));
        assertEquals("enchantment.minecraft.sharpness.desc", EnchantText.commonKey("minecraft:sharpness"));
        assertEquals("enchantment.somemod.zap.desc", EnchantText.commonKey("somemod:zap"));
        assertEquals("minecraft", EnchantText.namespace("sharpness"));
        assertEquals("somemod", EnchantText.namespace("somemod:zap"));
    }

    @Test
    void rarityFollowsTheAnvilCost() {
        assertEquals("common", EnchantText.rarity(1));
        assertEquals("common", EnchantText.rarity(0));
        assertEquals("uncommon", EnchantText.rarity(2));
        assertEquals("rare", EnchantText.rarity(3));
        assertEquals("rare", EnchantText.rarity(4));
        assertEquals("very_rare", EnchantText.rarity(8));
        assertEquals("very_rare", EnchantText.rarity(20));
    }

    @Test
    void langHasTheWordsAndShortDescriptions() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (String r : new String[]{"common", "uncommon", "rare", "very_rare"})
            assertTrue(lang.has("screen.draconicascension.enchanter.rarity." + r), r);
        for (String w : new String[]{"conflict", "at_cap", "blocked", "not_offered"}) {
            assertTrue(lang.has("screen.draconicascension.enchanter.why." + w), w);
            assertTrue(lang.has("screen.draconicascension.enchanter.why." + w + ".short"), w + ".short");
        }
        // #602: the greyed Library / Learn book / Add on a tier that can't learn books (EnchanterScreen.cannotLearn)
        String p = "screen.draconicascension.enchanter.";
        assertEquals("The Drake Enchanter can't learn books, so it has no library, Auto or job list. Wyvern and up can.",
                String.format(lang.get(p + "books.cannot").getAsString(), "Drake", "Wyvern"));
        assertTrue(lang.get(p + "books.cannot.none").getAsString().contains("%s"), "books.cannot.none names the tier");
        for (String t : new String[]{"drake", "wyvern", "draconic", "chaotic"})
            assertTrue(lang.has("tier.draconicascension.injector." + t), "tier word " + t);
        int n = 0;
        for (String k : lang.keySet()) {
            if (!k.startsWith("screen.draconicascension.enchanter.desc.minecraft.")) continue;
            n++;
            String v = lang.get(k).getAsString();
            assertTrue(v.length() <= 100, k + ": keep it short (one tooltip line or two)");
            assertTrue(v.endsWith("."), k + ": a sentence");
        }
        assertTrue(n >= 43, "DA's own text for the vanilla enchantments (the GameTest checks the game's full list)");
    }

    /** #466: the price line (EnchanterScreen.planLine, Plural.key) reads "1 job" for one job, "N jobs" otherwise. */
    @Test
    void planLineSaysOneJob() throws IOException {
        assertEquals("plan.value_one", Plural.key("plan.value", 1));
        assertEquals("plan.value", Plural.key("plan.value", 2));
        assertEquals("plan.value", Plural.key("plan.value", 0));
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        String p = "screen.draconicascension.enchanter.";
        assertEquals("This item: 1 job, 12M {E}",
                String.format(lang.get(p + Plural.key("plan.value", 1)).getAsString(), 1, "12M"));
        assertEquals("This item: 3 jobs, 12M {E}",
                String.format(lang.get(p + Plural.key("plan.value", 3)).getAsString(), 3, "12M"));
    }
}

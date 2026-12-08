package dev.restjack.draconicascension.compat;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** #137: every old name JEI searches has its lang line, none is a current name, and every lang line is used. */
class OldNamesTest {
    private static JsonObject lang() throws Exception {
        Path p = Path.of(OldNamesTest.class.getClassLoader().getResource("assets/draconicascension/lang/en_us.json").toURI());
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void everyAliasHasTextAndIsNotACurrentName() throws Exception {
        JsonObject lang = lang();
        List<String> keys = OldNames.allKeys();
        assertFalse(keys.isEmpty());
        for (String key : keys) {
            assertTrue(lang.has(key), "missing lang line " + key);
            String old = lang.get(key).getAsString();
            for (String k : lang.keySet())
                if (k.startsWith("block.draconicascension.") || k.startsWith("item.draconicascension."))
                    assertNotEquals(old, lang.get(k).getAsString(), key + " is still the shown name of " + k);
        }
        for (String k : lang.keySet())
            if (k.startsWith(OldNames.KEY)) assertTrue(keys.contains(k), k + " is used by no item");
    }

    @Test
    void aliasesReachEveryTierAndSkipHiddenIds() {
        for (String t : List.of("drake", "wyvern", "draconic", "chaotic")) {
            assertEquals(List.of(OldNames.KEY + "dislocator_pedestal"), OldNames.keys(t + "_dislocator_pedestal"));
            assertEquals(List.of(OldNames.KEY + "rift_tablet"), OldNames.keys(t + "_rift_tablet"));
        }
        assertEquals(List.of(OldNames.KEY + "inverted_crystal_light"), OldNames.keys("rainbow_crystal_light"));
        assertEquals(List.of(OldNames.KEY + "creative_rift_void_crystal"), OldNames.keys("creative_rift_crystal"));
        assertEquals(List.of(), OldNames.keys("drake_rift_crystal"));
        assertEquals(List.of(), OldNames.keys("drake_inverted_crystal_light"), "hidden: not in JEI at all");
    }
}

package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #112, #124: the shared slot role words and icons exist, and the Solar Crystal's slot is an Upgrade with its label. */
class SlotRoleTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path GUI = Path.of("src/main/resources/assets/draconicascension/textures/gui");

    @Test
    void everyRoleHasItsWordsAndIcon() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG, StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("Battery", lang.get(SlotRole.BATTERY.labelKey()).getAsString());
        assertEquals("Upgrade", lang.get(SlotRole.UPGRADE.labelKey()).getAsString());
        for (SlotRole r : SlotRole.values()) {
            assertTrue(lang.has(r.infoKey()), r.infoKey());
            assertEquals(lang.get(r.labelKey()).getAsString() + ": %s", lang.get(r.lineKey()).getAsString());
            assertTrue(Files.exists(GUI.resolve(r.icon() + ".png")), r.icon());
        }
    }

    @Test
    void solarSlotIsAnUpgrade() throws IOException {
        String screen = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/solar/client/SolarScreen.java"));
        assertTrue(screen.contains("SlotRole.UPGRADE.icon()"), "Solar slot icon");
        assertTrue(screen.contains("SlotRole.UPGRADE.lineKey()"), "Solar slot label");
        assertFalse(screen.contains("slots/energy"), "the old unlabelled grid icon");
    }
}

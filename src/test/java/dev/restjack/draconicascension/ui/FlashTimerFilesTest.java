package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #159, #160, #161: screens with their own click-message timer use the shared {@link StatusBox#FLASH_MS}, not a number. */
class FlashTimerFilesTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final String[] FILES = {
            "rift/client/RiftScreen.java",
            "catalyst/client/CatalystScreen.java",
            "vault/client/VaultScreen.java",
            "ward/client/WardScreen.java",
            "fieldcrystal/client/FieldCrystalScreen.java",
            "solar/client/SolarScreen.java",
            "gadget/client/GadgetView.java",
            "grinder/client/GrinderScreen.java",
            "celestial/client/CelestialScreen.java",
            "generator/client/GeneratorScreen.java",
            "vault/client/RiftListScreen.java", // #167: the Vault's pop-up toasts
    };

    @Test
    void screensUseTheSharedTimer() throws IOException {
        assertEquals(2000, StatusBox.FLASH_MS);
        for (String f : FILES) {
            String src = Files.readString(SRC.resolve(f));
            assertTrue(src.contains("StatusBox.FLASH_MS"), f + " uses StatusBox.FLASH_MS");
            assertFalse(src.matches("(?s).*currentTimeMillis\\(\\) \\+ \\d{4}.*"), f + " has no own message time");
            assertFalse(src.matches("(?s).*flashAt \\+ \\d{4}.*"), f + " has no own message time");
            assertFalse(src.contains("latest(5000)"), f + " has no 5 s status line");
            assertFalse(src.contains("2200"), f + " has no own 2.2 s toast (#167)");
        }
    }
}

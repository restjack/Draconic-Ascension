package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #281: the search wash over non-matching slots is light on the light theme and dark on the dark theme. */
class SlotDimTest {
    private static double lum(int argb) {
        return (0.2126 * (argb >> 16 & 255) + 0.7152 * (argb >> 8 & 255) + 0.0722 * (argb & 255)) / 255.0;
    }

    @Test
    void followsTheTheme() {
        int dark = SlotDim.colour(true), light = SlotDim.colour(false);
        assertEquals(dark >>> 24, light >>> 24, "same strength in both themes");
        assertTrue((light >>> 24) >= 0xB0, "strong enough to read as dimmed");
        assertTrue(lum(dark) < 0.2, "dark wash on the dark theme");
        assertTrue(lum(light) > 0.7, "light wash on the light theme (it made light slots look dark)");
    }

    @Test
    void lightWashIsTheLightSlotFill() throws IOException {
        String flat = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/ui/FlatButton.java"));
        assertTrue(flat.contains(String.format("0xFF%06X", SlotDim.LIGHT_SLOT)), "FlatButton.slot's light fill changed: update SlotDim.LIGHT_SLOT");
    }

    @Test
    void vaultUsesIt() throws IOException {
        String screen = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/vault/client/VaultScreen.java"));
        assertTrue(screen.contains("SlotDim.colour()"));
        assertFalse(screen.contains("0xD0101010"), "no fixed dark wash");
    }
}

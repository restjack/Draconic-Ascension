package dev.restjack.draconicascension.vault.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.TierColours;
import dev.restjack.draconicascension.vault.RiftListLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** #251: the Rift list and the Rift Vault (screen, trim, motes) use the shared tier palette ({@link TierColours}), readable in both themes. */
class TierPaletteTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    /** The old own tier arrays (TC, TC2, ACCENT, TIER, LITE, TRIM) given as colour numbers. */
    private static final Pattern OWN = Pattern.compile("\\b(TC2?|ACCENT|TIER|LITE|TRIM)\\s*=\\s*\\{\\s*0x");

    @Test
    void housePalette() {
        assertEquals(0xFF3A7DFF, TierColours.argb(TierColours.DRAKE), "Drake blue");
        assertEquals(0xFF9B4DFF, TierColours.argb(TierColours.WYVERN), "Wyvern purple");
        assertEquals(0xFFFF8A2A, TierColours.argb(TierColours.DRACONIC), "Draconic orange");
        assertEquals(0xFFD0202A, TierColours.argb(TierColours.CHAOTIC), "Chaotic red");
        assertEquals(TierColours.argb(0), TierColours.argb(-1), "clamped low");
        assertEquals(TierColours.argb(3), TierColours.argb(9), "clamped high");
    }

    @Test
    void listAndVaultUseTheSharedPaletteForEachTier() {
        for (int t = 0; t < 4; t++) {
            int base = TierColours.argb(t);
            assertEquals(base, RiftListLayout.tierBar(t), "Rift list bar, tier " + t);
            assertEquals(TierColours.lite(t), RiftListLayout.tierText(t), "Rift list text, tier " + t);
            assertEquals(base, VaultSkin.accent(t), "Rift Vault accent, tier " + t);
        }
    }

    /** VaultEffects needs Minecraft's particle classes, which unit tests don't load: check how it fills its arrays. */
    @Test
    void vaultTrimAndMotesComeFromThePalette() throws IOException {
        String text = Files.readString(SRC.resolve("vault/VaultEffects.java"));
        assertTrue(text.contains("LITE[t] = TierColours.lite(t) & 0xFFFFFF;"), "Rift Vault motes");
        assertTrue(text.contains("TRIM[t] = TierColours.rgb(t);"), "Rift Vault trim and swirl");
    }

    @Test
    void shadesKeepTheHueAndReadInBothThemes() {
        for (int t = 0; t < 4; t++) {
            int base = TierColours.argb(t), lite = TierColours.lite(t);
            assertTrue(ListColours.contrast(lite, ListColours.DARK_BG) > ListColours.contrast(base, ListColours.DARK_BG), "lite is lighter, tier " + t);
            assertTrue(ListColours.contrast(TierColours.text(t, true), TierColours.DARK_CARD) >= ListColours.MIN_CONTRAST, "dark text, tier " + t);
            assertTrue(ListColours.contrast(TierColours.text(t, false), ListColours.LIGHT_BG) >= ListColours.MIN_CONTRAST, "light text, tier " + t);
            assertTrue(ListColours.contrast(ListColours.on(lite, false), ListColours.LIGHT_BG) >= ListColours.MIN_CONTRAST, "list text on light, tier " + t);
            assertTrue(ListColours.contrast(lite, ListColours.DARK_BG) >= ListColours.MIN_CONTRAST, "list text on dark, tier " + t);
        }
    }

    @Test
    void noOwnTierArraysLeft() throws IOException {
        for (String f : new String[]{"vault/client/RiftListScreen.java", "vault/client/VaultSkin.java", "vault/VaultEffects.java",
                "catalyst/client/NetworkMapScreen.java", "catalyst/client/CatalystScreen.java"}) {
            String text = Files.readString(SRC.resolve(f));
            assertFalse(OWN.matcher(text).find(), f + " keeps its own tier colours");
            assertTrue(text.contains("TierColours") || text.contains("RiftListLayout.tier"), f + " does not use the shared palette");
        }
    }
}

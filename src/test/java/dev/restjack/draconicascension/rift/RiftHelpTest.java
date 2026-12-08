package dev.restjack.draconicascension.rift;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** #82: the Rift "?" button opens GuideME pages that exist, and the chat line for a missing GuideME is in the lang file. */
class RiftHelpTest {
    private static final Path GUIDE = Path.of("src/main/resources/assets/draconicevolution/guides/draconicevolution/guide");

    @Test
    void everyHelpPageExists() {
        for (String page : new String[]{"rift_crystal", "rift_channels", "rift_network", "rift_devices"}) {
            assertEquals("energy_network/" + page + ".md", RiftLogic.helpPagePath(page));
            assertTrue(Files.exists(GUIDE.resolve(RiftLogic.helpPagePath(page))), page);
        }
        assertEquals("energy_network/rift_crystal.md", RiftLogic.helpPagePath("rift"), "unknown names fall back to the crystal page");
    }

    @Test
    void noPatchouliLeft() throws Exception {
        assertFalse(Files.exists(Path.of("src/main/resources/assets/draconicevolution/patchouli_books")));
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        assertTrue(lang.contains("\"msg.draconicascension.guide_missing\""));
        assertFalse(lang.contains("Patchouli"));
    }
}

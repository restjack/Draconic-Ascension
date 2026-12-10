package dev.restjack.draconicascension.rift;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.ui.GuidePages;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * The Rift screens' Guide button (#22, #82). #272: it asks through {@code GuideNet}, the one guide path every Info window
 * uses, for a page listed in {@link GuidePages}; the Rift "help" message (and {@code RiftHelp}) is gone.
 */
class RiftGuideTest {
    private static final Path GUIDE = Path.of("src/main/resources/assets/draconicevolution/guides/draconicevolution/guide");
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");

    @Test
    void theRiftGuidePageIsListedAndExists() {
        String page = GuidePages.page("rift_crystal");
        assertEquals("energy_network/rift_crystal.md", page);
        assertTrue(GuidePages.known(page), "the server opens only listed pages");
        assertTrue(Files.exists(GUIDE.resolve(page)));
    }

    @Test
    void theGuideButtonUsesGuideNetNotTheRiftMessage() throws Exception {
        String screen = Files.readString(SRC.resolve("rift/client/RiftScreen.java"));
        assertTrue(screen.contains("SidePanel.openGuide(GuidePages.page(\"rift_crystal\")"), "the Rift Guide button asks through GuideNet");
        assertFalse(screen.contains("send(\"help\""), "the Rift \"help\" message is gone");
        assertFalse(Files.readString(SRC.resolve("rift/RiftUi.java")).contains("case \"help\""), "the server's \"help\" action is gone");
        assertFalse(Files.exists(SRC.resolve("rift/RiftHelp.java")));
    }

    @Test
    void noPatchouliLeft() throws Exception {
        assertFalse(Files.exists(Path.of("src/main/resources/assets/draconicevolution/patchouli_books")));
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        assertTrue(lang.contains("\"msg.draconicascension.guide_missing\""));
        assertFalse(lang.contains("Patchouli"));
    }
}

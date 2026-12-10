package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.FontWidths;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #304: the status line's hint has no room for #297's middle-click sort and Shift + drag: in the pixel font it is
 * already cut on the narrowest window. The status line's tooltip names them instead (hint.more).
 */
class VaultHintTest {
    private static final String KEY = "\"screen.draconicascension.rift_vault.";

    @Test
    void theNewShortcutsAreInTheStatusTooltip() throws IOException {
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        String screen = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/vault/client/VaultScreen.java"));
        assertTrue(lang.contains(KEY + "hint.more\": \"Shift + drag: move many stacks · Middle-click the grid: sort\""));
        assertTrue(screen.contains("tip.add(tr(\"hint.more\")"));
    }

    @Test
    void theHintLineHasNoRoomLeft() throws IOException {
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        int at = lang.indexOf(KEY + "hint\": \"") + (KEY + "hint\": \"").length();
        String hint = lang.substring(at, lang.indexOf('"', at));
        // the status line on the narrowest window, less StatusBox's text inset (7 px left, 3 px right; Brandon's Core is not
        // on the unit test classpath, so StatusBox.softTextW is not called here)
        int room = VaultLayout.MIN_ZONE - 7 - 3;
        // if this fails, the hint got short enough: add #297's shortcuts to it and drop hint.more
        assertTrue(FontWidths.pixel(hint) > room, hint + ": " + FontWidths.pixel(hint) + " px in " + room);
    }
}

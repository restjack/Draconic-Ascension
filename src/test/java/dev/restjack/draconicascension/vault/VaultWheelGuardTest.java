package dev.restjack.draconicascension.vault;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #304: the Vault's wheel move skips a slot another mod's wheel tweak already clicked on the same scroll. */
class VaultWheelGuardTest {
    @Test
    void aSlotAnotherModClickedOnThisScrollIsSkipped() {
        VaultWheelGuard g = new VaultWheelGuard();
        g.scrollStarts();
        assertFalse(g.handled(5), "nothing clicked: the Vault moves one item");
        g.clicked(5); // another mod's wheel tweak, between the scroll event and the screen's own wheel code
        assertTrue(g.handled(5));
        assertFalse(g.handled(6), "another slot is not affected");
    }

    @Test
    void aNewScrollForgetsOlderClicks() {
        VaultWheelGuard g = new VaultWheelGuard();
        g.clicked(5); // a plain click some time before
        g.scrollStarts();
        assertFalse(g.handled(5), "a click before this scroll does not block the wheel move");
    }

    /** The screen wires it: the scroll event starts it, slotClicked feeds it, the wheel move asks it. */
    @Test
    void theScreenUsesTheGuard() throws IOException {
        String screen = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/vault/client/VaultScreen.java"));
        String client = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/vault/client/VaultClient.java"));
        assertTrue(client.contains("ScreenEvent.MouseScrolled.Pre") && client.contains("wheel.scrollStarts()"));
        assertTrue(screen.contains("vault.wheel.clicked(slot.index)"));
        assertTrue(screen.contains("wheel.handled(s.index)"));
    }
}

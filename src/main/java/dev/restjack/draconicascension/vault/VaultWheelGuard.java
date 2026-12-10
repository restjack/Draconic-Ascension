package dev.restjack.draconicascension.vault;

import java.util.HashSet;
import java.util.Set;

/**
 * #304: the mouse wheel over a vault or player slot moves one item (the Vault's own wheel move). Another mod's wheel
 * tweak (Mouse Tweaks) may move items on the same scroll. NeoForge asks the other mods first (the screen's scroll
 * event, before the screen's own wheel code); a mod that handled the scroll usually cancels it, and then the Vault's
 * move never runs. If it moved items without cancelling, its clicks went through the screen's {@code slotClicked}
 * on the way: this guard notes those slots, and the Vault's wheel move skips a slot another mod already clicked on
 * this scroll, as #297's Shift + drag does ({@link VaultDragMove#foreignClick}).
 * <p>
 * Plain Java (no Minecraft types), so the unit test runs without a game.
 */
public final class VaultWheelGuard {
    private final Set<Integer> clicked = new HashSet<>();

    /** A scroll starts (the screen's scroll event, before any mod handles it): no slot clicked yet. */
    public void scrollStarts() {
        clicked.clear();
    }

    /** A click went through the screen's {@code slotClicked} (vanilla's or another mod's). */
    public void clicked(int slot) {
        clicked.add(slot);
    }

    /** Did something else already click this slot on the current scroll? Then the Vault's wheel move skips it. */
    public boolean handled(int slot) {
        return clicked.contains(slot);
    }
}

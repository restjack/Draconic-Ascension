package dev.restjack.draconicascension;

import dev.restjack.draconicascension.ui.MessageStyle;
import dev.restjack.draconicascension.vault.VaultClientConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * {@code config/draconicascension-client.toml}, section {@code [screens]} (#130): each player's own choices for every DA
 * screen, like the light / dark theme (Brandon's Core's, #86). A CLIENT config: it lives on the player's computer and a
 * server never reads it.
 * <p>
 * {@code messages}: where a click's message shows ({@link MessageStyle}). It was the Rift Vault's own "Status line" and
 * "Pop-up hints" switches; an old file's pair is moved here once on first use ({@link VaultClientConfig#takeOldMessages}).
 */
public final class ScreenConfig {
    private ScreenConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.CLIENT;
    private static final ModConfigSpec.EnumValue<MessageStyle> MESSAGES;
    private static final ModConfigSpec.BooleanValue SIDES_3D;
    /** The old Vault pair was looked at (once a game). */
    private static boolean moved;

    static {
        B.comment("Draconic Ascension screens: your own choices for every DA screen on this computer.", ConfigFiles.LIVE).push("screens");
        MESSAGES = B.comment("Where a click's message shows: POPUP (short pop-up hints), LINE (a status line) or BOTH.",
                        "Screens with a status box keep it, since it also shows the block's state. Was the Vault's own two switches.")
                .defineEnum("messages", MessageStyle.DEFAULT);
        SIDES_3D = B.comment("Sides pages show the real block and its neighbours in 3D (#182). Off: the flat drawing.")
                .define("sides3d", true);
        B.pop();
    }

    /** Where click messages show; the default while the file is not loaded. */
    public static MessageStyle messages() {
        moveOld();
        try {
            return ConfigFiles.CLIENT.isLoaded() ? MESSAGES.get() : MessageStyle.DEFAULT;
        } catch (RuntimeException e) {
            return MessageStyle.DEFAULT;
        }
    }

    /** The 3D sides view (#182); on while the file is not loaded. */
    public static boolean sides3d() {
        try {
            return !ConfigFiles.CLIENT.isLoaded() || SIDES_3D.get();
        } catch (RuntimeException e) {
            return true;
        }
    }

    public static void setMessages(MessageStyle style) {
        try {
            if (!ConfigFiles.CLIENT.isLoaded()) return;
            MESSAGES.set(style);
            MESSAGES.save();
        } catch (RuntimeException e) {
            // not saved: the screen keeps working with the old choice
        }
    }

    /** #130: an old file's Vault switches become this setting, once. */
    private static void moveOld() {
        if (moved || !ConfigFiles.CLIENT.isLoaded()) return;
        moved = true;
        MessageStyle old = VaultClientConfig.takeOldMessages();
        if (old != null) setMessages(old);
    }
}

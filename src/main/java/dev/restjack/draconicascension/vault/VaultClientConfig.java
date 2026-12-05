package dev.restjack.draconicascension.vault;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * {@code config/draconicascension-vault-client.toml} (run 2e): each player's own Rift Vault screen settings. A CLIENT
 * config, so it lives on the player's computer, a server never reads it, and it is the same for every vault and tier.
 */
public final class VaultClientConfig {
    private VaultClientConfig() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue SHOW_INFO;
    public static final ModConfigSpec SPEC;

    static {
        B.comment("Rift Vault screen settings for this computer.").translation("config.draconicascension.rift_vault").push("riftVault");
        SHOW_INFO = B.comment("Show the channel box (name, scope, colours, size, fill, items) beside the grid.",
                        "When off the screen is narrower; hover the \"i\" button to read the same lines. The \"i\" button sets this.")
                .translation("config.draconicascension.rift_vault.show_info").define("showInfo", true);
        B.pop();
        SPEC = B.build();
    }

    /** Show the channel box (default on; on too before the file is loaded). */
    public static boolean showInfo() {
        try {
            return !SPEC.isLoaded() || SHOW_INFO.get();
        } catch (RuntimeException e) {
            return true;
        }
    }

    /** Sets and saves it (only once the file is loaded; returns whether it was saved). */
    public static boolean setShowInfo(boolean show) {
        try {
            if (!SPEC.isLoaded()) return false;
            SHOW_INFO.set(show);
            SHOW_INFO.save();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}

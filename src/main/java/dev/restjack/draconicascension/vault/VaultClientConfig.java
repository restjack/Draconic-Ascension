package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.Migrations;
import dev.restjack.draconicascension.ScreenConfig;
import dev.restjack.draconicascension.ui.MessageStyle;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code config/draconicascension-client.toml}: each player's own Rift Vault screen settings. A CLIENT config, so
 * it lives on the player's computer, a server never reads it, and it is the same for every vault and tier.
 * <p>
 * Run 2f: the "Screen" card of the settings page (crafting grid, slot memory, channel name in title, who's viewing),
 * the sort order, the last 5 searches and the locked player slots. Run 2e's {@code showInfo} is gone with the info
 * panel. The light theme is Brandon's Core's global theme, not stored here.
 * <p>
 * #130: the status line and pop-up hints switches are DA-wide now ({@link ScreenConfig#messages}, {@code [screens]}).
 * Their old keys here stay so old files load; {@link #takeOldMessages} moves a changed pair over once and resets it.
 */
public final class VaultClientConfig {
    private VaultClientConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.CLIENT;
    private static final ModConfigSpec.BooleanValue CRAFT, MEMORY, NAME_IN_TITLE, VIEWERS, STATUS_LINE, POPUPS;
    private static final ModConfigSpec.ConfigValue<String> SORT;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> RECENT;
    private static final ModConfigSpec.LongValue LOCKED;
    /** How many searches are remembered. */
    public static final int RECENT_MAX = 5;

    static {
        B.comment("Rift Vault: screen settings for this computer.", ConfigFiles.LIVE).translation("config.draconicascension.rift_vault").push("riftVault");
        CRAFT = B.comment("Show the crafting 3x3 under the grid, right of the inventory.")
                .translation("config.draconicascension.rift_vault.craft").define("craftingGrid", false);
        MEMORY = B.comment("Slot memory mode: a click on a vault slot keeps it for its item (or forgets it) instead of moving items.")
                .translation("config.draconicascension.rift_vault.memory").define("slotMemory", false);
        NAME_IN_TITLE = B.comment("Show the channel's name as the title (the tier goes under it).")
                .translation("config.draconicascension.rift_vault.name_in_title").define("nameInTitle", true);
        VIEWERS = B.comment("Not used now: the vault screen no longer shows who else has the channel open. Kept so old files load.")
                .translation("config.draconicascension.rift_vault.viewers").define("showViewers", true);
        STATUS_LINE = B.comment("Moved to [screens] messages (one choice for every DA screen, #130). A value set here is moved there once, then reset.")
                .translation("config.draconicascension.rift_vault.status_line").define("statusLine", false);
        POPUPS = B.comment("Moved to [screens] messages (one choice for every DA screen, #130). A value set here is moved there once, then reset.")
                .translation("config.draconicascension.rift_vault.popups").define("popupHints", true);
        SORT = B.comment("Sort order: name_az, name_za, count_desc, count_asc, mod_az, mod_za.")
                .translation("config.draconicascension.rift_vault.sort").define("sortOrder", "name_az");
        RECENT = B.comment("The last searches (Enter in the search box saves one). Kept by the vault screen.")
                .translation("config.draconicascension.rift_vault.recent").defineListAllowEmpty("recentSearches", List.of(), () -> "", o -> o instanceof String);
        LOCKED = B.comment("Locked player inventory slots (Alt-click in the vault screen), a bit per slot 0-35. Deposit, Fill and Ctrl+Shift-click skip them.")
                .translation("config.draconicascension.rift_vault.locked").defineInRange("lockedSlots", 0L, 0L, (1L << 36) - 1);
        B.pop();
    }

    private static boolean get(ModConfigSpec.BooleanValue v, boolean dflt) {
        try {
            return ConfigFiles.CLIENT.isLoaded() ? v.get() : dflt;
        } catch (RuntimeException e) {
            return dflt;
        }
    }

    private static <T> boolean set(ModConfigSpec.ConfigValue<T> v, T value) {
        try {
            if (!ConfigFiles.CLIENT.isLoaded()) return false;
            v.set(value);
            v.save();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static boolean craft() {
        return get(CRAFT, false);
    }

    public static void setCraft(boolean on) {
        set(CRAFT, on);
    }

    public static boolean memory() {
        return get(MEMORY, false);
    }

    public static void setMemory(boolean on) {
        set(MEMORY, on);
    }

    public static boolean nameInTitle() {
        return get(NAME_IN_TITLE, true);
    }

    public static void setNameInTitle(boolean on) {
        set(NAME_IN_TITLE, on);
    }

    public static boolean viewers() {
        return get(VIEWERS, true);
    }

    public static void setViewers(boolean on) {
        set(VIEWERS, on);
    }

    /** The status line shows (the DA-wide choice, #130). */
    public static boolean statusLine() {
        return ScreenConfig.messages().line();
    }

    /** Pop-up hints show (the DA-wide choice, #130). */
    public static boolean popups() {
        return ScreenConfig.messages().popup();
    }

    /** Status line on or off; off turns the pop-ups on ({@link MessageStyle#withLine}). */
    public static void setStatusLine(boolean on) {
        ScreenConfig.setMessages(ScreenConfig.messages().withLine(on));
    }

    /** Pop-ups on or off; off turns the status line on. */
    public static void setPopups(boolean on) {
        ScreenConfig.setMessages(ScreenConfig.messages().withPopup(on));
    }

    /**
     * #130: the old per-vault message switches as a DA-wide style, once. A pair still at its defaults gives null; a
     * changed pair gives its style ({@link Migrations#vaultMessages}) and is reset, so it is never moved again.
     */
    public static MessageStyle takeOldMessages() {
        try {
            if (!ConfigFiles.CLIENT.isLoaded()) return null;
            MessageStyle old = Migrations.vaultMessages(STATUS_LINE.get(), POPUPS.get());
            if (old != null) {
                set(STATUS_LINE, false);
                set(POPUPS, true);
            }
            return old;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static VaultSort.Order sort() {
        try {
            return ConfigFiles.CLIENT.isLoaded() ? VaultSort.Order.of(SORT.get()) : VaultSort.Order.NAME_AZ;
        } catch (RuntimeException e) {
            return VaultSort.Order.NAME_AZ;
        }
    }

    public static void setSort(VaultSort.Order o) {
        set(SORT, o.id);
    }

    public static List<String> recent() {
        try {
            if (!ConfigFiles.CLIENT.isLoaded()) return List.of();
            List<String> out = new ArrayList<>();
            for (Object o : RECENT.get()) if (o instanceof String s && !s.isBlank()) out.add(s);
            return List.copyOf(out.subList(0, Math.min(RECENT_MAX, out.size())));
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    public static void addRecent(String q) {
        set(RECENT, VaultLogic.withRecent(recent(), q, RECENT_MAX));
    }

    public static long locked() {
        try {
            return ConfigFiles.CLIENT.isLoaded() ? LOCKED.get() : 0L;
        } catch (RuntimeException e) {
            return 0L;
        }
    }

    public static void setLocked(long mask) {
        set(LOCKED, mask & ((1L << 36) - 1));
    }
}

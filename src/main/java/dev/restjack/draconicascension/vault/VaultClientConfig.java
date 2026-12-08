package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code config/draconicascension-client.toml}: each player's own Rift Vault screen settings. A CLIENT config, so
 * it lives on the player's computer, a server never reads it, and it is the same for every vault and tier.
 * <p>
 * Run 2f: the "Screen" card of the settings page (crafting grid, slot memory, channel name in title, who's viewing,
 * status line, pop-up hints), the sort order, the last 5 searches and the locked player slots. Run 2e's
 * {@code showInfo} is gone with the info panel. The light theme is Brandon's Core's global theme, not stored here.
 * Turning the status line or the pop-ups off turns the other on (the owner, 2026-12-05: a click always answers somewhere).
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
        STATUS_LINE = B.comment("Show the status line under the grid. When off, messages are pop-up hints.")
                .translation("config.draconicascension.rift_vault.status_line").define("statusLine", false);
        POPUPS = B.comment("Show messages as short pop-up hints at the bottom of the screen.")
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

    /** The status line shows: its own switch, or forced on while the pop-ups are off. */
    public static boolean statusLine() {
        return get(STATUS_LINE, false) || !get(POPUPS, true);
    }

    public static boolean popups() {
        return get(POPUPS, true) || !get(STATUS_LINE, false);
    }

    /** Status line on or off; off turns the pop-ups on (one of the two always shows, {@link VaultLogic#messageSwitches}). */
    public static void setStatusLine(boolean on) {
        boolean[] both = VaultLogic.messageSwitches(on, popups());
        set(STATUS_LINE, both[0]);
        set(POPUPS, both[1]);
    }

    /** Pop-ups on or off; off turns the status line on. */
    public static void setPopups(boolean on) {
        boolean[] both = VaultLogic.messageSwitches(statusLine(), on);
        if (!on) both = new boolean[]{true, false};
        set(STATUS_LINE, both[0]);
        set(POPUPS, both[1]);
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

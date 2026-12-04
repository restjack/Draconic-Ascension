package dev.restjack.draconicascension.vault;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Rift Vault rules with no Minecraft types (job 19), so they can be unit-tested: tiers, slots and multipliers, side
 * I/O, who may open and change what (rule A: settings change only at the vault), when to ask before a re-key, and the
 * comparator.
 */
public final class VaultLogic {
    private VaultLogic() {}

    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3, TIERS = 4;
    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    /** Default slots and stack multiplier per tier (Eli, 2026-12-03). */
    public static final int[] DEFAULT_SLOTS = {60, 90, 135, 180};
    public static final int[] DEFAULT_MULTIPLIER = {1, 2, 4, 8};
    /** Default data limits: 1 MB per channel, 64 KB per item. */
    public static final long DEFAULT_CHANNEL_BYTES = 1 << 20, DEFAULT_ITEM_BYTES = 64 << 10;
    /** Columns in the screen's grid; slot counts are whole rows of it. */
    public static final int COLUMNS = 15;
    /** Most items on a vault's insert whitelist. */
    public static final int WHITELIST_MAX = 18;

    public static int tier(int t) {
        return Math.max(0, Math.min(TIERS - 1, t));
    }

    /** A channel's slots: what it has stored (it never shrinks) or what its tier gives now, whichever is more. */
    public static int effectiveSlots(int stored, int tier, int[] configSlots) {
        return Math.max(Math.max(0, stored), configSlots[tier(tier)]);
    }

    /** The tier a channel has after a vault of {@code vaultTier} joins it: the highest ever placed. */
    public static int joinedTier(int channelTier, int vaultTier) {
        return Math.max(tier(channelTier), tier(vaultTier));
    }

    // ------------------------------------------------------------------ side I/O

    /** Side modes: what pipes on that side may do. */
    public static final int OFF = 0, INSERT = 1, EXTRACT = 2, BOTH = 3, MODES = 4;
    public static final String[] MODE_NAMES = {"off", "insert", "extract", "both"};
    /** Default side mode: both ways, so a hopper works on a fresh vault. */
    public static final int DEFAULT_MODE = BOTH;

    public static int mode(int m) {
        return m >= 0 && m < MODES ? m : DEFAULT_MODE;
    }

    public static int nextMode(int m, boolean back) {
        return Math.floorMod(mode(m) + (back ? -1 : 1), MODES);
    }

    /** Pipes may put this item in through a side: the side takes input and the item is on the whitelist (or it is empty). */
    public static boolean mayInsert(int mode, boolean whitelistAllows) {
        int m = mode(mode);
        return (m == INSERT || m == BOTH) && whitelistAllows;
    }

    /** Pipes may take items out through a side: the side gives output and the vault's export switch is on. */
    public static boolean mayExtract(int mode, boolean exportOn) {
        int m = mode(mode);
        return (m == EXTRACT || m == BOTH) && exportOn;
    }

    /** The whitelist allows an item: an empty list allows everything. */
    public static boolean whitelistAllows(boolean listEmpty, boolean onList) {
        return listEmpty || onList;
    }

    // ------------------------------------------------------------------ access

    /**
     * May this player (or a vault's owner, for pipes) use a channel? Public: anyone. Team: members of the key's team.
     * Personal: the key's player only. Ops always may (players only; pipes never count as op).
     */
    public static boolean mayUse(VaultKey.Scope scope, boolean isKeyOwner, boolean inKeyTeam, boolean op) {
        if (op) return true;
        return switch (scope) {
            case PUBLIC -> true;
            case TEAM -> inKeyTeam;
            case PERSONAL -> isKeyOwner;
        };
    }

    /**
     * The team-leave rule: pipes act as the vault's owner, so a vault whose owner left the key's team stops its
     * automation (its channel and items stay with the team).
     */
    public static boolean automationAllowed(VaultKey.Scope scope, boolean ownerIsKeyOwner, boolean ownerInKeyTeam) {
        return mayUse(scope, ownerIsKeyOwner, ownerInKeyTeam, false);
    }

    /** A current team member may take over a Team vault whose owner left the team. */
    public static boolean mayTakeOver(VaultKey.Scope scope, boolean playerInKeyTeam, boolean ownerInKeyTeam, boolean playerIsOwner) {
        return scope == VaultKey.Scope.TEAM && playerInKeyTeam && !ownerInKeyTeam && !playerIsOwner;
    }

    /** Settings a player can change. */
    public enum Change {
        /** Public / Team / Personal: owner only. */
        SCOPE,
        /** The channel's label. */
        NAME,
        /** One of the three colours (screen or colour key). */
        COLOURS,
        /** A side's I/O mode. */
        SIDE,
        /** The export switch. */
        EXPORT,
        /** The insert whitelist. */
        WHITELIST,
        /** Become the owner of a Team vault whose owner left. */
        TAKE_OVER
    }

    /**
     * Why a change is refused, or null when it is allowed. Rule A (Eli, 2026-12-03): every change needs the screen to
     * have been opened at the vault itself (a remote screen, the Rift Tablet's, only views and moves items); the server
     * sets that flag, never the client. Then the player needs access to the channel; scope needs the vault's owner
     * (or an op).
     *
     * @return "not_at_vault", "no_access", "not_owner", or null
     */
    public static String refusal(Change change, boolean openedAtBlock, boolean hasAccess, boolean isVaultOwner, boolean op) {
        if (!openedAtBlock) return "not_at_vault";
        if (!hasAccess) return "no_access";
        if (change == Change.SCOPE && !isVaultOwner && !op) return "not_owner";
        return null;
    }

    /** Whether the screen shows a control for this change at all (rule A: hidden when opened remotely). */
    public static boolean showsControl(Change change, boolean openedAtBlock) {
        return openedAtBlock;
    }

    // ------------------------------------------------------------------ re-key

    /**
     * A vault's key change (colours or scope) moves the vault, never items. Ask first when it leaves a channel that
     * holds items, or joins one that does; a move between two empty channels needs no question.
     */
    public static boolean needsConfirm(long itemsInOld, long itemsInNew, boolean sameChannel) {
        return !sameChannel && (itemsInOld > 0 || itemsInNew > 0);
    }

    /** Pending confirmations run out after this many ticks (30 s). */
    public static final int CONFIRM_TICKS = 600;

    public static boolean confirmValid(long askedTick, long nowTick) {
        return nowTick >= askedTick && nowTick - askedTick <= CONFIRM_TICKS;
    }

    // ------------------------------------------------------------------ numbers

    /** Comparator: 0 when empty, else 1-15 by the share of slots in use. */
    public static int comparator(int used, int slots) {
        if (used <= 0 || slots <= 0) return 0;
        return Math.min(15, 1 + (int) ((long) Math.min(used, slots) * 14 / slots));
    }

    /** Percent of slots in use, rounded down. */
    public static int fillPercent(int used, int slots) {
        if (slots <= 0) return 0;
        return (int) Math.min(100, (long) used * 100 / slots);
    }

    /** Rows of the grid for a slot count. */
    public static int rows(int slots) {
        return (Math.max(0, slots) + COLUMNS - 1) / COLUMNS;
    }

    /** Highest first visible row when {@code visible} rows show. */
    public static int maxScroll(int slots, int visible) {
        return Math.max(0, rows(slots) - visible);
    }

    public static String num(long v) {
        return NumberFormat.getIntegerInstance(Locale.ROOT).format(v);
    }

    /** Short size: 512 B, 64 KB, 1 MB. */
    public static String bytes(long b) {
        if (b >= 1 << 20 && b % (1 << 20) == 0) return (b >> 20) + " MB";
        if (b >= 1 << 20) return String.format(Locale.ROOT, "%.1f MB", b / (double) (1 << 20));
        if (b >= 1 << 10) return (b + 512 >> 10) + " KB";
        return b + " B";
    }

    /** Dye names in DyeColor id order, for commands and the screen. */
    public static final String[] COLOUR_NAMES = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"};

    /** Colour index from a dye name or a number, or -1. */
    public static int colourId(String s) {
        if (s == null) return -1;
        String t = s.toLowerCase(Locale.ROOT);
        for (int i = 0; i < COLOUR_NAMES.length; i++) if (COLOUR_NAMES[i].equals(t)) return i;
        try {
            int v = Integer.parseInt(t);
            return VaultKey.validColour(v) ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}

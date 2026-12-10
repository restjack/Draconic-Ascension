package dev.restjack.draconicascension.ui;

/**
 * Channel roles on the shared channel pages (#93): the role numbers the server sends (RiftLogic.Role order), their
 * lang keys, and the click order on a member row. Plain Java: unit tested.
 * <p>
 * A member row cycles Manager, Member, Blocked, then Remove (the row goes); right-click goes back. The owner's row
 * never cycles: ownership is handed over with its own button.
 */
public final class ChannelRoles {
    private ChannelRoles() {}

    /** Role numbers as the server sends them; {@link #REMOVE} is only sent, never shown on a kept row. */
    public static final int OWNER = 0, MANAGER = 1, MEMBER = 2, BLOCKED = 3, REMOVE = 0;
    /** Lang key ends, by role number: {@code ui.draconicascension.channel.role.<key>}. */
    public static final String[] KEYS = {"owner", "manager", "member", "none"};
    /** The click order of a member row; {@link #REMOVE} takes the player off the list. */
    private static final int[] CYCLE = {MANAGER, MEMBER, BLOCKED, REMOVE};

    /** The role a click gives a row that has {@code current}: the next one, or the one before with {@code back}. */
    public static int next(int current, boolean back) {
        int at = 0;
        for (int i = 0; i < CYCLE.length; i++) if (CYCLE[i] == current) at = i;
        return CYCLE[Math.floorMod(at + (back ? -1 : 1), CYCLE.length)];
    }

    /**
     * #210: each role's own colour on the member list (dark-theme ARGB; the list darkens it for the light theme with
     * {@code ListColours.on}), so Owner, Manager and Member no longer share one cyan: owner gold, manager the list's
     * value aqua ({@code ListColours.VALUE}), member 0 for the list's plain text, blocked red. The role word is always
     * there too, so colour is never the only sign.
     */
    public static final int OWNER_COLOUR = 0xFFFFD75F, MANAGER_COLOUR = 0xFF7FD8FF, MEMBER_COLOUR = 0, BLOCKED_COLOUR = 0xFFFF6060;

    /** The colour of a role number ({@link #OWNER_COLOUR} ...); 0 means the list's plain text. Out of range reads as Blocked. */
    public static int colour(int role) {
        return switch (role) {
            case OWNER -> OWNER_COLOUR;
            case MANAGER -> MANAGER_COLOUR;
            case MEMBER -> MEMBER_COLOUR;
            default -> BLOCKED_COLOUR;
        };
    }

    /** The lang key end of a role number; out of range reads as Blocked (the safe one). */
    public static String key(int role) {
        return KEYS[role >= 0 && role < KEYS.length ? role : BLOCKED];
    }

    /**
     * What a member row shows: its role, or "remove" for a player (not the owner's first row) that a click just set to
     * be taken off the list, until the server's next state arrives.
     */
    public static String shown(int role, boolean ownerRow) {
        return role == REMOVE && !ownerRow ? "remove" : key(role);
    }
}

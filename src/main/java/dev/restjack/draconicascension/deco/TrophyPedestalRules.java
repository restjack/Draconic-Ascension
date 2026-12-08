package dev.restjack.draconicascension.deco;

/**
 * Issue #127: what a right-click on a Trophy Pedestal does. Plain Java (no Minecraft classes) so the unit test needs
 * no server. Who may do it is the shared team rule ({@code MachineOwner} / {@code TeamAccess}): put, take and the spin
 * toggle are for the owner, their team or an op; anyone can look. A pedestal nobody owns (placed before #127, or by a
 * machine) is claimed by the first player who does any of them.
 */
public final class TrophyPedestalRules {
    private TrophyPedestalRules() {}

    /** Saved key of the spin setting. Missing (a pedestal from before #127) means {@link #SPIN_DEFAULT}. */
    public static final String SPIN_KEY = "spin";
    /** A new pedestal spins its item, as every pedestal did before #127. */
    public static final boolean SPIN_DEFAULT = true;

    /** The spin setting from the save: {@code null} (no key, a pedestal from before #127) spins. */
    public static boolean spinOf(Boolean saved) {
        return saved == null ? SPIN_DEFAULT : saved;
    }

    /** Does a change by an allowed player claim the pedestal? Only when nobody owns it yet (an old save). */
    public static boolean claims(java.util.UUID owner) {
        return owner == null;
    }

    public enum Action {
        /** Put the held item (one of it) on the empty pedestal. */
        PUT,
        /** Take the shown item back. */
        TAKE,
        /** Sneak + right-click with an empty hand: spinning on / off. */
        TOGGLE_SPIN,
        /** Nothing to do (an empty pedestal and an empty hand). */
        NONE
    }

    /**
     * @param holdsItem the pedestal shows an item
     * @param handEmpty the player's hand is empty
     * @param sneaking  the player sneaks (sneaking with an item in hand never reaches the block: the item is used)
     */
    public static Action of(boolean holdsItem, boolean handEmpty, boolean sneaking) {
        if (handEmpty && sneaking) return Action.TOGGLE_SPIN;
        if (holdsItem) return Action.TAKE;
        return handEmpty ? Action.NONE : Action.PUT;
    }
}

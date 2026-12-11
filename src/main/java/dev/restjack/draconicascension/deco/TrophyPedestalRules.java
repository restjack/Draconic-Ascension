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

    /**
     * Issue #151: when the pedestal goes, does the shown item stay saved on the pedestal item that drops (instead of
     * dropping loose)? Yes when the pedestal has an owner, shows an item, and whoever breaks it may not take items out
     * (a stranger, or an explosion, which has no player). The owner, their team and ops get the loose item as before;
     * an unowned pedestal (old save, not claimed yet) drops it loose as before. Placing the pedestal item back puts the
     * item back on, with the old owner, so the stranger still can't take it out.
     *
     * @param owned          the pedestal has an owner
     * @param holdsItem      it shows an item
     * @param breakerMayEdit the breaker is the owner, on their team or an op (false for an explosion)
     */
    public static boolean keepsItemOnPedestal(boolean owned, boolean holdsItem, boolean breakerMayEdit) {
        return owned && holdsItem && !breakerMayEdit;
    }

    /**
     * #372: saved key of the way a seated statue faces (Minecraft's 2D data value: 0 south, 1 west, 2 north, 3 east),
     * set when an item is put on: towards the player who put it there. Missing (a pedestal from before #372) means
     * {@link #FACE_DEFAULT}.
     */
    public static final String FACE_KEY = "face";
    /** North, the way every DA block model looks. */
    public static final int FACE_DEFAULT = 2;

    /** The facing from the save: {@code null} (no key, a pedestal from before #372) or a bad value is north. */
    public static int faceOf(Integer saved) {
        return saved == null || saved < 0 || saved > 3 ? FACE_DEFAULT : saved;
    }

    /** #372: the facing of an item put on by a player facing {@code playerFacing2d}: it looks back at them. */
    public static int faceFor(int playerFacing2d) {
        return (Math.floorMod(playerFacing2d, 4) + 2) % 4;
    }

    /**
     * #372: does the shown item sit on the top plate (a Dragon Bust or Dragon Head) instead of floating over it? Those
     * stand on the plate at {@link #SEAT_SCALE} of their size, face {@link #FACE_KEY} while still and turn without
     * bobbing while spinning. Every other item floats, turns and bobs as before.
     *
     * @param statue the item places a {@code DragonStatueBlock}
     */
    public static boolean seats(boolean statue) {
        return statue;
    }

    /** #372: the top plate's height in blocks (the pedestal model's top plate ends at 15 px). */
    public static final float PLATE_TOP = 15F / 16F;
    /** #372: a seated statue's size, in blocks (its model is one block tall). */
    public static final float SEAT_SCALE = 0.75F;

    /**
     * #372: the turn, in degrees about the up axis (the renderer's {@code Axis.YP}, counter-clockwise seen from above),
     * that brings a model whose snout points north round to face {@code face2d}: north 0, west 90, south 180, east 270.
     */
    public static float seatYaw(int face2d) {
        return Math.floorMod(180 - 90 * faceOf(face2d), 360);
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

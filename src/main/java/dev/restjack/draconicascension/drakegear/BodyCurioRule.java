package dev.restjack.draconicascension.drakegear;

import java.util.function.Predicate;

/**
 * #606: Draconic's chestpiece rule for the Curios "body" slot (one modular chestpiece at a time, not while one is worn
 * as armour), with one change: the stack being checked never counts as "another chestpiece".
 * <p>
 * Curios re-checks every worn curio each time a player joins (and on /reload): its datapack sync rebuilds the slots and
 * asks {@code canEquip} for each stack while the old slots still hold that stack. Draconic's own rule searches the
 * Curios slots for any modular chestpiece, finds the stack itself, says no, and Curios gives the chestpiece back to
 * the inventory.
 */
final class BodyCurioRule {
    private BodyCurioRule() {}

    /** Matches what {@code match} matches, except the very same object as {@code self}. */
    static <T> Predicate<T> otherThan(T self, Predicate<T> match) {
        return t -> t != self && match.test(t);
    }

    /** Only the "body" slot, no other chestpiece already in a Curios slot, none worn as armour. */
    static boolean canWear(String slotId, boolean otherChestpieceInCurios, boolean chestpieceWornAsArmour) {
        return "body".equals(slotId) && !otherChestpieceInCurios && !chestpieceWornAsArmour;
    }
}

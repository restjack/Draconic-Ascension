package dev.restjack.draconicascension;

/** #508: the rule behind {@link SteadyInHand}, kept free of game classes so unit tests can run it. */
public final class SteadyHandRule {
    private SteadyHandRule() {}

    /** True when the hand should play the re-equip animation: the slot changed or the item is a different one. */
    public static boolean reequip(Object oldItem, Object newItem, boolean slotChanged) {
        return slotChanged || oldItem != newItem;
    }
}

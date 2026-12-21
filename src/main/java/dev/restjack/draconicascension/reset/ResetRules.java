package dev.restjack.draconicascension.reset;

import java.util.Set;

/**
 * #612: which item data the reset recipe keeps. No Minecraft types, so ResetRulesTest can check it.
 * <ul>
 *   <li>Draconic Evolution, Draconic Ascension, Brandon's Core and CodeChicken Lib data goes: module list, settings,
 *       identity, energy, tool stats, drill and gauntlet settings. That is the point of the reset.</li>
 *   <li>Vanilla data goes too (Draconic writes tool and attribute values there), except what the player paid for or
 *       chose: damage (no free repair), enchantments, the anvil work penalty, a custom name, an armour trim, a dye
 *       colour and "unbreakable".</li>
 *   <li>Data from any other mod stays, so nothing another mod keeps on the item is lost.</li>
 * </ul>
 */
public final class ResetRules {
    private ResetRules() {}

    /** The mods whose data on the item is the reset's to clear. */
    static final Set<String> CLEARED_MODS = Set.of("minecraft", "draconicevolution", "draconicascension", "brandonscore", "codechickenlib");

    /** Vanilla data that stays. */
    static final Set<String> KEPT_VANILLA = Set.of("damage", "enchantments", "repair_cost", "custom_name", "trim", "dyed_color", "unbreakable");

    /** Does a data component with id {@code namespace:path} stay on the clean copy. */
    public static boolean kept(String namespace, String path) {
        if (namespace.equals("minecraft")) return KEPT_VANILLA.contains(path);
        return !CLEARED_MODS.contains(namespace);
    }

    /**
     * Can a Shield Gauntlet's Chrono Burst Module come back now: not while a burst runs or its cooldown is on, so a
     * reset is no way round the wait.
     */
    public static boolean burstFree(long burstLeft, long waitLeft) {
        return burstLeft <= 0 && waitLeft <= 0;
    }
}

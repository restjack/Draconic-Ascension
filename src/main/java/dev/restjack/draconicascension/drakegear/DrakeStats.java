package dev.restjack.draconicascension.drakegear;

/**
 * The numbers of the Drake gear tier, and the one bit of maths that turns them into what Draconic Evolution's code wants.
 * Plain Java (no Minecraft classes) so the unit tests can load it.
 * <p>
 * Draconic works out a tool's attack damage as {@code tierBonus * itemMultiplier} (the item multiplier is in Draconic's
 * equipment config: pickaxe 5, sword 7) and its attack speed as {@code tierSpeed * itemSwingMultiplier} (pickaxe 1.2,
 * sword 1.6). Our config holds the number the player sees, so the tier value is that number divided by Draconic's
 * multiplier. Then a server that changes Draconic's multipliers still gets exactly the Drake numbers in our config.
 */
public final class DrakeStats {
    private DrakeStats() {}

    /** Module grid of every Drake piece: 2 x 2, Draconium-tier modules only (a module can't go in a lower-tier host). */
    public static final int GRID = 2;

    // Defaults (owner 2026-11-29). For comparison, Netherite / Wyvern are in the comments.
    /** Pickaxe mining speed (Netherite 9, Wyvern 15). */
    public static final double PICKAXE_SPEED = 11.0;
    /** Pickaxe attack damage (Netherite 6, Wyvern 6.25). */
    public static final double PICKAXE_DAMAGE = 6.0;
    /** Pickaxe attack speed (Netherite 1.2, Wyvern 1.5). */
    public static final double PICKAXE_SWING = 1.35;
    /** Sword attack damage (Netherite 8, Wyvern 8.75). */
    public static final double SWORD_DAMAGE = 8.4;
    /** Sword attack speed (Netherite 1.6, Wyvern 2.0). */
    public static final double SWORD_SWING = 1.8;
    /** Chestpiece armour, toughness, knockback resistance (Netherite's chestplate; no shield at Drake). */
    public static final int CHEST_ARMOR = 8;
    public static final double CHEST_TOUGHNESS = 3.0;
    public static final double CHEST_KNOCKBACK = 0.1;
    /** Built-in OP on the pickaxe, sword and bow, and how fast it charges (one Draconium energy module's worth). */
    public static final long TOOL_ENERGY = 1_000_000L;
    public static final long TOOL_TRANSFER = 16_000L;
    /** Built-in OP on the chestpiece, and how fast it charges. */
    public static final long CHEST_ENERGY = 2_000_000L;
    public static final long CHEST_TRANSFER = 32_000L;

    /**
     * The tier value Draconic multiplies by {@code multiplier} to get {@code total}. A multiplier of zero or less (Draconic's
     * config not loaded yet, or broken) gives the total itself, so nothing divides by zero.
     */
    public static double tierValue(double total, double multiplier) {
        return multiplier > 0 ? total / multiplier : total;
    }

    /** What Draconic shows for a tool: the tier value times the item multiplier (the inverse of {@link #tierValue}). */
    public static double shown(double tierValue, double multiplier) {
        return multiplier > 0 ? tierValue * multiplier : tierValue;
    }
}

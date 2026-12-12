package dev.restjack.draconicascension.chaoscrop.agritech;

import dev.restjack.draconicascension.chaoscrop.ChaosCrop;
import net.minecraft.world.item.ItemStack;

/**
 * Issue #385: an AgriTech planter growing Chaos Seeds takes no fertilizer. A Chaos harvest has a fixed length and a
 * fixed yield ({@link PlanterHooks}), so fertilizer would only be eaten for nothing.
 * <p>
 * While the seed slot holds Chaos Seeds the fertilizer slot says no to every insert (the planter screen, shift-click,
 * hoppers, pipes, the Fertilizer Spreader), right-clicking the planter with fertilizer does nothing, and a harvest uses
 * up no fertilizer. Fertilizer that was already in the slot stays there and can be taken out.
 * <p>
 * The mixins in {@code agritech.mixin} ask {@link #refusesFor}; they only apply when AgriTech is installed.
 */
public final class ChaosFertilizer {
    private ChaosFertilizer() {}

    /** The fertilizer slot of AgriTech's basic planter and of its advanced planter. */
    public static final int BASIC_SLOT = 2, ADVANCED_SLOT = 4;

    /** Set by {@link PlanterHooks#register()}: the Chaos crop is on (Mystical Agriculture and AgriTech both loaded). */
    static volatile boolean on;

    /** True when a planter with {@code seed} in its seed slot must refuse fertilizer and must not use any up. */
    public static boolean refusesFor(ItemStack seed) {
        return on && seed != null && ChaosCrop.isSeeds(seed);
    }
}

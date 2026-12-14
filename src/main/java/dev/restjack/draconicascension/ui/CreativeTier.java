package dev.restjack.draconicascension.ui;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Creative versions of the tiered blocks (#181), built like the Creative Rift Crystal (#128): creative tab only, no
 * recipe, the same screen, "Creative" in the name and a tooltip saying it is for testing.
 * <p>
 * A Creative block is an extra block next to its family, never a shifted tier: its id is {@code creative_<family>},
 * it runs on the family's top tier (Chaotic) numbers and a {@code creative} flag on the block skips the cost (fuel,
 * power, reach limits). Tier numbers, ids and saved data of the other tiers do not change. It breaks like Chaotic
 * ({@link BreakTimes#CREATIVE}).
 */
public final class CreativeTier {
    private CreativeTier() {}

    /** Id prefix of every Creative block. */
    public static final String PREFIX = "creative_";
    /** The tier a Creative block runs on: the top tier. */
    public static final int TIER = BreakTimes.CHAOTIC;
    /** #503: the Creative look and colour (a fifth look, the Creative pink) are in {@link CreativeLook}. */
    /** Lang key of the shown tier name, "Creative". */
    public static final String NAME_KEY = "tier.draconicascension.creative";

    /** The Creative block id of a family ({@code creative_compact_generator}). */
    public static String id(String family) {
        return PREFIX + family;
    }

    /** Lang key of the family's "what is free" tooltip line. */
    public static String tooltipKey(String family) {
        return "tooltip.draconicascension.creative." + family;
    }

    /** The two tooltip lines: what is free on this block, then "Creative tab only, for testing". */
    public static void tooltip(List<Component> tooltip, String family) {
        tooltip.add(Component.translatable(tooltipKey(family)).withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.draconicascension.creative.testing").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** "Creative" as a component. */
    public static Component name() {
        return Component.translatable(NAME_KEY);
    }

    /**
     * #193: the shown tier name everywhere a tier is named: "Creative" for a Creative block, else the tier's own name.
     * Lists, pages and commands call this so a Creative block never shows as Chaotic.
     */
    public static Component tierName(boolean creative, Component tier) {
        return creative ? name() : tier;
    }

    /** #193: lang key of a tier word in a screen's own keys: {@code prefix + "creative"}, else {@code prefix + tier}. */
    public static String tierKey(String prefix, boolean creative, Object tier) {
        return prefix + (creative ? "creative" : String.valueOf(tier));
    }

    /** #193: lang key of a block's name: {@code creative_<family>} for a Creative block, else {@code <tierId>_<family>}. */
    public static String blockKey(boolean creative, String tierId, String family) {
        return "block.draconicascension." + (creative ? id(family) : tierId + "_" + family);
    }
}

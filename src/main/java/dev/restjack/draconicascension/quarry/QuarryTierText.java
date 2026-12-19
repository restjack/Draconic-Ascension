package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.ui.TierColours;

/**
 * #603: the tier word on the Crystal Quarry's Jade lines ("Part of a <b>Draconic</b> Crystal Quarry"), in the tier's
 * colour. The controller sits inside the build, so every part names the tier. Drake to Chaotic use the shared tier
 * palette ({@link TierColours#text}, the dark-theme text shade so it reads on Jade's dark box); Creative uses the
 * Creative pink ({@link CreativeLook#RGB}). Plain Java ({@code QuarryTierTextTest}).
 */
public final class QuarryTierText {
    private QuarryTierText() {}

    /** The tier's lang suffix: drake, wyvern, draconic, chaotic or creative (clamped). */
    public static String name(int tier) {
        return QuarryMath.TIER_NAMES[QuarryMath.t(tier)];
    }

    /** The tier word's colour (0xRRGGBB). */
    public static int colour(int tier) {
        return QuarryMath.creative(tier) ? CreativeLook.RGB : TierColours.text(QuarryMath.t(tier), true) & 0xFFFFFF;
    }
}

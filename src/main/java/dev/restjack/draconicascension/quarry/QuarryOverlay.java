package dev.restjack.draconicascension.quarry;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * #511 part 5: the overlay on the multiblock. DA has no goggles, so it shows while the player holds a Quarry Remote or a
 * Shield Gauntlet (either hand) and looks at the controller, a casing or the crystal, in Brandon's Core's block HUD (the
 * same HUD the Ward Crystal and the Crystal Catalyst use): the state, job %, time left, power per tick and storage fill
 * ({@link QuarryInfoText#lines}), asked from the server once a second while shown ({@link QuarryNet}).
 */
public final class QuarryOverlay {
    private QuarryOverlay() {}

    /** Holds what shows the overlay: a Quarry Remote or a Shield Gauntlet. */
    public static boolean holding(Player p) {
        for (InteractionHand hand : InteractionHand.values()) {
            var item = p.getItemInHand(hand).getItem();
            if (item instanceof QuarryRemoteItem || item instanceof dev.restjack.draconicascension.shield.ShieldGauntletItem) return true;
        }
        return false;
    }

    /** The quarry a looked-at block belongs to: the controller itself, or the controller next to a part; null when none. */
    public static QuarryTile at(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof QuarryTile t) return t;
        return Quarries.controllerNear(level, pos);
    }

    /** The overlay's lines for the block at {@code pos} (client). */
    public static void lines(Level level, BlockPos pos, List<Component> out) {
        QuarryTile t = at(level, pos);
        if (t == null) return;
        out.add(t.getBlockState().getBlock().getName().copy().withStyle(ChatFormatting.ITALIC, ChatFormatting.LIGHT_PURPLE));
        String dim = level.dimension().identifier().toString();
        QuarryNet.askIfDue(dim, t.getBlockPos(), false);
        QuarryRemoteItem.hudLines(QuarryNet.heard(dim, t.getBlockPos()), out);
        Component xp = QuarryInfoText.xpLine(t.xp()); // #581
        if (xp != null) out.add(xp);
    }
}

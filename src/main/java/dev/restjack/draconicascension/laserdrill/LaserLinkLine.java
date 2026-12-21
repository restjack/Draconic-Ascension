package dev.restjack.draconicascension.laserdrill;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** #608: the Rift Link's reach line for the drill's tooltip and the strip's Chest tile ({@link LaserLinkInfo} decides). */
public final class LaserLinkLine {
    private LaserLinkLine() {}

    /**
     * "Reach: 64 blocks. Now: in range, 12 blocks away." for {@code link} on a drill of {@code tier} held by {@code p}
     * (null: the reach alone, e.g. a tooltip on the title screen).
     */
    public static Component line(LaserDrillMath.Extras x, int tier, LaserDrillLink.Link link, @Nullable Player p) {
        Component range = Component.translatable(LaserLinkInfo.rangeKey(x, tier, link.isVault()), x.linkRange()[LaserDrillMath.tier(tier)]);
        if (p == null) return Component.translatable(LaserLinkInfo.REACH + "only", range);
        boolean same = p.level().dimension().identifier().toString().equals(link.dimension());
        double d2 = same ? p.position().distanceToSqr(link.blockPos().getCenter()) : Double.MAX_VALUE;
        boolean loaded = same && p.level().hasChunkAt(link.blockPos());
        LaserLinkInfo.Now n = LaserLinkInfo.now(x, tier, link.isVault(), same, d2, loaded);
        long away = same ? Math.round(Math.sqrt(d2)) : 0;
        Component now = Component.translatable(LaserLinkInfo.REACH + "now." + n.name().toLowerCase(Locale.ROOT), away);
        return Component.translatable(LaserLinkInfo.REACH + "line", range, now);
    }
}

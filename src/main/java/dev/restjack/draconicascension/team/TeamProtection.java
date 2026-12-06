package dev.restjack.draconicascension.team;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Issue #14: with {@code protectOwnedBlocks} on, an owned DA block ({@link Owned}) can only be broken by someone who may
 * change it. The wrench pick-up ({@code Dismantle}) posts the same break event, so it follows the same rule.
 */
public final class TeamProtection {
    private TeamProtection() {}

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, TeamConfig.SPEC, MODID + "-teams.toml");
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, TeamProtection::onBreak);
    }

    /** May this player break this block entity? Always, with the switch off or for a block with no owner. */
    public static boolean mayBreak(boolean protect, BlockEntity be, ServerPlayer p) {
        if (!protect || !(be instanceof Owned o) || o.accessOwner() == null) return true;
        return TeamAccess.mayEdit(o.accessOwner(), p);
    }

    private static void onBreak(BreakBlockEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p)) return;
        BlockEntity be = e.getLevel().getBlockEntity(e.getPos());
        if (be == null || mayBreak(TeamConfig.protectBreaking(), be, p)) return;
        e.setCanceled(true);
        p.sendOverlayMessage(TeamAccess.blocked(((Owned) be).accessOwnerName()));
    }
}

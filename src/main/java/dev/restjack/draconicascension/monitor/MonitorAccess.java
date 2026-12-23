package dev.restjack.draconicascension.monitor;

import com.brandon3055.draconicevolution.lib.LoadedLookup;
import dev.restjack.draconicascension.team.Owned;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ward.WardFtb;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #648: who may change what a Monitor watches (an Energy Core, a Compact Core or a reactor), checked on every change,
 * not only when the binder links it. Watching stays the Monitor's own rule; turning the core off, its rate limits, its
 * pylons, linking a screen to it, and the reactor's "Shut down on alarm" also need access to the watched block itself:
 * <ul>
 *   <li>an owned DA block there (a Compact Core): its owner, their team or an operator;</li>
 *   <li>with FTB Chunks, a claimed chunk there: the claim's team, an allied team or an operator (an unclaimed chunk
 *   is open), the same rule as a Laser Drill's Rift Link to a container.</li>
 * </ul>
 * A player's change is checked for that player; what the Monitor does by itself (the reactor safety) and a computer's
 * {@code setActive} for the Monitor's owner, online or not.
 */
public final class MonitorAccess {
    private MonitorAccess() {}

    /**
     * GameTests only: a claim's team by position, in place of FTB Chunks (not installed on the test server). Each test
     * puts its own positions here and takes them out again; nothing else writes it.
     */
    public static final Map<GlobalPos, UUID> TEST_CLAIMS = new ConcurrentHashMap<>();

    /** May {@code p} change the block at {@code pos} (a binder's saved spot or the Monitor's link)? */
    public static boolean mayChange(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (TeamAccess.isOp(p)) return true;
        return mayChange(p.getUUID(), level, pos);
    }

    /** {@link #mayChange(ServerPlayer, ServerLevel, BlockPos)} for a player who may be offline (no op check); null: nobody. */
    public static boolean mayChange(@Nullable UUID who, ServerLevel level, BlockPos pos) {
        var server = level.getServer();
        if (LoadedLookup.isLoaded(level, pos) && level.getBlockEntity(pos) instanceof Owned o && o.accessOwner() != null
                && !TeamAccess.who(server, o.accessOwner(), who).mayEdit()) return false;
        UUID claim = claimTeam(level, pos);
        if (claim == null) return true;
        if (who == null) return false;
        return CoreMonitorLogic.claimAllows(claim, who, WardFtb.teamOf(who), WardFtb.allied(claim, who));
    }

    /** May {@code p} change what the Monitor {@code t} is linked to now? True while it watches nothing of the kind. */
    public static boolean mayChangeTarget(TileCoreMonitor t, ServerPlayer p) {
        ServerLevel target = targetLevel(t);
        return target == null || mayChange(p, target, t.linkPos.get());
    }

    /** May the Monitor act on its own (the reactor safety, a computer): its owner's access to what it watches. */
    public static boolean ownerMayChangeTarget(TileCoreMonitor t) {
        ServerLevel target = targetLevel(t);
        return target == null || mayChange(t.owner.get(), target, t.linkPos.get());
    }

    private static @Nullable ServerLevel targetLevel(TileCoreMonitor t) {
        if (!(t.getLevel() instanceof ServerLevel sl) || !t.isLinked() || t.watchesRift() || t.linkPos.get() == null) return null;
        Identifier dim = Identifier.tryParse(t.linkDim.get());
        return dim == null ? null : sl.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dim));
    }

    /** The FTB Chunks claim's team at {@code pos} (or a GameTest's), null when unclaimed. */
    static @Nullable UUID claimTeam(ServerLevel level, BlockPos pos) {
        UUID test = TEST_CLAIMS.get(GlobalPos.of(level.dimension(), pos));
        if (test != null) return test;
        return WardFtb.claim(level, pos.getX() >> 4, pos.getZ() >> 4).map(WardFtb.Claim::team).orElse(null);
    }
}

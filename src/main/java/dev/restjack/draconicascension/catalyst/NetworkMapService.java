package dev.restjack.draconicascension.catalyst;

import com.google.gson.JsonObject;
import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * The server side of the Network Map (#10): which Crystal Network Monitors a player's map lists, and their summary
 * ({@link NetworkMap}). Read-only: it takes each Monitor's last snapshot ({@link CatalystTile#mapState()}) and never
 * walks a network (#113). Listed: loaded Monitors the player or their team owns; no op-wide list, unowned Monitors are
 * not listed. The tablet's packet and Map page come in the next slice (docs/plans/network-map-and-guide.md).
 */
public final class NetworkMapService {
    private NetworkMapService() {}

    /** The player's Monitors, loaded ones only, with their last snapshots (nothing sorted or cut yet). */
    public static List<NetworkMap.Entry> entries(ServerPlayer player) {
        List<NetworkMap.Entry> out = new ArrayList<>();
        for (CatalystTile t : CatalystIndex.all()) {
            if (t.isRemoved() || t.getLevel() == null || !listed(t, player)) continue;
            var p = t.getBlockPos();
            out.add(new NetworkMap.Entry(t.getLevel().dimension().identifier().toString(), p.getX(), p.getY(), p.getZ(), t.mapState()));
        }
        return out;
    }

    /** Does this Monitor show on the player's map? Owner or team only (ops and strangers not). */
    static boolean listed(CatalystTile t, ServerPlayer player) {
        return t.accessOwner() != null && TeamAccess.who(t.accessOwner(), player).member();
    }

    /** The map summary for this player; {@code selected} is the row whose network is drawn (-1 for none). */
    public static JsonObject summary(ServerPlayer player, int selected) {
        NetworkMap.Viewer v = new NetworkMap.Viewer(player.level().dimension().identifier().toString(), player.getX(), player.getY(), player.getZ());
        return NetworkMap.summary(entries(player), v, selected);
    }
}

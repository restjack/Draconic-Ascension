package dev.restjack.draconicascension.catalyst;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The server side of the Network Map (#10): which Crystal Network Monitors a player's map lists, and their summary
 * ({@link NetworkMap}). Read-only: it takes each Monitor's last snapshot ({@link CatalystTile#mapState()}) and never
 * walks a network (#113). Listed: loaded Monitors the player or their team owns; no op-wide list, unowned Monitors are
 * not listed. The Map screen asks through {@link NetworkMapNet} (docs/plans/network-map-and-guide.md).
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

    /** Most Ward chunks sent for the picked network (pairs). */
    static final int MAX_WARD_CHUNKS = 4096;

    /**
     * The map summary with the Monitor at {@code dim} / {@code x y z} picked (null dim: the first row), plus {@code wc}:
     * the chunks the picked network's loaded Ward Crystals cover, as [cx, cz, cx, cz, ...]. The Wards come from
     * {@link WardIndex} by the positions in the Monitor's snapshot: no world reads, no walk.
     */
    public static JsonObject summary(ServerPlayer player, String dim, int x, int y, int z) {
        NetworkMap.Viewer v = new NetworkMap.Viewer(player.level().dimension().identifier().toString(), player.getX(), player.getY(), player.getZ());
        JsonObject o = NetworkMap.summary(entries(player), v, dim, x, y, z);
        int sel = o.get("sel").getAsInt();
        if (sel < 0) return o;
        JsonObject row = o.getAsJsonArray("mons").get(sel).getAsJsonObject();
        if (!row.has("n")) return o;
        JsonArray p = row.getAsJsonArray("p");
        Level level = levelOf(row.get("dim").getAsString(), new BlockPos(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt()));
        if (level != null) row.add("wc", wardChunks(level, row.getAsJsonArray("n")));
        return o;
    }

    /** The level of the indexed Monitor at this place (null when it is gone). */
    private static Level levelOf(String dim, BlockPos pos) {
        for (CatalystTile t : CatalystIndex.all()) {
            if (t.getLevel() != null && t.getBlockPos().equals(pos) && t.getLevel().dimension().identifier().toString().equals(dim)) return t.getLevel();
        }
        return null;
    }

    private static JsonArray wardChunks(Level level, JsonArray nodes) {
        Set<BlockPos> wards = new HashSet<>();
        for (JsonElement e : nodes) {
            JsonObject n = e.getAsJsonObject();
            if (!CatalystLogic.WARD.equals(CatalystLogic.kind(n)) || !n.has("p")) continue;
            JsonArray q = n.getAsJsonArray("p");
            wards.add(new BlockPos(q.get(0).getAsInt(), q.get(1).getAsInt(), q.get(2).getAsInt()));
        }
        Set<Long> seen = new HashSet<>();
        JsonArray out = new JsonArray();
        if (wards.isEmpty()) return out;
        for (WardCrystalTile w : WardIndex.all(level)) {
            if (!wards.contains(w.getBlockPos())) continue;
            for (long c : WardIndex.chunks(w)) {
                if (seen.size() >= MAX_WARD_CHUNKS || !seen.add(c)) continue;
                out.add((int) c);          // ChunkPos.pack: x in the low half
                out.add((int) (c >>> 32)); // z in the high half
            }
        }
        return out;
    }
}

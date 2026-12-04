package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ward.WardFtb;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.fml.ModList;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Teams for Rift (rule 3): FTB Teams when installed (through {@link WardFtb}, the same optional bridge the Ward Crystal
 * uses); else the player's vanilla scoreboard team; else the built-in party list in {@link RiftData} (/rift party).
 * A team is a UUID plus a display name; a player in no team has none (null).
 */
public final class RiftTeams {
    private RiftTeams() {}

    private static final boolean FTB = ModList.get() != null && ModList.get().isLoaded("ftbteams");

    public record Team(UUID id, String name) {}

    /** The player's team, or null when the player is in none (an FTB personal team counts as none). */
    public static Team of(MinecraftServer server, UUID player) {
        if (player == null || server == null) return null;
        if (FTB) {
            UUID t = WardFtb.teamOf(player);
            if (t != null && !t.equals(player)) return new Team(t, ftbName(server, player));
        }
        var profile = server.getPlayerList().getPlayer(player);
        String name = profile != null ? profile.getGameProfile().name() : offlineName(server, player);
        if (name != null) {
            PlayerTeam pt = server.getScoreboard().getPlayersTeam(name);
            if (pt != null) return new Team(UUID.nameUUIDFromBytes(("scoreboard:" + pt.getName()).getBytes(StandardCharsets.UTF_8)), pt.getName());
        }
        if (FTB) return null; // with FTB Teams the /rift party list is ignored (audit #2)
        RiftData data = RiftData.get(server);
        UUID leader = data.partyOf(player);
        if (leader != null) return new Team(UUID.nameUUIDFromBytes(("party:" + leader).getBytes(StandardCharsets.UTF_8)), data.partyNames.getOrDefault(leader, "Party"));
        return null;
    }

    public static boolean same(MinecraftServer server, UUID a, UUID b) {
        if (a == null || b == null) return false;
        if (a.equals(b)) return true;
        if (FTB && WardFtb.sameTeam(a, b)) return true;
        Team ta = of(server, a), tb = of(server, b);
        return ta != null && tb != null && ta.id().equals(tb.id());
    }

    /** The shared edit rule ({@link RiftLogic#mayEdit}) for a block owned by {@code owner}. */
    public static boolean mayEdit(UUID owner, net.minecraft.server.level.ServerPlayer p) {
        return RiftLogic.mayEdit(RiftEngine.admin(p), owner, p.getUUID(), owner != null && same(p.level().getServer(), owner, p.getUUID()));
    }

    /** The shared visibility rule ({@link RiftLogic#seesAll}) for a block owned by {@code owner}. */
    public static boolean seesAll(UUID owner, net.minecraft.server.level.ServerPlayer p) {
        return RiftLogic.seesAll(RiftEngine.admin(p), owner, p.getUUID(), owner != null && same(p.level().getServer(), owner, p.getUUID()));
    }

    public static boolean inTeam(MinecraftServer server, UUID player, UUID team) {
        if (team == null) return false;
        Team t = of(server, player);
        return t != null && t.id().equals(team);
    }

    /** Name of an offline player from the server's user cache, so scoreboard teams work while they are away (audit #6). */
    private static String offlineName(MinecraftServer server, UUID player) {
        try {
            return server.services().nameToIdCache().get(player).map(net.minecraft.server.players.NameAndId::name).orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String ftbName(MinecraftServer server, UUID player) {
        try {
            return Impl.name(player);
        } catch (Throwable t) {
            return "Team";
        }
    }

    /** FTB classes only load here, and only when FTB Teams is installed. */
    private static final class Impl {
        static String name(UUID player) {
            var api = dev.ftb.mods.ftbteams.api.FTBTeamsAPI.api();
            return api.getManager().getTeamForPlayerID(player).map(t -> t.getName().getString()).orElse("Team");
        }
    }
}

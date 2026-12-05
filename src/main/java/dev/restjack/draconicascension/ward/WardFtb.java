package dev.restjack.draconicascension.ward;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.util.Optional;
import java.util.UUID;

/**
 * FTB Teams / FTB Chunks, both optional. Every FTB class is touched only inside {@link Impl}, which loads only when the
 * mod is present, so the ward works (owner-only, no claim overlay) without them.
 */
public final class WardFtb {
    private WardFtb() {}

    private static final boolean TEAMS = ModList.get().isLoaded("ftbteams");
    private static final boolean CHUNKS = ModList.get().isLoaded("ftbchunks");

    /** A claim on the map: the owning team's id and display name. */
    public record Claim(UUID team, String name) {}

    public static boolean sameTeam(UUID a, UUID b) {
        if (a == null || b == null) return false;
        if (a.equals(b)) return true;
        try {
            return TEAMS && Impl.sameTeam(a, b);
        } catch (Throwable t) {
            return false;
        }
    }

    /** The player's team id (party or personal), or the player id without FTB Teams. */
    public static UUID teamOf(UUID player) {
        if (player == null) return null;
        try {
            return TEAMS ? Impl.teamOf(player).orElse(player) : player;
        } catch (Throwable t) {
            return player;
        }
    }

    /** Does the FTB team {@code team} rank {@code player} as an ally or better (member, officer, owner)? */
    public static boolean allied(UUID team, UUID player) {
        if (team == null || player == null || !TEAMS) return false;
        try {
            return Impl.allied(team, player);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Test hook (GameTests only, FTB Chunks can't load there): when set, it answers every claim lookup. Null in play. */
    interface ClaimOverride {
        Optional<Claim> claim(Level level, int chunkX, int chunkZ);
    }

    static volatile ClaimOverride claimOverride;

    public static Optional<Claim> claim(Level level, int chunkX, int chunkZ) {
        ClaimOverride test = claimOverride;
        if (test != null) return test.claim(level, chunkX, chunkZ);
        if (!CHUNKS) return Optional.empty();
        try {
            return Impl.claim(level, chunkX, chunkZ);
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    private static final class Impl {
        static boolean sameTeam(UUID a, UUID b) {
            var api = FTBTeamsAPI.api();
            return api.isManagerLoaded() && api.getManager().arePlayersInSameTeam(a, b);
        }

        static Optional<UUID> teamOf(UUID player) {
            var api = FTBTeamsAPI.api();
            if (!api.isManagerLoaded()) return Optional.empty();
            return api.getManager().getTeamForPlayerID(player).map(Team::getId);
        }

        static boolean allied(UUID team, UUID player) {
            var api = FTBTeamsAPI.api();
            if (!api.isManagerLoaded()) return false;
            // TeamRank is reached by reflection: its class refers to FTB Library, which is not on our compile path
            return api.getManager().getTeamByID(team).map(t -> {
                try {
                    Object rank = t.getClass().getMethod("getRankForPlayer", UUID.class).invoke(t, player);
                    return rank != null && (Boolean) rank.getClass().getMethod("isAllyOrBetter").invoke(rank);
                } catch (ReflectiveOperationException e) {
                    return false;
                }
            }).orElse(false);
        }

        static Optional<Claim> claim(Level level, int x, int z) {
            var api = FTBChunksAPI.api();
            if (!api.isManagerLoaded()) return Optional.empty();
            return api.getOwningTeam(level, new ChunkPos(x, z)).map(t -> new Claim(t.getId(), t.getName().getString()));
        }
    }
}

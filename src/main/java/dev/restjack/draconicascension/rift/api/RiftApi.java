package dev.restjack.draconicascension.rift.api;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Shared contract between the Rift channel engine and everything that draws from or feeds a channel (Rift Charger,
 * Rift Link module, Rift Magnet, ComputerCraft, KubeJS). The channel engine installs the real implementation with
 * {@link #install} during mod setup; until then (or if it fails) every call is a harmless no-op.
 *
 * <p>All amounts are OP. Fees are applied by the implementation, never by callers: {@link RiftChannels#draw} returns
 * what the caller actually receives after the fee.
 */
public final class RiftApi {
    private RiftApi() {}

    private static RiftChannels channels = RiftChannels.NONE;

    public static RiftChannels channels() {
        return channels;
    }

    public static void install(RiftChannels impl) {
        channels = impl == null ? RiftChannels.NONE : impl;
    }

    /** Who is asking, from where, and why. Used for permissions, distance/dimension fees and the channel log. */
    public record Access(UUID actor, ResourceKey<Level> dimension, BlockPos pos, Purpose purpose, int tier, boolean upgrade) {
        /** No tier given: counts as Chaotic (0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic, 4 Creative). */
        public Access(UUID actor, ResourceKey<Level> dimension, BlockPos pos, Purpose purpose) {
            this(actor, dimension, pos, purpose, 3, false);
        }
    }

    /** What the power is for. Each purpose can carry its own fee multiplier in the config. */
    public enum Purpose { BLOCK, PLAYER_CHARGE, MAGNET, COMPUTER, SCRIPT }

    public enum Visibility { PRIVATE, TEAM, PUBLIC }

    /** Read-only snapshot of a channel for screens, Jade, ComputerCraft and scripts. */
    public record ChannelView(UUID id, String name, int color, UUID owner, Visibility visibility,
                              long stored, long capacity, long flowIn, long flowOut, int crystals, int online) {}

    public interface RiftChannels {
        /**
         * Take up to {@code amount} OP out of the channel for {@code access}. Returns the OP the caller receives
         * (after fee). Returns 0 if the actor may not receive from this channel or the channel can't reach
         * {@code access.dimension()}.
         */
        long draw(UUID channel, long amount, Access access, boolean simulate);

        /**
         * Put up to {@code amount} OP into the channel. Returns the OP accepted from the caller (gross: the fee is part of
         * it). Like a crystal at {@code access}'s place and tier, the power only reaches members and stores in range, and
         * each pair pays its fee.
         */
        long feed(UUID channel, long amount, Access access, boolean simulate);

        Optional<ChannelView> view(UUID channel);

        /** Channels the player may see, for channel pickers in other blocks' screens. */
        List<ChannelView> visibleTo(ServerPlayer player);

        /** True if {@code actor} may receive power from the channel. */
        boolean canDraw(UUID channel, UUID actor);

        /**
         * Added by rift/charging (Rift Link module, #52): distance in blocks from {@code pos} to the channel's nearest
         * online crystal in {@code dimension}; empty when the channel has no online crystal in that dimension.
         */
        default java.util.OptionalDouble nearestCrystal(UUID channel, ResourceKey<Level> dimension, BlockPos pos) {
            return java.util.OptionalDouble.empty();
        }

        /** Every channel on the server (admin tools, scripts). Added by rift/core. */
        default List<ChannelView> all() { return List.of(); }

        /** The channel's wireless redstone signal 0..15 (#60). Added by rift/core. */
        default int signal(UUID channel) { return 0; }

        /** True if {@code actor} may send power into the channel. Added by rift/core. */
        default boolean canFeed(UUID channel, UUID actor) { return false; }

        /** Last 60 s of flow, one sample per second, OP/t: {in[60], out[60]}, oldest first (#62). Added by rift/core. */
        default long[][] history(UUID channel) { return new long[][]{new long[60], new long[60]}; }

        /**
         * Channels {@code actor} (a player id) may draw from, for blocks and computers that have no player at hand
         * (added by rift/gadgets for ComputerCraft; the default keeps older implementations compiling).
         */
        default List<ChannelView> drawableBy(UUID actor) {
            return List.of();
        }

        RiftChannels NONE = new RiftChannels() {
            public long draw(UUID c, long a, Access x, boolean s) { return 0; }
            public long feed(UUID c, long a, Access x, boolean s) { return 0; }
            public Optional<ChannelView> view(UUID c) { return Optional.empty(); }
            public List<ChannelView> visibleTo(ServerPlayer p) { return List.of(); }
            public boolean canDraw(UUID c, UUID a) { return false; }
            public java.util.OptionalDouble nearestCrystal(UUID c, ResourceKey<Level> d, BlockPos p) { return java.util.OptionalDouble.empty(); }
        };
    }
}

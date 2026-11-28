package dev.restjack.draconicascension.rift.api;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.Event;

import java.util.UUID;

/**
 * Rift events (#57), posted on {@code NeoForge.EVENT_BUS} on the server thread. Other mods listen with
 * {@code @SubscribeEvent}; KubeJS pack makers with
 * {@code NativeEvents.onEvent('dev.restjack.draconicascension.rift.api.RiftEvent$ChannelLow', e => { ... })}.
 * All fields are read-only. Read more with {@link RiftApi#channels()}.
 */
public abstract class RiftEvent extends Event {
    private final UUID channel;
    private final String channelName;

    protected RiftEvent(UUID channel, String channelName) {
        this.channel = channel;
        this.channelName = channelName;
    }

    public UUID getChannel() { return channel; }

    public String getChannelName() { return channelName; }

    /** A channel was made. */
    public static class ChannelCreated extends RiftEvent {
        private final UUID owner;

        public ChannelCreated(UUID channel, String name, UUID owner) {
            super(channel, name);
            this.owner = owner;
        }

        public UUID getOwner() { return owner; }
    }

    /** A channel was deleted (by its owner or an admin). Its crystals keep their settings and stop. */
    public static class ChannelRemoved extends RiftEvent {
        public ChannelRemoved(UUID channel, String name) {
            super(channel, name);
        }
    }

    /** A block joined or left a channel ({@code joined} false = left). */
    public static class Membership extends RiftEvent {
        private final UUID player;
        private final ResourceKey<Level> dimension;
        private final BlockPos pos;
        private final boolean joined;

        public Membership(UUID channel, String name, UUID player, ResourceKey<Level> dimension, BlockPos pos, boolean joined) {
            super(channel, name);
            this.player = player;
            this.dimension = dimension;
            this.pos = pos;
            this.joined = joined;
        }

        public UUID getPlayer() { return player; }

        public ResourceKey<Level> getDimension() { return dimension; }

        public BlockPos getPos() { return pos; }

        public boolean isJoined() { return joined; }
    }

    /** A crystal on the channel went online or offline (unloaded, redstone, no access, switched off). */
    public static class CrystalState extends RiftEvent {
        private final ResourceKey<Level> dimension;
        private final BlockPos pos;
        private final boolean online;

        public CrystalState(UUID channel, String name, ResourceKey<Level> dimension, BlockPos pos, boolean online) {
            super(channel, name);
            this.dimension = dimension;
            this.pos = pos;
            this.online = online;
        }

        public ResourceKey<Level> getDimension() { return dimension; }

        public BlockPos getPos() { return pos; }

        public boolean isOnline() { return online; }
    }

    /** Once a second for every channel that moved power: OP per tick in, out and spent on fees over the last second. */
    public static class Flow extends RiftEvent {
        private final long in, out, fees;

        public Flow(UUID channel, String name, long in, long out, long fees) {
            super(channel, name);
            this.in = in;
            this.out = out;
            this.fees = fees;
        }

        public long getIn() { return in; }

        public long getOut() { return out; }

        public long getFees() { return fees; }
    }

    /** A channel lost its last source, or an output ran dry ({@code reason}: "source" or "dry"). */
    public static class ChannelLow extends RiftEvent {
        private final String reason;

        public ChannelLow(UUID channel, String name, String reason) {
            super(channel, name);
            this.reason = reason;
        }

        public String getReason() { return reason; }
    }

    /** The wireless redstone signal on a channel changed (#60), 0..15. */
    public static class Signal extends RiftEvent {
        private final int strength;

        public Signal(UUID channel, String name, int strength) {
            super(channel, name);
            this.strength = strength;
        }

        public int getStrength() { return strength; }
    }
}

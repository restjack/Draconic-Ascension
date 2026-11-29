package dev.restjack.draconicascension.rift;

import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.UUID;

/** A loaded block on a channel: a crystal / gate ({@link RiftCrystalTile}) or a device ({@link RiftDeviceTile}). */
public interface RiftNode {
    UUID riftChannel();

    UUID riftOwner();

    int riftKind();

    int riftTier();

    int riftMode();

    /** Joined, allowed, enabled and redstone says go (decided once a second by the node). */
    boolean riftOnline();

    /** Take ownership of a block that has none (first editor, audit #13). */
    default void riftClaim(net.minecraft.server.level.ServerPlayer p) {}

    default BlockEntity riftTile() {
        return (BlockEntity) this;
    }
}

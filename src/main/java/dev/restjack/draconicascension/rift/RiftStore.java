package dev.restjack.draconicascension.rift;

/**
 * A channel member that is the channel's own store (#33): a Compact Energy Core with "Channel storage" on (it replaced
 * the Rift Cell). The engine fills it from what is left each tick and drains it after every crystal source ran dry.
 */
public interface RiftStore extends RiftNode {
    long storeStored();

    long storeRoom();

    long storeExtract(long amount);

    long storeInsert(long amount);

    /**
     * Where the store is for reach, the cross-dimension rule and fees (audit M3): its own place and dimension, at its Rift
     * tier ({@link #riftTier()}), with no Dimensional upgrade.
     */
    RiftLogic.End storeEnd();
}

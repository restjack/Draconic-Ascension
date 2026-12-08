package dev.restjack.draconicascension.rift;

/**
 * A channel member that sends a wireless redstone strength (#60) without being a Rift Crystal: the Chaotic Draconic
 * Sensor (job 09). The engine takes the strongest online sender. Rift Crystals no longer send or give it (#90); the
 * Sensor's send is removed in #118.
 */
public interface RiftSignalSender extends RiftNode {
    /** 0..15, read every engine tick. */
    int riftSignal();
}

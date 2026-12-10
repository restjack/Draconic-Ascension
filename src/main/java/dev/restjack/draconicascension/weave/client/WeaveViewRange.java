package dev.restjack.draconicascension.weave.client;

/**
 * #263: how far away a Weave crystal is still drawn. 128 blocks while the player holds a Crystal Binder (to see a big
 * Weave's links), 64 blocks otherwise, like most block renderers. Plain maths (no Minecraft), unit-tested. Only the
 * drawing changes; the Weave works the same at any range.
 */
final class WeaveViewRange {
    private WeaveViewRange() {}

    /** Draw range in blocks with the Binder in hand, and without it. */
    static final int WITH_BINDER = 128, WITHOUT_BINDER = 64;

    static int blocks(boolean binderHeld) {
        return binderHeld ? WITH_BINDER : WITHOUT_BINDER;
    }
}

package dev.restjack.draconicascension.weave.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #263: Weave crystals draw to 128 blocks only with the Crystal Binder in hand, 64 otherwise. */
class WeaveViewRangeTest {
    @Test
    void binderInHandDrawsTo128() {
        assertEquals(128, WeaveViewRange.blocks(true));
    }

    @Test
    void withoutBinderDrawsTo64() {
        assertEquals(64, WeaveViewRange.blocks(false));
    }
}

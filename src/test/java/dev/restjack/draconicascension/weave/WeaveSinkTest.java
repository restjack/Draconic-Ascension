package dev.restjack.draconicascension.weave;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** #668: how far a Weave Relay or I/O sits down onto the block below, per kind of block (outline top in sixteenths). */
class WeaveSinkTest {
    private static int on(double topSixteenths) {
        return WeaveSink.of(true, topSixteenths / 16D);
    }

    @Test
    void lowBlocksPullItDown() {
        assertEquals(8, on(8), "bottom slab");
        assertEquals(1, on(15), "dirt path / farmland");
        assertEquals(15, on(1), "carpet / moss carpet");
        assertEquals(13, on(3), "closed bottom trapdoor");
        assertEquals(2, on(14), "chest");
    }

    @Test
    void snowLayersByHeight() {
        for (int layers = 2; layers <= 7; layers++) assertEquals(16 - 2 * layers, on(2 * layers), layers + " snow layers");
        assertEquals(0, on(16), "8 snow layers are a full block");
    }

    @Test
    void fullAndTallBlocksDoNot() {
        assertEquals(0, on(16), "full block, top slab, stairs, soul sand (full outline)");
        assertEquals(0, on(24), "fence / wall (taller than a block)");
    }

    @Test
    void nothingToStandOnDoesNot() {
        assertEquals(0, WeaveSink.of(false, 10 / 16D), "torch, flower, a single snow layer: no collision");
        assertEquals(0, WeaveSink.of(true, 0), "no height");
        assertEquals(0, WeaveSink.of(true, Double.NEGATIVE_INFINITY), "empty outline");
        assertEquals(0, WeaveSink.of(true, Double.NaN), "bad height");
    }

    @Test
    void neverMoreThanTheMax() {
        assertEquals(WeaveSink.MAX, on(0.2), "a sliver of a block still leaves the look inside the block below");
        for (int top = 0; top <= 32; top++) {
            int s = on(top);
            assertEquals(true, s >= 0 && s <= WeaveSink.MAX, "top " + top + " gave " + s);
        }
    }
}

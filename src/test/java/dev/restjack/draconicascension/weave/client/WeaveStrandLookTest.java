package dev.restjack.draconicascension.weave.client;

import dev.restjack.draconicascension.weave.WeaveSides;
import dev.restjack.draconicascension.weave.client.WeaveStrandLook.Look;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #321: each strand kind's look, and the energy zigzag and band sums. */
class WeaveStrandLookTest {
    @Test
    void eachTypeHasItsOwnLook() {
        assertEquals(Look.DASHES, WeaveStrandLook.of(WeaveSides.ITEMS));
        assertEquals(Look.WAVE, WeaveStrandLook.of(WeaveSides.FLUIDS));
        assertEquals(Look.ZIGZAG, WeaveStrandLook.of(WeaveSides.ENERGY));
        assertEquals(Look.DOTS, WeaveStrandLook.of(WeaveSides.REDSTONE));
        assertEquals(WeaveSides.TYPES, Look.values().length, "one look per type");
    }

    @Test
    void unknownTypesDrawAsRedstoneDid() {
        assertEquals(Look.DOTS, WeaveStrandLook.of(-1));
        assertEquals(Look.DOTS, WeaveStrandLook.of(WeaveSides.TYPES));
    }

    @Test
    void energyRunsFaster() {
        assertEquals(2F, WeaveStrandLook.speed(Look.ZIGZAG));
        for (Look l : new Look[]{Look.DASHES, Look.WAVE, Look.DOTS}) assertEquals(1F, WeaveStrandLook.speed(l));
    }

    @Test
    void zigIsATriangleWave() {
        float p = 0.3F;
        assertEquals(0F, WeaveStrandLook.zig(0, p), 1e-5);
        assertEquals(1F, WeaveStrandLook.zig(p / 4, p), 1e-5);
        assertEquals(0F, WeaveStrandLook.zig(p / 2, p), 1e-5);
        assertEquals(-1F, WeaveStrandLook.zig(p * 3 / 4, p), 1e-5);
        assertEquals(0.5F, WeaveStrandLook.zig(p / 8, p), 1e-5);
        for (float a = -2; a < 2; a += 0.013F) {
            float z = WeaveStrandLook.zig(a, p);
            assertTrue(z >= -1 - 1e-5 && z <= 1 + 1e-5, "within the height at " + a);
            assertEquals(z, WeaveStrandLook.zig(a + p, p), 1e-4, "repeats every period at " + a);
        }
    }

    @Test
    void onlyEnergyBandsFlicker() {
        assertEquals(0.35F, WeaveStrandLook.bandWhite(WeaveSides.ENERGY, 0), 1e-5, "still: a steady light band");
        for (float t = 0; t < 100; t += 0.7F) {
            float w = WeaveStrandLook.bandWhite(WeaveSides.ENERGY, t);
            assertTrue(w >= 0.2F - 1e-5 && w <= 0.5F + 1e-5);
            assertEquals(0F, WeaveStrandLook.bandWhite(WeaveSides.ITEMS, t));
            assertEquals(0F, WeaveStrandLook.bandWhite(WeaveSides.FLUIDS, t));
            assertEquals(0F, WeaveStrandLook.bandWhite(WeaveSides.REDSTONE, t));
        }
    }
}

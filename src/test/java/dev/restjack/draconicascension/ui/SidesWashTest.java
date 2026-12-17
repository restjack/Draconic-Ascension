package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #531: the Sides 3D view's washes sit a little outside their block, one quad per face toward the camera. */
class SidesWashTest {
    @Test
    void washFacesSitJustOutsideTheBlock() {
        boolean[] toward = {false, true, false, false, true, false};
        float[] q = SidesWash.quads(2, 0, -1, toward);
        assertEquals(2 * 12, q.length);
        double edge = 0.5 + SidesWash.OUT;
        int[] centre = {2, 0, -1};
        for (int i = 0; i < q.length; i += 3) {
            double far = 0;
            for (int a = 0; a < 3; a++) {
                double d = Math.abs(q[i + a] - centre[a]);
                assertTrue(d <= edge + 1e-5, "inside the grown box");
                far = Math.max(far, d);
            }
            assertEquals(edge, far, 1e-5, "every corner on the grown box, never on the block's own face");
        }
    }

    @Test
    void noFacesNoQuads() {
        assertEquals(0, SidesWash.quads(0, 0, 0, new boolean[6]).length);
    }

    @Test
    void pointedAtIsLighterAndMoreSolid() {
        int fill = 0x80000000 | 0x3366CC, lit = SidesWash.litFill(fill);
        assertTrue((lit >>> 24) > 0x80);
        for (int sh = 0; sh <= 16; sh += 8) assertTrue((lit >> sh & 0xFF) >= (fill >> sh & 0xFF));
    }
}

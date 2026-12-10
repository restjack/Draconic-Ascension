package dev.restjack.draconicascension.client;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #262: the status glow now takes its corners and back normal from {@link HaloQuad#quad} (one array) instead of
 * {@link HaloQuad#centre}, {@link HaloQuad#corners} and {@link HaloQuad#rotate} (eight arrays). Both ways must give the
 * same floats, bit for bit, for any core, push, camera turn and size.
 */
class HaloQuadArrayTest {
    private static void check(float x, float y, float z, float front, float qx, float qy, float qz, float qw, float r) {
        float[] c = HaloQuad.centre(x, y, z, front);
        float[][] corners = HaloQuad.corners(c, qx, qy, qz, qw, r);
        float[] back = HaloQuad.rotate(0, 0, 1, qx, qy, qz, qw);
        float[] out = HaloQuad.quad(x, y, z, front, qx, qy, qz, qw, r, new float[HaloQuad.QUAD_FLOATS]);
        for (int i = 0; i < 4; i++)
            for (int k = 0; k < 3; k++)
                assertEquals(Float.floatToRawIntBits(corners[i][k]), Float.floatToRawIntBits(out[i * 3 + k]), "corner " + i + " axis " + k);
        for (int k = 0; k < 3; k++) assertEquals(Float.floatToRawIntBits(back[k]), Float.floatToRawIntBits(out[12 + k]), "back " + k);
    }

    @Test
    void sameAsTheOldArrays() {
        Random rnd = new Random(262);
        for (int n = 0; n < 20_000; n++) {
            float qx = rnd.nextFloat() - 0.5F, qy = rnd.nextFloat() - 0.5F, qz = rnd.nextFloat() - 0.5F, qw = rnd.nextFloat() - 0.5F;
            float len = (float) Math.sqrt(qx * qx + qy * qy + qz * qz + qw * qw);
            float front = n % 5 == 0 ? 0 : rnd.nextFloat() * 0.2F;
            check((rnd.nextFloat() - 0.5F) * 60, (rnd.nextFloat() - 0.5F) * 30, (rnd.nextFloat() - 0.5F) * 60, front,
                    qx / len, qy / len, qz / len, qw / len, 0.05F + rnd.nextFloat() * 0.2F);
        }
        // the eye inside the push distance, and an unturned camera
        check(0.01F, 0.02F, -0.03F, 0.11F, 0, 0, 0, 1, 0.13F);
        check(2, 1, 3, 0.1F, 0, 0, 0, 1, 0.13F);
    }
}

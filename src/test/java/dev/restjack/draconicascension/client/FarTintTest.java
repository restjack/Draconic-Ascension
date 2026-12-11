package dev.restjack.draconicascension.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #370: the far look's crystal tint keeps each channel in its own byte (CCL's packer spilled a channel over 1 into the next). */
class FarTintTest {
    /** DE's crystal tier colours (RiftModel.TIER_COLOUR, client only): Drake, Wyvern, Draconic, Chaotic. */
    private static final int[] DE = {0x00CCFF, 0xCC1AFF, 0xFFB333, 0xFF1F1F};

    private static int r(int rgba) { return rgba >>> 24; }
    private static int g(int rgba) { return rgba >> 16 & 255; }
    private static int b(int rgba) { return rgba >> 8 & 255; }

    /** What CCL's Colour.packRGBA(float...) did: no clamp, no mask. */
    private static int ccl(float r, float g, float b) {
        return (int) (r * 255) << 24 | (int) (g * 255) << 16 | (int) (b * 255) << 8 | 255;
    }

    @Test
    void inRangeColoursPackAsCclDid() {
        assertEquals(ccl(0.7F * 1.4F, 0.05F * 1.4F, 0.35F * 1.4F), FarTint.rgba(0.7F, 0.05F, 0.35F, 1.4F), "the real Ward's rose is unchanged");
        assertEquals(0xFF, FarTint.rgba(0, 0, 0, 1.4F) & 255, "full alpha");
    }

    @Test
    void theFieldChaoticTealStaysTealNotNavy() {
        int old = ccl(0.04F * 1.4F, 0.72F * 1.4F, 0.66F * 1.4F), now = FarTint.rgba(0.04F, 0.72F, 0.66F, 1.4F);
        assertTrue(g(old) < 10, "the old pack lost the green (navy): " + Integer.toHexString(old));
        assertEquals(255, g(now));
        assertTrue(b(now) > 200 && r(now) < 30, "teal: " + Integer.toHexString(now));
    }

    @Test
    void theDecoWardTiersKeepDeHues() {
        int[] t = new int[4];
        for (int i = 0; i < 4; i++) {
            int c = DE[i];
            t[i] = FarTint.rgba((c >> 16 & 255) / 255F * 0.8F, (c >> 8 & 255) / 255F * 0.8F, (c & 255) / 255F * 0.8F, 1.4F);
        }
        assertTrue(b(t[0]) == 255 && g(t[0]) > 200 && r(t[0]) == 0, "Drake cyan, not green: " + Integer.toHexString(t[0]));
        assertTrue(b(t[1]) == 255 && r(t[1]) > 200 && g(t[1]) < 40, "Wyvern purple, not red: " + Integer.toHexString(t[1]));
        assertTrue(r(t[2]) == 255 && g(t[2]) > 150 && b(t[2]) < 80, "Draconic gold, not green: " + Integer.toHexString(t[2]));
        assertTrue(r(t[3]) == 255 && g(t[3]) < 50 && b(t[3]) < 50, "Chaotic red, not black: " + Integer.toHexString(t[3]));
    }
}

package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Run 2f: the vault's box textures sit on the shared sides drawing (geometry tests: {@code SidesIsoTest}, #87). */
class VaultIsoTest {
    @Test
    void theBoxTextureSharesTheScale() {
        // iso_single.png is drawn with scale 22 and its centre at (32, 34) inside its 64x64 (tools/make_vault_gui.py)
        assertEquals(VaultIso.BOX_X + 32, VaultIso.ISO.cx, 1e-9);
        assertEquals(VaultIso.BOX_Y + 34, VaultIso.ISO.cy, 1e-9);
        assertEquals(22, VaultIso.ISO.scale, 1e-9);
        assertEquals(112, VaultIso.SIZE);
        // iso_double.png (112x72) has its centre at (56, 40)
        assertEquals(VaultIso.DOUBLE_X + 56, VaultIso.ISO.cx, 1e-9);
        assertEquals(VaultIso.DOUBLE_Y + 40, VaultIso.ISO.cy, 1e-9);
    }
}

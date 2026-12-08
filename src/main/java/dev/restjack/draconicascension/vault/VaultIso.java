package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.SidesIso;

/**
 * The settings page's isometric vault (run 2f): where the vault's own box textures go in the shared sides drawing
 * ({@link SidesIso#VAULT}, moved to the {@code ui} package in #87). The texture {@code iso_single.png} (64x64) is drawn
 * at {@link #BOX_X}, {@link #BOX_Y} with the drawing's scale and centre; the double's {@code iso_double.png} (112x72) at
 * {@link #DOUBLE_X}, {@link #DOUBLE_Y}.
 */
public final class VaultIso {
    private VaultIso() {}

    public static final SidesIso ISO = SidesIso.VAULT;
    public static final int SIZE = ISO.size, BOX = 64, BOX_X = (SIZE - BOX) / 2, BOX_Y = (SIZE - BOX) / 2 - 2;
    public static final int DOUBLE_W = 112, DOUBLE_H = 72, DOUBLE_X = (int) ISO.cx - 56, DOUBLE_Y = (int) ISO.cy - 40;
}

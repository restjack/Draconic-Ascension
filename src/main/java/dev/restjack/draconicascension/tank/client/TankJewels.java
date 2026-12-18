package dev.restjack.draconicascension.tank.client;

import dev.restjack.draconicascension.vault.VaultLogic;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * #485: where the Rift Tank's three key jewels sit on its top plate, and their colours. No game classes, so a unit test
 * can check it.
 * <ul>
 *     <li>The top plate spans pixels 5..11 on x and z (centred on 8). The row is three 1.5 px jewels with 0.5 px gaps
 *     (5.25..10.75), centred on 8 on both axes and inside the plate.</li>
 *     <li>A key colour that is not set draws nothing, so a fresh tank shows the clean plate.</li>
 *     <li>A set colour is a small gem like the Rift Vault's inlays: the dye lifted the same way
 *     ({@link VaultLogic#inlayColour}), a lighter corner at the top left and a darker edge at the bottom right. Each
 *     jewel is a 3 x 3 grid of 0.5 px cells.</li>
 * </ul>
 */
public final class TankJewels {
    private TankJewels() {}

    /** The top plate's edges, in pixels. */
    public static final float PLATE_MIN = 5, PLATE_MAX = 11;
    /** One jewel's side and the gap between jewels, in pixels. */
    public static final float SIZE = 1.5F, GAP = 0.5F;
    /** A jewel's cells per side (0.5 px each). */
    public static final int GRID = 3;
    static final float CELL = SIZE / GRID;
    /** The row's left edge and the jewels' near edge (z), in pixels. */
    public static final float ROW_X = 8 - (3 * SIZE + 2 * GAP) / 2, ROW_Z = 8 - SIZE / 2;

    /** One flat cell, in pixels: x0..x1, z0..z1, colour (ARGB, opaque). */
    public record Cell(float x0, float z0, float x1, float z1, int argb) {}

    /** Jewel {@code i}'s left edge, in pixels. */
    public static float x0(int i) {
        return ROW_X + i * (SIZE + GAP);
    }

    /** A key colour (dye id 0..15) is set; -1 or anything else is not. */
    public static boolean set(int key) {
        return key >= 0 && key <= 15;
    }

    /**
     * The cells to draw for the three key colours; {@code dyeRgb} gives a dye id's colour (0xRRGGBB). Unset colours
     * give no cells.
     */
    public static List<Cell> cells(int[] key, IntUnaryOperator dyeRgb) {
        List<Cell> out = new ArrayList<>();
        for (int i = 0; i < 3 && i < key.length; i++) {
            if (!set(key[i])) continue;
            int rgb = dyeRgb.applyAsInt(key[i]);
            float x = x0(i);
            for (int cz = 0; cz < GRID; cz++)
                for (int cx = 0; cx < GRID; cx++)
                    out.add(new Cell(x + cx * CELL, ROW_Z + cz * CELL, x + (cx + 1) * CELL, ROW_Z + (cz + 1) * CELL, cellColour(rgb, cx, cz)));
        }
        return out;
    }

    /**
     * Cell ({@code cx}, {@code cz}) of a {@value #GRID} x {@value #GRID} jewel in dye colour {@code dyeRgb} (0xRRGGBB),
     * opaque ARGB: the lifted dye, a lighter top-left corner, a darker bottom and right edge. Also the Weave I/O's lit
     * channel jewels (#565).
     */
    public static int cellColour(int dyeRgb, int cx, int cz) {
        int base = VaultLogic.inlayColour(dyeRgb, 1);
        if (cx == 0 && cz == 0) return mix(base, 0xFFFFFF, 0.5F);
        if ((cx == GRID - 1 && cz > 0) || (cz == GRID - 1 && cx > 0)) return scale(base, 0.55F);
        return base;
    }

    static int mix(int argb, int rgb, float t) {
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = argb >> shift & 0xFF, b = rgb >> shift & 0xFF;
            out |= Math.round(a + (b - a) * t) << shift;
        }
        return 0xFF000000 | out;
    }

    static int scale(int argb, float f) {
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) out |= Math.round((argb >> shift & 0xFF) * f) << shift;
        return 0xFF000000 | out;
    }
}

package dev.restjack.draconicascension.deco;

import java.util.List;

/**
 * #224: the Decorative Crystal's plain numbers and keys (no Minecraft, so unit tests can read them): the style keys and
 * their hitboxes, the light steps, the tilt and the base. {@link DecoCrystal} holds the block property values built on
 * them. Same keys and boxes as tools/deco_crystal_mesh.py ({@code DecoCrystalFilesTest} checks every mesh fits its box).
 */
public final class DecoCrystalLook {
    private DecoCrystalLook() {}

    public static final String ID = "decorative_crystal";

    /** Style keys, in picker order: the Rift, Field, Weave, Celestial, Fusion Conductor and Chaos crystals. */
    public static final List<String> STYLES = List.of("rift", "field", "weave", "celestial", "conductor", "chaos");
    /** Per style: the half width and the height (y0 to y1) of its box in the floor model, in pixels. */
    static final double[] HW = {2.0, 3.75, 4.0, 3.0, 2.0, 2.75}, Y0 = {3, 3, 5, 3, 3, 3}, Y1 = {15, 15, 11, 15, 15, 15};
    /** Motion keys: still (baked model), then the two opt-in moves. */
    public static final List<String> MOTIONS = List.of("still", "spin", "bob");

    /** The light steps: the {@code light} property is the index. */
    public static final int[] LIGHT_LEVELS = {0, 5, 10, 15};
    public static final int DEFAULT_LIGHT = 2;

    /** The tilted look leans the crystal this far about the x axis through its foot (8, {@link #FOOT}, 8), top to the north. */
    public static final double TILT_DEG = 22.5, FOOT = 3;

    /** The base under the crystal, floor model, pixels: x / z from 4 to 12, y from 0 to 3. */
    public static final double[] BASE_BOX = {4, 0, 4, 12, 3, 12};

    /** Style {@code style}'s box in the floor model (pixels: x1, y1, z1, x2, y2, z2); tilted, the box round the leaned box. */
    public static double[] box(int style, boolean tilted) {
        double hw = HW[style];
        double[] b = {8 - hw, Y0[style], 8 - hw, 8 + hw, Y1[style], 8 + hw};
        if (!tilted) return b;
        double a = Math.toRadians(TILT_DEG), cos = Math.cos(a), sin = Math.sin(a);
        double[] out = {b[0], Double.MAX_VALUE, Double.MAX_VALUE, b[3], -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (double y : new double[]{b[1], b[4]})
            for (double z : new double[]{b[2], b[5]}) {
                double dy = y - FOOT, dz = z - 8;
                double ty = FOOT + dy * cos + dz * sin, tz = 8 - dy * sin + dz * cos;
                out[1] = Math.min(out[1], ty);
                out[4] = Math.max(out[4], ty);
                out[2] = Math.min(out[2], tz);
                out[5] = Math.max(out[5], tz);
            }
        out[1] = Math.max(0, out[1]);
        out[4] = Math.min(16, out[4]);
        out[2] = Math.max(0, out[2]);
        out[5] = Math.min(16, out[5]);
        return out;
    }

    /** The lang key of a style's name. */
    public static String styleKey(int style) {
        return "deco_crystal.draconicascension.style." + STYLES.get(style);
    }
}

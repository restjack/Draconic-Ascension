package dev.restjack.draconicascension.deco;

import java.util.List;

/**
 * #224: the Decorative Crystal's plain numbers and keys (no Minecraft, so unit tests can read them): the style keys and
 * their hitboxes, the light steps, the tilt and the base. {@link DecoCrystal} holds the block property values built on
 * them. #361: which real DA block each style draws ({@link #sourceBlock}), where its tier colour comes from
 * ({@link #COLOUR}), how far its look moves to stand on the deco foot ({@link #SHIFT}), and the Still / Animated look
 * from the saved {@code motion} value ({@link #animated}).
 */
public final class DecoCrystalLook {
    private DecoCrystalLook() {}

    public static final String ID = "decorative_crystal";

    /**
     * Style keys (saved values), in picker order: the Rift, Field, Weave, Celestial, Fusion Conductor and Chaos crystals
     * (#224), then the Ward, Solar and Catalyst crystals (#361, new values at the end so old saves keep theirs).
     */
    public static final List<String> STYLES = List.of("rift", "field", "weave", "celestial", "conductor", "chaos", "ward", "solar", "catalyst");
    public static final int RIFT = 0, FIELD = 1, WEAVE = 2, CELESTIAL = 3, CONDUCTOR = 4, CHAOS = 5, WARD = 6, SOLAR = 7, CATALYST = 8;
    /**
     * Per style: the half width and the height (y0 to y1) of its box in the floor model, in pixels: the real block's
     * crystal and rings (#361), moved by {@link #SHIFT}.
     */
    static final double[] HW = {5, 4.25, 4, 4.25, 5, 3, 4.25, 5, 5.75}, Y0 = {2.5, 3, 7, 4, 3.5, 3, 3, 3, 3},
            Y1 = {13.5, 10.5, 14, 13.25, 12.5, 16, 11.25, 12.5, 11};
    /**
     * #361: per style, how far (pixels, up) the real block's look moves to stand on the deco foot ({@link #FOOT}): the
     * real slabs are 5 px high, so most move 2 px down; the Fusion Conductor's crystal is in the middle of its own block
     * and stays; the Chaos crystal's prism starts 2 px up (its own base) and moves 1 px up.
     */
    public static final float[] SHIFT = {-2, -2, -2, -2, 0, 1, -2, -2, -2};
    /** Motion keys (saved values): still, spin, bob (#224). Since #361 spin and bob both show the Animated look. */
    public static final List<String> MOTIONS = List.of("still", "spin", "bob");
    /** #361: the picker's looks: Still (motion 0) and Animated (motion 1); motion 2 (bob, old saves) shows as Animated. */
    public static final int LOOKS = 2;

    /** #361: where a style's tier colour comes from. */
    public static final int OWN_TIERS = 0, DE_TIERS = 1, OWN_TEXTURE = 2;
    /**
     * Per style: {@link #OWN_TIERS} (the real block has a colour per tier: Rift, Celestial, Solar), {@link #DE_TIERS}
     * (it has one colour, so the tier picks Draconic Evolution's crystal colour, the Rift table: Weave, Fusion, Ward,
     * Catalyst; #370: and Field, whose real crystal is the same teal in every tier and shows its tier on the slab's
     * strip, in these colours) or {@link #OWN_TEXTURE} (its colour is its texture, the same in every tier: Chaos).
     */
    public static final int[] COLOUR = {OWN_TIERS, DE_TIERS, DE_TIERS, OWN_TIERS, DE_TIERS, OWN_TEXTURE, DE_TIERS, OWN_TIERS, DE_TIERS};
    /** Tier names, as {@code DecoIds.TIERS} (drake, wyvern, draconic, chaotic). */
    static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};

    /**
     * #361: the id (in our namespace) of the real block whose look style {@code style} draws in tier {@code tier}. The
     * Celestial Manipulator starts at Wyvern, so a Drake one shows the Wyvern block's look in the Drake colours.
     */
    public static String sourceBlock(int style, int tier) {
        String t = TIER_NAMES[Math.max(0, Math.min(3, tier))];
        return switch (style) {
            case RIFT -> t + "_rift_crystal";
            case FIELD -> t + "_field_crystal";
            case WEAVE -> t + "_weave_io";
            case CELESTIAL -> (tier <= 0 ? "wyvern" : t) + "_celestial_manipulator";
            case CONDUCTOR -> "fusion_conductor";
            case CHAOS -> "chaos_summoning_crystal";
            case WARD -> t + "_ward_crystal";
            case SOLAR -> t + "_solar_crystal";
            case CATALYST -> "crystal_catalyst";
            default -> throw new IllegalArgumentException("style " + style);
        };
    }

    /** #361: the Animated look (true) or the Still one, for a saved {@code motion} index: still is Still, spin and bob are Animated. */
    public static boolean animated(int motion) {
        return motion != 0;
    }

    /** #361: the picker's look index (0 Still, 1 Animated) for a saved {@code motion} index. */
    public static int look(int motion) {
        return animated(motion) ? 1 : 0;
    }

    /**
     * #361: the frozen time (ticks) of a Still crystal with phase {@code phase} (0 to 1, from its position): one fixed
     * frame each, so a row of still crystals does not show the same frame.
     */
    public static float stillTime(float phase) {
        return phase * 600F;
    }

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

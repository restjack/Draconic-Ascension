package dev.restjack.draconicascension.deco;

import net.minecraft.util.StringRepresentable;

/**
 * #224: the Decorative Crystal's block property values: the style (which DA block's crystal), the tier (its colour)
 * and the look (motion). The plain numbers (keys, hitboxes, light steps, tilt, #361's style mapping) are in
 * {@link DecoCrystalLook}. The block is {@link DecoCrystalBlock}; since #361 every style is drawn by the real block's
 * own look code ({@code deco/client/DecoLooks}); the base model comes from tools/make_deco_blocks.py.
 */
public final class DecoCrystal {
    private DecoCrystal() {}

    public static final String ID = DecoCrystalLook.ID;
    public static final int[] LIGHT_LEVELS = DecoCrystalLook.LIGHT_LEVELS;
    public static final int DEFAULT_LIGHT = DecoCrystalLook.DEFAULT_LIGHT;
    public static final double[] BASE_BOX = DecoCrystalLook.BASE_BOX;
    /** #361: the lang key ends of the two looks the picker shows. */
    static final String[] MOTIONS_SHOWN = {"still", "spin"};

    /**
     * Each style is the crystal of a DA block, drawn by that block's own look code (#361) in the tier colour, with its
     * rings and frame and without its machine slab. Saved by key; new styles go at the end.
     */
    public enum Style implements StringRepresentable {
        /** The Rift Crystal: its crystal and two steel rings (no portal). */
        RIFT,
        /** The Field Crystal: its half crystal and steel ring. */
        FIELD,
        /** The Weave I/O's round gem. */
        WEAVE,
        /** The Celestial Manipulator's pendant. */
        CELESTIAL,
        /** The Fusion Conductor: its crystal and rune ring. */
        CONDUCTOR,
        /** The Chaos Summoning Crystal's prism and tip. */
        CHAOS,
        /** #361: the Ward Crystal: its half crystal and gyroscope rings (no dome). */
        WARD,
        /** #361: the Solar Crystal: its core, shell, gimbal rings and posts (no corner gems). */
        SOLAR,
        /** #361: the Crystal Network Monitor (id crystal_catalyst): its crystal and network map. */
        CATALYST;

        @Override
        public String getSerializedName() {
            return DecoCrystalLook.STYLES.get(ordinal());
        }

        public String nameKey() {
            return DecoCrystalLook.styleKey(ordinal());
        }
    }

    /** The tier: only the colour. Same names and order as {@link DecoIds#TIERS}. */
    public enum Tier implements StringRepresentable {
        DRAKE, WYVERN, DRACONIC, CHAOTIC;

        @Override
        public String getSerializedName() {
            return DecoIds.TIERS[ordinal()];
        }

        public String nameKey() {
            return "deco_crystal.draconicascension.tier." + getSerializedName();
        }
    }

    /**
     * The look (saved as {@code motion}, #224's values): STILL is the Still look (one frozen frame, far look), SPIN the
     * Animated look (the real block's motion and shader, #361). BOB is only in old saves and shows as Animated.
     */
    public enum Motion implements StringRepresentable {
        STILL, SPIN, BOB;

        /** #361: the Animated look (spin, or an old bob). */
        public boolean animated() {
            return DecoCrystalLook.animated(ordinal());
        }

        @Override
        public String getSerializedName() {
            return DecoCrystalLook.MOTIONS.get(ordinal());
        }

        /** The shown name: "Still" or "Animated" (an old bob says Animated). */
        public String nameKey() {
            return "deco_crystal.draconicascension.motion." + MOTIONS_SHOWN[DecoCrystalLook.look(ordinal())];
        }
    }

    /** The style's box in the floor model (pixels); see {@link DecoCrystalLook#box}. */
    public static double[] box(Style style, boolean tilted) {
        return DecoCrystalLook.box(style.ordinal(), tilted);
    }
}

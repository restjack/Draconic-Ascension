package dev.restjack.draconicascension.deco;

import net.minecraft.util.StringRepresentable;

/**
 * #224: the Decorative Crystal's block property values: the style (which DA block's crystal), the tier (its colour)
 * and the opt-in motion. The plain numbers (keys, hitboxes, light steps, tilt) are in {@link DecoCrystalLook}. The block
 * is {@link DecoCrystalBlock}; the shapes and models come from tools/make_deco_blocks.py and tools/deco_crystal_mesh.py.
 */
public final class DecoCrystal {
    private DecoCrystal() {}

    public static final String ID = DecoCrystalLook.ID;
    public static final int[] LIGHT_LEVELS = DecoCrystalLook.LIGHT_LEVELS;
    public static final int DEFAULT_LIGHT = DecoCrystalLook.DEFAULT_LIGHT;
    public static final double[] BASE_BOX = DecoCrystalLook.BASE_BOX;

    /** Each style is the crystal of a DA block, as its still look: DA's own geometry and texture, in the tier colour. */
    public enum Style implements StringRepresentable {
        /** crystal.obj, the Rift Crystal's (also the Solar Crystal's, Catalyst's and Fusion Conductor's shape). */
        RIFT,
        /** crystal_half.obj, the Field and Ward Crystals'. */
        FIELD,
        /** The Weave gem's round brilliant (Weave I/O, Relay, Tap). */
        WEAVE,
        /** The Celestial Manipulator pendant's crystal. */
        CELESTIAL,
        /** crystal.obj with the Fusion Conductor's own crystal texture. */
        CONDUCTOR,
        /** The Chaos Summoning Crystal's prism and tip. */
        CHAOS;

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

    /** Opt-in motion. Still is a baked model; the other two draw the crystal through a small renderer. */
    public enum Motion implements StringRepresentable {
        STILL, SPIN, BOB;

        @Override
        public String getSerializedName() {
            return DecoCrystalLook.MOTIONS.get(ordinal());
        }

        public String nameKey() {
            return "deco_crystal.draconicascension.motion." + getSerializedName();
        }
    }

    /** The style's box in the floor model (pixels); see {@link DecoCrystalLook#box}. */
    public static double[] box(Style style, boolean tilted) {
        return DecoCrystalLook.box(style.ordinal(), tilted);
    }
}

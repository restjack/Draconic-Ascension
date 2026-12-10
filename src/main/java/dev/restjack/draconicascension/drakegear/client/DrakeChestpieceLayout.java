package dev.restjack.draconicascension.drakegear.client;

import java.util.List;

/**
 * The boxes of DA's worn Drake chestpiece (#180), as plain numbers so a unit test can check them against the texture
 * ({@code textures/entity/drake_chestpiece.png}, 64 x 64, painted box by box by {@code tools/make_drake_meshes.py},
 * whose {@code WORN} list must match {@code u, v, w, h, d} here).
 * <p>
 * Coordinates are Minecraft model units in the bone's own space (y points down, the front is -z), as in
 * {@code HumanoidModel.createMesh}: the body box is (-4, 0, -2) 8 x 12 x 4, the right arm's (-3, -2, -2) and the left
 * arm's (-1, -2, -2), both 4 x 12 x 4. {@code grow} inflates a box on every side without changing its texture.
 * Glowing boxes are drawn full bright.
 */
public final class DrakeChestpieceLayout {
    private DrakeChestpieceLayout() {}

    public static final int TEXTURE_SIZE = 64;

    /** Which part of the body a box moves with. */
    public enum Bone { BODY, RIGHT_ARM, LEFT_ARM }

    public record Box(String name, Bone bone, boolean glow, int u, int v, float x, float y, float z, int w, int h, int d, float grow) {}

    private static Box solid(String name, Bone bone, int u, int v, float x, float y, float z, int w, int h, int d, float grow) {
        return new Box(name, bone, false, u, v, x, y, z, w, h, d, grow);
    }

    private static Box glow(String name, Bone bone, int u, int v, float x, float y, float z, int w, int h, int d, float grow) {
        return new Box(name, bone, true, u, v, x, y, z, w, h, d, grow);
    }

    public static final List<Box> BOXES = List.of(
            solid("shell", Bone.BODY, 0, 0, -4, 0, -2, 8, 12, 4, 1.0F),
            solid("belt", Bone.BODY, 24, 0, -4, 10.5F, -2, 8, 2, 4, 1.3F),
            solid("chest_plate", Bone.BODY, 48, 0, -3, 1.5F, -3.9F, 6, 4, 1, 0),
            solid("back_plate", Bone.BODY, 24, 6, -2, 1, 2.9F, 4, 8, 1, 0),
            glow("core_gem", Bone.BODY, 34, 6, -1, 2.5F, -4.6F, 2, 2, 1, 0),
            glow("crystal_right", Bone.BODY, 40, 6, -4.5F, 2, -3.6F, 1, 2, 1, 0),
            glow("crystal_left", Bone.BODY, 44, 6, 3.5F, 2, -3.6F, 1, 2, 1, 0),
            // two chevrons, a V each, three steps a side; all steps share one 1 x 1 x 1 patch
            solid("chevron_1", Bone.BODY, 48, 6, -3, 5.6F, -3.7F, 1, 1, 1, 0),
            solid("chevron_2", Bone.BODY, 48, 6, -2, 6.2F, -3.7F, 1, 1, 1, 0),
            solid("chevron_3", Bone.BODY, 48, 6, -1, 6.8F, -3.7F, 1, 1, 1, 0),
            solid("chevron_4", Bone.BODY, 48, 6, 0, 6.8F, -3.7F, 1, 1, 1, 0),
            solid("chevron_5", Bone.BODY, 48, 6, 1, 6.2F, -3.7F, 1, 1, 1, 0),
            solid("chevron_6", Bone.BODY, 48, 6, 2, 5.6F, -3.7F, 1, 1, 1, 0),
            solid("chevron_7", Bone.BODY, 48, 6, -3, 7.5F, -3.7F, 1, 1, 1, 0),
            solid("chevron_8", Bone.BODY, 48, 6, -2, 8.1F, -3.7F, 1, 1, 1, 0),
            solid("chevron_9", Bone.BODY, 48, 6, -1, 8.7F, -3.7F, 1, 1, 1, 0),
            solid("chevron_10", Bone.BODY, 48, 6, 0, 8.7F, -3.7F, 1, 1, 1, 0),
            solid("chevron_11", Bone.BODY, 48, 6, 1, 8.1F, -3.7F, 1, 1, 1, 0),
            solid("chevron_12", Bone.BODY, 48, 6, 2, 7.5F, -3.7F, 1, 1, 1, 0),
            glow("spine", Bone.BODY, 52, 6, -0.5F, 2, 3.7F, 1, 6, 1, 0),
            solid("buckle", Bone.BODY, 56, 6, -1, 10.8F, -3.9F, 2, 1, 1, 0.2F),
            solid("pauldron_right", Bone.RIGHT_ARM, 0, 16, -4, -3, -3, 5, 4, 6, 0.3F),
            solid("pauldron_left", Bone.LEFT_ARM, 22, 16, -1, -3, -3, 5, 4, 6, 0.3F),
            solid("pauldron_trim_right", Bone.RIGHT_ARM, 0, 26, -4, 0.6F, -3, 5, 1, 6, 0.45F),
            solid("pauldron_trim_left", Bone.LEFT_ARM, 22, 26, -1, 0.6F, -3, 5, 1, 6, 0.45F),
            solid("sleeve_right", Bone.RIGHT_ARM, 0, 33, -3, -2, -2, 4, 7, 4, 0.9F),
            solid("sleeve_left", Bone.LEFT_ARM, 16, 33, -1, -2, -2, 4, 7, 4, 0.9F));

    /** Extra growth for every box when the chestpiece is worn as a curio over other armour. */
    public static final float OVER_ARMOR = 0.35F;
}

package dev.restjack.draconicascension.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.gadget.client.LookGeo;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/**
 * In-world outline of a box area (#109), the same on every box-area block (Field Crystal, Rift Charger, Rift Magnet,
 * and any new one).
 * <p>
 * When: only while the block's "Show area" toggle is on, screen open or not (#166; before, it also showed while the
 * screen was open).
 * Look: solid lines {@value #WIDTH} px wide in the block's tier colour ({@link LookGeo#C}: Drake blue, Wyvern purple,
 * Draconic orange, Chaotic red; Creative blocks the shared Creative pink, #503), through the vanilla line render type
 * (Sodium / Iris safe). Client only.
 * <p>
 * Renderers ask {@link #shown} with the toggle.
 */
public final class BoxOutline {
    private BoxOutline() {}

    public static final float WIDTH = 2.5F;

    /** The shared rule: shown only while the block's "Show area" toggle is on. Opening its screen alone draws nothing (#166). */
    public static boolean shown(boolean showArea) {
        return showArea;
    }

    /** The colour for a look (0 Drake .. 3 Chaotic, 4 Creative: {@link CreativeLook#LOOK}, #503). */
    public static int colour(int look) {
        return 0xFF000000 | LookGeo.C[Math.max(0, Math.min(LookGeo.C.length - 1, look))];
    }

    /** The box (relative to the block, inclusive, from {@link BoxPicker#box}) as a block-local AABB just inside its edges. */
    public static AABB local(int[] box) {
        return new AABB(box[0], box[1], box[2], box[3] + 1, box[4] + 1, box[5] + 1).deflate(0.01);
    }

    /** The box in world space, for a renderer's bounding box. */
    public static AABB world(BlockPos pos, int[] box) {
        return new AABB(pos.getX() + box[0], pos.getY() + box[1], pos.getZ() + box[2],
                pos.getX() + box[3] + 1, pos.getY() + box[4] + 1, pos.getZ() + box[5] + 1);
    }

    /** Draws the outline of a block-local box (see {@link #local}) in the tier colour. */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, AABB box, int look) {
        int argb = colour(look);
        collector.submitCustomGeometry(pose, RenderTypes.lines(), (p, vc) -> LookGeo.lineBox(vc, p, box, argb, WIDTH));
    }
}

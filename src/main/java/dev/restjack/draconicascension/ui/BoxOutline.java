package dev.restjack.draconicascension.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.gadget.client.LookGeo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/**
 * In-world outline of a box area (#109), the same on every box-area block (Field Crystal, Rift Charger, Rift Magnet,
 * and any new one).
 * <p>
 * When: always while that block's screen is open, and after it closes while the block's "Show area" toggle is on.
 * Look: solid lines {@value #WIDTH} px wide in the block's tier colour ({@link LookGeo#C}: Drake blue, Wyvern purple,
 * Draconic orange, Chaotic red), through the vanilla line render type (Sodium / Iris safe). Client only.
 * <p>
 * The box screen calls {@link #screenOpened} when it builds; renderers ask {@link #shown}.
 */
public final class BoxOutline {
    private BoxOutline() {}

    public static final float WIDTH = 2.5F;
    /** How long after {@link #screenOpened} the open screen may still be picked up (it is set just after). */
    private static final long PICK_MS = 2000;

    private static BlockPos openPos;
    private static Object openScreen;
    private static long openedAt;

    /** A box screen for the block at {@code pos} was built (also on a resize). */
    public static void screenOpened(BlockPos pos) {
        openPos = pos.immutable();
        openScreen = null;
        openedAt = System.currentTimeMillis();
    }

    /** True while the box screen for {@code pos} is the screen in front. */
    public static boolean screenOpen(BlockPos pos) {
        if (openPos == null) return false;
        Object now = Minecraft.getInstance().screen;
        if (now == null) {
            openPos = null;
            openScreen = null;
            return false;
        }
        if (openScreen == null) {
            if (System.currentTimeMillis() - openedAt > PICK_MS) return false;
            openScreen = now; // the screen being built is in front by the first frame after
        }
        return now == openScreen && openPos.equals(pos);
    }

    /** The shared rule: shown while the screen is open, or always while "Show area" ({@code keepShown}) is on. */
    public static boolean shown(BlockPos pos, boolean keepShown) {
        return screenOpen(pos) || keepShown;
    }

    /** The colour for a tier look (0 Drake .. 3 Chaotic). */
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

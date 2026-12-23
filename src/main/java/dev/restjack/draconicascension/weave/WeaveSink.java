package dev.restjack.draconicascension.weave;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * #668: how far a Weave Relay or I/O sits down onto the block below it, in sixteenths. A block you can stand on whose
 * top is under the full height (a bottom slab 8/16, a path or farmland 15/16, snow layers by their height, a carpet
 * 1/16) gives the gap between its top and the full height; anything else gives 0: full blocks, top slabs, stairs,
 * fences, and blocks with nothing to stand on (air, flowers, torches, a single snow layer).
 * <p>
 * The top is the block's outline shape (what you see); it only counts when the block has a collision shape at all, so
 * a torch or a flower never pulls the crystal down. Soul sand and mud have a full outline, so they don't either.
 */
public final class WeaveSink {
    private WeaveSink() {}

    /** The most it sinks: onto a carpet. */
    public static final int MAX = 15;

    /** The sink for a block below whose outline top is at {@code top} (block units), {@code solid} if it has any collision. */
    public static int of(boolean solid, double top) {
        if (!solid || !(top > 0) || top >= 1) return 0;
        int s = (int) Math.round((1 - top) * 16);
        return Math.clamp(s, 0, MAX);
    }

    /** The sink for {@code below} at {@code pos}. */
    public static int of(BlockState below, BlockGetter level, BlockPos pos) {
        if (below.isAir()) return 0;
        boolean solid = !below.getCollisionShape(level, pos, CollisionContext.empty()).isEmpty();
        if (!solid) return 0;
        VoxelShape outline = below.getShape(level, pos, CollisionContext.empty());
        return of(true, outline.isEmpty() ? 0 : outline.max(Direction.Axis.Y));
    }
}

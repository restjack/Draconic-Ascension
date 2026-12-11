package dev.restjack.draconicascension.deco;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * #364: a Stone Base, one per tier: the wide carved foot of a standing pillar, the {@link StoneCapitalBlock} upside down.
 * A full block like the capital, with the same open and closed sides ({@link #CLOSED}); its look flares at the bottom:
 * a 2 px plinth at y 1-6 and a 1 px torus at y 7-12. The bottom pixel stays in, so the overhang ends 1 px above the floor
 * and never flickers against the block under the next block. A standing pillar on it ends there with no bottom cap.
 * Upright only, like the capital.
 */
public class StoneBaseBlock extends StoneCapitalBlock {
    public StoneBaseBlock(BlockBehaviour.Properties props) {
        super(props);
    }

    /** The pillar it ends stands on top of it. */
    @Override
    public Direction pillarSide() {
        return Direction.UP;
    }
}

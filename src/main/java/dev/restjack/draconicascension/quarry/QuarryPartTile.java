package dev.restjack.draconicascension.quarry;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * #562: an empty block entity on the Quarry Casing and the Quarry Crystal. It holds nothing, saves nothing and never
 * ticks; it is there because some power givers only push into a block that has one: a Draconic Evolution Energy I/O
 * Crystal set to Output looks up the block entity in front of it first and gives nothing when there is none. The power
 * itself still goes through the parts' block capabilities to the formed controller ({@link Quarries}). Old worlds get
 * one the first time anything looks the block entity up.
 */
public class QuarryPartTile extends BlockEntity {
    public QuarryPartTile(BlockPos pos, BlockState state) {
        super(Quarries.PART_TILE.get(), pos, state);
    }
}

package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Crystal lantern: a vanilla lantern (standing or hanging) with the taller pillar shape of our model. */
public class PillarLanternBlock extends LanternBlock {
    private static final VoxelShape SHAPE_STANDING = Block.box(5, 0, 5, 11, 14, 11);
    private static final VoxelShape SHAPE_HANGING = Block.box(5, 1, 5, 11, 16, 11);

    public PillarLanternBlock(BlockBehaviour.Properties props) {
        super(props);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HANGING) ? SHAPE_HANGING : SHAPE_STANDING;
    }
}

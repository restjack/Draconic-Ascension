package dev.restjack.draconicascension.deco;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** #354: a Crystal Fence: a vanilla fence that also joins a DA wall ({@link DecoWallBlock}) next to it, which joins back. */
public class CrystalFenceBlock extends FenceBlock {
    public CrystalFenceBlock(BlockBehaviour.Properties props) {
        super(props);
    }

    @Override
    public boolean connectsTo(BlockState state, boolean faceSolid, Direction direction) {
        return super.connectsTo(state, faceSolid, direction) || state.getBlock() instanceof DecoWallBlock;
    }
}

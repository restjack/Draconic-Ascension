package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;

/**
 * #349: a Crystal Trapdoor, one per tier: a vanilla trapdoor (top or bottom half, a redstone signal opens it) in the
 * Crystal Door's look. Its block set ({@link CrystalOpenings#BLOCK_SET}) is "not by hand" so it acts as an iron trapdoor
 * (no wind charge opens it); a player still opens it by hand here, with the iron trapdoor sounds. Loot: itself.
 */
public class CrystalTrapdoorBlock extends TrapDoorBlock {
    public CrystalTrapdoorBlock(BlockBehaviour.Properties props) {
        super(CrystalOpenings.BLOCK_SET, props);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        InteractionResult result = CrystalOpenings.openByHand(state, level, pos, player, OPEN, getType().trapdoorOpen(), getType().trapdoorClose());
        if (state.getValue(WATERLOGGED)) // as vanilla's toggle: the water flows on
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return result;
    }
}

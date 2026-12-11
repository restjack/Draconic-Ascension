package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * #298: a Crystal Door, one per tier: a vanilla door (2 high, both halves move together, a redstone signal at either
 * half opens it) in the deco look. Its block set ({@link CrystalOpenings#BLOCK_SET}) is "not by hand" so mobs treat it
 * as an iron door; a player still opens it by hand here. Loot: only the lower half drops (one door).
 */
public class CrystalDoorBlock extends DoorBlock {
    public CrystalDoorBlock(BlockBehaviour.Properties props) {
        super(CrystalOpenings.BLOCK_SET, props);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return CrystalOpenings.openByHand(state, level, pos, player, OPEN, type().doorOpen(), type().doorClose());
    }
}

package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * #298: a Crystal Door, one per tier: a vanilla door (2 high, both halves move together, a redstone signal at either
 * half opens it) in the deco look. Its block set ({@link CrystalOpenings#BLOCK_SET}) is "not by hand" so mobs treat it
 * as an iron door; a player still opens it by hand here. Loot: only the lower half drops (one door).
 * <p>
 * #362: a double door. The partner is the same door (same tier) right beside it on the side away from its hinge, with
 * the same facing, the other hinge and the same half ({@link DoorPair}). Opening or closing one by
 * hand moves the partner too (one sound). By redstone the pair is powered while either door gets a signal: it opens
 * when that starts and closes when the last signal stops; each door keeps its own {@code powered}. The partner is set
 * straight (no neighbour update, no use call), so it never toggles back.
 */
public class CrystalDoorBlock extends DoorBlock {
    public CrystalDoorBlock(BlockBehaviour.Properties props) {
        super(CrystalOpenings.BLOCK_SET, props);
    }

    /** The partner's position (same half as {@code pos}), or null when this door stands alone. */
    public static @Nullable BlockPos partner(BlockGetter level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof CrystalDoorBlock)) return null;
        int facing = state.getValue(FACING).get2DDataValue();
        boolean right = state.getValue(HINGE) == DoorHingeSide.RIGHT;
        BlockPos p = pos.relative(Direction.from2DDataValue(DoorPair.partnerSide(facing, right)));
        BlockState o = level.getBlockState(p);
        if (o.getBlock() != state.getBlock()) return null;
        return DoorPair.pairs(facing, right, state.getValue(HALF) == DoubleBlockHalf.UPPER, o.getValue(FACING).get2DDataValue(),
                o.getValue(HINGE) == DoorHingeSide.RIGHT, o.getValue(HALF) == DoubleBlockHalf.UPPER) ? p : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos other = partner(level, pos, state);
        InteractionResult result = CrystalOpenings.openByHand(state, level, pos, player, OPEN, type().doorOpen(), type().doorClose());
        BlockState now = level.getBlockState(pos);
        if (other != null && now.getBlock() == this) {
            BlockState o = level.getBlockState(other);
            boolean open = now.getValue(OPEN);
            if (o.getBlock() == this && o.getValue(OPEN) != open) {
                level.setBlock(other, o.setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
                level.gameEvent(player, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, other);
            }
        }
        return result;
    }

    /** A signal at either half of the door at {@code pos}. */
    private static boolean signal(Level level, BlockPos pos, BlockState state) {
        return level.hasNeighborSignal(pos)
                || level.hasNeighborSignal(pos.relative(state.getValue(HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        BlockPos other = partner(level, pos, state);
        if (other == null) {
            super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
            return;
        }
        if (defaultBlockState().is(block)) return; // like vanilla: a door's own updates are not a signal change
        BlockState o = level.getBlockState(other);
        boolean mine = signal(level, pos, state), theirs = signal(level, other, o);
        boolean was = state.getValue(POWERED) || o.getValue(POWERED), now = mine || theirs;
        boolean open = was != now ? now : state.getValue(OPEN);
        boolean oOpen = was != now ? now : o.getValue(OPEN);
        boolean moved = open != state.getValue(OPEN) || oOpen != o.getValue(OPEN);
        BlockState n = state.setValue(POWERED, mine).setValue(OPEN, open);
        if (n != state) level.setBlock(pos, n, Block.UPDATE_CLIENTS);
        BlockState on = o.setValue(POWERED, theirs).setValue(OPEN, oOpen);
        if (on != o) level.setBlock(other, on, Block.UPDATE_CLIENTS);
        if (moved) {
            level.playSound(null, pos, now ? type().doorOpen() : type().doorClose(), SoundSource.BLOCKS, 1.0F,
                    level.getRandom().nextFloat() * 0.1F + 0.9F);
            level.gameEvent(null, now ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
        }
    }
}

package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.Map;

/**
 * Decorative blocks that connect (#71): the six side properties of a joining block (Rift lamp, Rift rune stone,
 * polished stone) and how they are kept up to date. A side is true when the very same block sits there, so tiers never
 * mix. All false is the old look: old saves load unchanged, and a placed block only joins when it or a neighbour
 * changes. {@link DecoJoin} has the look rules; config {@code [decorativeBlocks] connect} switches joining off.
 */
public final class JoinSides {
    private JoinSides() {}

    public static final Map<Direction, BooleanProperty> PROPS = PipeBlock.PROPERTY_BY_DIRECTION;

    /**
     * #484: GameTests only, null in play: joining on or off for the length of {@link #withSwitchForTest}, instead of
     * changing the shared config (a config save in another test reloads the file mid-test, #483).
     */
    private static Boolean testSwitch;

    /**
     * GameTests (#484): runs {@code body} on the server thread with joining {@code on} or off, then lets the config decide
     * again. All of it happens inside one call, so no other test runs while it is set, and the config reload never
     * touches it.
     */
    public static void withSwitchForTest(boolean on, Runnable body) {
        Boolean before = testSwitch;
        testSwitch = on;
        try {
            body.run();
        } finally {
            testSwitch = before;
        }
    }

    /** The config switch; on before the config has loaded. */
    public static boolean enabled() {
        Boolean t = testSwitch;
        if (t != null) return t;
        try {
            return Config.DECO_CONNECT.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }

    public static boolean joins(BlockState self, BlockState other) {
        return other.getBlock() == self.getBlock() && enabled();
    }

    public static void addTo(StateDefinition.Builder<Block, BlockState> builder) {
        PROPS.values().forEach(builder::add);
    }

    /** {@code state} with every side false: the old look. */
    public static BlockState single(BlockState state) {
        for (BooleanProperty p : PROPS.values()) state = state.setValue(p, false);
        return state;
    }

    /** {@code state} with every side worked out from the blocks around {@code pos}. */
    public static BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction d : Direction.values()) state = state.setValue(PROPS.get(d), joins(state, level.getBlockState(pos.relative(d))));
        return state;
    }

    /** The joined sides of {@code state} as a {@link DecoJoin} mask (0 for a block without the side properties). */
    public static int mask(BlockState state) {
        if (!state.hasProperty(PROPS.get(Direction.UP))) return 0;
        int mask = 0;
        for (DecoJoin.Side side : DecoJoin.Side.values())
            if (state.getValue(PROPS.get(direction(side)))) mask |= side.bit();
        return mask;
    }

    public static Direction direction(DecoJoin.Side side) {
        return Direction.values()[side.ordinal()]; // the same order: down, up, north, south, west, east
    }

    /**
     * #221: the inside corners of the block at {@code pos} ({@link DecoJoin#innerCorners}): the diagonal counts when
     * the very same block sits there. Read by the client model while it builds the chunk mesh, so nothing is stored.
     */
    public static int innerCorners(BlockState state, BlockGetter level, BlockPos pos) {
        int mask = mask(state);
        if (Integer.bitCount(mask) < 2) return 0;
        return DecoJoin.innerCorners(mask, (du, dv) ->
                level.getBlockState(pos.relative(direction(du)).relative(direction(dv))).getBlock() == state.getBlock());
    }

    /** One side again after the neighbour there changed. */
    public static BlockState update(BlockState state, Direction dir, BlockState neighbour) {
        return state.setValue(PROPS.get(dir), joins(state, neighbour));
    }

    /**
     * After the block is set by any means (a player, a command, a structure, a piston): join it now. Its neighbours
     * join it through their own shape update.
     */
    public static void onPlace(BlockState state, Level level, BlockPos pos) {
        if (level.isClientSide() || level.getBlockState(pos) != state) return;
        BlockState joined = connect(state, level, pos);
        if (joined != state) level.setBlock(pos, joined, Block.UPDATE_CLIENTS);
    }

    /** The sides turned with the block (structures). */
    public static BlockState rotate(BlockState state, Rotation rotation) {
        BlockState out = state;
        for (Direction d : Direction.Plane.HORIZONTAL) out = out.setValue(PROPS.get(rotation.rotate(d)), state.getValue(PROPS.get(d)));
        return out;
    }

    public static BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = state;
        for (Direction d : Direction.Plane.HORIZONTAL) out = out.setValue(PROPS.get(mirror.mirror(d)), state.getValue(PROPS.get(d)));
        return out;
    }
}

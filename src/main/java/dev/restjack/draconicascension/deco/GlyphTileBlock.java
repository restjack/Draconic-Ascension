package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import dev.restjack.draconicascension.deco.GlyphRules.Square;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

/**
 * #356: a Glyph Tile, one per tier. A full stone floor block with a carved rune on top ({@link #RUNE}, six shapes):
 * right-click with an empty hand for the next rune, sneak + right-click (both hands empty) for the one before.
 * <p>
 * Glow: {@link #POWER} is the redstone signal the tile gets (0 to 15). The block light and the rune's glow follow it
 * (signal 1 is dim, 15 is full); with no signal the rune is plain carved stone. The slow pulse is the glow texture's own
 * animation and its brightness a client tint ({@link GlyphRules#glowTint}), so nothing on the server changes while it pulses.
 * <p>
 * Pressure plate: a player or mob on top ({@link #PRESSED}) gives signal 15 on every side, like a stone pressure plate,
 * and lights the tile at 15. It lets go 20 ticks after the last one steps off (a scheduled tick, as vanilla plates do).
 * Unlike a plate it gives no strong signal into the block under it (so it never powers itself back through that block).
 * A pressed tile next to another tile does not light it: a tile reads its neighbour tiles' strong signal only.
 * <p>
 * State writes (#264, docs/plans/performance-pass.md): only when the signal value or pressed changes; a pressed tile
 * that stays pressed only books its next check.
 * <p>
 * #363 rune squares (docs/plans/glyph-rune-squares.md): tiles of the same block in a filled 2 x 2 to 5 x 5 square join
 * ({@link #PART}: the tile's place). The square shows one big rune (the client model draws each tile's slice), shares
 * one rune, one glow (the strongest signal any of its tiles gets) and one pressure plate (anyone on any tile presses all
 * of it). Squares form when a tile is placed and split when one of their tiles goes, never on a redstone change.
 * Changes to a square write each changed tile without neighbour updates, then tell the blocks round the square once.
 */
public class GlyphTileBlock extends Block {
    /** The rune ({@link GlyphRules#RUNE_KEYS}). */
    public static final IntegerProperty RUNE = IntegerProperty.create("rune", 0, GlyphRules.RUNE_KEYS.length - 1);
    /** The redstone signal the tile gets from its neighbours. */
    public static final IntegerProperty POWER = BlockStateProperties.POWER;
    /** A player or mob stands on it (on any tile of its square). */
    public static final BooleanProperty PRESSED = BooleanProperty.create("pressed");
    /** #363: the tile's place in its rune square ({@link GlyphRules#part}); 0 = a single tile. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, GlyphRules.PARTS - 1);
    /** Ticks a pressed tile waits before it checks again (vanilla's pressure plates: 20). */
    public static final int PRESSED_TIME = 20;
    /** The space on top that counts as standing on it: vanilla's plate box, lifted onto the top face. */
    private static final AABB TOUCH = new AABB(1 / 16D, 1, 1 / 16D, 15 / 16D, 1.25, 15 / 16D);

    public static final KeyHints HINTS = KeyHints.of().rightClick("tooltip.draconicascension.deco.glyph.next")
            .sneakRightClick("tooltip.draconicascension.deco.glyph.back");

    public GlyphTileBlock(BlockBehaviour.Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(RUNE, 0).setValue(POWER, 0).setValue(PRESSED, false).setValue(PART, 0));
    }

    /** The block light of a state ({@link GlyphRules#glow}). */
    public static int lightOf(BlockState state) {
        return GlyphRules.glow(state.getValue(POWER), state.getValue(PRESSED));
    }

    // ---------------------------------------------------------------- the signal it gets

    /**
     * The strongest signal into the tile, like {@link Level#getBestNeighborSignal}, except that a neighbour Glyph Tile
     * counts only for the strong signal it carries: its own pressure-plate signal does not light this tile.
     */
    static int signalIn(Level level, BlockPos pos) {
        int best = 0;
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            int s = level.getBlockState(n).getBlock() instanceof GlyphTileBlock ? level.getDirectSignalTo(n) : level.getSignal(n, d);
            if (s >= 15) return 15;
            best = Math.max(best, s);
        }
        return best;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(POWER, signalIn(context.getLevel(), context.getClickedPos()));
    }

    /** #363: the signal of a square: the strongest any of its tiles gets from outside (the tiles never feed each other). */
    static int squarePower(Level level, Square sq, int y) {
        int best = 0;
        for (BlockPos p : cells(sq, y)) {
            best = Math.max(best, signalIn(level, p));
            if (best >= 15) return 15;
        }
        return best;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if (level.isClientSide()) return;
        Square sq = square(state, pos);
        int power = squarePower(level, sq, pos.getY());
        // #264: write only a changed value (each write remeshes the section and relights)
        if (power != state.getValue(POWER)) writeSquare(level, sq, pos.getY(), (p, s) -> s.setValue(POWER, power));
    }

    // ---------------------------------------------------------------- #363: the rune square

    /** The square of a tile (side 1 for a single tile). */
    public static Square square(BlockState state, BlockPos pos) {
        return GlyphRules.squareOf(state.getValue(PART), pos.getX(), pos.getZ());
    }

    /** The places of a square at height y, lowest x first, then lowest z. */
    static List<BlockPos> cells(Square sq, int y) {
        List<BlockPos> out = new ArrayList<>(sq.n() * sq.n());
        for (int x = sq.x(); x < sq.x() + sq.n(); x++)
            for (int z = sq.z(); z < sq.z() + sq.n(); z++) out.add(new BlockPos(x, y, z));
        return out;
    }

    /** The floor at height y as {@link GlyphRules} sees it: the tiles of this block, made to join and split here. */
    private GlyphRules.Floor floor(Level level, int y) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        return new GlyphRules.Floor() {
            @Override
            public int part(int x, int z) {
                BlockState s = level.getBlockState(m.set(x, y, z));
                return s.is(GlyphTileBlock.this) ? s.getValue(PART) : -1;
            }

            @Override
            public void form(Square sq) {
                GlyphTileBlock.this.form(level, sq, y);
            }

            @Override
            public void free(int x, int z) {
                BlockPos p = new BlockPos(x, y, z);
                Square one = new Square(x, z, 1);
                boolean pressed = someoneOn(level, p);
                writeSquare(level, one, y, (q, s) -> s.setValue(PART, 0).setValue(POWER, signalIn(level, q)).setValue(PRESSED, pressed));
                if (pressed) level.scheduleTick(p, GlyphTileBlock.this, PRESSED_TIME);
            }
        };
    }

    /**
     * Sets each tile of the square to what {@code change} makes of it, writing only tiles that change and with client
     * updates only, so no tile of the square wakes another. If the pressed signal changed, the blocks round the outside
     * of the square hear it once each.
     */
    private void writeSquare(Level level, Square sq, int y, BiFunction<BlockPos, BlockState, BlockState> change) {
        boolean signal = false;
        for (BlockPos p : cells(sq, y)) {
            BlockState s = level.getBlockState(p);
            if (!s.is(this)) continue;
            BlockState n = change.apply(p, s);
            if (n == s) continue;
            level.setBlock(p, n, Block.UPDATE_CLIENTS);
            signal |= n.getValue(PRESSED) != s.getValue(PRESSED);
        }
        if (signal) tellAround(level, sq, y);
    }

    /** Tells every block round the square (sides, above, below) that its signal changed. */
    private void tellAround(Level level, Square sq, int y) {
        for (BlockPos p : cells(sq, y))
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (n.getY() == y && sq.contains(n.getX(), n.getZ())) continue;
                level.neighborChanged(n, this, null);
            }
    }

    /**
     * A tile came in (placed, pushed by a piston, set by a command): it starts single, then joins the best square
     * ({@link GlyphRules#placed}).
     */
    private void join(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!s.is(this)) return;
        if (s.getValue(PART) != 0) { // a pushed or copied tile brings its old place: it is single here
            s = s.setValue(PART, 0).setValue(POWER, signalIn(level, pos));
            level.setBlock(pos, s, Block.UPDATE_CLIENTS);
        }
        if (JoinSides.enabled()) GlyphRules.placed(floor(level, pos.getY()), pos.getX(), pos.getZ());
    }

    /** Makes a square: each tile gets its place, the corner tile's rune, the square's signal and pressed. */
    private void form(Level level, Square sq, int y) {
        BlockPos corner = new BlockPos(sq.x(), y, sq.z());
        int rune = level.getBlockState(corner).getValue(RUNE);
        int power = squarePower(level, sq, y);
        boolean pressed = someoneOn(level, sq, y);
        writeSquare(level, sq, y, (p, s) -> s.setValue(PART, sq.partAt(p.getX(), p.getZ())).setValue(RUNE, rune)
                .setValue(POWER, power).setValue(PRESSED, pressed));
        if (pressed) level.scheduleTick(corner, this, PRESSED_TIME);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        // #363: the rest of its square turn single and join again (with joining switched off they stay single)
        if (state.getValue(PART) != 0) {
            GlyphRules.Floor floor = floor(level, pos.getY());
            if (JoinSides.enabled()) GlyphRules.removed(floor, square(state, pos));
            else for (BlockPos p : cells(square(state, pos), pos.getY())) if (floor.part(p.getX(), p.getZ()) > 0) floor.free(p.getX(), p.getZ());
        }
    }

    // ---------------------------------------------------------------- the pressure plate

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (!level.isClientSide() && !state.getValue(PRESSED)) checkPressed(level, pos, state, entity);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PRESSED)) checkPressed(level, pos, state, null);
    }

    /**
     * A new tile (#363: not just a changed one) joins a square; a tile a piston moved while pressed books its check
     * again (the old one was for the old place).
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide() || oldState.is(this)) return; // a changed tile: nothing to do (#363: no per-write work)
        join(level, pos);
        BlockState now = level.getBlockState(pos);
        if (now.is(this) && now.getValue(PRESSED) && !level.getBlockTicks().hasScheduledTick(pos, this))
            level.scheduleTick(pos, this, PRESSED_TIME);
    }

    /** True while a player or mob (not a spectator) stands on the tile. */
    static boolean someoneOn(Level level, BlockPos pos) {
        return someoneOn(level, new Square(pos.getX(), pos.getZ(), 1), pos.getY());
    }

    /** #363: true while a player or mob stands on any tile of the square (one box over its whole top). */
    static boolean someoneOn(Level level, Square sq, int y) {
        AABB box = new AABB(TOUCH.minX + sq.x(), TOUCH.minY + y, TOUCH.minZ + sq.z(),
                TOUCH.maxX + sq.x() + sq.n() - 1, TOUCH.maxY + y, TOUCH.maxZ + sq.z() + sq.n() - 1);
        return !level.getEntitiesOfClass(LivingEntity.class, box,
                EntitySelector.NO_SPECTATORS.and(e -> !e.isIgnoringBlockTriggers())).isEmpty();
    }

    /** Checks the tile's whole square: pressed or let go together; the check stays booked on this tile while pressed. */
    private void checkPressed(Level level, BlockPos pos, BlockState state, @Nullable Entity entity) {
        Square sq = square(state, pos);
        boolean now = someoneOn(level, sq, pos.getY()), was = state.getValue(PRESSED);
        if (now != was) {
            writeSquare(level, sq, pos.getY(), (p, s) -> s.setValue(PRESSED, now)); // the blocks round it read the new signal
            level.playSound(null, pos, now ? BlockSetType.STONE.pressurePlateClickOn() : BlockSetType.STONE.pressurePlateClickOff(),
                    SoundSource.BLOCKS);
            level.gameEvent(entity, now ? GameEvent.BLOCK_ACTIVATE : GameEvent.BLOCK_DEACTIVATE, pos);
        }
        if (now) level.scheduleTick(pos, this, PRESSED_TIME);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(PRESSED) ? 15 : 0;
    }

    // ---------------------------------------------------------------- the rune

    /** Empty hand: next rune; sneak (both hands empty, or vanilla skips the block): the one before. #363: the whole square turns. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS; // holding something: place it, don't turn the rune
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        int rune = GlyphRules.stepRune(state.getValue(RUNE), player.isSecondaryUseActive() ? -1 : 1);
        writeSquare(level, square(state, pos), pos.getY(), (p, s) -> s.setValue(RUNE, rune)); // only the look changes
        level.playSound(null, pos, SoundEvents.DEEPSLATE_BRICKS_HIT, SoundSource.BLOCKS, 0.6F, 1.2F);
        if (player instanceof ServerPlayer sp)
            Feedback.bar(sp, Feedback.line(Feedback.Kind.INFO, Component.translatable("msg.draconicascension.glyph.rune",
                    Component.translatable(GlyphRules.runeKey(rune)))));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RUNE, POWER, PRESSED, PART);
    }
}

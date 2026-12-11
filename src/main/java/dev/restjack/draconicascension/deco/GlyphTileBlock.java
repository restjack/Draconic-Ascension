package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
 */
public class GlyphTileBlock extends Block {
    /** The rune ({@link GlyphRules#RUNE_KEYS}). */
    public static final IntegerProperty RUNE = IntegerProperty.create("rune", 0, GlyphRules.RUNE_KEYS.length - 1);
    /** The redstone signal the tile gets from its neighbours. */
    public static final IntegerProperty POWER = BlockStateProperties.POWER;
    /** A player or mob stands on it. */
    public static final BooleanProperty PRESSED = BooleanProperty.create("pressed");
    /** Ticks a pressed tile waits before it checks again (vanilla's pressure plates: 20). */
    public static final int PRESSED_TIME = 20;
    /** The space on top that counts as standing on it: vanilla's plate box, lifted onto the top face. */
    private static final AABB TOUCH = new AABB(1 / 16D, 1, 1 / 16D, 15 / 16D, 1.25, 15 / 16D);

    public static final KeyHints HINTS = KeyHints.of().rightClick("tooltip.draconicascension.deco.glyph.next")
            .sneakRightClick("tooltip.draconicascension.deco.glyph.back");

    public GlyphTileBlock(BlockBehaviour.Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(RUNE, 0).setValue(POWER, 0).setValue(PRESSED, false));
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

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
        if (level.isClientSide()) return;
        int power = signalIn(level, pos);
        // #264: write only a changed value (each write remeshes the section and relights)
        if (power != state.getValue(POWER)) level.setBlock(pos, state.setValue(POWER, power), Block.UPDATE_CLIENTS);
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

    /** A tile a piston moved while pressed books its check again (the old one was for the old place). */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && state.getValue(PRESSED) && !level.getBlockTicks().hasScheduledTick(pos, this))
            level.scheduleTick(pos, this, PRESSED_TIME);
    }

    /** True while a player or mob (not a spectator) stands on the tile. */
    static boolean someoneOn(Level level, BlockPos pos) {
        return !level.getEntitiesOfClass(LivingEntity.class, TOUCH.move(pos),
                EntitySelector.NO_SPECTATORS.and(e -> !e.isIgnoringBlockTriggers())).isEmpty();
    }

    private void checkPressed(Level level, BlockPos pos, BlockState state, @Nullable Entity entity) {
        boolean now = someoneOn(level, pos), was = state.getValue(PRESSED);
        if (now != was) {
            level.setBlock(pos, state.setValue(PRESSED, now), Block.UPDATE_ALL); // UPDATE_ALL: the neighbours read the new signal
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

    /** Empty hand: next rune; sneak (both hands empty, or vanilla skips the block): the one before. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS; // holding something: place it, don't turn the rune
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        int rune = GlyphRules.stepRune(state.getValue(RUNE), player.isSecondaryUseActive() ? -1 : 1);
        level.setBlock(pos, state.setValue(RUNE, rune), Block.UPDATE_CLIENTS); // only the look changes
        level.playSound(null, pos, SoundEvents.DEEPSLATE_BRICKS_HIT, SoundSource.BLOCKS, 0.6F, 1.2F);
        if (player instanceof ServerPlayer sp)
            Feedback.bar(sp, Feedback.line(Feedback.Kind.INFO, Component.translatable("msg.draconicascension.glyph.rune",
                    Component.translatable(GlyphRules.runeKey(rune)))));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RUNE, POWER, PRESSED);
    }
}

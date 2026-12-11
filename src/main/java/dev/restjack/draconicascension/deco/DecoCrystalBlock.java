package dev.restjack.draconicascension.deco;

import com.mojang.serialization.MapCodec;
import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * #224: the Decorative Crystal. One block; the crystal of a DA block ({@link #STYLE}) in a tier colour ({@link #TIER}),
 * placed on any face like an amethyst cluster ({@link #FACING}), with or without a base ({@link #BASE}), straight or
 * leaning ({@link #TILTED}), giving one of four light levels ({@link #LIGHT}). #361: the crystal is the real block's
 * look; {@link #MOTION} picks the Still look (one frozen frame) or the Animated one. #365: a Still crystal is a static
 * mesh in the chunk mesh (made from the same look code, {@code DecoStaticModel}), with no block entity; an Animated one
 * has a block entity ({@link DecoCrystalTile}, it saves nothing) for its renderer ({@code DecoCrystalRenderer}). The base
 * is a baked model.
 * <p>
 * Sneak + use with an empty hand opens the picker (style, tier, base, tilt, light, look); the item does the same in
 * hand ({@link Deco.DecoItem}). The dropped item keeps every choice (copy_state in its loot table), never anything else.
 */
public class DecoCrystalBlock extends BaseEntityBlock {
    public static final MapCodec<DecoCrystalBlock> CODEC = simpleCodec(DecoCrystalBlock::new);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    public static final EnumProperty<DecoCrystal.Style> STYLE = EnumProperty.create("style", DecoCrystal.Style.class);
    public static final EnumProperty<DecoCrystal.Tier> TIER = EnumProperty.create("tier", DecoCrystal.Tier.class);
    public static final BooleanProperty BASE = BooleanProperty.create("base");
    public static final BooleanProperty TILTED = BooleanProperty.create("tilted");
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, DecoCrystal.LIGHT_LEVELS.length - 1);
    public static final EnumProperty<DecoCrystal.Motion> MOTION = EnumProperty.create("motion", DecoCrystal.Motion.class);

    /** Sneak + right-click: the picker. */
    public static final KeyHints HINTS = KeyHints.of().sneakRightClick("tooltip.draconicascension.deco_crystal.sneak");

    /** Hitboxes by style, tilt, base and facing, built once. */
    private static final VoxelShape[] SHAPES = new VoxelShape[DecoCrystal.Style.values().length * 2 * 2 * 6];

    static {
        for (DecoCrystal.Style s : DecoCrystal.Style.values())
            for (int tilt = 0; tilt < 2; tilt++)
                for (int base = 0; base < 2; base++)
                    for (Direction d : Direction.values()) {
                        VoxelShape shape = box(turn(DecoCrystal.box(s, tilt == 1), d));
                        if (base == 1) shape = Shapes.or(shape, box(turn(DecoCrystal.BASE_BOX, d)));
                        SHAPES[shapeIndex(s, tilt == 1, base == 1, d)] = shape;
                    }
    }

    private static int shapeIndex(DecoCrystal.Style s, boolean tilted, boolean base, Direction d) {
        return ((s.ordinal() * 2 + (tilted ? 1 : 0)) * 2 + (base ? 1 : 0)) * 6 + d.ordinal();
    }

    private static VoxelShape box(double[] b) {
        return Block.box(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    /**
     * A floor-model box turned onto the face {@code d} it stands on, as the blockstate turns the model (x then y, the
     * same table as make_deco_blocks.py's FACING_ROT): up as is, down x 180, north x 90, south x 90 y 180, east x 90 y 90,
     * west x 90 y 270.
     */
    static double[] turn(double[] b, Direction d) {
        int xs = switch (d) { case UP -> 0; case DOWN -> 2; default -> 1; };
        int ys = switch (d) { case SOUTH -> 2; case EAST -> 1; case WEST -> 3; default -> 0; };
        double[] lo = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE}, hi = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int i = 0; i < 8; i++) {
            double x = ((i & 1) == 0 ? b[0] : b[3]) - 8, y = ((i & 2) == 0 ? b[1] : b[4]) - 8, z = ((i & 4) == 0 ? b[2] : b[5]) - 8;
            for (int k = 0; k < xs; k++) { double t = y; y = z; z = -t; }
            for (int k = 0; k < ys; k++) { double t = x; x = -z; z = t; }
            double[] p = {x + 8, y + 8, z + 8};
            for (int a = 0; a < 3; a++) {
                lo[a] = Math.min(lo[a], p[a]);
                hi[a] = Math.max(hi[a], p[a]);
            }
        }
        return new double[]{lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]};
    }

    public DecoCrystalBlock(BlockBehaviour.Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(STYLE, DecoCrystal.Style.RIFT)
                .setValue(TIER, DecoCrystal.Tier.DRAKE).setValue(BASE, true).setValue(TILTED, false)
                .setValue(LIGHT, DecoCrystal.DEFAULT_LIGHT).setValue(MOTION, DecoCrystal.Motion.STILL));
    }

    /** The light this state gives (the properties' light level). */
    public static int lightOf(BlockState state) {
        return DecoCrystal.LIGHT_LEVELS[state.getValue(LIGHT)];
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    /** Stands on the face clicked, like an amethyst cluster; the item's picked choices come with it (vanilla's block_state component). */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[shapeIndex(state.getValue(STYLE), state.getValue(TILTED), state.getValue(BASE), state.getValue(FACING))];
    }

    /** #365: an Animated crystal has a block entity, for its renderer; a Still one is in the chunk mesh and has none. */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(MOTION).animated() ? new DecoCrystalTile(pos, state) : null;
    }

    /**
     * #365: an Animated crystal set to Still drops its block entity (it holds nothing). The chunk keeps a block entity
     * when only the state changes, so it goes here; the server tells the client (an empty block update follows).
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (oldState.is(this) && !state.getValue(MOTION).animated() && level.getBlockEntity(pos) instanceof DecoCrystalTile)
            level.removeBlockEntity(pos);
    }

    /** Sneak + use with an empty hand: the picker for this crystal (the server waits for {@link DecoCrystalNet}). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (level.isClientSide()) DecoCrystalNet.opener.open(null, pos, state);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STYLE, TIER, BASE, TILTED, LIGHT, MOTION);
    }
}

package dev.restjack.draconicascension.deco;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * Issue #372: a Dragon Bust (standing, {@code wall} false) or a Dragon Head (a wall trophy on a plaque, {@code wall}
 * true), one of each per tier: DA's own carved dragon, its horns growing with the tier. Pure decoration: it faces one of
 * four ways ({@link #FACING}, the snout's side), needs nothing to stand on or hang from (like a mob head), and drops
 * itself. A bust placed looks back at the player; a head clicked onto the side of a block hangs there facing out.
 * Put either on a Trophy Pedestal and it sits on the top plate, facing the player who put it there (or turning slowly
 * while the pedestal's spin is on); see {@link TrophyPedestalRules#seats}.
 */
public class DragonStatueBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<DragonStatueBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.fieldOf("wall").forGetter(DragonStatueBlock::wall), propertiesCodec()).apply(i, (w, p) -> new DragonStatueBlock(p, w)));

    private final boolean wall;
    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    public DragonStatueBlock(BlockBehaviour.Properties props, boolean wall) {
        super(props);
        this.wall = wall;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape s = Shapes.empty();
            for (double[] b : DragonStatueRules.boxes(wall, d.get2DDataValue()))
                s = Shapes.or(s, Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
            shapes.put(d, s.optimize());
        }
    }

    /** A wall head (true) or a standing bust (false). */
    public boolean wall() {
        return wall;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state.getValue(FACING));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        int face = DragonStatueRules.placeFacing(wall, clicked.getAxis().isHorizontal() ? clicked.get2DDataValue() : -1,
                context.getHorizontalDirection().get2DDataValue());
        return defaultBlockState().setValue(FACING, Direction.from2DDataValue(face));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }
}

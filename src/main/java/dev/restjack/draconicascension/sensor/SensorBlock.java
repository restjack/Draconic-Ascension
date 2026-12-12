package dev.restjack.draconicascension.sensor;

import dev.restjack.draconicascension.ui.SavedSettings;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Sensor (job 09): a low plate with a sensor eye, one block entity type for all four tiers. {@code active} lights
 * the eye while the output is above 0. Gives redstone on every side; a comparator from Draconic up.
 */
public class SensorBlock extends EntityBlockBCore {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 5, 16), Block.box(5, 5, 5, 11, 9, 11));
    public final int tier;

    public SensorBlock(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        this.canProvidePower = true;
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
        setBlockEntity(() -> Sensors.TILE.get(), true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return SensorLogic.hasComparator(tier);
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof SensorTile t ? t.comparator() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        SensorLogic.Tuning u = SensorConfig.tuning();
        tip.add(Component.translatable("tooltip.draconicascension.sensor.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.sensor.tier." + tier, SensorLogic.maxRange(u, tier)).withStyle(ChatFormatting.LIGHT_PURPLE));
        var saved = stack.get(Sensors.SENSOR_DATA.get());
        if (saved != null) {
            int w = SensorLogic.validWatch(tier, saved.copyTag().getIntOr("watch", 0));
            tip.add(SavedSettings.line(Component::translatable, SavedSettings.part("tooltip.draconicascension.sensor.saved",
                    Component.translatable("screen.draconicascension.sensor.watch." + SensorLogic.WATCH_KEYS[w]))).withStyle(ChatFormatting.AQUA));
        }
        if (tier < SensorLogic.CHAOTIC) tip.detail(Component.translatable("tooltip.draconicascension.sensor.upgrade").withStyle(ChatFormatting.DARK_GRAY));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}

package dev.restjack.draconicascension.quarry;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * The Quarry Crystal (#511) with its formed look (#514): {@link #STATUS} (idle, working, waiting, done) is set by the
 * controller when what it does changes ({@link QuarryMath#glow}), at most once every {@link QuarryLook#GAP} ticks.
 * A formed crystal gives light by status ({@link #light}) and pulses through an animated texture in the model (purple
 * dim and slow while idle, brighter and faster while working, amber while waiting, green when done); unformed it is dark.
 */
public class QuarryCrystalBlock extends QuarryPartBlock {
    /** What the crystal shows; the order is {@link QuarryMath#glow}'s code. */
    public enum Status implements StringRepresentable {
        IDLE("idle"), WORKING("working"), WAITING("waiting"), DONE("done");

        private final String name;

        Status(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public static Status of(int code) {
            Status[] v = values();
            return code >= 0 && code < v.length ? v[code] : IDLE;
        }
    }

    public static final EnumProperty<Status> STATUS = EnumProperty.create("status", Status.class);

    /** Light by status while formed: idle, working, waiting, done. Unformed: none. */
    public static final int[] LIGHT = {6, 12, 9, 10};

    public QuarryCrystalBlock(Properties properties) {
        super(properties.lightLevel(QuarryCrystalBlock::light), "crystal");
        registerDefaultState(defaultBlockState().setValue(STATUS, Status.IDLE));
    }

    public static int light(BlockState s) {
        return s.getValue(FORMED) ? LIGHT[s.getValue(STATUS).ordinal()] : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STATUS);
    }
}

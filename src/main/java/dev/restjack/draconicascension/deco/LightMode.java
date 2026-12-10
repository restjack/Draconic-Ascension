package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.LoadMigrations;
import dev.restjack.draconicascension.Migrations;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.RedstoneControl;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jetbrains.annotations.Nullable;

/**
 * A decorative light's redstone mode (#129): Always on / With signal / Without signal, the {@code mode} block state
 * property of the Crystal Light, Rift Lamp and Crystal Lantern. Words and rules come from {@link RedstoneControl#LIGHT}.
 * The block keeps "gets a signal" in its own property (POWERED or LIT, as before), so old saves read the same; the
 * mode only says what the signal does. The old inverted lights are hidden blocks that load as the plain one in the
 * other mode ({@link Migrations}).
 */
public enum LightMode implements StringRepresentable {
    ALWAYS_ON(RedstoneControl.Mode.ALWAYS_ON),
    WITH_SIGNAL(RedstoneControl.Mode.WITH_SIGNAL),
    WITHOUT_SIGNAL(RedstoneControl.Mode.WITHOUT_SIGNAL);

    public static final EnumProperty<LightMode> MODE = EnumProperty.create("mode", LightMode.class);

    /** Sneak + right-click on a lamp or lantern: next mode. */
    public static final KeyHints CYCLE_HINTS = KeyHints.of().sneakRightClick("tooltip.draconicascension.deco.mode.sneak");
    /** Sneak + right-click on a crystal light: the shape and mode screen. */
    public static final KeyHints LIGHT_HINTS = KeyHints.of().sneakRightClick("tooltip.draconicascension.deco.light.sneak");

    public final RedstoneControl.Mode control;

    LightMode(RedstoneControl.Mode control) {
        this.control = control;
    }

    @Override
    public String getSerializedName() {
        return control.id;
    }

    /** True when a light in this mode is lit. */
    public boolean lit(boolean signal) {
        return RedstoneControl.runs(control, signal);
    }

    /** The mode {@code steps} places on in the shown order (1 = next, -1 = back), wrapping round. */
    public LightMode step(int steps) {
        LightMode[] all = values();
        return all[Math.floorMod(ordinal() + steps, all.length)];
    }

    /** The light level of a state: {@code level} when lit, else 0. {@code signal} is the block's own "gets a signal". */
    public static int light(BlockState state, BooleanProperty signal, int level) {
        return state.getValue(MODE).lit(state.getValue(signal)) ? level : 0;
    }

    /** "Redstone: With signal", the word in gold: the action bar after a change, the item tooltip. */
    public MutableComponent said() {
        return Component.translatable(RedstoneControl.LINE, Component.translatable(control.key()).withStyle(ChatFormatting.GOLD));
    }

    /**
     * A placement state of a hidden old block (an inverted light) becomes the plain block in its mode, so an old item
     * places the new block. Anything else comes back as it is.
     */
    public static @Nullable BlockState placeAs(Block self, @Nullable BlockState state) {
        Migrations.BlockMove move = state == null ? null : LoadMigrations.moveOf(self);
        return move == null ? state : LoadMigrations.moved(state, move);
    }

    /** The mode an item places: its own (block_state component), else what its block places by default. */
    public static LightMode ofItem(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem item)) return ALWAYS_ON;
        BlockState state = placeAs(item.getBlock(), item.getBlock().defaultBlockState());
        if (state == null || !state.hasProperty(MODE)) return ALWAYS_ON;
        LightMode own = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(MODE);
        return own != null ? own : state.getValue(MODE);
    }

    /** Sets the mode an item places. */
    public static void setOnItem(ItemStack stack, LightMode mode) {
        stack.set(DataComponents.BLOCK_STATE, stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).with(MODE, mode));
    }

    /**
     * Sets a placed light's mode. False when the block has no mode. A block with {@code POWERED} or {@code LIT} reads its
     * signal again here (#264, #293: in Always on it skips signal writes, so the stored value may be old).
     */
    public static boolean set(Level level, BlockPos pos, LightMode mode) {
        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(MODE)) return false;
        state = state.setValue(MODE, mode);
        if (state.hasProperty(BlockStateProperties.POWERED)) state = state.setValue(BlockStateProperties.POWERED, level.hasNeighborSignal(pos));
        if (state.hasProperty(BlockStateProperties.LIT)) state = state.setValue(BlockStateProperties.LIT, level.hasNeighborSignal(pos));
        level.setBlock(pos, state, Block.UPDATE_ALL);
        return true;
    }

    /** Sneak + right-click with an empty hand (lamp, lantern): the next mode, said on the action bar. Server side. */
    public static void cycle(Level level, BlockPos pos, BlockState state, Player player) {
        LightMode next = state.getValue(MODE).step(1);
        set(level, pos, next);
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) Feedback.bar(sp, Feedback.line(Feedback.Kind.INFO, next.said()));
    }
}

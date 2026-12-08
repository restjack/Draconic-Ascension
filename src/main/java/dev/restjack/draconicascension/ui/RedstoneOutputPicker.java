package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import dev.restjack.draconicascension.ScreenKit;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * The redstone output picker's words for screens (#123, first user the Core Monitor; #148 moved the Crystal Network
 * Monitor, the Rift Meter alarm and the Portal Pedestal onto it, and the Sensor's output number uses {@link #now}): the
 * option's word, the status line after a pick, the tooltip ("Redstone output", the option in gold, its info line in grey,
 * the block's own notes, then the key hints) and the "Signal now" line. Options and saved ints: {@link RedstoneOutput}.
 * <p>
 * Two looks share these words: a list of pick-one rows on a page with room (the Core Monitor's Redstone page: each row
 * uses {@link #rowTooltip}), or a worded cycle button for a screen with no room ({@link #create}: click = next,
 * right-click = back, like {@link RedstoneButton}). Client only.
 */
public final class RedstoneOutputPicker {
    private RedstoneOutputPicker() {}

    /** "Click: pick it": the key hint on a pick-one row. */
    public static final String PICK = "ui.draconicascension.hint.pick";

    /** The option's word ("Fill level"). */
    public static MutableComponent word(RedstoneOutput.Option option) {
        return Component.translatable(option.key());
    }

    /** "Redstone output: Fill level", the word in gold: the status line after a pick. */
    public static MutableComponent said(RedstoneOutput.Option option) {
        return Component.translatable(RedstoneOutput.LINE, word(option).withStyle(ChatFormatting.GOLD));
    }

    /** "Redstone output: Fill level" with no colour: Jade and summary lines. */
    public static MutableComponent line(RedstoneOutput.Option option) {
        return Component.translatable(RedstoneOutput.LINE, word(option));
    }

    /** The Jade line for a saved int, grey; null for Off (nothing to tell). */
    public static Component jadeLine(RedstoneOutput output, int code) {
        return output.isOff(code) ? null : line(output.option(code)).withStyle(ChatFormatting.GRAY);
    }

    /** "Signal now: 12". */
    public static MutableComponent now(int signal) {
        return Component.translatable(RedstoneOutput.NOW, signal);
    }

    /** Title, the option in gold, its info and {@code info} lines in grey (no key hints). */
    private static List<Component> head(RedstoneOutput.Option option, Component... info) {
        List<Component> t = new ArrayList<>();
        t.add(Component.translatable(RedstoneOutput.LABEL));
        t.add(word(option).withStyle(ChatFormatting.GOLD));
        if (option.info() != null) t.add(Component.translatable(option.info()).withStyle(ChatFormatting.GRAY));
        for (Component c : info) t.add(c.copy().withStyle(ChatFormatting.GRAY));
        return t;
    }

    /** The cycle button's tooltip: {@link #head}, then "Click: next" and "Right-click: back". */
    public static List<Component> tooltip(RedstoneOutput.Option option, Component... info) {
        List<Component> t = head(option, info);
        t.addAll(ScreenKit.hints(KeyHints.cycle()));
        return t;
    }

    /**
     * The tooltip of a block whose output has nothing to set (#148, the Portal Pedestal): {@link #head}, no key hints
     * (a click only says there is nothing to set).
     */
    public static List<Component> fixed(RedstoneOutput.Option option, Component... info) {
        return head(option, info);
    }

    /** A pick-one row's tooltip: the row's option, "Picked" or "Click: pick it". */
    public static List<Component> rowTooltip(RedstoneOutput.Option option, boolean picked, Component... info) {
        List<Component> t = head(option, info);
        if (picked) t.add(Component.translatable("ui.draconicascension.redstone_output.picked").withStyle(ChatFormatting.GREEN));
        else t.addAll(ScreenKit.hints(KeyHints.of().click(PICK)));
        return t;
    }

    /**
     * A worded cycle button for Brandon's Core screens: shows the current option's word; click = next, right-click =
     * back. {@code code} reads the saved int; {@code next} / {@code back} ask the server for the change.
     */
    public static GuiButton create(GuiToolkit toolkit, GuiElement<?> parent, RedstoneOutput output, IntSupplier code, Runnable next,
                                   Runnable back, Supplier<Component[]> info) {
        return toolkit.createFlat3DButton(parent, () -> word(output.option(code.getAsInt())))
                .setTooltip(() -> tooltip(output.option(code.getAsInt()), info.get()))
                .onPress(next, GuiButton.LEFT_CLICK)
                .onPress(back, GuiButton.RIGHT_CLICK);
    }
}

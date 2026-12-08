package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The redstone control's cycle button for Brandon's Core screens (#98): the mode's shared icon, click = next,
 * right-click = back, and the same tooltip on every block ("Redstone", the mode in gold, the block's own info line in
 * grey, then the key hints from {@link KeyHints#cycle()}). Modes, words and saved ints: {@link RedstoneControl}.
 * A block with its own modes (#122, the Celestial Manipulator) uses {@link #createWorded}: its modes have no shared
 * icon, so the button shows the word. Client only.
 */
public final class RedstoneButton {
    private RedstoneButton() {}

    /** A 16 px flat button showing {@code mode}'s icon. {@code next} / {@code back} change the mode. */
    public static GuiButton create(GuiToolkit toolkit, GuiElement<?> parent, Supplier<RedstoneControl.Mode> mode, Runnable next, Runnable back,
                                   Supplier<List<Component>> tooltip) {
        GuiButton b = toolkit.createFlat3DButton(parent, null).setTooltip(tooltip)
                .onPress(next, GuiButton.LEFT_CLICK)
                .onPress(back, GuiButton.RIGHT_CLICK);
        Constraints.bind(new GuiTexture(b, () -> FieldCrystalClient.TEX.get(mode.get().sprite())), b);
        return b;
    }

    /**
     * The same button showing the mode's word instead of an icon, for a block with its own modes (#122): click = next,
     * right-click = back.
     */
    public static GuiButton createWorded(GuiToolkit toolkit, GuiElement<?> parent, Supplier<? extends RedstoneControl.Choice> mode, Runnable next,
                                         Runnable back, Supplier<List<Component>> tooltip) {
        return toolkit.createFlat3DButton(parent, () -> word(mode.get())).setTooltip(tooltip)
                .onPress(next, GuiButton.LEFT_CLICK)
                .onPress(back, GuiButton.RIGHT_CLICK);
    }

    /** The mode's word ("With signal", or a block's own: "Strength"). */
    public static MutableComponent word(RedstoneControl.Choice mode) {
        return Component.translatable(mode.key());
    }

    /** "Redstone: With signal", the word in gold: the status line after a click, chat. */
    public static MutableComponent said(RedstoneControl.Choice mode) {
        return Component.translatable(RedstoneControl.LINE, word(mode).withStyle(ChatFormatting.GOLD));
    }

    /** "Redstone: With signal" with no colour: Jade, summary lines. */
    public static MutableComponent line(RedstoneControl.Choice mode) {
        return Component.translatable(RedstoneControl.LINE, word(mode));
    }

    /** The Jade line, grey: "Redstone: With signal"; null for Always on (nothing to tell). */
    public static Component jadeLine(RedstoneControl.Mode mode) {
        return mode == RedstoneControl.Mode.ALWAYS_ON ? null : line(mode).withStyle(ChatFormatting.GRAY);
    }

    /** The Jade line for a saved int of {@code control}, grey; null for its default (code 0: nothing to tell). #122. */
    public static Component jadeLine(RedstoneControl control, int code) {
        return control.isDefault(code) ? null : line(control.choice(code)).withStyle(ChatFormatting.GRAY);
    }

    /**
     * The tooltip: "Redstone", the mode (gold), Pulse's info (or a block's own mode's info), {@code info} lines (grey;
     * the block's own note, e.g. "When off, it burns nothing"), then "Click: next" and "Right-click: back".
     */
    public static List<Component> tooltip(RedstoneControl.Choice mode, Component... info) {
        List<Component> t = new ArrayList<>();
        t.add(Component.translatable(RedstoneControl.LABEL));
        t.add(word(mode).withStyle(ChatFormatting.GOLD));
        if (mode == RedstoneControl.Mode.PULSE) t.add(Component.translatable(RedstoneControl.PULSE_INFO).withStyle(ChatFormatting.GRAY));
        if (mode instanceof RedstoneControl.Extra e && e.info() != null) t.add(Component.translatable(e.info()).withStyle(ChatFormatting.GRAY));
        for (Component c : info) t.add(c.copy().withStyle(ChatFormatting.GRAY));
        t.addAll(ScreenKit.hints(KeyHints.cycle()));
        return t;
    }
}

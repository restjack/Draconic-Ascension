package dev.restjack.draconicascension.ui;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * "Hold Shift for details" tooltips (#447): every DA item and block item shows a short tooltip (what it is, and its
 * key state: stored energy, charge, saved settings, links, mode), and its details (numbers, tier limits, hints, key
 * hints) only while Shift is held. Without Shift, one grey "Hold Shift for details" line stands for the details.
 * <p>
 * Build it in the item's tooltip method: {@link #add} for short lines, {@link #detail} for details, then
 * {@link #into} the tooltip. The lines keep their order inside each group; short lines come first. The rule itself
 * (no hint without details, one detail shows as it is) is {@link ShiftLines}.
 */
public final class ShiftTooltip extends ShiftLines<Component> {
    /** The grey hint line. */
    public static Component hint() {
        return Component.translatable(HINT).withStyle(ChatFormatting.GRAY);
    }

    /** Adds the lines to the tooltip, by the client's Shift key ({@link #shiftDown}). */
    public void into(Consumer<Component> tooltip) {
        build(shiftDown.getAsBoolean(), hint()).forEach(tooltip);
    }
}

package dev.restjack.draconicascension.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * The rule behind "Hold Shift for details" tooltips (#447), in plain Java (no Minecraft classes) so it can be tested:
 * short lines always, details only with Shift, and a hint line in their place without it. {@link ShiftTooltip} is the
 * tooltip form item and block code uses.
 * <ul>
 *     <li>No details: no hint (an item with only short lines looks as before).</li>
 *     <li>Only one detail line: it shows as it is, without a hint (the hint would take its place for nothing).</li>
 * </ul>
 */
public class ShiftLines<T> {
    /** Lang key of the hint line, "Hold Shift for details". */
    public static final String HINT = "ui.draconicascension.tooltip.hold_shift";

    /**
     * Whether Shift is held. Shift is a client key, so common code never asks the keyboard: the client sets this at
     * start (DAClient). Default (dedicated server, tests): held, so every line shows.
     */
    public static volatile BooleanSupplier shiftDown = () -> true;

    private final List<T> lines = new ArrayList<>();
    private final List<T> details = new ArrayList<>();

    /** A short line: what it is, or its key state. */
    public ShiftLines<T> add(T line) {
        lines.add(line);
        return this;
    }

    /** A detail line: numbers, tier limits, hints. Shown only with Shift. */
    public ShiftLines<T> detail(T line) {
        details.add(line);
        return this;
    }

    /** The short lines so far, for helpers that add to a list. */
    public List<T> lines() {
        return lines;
    }

    /** The detail lines so far, for helpers that add to a list ({@code CreativeTier.tooltip(tip.details(), ...)}). */
    public List<T> details() {
        return details;
    }

    /** The lines to show: the short lines, then the details with Shift (or when there is only one), else {@code hint}. */
    public List<T> build(boolean shift, T hint) {
        List<T> out = new ArrayList<>(lines);
        if (shift || details.size() == 1) out.addAll(details);
        else if (!details.isEmpty()) out.add(hint);
        return out;
    }
}

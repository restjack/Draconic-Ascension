package dev.restjack.draconicascension.ui;

import java.util.Collection;

/**
 * Sides picker in select mode (#185): a click on a face or a list row picks that side, and the screen shows the side's
 * own settings in a panel (the Weave I/O and Weave Tap), instead of stepping the side to its next state as on the Rift
 * Vault and Tank. Also the one state a face shows when a side carries several kinds at once (redstone In and items
 * Out = Both). Plain Java, so it can be unit-tested; the client part is {@link SidesPicker#select}.
 */
public final class SideSelect {
    private SideSelect() {}

    /** What a click on a side does. */
    public enum Action { NEXT, BACK, PICK }

    /** A click with {@code button} (0 left, 1 right) on a side: pick it in select mode, else next / back. */
    public static Action action(boolean selectMode, int button) {
        if (selectMode) return Action.PICK;
        return button == 1 ? Action.BACK : Action.NEXT;
    }

    /**
     * The state one face shows for every kind on it: Off when all are Off, the shared state when the others agree, Both
     * when one takes in and another gives out (or one is Both).
     */
    public static SideControl.Mode summary(Collection<SideControl.Mode> modes) {
        boolean in = false, out = false;
        for (SideControl.Mode m : modes) {
            in |= m.in();
            out |= m.out();
        }
        if (in && out) return SideControl.Mode.BOTH;
        if (in) return SideControl.Mode.IN;
        if (out) return SideControl.Mode.OUT;
        return SideControl.Mode.OFF;
    }
}

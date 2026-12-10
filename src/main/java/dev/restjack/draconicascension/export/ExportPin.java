package dev.restjack.draconicascension.export;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Holds one global setting at a fixed value for part of a frame, then puts the live value back (#282). The screen
 * export uses it for Minecraft's millisecond clock ({@code Util.timeSource}) from just before the frame is drawn until
 * just after, so the enchant glint, whose texture matrix reads the clock when the GUI batch is drawn, is the same in
 * every run. No Minecraft classes, so it is unit tested.
 * <p>
 * The live value is saved only on the first {@link #hold}: if a frame fails between hold and {@link #release}, the next
 * hold does not take the fixed value for the live one, and the next release still puts the real one back.
 */
public final class ExportPin<T> {
    private final Supplier<T> get;
    private final Consumer<T> set;
    private T live;
    private boolean held;

    public ExportPin(Supplier<T> get, Consumer<T> set) {
        this.get = get;
        this.set = set;
    }

    /** Sets the fixed value; the live one is saved the first time only. */
    public void hold(T fixed) {
        if (!held) {
            live = get.get();
            held = true;
        }
        set.accept(fixed);
    }

    /** Puts the live value back; does nothing when not held. */
    public void release() {
        if (!held) return;
        set.accept(live);
        live = null;
        held = false;
    }

    /** True between {@link #hold} and {@link #release}. */
    public boolean held() {
        return held;
    }

    /**
     * True when the export pins this frame: the export runs, a shot's screen is up, and no loading overlay is drawn (the
     * overlay times its fade with the same clock, so a fixed clock would keep it up for good).
     */
    public static boolean shotFrame(boolean exportRunning, boolean shotOnScreen, boolean overlay) {
        return exportRunning && shotOnScreen && !overlay;
    }
}

package dev.restjack.draconicascension.laserdrill.client;

import dev.restjack.draconicascension.laserdrill.LaserDrillNet;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

/**
 * #478: the last Restore preview the server sent ({@link LaserDrillNet.Plan}): for the grid where the drill aims, and
 * for the marked area box. The strip's Restore tab shows it ({@link LaserDrillStrip}). Like the hole highlight
 * ({@link RestoreHoleMarks}) it goes after {@link #STALE} ticks without news (the drill put away, Restore off), on
 * another dimension and on logout. Client only; nothing is worked out here.
 */
public final class RestorePlanView {
    private RestorePlanView() {}

    /** Ticks after the last packet before a plan goes (the server sends every 10 while it has one). */
    static final int STALE = 30;

    private static @Nullable LaserDrillNet.Plan grid, area;
    private static long gridAt, areaAt;
    private static String gridDim = "", areaDim = "";

    private static long now() {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : ScreenClock.ticks(level.getGameTime());
    }

    private static String dim() {
        var level = Minecraft.getInstance().level;
        return level == null ? "" : level.dimension().identifier().toString();
    }

    /** A plan arrived: it replaces the last one of its kind (an empty one clears it). */
    static void receive(LaserDrillNet.Plan plan) {
        boolean empty = plan.result().total() == 0 && plan.percent() >= 100;
        if (plan.area()) {
            area = empty ? null : plan;
            areaAt = now();
            areaDim = dim();
        } else {
            grid = empty ? null : plan;
            gridAt = now();
            gridDim = dim();
        }
    }

    static void clear() {
        grid = null;
        area = null;
    }

    /** The plan to show: the area box's when {@code areaMode}, else the grid's; null when there is none (or it is old). */
    static @Nullable LaserDrillNet.Plan current(boolean areaMode) {
        LaserDrillNet.Plan p = areaMode ? area : grid;
        if (p == null) return null;
        long at = areaMode ? areaAt : gridAt;
        long n = now();
        if (n - at > STALE || n < at || !(areaMode ? areaDim : gridDim).equals(dim())) return null;
        return p;
    }
}

package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.quarry.QuarryModules;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * #529: what a Laser Drill module's tooltip and JEI page say about where it fits. The six kinds a Crystal Quarry also
 * takes (#530: the Muffler no longer) ({@link QuarryModules.Kind}, not its own) say "Fits a Laser Drill or a Crystal Quarry" while the
 * {@code crystalQuarry} feature switch is on, plus one line where the module works differently in a quarry; with the
 * switch off (and for every other kind) "Fits a Laser Drill only". No Minecraft types, so a unit test can check it.
 */
public final class LaserModuleFit {
    public static final String DRILL_ONLY = "tooltip.draconicascension.laser_module";
    public static final String DRILL_OR_QUARRY = "tooltip.draconicascension.laser_module_quarry";

    private LaserModuleFit() {}

    /** True when a Crystal Quarry takes modules of this Laser Drill kind ({@code laser_restore} and so on). */
    public static boolean quarryTakes(String kind) {
        QuarryModules.Kind k = QuarryModules.Kind.ofType(kind);
        return k != null && !k.own() && !k.retired(); // #530: not the Muffler (the quarry has a Sound volume)
    }

    /** The fit line's lang key; {@code quarryOn}: the crystalQuarry feature switch. */
    public static String fitKey(String kind, boolean quarryOn) {
        return quarryOn && quarryTakes(kind) ? DRILL_OR_QUARRY : DRILL_ONLY;
    }

    /** The line on what the kind does in a Crystal Quarry where that differs from the drill, or null (each key written out). */
    public static @Nullable String quarryKey(String kind) {
        return switch (kind) {
            case LaserModules.RESTORE -> "tooltip.draconicascension.laser_restore_quarry";
            case LaserModules.FILTER -> "tooltip.draconicascension.laser_filter_quarry";
            case LaserModules.LIQUID_VOID -> "tooltip.draconicascension.laser_liquid_void_quarry";
            default -> null;
        };
    }

    /** The lang keys of the fit lines, in order: the fit line, then the quarry line while the switch is on and it has one. */
    public static List<String> keys(String kind, boolean quarryOn) {
        List<String> l = new ArrayList<>(2);
        l.add(fitKey(kind, quarryOn));
        String q = quarryOn && quarryTakes(kind) ? quarryKey(kind) : null;
        if (q != null) l.add(q);
        return l;
    }
}

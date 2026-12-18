package dev.restjack.draconicascension.quarry;

import java.util.EnumSet;
import java.util.Set;

/**
 * #554: the Heads setting, how many mining heads a quarry uses, from 1 up to the most it may use now: the built-in head
 * and each Extra Head that is fitted and switched on, capped by the tier ({@link QuarryMath#HEADS}). Plain Java, so it is
 * unit tested.
 * <p>
 * The saved value is {@link #ALL} (the default, and an old save) or a number below the most: picking the most saves
 * {@link #ALL}, so a quarry set to all its heads also uses an Extra Head added later. A number is kept when modules
 * change; when the most drops to it or below, it becomes {@link #ALL} (the new most).
 */
public final class QuarryHeads {
    private QuarryHeads() {}

    /** The saved value for "every head it has". */
    public static final int ALL = 0;

    /** The most heads {@code a} gives (1 at least): the built-in one and each Extra Head at work, the tier's most at most. */
    public static int max(QuarryModules.Active a, int tier) {
        return Math.max(1, Math.min(a.heads(), QuarryMath.HEADS[QuarryMath.t(tier)]));
    }

    /** The heads in use for the saved value {@code setting}, when {@code max} is the most: 1 to {@code max}. */
    public static int use(int setting, int max) {
        int most = Math.max(1, max);
        return setting <= ALL ? most : Math.min(setting, most);
    }

    /** The value to save when the player picks {@code want} heads and {@code max} is the most (clamped to 1 .. max). */
    public static int store(int want, int max) {
        int most = Math.max(1, max);
        int n = Math.max(1, Math.min(want, most));
        return n >= most ? ALL : n;
    }

    /** The saved value kept sensible for a new most (modules taken out or added): a number at or over it becomes {@link #ALL}. */
    public static int keep(int setting, int max) {
        return setting <= ALL ? ALL : store(setting, max);
    }

    /**
     * The modules at work with {@code heads} heads: the Extra Heads past {@code heads - 1} are left out, so the power a
     * block and the strips follow the heads in use, not the modules fitted.
     */
    public static QuarryModules.Active limit(QuarryModules.Active a, int heads) {
        QuarryModules.Kind eh = QuarryModules.Kind.EXTRA_HEAD;
        int extra = Math.max(0, heads - 1);
        if (extra >= a.count(eh)) return a;
        int[] counts = a.counts().clone();
        counts[eh.ordinal()] = extra;
        Set<QuarryModules.Kind> on = a.on().isEmpty() ? EnumSet.noneOf(QuarryModules.Kind.class) : EnumSet.copyOf(a.on());
        if (extra == 0) on.remove(eh);
        return new QuarryModules.Active(a.fortune(), on, counts);
    }
}

package dev.restjack.draconicascension.quarry;

/**
 * #581: the Crystal Quarry's XP tank. With the XP Collector module in and on, the XP of each block it mines (ores
 * without Silk Touch, as a pickaxe would get) is kept: first into the Rift Output's linked Rift Tank channel (#576),
 * then into the controller's own tank, sized by tier ({@link #TANK}, in XP points like the Mob Grinder's); what has no
 * room is lost, as without the module. Ways out: liquid XP ({@code c:experience}, 20 mB a point) pushed into fluid stores
 * touching a casing on an Output or Both side, and the Modules page's Take button (levels into the player).
 * <p>
 * Server config {@code [crystalQuarry.xpCollector]} ({@link QuarryXpConfig}): {@code enabled} (on by default since #599; off: the module keeps no XP and costs no power) and the tank sizes.
 */
public final class QuarryXp {
    private QuarryXp() {}

    /** Tank size by tier in XP points, Drake to Creative (Drake about level 23, Chaotic about level 130). */
    public static final int[] TANK = {1_000, 4_000, 16_000, 64_000, 1_000_000};
    /** The XP Collector's power: this many percent of a block (not a config value). */
    public static final int COST_PERCENT = 5;
    /** Ticks between two pushes of liquid XP into the touching stores. */
    public static final int PUSH_TICKS = 20;

    private static volatile boolean enabled = true; // #599: on by default
    private static volatile int[] sizes = TANK.clone();

    /** The server config's numbers ({@link QuarryXpConfig}); {@code tanks} by tier. */
    static void set(boolean on, int[] tanks) {
        enabled = on;
        sizes = tanks.length == TANK.length ? tanks.clone() : TANK.clone();
    }

    static void reset() {
        set(true, TANK); // #599
    }

    /** The server's switch (defaults until the file is loaded). */
    public static boolean enabled() {
        return enabled;
    }

    /** The server's tank size for a tier, in points. */
    public static int tank(int tier) {
        int[] s = sizes;
        return s[QuarryMath.t(tier)];
    }

    /** How many of {@code add} points fit a tank of {@code cap} holding {@code stored}. */
    public static int fits(long stored, long add, long cap) {
        return (int) Math.max(0, Math.min(add, cap - Math.max(0, stored)));
    }

    /** Points a store taking {@code mb} millibuckets of liquid XP gets (whole points only). */
    public static int pointsFor(long mb) {
        return (int) Math.max(0, mb / dev.restjack.draconicascension.ui.XpMath.MB_PER_POINT);
    }
}

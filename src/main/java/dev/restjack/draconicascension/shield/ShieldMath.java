package dev.restjack.draconicascension.shield;

import java.util.List;

/**
 * Shield Gauntlet maths (#500), plain Java so {@code ShieldMathTest} can check it: the numbers per tier, the shield's
 * mode and drain each tick, the charge, which gauntlet works when a player wears more than one, and the sphere's edge
 * (who is inside, what crosses it, where a mob is pushed to).
 * <p>
 * Tier index here: 0 Wyvern, 1 Draconic, 2 Chaotic (there is no Drake gauntlet). {@link #look} turns it into DA's
 * colour index (0 Drake .. 3 Chaotic).
 */
public final class ShieldMath {
    private ShieldMath() {}

    public static final String[] TIER_NAMES = {"wyvern", "draconic", "chaotic"};
    public static final int TIERS = TIER_NAMES.length, WYVERN = 0, DRACONIC = 1, CHAOTIC = 2;
    /** The biggest radius the config allows, in blocks. */
    public static final int MAX_RADIUS = 16;
    /** The charge fills in this many ticks at the most (the rate cap for chargers): 100 ticks = 5 s. */
    public static final int FILL_TICKS = 100;

    /** What the shield is doing. The ordinal goes in the dome packet and the item's mode component. */
    public enum Mode {
        /** No gauntlet, or not enough energy for this tick: no shield. */
        OFF,
        /** Up, small drain, faint dome. */
        STANDBY,
        /** Up after a hit, big drain, bright dome, for {@link Tuning#activeTicks}. */
        ACTIVE;

        public static Mode of(int ordinal) {
            Mode[] all = values();
            return ordinal >= 0 && ordinal < all.length ? all[ordinal] : OFF;
        }
    }

    /**
     * Config numbers; {@link #DEFAULT} until the file is loaded.
     *
     * @param radius       sphere radius per tier, in blocks
     * @param capacity     energy the gauntlet holds per tier
     * @param standbyDrain energy per tick in standby, per tier
     * @param activeDrain  energy per tick while active, per tier
     * @param activeTicks  how long the shield stays active after a hit (ticks)
     * @param pvp          the shield also works against other players (where PvP and teams allow)
     */
    public record Tuning(int[] radius, long[] capacity, long[] standbyDrain, long[] activeDrain, int activeTicks, boolean pvp) {
        public static final Tuning DEFAULT = new Tuning(new int[]{3, 5, 8},
                new long[]{2_000_000, 8_000_000, 32_000_000}, new long[]{20, 40, 80}, new long[]{1_000, 2_500, 6_000}, 80, false);
    }

    static int t(int tier) {
        return Math.max(0, Math.min(TIERS - 1, tier));
    }

    /** DA's colour index (0 Drake .. 3 Chaotic) of a gauntlet tier. */
    public static int look(int tier) {
        return t(tier) + 1;
    }

    public static int radius(Tuning u, int tier) {
        return u.radius()[t(tier)];
    }

    public static long capacity(Tuning u, int tier) {
        return u.capacity()[t(tier)];
    }

    /** Energy per tick in {@code mode} (0 when off). */
    public static long drain(Tuning u, int tier, Mode mode) {
        return switch (mode) {
            case OFF -> 0;
            case STANDBY -> u.standbyDrain()[t(tier)];
            case ACTIVE -> u.activeDrain()[t(tier)];
        };
    }

    // ------------------------------------------------------------------ mode and drain

    /** One tick's outcome: the mode the shield is in and the energy it costs. */
    public record Step(Mode mode, long cost) {
        public boolean up() {
            return mode != Mode.OFF;
        }
    }

    /**
     * One tick of a worn gauntlet holding {@code stored}: active while {@code now < activeUntil}, else standby. No energy
     * for this tick's drain means no shield (OFF, nothing taken). An active shield short of the active drain is off too:
     * it never quietly drops to standby while it is being hit.
     */
    public static Step step(Tuning u, int tier, long stored, long now, long activeUntil) {
        Mode mode = now < activeUntil ? Mode.ACTIVE : Mode.STANDBY;
        long cost = drain(u, tier, mode);
        if (stored <= 0 || stored < cost) return new Step(Mode.OFF, 0);
        return new Step(mode, cost);
    }

    /** The game time the shield stays active until after a hit at {@code now}. */
    public static long activeUntil(Tuning u, long now) {
        return now + Math.max(1, u.activeTicks());
    }

    public static long receiveRate(long capacity) {
        return Math.max(1, capacity / FILL_TICKS);
    }

    /** What a charger can put in: never above the capacity or the rate; nothing when full. */
    public static long receive(long stored, long capacity, long rate, long offered) {
        return Math.max(0, Math.min(Math.min(offered, rate), capacity - stored));
    }

    // ------------------------------------------------------------------ no stacking

    /** One worn gauntlet: its tier and its charge. */
    public record Candidate(int tier, long stored) {}

    /**
     * No stacking: the one gauntlet that works, as an index into {@code worn} (Curios slots first, then the off hand).
     * The highest tier that holds any energy wins; on a tie the first. With none charged, the first one (it shows Off).
     * -1 for an empty list.
     */
    public static int pick(List<Candidate> worn) {
        int best = -1;
        for (int i = 0; i < worn.size(); i++) {
            Candidate c = worn.get(i);
            if (c.stored() <= 0) continue;
            if (best < 0 || c.tier() > worn.get(best).tier()) best = i;
        }
        return best >= 0 ? best : worn.isEmpty() ? -1 : 0;
    }

    // ------------------------------------------------------------------ the sphere's edge

    public static double dist2(double ax, double ay, double az, double bx, double by, double bz) {
        double dx = ax - bx, dy = ay - by, dz = az - bz;
        return dx * dx + dy * dy + dz * dz;
    }

    /** The point is inside the sphere (on the edge counts). */
    public static boolean inside(double px, double py, double pz, double cx, double cy, double cz, double r) {
        return dist2(px, py, pz, cx, cy, cz) <= r * r;
    }

    /**
     * A thing at p moving by v this tick is inside the sphere now or touches it on the way (the segment p..p+v comes
     * within r of the centre). Catches fast arrows that would pass the edge between two ticks.
     */
    public static boolean crosses(double px, double py, double pz, double vx, double vy, double vz, double cx, double cy, double cz, double r) {
        double len2 = vx * vx + vy * vy + vz * vz;
        double s = 0;
        if (len2 > 1e-12) s = Math.max(0, Math.min(1, ((cx - px) * vx + (cy - py) * vy + (cz - pz) * vz) / len2));
        return inside(px + vx * s, py + vy * s, pz + vz * s, cx, cy, cz, r);
    }

    /**
     * How far to move a mob standing at p (its feet) so it is out of the sphere: sideways only, to the sphere's ring at
     * its height plus {@code margin}. {0, 0, 0} when it is already out. Straight above or below the centre it goes +x.
     */
    public static double[] pushOut(double px, double py, double pz, double cx, double cy, double cz, double r, double margin) {
        double dy = py - cy;
        double dx = px - cx, dz = pz - cz;
        double flat = Math.sqrt(dx * dx + dz * dz);
        double ring2 = r * r - dy * dy;
        if (ring2 <= 0) return new double[]{0, 0, 0}; // above or below the sphere at this height
        double ring = Math.sqrt(ring2) + margin;
        if (flat >= ring) return new double[]{0, 0, 0};
        if (flat < 1e-6) return new double[]{ring, 0, 0};
        double k = (ring - flat) / flat;
        return new double[]{dx * k, 0, dz * k};
    }
}

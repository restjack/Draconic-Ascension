package dev.restjack.draconicascension.shield;

import java.util.List;

/**
 * Shield Gauntlet maths (#500), plain Java so {@code ShieldMathTest} can check it: the numbers per tier, the shield's
 * mode and drain each tick, the charge, which gauntlet works when a player wears more than one, and the sphere's edge
 * (who is inside, what crosses it, where a mob is pushed to).
 * <p>
 * Tier index here: 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic, the same as DA's colour index ({@link #look}). #602 added
 * the Drake gauntlet below Wyvern (docs/ui/MIGRATIONS.md way 2): the tier is only in the item id, never saved as a
 * number, so old gauntlets keep their tier, and the config sections go by name.
 */
public final class ShieldMath {
    private ShieldMath() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int TIERS = TIER_NAMES.length, DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;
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
        public static final Tuning DEFAULT = new Tuning(new int[]{2, 3, 5, 8},
                new long[]{500_000, 2_000_000, 8_000_000, 32_000_000}, new long[]{10, 20, 40, 80}, new long[]{400, 1_000, 2_500, 6_000}, 80, false);
    }

    /**
     * Step 2 config numbers (combat); {@link #DEFAULT} until the file is loaded. Arrays are per tier (Drake, Wyvern,
     * Draconic, Chaotic).
     *
     * @param reflect         reflect is allowed on this server (Draconic and Chaotic only; the wearer turns it on)
     * @param reflectCost     energy per projectile sent back (the Drake and Wyvern entries are unused)
     * @param pulseCost       energy per knockback pulse
     * @param pulseCooldown   ticks between two pulses (by key or on a hit)
     * @param pulseOnHit      a pulse goes off by itself when a hit wakes the shield
     * @param maxHits         hits the shield takes within {@code hitWindow} before it breaks
     * @param hitWindow       ticks the hit count runs over
     * @param heavyHit        one hit of this much damage or more breaks it at once
     * @param breakTicks      ticks a broken shield stays off
     * @param lowPowerPercent the warning plays once when the charge drops under this percent (0: never)
     * @param friendsTeam     default for a new gauntlet: team mates and their shots pass
     * @param friendsPets     default for a new gauntlet: pets of the wearer or the team pass
     */
    public record Combat(boolean reflect, long[] reflectCost, long[] pulseCost, int pulseCooldown, boolean pulseOnHit, int[] maxHits,
                         int hitWindow, float[] heavyHit, int[] breakTicks, int lowPowerPercent, boolean friendsTeam, boolean friendsPets) {
        public static final Combat DEFAULT = new Combat(true, new long[]{0, 0, 25_000, 40_000}, new long[]{25_000, 50_000, 150_000, 400_000}, 60, true,
                new int[]{5, 10, 20, 40}, 40, new float[]{6, 12, 24, 48}, new int[]{240, 200, 160, 120}, 10, true, true);
    }

    public static boolean canReflect(Combat k, int tier) {
        return k.reflect() && t(tier) >= DRACONIC;
    }

    /**
     * #602: the lowest tier that can reflect (Draconic by default), for the settings screen's greyed Reflect switch on a
     * tier that can't; -1 when the server allows no tier to reflect.
     */
    public static int lowestReflectTier(Combat k) {
        for (int t = DRAKE; t < TIERS; t++) if (canReflect(k, t)) return t;
        return -1;
    }

    static int t(int tier) {
        return Math.max(0, Math.min(TIERS - 1, tier));
    }

    /** DA's colour index (0 Drake .. 3 Chaotic) of a gauntlet tier: the same number since #602. */
    public static int look(int tier) {
        return t(tier);
    }

    public static int radius(Tuning u, int tier) {
        return u.radius()[t(tier)];
    }

    /**
     * #506: the radius a gauntlet works at: the size the wearer picked ({@code wanted}, 0 or less: the tier's full size),
     * never above the tier's radius on this server and never below 1.
     */
    public static int radius(Tuning u, int tier, int wanted) {
        int max = radius(u, tier);
        return wanted <= 0 ? max : Math.max(1, Math.min(max, wanted));
    }

    /**
     * #506: the drain of a shield made smaller than its tier's size: the full drain times (radius / full radius)
     * squared, rounded up, at least 1 while the full drain is above 0. A shield at full size (or bigger) pays the full
     * drain, never more.
     */
    public static long radiusDrain(long drain, int radius, int full) {
        if (drain <= 0 || full <= 0 || radius >= full) return Math.max(0, drain);
        long r = Math.max(1, radius), f = full;
        return Math.max(1, (drain * r * r + f * f - 1) / (f * f));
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
        return step(u, tier, stored, now, activeUntil, Long.MIN_VALUE);
    }

    /** Step 2: as above, and a broken shield ({@code now < brokenUntil}) is off and costs nothing until it comes back. */
    public static Step step(Tuning u, int tier, long stored, long now, long activeUntil, long brokenUntil) {
        return step(u, tier, stored, now, activeUntil, brokenUntil, null);
    }

    /** Step 3: as above; {@code planted} non-null: a planted dome, its drain times {@link Utility#plantedDrainPercent}. */
    public static Step step(Tuning u, int tier, long stored, long now, long activeUntil, long brokenUntil, Utility planted) {
        return step(u, tier, stored, now, activeUntil, brokenUntil, planted, radius(u, tier));
    }

    /** #506: as above, at {@code radius}: a shield made smaller drains less ({@link #radiusDrain}). */
    public static Step step(Tuning u, int tier, long stored, long now, long activeUntil, long brokenUntil, Utility planted, int radius) {
        if (now < brokenUntil) return new Step(Mode.OFF, 0);
        Mode mode = now < activeUntil ? Mode.ACTIVE : Mode.STANDBY;
        long cost = radiusDrain(drain(u, tier, mode), radius, radius(u, tier));
        if (planted != null) cost = plantedDrain(planted, cost);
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

    // ------------------------------------------------------------------ overload, pulse, low power (step 2)

    /** Hits taken since {@code start}: the overload's window. */
    public record Hits(long start, int count) {
        public static final Hits NONE = new Hits(Long.MIN_VALUE / 2, 0);

        /** One more hit at {@code now}; a hit after the window starts a new one. */
        public Hits add(long now, int window) {
            return now - start >= Math.max(1, window) ? new Hits(now, 1) : new Hits(start, count + 1);
        }
    }

    /** The shield breaks: one hit of {@code damage} at or above the heavy-hit line, or more hits in the window than it takes. */
    public static boolean overloaded(Combat k, int tier, Hits hits, float damage) {
        float heavy = k.heavyHit()[t(tier)];
        return heavy > 0 && damage >= heavy || hits.count() > k.maxHits()[t(tier)];
    }

    /** The game time a shield broken at {@code now} comes back. */
    public static long brokenUntil(Combat k, int tier, long now) {
        return now + Math.max(1, k.breakTicks()[t(tier)]);
    }

    /** A pulse may go now: the cooldown since the last one is over. */
    public static boolean pulseReady(Combat k, long now, long lastPulse) {
        return now - lastPulse >= k.pulseCooldown();
    }

    /** Ticks left before the next pulse (0: ready). */
    public static long pulseWait(Combat k, long now, long lastPulse) {
        return Math.max(0, k.pulseCooldown() - (now - lastPulse));
    }

    /** The charge is under the low-power line. */
    public static boolean lowPower(long stored, long capacity, int percent) {
        return percent > 0 && capacity > 0 && stored * 100.0 < capacity * (double) percent;
    }

    /**
     * Where a reflected projectile flies: from p toward the target t (the shooter's middle) at {@code speed} blocks a
     * tick, aimed a little higher to make up for {@code gravity} (blocks a tick squared) over the flight.
     */
    public static double[] aim(double px, double py, double pz, double tx, double ty, double tz, double speed, double gravity) {
        double dx = tx - px, dz = tz - pz;
        double flat = Math.sqrt(dx * dx + dz * dz);
        double ticks = speed <= 1e-6 ? 0 : flat / speed;
        double dy = ty - py + 0.5 * gravity * ticks * ticks;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-6) return new double[]{0, 0, 0};
        return new double[]{dx / len * speed, dy / len * speed, dz / len * speed};
    }

    /** Sideways unit vector from the centre c out through p ({1, 0} straight above or below). */
    public static double[] outward(double px, double pz, double cx, double cz) {
        double dx = px - cx, dz = pz - cz;
        double len = Math.sqrt(dx * dx + dz * dz);
        return len < 1e-6 ? new double[]{1, 0} : new double[]{dx / len, dz / len};
    }

    // ------------------------------------------------------------------ step 3: planted dome, fall and fire cover, armor power

    /**
     * Step 3 config numbers; {@link #DEFAULT} until the file is loaded.
     *
     * @param plantRange          a planted dome is picked up by itself when the wearer is further than this from it (blocks)
     * @param plantedDrainPercent a planted dome's drain, in percent of the normal standby or active drain
     * @param fallCover           the shield takes fall damage for energy
     * @param fallCost            energy per point of fall damage taken (2 points = one heart)
     * @param fireCover           the shield takes lava and fire damage for a short time, for energy
     * @param fireCost            energy per tick of lava or fire contact while it covers
     * @param fireTicks           ticks one contact is covered at most; after {@link #FIRE_RESET_TICKS} out of the heat it
     *                            starts again
     * @param armorTopUp          the gauntlet tops itself up from a worn Draconic Evolution chestpiece
     * @param armorReserve        it never takes the chestpiece below this percent of its capacity
     */
    public record Utility(int plantRange, int plantedDrainPercent, boolean fallCover, long fallCost, boolean fireCover, long fireCost, int fireTicks,
                          boolean armorTopUp, int armorReserve) {
        public static final Utility DEFAULT = new Utility(32, 150, true, 20_000, true, 2_000, 100, true, 25);
    }

    /** Ticks out of lava and fire after which the next contact is covered from the start again (3 s). */
    public static final int FIRE_RESET_TICKS = 60;

    /** A planted dome's drain: {@code drain} times {@code plantedDrainPercent} (rounded up, never below 0). */
    public static long plantedDrain(Utility k, long drain) {
        if (drain <= 0) return 0;
        long pct = Math.max(0, k.plantedDrainPercent());
        return (drain * pct + 99) / 100;
    }

    /** Points of {@code damage} the shield can take with {@code stored} energy at {@code cost} a point (all of it, some, or none). */
    public static float fallCovered(float damage, long stored, long cost) {
        if (damage <= 0) return 0;
        if (cost <= 0) return damage;
        return (float) Math.min(damage, (double) Math.max(0, stored) / cost);
    }

    /** Energy for {@code points} of fall damage (rounded up). */
    public static long fallCost(float points, long cost) {
        return points <= 0 || cost <= 0 ? 0 : (long) Math.ceil(points * (double) cost);
    }

    /** The start of the fire contact a tick at {@code now} belongs to: a new one after {@link #FIRE_RESET_TICKS} out of the heat. */
    public static long fireStart(long now, long lastHot, long start) {
        return now - lastHot > FIRE_RESET_TICKS ? now : start;
    }

    /** The fire contact that started at {@code start} is still covered at {@code now}. */
    public static boolean fireCovered(Utility k, long now, long start) {
        return k.fireCover() && now - start < k.fireTicks();
    }

    /**
     * What the gauntlet takes from a worn chestpiece in one top-up: what it has room for, at most {@code max}, and never
     * so much that the chestpiece drops under its reserve.
     */
    public static long armorTake(Utility k, long gauntletRoom, long max, long armorStored, long armorCapacity) {
        if (!k.armorTopUp() || gauntletRoom <= 0 || max <= 0 || armorStored <= 0) return 0;
        long reserve = (long) Math.ceil(Math.max(0, armorCapacity) * (Math.max(0, Math.min(100, k.armorReserve())) / 100.0));
        return Math.max(0, Math.min(Math.min(gauntletRoom, max), armorStored - reserve));
    }

    // ------------------------------------------------------------------ #506: edge damage

    /**
     * #506 config numbers: hostile mobs the shield pushes out also take a little damage. {@link #DEFAULT} until the file
     * is loaded. Arrays are per tier (Drake, Wyvern, Draconic, Chaotic).
     *
     * @param on       edge damage is allowed on this server (each gauntlet can still turn it off)
     * @param damage   damage per hit (2 = one heart)
     * @param cost     energy per hit
     * @param cooldown ticks before the same mob can be hurt by the edge again
     */
    public record Edge(boolean on, float[] damage, long[] cost, int cooldown) {
        public static final Edge DEFAULT = new Edge(true, new float[]{0.5F, 1F, 1.5F, 2F}, new long[]{2_500, 5_000, 10_000, 20_000}, 20);
    }

    public static float edgeDamage(Edge k, int tier) {
        return Math.max(0, k.damage()[t(tier)]);
    }

    public static long edgeCost(Edge k, int tier) {
        return Math.max(0, k.cost()[t(tier)]);
    }

    /** The edge may hurt a mob it last hurt at {@code last}: its cooldown is over. */
    public static boolean edgeReady(Edge k, long now, long last) {
        return now - last >= Math.max(1, k.cooldown());
    }

    // ------------------------------------------------------------------ #509: two-way deflector, trapping, timed plant

    /**
     * #509 config numbers; {@link #DEFAULT} until the file is loaded. Arrays are per tier (Drake, Wyvern, Draconic,
     * Chaotic). The Drake holds a creeper (3) but not TNT (4), and its planted dome lasts 15 s (#602).
     *
     * @param explosions    the shield holds blasts at its edge, both ways: a blast outside breaks nothing and hurts no
     *                      one inside, a blast inside breaks nothing and hurts no one outside
     * @param blastCost     energy per point of blast power held (TNT is 4, a creeper 3, a charged creeper 6)
     * @param maxBlast      a blast of more power than this overloads the shield: it breaks and the blast goes through
     *                      (0: never)
     * @param outgoing      projectiles fired from inside are stopped at the edge too
     * @param myShots       the gauntlet's "My shots pass" setting may let the wearer's (and friends') shots out
     * @param trapMobs      a planted dome keeps mobs inside until it ends
     * @param trapPlayers   a planted dome keeps other players inside too, where PvP and {@code worksInPvp} allow
     * @param plantTicks    how long a planted dome lasts (0: until picked up)
     * @param plantCooldown ticks after a planted dome ends before the next one can be planted
     */
    public record Deflect(boolean explosions, long[] blastCost, float[] maxBlast, boolean outgoing, boolean myShots, boolean trapMobs,
                          boolean trapPlayers, int[] plantTicks, int plantCooldown) {
        public static final Deflect DEFAULT = new Deflect(true, new long[]{12_500, 25_000, 50_000, 100_000}, new float[]{3, 6, 10, 20}, true, true,
                true, false, new int[]{300, 600, 600, 600}, 200);
    }

    /** Energy to hold a blast of {@code power} (rounded up; nothing for no power). */
    public static long blastCost(Deflect k, int tier, float power) {
        long per = Math.max(0, k.blastCost()[t(tier)]);
        return power <= 0 || per <= 0 ? 0 : (long) Math.ceil(per * (double) power);
    }

    /** A blast of {@code power} is too strong for this tier: the shield breaks and the blast goes through. */
    public static boolean blastOverloads(Deflect k, int tier, float power) {
        float max = k.maxBlast()[t(tier)];
        return max > 0 && power > max;
    }

    /** The game time a dome planted at {@code now} drops by itself; {@link Long#MAX_VALUE} when there is no limit. */
    public static long plantedUntil(Deflect k, int tier, long now) {
        int ticks = k.plantTicks()[t(tier)];
        return ticks <= 0 ? Long.MAX_VALUE : now + ticks;
    }

    /** Ticks left before a dome can be planted again, the last one having ended at {@code lastEnd} (0: now). */
    public static long plantWait(Deflect k, long now, long lastEnd) {
        return Math.max(0, k.plantCooldown() - (now - lastEnd));
    }

    /**
     * #509: what a sphere does to a blast's effect at p: true when p and the blast's middle b are on different sides of
     * the edge (one inside, one outside), so the shield holds it.
     */
    public static boolean otherSide(double px, double py, double pz, double bx, double by, double bz, double cx, double cy, double cz, double r) {
        return inside(px, py, pz, cx, cy, cz, r) != inside(bx, by, bz, cx, cy, cz, r);
    }

    /**
     * #509, trapping: how far to move a thing whose middle is at p back inside the sphere, to {@code margin} inside the
     * edge of radius {@code r}. Sideways at its own height when the sphere reaches that height; else (above or below it)
     * straight toward the middle. {0, 0, 0} when it is already that far in.
     */
    public static double[] pushIn(double px, double py, double pz, double cx, double cy, double cz, double r, double margin) {
        double dx = px - cx, dy = py - cy, dz = pz - cz;
        double want = Math.max(0, r - margin);
        if (dx * dx + dy * dy + dz * dz <= want * want) return new double[]{0, 0, 0};
        double ring2 = want * want - dy * dy;
        double flat = Math.sqrt(dx * dx + dz * dz);
        if (ring2 > 1e-6 && flat > 1e-6) {
            double k = (Math.sqrt(ring2) - flat) / flat;
            return new double[]{dx * k, 0, dz * k};
        }
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double k = (want - len) / len;
        return new double[]{dx * k, dy * k, dz * k};
    }

    /** Client setting: how a dome looks on this computer (yours and other players' each have one). */
    public enum DomeLook {
        NORMAL, FAINT, HIDDEN;

        /** #506: by ordinal (the gauntlet's own look setting); anything else is NORMAL. */
        public static DomeLook of(int ordinal) {
            DomeLook[] all = values();
            return ordinal >= 0 && ordinal < all.length ? all[ordinal] : NORMAL;
        }

        /** #506: the fainter of two looks (the computer's setting and the gauntlet's own). */
        public DomeLook fainter(DomeLook other) {
            return other != null && other.percent() < percent() ? other : this;
        }

        /** The dome's alpha times this (percent). */
        public int percent() {
            return switch (this) {
                case NORMAL -> 100;
                case FAINT -> 35;
                case HIDDEN -> 0;
            };
        }

        /** {@code alpha} (0-255) as this look draws it. */
        public int alpha(int alpha) {
            return Math.max(0, Math.min(255, alpha * percent() / 100));
        }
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

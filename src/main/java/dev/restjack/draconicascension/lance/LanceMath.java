package dev.restjack.draconicascension.lance;

import dev.restjack.draconicascension.scythe.ScytheMath;
import dev.restjack.draconicascension.ui.TierColours;

import java.util.ArrayList;
import java.util.List;

/**
 * Chaos Lance maths (#374), plain Java so {@code LanceMathTest} can check it: the numbers per tier, the energy a shot
 * costs, the cooldown, the charge, and who the beam may hit.
 * <p>
 * Tier index: 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic (as everywhere in DA).
 */
public final class LanceMath {
    private LanceMath() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int TIERS = TIER_NAMES.length, CHAOTIC = 3;
    /** The longest beam the config allows, in blocks (the server's view distance is the real limit for the look). */
    public static final int MAX_RANGE = 128;
    /** The charge fills in this many ticks at the most (the rate cap for chargers): 100 ticks = 5 s for a full lance. */
    public static final int FILL_TICKS = 100;

    /**
     * Config numbers; {@link #DEFAULT} until the file is loaded.
     *
     * @param damage     damage per hit per tier (a heart is 2)
     * @param range      beam length per tier, in blocks
     * @param cost       energy per shot per tier (paid hit or miss)
     * @param capacity   energy the lance holds per tier
     * @param pierce     the most living things one beam hits per tier
     * @param cooldown   ticks between two shots of the same player (the same for every tier)
     * @param hitPlayers the beam may hurt other players (where PvP and teams allow)
     */
    public record Tuning(double[] damage, int[] range, long[] cost, long[] capacity, int[] pierce, int cooldown, boolean hitPlayers) {
        public static final Tuning DEFAULT = new Tuning(new double[]{8, 12, 18, 28}, new int[]{16, 24, 32, 48},
                new long[]{4_000, 16_000, 64_000, 256_000}, new long[]{400_000, 1_600_000, 6_400_000, 25_600_000},
                new int[]{1, 2, 3, 4}, 20, false);
    }

    // ------------------------------------------------------------------ #428: the Creative Chaos Lance

    /** #428: the Creative lance's look index in the shot packet (beam and spark colour); its numbers are its own. */
    public static final int CREATIVE = dev.restjack.draconicascension.ui.CreativeLook.LOOK;
    /** #428: the Creative lance's beam, sparks and crystal; #503: the shared Creative pink (was the drill's white). */
    public static final int CREATIVE_RGB = dev.restjack.draconicascension.ui.CreativeLook.RGB;

    /**
     * #428: the Creative Chaos Lance's own config numbers ([chaosLance.creative]). It has no charge and no energy cost.
     *
     * @param damage   damage per hit
     * @param range    beam length in blocks
     * @param pierce   the most living things one beam hits
     * @param cooldown ticks between two of its shots (0: none)
     */
    public record Creative(double damage, int range, int pierce, int cooldown) {
        public static final Creative DEFAULT = new Creative(40, 64, 8, 0);
    }

    /** The numbers one shot uses: a tier's, or the Creative lance's ({@link #creative}). */
    public record Stats(double damage, int range, int pierce, long cost, int cooldown) {}

    /** A tier's shot; {@code creativeMode}: the player is in creative mode (no cost). */
    public static Stats stats(Tuning u, int tier, boolean creativeMode) {
        return new Stats(damage(u, tier), range(u, tier), pierce(u, tier), cost(u, tier, creativeMode), Math.max(0, u.cooldown()));
    }

    /**
     * #428: the Creative lance's shot: its own numbers, never below the Chaotic lance's damage, range and targets (the
     * owner's "Chaotic stats or better"), never a longer wait than the other lances, and always free.
     */
    public static Stats creative(Tuning u, Creative c) {
        return new Stats(Math.max(damage(u, CHAOTIC), c.damage()),
                Math.max(range(u, CHAOTIC), Math.min(MAX_RANGE, c.range())),
                Math.max(pierce(u, CHAOTIC), c.pierce()),
                0,
                Math.max(0, Math.min(u.cooldown(), c.cooldown())));
    }

    /** #428: the colour (0xRRGGBB) of a beam and its sparks by look index: a tier's colour, or the Creative pink (#503). */
    public static int beamRgb(int look) {
        return look == CREATIVE ? CREATIVE_RGB : TierColours.rgb(look);
    }

    static int tier(int tier) {
        return Math.max(0, Math.min(CHAOTIC, tier));
    }

    public static double damage(Tuning u, int tier) {
        return Math.max(0, u.damage()[tier(tier)]);
    }

    /** Beam length, 1 to {@link #MAX_RANGE} blocks. */
    public static int range(Tuning u, int tier) {
        return Math.max(1, Math.min(MAX_RANGE, u.range()[tier(tier)]));
    }

    /** Energy one shot costs (0 for a player in creative mode). */
    public static long cost(Tuning u, int tier, boolean creative) {
        return creative ? 0 : Math.max(0, u.cost()[tier(tier)]);
    }

    public static long capacity(Tuning u, int tier) {
        return Math.max(1, u.capacity()[tier(tier)]);
    }

    /** At least one target, so a shot always does something. */
    public static int pierce(Tuning u, int tier) {
        return Math.max(1, u.pierce()[tier(tier)]);
    }

    /** Full shots a full lance holds (the tooltip's "about N shots"). */
    public static long shots(Tuning u, int tier) {
        long c = cost(u, tier, false);
        return c <= 0 ? Long.MAX_VALUE : capacity(u, tier) / c;
    }

    /** True while {@code now} is within {@code cooldown} ticks of {@code last} (a clock that went back is free). */
    public static boolean coolingDown(long now, long last, int cooldown) {
        return last != Long.MIN_VALUE && now >= last && now - last < cooldown;
    }

    /** Ticks left before the next shot (0 when ready). */
    public static int ticksLeft(long now, long last, int cooldown) {
        return coolingDown(now, last, cooldown) ? (int) (cooldown - (now - last)) : 0;
    }

    /** How fast a charger may fill it, per tick: a full lance in {@link #FILL_TICKS} ticks, never 0. */
    public static long receiveRate(long capacity) {
        return Math.max(1, capacity / FILL_TICKS);
    }

    /** What a charger can put in: never above the capacity or the rate; nothing when full. */
    public static long receive(long stored, long capacity, long rate, long offered) {
        return Math.max(0, Math.min(Math.min(offered, rate), capacity - stored));
    }

    /** Stored energy after a shot, or -1 when it holds less than the cost (no shot). */
    public static long afterShot(long stored, long cost) {
        return stored < cost ? -1 : stored - cost;
    }

    // ------------------------------------------------------------------ who the beam may hit

    /** True for what the beam always passes through: the player, a team mate, a mount, an armour stand, the dead, a spared player. */
    public static boolean passesThrough(ScytheMath.Target t, boolean hitPlayers) {
        if (t.self() || t.ally() || t.ridden() || t.gone() || t.armorStand()) return true;
        return t.player() && !(hitPlayers && t.pvp());
    }

    /**
     * True if the beam may hit this living thing. {@code aimed}: the first one on the beam's line it doesn't pass
     * through, the one the player aims at; like a sword's clicked target, it is hit even when it is a pet, a villager or
     * named. Things further along the line (pierce) leave those alone, as the scythe's sweep does by default. Never the
     * player, a team mate, a mount or an armour stand; another player only when the server allows it
     * ({@code hitPlayers}) and PvP and teams do. Uses the scythe's facts about a target ({@link ScytheMath.Target}; its
     * {@code clicked} is ignored here).
     */
    public static boolean mayHit(ScytheMath.Target t, boolean aimed, boolean hitPlayers) {
        if (passesThrough(t, hitPlayers)) return false;
        if (aimed) return true;
        return !(t.pet() || t.villager() || t.named());
    }

    /**
     * The targets one shot hits, from the things on the beam's line ordered nearest first: each that {@link #mayHit}
     * (the first it doesn't pass through is the aimed one), at most {@code pierce}. Returns their indexes in {@code line}.
     */
    public static List<Integer> pick(List<ScytheMath.Target> line, int pierce, boolean hitPlayers) {
        List<Integer> out = new ArrayList<>();
        boolean aimedTaken = false;
        for (int i = 0; i < line.size() && out.size() < pierce; i++) {
            ScytheMath.Target t = line.get(i);
            if (passesThrough(t, hitPlayers)) continue;
            if (mayHit(t, !aimedTaken, hitPlayers)) out.add(i);
            aimedTaken = true;
        }
        return out;
    }
}

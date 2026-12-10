package dev.restjack.draconicascension.celestial;

import dev.restjack.draconicascension.ui.RedstoneControl;

import java.util.Locale;

/**
 * Celestial Manipulator tiers: the pure rules (no Minecraft classes, unit-tested). Tier index 1 = Wyvern, 2 = Draconic,
 * 3 = Chaotic; index 0 holds Draconic Evolution's own (Drake) numbers for reference only, DA never builds a Drake.
 */
public final class CelestialLogic {
    private CelestialLogic() {}

    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;
    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};

    /** Actions in screen order (same as DE). Lang / icon key per action. */
    public static final int CLEAR = 0, RAIN = 1, STORM = 2, SUNRISE = 3, NOON = 4, SUNSET = 5, MOONRISE = 6, MIDNIGHT = 7, MOONSET = 8, SKIP_DAYS = 9;
    public static final int ACTIONS = 10;
    public static final String[] KEYS = {"clear", "rain", "storm", "sunrise", "noon", "sunset", "moonrise", "midnight", "moonset", "skip24"};
    /** Time of day each skip action goes to, as DE (-1 = weather or skip days). */
    public static final int[] TARGETS = {-1, -1, -1, 0, 5900, 12000, 13000, 17900, 22500, -1};
    public static final int DAY = 24_000;

    /** Redstone modes (saved ints; never renumbered). */
    public static final int RS_OFF = 0, RS_PULSE = 1, RS_STRENGTH = 2, RS_NIGHT = 3;
    public static final String[] RS_KEYS = {"off", "pulse", "strength", "night"};
    private static final String RS_LANG = "screen.draconicascension.celestial.rs.";
    /**
     * The redstone button on the shared control (#98, #122): Off, Pulse (the shared word), and the block's own Strength
     * and Night. The saved ints above keep their meaning.
     */
    public static final RedstoneControl RS = RedstoneControl.withOwn(
            new RedstoneControl.Extra("off", RS_LANG + "off", RS_LANG + "off.info"),
            RedstoneControl.Mode.PULSE,
            new RedstoneControl.Extra("strength", RS_LANG + "strength", RS_LANG + "strength.info"),
            new RedstoneControl.Extra("night", RS_LANG + "night", RS_LANG + "night.info"));

    /** Weather lock targets. */
    public static final int LOCK_OFF = 0, LOCK_CLEAR = 1, LOCK_RAIN = 2, LOCK_STORM = 3;
    public static final String[] LOCK_KEYS = {"off", "clear", "rain", "storm"};

    /** Time speed choices (clock rate) and their labels; index 3 = normal. */
    public static final float[] RATES = {0F, 0.25F, 0.5F, 1F, 2F, 4F, 8F};
    public static final String[] RATE_LABELS = {"0", "1/4", "1/2", "1", "2", "4", "8"};
    public static final int NORMAL_RATE = 3;

    /** Permission rules. */
    public static final int RULE_ANYONE = 0, RULE_TEAM = 1, RULE_OP = 2;
    public static final String[] RULE_NAMES = {"ANYONE", "TEAM", "OP"};

    /** Ticks the weather lock pushes the next natural change out to, set again every second. */
    public static final int LOCK_HOLD = 6_000;
    /** Night trigger window (moonrise to just before moonset): skip to sunrise. */
    public static final int NIGHT_START = 13_000, NIGHT_END = 23_000;

    /** Every tier number, from the config. Arrays are indexed by tier (0 = DE's own, reference only). */
    public record Tuning(long[] buffer, long[] weatherCost, long[] stormCost, int[] opPerSkippedTick, int[] maxDays, int[] warpRate,
                         int[] cooldownSeconds, int[] rule, long[] lockPerTick, long speedPerStep) {
        public static final Tuning DEFAULT = new Tuning(
                new long[]{8_000_000L, 16_000_000L, 64_000_000L, 256_000_000L},
                new long[]{256_000, 128_000, 64_000, 32_000},
                new long[]{384_000, 192_000, 96_000, 48_000},
                new int[]{320, 160, 80, 40},
                new int[]{1, 1, 7, 30},
                new int[]{50, 100, 200, 400},
                new int[]{60, 30, 10, 0},
                new int[]{RULE_ANYONE, RULE_ANYONE, RULE_TEAM, RULE_TEAM},
                new long[]{0, 0, 256, 128},
                4_096);
    }

    public static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public static int tierOf(int tier) {
        return clamp(tier, WYVERN, CHAOTIC);
    }

    // ------------------------------------------------------------------ features per tier

    public static boolean hasLock(int tier) {
        return tier >= DRACONIC;
    }

    public static boolean hasSpeed(int tier) {
        return tier >= CHAOTIC;
    }

    public static boolean isWeather(int action) {
        return action >= CLEAR && action <= STORM;
    }

    public static boolean validAction(int action) {
        return action >= 0 && action < ACTIONS;
    }

    // ------------------------------------------------------------------ costs and skips

    /** Game ticks from {@code now} (any clock value) to the given time of day; 0..23,999. */
    public static long ticksTill(long now, int timeOfDay) {
        int current = (int) Math.floorMod(now, (long) DAY);
        return current > timeOfDay ? DAY - (current - timeOfDay) : timeOfDay - current;
    }

    /** Days the skip button skips, clamped to the tier's longest skip. */
    public static int days(Tuning u, int tier, int picked) {
        return clamp(picked, 1, Math.max(1, u.maxDays()[tier]));
    }

    /** Game ticks an action skips (0 for weather). */
    public static long skipLength(Tuning u, int tier, int action, long now, int pickedDays) {
        if (action == SKIP_DAYS) return (long) days(u, tier, pickedDays) * DAY;
        if (!validAction(action) || TARGETS[action] < 0) return 0;
        return ticksTill(now, TARGETS[action]);
    }

    /** OP an action costs right now. */
    public static long costOf(Tuning u, int tier, int action, long now, int pickedDays) {
        if (action == STORM) return u.stormCost()[tier];
        if (isWeather(action)) return u.weatherCost()[tier];
        return skipLength(u, tier, action, now, pickedDays) * u.opPerSkippedTick()[tier];
    }

    /**
     * Ticks to wind on this tick of a skip: the tier's rate, slowing over the last 1,000 ticks (never below 2), never
     * past the end, never more than the stored OP pays for. 0 = out of power (or already there).
     */
    public static long warpStep(Tuning u, int tier, long left, long stored) {
        if (left <= 0) return 0;
        int rate = Math.max(1, u.warpRate()[tier]);
        double tail = Math.min(1D, left / 1000D);
        long ticks = Math.min(left, Math.max(2, Math.round(rate * tail)));
        long per = Math.max(1, u.opPerSkippedTick()[tier]);
        return Math.min(ticks, stored / per);
    }

    /** Real seconds a skip of {@code length} game ticks takes (about). */
    public static long skipSeconds(Tuning u, int tier, long length) {
        return (length / Math.max(1, u.warpRate()[tier]) + 19) / 20 + 1;
    }

    /** Why an action can't start because of the weather now ("already_clear" ...), or null. */
    public static String already(int action, boolean raining, boolean thundering) {
        return switch (action) {
            case CLEAR -> raining ? null : "already_clear";
            case RAIN -> raining && !thundering ? "already_raining" : null;
            case STORM -> raining && thundering ? "already_storming" : null;
            default -> null;
        };
    }

    // ------------------------------------------------------------------ time speed

    public static int rateIndex(int i) {
        return clamp(i, 0, RATES.length - 1);
    }

    /** Steps away from normal: 1/2 and 2 = 1, 1/4 and 4 = 2, 0 and 8 = 3. */
    public static int rateSteps(int i) {
        return Math.abs(rateIndex(i) - NORMAL_RATE);
    }

    /** OP per tick to hold a time speed (0 at normal speed). */
    public static long speedCost(Tuning u, int i) {
        return rateSteps(i) * u.speedPerStep();
    }

    /** Index of the rate closest to a clock's rate (to show what the world runs at now). */
    public static int nearestRate(float rate) {
        int best = NORMAL_RATE;
        for (int i = 0; i < RATES.length; i++) if (Math.abs(RATES[i] - rate) < Math.abs(RATES[best] - rate)) best = i;
        return best;
    }

    /**
     * Should DA put a clock's rate back to 1 at server start? Only when DA set it (applied != 1) and nobody changed it
     * since (it still equals what DA set).
     */
    public static boolean resetRate(float applied, float now) {
        return applied != 1F && Math.abs(applied - now) < 1e-4F;
    }

    /** Copies a saved last-run array into {@code into}; missing or extra entries are ignored (older saves had none). */
    public static void loadLastRun(long[] into, long[] saved) {
        if (saved == null) return;
        for (int i = 0; i < into.length && i < saved.length; i++) into[i] = saved[i];
    }

    /**
     * Seconds of cooldown left (rounded up) for a run started at {@code lastRun}; 0 when none is set. A saved time ahead
     * of {@code now} (a world copied from elsewhere) counts as a fresh start, never as a longer wait.
     */
    /**
     * #193: the cooldown seconds a block waits. The Creative Celestial Manipulator has none (a creative / admin block,
     * like its free power), and it never starts the shared Chaotic one either: see {@link #startsCooldown}.
     */
    public static int cooldownSeconds(boolean creative, int tierSecs) {
        return creative ? 0 : tierSecs;
    }

    /** #193: whether a run stamps the tier's saved last-run time. A Creative run doesn't, so Chaotic blocks never wait on it. */
    public static boolean startsCooldown(boolean creative) {
        return !creative;
    }

    public static int cooldownLeft(int secs, long now, long lastRun) {
        if (secs <= 0) return 0;
        long since = now - lastRun;
        if (since < 0) since = 0;
        long left = secs * 20L - since;
        return left <= 0 ? 0 : (int) ((left + 19) / 20);
    }

    /** A holder that has not checked in for this many game ticks (unloaded, removed) loses its claim. */
    public static final long CLAIM_STALE = 100;

    /** May {@code me} take or keep a claim (weather lock, time speed) held by {@code holder}, last seen at {@code seen}? */
    public static boolean mayClaim(String holder, String me, long seen, long now) {
        return holder == null || holder.isEmpty() || holder.equals(me) || now - seen > CLAIM_STALE || now < seen;
    }

    // ------------------------------------------------------------------ weather lock

    /** What the lock sets: rain, thunder and the three weather timers. */
    public record WeatherSet(boolean rain, boolean thunder, int clearTime, int rainTime, int thunderTime) {}

    /** The weather a lock holds, or null for Off. Timers push the next natural change {@link #LOCK_HOLD} ticks out. */
    public static WeatherSet lockPlan(int lock) {
        return switch (lock) {
            case LOCK_CLEAR -> new WeatherSet(false, false, LOCK_HOLD, 0, 0);
            case LOCK_RAIN -> new WeatherSet(true, false, 0, LOCK_HOLD, LOCK_HOLD);
            case LOCK_STORM -> new WeatherSet(true, true, 0, LOCK_HOLD, LOCK_HOLD);
            default -> null;
        };
    }

    /** Does the weather now already match the lock? */
    public static boolean lockMatches(int lock, boolean raining, boolean thundering) {
        return switch (lock) {
            case LOCK_CLEAR -> !raining;
            case LOCK_RAIN -> raining && !thundering;
            case LOCK_STORM -> raining && thundering;
            default -> true;
        };
    }

    // ------------------------------------------------------------------ redstone

    /** Strength mode: signal 1-10 = action 0-9 in screen order, 11-15 = Stop (-2), 0 = nothing (-1). */
    public static int actionForStrength(int strength) {
        if (strength <= 0) return -1;
        if (strength <= ACTIONS) return strength - 1;
        return -2;
    }

    /** The lowest signal strength for Stop in Strength mode. */
    public static final int STOP_STRENGTH = ACTIONS + 1;

    /** Strength mode, the other way round (#122, the table on screen): the signal that runs an action, 1-10. */
    public static int strengthFor(int action) {
        return validAction(action) ? action + 1 : 0;
    }

    /** Night mode: is it night now (moonrise up to moonset), so a skip to sunrise should start? */
    public static boolean isNight(long now) {
        int t = (int) Math.floorMod(now, (long) DAY);
        return t >= NIGHT_START && t < NIGHT_END;
    }

    // ------------------------------------------------------------------ permissions

    /**
     * May this player use the block? {@code op} = permission level 2 or the single-player host.
     * ANYONE: everyone, unless the owner lock is on (then as TEAM). TEAM: no owner yet, the owner, the owner's team, or
     * an operator. OP: operators only.
     */
    public static boolean mayUse(int rule, boolean lockOn, boolean op, boolean hasOwner, boolean isOwner, boolean sameTeam) {
        if (op) return true;
        if (rule == RULE_OP) return false;
        if (!hasOwner) return true;
        // issue #14: the shared scopes; ANYONE is Public, the owner lock (or the TEAM rule) makes it Team
        var scope = rule == RULE_ANYONE && !lockOn ? dev.restjack.draconicascension.team.TeamRules.Scope.PUBLIC : dev.restjack.draconicascension.team.TeamRules.Scope.TEAM;
        return dev.restjack.draconicascension.team.TeamRules.allows(scope, false, isOwner, sameTeam);
    }

    public static int ruleOf(String name) {
        for (int i = 0; i < RULE_NAMES.length; i++) if (RULE_NAMES[i].equalsIgnoreCase(name == null ? "" : name.trim())) return i;
        return RULE_TEAM;
    }

    // ------------------------------------------------------------------ display

    /**
     * Comparator: fill level only (#122), 0 when empty, 1-15 by stored OP (15 = full), like a container. A running skip
     * no longer reads as 15: the screen, the status box and Jade show it.
     */
    public static int comparator(long stored, long max) {
        if (max <= 0 || stored <= 0) return 0;
        if (stored >= max) return 15;
        return 1 + (int) Math.min(13, stored * 14 / max);
    }

    /** "06:30" from a clock value (tick 0 = 06:00). */
    public static String clock(long time) {
        long t = Math.floorMod(time, (long) DAY);
        long h = (t / 1000 + 6) % 24, m = (t % 1000) * 60 / 1000;
        return String.format(Locale.ROOT, "%02d:%02d", h, m);
    }

}

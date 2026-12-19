package dev.restjack.draconicascension.repair;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ui.StatusState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Repair Station rules (#421), plain Java so {@code RepairLogicTest} can check them: which items a tier takes (the tier
 * rules and the blocklist), what one point of durability costs, how many points a tick, and the state the screen, Jade
 * and the redstone output read.
 * <p>
 * Tier index (#602, the DA scale): 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic. The tier is only in the block id, never
 * saved as a number, so old Wyvern / Draconic / Chaotic stations keep their tier. The station only ever lowers an item's damage value: it never adds
 * an enchantment (no Mending) and never reads or writes the anvil's repair cost.
 */
public final class RepairLogic {
    private RepairLogic() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3, TIERS = 4;

    // ------------------------------------------------------------------ states (lang key endings, saved as their index)

    /** What the station is doing; the index is synced as a byte, the name is the lang key ending. */
    public enum State {
        /** Nothing in the slot. */
        EMPTY,
        /** The item has no vanilla durability (a block, a Draconic tool that runs on energy only). */
        NO_DURABILITY,
        /** The item runs on energy (OP or FE): skipped, even if it also has durability. */
        ENERGY,
        /** On the server's blocklist. */
        BLOCKED,
        /** Needs a higher tier station (the tier rules). */
        TOO_HARD,
        /** Fully repaired: the redstone signal is on. */
        DONE,
        /** The redstone control or the master switch says stop ({@link #offLine} picks the words, #497). */
        OFF,
        /** One point costs more than the station holds: it can never pay. */
        TOO_COSTLY,
        /** Waiting for energy. */
        NO_POWER,
        /** Repairing. */
        REPAIRING;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** True for the states that mean "this item will never be repaired here": it goes on to the output (#436). */
        public boolean skipped() {
            return this == NO_DURABILITY || this == ENERGY || this == BLOCKED || this == TOO_HARD;
        }

        public static State of(int index) {
            State[] all = values();
            return index < 0 || index >= all.length ? EMPTY : all[index];
        }
    }

    /**
     * What the station knows about the item in its slot.
     *
     * @param id         the item id ("minecraft:diamond_pickaxe")
     * @param tags       the item's tags ("minecraft:pickaxes"), no '#'
     * @param durability true when it has vanilla durability (damageable, not unbreakable)
     * @param energy     true when it has an OP or FE item capability
     */
    public record Item(String id, Set<String> tags, boolean durability, boolean energy) {
        public String namespace() {
            int i = id.indexOf(':');
            return i < 0 ? "minecraft" : id.substring(0, i);
        }
    }

    /** One tier rule: items matching {@code pattern} need at least tier {@code tier}. */
    public record Rule(String pattern, int tier) {}

    /**
     * Config numbers; {@link #DEFAULT} until the file is loaded.
     *
     * @param pointsPerTick durability points repaired per tick, per tier
     * @param buffer        energy the station holds, per tier
     * @param input         most energy taken in per tick, per tier
     * @param opPerPoint    base energy for one point of durability
     * @param missingScale  extra cost per point for a fully broken item (0.5 missing pays half of it)
     * @param enchantScale  extra cost per point for each point of enchantment weight
     * @param worn          the "worn" counter is on: each finished repair of the same item costs more next time
     * @param wornStep      extra cost per earlier repair
     * @param wornMax       the counter stops here
     * @param rules         tier rules, first match wins ("pattern=tier")
     * @param otherTier     the tier an item no rule matches needs
     * @param blocklist     patterns of items never repaired
     * @param ticksPerPoint #602: ticks between two repair steps, per tier (1: every tick; Drake 4: a quarter point a tick)
     * @param costPercent   #602: the price of a point in percent of the normal price, per tier (Drake 125)
     */
    public record Tuning(int[] pointsPerTick, long[] buffer, long[] input, long opPerPoint, double missingScale,
                         double enchantScale, boolean worn, double wornStep, int wornMax, List<Rule> rules, int otherTier,
                         List<String> blocklist, int[] ticksPerPoint, int[] costPercent) {
        /** The tier rules before #602 (no Drake): an old file that still holds exactly these is updated once. */
        public static final List<String> OLD_DEFAULT_RULES = List.of(
                "minecraft:netherite_*=draconic", "minecraft:elytra=draconic", "minecraft:mace=draconic",
                "minecraft:trident=draconic", "minecraft:*=wyvern");
        /** #602: diamond gear needs Wyvern, the rest of vanilla Drake. */
        public static final List<String> DEFAULT_RULES = List.of(
                "minecraft:netherite_*=draconic", "minecraft:elytra=draconic", "minecraft:mace=draconic",
                "minecraft:trident=draconic", "minecraft:diamond_*=wyvern", "minecraft:*=drake");
        public static final Tuning DEFAULT = new Tuning(new int[]{1, 1, 4, 16}, new long[]{250_000, 1_000_000, 4_000_000, 16_000_000},
                new long[]{25_000, 100_000, 400_000, 1_600_000}, 2_000, 2.0, 0.1, false, 0.25, 20, parseRules(DEFAULT_RULES, null),
                CHAOTIC, List.of(), new int[]{4, 1, 1, 1}, new int[]{125, 100, 100, 100});

        /** Without the #602 keys: every tier repairs each tick at the normal price. */
        public Tuning(int[] pointsPerTick, long[] buffer, long[] input, long opPerPoint, double missingScale, double enchantScale,
                      boolean worn, double wornStep, int wornMax, List<Rule> rules, int otherTier, List<String> blocklist) {
            this(pointsPerTick, buffer, input, opPerPoint, missingScale, enchantScale, worn, wornStep, wornMax, rules, otherTier,
                    blocklist, filled(pointsPerTick.length, 1), filled(pointsPerTick.length, 100));
        }

        private static int[] filled(int n, int v) {
            int[] a = new int[n];
            java.util.Arrays.fill(a, v);
            return a;
        }
    }

    static int tier(int tier) {
        return Math.max(DRAKE, Math.min(CHAOTIC, tier));
    }

    /** Reads entry {@code tier} of a per-tier array, or {@code fallback} when the array is shorter. */
    private static int at(int[] a, int tier, int fallback) {
        return a != null && tier < a.length ? a[tier] : fallback;
    }

    /** A tier name ("drake", "wyvern", any case) to its index, or -1. */
    public static int tierOf(String name) {
        String n = name.trim().toLowerCase(Locale.ROOT);
        for (int t = 0; t < TIERS; t++) if (TIER_NAMES[t].equals(n)) return t;
        return -1;
    }

    // ------------------------------------------------------------------ patterns, rules, blocklist

    /**
     * True when {@code pattern} matches the item. Patterns: {@code *} anything; {@code #ns:tag} an item tag;
     * {@code @modid} every item of that mod; else an item id, where {@code *} stands for any run of letters
     * ({@code minecraft:netherite_*}). A pattern with no ':' means a minecraft id.
     */
    public static boolean matches(String pattern, Item item) {
        String p = pattern.trim().toLowerCase(Locale.ROOT);
        if (p.isEmpty()) return false;
        if (p.equals("*")) return true;
        if (p.startsWith("#")) {
            String tag = p.substring(1);
            if (!tag.contains(":")) tag = "minecraft:" + tag;
            return item.tags().contains(tag);
        }
        if (p.startsWith("@")) return item.namespace().equals(p.substring(1));
        if (!p.contains(":")) p = "minecraft:" + p;
        return glob(p, item.id());
    }

    /** {@code *} matches any run of characters (also none); everything else as written. */
    static boolean glob(String pattern, String text) {
        int star = pattern.indexOf('*');
        if (star < 0) return pattern.equals(text);
        String[] parts = pattern.split("\\*", -1);
        if (!text.startsWith(parts[0])) return false;
        int at = parts[0].length();
        for (int i = 1; i < parts.length - 1; i++) {
            int found = text.indexOf(parts[i], at);
            if (found < 0) return false;
            at = found + parts[i].length();
        }
        String last = parts[parts.length - 1];
        return text.length() - at >= last.length() && text.endsWith(last);
    }

    /** True when any blocklist pattern matches. */
    public static boolean blocked(List<String> blocklist, Item item) {
        for (String p : blocklist) if (matches(p, item)) return true;
        return false;
    }

    /**
     * Reads "pattern=tier" lines (tier: drake, wyvern, draconic or chaotic). A broken line is skipped and, when {@code bad} is
     * not null, added to it (the config logs them).
     */
    public static List<Rule> parseRules(List<String> lines, List<String> bad) {
        List<Rule> out = new ArrayList<>();
        for (String line : lines) {
            int eq = line.lastIndexOf('=');
            int t = eq <= 0 ? -1 : tierOf(line.substring(eq + 1));
            String pattern = eq <= 0 ? "" : line.substring(0, eq).trim();
            if (t < 0 || pattern.isEmpty()) {
                if (bad != null) bad.add(line);
                continue;
            }
            out.add(new Rule(pattern, t));
        }
        return List.copyOf(out);
    }

    /** The lowest tier that repairs the item: the first rule that matches, else {@code otherTier}. */
    public static int needTier(Tuning u, Item item) {
        for (Rule r : u.rules()) if (matches(r.pattern(), item)) return tier(r.tier());
        return tier(u.otherTier());
    }

    /** True when a station of {@code tier} takes the item (higher tiers take everything lower tiers do). */
    public static boolean accepts(Tuning u, int tier, Item item) {
        return tier(tier) >= needTier(u, item);
    }

    // ------------------------------------------------------------------ cost

    /**
     * The enchantment weight: each enchantment's level times its anvil cost (Draconic's and vanilla's "rarity": 1
     * common to 8 very rare). {@code levelsAndCosts} is level, cost, level, cost, ...
     */
    public static int enchantWeight(int... levelsAndCosts) {
        long w = 0;
        for (int i = 0; i + 1 < levelsAndCosts.length; i += 2) w += (long) Math.max(0, levelsAndCosts[i]) * Math.max(0, levelsAndCosts[i + 1]);
        return (int) Math.min(Integer.MAX_VALUE, w);
    }

    /** The most energy one point may cost (keeps the sums far from overflow). */
    public static final long MAX_POINT_COST = 1_000_000_000_000L;

    /**
     * Energy for the next point of durability of an item with {@code damage} of {@code maxDamage} missing: the base,
     * times (1 + missingScale x missing share), times (1 + enchantScale x weight), times (1 + wornStep x worn) when the
     * worn counter is on. At least 1.
     */
    public static long pointCost(Tuning u, int damage, int maxDamage, int enchantWeight, int worn) {
        double missing = maxDamage <= 0 ? 1 : Math.max(0, Math.min(1, damage / (double) maxDamage));
        double c = Math.max(0, u.opPerPoint()) * (1 + Math.max(0, u.missingScale()) * missing)
                * (1 + Math.max(0, u.enchantScale()) * Math.max(0, enchantWeight));
        if (u.worn()) c *= 1 + Math.max(0, u.wornStep()) * wornCount(u, worn);
        if (Double.isNaN(c)) return MAX_POINT_COST;
        return Math.max(1, Math.min(MAX_POINT_COST, Math.round(c)));
    }

    /**
     * #602: the price of a point at a tier: {@link #pointCost(Tuning, int, int, int, int)} times the tier's
     * {@code costPercent} / 100 (Drake 125). At least 1.
     */
    public static long pointCost(Tuning u, int tier, int damage, int maxDamage, int enchantWeight, int worn) {
        long base = pointCost(u, damage, maxDamage, enchantWeight, worn);
        int pct = costPercent(u, tier);
        if (pct == 100) return base;
        double c = base * (pct / 100.0);
        return Math.max(1, Math.min(MAX_POINT_COST, Math.round(c)));
    }

    /** #602: the base price of a point at a tier ({@code opPerPoint} times its costPercent), for tooltips and the screen. */
    public static long basePrice(Tuning u, int tier) {
        return Math.max(1, Math.round(Math.max(0, u.opPerPoint()) * (costPercent(u, tier) / 100.0)));
    }

    /** #602: a tier's price in percent of the normal price (at least 1). */
    public static int costPercent(Tuning u, int tier) {
        return Math.max(1, at(u.costPercent(), tier(tier), 100));
    }

    /** The worn count that counts: 0 with the counter off, else capped at wornMax. */
    public static int wornCount(Tuning u, int worn) {
        return u.worn() ? Math.max(0, Math.min(u.wornMax(), worn)) : 0;
    }

    /** Energy to repair all {@code damage} points (each point priced at the damage it is repaired from). */
    public static long fullCost(Tuning u, int damage, int maxDamage, int enchantWeight, int worn) {
        return fullCost(u, WYVERN, damage, maxDamage, enchantWeight, worn);
    }

    /** {@link #fullCost(Tuning, int, int, int, int)} at a tier's price (#602). */
    public static long fullCost(Tuning u, int tier, int damage, int maxDamage, int enchantWeight, int worn) {
        long sum = 0;
        for (int d = damage; d > 0; d--) {
            sum += pointCost(u, tier, d, maxDamage, enchantWeight, worn);
            if (sum >= Long.MAX_VALUE / 4) return Long.MAX_VALUE / 4;
        }
        return sum;
    }

    /** Points per repair step of a tier (at least 1). */
    public static int speed(Tuning u, int tier) {
        return Math.max(1, u.pointsPerTick()[tier(tier)]);
    }

    /** #602: ticks between two repair steps of a tier (at least 1; Drake 4). */
    public static int ticksPerPoint(Tuning u, int tier) {
        return Math.max(1, at(u.ticksPerPoint(), tier(tier), 1));
    }

    /** Points a second at full speed: {@code perStep} points every {@link #ticksPerPoint} ticks, 20 ticks a second. */
    public static double perSecond(Tuning u, int tier, int perStep) {
        return perStep * 20.0 / ticksPerPoint(u, tier);
    }

    /** The tier's top speed in points a second (Drake 5, Wyvern 20, Draconic 80, Chaotic 320). */
    public static double perSecond(Tuning u, int tier) {
        return perSecond(u, tier, speed(u, tier));
    }

    /**
     * #602: true when the station repairs on this tick: {@code wait} counts the ticks since its last step (0 on the
     * tick right after one), so it steps when {@code wait + 1 >= ticksPerPoint}.
     */
    public static boolean stepDue(Tuning u, int tier, int wait) {
        return wait + 1 >= ticksPerPoint(u, tier);
    }

    public static long buffer(Tuning u, int tier) {
        return Math.max(1, u.buffer()[tier(tier)]);
    }

    public static long input(Tuning u, int tier) {
        return Math.max(1, u.input()[tier(tier)]);
    }

    /** The result of one tick: points repaired and energy used. */
    public record Step(int points, long energy) {}

    /**
     * One tick: repairs up to the tier's speed, each point paid from {@code stored} at its own price, and stops at the
     * first point it can't pay. Never below damage 0.
     */
    public static Step step(Tuning u, int tier, int damage, int maxDamage, int enchantWeight, int worn, long stored) {
        int n = Math.min(speed(u, tier), Math.max(0, damage)), done = 0;
        long used = 0;
        for (int i = 0; i < n; i++) {
            long c = pointCost(u, tier, damage - i, maxDamage, enchantWeight, worn);
            if (stored - used < c) break;
            used += c;
            done++;
        }
        return new Step(done, used);
    }

    // ------------------------------------------------------------------ state

    /**
     * The state, in this order: empty, no durability, runs on energy, blocked, needs a higher tier, done, off, a point
     * costs more than the store holds, waiting for energy, repairing.
     */
    public static State state(Tuning u, int tier, Item item, int damage, boolean running, long nextCost, long stored, long capacity) {
        if (item == null) return State.EMPTY;
        State skip = skip(u, tier, item);
        if (skip != null) return skip;
        if (damage <= 0) return State.DONE;
        if (!running) return State.OFF;
        if (nextCost > capacity) return State.TOO_COSTLY;
        if (nextCost > stored) return State.NO_POWER;
        return State.REPAIRING;
    }

    /**
     * #497: the status line for {@link State#OFF}. With the master switch on ({@code masterOn}) only the Control stops the
     * station, so the line says what the Control panel says ("Waiting for redstone (needs a signal)"), from the saved
     * redstone code {@code rs}, as the Soul Spawner and Mob Grinder do; with it off, "Off (turned off in the server config)".
     */
    public static StatusLine offLine(boolean masterOn, int rs) {
        return masterOn ? RedstoneControl.STANDARD.stopLine(rs) : StatusLine.of(StatusState.STOPPED, "screen.draconicascension.repair_station.state.off");
    }

    /**
     * #488: true for the states the redstone control can stand in for (off, too costly, waiting for energy, repairing):
     * the item would be repaired if the station ran. The screen shows the Control's own line over these while the
     * control stops the station, so its status, the Control panel and the tab say the same.
     */
    public static boolean controlSays(State s) {
        return s == State.OFF || s == State.TOO_COSTLY || s == State.NO_POWER || s == State.REPAIRING;
    }

    /** Why the item is never repaired at this tier, or null when it can be. */
    public static State skip(Tuning u, int tier, Item item) {
        if (!item.durability()) return State.NO_DURABILITY;
        if (item.energy()) return State.ENERGY;
        if (blocked(u.blocklist(), item)) return State.BLOCKED;
        if (!accepts(u, tier, item)) return State.TOO_HARD;
        return null;
    }

    /** The redstone output: 15 while a fully repaired item waits, else 0. */
    public static int signal(State s) {
        return s == State.DONE ? 15 : 0;
    }

    /**
     * #436: the item in the input slot goes on to the output slot: it is finished ({@code DONE}) or will never be
     * repaired here (skipped, or a point costs more than the station can ever hold). Only while the station runs
     * ({@code OFF} keeps it), so redstone and the master switch stop the whole station.
     */
    public static boolean passes(State s) {
        return s == State.DONE || s == State.TOO_COSTLY || s.skipped();
    }
}

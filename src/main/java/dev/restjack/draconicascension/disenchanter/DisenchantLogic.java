package dev.restjack.draconicascension.disenchanter;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ui.StatusState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Disenchanter rules (#499), plain Java so {@code DisenchantLogicTest} can check them: which enchantments may be pulled
 * (curses, the server's allow and deny lists, levels over the normal max), which ones a pull takes ("All" or one
 * picked id), what a pull costs (energy or XP levels), what each tier does to the item, and the state the screen and
 * Jade read.
 * <p>
 * It only sees {@link Ench} records, never Minecraft classes: the block reads them from the item's enchantments
 * component, so datapack and other mods' enchantments work the same as vanilla's. Later steps build on this class:
 * the book splitter (#499 step 2) feeds it the stored enchantments of a book, and partial levels add a plan that takes
 * one level off instead of the whole enchantment.
 * <p>
 * Tier index: 0 Wyvern, 1 Draconic, 2 Chaotic.
 */
public final class DisenchantLogic {
    private DisenchantLogic() {}

    public static final String[] TIER_NAMES = {"wyvern", "draconic", "chaotic"};
    public static final int WYVERN = 0, DRACONIC = 1, CHAOTIC = 2, TIERS = 3;

    /** The target that pulls every enchantment it may. Any other target is one enchantment id. */
    public static final String ALL = "";

    // ------------------------------------------------------------------ what it pays with

    /**
     * What a pull costs, from the server config. Step 3 adds liquid XP from DA tanks here ({@code liquid_xp}): a pull
     * then takes the same XP as {@link #XP}, from a tank instead of a player.
     */
    public enum CostType {
        /** Energy (OP or FE) from the block's store. Automation works. */
        ENERGY,
        /** XP levels from the player who presses Pull. Automation waits (no one to pay). */
        XP;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** "energy" or "xp" (any case) to its type, or null. */
        public static CostType of(String id) {
            String s = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
            for (CostType c : values()) if (c.id().equals(s)) return c;
            return null;
        }
    }

    // ------------------------------------------------------------------ an enchantment on the item

    /**
     * One enchantment on the item.
     *
     * @param id        its registry id ("minecraft:sharpness", a datapack's or a mod's)
     * @param level     its level on the item
     * @param maxLevel  its normal max level (the registry's)
     * @param anvilCost its anvil cost (1 common to 8 very rare; a mod's own numbers as they are)
     * @param curse     true when it is in the curse tag
     * @param tags      its enchantment tags ("minecraft:curse"), no '#'
     */
    public record Ench(String id, int level, int maxLevel, int anvilCost, boolean curse, Set<String> tags) {
        public String namespace() {
            int i = id.indexOf(':');
            return i < 0 ? "minecraft" : id.substring(0, i);
        }

        /** True when its level is above the enchantment's normal max. */
        public boolean overMax() {
            return level > Math.max(1, maxLevel);
        }
    }

    /** Why an enchantment stays on the item (the lang key ending). */
    public enum Refusal {
        /** A curse, and the server keeps curses on. */
        CURSE,
        /** On the deny list, or not on a non-empty allow list. */
        DENIED,
        /** Its level is above the normal max, and the server keeps those on. */
        OVER_MAX;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    // ------------------------------------------------------------------ the numbers

    /**
     * Config numbers; {@link #DEFAULT} until the file is loaded.
     *
     * @param cost         what a pull costs
     * @param opPerPoint   energy for one cost point (a point: one level times the enchantment's anvil cost)
     * @param xpPerPoint   XP levels for one cost point (rounded up for the whole pull)
     * @param wyvernDamage the share of the item's max durability a Wyvern Disenchanter takes off for each pulled enchantment
     * @param curses       curses may be pulled
     * @param allow        when not empty, only these may be pulled (patterns, see {@link #matches})
     * @param deny         these are never pulled (wins over {@code allow})
     * @param overMax      levels above the normal max may be pulled
     * @param buffer       energy the block holds, per tier
     * @param input        most energy taken in per tick, per tier
     * @param ticksPerPull ticks between two pulls while Auto is on, per tier
     */
    public record Tuning(CostType cost, long opPerPoint, double xpPerPoint, double wyvernDamage, boolean curses,
                         List<String> allow, List<String> deny, boolean overMax, long[] buffer, long[] input, int[] ticksPerPull) {
        public static final Tuning DEFAULT = new Tuning(CostType.ENERGY, 20_000, 1.0, 0.1, false, List.of(), List.of(), false,
                new long[]{1_000_000, 4_000_000, 16_000_000}, new long[]{50_000, 200_000, 800_000}, new int[]{40, 20, 10});

        /** The same numbers with other filters (GameTests set them on one block, never in the config). */
        public Tuning withFilters(boolean curses, List<String> allow, List<String> deny, boolean overMax) {
            return new Tuning(cost, opPerPoint, xpPerPoint, wyvernDamage, curses, List.copyOf(allow), List.copyOf(deny), overMax,
                    buffer, input, ticksPerPull);
        }

        /** The same numbers paid another way. */
        public Tuning withCost(CostType c) {
            return new Tuning(c, opPerPoint, xpPerPoint, wyvernDamage, curses, allow, deny, overMax, buffer, input, ticksPerPull);
        }
    }

    static int tier(int tier) {
        return Math.max(0, Math.min(CHAOTIC, tier));
    }

    public static long buffer(Tuning u, int tier) {
        return Math.max(1, u.buffer()[tier(tier)]);
    }

    public static long input(Tuning u, int tier) {
        return Math.max(1, u.input()[tier(tier)]);
    }

    public static int ticksPerPull(Tuning u, int tier) {
        return Math.max(1, u.ticksPerPull()[tier(tier)]);
    }

    // ------------------------------------------------------------------ filters

    /**
     * True when {@code pattern} matches the enchantment. Patterns: {@code *} any; {@code #ns:tag} an enchantment tag;
     * {@code @modid} every enchantment of that mod or datapack namespace; else an id, where {@code *} stands for any
     * run of letters ({@code minecraft:*protection}). A pattern with no ':' means a minecraft id.
     */
    public static boolean matches(String pattern, Ench e) {
        String p = pattern == null ? "" : pattern.trim().toLowerCase(Locale.ROOT);
        if (p.isEmpty()) return false;
        if (p.equals("*")) return true;
        if (p.startsWith("#")) {
            String tag = p.substring(1);
            if (!tag.contains(":")) tag = "minecraft:" + tag;
            return e.tags().contains(tag);
        }
        if (p.startsWith("@")) return e.namespace().equals(p.substring(1));
        if (!p.contains(":")) p = "minecraft:" + p;
        return glob(p, e.id().toLowerCase(Locale.ROOT));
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

    static boolean any(List<String> patterns, Ench e) {
        for (String p : patterns) if (matches(p, e)) return true;
        return false;
    }

    /** Why this enchantment stays on the item, or null when it may be pulled. The deny list first, then curses, then the level. */
    public static Refusal refusal(Tuning u, Ench e) {
        if (any(u.deny(), e) || (!u.allow().isEmpty() && !any(u.allow(), e))) return Refusal.DENIED;
        if (e.curse() && !u.curses()) return Refusal.CURSE;
        if (e.overMax() && !u.overMax()) return Refusal.OVER_MAX;
        return null;
    }

    // ------------------------------------------------------------------ the plan

    /**
     * What one pull does: the enchantments it takes off (each onto its own book) and the ones it leaves, with why.
     * {@code targetMissing}: a single target was asked for and the item does not have it.
     */
    public record Plan(List<Ench> pulled, List<Ench> refused, boolean targetMissing) {
        public boolean any() {
            return !pulled.isEmpty();
        }

        /** Plain books it needs: one for each pulled enchantment. */
        public int books() {
            return pulled.size();
        }
    }

    /** The plan for the item's enchantments {@code on} and the target ({@link #ALL} or one id). */
    public static Plan plan(Tuning u, List<Ench> on, String target) {
        List<Ench> pulled = new ArrayList<>(), refused = new ArrayList<>();
        boolean all = target == null || target.isEmpty();
        boolean found = all;
        for (Ench e : on) {
            if (!all && !e.id().equals(target)) continue;
            found = true;
            if (refusal(u, e) == null) pulled.add(e);
            else refused.add(e);
        }
        return new Plan(List.copyOf(pulled), List.copyOf(refused), !found);
    }

    // ------------------------------------------------------------------ cost and tiers

    /** The cost of one pull: energy and XP levels (only the one {@link Tuning#cost} names is paid). */
    public record Cost(long op, int levels) {}

    /** Cost points: each pulled enchantment's level times its anvil cost (at least 1). */
    public static long points(List<Ench> pulled) {
        long p = 0;
        for (Ench e : pulled) p += (long) Math.max(1, e.level()) * Math.max(1, e.anvilCost());
        return p;
    }

    /** The most energy one pull may cost (keeps sums far from overflow). */
    public static final long MAX_COST = 1_000_000_000_000L;

    public static Cost cost(Tuning u, List<Ench> pulled) {
        long pts = points(pulled);
        double op = (double) Math.max(0, u.opPerPoint()) * pts;
        double xp = Math.max(0, u.xpPerPoint()) * pts;
        long o = pulled.isEmpty() ? 0 : Math.max(1, Math.min(MAX_COST, Math.round(op)));
        int l = pulled.isEmpty() ? 0 : (int) Math.min(10_000, Math.ceil(xp - 1e-9));
        return new Cost(o, Math.max(0, l));
    }

    /** True for the tier that wears the item down (Wyvern). */
    public static boolean damages(int tier) {
        return tier(tier) == WYVERN;
    }

    /** True for the tier that also sets the anvil's repair cost back to 0 (Chaotic). */
    public static boolean resetsRepairCost(int tier) {
        return tier(tier) == CHAOTIC;
    }

    /**
     * The item's damage after a Wyvern pull: {@code share} of the max durability for each pulled enchantment (rounded
     * up), but never broken: at most max - 1, so at least one point of durability is left. Items without durability
     * ({@code maxDamage} 0) are not touched.
     */
    public static int damageAfter(int damage, int maxDamage, int pulled, double share) {
        if (maxDamage <= 0 || pulled <= 0 || share <= 0) return damage;
        long add = (long) Math.ceil(maxDamage * Math.min(1.0, share) * pulled - 1e-9);
        long now = Math.min(maxDamage - 1L, (long) Math.max(0, damage) + add);
        return (int) Math.max(damage, now);
    }

    // ------------------------------------------------------------------ state (lang key endings, synced as their index)

    public enum State {
        /** Nothing in the item slot. */
        EMPTY,
        /** The item has no enchantments. */
        NOTHING,
        /** It has some, but the server keeps every one on (curses, the lists, over the max). */
        REFUSED,
        /** One enchantment is picked and the item does not have it. */
        NOT_ON_ITEM,
        /** The redstone control or the master switch says stop ({@link #offLine} picks the words). */
        OFF,
        /** Not enough plain books in the book slot. */
        NO_BOOKS,
        /** Not enough free book output slots. */
        OUTPUT_FULL,
        /** A pull costs more energy than the block can hold. */
        TOO_COSTLY,
        /** Waiting for energy. */
        NO_POWER,
        /** XP cost and Auto on: no player to pay, so it waits (press Pull). */
        NEEDS_PLAYER,
        /** Ready: press Pull. */
        READY,
        /** Auto is on and it pulls by itself. */
        PULLING;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The item will never be pulled from as things stand: Auto passes it on to the output. */
        public boolean skipped() {
            return this == NOTHING || this == REFUSED || this == NOT_ON_ITEM;
        }

        public static State of(int index) {
            State[] all = values();
            return index < 0 || index >= all.length ? EMPTY : all[index];
        }
    }

    /**
     * The state, in this order: empty, the item's own reasons (no enchantments, all refused, the picked one missing),
     * off, books, output space, then the cost (XP needs nothing from the block), then ready (or pulling with Auto).
     *
     * @param plan      the plan for the item now in the slot (null: the slot is empty)
     * @param books     plain books in the book slot
     * @param freeOut   free book output slots
     * @param stored    energy stored
     * @param capacity  energy the block holds at most
     */
    public static State state(Tuning u, Plan plan, boolean hasEnchantments, boolean running, int books, int freeOut,
                              long stored, long capacity, boolean auto) {
        if (plan == null) return State.EMPTY;
        if (!hasEnchantments) return State.NOTHING;
        if (plan.targetMissing()) return State.NOT_ON_ITEM;
        if (!plan.any()) return State.REFUSED;
        if (!running) return State.OFF;
        if (books < plan.books()) return State.NO_BOOKS;
        if (freeOut < plan.books()) return State.OUTPUT_FULL;
        if (u.cost() == CostType.ENERGY) {
            long op = cost(u, plan.pulled()).op();
            if (op > capacity) return State.TOO_COSTLY;
            if (op > stored) return State.NO_POWER;
        } else if (auto) {
            return State.NEEDS_PLAYER;
        }
        return auto ? State.PULLING : State.READY;
    }

    /**
     * The status line for {@link State#OFF}: with the master switch on only the Control stops it, so the line says what
     * the Control panel says (as the Repair Station, #497); with it off, "Off (turned off in the server config)".
     */
    public static StatusLine offLine(boolean masterOn, int rs) {
        return masterOn ? RedstoneControl.STANDARD.stopLine(rs) : StatusLine.of(StatusState.STOPPED, "screen.draconicascension.disenchanter.state.off");
    }

    /**
     * True for the states the redstone control stands in for (the item would be pulled from if the block ran): the
     * screen shows the Control's own line over these while the Control stops it.
     */
    public static boolean controlSays(State s) {
        return s == State.OFF || s == State.NO_BOOKS || s == State.OUTPUT_FULL || s == State.TOO_COSTLY || s == State.NO_POWER
                || s == State.NEEDS_PLAYER || s == State.READY || s == State.PULLING;
    }

    /** The status colour of a state. */
    public static StatusState colour(State s) {
        return switch (s) {
            case READY, PULLING -> StatusState.WORKING;
            case EMPTY, NO_BOOKS, OUTPUT_FULL, NO_POWER, NEEDS_PLAYER -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }
}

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
 * component (an enchanted book's stored enchantments), so datapack and other mods' enchantments work the same as
 * vanilla's.
 * <p>
 * Step 2 adds the {@link Mode}s: Pull takes the whole enchantment onto a book (on an enchanted book: the book splitter,
 * one book per enchantment), Split level takes one level onto a level I book and leaves the rest, Drop level takes one
 * level off and gives XP back instead of a book. One {@link Plan} covers all three, so the filters and tier rules are the
 * same for each.
 * <p>
 * Tier index (#602, the DA scale, MIGRATIONS.md way 2): 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic. The tier is only in
 * the block id, never saved as a number, so old Wyvern / Draconic / Chaotic Disenchanters keep their tier. The Drake one
 * takes one enchantment a press ({@link Tuning#pullAll} false: no "All"), has no Split level ({@link Tuning#splitLevel}
 * false) and wears the item twice as much as Wyvern ({@link Tuning#drakeDamage}).
 */
public final class DisenchantLogic {
    private DisenchantLogic() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3, TIERS = 4;

    /** The target that pulls every enchantment it may. Any other target is one enchantment id. */
    public static final String ALL = "";

    /** #541: the longest target id a player or computer may set (the same cap as the computer path). */
    public static final int TARGET_MAX = 128;

    /**
     * #541: a target as sent by a player or a computer, cleaned: trimmed and lower case; null or blank is {@link #ALL}.
     * Null when it is too long or not shaped like an id ({@code namespace:path}).
     */
    public static String cleanTarget(String id) {
        if (id == null) return ALL;
        if (id.length() > TARGET_MAX * 4) return null; // don't even trim a huge string
        String t = id.trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty()) return ALL;
        if (t.length() > TARGET_MAX || !t.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) return null;
        return t;
    }

    // ------------------------------------------------------------------ modes (#499 step 2)

    /**
     * What a press does to each picked enchantment (saved as its index, so keep the order; new ones go at the end).
     * On an enchanted book Pull is the book splitter: each stored enchantment onto its own book.
     */
    public enum Mode {
        /** The whole enchantment onto its own book. */
        PULL,
        /** One level onto a level I book; the item keeps the rest (Sharpness V: IV on the item, a Sharpness I book). */
        SPLIT,
        /** One level off, no book; XP back instead (to the player who pressed, else as orbs at the block). */
        DROP;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Mode of(int index) {
            Mode[] all = values();
            return index < 0 || index >= all.length ? PULL : all[index];
        }
    }

    // ------------------------------------------------------------------ what it pays with

    /**
     * What a pull costs, from the server config. Step 3: {@code liquid_xp}, the XP of {@link #XP}'s levels as points
     * ({@link #liquidPoints}) from the block's own XP tank or a Rift Tank next to it, so automation works.
     */
    public enum CostType {
        /** Energy (OP or FE) from the block's store. Automation works. */
        ENERGY,
        /** XP levels from the player who presses Pull. Automation waits (no one to pay). */
        XP,
        /** Liquid XP (#499 step 3): points from the block's XP tank, then from Rift Tanks next to it. Automation works. */
        LIQUID_XP;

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
        OVER_MAX,
        /** Split level on a level I enchantment: there is no level to split off (Pull takes it whole). */
        MIN_LEVEL,
        /** The block's own filter keeps it (#499 step 3: "skip curses" or the keep list). */
        KEPT;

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
     * @param split        Split level may be used (#499 step 2)
     * @param drop         Drop level may be used
     * @param books        enchanted books may go in (the book splitter, and Split or Drop on a book)
     * @param dropXp       XP points back for one point of a dropped level (that level times the anvil cost)
     * @param xpTank       XP points the block's own liquid XP tank holds (#499 step 3)
     * @param drakeDamage  #602: the share of the item's max durability a Drake Disenchanter wears off for each pulled enchantment
     * @param pullAll      #602, per tier: may it take every enchantment in one press ("All")? Off: one enchantment a press
     * @param splitLevel   #602, per tier: may it use Split level? Off turns it off for that tier only ({@code split} stays the server switch)
     */
    public record Tuning(CostType cost, long opPerPoint, double xpPerPoint, double wyvernDamage, boolean curses,
                         List<String> allow, List<String> deny, boolean overMax, long[] buffer, long[] input, int[] ticksPerPull,
                         boolean split, boolean drop, boolean books, double dropXp, long xpTank, double drakeDamage,
                         boolean[] pullAll, boolean[] splitLevel) {
        public static final Tuning DEFAULT = new Tuning(CostType.ENERGY, 20_000, 1.0, 0.1, false, List.of(), List.of(), false,
                new long[]{250_000, 1_000_000, 4_000_000, 16_000_000}, new long[]{12_500, 50_000, 200_000, 800_000}, new int[]{80, 40, 20, 10},
                true, true, true, 5.0, 30_000, 0.2, new boolean[]{false, true, true, true}, new boolean[]{false, true, true, true});

        /** Without the #602 keys: no Drake wear, every tier pulls All and may Split. */
        public Tuning(CostType cost, long opPerPoint, double xpPerPoint, double wyvernDamage, boolean curses,
                      List<String> allow, List<String> deny, boolean overMax, long[] buffer, long[] input, int[] ticksPerPull,
                      boolean split, boolean drop, boolean books, double dropXp, long xpTank) {
            this(cost, opPerPoint, xpPerPoint, wyvernDamage, curses, allow, deny, overMax, buffer, input, ticksPerPull, split, drop,
                    books, dropXp, xpTank, 0.0, allTrue(buffer.length), allTrue(buffer.length));
        }

        private static boolean[] allTrue(int n) {
            boolean[] a = new boolean[Math.max(n, TIERS)];
            java.util.Arrays.fill(a, true);
            return a;
        }

        /** The same numbers before step 3 (no XP tank size given): the default tank. */
        public Tuning(CostType cost, long opPerPoint, double xpPerPoint, double wyvernDamage, boolean curses,
                      List<String> allow, List<String> deny, boolean overMax, long[] buffer, long[] input, int[] ticksPerPull,
                      boolean split, boolean drop, boolean books, double dropXp) {
            this(cost, opPerPoint, xpPerPoint, wyvernDamage, curses, allow, deny, overMax, buffer, input, ticksPerPull, split, drop,
                    books, dropXp, 30_000);
        }

        /** The same numbers with other filters (GameTests set them on one block, never in the config). */
        public Tuning withFilters(boolean curses, List<String> allow, List<String> deny, boolean overMax) {
            return new Tuning(cost, opPerPoint, xpPerPoint, wyvernDamage, curses, List.copyOf(allow), List.copyOf(deny), overMax,
                    buffer, input, ticksPerPull, split, drop, books, dropXp, xpTank, drakeDamage, pullAll, splitLevel);
        }

        /** The same numbers paid another way. */
        public Tuning withCost(CostType c) {
            return new Tuning(c, opPerPoint, xpPerPoint, wyvernDamage, curses, allow, deny, overMax, buffer, input, ticksPerPull,
                    split, drop, books, dropXp, xpTank, drakeDamage, pullAll, splitLevel);
        }

        /** The same numbers with other mode switches (GameTests, on one block). */
        public Tuning withModes(boolean split, boolean drop, boolean books) {
            return new Tuning(cost, opPerPoint, xpPerPoint, wyvernDamage, curses, allow, deny, overMax, buffer, input, ticksPerPull,
                    split, drop, books, dropXp, xpTank, drakeDamage, pullAll, splitLevel);
        }

        /** The same numbers with another XP tank size (GameTests, on one block). */
        public Tuning withXpTank(long points) {
            return new Tuning(cost, opPerPoint, xpPerPoint, wyvernDamage, curses, allow, deny, overMax, buffer, input, ticksPerPull,
                    split, drop, books, dropXp, points, drakeDamage, pullAll, splitLevel);
        }

        /** True when the server lets this mode run (on a book: also the book switch). */
        public boolean allows(Mode m, boolean book) {
            if (book && !books) return false;
            return switch (m) {
                case PULL -> true;
                case SPLIT -> split;
                case DROP -> drop;
            };
        }

        /** #602: {@link #allows(Mode, boolean)} on a tier: also that tier's own Split level switch. */
        public boolean allows(Mode m, boolean book, int tier) {
            return allows(m, book) && (m != Mode.SPLIT || splitsAt(this, tier));
        }

        /** The same numbers with other #602 tier keys (GameTests, on one block). */
        public Tuning withTierKeys(double drakeDamage, boolean[] pullAll, boolean[] splitLevel) {
            return new Tuning(cost, opPerPoint, xpPerPoint, wyvernDamage, curses, allow, deny, overMax, buffer, input, ticksPerPull,
                    split, drop, books, dropXp, xpTank, drakeDamage, pullAll.clone(), splitLevel.clone());
        }
    }

    static int tier(int tier) {
        return Math.max(0, Math.min(CHAOTIC, tier));
    }

    private static long at(long[] a, int tier) {
        return a[Math.min(tier(tier), a.length - 1)];
    }

    public static long buffer(Tuning u, int tier) {
        return Math.max(1, at(u.buffer(), tier));
    }

    public static long input(Tuning u, int tier) {
        return Math.max(1, at(u.input(), tier));
    }

    public static int ticksPerPull(Tuning u, int tier) {
        int[] a = u.ticksPerPull();
        return Math.max(1, a[Math.min(tier(tier), a.length - 1)]);
    }

    /** #602: may this tier take every enchantment in one press ("All")? Drake: no, one a press. True when not set. */
    public static boolean pullsAll(Tuning u, int tier) {
        boolean[] a = u.pullAll();
        int t = tier(tier);
        return a == null || t >= a.length || a[t];
    }

    /** #602: may this tier use Split level (the server's {@code splitLevels} switch aside)? Drake: no. True when not set. */
    public static boolean splitsAt(Tuning u, int tier) {
        boolean[] a = u.splitLevel();
        int t = tier(tier);
        return a == null || t >= a.length || a[t];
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

    /** {@link #refusal(Tuning, Ench)}, then the mode's own reason: Split level needs a level above I. */
    public static Refusal refusal(Tuning u, Ench e, Mode m) {
        return refusal(u, e, m, Filter.NONE);
    }

    /**
     * The server's rules first ({@link #refusal(Tuning, Ench)}), then the block's own filter ({@link Refusal#KEPT}), then
     * the mode's own reason (Split level needs a level above I).
     */
    public static Refusal refusal(Tuning u, Ench e, Mode m, Filter f) {
        Refusal r = refusal(u, e);
        if (r == null && f != null && f.keeps(e)) r = Refusal.KEPT;
        if (r == null && m == Mode.SPLIT && e.level() <= 1) return Refusal.MIN_LEVEL;
        return r;
    }

    // ------------------------------------------------------------------ the block's own filter (#499 step 3)

    /**
     * The filter the owner sets on one block, after the server's rules: {@code skipCurses} keeps every curse on the item,
     * {@code keep} lists enchantments it never pulls, splits or drops (ids or the server list's patterns, see
     * {@link #matches}; "minecraft:mending"). Saved on the block as {@link #encode()} text.
     */
    public record Filter(boolean skipCurses, List<String> keep) {
        public static final Filter NONE = new Filter(false, List.of());
        /** Most entries on the keep list (a computer can't fill the save). */
        public static final int MAX_KEEP = 32;

        public Filter {
            List<String> clean = new ArrayList<>();
            for (String k : keep == null ? List.<String>of() : keep) {
                String t = k == null ? "" : k.trim().toLowerCase(Locale.ROOT);
                if (!t.isEmpty() && !t.contains(";") && t.length() <= 128 && !clean.contains(t) && clean.size() < MAX_KEEP) clean.add(t);
            }
            keep = List.copyOf(clean);
        }

        /** True when this filter keeps {@code e} on the item. */
        public boolean keeps(Ench e) {
            return skipCurses && e.curse() || any(keep, e);
        }

        public boolean empty() {
            return !skipCurses && keep.isEmpty();
        }

        /** True when {@code id} is on the keep list as written (the screen's Keep switch). */
        public boolean listed(String id) {
            return id != null && keep.contains(id.trim().toLowerCase(Locale.ROOT));
        }

        /** The same filter with {@code id} put on the keep list, or taken off it when it is there. */
        public Filter toggled(String id) {
            if (id == null || id.isBlank()) return this;
            List<String> k = new ArrayList<>(keep);
            String t = id.trim().toLowerCase(Locale.ROOT);
            if (!k.remove(t)) k.add(t);
            return new Filter(skipCurses, k);
        }

        public Filter withSkipCurses(boolean on) {
            return new Filter(on, keep);
        }

        /** "c;minecraft:mending;..." ("c" or "-" first for skip curses); "" for no filter, so old blocks load as none. */
        public String encode() {
            if (empty()) return "";
            StringBuilder b = new StringBuilder(skipCurses ? "c" : "-");
            for (String k : keep) b.append(';').append(k);
            return b.toString();
        }

        public static Filter decode(String text) {
            if (text == null || text.isEmpty()) return NONE;
            String[] parts = text.split(";");
            List<String> keep = new ArrayList<>();
            for (int i = 1; i < parts.length; i++) keep.add(parts[i]);
            return new Filter(parts[0].equals("c"), keep);
        }
    }

    // ------------------------------------------------------------------ the plan

    /**
     * What one press does: the enchantments it works on ({@code pulled}, at their level now) and the ones it leaves,
     * with why. {@code targetMissing}: a single target was asked for and the item does not have it. {@code book}: the
     * input is an enchanted book. {@code single}: Pull on a book that holds one enchantment only (nothing to split).
     */
    public record Plan(Mode mode, boolean book, List<Ench> pulled, List<Ench> refused, boolean targetMissing, boolean single) {
        public boolean any() {
            return !pulled.isEmpty();
        }

        /** Plain books it needs (and book outputs): one for each enchantment, none for Drop level. */
        public int books() {
            return mode == Mode.DROP ? 0 : pulled.size();
        }

        /** The level that goes onto the book (or is dropped): all of it for Pull, one for Split and Drop. */
        public int taken(Ench e) {
            return mode == Mode.PULL ? e.level() : 1;
        }

        /** The level left on the item: none for Pull, one less for Split and Drop. */
        public int left(Ench e) {
            return mode == Mode.PULL ? 0 : Math.max(0, e.level() - 1);
        }

        /** The enchantments as they come off: at the level {@link #taken} (the cost reads these). */
        public List<Ench> takenOff() {
            List<Ench> out = new ArrayList<>();
            for (Ench e : pulled) out.add(new Ench(e.id(), taken(e), e.maxLevel(), e.anvilCost(), e.curse(), e.tags()));
            return out;
        }
    }

    /** The plan for the item's enchantments {@code on} and the target ({@link #ALL} or one id): Pull on an item. */
    public static Plan plan(Tuning u, List<Ench> on, String target) {
        return plan(u, on, target, Mode.PULL, false);
    }

    /** The plan for {@code mode}; {@code book}: {@code on} are a book's stored enchantments. */
    public static Plan plan(Tuning u, List<Ench> on, String target, Mode mode, boolean book) {
        return plan(u, on, target, mode, book, Filter.NONE);
    }

    /**
     * #602: the plan on a tier. A tier that may not pull All ({@link #pullsAll}; Drake) takes one enchantment a press: with
     * the target "All" that is the first one it may take (in the item's order); the others wait for the next press.
     */
    public static Plan plan(Tuning u, int tier, List<Ench> on, String target, Mode mode, boolean book, Filter f) {
        Plan p = plan(u, on, target, mode, book, f);
        if (pullsAll(u, tier) || p.pulled().size() <= 1) return p;
        return new Plan(p.mode(), p.book(), List.of(p.pulled().get(0)), p.refused(), p.targetMissing(), p.single());
    }

    /** The plan with the block's own filter {@code f} (after the server's rules). */
    public static Plan plan(Tuning u, List<Ench> on, String target, Mode mode, boolean book, Filter f) {
        if (book && mode == Mode.PULL && on.size() == 1) return new Plan(mode, true, List.of(), List.of(), false, true);
        List<Ench> pulled = new ArrayList<>(), refused = new ArrayList<>();
        boolean all = target == null || target.isEmpty();
        boolean found = all;
        for (Ench e : on) {
            if (!all && !e.id().equals(target)) continue;
            found = true;
            if (refusal(u, e, mode, f) == null) pulled.add(e);
            else refused.add(e);
        }
        return new Plan(mode, book, List.copyOf(pulled), List.copyOf(refused), !found, false);
    }

    /** True when nothing is pulled only because every picked one is at level I (Split level): the screen says "use Pull". */
    public static boolean onlyLevelOne(Tuning u, Plan p) {
        if (p.any() || p.refused().isEmpty() || p.mode() != Mode.SPLIT) return false;
        for (Ench e : p.refused()) if (refusal(u, e, Mode.SPLIT) != Refusal.MIN_LEVEL) return false;
        return true;
    }

    // ------------------------------------------------------------------ cost and tiers

    /** The cost of one pull: energy and XP levels (only the one {@link Tuning#cost} names is paid). */
    public record Cost(long op, int levels) {
        /** Liquid XP: the points of these levels ({@link #liquidPoints}). */
        public long points() {
            return liquidPoints(levels);
        }
    }

    /**
     * Liquid XP for a pull that costs {@code levels} levels: the points those levels hold counted from level 0
     * (vanilla's table: 1 level 7 points, 5 levels 55, 30 levels 1,395), 20 mB a point. A tank has no level of its own,
     * so the same pull always takes the same XP.
     */
    public static long liquidPoints(int levels) {
        return levels <= 0 ? 0 : dev.restjack.draconicascension.ui.XpMath.totalXp(levels);
    }

    /** Cost points: each pulled enchantment's level times its anvil cost (at least 1). */
    public static long points(List<Ench> pulled) {
        long p = 0;
        for (Ench e : pulled) p += (long) Math.max(1, e.level()) * Math.max(1, e.anvilCost());
        return p;
    }

    /** The most energy one pull may cost (keeps sums far from overflow). */
    public static final long MAX_COST = 1_000_000_000_000L;

    /** The cost of one press: the levels it takes off (Split: one level each); Drop level costs nothing (it gives XP back). */
    public static Cost cost(Tuning u, Plan p) {
        return p.mode() == Mode.DROP ? new Cost(0, 0) : cost(u, p.takenOff());
    }

    /**
     * XP points a Drop level gives back: {@code dropXp} for each point of the dropped levels (each dropped level times
     * its anvil cost: Sharpness V to IV is 5 points, 25 XP by default). 0 for the other modes.
     */
    public static int xpBack(Tuning u, Plan p) {
        if (p.mode() != Mode.DROP || !p.any()) return 0;
        double xp = Math.max(0, u.dropXp()) * points(p.pulled());
        return (int) Math.min(1_000_000, Math.round(xp));
    }

    public static Cost cost(Tuning u, List<Ench> pulled) {
        long pts = points(pulled);
        double op = (double) Math.max(0, u.opPerPoint()) * pts;
        double xp = Math.max(0, u.xpPerPoint()) * pts;
        long o = pulled.isEmpty() ? 0 : Math.max(1, Math.min(MAX_COST, Math.round(op)));
        int l = pulled.isEmpty() ? 0 : (int) Math.min(10_000, Math.ceil(xp - 1e-9));
        return new Cost(o, Math.max(0, l));
    }

    /** True for the tiers that wear the item down (Drake, #602, and Wyvern). */
    public static boolean damages(int tier) {
        return tier(tier) == DRAKE || tier(tier) == WYVERN;
    }

    /** #602: the share of the max durability this tier wears off for each pulled enchantment: Drake {@code drakeDamage}, Wyvern {@code wyvernDamage}, else 0. */
    public static double wear(Tuning u, int tier) {
        return switch (tier(tier)) {
            case DRAKE -> u.drakeDamage();
            case WYVERN -> u.wyvernDamage();
            default -> 0.0;
        };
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
        PULLING,
        /** The picked mode (or books in the input) is turned off in the server config (#499 step 2). */
        MODE_OFF,
        /** Pull on a book that holds one enchantment only: nothing to split. */
        SINGLE,
        /** Split level, and each picked enchantment is at level I: nothing to split off (use Pull). */
        MIN_LEVEL,
        /** Liquid XP cost (#499 step 3): not enough XP in the block's tank and the Rift Tanks next to it. */
        NO_LIQUID,
        /** #602: the picked mode is one this tier does not have (Split level on the Drake one). */
        TIER_MODE_OFF;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The item will never be pulled from as things stand: Auto passes it on to the output. */
        public boolean skipped() {
            return this == NOTHING || this == REFUSED || this == NOT_ON_ITEM || this == MODE_OFF || this == SINGLE || this == MIN_LEVEL
                    || this == TIER_MODE_OFF;
        }

        public static State of(int index) {
            State[] all = values();
            return index < 0 || index >= all.length ? EMPTY : all[index];
        }
    }

    /**
     * The state, in this order: empty, the item's own reasons (no enchantments, the mode turned off, a one-enchantment
     * book, the picked one missing, all refused), off, books, output space, then the cost (XP needs nothing from the
     * block; Drop level costs nothing, so Auto runs it with an XP cost too), then ready (or pulling with Auto).
     *
     * @param plan      the plan for the item now in the slot (null: the slot is empty)
     * @param books     plain books in the book slot
     * @param freeOut   free book output slots
     * @param stored    energy stored
     * @param capacity  energy the block holds at most
     */
    public static State state(Tuning u, Plan plan, boolean hasEnchantments, boolean running, int books, int freeOut,
                              long stored, long capacity, boolean auto) {
        return state(u, plan, hasEnchantments, running, books, freeOut, stored, capacity, auto, Long.MAX_VALUE);
    }

    /** {@code liquid}: XP points the block can reach for a liquid XP cost (its tank and the Rift Tanks next to it). */
    public static State state(Tuning u, Plan plan, boolean hasEnchantments, boolean running, int books, int freeOut,
                              long stored, long capacity, boolean auto, long liquid) {
        return state(u, -1, plan, hasEnchantments, running, books, freeOut, stored, capacity, auto, liquid);
    }

    /** #602: the state on a tier ({@code tier} -1: no tier rules): a mode the tier lacks is {@link State#TIER_MODE_OFF}. */
    public static State state(Tuning u, int tier, Plan plan, boolean hasEnchantments, boolean running, int books, int freeOut,
                              long stored, long capacity, boolean auto, long liquid) {
        if (plan == null) return State.EMPTY;
        if (!hasEnchantments) return State.NOTHING;
        if (!u.allows(plan.mode(), plan.book())) return State.MODE_OFF;
        if (tier >= 0 && !u.allows(plan.mode(), plan.book(), tier)) return State.TIER_MODE_OFF;
        if (plan.single()) return State.SINGLE;
        if (plan.targetMissing()) return State.NOT_ON_ITEM;
        if (!plan.any()) return onlyLevelOne(u, plan) ? State.MIN_LEVEL : State.REFUSED;
        if (!running) return State.OFF;
        if (books < plan.books()) return State.NO_BOOKS;
        if (freeOut < plan.books()) return State.OUTPUT_FULL;
        Cost c = cost(u, plan);
        if (u.cost() == CostType.ENERGY) {
            if (c.op() > capacity) return State.TOO_COSTLY;
            if (c.op() > stored) return State.NO_POWER;
        } else if (u.cost() == CostType.LIQUID_XP) {
            if (c.points() > liquid) return State.NO_LIQUID;
        } else if (auto && c.levels() > 0) {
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
                || s == State.NEEDS_PLAYER || s == State.READY || s == State.PULLING || s == State.NO_LIQUID;
    }

    /** The status colour of a state. */
    public static StatusState colour(State s) {
        return switch (s) {
            case READY, PULLING -> StatusState.WORKING;
            case EMPTY, NO_BOOKS, OUTPUT_FULL, NO_POWER, NEEDS_PLAYER, NO_LIQUID -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }
}

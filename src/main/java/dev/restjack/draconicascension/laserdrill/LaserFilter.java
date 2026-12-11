package dev.restjack.draconicascension.laserdrill;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * The Laser Drill's Filter module rules (#375 part 4), plain Java (no Minecraft classes) so unit tests and the screen's
 * layout use the same code as the server.
 * <p>
 * A filter has boxes: 9 on a Drake drill, 15 Wyvern, 21 Draconic, 27 Chaotic ({@link #slots}). Each box holds one item
 * or one of that item's tags, and an action: {@link #KEEP} (never into the linked container: on to the Ender
 * Collection, the inventory or the feet), {@link #VOID} (gone) or {@link #CHEST} (the usual way: into the linked
 * container when there is one). One more action covers everything no box names ({@link Filter#other}). The first box
 * (lowest number) that names a drop decides for it. The preset adds Void boxes for the usual stone junk.
 */
public final class LaserFilter {
    private LaserFilter() {}

    /** Actions, as saved. */
    public static final int KEEP = 0, VOID = 1, CHEST = 2, ACTIONS = 3;
    public static final String[] ACTION_NAMES = {"keep", "void", "chest"};
    /** Boxes by drill tier, Drake to Chaotic. */
    public static final int[] SLOTS = {9, 15, 21, 27};
    /** The most boxes any drill has. */
    public static final int MAX_SLOTS = 27;
    /** The longest saved item or tag id. */
    public static final int MAX_ID = 256;
    /** The preset's items: what the drill drops from the usual junk stone (without Silk Touch). */
    public static final List<String> PRESET = List.of("minecraft:cobblestone", "minecraft:cobbled_deepslate", "minecraft:dirt", "minecraft:gravel",
            "minecraft:netherrack", "minecraft:tuff");

    /** Boxes a drill of this tier has (0 Drake to 3 Chaotic; out of range is clamped). */
    public static int slots(int tier) {
        return SLOTS[Math.max(0, Math.min(SLOTS.length - 1, tier))];
    }

    /** A valid action, or {@code fallback}. */
    static int action(int a, int fallback) {
        return a >= 0 && a < ACTIONS ? a : fallback;
    }

    /** The next action one way round ({@code dir} 1 or -1). */
    public static int nextAction(int action, int dir) {
        return Math.floorMod(action + dir, ACTIONS);
    }

    /**
     * A new box's action: Void, or Keep when everything else is already voided (a box that does what everything else
     * does would do nothing).
     */
    public static int newAction(int other) {
        return other == VOID ? KEEP : VOID;
    }

    /**
     * One box.
     *
     * @param slot   0 to {@link #MAX_SLOTS} - 1
     * @param item   the item id ({@code minecraft:cobblestone}); always set, also for a tag box (its icon)
     * @param tag    a tag of the item ({@code c:cobblestones}, no {@code #}), or "" to match the item itself
     * @param action {@link #KEEP}, {@link #VOID} or {@link #CHEST}
     */
    public record Rule(int slot, String item, String tag, int action) {
        public Rule {
            item = item == null ? "" : item;
            tag = tag == null ? "" : tag;
        }

        public boolean isTag() {
            return !tag.isEmpty();
        }

        /** As the shared filter writes it: the item id, or {@code #} and the tag. */
        public String entry() {
            return isTag() ? "#" + tag : item;
        }

        Rule withAction(int a) {
            return new Rule(slot, item, tag, LaserFilter.action(a, action));
        }

        Rule withTag(String t) {
            return new Rule(slot, item, t, action);
        }
    }

    /**
     * A drill's filter.
     *
     * @param on    the wheel's Filter slice (on by default)
     * @param other what happens to drops no box names ({@link #CHEST} by default: as without a filter)
     * @param rules the filled boxes, by slot, at most one per slot
     */
    public record Filter(boolean on, int other, List<Rule> rules) {
        public static final Filter DEFAULT = new Filter(true, CHEST, List.of());

        /** Valid slots and ids only, one rule a slot, sorted; a bad action reads as Void. */
        public Filter clamped() {
            List<Rule> out = new ArrayList<>();
            boolean[] taken = new boolean[MAX_SLOTS];
            for (Rule r : rules) {
                if (r == null || r.slot() < 0 || r.slot() >= MAX_SLOTS || taken[r.slot()] || r.item().isEmpty() || r.item().length() > MAX_ID
                        || r.tag().length() > MAX_ID) continue;
                taken[r.slot()] = true;
                out.add(new Rule(r.slot(), r.item(), r.tag(), action(r.action(), VOID)));
            }
            out.sort(Comparator.comparingInt(Rule::slot));
            return new Filter(on, action(other, CHEST), List.copyOf(out));
        }

        /** The rule in {@code slot}, or null. */
        public Rule rule(int slot) {
            for (Rule r : rules) if (r.slot() == slot) return r;
            return null;
        }

        /** Rules in the boxes a drill of {@code slots} boxes has. */
        public int count(int slots) {
            int n = 0;
            for (Rule r : rules) if (r.slot() < slots) n++;
            return n;
        }

        public Filter withOn(boolean v) {
            return new Filter(v, other, rules);
        }

        public Filter withOther(int a) {
            return new Filter(on, action(a, other), rules);
        }

        /** {@code rule} put in its slot (replacing what was there). */
        public Filter with(Rule rule) {
            List<Rule> out = new ArrayList<>();
            for (Rule r : rules) if (r.slot() != rule.slot()) out.add(r);
            out.add(rule);
            return new Filter(on, other, out).clamped();
        }

        /** The box at {@code slot} emptied. */
        public Filter without(int slot) {
            List<Rule> out = new ArrayList<>();
            for (Rule r : rules) if (r.slot() != slot) out.add(r);
            return new Filter(on, other, List.copyOf(out));
        }

        /** Every box emptied. */
        public Filter cleared() {
            return new Filter(on, other, List.of());
        }
    }

    // ------------------------------------------------------------------ editing

    /**
     * Sets box {@code slot} (of {@code slots}) to {@code item}: a new box takes {@link #newAction}, a box that held
     * something keeps its action (the tag goes: the box now names the item). Null when the slot is not there.
     */
    public static Filter set(Filter f, int slots, int slot, String item) {
        if (slot < 0 || slot >= slots || item == null || item.isEmpty() || item.length() > MAX_ID) return null;
        Rule old = f.rule(slot);
        return f.with(new Rule(slot, item, "", old == null ? newAction(f.other()) : old.action()));
    }

    /** The first empty box of {@code slots}, or -1 when all are full (JEI's shift-click and the preset). */
    public static int firstFree(Filter f, int slots) {
        for (int i = 0; i < slots; i++) if (f.rule(i) == null) return i;
        return -1;
    }

    /** Is {@code item} named by a plain item box already (a tag box doesn't count)? */
    static boolean listed(Filter f, String item) {
        for (Rule r : f.rules()) if (!r.isTag() && r.item().equals(item)) return true;
        return false;
    }

    /**
     * The preset: a Void box for each {@link #PRESET} item not listed yet, in the first empty boxes. Boxes already
     * filled stay as they are; what doesn't fit is left out.
     */
    public static Filter preset(Filter f, int slots) {
        for (String item : PRESET) {
            if (listed(f, item)) continue;
            int free = firstFree(f, slots);
            if (free < 0) break;
            f = f.with(new Rule(free, item, "", VOID));
        }
        return f;
    }

    /**
     * The next of an item's tags for a box ({@code dir} 1 or -1), with the item itself as the step before the first
     * tag: item, tag 1, tag 2, ..., item. {@code tags} sorted as the screen lists them ({@link #sortTags}); "" = the
     * item. An unknown current tag starts from the item.
     */
    public static String nextTag(String current, List<String> tags, int dir) {
        if (tags.isEmpty()) return "";
        int i = current == null || current.isEmpty() ? -1 : tags.indexOf(current);
        int n = tags.size() + 1; // the item, then each tag
        int next = Math.floorMod(i + 1 + dir, n) - 1;
        return next < 0 ? "" : tags.get(next);
    }

    /** Tags in the order the box steps through them: the shared {@code c:} tags first, then by name. */
    public static List<String> sortTags(List<String> tags) {
        List<String> out = new ArrayList<>(tags);
        out.sort(Comparator.comparing((String t) -> t.startsWith("c:") ? 0 : 1).thenComparing(Comparator.naturalOrder()));
        return out;
    }

    // ------------------------------------------------------------------ what happens to a drop

    /**
     * What happens to one drop: the first box (by slot, within {@code slots}) whose rule {@code matches} says, else the
     * everything-else action. A filter that is off returns {@link #CHEST} (the usual way).
     */
    public static int decide(Filter f, int slots, Predicate<Rule> matches) {
        if (!f.on()) return CHEST;
        for (Rule r : f.rules()) if (r.slot() < slots && matches.test(r)) return r.action();
        return f.other();
    }

    // ------------------------------------------------------------------ the screen's boxes (also JEI's drop targets)

    /** Boxes in a row on the screen. */
    public static final int COLUMNS = 9;
    /** A box's size on the screen. */
    public static final int BOX = 18;

    /** One box on the screen: its slot and top left (screen pixels). */
    public record Box(int slot, double x, double y) {
        public boolean contains(double mx, double my) {
            return mx >= x && mx < x + BOX && my >= y && my < y + BOX;
        }
    }

    /** The boxes a drill of {@code tier} has, in 9-wide rows from ({@code x0}, {@code y0}): JEI's drop targets. */
    public static List<Box> boxes(int tier, double x0, double y0) {
        int n = slots(tier);
        return allBoxes(x0, y0).stream().filter(b -> b.slot() < n).toList();
    }

    /** Every box the screen shows (27): the tier's, and the rest greyed. */
    public static List<Box> allBoxes(double x0, double y0) {
        List<Box> out = new ArrayList<>();
        for (int i = 0; i < MAX_SLOTS; i++) out.add(new Box(i, x0 + (i % COLUMNS) * BOX, y0 + (i / COLUMNS) * BOX));
        return out;
    }

    /** The box under ({@code mx}, {@code my}) of all shown boxes, or -1. */
    public static int boxAt(double x0, double y0, double mx, double my) {
        for (Box b : allBoxes(x0, y0)) if (b.contains(mx, my)) return b.slot();
        return -1;
    }
}

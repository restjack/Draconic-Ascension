package dev.restjack.draconicascension.enchanter;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Draconic Enchanter rules on real items (#422): which enchantments an item can take and up to what level, what a pick
 * or a book merge costs, and the result. The server runs these on every request; the screen runs the same code on its
 * synced copy of the registries and the server config, so it offers only what the server will allow.
 * <p>
 * What an item can take comes from the game's data, not a hand list: the item's supported enchantments
 * ({@link ItemStack#supportsEnchantment}, which also honours mods' own rules) and each enchantment's exclusive set
 * ({@link Enchantment#areCompatible}). A book (plain or enchanted) takes any enchantment, as at the anvil. Curses are
 * never offered; treasure only when the config allows it.
 */
public final class EnchanterRules {
    private EnchanterRules() {}

    /** Refusal keys (msg.draconicascension.enchanter.*). */
    public static final String NO_ITEM = "no_item", NOT_SUPPORTED = "not_supported", CONFLICT = "conflict", AT_CAP = "at_cap",
            NOT_HIGHER = "not_higher", NOT_OFFERED = "not_offered", NO_BOOK = "no_book", NOTHING_TO_MERGE = "nothing_to_merge";
    /** #602: the item already has the tier's most enchantments ({@link EnchanterLogic#maxEnchantments}; Drake 3). */
    public static final String TOO_MANY = "too_many";

    public static String id(Holder<Enchantment> h) {
        return h.unwrapKey().map(k -> k.identifier().toString()).orElse("?");
    }

    /** "Sharpness VI": the enchantment's name and the level's roman numeral, uncoloured. */
    public static net.minecraft.network.chat.MutableComponent name(Holder<Enchantment> h, int level) {
        return h.value().description().copy().append(" ").append(levelName(level));
    }

    /** The game's numeral for a level ("VI"); the game's own words reach X, above that the number. */
    public static net.minecraft.network.chat.Component levelName(int level) {
        return level >= 1 && level <= 10 ? net.minecraft.network.chat.Component.translatable("enchantment.level." + level)
                : net.minecraft.network.chat.Component.literal(Integer.toString(level));
    }

    public static boolean treasure(Holder<Enchantment> h) {
        return h.is(EnchantmentTags.TREASURE);
    }

    public static boolean curse(Holder<Enchantment> h) {
        return h.is(EnchantmentTags.CURSE);
    }

    public static int vanillaMax(Holder<Enchantment> h) {
        return h.value().getMaxLevel();
    }

    /** The anvil cost from the registry (1 common .. 8 rare): how much each level weighs in the price. */
    public static int weight(Holder<Enchantment> h) {
        return Math.max(1, h.value().getAnvilCost());
    }

    /** This tier's cap for the enchantment (blocklist, treasure and one-level rules in {@link EnchanterLogic#cap}). */
    public static int cap(EnchanterLogic.Tuning u, int tier, Holder<Enchantment> h) {
        return EnchanterLogic.cap(u, tier, vanillaMax(h), EnchanterLogic.blocked(u.blocked(), id(h)), treasure(h) || curse(h));
    }

    public static boolean isPlainBook(ItemStack s) {
        return s.is(Items.BOOK);
    }

    public static boolean isBook(ItemStack s) {
        return s.is(Items.BOOK) || s.is(Items.ENCHANTED_BOOK);
    }

    /** The enchantments on an item, or stored on an enchanted book. */
    public static ItemEnchantments current(ItemStack s) {
        return EnchantmentHelper.getEnchantmentsForCrafting(s);
    }

    /** Can this item hold the enchantment at all? Any book can; anything else asks the item (data and mod rules). */
    public static boolean fits(ItemStack s, Holder<Enchantment> h) {
        return !s.isEmpty() && (isBook(s) || s.supportsEnchantment(h));
    }

    /** Is the enchantment compatible with every other one already on the item (exclusive sets both ways)? */
    public static boolean compatible(Iterable<Holder<Enchantment>> on, Holder<Enchantment> h) {
        for (Holder<Enchantment> o : on) if (!o.equals(h) && !Enchantment.areCompatible(h, o)) return false;
        return true;
    }

    /**
     * One row of the screen's list: an enchantment the item can hold, its level now and the tier's cap. {@code why} is
     * null when a higher level can be picked, else why not (#433, the screen greys the row): {@link #CONFLICT} (with
     * {@code clash}, the enchantment on the item it clashes with), {@link #AT_CAP}, {@link #BLOCKED} (on the config's
     * list and already at its vanilla max) or {@link #NOT_OFFERED} (treasure while treasure is off).
     */
    public record Choice(Holder<Enchantment> enchantment, int current, int cap, @Nullable String why, @Nullable Holder<Enchantment> clash) {
        public boolean usable() {
            return why == null;
        }
    }

    /** #433: the screen's reason for a row at its cap because the config's blocklist keeps it at the vanilla max. */
    public static final String BLOCKED = "blocked";

    /** Everything the screen offers for this item on this tier, by name; empty for no item. Levels at the cap are left out. */
    public static List<Choice> choices(HolderLookup.Provider registries, ItemStack s, EnchanterLogic.Tuning u, int tier) {
        List<Choice> out = new ArrayList<>();
        for (Choice c : entries(registries, s, u, tier)) if (c.usable()) out.add(c);
        return out;
    }

    /**
     * #433: every enchantment the item can hold (curses left out), the ones that can be raised first, then the ones that
     * can't with the reason; each part by name. Empty for no item or a stack of more than one.
     */
    public static List<Choice> entries(HolderLookup.Provider registries, ItemStack s, EnchanterLogic.Tuning u, int tier) {
        List<Choice> out = new ArrayList<>();
        if (s.isEmpty() || s.getCount() != 1) return out;
        ItemEnchantments on = current(s);
        registries.lookupOrThrow(Registries.ENCHANTMENT).listElements().forEach(h -> {
            if (curse(h) || !fits(s, h)) return;
            String why = refusal(s, h, u, tier);
            Holder<Enchantment> clash = CONFLICT.equals(why) ? clash(on.keySet(), h) : null;
            if (AT_CAP.equals(why) && EnchanterLogic.blocked(u.blocked(), id(h))) why = BLOCKED;
            out.add(new Choice(h, on.getLevel(h), cap(u, tier, h), why, clash));
        });
        out.sort(Comparator.comparing((Choice c) -> !c.usable()).thenComparing(c -> c.enchantment().value().description().getString()));
        return out;
    }

    /** The first enchantment in {@code on} that {@code h} clashes with, or null. */
    public static @Nullable Holder<Enchantment> clash(Iterable<Holder<Enchantment>> on, Holder<Enchantment> h) {
        for (Holder<Enchantment> o : on) if (!o.equals(h) && !Enchantment.areCompatible(h, o)) return o;
        return null;
    }

    /** Why this enchantment can't be raised on this item at all, or null when some higher level is allowed. */
    public static @Nullable String refusal(ItemStack s, Holder<Enchantment> h, EnchanterLogic.Tuning u, int tier) {
        if (s.isEmpty() || s.getCount() != 1) return NO_ITEM;
        if (!EnchanterLogic.pickable(u, treasure(h), curse(h))) return NOT_OFFERED;
        if (!fits(s, h)) return NOT_SUPPORTED;
        ItemEnchantments on = current(s);
        if (!compatible(on.keySet(), h)) return CONFLICT;
        if (on.getLevel(h) <= 0 && !EnchanterLogic.roomForNew(u, tier, on.keySet().size())) return TOO_MANY; // #602
        if (on.getLevel(h) >= cap(u, tier, h)) return AT_CAP;
        return null;
    }

    /** Why a pick of exactly {@code level} is refused, or null when the server may do it. */
    public static @Nullable String refusal(ItemStack s, Holder<Enchantment> h, int level, EnchanterLogic.Tuning u, int tier) {
        String r = refusal(s, h, u, tier);
        if (r != null) return r;
        if (level <= current(s).getLevel(h)) return NOT_HIGHER;
        if (level > cap(u, tier, h)) return AT_CAP;
        return null;
    }

    /** What raising the enchantment on this item to {@code level} costs, with nothing learned. */
    public static EnchanterLogic.Cost enchantCost(ItemStack s, Holder<Enchantment> h, int level, EnchanterLogic.Tuning u) {
        return enchantCost(s, h, level, u, EnchanterLibrary.EMPTY);
    }

    /**
     * #434: what raising the enchantment on this item to {@code level} costs at an Enchanter that has learned
     * {@code library}: the levels it knows cost no XP and more OP; each other enchantment on the item adds the work cost.
     */
    public static EnchanterLogic.Cost enchantCost(ItemStack s, Holder<Enchantment> h, int level, EnchanterLogic.Tuning u, EnchanterLibrary library) {
        return EnchanterLogic.enchantCost(u, current(s).getLevel(h), level, vanillaMax(h), weight(h), library.level(id(h)), others(s, h));
    }

    /** #602: {@link #enchantCost(ItemStack, Holder, int, EnchanterLogic.Tuning, EnchanterLibrary)} at a tier's price. */
    public static EnchanterLogic.Cost enchantCost(ItemStack s, Holder<Enchantment> h, int level, EnchanterLogic.Tuning u, EnchanterLibrary library, int tier) {
        return EnchanterLogic.atTier(u, tier, enchantCost(s, h, level, u, library));
    }

    /** #434: how many enchantments other than {@code h} are on the item (the work cost counts them). */
    public static int others(ItemStack s, Holder<Enchantment> h) {
        int n = 0;
        for (Holder<Enchantment> o : current(s).keySet()) if (!o.equals(h)) n++;
        return n;
    }

    // ------------------------------------------------------------------ learning (#434)

    /** #434: what an enchanted book teaches: its enchantments (id to level), curses left out. Empty for anything else. */
    public static java.util.Map<String, Integer> teaches(ItemStack book) {
        java.util.Map<String, Integer> out = new java.util.TreeMap<>();
        if (!book.is(Items.ENCHANTED_BOOK)) return out;
        ItemEnchantments on = current(book);
        for (Holder<Enchantment> h : on.keySet()) if (!curse(h)) out.put(id(h), on.getLevel(h));
        return out;
    }

    /** #434: every enchantment the library view lists: the game's whole registry, curses left out, by name. */
    public static List<Holder<Enchantment>> libraryList(HolderLookup.Provider registries) {
        List<Holder<Enchantment>> out = new ArrayList<>();
        registries.lookupOrThrow(Registries.ENCHANTMENT).listElements().forEach(h -> {
            if (!curse(h)) out.add(h);
        });
        out.sort(Comparator.comparing(h -> h.value().description().getString()));
        return out;
    }

    /** The item after the pick (a copy; a plain book becomes an enchanted book). Call only after {@link #refusal} said null. */
    public static ItemStack enchanted(ItemStack s, Holder<Enchantment> h, int level) {
        ItemStack out = isPlainBook(s) ? new ItemStack(Items.ENCHANTED_BOOK) : s.copyWithCount(1);
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(current(out));
        m.set(h, level);
        out.set(EnchantmentHelper.getComponentType(out), m.toImmutable());
        return out;
    }

    // ------------------------------------------------------------------ book merge

    /** One enchantment a merge raises: from and to. */
    public record Step(Holder<Enchantment> enchantment, int from, int to) {}

    /** A merge's plan: the steps, what it costs, and how many of the book's enchantments it had to leave out. */
    public record Merge(List<Step> steps, EnchanterLogic.Cost cost, int skipped) {
        public boolean empty() {
            return steps.isEmpty();
        }
    }

    /**
     * What merging {@code book} (an enchanted book) into {@code target} does: the anvil's rule held to the tier's caps
     * ({@link EnchanterLogic#mergedLevel}), no "too expensive". An enchantment the target can't hold, or one that
     * clashes with the target's (or with one the book already put on), is left out, as at the anvil. Curses and
     * treasure go across but stay at their vanilla max unless the config allows treasure. #602: on a tier with an
     * enchantment limit (Drake 3), an enchantment the target does not have yet is left out once it has that many; the
     * price is at the tier's {@code costPercent}.
     */
    public static Merge merge(ItemStack target, ItemStack book, EnchanterLogic.Tuning u, int tier) {
        List<Step> steps = new ArrayList<>();
        int skipped = 0;
        EnchanterLogic.Cost cost = EnchanterLogic.Cost.NONE;
        if (target.isEmpty() || target.getCount() != 1 || isPlainBook(target) || !book.is(Items.ENCHANTED_BOOK))
            return new Merge(steps, cost, 0);
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(current(target));
        ItemEnchantments from = current(book);
        List<Holder<Enchantment>> order = new ArrayList<>(from.keySet());
        order.sort(Comparator.comparing(EnchanterRules::id));
        for (Holder<Enchantment> h : order) {
            int a = m.getLevel(h), b = from.getLevel(h);
            if (!fits(target, h) || !compatible(m.keySet(), h) || (a <= 0 && !EnchanterLogic.roomForNew(u, tier, m.keySet().size()))) {
                skipped++;
                continue;
            }
            int to = EnchanterLogic.mergedLevel(a, b, cap(u, tier, h));
            if (to <= a) continue;
            m.set(h, to);
            steps.add(new Step(h, a, to));
            cost = cost.plus(EnchanterLogic.mergeCost(u, a, to, vanillaMax(h), weight(h)));
        }
        return new Merge(steps, EnchanterLogic.atTier(u, tier, cost), skipped);
    }

    /** The target after the merge (a copy). */
    public static ItemStack merged(ItemStack target, Merge plan) {
        ItemStack out = target.copyWithCount(1);
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(current(out));
        for (Step s : plan.steps()) m.set(s.enchantment(), s.to());
        out.set(EnchantmentHelper.getComponentType(out), m.toImmutable());
        return out;
    }

    /** The enchantment with this id, or null. */
    public static @Nullable Holder<Enchantment> byId(HolderLookup.Provider registries, String id) {
        Identifier rl = Identifier.tryParse(id);
        if (rl == null) return null;
        return registries.lookupOrThrow(Registries.ENCHANTMENT).get(net.minecraft.resources.ResourceKey.create(Registries.ENCHANTMENT, rl)).orElse(null);
    }
}

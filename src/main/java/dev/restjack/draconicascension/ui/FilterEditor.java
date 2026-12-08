package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.ScreenKit;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Filter editor (#120): the screen side of the shared filter, built from the Rift Vault's filter card. Every block with
 * a filter uses the same words, tooltips and status messages from here: the Allow / Deny switch, the entry count
 * ("Entries: 3 / 32"), entry rows, the typed-entry box (the fallback) and the "+ held item" picker, which adds the
 * held item, its mod or one of its tags (Click: add it, Right-click: next choice, Shift-click: its whole mod).
 * <p>
 * Model, syntax and matching: {@link FilterList} (plain Java). Drawing stays with each screen (Brandon's Core gadget
 * screens and the Vault's own panels draw differently); they call these for every text so the words match.
 * Client only.
 */
public final class FilterEditor {
    private FilterEditor() {}

    private static final String P = "ui.draconicascension.filter.";
    /** Hint effects (#104 form, "Click: add it"). */
    public static final String HINT_ADD = P + "hint.add", HINT_NEXT = P + "hint.next", HINT_MOD = P + "hint.mod",
            HINT_REMOVE = P + "hint.remove";

    /** Colours of entry text by kind: items as the screen's text, mods purple, tags amber (the Magnet's list). */
    public static final int MOD_COLOUR = 0xFFB070FF, TAG_COLOUR = 0xFFE0A640;

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(P + key, args);
    }

    /** The "+ held item" button's short label ("+ Held"), for screens that draw it as text. */
    public static MutableComponent heldLabel() {
        return tr("held.short");
    }

    /** The message for a "+ held item" click with nothing held. */
    public static MutableComponent heldEmpty() {
        return tr("held.empty");
    }

    // ------------------------------------------------------------------ switch and count

    /** "Allow list", "Deny list", "Filter off". */
    public static MutableComponent modeName(FilterList.Mode mode) {
        return Component.translatable(mode.key());
    }

    /**
     * The switch's tooltip: its name, "Picked" / "Click: pick it", then the block's own line saying what it does there
     * ("Pipes bring in only what is listed").
     */
    public static List<Component> modeTip(FilterList.Mode mode, boolean picked, Component whatItDoes) {
        List<Component> tip = new ArrayList<>();
        tip.add(modeName(mode));
        tip.add(tr(picked ? "picked" : "not_picked").withStyle(picked ? ChatFormatting.GREEN : ChatFormatting.RED));
        if (whatItDoes != null) tip.add(whatItDoes.copy().withStyle(ChatFormatting.GRAY));
        if (!picked) tip.addAll(ScreenKit.hints(KeyHints.of().click(P + "hint.pick")));
        return tip;
    }

    /** "Entries: 3 / 32", the same count line on every block. */
    public static MutableComponent count(int entries, int max) {
        return tr("count", entries, max);
    }

    /**
     * "3 / 18 items · 1 / 8 tags and mods", for a filter with separate item boxes and tag / mod entries (the Rift
     * Vault).
     */
    public static MutableComponent countSplit(int items, int itemMax, int tagsAndMods, int tagMax) {
        return tr("count.split", items, itemMax, tagsAndMods, tagMax);
    }

    // ------------------------------------------------------------------ entries

    /** "Cobblestone", "Mod: create", "Tag: c:ores", "Player: Steve", "Mob: Zombie", "Dropped item: Stone". */
    public static MutableComponent describe(String entry, FilterList.Syntax syntax) {
        FilterList.Kind k = FilterList.kind(entry, syntax);
        if (k == null) return Component.literal("");
        String v = FilterList.value(entry, syntax);
        return switch (k) {
            case ITEM -> itemName(v);
            case DROPPED -> Component.translatable(k.key(), itemName(v));
            case MOB -> {
                Identifier id = Identifier.tryParse(v);
                var type = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
                yield Component.translatable(k.key(), type == null ? Component.literal(v) : type.getDescription());
            }
            default -> Component.translatable(k.key(), v);
        };
    }

    /** An item's name, or "Unknown item: id" when no such item is loaded. */
    public static MutableComponent itemName(String itemId) {
        Identifier id = Identifier.tryParse(itemId);
        var item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        return item == null ? tr("kind.unknown", itemId) : item.getDefaultInstance().getHoverName().copy();
    }

    /** The colour of an entry's text: {@code itemColour} for items and world entries, purple mods, amber tags. */
    public static int colour(String entry, FilterList.Syntax syntax, int itemColour) {
        FilterList.Kind k = FilterList.kind(entry, syntax);
        return k == FilterList.Kind.MOD ? MOD_COLOUR : k == FilterList.Kind.TAG ? TAG_COLOUR : itemColour;
    }

    /**
     * An entry row's tooltip: its name (aqua), the saved text (grey), the block's line for what the list does with it
     * ("Pulled (allow list)"), then its key hints (e.g. {@code KeyHints.of().click(HINT_REMOVE)}).
     */
    public static List<Component> entryTip(String entry, FilterList.Syntax syntax, Component whatItDoes, KeyHints hints) {
        List<Component> tip = new ArrayList<>();
        tip.add(describe(entry, syntax).withStyle(ChatFormatting.AQUA));
        tip.add(Component.literal(entry).withStyle(ChatFormatting.GRAY));
        if (whatItDoes != null) tip.add(whatItDoes.copy().withStyle(ChatFormatting.GRAY));
        if (hints != null) tip.addAll(ScreenKit.hints(hints));
        return tip;
    }

    // ------------------------------------------------------------------ typed entry (the fallback)

    /** The typed box's tooltip: "Type an entry", then what this block takes. */
    public static List<Component> typeTip(FilterList.Syntax syntax) {
        return List.of(tr("type"), tr("type." + syntaxName(syntax)).withStyle(ChatFormatting.GRAY));
    }

    /** The typed box's grey hint text ("id, @mod or #tag"). */
    public static MutableComponent typeHint(FilterList.Syntax syntax) {
        return tr("type." + syntaxName(syntax) + ".short");
    }

    private static String syntaxName(FilterList.Syntax syntax) {
        if (syntax.takes(FilterList.Kind.PLAYER) || syntax.takes(FilterList.Kind.MOB)) return "world";
        return syntax.takes(FilterList.Kind.ITEM) ? "items" : "tags";
    }

    /** The status message for typed text that is not an entry. */
    public static MutableComponent problem(FilterList.Problem p, String raw, FilterList.Syntax syntax) {
        if (p == FilterList.Problem.EMPTY) return typeHint(syntax).copy().append(" ").append(tr("problem.empty"));
        return Component.translatable(p.key(), raw);
    }

    /** The status message after adding: "Added Tag: c:ores", "... is already on the filter", "The filter is full (32)". */
    public static MutableComponent added(FilterList.Added a, String entry, FilterList.Syntax syntax) {
        return a == FilterList.Added.FULL ? Component.translatable(a.key(), syntax.max())
                : Component.translatable(a.key(), describe(entry, syntax));
    }

    public static MutableComponent removed(String entry, FilterList.Syntax syntax) {
        return tr("removed", describe(entry, syntax));
    }

    /** The clear button's tooltip, and its two messages. */
    public static List<Component> clearTip() {
        return List.of(tr("clear"), tr("clear.info").withStyle(ChatFormatting.GRAY));
    }

    public static MutableComponent cleared(boolean wasEmpty) {
        return tr(wasEmpty ? "already_empty" : "cleared");
    }

    // ------------------------------------------------------------------ "+ held item" picker

    /**
     * The "+ held item" button's state: which of the held item's choices ({@link FilterList#choices}: the item, its mod,
     * its tags) a click adds. Right-click moves to the next; holding a different item starts again at the item.
     */
    public static final class HeldPicker {
        private final FilterList.Syntax syntax;
        private String item = "";
        private int index;

        public HeldPicker(FilterList.Syntax syntax) {
            this.syntax = syntax;
        }

        public List<String> choices(ItemStack held) {
            if (held == null || held.isEmpty()) return List.of();
            String id = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
            List<String> tags = held.typeHolder().tags().map(t -> t.location().toString()).toList();
            List<String> out = new ArrayList<>(FilterList.choices(id, tags, syntax));
            // a world filter (Sensor, #118): a spawn egg offers its mob first
            var mob = syntax.takes(FilterList.Kind.MOB) ? net.minecraft.world.item.SpawnEggItem.getType(held) : null;
            if (mob != null) out.add(0, "e:" + BuiltInRegistries.ENTITY_TYPE.getKey(mob));
            return out;
        }

        private List<String> sync(ItemStack held) {
            String id = held == null || held.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
            if (!id.equals(item)) {
                item = id;
                index = 0;
            }
            return choices(held);
        }

        /** What a click adds now; null with nothing held. */
        public String current(ItemStack held) {
            List<String> c = sync(held);
            return c.isEmpty() ? null : c.get(Math.floorMod(index, c.size()));
        }

        /** Right-click: the next choice (item, mod, tags, then the item again). Returns it, null with nothing held. */
        public String next(ItemStack held) {
            List<String> c = sync(held);
            if (c.isEmpty()) return null;
            index = Math.floorMod(index + 1, c.size());
            return c.get(index);
        }

        /** The held item's mod ({@code @mod}) for Shift-click; null with nothing held or when mods can't be listed. */
        public String mod(ItemStack held) {
            for (String c : sync(held)) if (c.startsWith("@")) return c;
            return null;
        }

        /** The status message for a right-click: "Next: Tag: c:ores (3 of 5)". */
        public MutableComponent said(ItemStack held) {
            String c = current(held);
            if (c == null) return tr("held.empty");
            return tr("held.next", describe(c, syntax), Math.floorMod(index, choices(held).size()) + 1, choices(held).size());
        }

        /** The button's tooltip: "Add from the held item", what a click adds, "Choice 2 of 5", then the key hints. */
        public List<Component> tooltip(ItemStack held) {
            List<Component> tip = new ArrayList<>();
            tip.add(tr("held"));
            String c = current(held);
            if (c == null) {
                tip.add(tr("held.empty").withStyle(ChatFormatting.RED));
                tip.add(tr("held.info").withStyle(ChatFormatting.GRAY));
                return tip;
            }
            int n = choices(held).size();
            tip.add(tr("held.adds", describe(c, syntax)).withStyle(ChatFormatting.AQUA));
            tip.add(tr("held.choice", Math.floorMod(index, n) + 1, n).withStyle(ChatFormatting.GRAY));
            KeyHints h = KeyHints.of().click(HINT_ADD);
            if (n > 1) h.rightClick(HINT_NEXT);
            if (syntax.takes(FilterList.Kind.MOD) && syntax.takes(FilterList.Kind.ITEM)) h.shiftClick(HINT_MOD);
            tip.addAll(ScreenKit.hints(h));
            return tip;
        }
    }
}

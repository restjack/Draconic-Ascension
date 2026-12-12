package dev.restjack.draconicascension.enchanter.client;

import dev.restjack.draconicascension.enchanter.EnchanterLibrary;
import dev.restjack.draconicascension.enchanter.EnchanterLogic;
import dev.restjack.draconicascension.enchanter.EnchanterRules;
import dev.restjack.draconicascension.enchanter.EnchanterTile;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What the Draconic Enchanter screen shows (#422): the enchantments the item can take on this tier, and what merging the
 * book would do. The live view runs {@link EnchanterRules} on the client's synced registries and the server's config,
 * the same code the server checks with, and works again only when an item or the config changes. The screen export
 * gives fixed rows instead (no world there).
 */
public final class EnchanterView {
    private EnchanterView() {}

    /**
     * One enchantment the item can hold: its id, shown name, level now, the tier's cap, its vanilla max and anvil weight.
     * #433: {@code why} null when a higher level can be picked, else the reason code ({@link EnchanterRules.Choice#why});
     * {@code clash} the name of the enchantment on the item it clashes with (null: none). #434: {@code learned} the
     * level the Enchanter has learned (0: none).
     */
    public record Pick(String id, Component name, int current, int cap, int vanillaMax, int weight, @Nullable String why,
                       @Nullable Component clash, int learned) {
        /** A pick that can be raised (no reason against it), nothing learned. */
        public Pick(String id, Component name, int current, int cap, int vanillaMax, int weight) {
            this(id, name, current, cap, vanillaMax, weight, null, null, 0);
        }

        /** Nothing learned. */
        public Pick(String id, Component name, int current, int cap, int vanillaMax, int weight, @Nullable String why, @Nullable Component clash) {
            this(id, name, current, cap, vanillaMax, weight, why, clash, 0);
        }

        public boolean usable() {
            return why == null;
        }
    }

    /** A merge preview: enchantments it raises, ones it must leave out, and its price. */
    public record MergeView(int changes, int skipped, EnchanterLogic.Cost cost) {}

    /**
     * #434: one row of the library view: an enchantment the game has (curses left out), the level learned (0: not yet),
     * whether the item in the slot can hold it, its vanilla max and anvil weight.
     */
    public record LibraryRow(String id, Component name, int learned, boolean fits, int vanillaMax, int weight) {}

    public interface Source {
        /** #433: every enchantment the item can hold, the usable ones first (then the grey ones with their reason). */
        List<Pick> picks();

        /** Null when there is no book or no item to merge into. */
        @Nullable MergeView merge();

        /** #434: every enchantment for the library view, by name (the same list while nothing changed). */
        default List<LibraryRow> library() {
            return List.of();
        }

        /** #434: how many enchantments are on the item now (the work cost counts the others). */
        default int onItem() {
            int n = 0;
            for (Pick k : picks()) if (k.current() > 0) n++;
            return n;
        }
    }

    /** The live view of a placed Enchanter. */
    public static Source live(EnchanterTile tile) {
        return new Source() {
            private ItemStack lastItem = ItemStack.EMPTY, lastBook = ItemStack.EMPTY;
            private EnchanterLogic.Tuning lastTuning;
            private EnchanterLibrary lastLibrary;
            private List<Pick> picks = List.of();
            private List<LibraryRow> library = List.of();
            private MergeView merge;
            private int onItem;

            private void refresh() {
                ItemStack item = tile.items.getStackInSlot(EnchanterTile.TARGET_SLOT), book = tile.items.getStackInSlot(EnchanterTile.BOOK_SLOT);
                EnchanterLogic.Tuning u = tile.tuning();
                EnchanterLibrary lib = tile.library();
                if (u == lastTuning && lib == lastLibrary && ItemStack.matches(item, lastItem) && ItemStack.matches(book, lastBook)) return;
                lastItem = item.copy();
                lastBook = book.copy();
                lastTuning = u;
                lastLibrary = lib;
                var level = Minecraft.getInstance().level;
                List<Pick> out = new ArrayList<>();
                List<LibraryRow> rows = new ArrayList<>();
                merge = null;
                onItem = EnchanterRules.current(item).size();
                if (level != null) {
                    for (EnchanterRules.Choice c : EnchanterRules.entries(level.registryAccess(), item, u, tile.tier())) {
                        String id = EnchanterRules.id(c.enchantment());
                        out.add(new Pick(id, c.enchantment().value().description(), c.current(), c.cap(),
                                EnchanterRules.vanillaMax(c.enchantment()), EnchanterRules.weight(c.enchantment()), c.why(),
                                c.clash() == null ? null : c.clash().value().description(), lib.level(id)));
                    }
                    for (var h : EnchanterRules.libraryList(level.registryAccess())) {
                        String id = EnchanterRules.id(h);
                        rows.add(new LibraryRow(id, h.value().description(), lib.level(id), EnchanterRules.fits(item, h),
                                EnchanterRules.vanillaMax(h), EnchanterRules.weight(h)));
                    }
                    if (!item.isEmpty() && !book.isEmpty()) {
                        EnchanterRules.Merge m = EnchanterRules.merge(item, book, u, tile.tier());
                        merge = new MergeView(m.steps().size(), m.skipped(), m.cost());
                    }
                }
                picks = out;
                library = rows;
            }

            @Override
            public List<Pick> picks() {
                refresh();
                return picks;
            }

            @Override
            public @Nullable MergeView merge() {
                refresh();
                return merge;
            }

            @Override
            public List<LibraryRow> library() {
                refresh();
                return library;
            }

            @Override
            public int onItem() {
                refresh();
                return onItem;
            }
        };
    }

    /** A fixed view (the screen export). */
    public static Source fixed(List<Pick> picks, @Nullable MergeView merge) {
        return fixed(picks, merge, List.of());
    }

    /** #434: a fixed view with library rows (the screen export). */
    public static Source fixed(List<Pick> picks, @Nullable MergeView merge, List<LibraryRow> library) {
        return new Source() {
            @Override
            public List<LibraryRow> library() {
                return library;
            }

            @Override
            public List<Pick> picks() {
                return picks;
            }

            @Override
            public @Nullable MergeView merge() {
                return merge;
            }
        };
    }
}

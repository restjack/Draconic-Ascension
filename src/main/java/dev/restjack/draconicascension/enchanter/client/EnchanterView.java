package dev.restjack.draconicascension.enchanter.client;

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

    /** One enchantment the item can take: its id, shown name, level now, the tier's cap, its vanilla max and anvil weight. */
    public record Pick(String id, Component name, int current, int cap, int vanillaMax, int weight) {}

    /** A merge preview: enchantments it raises, ones it must leave out, and its price. */
    public record MergeView(int changes, int skipped, EnchanterLogic.Cost cost) {}

    public interface Source {
        List<Pick> picks();

        /** Null when there is no book or no item to merge into. */
        @Nullable MergeView merge();
    }

    /** The live view of a placed Enchanter. */
    public static Source live(EnchanterTile tile) {
        return new Source() {
            private ItemStack lastItem = ItemStack.EMPTY, lastBook = ItemStack.EMPTY;
            private EnchanterLogic.Tuning lastTuning;
            private List<Pick> picks = List.of();
            private MergeView merge;

            private void refresh() {
                ItemStack item = tile.items.getStackInSlot(EnchanterTile.TARGET_SLOT), book = tile.items.getStackInSlot(EnchanterTile.BOOK_SLOT);
                EnchanterLogic.Tuning u = tile.tuning();
                if (u == lastTuning && ItemStack.matches(item, lastItem) && ItemStack.matches(book, lastBook)) return;
                lastItem = item.copy();
                lastBook = book.copy();
                lastTuning = u;
                var level = Minecraft.getInstance().level;
                List<Pick> out = new ArrayList<>();
                merge = null;
                if (level != null) {
                    for (EnchanterRules.Choice c : EnchanterRules.choices(level.registryAccess(), item, u, tile.tier()))
                        out.add(new Pick(EnchanterRules.id(c.enchantment()), c.enchantment().value().description(), c.current(), c.cap(),
                                EnchanterRules.vanillaMax(c.enchantment()), EnchanterRules.weight(c.enchantment())));
                    if (!item.isEmpty() && !book.isEmpty()) {
                        EnchanterRules.Merge m = EnchanterRules.merge(item, book, u, tile.tier());
                        merge = new MergeView(m.steps().size(), m.skipped(), m.cost());
                    }
                }
                picks = out;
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
        };
    }

    /** A fixed view (the screen export). */
    public static Source fixed(List<Pick> picks, @Nullable MergeView merge) {
        return new Source() {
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

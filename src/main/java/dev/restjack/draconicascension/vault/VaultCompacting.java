package dev.restjack.draconicascension.vault;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The Compacting card (job 19, run 2g): every few seconds, 9 ingots or gems in the channel become a block. Only items in
 * {@code #c:ingots} or {@code #c:gems} whose block crafts back into 9 of them (the owner, 2026-12-05), so wheat never turns
 * into hay. Plain items only (no components). Pinned slots are left alone, like pipes. All or nothing per item: if the
 * blocks don't fit, nothing changes.
 */
public final class VaultCompacting {
    private VaultCompacting() {}

    public static final int DEFAULT_TICKS = 40;

    /** Blocks that {@code count} items make, 9 each. */
    public static long blocks(long count) {
        return Math.max(0, count) / 9;
    }

    /**
     * item -> its block (or empty), per recipe set. #459: keyed on the recipe manager, which {@code /reload} replaces, so a
     * block recipe a datapack or script removes stops compacting at once (not only after a restart).
     */
    private static final Map<Item, Optional<Item>> CACHE = new HashMap<>();
    private static RecipeManager cachedFor;

    static void clear() {
        CACHE.clear();
        cachedFor = null;
    }

    /** The block 9 of {@code item} craft into, when it is an ingot or gem and the block crafts back into 9 of it. */
    static Optional<Item> blockFor(ServerLevel level, Item item) {
        RecipeManager s = level.getServer().getRecipeManager();
        if (cachedFor != s) {
            CACHE.clear();
            cachedFor = s;
        }
        return CACHE.computeIfAbsent(item, i -> find(level, i));
    }

    private static Optional<Item> find(ServerLevel level, Item item) {
        var holder = BuiltInRegistries.ITEM.wrapAsHolder(item);
        if (!holder.is(Tags.Items.INGOTS) && !holder.is(Tags.Items.GEMS)) return Optional.empty();
        var rm = level.getServer().getRecipeManager();
        CraftingInput nine = CraftingInput.of(3, 3, Collections.nCopies(9, new ItemStack(item)));
        var up = rm.getRecipeFor(RecipeType.CRAFTING, nine, level);
        if (up.isEmpty()) return Optional.empty();
        ItemStack block = up.get().value().assemble(nine);
        if (block.isEmpty() || block.getCount() != 1 || !block.getComponentsPatch().isEmpty()) return Optional.empty();
        CraftingInput one = CraftingInput.of(1, 1, List.of(block.copy()));
        var down = rm.getRecipeFor(RecipeType.CRAFTING, one, level);
        if (down.isEmpty()) return Optional.empty();
        ItemStack back = down.get().value().assemble(one);
        if (back.getItem() != item || back.getCount() != 9) return Optional.empty();
        return Optional.of(block.getItem());
    }

    /** One round on a channel: each compactable item that has 9 or more (outside pinned slots) becomes blocks. Returns blocks made. */
    static long run(ServerLevel level, VaultStorage st) {
        if (!st.mayClick()) return 0;
        long made = 0;
        List<Map.Entry<ItemResource, Long>> kinds = new ArrayList<>(st.unpinnedTotals().entrySet());
        for (var e : kinds) {
            ItemResource r = e.getKey();
            if (!r.getComponentsPatch().isEmpty()) continue;
            long b = blocks(e.getValue());
            if (b <= 0) continue;
            Optional<Item> block = blockFor(level, r.getItem());
            if (block.isEmpty()) continue;
            int n = (int) Math.min(b, Integer.MAX_VALUE / 9);
            ItemResource out = ItemResource.of(block.get());
            try (Transaction tx = Transaction.openRoot()) {
                int took = st.extractUnpinned(r, n * 9, tx);
                if (took != n * 9) continue;
                if (st.insert(out, n, tx) != n) continue;
                tx.commit();
                made += n;
            }
        }
        return made;
    }
}

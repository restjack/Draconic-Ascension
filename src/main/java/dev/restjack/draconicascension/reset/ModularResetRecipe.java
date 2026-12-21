package dev.restjack.draconicascension.reset;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.CommonHooks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * #612: a modular item alone in a crafting grid (2x2 or 3x3, any slot) makes a clean copy of itself, the same as a
 * freshly crafted one ({@link ModularReset}). Recipe type {@code draconicascension:modular_reset}.
 * <ul>
 *   <li>The preview ({@link #assemble}) only shows the clean copy; nothing is handed back.</li>
 *   <li>Modules go back on the take: the crafting grid's take ({@code ResultSlot.onTake}, shift-click included, once
 *       per item crafted) asks for the remaining items with NeoForge's crafting player set, and that is when they go
 *       into the player's inventory, or drop at their feet when it is full.</li>
 *   <li>An item with modules (or anything else to hand back) shows a result only in a player's crafting grid
 *       ({@link CraftingPreview}), never in a machine with no player to take them, so they are never lost. An item
 *       with nothing to hand back (a Chaos Lance, a host with no modules) resets anywhere.</li>
 * </ul>
 */
public final class ModularResetRecipe extends CustomRecipe {
    private static final Logger LOG = LoggerFactory.getLogger(ModularResetRecipe.class);
    public static final ModularResetRecipe INSTANCE = new ModularResetRecipe();
    public static final RecipeSerializer<ModularResetRecipe> SERIALIZER =
            new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.<RegistryFriendlyByteBuf, ModularResetRecipe>unit(INSTANCE));

    private ModularResetRecipe() {}

    /** The grid's only item, or EMPTY when it holds none or more than one. */
    static ItemStack single(CraftingInput input) {
        ItemStack found = ItemStack.EMPTY;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack s = input.getItem(slot);
            if (s.isEmpty()) continue;
            if (!found.isEmpty()) return ItemStack.EMPTY;
            found = s;
        }
        return found;
    }

    /** Is a player's crafting grid being looked up or taken from right now. */
    static boolean playerCrafting() {
        return CraftingPreview.player() != null || CommonHooks.getCraftingPlayer() != null;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        ItemStack in = single(input);
        if (in.isEmpty()) return false;
        ModularReset.Plan plan = ModularReset.plan(in, level, null);
        return plan != null && (plan.handBack().isEmpty() || playerCrafting());
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ModularReset.Plan plan = ModularReset.plan(single(input), null, null);
        return plan == null ? ItemStack.EMPTY : plan.result();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> out = CraftingRecipe.defaultCraftingReminder(input);
        ItemStack in = single(input);
        Player p = CommonHooks.getCraftingPlayer();
        ModularReset.Plan plan = ModularReset.plan(in, null, p);
        if (plan == null || plan.handBack().isEmpty()) return out;
        if (p != null) {
            if (!p.level().isClientSide()) ModularReset.give(p, plan.handBack());
            return out;
        }
        // No player: matches() keeps this from happening. Keep what fits in the item's own grid slot rather than lose it.
        for (int slot = 0; slot < input.size(); slot++) {
            if (input.getItem(slot) != in) continue;
            if (out.get(slot).isEmpty()) out.set(slot, plan.handBack().get(0).copy());
            break;
        }
        if (plan.handBack().size() > 1)
            LOG.warn("Modular reset crafted with no player: {} more module stacks had nowhere to go", plan.handBack().size() - 1);
        return out;
    }

    @Override
    public RecipeSerializer<ModularResetRecipe> getSerializer() {
        return SERIALIZER;
    }
}

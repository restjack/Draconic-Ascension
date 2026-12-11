package dev.restjack.draconicascension.weave;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * #318: copying a Weave Design Card in a crafting grid, like copying a written book: one written card and 1 to 8 blank
 * cards make that many written copies, and the written card stays in the grid. Recipe type
 * {@code draconicascension:weave_design_copy}; the recipe file sits with the Weave recipes behind {@code crystalWeave}.
 */
public final class WeaveDesignCopyRecipe extends CustomRecipe {
    public static final WeaveDesignCopyRecipe INSTANCE = new WeaveDesignCopyRecipe();
    public static final RecipeSerializer<WeaveDesignCopyRecipe> SERIALIZER =
            new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.<RegistryFriendlyByteBuf, WeaveDesignCopyRecipe>unit(INSTANCE));

    private WeaveDesignCopyRecipe() {}

    /** The written card and the number of blank cards in the grid, or null when it is not one written card plus blanks only. */
    private static Found find(CraftingInput input) {
        ItemStack source = ItemStack.EMPTY;
        int blanks = 0;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack s = input.getItem(slot);
            if (s.isEmpty()) continue;
            if (!WeaveDesignCardItem.isCard(s)) return null;
            if (WeaveDesignCardItem.written(s)) {
                if (!source.isEmpty()) return null;
                source = s;
            } else blanks++;
        }
        return source.isEmpty() || blanks == 0 ? null : new Found(source, blanks);
    }

    private record Found(ItemStack source, int blanks) {}

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return find(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        Found f = find(input);
        return f == null ? ItemStack.EMPTY : f.source().copyWithCount(f.blanks());
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> out = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int slot = 0; slot < out.size(); slot++) {
            ItemStack s = input.getItem(slot);
            ItemStackTemplate remainder = s.getCraftingRemainder();
            if (remainder != null) out.set(slot, remainder.create());
            else if (WeaveDesignCardItem.written(s)) out.set(slot, s.copyWithCount(1)); // the written card stays
        }
        return out;
    }

    @Override
    public RecipeSerializer<WeaveDesignCopyRecipe> getSerializer() {
        return SERIALIZER;
    }
}

package dev.restjack.draconicascension.riftcharge;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Card copies (#43): one bound card plus any number of blank cards of the same kind gives that many copies; the bound
 * card stays in the grid (like copying a written book). Copies carry the same owner, code and generation.
 */
public class CardCopyRecipe extends CustomRecipe {
    public static final CardCopyRecipe INSTANCE = new CardCopyRecipe();
    public static final MapCodec<CardCopyRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, CardCopyRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);
    public static final RecipeSerializer<CardCopyRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    /** [source slot, blank count], or null when the grid isn't one bound card plus blanks of the same kind. */
    private static int[] scan(CraftingInput input) {
        int source = -1, blanks = 0;
        Object kind = null;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (!(s.getItem() instanceof BindingCard card)) return null;
            if (kind != null && kind != card) return null;
            kind = card;
            if (BindingCard.data(s) != null) {
                if (source >= 0) return null;
                source = i;
            } else {
                blanks++;
            }
        }
        return source >= 0 && blanks > 0 ? new int[]{source, blanks} : null;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return scan(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        int[] s = scan(input);
        if (s == null) return ItemStack.EMPTY;
        ItemStack out = input.getItem(s[0]).copyWithCount(s[1]);
        return out;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> result = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        int[] s = scan(input);
        if (s != null) result.set(s[0], input.getItem(s[0]).copyWithCount(1));
        return result;
    }

    @Override
    public RecipeSerializer<CardCopyRecipe> getSerializer() {
        return SERIALIZER;
    }
}

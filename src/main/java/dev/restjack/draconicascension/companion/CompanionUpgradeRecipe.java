package dev.restjack.draconicascension.companion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.RecipeMatcher;

import java.util.ArrayList;
import java.util.List;

/**
 * #613 part 5: a picked-up Crystal Companion and its tier's materials in a crafting grid (any shape) make the same
 * companion one tier up: the same id, name, role, chest, pouch and owner, at the same health. Recipe type
 * {@code draconicascension:companion_upgrade}, one file per tier (in {@code recipe/crystal_companion/}, behind the
 * {@code crystalCompanion} switch): {@code tier} is the tier it makes, {@code ingredients} the materials besides the
 * companion.
 * <p>
 * The id list: the preview shows nothing for a companion the list refuses (an old copy, or one that is out); taking
 * the result moves the companion on to the next generation ({@link CompanionUpgrade#crafted}), so the item it was made
 * from, or a copy of it, can't be upgraded or placed again. The list is not asked while the take works out the grid's
 * leftovers (the result has moved on by then), so the grid is always used up as shown.
 */
public final class CompanionUpgradeRecipe extends CustomRecipe {
    public static final MapCodec<CompanionUpgradeRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, CompanionRules.MAX_TIER).fieldOf("tier").forGetter(CompanionUpgradeRecipe::tier),
            Ingredient.CODEC.listOf(1, 8).fieldOf("ingredients").forGetter(CompanionUpgradeRecipe::ingredients)
    ).apply(i, CompanionUpgradeRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, CompanionUpgradeRecipe> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CompanionUpgradeRecipe::tier,
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), CompanionUpgradeRecipe::ingredients,
            CompanionUpgradeRecipe::new);
    public static final RecipeSerializer<CompanionUpgradeRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private final int tier;
    private final List<Ingredient> ingredients;

    public CompanionUpgradeRecipe(int tier, List<Ingredient> ingredients) {
        this.tier = CompanionRules.clampTier(tier);
        this.ingredients = List.copyOf(ingredients);
    }

    /** The tier this recipe makes. */
    public int tier() {
        return tier;
    }

    /** The materials besides the companion. */
    public List<Ingredient> ingredients() {
        return ingredients;
    }

    /** The one picked-up companion of the tier below in the grid, with the materials and nothing else; else EMPTY. */
    ItemStack companion(CraftingInput input) {
        if (input.ingredientCount() != ingredients.size() + 1) return ItemStack.EMPTY;
        ItemStack found = ItemStack.EMPTY;
        List<ItemStack> rest = new ArrayList<>();
        for (ItemStack s : input.items()) {
            if (s.isEmpty()) continue;
            if (s.is(Companions.ITEM.get()) && s.get(Companions.DATA.get()) != null) {
                if (CompanionItem.isExample(s)) return ItemStack.EMPTY; // #629: the recipe viewer's example
                if (!found.isEmpty()) return ItemStack.EMPTY;
                found = s;
            } else rest.add(s);
        }
        if (found.isEmpty() || found.get(Companions.DATA.get()).tier() != tier - 1) return ItemStack.EMPTY;
        return RecipeMatcher.findMatches(rest, ingredients) != null ? found : ItemStack.EMPTY;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        ItemStack c = companion(input);
        if (c.isEmpty()) return false;
        // the preview on the server: never for a companion the list refuses (not while the take works out leftovers)
        if (level instanceof ServerLevel sl && CommonHooks.getCraftingPlayer() == null)
            return CompanionIds.get(sl.getServer()).check(sl.getServer(), c.get(Companions.DATA.get())) == CompanionIdRules.Verdict.OK;
        return true;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack c = companion(input);
        if (c.isEmpty()) return ItemStack.EMPTY;
        ItemStack out = c.copyWithCount(1);
        out.set(Companions.DATA.get(), c.get(Companions.DATA.get()).withTier(tier));
        return out;
    }

    @Override
    public RecipeSerializer<CompanionUpgradeRecipe> getSerializer() {
        return SERIALIZER;
    }
}

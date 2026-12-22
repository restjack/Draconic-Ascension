package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.companion.CompanionData;
import dev.restjack.draconicascension.companion.CompanionRules;
import dev.restjack.draconicascension.companion.CompanionUpgradeRecipe;
import dev.restjack.draconicascension.companion.Companions;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.ingredient.ICraftingGridHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.extensions.vanilla.crafting.ICraftingCategoryExtension;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.SlotDisplay;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * #613 part 5: the Crystal Companion's crafting upgrade in JEI's crafting category: a picked-up companion of the tier
 * below and the tier's materials give the same companion one tier up. The companion shown is an example (its tooltip
 * shows the tier); the result's tooltip says what it keeps.
 */
final class DAJeiCompanionUpgrade implements ICraftingCategoryExtension<CompanionUpgradeRecipe> {
    private static final UUID EXAMPLE = UUID.nameUUIDFromBytes("draconicascension:companion_upgrade".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    /** An example picked-up companion of {@code tier}. */
    static ItemStack example(int tier) {
        ItemStack s = new ItemStack(Companions.ITEM.get());
        s.set(Companions.DATA.get(), new CompanionData(EXAMPLE, tier, 0F, "", Optional.empty(), "", CompanionRules.Role.FOLLOW));
        return s;
    }

    private static List<ItemStack> stacks(Ingredient in) {
        List<ItemStack> out = new ArrayList<>();
        in.items().forEach(h -> out.add(new ItemStack(h)));
        return out;
    }

    @Override
    public List<SlotDisplay> getIngredients(RecipeHolder<CompanionUpgradeRecipe> recipe) {
        List<SlotDisplay> list = new ArrayList<>();
        list.add(new SlotDisplay.ItemSlotDisplay(Companions.ITEM.get().builtInRegistryHolder()));
        for (Ingredient in : recipe.value().ingredients()) list.add(in.display());
        return list;
    }

    @Override
    public int getWidth(RecipeHolder<CompanionUpgradeRecipe> recipe) { return 0; }

    @Override
    public int getHeight(RecipeHolder<CompanionUpgradeRecipe> recipe) { return 0; }

    @Override
    public void setRecipe(RecipeHolder<CompanionUpgradeRecipe> recipe, IRecipeLayoutBuilder builder, ICraftingGridHelper grid, IFocusGroup focuses) {
        int tier = recipe.value().tier();
        List<List<ItemStack>> inputs = new ArrayList<>();
        inputs.add(List.of(example(tier - 1)));
        for (Ingredient in : recipe.value().ingredients()) inputs.add(stacks(in));
        grid.createAndSetInputs(builder, VanillaTypes.ITEM_STACK, inputs, 0, 0);
        IRecipeSlotBuilder out = grid.createAndSetOutputs(builder, VanillaTypes.ITEM_STACK, List.of(example(tier)));
        out.addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable("jei.draconicascension.companion_upgrade.keeps").withStyle(ChatFormatting.GRAY)));
        builder.setShapeless();
    }
}

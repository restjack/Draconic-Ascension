package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.reset.ModularReset;
import dev.restjack.draconicascension.reset.ModularResetRecipe;
import dev.restjack.draconicascension.reset.Resets;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.ingredient.ICraftingGridHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.extensions.vanilla.crafting.ICraftingCategoryExtension;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.SlotDisplay;

import java.util.ArrayList;
import java.util.List;

/**
 * #612: the reset recipe in JEI's crafting category: every modular item alone in the grid gives a clean copy of
 * itself (input and result cycle together). The result's tooltip says what is lost and that modules come back; the
 * same text is an Information page on each of those items.
 */
final class DAJeiReset implements ICraftingCategoryExtension<ModularResetRecipe> {
    private static List<ItemStack> examples;

    /** Every item the reset recipe takes, as a fresh stack. */
    static List<ItemStack> examples() {
        if (examples == null) {
            List<ItemStack> list = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                ItemStack s = new ItemStack(item);
                if (ModularReset.resettable(s)) list.add(s);
            }
            examples = List.copyOf(list);
        }
        return examples;
    }

    /** The lines the recipe and the info page show. */
    static Component[] lines() {
        return new Component[]{Component.translatable(Resets.KEY_INFO), Component.translatable(Resets.KEY_LOST),
                Component.translatable(Resets.KEY_BACK), Component.translatable(Resets.KEY_KEPT)};
    }

    @Override
    public List<SlotDisplay> getIngredients(RecipeHolder<ModularResetRecipe> recipe) {
        List<SlotDisplay> each = new ArrayList<>();
        for (ItemStack s : examples()) each.add(new SlotDisplay.ItemSlotDisplay(s.typeHolder()));
        return List.of(new SlotDisplay.Composite(each));
    }

    @Override
    public int getWidth(RecipeHolder<ModularResetRecipe> recipe) { return 1; }

    @Override
    public int getHeight(RecipeHolder<ModularResetRecipe> recipe) { return 1; }

    @Override
    public void setRecipe(RecipeHolder<ModularResetRecipe> recipe, IRecipeLayoutBuilder builder, ICraftingGridHelper grid, IFocusGroup focuses) {
        List<ItemStack> items = examples();
        List<IRecipeSlotBuilder> in = grid.createAndSetInputs(builder, VanillaTypes.ITEM_STACK, List.of(items), 1, 1);
        IRecipeSlotBuilder out = grid.createAndSetOutputs(builder, VanillaTypes.ITEM_STACK, items);
        out.addRichTooltipCallback((view, tooltip) -> {
            tooltip.add(Component.translatable(Resets.KEY_LOST).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable(Resets.KEY_BACK).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable(Resets.KEY_KEPT).withStyle(ChatFormatting.GRAY));
        });
        if (!in.isEmpty()) builder.createFocusLink(in.get(0), out);
        builder.setShapeless();
    }
}

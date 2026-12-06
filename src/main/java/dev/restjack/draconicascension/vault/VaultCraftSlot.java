package dev.restjack.draconicascension.vault;

import codechicken.lib.inventory.container.modular.ModularSlot;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.RecipeCraftingHolder;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * The result slot of the vault screen's crafting 3x3 (job 19, run 2b). Vanilla's {@code ResultSlot}, ported onto a
 * {@link ModularSlot} so Brandon's Core screens can draw it: taking the result uses up one of each ingredient and puts
 * back the remainders (buckets and such), exactly as a crafting table. Nothing here touches the channel.
 */
public class VaultCraftSlot extends ModularSlot {
    private final CraftingContainer craftSlots;
    private final ResultContainer result;
    private final Player player;
    private int removeCount;

    public VaultCraftSlot(Player player, CraftingContainer craftSlots, ResultContainer result) {
        super(result, 0);
        this.player = player;
        this.craftSlots = craftSlots;
        this.result = result;
        output();
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }

    @Override
    public ItemStack getItem() {
        return result.getItem(0);
    }

    @Override
    public void set(ItemStack stack) {
        result.setItem(0, stack);
        setChanged();
    }

    @Override
    public ItemStack remove(int amount) {
        if (hasItem()) removeCount += Math.min(amount, getItem().getCount());
        return result.removeItem(0, amount);
    }

    @Override
    public int getMaxStackSize() {
        return result.getMaxStackSize();
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return stack.getMaxStackSize();
    }

    @Override
    protected void onQuickCraft(ItemStack picked, int count) {
        removeCount += count;
        checkTakeAchievements(picked);
    }

    @Override
    protected void onSwapCraft(int count) {
        removeCount += count;
    }

    @Override
    protected void checkTakeAchievements(ItemStack carried) {
        if (player == null) return; // the screen export's sample menu
        if (removeCount > 0) {
            carried.onCraftedBy(player, removeCount);
            net.neoforged.neoforge.event.EventHooks.firePlayerCraftingEvent(player, carried, craftSlots);
        }
        if (result instanceof RecipeCraftingHolder holder) holder.awardUsedRecipes(player, craftSlots.getItems());
        removeCount = 0;
    }

    private static NonNullList<ItemStack> copyAll(CraftingInput input) {
        NonNullList<ItemStack> out = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < out.size(); i++) out.set(i, input.getItem(i));
        return out;
    }

    private static NonNullList<ItemStack> remaining(CraftingInput input, Level level) {
        return level instanceof ServerLevel sl
                ? sl.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, sl).map(r -> r.value().getRemainingItems(input)).orElseGet(() -> copyAll(input))
                : CraftingRecipe.defaultCraftingReminder(input);
    }

    @Override
    public void onTake(Player taker, ItemStack carried) {
        checkTakeAchievements(carried);
        CraftingInput.Positioned positioned = craftSlots.asPositionedCraftInput();
        CraftingInput input = positioned.input();
        int left = positioned.left(), top = positioned.top();
        net.neoforged.neoforge.common.CommonHooks.setCraftingPlayer(taker);
        NonNullList<ItemStack> rest = remaining(input, taker.level());
        net.neoforged.neoforge.common.CommonHooks.setCraftingPlayer(null);
        for (int y = 0; y < input.height(); y++) {
            for (int x = 0; x < input.width(); x++) {
                int slot = x + left + (y + top) * craftSlots.getWidth();
                ItemStack have = craftSlots.getItem(slot);
                ItemStack back = rest.get(x + y * input.width());
                if (!have.isEmpty()) {
                    craftSlots.removeItem(slot, 1);
                    have = craftSlots.getItem(slot);
                }
                if (!back.isEmpty()) {
                    if (have.isEmpty()) craftSlots.setItem(slot, back);
                    else if (ItemStack.isSameItemSameComponents(have, back)) {
                        back.grow(have.getCount());
                        craftSlots.setItem(slot, back);
                    } else if (!taker.getInventory().add(back)) taker.drop(back, false);
                }
            }
        }
    }

    @Override
    public boolean isFake() {
        return true;
    }
}

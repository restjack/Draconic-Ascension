package dev.restjack.draconicascension.compat;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.tank.TankMenu;
import dev.restjack.draconicascension.tank.TankTile;
import dev.restjack.draconicascension.tank.Tanks;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.IUniversalRecipeTransferHandler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Rift Tank (#11, pick 19): with a tank's screen open, JEI's "+" on any recipe that needs fluid (a fluid input, or a
 * filled bucket or other container) fills empty buckets from your inventory with those fluids from the tank's channel.
 * The server checks the channel and the buckets; this side only finds the fluids.
 */
final class DAJeiTank {
    private DAJeiTank() {}

    static IUniversalRecipeTransferHandler<TankMenu> handler(IRecipeTransferHandlerHelper helper) {
        return new IUniversalRecipeTransferHandler<>() {
            @Override
            public Class<? extends TankMenu> getContainerClass() {
                return TankMenu.class;
            }

            @Override
            public Optional<MenuType<TankMenu>> getMenuType() {
                return Optional.of(Tanks.MENU.get());
            }

            @Override
            public IRecipeTransferError transferRecipe(TankMenu menu, Object recipe, IRecipeSlotsView slots, Player player, boolean maxTransfer, boolean doTransfer) {
                Map<Fluid, Long> need = fluids(slots);
                if (need.isEmpty()) return helper.createUserErrorWithTooltip(Component.translatable("jei.draconicascension.rift_tank.no_fluid"));
                if (!player.getInventory().contains(new ItemStack(Items.BUCKET)))
                    return helper.createUserErrorWithTooltip(Component.translatable("jei.draconicascension.rift_tank.no_bucket"));
                if (doTransfer) {
                    JsonObject m = new JsonObject();
                    m.addProperty("a", "jei");
                    JsonArray list = new JsonArray();
                    need.forEach((f, mb) -> {
                        JsonArray e = new JsonArray();
                        e.add(BuiltInRegistries.FLUID.getKey(f).toString());
                        e.add(mb);
                        list.add(e);
                    });
                    m.add("f", list);
                    String json = m.toString();
                    menu.tile.sendPacketToServer(out -> out.writeString(json), TankTile.PKT_ACT);
                }
                return null;
            }
        };
    }

    /** The fluids the recipe's inputs need, in mB (a bucket or other container counts as what it holds). */
    static Map<Fluid, Long> fluids(IRecipeSlotsView slots) {
        Map<Fluid, Long> need = new LinkedHashMap<>();
        for (IRecipeSlotView slot : slots.getSlotViews(RecipeIngredientRole.INPUT)) {
            Optional<ITypedIngredient<?>> shown = slot.getDisplayedIngredient();
            if (shown.isEmpty()) continue;
            FluidStack fs = shown.get().getIngredient(NeoForgeTypes.FLUID_STACK).orElse(null);
            if (fs == null) fs = shown.get().getItemStack().map(FluidUtil::getFirstStackContained).orElse(FluidStack.EMPTY);
            if (fs.isEmpty() || fs.getFluid() == Fluids.EMPTY) continue;
            need.merge(fs.getFluid(), (long) Math.max(1, fs.getAmount()), Long::sum);
        }
        return need;
    }
}

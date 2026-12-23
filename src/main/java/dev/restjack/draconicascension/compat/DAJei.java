package dev.restjack.draconicascension.compat;

import com.brandon3055.draconicevolution.api.crafting.IFusionRecipe;
import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.fusion.FusionConductor;
import dev.restjack.draconicascension.fusion.FusionConductorMenu;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.types.IRecipeHolderType;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;
import java.util.Optional;

/**
 * JEI: the "+" on a fusion recipe sets the Fusion Conductor's recipe lock (moves no items), plus an info page per item
 * family and old names as search aliases (#137). Run 2f: JEI drags onto the Rift Vault's filter and its search syncs
 * with the vault's ({@link DAJeiVault}). #375 part 4: JEI drags onto the Laser Drill's filter boxes ({@link DAJeiLaserFilter}). #380: "@da" works as a short mod name in JEI's search.
 */
@JeiPlugin
public class DAJei implements IModPlugin {
    static final IRecipeHolderType<IFusionRecipe> FUSION = com.brandon3055.draconicevolution.integration.jei.DEJeiPlugin.FUSION;

    @Override
    public Identifier getPluginUid() { return Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "jei"); }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new IRecipeTransferHandler<FusionConductorMenu, RecipeHolder<IFusionRecipe>>() {
            @Override
            public Class<? extends FusionConductorMenu> getContainerClass() { return FusionConductorMenu.class; }

            @Override
            public Optional<MenuType<FusionConductorMenu>> getMenuType() { return Optional.of(DAContent.MENU_FUSION_CONDUCTOR.get()); }

            @Override
            public IRecipeType<RecipeHolder<IFusionRecipe>> getRecipeType() { return FUSION; }

            @Override
            public IRecipeTransferError transferRecipe(FusionConductorMenu menu, RecipeHolder<IFusionRecipe> recipe, IRecipeSlotsView slots,
                                                       Player player, boolean maxTransfer, boolean doTransfer) {
                if (doTransfer) menu.tile.sendPacketToServer(out -> out.writeString(recipe.id().identifier().toString()), 1);
                return null;
            }
        }, FUSION);
        registration.addUniversalRecipeTransferHandler(DAJeiTank.handler(registration.getTransferHelper())); // Rift Tank (#11)
    }

    /** #380: "@da" in JEI's search finds DA items too ({@link JeiInfo#MOD_ALIASES}). */
    @Override
    public void registerModInfo(mezz.jei.api.registration.IModInfoRegistration registration) {
        registration.addModAliases(DraconicAscension.MODID, JeiInfo.MOD_ALIASES);
    }

    /** Rift Vault (run 2f) and the Laser Drill's filter (#375 part 4): JEI drags onto the filter boxes. */
    @Override
    public void registerGuiHandlers(mezz.jei.api.registration.IGuiHandlerRegistration registration) {
        DAJeiVault.registerGuiHandlers(registration);
        DAJeiLaserFilter.registerGuiHandlers(registration); // #375 part 4: the Laser Drill's filter boxes
    }

    /** Rift Vault (run 2f): the vault's search and JEI's follow each other. */
    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime runtime) {
        DAJeiVault.runtime(runtime);
        // #405: a row of the Laser Drill's module guide shows that module's recipes
        dev.restjack.draconicascension.laserdrill.client.DrillModuleGuide.jeiRecipes = stack -> runtime.getRecipesGui().show(
                runtime.getJeiHelpers().getFocusFactory().createFocus(mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT, mezz.jei.api.constants.VanillaTypes.ITEM_STACK, stack));
        // #129: old ids kept only for old saves (the inverted lights) are not listed
        java.util.List<net.minecraft.world.item.ItemStack> hidden = new java.util.ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (id.getNamespace().equals(DraconicAscension.MODID) && dev.restjack.draconicascension.Migrations.hidden(id.getPath()))
                hidden.add(new net.minecraft.world.item.ItemStack(item));
        }
        if (!hidden.isEmpty()) runtime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK, hidden);
    }

    @Override
    public void onRuntimeUnavailable() {
        DAJeiVault.runtimeGone();
        dev.restjack.draconicascension.laserdrill.client.DrillModuleGuide.jeiRecipes = null;
    }

    /** The Vault Colour Key's 16 colours are one item with a colour component: show each as its own entry. */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(dev.restjack.draconicascension.vault.RiftVaults.COLOUR_KEY.get(),
                (stack, ctx) -> dev.restjack.draconicascension.vault.ColourKeyItem.colourOf(stack));
    }

    /** #612: the reset recipe (a modular item alone in a crafting grid) shows in the crafting category. */
    @Override
    public void registerVanillaCategoryExtensions(mezz.jei.api.registration.IVanillaCategoryExtensionRegistration registration) {
        registration.getCraftingCategory().addExtension(dev.restjack.draconicascension.reset.ModularResetRecipe.class, new DAJeiReset());
        // #613 part 5: the Crystal Companion's crafting upgrade
        registration.getCraftingCategory().addExtension(dev.restjack.draconicascension.companion.CompanionUpgradeRecipe.class, new DAJeiCompanionUpgrade());
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addIngredientInfo(DAContent.FUSION_CONDUCTOR.get(), FusionConductor.JEI_INFO);
        registration.addItemStackInfo(DAJeiReset.examples(), DAJeiReset.lines()); // #612: the reset recipe
        // one Information page per item family (all tiers share it), text from the lang file
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals(DraconicAscension.MODID)) continue;
            String family = JeiInfo.family(id.getPath());
            if (family == null) continue;
            // #529: a Laser Drill module the Crystal Quarry also takes says so (and what it does there) while the switch is on
            if (dev.restjack.draconicascension.laserdrill.LaserModuleFit.quarryTakes(family)
                    && dev.restjack.draconicascension.quarry.QuarryConfig.featureOn()) {
                var lines = new java.util.ArrayList<Component>();
                lines.add(info(family));
                for (String k : dev.restjack.draconicascension.laserdrill.LaserModuleFit.keys(family, true)) lines.add(Component.translatable(k));
                registration.addIngredientInfo(item, lines.toArray(Component[]::new));
            } else registration.addIngredientInfo(item, info(family));
        }
    }

    /**
     * An item family's Information page. #645: the Rift Link and Tank Link pages say the server's reach and power rules
     * (JEI builds its pages after joining, when the server's config has arrived).
     */
    private static Component info(String family) {
        var x = dev.restjack.draconicascension.laserdrill.LaserDrillConfig.extras();
        return switch (family) {
            case "laser_rift_link" -> dev.restjack.draconicascension.laserdrill.LaserLinkLine.jeiRiftLink(x,
                    dev.restjack.draconicascension.laserdrill.LaserDrillConfig.moduleCosts());
            case "laser_tank_link" -> dev.restjack.draconicascension.laserdrill.LaserLinkLine.jeiTankLink(x);
            default -> Component.translatable(JeiInfo.KEY + family);
        };
    }
}

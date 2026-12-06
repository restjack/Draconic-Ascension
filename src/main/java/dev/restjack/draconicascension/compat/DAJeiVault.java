package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.vault.client.VaultJeiBridge;
import dev.restjack.draconicascension.vault.client.VaultScreen;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI and the Rift Vault screen (run 2f): items dragged from JEI's list drop onto the filter's 18 boxes on the settings
 * page (a ghost-ingredient handler: nothing is used up), and the vault's search follows JEI's search field both ways
 * ({@link VaultJeiBridge}). Only loaded through {@link DAJei}, so JEI stays optional.
 */
final class DAJeiVault {
    private DAJeiVault() {}

    static void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(VaultScreen.Screen.class, new IGhostIngredientHandler<>() {
            @Override
            public <I> List<Target<I>> getTargetsTyped(VaultScreen.Screen screen, ITypedIngredient<I> ingredient, boolean doStart) {
                ItemStack stack = ingredient.getItemStack().orElse(ItemStack.EMPTY);
                if (stack.isEmpty()) return List.of();
                List<Target<I>> out = new ArrayList<>();
                for (double[] b : screen.vault().filterTargets()) {
                    Rect2i area = new Rect2i((int) b[0], (int) b[1], (int) b[2], (int) b[3]);
                    int index = (int) b[4];
                    out.add(new Target<>() {
                        @Override
                        public Rect2i getArea() {
                            return area;
                        }

                        @Override
                        public void accept(I dropped) {
                            screen.vault().dropOnFilter(index, stack);
                        }
                    });
                }
                return out;
            }

            @Override
            public void onComplete() {}
        });
    }

    static void runtime(IJeiRuntime runtime) {
        VaultJeiBridge.getFilter = () -> runtime.getIngredientFilter().getFilterText();
        VaultJeiBridge.setFilter = text -> runtime.getIngredientFilter().setFilterText(text);
        // debug (2026-12-05): what JEI thinks the vault screen covers, to find why its item list stays empty there
        VaultJeiBridge.describe = sc -> {
            if (!(sc instanceof net.minecraft.client.gui.screens.Screen screen)) return "no screen";
            var h = runtime.getScreenHelper();
            String props = h.getGuiProperties(screen).map(g -> "gui " + g.guiLeft() + "," + g.guiTop() + " " + g.guiXSize() + "x" + g.guiYSize()
                    + " screen " + g.screenWidth() + "x" + g.screenHeight()).orElse("no gui properties");
            String ex = h.getGuiExclusionAreas(screen).map(r -> r.getX() + "," + r.getY() + " " + r.getWidth() + "x" + r.getHeight())
                    .collect(java.util.stream.Collectors.joining("; "));
            return props + " | exclusions: [" + ex + "] | filter '" + runtime.getIngredientFilter().getFilterText() + "' shows "
                    + runtime.getIngredientFilter().getFilteredItemStacks().size() + " items";
        };
    }

    static void runtimeGone() {
        VaultJeiBridge.getFilter = null;
        VaultJeiBridge.setFilter = null;
        VaultJeiBridge.describe = null;
    }
}

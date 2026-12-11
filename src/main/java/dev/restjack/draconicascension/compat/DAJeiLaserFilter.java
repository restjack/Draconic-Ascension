package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.laserdrill.LaserFilter;
import dev.restjack.draconicascension.laserdrill.client.LaserFilterScreen;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI and the Laser Drill's filter screen (#375 part 4): an item dragged from JEI's list drops onto a filter box (a
 * ghost-ingredient handler, JEI's supported API: nothing is used up), and JEI's shift-click puts it in the first empty
 * box. The boxes are {@link LaserFilter#boxes}, the same the screen draws. EMI runs JEI plugins, so this covers EMI with
 * JEI installed too. Only loaded through {@link DAJei}, so JEI stays optional.
 */
final class DAJeiLaserFilter {
    private DAJeiLaserFilter() {}

    static void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(LaserFilterScreen.Screen.class, new IGhostIngredientHandler<>() {
            @Override
            public <I> List<Target<I>> getTargetsTyped(LaserFilterScreen.Screen screen, ITypedIngredient<I> ingredient, boolean doStart) {
                ItemStack stack = ingredient.getItemStack().orElse(ItemStack.EMPTY);
                if (stack.isEmpty()) return List.of();
                List<Target<I>> out = new ArrayList<>();
                for (LaserFilter.Box b : screen.view().ghostTargets()) {
                    Rect2i area = new Rect2i((int) b.x(), (int) b.y(), LaserFilter.BOX, LaserFilter.BOX);
                    out.add(new Target<>() {
                        @Override
                        public Rect2i getArea() {
                            return area;
                        }

                        @Override
                        public void accept(I dropped) {
                            screen.view().ghostDrop(b.slot(), stack);
                        }
                    });
                }
                return out;
            }

            @Override
            public <I> boolean quickMove(LaserFilterScreen.Screen screen, ITypedIngredient<I> ingredient) {
                ItemStack stack = ingredient.getItemStack().orElse(ItemStack.EMPTY);
                return screen.view().ghostQuickMove(stack);
            }

            @Override
            public void onComplete() {}
        });
    }
}

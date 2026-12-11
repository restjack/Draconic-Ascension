package dev.restjack.draconicascension.weave.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.ui.DaScreen;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.weave.Weave;
import dev.restjack.draconicascension.weave.WeaveDesignCard;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * #351: screen export shot (dev only, see {@link ScreenExport}) of the Weave Design Card's item icons (#318), blank and
 * written. Not a game screen: a small flat window made for the export, one row a card, each drawn at 16 px in a slot
 * (as in an inventory) and at 32 px, with the line its tooltip shows. The written card holds a sample design
 * ("Ore smelting", 3 sides, no threads) in {@link Weave#DESIGN}, so the item model picks the written texture.
 */
public final class WeaveCardShots {
    private WeaveCardShots() {}

    private static final int W = 210, H = 102, ROW = 40, FIRST = 20;
    /** The written card's sample design: a Draconic Weave I/O's, named. */
    static final String NAME = "Ore smelting";
    static final int SIDES = 3, THREADS = 0;
    private static final String IO = "block.draconicascension.draconic_weave_io";

    public static List<ScreenExport.Shot> shots() {
        return List.of(new ScreenExport.Shot("weave_design_card_icons", WeaveCardShots::icons, s -> {}));
    }

    private static net.minecraft.client.gui.screens.Screen icons() {
        DaScreen s = new DaScreen(new View());
        s.getModularGui().setGuiTitle(Component.translatable("item.draconicascension.weave_design_card"));
        return s;
    }

    private static ItemStack blank() {
        return new ItemStack(Weave.DESIGN_CARD.get());
    }

    private static ItemStack written() {
        CompoundTag d = new CompoundTag();
        d.putString(WeaveDesignCard.NAME, NAME);
        d.putString("b", IO);
        d.putInt("ns", SIDES);
        d.putInt("nt", THREADS);
        ItemStack s = blank();
        s.set(Weave.DESIGN.get(), CustomData.of(d));
        return s;
    }

    private static final class View implements GuiProvider {
        private final GuiToolkit tk = new GuiToolkit("screen.draconicascension.weave");

        @Override
        public GuiElement<?> createRootElement(ModularGui gui) {
            return FlatWindow.root(gui);
        }

        @Override
        public void buildGui(ModularGui gui) {
            gui.initStandardGui(W, H);
            gui.setPauseScreen(false);
            GuiElement<?> root = gui.getRoot();
            tk.createHeading(root, gui.getGuiTitle(), true);
            row(root, FIRST, blank(), () -> Component.translatable("tooltip.draconicascension.weave_design_card"));
            row(root, FIRST + ROW, written(), () -> tk.translate("design.line", Component.literal(NAME), SIDES, THREADS));
        }

        /** One card: the 16 px icon in a slot, the 32 px icon, and its tooltip line (wrapped, up to three lines). */
        private void row(GuiElement<?> root, int y, ItemStack stack, Supplier<Component> text) {
            place(new Icons(root, stack), root, 8, y, 18 + 6 + 32, 32);
            GuiText t = new GuiText(root, text).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                    .setTrim(false).setWrap(true);
            place(t, root, 8 + 18 + 6 + 32 + 6, y + 2, W - (8 + 18 + 6 + 32 + 6) - 8, 28);
        }

        private static <E extends GuiElement<?>> void place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
            e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                    .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        }
    }

    /** A card at 16 px in a flat slot (left, centred on the row) and at 32 px (right). */
    private static final class Icons extends GuiElement<Icons> implements BackgroundRender {
        private final ItemStack stack;

        Icons(@NotNull GuiParent<?> parent, ItemStack stack) {
            super(parent);
            this.stack = stack;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double sy = yMin() + (ySize() - 18) / 2;
            FlatButton.slot(r, xMin(), sy);
            r.renderItem(stack, xMin() + 1, sy + 1, 16);
            r.renderItem(stack, xMin() + 18 + 6, yMin(), 32);
        }
    }
}

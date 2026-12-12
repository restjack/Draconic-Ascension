package dev.restjack.draconicascension.lance.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import dev.restjack.draconicascension.lance.ChaosLanceItem;
import dev.restjack.draconicascension.lance.ChaosLances;
import dev.restjack.draconicascension.lance.LanceMath;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.ui.DaScreen;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatWindow;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * #428: screen export shot (dev only, see {@link ScreenExport}) of the Chaos Lance item icons: the four tiers and the
 * Creative Chaos Lance, each drawn at 16 px in a slot (as in an inventory) and at 32 px, with its name and its shot's
 * numbers (damage, range, targets; the default config's). Not a game screen: a small flat window made for the export,
 * like the Weave Design Card's ({@code WeaveCardShots}). The lances have no screen of their own.
 */
public final class LanceShots {
    private LanceShots() {}

    private static final int W = 230, ROW = 36, FIRST = 20;

    public static List<ScreenExport.Shot> shots() {
        return List.of(new ScreenExport.Shot("chaos_lance_icons", LanceShots::icons, s -> {}));
    }

    private static net.minecraft.client.gui.screens.Screen icons() {
        DaScreen s = new DaScreen(new View());
        s.getModularGui().setGuiTitle(Component.translatable("item.draconicascension.creative_chaos_lance"));
        return s;
    }

    /** The four tiers, then the Creative lance. */
    static List<ChaosLanceItem> lances() {
        List<ChaosLanceItem> out = new ArrayList<>();
        ChaosLances.ITEM_LIST.forEach(h -> out.add(h.get()));
        out.add(ChaosLances.CREATIVE.get());
        return out;
    }

    private static final class View implements GuiProvider {
        private final GuiToolkit tk = new GuiToolkit("screen.draconicascension.chaos_lance");

        @Override
        public GuiElement<?> createRootElement(ModularGui gui) {
            return FlatWindow.root(gui);
        }

        @Override
        public void buildGui(ModularGui gui) {
            List<ChaosLanceItem> lances = lances();
            gui.initStandardGui(W, FIRST + ROW * lances.size() + 4);
            gui.setPauseScreen(false);
            GuiElement<?> root = gui.getRoot();
            tk.createHeading(root, gui.getGuiTitle(), true);
            for (int i = 0; i < lances.size(); i++) row(root, FIRST + ROW * i, lances.get(i));
        }

        /** One lance: the 16 px icon in a slot, the 32 px icon, its name and its numbers (the tooltip's stats line). */
        private void row(GuiElement<?> root, int y, ChaosLanceItem lance) {
            ItemStack stack = new ItemStack(lance);
            place(new Icons(root, stack), root, 8, y, 18 + 6 + 32, 32);
            LanceMath.Stats st = lance.stats(false);
            Component text = Component.empty().append(stack.getHoverName()).append(Component.literal(": "))
                    .append(Component.translatable("tooltip.draconicascension.chaos_lance.stats", fmt(st.damage()), st.range(), st.pierce()));
            GuiText t = new GuiText(root, () -> text).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                    .setTrim(false).setWrap(true);
            int x = 8 + 18 + 6 + 32 + 6;
            place(t, root, x, y + 2, W - x - 8, 28);
        }

        private static <E extends GuiElement<?>> void place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
            e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                    .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        }
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v);
    }

    /** A lance at 16 px in a flat slot (left, centred on the row) and at 32 px (right). */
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

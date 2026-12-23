package dev.restjack.draconicascension.ward.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ward.WardLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Supplier;

/**
 * The Ward Crystal screen's Power page (#667: moved out of {@link WardView}): the cost rows, the total line and the buffer
 * bar.
 */
final class WardPowerTab {
    private final WardView view;

    WardPowerTab(WardView view) {
        this.view = view;
    }

    /** Cost rows; ~55 lookups a frame, so rebuilt only when a new state arrives or the chunk counts / options change. */
    private List<WardLogic.Row> rows() {
        int o = view.opts();
        if (view.rowsCache == null || view.rowsS != view.s || view.rowsW != view.warded.size() || view.rowsL != view.loadedSet.size() || view.rowsO != o) {
            view.rowsS = view.s;
            view.rowsW = view.warded.size();
            view.rowsL = view.loadedSet.size();
            view.rowsO = o;
            double units = view.s.get("units").getAsDouble() + (view.warded.size() - WardView.countIn(view.s.getAsJsonArray("w")));
            view.rowsCache = WardLogic.costRows(view.tu, view.warded.size(), Math.max(1, units), o, view.loading() ? view.loadedSet.size() : 0);
        }
        return view.rowsCache;
    }

    void buildPower(GuiElement<?> root) {
        GuiElement<?> page = view.page(root, () -> WardView.tab == 4);
        GuiElement<?> f = FlatButton.box(page);
        WardView.place(f, page, 24, 36, 269, 112);
        f.setTooltip(() -> List.of(WardView.tr("ptable"), WardView.tr(ChatFormatting.GRAY, "ptable.info1"), WardView.tr(ChatFormatting.GRAY, "ptable.info2")));
        view.label(f, 4, 3, 130, () -> WardView.tr("col.item"), ListColours::dim, 0);
        view.label(f, 136, 3, 69, () -> WardView.tr("col.rate"), ListColours::dim, 2);
        view.label(f, 208, 3, 57, () -> Component.literal(NumberFormat.rateUnit()), ListColours::dim, 2);
        for (int i = 0; i < 9; i++) {
            int row = i;
            Supplier<Boolean> has = () -> row < rows().size();
            view.label(f, 4, 14 + i * 10, 130, () -> has.get() ? WardView.tr("row." + rows().get(row).key()) : Component.empty(), ListColours::text, 0).setEnabled(has);
            view.label(f, 136, 14 + i * 10, 69, () -> has.get() ? Component.literal(rateText(rows().get(row))) : Component.empty(), ListColours::dim, 2).setEnabled(has);
            view.label(f, 208, 14 + i * 10, 57, () -> has.get() ? Component.literal(NumberFormat.shortNum(rows().get(row).value())) : Component.empty(), ListColours::text, 2).setEnabled(has);
        }
        WardView.place(new TotalLine(f), f, 0, 0, 269, 112);

        GuiElement<?> b = FlatButton.box(page);
        WardView.place(b, page, 24, 152, 130, 52);
        b.setTooltip(() -> List.of(WardView.tr("buffer"), WardView.tr(ChatFormatting.GRAY, "buffer.info1", NumberFormat.duration(view.tu.graceSeconds())), WardView.tr(ChatFormatting.GRAY, "buffer.info2"),
                WardView.tr(ChatFormatting.GRAY, "buffer.info3", view.tu.restartPercent())));
        view.label(b, 3, 3, 124, () -> WardView.tr("buffer.s", NumberFormat.duration(secondsLeft()), NumberFormat.duration(view.tu.graceSeconds())), ListColours::text, 0);
        view.label(b, 3, 13, 124, () -> Component.literal(NumberFormat.shortNum(view.s.get("e").getAsLong()) + " / " + NumberFormat.op(view.s.get("m").getAsLong())), ListColours::dim, 0);
        WardView.place(new BufferBar(b), b, 3, 25, 123, 7);
        view.label(b, 3, 37, 124, () -> WardView.tr("comparator", WardLogic.comparator(view.s.get("e").getAsLong(), view.s.get("m").getAsLong())), ListColours::dim, 0);

        GuiElement<?> n = FlatButton.box(page);
        WardView.place(n, page, 158, 152, 135, 52);
        n.setTooltip(() -> List.of(WardView.tr("net"), WardView.tr(ChatFormatting.GRAY, "net.info1"), WardView.tr(ChatFormatting.GRAY, "net.info2")));
        view.label(n, 3, 3, 129, () -> WardView.tr(dev.restjack.draconicascension.ui.Plural.key("linked", view.s.get("links").getAsInt()), view.s.get("links").getAsInt()), ListColours::text, 0);
        view.label(n, 3, 13, 129, () -> WardView.tr("net_in", NumberFormat.shortNum(view.s.get("in").getAsLong())), () -> view.s.get("in").getAsLong() > 0 ? ListColours.dim() : ListColours.on(0xFFFF6060), 0);
        // #111: no bold (smears in the smooth font); #243: the state's icon in front, in its colour for the list box
        view.label(n, 3, 25, 129, () -> Component.literal(StatusBox.prefixed(WardView.str("state." + view.st()), runState())), () -> StatusBox.onList(runState()), 0);
        view.label(n, 3, 37, 129, () -> WardView.tr("integrations"), ListColours::dim, 0);
    }

    private String rateText(WardLogic.Row r) {
        return r.rate().equals("flat") ? WardView.str("flat") : r.rate();
    }

    /** #243: the run state as a status state (Running = working, Low power = waiting, No power / Off = stopped). */
    private StatusState runState() {
        return WardLogic.statusState(view.st(), false);
    }

    int secondsLeft() {
        return WardLogic.secondsLeft(view.s.get("e").getAsLong(), Math.max(1, view.s.get("draw").getAsLong()));
    }

    private final class TotalLine extends GuiElement<TotalLine> implements BackgroundRender {
        TotalLine(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            int ty = 14 + Math.min(9, rows().size()) * 10 + 2;
            double x = xMin(), y = yMin();
            r.rect(x + 4, y + ty - 1, 261, 1, ListColours.edge());
            Font font = r.font();
            // #111: no bold (it smears in the smooth font) and the list colours (white was lost on the light theme)
            WardView.drawFit(r, font, Component.literal(WardView.str("total")), x + 4, y + ty + 1, 150, ListColours.text(), 0, 1F);
            WardView.drawFit(r, font, Component.literal(NumberFormat.opt(view.cost())), x + 150, y + ty + 1, 115, ListColours.value(), 2, 1F);
        }
    }

    private final class BufferBar extends GuiElement<BufferBar> implements BackgroundRender {
        BufferBar(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double fill = view.s.get("m").getAsLong() <= 0 ? 0 : Math.min(1, view.s.get("e").getAsLong() / (double) view.s.get("m").getAsLong());
            FlatButton.track(r, xMin(), yMin(), xSize(), ySize()); // #211: the flat level bar
            if (fill > 0) r.rect(xMin() + 1, yMin() + 1, Math.max(1, Math.round((xSize() - 2) * fill)), ySize() - 2, fill < 0.5 ? 0xFFE0A040 : 0xFF46B35A);
        }
    }
}

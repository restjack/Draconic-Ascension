package dev.restjack.draconicascension.ward.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ward.WardLogic;
import dev.restjack.draconicascension.ward.client.WardView.Label;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import static dev.restjack.draconicascension.gadget.client.GadgetView.good;

import java.util.List;

/**
 * The Ward Crystal screen's Stats page (#667: moved out of {@link WardView}): the blocked-spawn spark line and the stat
 * rows.
 */
final class WardStatsTab {
    private final WardView view;

    WardStatsTab(WardView view) {
        this.view = view;
    }

    long blockedNow() {
        return view.running() ? view.heatTotal : 0;
    }

    void buildStats(GuiElement<?> root) {
        GuiElement<?> page = view.page(root, () -> WardView.tab == 3);
        GuiElement<?> big = FlatButton.box(page); // #211: flat boxes
        WardView.place(big, page, 24, 36, 90, 40);
        big.setTooltip(() -> List.of(WardView.tr("big"), WardView.tr(ChatFormatting.GRAY, "big.info1"), WardView.tr(ChatFormatting.GRAY, "big.info2")));
        view.label(big, 3, 3, 84, () -> WardView.tr("big.label"), ListColours::text, 0);
        WardView.place(new Label(big, () -> Component.literal(Long.toString(blockedNow())), () -> ListColours.value(), 0, 1.75F), big, 3, 12, 84, 16);
        view.label(big, 3, 30, 84, () -> WardView.tr("since", NumberFormat.shortNum(view.s.get("total").getAsLong())), ListColours::dim, 0);

        GuiElement<?> graph = FlatButton.box(page);
        WardView.place(graph, page, 118, 36, 175, 40);
        graph.setTooltip(() -> List.of(WardView.tr("graph"), WardView.tr(ChatFormatting.GRAY, "graph.info1"), WardView.tr(ChatFormatting.GRAY, "graph.info2")));
        Constraints.bind(new Spark(graph), graph);

        view.plain(page, 24, 80, 132, "by_mob");
        view.plain(page, 160, 80, 133, "by_chunk");
        GuiElement<?> fm = FlatButton.box(page), fc = FlatButton.box(page);
        WardView.place(fm, page, 24, 90, 132, 114);
        WardView.place(fc, page, 160, 90, 133, 114);
        view.label(fm, 4, 6, 124, () -> WardView.tr(view.running() ? "nothing_yet" : "not_running"), ListColours::dim, 0).setEnabled(() -> view.s.getAsJsonArray("mr").isEmpty() || !view.running());
        for (int i = 0; i < 10; i++) {
            WardView.place(new StatRow(fm, i, true), fm, 0, 2 + i * 11, 132, 11);
            WardView.place(new StatRow(fc, i, false), fc, 0, 2 + i * 11, 133, 11);
        }
    }

    private final class Spark extends GuiElement<Spark> implements BackgroundRender {
        Spark(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            JsonArray sp = view.s.getAsJsonArray("spark");
            if (sp.size() < 2) return;
            double x0 = xMin(), y0 = yMin(), w = xSize(), h = ySize();
            // the graph changes only with a new "spark" array (or when the window moves): drawn into a texture then
            int tw = (int) w + 1, th = (int) h + 1;
            if (view.sparkFrom != sp || view.sparkX != x0 || view.sparkY != y0 || WardView.SPARK.w != tw || WardView.SPARK.h != th) {
                view.sparkFrom = sp;
                view.sparkX = x0;
                view.sparkY = y0;
                graph(WardView.SPARK.begin((int) x0, (int) y0, tw, th), sp, x0, y0, w, h);
                WardView.SPARK.upload();
            }
            WardView.SPARK.draw(r, (int) x0, (int) y0, tw, th);
            WardView.drawFit(r, r.font(), WardView.str("graph.30"), x0 + w - 40, y0 + 2, 36, ListColours.dim(), 2, 1F);
        }

        private void graph(WardMapTab.Layer r, JsonArray sp, double x0, double y0, double w, double h) {
            int max = 1;
            for (JsonElement e : sp) max = Math.max(max, e.getAsInt());
            double top = max * 1.1;
            int n = sp.size();
            double prevY = 0;
            for (int px = 0; px < (int) (w - 6); px++) {
                double f = px / (w - 6) * (n - 1);
                int i = (int) Math.floor(f);
                double v = sp.get(i).getAsInt() + (i + 1 < n ? (sp.get(i + 1).getAsInt() - sp.get(i).getAsInt()) * (f - i) : 0);
                double py = y0 + h - 4 - v / top * (h - 12);
                r.rect(x0 + 2 + px, py, 1, y0 + h - 3 - py, 0x2E7FD8FF);
                double a = px == 0 ? py : prevY;
                r.rect(x0 + 2 + px, Math.min(a, py), 1, Math.abs(a - py) + 1, ListColours.value());
                prevY = py;
            }
            double ly = y0 + h - 4 - sp.get(n - 1).getAsInt() / top * (h - 12);
            r.rect(x0 + w - 5.5, ly - 1.5, 3, 3, 0xFFFFFFFF);
        }
    }

    private final class StatRow extends GuiElement<StatRow> implements BackgroundRender {
        private final int index;
        private final boolean mob;

        StatRow(@NotNull GuiParent<?> parent, int index, boolean mob) {
            super(parent);
            this.index = index;
            this.mob = mob;
            setEnabled(() -> view.running() && index < view.s.getAsJsonArray(mob ? "mr" : "cr").size());
            setTooltip(this::tip);
        }

        private JsonArray row() {
            return view.s.getAsJsonArray(mob ? "mr" : "cr").get(index).getAsJsonArray();
        }

        private List<Component> tip() {
            JsonArray a = row();
            if (mob) {
                int v = a.get(1).getAsInt();
                return List.of(Component.literal(WardSpawnsTab.typeName(a.get(0).getAsString())), WardView.tr(ChatFormatting.GRAY, "rate", v),
                        WardView.tr(ChatFormatting.GRAY, "share_of", Math.round(100.0 * v / Math.max(1, blockedNow()))));
            }
            int dx = a.get(0).getAsInt(), dz = a.get(1).getAsInt();
            return List.of(WardView.tr("chunk", view.s.get("cx").getAsInt() + dx, view.s.get("cz").getAsInt() + dz), Component.literal(view.mapTab.biomeName(dx, dz)).withStyle(ChatFormatting.GRAY),
                    WardView.tr(ChatFormatting.GRAY, "chunk_click"));
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (mob || !isMouseOver() || button != 0) return false;
            WardView.click();
            JsonArray a = row();
            int dx = a.get(0).getAsInt(), dz = a.get(1).getAsInt();
            WardView.tab = 0;
            view.marked = WardLogic.key(dx, dz);
            view.say("good", "msg.chunk_marked", view.s.get("cx").getAsInt() + dx, view.s.get("cz").getAsInt() + dz, a.get(2).getAsInt());
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            JsonArray a = row();
            double x = xMin(), y = yMin();
            Font font = r.font();
            if (mob) {
                int v = a.get(1).getAsInt(), top = view.s.getAsJsonArray("mr").get(0).getAsJsonArray().get(1).getAsInt();
                WardView.drawFit(r, font, WardSpawnsTab.typeName(a.get(0).getAsString()), x + 3, y + 1, 60, ListColours.text(), 0);
                r.rect(x + 64, y + 2, Math.max(1, v / (double) Math.max(1, top) * 40), 6, ListColours.value());
                WardView.drawFit(r, font, Integer.toString(v), x + 106, y + 1, 23, ListColours.text(), 2);
            } else {
                if (isMouseOver()) r.rect(x, y, xSize(), ySize(), ListColours.hover());
                WardView.drawFit(r, font, (view.s.get("cx").getAsInt() + a.get(0).getAsInt()) + ", " + (view.s.get("cz").getAsInt() + a.get(1).getAsInt()), x + 3, y + 1, 78, ListColours.text(), 0);
                WardView.drawFit(r, font, WardView.str("per_min", a.get(2).getAsInt()), x + 82, y + 1, 46, ListColours.value(), 2);
            }
        }
    }
}

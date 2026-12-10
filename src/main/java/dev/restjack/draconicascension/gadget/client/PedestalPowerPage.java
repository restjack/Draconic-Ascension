package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.ChannelList;
import dev.restjack.draconicascension.ui.ChannelPicker;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.SlotRole;
import dev.restjack.draconicascension.ui.StatRows;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.pedestal.PedestalHistory;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.restjack.draconicascension.gadget.client.PedestalBase.jl;
import static dev.restjack.draconicascension.gadget.client.PedestalBase.js;

/**
 * Power page: the buffer, crystal / cable and Rift / Battery input shown apart (both feed at once), the Rift channel
 * picker, the Battery slot ({@link SlotRole#BATTERY}, #124: the item is drained to power the pedestal; click an empty slot: your fullest OP item goes in; click a full one: it comes out; hoppers
 * still work), what openings cost, and the last 60 s.
 * <p>
 * #214 (#196): the numbers are a stats card ({@link StatRows}: names left, values right), a flat slot, the costs on a
 * flat box, the graph on the list box with its colours readable on both themes.
 */
final class PedestalPowerPage {
    private final PedestalView v;

    PedestalPowerPage(PedestalView v) {
        this.v = v;
    }

    void build(GuiElement<?> page) {
        var bar = v.tk.createEnergyBar(page, null);
        bar.bar().setEnergy(() -> v.l("e")).setCapacity(() -> Math.max(1L, v.l("m")));
        GadgetView.place(bar.container(), page, 0, 2, 14, 164);
        // #214: a stats card, names left and values right
        GadgetView.place(StatRows.create(page, this::rows).setTooltip(this::rowsTip), page, 20, 0, 268, StatRows.height(4));
        GuiButton ch = v.textButton(page, this::chanText, this::pickChannel, () -> cycleChannel(-1), this::chanTip);
        GadgetView.place(ch, page, 20, 52, 150, 14);
        GadgetView.place(new CapSlot(page), page, 176, 50, 18, 18);
        GadgetView.place(v.label(page, this::capLine, Align.LEFT).setTooltip(this::capTip), page, 198, 50, 90, 9);
        GadgetView.place(v.label(page, () -> PointText.dim(v.tr(v.b("cap") ? "cap.click_out" : "cap.click_in")), Align.LEFT)
                .setTooltip(this::capTip), page, 198, 60, 90, 9);
        v.box(page, 20, 72, 268, 44).setTooltip(v.tip("costs"));
        for (int k = 0; k < 4; k++) {
            int line = k;
            GadgetView.place(new com.brandon3055.brandonscore.client.gui.modular.elements.GuiText(page, () -> cost(line)).setTextColour(ListColours::text)
                    .setShadow(false).setAlignment(Align.LEFT).setTrim(true).setTooltip(v.tip("costs")), page, 25, 75 + k * 10, 258, 9);
        }
        GadgetView.place(new Graph(page), page, 20, 120, 268, 46);
    }

    // ------------------------------------------------------------------ text

    /** #214: the stats card's rows: the buffer, crystal and cable, Rift, Battery. */
    private List<StatRows.Row> rows() {
        long in = v.l("in"), rift = v.l("inr"), cap = v.l("inc"), crystal = Math.max(0, in - rift - cap);
        return List.of(
                StatRows.row(v.tr("pw.buffer"), Component.literal(NumberFormat.shortNum(v.l("e")) + " / " + NumberFormat.op(v.l("m")) + " ("
                        + PedestalHistory.percent(v.l("e"), v.l("m")) + "%)"), ListColours.value()),
                StatRows.row(v.tr("pw.crystal"), v.tr(dev.restjack.draconicascension.ui.Plural.key("pw.crystal.value", v.i("links")), NumberFormat.opt(crystal), v.i("links"))),
                StatRows.row(v.tr("pw.rift.row"), Component.literal(NumberFormat.opt(rift))),
                StatRows.row(v.tr("pw.battery.row"), Component.literal(NumberFormat.opt(cap))));
    }

    private List<Component> rowsTip() {
        return List.of(v.tr("pw.buffer"), v.tr("pw.buffer.info").withStyle(ChatFormatting.GRAY),
                v.tr("pw.crystal"), v.tr("pw.crystal.info").withStyle(ChatFormatting.GRAY),
                v.tr("pw.rift"), v.tr("pw.rift.info").withStyle(ChatFormatting.GRAY));
    }

    private Component cost(int k) {
        return switch (k) {
            case 0 -> v.tr("costs.open", NumberFormat.full(v.l("base")), NumberFormat.full(v.l("pb")));
            case 1 -> v.tr(v.b("cross") ? "costs.cross" : "costs.cross.no", trimDouble(v.s.has("xm") ? v.s.get("xm").getAsDouble() : 4));
            case 2 -> v.tr("costs.hold", NumberFormat.full(v.l("holdcost")));
            default -> v.tr("costs.time", NumberFormat.duration(v.i("secs")));
        };
    }

    private static String trimDouble(double d) {
        return d == Math.rint(d) ? Long.toString((long) d) : String.format(Locale.ROOT, "%.1f", d);
    }

    private Component chanText() {
        String n = v.str("chn");
        return n.isEmpty() ? v.tr("channel.none") : Component.literal(n);
    }

    private List<Component> chanTip() {
        return GadgetView.withHints(List.of(v.tr("channel.title"), chanText().copy().withStyle(GadgetView.value()), v.tr("channel.info").withStyle(ChatFormatting.GRAY)),
                KeyHints.of().click(ChannelList.P_OPEN).rightClick(KeyHints.BACK));
    }

    /** Click on the channel button: the shared channel list (#93, #156), with "No channel" first. */
    private void pickChannel() {
        if (!v.editable()) return;
        ChannelPicker.open(v.tr("channel.title"), v.arr("chans"), v.str("ch"), row -> setChannel(js(row, "id"), js(row, "n")));
    }

    /** Right-click: one step back through no channel and the channels the owner may draw from. */
    private void cycleChannel(int d) {
        if (!v.editable()) return;
        List<String> ids = new ArrayList<>();
        ids.add("");
        List<String> names = new ArrayList<>();
        names.add(v.tr("channel.none").getString());
        for (JsonObject c : PedestalBase.objects(v.arr("chans"))) {
            ids.add(js(c, "id"));
            names.add(js(c, "n"));
        }
        int at = Math.max(0, ids.indexOf(v.str("ch")));
        int next = Math.floorMod(at + d, ids.size());
        if (ids.size() == 1) {
            v.say("channel.no_channels");
            return;
        }
        setChannel(ids.get(next), next == 0 ? "" : names.get(next));
    }

    private void setChannel(String id, String name) {
        JsonObject m = new JsonObject();
        m.addProperty("v", id);
        v.send("ch", m);
        v.say("channel", id.isEmpty() ? v.tr("channel.none").getString() : name);
    }

    private JsonObject capItem() {
        return v.s.has("capi") ? v.s.getAsJsonObject("capi") : null;
    }

    private Component capLine() {
        JsonObject c = capItem();
        if (c == null) return v.tr("cap.empty");
        return v.tr("cap.charge", NumberFormat.shortNum(jl(c, "e")), NumberFormat.shortNum(jl(c, "m")));
    }

    /** "Battery: feeds the buffer", the item, what it does, what Battery means (#124, STYLE-GUIDE "Slots"). */
    private List<Component> capTip() {
        List<Component> tip = new ArrayList<>();
        tip.add(Component.translatable(SlotRole.BATTERY.lineKey(), v.tr("cap.effect")));
        JsonObject c = capItem();
        if (c != null) {
            tip.add(Component.literal(js(c, "n")).withStyle(GadgetView.value()));
            tip.add(Component.literal(NumberFormat.full(jl(c, "e")) + " / " + NumberFormat.fullOp(jl(c, "m"))).withStyle(ChatFormatting.GOLD));
        }
        tip.add(v.tr("cap.info").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable(SlotRole.BATTERY.infoKey()).withStyle(ChatFormatting.GRAY));
        return tip;
    }

    private void capClick() {
        if (!v.editable()) return;
        if (v.b("cap")) {
            v.send("capout");
            v.say("cap_taking");
        } else {
            v.send("capin");
            v.say("cap_looking");
        }
    }

    // ------------------------------------------------------------------ elements

    private final class CapSlot extends GuiElement<CapSlot> implements BackgroundRender {
        CapSlot(GuiElement<?> parent) {
            super(parent);
            setTooltip(PedestalPowerPage.this::capTip);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver() || button != 0) return false;
            capClick();
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            FlatButton.slot(r, xMin(), yMin()); // #214: the flat slot
            JsonObject c = capItem();
            if (c == null) r.texRect(GadgetView.icon(SlotRole.BATTERY::icon).get(), xMin() + 1, yMin() + 1, 16, 16); // the shared Battery icon (#124)
            if (c != null) {
                r.renderItem(v.stack(js(c, "id")), xMin() + 1, yMin() + 1);
                long e = jl(c, "e"), m = jl(c, "m");
                if (m > 0) {
                    r.rect(xMin() + 2, yMin() + 15, 14, 1, 0xFF333333);
                    r.rect(xMin() + 2, yMin() + 15, Math.max(1, 14 * Math.min(1, e / (double) m)), 1, 0xFF55E055);
                }
            }
            if (isMouseOver()) r.rect(xMin() + 1, yMin() + 1, 16, 16, ListColours.hover());
        }
    }

    /** The last 60 s: input per second as violet bars, the buffer % as a cyan line; oldest left. */
    private final class Graph extends GuiElement<Graph> implements BackgroundRender {
        Graph(GuiElement<?> parent) {
            super(parent);
            setTooltip(() -> List.of(v.tr("graph"), v.tr("graph.info").withStyle(ChatFormatting.GRAY)));
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            double x = xMin(), y = yMin(), w = xSize(), h = ySize();
            FlatButton.track(r, x, y, w, h); // #214: the list box colours, rounded
            JsonArray hi = v.arr("hi"), hp = v.arr("hp");
            int n = Math.min(hi.size(), hp.size());
            int dim = ListColours.dim();
            int line = ListColours.on(0xFF40E0F0), bars = ListColours.on(0xFF9050E0); // #209: readable on the light box
            if (n == 0 || v.i("hn") == 0) {
                r.drawString(v.tr(v.loaded ? "graph.wait" : "rows.loading").getString(), x + 4, y + 4, dim, false);
                return;
            }
            long max = 1;
            for (int k = 0; k < n; k++) max = Math.max(max, hi.get(k).getAsLong());
            double colW = (w - 4) / n, base = y + h - 2, top = h - 14;
            int first = n - Math.min(n, v.i("hn"));
            for (int k = first; k < n; k++) {
                double bh = top * hi.get(k).getAsLong() / max;
                if (bh > 0) r.rect(x + 2 + k * colW, base - bh, Math.max(1, colW - 0.5), bh, bars);
            }
            for (int k = Math.max(first, 1); k < n; k++) {
                double y0 = base - top * hp.get(k - 1).getAsInt() / 100.0, y1 = base - top * hp.get(k).getAsInt() / 100.0;
                double x0 = x + 2 + (k - 0.5) * colW;
                r.rect(x0, Math.min(y0, y1), colW, Math.max(1, Math.abs(y1 - y0)), line);
            }
            r.drawString(v.tr("graph.scale", NumberFormat.shortNum(max)).getString(), x + 4, y + 3, ListColours.on(0xFFB090F0), false);
            String span = v.tr("graph.span").getString();
            r.drawString(span, x + w - 4 - r.font().width(span), y + 3, line, false);
        }
    }
}

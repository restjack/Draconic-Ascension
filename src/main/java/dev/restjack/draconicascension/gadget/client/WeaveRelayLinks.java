package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.ScrollMark;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.weave.WeaveSides;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * #214: a Relay's page (style guide 1b, the flat look): the heading with the link count, what a Relay does, and its
 * links in a flat list of 18 px rows (the linked crystal, how far, its name; red when the link can't carry), with
 * the range under it.
 * <p>
 * #239: the description and the range line wrap to as many lines as they need and the list moves down under the
 * description ({@link RelayLayout}); with taller text the list shows fewer rows and scrolls.
 * <p>
 * #669: a block with a built-in crystal linked to the Relay (a Ward Crystal, a quarry's crystal) shows under the
 * crystal links as a row with the block, then one row per fixed port: its colour, its name, which way it goes and
 * whether it is on. Click a port to turn it on or off, right-click for the next colour (sneak: the one before);
 * shift-click the block's row to unlink it.
 */
final class WeaveRelayLinks extends GuiElement<WeaveRelayLinks> implements BackgroundRender {
    private final WeaveView view;
    static final int HEAD_H = RelayLayout.HEAD_H, TEXT_Y = RelayLayout.TEXT_Y, RH = RelayLayout.RH;
    private int scroll, shown = RelayLayout.MAX_ROWS;
    /** Where the list box starts, from the last frame (the description's height decides it). */
    private double boxTop = -1, lastMx, lastMy;

    WeaveRelayLinks(WeaveView view, @NotNull GuiParent<?> parent) {
        super(parent);
        this.view = view;
        setTooltip(this::tip);
    }

    /**
     * One list row: a crystal link ({@code bi} -1), a built-in block's row ({@code port} -1) or one of its ports.
     * {@code o} is the link, the block or the port.
     */
    /** {@code id}: the built-in block's row id from the server (#685: a click names the block by it, not by its place). */
    record Row(JsonObject o, int bi, int port, int id) {}

    private List<Row> rows() {
        List<Row> l = new ArrayList<>();
        if (view.s.has("lk")) for (JsonElement e : view.s.getAsJsonArray("lk")) l.add(new Row(e.getAsJsonObject(), -1, -1, -1));
        if (view.s.has("bi")) {
            int i = 0;
            for (JsonElement e : view.s.getAsJsonArray("bi")) {
                JsonObject b = e.getAsJsonObject();
                int id = b.has("id") ? b.get("id").getAsInt() : -1;
                l.add(new Row(b, i, -1, id));
                int k = 0;
                for (JsonElement p : b.getAsJsonArray("ports")) l.add(new Row(p.getAsJsonObject(), i, k++, id));
                i++;
            }
        }
        return l;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (!isMouseOver()) return false;
        scroll = Math.max(0, Math.min(Math.max(0, rows().size() - shown), scroll - (int) Math.signum(sy)));
        return true;
    }

    /** The row under the mouse, or null. */
    private Row rowAt(double mx, double my) {
        if (boxTop < 0 || mx < xMin() || mx > xMax()) return null;
        int k = (int) Math.floor((my - boxTop - 1) / RH);
        if (my < boxTop + 1 || k < 0 || k >= shown) return null;
        List<Row> l = rows();
        return scroll + k < l.size() ? l.get(scroll + k) : null;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        Row row = rowAt(mx, my);
        if (row == null || row.bi < 0 || !view.mayEdit()) return false;
        JsonObject m = new JsonObject();
        m.addProperty("id", row.id); // #685
        if (row.port < 0) { // the block's row: shift-click unlinks it
            if (button != 0 || !GadgetView.shift()) return false;
            view.send("bunlink", m);
        } else {
            m.addProperty("k", row.port);
            if (button == 0) view.send("bon", m);
            else if (button == 1) {
                m.addProperty("d", GadgetView.shift() ? -1 : 1);
                view.send("bcol", m);
            } else return false;
        }
        UiSounds.Client.click();
        return true;
    }

    private List<Component> tip() {
        Row row = rowAt(lastMx, lastMy);
        if (row == null || row.bi < 0) return view.linksTip();
        JsonObject o = row.o;
        if (row.port < 0) {
            List<Component> t = new ArrayList<>(List.of(blockName(o), view.tk.translate("builtin.head.info").withStyle(ChatFormatting.GRAY),
                    view.tk.translate("relay.dist", o.get("d").getAsInt()).withStyle(ChatFormatting.GRAY)));
            if (!o.get("p").getAsString().isEmpty()) t.add(Component.literal(o.get("p").getAsString()).withStyle(ChatFormatting.DARK_GRAY));
            Component bad = problem(o);
            if (bad != null) t.add(bad.copy().withStyle(ChatFormatting.RED));
            t.addAll(GadgetView.hints(KeyHints.of().shiftClick(WeaveView.HK + "builtin.hint.unlink")));
            return t;
        }
        String key = o.get("k").getAsString();
        int type = o.get("t").getAsInt(), dir = o.get("dir").getAsInt();
        boolean on = o.get("on").getAsBoolean();
        List<Component> t = new ArrayList<>(List.of(Component.translatable(key), Component.translatable(key + ".info").withStyle(ChatFormatting.GRAY),
                way(type, dir).copy().withStyle(ChatFormatting.GRAY)));
        t.add(on ? view.tk.translate("builtin.port.on", view.colourLabel(o.get("c").getAsInt())).withStyle(GadgetView.value())
                : view.tk.translate("builtin.port.off").withStyle(ChatFormatting.GRAY));
        if (on && o.get("broken").getAsBoolean()) t.add(view.tk.translate("builtin.port.broken").withStyle(ChatFormatting.RED));
        else if (on && o.get("lone").getAsBoolean()) t.add(view.tk.translate("builtin.port.lone").withStyle(ChatFormatting.GOLD));
        t.addAll(GadgetView.hints(KeyHints.of().click(WeaveView.HK + "builtin.hint.toggle").rightClick(WeaveView.HK + "builtin.hint.colour")
                .shiftRightClick(WeaveView.HK + "builtin.hint.colour_back")));
        return t;
    }

    /** "Redstone to the Weave" / "Items from the Weave". */
    private Component way(int type, int dir) {
        return view.tk.translate(dir == WeaveSides.IN ? "builtin.gives" : "builtin.takes", view.typeWord(type));
    }

    private Component blockName(JsonObject o) {
        String b = o.get("b").getAsString();
        return b.isEmpty() ? view.tk.translate(o.get("loaded").getAsBoolean() ? "links.gone" : "links.unloaded") : Component.translatable(b);
    }

    /** Why a built-in block's ports carry nothing now, or null when they can. */
    private Component problem(JsonObject o) {
        if (!o.get("sw").getAsBoolean()) return view.tk.translate("builtin.switch_off");
        if (!o.get("loaded").getAsBoolean()) return view.tk.translate("links.unloaded");
        return o.get("ok").getAsBoolean() ? null : view.tk.translate("builtin.not_linked");
    }

    @Override
    public void renderBackground(GuiRender r, double mx, double my, float pt) {
        double x = xMin(), y = yMin(), w = xSize();
        lastMx = mx;
        lastMy = my;
        int text = FlatButton.text(true);
        r.drawString(view.tk.translate("links", view.i("links"), view.i("lmax")).getString(), x + 2, y + 4, text, false);
        r.rect(x, y + HEAD_H + 1, w, 1, FlatButton.divider());
        Component what = view.tk.translate("relay.what"), range = view.tk.translate("relay.range", view.i("range"));
        int descLines = r.font().split(what, (int) w - 4).size(), rangeLines = r.font().split(range, (int) w - 4).size();
        shown = RelayLayout.rows((int) ySize(), descLines, rangeLines);
        r.drawWordWrap(what, x + 2, y + TEXT_Y + 2, (int) w - 4, text);
        double by = y + RelayLayout.boxY(descLines), bh = RelayLayout.boxH(shown);
        boxTop = by;
        FlatButton.rounded(r, x, by, w, bh, ListColours.bg(), ListColours.edge());
        List<Row> l = rows();
        int dim = ListColours.dim();
        if (l.isEmpty()) {
            r.drawString(view.tk.translate("links.none").getString(), x + 4, by + 1 + PointText.ROW_TEXT, ListColours.on(0xFFFFD040), false);
            r.drawWordWrap(view.tk.translate("relay.link_how"), x + 4, by + 1 + RH + 2, (int) w - 8, dim);
        } else {
            scroll = Math.max(0, Math.min(scroll, Math.max(0, l.size() - shown)));
            for (int k = 0; k < shown && scroll + k < l.size(); k++) {
                Row row = l.get(scroll + k);
                double ry = by + 1 + k * RH, ty = ry + PointText.ROW_TEXT;
                if (row.bi < 0) linkRow(r, row.o, x, ty, w, dim);
                else if (row.port < 0) blockRow(r, row.o, x, ty, w, dim);
                else portRow(r, row.o, x, ry, ty, w, dim);
                if (k > 0 && row.port < 0) r.rect(x + 4, ry, w - 8, 1, (ListColours.edge() & 0xFFFFFF) | 0x40000000);
            }
            ScrollMark.drawFlat(r, x + w - 3, by + 1, RH, shown, l.size(), scroll);
        }
        r.drawWordWrap(range, x + 2, y + RelayLayout.rangeY(descLines, shown), (int) w - 4, dim); // #239: wraps, not trimmed
    }

    private void linkRow(GuiRender r, JsonObject o, double x, double ty, double w, int dim) {
        boolean ok = o.get("ok").getAsBoolean();
        String b = o.get("b").getAsString(), n = o.get("n").getAsString();
        String name = b.isEmpty() ? view.tk.translate(o.get("loaded").getAsBoolean() ? "links.gone" : "links.unloaded").getString()
                : Component.translatable(b).getString();
        int colour = ok ? ListColours.text() : ListColours.on(0xFFFF6060);
        String far = view.tk.translate("relay.dist", o.get("d").getAsInt()).getString();
        int fw = r.font().width(far);
        PointText.drawTrim(r, name, x + 6, ty, 130, colour);
        if (!n.isEmpty()) PointText.drawTrim(r, "\"" + n + "\"", x + 140, ty, w - 140 - fw - 12, dim);
        r.drawString(far, x + w - 8 - fw, ty, dim, false);
    }

    /** #669: the built-in block's row: its name, "built-in crystal" (or why it carries nothing), how far. */
    private void blockRow(GuiRender r, JsonObject o, double x, double ty, double w, int dim) {
        Component bad = problem(o);
        int colour = bad == null ? ListColours.text() : ListColours.on(0xFFFF6060);
        String far = view.tk.translate("relay.dist", o.get("d").getAsInt()).getString();
        int fw = r.font().width(far);
        PointText.drawTrim(r, blockName(o).getString(), x + 6, ty, 130, colour);
        PointText.drawTrim(r, (bad == null ? view.tk.translate("builtin.head") : bad).getString(), x + 140, ty, w - 140 - fw - 12, dim);
        r.drawString(far, x + w - 8 - fw, ty, dim, false);
    }

    /** #669: one port: its colour (grey when off), name, which way it goes, and On / Off on the right. */
    private void portRow(GuiRender r, JsonObject o, double x, double ry, double ty, double w, int dim) {
        boolean on = o.get("on").getAsBoolean(), bad = on && o.get("broken").getAsBoolean();
        FlatButton.swatchBox(r, x + 14, ry + 4, 9, on ? WeaveView.dyeRgb(o.get("c").getAsInt()) : 0x606060);
        String state = view.tk.translate(on ? "builtin.on" : "builtin.off").getString();
        int sw = r.font().width(state);
        PointText.drawTrim(r, Component.translatable(o.get("k").getAsString()).getString(), x + 28, ty, 100, on ? ListColours.text() : dim);
        PointText.drawTrim(r, way(o.get("t").getAsInt(), o.get("dir").getAsInt()).getString(), x + 140, ty, w - 140 - sw - 12, dim);
        r.drawString(state, x + w - 8 - sw, ty, bad ? ListColours.on(0xFFFF6060) : on ? ListColours.value() : dim, false);
    }
}

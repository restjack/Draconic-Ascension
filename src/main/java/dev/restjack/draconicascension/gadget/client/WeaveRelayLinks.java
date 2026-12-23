package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.ScrollMark;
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
 */
final class WeaveRelayLinks extends GuiElement<WeaveRelayLinks> implements BackgroundRender {
    private final WeaveView view;
    static final int HEAD_H = RelayLayout.HEAD_H, TEXT_Y = RelayLayout.TEXT_Y, RH = RelayLayout.RH;
    private int scroll, shown = RelayLayout.MAX_ROWS;

    WeaveRelayLinks(WeaveView view, @NotNull GuiParent<?> parent) {
        super(parent);
        this.view = view;
        setTooltip(view::linksTip);
    }

    private List<JsonObject> links() {
        List<JsonObject> l = new ArrayList<>();
        if (view.s.has("lk")) for (JsonElement e : view.s.getAsJsonArray("lk")) l.add(e.getAsJsonObject());
        return l;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (!isMouseOver()) return false;
        scroll = Math.max(0, Math.min(Math.max(0, links().size() - shown), scroll - (int) Math.signum(sy)));
        return true;
    }

    @Override
    public void renderBackground(GuiRender r, double mx, double my, float pt) {
        double x = xMin(), y = yMin(), w = xSize();
        int text = FlatButton.text(true);
        r.drawString(view.tk.translate("links", view.i("links"), view.i("lmax")).getString(), x + 2, y + 4, text, false);
        r.rect(x, y + HEAD_H + 1, w, 1, FlatButton.divider());
        Component what = view.tk.translate("relay.what"), range = view.tk.translate("relay.range", view.i("range"));
        int descLines = r.font().split(what, (int) w - 4).size(), rangeLines = r.font().split(range, (int) w - 4).size();
        shown = RelayLayout.rows((int) ySize(), descLines, rangeLines);
        r.drawWordWrap(what, x + 2, y + TEXT_Y + 2, (int) w - 4, text);
        double by = y + RelayLayout.boxY(descLines), bh = RelayLayout.boxH(shown);
        FlatButton.rounded(r, x, by, w, bh, ListColours.bg(), ListColours.edge());
        List<JsonObject> l = links();
        int dim = ListColours.dim();
        if (l.isEmpty()) {
            r.drawString(view.tk.translate("links.none").getString(), x + 4, by + 1 + PointText.ROW_TEXT, ListColours.on(0xFFFFD040), false);
            r.drawWordWrap(view.tk.translate("relay.link_how"), x + 4, by + 1 + RH + 2, (int) w - 8, dim);
        } else {
            scroll = Math.max(0, Math.min(scroll, Math.max(0, l.size() - shown)));
            for (int k = 0; k < shown && scroll + k < l.size(); k++) {
                JsonObject o = l.get(scroll + k);
                double ry = by + 1 + k * RH, ty = ry + PointText.ROW_TEXT;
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
                if (k > 0) r.rect(x + 4, ry, w - 8, 1, (ListColours.edge() & 0xFFFFFF) | 0x40000000);
            }
            ScrollMark.drawFlat(r, x + w - 3, by + 1, RH, shown, l.size(), scroll);
        }
        r.drawWordWrap(range, x + 2, y + RelayLayout.rangeY(descLines, shown), (int) w - 4, dim); // #239: wraps, not trimmed
    }
}

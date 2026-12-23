package dev.restjack.draconicascension.ward.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ward.WardLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import static dev.restjack.draconicascension.gadget.client.GadgetView.good;

import java.util.ArrayList;
import java.util.List;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * The Ward Crystal screen's Wards page (#667: moved out of {@link WardView}): every ward of the owner's crystals, with
 * copy, paste and reset.
 */
final class WardWardsTab {
    private final WardView view;

    WardWardsTab(WardView view) {
        this.view = view;
    }

    void buildWards(GuiElement<?> root) {
        GuiElement<?> page = view.page(root, () -> WardView.tab == 5);
        // #86: copy / paste / pattern / reset moved to the Settings window; the list starts at the top

        // columns match WardRow (row x = frame x + 1 = 25); #276: WardColumns keeps them apart
        String[] cols = {"wcol.pos", "wcol.tier", "wcol.chunks", "wcol.draw", "wcol.state"};
        for (int i = 0; i < cols.length; i++) {
            int c = i;
            view.label(page, WardColumns.headerX(c), WardView.WARDS_HEADER_Y, WardColumns.w(c), () -> WardView.tr(cols[c]), () -> Palette.BG.text(), WardColumns.right(c) ? 2 : 0);
        }
        GuiElement<?> frame = FlatButton.box(page);
        WardView.place(frame, page, WardColumns.FRAME_X, 46, WardColumns.FRAME_W, 2 + 12 * 11); // whole rows (#206 style)
        frame.setTooltip(() -> List.of(WardView.tr("wlist"), WardView.tr(ChatFormatting.GRAY, "wlist.info1"), WardView.tr(ChatFormatting.GRAY, "wlist.info2")));
        view.wardRows = new GuiList<Integer>(frame).setDisplayBuilder((parent, i) -> new WardRow(parent, i)).setItemSpacing(0);
        Constraints.bind(view.wardRows, frame, 1);
        view.label(frame, 4, 6, 250, () -> WardView.tr(view.wl == null ? "loading" : "wlist.none"), ListColours::dim, 0).setEnabled(() -> view.wardRows.getList().isEmpty());
        // #283: the flat bar inside the list frame at its right edge, as Ward Spawns (#280); it sat right of the frame
        var scroll = FlatButton.scrollBar(page, Axis.Y);
        WardView.place(scroll.container(), page, WardColumns.BAR_X, 46, WardColumns.BAR_W, 2 + 12 * 11);
        scroll.slider().setSliderState(view.wardRows.scrollState()).setScrollableElement(view.wardRows);

        view.label(page, 24, 183, 200, this::totalsLine, () -> Palette.BG.text(), 0)
                .setTooltip(() -> List.of(WardView.tr("wtotal"), WardView.tr(ChatFormatting.GRAY, "wtotal.info")));
        view.label(page, 226, 183, 67, () -> WardView.tr("overlaps", view.wl == null ? 0 : view.wl.get("ov").getAsInt()),
                () -> view.wl != null && view.wl.get("ov").getAsInt() > 0 ? WardView.th("amber") : WardView.th("good"), 2)
                .setTooltip(() -> List.of(WardView.tr("overlaps.tip"), WardView.tr(ChatFormatting.GRAY, "overlaps.info1"), WardView.tr(ChatFormatting.GRAY, "overlaps.info2")));
        view.label(page, 24, 195, 269, () -> WardView.tr("wlist.foot"), () -> WardView.th("dim"), 0);
    }

    private JsonArray wardArray() {
        return view.wl == null ? new JsonArray() : view.wl.getAsJsonArray("l");
    }

    void refreshWardRows() {
        if (view.wardRows == null) return;
        int n = wardArray().size();
        if (view.wardRows.getList().size() == n) return;
        view.wardRows.getList().clear();
        for (int i = 0; i < n; i++) view.wardRows.getList().add(i);
        view.wardRows.markDirty();
    }

    Component clipLine() {
        if (!view.s.has("clip")) return WardView.tr("clip.empty");
        JsonObject c = view.s.getAsJsonObject("clip");
        return WardView.tr("clip.has", c.get("n").getAsInt(), WardView.tierOf(c), WardMapTab.at(c));
    }

    private Component totalsLine() {
        JsonArray a = wardArray();
        int chunks = 0;
        long draw = 0;
        for (JsonElement e : a) {
            chunks += e.getAsJsonObject().get("n").getAsInt();
            draw += e.getAsJsonObject().get("d").getAsLong();
        }
        return WardView.tr(dev.restjack.draconicascension.ui.Plural.key("wtotals", a.size()), a.size(), chunks, NumberFormat.shortNum(draw));
    }

    void copy() {
        if (!view.loaded) {
            view.say(ScreenKit.loading());
            return;
        }
        view.say("good", "msg.copied", view.warded.size());
        view.send("copy");
    }

    void paste() {
        if (!view.loaded) {
            view.say(ScreenKit.loading());
            return;
        }
        if (!view.s.has("clip")) {
            view.say("bad", "msg.clip_empty");
            return;
        }
        if (!view.editable()) return;
        view.say("good", WardView.pastePattern ? "msg.pasting_pattern" : "msg.pasting");
        JsonObject m = new JsonObject();
        m.addProperty("pattern", WardView.pastePattern);
        view.send("paste", m);
    }

    void resetAll() {
        if (!view.editable()) return;
        view.say("amber", "msg.reset_done");
        view.send("reset");
    }

    /** One crystal: [eye] position · tier · chunks used / budget · OP/t · status. Click = Locate (30 s). */
    private final class WardRow extends GuiElement<WardRow> implements BackgroundRender {
        private final int index;

        WardRow(@NotNull GuiParent<?> parent, int index) {
            super(parent);
            this.index = index;
            constrain(HEIGHT, literal(12)); // #211: a little roomier
            setTooltip(this::tip);
            setTooltipDelay(5);
        }

        private JsonObject row() {
            JsonArray a = wardArray();
            return index < a.size() ? a.get(index).getAsJsonObject() : null;
        }

        private List<Component> tip() {
            JsonObject o = row();
            if (o == null) return List.of();
            List<Component> l = new ArrayList<>();
            l.add(WardView.tr(ChatFormatting.LIGHT_PURPLE, "other.named", WardView.tierOf(o), WardMapTab.at(o)));
            l.add(WardView.tr(ChatFormatting.GRAY, "wrow.owner", o.get("o").getAsString()));
            l.add(WardView.tr(ChatFormatting.GRAY, "wrow.use", o.get("n").getAsInt(), o.get("b").getAsInt(), NumberFormat.shortNum(o.get("d").getAsLong())));
            l.add(StatusBox.paint(Component.literal(WardMapTab.stateWord(o.get("st").getAsInt())), WardLogic.statusState(o.get("st").getAsInt(), false))); // #243
            if (o.get("self").getAsBoolean()) l.add(WardView.tr(ChatFormatting.YELLOW, "wrow.self"));
            else l.addAll(ScreenKit.hints(LocateButton.hint(view.mapTab.lit(o))));
            return l;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            JsonObject o = row();
            if (o == null || !isMouseOver() || button != 0) return false;
            WardView.click();
            view.mapTab.locate(o);
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            JsonObject o = row();
            if (o == null) return;
            double x = xMin(), y = yMin();
            boolean self = o.get("self").getAsBoolean(), lit = view.mapTab.lit(o), hover = isMouseOver();
            if (hover) r.rect(x, y, xSize(), ySize(), ListColours.hover());
            LocateButton.drawEye(r, x + 2, y + 1.5, lit, hover, true);
            Font font = r.font();
            int text = self ? ListColours.value() : ListColours.text(), st = o.get("st").getAsInt();
            // x, z only (the full position with y is in the tooltip) so it fits without shrinking
            // #276: the columns from WardColumns (every one at least 2 px from the next)
            WardView.drawFit(r, font, o.get("x").getAsInt() + ", " + o.get("z").getAsInt(), x + WardColumns.x(WardColumns.POS), y + 2, WardColumns.w(WardColumns.POS), text, 0);
            WardView.drawFit(r, font, WardView.tierOf(o), x + WardColumns.x(WardColumns.TIER), y + 2, WardColumns.w(WardColumns.TIER), text, 0);
            int n = o.get("n").getAsInt(), b = o.get("b").getAsInt();
            WardView.drawFit(r, font, n + "/" + b, x + WardColumns.x(WardColumns.CHUNKS), y + 2, WardColumns.w(WardColumns.CHUNKS), n >= b ? WardView.th("amber") : text, 2);
            WardView.drawFit(r, font, NumberFormat.shortNum(o.get("d").getAsLong()), x + WardColumns.x(WardColumns.DRAW), y + 2, WardColumns.w(WardColumns.DRAW), text, 2);
            // #243: the state's icon in front of a short word (never colour alone, #102); the full word is in the tooltip
            WardView.drawFit(r, font, WardMapTab.stateWordShort(st), x + WardColumns.x(WardColumns.STATE), y + 2, WardColumns.w(WardColumns.STATE),
                    StatusBox.onList(WardLogic.statusState(st, false)), 0);
        }
    }
}

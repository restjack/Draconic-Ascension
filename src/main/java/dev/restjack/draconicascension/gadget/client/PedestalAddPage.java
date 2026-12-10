package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.ScrollMark;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SidePanel;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.pedestal.PedestalList;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static dev.restjack.draconicascension.gadget.client.PedestalBase.jb;
import static dev.restjack.draconicascension.gadget.client.PedestalBase.ji;
import static dev.restjack.draconicascension.gadget.client.PedestalBase.jl;
import static dev.restjack.draconicascension.gadget.client.PedestalBase.js;

/**
 * Add points page: click the Dislocator slot to pick a Dislocator you carry (it never leaves your inventory; right-click
 * clears), tick which of its locations to add (new ones start ticked), press Add. Bottom row: Listed for my team and
 * Add team pedestals, and Tablet sync at the right end (job 07).
 * <p>
 * #214 (#196): a flat slot, flat tick boxes (blue with a white tick, never a black square with a red corner), 18 px rows,
 * the "Listed for my team" switch with its name, a flat Sync button.
 */
final class PedestalAddPage {
    private static final int LIST_Y = 21, HEAD = 13, ROW_H = PointText.ROW, ROWS = 6;
    private final PedestalView v;
    private final Set<Integer> picks = new TreeSet<>();
    private String picksFor = "";
    private int scroll;

    PedestalAddPage(PedestalView v) {
        this.v = v;
    }

    void build(GuiElement<?> page) {
        GadgetView.place(new DisSlot(page), page, 0, 1, 18, 18);
        GadgetView.place(v.label(page, this::line1, Align.LEFT).setTooltip(this::slotTip), page, 22, 1, 202, 9); // #214: stops before the Add button
        GadgetView.place(v.label(page, this::line2, Align.LEFT).setTooltip(this::slotTip), page, 22, 11, 202, 9);
        GadgetView.place(v.textButton(page, () -> v.tr("import"), this::importPicked, null, v.tip("import")), page, 228, 3, 60, 14);
        v.box(page, 0, LIST_Y, 288, HEAD + ROWS * ROW_H + 1);
        GadgetView.place(new Ticks(page), page, 0, LIST_Y, 288, HEAD + ROWS * ROW_H + 1);
        // #214: the switch and its name (style guide 1b "Switch"; the On / Off word is the switch itself)
        SidePanel.flatToggleRow(page, 0, 150, () -> v.b("listed"), this::listed, v.tr("toggle.listed"), v.toggleTip("listed", () -> v.b("listed")));
        GadgetView.place(v.textButton(page, () -> v.tr("addteam"), this::addTeam, null, v.tip("addteam")), page, 142, 151, 120, 14);
        // job 07: Tablet sync (the tablet you carry: both ways, and this becomes its home pedestal); #214: a flat icon button
        GadgetView.place(FlatButton.icon(page, GadgetView.icon(() -> UiIcons.REFRESH.sprite())).setTooltip(this::syncTip).onPress(this::sync),
                page, 266, 150, 22, 16);
    }

    private JsonObject tablet() {
        return v.s.has("tablet") ? v.s.getAsJsonObject("tablet") : new JsonObject();
    }

    private void sync() {
        if (!v.editable()) return;
        if (!jb(tablet(), "has")) {
            v.say("tsync.none");
            return;
        }
        v.send("tsync");
        v.say("tsync.start", js(tablet(), "n"));
    }

    private List<Component> syncTip() {
        List<Component> tip = new ArrayList<>();
        tip.add(v.tr("tsync"));
        JsonObject t = tablet();
        if (!jb(t, "has")) tip.add(v.tr("tsync.none").withStyle(ChatFormatting.GRAY));
        else tip.add(Component.literal(js(t, "n")).append(" · ").append(v.tr(jb(t, "linked") ? "tsync.linked" : "tsync.unlinked"))
                .withStyle(GadgetView.value()));
        tip.add(v.tr("tsync.info").withStyle(ChatFormatting.GRAY));
        return tip;
    }

    // ------------------------------------------------------------------ data

    private List<JsonObject> carried() {
        return PedestalBase.objects(v.arr("dis"));
    }

    private JsonObject picked() {
        for (JsonObject d : carried()) if (ji(d, "inv") == v.disInv) return d;
        return null;
    }

    /** The picked Dislocator's list, only when the server sent it for that slot. */
    private List<JsonObject> list() {
        if (v.disInv < 0 || !v.s.has("dl") || v.i("dinv") != v.disInv) return List.of();
        return PedestalBase.objects(v.arr("dl"));
    }

    /** A new list (another Dislocator, or it changed): tick every location that is not there yet. */
    void received() {
        String h = v.disInv < 0 ? "" : v.str("dh") + "@" + v.disInv;
        if (h.equals(picksFor) || !v.s.has("dl")) return;
        picksFor = h;
        picks.clear();
        List<JsonObject> l = list();
        for (int k = 0; k < l.size(); k++) if (!jb(l.get(k), "dup")) picks.add(k);
        scroll = 0;
    }

    // ------------------------------------------------------------------ actions

    private void cycle(boolean clear) {
        if (!v.ready()) return;
        if (clear) {
            if (v.disInv < 0) v.say("dis.none_picked");
            else v.say("dis.cleared");
            v.disInv = -1;
            picksFor = "";
            picks.clear();
            v.send("get");
            return;
        }
        List<JsonObject> d = carried();
        if (d.isEmpty()) {
            v.say("dis.none_carried");
            return;
        }
        int at = -1;
        for (int k = 0; k < d.size(); k++) if (ji(d.get(k), "inv") == v.disInv) at = k;
        JsonObject next = d.get((at + 1) % d.size());
        v.disInv = ji(next, "inv");
        picksFor = "";
        v.send("get");
        v.say("dis.picked", js(next, "n"));
    }

    private void importPicked() {
        if (!v.editable()) return;
        List<JsonObject> l = list();
        if (v.disInv < 0 || l.isEmpty()) {
            v.say(v.disInv < 0 ? "dis.none_picked" : "dis.empty");
            return;
        }
        if (picks.isEmpty()) {
            v.say("dis.nothing_ticked");
            return;
        }
        JsonObject m = new JsonObject();
        m.addProperty("inv", v.disInv);
        m.addProperty("h", v.str("dh"));
        JsonArray a = new JsonArray();
        for (int k : picks) a.add(k);
        m.add("picks", a);
        v.send("import", m);
        v.say(dev.restjack.draconicascension.ui.Plural.key("importing", picks.size()), picks.size());
        picksFor = ""; // the list comes back with the new points marked "already here"
    }

    private void listed() {
        if (!v.editable()) return;
        v.send("listed");
        v.say(v.b("listed") ? "listed.off" : "listed.on");
    }

    private void addTeam() {
        if (!v.editable()) return;
        v.send("addteam");
        v.say("addteam");
    }

    // ------------------------------------------------------------------ text

    private Component line1() {
        JsonObject d = picked();
        if (d == null) return PointText.dim(v.tr(carried().isEmpty() ? "dis.carry" : "dis.click"));
        return Component.literal(js(d, "n")).withStyle(GadgetView.value());
    }

    private Component line2() {
        JsonObject d = picked();
        if (d == null) return PointText.dim(v.tr("dis.kept"));
        List<JsonObject> l = list();
        int dup = 0;
        for (JsonObject p : l) if (jb(p, "dup")) dup++;
        return v.tr("dis.count", l.size(), dup, picks.size());
    }

    private List<Component> slotTip() {
        List<Component> tip = new ArrayList<>();
        tip.add(v.tr("dis.slot"));
        JsonObject d = picked();
        if (d != null) tip.add(Component.literal(js(d, "n")).withStyle(GadgetView.value()));
        tip.add(v.tr("dis.kept").withStyle(ChatFormatting.GRAY));
        tip.add(v.tr("dis.slot.bound").withStyle(ChatFormatting.GRAY));
        tip.addAll(GadgetView.hints(KeyHints.of().click(v.lang + "dis.slot.info", carried().size()).rightClick(v.lang + "dis.slot.clear")));
        return tip;
    }

    // ------------------------------------------------------------------ elements

    private final class DisSlot extends GuiElement<DisSlot> implements BackgroundRender {
        DisSlot(GuiElement<?> parent) {
            super(parent);
            setTooltip(PedestalAddPage.this::slotTip);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver() || button > 1) return false;
            UiSounds.Client.click();
            cycle(button == 1);
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            FlatButton.slot(r, xMin(), yMin()); // #214: the flat slot
            JsonObject d = picked();
            if (d != null) r.renderItem(v.stack(js(d, "id")), xMin() + 1, yMin() + 1);
            if (isMouseOver()) r.rect(xMin() + 1, yMin() + 1, 16, 16, ListColours.hover());
        }
    }

    private final class Ticks extends GuiElement<Ticks> implements BackgroundRender {
        Ticks(GuiElement<?> parent) {
            super(parent);
            setTooltip(this::tip);
            setTooltipDelay(5);
        }

        private int rowAt(double my) {
            if (my < yMin() + HEAD) return -2;
            int k = (int) Math.floor((my - yMin() - HEAD) / ROW_H);
            int idx = scroll + k;
            return k < 0 || k >= ROWS || idx >= list().size() ? -1 : idx;
        }

        private List<Component> tip() {
            int k = rowAt(getModularGui().computeMouseY());
            if (k == -2) return GadgetView.withHints(List.of(v.tr("ticks.all")), KeyHints.of().click(v.lang + "ticks.all.info"));
            if (k < 0) return List.of(v.tr("ticks"), v.tr("ticks.info").withStyle(ChatFormatting.GRAY));
            JsonObject p = list().get(k);
            List<Component> tip = new ArrayList<>();
            tip.add(Component.literal(js(p, "n")).withStyle(GadgetView.value()));
            tip.add(v.where(p).withStyle(ChatFormatting.GRAY));
            tip.add(v.tr("cost", NumberFormat.full(jl(p, "c"))).withStyle(ChatFormatting.GRAY));
            tip.add(GadgetView.onOff(picks.contains(k)).copy().append(" ").append(v.tr(jb(p, "dup") ? "ticks.dup" : "ticks.new")));
            tip.add(v.tr("ticks.info").withStyle(ChatFormatting.DARK_GRAY));
            return tip;
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double sx, double sy) {
            if (!isMouseOver()) return false;
            scroll = Math.max(0, Math.min(Math.max(0, list().size() - ROWS), scroll - (int) Math.signum(sy)));
            return true;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver() || button != 0) return false;
            List<JsonObject> l = list();
            int k = rowAt(my);
            if (k == -2) {
                if (l.isEmpty()) {
                    v.say("dis.empty_list");
                    return true;
                }
                UiSounds.Client.click();
                boolean all = picks.size() == l.size();
                picks.clear();
                if (!all) for (int i = 0; i < l.size(); i++) picks.add(i);
                v.say(all ? "ticks.none_now" : "ticks.all_now", picks.size());
                return true;
            }
            if (k < 0) {
                v.say(l.isEmpty() ? "dis.empty_list" : "no_row");
                return true;
            }
            UiSounds.Client.click();
            if (!picks.remove(k)) picks.add(k);
            v.say(picks.contains(k) ? "ticked" : "unticked", js(l.get(k), "n"));
            return true;
        }

        /** #214: the flat tick box (blue with a white tick; the light field box when not ticked). */
        private void box(GuiRender r, double x, double y, boolean on, boolean hover) {
            FlatButton.checkBox(r, x, y, 9, on, hover, true);
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            double x = xMin(), y = yMin();
            int dim = ListColours.dim();
            List<JsonObject> l = list();
            int at = isMouseOver() ? rowAt(my) : -1;
            box(r, x + 4, y + 2, !l.isEmpty() && picks.size() == l.size(), at == -2);
            r.drawString(v.tr("col.name").getString(), x + 18, y + 3, dim, false);
            r.drawString(v.tr("col.place").getString(), x + 168, y + 3, dim, false);
            r.drawString(v.tr("col.cost").getString(), x + 242, y + 3, dim, false);
            PointText.headLine(r, x + 2, y + HEAD - 1, xSize() - 4);
            if (l.isEmpty()) {
                String key = v.disInv < 0 ? "ticks.pick_first" : v.s.has("dl") ? "dis.empty_list" : "rows.loading";
                r.drawString(v.tr(key).getString(), x + 4, y + HEAD + PointText.ROW_TEXT, dim, false);
                return;
            }
            scroll = Math.max(0, Math.min(scroll, Math.max(0, l.size() - ROWS)));
            for (int k = 0; k < ROWS && scroll + k < l.size(); k++) {
                int idx = scroll + k;
                JsonObject p = l.get(idx);
                double ry = y + HEAD + k * ROW_H, ty = ry + PointText.ROW_TEXT;
                int text = PointText.row(r, x + 1, ry, xSize() - 2, ROW_H, false, idx == at);
                box(r, x + 4, ry + 4.5, picks.contains(idx), idx == at);
                int c = jb(p, "dup") ? dim : text;
                PedestalBase.drawTrim(r, js(p, "n"), x + 18, ty, 148, c);
                String place = (js(p, "d").equals(v.str("dim")) ? "" : PedestalList.dimLetter(js(p, "d")) + " ") + ji(p, "px") + " " + ji(p, "py") + " " + ji(p, "pz");
                PedestalBase.drawTrim(r, place, x + 168, ty, 72, c);
                PedestalBase.drawTrim(r, NumberFormat.shortNum(jl(p, "c")), x + 242, ty, 40, c);
            }
            ScrollMark.drawFlat(r, x + xSize() - 4, y + HEAD, ROW_H, ROWS, l.size(), scroll); // #214: the flat mark
        }
    }
}

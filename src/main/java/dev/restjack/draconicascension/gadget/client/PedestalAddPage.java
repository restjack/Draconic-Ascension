package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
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
 */
final class PedestalAddPage {
    private static final int LIST_Y = 21, HEAD = 11, ROW_H = 13, ROWS = 9;
    private final PedestalView v;
    private final Set<Integer> picks = new TreeSet<>();
    private String picksFor = "";
    private int scroll;

    PedestalAddPage(PedestalView v) {
        this.v = v;
    }

    void build(GuiElement<?> page) {
        GadgetView.place(new DisSlot(page), page, 0, 1, 18, 18);
        GadgetView.place(v.label(page, this::line1, Align.LEFT).setTooltip(this::slotTip), page, 22, 1, 220, 9);
        GadgetView.place(v.label(page, this::line2, Align.LEFT).setTooltip(this::slotTip), page, 22, 11, 220, 9);
        GadgetView.place(v.textButton(page, () -> v.tr("import"), this::importPicked, null, v.tip("import")), page, 228, 3, 60, 14);
        v.box(page, 0, LIST_Y, 288, HEAD + ROWS * ROW_H + 1);
        GadgetView.place(new Ticks(page), page, 0, LIST_Y, 288, HEAD + ROWS * ROW_H + 1);
        GadgetView.place(v.toggle(page, () -> UiIcons.SCOPE_TEAM.sprite(), this::listed, () -> v.b("listed"), v.toggleTip("listed", () -> v.b("listed"))), page, 0, 152, 16, 16);
        GadgetView.place(v.label(page, () -> v.tr("toggle.listed").append(": ").append(GadgetView.onOff(v.b("listed"))), Align.LEFT)
                .setTooltip(v.toggleTip("listed", () -> v.b("listed"))), page, 20, 156, 136, 9);
        GadgetView.place(v.textButton(page, () -> v.tr("addteam"), this::addTeam, null, v.tip("addteam")), page, 142, 153, 120, 14);
        // job 07: Tablet sync (the tablet you carry: both ways, and this becomes its home pedestal)
        var sync = v.tk.createFlat3DButton(page, null).setTooltip(this::syncTip).onPress(this::sync);
        GadgetView.place(sync, page, 266, 152, 22, 14);
        GadgetView.place(new com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture(sync, GadgetView.icon(() -> UiIcons.REFRESH.sprite())), sync, 5, 1, 12, 12);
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
        v.say("importing", picks.size());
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
        if (d == null) return v.tr(carried().isEmpty() ? "dis.carry" : "dis.click").withStyle(ChatFormatting.GRAY);
        return Component.literal(js(d, "n")).withStyle(GadgetView.value());
    }

    private Component line2() {
        JsonObject d = picked();
        if (d == null) return v.tr("dis.kept").withStyle(ChatFormatting.GRAY);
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
            r.texRect(BCGuiTextures.getThemed("slot"), xMin(), yMin(), 18, 18);
            JsonObject d = picked();
            if (d != null) r.renderItem(v.stack(js(d, "id")), xMin() + 1, yMin() + 1);
            if (isMouseOver()) r.rect(xMin() + 1, yMin() + 1, 16, 16, 0x40FFFFFF);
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

        private void box(GuiRender r, double x, double y, boolean on) {
            r.borderRect(x, y, 8, 8, 1, on ? 0xFF40C040 : 0xFF404040, 0xFFA0A0A0);
            if (!on) r.rect(x + 5, y + 5, 3, 3, 0xFFD03030);
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            double x = xMin(), y = yMin();
            int text = Palette.Slot.text(), dim = GadgetView.dim();
            List<JsonObject> l = list();
            box(r, x + 3, y + 1, !l.isEmpty() && picks.size() == l.size());
            r.drawString(v.tr("col.name").getString(), x + 16, y + 1, dim, false);
            r.drawString(v.tr("col.place").getString(), x + 168, y + 1, dim, false);
            r.drawString(v.tr("col.cost").getString(), x + 242, y + 1, dim, false);
            r.rect(x + 2, y + HEAD - 1, xSize() - 4, 1, 0x40FFFFFF);
            if (l.isEmpty()) {
                String key = v.disInv < 0 ? "ticks.pick_first" : v.s.has("dl") ? "dis.empty_list" : "rows.loading";
                r.drawString(v.tr(key).getString(), x + 4, y + HEAD + 3, dim, false);
                return;
            }
            scroll = Math.max(0, Math.min(scroll, Math.max(0, l.size() - ROWS)));
            int hover = isMouseOver() ? rowAt(my) : -1;
            for (int k = 0; k < ROWS && scroll + k < l.size(); k++) {
                int idx = scroll + k;
                JsonObject p = l.get(idx);
                double ry = y + HEAD + k * ROW_H;
                if (idx == hover) r.rect(x + 1, ry, xSize() - 2, ROW_H, 0x25FFFFFF);
                box(r, x + 3, ry + 2.5, picks.contains(idx));
                int c = jb(p, "dup") ? dim : text;
                PedestalBase.drawTrim(r, js(p, "n"), x + 16, ry + 3, 150, c);
                String place = (js(p, "d").equals(v.str("dim")) ? "" : PedestalList.dimLetter(js(p, "d")) + " ") + ji(p, "px") + " " + ji(p, "py") + " " + ji(p, "pz");
                PedestalBase.drawTrim(r, place, x + 168, ry + 3, 89, c);
                PedestalBase.drawTrim(r, NumberFormat.shortNum(jl(p, "c")), x + 242, ry + 3, 43, c);
            }
            if (l.size() > ROWS) {
                double track = ROWS * ROW_H, bar = Math.max(8, track * ROWS / l.size());
                double at = (track - bar) * scroll / Math.max(1, l.size() - ROWS);
                r.rect(x + xSize() - 3, y + HEAD + at, 2, bar, 0x80FFFFFF);
            }
        }
    }
}

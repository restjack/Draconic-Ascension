package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.ScrollMark;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.UiFont;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.pedestal.PedestalTile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.gadget.client.PedestalBase.jb;
import static dev.restjack.draconicascension.gadget.client.PedestalBase.ji;
import static dev.restjack.draconicascension.gadget.client.PedestalBase.jl;
import static dev.restjack.draconicascension.gadget.client.PedestalBase.js;

/**
 * Points page: the whole library (the server sends 50 rows a page, sorted and searched there) on the left; the picked
 * point's details on the right: the picture box (job 08: the far side's picture, or the icon while there is none),
 * where it is, the cost, a name field, Spot (click: next spot, right-click: back, shift-click: off its spot),
 * favourite, icon, Remove (click twice), Open, Locate and Refresh (a new picture on the next visit).
 * <p>
 * #214 (#196): flat parts, 18 px rows, the picked row lilac with a green bar; the point's buttons are greyed until a point
 * is picked; an empty library says how points get in (the status box already says there are none).
 */
final class PedestalPointsPage {
    private static final int ROW_H = PointText.ROW, ROWS = 7, DX = 125, DW = 163;
    private final PedestalView v;
    private String selId = "";
    private JsonObject sel;
    String nameEdit = "";
    private GuiTextField nameField;
    private int scroll, lastClick = -1;
    private long lastClickAt, removeArmed;

    PedestalPointsPage(PedestalView v) {
        this.v = v;
    }

    void build(GuiElement<?> page) {
        // #247: the sort and Spot row buttons are as wide as their words in the font in use (the pixel font is wider)
        net.minecraft.client.gui.Font font = UiFont.current();
        int widestSort = 0;
        for (String key : PedestalList.SORT_KEYS) widestSort = Math.max(widestSort, font.width(v.tr("sort." + key)));
        int sortW = PointsLayout.sortW(widestSort), searchW = PointsLayout.searchW(sortW);
        v.field(page, 0, 0, searchW, 32, () -> v.libQ, q -> {
            v.libQ = q;
            v.libPg = 0;
            scroll = 0;
            v.send("get");
        }, "search", v.tip("search.lib"));
        GadgetView.place(v.textButton(page, () -> v.tr("sort." + PedestalList.SORT_KEYS[v.libSort]), () -> sort(1), () -> sort(-1), this::sortTip),
                page, searchW + PointsLayout.GAP, 0, sortW, 13);
        v.box(page, 0, 16, 120, ROWS * ROW_H + 2);
        GadgetView.place(new Rows(page), page, 0, 16, 120, ROWS * ROW_H + 2);
        GadgetView.place(FlatButton.create(page, null, FlatButton.ARROW_LEFT).setTooltip(v.tip("page.prev")).onPress(() -> turn(-1)), page, 0, 152, 16, 14);
        GadgetView.place(v.label(page, this::pageText, Align.CENTER).setTooltip(this::pageTip), page, 18, 155, 84, 9);
        GadgetView.place(FlatButton.create(page, null, FlatButton.ARROW_RIGHT).setTooltip(v.tip("page.next")).onPress(() -> turn(1)), page, 104, 152, 16, 14);

        // details
        v.box(page, DX, 0, 72, 48);
        GadgetView.place(new PictureBox(page, () -> v.str("pid"), () -> sel, v::icon, null), page, DX, 0, 72, 48);
        for (int k = 0; k < 5; k++) {
            int line = k;
            GadgetView.place(v.label(page, () -> info(line), Align.LEFT).setTooltip(this::detailTip), page, DX + 76, 1 + k * 10, DW - 76, 9);
        }
        nameField = v.field(page, DX, 52, DW, PedestalTile.NAME_MAX, () -> nameEdit, t -> nameEdit = t, "rename_hint", v.tip("rename"));
        nameField.setEnterPressed(this::rename);
        java.util.function.Supplier<Boolean> none = () -> sel == null; // #214: nothing to act on until a point is picked
        int[] rw = PointsLayout.spotRow(font.width(v.tr("icon")), Math.max(font.width(v.tr("remove")), font.width(v.tr("remove.sure")))),
                rx = PointsLayout.spotRowX(rw);
        GadgetView.place(v.textButton(page, this::spotText, () -> spot(GadgetView.shift() ? 0 : 1), () -> spot(-1), this::spotTip).setDisabled(none), page, DX + rx[0], 68, rw[0], 14);
        GadgetView.place(v.toggle(page, () -> UiIcons.FAV.sprite(), this::fav, () -> sel != null && jb(sel, "fav"),
                () -> List.of(v.tr("fav"), GadgetView.onOff(sel != null && jb(sel, "fav")), v.tr("fav.info").withStyle(ChatFormatting.GRAY))).setDisabled(none),
                page, DX + rx[1], 67, rw[1], 16);
        GadgetView.place(v.textButton(page, () -> v.tr("icon"), () -> icon(false), () -> icon(true), this::iconTip).setDisabled(none), page, DX + rx[2], 68, rw[2], 14);
        GadgetView.place(v.textButton(page, () -> armed() ? v.tr("remove.sure").withStyle(GadgetView.good(false)) : v.tr("remove"),
                this::remove, null, v.tip("remove")).setDisabled(none), page, DX + rx[3], 68, rw[3], 14);
        GadgetView.place(v.textButton(page, () -> v.tr("open"), this::open, null, v.tip("open.point")).setDisabled(none), page, DX, 86, 52, 14);
        GadgetView.place(v.textButton(page, () -> v.tr("locate"), () -> v.locate(sel), null, () -> v.locateTip(sel)).setDisabled(none), page, DX + 55, 86, 52, 14);
        GadgetView.place(v.textButton(page, this::refreshText, () -> PictureBox.refresh(v, v.str("pid"), sel), null, this::refreshTip).setDisabled(none),
                page, DX + 110, 86, 53, 14);
        for (int k = 0; k < 3; k++) {
            int line = k;
            GadgetView.place(v.label(page, () -> state(line), Align.LEFT).setTooltip(this::detailTip), page, DX, 106 + k * 11, DW, 9);
        }
        GadgetView.place(v.label(page, () -> v.tr(dev.restjack.draconicascension.ui.Plural.key("count", v.i("np")), v.i("np"), v.i("nf")), Align.LEFT)
                .setTooltip(() -> List.of(v.tr("count.tip"), v.tr("count.info").withStyle(ChatFormatting.GRAY))), page, DX, 155, DW, 9);
    }

    // ------------------------------------------------------------------ data

    List<JsonObject> lib() {
        return PedestalBase.objects(v.arr("lib"));
    }

    /** Keep the picked point's details current (from this page of the library, or from the spots). */
    void received() {
        if (selId.isEmpty()) return;
        JsonObject fresh = null;
        for (JsonObject p : lib()) if (js(p, "id").equals(selId)) fresh = p;
        if (fresh == null) for (JsonElement e : v.arr("slots")) {
            JsonObject p = e.getAsJsonObject();
            if (js(p, "id").equals(selId)) fresh = p;
        }
        if (fresh != null) sel = fresh;
    }

    private void select(JsonObject p) {
        sel = p;
        selId = js(p, "id");
        nameEdit = js(p, "n");
        removeArmed = 0;
        v.say("picked", js(p, "n"));
    }

    private boolean armed() {
        return ScreenClock.millis() - removeArmed < 3000;
    }

    // ------------------------------------------------------------------ actions

    private void sort(int d) {
        v.libSort = Math.floorMod(v.libSort + d, PedestalList.SORTS);
        v.libPg = 0;
        scroll = 0;
        v.send("get");
        v.say("sorted", v.tr("sort." + PedestalList.SORT_KEYS[v.libSort] + ".long"));
    }

    private List<Component> sortTip() {
        return GadgetView.withHints(List.of(v.tr("sort"), v.tr("sort." + PedestalList.SORT_KEYS[v.libSort] + ".long").withStyle(ChatFormatting.GOLD),
                v.tr("sort.info").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
    }

    private int pages() {
        return PedestalList.pages(v.i("nf"), PedestalList.PAGE);
    }

    private void turn(int d) {
        if (!v.ready()) return;
        int next = v.i("pg") + d;
        if (next < 0 || next >= pages()) {
            v.say(d < 0 ? "page.first" : "page.last");
            return;
        }
        v.libPg = next;
        scroll = 0;
        v.send("get");
        v.say("page", next + 1, pages());
    }

    private Component pageText() {
        return Component.literal((v.i("pg") + 1) + " / " + pages());
    }

    private List<Component> pageTip() {
        return List.of(v.tr("page.tip"), v.tr("page.info", PedestalList.PAGE).withStyle(ChatFormatting.GRAY));
    }

    private boolean picked() {
        if (!v.ready()) return false;
        if (sel == null) {
            v.say("pick_point");
            return false;
        }
        return true;
    }

    private void rename() {
        if (!picked() || !v.editable()) return;
        String name = nameEdit.strip();
        if (name.isEmpty()) {
            v.say("name_empty");
            return;
        }
        if (name.equals(js(sel, "n"))) {
            v.say("name_same");
            return;
        }
        JsonObject m = new JsonObject();
        m.addProperty("p", selId);
        m.addProperty("v", name);
        v.send("rename", m);
        nameField.setFocus(false);
        v.say("renamed", name);
    }

    /** d: 1 next spot, -1 back, 0 off its spot. */
    private void spot(int d) {
        if (!picked() || !v.editable()) return;
        int n = v.slotCount(), cur = ji(sel, "s");
        if (n == 0) {
            v.say("no_spots");
            return;
        }
        JsonObject m = new JsonObject();
        if (d == 0) {
            if (cur < 0) {
                v.say("spot_none_already");
                return;
            }
            m.addProperty("s", cur);
            m.addProperty("p", "");
            v.send("spot", m);
            v.say("spot_off", js(sel, "n"));
            return;
        }
        int next = cur < 0 ? (d > 0 ? 0 : n - 1) : Math.floorMod(cur + d, n);
        JsonObject there = v.slotPoint(next);
        m.addProperty("s", next);
        m.addProperty("p", selId);
        v.send("spot", m);
        if (there == null || js(there, "id").equals(selId)) v.say("spot_set", next + 1, js(sel, "n"));
        else if (cur >= 0) v.say("swapped", js(sel, "n"), js(there, "n"));
        else v.say("spot_bumped", next + 1, js(there, "n"));
    }

    private Component spotText() {
        int sp = sel == null ? -1 : ji(sel, "s");
        return sp < 0 ? v.tr("spot.none") : v.tr("spot.at", sp + 1);
    }

    private List<Component> spotTip() {
        return GadgetView.withHints(List.of(v.tr("spot.btn"), spotText().copy().withStyle(ChatFormatting.GOLD), v.tr("spot.btn.info", v.slotCount()).withStyle(ChatFormatting.GRAY)),
                KeyHints.of().click(v.lang + "spot.btn.next").rightClick(KeyHints.BACK).shiftClick(v.lang + "spot.btn.off"));
    }

    private void fav() {
        if (!picked() || !v.editable()) return;
        JsonObject m = new JsonObject();
        m.addProperty("p", selId);
        v.send("fav", m);
        v.say(jb(sel, "fav") ? "fav.off" : "fav.on", js(sel, "n"));
    }

    private void icon(boolean auto) {
        if (!picked() || !v.editable()) return;
        JsonObject m = new JsonObject();
        m.addProperty("p", selId);
        if (auto) {
            m.addProperty("clear", true);
            v.send("icon", m);
            v.say("icon.auto");
            return;
        }
        var player = Minecraft.getInstance().player;
        var hand = player == null ? net.minecraft.world.item.ItemStack.EMPTY : player.getMainHandItem();
        if (hand.isEmpty()) {
            v.say("icon.hand");
            return;
        }
        v.send("icon", m);
        v.say("icon.set", hand.getHoverName());
    }

    private List<Component> iconTip() {
        List<Component> tip = new ArrayList<>();
        tip.add(v.tr("icon"));
        if (sel != null) tip.add(v.tr(jb(sel, "ica") ? "icon.is_auto" : "icon.is_set").withStyle(ChatFormatting.GOLD));
        tip.addAll(GadgetView.hints(KeyHints.of().click(v.lang + "icon.info").rightClick(v.lang + "icon.info.auto")));
        return tip;
    }

    private void remove() {
        if (!picked() || !v.editable()) return;
        if (!armed()) {
            removeArmed = ScreenClock.millis();
            v.say("remove.again", js(sel, "n"));
            return;
        }
        JsonObject m = new JsonObject();
        m.addProperty("p", selId);
        v.send("delete", m);
        v.say("removed", js(sel, "n"));
        sel = null;
        selId = "";
        nameEdit = "";
        removeArmed = 0;
    }

    /** On a spot: open it there (or through the single portal); otherwise only in One portal mode. */
    void open() {
        if (!picked() || !v.usable()) return;
        if (v.b("one")) {
            if (js(sel, "why").equals("no_cross_dim")) {
                v.say(v.tr("err.no_cross_dim").withStyle(GadgetView.good(false)));
                return;
            }
            long eta = jl(sel, "eta");
            if (eta != 0) {
                v.say(v.eta(eta));
                return;
            }
            JsonObject m = new JsonObject();
            m.addProperty("p", selId);
            v.send("openp", m);
            v.say("opening", js(sel, "n"));
            return;
        }
        int sp = ji(sel, "s");
        if (sp < 0) {
            v.say("not_on_spot");
            return;
        }
        v.openSlot(sp);
    }

    // ------------------------------------------------------------------ text

    private Component info(int line) {
        if (sel == null) return line == 0 ? PointText.dim(v.tr(v.loaded ? "pick_point.hint" : "rows.loading")) : Component.empty();
        return switch (line) {
            case 0 -> PointText.on(Component.literal((jb(sel, "fav") ? "★" : "") + js(sel, "n")), ChatFormatting.GOLD); // #209
            case 1 -> Component.literal(ji(sel, "px") + " " + ji(sel, "py") + " " + ji(sel, "pz"));
            case 2 -> v.dimName(js(sel, "d")).copy().append(" · ").append(js(sel, "far"));
            case 3 -> v.tr("cost.short", NumberFormat.shortNum(jl(sel, "c")));
            default -> v.tr("used", PedestalList.ago(jl(sel, "u")));
        };
    }

    private Component state(int line) {
        if (sel == null) return Component.empty();
        return switch (line) {
            case 0 -> v.pointReady(sel).copy().append(" · ").append(js(sel, "why").isEmpty() ? v.eta(jl(sel, "eta")) : Component.empty());
            case 1 -> jb(sel, "ped") ? PointText.on(v.tr("two_way.short"), ChatFormatting.LIGHT_PURPLE) : Component.empty();
            default -> PointText.dim(v.tr("landing.short"));
        };
    }

    private Component refreshText() {
        boolean on = sel != null && PointPicture.refreshing(js(sel, "id"));
        return on ? PointText.on(PictureBox.tr("refresh"), ChatFormatting.GOLD) : PictureBox.tr("refresh");
    }

    private List<Component> refreshTip() {
        boolean on = sel != null && PointPicture.refreshing(js(sel, "id"));
        return List.of(PictureBox.tr("refresh"), GadgetView.onOff(on), PictureBox.tr("refresh.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> detailTip() {
        return sel == null ? List.of(v.tr("details"), v.tr("pick_point.hint").withStyle(ChatFormatting.GRAY)) : v.pointTip(sel, v.tr("details").getString());
    }

    // ------------------------------------------------------------------ elements

    private final class Rows extends GuiElement<Rows> implements BackgroundRender {
        Rows(GuiElement<?> parent) {
            super(parent);
            setTooltip(this::tip);
            setTooltipDelay(5);
        }

        private JsonObject rowAt(double my) {
            int k = (int) Math.floor((my - yMin() - 1) / ROW_H);
            if (my < yMin() + 1) return null;
            List<JsonObject> lib = lib();
            int idx = scroll + k;
            return k < 0 || k >= ROWS || idx >= lib.size() ? null : lib.get(idx);
        }

        private List<Component> tip() {
            JsonObject p = rowAt(getModularGui().computeMouseY());
            if (p == null) return List.of(v.tr("lib"), v.tr("lib.info").withStyle(ChatFormatting.GRAY));
            List<Component> tip = v.pointTip(p, ji(p, "s") >= 0 ? v.tr("spot", ji(p, "s") + 1).getString() : v.tr("library").getString());
            tip.addAll(GadgetView.hints(KeyHints.of().click(v.lang + "lib.row.info").doubleClick(v.lang + "lib.row.open")
                    .rightClick(KeyHints.LOCATE).scroll(v.lang + "lib.row.scroll")));
            return tip;
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double sx, double sy) {
            if (!isMouseOver()) return false;
            int max = Math.max(0, lib().size() - ROWS);
            int next = scroll - (int) Math.signum(sy);
            if (next < 0 && v.i("pg") > 0) {
                turn(-1);
                return true;
            }
            if (next > max && v.i("pg") < pages() - 1) {
                turn(1);
                return true;
            }
            scroll = Math.max(0, Math.min(max, next));
            return true;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver()) return false;
            JsonObject p = rowAt(my);
            if (p == null) {
                v.say(lib().isEmpty() ? "lib.empty" : "no_row");
                return true;
            }
            if (button == 1) {
                UiSounds.Client.click();
                v.locate(p);
                return true;
            }
            if (button != 0) return false;
            UiSounds.Client.click();
            int k = (int) Math.floor((my - yMin() - 1) / ROW_H) + scroll;
            long now = ScreenClock.millis();
            boolean twice = k == lastClick && now - lastClickAt < 350 && js(p, "id").equals(selId);
            lastClick = k;
            lastClickAt = now;
            if (twice) {
                open();
                lastClick = -1;
            } else select(p);
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            double x = xMin(), y = yMin();
            int dim = ListColours.dim();
            List<JsonObject> lib = lib();
            if (lib.isEmpty()) {
                boolean none = v.loaded && v.s.has("lib") && v.i("np") == 0;
                if (none) { // #214 audit: how points get in (the status box already says there are none)
                    r.drawWordWrap(v.tr("portals.empty.info"), x + 4, y + 4, (int) xSize() - 8, dim);
                    return;
                }
                r.drawString(v.tr(!v.loaded || !v.s.has("lib") ? "rows.loading" : "rows.none").getString(), x + 4, y + PointText.ROW_TEXT, dim, false);
                return;
            }
            scroll = Math.max(0, Math.min(scroll, Math.max(0, lib.size() - ROWS)));
            JsonObject hover = isMouseOver() ? rowAt(my) : null;
            for (int k = 0; k < ROWS && scroll + k < lib.size(); k++) {
                JsonObject p = lib.get(scroll + k);
                double ry = y + 1 + k * ROW_H, ty = ry + PointText.ROW_TEXT;
                boolean picked = js(p, "id").equals(selId);
                int text = PointText.row(r, x + 1, ry, xSize() - 2, ROW_H, picked, p == hover);
                r.renderItem(v.icon(p), x + 4, ry + 4, 10);
                int sp = ji(p, "s");
                String spot = sp >= 0 ? "#" + (sp + 1) : "";
                int sw = r.font().width(spot);
                // #303: a name too long for its column wraps to two lines at a word gap, as on the Tablet (#207)
                PointText.drawRowName(r, (jb(p, "fav") ? "★" : "") + js(p, "n"), x + 17, ry, 99 - sw - (sw > 0 ? 3 : 0), text);
                if (sw > 0) r.drawString(spot, x + 116 - sw, ty, picked ? ListColours.pickedDim() : ListColours.on(0xFFFFE080), false);
            }
            ScrollMark.drawFlat(r, x + xSize() - 3, y + 1, ROW_H, ROWS, lib.size(), scroll); // #214: the flat mark
        }
    }
}

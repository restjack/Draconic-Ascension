package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.ScrollMark;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.KeyHints;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.tablet.TabletLogic;
import dev.restjack.draconicascension.tablet.client.TabletClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.gadget.client.PointText.jb;
import static dev.restjack.draconicascension.gadget.client.PointText.jl;
import static dev.restjack.draconicascension.gadget.client.PointText.js;

/**
 * Tablet Points page (job 07): every saved point on the left (50 rows a page, sorted and searched on the server, a
 * header row, a tick box for active, ★ favourite and ⌂ home before the name); the picked point's details on the right: the picture box (job 08:
 * the far side's picture, or the 32 px icon; a click turns Refresh on), where it is, last used, the cost, a name field
 * and the button row Open, ★, ✔ active, ⌂ home, Icon (the item in your other hand; right-click: automatic) and ✕
 * (click twice). Double-click a row opens it,
 * right-click a row ticks or unticks it.
 */
final class TabletPointsPage {
    /** #214 (#196): 18 px rows (was 13), the column heads in a 13 px row. */
    private static final int LIST_W = 152, BOX_Y = 14, HEAD = 13, ROW_H = PointText.ROW, ROWS = 7, DX = 156, DW = 132;
    /**
     * Far and Used columns (#167): 30 px each, the width of "59 min" and "N 1.2k" (digits and m / n are 6 px, a space 4),
     * so Used ends 4 px before the box edge (the flat scroll mark). It was 29 px, which trimmed "10 min" to "10 m…".
     */
    private static final int COL_W = 30, USED_X = LIST_W - COL_W - 4, FAR_X = USED_X - COL_W - 1;
    /** #214 audit: one tick box (active) and the icon in front of the name, not three marks; ★ / ⌂ go before the name. */
    private static final int TICK_X = 4, ICON_X = 16, NAME_X = 30;
    private final TabletView v;
    String nameEdit = "";
    private GuiTextField nameField;
    private int scroll, lastClick = -1;
    private long lastClickAt, removeArmed, crossArmed;

    TabletPointsPage(TabletView v) {
        this.v = v;
    }

    void build(GuiElement<?> page) {
        v.field(page, 0, 0, 86, 32, () -> v.libQ, q -> {
            v.libQ = q;
            v.libPg = 0;
            scroll = 0;
            v.send("get");
        }, "search", v.tip("search"));
        GadgetView.place(v.textButton(page, () -> v.tr("sort." + PedestalList.SORT_KEYS[v.libSort]), () -> sort(1), () -> sort(-1), this::sortTip),
                page, 88, 0, 64, 13);
        v.box(page, 0, BOX_Y, LIST_W, HEAD + ROWS * ROW_H + 2);
        GadgetView.place(new Rows(page), page, 0, BOX_Y, LIST_W, HEAD + ROWS * ROW_H + 2);
        GadgetView.place(FlatButton.create(page, null, FlatButton.ARROW_LEFT).setTooltip(v.tip("page.prev")).onPress(() -> turn(-1)), page, 0, 155, 16, 13);
        GadgetView.place(v.label(page, this::pageText, Align.CENTER).setTooltip(this::pageTip), page, 18, 158, 116, 9);
        GadgetView.place(FlatButton.create(page, null, FlatButton.ARROW_RIGHT).setTooltip(v.tip("page.next")).onPress(() -> turn(1)), page, 136, 155, 16, 13);

        // details
        v.box(page, DX, 0, 72, 48);
        GadgetView.place(new PictureBox(page, () -> v.tid, this::sel, PointText::icon, () -> PictureBox.refresh(v, v.tid, sel())), page, DX, 0, 72, 48);
        GadgetView.place(v.label(page, this::activeCount, Align.LEFT).setTooltip(this::activeTip), page, DX + 76, 2, DW - 76, 9);
        GadgetView.place(v.label(page, () -> v.tr("count", v.i("np"), v.i("nf")), Align.LEFT)
                .setTooltip(() -> List.of(v.tr("count.tip"), v.tr("count.info").withStyle(ChatFormatting.GRAY))), page, DX + 76, 13, DW - 76, 9);
        GadgetView.place(v.label(page, this::flags, Align.LEFT).setTooltip(this::flagsTip), page, DX + 76, 26, DW - 76, 9);
        for (int k = 0; k < 4; k++) {
            int line = k;
            GadgetView.place(v.label(page, () -> info(line), Align.LEFT).setTooltip(this::detailTip), page, DX, 51 + k * 10, DW, 9);
        }
        nameField = v.field(page, DX, 92, DW, TabletLogic.NAME_MAX, () -> nameEdit, t -> nameEdit = t, "rename_hint", v.tip("rename"));
        nameField.setEnterPressed(this::rename);
        // #214 audit: the buttons for the picked point are greyed while none is picked
        java.util.function.Supplier<Boolean> none = () -> sel() == null;
        GadgetView.place(v.textButton(page, () -> v.tr("open"), this::open, null, v.tip("open")).setDisabled(none), page, DX, 108, 36, 16);
        GadgetView.place(v.toggle(page, () -> UiIcons.FAV.sprite(), this::fav, () -> sel() != null && jb(sel(), "fav"),
                () -> List.of(v.tr("fav"), GadgetView.onOff(sel() != null && jb(sel(), "fav")), v.tr("fav.info").withStyle(ChatFormatting.GRAY))).setDisabled(none),
                page, DX + 39, 108, 16, 16);
        GadgetView.place(v.toggle(page, () -> "active", this::active, () -> sel() != null && jb(sel(), "act"), this::activeBtnTip).setDisabled(none), page, DX + 58, 108, 16, 16);
        GadgetView.place(v.toggle(page, () -> "home", this::home, () -> sel() != null && jb(sel(), "home"),
                () -> List.of(v.tr("home"), GadgetView.onOff(sel() != null && jb(sel(), "home")), v.tr("home.info").withStyle(ChatFormatting.GRAY))).setDisabled(none),
                page, DX + 77, 108, 16, 16);
        GadgetView.place(v.cycleButton(page, () -> "hand", () -> icon(false), () -> icon(true), this::iconTip).setDisabled(none), page, DX + 96, 108, 16, 16);
        GadgetView.place(v.iconButton(page, UiIcons.CLEAR.sprite(), this::remove, () -> List.of(v.tr(armed() ? "remove.sure" : "remove"),
                v.tr("remove.info").withStyle(ChatFormatting.GRAY))).setDisabled(none), page, DX + 115, 108, 16, 16);
        for (int k = 0; k < 3; k++) {
            int line = k;
            GadgetView.place(v.label(page, () -> state(line), Align.LEFT).setTooltip(this::detailTip), page, DX, 128 + k * 11, DW, 9);
        }
    }

    // ------------------------------------------------------------------ data

    List<JsonObject> lib() {
        return PointText.objects(v.arr("lib"));
    }

    private JsonObject sel() {
        return v.selected();
    }

    void received() {}

    private void select(JsonObject p) {
        v.selId = js(p, "id");
        nameEdit = js(p, "n");
        removeArmed = 0;
        crossArmed = 0;
        v.say("picked", js(p, "n"));
        v.send("get"); // the server sends the picked point's details ("sel") from now on
    }

    private boolean armed() {
        return ScreenClock.millis() - removeArmed < 3000;
    }

    private boolean picked() {
        if (!v.ready()) return false;
        if (sel() == null) {
            v.say("pick_point");
            return false;
        }
        return true;
    }

    private JsonObject one(String id) {
        JsonObject m = new JsonObject();
        m.addProperty("p", id);
        return m;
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
                v.tr("sort.info").withStyle(ChatFormatting.GRAY)), KeyHints.of().click(v.lang + "sort.next").rightClick(KeyHints.BACK));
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

    private void rename() {
        if (!picked()) return;
        String name = nameEdit.strip();
        if (name.isEmpty()) {
            v.say("name_empty");
            return;
        }
        if (name.equals(js(sel(), "n"))) {
            v.say("name_same");
            return;
        }
        JsonObject m = one(v.selId);
        m.addProperty("v", name);
        v.send("rename", m);
        nameField.setFocus(false);
        v.say("renamed", name);
    }

    private void fav() {
        if (!picked()) return;
        v.send("fav", one(v.selId));
        v.say(jb(sel(), "fav") ? "fav.off" : "fav.on", js(sel(), "n"));
    }

    private void active() {
        if (picked()) toggleActive(sel());
    }

    private void toggleActive(JsonObject p) {
        boolean on = jb(p, "act");
        int max = v.i("actMax");
        if (!on && max > 0 && v.i("act") >= max) {
            v.say(v.whyText("active_full").copy().withStyle(GadgetView.good(false)));
            return;
        }
        v.send("act", one(js(p, "id")));
        v.say(on ? "active.off" : "active.on", js(p, "n"));
    }

    private List<Component> activeBtnTip() {
        JsonObject p = sel();
        return List.of(v.tr("active"), GadgetView.onOff(p != null && jb(p, "act")), activeCount().copy().withStyle(ChatFormatting.GOLD),
                v.tr("active.info").withStyle(ChatFormatting.GRAY));
    }

    private void home() {
        if (!picked()) return;
        boolean on = jb(sel(), "home");
        v.send("sethome", one(on ? "" : v.selId));
        v.say(on ? "home.off" : "home.on", js(sel(), "n"));
    }

    /** The item in the hand that is not holding the tablet (main hand first). */
    static ItemStack otherHand(String tid) {
        var player = Minecraft.getInstance().player;
        if (player == null) return ItemStack.EMPTY;
        ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        ItemStack tablet = TabletClient.find(player, tid);
        if (main == tablet) return off;
        return main.isEmpty() ? (off == tablet ? ItemStack.EMPTY : off) : main;
    }

    private void icon(boolean auto) {
        if (!picked()) return;
        JsonObject m = one(v.selId);
        if (auto) {
            m.addProperty("clear", true);
            v.send("icon", m);
            v.say("icon.auto");
            return;
        }
        ItemStack hand = otherHand(v.tid);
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
        if (sel() != null) tip.add(v.tr(jb(sel(), "ica") ? "icon.is_auto" : "icon.is_set").withStyle(ChatFormatting.GOLD));
        tip.addAll(GadgetView.hints(KeyHints.of().click(v.lang + "icon.info").rightClick(v.lang + "icon.info.auto")));
        return tip;
    }

    private void remove() {
        if (!picked()) return;
        if (!armed()) {
            removeArmed = ScreenClock.millis();
            v.say("remove.again", js(sel(), "n"));
            return;
        }
        v.send("delete", one(v.selId));
        v.say("removed", js(sel(), "n"));
        v.selId = "";
        nameEdit = "";
        removeArmed = 0;
    }

    /** Open, with "Ask before other dimension": a second click within 3 s opens a trip to another dimension. */
    void open() {
        if (!picked()) return;
        openRow(sel());
    }

    private void openRow(JsonObject p) {
        var mc = Minecraft.getInstance();
        String here = mc.level == null ? "" : mc.level.dimension().identifier().toString();
        boolean cross = !js(p, "d").equals(here);
        if (cross && v.b("confirm") && js(p, "why").isEmpty() && ScreenClock.millis() - crossArmed > 3000) {
            crossArmed = ScreenClock.millis();
            v.say(v.tr("msg.confirm_cross", js(p, "n")).withStyle(ChatFormatting.GOLD));
            return;
        }
        crossArmed = 0;
        v.openPoint(p, false);
    }

    // ------------------------------------------------------------------ text

    private Component activeCount() {
        int max = v.i("actMax");
        return v.tr("active.count", v.i("act"), max == 0 ? "∞" : String.valueOf(max));
    }

    private List<Component> activeTip() {
        return List.of(v.tr("active"), activeCount().copy().withStyle(ChatFormatting.GOLD), v.tr("active.count.info").withStyle(ChatFormatting.GRAY));
    }

    private Component flags() {
        JsonObject p = sel();
        if (p == null) return Component.empty();
        return Component.empty()
                .append(PointText.on(Component.literal(jb(p, "fav") ? "★ " : ""), ChatFormatting.GOLD)) // #209: readable on light
                .append(PointText.on(Component.literal(jb(p, "home") ? "⌂ " : ""), ChatFormatting.AQUA))
                .append(PointText.on(Component.literal(jb(p, "act") ? "✔" : ""), ChatFormatting.GREEN));
    }

    private List<Component> flagsTip() {
        return List.of(v.tr("flags"), v.tr("flags.info").withStyle(ChatFormatting.GRAY));
    }

    private Component info(int line) {
        JsonObject p = sel();
        if (p == null) return line == 0 ? PointText.dim(v.tr(v.loaded ? "pick_point.hint" : "rows.loading")) : Component.empty();
        return switch (line) {
            case 0 -> PointText.on(Component.literal(js(p, "n")), ChatFormatting.GOLD);
            case 1 -> PointText.dimName(js(p, "d")).copy().append(" " + PointText.ji(p, "px") + " " + PointText.ji(p, "py") + " " + PointText.ji(p, "pz"));
            case 2 -> PointText.tr("used", PedestalList.ago(jl(p, "u")));
            default -> v.costLine(p);
        };
    }

    private Component state(int line) {
        JsonObject p = sel();
        if (p == null) return line == 0 ? PointText.dim(v.tr("dblclick.hint")) : Component.empty();
        return switch (line) {
            case 0 -> v.readyText(p);
            case 1 -> jb(p, "act") ? PointText.on(v.tr("active.yes"), ChatFormatting.GREEN) : PointText.dim(v.tr("active.no"));
            default -> PointText.dim(PointText.tr("far", js(p, "far")));
        };
    }

    private List<Component> detailTip() {
        JsonObject p = sel();
        return p == null ? List.of(v.tr("details"), v.tr("pick_point.hint").withStyle(ChatFormatting.GRAY)) : v.pointTip(p, v.tr("details").getString());
    }

    // ------------------------------------------------------------------ elements

    private final class Rows extends GuiElement<Rows> implements BackgroundRender {
        Rows(GuiElement<?> parent) {
            super(parent);
            setTooltip(this::tip);
            setTooltipDelay(5);
        }

        private int indexAt(double my) {
            return (int) Math.floor((my - yMin() - HEAD) / ROW_H);
        }

        private JsonObject rowAt(double my) {
            int k = indexAt(my);
            List<JsonObject> lib = lib();
            int idx = scroll + k;
            return my < yMin() + HEAD || k < 0 || k >= ROWS || idx >= lib.size() ? null : lib.get(idx);
        }

        private List<Component> tip() {
            double my = getModularGui().computeMouseY();
            if (my < yMin() + HEAD) return List.of(v.tr("cols"), v.tr("cols.info").withStyle(ChatFormatting.GRAY));
            JsonObject p = rowAt(my);
            if (p == null) return List.of(v.tr("lib"), v.tr("lib.info").withStyle(ChatFormatting.GRAY));
            List<Component> tip = v.pointTip(p, "");
            tip.addAll(GadgetView.hints(KeyHints.of().click(v.lang + "lib.row.info").doubleClick(v.lang + "lib.row.open")
                    .rightClick(v.lang + "lib.row.tick")));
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
            if (my < yMin() + HEAD) {
                v.say("cols_click");
                return true;
            }
            JsonObject p = rowAt(my);
            if (p == null) {
                v.say(lib().isEmpty() ? "lib.empty" : "no_row");
                return true;
            }
            if (!v.ready()) return true;
            if (button == 1) {
                UiSounds.Client.click();
                toggleActive(p);
                return true;
            }
            if (button != 0) return false;
            int k = indexAt(my) + scroll;
            long now = ScreenClock.millis();
            boolean twice = k == lastClick && now - lastClickAt < 350 && js(p, "id").equals(v.selId);
            lastClick = k;
            lastClickAt = now;
            UiSounds.Client.click();
            if (twice) {
                openRow(p);
                lastClick = -1;
            } else select(p);
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            // #214 (#196): the flat list: 18 px rows, the picked row lilac with its bar, a tick box for active
            double x = xMin(), y = yMin();
            int dim = ListColours.dim();
            r.drawString(v.tr("col.name").getString(), x + NAME_X, y + 3, dim, false);
            r.drawString(v.tr("col.far").getString(), x + FAR_X, y + 3, dim, false);
            r.drawString(v.tr("col.used").getString(), x + USED_X, y + 3, dim, false);
            PointText.headLine(r, x + 2, y + HEAD - 1, xSize() - 4);
            double top = y + HEAD;
            List<JsonObject> lib = lib();
            if (lib.isEmpty()) {
                if (v.loaded && v.s.has("lib") && v.i("np") == 0) {
                    // #214 audit: how points get in (the status box already says there are none)
                    r.drawWordWrap(v.tr("lib.empty.info"), x + 4, top + 4, (int) xSize() - 8, dim);
                    return;
                }
                r.drawString(v.tr(!v.loaded || !v.s.has("lib") ? "rows.loading" : "rows.none").getString(), x + 4, top + PointText.ROW_TEXT, dim, false);
                return;
            }
            scroll = Math.max(0, Math.min(scroll, Math.max(0, lib.size() - ROWS)));
            JsonObject hover = isMouseOver() ? rowAt(my) : null;
            for (int k = 0; k < ROWS && scroll + k < lib.size(); k++) {
                JsonObject p = lib.get(scroll + k);
                double ry = top + k * ROW_H, ty = ry + PointText.ROW_TEXT;
                boolean picked = js(p, "id").equals(v.selId);
                int text = PointText.row(r, x + 1, ry, xSize() - 2, ROW_H, picked, p == hover);
                FlatButton.checkBox(r, x + TICK_X, ry + 4.5, 9, jb(p, "act"), p == hover, true);
                r.renderItem(PointText.icon(p), x + ICON_X, ry + 4, 10);
                boolean ok = js(p, "why").isEmpty() || js(p, "why").equals("cooldown");
                String name = (jb(p, "fav") ? "★" : "") + (jb(p, "home") ? "⌂" : "") + js(p, "n");
                // #207: a name too long for its column wraps to two lines at a word gap instead of being cut
                PointText.drawRowName(r, name, x + NAME_X, ry, FAR_X - NAME_X - 2, ok ? text : PointText.dim(picked));
                PointText.drawTrim(r, js(p, "far"), x + FAR_X, ty, COL_W, PointText.dim(picked));
                PointText.drawTrim(r, PedestalList.ago(jl(p, "u")), x + USED_X, ty, COL_W, PointText.dim(picked));
            }
            ScrollMark.drawFlat(r, x + xSize() - 3, top, ROW_H, ROWS, lib.size(), scroll); // #214: the flat mark
        }
    }
}

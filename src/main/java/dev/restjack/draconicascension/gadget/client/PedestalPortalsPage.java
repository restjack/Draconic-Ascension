package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.ScrollMark;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.LocateButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.client.RadialWheel;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.pedestal.WheelGeo;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import static dev.restjack.draconicascension.gadget.client.PedestalBase.jb;
import static dev.restjack.draconicascension.gadget.client.PedestalBase.jl;
import static dev.restjack.draconicascension.gadget.client.PedestalBase.js;

/**
 * Portals page: the ring seen from above on the left (open portals glow; drop a dragged row on a segment to move that
 * point there), Back and Close all under it; on the right the tier's spots as rows (search, sort) with Open, Close and
 * Locate. Click a row to select it, double-click opens, right-click locates, drag onto the ring moves or swaps. With
 * no point at all (#84) the list shows an Advanced Dislocator and "Right-click me with a Dislocator to add its points".
 * <p>
 * #214 (#196): flat boxes and buttons, 18 px rows with the picked row lilac and a green bar; the columns are #, Name,
 * Far and State (#207: the State column has room for "Draconic+"; when it was last used is in the row's tooltip).
 */
final class PedestalPortalsPage {
    private static final int LIST_X = 89, LIST_Y = 16, LIST_W = PortalColumns.LIST_W, ROW_Y = 13, ROW_H = PointText.ROW, ROWS = 6,
            LIST_H = ROW_Y + ROWS * ROW_H + 2, BTN_Y = LIST_Y + LIST_H + 4;
    /** Column starts in a row: number, icon, name, far, state (#276: {@link PortalColumns}, State holds its words with the icon). */
    private static final int COL_N = PortalColumns.x(PortalColumns.N), COL_ICON = PortalColumns.x(PortalColumns.ICON),
            COL_NAME = PortalColumns.x(PortalColumns.NAME), COL_FAR = PortalColumns.x(PortalColumns.FAR),
            COL_STATE = PortalColumns.x(PortalColumns.STATE);
    private static final double RING_SCALE = 0.42;
    private final PedestalView v;
    private RadialWheel ring;
    int sel = -1, sort = PedestalList.SPOT, scroll;
    String query = "";
    private int dragFrom = -1, lastClickRow = -1;
    private long lastClickAt;
    private double dragX, dragY;
    private boolean dragging;

    PedestalPortalsPage(PedestalView v) {
        this.v = v;
    }

    void build(GuiElement<?> page) {
        v.box(page, 0, 2, 84, 84);
        ring = new RadialWheel(page, v.new SlotWheel(false, this::ringClick, () -> {}, () -> {})).setScale(RING_SCALE).setNumbersOnly(true);
        GadgetView.place(ring, page, 0, 2, 84, 84);
        GadgetView.place(v.textButton(page, () -> v.tr("back"), v::openBack, null, v::backTip), page, 0, 90, 84, 14);
        GadgetView.place(v.textButton(page, () -> v.tr("openall"), v::openAll, null, v.tip("openall")), page, 0, 106, 84, 14);
        GadgetView.place(v.textButton(page, () -> v.tr("closeall"), v::closeAll, null, v.tip("closeall")), page, 0, 122, 84, 14);
        GadgetView.place(v.label(page, () -> PointText.dim(v.tr("ring.hint")), com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align.LEFT)
                .setTooltip(v.tip("ring.hint")), page, 0, 140, 84, 9); // #209: readable grey on the light theme

        v.field(page, LIST_X, 0, 132, 32, () -> query, q -> {
            query = q;
            scroll = 0;
        }, "search", v.tip("search"));
        GadgetView.place(v.textButton(page, () -> v.tr("sort.btn", v.tr("sort." + PedestalList.SORT_KEYS[sort])), () -> sort(1), () -> sort(-1), this::sortTip),
                page, 226, 0, 62, 13);
        v.box(page, LIST_X, LIST_Y, LIST_W, LIST_H);
        GadgetView.place(new Rows(page), page, LIST_X, LIST_Y, LIST_W, LIST_H);

        // #214: greyed while no row is picked
        Supplier<Boolean> none = () -> sel < 0 || sel >= v.slotCount();
        GadgetView.place(v.textButton(page, () -> v.tr("open"), () -> withSel(v::openSlot), null, v.tip("open")).setDisabled(none), page, LIST_X, BTN_Y, 64, 14);
        GadgetView.place(v.textButton(page, () -> v.tr("close"), () -> withSel(v::closeSlot), null, v.tip("close")).setDisabled(none), page, 156, BTN_Y, 64, 14);
        GadgetView.place(v.textButton(page, () -> v.tr("locate"), () -> withSel(i -> v.locate(v.slotPoint(i))), null,
                () -> v.locateTip(sel >= 0 && sel < v.slotCount() ? v.slotPoint(sel) : null)).setDisabled(none), page, 223, BTN_Y, 65, 14);
    }

    private void withSel(java.util.function.IntConsumer action) {
        if (!v.ready()) return;
        if (sel < 0 || sel >= v.slotCount()) {
            v.say("pick_row");
            return;
        }
        action.accept(sel);
    }

    private void sort(int d) {
        sort = Math.floorMod(sort + d, PedestalList.SORTS);
        v.say("sorted", v.tr("sort." + PedestalList.SORT_KEYS[sort] + ".long"));
    }

    private List<Component> sortTip() {
        return GadgetView.withHints(List.of(v.tr("sort"), v.tr("sort." + PedestalList.SORT_KEYS[sort] + ".long").withStyle(ChatFormatting.GOLD),
                v.tr("sort.info").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
    }

    private void ringClick(int i, int button) {
        if (button == 1) {
            v.locate(v.slotPoint(i));
            return;
        }
        sel = i;
        JsonObject p = v.slotPoint(i);
        if (p == null) v.say("selected_empty", i + 1);
        else v.say("selected", i + 1, js(p, "n"));
    }

    void tick() {
        if (ring != null) ring.setDropTarget(dragging);
    }

    /** The rows shown: slot indices, searched and sorted like the server's library (favourites first). */
    List<Integer> rows() {
        List<Integer> out = new ArrayList<>();
        int n = v.slotCount();
        for (int i = 0; i < n; i++) {
            JsonObject p = v.slotPoint(i);
            if (query.isBlank() || (p != null && PedestalList.matches(js(p, "n"), query))) out.add(i);
        }
        Comparator<Integer> byName = Comparator.comparing(i -> js(v.slotPoint(i), "n").toLowerCase(Locale.ROOT));
        Comparator<Integer> order = switch (sort) {
            case PedestalList.NAME -> byName;
            case PedestalList.DISTANCE -> Comparator.<Integer>comparingLong(i -> {
                long d = jl(v.slotPoint(i), "dist");
                return d < 0 ? Long.MAX_VALUE : d;
            }).thenComparing(byName);
            case PedestalList.USED -> Comparator.<Integer>comparingLong(i -> {
                long u = jl(v.slotPoint(i), "u");
                return u < 0 ? Long.MAX_VALUE : u;
            }).thenComparing(byName);
            case PedestalList.COST -> Comparator.<Integer>comparingLong(i -> jl(v.slotPoint(i), "c")).thenComparing(byName);
            default -> Comparator.comparingInt(i -> i);
        };
        // empty spots last (except when sorted by spot), favourites first
        Comparator<Integer> full = Comparator.comparing((Integer i) -> sort != PedestalList.SPOT && v.slotPoint(i) == null)
                .thenComparing(i -> sort == PedestalList.SPOT || !jb(v.slotPoint(i), "fav")).thenComparing(order);
        out.sort(full);
        return out;
    }

    /** The spot list, drawn by hand: header, 9 rows of 13 px, mouse-wheel scroll, click / double-click / right-click / drag. */
    private final class Rows extends GuiElement<Rows> implements BackgroundRender {
        Rows(GuiElement<?> parent) {
            super(parent);
            setTooltip(this::tip);
            setTooltipDelay(5);
        }

        private int rowAt(double mx, double my) {
            if (mx < xMin() || mx > xMax()) return -1;
            int k = (int) Math.floor((my - yMin() - ROW_Y) / ROW_H);
            if (my < yMin() + ROW_Y || k < 0 || k >= ROWS) return -1;
            List<Integer> rows = rows();
            int idx = scroll + k;
            return idx < rows.size() ? rows.get(idx) : -1;
        }

        private List<Component> tip() {
            double mx = getModularGui().computeMouseX(), my = getModularGui().computeMouseY();
            if (my < yMin() + ROW_Y) return List.of(v.tr("cols"), v.tr("cols.info").withStyle(ChatFormatting.GRAY),
                    v.tr("cols.info2").withStyle(ChatFormatting.GRAY));
            if (v.noPoints()) return List.of(v.tr("sum.no_points"), v.tr("portals.empty.info").withStyle(ChatFormatting.GRAY));
            int slot = rowAt(mx, my);
            if (slot < 0) return GadgetView.withHints(List.of(v.tr("rows"), v.tr("rows.info").withStyle(ChatFormatting.GRAY)), rowHints());
            List<Component> tip = v.pointTip(v.slotPoint(slot), v.tr("spot", slot + 1).getString());
            tip.add(1, v.slotStateText(slot));
            tip.add(v.tr("rows.info").withStyle(ChatFormatting.DARK_GRAY));
            tip.addAll(GadgetView.hints(rowHints()));
            return tip;
        }

        private KeyHints rowHints() {
            return KeyHints.of().click(v.lang + "ring.seg.info").doubleClick(v.lang + "rows.open").rightClick(KeyHints.LOCATE)
                    .drag(v.lang + "rows.drag");
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double sx, double sy) {
            if (!isMouseOver()) return false;
            int max = Math.max(0, rows().size() - ROWS);
            scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(sy)));
            return true;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver()) return false;
            if (my < yMin() + ROW_Y) {
                v.say("cols_click");
                return true;
            }
            int slot = rowAt(mx, my);
            if (slot < 0) {
                v.say("no_row");
                return true;
            }
            if (button == 1) {
                UiSounds.Client.click();
                v.locate(v.slotPoint(slot));
                return true;
            }
            if (button != 0) return false;
            UiSounds.Client.click();
            long now = ScreenClock.millis();
            boolean twice = slot == lastClickRow && now - lastClickAt < 350;
            lastClickRow = slot;
            lastClickAt = now;
            sel = slot;
            if (twice) {
                v.toggleSlot(slot);
                lastClickRow = -1;
                return true;
            }
            ringClick(slot, 0);
            dragFrom = v.slotPoint(slot) == null ? -1 : slot;
            dragX = mx;
            dragY = my;
            dragging = false;
            return true;
        }

        @Override
        public void mouseMoved(double mx, double my) {
            super.mouseMoved(mx, my);
            if (dragFrom >= 0 && Math.hypot(mx - dragX, my - dragY) > 4) dragging = true;
        }

        @Override
        public boolean mouseReleased(double mx, double my, int button) {
            int from = dragFrom;
            boolean was = dragging;
            dragFrom = -1;
            dragging = false;
            if (from < 0 || !was) return false;
            WheelGeo.Hit h = ring.hitAt(mx, my);
            if (h.ring() != WheelGeo.OUTER_RING) {
                v.say("drag_miss");
                return true;
            }
            int to = h.index();
            if (to == from) {
                v.say("drag_same", to + 1);
                return true;
            }
            if (!v.editable()) return true;
            JsonObject p = v.slotPoint(from);
            JsonObject m = new JsonObject();
            m.addProperty("s", to);
            m.addProperty("p", js(p, "id"));
            v.send("spot", m);
            JsonObject there = v.slotPoint(to);
            if (there == null) v.say("moved", js(p, "n"), to + 1);
            else v.say("swapped", js(p, "n"), js(there, "n"));
            sel = to;
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            double x = xMin(), y = yMin();
            int dim = ListColours.dim();
            r.drawString(v.tr("col.n").getString(), x + COL_N, y + 3, dim, false);
            r.drawString(v.tr("col.name").getString(), x + COL_NAME, y + 3, dim, false);
            r.drawString(v.tr("col.far").getString(), x + COL_FAR, y + 3, dim, false);
            r.drawString(v.tr("col.state").getString(), x + COL_STATE, y + 3, dim, false);
            PointText.headLine(r, x + 2, y + ROW_Y - 1, xSize() - 4);
            if (v.noPoints() && query.isBlank()) { // #84: an empty pedestal shows the way instead of empty rows
                r.renderItem(new net.minecraft.world.item.ItemStack(com.brandon3055.draconicevolution.init.DEContent.DISLOCATOR_ADVANCED.get()),
                        x + 6, y + ROW_Y + 6);
                r.drawWordWrap(v.tr("sum.no_points"), x + 28, y + ROW_Y + 6, (int) xSize() - 34, ListColours.on(0xFFFFD040));
                r.drawWordWrap(v.tr("portals.empty.info"), x + 28, y + ROW_Y + 30, (int) xSize() - 34, dim);
                return;
            }
            List<Integer> rows = rows();
            if (rows.isEmpty()) {
                r.drawString(v.tr(v.slotCount() == 0 ? "rows.loading" : "rows.none").getString(), x + 4, y + ROW_Y + PointText.ROW_TEXT, dim, false);
                return;
            }
            scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() - ROWS)));
            int hover = isMouseOver() ? rowAt(mx, my) : -1;
            for (int k = 0; k < ROWS && scroll + k < rows.size(); k++) {
                int slot = rows.get(scroll + k);
                double ry = y + ROW_Y + k * ROW_H, ty = ry + PointText.ROW_TEXT;
                boolean picked = slot == sel;
                int text = PointText.row(r, x + 1, ry, xSize() - 2, ROW_H, picked, slot == hover);
                if (!picked && v.slotState(slot) >= 0) r.rect(x + 1, ry, 2, ROW_H, ListColours.on(0xFF60FFE0)); // open now
                JsonObject p = v.slotPoint(slot);
                r.drawString(String.valueOf(slot + 1), x + COL_N, ty, picked ? ListColours.pickedDim() : ListColours.on(0xFFFFE080), false);
                if (p == null) {
                    r.drawString(v.tr("empty").getString(), x + COL_NAME, ty, PointText.dim(picked), false);
                    continue;
                }
                r.renderItem(v.icon(p), x + COL_ICON, ry + 4, 10);
                String name = (jb(p, "fav") ? "★" : "") + js(p, "n") + (jb(p, "ped") ? "↔" : "");
                PedestalBase.drawTrim(r, name, x + COL_NAME, ty, PortalColumns.w(PortalColumns.NAME), text);
                PedestalBase.drawTrim(r, js(p, "far"), x + COL_FAR, ty, PortalColumns.w(PortalColumns.FAR), text);
                Component state = v.slotStateText(slot);
                PedestalBase.drawTrim(r, picked ? Component.literal(state.getString()) : state, x + COL_STATE, ty, PortalColumns.w(PortalColumns.STATE), text);
                if (v.located(p)) r.texRect(GadgetView.icon(() -> LocateButton.ICON_SMALL).get(), x + COL_ICON + 4, ry + 9, 8, 8); // located in the world now (#91)
            }
            ScrollMark.drawFlat(r, x + xSize() - 4, y + ROW_Y, ROW_H, ROWS, rows.size(), scroll); // #214: the flat mark
            if (dragging && dragFrom >= 0) {
                JsonObject p = v.slotPoint(dragFrom);
                String t = js(p, "n");
                double w = r.font().width(t) + 4;
                r.rect(mx + 6, my - 4, w, 11, 0xC0302040);
                r.drawString(t, mx + 8, my - 2, 0xFFFFFFFF, false);
            }
        }
    }
}

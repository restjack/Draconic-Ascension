package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.FlatButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.tablet.TabletService;
import dev.restjack.draconicascension.tablet.client.TabletClient;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The Portal Tablet's screen (job 07), 316 x 236 like the pedestal's: four pages behind word tabs, Points (the whole
 * list, 50 rows a page from the server, with the check marks that make points active), Capture (save where you
 * stand), Portal (open, Back, Recall home, Party portal, the portals open now) and Settings (home pedestal and sync,
 * toggles, hotkeys); one status box for every page, its second line the charge and the cooldown. #214: the flat
 * look (style guide 1b), word tabs, the title alone on top. Right-click the tablet or
 * press Alt+T. The pages are built by {@link TabletPointsPage}, {@link TabletCapturePage}, {@link TabletPortalPage}
 * and {@link TabletSettingsPage}.
 */
public final class TabletView extends TabletBase {
    static final int W = 298, H = 236, PAGE_X = 5, PAGE_Y = 36, PAGE_W = 288, PAGE_H = 168;
    static final int POINTS = 0, CAPTURE = 1, PORTAL = 2, SETTINGS = 3;
    static final String[] TAB_KEYS = {"points", "capture", "portal", "settings"};
    private static final int[] SERVER_TAB = {TabletService.TAB_POINTS, TabletService.TAB_CAPTURE, TabletService.TAB_PORTAL, TabletService.TAB_SETTINGS};

    int tab;
    /** Points page: the server's sort, search and page; the picked point (also the Portal page's "Open" card). */
    int libSort = PedestalList.NAME, libPg;
    String libQ = "", selId = "";
    final List<GuiTextField> fields = new ArrayList<>();
    final TabletPointsPage points = new TabletPointsPage(this);
    final TabletCapturePage capture = new TabletCapturePage(this);
    final TabletPortalPage portal = new TabletPortalPage(this);
    final TabletSettingsPage settings = new TabletSettingsPage(this);

    TabletView(String tid, int tab) {
        super(tid);
        this.tab = tab;
    }

    @Override int viewTab() { return SERVER_TAB[tab]; }
    @Override int width() { return W; }
    @Override int height() { return H; }

    @Override
    JsonObject viewState() {
        JsonObject v = super.viewState();
        v.addProperty("pg", libPg);
        v.addProperty("sort", libSort);
        v.addProperty("q", libQ);
        v.addProperty("sel", selId);
        return v;
    }

    @Override
    void build(GuiElement<?> root) {
        // #214 (#196): flat word tabs like the pedestal's, and the title alone on top (the charge is in the status
        // box's second line and its tooltip, the cooldown wait too)
        PedestalView.tabs(this, root, TAB_KEYS, () -> tab, this::pick);
        points.build(page(root, POINTS));
        capture.build(page(root, CAPTURE));
        portal.build(page(root, PORTAL));
        settings.build(page(root, SETTINGS));
        statusBox(root, PAGE_X, 208, PAGE_W, this::summary, this::secondLine);
    }

    /** A page: the full page area, shown only while its tab is picked. */
    private GuiElement<?> page(GuiElement<?> root, int t) {
        GuiElement<?> page = new GuiElement<>(root);
        place(page, root, PAGE_X, PAGE_Y, PAGE_W, PAGE_H);
        page.setEnabled(() -> tab == t);
        return page;
    }

    /** #10: the Network Map, a block action in the side column (its own screen; Esc comes back here). */
    @Override
    void sideButtons(dev.restjack.draconicascension.ui.SideButtons side) {
        side.button(() -> dev.restjack.draconicascension.ui.FlatButton.hdSprite("network"),
                () -> List.of(tr("map"), tr("map.info").withStyle(ChatFormatting.GRAY)),
                dev.restjack.draconicascension.catalyst.client.CatalystClient::openMap, null);
    }

    /** #167: the side Settings button opens the Settings tab; a second click goes back to the tab you came from. */
    private int backTab = POINTS;

    @Override boolean settingsIsTab() { return true; }
    @Override boolean onSettingsTab() { return tab == SETTINGS; }

    @Override
    void settingsTab() {
        if (tab == SETTINGS) {
            pick(backTab == SETTINGS ? POINTS : backTab);
        } else {
            backTab = tab;
            pick(SETTINGS);
        }
    }

    private void pick(int t) {
        for (GuiTextField f : fields) f.setFocus(false);
        tab = t;
        // #303: no "Page: X" message: it hid the state in the status box for 2 s; the tab shows the page (as #286, #300)
        send("get");
    }

    // ------------------------------------------------------------------ shared building blocks for the pages

    GuiElement<?> box(GuiElement<?> page, int x, int y, int w, int h) {
        return place(FlatButton.box(page), page, x, y, w, h);
    }

    GuiTextField field(GuiElement<?> page, int x, int y, int w, int max, Supplier<String> get, Consumer<String> set, String hint,
                       Supplier<List<Component>> tip) {
        GuiTextField tf = PedestalView.field(this, page, x, y, w, max, get, set, hint, tip);
        fields.add(tf);
        return tf;
    }

    /** A plain text button: click and right-click, with a tooltip. */
    GuiButton textButton(GuiElement<?> page, Supplier<Component> text, Runnable click, Runnable right, Supplier<List<Component>> tip) {
        return PedestalView.button(page, text, click, right, tip);
    }

    Supplier<List<Component>> tip(String key) {
        return () -> List.of(tr(key), tr(key + ".info").withStyle(ChatFormatting.GRAY));
    }

    /** The picked point (Points page), from this page of the library or the server's {@code sel}. */
    JsonObject selected() {
        if (selId.isEmpty()) return null;
        JsonObject sel = obj("sel");
        if (sel != null && PointText.js(sel, "id").equals(selId)) return sel;
        for (JsonObject p : PointText.objects(arr("lib"))) if (PointText.js(p, "id").equals(selId)) return p;
        for (JsonObject p : wheelPoints()) if (PointText.js(p, "id").equals(selId)) return p;
        return null;
    }

    // ------------------------------------------------------------------ keys, escape, data

    @Override
    boolean typing() {
        for (GuiTextField f : fields) if (f.isFocused()) return true;
        return false;
    }

    @Override
    boolean escape() {
        for (GuiTextField f : fields) {
            if (f.isFocused()) {
                f.setFocus(false);
                return true;
            }
        }
        return false;
    }

    @Override
    void onReceive() {
        super.onReceive();
        points.received();
        capture.received();
    }

    @Override
    List<Component> infoTip() {
        // #214: plain lines in the window's text colour; the charge and the cooldown moved here from the top row
        return List.of(title(),
                Component.translatable("tooltip.draconicascension.dislocator_tablet.what"),
                tr("info.open", TabletClient.OPEN.getTranslatedKeyMessage(), TabletClient.keyName(TabletClient.WHEEL)), // #255: bound keys
                tr("info.active"),
                tr("info.sync"),
                tr("info.cost"),
                tr("charge.info"),
                tr("info.cd")); // #272: the cooldown's length is the stats card's row (infoStats)
    }

    @Override
    boolean hasInfoStats() {
        return true;
    }

    /** #272: the Info window's numbers, a stats card: the cooldown after each portal (was "Cooldown: 30 s after ..." in the text). */
    @Override
    List<StatRows.Row> infoStats() {
        return List.of(StatRows.row(tr("info.row.cd"), tr("info.row.cd.value", NumberFormat.seconds(i("cdmax")))));
    }
}

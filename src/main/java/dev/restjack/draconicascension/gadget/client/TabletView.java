package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import dev.restjack.draconicascension.ui.UiIcons;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.tablet.TabletService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The Portal Tablet's screen (job 07), 316 x 236 like the pedestal's: four pages behind icon tabs, Points (the whole
 * list, 50 rows a page from the server, with the check marks that make points active), Capture (save where you
 * stand), Portal (open, Back, Recall home, Party portal, the portals open now) and Settings (home pedestal and sync,
 * toggles, hotkeys); the charge and the cooldown top right; one status box for every page. Right-click the tablet or
 * press Alt+T. The pages are built by {@link TabletPointsPage}, {@link TabletCapturePage}, {@link TabletPortalPage}
 * and {@link TabletSettingsPage}.
 */
public final class TabletView extends TabletBase {
    static final int W = 298, H = 236, PAGE_X = 5, PAGE_Y = 36, PAGE_W = 288, PAGE_H = 168;
    static final int POINTS = 0, CAPTURE = 1, PORTAL = 2, SETTINGS = 3;
    static final String[] TAB_KEYS = {"points", "capture", "portal", "settings"};
    private static final String[] TAB_ICONS = {UiIcons.TAB_POINTS.sprite(), "capture", UiIcons.TAB_PORTALS.sprite(), UiIcons.SETTINGS.sprite()};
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
        for (int k = 0; k < TAB_KEYS.length; k++) {
            int t = k;
            place(toggle(root, () -> TAB_ICONS[t], () -> pick(t), () -> tab == t,
                    () -> List.of(tr("tab." + TAB_KEYS[t]), tr("tab." + TAB_KEYS[t] + ".info").withStyle(ChatFormatting.GRAY))),
                    root, PAGE_X + k * 18, 16, 16, 16);
        }
        place(label(root, () -> tr("tab." + TAB_KEYS[tab]), Align.LEFT)
                .setTooltip(() -> List.of(tr("tab." + TAB_KEYS[tab]), tr("tab." + TAB_KEYS[tab] + ".info").withStyle(ChatFormatting.GRAY))),
                root, PAGE_X + 4 * 18 + 4, 20, 100, 9);
        // the charge bar and the cooldown, top right
        place(new ChargeBar(root), root, 186, 17, 60, 6);
        // the cooldown only while it runs: "ready" is already in the status line, and with it a Draconic charge didn't fit
        place(label(root, () -> cooldown() > 0 ? Component.empty().append(chargeText()).append(" ").append(cooldownText()) : chargeText(), Align.LEFT)
                .setTooltip(this::chargeTip), root, 186, 25, W - 4 - 186, 9); // #65: ends at the 4 px margin (was 120 wide, past the window)
        points.build(page(root, POINTS));
        capture.build(page(root, CAPTURE));
        portal.build(page(root, PORTAL));
        settings.build(page(root, SETTINGS));
        statusBox(root, PAGE_X, 208, PAGE_W, this::summary, this::secondLine);
    }

    private List<Component> chargeTip() {
        List<Component> tip = new ArrayList<>();
        tip.add(tr("charge"));
        tip.add(chargeText());
        tip.add(cooldownText());
        tip.add(tr("charge.info").withStyle(ChatFormatting.GRAY));
        tip.add(tr("cd.info", NumberFormat.seconds(i("cdmax"))).withStyle(ChatFormatting.GRAY));
        return tip;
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
        say("tab", tr("tab." + TAB_KEYS[t]));
        send("get");
    }

    // ------------------------------------------------------------------ shared building blocks for the pages

    GuiRectangle box(GuiElement<?> page, int x, int y, int w, int h) {
        GuiRectangle r = tk.shadedBorder(page).fill(Palette.Slot::fill);
        place(r, page, x, y, w, h);
        return r;
    }

    GuiTextField field(GuiElement<?> page, int x, int y, int w, int max, Supplier<String> get, Consumer<String> set, String hint,
                       Supplier<List<Component>> tip) {
        var f = tk.createTextField(page);
        place(f.container(), page, x, y, w, 13);
        GuiTextField tf = f.field().setMaxLength(max);
        tf.setTextState(TextState.create(get, set));
        tf.setSuggestion(() -> tf.getValue().isEmpty() && !tf.isFocused() ? tr(hint) : Component.empty());
        f.container().setTooltip(tip);
        fields.add(tf);
        return tf;
    }

    /** A plain text button: click and right-click, with a tooltip. */
    GuiButton textButton(GuiElement<?> page, Supplier<Component> text, Runnable click, Runnable right, Supplier<List<Component>> tip) {
        GuiButton b = tk.createFlat3DButton(page, text).setTooltip(tip).onPress(click, GuiButton.LEFT_CLICK);
        if (right != null) b.onPress(right, GuiButton.RIGHT_CLICK);
        return b;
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
        return List.of(title(),
                Component.translatable("tooltip.draconicascension.dislocator_tablet.what").withStyle(ChatFormatting.GRAY),
                tr("info.open").withStyle(ChatFormatting.GRAY),
                tr("info.active").withStyle(ChatFormatting.GRAY),
                tr("info.sync").withStyle(ChatFormatting.GRAY),
                tr("info.cost").withStyle(ChatFormatting.GRAY));
    }

    /** The charge bar: tier-coloured fill on a dark track. */
    private final class ChargeBar extends GuiElement<ChargeBar> implements BackgroundRender {
        private static final int[] RGB = {0xFF5FB0FF, 0xFFA64DFF, 0xFFFF8A1E, 0xFFFF3355};

        ChargeBar(GuiElement<?> parent) {
            super(parent);
            setTooltip(TabletView.this::chargeTip);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver()) return false;
            if (ready()) say(Component.empty().append(tr("charge.short")).append(" ").append(chargeText()));
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            double x = xMin(), y = yMin(), w = xSize(), h = ySize();
            r.rect(x, y, w, h, 0xFF101018);
            long m = Math.max(1, l("m"));
            double f = Math.max(0, Math.min(1, l("e") / (double) m));
            if (f > 0) r.rect(x + 1, y + 1, (w - 2) * f, h - 2, RGB[tier()]);
        }
    }
}

package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.UiFont;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.pedestal.PedestalTile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Portal Pedestal screen (job 06; shown name since #124), 316 x 236. Five pages behind icon tabs: Portals (the ring and the
 * spots), Points (the whole library, 50 rows a page from the server), Add points (a Dislocator's list to tick), Power
 * and Settings; one status box for every page. Sneak + right-click the pedestal (or Manage / Tab on the wheel) opens it.
 * The pages are built by {@link PedestalPortalsPage}, {@link PedestalPointsPage}, {@link PedestalAddPage},
 * {@link PedestalPowerPage} and {@link PedestalSettingsPage}.
 * <p>
 * #214 (#196): the flat look (style guide 1b): text tabs (the open one filled, a blue line under it) in place of the
 * icon toggles with their red corners, flat boxes, fields and buttons, a soft status box, 18 px list rows.
 */
public final class PedestalView extends PedestalBase {
    static final int W = 298, H = 236, PAGE_X = 5, PAGE_Y = 36, PAGE_W = 288, PAGE_H = 168;
    static final int PORTALS = 0, POINTS = 1, ADD = 2, POWER = 3, SETTINGS = 4;
    static final String[] TAB_KEYS = {"portals", "points", "add", "power", "settings"};
    private static final int[] SERVER_TAB = {PedestalTile.TAB_PORTALS, PedestalTile.TAB_POINTS, PedestalTile.TAB_ADD, PedestalTile.TAB_POWER, PedestalTile.TAB_SETTINGS};

    int tab;
    /** Points page: the server's sort, search and page. */
    int libSort = PedestalList.NAME, libPg;
    String libQ = "";
    /** Add page: the inventory slot of the picked Dislocator (-1 none). */
    int disInv = -1;
    final List<GuiTextField> fields = new ArrayList<>();
    final PedestalPortalsPage portals = new PedestalPortalsPage(this);
    final PedestalPointsPage points = new PedestalPointsPage(this);
    final PedestalAddPage add = new PedestalAddPage(this);
    final PedestalPowerPage power = new PedestalPowerPage(this);
    final PedestalSettingsPage settings = new PedestalSettingsPage(this);

    PedestalView(BlockPos pos) {
        this(pos, PORTALS);
    }

    PedestalView(BlockPos pos, int tab) {
        super(pos);
        this.tab = tab;
    }

    /** Opens the screen (client). */
    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new GadgetScreen(new PedestalView(pos)));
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
        v.addProperty("inv", disInv);
        return v;
    }

    @Override
    void build(GuiElement<?> root) {
        tabs(root, TAB_KEYS, () -> tab, this::pick);
        portals.build(page(root, PORTALS));
        points.build(page(root, POINTS));
        add.build(page(root, ADD));
        power.build(page(root, POWER));
        settings.build(page(root, SETTINGS));
        statusBox(root, PAGE_X, 208, PAGE_W, this::summary, this::powerLine);
    }

    /**
     * #214: the flat text tabs (style guide 1b "Tab"), each as wide as its word in the screen's font and 5 px a side; the
     * open one has the fill and the blue line. Shared with the tablet's screen.
     */
    static void tabs(GadgetView v, GuiElement<?> root, String[] keys, java.util.function.IntSupplier open, java.util.function.IntConsumer pick) {
        int x = PAGE_X;
        for (int k = 0; k < keys.length; k++) {
            int t = k;
            String key = keys[k];
            int w = UiFont.current().width(v.tk.translate("tab." + key)) + 10;
            GuiButton b = FlatButton.tab(root, () -> v.tk.translate("tab." + key), () -> FlatButton.ON).onPress(() -> pick.accept(t))
                    .setToggleMode(() -> open.getAsInt() == t)
                    .setTooltip(() -> List.of(v.tk.translate("tab." + key), v.tk.translate("tab." + key + ".info").withStyle(ChatFormatting.GRAY)));
            place(b, root, x, 16, w, 15);
            x += w + 2;
        }
    }

    private void tabs(GuiElement<?> root, String[] keys, java.util.function.IntSupplier open, java.util.function.IntConsumer pick) {
        tabs(this, root, keys, open, pick);
    }

    /** A page: the full page area, shown only while its tab is picked. */
    private GuiElement<?> page(GuiElement<?> root, int t) {
        GuiElement<?> page = new GuiElement<>(root);
        place(page, root, PAGE_X, PAGE_Y, PAGE_W, PAGE_H);
        page.setEnabled(() -> tab == t);
        return page;
    }

    /** #167: the side Settings button opens the Settings tab; a second click goes back to the tab you came from. */
    private int backTab = PORTALS;

    @Override boolean settingsIsTab() { return true; }
    @Override boolean onSettingsTab() { return tab == SETTINGS; }

    @Override
    void settingsTab() {
        if (tab == SETTINGS) {
            pick(backTab == SETTINGS ? PORTALS : backTab);
        } else {
            backTab = tab;
            pick(SETTINGS);
        }
    }

    private void pick(int t) {
        for (GuiTextField f : fields) f.setFocus(false);
        tab = t;
        // #303: no "Page: X" message: it hid the state in the status box for 2 s; the tab shows the page (as #286, #300)
        send("get"); // the page's data (library, Dislocators, graph) comes with the next state
    }

    // ------------------------------------------------------------------ shared building blocks for the pages

    /** #214: a flat list or info box ({@link FlatButton#box}). */
    GuiElement<?> box(GuiElement<?> page, int x, int y, int w, int h) {
        return place(FlatButton.box(page), page, x, y, w, h);
    }

    GuiTextField field(GuiElement<?> page, int x, int y, int w, int max, Supplier<String> get, Consumer<String> set, String hint,
                       Supplier<List<Component>> tip) {
        GuiTextField tf = field(this, page, x, y, w, max, get, set, hint, tip);
        fields.add(tf);
        return tf;
    }

    /** #214: a flat text field ({@link FlatButton#field}), its hint in grey while it is empty and not being typed in. Shared with the tablet. */
    static GuiTextField field(GadgetView v, GuiElement<?> page, int x, int y, int w, int max, Supplier<String> get, Consumer<String> set, String hint,
                              Supplier<List<Component>> tip) {
        GuiTextField[] tf = new GuiTextField[1];
        var f = FlatButton.field(v.tk, page, () -> tf[0] != null && (tf[0].isFocused() || !tf[0].getValue().isEmpty()) ? Component.empty() : v.tk.translate(hint));
        place(f.container(), page, x, y, w, 13);
        tf[0] = f.field().setMaxLength(max);
        tf[0].setTextState(TextState.create(get, set));
        f.container().setTooltip(tip);
        return tf[0];
    }

    /** A plain text button (#214: flat): click and right-click, with a tooltip. */
    GuiButton textButton(GuiElement<?> page, Supplier<Component> text, Runnable click, Runnable right, Supplier<List<Component>> tip) {
        return button(page, text, click, right, tip);
    }

    /** #214: a flat text button ({@link FlatButton#create}): click and right-click, with a tooltip. Shared with the tablet. */
    static GuiButton button(GuiElement<?> page, Supplier<Component> text, Runnable click, Runnable right, Supplier<List<Component>> tip) {
        GuiButton b = FlatButton.create(page, text).setTooltip(tip).onPress(click, GuiButton.LEFT_CLICK);
        if (right != null) b.onPress(right, GuiButton.RIGHT_CLICK);
        return b;
    }

    Supplier<List<Component>> tip(String key) {
        return () -> List.of(tr(key), tr(key + ".info").withStyle(ChatFormatting.GRAY));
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
    boolean keyPressed(int key) {
        return tab == PORTALS && numberKey(key);
    }

    @Override
    void onReceive() {
        super.onReceive();
        points.received();
        add.received();
        settings.received();
    }

    @Override
    void tick() {
        portals.tick();
    }

    /** #214: the redstone output moved off the Settings page to the side column (nothing to set: hover for what it gives). */
    @Override
    void sideButtons(SideButtons side) {
        side.button(icon(() -> UiIcons.REDSTONE.sprite()), settings::redTip, () -> say("redstone_click"), () -> say("redstone_click"));
    }

    @Override
    List<Component> infoTip() {
        // #209: the window's own text colour, the quick start heading in gold made readable on the light theme
        return List.of(title(),
                Component.translatable("tooltip.draconicascension.dislocator_pedestal.what"),
                PointText.on(tr("info.start"), ChatFormatting.GOLD), // #124: quick start, 1. power it, 2. add points, 3. open a portal
                tr("info.power"),
                tr("info.add"),
                tr("info.open"),
                tr("info.keys"),
                // #214: the computer functions, from the old Settings group
                tr("computer"),
                tr("computer.info"));
    }
}

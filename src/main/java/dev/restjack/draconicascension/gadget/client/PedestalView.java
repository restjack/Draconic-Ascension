package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import dev.restjack.draconicascension.ui.UiIcons;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonObject;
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
 */
public final class PedestalView extends PedestalBase {
    static final int W = 298, H = 236, PAGE_X = 5, PAGE_Y = 36, PAGE_W = 288, PAGE_H = 168;
    static final int PORTALS = 0, POINTS = 1, ADD = 2, POWER = 3, SETTINGS = 4;
    static final String[] TAB_KEYS = {"portals", "points", "add", "power", "settings"};
    private static final String[] TAB_ICONS = {UiIcons.TAB_PORTALS.sprite(), UiIcons.TAB_POINTS.sprite(), UiIcons.ADD.sprite(),
            UiIcons.TAB_POWER.sprite(), UiIcons.SETTINGS.sprite()};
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
        for (int k = 0; k < TAB_KEYS.length; k++) {
            int t = k;
            place(toggle(root, () -> TAB_ICONS[t], () -> pick(t), () -> tab == t,
                    () -> List.of(tr("tab." + TAB_KEYS[t]), tr("tab." + TAB_KEYS[t] + ".info").withStyle(ChatFormatting.GRAY))),
                    root, PAGE_X + k * 18, 16, 16, 16);
        }
        place(label(root, () -> tr("tab." + TAB_KEYS[tab]), Align.LEFT)
                .setTooltip(() -> List.of(tr("tab." + TAB_KEYS[tab]), tr("tab." + TAB_KEYS[tab] + ".info").withStyle(ChatFormatting.GRAY))),
                root, PAGE_X + 5 * 18 + 4, 20, 150, 9);
        portals.build(page(root, PORTALS));
        points.build(page(root, POINTS));
        add.build(page(root, ADD));
        power.build(page(root, POWER));
        settings.build(page(root, SETTINGS));
        statusBox(root, PAGE_X, 208, PAGE_W, this::summary, this::powerLine);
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
        say("tab", tr("tab." + TAB_KEYS[t]));
        send("get"); // the page's data (library, Dislocators, graph) comes with the next state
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
    com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton textButton(GuiElement<?> page, Supplier<Component> text, Runnable click,
                                                                                    Runnable right, Supplier<List<Component>> tip) {
        var b = tk.createFlat3DButton(page, text).setTooltip(tip).onPress(click, com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton.LEFT_CLICK);
        if (right != null) b.onPress(right, com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton.RIGHT_CLICK);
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

    @Override
    List<Component> infoTip() {
        return List.of(title(),
                Component.translatable("tooltip.draconicascension.dislocator_pedestal.what").withStyle(ChatFormatting.GRAY),
                tr("info.start").withStyle(ChatFormatting.GOLD), // #124: quick start, 1. power it, 2. add points, 3. open a portal
                tr("info.power").withStyle(ChatFormatting.GRAY),
                tr("info.add").withStyle(ChatFormatting.GRAY),
                tr("info.open").withStyle(ChatFormatting.GRAY),
                tr("info.keys").withStyle(ChatFormatting.GRAY));
    }
}

package dev.restjack.draconicascension.vault.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.CreativeTier;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SlotCount;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.UiFont;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiEntityRenderer;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.SliderState;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Position;
import dev.restjack.draconicascension.vault.RiftVaults;
import dev.restjack.draconicascension.vault.VaultClientConfig;
import dev.restjack.draconicascension.vault.VaultDragMove;
import dev.restjack.draconicascension.vault.VaultWheelGuard;
import dev.restjack.draconicascension.vault.VaultInventoryOps;
import dev.restjack.draconicascension.vault.VaultKey;
import dev.restjack.draconicascension.vault.VaultLayout;
import dev.restjack.draconicascension.vault.VaultLogic;
import dev.restjack.draconicascension.vault.VaultMenu;
import dev.restjack.draconicascension.vault.VaultNetwork;
import dev.restjack.draconicascension.vault.VaultSearch;
import dev.restjack.draconicascension.vault.VaultSlot;
import dev.restjack.draconicascension.vault.VaultSort;
import dev.restjack.draconicascension.vault.TerminalStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Rift Vault screen (job 19). Run 2f redesign ("Forged" skin, docs/jobs/19-run-2f-2g.md, positions from
 * {@link VaultLayout}):
 * <ul>
 *     <li>Header: the channel name (or the tier) with three colour dots, the tier in the accent colour under it, a thin
 *     fill bar (tooltip: slots used, per-slot limit, multiplier, percent), the others viewing, the search box (search
 *     icon, tier-coloured border, glow when focused, hit count; synced both ways with JEI's search; Enter saves it, the
 *     last 5 drop down while the box is focused and empty).</li>
 *     <li>The grid at full width (the info panel is gone) and 6 buttons: Settings, Sort (right-click: the order menu;
 *     the badge shows the order), Fill existing, Deposit, Restock, Pin (lights in the tier colour while on).</li>
 *     <li>Messages are pop-up hints at the bottom (about 2 s), or the status line, by the player's choice.</li>
 *     <li>The player area as in survival: armour, model, offhand, 3x9 and hotbar; the crafting 3x3 on the right.</li>
 *     <li>Clicks: Ctrl+Shift-click moves every stack of that item; the wheel over a slot sends one item across (up) or
 *     pulls one back (down), over the scroll bar, a gap, or with Shift it scrolls; Alt-click locks a player slot.</li>
 *     <li>#297: a middle click over the grid sorts (in creative only on an empty spot: on an item it stays vanilla's pick);
 *     Shift + drag shift-clicks every vault or player slot the cursor passes, once each ({@link VaultDragMove}).</li>
 * </ul>
 * The settings page ({@link VaultSettingsPage}) covers the grid. Rule A: settings change only when the screen was
 * opened at the vault (the server checks again).
 */
public class VaultScreen extends ContainerGuiProvider<VaultMenu> {
    static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.rift_vault");
    /** Screen export only (set before the screen is built): lay out as if the window were this size. */
    private int[] forcedScreen;

    VaultMenu menu;
    private ModularGui gui;
    private VaultLogic.Grid grid = new VaultLogic.Grid(VaultLogic.COLUMNS, 1, 1);
    VaultLayout.Layout lay = VaultLayout.of(grid, 0, false, false);
    boolean settings;
    /** Set when the settings page re-keys the vault: the screen the server opens next starts on the settings page. */
    static long reopenSettingsUntil;
    boolean craft = VaultClientConfig.craft();
    /** Pin mode: a click on a vault slot pins or unpins it (the Pin button). */
    boolean pinMode;
    boolean sortMenu;
    private String query = "";
    private VaultSearch.Query parsed = VaultSearch.EMPTY;
    private final Map<ItemResource, Boolean> matchCache = new HashMap<>();
    private GuiTextField searchField;
    private boolean searchOpen;
    /** Two-way JEI sync: the text both showed after the last sync. */
    private String lastSynced = "";
    /** Messages: the newest first, each with the time it came. */
    private final Deque<Message> messages = new ArrayDeque<>();
    private long lastServerMessage;
    private VaultSettingsPage settingsPage;
    private Input input;
    /** #297: the Shift + drag under way (the {@link Screen} feeds it). */
    final VaultDragMove drag = new VaultDragMove();
    /** #304: slots another mod (Mouse Tweaks' wheel tweak) clicked on the current scroll; the wheel move skips them. */
    final VaultWheelGuard wheel = new VaultWheelGuard();
    private double dragX, dragY;

    record Message(Component text, long at) {}

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
        GuiElement<?> content = root.getContentElement();
        Background bg = new Background(content);
        bg.constrain(LEFT, match(content.get(LEFT))).constrain(TOP, match(content.get(TOP)))
                .constrain(WIDTH, match(content.get(WIDTH))).constrain(HEIGHT, match(content.get(HEIGHT)));
        return root;
    }

    static MutableComponent tr(String key, Object... args) {
        return TOOLKIT.translate(key, args);
    }

    VaultMenu.View view() {
        return menu.view;
    }

    int tier() {
        return view().tier();
    }

    /** #215: the shown tier name, "Creative" for a Creative Vault. */
    Component tierName() {
        return CreativeTier.tierName(view().creative(), RiftVaults.tierName(tier()));
    }

    boolean controls() {
        return VaultLogic.showsControl(VaultLogic.Change.NAME, menu.atBlock);
    }

    // ------------------------------------------------------------------ messages

    /** A click's answer: a pop-up hint and the status line (whichever the player shows). */
    void show(Component c) {
        messages.addFirst(new Message(c, ScreenClock.millis()));
        while (messages.size() > 4) messages.removeLast();
    }

    /**
     * A screen a Vault Terminal opened: the terminal's 8-block warning (#119, #176) while the player is past its "near"
     * mark, else null. The server closes the screen at the limit, so the player is told first.
     */
    @Nullable dev.restjack.draconicascension.ui.StatusLine terminalWarning() {
        var pl = Minecraft.getInstance().player;
        if (menu == null || menu.terminalPos == null || pl == null) return null;
        var t = menu.terminalPos;
        return TerminalStatus.distance(pl.distanceToSqr(t.getX() + 0.5, t.getY() + 0.5, t.getZ() + 0.5));
    }

    /** {@link #terminalWarning} as text with its state's icon in front (#102). */
    private static String warningText(dev.restjack.draconicascension.ui.StatusLine w) {
        return StatusBox.prefixed(Component.translatable(w.key(), w.argArray()).getString(), w.state());
    }

    /** The newest message still on screen (pop-ups and the status line both keep it about 2 s, #160). */
    @Nullable Message latest(long keepMs) {
        Message m = messages.peekFirst();
        return m != null && ScreenClock.millis() - m.at() < keepMs ? m : null;
    }

    // ------------------------------------------------------------------ layout

    private void layout() {
        int sw = forcedScreen != null ? forcedScreen[0] : gui.scaledScreenWidth();
        int sh = forcedScreen != null ? forcedScreen[1] : gui.scaledScreenHeight();
        boolean status = VaultClientConfig.statusLine();
        grid = VaultLogic.grid(menu.slotCount, VaultLayout.maxColumns(sw), VaultLayout.maxRows(sh, status, craft));
        menu.columns = grid.columns();
        menu.visibleRows = grid.visibleRows();
        menu.scroll = Math.max(0, Math.min(grid.maxScroll(), menu.scroll));
        int band = grid.visibleRows() * 18;
        lay = VaultLayout.of(grid, settings ? VaultLayout.settingsH(band, sh, status, craft) : 0, status, craft);
        gui.initStandardGui(lay.width(), lay.height());
    }

    /** Lays the window out again after a change of its size (settings page, crafting grid, status line). */
    void relayout() {
        layout();
        gui.getRoot().clearGeometryCache();
    }

    static <E extends GuiElement<?>> E at(E e, GuiElement<?> parent, Supplier<VaultLayout.Rect> rect) {
        e.constrain(LEFT, relative(parent.get(LEFT), () -> (double) rect.get().x())).constrain(TOP, relative(parent.get(TOP), () -> (double) rect.get().y()))
                .constrain(WIDTH, dynamic(() -> (double) rect.get().w())).constrain(HEIGHT, dynamic(() -> (double) rect.get().h()));
        return e;
    }

    private static final VaultLayout.Rect NONE = new VaultLayout.Rect(0, 0, 0, 0);

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<VaultMenu> access) {
        this.gui = gui;
        menu = access.getMenu();
        menu.craftShown = craft;
        if (ScreenClock.millis() < reopenSettingsUntil) {
            reopenSettingsUntil = 0;
            settings = true;
            menu.gridHidden = true;
        }
        layout();
        gui.onResize(this::layout);
        GuiElement<?> root = gui.getRoot();

        at(new Header(root), root, () -> new VaultLayout.Rect(0, 0, lay.width(), VaultLayout.GRID_Y - 2));
        buildSearch(root);

        // Grid: one element per channel slot; rows off screen are hidden and take no clicks.
        for (int i = 0; i < menu.slotCount; i++) {
            int slot = i;
            GuiSlots one = new GuiSlots(root, access, menu.vault, slot, 1, 1)
                    .setSlotTexture(st -> VaultSkin.slot())
                    .setSlotOverlay(this::slotOverlay)
                    .setEnabled(() -> !settings && visible(slot));
            one.constrain(LEFT, relative(root.get(LEFT), () -> (double) (lay.grid().x() + slot % grid.columns() * 18)))
                    .constrain(TOP, relative(root.get(TOP), () -> (double) (lay.grid().y() + (grid.row(slot) - menu.scroll) * 18)));
        }
        var bar = dev.restjack.draconicascension.ui.FlatButton.scrollBar(root, Axis.Y); // #196: the flat 2 px bar
        at(bar.container(), root, () -> lay.bar() == null ? NONE : lay.bar());
        bar.container().setEnabled(() -> !settings && grid.scrolls());
        bar.slider().setSliderState(SliderState.forScrollBar(() -> grid.maxScroll() == 0 ? 0D : menu.scroll / (double) grid.maxScroll(),
                p -> menu.scroll = (int) Math.round(Math.max(0, Math.min(1, p)) * grid.maxScroll()),
                () -> Math.min(1D, grid.visibleRows() / (double) Math.max(1, grid.rows()))));
        bar.container().setTooltip(() -> List.of(tr("scroll"), tr("scroll.info", menu.scroll + 1, Math.min(grid.rows(), menu.scroll + grid.visibleRows()),
                grid.rows()).withStyle(ChatFormatting.GRAY), tr("scroll.why").withStyle(ChatFormatting.DARK_GRAY)));

        at(new Buttons(root), root, () -> lay.buttons());

        settingsPage = new VaultSettingsPage(this, root);
        at(settingsPage.container(), root, () -> lay.settings());
        settingsPage.container().setEnabled(() -> settings);

        // Player area: 3x9, hotbar; the crafting 3x3.
        GuiSlots main = new GuiSlots(root, access, menu.main, 9).setSlotTexture(st -> VaultSkin.slot()).setSlotOverlay(this::playerOverlay);
        main.constrain(LEFT, relative(root.get(LEFT), () -> (double) lay.inventory().x())).constrain(TOP, relative(root.get(TOP), () -> (double) lay.inventory().y()));
        GuiSlots hot = new GuiSlots(root, access, menu.hotBar, 9).setSlotTexture(st -> VaultSkin.slot()).setSlotOverlay(this::playerOverlay);
        hot.constrain(LEFT, relative(root.get(LEFT), () -> (double) lay.hotbar().x())).constrain(TOP, relative(root.get(TOP), () -> (double) lay.hotbar().y()));
        buildCraft(root, access);

        at(new StatusLine(root), root, () -> lay.status() == null ? NONE : lay.status()).setEnabled(() -> lay.status() != null);
        // on top of everything: the click and wheel rules, the pop-ups, the sort menu and the search history
        input = new Input(root);
        at(input, root, () -> new VaultLayout.Rect(0, 0, lay.width(), lay.height()));
        at(new Toasts(root), root, () -> lay.toast());
        Popups pop = new Popups(root);
        at(pop, root, () -> new VaultLayout.Rect(0, 0, lay.width(), lay.height()));
        pop.setEnabled(pop::open);
    }

    private boolean visible(int slot) {
        int row = grid.row(slot);
        return row >= menu.scroll && row - menu.scroll < grid.visibleRows();
    }

    // ------------------------------------------------------------------ toggles

    void toggleSettings() {
        settings = !settings;
        sortMenu = false;
        menu.gridHidden = settings;
        relayout();
        show(tr(settings ? "tab.settings.done" : "tab.grid.done"));
    }

    void setCraft(boolean on) {
        craft = on;
        menu.craftShown = on;
        VaultClientConfig.setCraft(on);
        relayout();
    }

    // ------------------------------------------------------------------ search

    private void buildSearch(GuiElement<?> root) {
        SearchBox box = new SearchBox(root);
        at(box, root, () -> lay.search());
        box.setEnabled(this::searchShown);
        searchField = new GuiTextField(box);
        searchField.constrain(LEFT, relative(box.get(LEFT), 12)).constrain(TOP, relative(box.get(TOP), 2))
                .constrain(RIGHT, relative(box.get(RIGHT), () -> parsed.isEmpty() ? -4D : -8D - UiFont.current().width(tr("search.found", NumberFormat.shortNum(matchCount())))))
                .constrain(HEIGHT, literal(9));
        searchField.setMaxLength(64).setSuggestion(() -> tr("search.hint"))
                .setSuggestionColour(dev.restjack.draconicascension.ui.FlatButton::hint).setSuggestionShadow(false) // #235
                .setTextColor(VaultSkin::text).setShadow(false)
                .setTextState(TextState.create(() -> query, this::setQuery))
                .setEnterPressed(() -> {
                    if (!query.isBlank()) {
                        VaultClientConfig.addRecent(query);
                        show(tr("search.saved", query.trim()));
                    }
                });
    }

    /** The search field shows while it is open or holds a search. */
    boolean searchShown() {
        return searchOpen || !query.isEmpty();
    }

    void toggleSearch() {
        searchOpen = !searchShown();
        if (!searchOpen) setQuery("");
        if (searchField != null) searchField.setFocus(searchOpen);
    }

    void setQuery(String q) {
        query = q == null ? "" : q;
        parsed = VaultSearch.parse(query);
        matchCache.clear();
        if (parsed.isEmpty() || !grid.scrolls()) return;
        for (int i = 0; i < menu.slotCount; i++) {
            if (!menu.vault.getSlot(i).getItem().isEmpty() && matches(i)) {
                menu.scroll = Math.min(grid.maxScroll(), grid.row(i));
                return;
            }
        }
    }

    /** Does channel slot {@code i} match the search (an empty slot kept for an item matches by that item)? */
    private boolean matches(int i) {
        if (parsed.isEmpty()) return true;
        ItemStack st = menu.vault.getSlot(i).getItem();
        ItemResource r = st.isEmpty() ? menu.memory(i) : ItemResource.of(st);
        if (r == null) return false;
        return matchCache.computeIfAbsent(r, k -> parsed.matches(entry(k)));
    }

    int matchCount() {
        return VaultSearch.count(menu.slotCount, i -> !menu.vault.getSlot(i).getItem().isEmpty(), this::matches);
    }

    /** What the search reads from an item: its name, id, mod and tags (tags only looked at for a # query). */
    static VaultSearch.Entry entry(ItemResource r) {
        ItemStack st = r.toStack(1);
        var id = BuiltInRegistries.ITEM.getKey(r.getItem());
        return new VaultSearch.Entry() {
            @Override public String name() { return st.getHoverName().getString(); }
            @Override public String id() { return id.toString(); }
            @Override public String modId() { return id.getNamespace(); }
            @Override public String modName() {
                var ml = net.neoforged.fml.ModList.get();
                return ml == null ? id.getNamespace() : ml.getModContainerById(id.getNamespace()).map(c -> c.getModInfo().getDisplayName()).orElse(id.getNamespace());
            }
            @Override public Iterable<String> tags() { return r.typeHolder().tags().map(t -> t.location().toString()).toList(); }
        };
    }

    /** Every frame: JEI's search and ours follow each other; a new server message becomes a pop-up. */
    private void sync() {
        String jei = VaultJeiBridge.jeiText();
        if (jei != null) {
            String both = VaultJeiBridge.sync(query, jei, lastSynced);
            if (both != null) {
                if (!both.equals(query)) setQuery(both);
                if (!both.equals(jei)) VaultJeiBridge.setJei(both);
                lastSynced = both;
            }
        }
        if (menu.message != null && menu.messageAt != lastServerMessage) {
            lastServerMessage = menu.messageAt;
            show(menu.message);
        }
    }

    // ------------------------------------------------------------------ slots

    /** Over each channel slot: the kept item's ghost, memory corner, the pin stripes and the search dimming. */
    private void slotOverlay(Slot slot, Position pos, GuiRender r) {
        if (!(slot instanceof VaultSlot vs)) return;
        int i = vs.channelSlot;
        double x = pos.x(), y = pos.y();
        ItemResource mem = menu.memory(i);
        if (mem != null && !slot.hasItem()) {
            r.renderItem(mem.toStack(1), x, y);
            r.rect(x, y, 16, 16, 0x90303030);
        }
        if (menu.pinned(i)) r.texRect(VaultSkin.tex("slot_pin"), x - 1, y - 1, 18, 18, VaultSkin.accent(tier()));
        if (!matches(i)) r.rect(x, y, 16, 16, dev.restjack.draconicascension.ui.SlotDim.colour()); // #281: light on the light theme
        if (mem != null) {
            r.rect(x - 1, y - 1, 4, 1, 0xFFFFAA00);
            r.rect(x - 1, y - 1, 1, 4, 0xFFFFAA00);
        }
    }

    /** Over player slots: the lock badge of a locked slot. */
    private void playerOverlay(Slot slot, Position pos, GuiRender r) {
        if (menu.playerIndex(slot) < 0) return;
        if (VaultInventoryOps.locked(VaultClientConfig.locked(), slot.getContainerSlot()))
            r.texRect(VaultSkin.tex("slot_lock"), pos.x() + 9, pos.y() - 1, 8, 8);
    }

    /** The crafting 3x3, right of the inventory. It is this screen's own: closing the screen gives it back. */
    private void buildCraft(GuiElement<?> root, ContainerScreenAccess<VaultMenu> access) {
        CraftPanel panel = new CraftPanel(root);
        at(panel, root, () -> lay.craft());
        panel.setEnabled(() -> craft);
        GuiSlots grid3 = new GuiSlots(panel, access, menu.craft, 3).setSlotTexture(slot -> VaultSkin.slot());
        grid3.constrain(LEFT, relative(panel.get(LEFT), 6)).constrain(TOP, relative(panel.get(TOP), 20));
        GuiSlots out = GuiSlots.singleSlot(panel, access, menu.craftResult).setSlotTexture(slot -> VaultSkin.slot());
        out.constrain(LEFT, relative(panel.get(LEFT), 84)).constrain(TOP, relative(panel.get(TOP), 38));
    }

    static @Nullable Slot hoveredSlot() {
        return Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> s ? s.getSlotUnderMouse() : null;
    }

    // ------------------------------------------------------------------ text

    MutableComponent tierTitle() {
        MutableComponent t = tr("tier_title", tierName()); // #215: "Creative Vault" for a Creative Vault
        String suffix = VaultLogic.titleSuffixKey(view().doubleBlock()); // #186: the block, not the channel
        return suffix != null ? t.append(tr(suffix)) : t;
    }

    /** Why the channel has twice the slots, in words (#218), or null when it has not. For the title and storage tooltips. */
    @Nullable MutableComponent slotsNote() {
        String key = VaultLogic.slotsNoteKey(view().doubleBlock(), view().doubled());
        return key != null ? tr(key) : null;
    }

    /** The channel's name when it has one and the player shows names in the title, else null. */
    @Nullable String titleName() {
        return VaultClientConfig.nameInTitle() && !view().name().isEmpty() ? view().name() : null;
    }

    Component scopeLine() {
        VaultMenu.View v = view();
        VaultKey.Scope scope = v.scopeEnum();
        return scope == VaultKey.Scope.PUBLIC || v.keyOwner().isEmpty() ? VaultNetwork.scopeName(scope)
                : VaultNetwork.scopeName(scope).append(": " + v.keyOwner());
    }

    int colour(int inlay) {
        VaultMenu.View v = view();
        return inlay == 0 ? v.c1() : inlay == 1 ? v.c2() : v.c3();
    }

    static int dyeRgb(int colour) {
        return VaultLogic.inlayColour(DyeColor.byId(colour).getTextureDiffuseColor(), 1);
    }

    Component fillLine() {
        VaultMenu.View v = view();
        String fill = VaultLogic.fillText(v.used(), v.slots());
        // #176: the no-card line has no multiplier (it showed a stray "· 1" and lost the fill)
        if (v.mult() <= 1) return tr("fill.bar.no_card", v.used(), v.slots(), NumberFormat.full(64L), fill);
        if (v.mult() >= VaultLogic.CREATIVE_MULT) return tr("fill.bar.creative", v.used(), v.slots(), fill); // #181: Creative Vault
        return tr("fill.bar", v.used(), v.slots(), NumberFormat.full(64L * v.mult()), NumberFormat.full(v.mult()), fill);
    }

    // ------------------------------------------------------------------ parts

    /** The window: the top panel, the narrower lower panel joined under it, and the button tab behind its right edge. */
    private class Background extends VaultPanel {
        Background(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip((java.util.function.Supplier<java.util.List<net.minecraft.network.chat.Component>>) null);
        }

        @Override
        public boolean blockMouseOver(GuiElement<?> target, double mouseX, double mouseY) {
            return false;
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            sync();
            VaultLayout.Rect t = lay.tab(), lo = lay.lower();
            dev.restjack.draconicascension.ui.SideButtons.drawFlatTab(r, x + t.x(), y + t.y(), t.w(), t.h());
            if (lo.x() <= 0) VaultSkin.window(r, x, y, lay.panelW(), h, tier());
            else {
                VaultSkin.window(r, x + lo.x(), y + lo.y(), lo.w(), lo.h(), tier());
                VaultSkin.window(r, x, y, lay.panelW(), lay.topPanelH(), tier());
                VaultSkin.seam(r, x + lo.x(), y + lay.topPanelH(), x + lo.right());
            }
            // #196: the flat slots under the GuiSlots (they draw no texture of their own)
            if (!settings) for (int i = 0; i < menu.slotCount; i++) if (visible(i))
                VaultSkin.slot(r, x + lay.grid().x() + i % grid.columns() * 18 - 1, y + lay.grid().y() + (grid.row(i) - menu.scroll) * 18 - 1);
            VaultLayout.Rect inv = lay.inventory(), hb = lay.hotbar();
            for (int i = 0; i < 27; i++) VaultSkin.slot(r, x + inv.x() + i % 9 * 18 - 1, y + inv.y() + i / 9 * 18 - 1);
            for (int i = 0; i < 9; i++) VaultSkin.slot(r, x + hb.x() + i * 18 - 1, y + hb.y() - 1);
            // the player's inventory label, where a vanilla chest has it
            r.drawString(Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getInventory().getDisplayName().getString() : "",
                    x + inv.x() + 1, y + inv.y() - VaultLayout.INV_LABEL, VaultSkin.text(), false);
        }
    }

    /** The title: the channel name or the tier. Scope, colours and the fill bar are on the settings page. */
    private class Header extends VaultPanel {
        Header(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            var font = r.font();
            VaultLayout.Rect t = lay.title();
            String name = titleName();
            String line1 = name != null ? name : tierTitle().getString();
            int room = (searchShown() ? lay.search().x() - 4 : t.right()) - t.x();
            String fitted = fit(font, line1, room);
            double tx = x + t.x(), ty = y + VaultLayout.TITLE_Y;
            r.drawString(fitted, tx, ty, VaultSkin.text(), false);
            hit(tx, ty - 1, font.width(fitted), 10, () -> {
                List<Component> l = new ArrayList<>();
                l.add(Component.literal(line1));
                if (name != null) l.add(tierTitle().withStyle(ChatFormatting.GOLD));
                l.add(scopeLine().copy().withStyle(ChatFormatting.AQUA));
                l.add(fillLine().copy().withStyle(ChatFormatting.GRAY));
                MutableComponent note = slotsNote();
                if (note != null) l.add(note.withStyle(ChatFormatting.GRAY));
                if (view().ownerLeft()) l.add(tr("info.owner_left").withStyle(ChatFormatting.RED));
                else if (!menu.atBlock) l.add(tr("info.remote").withStyle(ChatFormatting.GRAY));
                l.add(tr("title.info").withStyle(ChatFormatting.DARK_GRAY));
                return l;
            }, b -> show(tr("title.click")));
        }
    }

    /** The search box's look: icon, tier-coloured border, glow when focused, hit count. The text field sits inside. */
    private class SearchBox extends VaultPanel {
        SearchBox(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        protected List<Component> defaultTip() {
            return List.of(tr("search"), tr("search.info").withStyle(ChatFormatting.GRAY), tr("search.info2").withStyle(ChatFormatting.DARK_GRAY),
                    tr("search.recent").withStyle(ChatFormatting.DARK_GRAY));
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            boolean focus = searchField != null && searchField.isFocused();
            VaultSkin.field(r, x, y, w, h, focus);
            r.texRect(UiIcons.Client.material(UiIcons.SEARCH), x + 2, y + 2, 8, 8, VaultSkin.accent2(tier()));
            if (!parsed.isEmpty()) { // the audit: not a bare "0", but "0 found" (red when nothing matches)
                int hits = matchCount();
                String n = tr("search.found", NumberFormat.shortNum(hits)).getString();
                r.drawString(n, x + w - 4 - r.font().width(n), y + 2, hits == 0 ? VaultSkin.on(VaultSkin.RED) : VaultSkin.dim(), false);
            }
        }

        /** Right-click clears the search. */
        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (isMouseOver() && button == 1) {
                UiSounds.Client.click();
                setQuery("");
                show(tr("search.cleared"));
                return true;
            }
            return false;
        }
    }

    /** The 7 buttons in the side tab. */
    private class Buttons extends VaultPanel {
        private GuiRender renderer;

        Buttons(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        /** {@code icon}: a shared {@link UiIcons} sprite (Settings, Sort, Search, #115) or the Vault's own "icon_<name>". */
        private void button(int i, String icon, boolean lit, Supplier<List<Component>> tip, IntConsumer click) {
            VaultLayout.Rect b = lay.button(i);
            double x = xMin() + b.x() - lay.buttons().x(), y = yMin() + b.y() - lay.buttons().y();
            boolean shared = icon.contains("/");
            String name = shared ? icon.substring(icon.indexOf('/') + 1) : icon; // the tint's key: "settings", "sort", ...
            // #196: the flat side button; Settings fills blue while its page is open, Pin gets a bar in the tier colour
            dev.restjack.draconicascension.ui.SideButtons.drawFlat(renderer, x, y, shared ? UiIcons.Client.material(icon) : VaultSkin.tex("icon_" + icon),
                    VaultSkin.iconColour(name), hover(x, y, 18, 18), lit, i == 0, VaultSkin.accent(tier()));
            hit(x, y, 18, 18, tip, click);
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            renderer = r;
            button(0, UiIcons.SETTINGS.sprite(), settings, () -> List.of(tr(settings ? "tab.grid" : "tab.settings"), tr("tab.info").withStyle(ChatFormatting.GRAY)),
                    b -> toggleSettings());
            if (settings) return;
            VaultSort.Order order = VaultClientConfig.sort();
            button(1, UiIcons.SORT.sprite(), false, () -> {
                List<Component> t = new ArrayList<>(List.of(tr("sort").append(": ").append(tr("sort." + order.id)), tr("sort.info").withStyle(ChatFormatting.GRAY),
                        tr("sort.info2").withStyle(ChatFormatting.DARK_GRAY), tr("sort.info.middle").withStyle(ChatFormatting.DARK_GRAY)));
                t.addAll(ScreenKit.hints(KeyHints.of().click("screen.draconicascension.rift_vault.sort.info.click")
                        .rightClick("screen.draconicascension.rift_vault.sort.info.right")));
                return t;
            }, b -> {
                if (b == 1) {
                    sortMenu = !sortMenu;
                    show(tr(sortMenu ? "sort.menu" : "sort.menu_closed"));
                } else sort(order);
            });
            // the order's badge over the icon's lower right corner, like an item's stack count; full size in the screen
            // font (#179: it was half size)
            String badge = order.badge;
            VaultLayout.Rect sb = lay.button(1);
            double bx = x + sb.x() - lay.buttons().x(), by = y + sb.y() - lay.buttons().y();
            r.drawString(badge, bx + VaultLayout.BUTTON - 1 - r.font().width(badge), by + VaultLayout.BUTTON - 9,
                    VaultSkin.accent2(tier()), false);
            button(2, "fill", false, () -> List.of(tr("fill"), tr("fill.info").withStyle(ChatFormatting.GRAY)), b -> {
                menu.sendPacketToServer(VaultMenu.PKT_FILL, p -> p.writeLong(VaultClientConfig.locked()));
                show(tr("fill.sent"));
            });
            button(3, "deposit", false, () -> List.of(tr("deposit"), tr("deposit.info").withStyle(ChatFormatting.GRAY)), b -> {
                menu.sendPacketToServer(VaultMenu.PKT_DEPOSIT, p -> p.writeLong(VaultClientConfig.locked()));
                show(tr("deposit.sent"));
            });
            button(4, "restock", false, () -> List.of(tr("restock"), tr("restock.info").withStyle(ChatFormatting.GRAY)), b -> {
                menu.sendPacketToServer(VaultMenu.PKT_RESTOCK, p -> {});
                show(tr("restock.sent"));
            });
            button(6, UiIcons.SEARCH.sprite(), searchShown(), () -> List.of(tr("search"), tr("search.info").withStyle(ChatFormatting.GRAY),
                    tr("search.info2").withStyle(ChatFormatting.DARK_GRAY)), b -> {
                if (b == 1) {
                    setQuery("");
                    searchOpen = false;
                    show(tr("search.cleared"));
                } else toggleSearch();
            });
            button(5, "pin", pinMode, () -> List.of(tr("pin").append(": ").append(tr(pinMode ? "on" : "off")), tr("pin.info").withStyle(ChatFormatting.GRAY)), b -> {
                pinMode = !pinMode;
                show(tr(pinMode ? "pin.on" : "pin.off"));
            });
        }
    }

    /** Is the mouse (screen coordinates) over the grid's visible slots and gaps? */
    boolean overGrid(double mouseX, double mouseY) {
        if (settings) return false;
        double rx = mouseX - gui.getRoot().xMin(), ry = mouseY - gui.getRoot().yMin();
        VaultLayout.Rect g = lay.grid();
        return rx >= g.x() && rx < g.right() && ry >= g.y() && ry < g.bottom();
    }

    // ------------------------------------------------------------------ #297: Shift + drag

    /** A left press with Shift (no Ctrl or Alt) on a slot that a plain shift-click moves: a drag starts. */
    boolean dragStarts(net.minecraft.client.input.MouseButtonEvent e) {
        if (e.button() != 0 || !e.hasShiftDown() || e.hasControlDown() || e.hasAltDown() || settings || sortMenu || input == null) return false;
        Slot s = hoveredSlot();
        return s != null && menu.getCarried().isEmpty() && input.dragMoves(s);
    }

    void dragBegin(double x, double y) {
        drag.start();
        dragX = x;
        dragY = y;
    }

    /** The mouse moved with the button down: every slot along the way, then whatever batch is due. */
    void dragTo(Screen screen, double x, double y) {
        if (Minecraft.getInstance().hasShiftDown() && menu.getCarried().isEmpty()) {
            long now = ScreenClock.millis();
            for (double[] pt : VaultDragMove.path(dragX, dragY, x, y)) {
                Slot s = screen.findSlot(pt[0], pt[1]);
                if (s != null && input.dragMoves(s)) drag.offer(s.index, now);
            }
        }
        dragX = x;
        dragY = y;
        sendMoves(drag.due(ScreenClock.millis()));
    }

    void sendMoves(int[] slots) {
        if (slots.length == 0) return;
        menu.sendPacketToServer(VaultMenu.PKT_QUICK_MOVES, p -> {
            p.writeVarInt(slots.length);
            for (int i : slots) p.writeVarInt(i);
        });
    }

    void sort(VaultSort.Order order) {
        menu.sendPacketToServer(VaultMenu.PKT_SORT, p -> p.writeByte(order.ordinal()));
        show(tr("sort.sent", tr("sort." + order.id)));
    }

    private class CraftPanel extends VaultPanel {
        CraftPanel(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        protected List<Component> defaultTip() {
            return List.of(tr("craft"), tr("craft.info").withStyle(ChatFormatting.GRAY), tr("craft.safe").withStyle(ChatFormatting.GREEN));
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            VaultSkin.card(r, x, y, w, h);
            r.drawString(tr("craft").getString(), x + 6, y + 7, VaultSkin.accent2(tier()), false);
            for (int i = 0; i < 9; i++) VaultSkin.slot(r, x + 6 + i % 3 * 18, y + 20 + i / 3 * 18);
            VaultSkin.slot(r, x + 84, y + 38);
            r.drawString("→", x + 66, y + 43, VaultSkin.text(), false);
            wrap(r, tr("craft.back"), x + 6, y + 76, (int) w - 12, VaultSkin.dim(), 2); // #207: two lines, not cut
        }

        @Override
        protected boolean consumesClicks() {
            return true;
        }
    }

    /** The status line (when the player shows it): the newest message, else a hint. */
    private class StatusLine extends VaultPanel {
        StatusLine(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        private Component current() {
            Message m = latest(StatusBox.FLASH_MS);
            if (m != null) return m.text();
            if (!settings && !parsed.isEmpty()) return tr("search.matches", matchCount(), query.trim());
            if (!settings && pinMode) return tr("pin.hint");
            if (!settings && VaultClientConfig.memory()) return tr("memory.hint");
            return tr(settings ? "hint.settings" : "hint");
        }

        @Override
        protected List<Component> defaultTip() {
            List<Component> tip = new ArrayList<>(List.of(tr("status"), current().copy().withStyle(ChatFormatting.WHITE)));
            // #304: the hint line has no room for #297's shortcuts (it is cut at every window width already): the tooltip names them
            if (latest(StatusBox.FLASH_MS) == null && !settings) tip.add(tr("hint.more").withStyle(ChatFormatting.WHITE));
            tip.add(tr("status.info").withStyle(ChatFormatting.GRAY));
            tip.add(tr("hint.marks").withStyle(ChatFormatting.DARK_GRAY));
            return tip;
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            var warn = latest(StatusBox.FLASH_MS) == null ? terminalWarning() : null;
            boolean dark = com.brandon3055.brandonscore.BCConfig.darkMode;
            StatusBox.soft(r, x, y, w, h, warn != null ? warn.state().colour(dark) & 0xFFFFFF : -1); // #196: the soft status panel
            if (warn != null) { // #176: the terminal's 8-block warning wins over the hint
                r.drawString(fit(r.font(), warningText(warn), dev.restjack.draconicascension.ui.StatusBox.softTextW(w)), x + dev.restjack.draconicascension.ui.StatusBox.SOFT_TEXT_X, y + 2,
                        StatusBox.softColour(warn.state().colour(dark), warn.state().colour(dark) & 0xFFFFFF), false); // #283
                return;
            }
            r.drawString(fit(r.font(), current().getString(), dev.restjack.draconicascension.ui.StatusBox.softTextW(w)), x + dev.restjack.draconicascension.ui.StatusBox.SOFT_TEXT_X, y + 2, latest(StatusBox.FLASH_MS) != null ? VaultSkin.text() : VaultSkin.dim(), false);
        }
    }

    /** Pop-up hints: the newest message for about 2 s, centred at the bottom. Never takes the mouse. */
    private class Toasts extends VaultPanel {
        Toasts(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip((java.util.function.Supplier<java.util.List<net.minecraft.network.chat.Component>>) null);
        }

        @Override
        public boolean blockMouseOver(GuiElement<?> target, double mouseX, double mouseY) {
            return false;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return false;
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            if (!VaultClientConfig.popups()) return;
            Message m = latest(StatusBox.FLASH_MS); // #167: the shared time, so it goes with the status line's message
            if (m == null && !VaultClientConfig.statusLine()) { // #176: no status line, so the 8-block warning stays up here
                var warn = terminalWarning();
                if (warn != null) m = new Message(Component.literal(warningText(warn)), ScreenClock.millis());
            }
            if (m == null) return;
            // #207, #250: a long message takes up to three lines (growing up); past that the third ends in "..."
            int room = Math.max(10, (int) w - VaultLayout.TOAST_PAD);
            var lines = r.font().split(m.text(), room);
            int n = Math.min(VaultLayout.TOAST_LINES, lines.size());
            String cut = null;
            if (lines.size() > n) {
                StringBuilder rest = new StringBuilder();
                var parts = r.font().getSplitter().splitLines(m.text(), room, net.minecraft.network.chat.Style.EMPTY);
                for (int i = n - 1; i < parts.size(); i++) rest.append(i > n - 1 ? " " : "").append(parts.get(i).getString());
                cut = dev.restjack.draconicascension.ui.Texts.trim(r.font(), rest.toString(), room); // the rest is wider than a line: it ends in "..."
            }
            int tw = 0;
            for (int i = 0; i < n; i++) tw = Math.max(tw, cut != null && i == n - 1 ? r.font().width(cut) : r.font().width(lines.get(i)));
            tw += 14;
            long age = ScreenClock.millis() - m.at();
            int a = StatusBox.fadeAlpha(age);
            double tx = x + (w - tw) / 2, th = h + (n - 1) * 10, ty = y - (n - 1) * 10;
            if (a < 30) return;
            // #196: a flat panel with the tier's line at its left
            VaultSkin.popup(r, tx, ty, tw, th);
            r.rect(tx + 2, ty + 3, 2, th - 6, VaultSkin.accent(tier()));
            for (int i = 0; i < n; i++) {
                if (cut != null && i == n - 1) r.drawString(cut, tx + 7, ty + 3 + i * 10, VaultSkin.alpha(VaultSkin.text(), a), false);
                else r.drawString(lines.get(i), tx + 7, ty + 3 + i * 10, VaultSkin.alpha(VaultSkin.text(), a), false);
            }
        }
    }

    /** The sort menu and the search history, drawn over everything. */
    private class Popups extends VaultPanel {
        Popups(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public boolean blockMouseOver(GuiElement<?> target, double mouseX, double mouseY) {
            return false;
        }

        private boolean history() {
            return searchField != null && searchField.isFocused() && query.isEmpty() && !VaultClientConfig.recent().isEmpty();
        }

        boolean open() {
            return sortMenu && !settings || history();
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            var font = r.font();
            if (sortMenu && !settings) {
                VaultLayout.Rect b = lay.button(1);
                int mw = 0;
                for (VaultSort.Order o : VaultSort.Order.values()) mw = Math.max(mw, font.width(tr("sort." + o.id).getString()) + 24);
                int n = VaultSort.Order.values().length;
                // #208: beside the button column, top at the Sort button (it was above the window, cut at the top)
                double mh = n * 11 + 4, mx0 = x + lay.buttons().x() - 3 - mw, my0 = Math.min(y + b.y(), y + h - mh - 2);
                // a click anywhere else closes it (added first: the options below win)
                hit(x, y, w, h, () -> null, btn -> {
                    sortMenu = false;
                    show(tr("sort.menu_closed"));
                });
                VaultSkin.popup(r, mx0, my0, mw, mh);
                VaultSort.Order cur = VaultClientConfig.sort();
                for (VaultSort.Order o : VaultSort.Order.values()) {
                    double oy = my0 + 2 + o.ordinal() * 11;
                    if (o == cur) dev.restjack.draconicascension.ui.FlatButton.rounded(r, mx0 + 2, oy, mw - 4, 11, dev.restjack.draconicascension.ui.ListColours.picked(), 0);
                    else if (hover(mx0, oy, mw, 11)) r.rect(mx0 + 2, oy, mw - 4, 11, dev.restjack.draconicascension.ui.ListColours.hover());
                    int tc = o == cur ? dev.restjack.draconicascension.ui.ListColours.pickedText() : VaultSkin.text();
                    r.drawString(o.badge, mx0 + 5, oy + 2, o == cur ? tc : VaultSkin.accent2(tier()), false);
                    r.drawString(tr("sort." + o.id).getString(), mx0 + 21, oy + 2, tc, false);
                    hit(mx0, oy, mw, 11, () -> List.of(tr("sort." + o.id), tr("sort.pick").withStyle(ChatFormatting.GRAY)), btn -> {
                        VaultClientConfig.setSort(o);
                        sortMenu = false;
                        sort(o);
                    });
                }
            }
            if (history()) {
                VaultLayout.Rect s = lay.search();
                List<String> recent = VaultClientConfig.recent();
                double hx = x + s.x(), hy = y + s.bottom() + 1;
                VaultSkin.popup(r, hx, hy, s.w(), recent.size() * 11 + 4);
                for (int i = 0; i < recent.size(); i++) {
                    String q = recent.get(i);
                    double oy = hy + 2 + i * 11;
                    if (hover(hx, oy, s.w(), 11)) r.rect(hx + 2, oy, s.w() - 4, 11, dev.restjack.draconicascension.ui.ListColours.hover());
                    r.drawString(fit(font, q, s.w() - 8), hx + 4, oy + 2, VaultSkin.text(), false);
                    hit(hx, oy, s.w(), 11, () -> List.of(tr("search.recent.pick", q)), btn -> {
                        setQuery(q);
                        show(tr("search.recent.picked", q));
                    });
                }
            }
        }


    }

    /**
     * The click and wheel rules over the slots (run 2f). Only eats what it handles; everything else passes on to the
     * slots and the other parts.
     */
    private class Input extends GuiElement<Input> {
        Input(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public boolean blockMouseOver(GuiElement<?> target, double mouseX, double mouseY) {
            return false;
        }

        private boolean playerSlot(Slot s) {
            return menu.playerIndex(s) >= 0; // #297: by the slot groups (the slots' container is not the Inventory)
        }

        /** #297: does a Shift + drag move this slot? A vault or player slot with an item that a plain shift-click moves. */
        boolean dragMoves(Slot s) {
            return s.hasItem() && (s instanceof VaultSlot || playerSlot(s)) && action(s) == 0;
        }

        /** A middle click that this element took (its release is eaten too). */
        private boolean middleDown;

        /** What a click on this slot does with the keys held now: 0 nothing special, 1 move all, 2 lock, 3 pin, 4 memory. */
        private int action(@Nullable Slot s) {
            if (s == null) return 0;
            Minecraft mc = Minecraft.getInstance();
            if (mc.hasControlDown() && mc.hasShiftDown() && (s instanceof VaultSlot || playerSlot(s))) return 1;
            if (mc.hasAltDown() && playerSlot(s)) return 2;
            if (s instanceof VaultSlot && !settings && pinMode) return 3;
            if (s instanceof VaultSlot && !settings && VaultClientConfig.memory()) return 4;
            return 0;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            Slot s = hoveredSlot();
            if (button == 2) { // #297: middle click over the grid sorts (creative keeps vanilla's pick on an item)
                var pl = Minecraft.getInstance().player;
                if (!VaultLogic.middleClickSorts(overGrid(mouseX, mouseY), settings, pl != null && pl.hasInfiniteMaterials(),
                        s != null && s.hasItem(), !menu.getCarried().isEmpty())) return false;
                middleDown = true;
                UiSounds.Client.click();
                sortMenu = false;
                sort(VaultClientConfig.sort());
                return true;
            }
            int act = action(s);
            if (act == 0 || button != 0 && button != 1) return false;
            switch (act) {
                case 1 -> {
                    int idx = menu.slots.indexOf(s);
                    menu.sendPacketToServer(VaultMenu.PKT_MOVE_ALL, p -> p.writeVarInt(idx).writeLong(VaultClientConfig.locked()));
                    show(tr("move_all.sent", s.getItem().getHoverName()));
                }
                case 2 -> {
                    int i = s.getContainerSlot();
                    boolean on = !VaultInventoryOps.locked(VaultClientConfig.locked(), i);
                    VaultClientConfig.setLocked(VaultInventoryOps.lock(VaultClientConfig.locked(), i, on));
                    show(tr(on ? "lock.on" : "lock.off"));
                }
                default -> {
                    int slot = ((VaultSlot) s).channelSlot;
                    boolean pin = act == 3;
                    menu.sendPacketToServer(pin ? VaultMenu.PKT_PIN : VaultMenu.PKT_MEMORY, p -> p.writeVarInt(slot));
                    show(tr(pin ? "pin.sent" : "memory.sent", slot + 1));
                }
            }
            return true;
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            if (button == 2 && middleDown) {
                middleDown = false;
                return true;
            }
            return action(hoveredSlot()) != 0;
        }

        /** Over a slot: one item across (up) or back (down). Over the grid's gaps or bar, or with Shift: scroll. */
        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (scrollY == 0) return false;
            Minecraft mc = Minecraft.getInstance();
            Slot s = hoveredSlot();
            if (!mc.hasShiftDown() && s != null && (s instanceof VaultSlot || playerSlot(s))) {
                if (wheel.handled(s.index)) return true; // #304: another mod's wheel tweak already moved this slot
                int idx = menu.slots.indexOf(s);
                boolean up = scrollY > 0;
                menu.sendPacketToServer(VaultMenu.PKT_WHEEL, p -> p.writeVarInt(idx).writeBoolean(up));
                return true;
            }
            if (settings || !grid.scrolls()) return false;
            double rx = mouseX - gui.getRoot().xMin(), ry = mouseY - gui.getRoot().yMin();
            VaultLayout.Rect g = lay.grid();
            if (!(rx >= g.x() && rx < g.right() + VaultLayout.BAR && ry >= g.y() && ry < g.bottom())) return false;
            menu.scroll = Math.max(0, Math.min(grid.maxScroll(), menu.scroll - (int) Math.signum(scrollY)));
            return true;
        }
    }

    VaultSettingsPage settingsPage() {
        return settingsPage;
    }

    /** JEI's drag targets: the filter boxes on the settings page (absolute x, y, w, h, index). */
    public List<double[]> filterTargets() {
        return settingsPage == null ? List.of() : settingsPage.filterTargets();
    }

    /** JEI dropped an item on filter box {@code index}. */
    public void dropOnFilter(int index, ItemStack stack) {
        if (settingsPage != null) settingsPage.dropOnFilter(index, stack);
    }

    ModularGui gui() {
        return gui;
    }

    public static class Screen extends DaContainerScreen<VaultMenu> {
        private final VaultScreen vault;

        public Screen(VaultMenu menu, Inventory inv, Component title) {
            this(menu, inv, title, new VaultScreen());
        }

        private Screen(VaultMenu menu, Inventory inv, Component title, VaultScreen vault) {
            super(menu, inv, vault);
            this.vault = vault;
            getModularGui().setGuiTitle(title);
        }

        /** A remote screen (Vault Tablet or Terminal, part 2) closes on the tablet hotkey, as the list does. */
        @Override
        public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
            if (!menu.atBlock && RiftRemoteClient.closes(event)) {
                onClose();
                return true;
            }
            return super.keyPressed(event);
        }

        /**
         * #205, #236, #277: a vault slot holds far more than 99 with stack cards; its count is cut to fit the slot from
         * 100 (".2k", "85k", ".6M") so it never runs into the next slot's count, and it keeps vanilla's look (white,
         * vanilla's shadow) on both themes ({@link SlotCount}). The slot's tooltip has the exact number.
         */
        @Override
        protected void renderSlotContents(net.minecraft.client.gui.GuiGraphicsExtractor graphics, ItemStack stack, Slot slot, @Nullable String count) {
            super.renderSlotContents(graphics, stack, slot, "");
            SlotCount.draw(graphics, SlotCount.font(stack, font), stack, slot.x, slot.y, count);
        }

        /** #297: a Shift + left press on a slot starts a drag; vanilla still makes the first shift-click. */
        @Override
        public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
            if (vault.dragStarts(event)) vault.dragBegin(event.x(), event.y());
            return super.mouseClicked(event, doubleClick);
        }

        @Override
        public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
            if (vault.drag.active() && event.button() == 0) vault.dragTo(this, event.x(), event.y());
            return super.mouseDragged(event, dx, dy);
        }

        /** The drag ends before vanilla's release (a Shift + double-click then gathers as usual). */
        @Override
        public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
            if (vault.drag.active() && event.button() == 0) vault.sendMoves(vault.drag.finish());
            return super.mouseReleased(event);
        }

        /** A batch that waited long enough goes out even while the mouse stands still. */
        @Override
        protected void containerTick() {
            super.containerTick();
            if (vault.drag.active()) vault.sendMoves(vault.drag.due(ScreenClock.millis()));
        }

        @Override
        public void removed() {
            vault.drag.finish(); // the menu is closing: the server would drop the moves anyway
            super.removed();
        }

        /**
         * #297: a shift-click this drag did not send (vanilla's first click, or another mod's slot drag such as Mouse
         * Tweaks) on a slot the drag already has is dropped, and one it does not have yet marks it done: each slot moves
         * once a drag, whoever got there first.
         */
        @Override
        protected void slotClicked(Slot slot, int slotId, int buttonNum, net.minecraft.world.inventory.ContainerInput containerInput) {
            if (slot != null) vault.wheel.clicked(slot.index); // #304: a wheel move on this scroll skips the slot
            if (containerInput == net.minecraft.world.inventory.ContainerInput.QUICK_MOVE && slot != null && !vault.drag.foreignClick(slot.index)) return;
            super.slotClicked(slot, slotId, buttonNum, containerInput);
        }

        /** The screen's provider (JEI's drag targets and the screen export use it). */
        public VaultScreen vault() {
            return vault;
        }
    }
}

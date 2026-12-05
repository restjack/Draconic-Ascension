package dev.restjack.draconicascension.vault.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiContainer;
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
import dev.restjack.draconicascension.vault.VaultInventoryOps;
import dev.restjack.draconicascension.vault.VaultKey;
import dev.restjack.draconicascension.vault.VaultLayout;
import dev.restjack.draconicascension.vault.VaultLogic;
import dev.restjack.draconicascension.vault.VaultMenu;
import dev.restjack.draconicascension.vault.VaultNetwork;
import dev.restjack.draconicascension.vault.VaultSearch;
import dev.restjack.draconicascension.vault.VaultSlot;
import dev.restjack.draconicascension.vault.VaultSort;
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
    boolean craft = VaultClientConfig.craft();
    /** Pin mode: a click on a vault slot pins or unpins it (the Pin button). */
    boolean pinMode;
    boolean sortMenu;
    private String query = "";
    private VaultSearch.Query parsed = VaultSearch.EMPTY;
    private final Map<ItemResource, Boolean> matchCache = new HashMap<>();
    private GuiTextField searchField;
    /** Two-way JEI sync: the text both showed after the last sync. */
    private String lastSynced = "";
    /** Messages: the newest first, each with the time it came. */
    private final Deque<Message> messages = new ArrayDeque<>();
    private long lastServerMessage;
    private VaultSettingsPage settingsPage;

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

    boolean controls() {
        return VaultLogic.showsControl(VaultLogic.Change.NAME, menu.atBlock);
    }

    // ------------------------------------------------------------------ messages

    /** A click's answer: a pop-up hint and the status line (whichever the player shows). */
    void show(Component c) {
        messages.addFirst(new Message(c, System.currentTimeMillis()));
        while (messages.size() > 4) messages.removeLast();
    }

    /** The newest message still on screen (pop-ups last about 2 s, the status line keeps one for 5 s). */
    @Nullable Message latest(long keepMs) {
        Message m = messages.peekFirst();
        return m != null && System.currentTimeMillis() - m.at() < keepMs ? m : null;
    }

    // ------------------------------------------------------------------ layout

    private void layout() {
        int sw = forcedScreen != null ? forcedScreen[0] : gui.scaledScreenWidth();
        int sh = forcedScreen != null ? forcedScreen[1] : gui.scaledScreenHeight();
        boolean status = VaultClientConfig.statusLine();
        grid = VaultLogic.grid(menu.slotCount, VaultLayout.maxColumns(sw), VaultLayout.maxRows(sh, status));
        menu.columns = grid.columns();
        menu.visibleRows = grid.visibleRows();
        menu.scroll = Math.max(0, Math.min(grid.maxScroll(), menu.scroll));
        int band = Math.max(VaultLayout.SIDE_H, grid.visibleRows() * 18);
        lay = VaultLayout.of(grid, settings ? VaultLayout.settingsH(band, sh, status) : 0, status, craft);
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
        var bar = TOOLKIT.vanillaScrollBar(root, Axis.Y);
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

        // Player area: armour, model, offhand, 3x9, hotbar; the crafting 3x3.
        at(new InvLabel(root), root, () -> lay.invLabel());
        GuiSlots armour = new GuiSlots(root, access, menu.armor, 1).setSlotTexture(st -> VaultSkin.slot()).setEmptyIconI(i -> GuiSlots.ARMOR_SLOTS[i]);
        armour.constrain(LEFT, relative(root.get(LEFT), () -> (double) lay.armour().x())).constrain(TOP, relative(root.get(TOP), () -> (double) lay.armour().y()));
        if (Minecraft.getInstance().player != null) {
            GuiEntityRenderer model = new GuiEntityRenderer(root).setEntity(Minecraft.getInstance().player).setTrackMouse(true);
            at(model, root, () -> new VaultLayout.Rect(lay.model().x() + 6, lay.model().y() + 4, lay.model().w() - 12, lay.model().h() - 8));
        }
        GuiSlots off = GuiSlots.singleSlot(root, access, menu.offhand).setSlotTexture(st -> VaultSkin.slot()).setEmptyIcon(GuiSlots.OFF_HAND_SLOT);
        off.constrain(LEFT, relative(root.get(LEFT), () -> (double) lay.offhand().x())).constrain(TOP, relative(root.get(TOP), () -> (double) lay.offhand().y()));
        GuiSlots main = new GuiSlots(root, access, menu.main, 9).setSlotTexture(st -> VaultSkin.slot()).setSlotOverlay(this::playerOverlay);
        main.constrain(LEFT, relative(root.get(LEFT), () -> (double) lay.inventory().x())).constrain(TOP, relative(root.get(TOP), () -> (double) lay.inventory().y()));
        GuiSlots hot = new GuiSlots(root, access, menu.hotBar, 9).setSlotTexture(st -> VaultSkin.slot()).setSlotOverlay(this::playerOverlay);
        hot.constrain(LEFT, relative(root.get(LEFT), () -> (double) lay.hotbar().x())).constrain(TOP, relative(root.get(TOP), () -> (double) lay.hotbar().y()));
        buildCraft(root, access);

        at(new StatusLine(root), root, () -> lay.status() == null ? NONE : lay.status()).setEnabled(() -> lay.status() != null);
        // on top of everything: the click and wheel rules, the pop-ups, the sort menu and the search history
        at(new Input(root), root, () -> new VaultLayout.Rect(0, 0, lay.width(), lay.height()));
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
        searchField = new GuiTextField(box);
        searchField.constrain(LEFT, relative(box.get(LEFT), 14)).constrain(TOP, relative(box.get(TOP), 3))
                .constrain(RIGHT, relative(box.get(RIGHT), -22)).constrain(HEIGHT, literal(9));
        searchField.setMaxLength(64).setSuggestion(() -> tr("search.hint"))
                .setSuggestionColour(() -> VaultSkin.alpha(VaultSkin.accent2(tier()), 0xC0))
                .setTextColor(VaultSkin::text).setShadow(false)
                .setTextState(TextState.create(() -> query, this::setQuery))
                .setEnterPressed(() -> {
                    if (!query.isBlank()) {
                        VaultClientConfig.addRecent(query);
                        show(tr("search.saved", query.trim()));
                    }
                });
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
        int n = 0;
        for (int i = 0; i < menu.slotCount; i++) if (!menu.vault.getSlot(i).getItem().isEmpty() && matches(i)) n++;
        return n;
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
        if (!matches(i)) r.rect(x, y, 16, 16, 0xD0101010);
        if (mem != null) {
            r.rect(x - 1, y - 1, 4, 1, 0xFFFFAA00);
            r.rect(x - 1, y - 1, 1, 4, 0xFFFFAA00);
        }
    }

    /** Over player slots: the lock badge of a locked slot. */
    private void playerOverlay(Slot slot, Position pos, GuiRender r) {
        if (!(slot.container instanceof Inventory)) return;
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
        return tr("tier_title", RiftVaults.tierName(tier()));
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
        return tr("fill.bar", v.used(), v.slots(), VaultLogic.num(64L * menu.multiplier), menu.multiplier, VaultLogic.fillText(v.used(), v.slots()));
    }

    // ------------------------------------------------------------------ parts

    /** The window: forged frame, plates behind the grid and the player area. */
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
            VaultSkin.window(r, x, y, w, h, tier());
            if (!settings) VaultSkin.plate(r, x + lay.grid().x() - 3, y + lay.grid().y() - 3,
                    lay.grid().w() + 6 + (lay.bar() != null ? VaultLayout.BAR : 0), lay.grid().h() + 6);
            VaultSkin.plate(r, x + lay.armour().x() - 3, y + lay.armour().y() - 3, lay.hotbar().right() - lay.armour().x() + 6,
                    lay.hotbar().bottom() - lay.armour().y() + 6);
            VaultLayout.Rect m = lay.model();
            r.rect(x + m.x(), y + m.y(), m.w(), m.h(), VaultSkin.light() ? 0x30000000 : 0x60000000);
        }
    }

    /** Title, tier line, colour dots, fill bar, who's viewing. */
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
            String fitted = fit(font, line1, t.w() - 22);
            double tx = x + t.x(), ty = y + VaultLayout.TITLE_Y;
            r.drawString(fitted, tx, ty, VaultSkin.text(), !VaultSkin.light());
            double dx = tx + font.width(fitted) + 4;
            for (int i = 0; i < 3; i++) r.borderRect(dx + i * 6, ty + 2, 5, 5, 1, dyeRgb(colour(i)), 0xFF000000);
            hit(tx, ty - 1, font.width(fitted) + 22, 10, () -> {
                List<Component> l = new ArrayList<>();
                l.add(Component.literal(line1));
                l.add(tierTitle().withStyle(ChatFormatting.GOLD));
                l.add(Component.empty().append(VaultNetwork.colourName(colour(0))).append(" / ").append(VaultNetwork.colourName(colour(1)))
                        .append(" / ").append(VaultNetwork.colourName(colour(2))).withStyle(ChatFormatting.GRAY));
                l.add(scopeLine().copy().withStyle(ChatFormatting.AQUA));
                if (view().ownerLeft()) l.add(tr("info.owner_left").withStyle(ChatFormatting.RED));
                else if (!menu.atBlock) l.add(tr("info.remote").withStyle(ChatFormatting.GRAY));
                l.add(tr("title.info").withStyle(ChatFormatting.DARK_GRAY));
                return l;
            }, b -> show(tr("title.click")));
            Component line2 = name != null ? tierTitle() : scopeLine();
            r.drawString(fit(font, line2.getString(), t.w()), tx, y + VaultLayout.TIER_Y, name != null ? VaultSkin.accent2(tier()) : VaultSkin.dim(), false);
            // fill bar
            VaultLayout.Rect f = lay.fill();
            VaultMenu.View v = view();
            double fx = x + f.x(), fy = y + f.y();
            r.dynamicTex(VaultSkin.tex("fill_bar"), (int) fx, (int) fy, f.w(), f.h(), 1, 1, 1, 1);
            int filled = v.slots() <= 0 ? 0 : (int) Math.round((f.w() - 2) * Math.min(1.0, v.used() / (double) v.slots()));
            if (filled > 0) r.gradientFillH(fx + 1, fy + 1, fx + 1 + filled, fy + f.h() - 1, VaultSkin.accent(tier()), VaultSkin.accent2(tier()));
            hit(fx, fy - 2, f.w(), f.h() + 4, () -> List.of(fillLine(), tr("fill.items", VaultLogic.num(v.items())).withStyle(ChatFormatting.GRAY),
                    tr("fill.why").withStyle(ChatFormatting.DARK_GRAY)), b -> show(fillLine()));
            // who's viewing (their initials on a colour; the names are in the tooltip)
            if (VaultClientConfig.viewers() && !menu.viewers.isEmpty()) {
                VaultLayout.Rect vr = lay.viewers();
                String label = tr("viewers", menu.viewers.size()).getString();
                int lw = font.width(label);
                double hx = x + vr.right() - lw, hy = y + vr.y();
                r.drawString(label, hx, hy + 1, VaultSkin.dim(), false);
                int heads = Math.min(3, menu.viewers.size());
                for (int i = 0; i < heads; i++) {
                    double px = hx - 3 - (heads - i) * 11;
                    var vw = menu.viewers.get(i);
                    int c = 0xFF303030 + (vw.id().hashCode() & 0x9F9F9F);
                    r.rect(px + 1, hy + 1, 8, 8, c | 0xFF000000);
                    String init = vw.name().isEmpty() ? "?" : vw.name().substring(0, 1).toUpperCase(java.util.Locale.ROOT);
                    r.drawString(init, px + 5 - font.width(init) / 2.0, hy + 1, 0xFFFFFFFF, true);
                    r.texRect(VaultSkin.tex("head_frame"), px, hy, 10, 10);
                }
                hit(hx - 3 - heads * 11, hy, lw + 3 + heads * 11, 10, () -> {
                    List<Component> l = new ArrayList<>();
                    l.add(tr("viewers.title"));
                    for (var vw : menu.viewers) l.add(Component.literal(vw.name()).withStyle(ChatFormatting.GRAY));
                    l.add(tr("viewers.info").withStyle(ChatFormatting.DARK_GRAY));
                    return l;
                }, b -> show(tr("viewers", menu.viewers.size())));
            }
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
            int acc = VaultSkin.accent(tier());
            if (focus) for (int g = 3; g >= 1; g--) r.borderRect(x - g, y - g, w + 2 * g, h + 2 * g, 1, 0, VaultSkin.alpha(acc, 0x30 * (4 - g)));
            r.dynamicTex(VaultSkin.tex("search_box"), (int) x, (int) y, (int) w, (int) h, 3, 3, 3, 3,
                    focus ? VaultSkin.accent2(tier()) : VaultSkin.darker(acc, 0.8F));
            r.texRect(VaultSkin.tex("icon_search"), x + 3, y + 3, 9, 9, VaultSkin.accent2(tier()));
            if (!parsed.isEmpty()) {
                String n = String.valueOf(matchCount());
                r.drawString(n, x + w - 4 - r.font().width(n), y + 3, VaultSkin.accent2(tier()), false);
            }
        }

        /** Right-click clears the search. */
        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (isMouseOver() && button == 1) {
                setQuery("");
                show(tr("search.cleared"));
                return true;
            }
            return false;
        }
    }

    /** The 6 buttons. */
    private class Buttons extends VaultPanel {
        private GuiRender renderer;

        Buttons(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        private void button(int i, String icon, boolean lit, Supplier<List<Component>> tip, IntConsumer click) {
            double x = xMin(), y = yMin() + i * VaultLayout.BUTTON_STEP;
            VaultSkin.button(renderer, x, y, 18, 18, hover(x, y, 18, 18), lit, tier());
            renderer.texRect(VaultSkin.tex("icon_" + icon), x + 3, y + 3, 12, 12, lit ? 0xFF181818 : 0xFFFFFFFF);
            hit(x, y, 18, 18, tip, click);
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            renderer = r;
            button(0, "settings", false, () -> List.of(tr(settings ? "tab.grid" : "tab.settings"), tr("tab.info").withStyle(ChatFormatting.GRAY)),
                    b -> toggleSettings());
            if (settings) return;
            VaultSort.Order order = VaultClientConfig.sort();
            button(1, "sort", false, () -> List.of(tr("sort").append(": ").append(tr("sort." + order.id)), tr("sort.info").withStyle(ChatFormatting.GRAY),
                    tr("sort.info2").withStyle(ChatFormatting.DARK_GRAY)), b -> {
                if (b == 1) {
                    sortMenu = !sortMenu;
                    show(tr(sortMenu ? "sort.menu" : "sort.menu_closed"));
                } else sort(order);
            });
            // the order's badge, half size, in the button's corner
            String badge = order.badge;
            double by = y + VaultLayout.BUTTON_STEP + 12;
            r.pose().pushPose();
            r.pose().translate((float) (x + 17 - r.font().width(badge) * 0.5F), (float) by, 0);
            r.pose().scale(0.5F, 0.5F, 1F);
            r.drawString(badge, 0, 0, VaultSkin.accent2(tier()), true);
            r.pose().popPose();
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
            button(5, "pin", pinMode, () -> List.of(tr("pin").append(": ").append(tr(pinMode ? "on" : "off")), tr("pin.info").withStyle(ChatFormatting.GRAY)), b -> {
                pinMode = !pinMode;
                show(tr(pinMode ? "pin.on" : "pin.off"));
            });
        }
    }

    void sort(VaultSort.Order order) {
        menu.sendPacketToServer(VaultMenu.PKT_SORT, p -> p.writeByte(order.ordinal()));
        show(tr("sort.sent", tr("sort." + order.id)));
    }

    /** "Inventory" over the 3x9, with the lock hint. */
    private class InvLabel extends VaultPanel {
        InvLabel(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            double ix = gui.getRoot().xMin() + lay.inventory().x();
            String s = tr("inventory").getString();
            r.drawString(s, ix, y + 1, VaultSkin.dim(), false);
            hit(ix, y, r.font().width(s), 9, () -> List.of(tr("inventory"), tr("inventory.info").withStyle(ChatFormatting.GRAY),
                    tr("inventory.lock").withStyle(ChatFormatting.DARK_GRAY)), b -> show(tr("inventory.lock")));
        }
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
            VaultSkin.plate(r, x, y, w, h);
            r.drawString(tr("craft").getString(), x + 6, y + 7, VaultSkin.accent2(tier()), false);
            r.drawString("→", x + 66, y + 43, VaultSkin.text(), false);
            wrap(r, tr("craft.back"), x + 6, y + 76, (int) w - 12, VaultSkin.dim(), 1);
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
            Message m = latest(5000);
            if (m != null) return m.text();
            if (!settings && !parsed.isEmpty()) return tr("search.matches", matchCount(), query.trim());
            if (!settings && pinMode) return tr("pin.hint");
            if (!settings && VaultClientConfig.memory()) return tr("memory.hint");
            return tr(settings ? "hint.settings" : "hint");
        }

        @Override
        protected List<Component> defaultTip() {
            return List.of(tr("status"), current().copy().withStyle(ChatFormatting.WHITE), tr("status.info").withStyle(ChatFormatting.GRAY),
                    tr("hint.marks").withStyle(ChatFormatting.DARK_GRAY));
        }

        @Override
        protected void draw(GuiRender r, double x, double y, double w, double h) {
            r.rect(x, y, w, h, VaultSkin.light() ? 0x30000000 : 0x50000000);
            r.drawString(fit(r.font(), current().getString(), (int) w - 6), x + 3, y + 2, latest(5000) != null ? VaultSkin.text() : VaultSkin.dim(), false);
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
            Message m = latest(2200);
            if (m == null) return;
            String s = fit(r.font(), m.text().getString(), (int) w - 16);
            int tw = r.font().width(s) + 14;
            long age = System.currentTimeMillis() - m.at();
            int a = age > 1800 ? (int) Math.max(0, 255 - (age - 1800) * 255 / 400) : 255;
            double tx = x + (w - tw) / 2;
            r.dynamicTex(VaultSkin.tex("toast"), (int) tx, (int) y, tw, (int) h, 4, 4, 4, 4, VaultSkin.alpha(VaultSkin.accent(tier()), a));
            if (a > 20) r.drawString(s, tx + 7, y + 3, VaultSkin.alpha(0xFFFFFF, a), false);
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
                double mx0 = x + b.x() - mw - 2, my0 = y + b.y();
                // a click anywhere else closes it (added first: the options below win)
                hit(x, y, w, h, () -> null, btn -> {
                    sortMenu = false;
                    show(tr("sort.menu_closed"));
                });
                r.dynamicTex(VaultSkin.tex("menu"), (int) mx0, (int) my0, mw, n * 11 + 4, 3, 3, 3, 3);
                VaultSort.Order cur = VaultClientConfig.sort();
                for (VaultSort.Order o : VaultSort.Order.values()) {
                    double oy = my0 + 2 + o.ordinal() * 11;
                    if (hover(mx0, oy, mw, 11)) r.rect(mx0 + 1, oy, mw - 2, 11, VaultSkin.alpha(VaultSkin.accent(tier()), 0x60));
                    r.drawString(o.badge, mx0 + 4, oy + 2, VaultSkin.accent2(tier()), false);
                    r.drawString(tr("sort." + o.id).getString(), mx0 + 20, oy + 2, o == cur ? VaultSkin.accent2(tier()) : 0xFFE0E0E0, false);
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
                r.dynamicTex(VaultSkin.tex("menu"), (int) hx, (int) hy, s.w(), recent.size() * 11 + 4, 3, 3, 3, 3);
                for (int i = 0; i < recent.size(); i++) {
                    String q = recent.get(i);
                    double oy = hy + 2 + i * 11;
                    if (hover(hx, oy, s.w(), 11)) r.rect(hx + 1, oy, s.w() - 2, 11, VaultSkin.alpha(VaultSkin.accent(tier()), 0x60));
                    r.drawString(fit(font, q, s.w() - 8), hx + 4, oy + 2, 0xFFE0E0E0, false);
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
            return s.container instanceof Inventory && s.getContainerSlot() >= 0 && s.getContainerSlot() < VaultInventoryOps.SLOTS
                    && (menu.main.slots().contains(s) || menu.hotBar.slots().contains(s));
        }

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
            return action(hoveredSlot()) != 0;
        }

        /** Over a slot: one item across (up) or back (down). Over the grid's gaps or bar, or with Shift: scroll. */
        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (scrollY == 0) return false;
            Minecraft mc = Minecraft.getInstance();
            Slot s = hoveredSlot();
            if (!mc.hasShiftDown() && s != null && (s instanceof VaultSlot || playerSlot(s))) {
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

    public static class Screen extends ModularGuiContainer<VaultMenu> {
        private final VaultScreen vault;

        public Screen(VaultMenu menu, Inventory inv, Component title) {
            this(menu, inv, title, new VaultScreen());
        }

        private Screen(VaultMenu menu, Inventory inv, Component title, VaultScreen vault) {
            super(menu, inv, vault);
            this.vault = vault;
            getModularGui().setGuiTitle(title);
        }

        /** The screen's provider (JEI's drag targets and the screen export use it). */
        public VaultScreen vault() {
            return vault;
        }
    }
}

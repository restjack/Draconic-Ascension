package dev.restjack.draconicascension.vault.client;

import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiContainer;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.SliderState;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.vault.RiftVaults;
import dev.restjack.draconicascension.vault.VaultClientConfig;
import dev.restjack.draconicascension.vault.VaultKey;
import dev.restjack.draconicascension.vault.VaultLayout;
import dev.restjack.draconicascension.vault.VaultLogic;
import dev.restjack.draconicascension.vault.VaultMenu;
import dev.restjack.draconicascension.vault.VaultNetwork;
import dev.restjack.draconicascension.vault.VaultSearch;
import dev.restjack.draconicascension.vault.VaultSlot;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Position;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;
import static dev.restjack.draconicascension.vault.VaultLayout.BUTTON;
import static dev.restjack.draconicascension.vault.VaultLayout.CRAFT_H;
import static dev.restjack.draconicascension.vault.VaultLayout.CRAFT_W;
import static dev.restjack.draconicascension.vault.VaultLayout.CRAFT_X;
import static dev.restjack.draconicascension.vault.VaultLayout.GRID_X;
import static dev.restjack.draconicascension.vault.VaultLayout.GRID_Y;

/**
 * Rift Vault screen (job 19). Run 2c: sized from the channel, like Draconic's 260-slot chest, so every slot shows at
 * once: Drake 60 = 15x4, Wyvern 90 = 15x6, Draconic 135 = 15x9, Chaotic 180 = 18x10 ({@link VaultLogic#grid}). Beside the
 * grid: the channel box, then a column of buttons (settings, sort, fill existing stacks, the crafting 3x3, the two slot
 * tools, the channel box toggle). Run 2e: the "i" button hides the channel box (each player's own CLIENT setting,
 * {@link VaultClientConfig}); the window is then narrower and hovering "i" shows the same lines. Positions come from
 * {@link VaultLayout}. Below: the status line, the player's inventory and the crafting 3x3. The rows scroll (bar and mouse wheel)
 * only when the window doesn't fit at the current GUI scale; a resize lays it out again. The settings tab covers the
 * grid and the channel box. Style rule: a tooltip on every control, a status message on every click, toggles green
 * when on and grey with a red corner when off.
 * <p>
 * Rule A: settings change only when the screen was opened at the vault. Opened remotely, the settings tab says so and
 * shows no controls; the server refuses such changes anyway.
 * <p>
 * Search (in the header) is a view filter: slots that don't match are dimmed, nothing moves. The slot tools make a
 * click on a slot toggle its memory or no-sort mark instead of moving items. The settings tab has the vault's insert
 * whitelist (18 boxes).
 */
public class VaultScreen extends ContainerGuiProvider<VaultMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.rift_vault");
    private static final int BG = 0xFF1A1A1A, EDGE = 0xFF555555, TEXT = 0xFFD0D0D0, DIM = 0xFF8A8A8A, GOLD = 0xFFFFAA00, AQUA = 0xFF7FE8DE;
    private static final Direction[] SIDE_ORDER = {Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    /** Screen export only (set before the screen is built): lay out as if the window were this size, to show the scrolling fallback. */
    private int[] forcedScreen;

    private VaultMenu menu;
    private ModularGui gui;
    private VaultLogic.Grid grid = new VaultLogic.Grid(VaultLogic.COLUMNS, 1, 1);
    private VaultLayout.Layout lay = VaultLayout.of(grid, true, false, false);
    private int width = 320, height = 240;
    /** Show the channel box: the player's own setting, read when the screen is made (screen export sets it after). */
    private boolean info = VaultClientConfig.showInfo();
    private Supplier<Component> flash;
    private long flashUntil;
    private boolean settings;
    private String nameText = "";
    /** Slot tools: a click on a slot toggles its memory or no-sort instead of moving items. */
    private enum Tool {NONE, MEMORY, NO_SORT}
    private Tool tool = Tool.NONE;
    private boolean craft, whitelistView;
    private String query = "";
    private VaultSearch.Query parsed = VaultSearch.EMPTY;
    private final Map<ItemResource, Boolean> matchCache = new HashMap<>();

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
        GuiTexture bg = new GuiTexture(root.getContentElement(), BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
        Constraints.bind(bg, root.getContentElement());
        return root;
    }

    private void show(Component c) {
        show(() -> c);
    }

    private void show(Supplier<Component> c) {
        flash = c;
        flashUntil = System.currentTimeMillis() + 2500;
    }

    private static MutableComponent tr(String key, Object... args) {
        return TOOLKIT.translate(key, args);
    }

    private VaultMenu.View view() {
        return menu.view;
    }

    private boolean controls() {
        return VaultLogic.showsControl(VaultLogic.Change.NAME, menu.atBlock);
    }

    // ------------------------------------------------------------------ layout

    /** Works out the grid for this window and GUI scale, and the window's size and parts ({@link VaultLayout}). */
    private void layout() {
        int sw = forcedScreen != null ? forcedScreen[0] : gui.scaledScreenWidth();
        int sh = forcedScreen != null ? forcedScreen[1] : gui.scaledScreenHeight();
        // the window is never narrower than 15 columns' worth (the settings tab), so only wider grids give way;
        // counted with the channel box's room while the settings tab may need it, so the grid doesn't change under it
        int maxCols = VaultLayout.maxColumns(sw, info || settings);
        grid = VaultLogic.grid(menu.slotCount, maxCols, VaultLayout.maxRows(sh));
        menu.columns = grid.columns();
        menu.visibleRows = grid.visibleRows();
        menu.scroll = Math.max(0, Math.min(grid.maxScroll(), menu.scroll));
        lay = VaultLayout.of(grid, info, settings, craft);
        width = lay.width();
        height = lay.height();
        gui.initStandardGui(width, height);
    }

    /** Lays the window out again after a toggle that changes its size (channel box, settings tab, crafting 3x3). */
    private void relayout() {
        layout();
        gui.getRoot().clearGeometryCache();
    }

    private static double x(VaultLayout.Rect r) {
        return r == null ? 0 : r.x();
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    /** Placed by the layout: each value is read again when the window is laid out anew (a resize). */
    private static <E extends GuiElement<?>> E at(E e, GuiElement<?> parent, Supplier<Double> x, Supplier<Double> y, Supplier<Double> w, Supplier<Double> h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, dynamic(w)).constrain(HEIGHT, dynamic(h));
        return e;
    }

    private static Supplier<Double> d(double v) {
        return () -> v;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<VaultMenu> screenAccess) {
        this.gui = gui;
        menu = screenAccess.getMenu();
        layout();
        gui.onResize(this::layout);
        nameText = view().name();
        GuiElement<?> root = gui.getRoot();
        Component title = gui.getGuiTitle();

        // Header: title, search, theme.
        at(new Label(root, () -> title, com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette.BG::text), root, d(GRID_X), d(4),
                () -> (double) lay.title().w(), d(10))
                .setTooltip(() -> List.of(title.copy(), tr("title.info").withStyle(ChatFormatting.GRAY)));
        GuiTextField.TextField search = TOOLKIT.createTextField(root);
        at(search.container(), root, () -> (double) lay.search().x(), d(2), d(VaultLayout.SEARCH_W), d(12));
        search.field().setMaxLength(64).setSuggestion(tr("search.hint"))
                .setTextState(TextState.create(() -> query, this::setQuery));
        search.container().setTooltip(() -> List.of(tr("search"), tr("search.info").withStyle(ChatFormatting.GRAY),
                tr("search.info2").withStyle(ChatFormatting.DARK_GRAY)));
        GuiButton theme = ScreenKit.themeButton(TOOLKIT, root, this::show);
        at(theme, root, () -> (double) lay.theme().x(), d(3), d(12), d(12));

        // Grid: one element per channel slot, placed from the grid (columns, scroll); rows off screen are hidden and take no clicks.
        for (int i = 0; i < menu.slotCount; i++) {
            int slot = i;
            GuiSlots one = new GuiSlots(root, screenAccess, menu.vault, slot, 1, 1)
                    .setSlotTexture(st -> BCGuiTextures.getThemed("slot"))
                    .setSlotOverlay(this::slotOverlay)
                    .setEnabled(() -> !settings && visible(slot));
            one.constrain(LEFT, relative(root.get(LEFT), () -> (double) (GRID_X + slot % grid.columns() * 18)))
                    .constrain(TOP, relative(root.get(TOP), () -> (double) (GRID_Y + (grid.row(slot) - menu.scroll) * 18)));
        }
        at(new GridWheel(root), root, d(GRID_X), d(GRID_Y), () -> (double) (grid.columns() * 18), () -> (double) (grid.visibleRows() * 18))
                .setEnabled(() -> !settings);

        var bar = TOOLKIT.vanillaScrollBar(root, Axis.Y);
        at(bar.container(), root, () -> (double) (GRID_X + grid.columns() * 18 + 2), d(GRID_Y), d(8), () -> (double) (grid.visibleRows() * 18));
        bar.container().setEnabled(() -> !settings && grid.scrolls());
        bar.slider().setSliderState(SliderState.forScrollBar(() -> grid.maxScroll() == 0 ? 0D : menu.scroll / (double) grid.maxScroll(),
                p -> menu.scroll = (int) Math.round(Math.max(0, Math.min(1, p)) * grid.maxScroll()),
                () -> Math.min(1D, grid.visibleRows() / (double) Math.max(1, grid.rows()))));
        bar.container().setTooltip(() -> List.of(tr("scroll"), tr("scroll.info", menu.scroll + 1, Math.min(grid.rows(), menu.scroll + grid.visibleRows()),
                grid.rows()).withStyle(ChatFormatting.GRAY), tr("scroll.why").withStyle(ChatFormatting.DARK_GRAY)));

        // Beside the grid: the channel box (unless hidden), then the buttons.
        InfoBox box = new InfoBox(root);
        at(box, root, () -> x(lay.infoRect()), d(GRID_Y), d(VaultLayout.INFO_W), () -> (double) lay.topH());
        box.setEnabled(() -> lay.info());

        GuiButton tab = TOOLKIT.createFlat3DButton(root, () -> Component.literal(settings ? "▦" : "⚙"))
                .setTooltip(() -> List.of(tr(settings ? "tab.grid" : "tab.settings"), tr("tab.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    settings = !settings;
                    whitelistView = false;
                    menu.gridHidden = settings;
                    relayout();
                    show(tr(settings ? "tab.settings.done" : "tab.grid.done"));
                });
        button(tab, root, 0);
        GuiButton sort = TOOLKIT.createFlat3DButton(root, () -> Component.literal("↕"))
                .setTooltip(() -> List.of(tr("sort"), tr("sort.info").withStyle(ChatFormatting.GRAY), tr("sort.info2").withStyle(ChatFormatting.DARK_GRAY)))
                .onPress(() -> {
                    menu.sendPacketToServer(VaultMenu.PKT_SORT, b -> {});
                    show(tr("sort.sent"));
                });
        sort.setEnabled(() -> !settings);
        button(sort, root, 1);
        GuiButton fill = TOOLKIT.createFlat3DButton(root, () -> Component.literal("⇧"))
                .setTooltip(() -> List.of(tr("fill"), tr("fill.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    menu.sendPacketToServer(VaultMenu.PKT_FILL, b -> {});
                    show(tr("fill.sent"));
                });
        fill.setEnabled(() -> !settings);
        button(fill, root, 2);
        GuiButton craftB = labelToggle(root, "#", () -> craft, () -> {
            craft = !craft;
            menu.craftShown = craft;
            relayout();
            show(tr(craft ? "craft.on" : "craft.off"));
        }, "craft");
        craftB.setEnabled(() -> !settings);
        button(craftB, root, 3);
        GuiButton mem = labelToggle(root, "◆", () -> tool == Tool.MEMORY, () -> setTool(Tool.MEMORY), "memory");
        mem.setEnabled(() -> !settings);
        button(mem, root, 4);
        GuiButton ns = labelToggle(root, "✕", () -> tool == Tool.NO_SORT, () -> setTool(Tool.NO_SORT), "no_sort");
        ns.setEnabled(() -> !settings);
        button(ns, root, 5);
        // Run 2e: show or hide the channel box; while hidden, hovering this shows the box's lines.
        GuiButton infoB = labelToggle(root, "i", () -> info, () -> {
            info = !info;
            VaultClientConfig.setShowInfo(info);
            relayout();
            show(tr(info ? "info_panel.on" : "info_panel.off"));
        }, "info_panel");
        infoB.setTooltip(this::infoButtonTooltip);
        infoB.setEnabled(() -> !settings);
        button(infoB, root, 6);

        buildSettings(root);

        // Below: the status line, the player's inventory, the crafting 3x3.
        at(new StatusLine(root), root, d(GRID_X), () -> (double) lay.statusY(), () -> (double) lay.status().w(), d(VaultLayout.STATUS_H));
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(e -> e.setSlotTexture(slot -> BCGuiTextures.getThemed("slot")));
        playInv.container().constrain(LEFT, relative(root.get(LEFT), GRID_X)).constrain(TOP, relative(root.get(TOP), () -> (double) (lay.bottomY() + 11)));
        TOOLKIT.playerInvTitle(playInv.container());
        buildCraft(root, screenAccess);
    }

    private void button(GuiButton b, GuiElement<?> root, int index) {
        at(b, root, () -> (double) lay.buttons().x(), d(GRID_Y + index * BUTTON), d(BUTTON), d(BUTTON));
    }

    private boolean visible(int slot) {
        int row = grid.row(slot);
        return row >= menu.scroll && row - menu.scroll < grid.visibleRows();
    }

    // ------------------------------------------------------------------ search, slot tools, crafting

    private void setQuery(String q) {
        query = q == null ? "" : q;
        parsed = VaultSearch.parse(query);
        matchCache.clear();
        if (parsed.isEmpty() || !grid.scrolls()) return;
        // scrolling: jump to the first row with a match
        for (int i = 0; i < menu.slotCount; i++) {
            if (matches(i)) {
                menu.scroll = Math.min(grid.maxScroll(), grid.row(i));
                return;
            }
        }
    }

    /** Does channel slot {@code i} match the search (an empty slot kept for an item matches by that item)? */
    private boolean matches(int i) {
        if (parsed.isEmpty()) return true;
        Slot s = menu.vault.getSlot(i);
        ItemStack st = s.getItem();
        ItemResource r = st.isEmpty() ? menu.memory(i) : ItemResource.of(st);
        if (r == null) return false;
        return matchCache.computeIfAbsent(r, k -> parsed.matches(entry(k)));
    }

    private int matchCount() {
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

    /** Over each channel slot: the kept item's ghost, the memory and no-sort marks, and the search dimming. */
    private void slotOverlay(Slot slot, Position pos, GuiRender r) {
        if (!(slot instanceof VaultSlot vs)) return;
        int i = vs.channelSlot;
        double x = pos.x(), y = pos.y();
        ItemResource mem = menu.memory(i);
        if (mem != null && !slot.hasItem()) {
            r.renderItem(mem.toStack(1), x, y);
            r.rect(x, y, 16, 16, 0x90303030);
        }
        if (!matches(i)) r.rect(x, y, 16, 16, 0xD0101010);
        if (mem != null) {
            r.rect(x - 1, y - 1, 4, 1, 0xFFFFAA00);
            r.rect(x - 1, y - 1, 1, 4, 0xFFFFAA00);
        }
        if (menu.noSort(i)) {
            r.rect(x + 13, y - 1, 4, 1, 0xFF55DDFF);
            r.rect(x + 16, y - 1, 1, 4, 0xFF55DDFF);
        }
    }

    private void setTool(Tool t) {
        tool = tool == t ? Tool.NONE : t;
        show(tr(switch (tool) {
            case MEMORY -> "memory.on";
            case NO_SORT -> "no_sort.on";
            default -> "tool.off";
        }));
    }

    /** A labelled toggle: green bar along the bottom when on, grey with a red corner when off. */
    private GuiButton labelToggle(GuiElement<?> parent, String label, Supplier<Boolean> state, Runnable press, String key) {
        GuiButton b = TOOLKIT.createFlat3DButton(parent, () -> Component.literal(label))
                .setTooltip(() -> List.of(tr(key).append(": ").append(tr(state.get() ? "on" : "off")), tr(key + ".info").withStyle(ChatFormatting.GRAY)))
                .onPress(press)
                .setToggleMode(state);
        new GuiRectangle(b).fill(0xE040C040).setEnabled(state)
                .constrain(LEFT, relative(b.get(LEFT), 1)).constrain(RIGHT, relative(b.get(RIGHT), -1))
                .constrain(BOTTOM, relative(b.get(BOTTOM), -1)).constrain(HEIGHT, literal(2));
        new GuiRectangle(b).fill(0xFFD03030).setEnabled(() -> !state.get())
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1))
                .constrain(WIDTH, literal(3)).constrain(HEIGHT, literal(3));
        return b;
    }

    /** The crafting 3x3, right of the inventory. It is this screen's own: closing the screen gives it back. */
    private void buildCraft(GuiElement<?> root, ContainerScreenAccess<VaultMenu> access) {
        GuiRectangle panel = new GuiRectangle(root).rectangle(BG, EDGE);
        at(panel, root, d(CRAFT_X), () -> (double) lay.bottomY(), d(CRAFT_W), d(CRAFT_H));
        panel.setEnabled(() -> craft);
        panel.setTooltip(() -> List.of(tr("craft"), tr("craft.info").withStyle(ChatFormatting.GRAY), tr("craft.safe").withStyle(ChatFormatting.GREEN)));
        new Label(panel, () -> tr("craft"), () -> GOLD).constrain(LEFT, relative(panel.get(LEFT), 4)).constrain(TOP, relative(panel.get(TOP), 3))
                .constrain(WIDTH, literal(CRAFT_W - 8)).constrain(HEIGHT, literal(10));
        GuiSlots grid3 = new GuiSlots(panel, access, menu.craft, 3).setSlotTexture(slot -> BCGuiTextures.getThemed("slot"));
        grid3.constrain(LEFT, relative(panel.get(LEFT), 8)).constrain(TOP, relative(panel.get(TOP), 16));
        new Label(panel, () -> Component.literal("→"), () -> TEXT).constrain(LEFT, relative(panel.get(LEFT), 70)).constrain(TOP, relative(panel.get(TOP), 38))
                .constrain(WIDTH, literal(12)).constrain(HEIGHT, literal(10));
        GuiSlots out = GuiSlots.singleSlot(panel, access, menu.craftResult).setSlotTexture(slot -> BCGuiTextures.getThemed("slot"));
        out.constrain(LEFT, relative(panel.get(LEFT), 90)).constrain(TOP, relative(panel.get(TOP), 34));
        new Label(panel, () -> tr("craft.back"), () -> DIM).constrain(LEFT, relative(panel.get(LEFT), 4)).constrain(TOP, relative(panel.get(TOP), 76))
                .constrain(WIDTH, literal(CRAFT_W - 8)).constrain(HEIGHT, literal(10));
    }

    // ------------------------------------------------------------------ settings tab

    /**
     * The settings tab: over the grid zone and the channel box's room (at least 418 x 126; with the box hidden the room
     * comes back while the tab is open, {@link VaultLayout#panelArea}). Its rows' labels are sized to their text.
     */
    private void buildSettings(GuiElement<?> root) {
        GuiRectangle page = new GuiRectangle(root).rectangle(BG, EDGE);
        at(page, root, d(GRID_X), d(GRID_Y), () -> (double) lay.settings().w(), () -> (double) lay.topH());
        page.setEnabled(() -> settings);
        page.setOpaque(true);
        Font font = gui.font();
        int lw = 5 + 6 + Math.max(Math.max(font.width(tr("sides")), font.width(tr("name"))), font.width(tr("colours")));

        new Label(page, () -> tr(controls() ? "settings.title" : "settings.remote"), () -> controls() ? GOLD : 0xFFE05555)
                .constrain(LEFT, relative(page.get(LEFT), 5)).constrain(TOP, relative(page.get(TOP), 4))
                .constrain(RIGHT, relative(page.get(RIGHT), -5)).constrain(HEIGHT, literal(10));
        GuiElement<?> box = new GuiRectangle(page).setEnabled(() -> controls() && !whitelistView);
        WhitelistPanel wl = new WhitelistPanel(page);
        Constraints.bind(wl, page);
        wl.setEnabled(() -> controls() && whitelistView);
        GuiButton wlBack = TOOLKIT.createFlat3DButton(wl, () -> tr("whitelist.back"))
                .setTooltip(() -> List.of(tr("whitelist.back"), tr("whitelist.back.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    whitelistView = false;
                    show(tr("tab.settings.done"));
                });
        place(wlBack, wl, 5, 92, 56, 14);
        Constraints.bind(box, page);

        // Row 1: side I/O, six buttons.
        new Label(box, () -> tr("sides"), () -> TEXT).constrain(LEFT, relative(box.get(LEFT), 5)).constrain(TOP, relative(box.get(TOP), 21))
                .constrain(WIDTH, literal(lw - 5)).constrain(HEIGHT, literal(10));
        for (int i = 0; i < 6; i++) {
            Direction d = SIDE_ORDER[i];
            int idx = d.get3DDataValue();
            GuiButton b = TOOLKIT.createFlat3DButton(box, () -> Component.literal(sideLetter(d) + ": ").append(mode(view().sides()[idx], true)))
                    .setTooltip(() -> List.of(tr("side", sideName(d)), mode(view().sides()[idx], false).copy().withStyle(ChatFormatting.GOLD),
                            tr("side.info").withStyle(ChatFormatting.GRAY), tr("cycle").withStyle(ChatFormatting.DARK_GRAY)))
                    .onPress(() -> sendSide(idx, false), GuiButton.LEFT_CLICK)
                    .onPress(() -> sendSide(idx, true), GuiButton.RIGHT_CLICK);
            place(b, box, lw + i * 50, 18, 48, 14);
        }

        // Row 2: export, scope, take over, whitelist.
        GuiButton export = toggle(box, () -> view().export(), () -> {
            boolean to = !view().export();
            menu.sendPacketToServer(VaultMenu.PKT_EXPORT, b -> b.writeBoolean(to));
            show(tr(to ? "export.on" : "export.off"));
        }, "export");
        place(export, box, 5, 38, 16, 16);
        int exportW = font.width(tr("export.label")) + 2;
        new Label(box, () -> tr("export.label"), () -> TEXT).constrain(LEFT, relative(export.get(RIGHT), 3)).constrain(TOP, relative(box.get(TOP), 42))
                .constrain(WIDTH, literal(exportW)).constrain(HEIGHT, literal(10));
        int x2 = Math.max(lw, 5 + 16 + 3 + exportW + 8);
        GuiButton scope = TOOLKIT.createFlat3DButton(box, () -> tr("scope.button", VaultNetwork.scopeName(view().scopeEnum())))
                .setTooltip(() -> scopeTooltip())
                .onPress(() -> sendScope(false), GuiButton.LEFT_CLICK)
                .onPress(() -> sendScope(true), GuiButton.RIGHT_CLICK);
        scope.setDisabled(() -> !view().mayScope());
        place(scope, box, x2, 39, 110, 14);
        GuiButton wlOpen = TOOLKIT.createFlat3DButton(box, () -> tr("whitelist.button", menu.whitelist.size(), VaultLogic.WHITELIST_MAX))
                .setTooltip(() -> List.of(tr("whitelist"), tr("whitelist.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    whitelistView = true;
                    show(tr("whitelist.opened"));
                });
        place(wlOpen, box, x2 + 114, 39, 100, 14);
        GuiButton take = TOOLKIT.createFlat3DButton(box, () -> tr("take_over"))
                .setTooltip(() -> List.of(tr("take_over"), tr("take_over.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    menu.sendPacketToServer(VaultMenu.PKT_TAKE_OVER, b -> {});
                    show(tr("take_over.sent"));
                });
        take.setEnabled(() -> view().mayTakeOver());
        place(take, box, x2 + 218, 39, 80, 14);

        // Row 3: name.
        new Label(box, () -> tr("name"), () -> TEXT).constrain(LEFT, relative(box.get(LEFT), 5)).constrain(TOP, relative(box.get(TOP), 62))
                .constrain(WIDTH, literal(lw - 5)).constrain(HEIGHT, literal(10));
        GuiTextField.TextField field = TOOLKIT.createTextField(box);
        place(field.container(), box, lw, 59, 200, 14);
        field.field().setMaxLength(VaultMenu.NAME_MAX).setSuggestion(tr("name.hint"))
                .setTextState(TextState.create(() -> nameText, v -> nameText = v))
                .setEnterPressed(this::sendName);
        field.container().setTooltip(() -> List.of(tr("name.tip"), tr("name.info").withStyle(ChatFormatting.GRAY)));
        GuiButton set = TOOLKIT.createFlat3DButton(box, () -> tr("name.set"))
                .setTooltip(() -> List.of(tr("name.set"), tr("name.info").withStyle(ChatFormatting.GRAY)))
                .onPress(this::sendName);
        place(set, box, lw + 204, 59, 56, 14);

        // Row 4: the three colours.
        new Label(box, () -> tr("colours"), () -> TEXT).constrain(LEFT, relative(box.get(LEFT), 5)).constrain(TOP, relative(box.get(TOP), 82))
                .constrain(WIDTH, literal(lw - 5)).constrain(HEIGHT, literal(10));
        for (int i = 0; i < 3; i++) {
            int inlay = i;
            GuiButton b = TOOLKIT.createFlat3DButton(box, () -> Component.literal("   ").append(VaultNetwork.colourName(colour(inlay))))
                    .setTooltip(() -> List.of(tr("colour", inlay + 1, VaultNetwork.colourName(colour(inlay))), tr("colour.info").withStyle(ChatFormatting.GRAY),
                            tr("cycle").withStyle(ChatFormatting.DARK_GRAY)))
                    .onPress(() -> sendColour(inlay, false), GuiButton.LEFT_CLICK)
                    .onPress(() -> sendColour(inlay, true), GuiButton.RIGHT_CLICK);
            place(b, box, lw + i * 94, 79, 90, 14);
            new Swatch(b, () -> colour(inlay)).constrain(LEFT, relative(b.get(LEFT), 3)).constrain(TOP, relative(b.get(TOP), 3))
                    .constrain(WIDTH, literal(8)).constrain(HEIGHT, literal(8));
        }
        // Row 5: what a colour or scope change does (wraps if a language needs two lines).
        new Wrapped(box, () -> tr("settings.note"), () -> DIM).constrain(LEFT, relative(box.get(LEFT), 5)).constrain(TOP, relative(box.get(TOP), 98))
                .constrain(RIGHT, relative(box.get(RIGHT), -5)).constrain(BOTTOM, relative(box.get(BOTTOM), -1))
                .setTooltip(() -> List.of(tr("settings.note")));
        // Remote: where to change things.
        new Wrapped(page, () -> tr("settings.remote.info"), () -> DIM).setEnabled(() -> !controls())
                .constrain(LEFT, relative(page.get(LEFT), 5)).constrain(TOP, relative(page.get(TOP), 20))
                .constrain(RIGHT, relative(page.get(RIGHT), -5)).constrain(HEIGHT, literal(30));
    }

    private int colour(int inlay) {
        VaultMenu.View v = view();
        return inlay == 0 ? v.c1() : inlay == 1 ? v.c2() : v.c3();
    }

    private List<Component> scopeTooltip() {
        List<Component> l = new ArrayList<>();
        l.add(tr("scope", VaultNetwork.scopeName(view().scopeEnum())));
        l.add(tr("scope." + view().scopeEnum().id() + ".info").withStyle(ChatFormatting.GRAY));
        l.add(tr(view().mayScope() ? "scope.info" : "scope.owner_only", view().vaultOwnerName()).withStyle(ChatFormatting.DARK_GRAY));
        return l;
    }

    private static String sideLetter(Direction d) {
        return d.getName().substring(0, 1).toUpperCase(java.util.Locale.ROOT);
    }

    private static Component sideName(Direction d) {
        return Component.translatable("vault.draconicascension.side." + d.getName());
    }

    private static Component mode(int m, boolean shortName) {
        return Component.translatable("vault.draconicascension.mode." + VaultLogic.MODE_NAMES[VaultLogic.mode(m)] + (shortName ? ".short" : ""));
    }

    private void sendSide(int idx, boolean back) {
        int to = VaultLogic.nextMode(view().sides()[idx], back);
        menu.sendPacketToServer(VaultMenu.PKT_SIDE, b -> b.writeByte(idx).writeByte(to));
        show(tr("side.set", sideName(Direction.from3DDataValue(idx)), mode(to, false)));
    }

    private void sendScope(boolean back) {
        if (!view().mayScope()) {
            show(tr("scope.owner_only", view().vaultOwnerName()));
            return;
        }
        int to = Math.floorMod(view().scope() + (back ? -1 : 1), VaultKey.Scope.values().length);
        menu.sendPacketToServer(VaultMenu.PKT_SCOPE, b -> b.writeByte(to));
        show(tr("scope.sent", VaultNetwork.scopeName(VaultKey.Scope.of(to))));
    }

    private void sendName() {
        String n = nameText.trim();
        menu.sendPacketToServer(VaultMenu.PKT_NAME, b -> b.writeUtf(n, VaultMenu.NAME_MAX * 4));
        show(tr(n.isEmpty() ? "name.clearing" : "name.sent", n));
    }

    private void sendColour(int inlay, boolean back) {
        int to = Math.floorMod(colour(inlay) + (back ? -1 : 1), VaultKey.COLOURS);
        menu.sendPacketToServer(VaultMenu.PKT_COLOUR, b -> b.writeByte(inlay).writeByte(to));
        show(tr("colour.sent", inlay + 1, VaultNetwork.colourName(to)));
    }

    private GuiButton toggle(GuiElement<?> parent, Supplier<Boolean> state, Runnable press, String key) {
        GuiButton b = TOOLKIT.createFlat3DButton(parent, null)
                .setTooltip(() -> List.of(tr(key).append(": ").append(tr(state.get() ? "on" : "off")), tr(key + ".info").withStyle(ChatFormatting.GRAY)))
                .onPress(press)
                .setToggleMode(state);
        new GuiRectangle(b).fill(0xB040C040).setEnabled(state)
                .constrain(LEFT, relative(b.get(LEFT), 1)).constrain(TOP, relative(b.get(TOP), 1))
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1));
        new GuiRectangle(b).fill(0xFFD03030).setEnabled(() -> !state.get())
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1))
                .constrain(WIDTH, literal(3)).constrain(HEIGHT, literal(3));
        return b;
    }

    // ------------------------------------------------------------------ panels

    private abstract static class Panel extends GuiElement<Panel> implements BackgroundRender {
        Panel(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        static String fit(Font font, String s, int w) {
            if (font.width(s) <= w) return s;
            while (s.length() > 1 && font.width(s + "...") > w) s = s.substring(0, s.length() - 1);
            return s + "...";
        }
    }

    /** One line of text. */
    private static class Label extends Panel {
        private final Supplier<Component> text;
        private final Supplier<Integer> colour;

        Label(@NotNull GuiParent<?> parent, Supplier<Component> text, Supplier<Integer> colour) {
            super(parent);
            this.text = text;
            this.colour = colour;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            r.drawString(fit(r.font(), text.get().getString(), (int) xSize()), xMin(), yMin() + 1, colour.get(), false);
        }
    }

    /** Text that wraps to the element's width; lines that don't fit its height are left out (the tooltip has it all). */
    private static class Wrapped extends Panel {
        private final Supplier<Component> text;
        private final Supplier<Integer> colour;

        Wrapped(@NotNull GuiParent<?> parent, Supplier<Component> text, Supplier<Integer> colour) {
            super(parent);
            this.text = text;
            this.colour = colour;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double y = yMin() + 1;
            for (var line : r.font().split(text.get(), (int) xSize())) {
                if (y + 8 > yMax() + 1) break;
                r.drawString(line, xMin(), y, colour.get(), false);
                y += 10;
            }
        }
    }

    /** A colour square on a colour button: the inlay's own lit colour, as on the block. */
    private static class Swatch extends Panel {
        private final Supplier<Integer> colour;

        Swatch(@NotNull GuiParent<?> parent, Supplier<Integer> colour) {
            super(parent);
            this.colour = colour;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            r.borderRect(xMin(), yMin(), xSize(), ySize(), 1, VaultLogic.inlayColour(DyeColor.byId(colour.get()).getTextureDiffuseColor(), 1), 0xFF000000);
        }
    }

    /** Invisible, over the grid: the mouse wheel scrolls the rows. */
    private class GridWheel extends GuiElement<GridWheel> {
        GridWheel(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (!isMouseOver() || scrollY == 0) return false;
            menu.scroll = Math.max(0, Math.min(grid.maxScroll(), menu.scroll - (int) Math.signum(scrollY)));
            return true;
        }

        @Override
        public boolean blockMouseOver(GuiElement<?> target, double mouseX, double mouseY) {
            return false;
        }

        /** With a slot tool on, a click on a slot toggles its setting and moves nothing. */
        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (tool == Tool.NONE || !isMouseOver()) return false;
            int col = (int) Math.floor((mouseX - xMin()) / 18), row = (int) Math.floor((mouseY - yMin()) / 18);
            int slot = grid.slotAt(menu.scroll, col, row, menu.slotCount);
            if (slot < 0) {
                show(tr("tool.no_slot"));
                return true;
            }
            menu.sendPacketToServer(tool == Tool.MEMORY ? VaultMenu.PKT_MEMORY : VaultMenu.PKT_NO_SORT, b -> b.writeVarInt(slot));
            show(tr(tool == Tool.MEMORY ? "memory.sent" : "no_sort.sent", slot + 1));
            return true;
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            return tool != Tool.NONE && isMouseOver();
        }
    }

    /** The vault's insert whitelist: 18 boxes. Hold an item and click a box to add it; click with an empty hand to remove. */
    private class WhitelistPanel extends Panel {
        private double mx, my;

        WhitelistPanel(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                int i = cell(mx, my);
                List<Component> l = new ArrayList<>();
                if (i >= 0 && i < menu.whitelist.size()) {
                    l.add(menu.whitelist.get(i).toStack(1).getHoverName());
                    l.add(tr("whitelist.remove").withStyle(ChatFormatting.GRAY));
                } else {
                    l.add(tr("whitelist"));
                    l.add(tr("whitelist.info").withStyle(ChatFormatting.GRAY));
                    l.add(tr("whitelist.add").withStyle(ChatFormatting.DARK_GRAY));
                }
                return l;
            });
        }

        private int cell(double x, double y) {
            int col = (int) Math.floor((x - xMin() - 5) / 20), row = (int) Math.floor((y - yMin() - 30) / 20);
            if (col < 0 || col >= 9 || row < 0 || row >= 2) return -1;
            double cx = x - xMin() - 5 - col * 20, cy = y - yMin() - 30 - row * 20;
            return cx < 18 && cy < 18 ? row * 9 + col : -1;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            double x = xMin(), y = yMin();
            r.drawString(tr("whitelist.title", menu.whitelist.size(), VaultLogic.WHITELIST_MAX).getString(), x + 5, y + 18, TEXT, false);
            int hover = isMouseOver() ? cell(mouseX, mouseY) : -1;
            for (int i = 0; i < VaultLogic.WHITELIST_MAX; i++) {
                double cx = x + 5 + (i % 9) * 20, cy = y + 30 + (i / 9) * 20;
                r.borderRect(cx, cy, 18, 18, 1, i == hover ? 0xFF3A3A3A : 0xFF262626, i < menu.whitelist.size() ? GOLD : EDGE);
                if (i < menu.whitelist.size()) r.renderItem(menu.whitelist.get(i).toStack(1), cx + 1, cy + 1);
            }
            String line = tr(menu.whitelist.isEmpty() ? "whitelist.empty" : "whitelist.active").getString();
            r.drawString(fit(r.font(), line, (int) xSize() - 10), x + 5, y + 74, DIM, false);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!isMouseOver()) return false;
            int i = cell(mouseX, mouseY);
            if (i < 0) return false;
            ItemStack carried = menu.getCarried();
            if (!carried.isEmpty()) {
                int at = Math.min(i, menu.whitelist.size());
                menu.sendPacketToServer(VaultMenu.PKT_WHITELIST, b -> b.writeByte(at).writeBoolean(true));
                show(tr("whitelist.adding", carried.getHoverName()));
            } else if (i < menu.whitelist.size()) {
                menu.sendPacketToServer(VaultMenu.PKT_WHITELIST, b -> b.writeByte(i).writeBoolean(false));
                show(tr("whitelist.removing", menu.whitelist.get(i).toStack(1).getHoverName()));
            } else show(tr("whitelist.hold"));
            return true;
        }
    }

    /** One line of the channel box: text, colour, pixels of space above it. */
    private record InfoLine(Component text, int colour, int gap) {}

    /**
     * The channel box's lines: name, scope and owner, colours; this vault's own tier (at the vault); the channel's size
     * (its highest tier ever placed, which can be above this vault's) apart from the fill; items. Drawn by {@link InfoBox}
     * and, while the box is hidden, listed in the "i" button's tooltip.
     */
    private List<InfoLine> infoLines() {
        VaultMenu.View v = view();
        VaultKey.Scope scope = v.scopeEnum();
        List<InfoLine> lines = new ArrayList<>();
        lines.add(new InfoLine(v.name().isEmpty() ? tr("unnamed") : Component.literal(v.name()), GOLD, 0));
        Component owner = scope == VaultKey.Scope.PUBLIC ? VaultNetwork.scopeName(scope)
                : VaultNetwork.scopeName(scope).append(v.keyOwner().isEmpty() ? "" : ": " + v.keyOwner());
        lines.add(new InfoLine(owner, AQUA, 0));
        lines.add(new InfoLine(Component.empty().append(VaultNetwork.colourName(v.c1())).append(" / ").append(VaultNetwork.colourName(v.c2()))
                .append(" / ").append(VaultNetwork.colourName(v.c3())), TEXT, 0));
        int own = ownTier();
        if (own >= 0) lines.add(new InfoLine(tr("info.vault", RiftVaults.tierName(own)), TEXT, 3));
        lines.add(new InfoLine(tr("info.size", RiftVaults.tierName(v.tier())), TEXT, own >= 0 ? 0 : 3));
        lines.add(new InfoLine(tr("info.size2", v.slots(), menu.multiplier), DIM, 0));
        lines.add(new InfoLine(tr("info.slots", v.used(), v.slots(), VaultLogic.fillText(v.used(), v.slots())), TEXT, 3));
        lines.add(new InfoLine(tr("info.items", VaultLogic.num(v.items())), TEXT, 0));
        if (v.ownerLeft()) lines.add(new InfoLine(tr("info.owner_left"), 0xFFE05555, 3));
        else if (!menu.atBlock) lines.add(new InfoLine(tr("info.remote"), DIM, 3));
        return lines;
    }

    /** This vault's own tier when the screen was opened at it, else -1. */
    private int ownTier() {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (!menu.atBlock || menu.pos == null || level == null) return -1;
        return level.getBlockEntity(menu.pos) instanceof dev.restjack.draconicascension.vault.VaultTile t ? t.tier() : -1;
    }

    /** The "i" button: on/off and what it does; while the box is hidden, the box's own lines below, in their colours. */
    private List<Component> infoButtonTooltip() {
        List<Component> l = new ArrayList<>();
        l.add(tr("info_panel").append(": ").append(tr(info ? "on" : "off")));
        l.add(tr(info ? "info_panel.info" : "info_panel.hidden").withStyle(ChatFormatting.GRAY));
        if (!info) for (InfoLine line : infoLines()) l.add(line.text().copy().withColor(line.colour() & 0xFFFFFF));
        return l;
    }

    /** The channel box ({@link #infoLines}). Every line wraps. */
    private class InfoBox extends Panel {
        InfoBox(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> List.of(tr("info"), tr("info.size.info").withStyle(ChatFormatting.GRAY), tr("info.size.info2").withStyle(ChatFormatting.GRAY), tr("info.safe").withStyle(ChatFormatting.GREEN),
                    tr("info.more").withStyle(ChatFormatting.GRAY)));
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize();
            r.borderRect(x, y, w, ySize(), 1, BG, EDGE);
            Font font = r.font();
            int tw = (int) w - 6;
            double ly = y + 3;
            for (InfoLine l : infoLines()) {
                ly += l.gap();
                for (var seq : font.split(l.text(), tw)) {
                    if (ly + 8 > yMax() - 1) return;
                    r.drawString(seq, x + 3, ly, l.colour(), false);
                    ly += 10;
                }
            }
        }
    }

    /** A click's message for 2.5 s, then the server's last message for 4 s, else a hint. Hover shows the whole line. */
    private class StatusLine extends Panel {
        StatusLine(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> List.of(tr("status"), current().copy().withStyle(ChatFormatting.WHITE), tr("status.info").withStyle(ChatFormatting.GRAY),
                    tr("hint.marks").withStyle(ChatFormatting.DARK_GRAY)));
        }

        private boolean live;

        private Component current() {
            long now = System.currentTimeMillis();
            live = true;
            if (menu.message != null && now - menu.messageAt < 4000 && (flash == null || menu.messageAt > flashUntil - 2500)) return menu.message;
            if (flash != null && now < flashUntil) return flash.get();
            if (!settings && !parsed.isEmpty()) return tr("search.matches", matchCount(), query.trim());
            if (!settings && tool != Tool.NONE) return tr(tool == Tool.MEMORY ? "memory.hint" : "no_sort.hint");
            live = false;
            return tr(settings ? "hint.settings" : "hint");
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize(), h = ySize();
            r.borderRect(x, y, w, h, 1, BG, EDGE);
            Component c = current();
            r.drawString(fit(r.font(), c.getString(), (int) w - 6), x + 3, y + 2, live ? TEXT : DIM, false);
        }
    }

    public static class Screen extends ModularGuiContainer<VaultMenu> {
        public Screen(VaultMenu menu, Inventory inv, Component title) {
            super(menu, inv, new VaultScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}

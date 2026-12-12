package dev.restjack.draconicascension.laserdrill.client;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.laserdrill.LaserDrillItem;
import dev.restjack.draconicascension.laserdrill.LaserFilter;
import dev.restjack.draconicascension.laserdrill.LaserFilterMenu;
import dev.restjack.draconicascension.laserdrill.LaserFilters;
import dev.restjack.draconicascension.laserdrill.LaserModules;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import dev.restjack.draconicascension.ui.FilterEditor;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatSlots;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.UiFont;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.dynamic;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.HEIGHT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.LEFT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.TOP;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.WIDTH;

/**
 * The Laser Drill's filter screen (#375 part 4), flat look (style guide 1b), 220 x 236. Title only; 27 ghost boxes in
 * three rows of 9 (the ones the drill's tier lacks greyed with a lock): click a box with an item to name it (nothing is
 * used up), click an empty-handed box to pick it, Shift + click for its next action, right-click to empty it; JEI items
 * drag onto the boxes ({@code compat.DAJeiLaserFilter}). Under the boxes: the picked box's Keep / Void / Chest pill and
 * its Item / Tag button, the "Other drops" pill (#392: laid out from the font's widths, {@link LaserFilterLayout}), the Filter switch, Preset and Clear. Then the soft status box and
 * the player inventory. Side column: Settings (theme) and Info. Every change goes to the server
 * ({@link LaserFilterMenu#edit}); the drill item comes back with what it kept, and the screen draws from it.
 */
public class LaserFilterScreen extends ContainerGuiProvider<LaserFilterMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.laser_filter");
    static final int W = 220, H = 236, BOX_X = (W - LaserFilter.COLUMNS * LaserFilter.BOX) / 2, BOX_Y = 18;
    /** Rows under the boxes: the picked box, other drops, the switch and buttons; then the status box. */
    static final int ROW_A = 76, ROW_B = 92, ROW_C = 108, STATUS_Y = 126, STATUS_H = 14;
    /** The picked box's pill width ({@link LaserFilterLayout#PICKED_PILL_W}). */
    static final int PILL_W = LaserFilterLayout.PICKED_PILL_W;
    /** Action letters' colours on a box (each also has its letter, never colour alone): Keep green, Void red, Chest amber. */
    private static final int[] ACTION_COLOUR = {0xFF55DD55, 0xFFFF6060, 0xFFFFB040};

    private LaserFilterMenu menu;
    private int picked;
    private Supplier<Component> flash;
    private long flashUntil;
    private BoxGrid grid;

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return FlatWindow.root(gui); // #241: the flat window (style guide 1b)
    }

    private static MutableComponent tr(String k, Object... args) {
        return TOOLKIT.translate(k, args);
    }

    private void show(Component c) {
        flash = () -> c;
        flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS;
    }

    // ------------------------------------------------------------------ the drill

    private ItemStack drill() {
        return menu.drill();
    }

    private int tier() {
        return drill().getItem() instanceof LaserDrillItem d ? d.tier : 0;
    }

    private int slots() {
        return LaserFilter.slots(tier());
    }

    private LaserFilter.Filter filter() {
        return LaserFilters.filter(drill());
    }

    private boolean fitted() {
        return LaserModules.fitted(drill()).filter();
    }

    private static Component actionName(int a) {
        return tr("action." + LaserFilter.ACTION_NAMES[a]);
    }

    // ------------------------------------------------------------------ build

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<LaserFilterMenu> screenAccess) {
        gui.initStandardGui(W, H);
        menu = screenAccess.getMenu();
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        // #86: title only; Settings and Info in the side column
        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        grid = new BoxGrid(root);
        place(grid, root, BOX_X, BOX_Y, LaserFilter.COLUMNS * LaserFilter.BOX, 3 * LaserFilter.BOX);

        // the picked box: its action and Item / Tag
        List<Supplier<Component>> actions = new ArrayList<>();
        for (int a = 0; a < LaserFilter.ACTIONS; a++) {
            int k = a;
            actions.add(() -> actionName(k));
        }
        place(new SegmentStrip(root, actions, () -> pickedRule() == null ? -1 : pickedRule().action(), this::setAction, this::actionTip)
                .usable(k -> pickedRule() != null), root, BOX_X, ROW_A, PILL_W, 13);
        place(FlatButton.create(root, this::kindLabel).onPress(() -> stepTag(1), 0).onPress(() -> stepTag(-1), 1).setTooltip(this::kindTip),
                root, BOX_X + PILL_W + 4, ROW_A, LaserFilter.COLUMNS * LaserFilter.BOX - PILL_W - 4, 13);

        // other drops (#392): laid out from the font's widths, the pill at the right end, the label in the room left of it
        GuiText otherLabel = place(new GuiText(root, () -> tr("other")).setTextColour(Palette.BG::text).setShadow(false)
                .setAlignment(Align.LEFT).setTrim(true).setTooltip(this::otherTip), root, BOX_X, ROW_B + 2, 0, 9);
        otherLabel.constrain(WIDTH, dynamic(() -> (double) otherRow(actions)[2]));
        SegmentStrip otherPill = place(new SegmentStrip(root, actions, () -> filter().other(), this::setOther, k -> otherTip()), root,
                BOX_X, ROW_B, 0, 13);
        otherPill.constrain(LEFT, dynamic(() -> root.xMin() + BOX_X + otherRow(actions)[0]))
                .constrain(WIDTH, dynamic(() -> (double) otherRow(actions)[1]));

        // the Filter switch, Preset, Clear
        SidePanel.flatToggleRow(root, BOX_X, ROW_C - 2, () -> filter().on(), this::toggleOn, tr("on.row"),
                () -> List.of(tr("on"), StatusBox.word(tr(filter().on() ? "value.on" : "value.off"), StatusState.on(filter().on())),
                        tr("on.info").withStyle(ChatFormatting.GRAY)));
        int bw = LaserFilterLayout.BUTTON_W, bx = BOX_X + LaserFilterLayout.BUTTONS_X; // #392: room for the switch's name
        place(FlatButton.create(root, () -> tr("preset")).onPress(this::preset).setTooltip(this::presetTip), root, bx, ROW_C, bw, 13);
        place(FlatButton.create(root, () -> tr("clear")).onPress(this::clearAll)
                .setTooltip(() -> List.of(tr("clear"), tr("clear.info").withStyle(ChatFormatting.GRAY))), root, bx + bw + LaserFilterLayout.BUTTON_GAP, ROW_C, bw, 13);

        GuiElement<?> status = SoftStatus.create(root, this::statusTop, null);
        status.setTooltip(() -> List.of(statusTop(), tr("status.info").withStyle(ChatFormatting.GRAY)));
        place(status, root, 5, STATUS_Y, W - 10, STATUS_H);

        // the player inventory (style rule 3), flat slots
        FlatSlots flatSlots = FlatSlots.under(root);
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(flatSlots::add);
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_CENTER, 0, -7);
        TOOLKIT.playerInvTitle(playInv.container());

        // last: the Settings and Info windows lie over everything
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 170, SidePanel.TITLE + 13 + SidePanel.ROW + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, 160, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        info.stats(this::infoStats).guide("laser_filter").info(TOOLKIT, root, 220, 0, this::infoLines, () -> Palette.BG.text(), this::show);
    }

    /** #392: the "Other drops" row with the current font's widths ({@link LaserFilterLayout#otherRow}). */
    private int[] otherRow(List<Supplier<Component>> actions) {
        Font f = UiFont.current();
        return LaserFilterLayout.otherRow(f.width(tr("other")), SegmentStrip.width(f, actions));
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> root, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(root.get(LEFT), x)).constrain(TOP, relative(root.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    // ------------------------------------------------------------------ edits

    private LaserFilter.Rule pickedRule() {
        return picked >= 0 && picked < slots() ? filter().rule(picked) : null;
    }

    /** A box clicked: with an item, it names the item; empty-handed it picks the box; Shift: next action; right: empty it. */
    void boxClick(int slot, int button) {
        if (slot >= slots()) {
            show(tr("box.locked", slots()));
            return;
        }
        LaserFilter.Rule r = filter().rule(slot);
        if (button == 1) {
            if (r == null) show(tr("box.empty_already"));
            else {
                menu.edit(LaserFilters.E_CLEAR, slot, 0, "");
                show(tr("box.cleared", LaserFilters.name(r)));
            }
            return;
        }
        picked = slot;
        ItemStack carried = menu.getCarried();
        if (!carried.isEmpty()) {
            setItem(slot, carried);
            return;
        }
        if (r == null) {
            show(tr("box.picked_empty"));
            return;
        }
        if (Minecraft.getInstance().hasShiftDown()) setAction(LaserFilter.nextAction(r.action(), 1));
        else show(tr("box.picked", LaserFilters.name(r), actionName(r.action())));
    }

    /** Names {@code stack}'s item in box {@code slot} (a click with it, or a JEI drop). */
    void setItem(int slot, ItemStack stack) {
        if (stack.isEmpty() || slot < 0 || slot >= slots()) return;
        picked = slot;
        menu.edit(LaserFilters.E_SET, slot, 0, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        show(tr("box.set", stack.getHoverName()));
    }

    private void setAction(int a) {
        LaserFilter.Rule r = pickedRule();
        if (r == null) {
            show(tr("box.pick_first"));
            return;
        }
        menu.edit(LaserFilters.E_ACTION, picked, a, "");
        show(tr("box.action", LaserFilters.name(r), actionName(a)));
    }

    private void stepTag(int dir) {
        LaserFilter.Rule r = pickedRule();
        if (r == null) {
            show(tr("box.pick_first"));
            return;
        }
        List<String> tags = LaserFilters.tags(LaserFilters.item(r));
        if (tags.isEmpty()) {
            show(tr("kind.no_tags"));
            return;
        }
        String next = LaserFilter.nextTag(r.tag(), tags, dir);
        menu.edit(LaserFilters.E_TAG, picked, dir, "");
        show(next.isEmpty() ? tr("kind.item_now", new ItemStack(LaserFilters.item(r)).getHoverName()) : tr("kind.tag_now", next));
    }

    private void setOther(int a) {
        menu.edit(LaserFilters.E_OTHER, 0, a, "");
        show(tr("other.set", actionName(a)));
    }

    private void toggleOn() {
        boolean on = !filter().on();
        menu.edit(LaserFilters.E_ON, 0, on ? 1 : 0, "");
        show(tr("on").append(": ").append(StatusBox.word(tr(on ? "value.on" : "value.off"), StatusState.on(on))));
    }

    private void preset() {
        LaserFilter.Filter now = filter(), next = LaserFilter.preset(now, slots());
        int added = next.rules().size() - now.rules().size();
        if (added == 0) {
            show(tr(LaserFilter.firstFree(now, slots()) < 0 ? "preset.full" : "preset.there"));
            return;
        }
        menu.edit(LaserFilters.E_PRESET, 0, 0, "");
        show(tr("preset.added", added));
    }

    private void clearAll() {
        if (filter().rules().isEmpty()) {
            show(tr("clear.nothing"));
            return;
        }
        menu.edit(LaserFilters.E_CLEAR_ALL, 0, 0, "");
        show(tr("clear.done"));
    }

    // ------------------------------------------------------------------ JEI (compat.DAJeiLaserFilter)

    /** The boxes JEI may drop an item on: the tier's boxes, screen pixels. */
    public List<LaserFilter.Box> ghostTargets() {
        return grid == null ? List.of() : LaserFilter.boxes(tier(), grid.xMin(), grid.yMin());
    }

    /** JEI dropped {@code stack} on box {@code slot}. */
    public void ghostDrop(int slot, ItemStack stack) {
        setItem(slot, stack);
    }

    /** JEI's shift-click: {@code stack} into the first empty box; false when all are full. */
    public boolean ghostQuickMove(ItemStack stack) {
        int free = LaserFilter.firstFree(filter(), slots());
        if (free < 0 || stack.isEmpty()) return false;
        setItem(free, stack);
        return true;
    }

    // ------------------------------------------------------------------ text

    private Component kindLabel() {
        LaserFilter.Rule r = pickedRule();
        return tr(r != null && r.isTag() ? "kind.tag" : "kind.item");
    }

    private List<Component> kindTip() {
        List<Component> tip = new ArrayList<>();
        LaserFilter.Rule r = pickedRule();
        tip.add(tr("kind"));
        if (r != null) tip.add(Component.literal(r.entry()).withColor((r.isTag() ? FilterEditor.TAG_COLOUR : 0xFFFFFFFF) & 0xFFFFFF));
        tip.add(tr("kind.info").withStyle(ChatFormatting.GRAY));
        if (r == null) tip.add(tr("box.pick_first").withStyle(ChatFormatting.GOLD));
        else tip.addAll(ScreenKit.hints(KeyHints.of().click("screen.draconicascension.laser_filter.hint.next_tag")
                .rightClick("screen.draconicascension.laser_filter.hint.prev_tag")));
        return tip;
    }

    private List<Component> actionTip(int a) {
        List<Component> tip = new ArrayList<>();
        tip.add(actionName(a));
        tip.add(tr("action." + LaserFilter.ACTION_NAMES[a] + ".info").withStyle(ChatFormatting.GRAY));
        if (pickedRule() == null) tip.add(tr("box.pick_first").withStyle(ChatFormatting.GOLD));
        return tip;
    }

    private List<Component> otherTip() {
        return List.of(tr("other"), actionName(filter().other()).copy().withStyle(ChatFormatting.LIGHT_PURPLE), tr("other.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> presetTip() {
        return List.of(tr("preset"), tr("preset.info").withStyle(ChatFormatting.GRAY));
    }

    /** One box's tooltip: what it names and does, or empty / locked, and the clicks. */
    List<Component> boxTip(int slot) {
        List<Component> tip = new ArrayList<>();
        if (slot >= slots()) {
            tip.add(tr("box.locked.title"));
            tip.add(tr("box.locked", slots()).withStyle(ChatFormatting.GRAY));
            return tip;
        }
        LaserFilter.Rule r = filter().rule(slot);
        if (r == null) {
            tip.add(tr("box.empty"));
            tip.add(tr("box.empty.info").withStyle(ChatFormatting.GRAY));
            tip.addAll(ScreenKit.hints(KeyHints.of().click("screen.draconicascension.laser_filter.hint.set")));
            return tip;
        }
        tip.add(LaserFilters.name(r));
        tip.add(tr("box.does", actionName(r.action())).withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.addAll(ScreenKit.hints(KeyHints.of().click("screen.draconicascension.laser_filter.hint.pick")
                .rightClick("screen.draconicascension.laser_filter.hint.clear")
                .shiftClick("screen.draconicascension.laser_filter.hint.next_action")));
        return tip;
    }

    /** The status line: a click's message for 2 s, else the filter's state with its icon (#101, #102). */
    Component statusTop() {
        if (flash != null && ScreenClock.millis() < flashUntil) return flash.get();
        if (!fitted()) return StatusBox.paint(tr("state.no_module"), StatusState.STOPPED);
        LaserFilter.Filter f = filter();
        if (!f.on()) return StatusBox.paint(tr("state.off"), StatusState.WAITING);
        return StatusBox.paint(tr("state.on", f.count(slots()), slots(), actionName(f.other())), StatusState.WORKING);
    }

    /** Info window's text: what the filter does and the order the drops go. */
    List<Component> infoLines() {
        return List.of(tr("info.what"), tr("info.actions"), tr("info.order"), tr("info.open"));
    }

    /** Info window's numbers. */
    List<StatRows.Row> infoStats() {
        LaserFilter.Filter f = filter();
        return List.of(
                StatRows.row(tr("info.boxes"), Component.literal(f.count(slots()) + " / " + slots())),
                StatRows.row(tr("info.other"), actionName(f.other())));
    }

    // ------------------------------------------------------------------ the boxes

    /** The 27 ghost boxes: drawn from the drill's filter, a click goes to {@link #boxClick}. */
    private final class BoxGrid extends GuiElement<BoxGrid> implements BackgroundRender {
        private double mx = -1, my = -1;

        BoxGrid(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                int at = isMouseOver() ? LaserFilter.boxAt(xMin(), yMin(), mx, my) : -1;
                return at < 0 ? List.of() : boxTip(at);
            });
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            int slots = slots();
            LaserFilter.Filter f = filter();
            int hover = isMouseOver() ? LaserFilter.boxAt(xMin(), yMin(), mouseX, mouseY) : -1;
            for (LaserFilter.Box b : LaserFilter.allBoxes(xMin(), yMin())) {
                double x = b.x(), y = b.y();
                if (b.slot() >= slots) {
                    FlatButton.rounded(r, x, y, 18, 18, FlatButton.cardFill(), FlatButton.edge());
                    r.texRect(FlatButton.hdSprite("lock"), x + 4, y + 4, 10, 10, 0xA0FFFFFF);
                    continue;
                }
                FlatButton.slot(r, x, y);
                LaserFilter.Rule rule = f.rule(b.slot());
                if (rule != null) {
                    r.renderItem(new ItemStack(LaserFilters.item(rule)), x + 1, y + 1);
                    r.pose().pushPose();
                    r.pose().translate(0, 0, 200); // over the item, as item counts are
                    if (rule.isTag()) r.drawString("#", x + 1, y + 1, FilterEditor.TAG_COLOUR, true);
                    String letter = tr("action." + LaserFilter.ACTION_NAMES[rule.action()] + ".short").getString();
                    r.drawString(letter, x + 17 - r.font().width(letter), y + 9, ACTION_COLOUR[rule.action()], true);
                    r.pose().popPose();
                }
                if (b.slot() == hover) r.rect(x + 1, y + 1, 16, 16, ListColours.hover());
                if (b.slot() == picked) r.borderRect(x, y, 18, 18, 1, 0, FlatButton.ON);
            }
            if (!fitted()) r.rect(xMin(), yMin(), xSize(), ySize(), BCConfig.darkMode ? 0x8022242C : 0x80D3D6E2);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!isMouseOver() || button > 1) return false;
            int at = LaserFilter.boxAt(xMin(), yMin(), mouseX, mouseY);
            if (at < 0) return false;
            UiSounds.Client.click();
            boxClick(at, button);
            return true;
        }
    }

    public static class Screen extends DaContainerScreen<LaserFilterMenu> {
        private final LaserFilterScreen view;

        public Screen(LaserFilterMenu menu, Inventory inv, Component title) {
            this(menu, inv, title, new LaserFilterScreen());
        }

        private Screen(LaserFilterMenu menu, Inventory inv, Component title, LaserFilterScreen view) {
            super(menu, inv, view);
            this.view = view;
            getModularGui().setGuiTitle(title);
        }

        /** The screen's layout, for JEI's drag targets. */
        public LaserFilterScreen view() {
            return view;
        }
    }
}

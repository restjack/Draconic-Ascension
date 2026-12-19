package dev.restjack.draconicascension.disenchanter.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import dev.restjack.draconicascension.MachineSides;
import dev.restjack.draconicascension.disenchanter.DisenchantLogic;
import dev.restjack.draconicascension.disenchanter.DisenchanterConfig;
import dev.restjack.draconicascension.disenchanter.DisenchanterMenu;
import dev.restjack.draconicascension.disenchanter.DisenchanterTile;
import dev.restjack.draconicascension.enchanter.EnchanterRules;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.ui.ControlPanel;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import dev.restjack.draconicascension.ui.DropPicker;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatSlots;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SidesNet;
import dev.restjack.draconicascension.ui.SidesPicker;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SidesPopup;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.TierColours;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.XpPanel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;
import static dev.restjack.draconicascension.disenchanter.DisenchantLogic.State;

/**
 * Disenchanter screen (#499), 236 x 212 in the flat look, built like the Repair Station's: the energy bar on the left;
 * the item slot and the item output, the plain book slot under them; on the right the target picker (a
 * {@link DropPicker}: All, then each enchantment on the item, grey with the reason when the server keeps it on), the
 * six book outputs, Pull, and a card with what the pull takes and costs. The side column: Sides (the shared 3D
 * picker), the shared Control (redstone modes), Auto, Settings, Info. A soft status box under it all (the state, or the
 * reply to a Pull); the player inventory.
 * <p>
 * #499 step 2: a mode pill ({@link SegmentStrip}) under the card: Pull / Split level / Drop level, a mode the server
 * turned off greyed with the reason. The button and the card follow the mode (Drop: "XP back" instead of books), the
 * picker greys a level I enchantment in Split level ("level I"), and an enchanted book in the item slot shows its
 * stored enchantments (the book splitter). The window grew 8 px for the pill.
 * <p>
 * #499 step 3: Settings holds the block's own filter (Skip curses; Keep the picked one, and the kept list with Clear)
 * and Feed Enchanter. The picker greys a kept enchantment ("kept") but still lets it be picked, so it can be taken off
 * the list. With the liquid XP cost the card shows the cost in XP points and the tooltips the XP it can reach.
 */
public class DisenchanterScreen extends ContainerGuiProvider<DisenchanterMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.disenchanter");
    private static final int W = 236, H = 220;
    private static final int IN_X = 25, OUT_X = 47, SLOTS_Y = 22, BOOKS_Y = 56;
    private static final int CARD_X = 70, PICK_Y = 18, BOOK_OUT_Y = 38, PULL_Y = 60, MODE_Y = 89, STATUS_Y = 107;
    private static final String ALL_ID = "all";
    /** Settings (#499 step 3): the window's width, the Filter heading, the kept list and the Enchanter heading. */
    private static final int SET_W = 170, FILTER_Y = 13 + SidePanel.ROW + 4, KEPT_Y = FILTER_Y + 13 + 2 * SidePanel.ROW, FEED_Y = KEPT_Y + 22;
    /** Settings (#504): the XP tank heading, with the shared XP panel (Take / Store by hand) under it. */
    private static final int XP_Y = FEED_Y + 13 + SidePanel.ROW + 4;
    private static final long REPLY_MS = 3000;

    private DisenchanterTile tile;
    private ControlPanel control;
    private final DropPicker picker = DropPicker.of(W - 5 - CARD_X, 7);
    private Component flash;
    private long flashUntil;
    private int seenSeq = -1;

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return FlatWindow.root(gui);
    }

    private void show(Component c) {
        flash = c;
        flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS;
    }

    private void cycleRs(int step) {
        int next = RedstoneControl.STANDARD.step(tile.getRSMode().index, step);
        tile.setRSMode(IRSSwitchable.RSMode.values()[next]);
        show(RedstoneButton.said(RedstoneControl.STANDARD.mode(next)));
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<DisenchanterMenu> screenAccess) {
        gui.initStandardGui(W, H);
        DisenchanterMenu menu = screenAccess.getMenu();
        tile = menu.tile;
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        SidesPopup sidesWin = SidesPopup.create().flat(true);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        side.toggle(() -> FieldCrystalClient.TEX.get(SidesPopup.ICON), sidesWin::isOpen, () -> sidesWin.tip(sides(), sideCodes()), sidesWin::toggle);
        control = side.control(ControlPanel.create(RedstoneControl.STANDARD, () -> tile.getRSMode().index, this::cycleRs,
                () -> ControlPanel.signalAt(tile.getBlockPos())).info(() -> List.of(TOOLKIT.translate("redstone.info"))));
        side.toggle(() -> UiIcons.Client.material(UiIcons.AUTO), tile.auto::get, this::autoTip, () -> tile.requestAuto(!tile.auto.get()));
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        FlatSlots flatSlots = FlatSlots.under(root);
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(flatSlots::add);
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_CENTER, 0, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        place(SoftStatus.create(root, this::statusRow, null).setTooltip(this::statusTip), root, 5, STATUS_Y, W - 10, 14);

        var energyBar = TOOLKIT.createEnergyBar(root, tile.energy);
        energyBar.container()
                .constrain(TOP, relative(root.get(TOP), 18))
                .constrain(LEFT, relative(root.get(LEFT), 6))
                .constrain(BOTTOM, relative(root.get(TOP), STATUS_Y - 4))
                .constrain(WIDTH, literal(14));

        // the item, the item output, the plain books
        slot(root, flatSlots, screenAccess, menu.input, IN_X, SLOTS_Y, "slot");
        label(root, IN_X, SLOTS_Y + 20, "slot.label");
        GuiSlots out = flatSlots.add(new GuiSlots(root, screenAccess, menu.output, 1)).setTooltip(this::outputTip);
        Constraints.placeInside(out, root, Constraints.LayoutPos.TOP_LEFT, OUT_X, SLOTS_Y);
        label(root, OUT_X, SLOTS_Y + 20, "out.label");
        slot(root, flatSlots, screenAccess, menu.books, IN_X, BOOKS_Y, "books");
        label(root, IN_X, BOOKS_Y + 20, "books.label");

        // the target picker, the book outputs, Pull, the card
        place(picker.button(root, this::pickLabel).setTooltip(this::pickTip), root, CARD_X, PICK_Y, W - 5 - CARD_X, 16);
        GuiSlots bookOut = flatSlots.add(new GuiSlots(root, screenAccess, menu.bookOut, DisenchanterTile.BOOK_OUTS))
                .setTooltip(() -> List.of(TOOLKIT.translate("book_out"), TOOLKIT.translate("book_out.info").withStyle(ChatFormatting.GRAY)));
        Constraints.placeInside(bookOut, root, Constraints.LayoutPos.TOP_LEFT, CARD_X, BOOK_OUT_Y);
        place(FlatButton.create(root, () -> TOOLKIT.translate(goKey())).setTooltip(this::pullTip)
                .setDisabled(() -> tile.stateNow() != State.READY && tile.stateNow() != State.NEEDS_PLAYER)
                .onPress(tile::requestPull), root, CARD_X + 110, BOOK_OUT_Y + 1, W - 5 - CARD_X - 110, 16);
        place(StatRows.create(root, this::cardRows).setTooltip(this::cardTip), root, CARD_X, PULL_Y, W - 5 - CARD_X, StatRows.height(2));

        // the mode pill (#499 step 2): Pull / Split level / Drop level
        List<Supplier<Component>> words = new ArrayList<>();
        for (DisenchantLogic.Mode m : DisenchantLogic.Mode.values()) words.add(() -> TOOLKIT.translate("mode." + m.key() + ".short"));
        place(new SegmentStrip(root, words, () -> tile.modeNow().ordinal(), this::pickMode, this::modeTip)
                .usable(k -> tuning().allows(DisenchantLogic.Mode.of(k), false, tile.tier())), root, IN_X, MODE_Y, W - 5 - IN_X, 14);

        // last: the windows lie over everything
        control.attach(this::show);
        sidesWin.attach(TOOLKIT, root, sides(), this::show);
        GuiElement<?> sb = settings.attach(TOOLKIT, root, SET_W, SidePanel.TITLE + XP_Y + 13 + XpPanel.H + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, SET_W - 10, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        filterRows(sb);
        info.stats(this::infoStats).guide("disenchanter")
                .info(TOOLKIT, root, 200, 0, this::infoLines, GuiToolkit.Palette.BG::text, this::show);
        picker.entries(this::entries).picked(() -> tile.target.get().isEmpty() ? ALL_ID : tile.target.get())
                .title(() -> TOOLKIT.translate("list")).emptyText(() -> TOOLKIT.translate("list.empty"))
                .tooltip(this::entryTip)
                .onPick(e -> tile.requestTarget(e.id().equals(ALL_ID) ? DisenchantLogic.ALL : e.id()))
                .onRefused(e -> show(StatusBox.paint(TOOLKIT.translate("list.refused"), StatusState.WAITING)))
                .attach(TOOLKIT, root);
    }

    private DisenchantLogic.Mode mode() {
        return tile.modeNow();
    }

    // ------------------------------------------------------------------ the block's own filter and Feed Enchanter (#499 step 3)

    private DisenchantLogic.Filter filter() {
        return tile.filterNow();
    }

    private void filterRows(GuiElement<?> sb) {
        SidePanel.flatHeading(sb, 0, FILTER_Y, SET_W - 10, TOOLKIT.translate("filter"));
        SidePanel.flatToggleRow(sb, 0, FILTER_Y + 13, () -> filter().skipCurses(), () -> {
            boolean on = !filter().skipCurses();
            tile.requestFilter(filter().withSkipCurses(on));
            show(TOOLKIT.translate(on ? "filter.curses.now_on" : "filter.curses.now_off"));
        }, TOOLKIT.translate("filter.curses"), () -> switchTip("filter.curses", filter().skipCurses()));
        SidePanel.flatToggleRow(sb, 0, FILTER_Y + 13 + SidePanel.ROW, () -> keptNow(), this::toggleKeep,
                TOOLKIT.translate("filter.keep"), this::keepTip);
        SidePanel.text(sb, 0, KEPT_Y, SET_W - 46, 20, () -> List.of(keptLine()), GuiToolkit.Palette.BG::text);
        place(FlatButton.create(sb, () -> TOOLKIT.translate("filter.clear")).setDisabled(() -> filter().keep().isEmpty())
                .setTooltip(() -> List.of(TOOLKIT.translate("filter.clear"), TOOLKIT.translate("filter.clear.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    tile.requestFilter(new DisenchantLogic.Filter(filter().skipCurses(), List.of()));
                    show(TOOLKIT.translate("filter.cleared"));
                }), sb, SET_W - 44, KEPT_Y, 34, 14);
        SidePanel.flatHeading(sb, 0, FEED_Y, SET_W - 10, TOOLKIT.translate("links"));
        SidePanel.flatToggleRow(sb, 0, FEED_Y + 13, tile.feed::get, () -> {
            boolean on = !tile.feed.get();
            tile.requestFeed(on);
            show(TOOLKIT.translate(on ? "feed.now_on" : "feed.now_off"));
        }, TOOLKIT.translate("feed"), () -> switchTip("feed", tile.feed.get()));
        // #504: the XP tank by hand, the shared XP panel as on the Rift Tank and Mob Grinder
        SidePanel.flatHeading(sb, 0, XP_Y, SET_W - 10, TOOLKIT.translate("xp_tank"));
        XpPanel.build(TOOLKIT, sb, 0, XP_Y + 13, SET_W - 10, new XpPanel.Host() {
            @Override public long xp() { return tile.xp.get(); }
            @Override public long tank() { return Math.max(1, tile.xpCapacity()); }
            @Override public void say(Component message) { show(message); }
            @Override public void send(int op, int levels) { tile.requestXp(op, levels); }
            @Override public Component comparator() { return null; }
        }, true);
    }

    private List<Component> switchTip(String key, boolean on) {
        return List.of(TOOLKIT.translate(key), TOOLKIT.translate(key + ".info").withStyle(ChatFormatting.GRAY),
                TOOLKIT.translate(on ? "on" : "off").withStyle(ChatFormatting.GOLD));
    }

    /** True when the picked enchantment is on the keep list. */
    private boolean keptNow() {
        return !tile.target.get().isEmpty() && filter().listed(tile.target.get());
    }

    private void toggleKeep() {
        String id = tile.target.get();
        if (id.isEmpty()) {
            show(StatusBox.paint(TOOLKIT.translate("filter.keep.pick"), StatusState.WAITING));
            return;
        }
        boolean on = !filter().listed(id);
        tile.requestFilter(filter().toggled(id));
        show(TOOLKIT.translate(on ? "filter.keep.added" : "filter.keep.removed", Component.translatable(enchantKey(id))));
    }

    private List<Component> keepTip() {
        List<Component> t = new ArrayList<>(switchTip("filter.keep", keptNow()));
        if (tile.target.get().isEmpty()) t.add(TOOLKIT.translate("filter.keep.pick").withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    /** "Kept: Mending, Unbreaking" or "Kept: none". */
    private Component keptLine() {
        List<String> keep = filter().keep();
        if (keep.isEmpty()) return TOOLKIT.translate("filter.kept", TOOLKIT.translate("filter.none"));
        MutableComponent names = Component.empty();
        for (int i = 0; i < keep.size(); i++) {
            if (i > 0) names.append(", ");
            String k = keep.get(i);
            names.append(k.contains("*") || k.startsWith("#") || k.startsWith("@") ? Component.literal(k) : Component.translatable(enchantKey(k)));
        }
        return TOOLKIT.translate("filter.kept", names);
    }

    private void pickMode(int k) {
        DisenchantLogic.Mode m = DisenchantLogic.Mode.of(k);
        if (!tuning().allows(m, false)) {
            show(StatusBox.paint(TOOLKIT.translate("mode.off"), StatusState.WAITING));
            return;
        }
        if (!tuning().allows(m, false, tile.tier())) { // #602: no Split level on the Drake one
            show(StatusBox.paint(TOOLKIT.translate("mode.tier_off"), StatusState.WAITING));
            return;
        }
        tile.requestMode(m);
        show(StatusBox.paint(TOOLKIT.translate("mode.now", TOOLKIT.translate("mode." + m.key())), StatusState.WORKING));
    }

    private List<Component> modeTip(int k) {
        DisenchantLogic.Mode m = DisenchantLogic.Mode.of(k);
        List<Component> t = new ArrayList<>();
        t.add(TOOLKIT.translate("mode." + m.key()));
        t.add(TOOLKIT.translate("mode." + m.key() + ".info").withStyle(ChatFormatting.GRAY));
        if (!tuning().allows(m, false)) t.add(TOOLKIT.translate("mode.off").withStyle(ChatFormatting.GOLD));
        else if (!tuning().allows(m, false, tile.tier())) t.add(TOOLKIT.translate("mode.tier_off").withStyle(ChatFormatting.GOLD)); // #602
        else if (m == mode()) t.add(TOOLKIT.translate("mode.picked").withStyle(ChatFormatting.GOLD));
        return t;
    }

    /** The button's word: Pull, Split or Drop. */
    private String goKey() {
        return switch (mode()) {
            case PULL -> "pull";
            case SPLIT -> "go.split";
            case DROP -> "go.drop";
        };
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> root, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(root.get(LEFT), x)).constrain(TOP, relative(root.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    private void slot(GuiElement<?> root, FlatSlots flat, ContainerScreenAccess<?> access,
                      com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup group, int x, int y, String name) {
        GuiSlots s = flat.add(new GuiSlots(root, access, group, 1))
                .setTooltip(() -> List.of(TOOLKIT.translate(name), TOOLKIT.translate(name + ".info").withStyle(ChatFormatting.GRAY)));
        Constraints.placeInside(s, root, Constraints.LayoutPos.TOP_LEFT, x, y);
    }

    private void label(GuiElement<?> root, int slotX, int y, String key) {
        place(new GuiText(root, () -> TOOLKIT.translate(key)).setTextColour(GuiToolkit.Palette.BG::text)
                .setShadow(false).setAlignment(Align.CENTER).setTrim(true), root, slotX - 3, y, 24, 9);
    }

    // ------------------------------------------------------------------ the item and the picker

    private ItemStack item() {
        return tile.items.getStackInSlot(DisenchanterTile.SLOT_IN);
    }

    private DisenchantLogic.Tuning tuning() {
        return DisenchanterConfig.tuning();
    }

    /**
     * "All" ("Next one" on a tier that takes one a press, #602: Drake), then each enchantment on the item (a book's stored
     * ones): its name and level, grey with the reason it stays (the server's rules, or level I in Split level).
     */
    private List<DropPicker.Entry> entries() {
        List<DropPicker.Entry> out = new ArrayList<>();
        out.add(new DropPicker.Entry(ALL_ID, TOOLKIT.translate(allKey()), null, true, List.of()));
        ItemEnchantments e = DisenchanterTile.current(item());
        for (var entry : e.entrySet()) {
            Holder<Enchantment> h = entry.getKey();
            DisenchantLogic.Ench en = DisenchanterTile.ench(h, entry.getIntValue());
            DisenchantLogic.Refusal why = DisenchantLogic.refusal(tuning(), en, mode(), filter());
            // a kept one can still be picked, so Keep can take it off the list again
            out.add(new DropPicker.Entry(en.id(), EnchanterRules.name(h, en.level()),
                    why == null ? null : TOOLKIT.translate("why." + why.key()), why == null || why == DisenchantLogic.Refusal.KEPT,
                    List.of(en.namespace())));
        }
        return out;
    }

    private List<Component> entryTip(DropPicker.Entry e) {
        List<Component> t = new ArrayList<>();
        t.add(e.name());
        if (e.id().equals(ALL_ID)) t.add(TOOLKIT.translate(allKey() + ".info").withStyle(ChatFormatting.GRAY));
        else if (e.note() != null) t.add(TOOLKIT.translate("list.kept", e.note()).withStyle(ChatFormatting.GOLD));
        return t;
    }

    /** #602: "target.all", or "target.one" ("Next one") on a tier that takes one enchantment a press (Drake). */
    private String allKey() {
        return DisenchantLogic.pullsAll(tuning(), tile.tier()) ? "target.all" : "target.one";
    }

    /** The picker button: "All" (Drake: "Next one") or the picked enchantment's name. */
    private Component pickLabel() {
        String id = tile.target.get();
        if (id.isEmpty()) return TOOLKIT.translate(allKey());
        for (DropPicker.Entry e : entries()) if (e.id().equals(id)) return e.name();
        return Component.translatable(enchantKey(id));
    }

    private static String enchantKey(String id) {
        int c = id.indexOf(':');
        return c < 0 ? "enchantment.minecraft." + id : "enchantment." + id.substring(0, c) + "." + id.substring(c + 1).replace('/', '.');
    }

    private List<Component> pickTip() {
        return List.of(TOOLKIT.translate("target"), TOOLKIT.translate("target.info").withStyle(ChatFormatting.GRAY),
                TOOLKIT.translate("target.now", pickLabel()).withStyle(ChatFormatting.GOLD));
    }

    private DisenchantLogic.Plan plan() {
        ItemStack s = item();
        return s.isEmpty() ? null : DisenchantLogic.plan(tuning(), tile.tier(), DisenchanterTile.enchants(s), tile.target.get(), mode(),
                DisenchanterTile.isBook(s), filter());
    }

    private Component costText(DisenchantLogic.Plan p) {
        if (p == null || !p.any()) return Component.literal("-");
        if (p.mode() == DisenchantLogic.Mode.DROP) return TOOLKIT.translate("cost.free");
        DisenchantLogic.Cost c = DisenchantLogic.cost(tuning(), p);
        return switch (tuning().cost()) {
            case XP -> TOOLKIT.translate("cost.levels", c.levels());
            case LIQUID_XP -> TOOLKIT.translate("xp.points", NumberFormat.full(c.points()));
            case ENERGY -> Component.literal(NumberFormat.op(c.op()));
        };
    }

    private List<Component> pullTip() {
        List<Component> t = new ArrayList<>();
        DisenchantLogic.Mode m = mode();
        t.add(TOOLKIT.translate("mode." + m.key()));
        t.add(TOOLKIT.translate(m == DisenchantLogic.Mode.PULL ? "pull.info" : "go." + m.key() + ".info").withStyle(ChatFormatting.GRAY));
        DisenchantLogic.Plan p = plan();
        if (p != null && p.any()) {
            if (m == DisenchantLogic.Mode.DROP) t.add(TOOLKIT.translate("go.drop.xp", DisenchantLogic.xpBack(tuning(), p)).withStyle(ChatFormatting.GOLD));
            else t.add(TOOLKIT.translate("pull.cost", costText(p), p.books()).withStyle(ChatFormatting.GOLD));
        }
        if (tuning().cost() == DisenchantLogic.CostType.LIQUID_XP) t.add(liquidLine().withStyle(ChatFormatting.GRAY));
        t.add(TOOLKIT.translate("tier." + DisenchantLogic.TIER_NAMES[tile.tier()]).withStyle(ChatFormatting.AQUA));
        return t;
    }

    private List<Component> cardTip() {
        List<Component> t = new ArrayList<>(List.of(TOOLKIT.translate("card"), TOOLKIT.translate("card.info").withStyle(ChatFormatting.GRAY)));
        if (tuning().cost() == DisenchantLogic.CostType.LIQUID_XP) t.add(liquidLine().withStyle(ChatFormatting.GOLD));
        return t;
    }

    /** "Liquid XP here: 1,200 XP (tank 800 / 30,000)": what a liquid XP pull can reach (its tank and Rift Tanks next to it). */
    private MutableComponent liquidLine() {
        return TOOLKIT.translate("liquid.reach", NumberFormat.full(tile.liquidSeen.get()), NumberFormat.full(tile.xp.get()),
                NumberFormat.full(tile.xpCapacity()));
    }

    /** The card: what the pull takes (books; XP back for Drop level) and what it costs. */
    private List<StatRows.Row> cardRows() {
        DisenchantLogic.Plan p = plan();
        Component none = Component.literal("-");
        boolean go = p != null && p.any();
        StatRows.Row first = mode() == DisenchantLogic.Mode.DROP
                ? StatRows.row(TOOLKIT.translate("row.xp"), go ? TOOLKIT.translate("xp.points", DisenchantLogic.xpBack(tuning(), p)) : none)
                : StatRows.row(TOOLKIT.translate("row.books"), go ? Component.literal(Integer.toString(p.books())) : none);
        return List.of(first, StatRows.row(TOOLKIT.translate("row.cost"), costText(p)));
    }

    private List<Component> autoTip() {
        List<Component> t = new ArrayList<>();
        t.add(TOOLKIT.translate("auto"));
        t.add(TOOLKIT.translate("auto.info").withStyle(ChatFormatting.GRAY));
        t.add(TOOLKIT.translate(tile.auto.get() ? "auto.on" : "auto.off").withStyle(ChatFormatting.GOLD));
        if (tuning().cost() == DisenchantLogic.CostType.XP) t.add(TOOLKIT.translate("auto.xp").withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    private List<Component> outputTip() {
        List<Component> l = new ArrayList<>();
        l.add(TOOLKIT.translate("out"));
        l.add(TOOLKIT.translate("out.info").withStyle(ChatFormatting.GRAY));
        if (!tile.items.getStackInSlot(DisenchanterTile.SLOT_OUT).isEmpty())
            l.add(TOOLKIT.translate(tile.outPulled.get() ? "out.pulled" : "out.passed").withStyle(ChatFormatting.GOLD));
        return l;
    }

    // ------------------------------------------------------------------ sides

    private int[] sideCodes() {
        return MachineSides.codes(tile.sides.get());
    }

    private SidesPicker sidesPicker;

    private SidesPicker sides() {
        if (sidesPicker != null) return sidesPicker;
        sidesPicker = SidesPicker.world(MachineSides.TABLE, new SidesPicker.Host() {
            @Override
            public int code(int side) {
                return tile.side(side);
            }

            @Override
            public boolean change(int side, int code, boolean back) {
                if (code != tile.side(side))
                    tile.sendPacketToServer(o -> o.writeByte(side).writeByte(code), DisenchanterTile.PKT_SIDE);
                return true;
            }

            @Override
            public void say(Component message) {
                show(message);
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return TOOLKIT.translate("side." + mode.id);
            }

            @Override
            public List<Component> notes() {
                return List.of(TOOLKIT.translate("sides.info"));
            }
        }).look(SidesPicker.Look.theme(TierColours.argb(tile.tier()))).at(tile::getBlockPos, SidesNet.Flow.ITEMS);
        return sidesPicker;
    }

    // ------------------------------------------------------------------ info and status

    private List<Component> infoLines() {
        return List.of(Component.translatable("tooltip.draconicascension.disenchanter.what"), TOOLKIT.translate("info.rules"),
                TOOLKIT.translate("info.modes"), TOOLKIT.translate("info.books"), TOOLKIT.translate("info.auto"),
                TOOLKIT.translate("info.filter"), TOOLKIT.translate("info.liquid"), TOOLKIT.translate("info.feed"));
    }

    private List<StatRows.Row> infoStats() {
        DisenchantLogic.Tuning u = tuning();
        int t = tile.tier();
        Component cost = u.cost() == DisenchantLogic.CostType.ENERGY ? Component.literal(NumberFormat.op(u.opPerPoint()))
                : TOOLKIT.translate(u.cost() == DisenchantLogic.CostType.XP ? "cost.levels.point" : "cost.liquid.point", NumberFormat.decimal(u.xpPerPoint()));
        return List.of(
                StatRows.row(TOOLKIT.translate("info.tier"), TOOLKIT.translate("tier.short." + DisenchantLogic.TIER_NAMES[t])),
                StatRows.row(TOOLKIT.translate("info.point"), cost),
                StatRows.row(TOOLKIT.translate("info.store"), Component.literal(NumberFormat.op(DisenchantLogic.buffer(u, t)))),
                StatRows.row(TOOLKIT.translate("info.curses"), TOOLKIT.translate(u.curses() ? "yes" : "no")),
                StatRows.row(TOOLKIT.translate("info.over_max"), TOOLKIT.translate(u.overMax() ? "yes" : "no")),
                StatRows.row(TOOLKIT.translate("mode.split"), TOOLKIT.translate(u.split() && DisenchantLogic.splitsAt(u, t) ? "on" : "off")), // #602: off on the Drake one
                StatRows.row(TOOLKIT.translate("mode.drop"), TOOLKIT.translate(u.drop() ? "on" : "off")),
                StatRows.row(TOOLKIT.translate("info.drop_xp"), TOOLKIT.translate("xp.points", NumberFormat.decimal(u.dropXp()))),
                StatRows.row(TOOLKIT.translate("info.book_split"), TOOLKIT.translate(u.books() ? "on" : "off")),
                StatRows.row(TOOLKIT.translate("info.xp_tank"), TOOLKIT.translate("xp.points", NumberFormat.full(tile.xpCapacity()))));
    }

    private MutableComponent stateLine() {
        State s = tile.stateNow();
        MutableComponent idle = control != null && DisenchantLogic.controlSays(s) ? control.idleLine() : null;
        if (idle != null) return idle;
        if (s == State.OFF) return StatusBox.text(DisenchantLogic.offLine(DisenchanterConfig.enabled(), tile.getRSMode().index));
        return StatusBox.paint(TOOLKIT.translate("state." + s.key()), DisenchantLogic.colour(s));
    }

    private Component statusRow() {
        int seq = tile.statusSeq.get();
        if (seq != seenSeq) {
            if (seenSeq != -1 && !tile.status.get().getString().isEmpty()) {
                flash = StatusBox.paint(tile.status.get(), tile.statusOk.get() ? StatusState.WORKING : StatusState.STOPPED);
                flashUntil = ScreenClock.millis() + REPLY_MS;
            }
            seenSeq = seq;
        }
        if (flash != null && ScreenClock.millis() < flashUntil) return flash;
        return stateLine();
    }

    private List<Component> statusTip() {
        return List.of(stateLine(), TOOLKIT.translate("hint").withStyle(ChatFormatting.GRAY));
    }

    public static class Screen extends DaContainerScreen<DisenchanterMenu> {
        private final DisenchanterScreen provider;

        public Screen(DisenchanterMenu menu, Inventory inv, Component title) {
            this(menu, inv, title, new DisenchanterScreen());
        }

        private Screen(DisenchanterMenu menu, Inventory inv, Component title, DisenchanterScreen provider) {
            super(menu, inv, provider);
            this.provider = provider;
            getModularGui().setGuiTitle(title);
        }

        /** Screen export only: the pick list open under its button. */
        public void exportPicker() {
            provider.picker.exportOpen(CARD_X, PICK_Y + 17, "");
        }
    }
}

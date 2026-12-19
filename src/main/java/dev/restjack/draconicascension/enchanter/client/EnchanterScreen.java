package dev.restjack.draconicascension.enchanter.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import dev.restjack.draconicascension.MachineSides;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.enchanter.EnchanterConfig;
import dev.restjack.draconicascension.enchanter.EnchanterQueue;
import dev.restjack.draconicascension.enchanter.EnchantText;
import dev.restjack.draconicascension.enchanter.EnchanterJob;
import dev.restjack.draconicascension.enchanter.EnchanterLibrary;
import dev.restjack.draconicascension.enchanter.EnchanterLogic;
import dev.restjack.draconicascension.enchanter.EnchanterMenu;
import dev.restjack.draconicascension.enchanter.EnchanterRules;
import dev.restjack.draconicascension.enchanter.EnchanterTile;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import dev.restjack.draconicascension.ui.DropPicker;
import dev.restjack.draconicascension.ui.FlatBar;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatSlots;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.ControlPanel;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.SidesNet;
import dev.restjack.draconicascension.ui.SidesPicker;
import dev.restjack.draconicascension.ui.SidesPopup;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.TierColours;
import dev.restjack.draconicascension.ui.UiFont;
import dev.restjack.draconicascension.ui.XpMath;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Draconic Enchanter screen (#422), 236 wide, flat look (the Soul Spawner's layout): the energy bar on the left; the
 * Item, Book and Battery slots; the enchantment picker ({@code <} name {@code >}; #433: a click on the name opens a
 * {@link DropPicker} list with a search box, every enchantment the item can hold, grey with the reason when it can't
 * be raised here, and a tooltip on each: what it does, vanilla max, rarity, the cost per level here, its mod) and the
 * level stepper ({@code -}
 * level {@code +}, from one above the item's level to the tier's cap); a card with the price in OP and XP, your XP and
 * what merging the book does; the Enchant and Merge book buttons; the status box (what to do next, or the server's
 * reply for a few seconds); the player inventory. Side column: Settings (theme) and Info (the tier's caps and prices,
 * the Guide row).
 * <p>
 * #434: the price is paid over time. While a job runs, the Enchant button is Cancel, a bar right of the level shows how
 * much is paid, and the slots it uses are locked. Learn book teaches the Enchanter the book in the Book slot; the
 * Library button (right of the Book slot) opens the library view: a {@link DropPicker} of every enchantment the game
 * has (curses left out), learned ones lit with their level, missing ones grey, "23 of 41 learned" on top and a
 * "Fits item" toggle by the search box.
 * <p>
 * #435 automation, the Repair Station's parts: an output slot right of the Item slot; in the side column the shared 3D
 * Sides picker (Off / In / Out / Both, every side Off until set), the Redstone button and the Auto switch; the Settings
 * window holds the Auto switch again and the job list (each row: name and level, {@code -} / {@code +} for the level,
 * {@code x} to remove; Add opens a {@link DropPicker} of the learned enchantments) and what the list would cost the
 * item in the slot.
 * <p>
 * The screen only asks: the server checks every request again ({@link EnchanterRules}) and replies in the status box.
 */
public class EnchanterScreen extends ContainerGuiProvider<EnchanterMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.enchanter");
    private static final int CARD_X = 26, SLOTS_Y = 18, PICK_Y = 40, LEVEL_Y = 58, CARD_Y = 76, CARD_ROWS = 3,
            BUTTONS_Y = CARD_Y + StatRows.height(CARD_ROWS) + 2, STATUS_Y = BUTTONS_Y + 18, INVENTORY_H = 15 + 76 + 7;
    static final int W = 236, H = STATUS_Y + 14 + INVENTORY_H;
    /** How long a server reply stays in the status box. */
    private static final long REPLY_MS = 4000;

    private final EnchanterView.Source source;
    private EnchanterTile tile;
    /** #488: the Control panel; the status line asks it first, so the status, the panel and the tab agree. */
    private ControlPanel control;
    private String pickedId = "";
    /** The picked level; 0 = one above the item's level. */
    private int pickedLevel;
    private Component flash;
    private long flashUntil;
    private int seenSeq = -1;
    /** #433: the drop-down list of the enchantments (rows from {@link #entries}). */
    private final DropPicker picker = DropPicker.of(W - 5 - CARD_X - 15, 7);
    private List<EnchanterView.Pick> lastPicks;
    private List<DropPicker.Entry> entries = List.of();
    /** #434: the library view, and its "fits this item" filter. */
    private final DropPicker libraryPicker = DropPicker.of(W - 5 - CARD_X - 15, 7);
    private boolean libraryFits;
    private List<EnchanterView.LibraryRow> lastLibrary;
    private boolean lastFits;
    private List<DropPicker.Entry> libraryEntries = List.of();
    private static final int LIBRARY_X = CARD_X + 128, LIBRARY_W = W - 5 - 18 - 2 - LIBRARY_X;
    /** #435: the output slot's left edge (between the Item and Book slots). */
    private static final int OUT_X = CARD_X + 50;
    /** #435: the Settings window: width, where the job list starts, one row's height. */
    private static final int SET_W = 176, LIST_Y = 66, LIST_ROW = 12;
    /** #435: the "add to the job list" picker (the learned enchantments). */
    private final DropPicker addPicker = DropPicker.of(SET_W - 8, 7);
    private List<EnchanterView.LibraryRow> lastAddRows;
    private List<DropPicker.Entry> addEntries = List.of();
    /** #465: the Settings window's Add button (the screen export opens the Add picker under it). */
    private @Nullable GuiButton addButton;
    /** Tooltip text width (px): the description wraps here. */
    private static final int TIP_W = 170;
    /** At most this many per-level cost rows in a tooltip. */
    private static final int COST_ROWS = 6;

    public EnchanterScreen(@Nullable EnchanterView.Source source) {
        this.source = source;
    }

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return FlatWindow.root(gui);
    }

    private EnchanterView.Source source() {
        return source;
    }

    private void show(Component c) {
        flash = c;
        flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS;
    }

    // ------------------------------------------------------------------ picks

    /** Every enchantment the item can hold, usable ones first (#433). */
    private List<EnchanterView.Pick> picks() {
        return source().picks();
    }

    /** The ones that can be picked. */
    private List<EnchanterView.Pick> usable() {
        List<EnchanterView.Pick> out = new ArrayList<>();
        for (EnchanterView.Pick k : picks()) if (k.usable()) out.add(k);
        return out;
    }

    private @Nullable EnchanterView.Pick picked() {
        List<EnchanterView.Pick> p = usable();
        if (p.isEmpty()) return null;
        for (EnchanterView.Pick k : p) if (k.id().equals(pickedId)) return k;
        return p.getFirst();
    }

    private void step(int dir) {
        List<EnchanterView.Pick> p = usable();
        if (p.isEmpty()) return;
        int i = p.indexOf(picked());
        EnchanterView.Pick next = p.get(Math.floorMod(i + dir, p.size()));
        pickedId = next.id();
        pickedLevel = 0;
    }

    private int level(EnchanterView.Pick k) {
        int lo = k.current() + 1;
        return EnchanterLogic.clamp(pickedLevel <= 0 ? lo : pickedLevel, lo, k.cap());
    }

    private void stepLevel(int dir) {
        EnchanterView.Pick k = picked();
        if (k == null) return;
        int lo = k.current() + 1;
        int v = level(k) + dir;
        pickedLevel = v > k.cap() ? lo : v < lo ? k.cap() : v; // wraps, as the picker does
    }

    /** #434: the price with the learned levels and the work cost (each other enchantment on the item). */
    private EnchanterLogic.Cost cost(EnchanterView.Pick k) {
        return EnchanterLogic.atTier(tile.tuning(), tile.tier(), // #602: the tier's price
                EnchanterLogic.enchantCost(tile.tuning(), k.current(), level(k), k.vanillaMax(), k.weight(), k.learned(), others(k)));
    }

    /** #434: the other enchantments on the item (the work cost). */
    private int others(EnchanterView.Pick k) {
        return Math.max(0, source().onItem() - (k.current() > 0 ? 1 : 0));
    }

    private static MutableComponent levelText(int level) {
        return EnchanterRules.levelName(level).copy();
    }

    /** Points the player has now; -1 with no player (the export). */
    private static long playerPoints() {
        var p = Minecraft.getInstance().player;
        return p == null ? -1 : XpMath.playerPoints(p.experienceLevel, p.experienceProgress);
    }

    private static boolean freeXp() {
        var p = Minecraft.getInstance().player;
        return p != null && p.getAbilities().instabuild;
    }

    // ------------------------------------------------------------------ build

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<EnchanterMenu> screenAccess) {
        gui.initStandardGui(W, H);
        EnchanterMenu menu = screenAccess.getMenu();
        tile = menu.tile;
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        // #435: Sides, Redstone and Auto, as on the Repair Station; then Settings (the job list) and Info
        SidesPopup sidesWin = SidesPopup.create().flat(true);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        side.toggle(() -> FieldCrystalClient.TEX.get(SidesPopup.ICON), sidesWin::isOpen, () -> sidesWin.tip(sides(), sideCodes()), sidesWin::toggle);
        // #482: the shared Control tab (left click: the Control panel; right click: next mode)
        control = side.control(ControlPanel.create(RedstoneControl.STANDARD, () -> tile.getRSMode().index, this::cycleRs,
                () -> ControlPanel.signalAt(tile.getBlockPos())).info(() -> List.of(TOOLKIT.translate("redstone.info"))));
        side.toggle(() -> UiIcons.Client.material(UiIcons.AUTO), tile.auto::get, this::autoTip, this::toggleAuto);
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        var energyBar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        energyBar.container()
                .constrain(TOP, relative(root.get(TOP), 18))
                .constrain(LEFT, relative(root.get(LEFT), 6))
                .constrain(BOTTOM, relative(root.get(TOP), STATUS_Y - 4))
                .constrain(WIDTH, literal(14));

        // the slots: Item, Book, and the Battery on the right
        FlatSlots flatSlots = FlatSlots.under(root);
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(flatSlots::add);
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_CENTER, 0, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        slot(root, flatSlots, screenAccess, menu.target, CARD_X, "item");
        label(root, CARD_X + 20, OUT_X - CARD_X - 22, "item");
        // #435: the output slot (finished and passed-on items)
        GuiSlots outSlot = flatSlots.add(GuiSlots.singleSlot(root, screenAccess, menu.output, 0)).setTooltip(this::outputTip);
        Constraints.placeInside(outSlot, root, Constraints.LayoutPos.TOP_LEFT, OUT_X, SLOTS_Y);
        slot(root, flatSlots, screenAccess, menu.book, CARD_X + 76, "book");
        label(root, CARD_X + 96, LIBRARY_X - CARD_X - 96 - 2, "book");
        // #434: the library view
        // #602: greyed on a tier that learns no books (Drake), like Learn book; its tooltip says why
        GuiButton libButton = FlatButton.create(root, () -> TOOLKIT.translate("library")).setTooltip(this::libraryTip)
                .setDisabled(() -> !learns()).onPress(() -> {
            if (libraryPicker.isOpen() || !learns()) libraryPicker.close();
            else libraryPicker.openAt(CARD_X + 15, SLOTS_Y + 18);
        });
        place(libButton, root, LIBRARY_X, SLOTS_Y + 1, LIBRARY_W, 16);
        slot(root, flatSlots, screenAccess, menu.battery, W - 5 - 18, "battery");

        // the picker: < name >
        place(FlatButton.create(root, () -> UiFont.pixel("<")).setTooltip(() -> tip("prev"))
                .onPress(() -> step(-1)), root, CARD_X, PICK_Y, 14, 16);
        place(picker.button(root, this::pickLabel).setTooltip(this::pickTip), root, CARD_X + 15, PICK_Y, W - 5 - CARD_X - 30, 16);
        place(FlatButton.create(root, () -> UiFont.pixel(">")).setTooltip(() -> tip("next"))
                .onPress(() -> step(1)), root, W - 5 - 14, PICK_Y, 14, 16);

        // the level: - level +
        place(FlatButton.create(root, () -> UiFont.pixel("-")).setTooltip(() -> tip("less"))
                .onPress(() -> stepLevel(-1)), root, CARD_X, LEVEL_Y, 14, 16);
        place(FlatButton.create(root, this::levelLabel).setTooltip(this::levelTip).onPress(() -> stepLevel(1)), root, CARD_X + 15, LEVEL_Y, 80, 16);
        place(FlatButton.create(root, () -> UiFont.pixel("+")).setTooltip(() -> tip("more"))
                .onPress(() -> stepLevel(1)), root, CARD_X + 96, LEVEL_Y, 14, 16);
        place(new GuiText(root, this::capText).setTextColour(GuiToolkit.Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                .setTooltip(this::levelTip), root, CARD_X + 114, LEVEL_Y + 4, W - 5 - CARD_X - 114, 9).setEnabled(() -> !tile.working());
        // #434: while a job runs, how much of its price is paid
        place(FlatBar.create(root, () -> tile.job().fraction(), () -> TierColours.argb(tile.tier())).setTooltip(this::progressTip),
                root, CARD_X + 114, LEVEL_Y + 6, W - 5 - CARD_X - 114, 5).setEnabled(tile::working);

        // the price card
        place(StatRows.create(root, this::cardRows).setTooltip(() -> List.of(TOOLKIT.translate("card"),
                TOOLKIT.translate("card.info").withStyle(ChatFormatting.GRAY))), root, CARD_X, CARD_Y, W - 5 - CARD_X, StatRows.height(CARD_ROWS));

        // Enchant (Cancel while a job runs), Merge book and (#434) Learn book
        int third = (W - 5 - CARD_X - 4) / 3;
        place(FlatButton.create(root, () -> TOOLKIT.translate(tile.working() ? "cancel" : "enchant")).setTooltip(this::enchantTip)
                .setDisabled(() -> !tile.working() && picked() == null).onPress(this::enchant), root, CARD_X, BUTTONS_Y, third, 16);
        place(FlatButton.create(root, () -> TOOLKIT.translate("merge")).setTooltip(this::mergeTip).setDisabled(() -> {
            EnchanterView.MergeView m = source().merge();
            return tile.working() || m == null || m.changes() == 0;
        }).onPress(this::merge), root, CARD_X + third + 2, BUTTONS_Y, third, 16);
        place(FlatButton.create(root, () -> TOOLKIT.translate("learn")).setTooltip(this::learnTip).setDisabled(() -> !learns() || teaches() == 0)
                .onPress(this::learn), root, CARD_X + 2 * third + 4, BUTTONS_Y, W - 5 - CARD_X - 2 * third - 4, 16);

        place(SoftStatus.create(root, this::statusRow, null).setTooltip(this::statusTip), root, CARD_X, STATUS_Y, W - 5 - CARD_X, 14);

        control.attach(this::show); // #482: over the page, under the other windows

        sidesWin.attach(TOOLKIT, root, sides(), this::show);
        GuiElement<?> sb = settings.attach(TOOLKIT, root, SET_W, SidePanel.TITLE + LIST_Y + EnchanterQueue.MAX * LIST_ROW + 2 + 16 + 2 + 9 + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, SET_W - 10, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        buildJobList(sb);
        info.stats(this::infoStats).guide("enchanter")
                .info(TOOLKIT, root, 200, 0, this::infoLines, GuiToolkit.Palette.BG::text, this::show);

        // #433: the drop-down list, last so it lies over everything
        picker.entries(this::entries).picked(() -> {
                    EnchanterView.Pick k = picked();
                    return k == null ? "" : k.id();
                }).title(() -> TOOLKIT.translate("list")).emptyText(() -> TOOLKIT.translate("list.empty"))
                .tooltip(e -> {
                    EnchanterView.Pick k = byId(e.id());
                    if (k == null) return List.of(e.name());
                    List<Component> t = enchTip(k);
                    t.add(TOOLKIT.translate(k.usable() ? "list.click" : "list.click_grey").withStyle(ChatFormatting.DARK_GRAY));
                    return t;
                })
                .onPick(e -> {
                    pickedId = e.id();
                    pickedLevel = 0;
                })
                .onRefused(e -> {
                    EnchanterView.Pick k = byId(e.id());
                    if (k != null) show(StatusBox.paint(why(k), StatusState.WAITING));
                })
                .attach(TOOLKIT, root);

        // #434: the library view, over everything too
        libraryPicker.entries(this::libraryEntries).picked(() -> {
                    EnchanterView.Pick k = picked();
                    return k == null ? "" : k.id();
                }).title(this::libraryTitle).emptyText(() -> TOOLKIT.translate(libraryFits ? "library.empty_fits" : "library.empty"))
                .litNotes() // #465: learned rows read lit with their level, missing ones grey
                .option(54, () -> TOOLKIT.translate("library.fits"), () -> libraryFits, () -> {
                    libraryFits = !libraryFits;
                    show(StatusBox.paint(TOOLKIT.translate(libraryFits ? "library.fits.on" : "library.fits.off"), StatusState.WORKING));
                }, () -> List.of(TOOLKIT.translate("library.fits"), TOOLKIT.translate("library.fits.info").withStyle(ChatFormatting.GRAY)))
                .tooltip(e -> libraryRowTip(e.id()))
                .onPick(e -> {
                    EnchanterView.Pick k = byId(e.id());
                    if (k != null && k.usable()) {
                        pickedId = k.id();
                        pickedLevel = 0;
                        show(StatusBox.paint(TOOLKIT.translate("library.picked", k.name()), StatusState.WORKING));
                    } else show(StatusBox.paint(TOOLKIT.translate("library.not_here"), StatusState.WAITING));
                })
                .onRefused(e -> show(StatusBox.paint(TOOLKIT.translate("library.missing"), StatusState.WAITING)))
                .attach(TOOLKIT, root);

        // #435: the learned enchantments to add to the job list, over the Settings window
        addPicker.entries(this::addEntries).picked(() -> "").title(() -> TOOLKIT.translate("jobs.add.title"))
                .emptyText(() -> TOOLKIT.translate("jobs.add.empty"))
                .tooltip(e -> libraryRowTip(e.id()))
                .onPick(e -> {
                    EnchanterView.LibraryRow r = libraryRow(e.id());
                    if (r != null && r.learned() > 0) tile.requestListAdd(r.id(), r.learned());
                })
                .attach(TOOLKIT, root);
    }

    // ------------------------------------------------------------------ automation (#435)


    private void cycleRs(int step) {
        int next = RedstoneControl.STANDARD.step(tile.getRSMode().index, step);
        tile.setRSMode(IRSSwitchable.RSMode.values()[next]);
        show(RedstoneButton.said(RedstoneControl.STANDARD.mode(next)));
    }

    private void toggleAuto() {
        tile.requestAuto(!tile.auto.get());
    }

    private List<Component> autoTip() {
        List<Component> t = new ArrayList<>(tip("auto"));
        if (!learns()) { // #602: Auto runs learned levels only, and this tier learns none
            t.add(cannotLearn());
            return t;
        }
        t.add(TOOLKIT.translate(tile.auto.get() ? "auto.on" : "auto.off").withStyle(ChatFormatting.GOLD));
        t.add(TOOLKIT.translate("auto.count", tile.queue().size()).withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    private int[] sideCodes() {
        return MachineSides.codes(tile.sides.get());
    }

    private SidesPicker sidesPicker;

    /** Off / In / Out / Both by world side ({@link MachineSides}); the server sets a side. */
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
                    tile.sendPacketToServer(o -> o.writeByte(side).writeByte(code), EnchanterTile.PKT_SIDE);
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

    /** The output slot's tooltip: what it is, and why the item in it is there. */
    private List<Component> outputTip() {
        List<Component> l = new ArrayList<>(tip("out"));
        if (!tile.items.getStackInSlot(EnchanterTile.OUTPUT_SLOT).isEmpty())
            l.add(TOOLKIT.translate(tile.outDone.get() ? "out.done" : "out.passed").withStyle(ChatFormatting.GOLD));
        return l;
    }

    /** The Settings window's automation part: a heading, the Auto switch, the job list rows, Add, and the price line. */
    private void buildJobList(GuiElement<?> body) {
        int w = SET_W - 8;
        SidePanel.flatHeading(body, 0, 13 + SidePanel.ROW + 4, w - 2, TOOLKIT.translate("jobs"));
        SidePanel.toggleRow(TOOLKIT, body, 0, 48, () -> UiIcons.Client.material(UiIcons.AUTO), tile.auto::get, this::toggleAuto,
                TOOLKIT.translate("auto"), this::autoTip);
        for (int i = 0; i < EnchanterQueue.MAX; i++) {
            int n = i;
            double y = LIST_Y + i * LIST_ROW;
            place(new GuiText(body, () -> rowText(n)).setTextColour(() -> rowColour(n)).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                    .setTooltip(() -> rowTip(n)).setEnabled(() -> n < tile.queue().size()), body, 0, y + 2, w - 3 * 13, 9);
            place(FlatButton.create(body, () -> UiFont.pixel("-")).setTooltip(() -> tip("jobs.less")).setEnabled(() -> n < tile.queue().size())
                    .onPress(() -> changeLevel(n, -1)), body, w - 3 * 13 + 1, y, 12, 11);
            place(FlatButton.create(body, () -> UiFont.pixel("+")).setTooltip(() -> tip("jobs.more")).setEnabled(() -> n < tile.queue().size())
                    .onPress(() -> changeLevel(n, 1)), body, w - 2 * 13 + 1, y, 12, 11);
            place(FlatButton.create(body, () -> UiFont.pixel("x")).setTooltip(() -> tip("jobs.remove")).setEnabled(() -> n < tile.queue().size())
                    .onPress(() -> tile.requestListRemove(n)), body, w - 13 + 1, y, 12, 11);
        }
        place(new GuiText(body, () -> TOOLKIT.translate("jobs.empty")).setTextColour(FlatButton::hint).setShadow(false)
                .setAlignment(Align.LEFT).setTrim(true).setEnabled(() -> tile.queue().isEmpty()), body, 0, LIST_Y + 2, w, 9);
        int addY = LIST_Y + EnchanterQueue.MAX * LIST_ROW + 2;
        GuiButton add = FlatButton.create(body, () -> TOOLKIT.translate("jobs.add")).setTooltip(this::addTip)
                .setDisabled(() -> !learns() || tile.queue().full()); // #602: nothing learned to add on a non-learning tier
        addButton = add;
        add.onPress(() -> {
            if (addPicker.isOpen() || !learns()) addPicker.close();
            else addPicker.openBelow(add);
        });
        place(add, body, 0, addY, 70, 16);
        place(new GuiText(body, this::planLine).setTextColour(GuiToolkit.Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                .setTooltip(this::planTip), body, 0, addY + 18, w, 9);
    }

    private static Component name(EnchanterView.LibraryRow r, String id) {
        return r != null ? r.name() : Component.literal(id);
    }

    private Component rowText(int i) {
        List<EnchanterQueue.Entry> l = tile.queue().entries();
        if (i >= l.size()) return Component.empty();
        EnchanterQueue.Entry e = l.get(i);
        return Component.literal((i + 1) + ". ").append(name(libraryRow(e.id()), e.id()).copy()).append(" ").append(levelText(e.level()));
    }

    /** A row the Enchanter has learned up to its level in the theme's text colour, else the hint grey. */
    private int rowColour(int i) {
        List<EnchanterQueue.Entry> l = tile.queue().entries();
        if (i < l.size() && tile.library().level(l.get(i).id()) >= l.get(i).level()) return GuiToolkit.Palette.BG.text();
        return FlatButton.hint();
    }

    private List<Component> rowTip(int i) {
        List<EnchanterQueue.Entry> l = tile.queue().entries();
        if (i >= l.size()) return List.of();
        EnchanterQueue.Entry e = l.get(i);
        int learned = tile.library().level(e.id());
        List<Component> t = new ArrayList<>();
        t.add(rowText(i));
        t.add((learned <= 0 ? TOOLKIT.translate("jobs.row.none") : learned < e.level() ? TOOLKIT.translate("jobs.row.part", levelText(learned))
                : TOOLKIT.translate("jobs.row.ok")).withStyle(learned >= e.level() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY));
        t.add(TOOLKIT.translate("jobs.row.info").withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    /** {@code -} / {@code +} on a row: the level one lower or higher (1 to the game's top). */
    private void changeLevel(int i, int dir) {
        List<EnchanterQueue.Entry> l = tile.queue().entries();
        if (i >= l.size()) return;
        EnchanterQueue.Entry e = l.get(i);
        int to = EnchanterLogic.clamp(e.level() + dir, 1, EnchanterLogic.GAME_MAX);
        if (to != e.level()) tile.requestListAdd(e.id(), to);
    }

    private List<Component> addTip() {
        if (learns()) return tip("jobs.add");
        List<Component> t = new ArrayList<>(tip("jobs.add"));
        t.add(cannotLearn());
        return t;
    }

    /** Add picker rows: the learned enchantments, with their learned level. */
    private List<DropPicker.Entry> addEntries() {
        List<EnchanterView.LibraryRow> rows = source().library();
        if (rows != lastAddRows) {
            lastAddRows = rows;
            List<DropPicker.Entry> out = new ArrayList<>();
            for (EnchanterView.LibraryRow r : rows)
                if (r.learned() > 0) out.add(new DropPicker.Entry(r.id(), r.name(), levelText(r.learned()), true, List.of(modName(r.id()))));
            addEntries = out;
        }
        return addEntries;
    }

    /** The job list on the item in the slot, priced as Auto will do it; null with no item. */
    private EnchanterQueue.Plan plan() {
        if (!hasItem()) return null;
        java.util.Map<String, EnchanterQueue.Info> info = new java.util.HashMap<>();
        java.util.Map<String, Integer> on = new java.util.HashMap<>();
        for (EnchanterView.Pick k : picks()) {
            info.put(k.id(), new EnchanterQueue.Info(k.vanillaMax(), k.weight(), k.cap(), !EnchanterRules.NOT_OFFERED.equals(k.why())));
            if (k.current() > 0) on.put(k.id(), k.current());
        }
        var level = Minecraft.getInstance().level;
        return tile.queue().plan(tile.tuning(), tile.tier(), on, tile.library(), id -> info.getOrDefault(id, new EnchanterQueue.Info(1, 1, 0, false)),
                (a, b) -> {
                    if (level == null) return false;
                    var ha = EnchanterRules.byId(level.registryAccess(), a);
                    var hb = EnchanterRules.byId(level.registryAccess(), b);
                    return ha != null && hb != null && !net.minecraft.world.item.enchantment.Enchantment.areCompatible(ha, hb);
                });
    }

    /** "This item: 2 jobs, 12M {E}" ("1 job", #466); or what to do to see it. */
    private Component planLine() {
        EnchanterQueue.Plan p = plan();
        if (tile.queue().isEmpty()) return TOOLKIT.translate("plan.no_list");
        if (p == null) return TOOLKIT.translate("plan.no_item");
        if (p.empty()) return TOOLKIT.translate("plan.nothing");
        return TOOLKIT.translate(dev.restjack.draconicascension.ui.Plural.key("plan.value", p.steps().size()), p.steps().size(), NumberFormat.shortNum(p.total().op()));
    }

    private List<Component> planTip() {
        List<Component> t = new ArrayList<>(tip("plan"));
        EnchanterQueue.Plan p = plan();
        if (p != null) for (EnchanterQueue.Step st : p.steps())
            t.add(TOOLKIT.translate("plan.step", name(libraryRow(st.id()), st.id()).copy().append(" ").append(levelText(st.to())),
                    NumberFormat.shortNum(st.cost().op())).withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    // ------------------------------------------------------------------ the library view (#434)

    private @Nullable EnchanterView.LibraryRow libraryRow(String id) {
        for (EnchanterView.LibraryRow r : source().library()) if (r.id().equals(id)) return r;
        return null;
    }

    /** The view's rows: every enchantment, or (Fits item on, an item in) the ones the item can hold. */
    private List<DropPicker.Entry> libraryEntries() {
        List<EnchanterView.LibraryRow> rows = source().library();
        boolean fits = libraryFits && hasItem();
        if (rows != lastLibrary || fits != lastFits) {
            lastLibrary = rows;
            lastFits = fits;
            List<DropPicker.Entry> out = new ArrayList<>(rows.size());
            for (EnchanterView.LibraryRow r : rows) {
                if (fits && !r.fits()) continue;
                Component note = r.learned() > 0 ? levelText(r.learned()) : TOOLKIT.translate("library.missing.short");
                out.add(new DropPicker.Entry(r.id(), r.name(), note, r.learned() > 0, List.of(modName(r.id()))));
            }
            libraryEntries = out;
        }
        return libraryEntries;
    }

    private boolean hasItem() {
        return !tile.items.getStackInSlot(EnchanterTile.TARGET_SLOT).isEmpty();
    }

    /** "Library: 23 of 41 learned". */
    private Component libraryTitle() {
        int known = 0;
        List<EnchanterView.LibraryRow> rows = source().library();
        for (EnchanterView.LibraryRow r : rows) if (r.learned() > 0) known++;
        return TOOLKIT.translate("library.title", known, rows.size());
    }

    private List<Component> libraryTip() {
        List<Component> t = new ArrayList<>(tip("library"));
        if (!learns()) { // #602: nothing to list on a tier that learns no books
            t.add(cannotLearn());
            return t;
        }
        t.add(libraryTitle().copy().withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    /** A library row's tooltip: the name, what it does, learned or not, the vanilla max, rarity, fits the item, the mod. */
    private List<Component> libraryRowTip(String id) {
        EnchanterView.LibraryRow r = libraryRow(id);
        if (r == null) return List.of();
        List<Component> t = new ArrayList<>();
        t.add(r.name());
        t.addAll(wrap(description(r.id()), ChatFormatting.GRAY));
        t.add(r.learned() > 0 ? TOOLKIT.translate("library.learned", levelText(r.learned())).withStyle(ChatFormatting.LIGHT_PURPLE)
                : TOOLKIT.translate("library.missing").withStyle(ChatFormatting.GRAY));
        t.add(TOOLKIT.translate("library.max", levelText(r.vanillaMax())).withStyle(ChatFormatting.GRAY));
        t.add(TOOLKIT.translate("tip.rarity", TOOLKIT.translate("rarity." + EnchantText.rarity(r.weight())), r.weight()).withStyle(ChatFormatting.GRAY));
        if (hasItem()) t.add(TOOLKIT.translate(r.fits() ? "library.row_fits" : "library.row_no_fit").withStyle(ChatFormatting.GRAY));
        t.add(TOOLKIT.translate("tip.mod", modName(r.id())).withStyle(ChatFormatting.BLUE));
        if (r.learned() > 0) t.add(TOOLKIT.translate("list.click").withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    // ------------------------------------------------------------------ the drop-down list (#433)

    private @Nullable EnchanterView.Pick byId(String id) {
        for (EnchanterView.Pick k : picks()) if (k.id().equals(id)) return k;
        return null;
    }

    /** The list's rows, made again only when the view's list changes. */
    private List<DropPicker.Entry> entries() {
        List<EnchanterView.Pick> p = picks();
        if (p != lastPicks) {
            lastPicks = p;
            List<DropPicker.Entry> out = new ArrayList<>(p.size());
            for (EnchanterView.Pick k : p) {
                Component note = !k.usable() ? TOOLKIT.translate(whyKey(k) + ".short") : k.current() > 0 ? levelText(k.current()) : null;
                out.add(new DropPicker.Entry(k.id(), k.name(), note, k.usable(), List.of(modName(k.id()))));
            }
            entries = out;
        }
        return entries;
    }

    /** The lang key (under the screen's) of why a grey row can't be raised. */
    private static String whyKey(EnchanterView.Pick k) {
        String w = k.why() == null ? "" : k.why();
        return switch (w) {
            case EnchanterRules.CONFLICT -> "why.conflict";
            case EnchanterRules.AT_CAP -> "why.at_cap";
            case EnchanterRules.BLOCKED -> "why.blocked";
            case EnchanterRules.TOO_MANY -> "why.too_many"; // #602
            default -> "why.not_offered";
        };
    }

    /** Why a grey row can't be raised, in full. */
    private MutableComponent why(EnchanterView.Pick k) {
        String key = whyKey(k);
        return switch (key) {
            case "why.conflict" -> TOOLKIT.translate(key, k.clash() == null ? Component.literal("?") : k.clash());
            case "why.at_cap" -> TOOLKIT.translate(key, levelText(k.cap()));
            case "why.blocked" -> TOOLKIT.translate(key, levelText(k.vanillaMax()));
            case "why.too_many" -> TOOLKIT.translate(key, EnchanterLogic.maxEnchantments(tile.tuning(), tile.tier()));
            default -> TOOLKIT.translate(key);
        };
    }

    /** The name of the mod an enchantment comes from ("Minecraft"); its namespace when the mod list can't say. */
    static String modName(String id) {
        String ns = EnchantText.namespace(id);
        try {
            ModList mods = ModList.get();
            if (mods == null) return ns;
            return mods.getModContainerById(ns).map(m -> m.getModInfo().getDisplayName()).orElse(ns);
        } catch (RuntimeException e) {
            return ns;
        }
    }

    /** What the enchantment does: DA's own text, else the common key a mod gives, else "No description". */
    static Component description(String id) {
        Language lang = Language.getInstance();
        String own = EnchantText.ownKey(id), common = EnchantText.commonKey(id);
        if (lang.has(own)) return Component.translatable(own);
        if (lang.has(common)) return Component.translatable(common);
        return TOOLKIT.translate("desc.none");
    }

    /** {@code c} split to lines {@link #TIP_W} px wide, in {@code style}. */
    private static List<Component> wrap(Component c, ChatFormatting style) {
        List<Component> out = new ArrayList<>();
        for (FormattedText line : UiFont.current().getSplitter().splitLines(c, TIP_W, Style.EMPTY))
            out.add(Component.literal(line.getString()).withStyle(style));
        return out;
    }

    /**
     * An enchantment's tooltip (a list row and the picked name): the name, what it does, why it can't be raised here
     * (grey rows), the level on the item, the vanilla max and this tier's cap, the rarity, the cost of each level still
     * to come on this tier, and the mod it comes from.
     */
    private List<Component> enchTip(EnchanterView.Pick k) {
        List<Component> t = new ArrayList<>();
        t.add(k.name());
        t.addAll(wrap(description(k.id()), ChatFormatting.GRAY));
        if (!k.usable()) t.add(why(k).withStyle(ChatFormatting.RED));
        if (k.current() > 0) t.add(TOOLKIT.translate("tip.on", levelText(k.current())).withStyle(ChatFormatting.GRAY));
        t.add(TOOLKIT.translate("tip.max", levelText(k.vanillaMax()), levelText(k.cap())).withStyle(ChatFormatting.GRAY));
        t.add(TOOLKIT.translate("tip.rarity", TOOLKIT.translate("rarity." + EnchantText.rarity(k.weight())), k.weight())
                .withStyle(ChatFormatting.GRAY));
        if (k.learned() > 0) t.add(TOOLKIT.translate("tip.learned", levelText(k.learned())).withStyle(ChatFormatting.LIGHT_PURPLE));
        else if (learns()) t.add(TOOLKIT.translate("tip.not_learned").withStyle(ChatFormatting.GRAY)); // #602: no "teach it a book" on Drake
        if (others(k) > 0) t.add(TOOLKIT.translate("tip.work", others(k), EnchanterLogic.workPercent(tile.tuning(), others(k)) - 100)
                .withStyle(ChatFormatting.GRAY));
        int from = k.current() + 1;
        if (from > k.cap()) t.add(TOOLKIT.translate("tip.cost.none").withStyle(ChatFormatting.GRAY));
        else {
            t.add(TOOLKIT.translate("tip.cost").withStyle(ChatFormatting.GRAY));
            EnchanterLogic.Tuning u = tile.tuning();
            int last = Math.min(k.cap(), from + COST_ROWS - 1);
            for (int l = from; l <= last; l++) {
                EnchanterLogic.Cost c = EnchanterLogic.atTier(u, tile.tier(), EnchanterLogic.stepCost(u, l, k.vanillaMax(), k.weight(), l <= k.learned(), others(k)));
                t.add(TOOLKIT.translate("tip.cost.row", levelText(l), NumberFormat.shortNum(c.op()), NumberFormat.shortNum(c.xp()))
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            if (last < k.cap()) t.add(TOOLKIT.translate("tip.cost.more", levelText(k.cap())).withStyle(ChatFormatting.DARK_GRAY));
        }
        t.add(TOOLKIT.translate("tip.mod", modName(k.id())).withStyle(ChatFormatting.BLUE));
        return t;
    }

    private void slot(GuiElement<?> root, FlatSlots flat, ContainerScreenAccess<EnchanterMenu> access,
                      com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup group, int x, String name) {
        GuiSlots s = flat.add(GuiSlots.singleSlot(root, access, group, 0)).setTooltip(() -> slotTip(name));
        Constraints.placeInside(s, root, Constraints.LayoutPos.TOP_LEFT, x, SLOTS_Y);
    }

    private void label(GuiElement<?> root, int x, int w, String name) {
        place(new GuiText(root, () -> TOOLKIT.translate(name)).setTextColour(GuiToolkit.Palette.BG::text).setShadow(false)
                .setAlignment(Align.LEFT).setTrim(true).setTooltip(() -> slotTip(name)), root, x, SLOTS_Y + 5, w, 9);
    }

    /** A slot's or label's tooltip; #602: the Book slot on a tier that learns no books adds why Learn book is grey. */
    private List<Component> slotTip(String name) {
        if (!name.equals("book") || learns()) return tip(name);
        List<Component> t = new ArrayList<>(tip(name));
        t.add(cannotLearn());
        return t;
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> root, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(root.get(LEFT), x)).constrain(TOP, relative(root.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    /** A control's tooltip: its name, then what it does in grey. */
    private static List<Component> tip(String name) {
        return List.of(TOOLKIT.translate(name), TOOLKIT.translate(name + ".info").withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ labels

    private Component pickLabel() {
        EnchanterView.Pick k = picked();
        return k == null ? TOOLKIT.translate("pick.none") : k.name();
    }

    private List<Component> pickTip() {
        EnchanterView.Pick k = picked();
        List<Component> t = k == null ? new ArrayList<>(tip("pick")) : enchTip(k);
        if (k != null) t.add(TOOLKIT.translate("pick.info").withStyle(ChatFormatting.GRAY));
        t.add(TOOLKIT.translate("pick.count", usable().size()).withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    private Component levelLabel() {
        EnchanterView.Pick k = picked();
        if (k == null) return Component.literal("-");
        return k.current() > 0 ? TOOLKIT.translate("level.from", levelText(k.current()), levelText(level(k))) : levelText(level(k));
    }

    private Component capText() {
        EnchanterView.Pick k = picked();
        return k == null ? Component.empty() : TOOLKIT.translate("level.cap", levelText(k.cap()));
    }

    private List<Component> levelTip() {
        List<Component> t = new ArrayList<>(tip("level"));
        EnchanterView.Pick k = picked();
        if (k != null) t.add(TOOLKIT.translate("level.limits", levelText(k.vanillaMax()), levelText(k.cap())).withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    private List<StatRows.Row> cardRows() {
        List<StatRows.Row> rows = new ArrayList<>();
        EnchanterView.Pick k = picked();
        EnchanterJob job = tile.job();
        if (job.active()) {
            rows.add(StatRows.row(TOOLKIT.translate("row.paid"), TOOLKIT.translate("paid.value", NumberFormat.shortNum(job.paid()),
                    NumberFormat.shortNum(job.total()), job.percent())));
        } else if (k == null) {
            rows.add(StatRows.row(TOOLKIT.translate("row.cost"), TOOLKIT.translate("cost.none")));
        } else {
            EnchanterLogic.Cost c = cost(k);
            rows.add(StatRows.row(TOOLKIT.translate("row.cost"), TOOLKIT.translate("cost.value", NumberFormat.shortNum(c.op()),
                    freeXp() ? TOOLKIT.translate("xp.free") : c.xp() <= 0 ? TOOLKIT.translate("xp.learned")
                            : TOOLKIT.translate("xp.value", NumberFormat.shortNum(c.xp())))));
        }
        long pts = playerPoints();
        rows.add(StatRows.row(TOOLKIT.translate("row.xp"), pts < 0 ? Component.literal("-")
                : TOOLKIT.translate("xp.have", NumberFormat.shortNum(pts), XpMath.wholeLevels(pts))));
        EnchanterView.MergeView m = source().merge();
        rows.add(StatRows.row(TOOLKIT.translate("row.merge"), m == null ? TOOLKIT.translate("merge.none")
                : m.changes() == 0 ? TOOLKIT.translate("merge.nothing")
                : TOOLKIT.translate("merge.value", m.changes(), NumberFormat.shortNum(m.cost().op()), NumberFormat.shortNum(m.cost().xp()))));
        return rows;
    }

    private List<Component> enchantTip() {
        if (tile.working()) {
            List<Component> t = new ArrayList<>(tip("cancel"));
            List<Component> p = progressTip();
            t.addAll(p.subList(1, p.size()));
            return t;
        }
        List<Component> t = new ArrayList<>(tip("enchant"));
        EnchanterView.Pick k = picked();
        if (k != null) {
            EnchanterLogic.Cost c = cost(k);
            t.add(TOOLKIT.translate("enchant.what", k.name().copy().append(" ").append(levelText(level(k))),
                    NumberFormat.shortNum(c.op()), NumberFormat.shortNum(c.xp())).withStyle(ChatFormatting.DARK_GRAY));
        }
        return t;
    }

    private List<Component> mergeTip() {
        List<Component> t = new ArrayList<>(tip("merge"));
        EnchanterView.MergeView m = source().merge();
        if (m != null && m.skipped() > 0) t.add(TOOLKIT.translate("merge.skipped", m.skipped()).withStyle(ChatFormatting.DARK_GRAY));
        if (tile.working()) t.add(TOOLKIT.translate("busy").withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    /** #434: how many enchantments the book in the Book slot would teach or raise (0: none, or a merge holds the book). */
    private int teaches() {
        if (!tile.slotFree(EnchanterTile.BOOK_SLOT)) return 0;
        var book = tile.items.getStackInSlot(EnchanterTile.BOOK_SLOT);
        if (book.isEmpty()) return 0;
        EnchanterLibrary lib = tile.library();
        return lib.raisedIn(lib.learnAll(EnchanterRules.teaches(book)));
    }

    /** #602: may this tier learn books (Drake can't)? */
    private boolean learns() {
        return EnchanterLogic.learnsBooks(tile.tuning(), tile.tier());
    }

    /**
     * #602: the gold line on Library, Learn book, the Book slot, Auto and Add when this tier learns no books: "The Drake
     * Enchanter can't learn books ... Wyvern and up can", the lowest learning tier read from the config.
     */
    private Component cannotLearn() {
        int from = EnchanterLogic.lowestLearningTier(tile.tuning());
        Component here = tierWord(tile.tier());
        return (from < 0 ? TOOLKIT.translate("books.cannot.none", here) : TOOLKIT.translate("books.cannot", here, tierWord(from)))
                .withStyle(ChatFormatting.GOLD);
    }

    private static Component tierWord(int tier) {
        return Component.translatable("tier.draconicascension.injector." + EnchanterLogic.TIER_NAMES[EnchanterLogic.tierOf(tier)]);
    }

    private List<Component> learnTip() {
        List<Component> t = new ArrayList<>(tip("learn"));
        if (!learns()) {
            t.add(cannotLearn());
            return t;
        }
        int n = teaches();
        boolean book = !tile.items.getStackInSlot(EnchanterTile.BOOK_SLOT).isEmpty();
        t.add((n > 0 ? TOOLKIT.translate("learn.what", n) : TOOLKIT.translate(book ? "learn.nothing" : "learn.no_book"))
                .withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    /** #434: the progress bar's tooltip: what the job makes, and how much is paid. */
    private List<Component> progressTip() {
        EnchanterJob j = tile.job();
        List<Component> t = new ArrayList<>();
        t.add(TOOLKIT.translate("progress"));
        if (!j.active()) return t;
        t.add(TOOLKIT.translate("progress.what", jobName(j)).withStyle(ChatFormatting.GRAY));
        t.add(TOOLKIT.translate("paid.value", NumberFormat.shortNum(j.paid()), NumberFormat.shortNum(j.total()), j.percent())
                .withStyle(ChatFormatting.GRAY));
        t.add(TOOLKIT.translate("progress.info").withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    /** "Sharpness VI" for an enchant job, "the book merge" for a merge. */
    private Component jobName(EnchanterJob j) {
        if (j.kind() == EnchanterJob.MERGE) return Component.translatable("msg.draconicascension.enchanter.merge_job");
        EnchanterView.Pick k = byId(j.id());
        Component name = k != null ? k.name() : Component.literal(j.id());
        return name.copy().append(" ").append(levelText(j.level()));
    }

    // ------------------------------------------------------------------ actions

    private void enchant() {
        if (tile.working()) {
            tile.requestCancel();
            return;
        }
        EnchanterView.Pick k = picked();
        if (k == null) return;
        tile.requestEnchant(k.id(), level(k));
        pickedLevel = 0;
    }

    private void merge() {
        tile.requestMerge();
    }

    private void learn() {
        tile.requestLearn();
    }

    // ------------------------------------------------------------------ status

    /** What to do next, or the server's last reply for a few seconds after it arrives. */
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
        return hint();
    }

    private MutableComponent hint() {
        EnchanterJob job = tile.job();
        // #435: redstone control (or the master switch) holds the job / Auto
        if (job.active() || tile.auto.get()) {
            // #482: "Off (Always off)" or "Waiting for redstone (needs a signal)"; the master switch keeps its own line.
            // #488: the Control is asked first (the same mode and signal as its tab and panel), so they always agree
            MutableComponent idle = control == null ? null : control.idleLine();
            if (idle != null) return idle;
            if (!EnchanterConfig.enabled()) return StatusBox.paint(TOOLKIT.translate("state.off"), StatusState.STOPPED);
        }
        if (job.active()) return tile.opStorage.getOPStored() <= 0
                ? StatusBox.paint(TOOLKIT.translate("state.waiting_power", job.percent()), StatusState.WAITING)
                : StatusBox.paint(TOOLKIT.translate("state.working", job.percent()), StatusState.WORKING);
        if (tile.items.getStackInSlot(EnchanterTile.TARGET_SLOT).isEmpty())
            return StatusBox.paint(TOOLKIT.translate(tile.auto.get() ? "state.auto_wait" : "state.no_item"), StatusState.WAITING);
        EnchanterView.Pick k = picked();
        if (k == null) {
            EnchanterView.MergeView m = source().merge();
            if (m != null && m.changes() > 0) return StatusBox.paint(TOOLKIT.translate("state.merge_ready"), StatusState.WORKING);
            return StatusBox.paint(TOOLKIT.translate("state.nothing"), StatusState.WAITING);
        }
        EnchanterLogic.Cost c = cost(k);
        long pts = playerPoints();
        if (!freeXp() && pts >= 0 && pts < c.xp()) return StatusBox.paint(TOOLKIT.translate("state.no_xp"), StatusState.WAITING);
        if (c.op() > tile.opStorage.getOPStored()) return StatusBox.paint(TOOLKIT.translate("state.ready_slow"), StatusState.WORKING);
        return StatusBox.paint(TOOLKIT.translate("state.ready"), StatusState.WORKING);
    }

    private List<Component> statusTip() {
        return List.of(statusRow(), TOOLKIT.translate("hint").withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ Info

    private List<Component> infoLines() {
        return List.of(Component.translatable("tooltip.draconicascension.enchanter.what"), TOOLKIT.translate("info.text"), TOOLKIT.translate("info.auto"));
    }

    private List<StatRows.Row> infoStats() {
        EnchanterLogic.Tuning u = tile.tuning();
        int t = tile.tier();
        List<StatRows.Row> rows = new ArrayList<>();
        rows.add(StatRows.row(TOOLKIT.translate("info.cap"), u.bonus()[t] > 0 ? TOOLKIT.translate("info.cap.value", u.bonus()[t])
                : TOOLKIT.translate("info.cap.vanilla")));
        rows.add(StatRows.row(TOOLKIT.translate("info.unit"), TOOLKIT.translate("info.unit.value",
                NumberFormat.shortNum(EnchanterLogic.atTier(u, t, new EnchanterLogic.Cost(u.baseOp(), 0)).op())))); // #602: the tier's price
        rows.add(StatRows.row(TOOLKIT.translate("info.xp"), TOOLKIT.translate("info.xp.value", NumberFormat.shortNum(u.xpPerUnit()))));
        rows.add(StatRows.row(TOOLKIT.translate("info.steep"), TOOLKIT.translate("info.steep.value", u.steep())));
        rows.add(StatRows.row(TOOLKIT.translate("info.work"), TOOLKIT.translate("info.work.value", u.workPercent())));
        if (EnchanterLogic.learnsBooks(u, t)) {
            rows.add(StatRows.row(TOOLKIT.translate("info.learned"), TOOLKIT.translate("info.learned.value", u.learnedPercent())));
            rows.add(StatRows.row(TOOLKIT.translate("info.library"), TOOLKIT.translate("info.library.value", tile.library().size())));
        } else { // #602 (Drake): no learning; the enchantment limit in its place
            int max = EnchanterLogic.maxEnchantments(u, t);
            rows.add(StatRows.row(TOOLKIT.translate("info.most"), max > 0 ? TOOLKIT.translate("info.most.value", max) : TOOLKIT.translate("info.most.none")));
            rows.add(StatRows.row(TOOLKIT.translate("info.learns"), TOOLKIT.translate("info.learns.no")));
        }
        rows.add(StatRows.row(TOOLKIT.translate("info.merge"), TOOLKIT.translate("info.merge.value", u.mergePercent())));
        rows.add(StatRows.row(TOOLKIT.translate("info.treasure"), TOOLKIT.translate(u.allowTreasure() ? "info.yes" : "info.no")));
        rows.add(StatRows.row(TOOLKIT.translate("info.buffer"), Component.literal(NumberFormat.op(u.buffer()[t]))));
        rows.add(StatRows.row(TOOLKIT.translate("info.input"), Component.literal(NumberFormat.opt(u.input()[t]))));
        return rows;
    }

    public static class Screen extends DaContainerScreen<EnchanterMenu> {
        public Screen(EnchanterMenu menu, Inventory inv, Component title) {
            this(menu, inv, title, EnchanterView.live(menu.tile));
        }

        private final EnchanterScreen provider;

        public Screen(EnchanterMenu menu, Inventory inv, Component title, EnchanterView.Source source) {
            this(menu, inv, title, new EnchanterScreen(source));
        }

        private Screen(EnchanterMenu menu, Inventory inv, Component title, EnchanterScreen provider) {
            super(menu, inv, provider);
            this.provider = provider;
            getModularGui().setGuiTitle(title);
        }

        /** #433, screen export only: the drop-down list open under the name, {@code search} typed in its box. */
        public void exportPicker(String search) {
            provider.picker.exportOpen(CARD_X + 15, PICK_Y + 17, search);
        }

        /** #434, screen export only: the library view open, "Fits item" on or off. */
        public void exportLibrary(boolean fits) {
            provider.libraryFits = fits;
            provider.libraryPicker.exportOpen(CARD_X + 15, SLOTS_Y + 18, "");
        }

        /** #465, screen export only: the Add picker open under the Settings window's Add button (open Settings first). */
        public void exportAdd() {
            if (provider.addButton != null) provider.addPicker.exportOpenBelow(provider.addButton);
        }
    }
}

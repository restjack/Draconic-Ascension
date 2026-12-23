package dev.restjack.draconicascension.quarry.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.gadget.client.GadgetView;
import dev.restjack.draconicascension.quarry.QuarryOp;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryFlatten;
import dev.restjack.draconicascension.quarry.QuarryMath.Spec;
import dev.restjack.draconicascension.quarry.QuarryMenu;
import dev.restjack.draconicascension.quarry.QuarryModuleGuide;
import dev.restjack.draconicascension.quarry.QuarryModules;
import dev.restjack.draconicascension.quarry.QuarryRestoreSettings;
import dev.restjack.draconicascension.quarry.QuarrySides;
import dev.restjack.draconicascension.quarry.Quarries;
import dev.restjack.draconicascension.ui.MultiblockSides;
import dev.restjack.draconicascension.ui.SidesLayout;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.quarry.QuarryInfo;
import dev.restjack.draconicascension.quarry.QuarryInfoText;
import dev.restjack.draconicascension.quarry.QuarryPower;
import dev.restjack.draconicascension.quarry.QuarryVolume;
import dev.restjack.draconicascension.quarry.QuarryFrame;
import dev.restjack.draconicascension.quarry.QuarryJobCard;
import dev.restjack.draconicascension.quarry.QuarrySpecs;
import net.minecraft.nbt.CompoundTag;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.NumberBox;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.NumberInput;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.UiFont;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;
import static dev.restjack.draconicascension.quarry.QuarryMath.State;

/**
 * Quarry Controller screen (#511), flat look like the Laser Drill and Shield settings: the energy bar on the left, the
 * pages, Start and Add to queue under Setup, Start / Stop / Cancel job / Restore under Jobs (#534), and a soft status box
 * (the state, or the reply to a button).
 * <ul>
 *   <li><b>Setup</b> (part 2): the mode pill (Lane / Box / Tunnel) and its rows. Lane: direction, "stop after" chunks,
 *       depth to Y. Box: the side it sits on, its size (width x length x height, typed), top Y, depth (its bottom
 *       Y) and the presets (Flatten, Basement, Clear sky). Tunnel: direction, size (3 to 9), length in
 *       blocks, its floor Y, floor and lights. Then the Show area in world toggle (the see-through outline,
 *       {@link QuarryPreview}), Mine (Everything or Drain only, #516, #575) and the estimate:
 *       chunks against the cap, blocks, energy and time.</li>
 *   <li><b>Jobs</b> (#534, Job and Queue in one): a card by state (running: name, progress and time left, chunk,
 *       power, warnings; done: the summary; idle: what waits), the Up next list (estimates, up / down / remove, a click
 *       loads a job into Setup for editing) and the map with its legend. Stopped at a find, Start reads Continue.</li>
 *   <li><b>Modules</b> (part 4a): a row per module slot (Creative: per built-in module) with its cost, On / Off and Take
 *       out; the Filter's boxes with Copy from drill; what the active modules add to a block. Modules go in by using them
 *       on the controller.</li>
 * </ul>
 * The side column: Settings (the look), Quarry settings and Info (what it does, the tier's numbers, the guide page).
 * The setup can change only while no job is set (Cancel job first); Add to queue adds the setup to the queue at any time.
 */
public class QuarryScreen extends ContainerGuiProvider<QuarryMenu> {
    static final String P = "screen.draconicascension.quarry.";
    private static final GuiToolkit TK = new GuiToolkit("screen.draconicascension.quarry");
    /** Package-private for {@code QuarryJobLayoutTest} (constants: reading them loads no client class). */
    static final int W = 240, X = 26, PILL_X = 64, CW = W - 6 - X, ROW = SidePanel.ROW, TAB_LINE = 0xFF3A8FB7;
    static final String[] PAGES = {"setup", "jobs", "modules", "restore", "sides"};
    /** #517: Restore (the restore pass's settings) and Sides (the storage touching it, in 3D). #534: Job and Queue are one Jobs tab. */
    public static final int SETUP = 0, JOB = 1, MODULES = 2, RESTORE = 3, SIDES = 4;
    private static final int TAB_GAP = 2;
    /** Part 4a: a module row's height on the Modules page, and the most rows (Chaotic's 8 slots). */
    private static final int MOD_ROW = 13, MOD_ROWS = 8;
    /** #599: the room of a module row's words with the server's XP off (name and cost columns together). */
    static final int MOD_OFF_W = CW - 46;
    /** Part 4b: Creative's built-in modules, two columns of this many rows, this high. */
    private static final int CREATIVE_ROWS = 9, CREATIVE_ROW = 11;
    static final int TAB_Y = 15, PAGE_Y = 34, PREVIEW_Y = PAGE_Y + 6 * ROW, EST_Y = PREVIEW_Y + ROW + 1,
            BUTTONS_Y = EST_Y + 22, STATUS_Y = BUTTONS_Y + 20, H = STATUS_Y + 30;
    private static final long REPLY_MS = 3000;

    private QuarryTile tile;
    private Component flash;
    private long flashUntil;
    private int seenSeq = -1;
    private int page = -1;
    /** #515: the shared Control panel (the redstone Control), from its side tab. */
    private dev.restjack.draconicascension.ui.ControlPanel control;

    public QuarryScreen() {}

    /** Opens on this page (the export's shots). */
    QuarryScreen(int page) {
        this.page = page;
    }

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return FlatWindow.root(gui);
    }

    static MutableComponent tr(String key, Object... args) {
        return Component.translatable(P + key, args);
    }

    private void show(Component c) {
        flash = c;
        flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<QuarryMenu> screenAccess) {
        gui.initStandardGui(W, H);
        tile = screenAccess.getMenu().tile;
        if (page < 0) page = tile.jobOn.get() || tile.finished.get() ? JOB : SETUP;
        GuiElement<?> root = gui.getRoot();
        TK.createHeading(root, gui.getGuiTitle(), true);

        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        SideButtons side = SideButtons.of(TK, root, W, 16).flat(true);
        // #515: the shared Control tab; the signal is the strongest on the controller or a casing (the server reads it)
        control = side.control(dev.restjack.draconicascension.ui.ControlPanel.create(dev.restjack.draconicascension.ui.RedstoneControl.STANDARD,
                () -> tile.redstone.get(), this::stepRedstone, () -> tile.signal.get()).info(() -> List.of(tr("redstone.info"))));
        // #530: All modules, the module guide (a block's own button, so before Settings and Info)
        SidePanel guide = SidePanel.create("modules").flat(true), quarrySet = SidePanel.create("quarry_settings").flat(true);
        side.toggle(() -> dev.restjack.draconicascension.ui.UiIcons.Client.material(dev.restjack.draconicascension.ui.UiIcons.GUIDE), guide::isOpen,
                () -> List.of(tr("guide.button"), tr("guide.button.info").withStyle(ChatFormatting.GRAY)), () -> {
                    if (!guide.isOpen() && settings.isOpen()) settings.toggle();
                    if (!guide.isOpen() && info.isOpen()) info.toggle();
                    if (!guide.isOpen() && quarrySet.isOpen()) quarrySet.toggle();
                    guide.toggle();
                });
        // #535: the quarry's own settings (Alerts, Beacon, Keep structures and geodes, Sound volume), its own side button
        // (the gear opens the Look settings)
        side.toggle(() -> dev.restjack.draconicascension.ui.UiIcons.Client.material(dev.restjack.draconicascension.ui.UiIcons.TAB_ALERTS), quarrySet::isOpen,
                () -> List.of(tr("settings.button"), tr("settings.button.info").withStyle(ChatFormatting.GRAY)), () -> {
                    if (!quarrySet.isOpen() && settings.isOpen()) settings.toggle();
                    if (!quarrySet.isOpen() && info.isOpen()) info.toggle();
                    if (!quarrySet.isOpen() && guide.isOpen()) guide.toggle();
                    quarrySet.toggle();
                });
        // #582: the Job reports window (the last finished jobs' ores and totals), its own side button
        SidePanel reports = SidePanel.create("quarry_reports").flat(true);
        side.toggle(() -> dev.restjack.draconicascension.ui.UiIcons.Client.material(dev.restjack.draconicascension.ui.UiIcons.TAB_STATS), reports::isOpen,
                () -> List.of(tr("reports.button"), tr("reports.button.info").withStyle(ChatFormatting.GRAY)), reports::toggle);
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        var energyBar = TK.createEnergyBar(root, tile.energy);
        powerBar(energyBar.bar());
        energyBar.container().constrain(TOP, relative(root.get(TOP), 18)).constrain(LEFT, relative(root.get(LEFT), 6))
                .constrain(BOTTOM, relative(root.get(TOP), STATUS_Y - 4)).constrain(WIDTH, literal(14));

        // the page tabs
        for (int p = 0; p < PAGES.length; p++) {
            int pi = p;
            GuiButton b = FlatButton.tab(root, () -> pageName(pi, tabLayout().shortLabels()), () -> TAB_LINE).setToggleMode(() -> page == pi)
                    .setTooltip(() -> List.of(tr("page." + PAGES[pi]), tr("page." + PAGES[pi] + ".info").withStyle(ChatFormatting.GRAY)))
                    .onPress(() -> page = pi);
            // #517: six tabs, each as wide as its label needs (TabWidths, #324)
            b.constrain(LEFT, relative(root.get(LEFT), () -> (double) (X + tabLayout().x(pi, TAB_GAP)))).constrain(TOP, relative(root.get(TOP), TAB_Y))
                    .constrain(WIDTH, com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.dynamic(() -> (double) tabLayout().widths()[pi]))
                    .constrain(HEIGHT, literal(15));
        }

        buildSetup(group(root, () -> page == SETUP));
        buildJob(group(root, () -> page == JOB));
        buildModules(group(root, () -> page == MODULES));
        buildRestore(group(root, () -> page == RESTORE)); // #517
        buildSides(group(root, () -> page == SIDES));

        buildButtons(root); // #534: only Setup and Jobs have buttons
        place(SoftStatus.create(root, this::statusRow, this::secondLine).setTooltip(this::statusTip), root, 6, STATUS_Y, W - 12, 24);

        control.attach(this::show); // #515: after the screen's own parts, before the Settings and Info windows
        // #530: the All modules window (under Settings and Info, which open over it)
        QuarryModuleGuideWindow.build(guide.attach(TK, root, W - 8, H - 8, this::show), tile, W - 16);
        buildQuarrySettings(quarrySet.attach(TK, root, QuarrySettingsLayout.W, QuarrySettingsLayout.H, this::show)); // #535
        QuarryReportView.build(reports.attach(TK, root, QuarryReportView.W, QuarryReportView.H, this::show), tile, this::describe,
                QuarryReportView.W - 8); // #582
        // last: the windows lie over everything
        int setW = 170;
        GuiElement<?> sb = settings.attach(TK, root, setW, SidePanel.TITLE + 13 + SidePanel.ROW + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, setW - 10, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        info.stats(this::infoStats).guide("crystal_quarry")
                .info(TK, root, 200, 0, this::infoLines, Palette.BG::text, this::show);
    }

    /**
     * #519: the energy bar. Creative uses no power: a full bar that says "Creative: free". Other tiers: the store's own
     * tooltip (capacity, stored, I/O with Shift) and the live draw in OP a tick.
     */
    private void powerBar(com.brandon3055.brandonscore.client.gui.modular.elements.GuiEnergyBar bar) {
        if (QuarryMath.creative(tile.tier())) {
            bar.setEnergy(() -> 1L).setCapacity(() -> 1L);
            bar.setToolTipFormatter((e, c) -> List.of(tr("power.creative"), tr("power.creative.info").withStyle(ChatFormatting.GRAY)));
            return;
        }
        var base = com.brandon3055.brandonscore.client.gui.modulargui.ShaderEnergyBar.opEnergyFormatter(tile.energy);
        bar.setToolTipFormatter((e, c) -> {
            List<Component> l = new ArrayList<>(base.apply(e, c));
            l.add(tr("power.draw", QuarryOp.fullOpt(tile.drawNow())).withStyle(ChatFormatting.GOLD));
            l.add(tr("power.draw.info").withStyle(ChatFormatting.GRAY));
            return l;
        });
    }

    /**
     * #520 option 4: the Jobs tab's power line, the level the Remote and Jade show too: "Power Low: 3.1k OP/t, 2k in";
     * Creative: "Power: Creative: free".
     */
    private MutableComponent powerLine() {
        if (QuarryMath.creative(tile.tier())) return tr("card.power", tr("power.creative"));
        return QuarryInfoText.powerLine(powerLevel(), tile.screen.powerStatus());
    }

    /** #520 option 4: OK, Low or None now. */
    private QuarryPower.Level powerLevel() {
        return QuarryPower.level(tile.stateNow(), tile.screen.powerStatus());
    }

    /** #520 option 4: the card tooltip's power lines: the level, the draw and a block's cost, the input, the store and how long it lasts. */
    private void powerTip(List<Component> l) {
        if (QuarryMath.creative(tile.tier())) return;
        QuarryPower.Status st = tile.screen.powerStatus();
        l.add(powerLine());
        l.add(tr("power.status.use", QuarryOp.fullOpt(st.use()), QuarryOp.fullOp(tile.jobOn.get() ? tile.costNow.get() : 0)).withStyle(GadgetView.value()));
        l.add(tr("power.status.in", QuarryOp.fullOpt(st.in())).withStyle(GadgetView.value()));
        l.add(tr("power.status.store", QuarryOp.fullOp(st.stored()), QuarryOp.fullOp(st.cap())).withStyle(GadgetView.value()));
        long lasts = st.lasts();
        l.add((lasts < 0 ? tr("power.status.steady") : tr("power.status.lasts", NumberFormat.duration(lasts))).withStyle(ChatFormatting.GOLD));
        Component slow = QuarryInfoText.slowLine(st); // #520 options 5 and 6
        if (slow != null) l.add(slow);
        if (st.capOpt() > 0 && !st.capped()) l.add(tr("power_cap.tip.not_reached", QuarryOp.fullOpt(st.capOpt())).withStyle(ChatFormatting.AQUA));
        if (st.capOpt() > 0) l.add(tr("power_cap.store").withStyle(ChatFormatting.GRAY));
        if (tile.autoThrottle.get() && !st.slowed()) l.add(tr("throttle.tip.on").withStyle(ChatFormatting.GRAY));
        l.add(tr("power.status.info", NumberFormat.duration(QuarryFrame.LOW_SECONDS)).withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ Modules (part 4a)

    /**
     * The Modules page: a row per slot (Creative: per built-in module), each with its cost and an On / Off switch, and
     * Take out for a fitted one; the Filter's boxes with Copy from drill; what all active modules add to a block.
     */
    private void buildModules(GuiElement<?> g) {
        SidePanel.flatHeading(g, X, PAGE_Y, CW, Component.empty());
        place(text(g, this::modulesHeading).setTooltip(this::modulesTip), g, X, PAGE_Y + 2, CW, 9);
        boolean creative = QuarryModules.builtIn(tile.tier());
        int rows = creative ? QuarryModules.Kind.used().size() : MOD_ROWS;
        for (int i = 0; i < rows; i++) {
            int ri = i;
            GuiElement<?> row = group(g, () -> ri < modRows());
            GuiElement<?> filled = group(row, () -> modFit(ri) != null);
            if (creative) { // part 4b: every built-in module in two columns of 9, an On / Off switch each (all free)
                int colW = (CW - 4) / 2, x = X + (i / CREATIVE_ROWS) * (colW + 4), y = PAGE_Y + 13 + (i % CREATIVE_ROWS) * CREATIVE_ROW;
                place(text(row, () -> modName(ri)).setTooltip(() -> modTip(ri)), row, x, y + 1, colW - 28, 9);
                place(FlatButton.create(filled, () -> onOff(modOn(ri))).setTooltip(() -> modTip(ri)).onPress(() -> {
                    QuarryModules.Fit f = modFit(ri);
                    if (f != null) tile.requestSwitchModule(f.kind(), !modOn(ri));
                }), filled, x + colW - 26, y, 26, 10);
                continue;
            }
            int y = PAGE_Y + 13 + i * MOD_ROW;
            GuiElement<?> words = group(row, () -> !xpOffRow(ri)), offWords = group(row, () -> xpOffRow(ri));
            place(text(words, () -> modName(ri)).setTooltip(() -> modTip(ri)), words, X, y + 2, CW - 100, 9);
            place(text(words, () -> modCost(ri)).setTooltip(() -> modTip(ri)), words, X + CW - 98, y + 2, 52, 9);
            // #599: an XP Collector on a server with XP off: "XP off on this server" (grey; its tooltip names it), no OP/t
            place(text(offWords, () -> tr("module.xp_collector.server_off").withStyle(ChatFormatting.GRAY))
                    .setTooltip(() -> modTip(ri)), offWords, X, y + 2, MOD_OFF_W, 9);
            place(FlatButton.create(filled, () -> onOff(modOn(ri))).setTooltip(() -> modTip(ri)).onPress(() -> {
                QuarryModules.Fit f = modFit(ri);
                if (f != null) tile.requestSwitchModule(f.kind(), !modOn(ri));
            }), filled, X + CW - 44, y, 26, 11);
            GuiElement<?> take = group(row, () -> modFit(ri) != null);
            place(FlatButton.create(take, () -> UiFont.pixel("x")).setTooltip(() -> List.of(tr("module.take"), tr("module.take.info").withStyle(ChatFormatting.GRAY)))
                    .onPress(() -> tile.requestTakeModule(ri)), take, X + CW - 15, y, 13, 11);
        }
        int fy = PAGE_Y + 13 + MOD_ROWS * MOD_ROW + 2;
        place(text(g, this::filterLine).setTooltip(this::filterTip), g, X, fy + 3, CW - 126, 9);
        place(FlatButton.create(g, () -> tr("module.trash.button", onOff(tile.trashOn()))).setTooltip(this::trashTip) // #580
                .onPress(() -> tile.requestTrash(!tile.trashOn())), g, X + CW - 124, fy, 50, 13);
        place(FlatButton.create(g, () -> tr("module.filter.copy")).setTooltip(this::filterTip).onPress(tile::requestCopyFilter), g, X + CW - 72, fy, 72, 13);
        place(text(g, this::modulesTotal).setTooltip(this::modulesTip), g, X, fy + 16, CW, 9);
        GuiElement<?> xpRow = group(g, this::xpShown); // #581: the XP tank
        place(text(xpRow, this::xpLine).setTooltip(this::xpTip), xpRow, X, fy + 31, CW - 52, 9);
        place(FlatButton.create(xpRow, () -> Component.translatable("ui.draconicascension.xp.take")).setTooltip(this::xpTip)
                .setDisabled(() -> tile.xp() <= 0).onPress(() -> tile.requestTakeXp(dev.restjack.draconicascension.ui.XpMath.levelsFor(
                        dev.restjack.draconicascension.ui.NumberBox.shift(), dev.restjack.draconicascension.ui.NumberBox.ctrl()))), xpRow, X + CW - 50, fy + 28, 50, 13);
    }

    /** Rows shown: the tier's slots, or every built-in module on Creative. */
    private int modRows() {
        return QuarryModules.builtIn(tile.tier()) ? QuarryModules.Kind.used().size() : Math.min(MOD_ROWS, QuarryModules.slots(tile.tier()));
    }

    private QuarryModules.@org.jetbrains.annotations.Nullable Fit modFit(int i) {
        List<QuarryModules.Fit> present = QuarryModules.present(tile.fitted(), tile.tier());
        return i < present.size() ? present.get(i) : null;
    }

    private boolean modOn(int i) {
        QuarryModules.Fit f = modFit(i);
        return f != null && tile.switchedModules().has(f.kind());
    }

    /** #554: the row's module is on and at work: an Extra Head past the Heads setting is on but not in use. */
    private boolean modWorks(int i) {
        QuarryModules.Fit f = modFit(i);
        if (f == null || !modOn(i)) return false;
        if (f.kind() == QuarryModules.Kind.XP_COLLECTOR) return tile.xpOn(); // #599: XP off on the server: it does nothing
        if (f.kind() != QuarryModules.Kind.EXTRA_HEAD) return true;
        List<QuarryModules.Fit> present = QuarryModules.present(tile.fitted(), tile.tier());
        int rank = 0;
        for (int k = 0; k < i && k < present.size(); k++) if (present.get(k).kind() == QuarryModules.Kind.EXTRA_HEAD) rank++;
        return rank < tile.activeModules().count(QuarryModules.Kind.EXTRA_HEAD);
    }

    /** #599: the row holds an XP Collector and this server has XP off. */
    private boolean xpOffRow(int i) {
        QuarryModules.Fit f = modFit(i);
        return f != null && f.kind() == QuarryModules.Kind.XP_COLLECTOR && !tile.xpOn();
    }

    static Component kindName(QuarryModules.Fit f) {
        MutableComponent c = tr("module." + f.kind().key);
        if (f.kind() == QuarryModules.Kind.FORTUNE) c.append(" ").append(Component.translatable("enchantment.level." + f.level()));
        else if (f.kind().stacks() && f.level() > 1) c.append(" ").append(tr("module.times", f.level())); // Creative's built-in stack
        return c;
    }

    private Component modName(int i) {
        QuarryModules.Fit f = modFit(i);
        if (f == null) return tr("module.empty").withStyle(ChatFormatting.DARK_GRAY);
        if (xpOffRow(i)) return kindName(f).copy().withStyle(ChatFormatting.GRAY); // #599: does nothing on this server
        return kindName(f);
    }

    /** #530 (#520 option 3): the row's live power, "+1.3k OP/t" at the speed it mines now; "-" while off or for Restore. */
    private Component modCost(int i) {
        QuarryModules.Fit f = modFit(i);
        if (f == null) return Component.empty();
        if (QuarryMath.creative(tile.tier())) return tr("free");
        if (!modWorks(i) || f.kind() == QuarryModules.Kind.RESTORE) return Component.literal("-").withStyle(ChatFormatting.DARK_GRAY);
        return Component.literal(QuarryModuleGuide.signed(modOpt(f), QuarryOp::opt));
    }

    /**
     * The row's OP a tick ({@link QuarryModuleGuide#rowOpt}): at the chunk being mined while a job runs, else near the
     * controller, at the speed and heads it has now.
     */
    private long modOpt(QuarryModules.Fit f) {
        int pct = QuarryModules.percent(tile.moduleCosts(), f.kind(), f.kind() == QuarryModules.Kind.FORTUNE ? f.level() : 1);
        return QuarryModuleGuide.rowOpt(pageBlockCost(), pct, 1, speedNow(), tile.activeHeads());
    }

    /**
     * #520 option 3: a block's cost without modules where it mines now: the chunk being mined while a job runs (its
     * distance fee), else next to the controller. With the modules' percent it is the quarry's own cost a block.
     */
    private long pageBlockCost() {
        int d = tile.jobOn.get() ? QuarryMath.distance(tile.chunkX.get() - (tile.getBlockPos().getX() >> 4), tile.chunkZ.get() - (tile.getBlockPos().getZ() >> 4)) : 0;
        return QuarryMath.cost(tuning(), tile.tier(), d);
    }

    /** Blocks a second a head mines with the active modules (#520 option 3: and a Chrono Crystal's speed-up). */
    private double speedNow() {
        return QuarryModuleGuide.headSpeed(tuning(), tile.tier(), tile.effects(), tile.activeModules(), tile.activeHeads(), tile.extraHeadPercent(),
                tile.chronoX.get());
    }

    // ------------------------------------------------------------------ #535: the quarry's settings window

    /**
     * The Quarry settings side window: Alerts (Off, Problems only, Problems + done), Beacon, Keep structures and geodes,
     * the Sound volume (#530's steps, picked straight; it was a button on the Modules page), #554's Heads, #584's
     * Access, #583's Show on map, #520's Auto-throttle, Power cap and Comparator.
     */
    private void buildQuarrySettings(GuiElement<?> b) {
        int lx = QuarrySettingsLayout.LABEL_W, sw = QuarrySettingsLayout.STRIP_W, row = SidePanel.ROW;
        place(text(b, () -> tr("alerts")).setTooltip(this::alertsTip), b, 0, 4, lx - 2, 9);
        List<Supplier<Component>> modes = new ArrayList<>();
        for (int k = 0; k < 3; k++) {
            int kk = k;
            modes.add(() -> tr("alerts." + kk));
        }
        place(new SegmentStrip(b, modes, () -> QuarryInfo.alertMode(tile.alertMode.get()), tile::requestAlerts, k -> alertsTip()), b, lx, 2, sw, 13);
        SidePanel.flatToggleRow(b, 0, row, () -> tile.beacon.get(), () -> tile.requestInfo(QuarryTile.INFO_BEACON, !tile.beacon.get()),
                tr("beacon"), () -> infoTip("beacon", tile.beacon.get()));
        SidePanel.flatToggleRow(b, 0, 2 * row, () -> tile.keepFinds.get(), () -> tile.requestInfo(QuarryTile.INFO_KEEP, !tile.keepFinds.get()),
                tr("keep"), () -> infoTip("keep", tile.keepFinds.get()));
        place(text(b, () -> tr("volume.label")).setTooltip(this::volumeTip), b, 0, 3 * row + 4, lx - 2, 9);
        List<Supplier<Component>> steps = new ArrayList<>();
        for (int v : QuarryVolume.STEPS) steps.add(() -> v == 0 ? tr("off") : tr("volume.step", v));
        place(new SegmentStrip(b, steps, this::volumeIndex, k -> tile.requestVolume(k - volumeIndex()), k -> volumeTip()), b, lx, 3 * row + 2, sw, 13);
        // #554: Heads, 1 up to the tier's most; the ones past what the Extra Heads give now are greyed
        place(text(b, () -> tr("heads.label")).setTooltip(this::headsTip), b, 0, 4 * row + 4, lx - 2, 9);
        List<Supplier<Component>> heads = new ArrayList<>();
        for (int n = 1; n <= QuarryMath.HEADS[tile.tier()]; n++) {
            int nn = n;
            heads.add(() -> Component.literal(Integer.toString(nn)));
        }
        place(new SegmentStrip(b, heads, () -> tile.activeHeads() - 1, k -> tile.requestHeads(k + 1), k -> headsTip())
                .usable(k -> k < tile.maxHeads()), b, lx, 4 * row + 2, sw, 13);
        buildAccessRow(b, lx, sw, QuarrySettingsLayout.ACCESS_ROW * row); // #584
        // #583: Show on map (JourneyMap): a waypoint and the job area's outline, coloured by state
        SidePanel.flatToggleRow(b, 0, QuarrySettingsLayout.MAP_ROW * row, () -> tile.showOnMap.get(),
                () -> tile.requestInfo(QuarryTile.INFO_MAP, !tile.showOnMap.get()), tr("worldmap"), () -> infoTip("worldmap", tile.showOnMap.get()));
        // #520 option 5: Auto-throttle (off by default): slows to the power coming in instead of stopping and starting
        SidePanel.flatToggleRow(b, 0, QuarrySettingsLayout.THROTTLE_ROW * row, () -> tile.autoThrottle.get(),
                () -> tile.requestAutoThrottle(!tile.autoThrottle.get()), tr("throttle"), this::throttleTip);
        buildCapRow(b, lx, QuarrySettingsLayout.CAP_ROW * row); // #520 option 6
        buildComparatorRow(b, QuarrySettingsLayout.COMPARATOR_ROW * row); // #520 option 8
    }

    /** #520 option 8: what a comparator reads: Job progress (the default) or Power store. */
    private void buildComparatorRow(GuiElement<?> b, int y) {
        int lx = QuarrySettingsLayout.CMP_LABEL_W;
        place(text(b, () -> tr("comparator.label")).setTooltip(this::comparatorTip), b, 0, y + 4, lx - 2, 9);
        List<Supplier<Component>> modes = new ArrayList<>();
        for (String k : dev.restjack.draconicascension.quarry.QuarryComparator.KEYS) modes.add(() -> tr("comparator." + k));
        place(new SegmentStrip(b, modes, () -> dev.restjack.draconicascension.quarry.QuarryComparator.load(tile.comparatorMode.get()),
                tile::requestComparatorMode, k -> comparatorTip()), b, lx, y + 2, QuarrySettingsLayout.CMP_STRIP_W, 13);
    }

    /** #520 option 8: the mode now and what it reads. */
    private List<Component> comparatorTip() {
        int m = dev.restjack.draconicascension.quarry.QuarryComparator.load(tile.comparatorMode.get());
        String k = dev.restjack.draconicascension.quarry.QuarryComparator.KEYS[m];
        return List.of(tr("comparator.name"), tr("comparator." + k).withStyle(ChatFormatting.WHITE),
                tr("comparator." + k + ".info").withStyle(ChatFormatting.GOLD), tr("comparator.info").withStyle(ChatFormatting.GRAY));
    }

    /** #520 option 6: the Power cap: "-", a typed box ("No cap", "20k"), "+" in steps of 1k OP/t, then what it does now. */
    private void buildCapRow(GuiElement<?> b, int lx, int y) {
        place(text(b, () -> tr("power_cap.label")).setTooltip(this::capTip), b, 0, y + 4, lx - 2, 9);
        int bw = QuarrySettingsLayout.CAP_BOX_W;
        place(FlatButton.create(b, () -> UiFont.pixel("-")).setTooltip(() -> capTip(-1)).onPress(() -> stepCap(-1)), b, lx, y + 2, 13, 12);
        var tf = NumberBox.create(TK, b, this::capSpec, () -> tile.powerCap.get(), this::capText, t -> {
            Component m = NumberBox.message(t, this::capText);
            if (t.ok()) tile.requestPowerCap(t.value());
            if (m != null) show(m);
        });
        FlatButton.flatten(tf);
        place(tf.container(), b, lx + 15, y + 2, bw, 12);
        tf.container().setTooltip(() -> {
            List<Component> l = new ArrayList<>(capTip());
            l.addAll(ScreenKit.hints(NumberInput.typeHints()));
            return l;
        });
        place(FlatButton.create(b, () -> UiFont.pixel("+")).setTooltip(() -> capTip(1)).onPress(() -> stepCap(1)), b, lx + 17 + bw, y + 2, 13, 12);
        int nx = lx + 33 + bw;
        place(text(b, this::capNote).setTooltip(this::capTip), b, nx, y + 4, QuarrySettingsLayout.BODY_W - nx, 9);
    }

    /** #520 option 6: steps of 1k OP/t (Shift 10k, Ctrl 100k, Ctrl+Shift 1M); "Unlimited" or 0 is no cap. */
    private NumberInput capSpec() {
        return NumberInput.numbers(0, QuarryTile.POWER_CAP_MAX).unit(1_000).suffix(" " + dev.restjack.draconicascension.ui.EnergyUnit.RATE_TOKEN).unlimited(0);
    }

    private void stepCap(int dir) {
        long now = tile.powerCap.get(), next = capSpec().next(now, dir, NumberBox.shift(), NumberBox.ctrl());
        if (next != now) tile.requestPowerCap(next);
    }

    /** The cap as the box shows it: "No cap" or "20k". */
    private String capText(long v) {
        return v <= 0 ? tr("power_cap.none").getString() : NumberFormat.shortNum(v);
    }

    /** After the box: "OP/t", and "· 40% speed" while it holds the quarry back. */
    private Component capNote() {
        if (tile.powerCap.get() <= 0) return Component.empty();
        QuarryPower.Status st = tile.screen.powerStatus();
        String unit = dev.restjack.draconicascension.ui.EnergyUnit.OP.rate(); // #519: the quarry's power is always in OP
        return st.capped() ? tr("power_cap.note.capped", unit, st.speed()) : tr("power_cap.note", unit);
    }

    private List<Component> capTip(int dir) {
        List<Component> l = new ArrayList<>(capTip());
        l.addAll(ScreenKit.hints(capSpec().hints(dir)));
        return l;
    }

    /** #520 option 6: the cap now, whether it holds the quarry back, what it does and does not do. */
    private List<Component> capTip() {
        long cap = tile.powerCap.get();
        QuarryPower.Status st = tile.screen.powerStatus();
        List<Component> l = new ArrayList<>(List.of(tr("power_cap.name"),
                (cap <= 0 ? tr("power_cap.none") : tr("power_cap.value", QuarryOp.fullOpt(cap))).withStyle(ChatFormatting.WHITE)));
        if (cap > 0) l.add((st.capped() ? tr("power_cap.capped", st.speed()) : tr("power_cap.not_reached")).withStyle(ChatFormatting.AQUA));
        l.add(tr("power_cap.info").withStyle(ChatFormatting.GRAY));
        l.add(tr("power_cap.store").withStyle(ChatFormatting.GRAY));
        if (QuarryMath.creative(tile.tier())) l.add(tr("throttle.creative").withStyle(ChatFormatting.GOLD));
        return l;
    }

    /** #520 option 5: on or off, slowed now or not, what it does. */
    private List<Component> throttleTip() {
        QuarryPower.Status st = tile.screen.powerStatus();
        List<Component> l = new ArrayList<>(List.of(tr("throttle"), onOff(tile.autoThrottle.get())));
        if (st.slowed()) l.add(tr("throttle.now", st.speed()).withStyle(ChatFormatting.GOLD));
        l.add(tr("throttle.info").withStyle(ChatFormatting.GRAY));
        l.add(tr("throttle.empty").withStyle(ChatFormatting.GRAY));
        if (QuarryMath.creative(tile.tier())) l.add(tr("throttle.creative").withStyle(ChatFormatting.GOLD));
        return l;
    }

    /** #584: Access (Owner only / Team / Anyone): who may open the screen, change it, start and stop it. */
    private void buildAccessRow(GuiElement<?> b, int lx, int sw, int y) {
        place(text(b, () -> tr("access.label")).setTooltip(this::accessTip), b, 0, y + 4, lx - 2, 9);
        List<Supplier<Component>> levels = new ArrayList<>();
        for (String k : dev.restjack.draconicascension.quarry.QuarryAccess.KEYS) levels.add(() -> tr("access." + k));
        place(new SegmentStrip(b, levels, () -> dev.restjack.draconicascension.quarry.QuarryAccess.load(tile.access.get()), tile::requestAccess,
                k -> accessTip()), b, lx, y + 2, sw, 13);
    }

    private List<Component> accessTip() {
        String k = dev.restjack.draconicascension.quarry.QuarryAccess.KEYS[dev.restjack.draconicascension.quarry.QuarryAccess.load(tile.access.get())];
        return List.of(tr("access.name"), tr("access." + k).withStyle(ChatFormatting.WHITE), tr("access." + k + ".info").withStyle(ChatFormatting.GOLD),
                tr("access.info").withStyle(ChatFormatting.GRAY));
    }

    /** #554: the heads in use, the most now and why (the Extra Heads on, or the tier). */
    private List<Component> headsTip() {
        int max = tile.maxHeads(), tierMax = QuarryMath.HEADS[tile.tier()];
        Component why = tierMax <= 1 ? tr("heads.why.one")
                : max >= tierMax ? tr("heads.why.tier", max)
                : tr("heads.why.modules", max, max - 1, tierMax);
        return List.of(tr("heads.name"), tr("heads", tile.activeHeads(), max).withStyle(ChatFormatting.WHITE), why.copy().withStyle(ChatFormatting.GOLD),
                tr("heads.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> alertsTip() {
        return List.of(tr("alerts"), tr("alerts." + QuarryInfo.alertMode(tile.alertMode.get())).withStyle(ChatFormatting.WHITE),
                tr("alerts.info").withStyle(ChatFormatting.GRAY));
    }

    /** #530: the Sound volume's step now (0 full .. 3 off). */
    private int volumeIndex() {
        int v = QuarryVolume.load(tile.volume.get());
        for (int i = 0; i < QuarryVolume.STEPS.length; i++) if (QuarryVolume.STEPS[i] == v) return i;
        return 0;
    }

    private List<Component> volumeTip() {
        return List.of(tr("volume.name"), tr("volume", tile.volume.get()).withStyle(ChatFormatting.WHITE), tr("volume.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> modTip(int i) {
        QuarryModules.Fit f = modFit(i);
        if (f == null) return List.of(tr("module.empty"), tr("module.empty.info").withStyle(ChatFormatting.GRAY));
        List<Component> l = new ArrayList<>(List.of(kindName(f), onOff(modOn(i)), tr("module." + f.kind().key + ".info").withStyle(ChatFormatting.GRAY)));
        int pct = QuarryModules.percent(tile.moduleCosts(), f.kind(), f.kind() == QuarryModules.Kind.FORTUNE ? f.level() : 1);
        l.add((QuarryMath.creative(tile.tier()) ? tr("module.cost.free") : f.kind() == QuarryModules.Kind.RESTORE ? tr("module.cost.restore", pct)
                : pct < 0 ? tr("module.cost.less", -pct) : tr("module.cost", pct)).withStyle(ChatFormatting.GOLD));
        if (!QuarryMath.creative(tile.tier()) && f.kind() != QuarryModules.Kind.RESTORE) // #530: its power now
            l.add((modWorks(i) ? tr("module.opt", QuarryModuleGuide.signed(modOpt(f), QuarryOp::fullOpt)) : tr("module.opt.off")).withStyle(ChatFormatting.GOLD));
        if (f.kind() == QuarryModules.Kind.XP_COLLECTOR && !tile.xpOn()) l.add(tr("module.xp_collector.server_off.info").withStyle(ChatFormatting.RED)); // #599
        else if (modOn(i) && !modWorks(i)) l.add(tr("module.extra_head.idle", tile.activeHeads()).withStyle(ChatFormatting.AQUA)); // #554
        if (f.kind() == QuarryModules.Kind.FORTUNE || f.kind() == QuarryModules.Kind.SILK) l.add(tr("module.clash").withStyle(ChatFormatting.GRAY));
        if (f.kind().stacks()) l.add(tr("module.stacks", QuarryModules.count(tile.fitted(), f.kind()), f.kind().stackLimit(tile.tier())).withStyle(ChatFormatting.GRAY));
        if (f.kind() == QuarryModules.Kind.RIFT_OUTPUT) {
            var link = tile.riftLink();
            String vault = link == null ? "" : link.getStringOr("id", ""), tank = link == null ? "" : link.getStringOr("tank", "");
            l.add((vault.isEmpty() ? tr("module.rift_output.none") : tr("module.rift_output.linked", link.getStringOr("name", ""))).withStyle(ChatFormatting.AQUA));
            l.add((tank.isEmpty() ? tr("module.rift_output.tank.none") // #576: and the liquids' Rift Tank
                    : tr("module.rift_output.tank.linked", link.getStringOr("tank_name", ""))).withStyle(ChatFormatting.AQUA));
        }
        return l;
    }

    private Component modulesHeading() {
        if (QuarryModules.builtIn(tile.tier())) return tr("modules.built_in");
        return tr("modules.slots", tile.fitted().size(), QuarryModules.slots(tile.tier()));
    }

    /** #530 (#520 option 3): "Power: 2.1k + 1.1k modules = 3.2k OP/t" near the controller, at the speed it mines now. */
    private Component modulesTotal() {
        if (QuarryMath.creative(tile.tier())) return tr("modules.total.free");
        long[] bt = QuarryModuleGuide.baseAndTotal(pageBlockCost(), tile.modulePercent(), speedNow(), tile.activeHeads());
        return tr("modules.total.opt", QuarryOp.opt(bt[0]), QuarryModuleGuide.signed(bt[1] - bt[0], QuarryOp::opt), QuarryOp.opt(bt[1]));
    }

    /** The percent a block the modules add, and the cost of a block near the controller (the tooltip). */
    private Component modulesPercent() {
        if (QuarryMath.creative(tile.tier())) return tr("modules.total.free");
        int pct = tile.modulePercent();
        long base = QuarryMath.cost(tuning(), tile.tier(), 0);
        return tr("modules.total", signed(pct), QuarryOp.op(QuarryModules.withPercent(base, pct)));
    }

    /** A percent with its sign: "+35", "-20", "0". */
    static String signed(int pct) {
        return pct > 0 ? "+" + pct : Integer.toString(pct);
    }

    private List<Component> modulesTip() {
        return List.of(tr("page.modules"), tr("modules.info").withStyle(ChatFormatting.GRAY), modulesTotal().copy().withStyle(ChatFormatting.GOLD),
                modulesPercent().copy().withStyle(ChatFormatting.GOLD), tr(tile.jobOn.get() ? "modules.total.opt.info.job" : "modules.total.opt.info").withStyle(ChatFormatting.GRAY),
                tr("modules.upgrade").withStyle(ChatFormatting.GRAY), tr("modules.guide").withStyle(ChatFormatting.GRAY));
    }

    private Component filterLine() {
        int n = tile.filterRules().rules().size();
        if (n > 0 && restoreClash() != null) return tr("module.filter.boxes.warn", n).withStyle(ChatFormatting.RED); // #580
        return n == 0 ? tr("module.filter.none") : tr("module.filter.boxes", n);
    }

    private List<Component> filterTip() {
        List<Component> l = new ArrayList<>(List.of(tr("module.filter.copy"), filterLine(), tr("module.filter.copy.info").withStyle(ChatFormatting.GRAY)));
        Component w = restoreClash();
        if (w != null) l.add(w);
        return l;
    }

    /** #581: the XP row shows with the XP Collector in (or XP still in the tank) and XP on for this server. */
    private boolean xpShown() {
        if (tile.xp() > 0) return true;
        if (tile.xpTank() <= 0) return false;
        for (QuarryModules.Fit f : QuarryModules.present(tile.fitted(), tile.tier())) if (f.kind() == QuarryModules.Kind.XP_COLLECTOR) return true;
        return false;
    }

    /** "XP: 1,234 / 4,000 (level 25)". */
    private Component xpLine() {
        int xp = tile.xp();
        return tr("xp.line", NumberFormat.full(xp), NumberFormat.full(Math.max(xp, tile.xpTank())),
                NumberFormat.full(dev.restjack.draconicascension.ui.XpMath.wholeLevels(xp)));
    }

    private List<Component> xpTip() {
        List<Component> l = new ArrayList<>(List.of(tr("xp"), xpLine(), tr("xp.info").withStyle(ChatFormatting.GRAY),
                dev.restjack.draconicascension.ui.XpPanel.liquidLine(tile.xp()).withStyle(ChatFormatting.GRAY)));
        l.addAll(dev.restjack.draconicascension.ScreenKit.hints(dev.restjack.draconicascension.ui.XpPanel.HINTS));
        return l;
    }

    /** #580: the Trash switch's tooltip: what it does, the list, and what Restore keeps. */
    private List<Component> trashTip() {
        List<Component> l = new ArrayList<>(List.of(tr("module.trash"), onOff(tile.trashOn()), tr("module.trash.info").withStyle(ChatFormatting.GRAY)));
        MutableComponent list = Component.empty();
        for (String id : dev.restjack.draconicascension.quarry.QuarryTrash.LIST) {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.Identifier.tryParse(id));
            if (item.isEmpty()) continue;
            if (!list.getString().isEmpty()) list.append(", ");
            list.append(new net.minecraft.world.item.ItemStack(item.get()).getHoverName());
        }
        l.add(list.withStyle(ChatFormatting.WHITE));
        l.add(tr("module.trash.restore").withStyle(tile.activeModules().restore() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        if (!tile.activeModules().filter()) l.add(tr("module.trash.no_filter").withStyle(ChatFormatting.GOLD));
        return l;
    }

    /** #580: a warning when Restore is on and a Filter Void box destroys dirt or stone it needs; null when none does. */
    private @org.jetbrains.annotations.Nullable Component restoreClash() {
        var m = tile.activeModules();
        if (!m.restore() || !m.filter()) return null;
        for (var r : tile.filterRules().rules())
            if (r.action() == dev.restjack.draconicascension.laserdrill.LaserFilter.VOID && !r.isTag() && dev.restjack.draconicascension.quarry.QuarryTrash.kept(r.item()))
                return tr("module.filter.restore_warn").withStyle(ChatFormatting.RED);
        return null;
    }

    private Component pageName(int p, boolean brief) {
        if (p == JOB && !tile.queued().isEmpty() && !brief) return tr("page.jobs.n", tile.queued().size());
        if (brief && p == MODULES) return tr("page.modules.short");
        return tr("page." + PAGES[p]);
    }

    /** #517: the tabs' widths from their labels in the font in use; the short labels ("Mods", no queue count) when the full ones don't fit. */
    private dev.restjack.draconicascension.ui.TabWidths.Layout tabLayout() {
        var f = UiFont.current();
        int[] full = new int[PAGES.length], brief = new int[PAGES.length];
        for (int k = 0; k < PAGES.length; k++) {
            full[k] = f.width(pageName(k, false));
            brief[k] = f.width(pageName(k, true));
        }
        return dev.restjack.draconicascension.ui.TabWidths.of(full, brief, CW, TAB_GAP);
    }

    // ------------------------------------------------------------------ #517: Restore and Sides

    /** The Restore tab's row height, and where its switches start past {@link #X} (its names are longer than Setup's). */
    private static final int R_ROW = 16, R_X = 74;

    private QuarryRestoreSettings rset() {
        return tile.restoreSettings();
    }

    private void sendRestore(QuarryRestoreSettings s) {
        tile.requestRestore(s);
    }

    /** #527 redesign: the Restore module is fitted and on (Put land back and the Restore button need it). */
    private boolean restoreFitted() {
        return tile.activeModules().restore();
    }

    /**
     * The Restore tab (#527 redesign, owner decision 2026-12-17): Put land back (Off / As it digs) and Fill with (Like
     * before / Dirt and stone), where the blocks come from, what the land needs and has, and the Restore button. Without
     * the Restore module the switches and the button are greyed and say so.
     */
    private void buildRestore(GuiElement<?> g) {
        int y = PAGE_Y;
        SidePanel.flatHeading(g, X, y, CW, tr("page.restore"));
        y += 14;
        label(g, X, y + 3, tr("restore.put"), this::putTip);
        List<Supplier<Component>> puts = new ArrayList<>();
        for (String k : QuarryRestoreSettings.PUT_KEYS) puts.add(() -> tr("restore.put." + k));
        place(new SegmentStrip(g, puts, () -> rset().putBack(), k -> {
            if (restoreFitted()) sendRestore(rset().withPutBack(k));
        }, k -> putTip()).usable(k -> restoreFitted()), g, X + R_X, y + 1, CW - R_X, 12);
        y += R_ROW;
        label(g, X, y + 3, tr("restore.with"), this::withTip);
        List<Supplier<Component>> withs = new ArrayList<>();
        for (String k : QuarryRestoreSettings.FILL_KEYS) withs.add(() -> tr("restore.with." + k));
        place(new SegmentStrip(g, withs, () -> rset().fillWith(), k -> {
            if (restoreFitted()) sendRestore(rset().withFillWith(k));
        }, k -> withTip()).usable(k -> restoreFitted()), g, X + R_X, y + 1, CW - R_X, 12);
        y += R_ROW + 2;
        place(text(g, this::restoreFrom).setTooltip(this::needTip), g, X, y, CW, 9);
        place(text(g, () -> needLine(QuarryRestoreSettings.NEED_DIRT)).setTooltip(this::needTip), g, X, y + 12, CW, 9);
        place(text(g, () -> needLine(QuarryRestoreSettings.NEED_STONE)).setTooltip(this::needTip), g, X, y + 22, CW, 9);
        // the one Restore action, as on the Jobs tab (#527 redesign: it was Restore now here, and Fill on Setup)
        place(FlatButton.create(g, () -> tr(tile.fillAskShown() != null ? "fill.confirm" : "fill")).setTooltip(this::fillTip)
                .setDisabled(() -> tile.running.get() || !restoreFitted()).onPress(tile::requestFill), g, X, y + 36, 90, 14);
    }

    /** The line over the needs: where the blocks come from, or (red) that the module is missing. */
    private Component restoreFrom() {
        if (!restoreFitted()) return tr("restore.no_module").withStyle(ChatFormatting.RED);
        return tr("restore.from").withStyle(ChatFormatting.GRAY);
    }

    private List<Component> putTip() {
        return restoreHead(new ArrayList<>(List.of(tr("restore.put"), tr("restore.put." + QuarryRestoreSettings.PUT_KEYS[rset().putBack()]).withStyle(ChatFormatting.GOLD),
                tr("restore.put.info").withStyle(ChatFormatting.GRAY))));
    }

    private List<Component> withTip() {
        return restoreHead(new ArrayList<>(List.of(tr("restore.with"), tr("restore.with." + QuarryRestoreSettings.FILL_KEYS[rset().fillWith()]).withStyle(ChatFormatting.GOLD),
                tr("restore.with.info").withStyle(ChatFormatting.GRAY))));
    }

    private List<Component> restoreHead(List<Component> l) {
        if (!restoreFitted()) l.add(tr("restore.no_module").withStyle(ChatFormatting.RED));
        return l;
    }

    private long[] arr(String k, int n) {
        long[] a = tile.screenData.get().getLongArray(k).orElse(new long[0]);
        return a.length >= n ? a : java.util.Arrays.copyOf(a, n);
    }

    /**
     * One kind's needs and has, in plain words: "Stone: needs 7,898, has 424,552, enough", "Dirt: needs 280, has 105,
     * short 175" (red when the other kind can't fill in either, gold when it can).
     */
    private Component needLine(int g) {
        if (QuarryMath.creative(tile.tier())) return g == QuarryRestoreSettings.NEED_DIRT ? tr("restore.need.free") : Component.empty();
        long[] need = arr("need", QuarryRestoreSettings.NEEDS + 1), have = arr("have", QuarryRestoreSettings.NEEDS);
        MutableComponent c = tr("restore.need." + QuarryRestoreSettings.NEED_KEYS[g], NumberFormat.full(need[g]), NumberFormat.full(have[g]));
        long gap = dev.restjack.draconicascension.quarry.QuarryFill.shortOf(need, have, g);
        if (gap <= 0) return c.append(tr("restore.need.enough"));
        boolean covered = dev.restjack.draconicascension.quarry.QuarryFill.missing(need, have) <= 0;
        return c.append(tr(covered ? "restore.need.covered." + QuarryRestoreSettings.NEED_KEYS[g] : "restore.need.short", NumberFormat.full(gap))
                .withStyle(covered ? ChatFormatting.GOLD : ChatFormatting.RED));
    }

    private List<Component> needTip() {
        if (!restoreFitted()) return restoreHead(new ArrayList<>(List.of(tr("restore.need")))); // #635: no numbers without Restore
        List<Component> l = new ArrayList<>(List.of(tr("restore.need"), needLine(QuarryRestoreSettings.NEED_DIRT), needLine(QuarryRestoreSettings.NEED_STONE),
                tr("restore.need.info").withStyle(ChatFormatting.GRAY)));
        long unknown = arr("need", QuarryRestoreSettings.NEEDS + 1)[QuarryRestoreSettings.NEEDS];
        if (unknown > 0) l.add(tr("restore.need.unknown", unknown).withStyle(ChatFormatting.GOLD));
        groundLines(l, tile.fillAskShown() != null ? tile.fillAskFrom() : tile.screenFrom()); // #594: the estimate's ground source
        return restoreHead(l);
    }

    /**
     * The Sides tab: the multiblock and every inventory and tank touching it in 3D ({@link MultiblockSides}); a click sets
     * a neighbour to the next mode. #564: the same view as every sides view ({@link SidesLayout#INLINE} square, the shared
     * corner bar, the legend under it). Beside it, the title, the counts and the hint; the shared legend (its tooltip
     * says what each mode does here) took the place of the four key rows.
     */
    private void buildSides(GuiElement<?> g) {
        int s = SidesLayout.INLINE;
        sidesView = place(new MultiblockSides(g, this::ownBlocks, this::sideNeighbours, tile::requestSide, this::sideTip)
                .theme(TAB_LINE).onSay(this::show).tips(this::sidesTip, this::sidesLegendTip), g, X, PAGE_Y, s, SidesLayout.drawingHeight(s, true));
        int kx = X + s + SidesLayout.LIST_GAP, kw = CW - s - SidesLayout.LIST_GAP;
        place(text(g, () -> tr("sides.title")).setTooltip(this::sidesTip), g, kx, PAGE_Y + 1, kw, 9);
        place(text(g, this::sidesCount).setTooltip(this::sidesTip), g, kx, PAGE_Y + SIDES_COUNT_Y, kw, 9);
        place(text(g, () -> tr("sides.hint").withStyle(ChatFormatting.DARK_GRAY)), g, kx, PAGE_Y + SIDES_HINT_Y, kw, 9);
        // #600: Out and Both sides also take liquids and liquid XP; greyed note when no mod adds liquid XP
        place(note(g, () -> tr("sides.liquids").withStyle(ChatFormatting.GRAY)).setTooltip(this::sidesXpTip), g, kx, PAGE_Y + SIDES_NOTE_Y, kw, SIDES_NOTE_LINES * 10);
        GuiElement<?> noXp = group(g, () -> !dev.restjack.draconicascension.ui.XpTanks.liquid());
        place(note(noXp, () -> tr("sides.no_liquid_xp").withStyle(ChatFormatting.DARK_GRAY)).setTooltip(this::sidesXpTip), noXp,
                kx, PAGE_Y + SIDES_NO_XP_Y, kw, SIDES_NO_XP_LINES * 10);
    }

    /** #564: the rows beside the Sides view, below the title: the counts and the hint (the legend has the modes). */
    static final int SIDES_COUNT_Y = 14, SIDES_HINT_Y = 26;
    /** #600: the liquids note below the hint (at most its lines, 10 px each), and the no-liquid-XP note below it. */
    static final int SIDES_NOTE_Y = 40, SIDES_NOTE_LINES = 3, SIDES_NO_XP_Y = SIDES_NOTE_Y + SIDES_NOTE_LINES * 10 + 2, SIDES_NO_XP_LINES = 5;

    /** #600: a wrapped line of words. */
    private static GuiText note(GuiElement<?> g, Supplier<Component> t) {
        return new GuiText(g, t).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(false).setWrap(true);
    }

    /** #600: where the quarry's XP goes, in the order of the code (QuarryTile.addXp, xpTick). */
    private List<Component> sidesXpTip() {
        List<Component> l = new ArrayList<>(List.of(tr("sides.xp_order"), tr("sides.xp_order.1").withStyle(ChatFormatting.GRAY),
                tr("sides.xp_order.2").withStyle(ChatFormatting.GRAY), tr("sides.xp_order.3").withStyle(ChatFormatting.GRAY)));
        if (!dev.restjack.draconicascension.ui.XpTanks.liquid()) l.add(tr("sides.no_liquid_xp").withStyle(ChatFormatting.DARK_GRAY));
        return l;
    }

    /** #564: the legend's tooltip: what each mode does on the quarry. */
    private List<Component> sidesLegendTip() {
        List<Component> l = new ArrayList<>(List.of(tr("sides.title")));
        for (SideControl.Mode m : SideControl.Mode.values())
            l.add(Component.translatable(m.key()).append(": ").append(tr("sides.mode." + m.id)).withStyle(ChatFormatting.GRAY));
        return l;
    }

    private MultiblockSides sidesView;

    private List<MultiblockSides.Block> ownBlocks() {
        List<MultiblockSides.Block> l = new ArrayList<>();
        Level lv = tile.getLevel();
        net.minecraft.core.BlockPos c = tile.getBlockPos();
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                net.minecraft.world.level.block.state.BlockState st = dx == 0 && dz == 0 ? tile.getBlockState()
                        : lv != null && lv.isLoaded(c.offset(dx, 0, dz)) ? lv.getBlockState(c.offset(dx, 0, dz)) : Quarries.CASING.get().defaultBlockState();
                if (!st.isAir()) l.add(new MultiblockSides.Block(st, null, dx, 0, dz));
            }
        net.minecraft.world.level.block.state.BlockState top = lv != null && lv.isLoaded(c.above()) ? lv.getBlockState(c.above()) : Quarries.CRYSTAL.get().defaultBlockState();
        if (!top.isAir()) l.add(new MultiblockSides.Block(top, null, 0, 1, 0));
        return l;
    }

    private List<MultiblockSides.Neighbour> sideNeighbours() {
        List<MultiblockSides.Neighbour> l = new ArrayList<>();
        Level lv = tile.getLevel();
        for (var e : tile.screenData.get().getList("n").orElseGet(net.minecraft.nbt.ListTag::new)) {
            if (!(e instanceof net.minecraft.nbt.CompoundTag n)) continue;
            int key = n.getIntOr("p", 0), dx = QuarrySides.dx(key), dy = QuarrySides.dy(key), dz = QuarrySides.dz(key);
            net.minecraft.core.BlockPos p = tile.getBlockPos().offset(dx, dy, dz);
            net.minecraft.world.level.block.state.BlockState st;
            net.minecraft.world.level.block.entity.BlockEntity be = null;
            if (lv != null && lv.isLoaded(p) && !lv.getBlockState(p).isAir()) {
                st = lv.getBlockState(p);
                be = lv.getBlockEntity(p);
            } else {
                var id = net.minecraft.resources.Identifier.tryParse(n.getStringOr("b", ""));
                st = (id == null ? net.minecraft.world.level.block.Blocks.CHEST : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(id)).defaultBlockState();
            }
            int m = n.getByteOr("m", (byte) SideControl.Mode.OUT.ordinal());
            l.add(new MultiblockSides.Neighbour(key, new MultiblockSides.Block(st, be, dx, dy, dz),
                    SideControl.Mode.values()[Math.max(0, Math.min(SideControl.Mode.values().length - 1, m))]));
        }
        return l;
    }

    private List<Component> sideTip(MultiblockSides.Neighbour n) {
        List<Component> l = new ArrayList<>();
        l.add(n.block().state().getBlock().getName());
        l.add(Component.translatable(n.mode().key()).withColor(n.mode().colour & 0xFFFFFF));
        l.add(tr("sides.mode." + n.mode().id).withStyle(ChatFormatting.GRAY));
        for (var e : tile.screenData.get().getList("n").orElseGet(net.minecraft.nbt.ListTag::new))
            if (e instanceof net.minecraft.nbt.CompoundTag c && c.getIntOr("p", 0) == n.key() && (c.getByteOr("k", (byte) 0) & 2) != 0)
                l.add(tr("sides.tank").withStyle(ChatFormatting.AQUA));
        l.addAll(ScreenKit.hints(dev.restjack.draconicascension.ui.KeyHints.cycle()));
        return l;
    }

    private Component sidesCount() {
        int out = 0, in = 0;
        for (var n : sideNeighbours()) {
            if (n.mode().out()) out++;
            if (n.mode().in()) in++;
        }
        return tr("sides.count", out, in);
    }

    private List<Component> sidesTip() {
        return List.of(tr("sides.title"), tr("sides.info").withStyle(ChatFormatting.GRAY), tr("sides.defaults").withStyle(ChatFormatting.GRAY), sidesCount());
    }



    // ------------------------------------------------------------------ Setup

    /**
     * #538: one layout for every shape ({@link QuarrySetupLayout}): Shape and Where (Mark for a Box or a Tunnel) on top,
     * the shape's own rows, then Show area in world (#533) and the estimate. Each shape is built in its own group, so
     * its rows sit where its layout puts them.
     */
    private void buildSetup(GuiElement<?> g) {
        for (int m = 0; m < QuarryMath.MODES; m++) {
            int mi = m;
            GuiElement<?> page = group(g, () -> mode() == mi);
            for (QuarrySetupLayout.Row r : QuarrySetupLayout.rows(m)) setupRow(page, m, r, QuarrySetupLayout.y(m, r, PAGE_Y));
            int ey = QuarrySetupLayout.estimateY(m, PAGE_Y);
            place(text(page, this::estimateChunks).setTooltip(this::estimateTip), page, X, ey, CW, 9);
            place(text(page, this::estimateWork).setTooltip(this::estimateTip), page, X, ey + QuarrySetupLayout.EST_LINE, CW, 9);
        }
    }

    /** One Setup row of shape {@code m} at {@code y}. */
    private void setupRow(GuiElement<?> g, int m, QuarrySetupLayout.Row r, int y) {
        switch (r) {
            case SHAPE -> {
                label(g, X, y + 3, tr("mode"), this::modeTip);
                List<Supplier<Component>> modes = new ArrayList<>();
                for (String n : QuarryMath.MODE_NAMES) modes.add(() -> tr("mode." + n));
                // #586: four shapes now (Flatten), so the strip takes the row's room
                place(new SegmentStrip(g, modes, () -> tile.mode.get(), this::pickMode, k -> modeTip()).usable(k -> editable()), g, X + PILL_X, y + 1, SHAPE_W, 12);
            }
            case WHERE -> whereRow(g, m, y);
            case AFTER -> afterRow(g, m, y);
            case LENGTH -> numberRow(g, y, tr("length"), this::lengthSpec, () -> tile.length.get(), t -> typed(t, v -> setLength((int) v)),
                    d -> setLength((int) lengthSpec().next(tile.length.get(), d, NumberBox.shift(), NumberBox.ctrl())),
                    () -> tr("length.of", maxLength()), this::lengthTip);
            case SIZE -> {
                if (m == QuarryMath.BOX || m == QuarryMath.FLAT) sizeRow(g, y);
                else tunnelSizeRow(g, y);
            }
            case LEVEL -> numberRow(g, y, tr("level"), this::levelSpec, () -> py() + tile.by.get(), t -> typed(t, this::setLevel), // #586
                    d -> setLevel(levelSpec().next(py() + tile.by.get(), d, NumberBox.shift(), NumberBox.ctrl())), () -> rel(tile.by.get()), this::levelTip);
            case TOP -> numberRow(g, y, tr("top"), () -> NumberInput.numbers(minY(), maxY()), () -> py() + tile.by.get() + tile.bh.get() - 1,
                    t -> typed(t, this::setTop), d -> setTop(NumberInput.numbers(minY(), maxY()).next(py() + spec().boxTop(), d, NumberBox.shift(), NumberBox.ctrl())),
                    () -> rel(spec().boxTop()), this::topTip);
            case DEPTH -> {
                if (m == QuarryMath.BOX) {
                    numberRow(g, y, tr("floor"), () -> NumberInput.numbers(minY(), py() + spec().boxTop()), () -> py() + tile.by.get(),
                            t -> typed(t, this::setBottom), d -> setBottom(NumberInput.numbers(minY(), py() + spec().boxTop()).next(py() + tile.by.get(), d,
                                    NumberBox.shift(), NumberBox.ctrl())), () -> tr("height.of", tile.bh.get()), this::bottomTip, MAX_W + 2);
                    maxButton(g, y, () -> setBottom(minY()), this::bottomTip); // #532
                } else {
                    numberRow(g, y, tr("floor"), this::floorSpec, this::floorShown, t -> typed(t, this::setFloor),
                            d -> setFloor(floorSpec().next(floorShown(), d, NumberBox.shift(), NumberBox.ctrl())),
                            () -> tile.floor.get() == QuarryMath.FLOOR_BEDROCK ? tr("floor.bedrock") : relShort(tile.floor.get() - py()), this::floorTip, MAX_W + 2);
                    maxButton(g, y, () -> setFloor(minY()), this::floorTip); // #532: straight to the world's bottom
                }
            }
            case FLOOR_Y -> numberRow(g, y, tr("ty"), () -> NumberInput.numbers(minY() + 1, maxY()), () -> py() + tile.ty.get(),
                    t -> typed(t, v -> setTunnel(tile.tsize.get(), tile.tlength.get(), (int) v - py(), tile.lights.get())),
                    d -> setTunnel(tile.tsize.get(), tile.tlength.get(), (int) NumberInput.numbers(minY() + 1, maxY()).next(py() + tile.ty.get(), d,
                            NumberBox.shift(), NumberBox.ctrl()) - py(), tile.lights.get()), () -> rel(tile.ty.get()), this::tyTip);
            case LIGHTS -> {
                SidePanel.flatToggleRow(g, X, y - 2, () -> tile.lights.get(), () -> {
                    if (locked()) return;
                    setTunnel(tile.tsize.get(), tile.tlength.get(), tile.ty.get(), !tile.lights.get());
                }, tr("lights"), this::lightsTip);
                place(text(g, this::stockLine).setTooltip(this::lightsTip), g, X + PILL_X + 30, y + 2, CW - PILL_X - 30, 9);
            }
            case QUICK -> { // #538: Quick shape, actions that fill Size, Top Y and Depth: a full-width row, every name in full
                int pw = (CW - 8) / 3;
                for (int k = 0; k < QuarryMath.PRESET_NAMES.length; k++) {
                    int pk = k;
                    String n = QuarryMath.PRESET_NAMES[k];
                    place(FlatButton.create(g, () -> tr("preset." + n)).setDisabled(() -> !editable())
                            .setTooltip(() -> lockedLine(new ArrayList<>(List.of(tr("preset"), tr("preset." + n).withStyle(GadgetView.value()), tr("preset." + n + ".info").withStyle(ChatFormatting.GRAY),
                                    tr("preset.info").withStyle(ChatFormatting.DARK_GRAY)))))
                            .onPress(() -> preset(pk)), g, X + k * (pw + 4), y, k == 2 ? CW - 2 * (pw + 4) : pw, 13);
                }
            }
            case MINE -> { // #533: what it mines (a Tunnel always digs, so it has no Mine row)
                label(g, X, y + 3, tr("mine"), () -> mineTip(doing()));
                List<Supplier<Component>> does = List.of(() -> tr("mine.all"), () -> tr("mine.liquids"));
                place(new SegmentStrip(g, does, this::doing, k -> {
                    if (locked() || k == doing()) return;
                    tile.requestInfo(QuarryTile.INFO_DRAIN, k == 1);
                }, this::mineTip).usable(k -> editable()), g, X + PILL_X, y + 1, 120, 12);
            }
            case SHOW -> SidePanel.flatToggleRow(g, X, y - 2, () -> QuarryPreview.on(tile.getBlockPos()), () -> show(tr(QuarryPreview.toggle(tile) ? "msg.preview.on"
                    : "msg.preview.off")), tr("preview"), this::previewTip);
        }
    }

    /**
     * #538: Where, the same name for every shape (a Lane's and a Tunnel's direction, a Box's side). A Box or a Tunnel
     * adds Mark (links the Laser Drill in hand); once marked the row says where, with an x to clear it.
     */
    private void whereRow(GuiElement<?> g, int m, int y) {
        boolean box = m == QuarryMath.BOX || m == QuarryMath.FLAT; // #586: a Flatten's area is a Box's
        label(g, X, y + 3, tr("where"), box ? this::sideTip : this::dirTip);
        BooleanSupplier marked = () -> box ? tile.side.get() == QuarryMath.SIDE_MARKED : m == QuarryMath.TUNNEL && tile.tmark.get();
        GuiElement<?> pick = group(g, () -> !marked.getAsBoolean());
        List<Supplier<Component>> dirs = new ArrayList<>();
        for (String d : QuarryMath.DIR_NAMES) dirs.add(() -> tr("dir." + d + ".short"));
        place(new SegmentStrip(pick, dirs, () -> box ? tile.side.get() : tile.dir.get(), box ? this::pickSide : this::pickDir,
                k -> box ? sideTip() : dirTip()).usable(k -> editable()), pick, X + PILL_X, y + 1, 96, 12);
        if (m == QuarryMath.LANE) return;
        place(FlatButton.create(pick, () -> tr("mark")).setTooltip(this::markTip).setDisabled(() -> !editable()).onPress(() -> {
            if (!locked()) tile.requestMark();
        }), pick, X + PILL_X + 100, y + 1, CW - PILL_X - 100, 12);
        GuiElement<?> done = group(g, marked::getAsBoolean);
        place(text(done, box ? this::boxMarkedLine : this::markedLine).setTooltip(box ? this::sideTip : this::markedTip), done, X + PILL_X, y + 3, CW - PILL_X - 16, 9);
        place(FlatButton.create(done, () -> UiFont.pixel("x")).setTooltip(box ? this::sideTip : this::markedTip).setDisabled(() -> !editable())
                .onPress(box ? this::clearBoxMark : this::clearMark), done, X + CW - 13, y + 1, 13, 12);
    }

    /** #537 / #538: Start after (blocks past the casings), for a Box on a side or an unmarked Tunnel. */
    private void afterRow(GuiElement<?> g, int m, int y) {
        boolean box = m == QuarryMath.BOX || m == QuarryMath.FLAT; // #586
        GuiElement<?> row = group(g, () -> box ? tile.side.get() != QuarryMath.SIDE_MARKED : !tile.tmark.get());
        numberRow(row, y, tr("after"), this::afterSpec, () -> tile.after.get(), t -> typed(t, v -> setAfter((int) v)),
                d -> setAfter(afterSpec().next(tile.after.get(), d, NumberBox.shift(), NumberBox.ctrl())), () -> tr("after.of", tunnelRange()), this::afterTip);
        GuiElement<?> off = group(g, () -> box ? tile.side.get() == QuarryMath.SIDE_MARKED : tile.tmark.get());
        label(off, X, y + 3, tr("after"), this::afterTip);
        place(text(off, () -> tr("after.marked").withStyle(ChatFormatting.DARK_GRAY)).setTooltip(this::afterTip), off, X + PILL_X, y + 3, CW - PILL_X, 9);
    }

    /** #538: a Tunnel's size, across and high x long, on one row. */
    private void tunnelSizeRow(GuiElement<?> g, int y) {
        label(g, X, y + 3, tr("tsize"), this::tsizeTip);
        stepper(g, X + PILL_X, y, () -> NumberInput.items(QuarryMath.TUNNEL_MIN, QuarryMath.TUNNEL_MAX), () -> tile.tsize.get(),
                t -> typed(t, v -> setTunnel((int) v, tile.tlength.get(), tile.ty.get(), tile.lights.get())),
                d -> setTunnel((int) NumberInput.items(QuarryMath.TUNNEL_MIN, QuarryMath.TUNNEL_MAX).next(tile.tsize.get(), d, false, false),
                        tile.tlength.get(), tile.ty.get(), tile.lights.get()), this::tsizeTip);
        place(text(g, () -> Component.literal("x")).setTooltip(this::tsizeTip), g, X + PILL_X + STEP_W + 2, y + 3, 6, 9);
        stepper(g, X + PILL_X + STEP_W + 8, y, () -> NumberInput.items(1, QuarryMath.TUNNEL_LENGTH_MAX), () -> tile.tlength.get(),
                t -> typed(t, v -> setTunnel(tile.tsize.get(), (int) v, tile.ty.get(), tile.lights.get())),
                d -> setTunnel(tile.tsize.get(), (int) NumberInput.items(1, QuarryMath.TUNNEL_LENGTH_MAX).next(tile.tlength.get(), d, NumberBox.shift(),
                        NumberBox.ctrl()), tile.ty.get(), tile.lights.get()), this::tlengthTip);
    }

    /** #538: a Y relative to the quarry ({@code dy}: Y minus the quarry's Y), in words: "20 above the quarry". */
    private Component rel(int dy) {
        return dy > 0 ? tr("rel.above", dy) : dy < 0 ? tr("rel.below", -dy) : tr("rel.level");
    }

    /** #538: the same, short (beside a Max button): "20 up", "40 down". */
    private Component relShort(int dy) {
        return dy > 0 ? tr("rel.up", dy) : dy < 0 ? tr("rel.down", -dy) : tr("rel.level.short");
    }

    /** #538: the Tunnel's floor blocks and torches in storage, against what it needs at most. */
    private Component stockLine() {
        long[] st = arr("tstock", 2);
        return tr("lights.stock", NumberFormat.full(st[0]), NumberFormat.full(st[1]));
    }

    /** #538: a Box placed by hand: where its north-west bottom corner is. */
    private Component boxMarkedLine() {
        return tr("bmark.at", tile.getBlockPos().getX() + tile.bx.get(), py() + tile.by.get(), tile.getBlockPos().getZ() + tile.bz.get());
    }

    /** #538: a Box placed by hand back on a side (north, Start after kept). */
    private void clearBoxMark() {
        if (locked()) return;
        send(spec().onSide(QuarryMath.NORTH));
        show(tr("msg.side", tr("dir." + QuarryMath.DIR_NAMES[QuarryMath.NORTH])));
    }

    private List<Component> markTip() {
        return lockedLine(new ArrayList<>(List.of(tr("mark"), tr(mode() == QuarryMath.TUNNEL ? "mark.info.tunnel" : "mark.info").withStyle(ChatFormatting.GRAY))));
    }

    /**
     * #536: the box's size, width x length, each with - and + (Shift: 16, a chunk) and still typeable, clamped to the
     * tier's largest side. The height comes from Top Y and Depth to Y.
     */
    private void sizeRow(GuiElement<?> g, int y) {
        label(g, X, y + 3, tr("size"), this::sizeTip);
        for (int k = 0; k < 2; k++) {
            int ki = k;
            LongSupplier now = () -> ki == 0 ? tile.bw.get() : tile.bl.get();
            stepper(g, X + PILL_X + k * (STEP_W + 8), y, () -> NumberInput.items(1, boxMax()), now, t -> typed(t, v -> setSize(ki, (int) v)),
                    d -> setSize(ki, (int) NumberInput.items(1, boxMax()).next(now.getAsLong(), d, NumberBox.shift(), NumberBox.ctrl())), this::sizeTip);
        }
        place(text(g, () -> Component.literal("x")).setTooltip(this::sizeTip), g, X + PILL_X + STEP_W + 2, y + 3, 6, 9);
    }

    private int mode() {
        return tile.mode.get();
    }

    private Spec spec() {
        return tile.setup();
    }

    private QuarryMath.Tuning tuning() {
        return tile.tuning();
    }

    private boolean editable() {
        return !tile.jobOn.get() || tile.queueEdit.get() >= 0; // #534: a queued job loaded for editing may change
    }

    private int maxLength() {
        return Math.max(1, QuarryMath.maxLength(tuning(), tile.tier()));
    }

    private int boxMax() {
        return QuarryMath.boxSide(tuning(), tile.tier());
    }

    private int py() {
        return tile.getBlockPos().getY();
    }

    private int minY() {
        Level l = tile.getLevel();
        return l == null ? -64 : l.getMinY();
    }

    private int maxY() {
        Level l = tile.getLevel();
        return l == null ? 319 : l.getMaxY();
    }

    /** Refused while a job is set: says so and returns true. */
    private boolean locked() {
        if (editable()) return false;
        show(StatusBox.paint(tr("msg.job_set"), StatusState.WAITING));
        return true;
    }

    private void send(Spec s) {
        tile.requestSetup(s);
    }

    /** A typed number: says what was wrong, or hands the value on. */
    private void typed(NumberInput.Typed t, java.util.function.LongConsumer use) {
        if (locked()) return;
        Component m = NumberBox.message(t, Long::toString);
        if (!t.ok()) {
            show(m);
            return;
        }
        use.accept(t.value());
        if (m != null) show(m);
    }

    private void pickMode(int k) {
        if (locked() || k == mode()) return;
        send(spec().withMode(k));
        show(tr("msg.mode", tr("mode." + QuarryMath.MODE_NAMES[k])));
    }

    private void pickDir(int k) {
        if (locked() || k == tile.dir.get()) return;
        Spec s = spec();
        send(s.withLane(k, s.length(), s.floor()));
        show(tr("msg.dir", tr("dir." + QuarryMath.DIR_NAMES[k])));
    }

    private void pickSide(int k) {
        if (locked() || k == tile.side.get()) return;
        send(spec().onSide(k));
        show(tr("msg.side", tr("dir." + QuarryMath.DIR_NAMES[k])));
    }

    private NumberInput lengthSpec() {
        return NumberInput.items(1, maxLength());
    }

    private void setLength(int after) {
        if (locked()) return;
        int before = tile.length.get();
        if (after == before) {
            show(after >= maxLength() ? tr("msg.length_max", maxLength()) : tr("msg.length_min"));
            return;
        }
        Spec s = spec();
        send(s.withLane(s.dir(), after, s.floor()));
        show(tr("msg.length", after, laneChunks(after)));
    }

    private int laneChunks(int length) {
        return new QuarryMath.Lane(tile.dir.get(), QuarryMath.width(tuning(), tile.tier()), length).total();
    }

    private NumberInput floorSpec() {
        return NumberInput.numbers(minY(), maxY());
    }

    private long floorShown() {
        return tile.floor.get() == QuarryMath.FLOOR_BEDROCK ? minY() : tile.floor.get();
    }

    private void setFloor(long after) {
        if (locked() || after == floorShown()) return;
        int f = after <= minY() ? QuarryMath.FLOOR_BEDROCK : (int) after;
        Spec s = spec();
        send(s.withLane(s.dir(), s.length(), f));
        show(f == QuarryMath.FLOOR_BEDROCK ? tr("msg.floor.bedrock") : tr("msg.floor", f));
    }

    /** #536: width ({@code which} 0) or length (1); the height stays (Top Y and Depth to Y set it). */
    private void setSize(int which, int v) {
        if (locked()) return;
        Spec s = spec();
        int w = Math.max(1, Math.min(which == 0 ? v : s.bw(), boxMax())), l = Math.max(1, Math.min(which == 1 ? v : s.bl(), boxMax()));
        if (w == s.bw() && l == s.bl()) {
            show(tr(v > boxMax() ? "msg.size_max" : "msg.size_same", boxMax()));
            return;
        }
        send(s.resized(w, s.bh(), l));
        show(tr("msg.size", w, l));
    }

    private void setTop(long top) {
        if (locked()) return;
        Spec s = spec();
        int t = (int) top - py(), bottom = Math.min(s.by(), t);
        send(s.withBox(s.side(), s.bx(), bottom, s.bz(), s.bw(), t - bottom + 1, s.bl()));
        show(tr("msg.top", top));
    }

    private void setBottom(long bottom) {
        if (locked()) return;
        Spec s = spec();
        int b = Math.min((int) bottom - py(), s.boxTop());
        send(s.withBox(s.side(), s.bx(), b, s.bz(), s.bw(), s.boxTop() - b + 1, s.bl()));
        show(tr("msg.floor", b + py()));
    }

    /** #586: a Flatten's level: from the world's bottom to one under its top. */
    private NumberInput levelSpec() {
        return NumberInput.numbers(minY(), maxY() - 1);
    }

    /** #586: a Flatten's level Y (the box's {@code by}; its height is kept for going back to Box). */
    private void setLevel(long v) {
        if (locked()) return;
        Spec s = spec();
        int b = (int) Math.max(minY(), Math.min(maxY() - 1, v)) - py();
        if (b == s.by()) return;
        send(s.withBox(s.side(), s.bx(), b, s.bz(), s.bw(), s.bh(), s.bl()));
        show(tr("msg.level", b + py()));
    }

    private void preset(int k) {
        if (locked()) return;
        send(QuarryMath.preset(spec(), k, py(), maxY()));
        show(tr("msg.preset", tr("preset." + QuarryMath.PRESET_NAMES[k])));
    }

    /** #537: the furthest a tunnel may start from the quarry on this tier. */
    private int tunnelRange() {
        return QuarryMath.tunnelRange(tuning(), tile.tier());
    }

    private NumberInput afterSpec() {
        return NumberInput.items(0, tunnelRange());
    }

    /** #537: Start after, in blocks past the casings. */
    private void setAfter(long v) {
        if (locked()) return;
        int a = (int) Math.max(0, Math.min(tunnelRange(), v));
        if (a == tile.after.get()) {
            show(a >= tunnelRange() ? tr("msg.after_max", tunnelRange()) : tr("msg.size_same"));
            return;
        }
        Spec s = spec();
        send(s.withStart(a, false, 0, 0));
        show(tr("msg.after", a));
    }

    /** #537: back to Start after (the Laser Drill's mark cleared). */
    private void clearMark() {
        if (locked()) return;
        Spec s = spec();
        send(s.withStart(s.after(), false, 0, 0));
        show(tr("msg.mark_cleared"));
    }

    private Component markedLine() {
        return tr("tmark.at", tile.getBlockPos().getX() + tile.tx.get(), py() + tile.ty.get(), tile.getBlockPos().getZ() + tile.tz.get(),
                tr("dir." + QuarryMath.DIR_NAMES[tile.dir.get()]));
    }

    private List<Component> markedTip() {
        return lockedLine(new ArrayList<>(List.of(tr("tmark"), markedLine().copy().withStyle(GadgetView.value()), tr("tmark.info").withStyle(ChatFormatting.GRAY),
                tr("tmark.clear").withStyle(ChatFormatting.GRAY))));
    }

    private List<Component> afterTip() {
        boolean box = spec().boxArea(); // #586: a Flatten too
        return withHints(new ArrayList<>(List.of(tr("after"), tr("after.now", tile.after.get()).withStyle(GadgetView.value()),
                tr(box ? "after.info.box" : "after.info", tunnelRange()).withStyle(ChatFormatting.GRAY),
                tr(box ? "side.drill" : "tmark.how").withStyle(ChatFormatting.GRAY))), afterSpec());
    }

    private void setTunnel(int size, int len, int y, boolean lights) {
        if (locked()) return;
        send(spec().withTunnel(size, len, y, lights));
        show(tr("msg.tunnel", size, size, len, py() + y));
    }

    // ------------------------------------------------------------------ the estimate

    private QuarryMath.Plan setupPlan() {
        return tile.planOf(spec());
    }

    private Component estimateChunks() {
        QuarryMath.Plan p = setupPlan();
        if (p == null) return Component.empty();
        String no = QuarryMath.refusal(spec(), p, tuning(), tile.tier());
        if ("box_too_wide".equals(no)) return tr("est.too_wide", boxMax()).withStyle(ChatFormatting.RED);
        // #533: what the count is (a 4-chunk lane 3 wide is 12 chunks), against the limit
        MutableComponent c = mode() == QuarryMath.LANE
                ? tr("est.chunks.lane", p.chunks(), tile.length.get(), QuarryMath.width(tuning(), tile.tier()), tuning().maxChunks())
                : tr("est.chunks", p.chunks(), tuning().maxChunks());
        return no != null ? c.withStyle(ChatFormatting.RED) : c;
    }

    /** The Setup estimate's numbers: its lang key, blocks, OP (with the modules) and seconds (at the modules' speed). */
    private record EstNums(String key, long blocks, long op, long secs) {}

    private Component estimateWork() {
        EstNums n = estimateNums();
        if (n == null) return Component.empty();
        Component op = QuarryMath.creative(tile.tier()) ? tr("free") : Component.literal(QuarryOp.op(n.op()));
        return tr(n.key(), NumberFormat.full(n.blocks()), op, NumberFormat.duration(n.secs()));
    }

    private @org.jetbrains.annotations.Nullable EstNums estimateNums() {
        QuarryMath.Plan p = setupPlan();
        if (p == null) return null;
        QuarryMath.Estimate e = QuarryMath.estimate(p, tuning(), tile.tier(), tile.getBlockPos().getX(), py(), tile.getBlockPos().getZ());
        long blocks = e.blocks(), opNow = QuarryModules.withPercent(e.op(), tile.modulePercent()), secs = e.seconds();
        String key = mode() == QuarryMath.LANE ? "est.work.about" : "est.work";
        if (mode() == QuarryMath.FLAT) { // #586 fix: from the ground the server read (cut and fill); else the sky box, labelled
            QuarryFlatten.Estimate f = tile.flatShown(p);
            key = f == null ? "est.work.flatten.most" : f.unloaded() > 0 ? "est.work" : "est.work.about";
            if (f != null) {
                blocks = f.blocks();
                opNow = QuarryModules.withPercent(f.cutOp(), tile.modulePercent()) + f.fillOp(); // modules add to the dig, not the fill
                secs = f.seconds(QuarryMath.speed(tuning(), tile.tier()));
            }
        }
        // part 4b: Speed and Efficiency change the speed; #572: each head past the first adds extraHeadPercent
        QuarryModules.Active a = tile.activeModules();
        double faster = QuarryModules.speedFactor(tile.effects(), a) * QuarryMath.headsFactor(Math.min(a.heads(), QuarryMath.HEADS[tile.tier()]), tile.extraHeadPercent());
        if (faster > 0) secs = (long) Math.ceil(secs / faster);
        return new EstNums(key, blocks, opNow, secs);
    }

    /**
     * #520 option 7: a job's OP against the store and the input now: "Needs 41M OP: 2.6x your store", then whether the
     * store pays for it, the input keeps up, or how long it takes at the input (power-limited). Nothing for Creative.
     */
    private void versusTip(List<Component> l, long op, long secs) {
        if (QuarryMath.creative(tile.tier())) return;
        QuarryPower.Status st = tile.screen.powerStatus();
        long capped = dev.restjack.draconicascension.quarry.QuarryThrottle.cappedSeconds(op, secs, tile.powerCap.get()); // #520 option 6
        if (capped > secs) l.add(tr("est.power.cap", QuarryOp.opt(tile.powerCap.get()), NumberFormat.duration(capped)).withStyle(ChatFormatting.AQUA));
        secs = capped;
        QuarryPower.Versus v = QuarryPower.versus(op, secs, st.stored(), st.cap(), st.in());
        if (v == null) return;
        l.add((v.times() >= 1 ? tr("est.power.store", QuarryOp.op(op), NumberFormat.decimal(v.times()))
                : tr("est.power.store.part", QuarryOp.op(op), Math.max(1, Math.round(v.times() * 100)))).withStyle(ChatFormatting.GOLD));
        String in = QuarryOp.opt(st.in());
        l.add((switch (v.fit()) {
            case STORE_COVERS -> tr("est.power.covers");
            case KEEPS_UP -> tr("est.power.keeps_up", in);
            case LIMITED -> tr("est.power.limited", in, NumberFormat.duration(v.seconds()));
            case SHORT -> tr("est.power.short", v.covered());
            case UNKNOWN -> tr("est.power.unknown");
        }).withStyle(switch (v.fit()) {
            case LIMITED, SHORT -> ChatFormatting.GOLD;
            case UNKNOWN -> ChatFormatting.GRAY;
            default -> ChatFormatting.GREEN;
        }));
    }

    /** #586 fix: the Flatten lines of the estimate's tooltip: cut and fill apart, or why it is the most it can be. */
    private void flattenTip(List<Component> l) {
        QuarryFlatten.Estimate f = tile.flatShown(setupPlan());
        if (f == null) {
            l.add(tr("est.flatten.most").withStyle(ChatFormatting.GOLD));
            return;
        }
        l.add(tr("est.flatten.cut", NumberFormat.full(f.cut())).withStyle(GadgetView.value()));
        l.add(tr("est.flatten.fill", NumberFormat.full(f.fill()), tile.moduleCosts().restore()).withStyle(GadgetView.value()));
        if (f.deep() > 0) l.add(tr("est.flatten.deep", NumberFormat.full(f.deep()), QuarryFlatten.CAP).withStyle(ChatFormatting.GOLD));
        if (f.unloaded() > 0) l.add(tr("est.flatten.unloaded", f.unloaded()).withStyle(ChatFormatting.GOLD));
    }

    private List<Component> estimateTip() {
        List<Component> l = new ArrayList<>(List.of(tr("est"), estimateChunks(), estimateWork(), tr(mode() == QuarryMath.FLAT ? "est.info.flatten" : "est.info").withStyle(ChatFormatting.GRAY),
                tr("est.modules", tile.modulePercent()).withStyle(ChatFormatting.GOLD),
                tr("est.cap", tuning().maxChunks()).withStyle(ChatFormatting.GRAY), tr("est.loaded").withStyle(ChatFormatting.GRAY)));
        EstNums n = estimateNums();
        if (n != null) versusTip(l, n.op(), n.secs()); // #520 option 7
        if (mode() == QuarryMath.TUNNEL && tile.lights.get()) l.add(tunnelNeeds().withStyle(ChatFormatting.GOLD)); // #538
        if (mode() == QuarryMath.FLAT) { // #586: the fill is built in; #586 fix: cut and fill on their own lines
            flattenTip(l);
            l.add(tr("est.flatten", QuarryFlatten.CAP).withStyle(ChatFormatting.GRAY));
        }
        return l;
    }

    // ------------------------------------------------------------------ Jobs (#534: Job and Queue in one tab)

    private static final QuarryJobLayout L = jobLayout();

    /**
     * #534: the Jobs tab: the card (running: the job's name, a progress bar with the percent and time left, chunk and
     * layer, power, and a warning only when one applies; done: the summary; idle: what waits), the Up next list (each job
     * with its time, up / down / remove, a click loads it into Setup for editing; the total under it) and the map with its
     * legend (hidden for a one-chunk job or without a map).
     */
    private void buildJob(GuiElement<?> g) {
        place(new QuarryJobParts.Card(g).setTooltip(this::cardTip), g, L.card.x(), L.card.y(), L.card.w(), L.card.h());
        at(text(g, this::cardTitle).setTooltip(this::cardTip), g, L.lines[0]);
        GuiElement<?> bar = group(g, () -> cardKind() == QuarryJobCard.Kind.RUNNING);
        at(new QuarryJobParts.Bar(bar, this::progress, () -> tile.running.get() ? QuarryJobMap.WORKING : QuarryJobMap.WAITING).setTooltip(this::cardTip), bar, L.bar);
        at(text(bar, this::progressLine).setTooltip(this::cardTip), bar, L.barText);
        GuiElement<?> notRunning = group(g, () -> cardKind() != QuarryJobCard.Kind.RUNNING);
        at(text(notRunning, () -> cardLine(1)).setTooltip(this::cardTip), notRunning, L.lines[1]);
        for (int k = 2; k < L.lines.length; k++) {
            int ki = k;
            at(text(g, () -> cardLine(ki)).setTooltip(this::cardTip), g, L.lines[k]);
        }
        // the map and its legend, only when there is one to show
        GuiElement<?> withMap = group(g, this::mapShown);
        at(new QuarryJobMap(withMap, () -> tile, this::mapCellTip, this::controllerChunk).setTooltip(this::mapTip), withMap, L.mapBox);
        at(new QuarryJobParts.Legend(withMap, List.of(
                new QuarryJobParts.Key(QuarryJobMap.DONE, () -> tr("map.key.done"), () -> true),
                new QuarryJobParts.Key(QuarryJobMap.WORKING, () -> tr("map.key.working"), () -> true),
                new QuarryJobParts.Key(QuarryJobMap.WAITING, () -> tr("map.key.waiting"), () -> true),
                new QuarryJobParts.Key(QuarryJobMap.ORE, () -> tr("map.key.ores"), this::oresKnown))).setTooltip(this::mapTip), withMap, L.legend);
        // Up next: two sets of parts, beside the map or the whole width
        for (boolean map : new boolean[]{true, false}) {
            boolean m = map;
            GuiElement<?> list = group(g, () -> mapShown() == m);
            at(text(list, this::queueHeading).setTooltip(this::queueTip), list, L.queueHead(m));
            at(text(list, this::queueTotal).setTooltip(this::queueTip), list, L.total(m));
            for (int i = 0; i < QuarryJobLayout.ROWS; i++) {
                int ri = i;
                QuarryJobLayout.Row r = L.row(i, m);
                GuiElement<?> row = group(list, () -> ri < tile.queued().size());
                // the job's words: a click loads it into Setup for editing (again: stops editing)
                at(text(row, () -> queueRowText(ri)).setTooltip(() -> queueRowTip(ri)), row, r.text());
                at(new GuiButton(row).setTooltip(() -> queueRowTip(ri)).onPress(() -> tile.requestQueueEdit(ri)), row, r.text());
                at(text(row, () -> queueTime(ri)).setTooltip(() -> queueRowTip(ri)), row, r.time());
                at(FlatButton.create(row, () -> UiFont.pixel("^")).setTooltip(() -> List.of(tr("queue.up"))).setDisabled(() -> ri == 0)
                        .onPress(() -> tile.requestQueueMove(ri, -1)), row, r.up());
                at(FlatButton.create(row, () -> UiFont.pixel("v")).setTooltip(() -> List.of(tr("queue.down")))
                        .setDisabled(() -> ri >= tile.queued().size() - 1).onPress(() -> tile.requestQueueMove(ri, 1)), row, r.down());
                at(FlatButton.create(row, () -> UiFont.pixel("x")).setTooltip(() -> List.of(tr("queue.remove")))
                        .onPress(() -> tile.requestQueueRemove(ri)), row, r.remove());
            }
            GuiElement<?> none = group(list, () -> tile.queued().isEmpty());
            at(text(none, () -> tr("queue.none").withStyle(ChatFormatting.DARK_GRAY)).setTooltip(this::queueTip), none,
                    new QuarryJobLayout.Rect("none", L.x, L.row(0, m).text().y(), L.listW(m), QuarryJobLayout.TEXT_H));
        }
    }

    /** #534: the Jobs tab's parts, from this screen's numbers. */
    static QuarryJobLayout jobLayout() {
        return new QuarryJobLayout(X, CW, PAGE_Y, BUTTONS_Y);
    }

    private static <E extends GuiElement<?>> E at(E e, GuiElement<?> parent, QuarryJobLayout.Rect r) {
        return place(e, parent, r.x(), r.y(), r.w(), r.h());
    }

    /**
     * #534: the button rows. Setup: Start and Add to queue (Save while a queued job is being edited). Jobs: Start (Resume,
     * Continue at a find; with no job it runs the first queued one), Stop, Cancel job and Restore (#527). The Modules,
     * Restore and Sides tabs have none.
     */
    private void buildButtons(GuiElement<?> root) {
        GuiElement<?> setup = group(root, () -> page == SETUP);
        at(FlatButton.create(setup, () -> tr(tile.jobOn.get() && !tile.running.get() ? "resume" : "start")).setTooltip(this::setupStartTip)
                .setDisabled(() -> tile.running.get()).onPress(tile::requestStart), setup, L.setupButtons(0));
        at(FlatButton.create(setup, this::queueAddLabel).setTooltip(this::queueAddTip)
                .setDisabled(() -> tile.queueEdit.get() < 0 && tile.queued().size() >= QuarryMath.QUEUE_MAX).onPress(tile::requestQueueAdd), setup, L.setupButtons(1));
        GuiElement<?> jobs = group(root, () -> page == JOB);
        int[] bw = QuarryJobLayout.JOB_BUTTONS;
        at(FlatButton.create(jobs, () -> tr(tile.jobOn.get() && !tile.running.get() ? "resume" : "start"))
                .setTooltip(this::startTip).setDisabled(() -> tile.running.get()).onPress(tile::requestStartQueued), jobs, L.button(bw, 0));
        at(FlatButton.create(jobs, () -> tr("stop")).setTooltip(() -> List.of(tr("stop"), tr("stop.info").withStyle(ChatFormatting.GRAY)))
                .setDisabled(() -> !tile.running.get()).onPress(tile::requestStop), jobs, L.button(bw, 1));
        at(FlatButton.create(jobs, () -> tr("clear")).setTooltip(() -> List.of(tr("clear"), tr("clear.info").withStyle(ChatFormatting.GRAY)))
                .setDisabled(() -> tile.running.get() || !tile.jobOn.get() && !tile.finished.get()).onPress(tile::requestClear), jobs, L.button(bw, 2));
        // #527: Restore, a fill-only pass over the job's area (or the Setup area); the first press shows the cost
        at(FlatButton.create(jobs, () -> tr(tile.fillAskShown() != null ? "fill.confirm" : "fill")).setTooltip(this::fillTip)
                .setDisabled(() -> tile.running.get() || !restoreFitted()).onPress(tile::requestFill), jobs, L.button(bw, 3));
    }

    // ------------------------------------------------------------------ the card

    private QuarryJobCard.Kind cardKind() {
        return QuarryJobCard.kind(tile.jobOn.get(), tile.finished.get(), !tile.done.get().isEmpty());
    }

    /** The set job's setup, or null. */
    private @org.jetbrains.annotations.Nullable Spec jobSpecNow() {
        CompoundTag t = tile.jobSpec.get();
        return t.isEmpty() ? null : QuarrySpecs.load(t);
    }

    private Component cardTitle() {
        return switch (cardKind()) {
            case RUNNING -> {
                Spec s = jobSpecNow();
                MutableComponent name = s == null ? tr("mode." + QuarryMath.MODE_NAMES[Math.floorMod(tile.jobMode.get(), QuarryMath.MODES)]) : describe(s).copy();
                yield tile.fillJob.get() ? tr("card.fill", name) : name;
            }
            case DONE -> tr("card.done", describe(QuarrySpecs.load(tile.done.get().getCompoundOrEmpty("spec")))).withStyle(ChatFormatting.GREEN);
            case IDLE -> tile.queued().isEmpty() ? tr("card.idle.none") : tr("card.idle.queued", tile.queued().size());
        };
    }

    private double progress() {
        int[][] m = QuarryTile.mapOf(tile.map.get());
        return QuarryJobCard.progress(m, tile.total.get(), tile.fill.get(), QuarryFrame.FILL_STEPS, tile.fillJob.get(), tile.filled.get(), tile.fillTotal.get());
    }

    /** "42% · about 3 min left", "42% · stopped", "3% · working out the time". */
    private Component progressLine() {
        double p = progress();
        int pct = QuarryJobCard.percent(p);
        if (!tile.running.get()) return tr("card.progress.stopped", pct);
        if (QuarryJobCard.waiting(tile.stateNow())) return tr("card.progress.waiting", pct); // #573: no time left while it waits
        long left = QuarryJobCard.secondsLeft(tile.workTicks.get(), p);
        if (left > 0 && tile.chronoX.get() > 1) left = Math.max(1, left / tile.chronoX.get()); // #587: its ticks run faster than the clock
        return left < 0 ? tr("card.progress.soon", pct) : tr("card.progress", pct, NumberFormat.duration(left));
    }

    /** The card's line {@code k} (1 to 4) for its state; empty when it has nothing there. */
    private Component cardLine(int k) {
        return switch (cardKind()) {
            case RUNNING -> switch (k) {
                case 2 -> chunkLine();
                case 3 -> tile.chronoX.get() > 1 ? powerLine().append(" · ") // #587
                        .append(Component.translatable(dev.restjack.draconicascension.chrono.ChronoSpeed.SPED_KEY, tile.chronoX.get()).withStyle(ChatFormatting.AQUA))
                        : powerLine();
                case 4 -> {
                    Component w = warning();
                    yield w.getString().isEmpty() ? findsLine() : w; // #535: the finds when nothing is wrong
                }
                default -> Component.empty();
            };
            case DONE -> doneLine(k);
            case IDLE -> k == 1 && tile.queued().isEmpty() ? tr("card.idle.none.info").withStyle(ChatFormatting.GRAY)
                    : k == 1 ? tr("card.idle.queued.info").withStyle(ChatFormatting.GRAY)
                    : k == 3 && !QuarryMath.creative(tile.tier()) ? powerLine() : Component.empty(); // #520 option 4
        };
    }

    /** "Chunk 3 of 12 · Y 40 · 2 of 3 heads" (a fill: "Filled 3,200 of 8,100 blocks"). */
    private Component chunkLine() {
        if (tile.fillJob.get()) {
            long n = tile.filled.get(), all = tile.fillTotal.get();
            return all > 0 ? tr("card.filled.of", NumberFormat.full(n), NumberFormat.full(all)) : tr("card.filled", NumberFormat.full(n));
        }
        MutableComponent c = tr("card.chunk", Math.min(tile.index.get() + 1, tile.total.get()), tile.total.get());
        if (tile.layer.get() != 0) c.append(tr("card.sep")).append(tr("row.layer.y", tile.layer.get()));
        int most = QuarryMath.HEADS[tile.tier()];
        if (most > 1) c.append(tr("card.sep")).append(tr("card.heads", tile.activeHeads(), most));
        return c;
    }

    /** Only when one applies: storage full (with the items held), low power, waiting for blocks, a tunnel short of blocks. */
    private Component warning() {
        State s = tile.stateNow();
        if (s == State.OUTPUT_FULL) return tr("card.warn.full", NumberFormat.full(tile.held.get())).withStyle(ChatFormatting.RED);
        if (s == State.NO_POWER) return tr("card.warn.power").withStyle(ChatFormatting.GOLD);
        Component slow = tile.running.get() ? QuarryInfoText.slowLine(tile.screen.powerStatus()) : null; // #520 options 5 and 6
        if (slow != null) return slow;
        if (tile.running.get() && powerLevel() == QuarryPower.Level.LOW) { // #520 option 4: low flag or a draining store
            long lasts = tile.screen.powerStatus().lasts();
            return (lasts >= 0 ? tr("card.warn.power.lasts", NumberFormat.duration(lasts)) : tr("card.warn.power")).withStyle(ChatFormatting.GOLD);
        }
        if (s == State.NO_BLOCKS) return tr("card.warn.blocks").withStyle(ChatFormatting.GOLD);
        if (tile.skipped.get()) return tr("second.skipped").withStyle(ChatFormatting.GOLD);
        if (tile.held.get() > 0) return tr("card.warn.held", NumberFormat.full(tile.held.get())).withStyle(ChatFormatting.GOLD);
        if (s.waiting() || s == State.STOPPED) return stateLine();
        return Component.empty();
    }

    /** The finished job's summary: chunks and blocks; time and OP; what Start does now. */
    private Component doneLine(int k) {
        CompoundTag d = tile.done.get();
        boolean fill = d.getBooleanOr("fill", false);
        return switch (k) {
            case 1 -> tr(fill ? "card.done.filled" : "card.done.mined", d.getIntOr("chunks", 0), NumberFormat.full(d.getLongOr("blocks", 0L)));
            case 2 -> tr("card.done.took", NumberFormat.durationTicks(d.getLongOr("ticks", 0L)),
                    QuarryMath.creative(tile.tier()) ? tr("power.creative") : Component.literal(QuarryOp.fullOp(d.getLongOr("op", 0L))));
            case 3 -> (tile.queued().isEmpty() ? tr("card.idle.none.info") : tr("card.idle.queued.info")).withStyle(ChatFormatting.GRAY);
            case 4 -> findsLine(); // #535
            default -> Component.empty();
        };
    }

    /** #535: "Finds 3 · Spawner at 10 -20 33" (the newest); empty with none. */
    private Component findsLine() {
        List<CompoundTag> f = QuarryTile.findList(tile.finds.get());
        if (f.isEmpty()) return Component.empty();
        return tr("card.finds", f.size() + QuarryTile.findsMore(tile.finds.get()), QuarryTile.findLine(f.get(f.size() - 1))).withStyle(ChatFormatting.GOLD);
    }

    /** #535: the card's tooltip lists every find (kept, or stepped over). */
    private void findsTip(List<Component> l) {
        List<CompoundTag> f = QuarryTile.findList(tile.finds.get());
        if (f.isEmpty()) return;
        l.add(tr(tile.keepFinds.get() ? "finds.list.keep" : "finds.list").withStyle(ChatFormatting.GOLD));
        for (CompoundTag c : f) l.add(Component.literal(" ").append(QuarryTile.findLine(c)).withStyle(ChatFormatting.WHITE));
        int more = QuarryTile.findsMore(tile.finds.get());
        if (more > 0) l.add(tr("finds.more", more).withStyle(ChatFormatting.GRAY));
    }

    private List<Component> cardTip() {
        List<Component> l = new ArrayList<>(List.of(tr("card")));
        switch (cardKind()) {
            case RUNNING -> {
                l.add(cardTitle());
                l.add(progressLine());
                l.add(tr("card.running.info").withStyle(ChatFormatting.GRAY));
                l.add(tr("job.fee", NumberFormat.decimal(tuning().feePercent()[tile.tier()])).withStyle(ChatFormatting.GOLD));
                l.add(tr("power.draw.info").withStyle(ChatFormatting.GRAY));
                powerTip(l); // #520 option 4
            }
            case DONE -> {
                l.add(cardTitle());
                l.add(tr("card.done.info").withStyle(ChatFormatting.GRAY));
            }
            case IDLE -> {
                l.add(tr("card.idle.info").withStyle(ChatFormatting.GRAY));
                powerTip(l); // #520 option 4
            }
        }
        if (cardKind() != QuarryJobCard.Kind.IDLE) findsTip(l);
        jobExtrasTip(l);
        if (cardKind() != QuarryJobCard.Kind.IDLE) QuarryReportView.cardTip(l, tile); // #582
        return l;
    }

    /** #580: the items the Filter destroyed this job (or the finished one). */
    private void jobExtrasTip(List<Component> l) {
        long trashed = switch (cardKind()) {
            case RUNNING -> tile.trashed.get();
            case DONE -> tile.done.get().getLongOr("trashed", 0L);
            case IDLE -> 0L;
        };
        if (trashed > 0) l.add(tr("card.trashed", NumberFormat.full(trashed)).withStyle(ChatFormatting.GRAY));
        if (tile.xp() > 0) l.add(xpLine().copy().withStyle(ChatFormatting.GREEN)); // #581
    }

    // ------------------------------------------------------------------ the map

    /** The map shows with more than one chunk to draw, while a job is set or its summary is kept. */
    private boolean mapShown() {
        if (cardKind() == QuarryJobCard.Kind.IDLE) return false;
        CompoundTag now = tile.map.get();
        if (now != chunksFrom) { // worked out again only when the synced map changes
            chunksFrom = now;
            chunks = QuarryJobMap.grid(QuarryTile.mapOf(now)).cells().size();
        }
        return chunks > 1;
    }

    private Object chunksFrom;
    private int chunks;

    private int[] controllerChunk() {
        return new int[]{tile.getBlockPos().getX() >> 4, tile.getBlockPos().getZ() >> 4};
    }

    /** The Ore Scanner is on, or a chunk was scanned: the legend shows the ores' colour. */
    private boolean oresKnown() {
        if (tile.activeModules().has(QuarryModules.Kind.ORE_SCANNER)) return true;
        for (int[] p : QuarryTile.mapOf(tile.map.get())) if (p[3] >= 0) return true;
        return false;
    }

    private List<Component> mapTip() {
        List<Component> l = new ArrayList<>(List.of(tr("map"), tr("map.info").withStyle(ChatFormatting.GRAY)));
        if (oresKnown()) {
            l.add(oresLine().copy().withStyle(ChatFormatting.GOLD));
            l.add(tr("map.legend").withStyle(ChatFormatting.GRAY));
        }
        return l;
    }

    private Component oresLine() {
        int[][] m = QuarryTile.mapOf(tile.map.get());
        int ores = 0, scanned = 0, skipped = 0;
        for (int[] p : m) {
            if (p[3] >= 0) {
                scanned++;
                ores += p[3];
            }
            if (p[2] == QuarryTile.MAP_SKIPPED) skipped++;
        }
        if (scanned == 0) return tr("map.ores.none_yet");
        return tr("map.ores", NumberFormat.full(ores), scanned, skipped);
    }

    private List<Component> mapCellTip(QuarryJobMap.Cell c) {
        String st = switch (c.state()) {
            case QuarryTile.MAP_WORKING -> "working";
            case QuarryTile.MAP_DONE -> "done";
            case QuarryTile.MAP_SKIPPED -> "skipped";
            default -> "waiting";
        };
        List<Component> l = new ArrayList<>(List.of(tr("map.chunk", c.cx(), c.cz(), c.cx() << 4, c.cz() << 4), tr("map.state." + st).withStyle(ChatFormatting.GRAY)));
        l.add(tr("map.cell.mined", NumberFormat.full(c.mined())));
        if (c.ores() >= 0) l.add(tr("map.cell.ores", c.ores()).withStyle(ChatFormatting.GOLD));
        else if (oresKnown()) l.add(tr("map.cell.unscanned").withStyle(ChatFormatting.GOLD));
        return l;
    }

    // ------------------------------------------------------------------ Up next

    private Component queueHeading() {
        int n = tile.queued().size();
        return n == 0 ? tr("queue") : tr("queue.n", n);
    }

    private MutableComponent queueRowText(int i) {
        List<Spec> q = tile.queued();
        if (i >= q.size()) return Component.empty();
        MutableComponent c = Component.literal((i + 1) + ". ").append(describe(q.get(i)));
        return tile.queueEdit.get() == i ? c.withStyle(ChatFormatting.GOLD) : c; // being edited on Setup
    }

    /** A queued job's estimate: blocks, OP and seconds (at the speed the modules give now), or null when it can't be worked out. */
    private QuarryMath.@org.jetbrains.annotations.Nullable Estimate queueEstimate(int i) {
        List<Spec> q = tile.queued();
        if (i >= q.size()) return null;
        Object key = java.util.List.of(tile.queue.get(), tile.modulePercent(), tile.activeHeads(), tile.mods.get());
        if (!key.equals(estFrom)) { // worked out again only when the queue or the modules change
            estFrom = key;
            estCache = new QuarryMath.Estimate[QuarryMath.QUEUE_MAX + 1];
        }
        if (i < estCache.length && estCache[i] != null) return estCache[i];
        QuarryMath.Estimate e = estimateOf(q.get(i));
        if (i < estCache.length) estCache[i] = e;
        return e;
    }

    private Object estFrom;
    private QuarryMath.Estimate[] estCache = new QuarryMath.Estimate[0];

    private QuarryMath.@org.jetbrains.annotations.Nullable Estimate estimateOf(Spec s) {
        QuarryMath.Plan p = tile.planOf(s);
        if (p == null) return null;
        QuarryMath.Estimate e = QuarryMath.estimate(p, tuning(), tile.tier(), tile.getBlockPos().getX(), py(), tile.getBlockPos().getZ());
        return new QuarryMath.Estimate(e.blocks(), QuarryModules.withPercent(e.op(), tile.modulePercent()), fasterSeconds(e.seconds()));
    }

    /** Part 4b: Speed and Efficiency change the speed; #572: each head past the first adds extraHeadPercent. */
    private long fasterSeconds(long secs) {
        QuarryModules.Active a = tile.activeModules();
        double faster = QuarryModules.speedFactor(tile.effects(), a) * QuarryMath.headsFactor(Math.min(a.heads(), QuarryMath.HEADS[tile.tier()]), tile.extraHeadPercent());
        return faster <= 0 ? secs : (long) Math.ceil(secs / faster);
    }

    private Component queueTime(int i) {
        QuarryMath.Estimate e = queueEstimate(i);
        return e == null ? Component.empty() : Component.literal(NumberFormat.durationShort(e.seconds())).withStyle(ChatFormatting.GRAY);
    }

    private Component opOf(long op) {
        return QuarryMath.creative(tile.tier()) ? tr("free") : Component.literal(QuarryOp.op(op));
    }

    private List<Component> queueRowTip(int i) {
        List<Spec> q = tile.queued();
        if (i >= q.size()) return List.of();
        List<Component> l = new ArrayList<>(List.of(queueRowText(i)));
        QuarryMath.Estimate e = queueEstimate(i);
        if (e != null) l.add(tr(q.get(i).mode() == QuarryMath.LANE ? "est.work.about" : "est.work", NumberFormat.full(e.blocks()), opOf(e.op()),
                NumberFormat.duration(e.seconds())).withStyle(ChatFormatting.GOLD));
        if (e != null) versusTip(l, e.op(), e.seconds()); // #520 option 7
        l.add(tr(tile.queueEdit.get() == i ? "queue.editing" : "queue.edit").withStyle(ChatFormatting.GRAY));
        return l;
    }

    /** "Total: 3 h 10 min, 25.1M OP" for every queued job. */
    private Component queueTotal() {
        List<Spec> q = tile.queued();
        if (q.isEmpty()) return Component.empty();
        long secs = 0, op = 0;
        for (int i = 0; i < q.size(); i++) {
            QuarryMath.Estimate e = queueEstimate(i);
            if (e == null) continue;
            secs += e.seconds();
            op += e.op();
        }
        return tr("queue.total", NumberFormat.duration(secs), opOf(op)).withStyle(ChatFormatting.GRAY);
    }

    /** #527: the Jobs tab's Restore: what it fills, with what, and the cost the first press showed. */
    private List<Component> fillTip() {
        List<Component> l = new ArrayList<>(List.of(tr("fill"), tr("fill.info").withStyle(ChatFormatting.GRAY)));
        l.add(tr("fill.with", tr("restore.with." + QuarryRestoreSettings.FILL_KEYS[rset().fillWith()])).withStyle(ChatFormatting.GOLD));
        l.add(tr("fill.with.info").withStyle(ChatFormatting.GRAY));
        if (tile.running.get()) l.add(Component.translatable("msg.draconicascension.quarry.fill.stop_first").withStyle(ChatFormatting.RED));
        else if (tile.jobOn.get()) l.add(tr("fill.job").withStyle(ChatFormatting.GRAY));
        long[] a = tile.fillAskShown();
        if (a != null) {
            l.add(tr("fill.ask").withStyle(ChatFormatting.GOLD));
            l.add(tr("fill.blocks", NumberFormat.full(a[0])));
            l.add(tr("fill.power", QuarryMath.creative(tile.tier()) ? tr("power.creative") : Component.literal(QuarryOp.fullOp(a[1]))));
            if (a[2] > 0) l.add(tr("fill.missing", NumberFormat.full(a[2])).withStyle(ChatFormatting.RED));
            if (a[3] > 0) l.add(tr("fill.unloaded", a[3]).withStyle(ChatFormatting.GRAY));
            int[] little = tile.fillAskLittle(); // #594: almost nothing to put back
            if (little != null) l.add(tr("fill.little", NumberFormat.full(little[0]), NumberFormat.full(little[1])).withStyle(ChatFormatting.RED));
            groundLines(l, tile.fillAskFrom()); // #589: where the ground comes from, so a short restore is explained
        } else {
            groundLines(l, tile.screenFrom()); // #594: also before the first press
            if (!tile.running.get()) l.add(tr("fill.first").withStyle(ChatFormatting.DARK_GRAY));
        }
        return restoreHead(l);
    }

    /** #589, #594: the Restore's ground source line (columns saved, from the world seed, level), when known. */
    private void groundLines(List<Component> l, int @org.jetbrains.annotations.Nullable [] from) {
        if (from == null) return;
        l.add(tr("fill.ground", NumberFormat.full(from[0]), NumberFormat.full(from[1]), NumberFormat.full(from[2]))
                .withStyle(from[2] > 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        if (from[3] > 0) l.add(tr("fill.ground.checking", from[3]).withStyle(ChatFormatting.GRAY));
        if (from[2] > 0) l.add(tr("fill.ground.level").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> infoTip(String k, boolean on) {
        return List.of(tr(k), onOff(on), tr(k + ".info").withStyle(ChatFormatting.GRAY));
    }

    /** One line for a job: "Box 25 x 25 x 25, Y 40 to 64", "Lane north, 4 chunks, to bedrock", "Tunnel 3 x 3 east, 64 long, Y 12". */
    Component describe(Spec s) {
        int py = py();
        return switch (s.mode()) {
            case QuarryMath.BOX -> tr("describe.box", s.bw(), s.bl(), s.bh(), py + s.by(), py + s.boxTop());
            case QuarryMath.TUNNEL -> tr("describe.tunnel", s.tsize(), s.tsize(), tr("dir." + QuarryMath.DIR_NAMES[s.dir()]), s.tlength(), py + s.ty());
            case QuarryMath.FLAT -> tr("describe.flatten", s.bw(), s.bl(), py + s.by()); // #586
            // #534: the lane's chunks as long x wide ("4 x 3 chunks"), so the 12 chunks on the Jobs tab add up
            default -> tr("describe.lane", tr("dir." + QuarryMath.DIR_NAMES[s.dir()]), s.length(), QuarryMath.width(tuning(), tile.tier()),
                    s.floor() == QuarryMath.FLOOR_BEDROCK ? tr("floor.bedrock") : tr("floor.now", s.floor()));
        };
    }

    // ------------------------------------------------------------------ words

    /** #533: what the job mines: 0 Everything, 1 Drain only (#516, #575). */
    private int doing() {
        return tile.drainOnly.get() ? 1 : 0;
    }

    private List<Component> mineTip(int k) {
        List<Component> l = new ArrayList<>(List.of(tr("mine"), tr(k == 1 ? "mine.liquids" : "mine.all").withStyle(GadgetView.value()),
                tr(k == 1 ? "mine.liquids.info" : "mine.all.info").withStyle(ChatFormatting.GRAY)));
        if (k == 1 && !tile.activeModules().liquidVoid()) l.add(tr("mine.liquids.void").withStyle(ChatFormatting.RED));
        return lockedLine(l);
    }

    private List<Component> lockedLine(List<Component> l) {
        if (!editable()) l.add(tr("msg.job_set").withStyle(GadgetView.good(false)));
        return l;
    }

    private List<Component> withHints(List<Component> l, NumberInput spec) {
        l.addAll(ScreenKit.hints(spec.hints(0)));
        return lockedLine(l);
    }

    private List<Component> modeTip() {
        return lockedLine(new ArrayList<>(List.of(tr("mode"), tr("mode." + QuarryMath.MODE_NAMES[mode()]).withStyle(GadgetView.value()),
                tr("mode." + QuarryMath.MODE_NAMES[mode()] + ".info").withStyle(ChatFormatting.GRAY))));
    }

    private List<Component> dirTip() {
        return lockedLine(new ArrayList<>(List.of(tr("where"), tr("dir." + QuarryMath.DIR_NAMES[tile.dir.get()]).withStyle(GadgetView.value()),
                tr(mode() == QuarryMath.TUNNEL ? "dir.tunnel.info" : "dir.info").withStyle(ChatFormatting.GRAY))));
    }

    private List<Component> sideTip() {
        int s = tile.side.get();
        return lockedLine(new ArrayList<>(List.of(tr("where"), (s < 0 ? tr("side.marked") : tr("dir." + QuarryMath.DIR_NAMES[s])).withStyle(GadgetView.value()),
                tr("side.info").withStyle(ChatFormatting.GRAY), tr("side.drill").withStyle(ChatFormatting.GRAY))));
    }

    private List<Component> sizeTip() {
        return withHints(new ArrayList<>(List.of(tr("size"), tr("size.now", tile.bw.get(), tile.bl.get()).withStyle(GadgetView.value()),
                tr("size.info", boxMax()).withStyle(ChatFormatting.GRAY), tr("height.of", tile.bh.get()).withStyle(ChatFormatting.GRAY))), NumberInput.items(1, boxMax()));
    }

    private List<Component> topTip() {
        return withHints(new ArrayList<>(List.of(tr("top"), tr("floor.now", py() + spec().boxTop()).withStyle(GadgetView.value()),
                rel(spec().boxTop()).copy().withStyle(ChatFormatting.GOLD), tr("quarry.at", py()).withStyle(ChatFormatting.GRAY),
                tr("top.info").withStyle(ChatFormatting.GRAY))), NumberInput.numbers(minY(), maxY()));
    }

    /** #586: Level at Y. */
    private List<Component> levelTip() {
        return withHints(new ArrayList<>(List.of(tr("level"), tr("floor.now", py() + tile.by.get()).withStyle(GadgetView.value()),
                rel(tile.by.get()).copy().withStyle(ChatFormatting.GOLD), tr("quarry.at", py()).withStyle(ChatFormatting.GRAY),
                tr("level.info").withStyle(ChatFormatting.GRAY), tr("level.fill", QuarryFlatten.CAP).withStyle(ChatFormatting.GRAY),
                tr("level.land").withStyle(ChatFormatting.GRAY))), levelSpec());
    }

    private List<Component> bottomTip() {
        return withHints(new ArrayList<>(List.of(tr("floor"), tr("floor.now", py() + tile.by.get()).withStyle(GadgetView.value()),
                rel(tile.by.get()).copy().withStyle(ChatFormatting.GOLD), tr("height.of", tile.bh.get()).withStyle(ChatFormatting.GOLD),
                tr("quarry.at", py()).withStyle(ChatFormatting.GRAY), tr("floor.box.info").withStyle(ChatFormatting.GRAY))), NumberInput.numbers(minY(), maxY()));
    }

    private List<Component> tsizeTip() {
        return withHints(new ArrayList<>(List.of(tr("tsize"), tr("tsize.now", tile.tsize.get(), tile.tsize.get(), tile.tlength.get()).withStyle(GadgetView.value()),
                tr("tsize.info").withStyle(ChatFormatting.GRAY))), NumberInput.items(QuarryMath.TUNNEL_MIN, QuarryMath.TUNNEL_MAX));
    }

    private List<Component> tlengthTip() {
        return withHints(new ArrayList<>(List.of(tr("tlength"), tr("tlength.now", tile.tlength.get()).withStyle(GadgetView.value()),
                tr("tlength.info").withStyle(ChatFormatting.GRAY))), NumberInput.items(1, QuarryMath.TUNNEL_LENGTH_MAX));
    }

    private List<Component> tyTip() {
        return withHints(new ArrayList<>(List.of(tr("ty"), tr("floor.now", py() + tile.ty.get()).withStyle(GadgetView.value()),
                rel(tile.ty.get()).copy().withStyle(ChatFormatting.GOLD), tr("quarry.at", py()).withStyle(ChatFormatting.GRAY),
                tr("ty.info").withStyle(ChatFormatting.GRAY))), NumberInput.numbers(minY() + 1, maxY()));
    }

    private List<Component> lightsTip() {
        return lockedLine(new ArrayList<>(List.of(tr("lights"), onOff(tile.lights.get()), tr("lights.info").withStyle(ChatFormatting.GRAY),
                stockLine().copy().withStyle(ChatFormatting.GOLD), tunnelNeeds().withStyle(ChatFormatting.GRAY))));
    }

    /** #538: what a Tunnel's floor and lights take at most: a floor block under every spot, a torch every 8 blocks. */
    private MutableComponent tunnelNeeds() {
        Spec s = spec();
        return tr("lights.needs", NumberFormat.full((long) s.tsize() * s.tlength()), QuarryMath.lightsIn(s));
    }

    private List<Component> previewTip() {
        return List.of(tr("preview"), onOff(QuarryPreview.on(tile.getBlockPos())), tr("preview.info").withStyle(ChatFormatting.GRAY));
    }

    private static Component onOff(boolean on) {
        return Component.translatable(on ? "screen.draconicascension.gadget.on" : "screen.draconicascension.gadget.off").withStyle(GadgetView.good(on));
    }

    private List<Component> lengthTip() {
        List<Component> l = new ArrayList<>(List.of(tr("length"), tr("length.now", tile.length.get(), laneChunks(tile.length.get())).withStyle(GadgetView.value()),
                tr("length.info", QuarryMath.width(tuning(), tile.tier()), tuning().maxChunks()).withStyle(ChatFormatting.GRAY)));
        return withHints(l, lengthSpec());
    }

    private List<Component> floorTip() {
        List<Component> l = new ArrayList<>(List.of(tr("floor"), (tile.floor.get() == QuarryMath.FLOOR_BEDROCK ? tr("floor.bedrock")
                : tr("floor.now", tile.floor.get())).withStyle(GadgetView.value()), rel((int) floorShown() - py()).copy()
                .withStyle(ChatFormatting.GOLD), tr("quarry.at", py()).withStyle(ChatFormatting.GRAY), tr("floor.info").withStyle(ChatFormatting.GRAY)));
        return withHints(l, floorSpec());
    }

    private List<Component> queueTip() {
        return List.of(tr("queue"), tr("queue.info", QuarryMath.QUEUE_MAX).withStyle(ChatFormatting.GRAY));
    }

    private List<Component> queueAddTip() {
        int e = tile.queueEdit.get();
        if (e >= 0) return List.of(queueAddLabel(), tr("queue.save.info", e + 1).withStyle(ChatFormatting.GRAY), describe(spec()).copy().withStyle(ChatFormatting.GOLD),
                tr("queue.editing").withStyle(ChatFormatting.GRAY));
        List<Component> l = new ArrayList<>(List.of(tr("queue.add"), tr("queue.add.info").withStyle(ChatFormatting.GRAY),
                describe(spec()).copy().withStyle(ChatFormatting.GOLD)));
        if (tile.queued().size() >= QuarryMath.QUEUE_MAX) l.add(tr("queue.full", QuarryMath.QUEUE_MAX).withStyle(GadgetView.good(false)));
        return l;
    }

    /** #534: Add to queue, or "Save #2" while queued job 2 is loaded for editing. */
    private Component queueAddLabel() {
        int e = tile.queueEdit.get();
        return e >= 0 ? tr("queue.save", e + 1) : tr("queue.add");
    }

    /** #534: Setup's Start: starts the setup (Resume a stopped job). */
    private List<Component> setupStartTip() {
        List<Component> l = new ArrayList<>(List.of(tr("start"), tr("start.setup.info").withStyle(ChatFormatting.GRAY)));
        if (!tile.jobOn.get()) l.add(estimateChunks());
        if (tile.queueEdit.get() >= 0 && !tile.jobOn.get()) l.add(tr("queue.editing").withStyle(ChatFormatting.GOLD));
        return l;
    }

    private List<Component> startTip() {
        List<Component> l = new ArrayList<>(List.of(tr("start"), tr("start.info").withStyle(ChatFormatting.GRAY)));
        if (!tile.jobOn.get() && !tile.queued().isEmpty()) l.add(tr("start.queued", describe(tile.queued().get(0))).withStyle(ChatFormatting.GOLD)); // #534
        else if (!tile.jobOn.get()) l.add(estimateChunks());
        return l;
    }

    private List<Component> infoLines() {
        return List.of(Component.translatable("tooltip.draconicascension.quarry.controller"), tr("info.build"), tr("info.lane"), tr("info.box"),
                tr("info.tunnel"), tr("info.queue"), tr("info.output"), tr("info.power"), tr("info.modules"), tr("info.waits"), tr("info.loading"), tr("info.forgotten"));
    }

    private List<StatRows.Row> infoStats() {
        QuarryMath.Tuning u = tuning();
        int t = tile.tier();
        return List.of(
                StatRows.row(tr("info.tier"), Component.translatable("tooltip.draconicascension.quarry.tier." + QuarryMath.TIER_NAMES[t])),
                StatRows.row(tr("info.speed"), tr("info.speed.value", NumberFormat.decimal(QuarryMath.speed(u, t)))),
                StatRows.row(tr("info.width"), tr("info.chunks", QuarryMath.width(u, t))),
                StatRows.row(tr("info.box_side"), tr("info.box.value", QuarryMath.boxSide(u, t), QuarryMath.boxSide(u, t))),
                StatRows.row(tr("info.heads"), tr("info.heads.value", QuarryMath.HEADS[t])),
                StatRows.row(tr("info.cost"), QuarryMath.creative(t) ? tr("free") : Component.literal(QuarryOp.op(QuarryMath.cost(u, t, 0)))),
                StatRows.row(tr("info.fee"), tr("info.fee.value", NumberFormat.decimal(u.feePercent()[t]))),
                StatRows.row(tr("info.store"), Component.literal(QuarryOp.op(QuarryMath.buffer(u, t)))),
                StatRows.row(tr("info.cap"), tr("info.chunks", u.maxChunks())),
                StatRows.row(tr("info.loading"), tr(u.chunkLoading() ? (u.onlyOwnerOnline() ? "info.loading.online" : "on") : "off")),
                StatRows.row(tr("info.forgotten_after"), u.forgottenDays() > 0 ? tr("info.forgotten.value", u.forgottenDays()) : tr("off")),
                StatRows.row(tr("info.owner"), tile.ownerShown.get().isEmpty() ? tr("info.owner.none") : Component.literal(tile.ownerShown.get())), // #584
                StatRows.row(tr("access.label"), tr("access." + dev.restjack.draconicascension.quarry.QuarryAccess.KEYS[
                        dev.restjack.draconicascension.quarry.QuarryAccess.load(tile.access.get())])));
    }

    private static StatusState paintOf(State s) {
        return switch (QuarryMath.colour(s)) {
            case 0 -> StatusState.WORKING;
            case 1 -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }

    private MutableComponent stateLine() {
        State s = tile.stateNow();
        int n = tile.queued().size();
        if (s == State.IDLE && n > 0) return StatusBox.paint(tr("state.idle.queued", n), paintOf(s)); // #534: not "set up a job" with jobs waiting
        return StatusBox.paint(tr("state." + s.key()), paintOf(s));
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

    /** The second line: where it mines now (and a tunnel short of blocks or torches), or the job the setup makes. */
    private Component secondLine() {
        if (tile.jobOn.get()) {
            if (tile.skipped.get()) return tr("second.skipped");
            // #573: Restoring chunk while it puts land back
            return tr(QuarryJobCard.restoring(tile.stateNow()) ? "second.restore" : "second.job", tile.chunkX.get(), tile.chunkZ.get(), QuarryMath.creative(tile.tier()) ? tr("power.creative") // #519
                    : tr("second.power", QuarryOp.fullOp(tile.energy.getOPStored()), QuarryOp.opt(tile.drawNow())));
        }
        return describe(spec());
    }

    /** #515: one step of the Control (or the steps to a pick in the panel); the server says the new mode. */
    private void stepRedstone(int steps) {
        tile.requestRedstone(steps);
    }

    private List<Component> statusTip() {
        List<Component> l = new ArrayList<>(List.of(stateLine(), tr("state." + tile.stateNow().key() + ".info").withStyle(ChatFormatting.GRAY)));
        if (tile.skipped.get()) l.add(tr("second.skipped.info").withStyle(ChatFormatting.GOLD));
        if (tile.chronoX.get() > 1) l.add(Component.translatable(dev.restjack.draconicascension.chrono.ChronoSpeed.SPED_KEY, tile.chronoX.get()).withStyle(ChatFormatting.AQUA)); // #587
        if (tile.stateNow() == QuarryMath.State.REDSTONE && control != null && control.idleLine() != null)
            l.add(control.idleLine().withStyle(ChatFormatting.GOLD)); // #515: why (needs a signal, needs none, Always off)
        l.add(tr("hint").withStyle(ChatFormatting.DARK_GRAY));
        return l;
    }

    // ------------------------------------------------------------------ layout helpers

    private interface Step {
        void step(int dir);
    }

    private void numberRow(GuiElement<?> g, int y, Component name, Supplier<NumberInput> spec, LongSupplier current,
                           Consumer<NumberInput.Typed> typed, Step step, Supplier<Component> after, Supplier<List<Component>> tip) {
        numberRow(g, y, name, spec, current, typed, step, after, tip, 0);
    }

    /** A Setup number row; its text after the stepper starts {@code gap} px further right (room for a Max button). */
    private void numberRow(GuiElement<?> g, int y, Component name, Supplier<NumberInput> spec, LongSupplier current,
                           Consumer<NumberInput.Typed> typed, Step step, Supplier<Component> after, Supplier<List<Component>> tip, int gap) {
        label(g, X, y + 3, name, tip);
        stepper(g, X + PILL_X, y, spec, current, typed, step, tip);
        int tx = X + PILL_X + STEP_W + 4 + gap;
        place(text(g, after).setTooltip(tip), g, tx, y + 3, X + CW - tx, 9);
    }

    /** #532: the Max button's width; it sits after a depth row's stepper and pushes the row's text right. */
    static final int MAX_W = 26;
    /** #586: the Shape strip's width (four shapes: the row's room after its name). */
    static final int SHAPE_W = CW - PILL_X;

    /** #532: a Depth to Y row's Max: straight to the world's lowest Y ({@code toBottom}). */
    private void maxButton(GuiElement<?> g, int y, Runnable toBottom, Supplier<List<Component>> tip) {
        place(FlatButton.create(g, () -> tr("floor.max")).setTooltip(() -> {
            List<Component> l = new ArrayList<>(List.of(tr("floor.max"), tr("floor.max.info", minY()).withStyle(ChatFormatting.GRAY)));
            l.addAll(tip.get());
            return l;
        }).setDisabled(() -> !editable()).onPress(() -> {
            if (!locked()) toBottom.run();
        }), g, X + PILL_X + STEP_W + 2, y + 1, MAX_W, 12);
    }

    /** A Setup stepper's width: - (13), the typed box (30) and + (13), 2 px apart. */
    static final int STEP_W = 60;

    /** #536: - , a typed box and + at {@code x} on Setup row {@code y}; the steps come from {@code spec} (Shift, Ctrl). */
    private void stepper(GuiElement<?> g, int x, int y, Supplier<NumberInput> spec, LongSupplier current, Consumer<NumberInput.Typed> typed,
                         Step step, Supplier<List<Component>> tip) {
        place(FlatButton.create(g, () -> UiFont.pixel("-")).setTooltip(tip).setDisabled(() -> !editable()).onPress(() -> {
            if (!locked()) step.step(-1);
        }), g, x, y + 1, 13, 12);
        var tf = NumberBox.create(TK, g, spec, current, Long::toString, typed);
        FlatButton.flatten(tf);
        place(tf.container(), g, x + 15, y + 1, 30, 12);
        tf.container().setTooltip(tip);
        place(FlatButton.create(g, () -> UiFont.pixel("+")).setTooltip(tip).setDisabled(() -> !editable()).onPress(() -> {
            if (!locked()) step.step(1);
        }), g, x + 47, y + 1, 13, 12);
    }

    private static GuiText text(GuiElement<?> g, Supplier<Component> t) {
        return new GuiText(g, t).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true);
    }

    private static void label(GuiElement<?> g, double x, double y, Component text, Supplier<List<Component>> tip) {
        place(text(g, () -> text).setTooltip(tip), g, x, y, PILL_X - 4, 9);
    }

    /** An empty element over the whole window, shown while {@code shown}: a page or a mode's rows. */
    private static GuiElement<?> group(GuiElement<?> parent, Supplier<Boolean> shown) {
        Group g = new Group(parent);
        g.constrain(LEFT, relative(parent.get(LEFT), 0)).constrain(TOP, relative(parent.get(TOP), 0))
                .constrain(WIDTH, literal(W)).constrain(HEIGHT, literal(H));
        g.setEnabled(shown);
        return g;
    }

    private static final class Group extends GuiElement<Group> {
        Group(@NotNull GuiParent<?> parent) {
            super(parent);
        }
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    public static class Screen extends DaContainerScreen<QuarryMenu> {
        public Screen(QuarryMenu menu, Inventory inv, Component title) {
            super(menu, inv, new QuarryScreen());
            getModularGui().setGuiTitle(title);
        }

        /** The export: opened on a page. */
        Screen(QuarryMenu menu, Inventory inv, Component title, int page) {
            super(menu, inv, new QuarryScreen(page));
            getModularGui().setGuiTitle(title);
        }
    }
}

package dev.restjack.draconicascension.chrono.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import dev.restjack.draconicascension.chrono.ChronoLogic;
import dev.restjack.draconicascension.chrono.ChronoMenu;
import dev.restjack.draconicascension.chrono.ChronoTile;
import dev.restjack.draconicascension.ui.ControlPanel;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Chrono Crystal screen (#512), flat look (style guide 1b), 232 x 172, no slots: title only; the energy bar on the left;
 * the On switch; the radius (1 to the tier's limit) and what it speeds up (Machines / Growth / Both) as segment strips;
 * a stats card (speed, area, machines and growing blocks sped up, power a tick, per block); the soft status box (the
 * state, then the power line). Side column: Control (redstone), Settings (theme) and Info.
 */
public class ChronoScreen extends ContainerGuiProvider<ChronoMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.chrono_crystal");
    static final int W = 232, STATUS_H = 34, X = 24, ON_Y = 20, RADIUS_Y = 40, MODE_Y = 56, STATS_Y = 74, STATS_ROWS = 6, PILL_X = 58;
    static final int H = STATS_Y + StatRows.height(STATS_ROWS) + 4 + STATUS_H + 5;
    private static final int GOLD = 0xFFFFAA00;

    private ChronoTile tile;
    private ControlPanel control;
    private Supplier<Component> flash;
    private long flashUntil;
    private int seqAtClick = -1, lastSeq = -1;
    private long serverUntil;

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return FlatWindow.root(gui);
    }

    private static MutableComponent tr(String k, Object... args) {
        return TOOLKIT.translate(k, args);
    }

    private void show(Component c) {
        flash = () -> c;
        flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<ChronoMenu> screenAccess) {
        gui.initStandardGui(W, H);
        tile = screenAccess.getMenu().tile;
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        // #482: the shared Control tab (left click: the Control panel; right click: next mode)
        control = side.control(ControlPanel.create(RedstoneControl.STANDARD, () -> tile.getRSMode().index, this::cycleRs,
                () -> ControlPanel.signalAt(tile.getBlockPos())).info(() -> List.of(tr("redstone.info"))));
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        var energyBar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        energyBar.container().constrain(TOP, relative(root.get(TOP), 18)).constrain(LEFT, relative(root.get(LEFT), 5))
                .constrain(HEIGHT, literal(H - 18 - 5 - STATUS_H - 4)).constrain(WIDTH, literal(14));

        // the On switch: off stops it by hand and takes no power
        SidePanel.flatToggleRow(root, X, ON_Y, tile.on::get, this::toggleOn, tr("switch.row"), () -> List.of(tr("switch"),
                StatusBox.word(tr(tile.on.get() ? "on" : "off"), StatusState.on(tile.on.get())), tr("switch.info").withStyle(ChatFormatting.GRAY)));

        // the radius: 1 to the tier's limit
        SidePanel.label(root, X, RADIUS_Y + 3, tr("radius"));
        int max = tile.radiusMax();
        List<Supplier<Component>> radii = new ArrayList<>();
        for (int r = 1; r <= max; r++) {
            int rr = r;
            radii.add(() -> Component.literal(Integer.toString(rr)));
        }
        place(new SegmentStrip(root, radii, () -> tile.radiusNow() - 1, k -> send(ChronoTile.PKT_RADIUS, k + 1,
                tr("radius.set", k + 1, 2 * k + 3)), k -> radiusTip(k + 1)), root, X + PILL_X, RADIUS_Y, Math.min(W - 5 - X - PILL_X, 14 * max), 13);

        // what it speeds up
        SidePanel.label(root, X, MODE_Y + 3, tr("mode"));
        List<Supplier<Component>> modes = new ArrayList<>();
        for (String k : ChronoLogic.MODE_KEYS) modes.add(() -> tr("mode." + k));
        place(new SegmentStrip(root, modes, tile::modeNow, k -> send(ChronoTile.PKT_MODE, k,
                tr("mode.set", tr("mode." + ChronoLogic.MODE_KEYS[k]))), this::modeTip), root, X + PILL_X, MODE_Y, W - 5 - X - PILL_X, 13);

        StatRows stats = StatRows.create(root, this::statRows);
        stats.setTooltip(() -> List.of(tr("stats"), tr("stats.info").withStyle(ChatFormatting.GRAY)));
        place(stats, root, X, STATS_Y, W - 5 - X, StatRows.height(STATS_ROWS));

        GuiElement<?> status = SoftStatus.create(root, this::statusTop, this::powerLine);
        status.setTooltip(() -> List.of(statusTop(), powerLine(), tr("status.info").withStyle(ChatFormatting.GRAY)));
        place(status, root, 5, H - 5 - STATUS_H, W - 10, STATUS_H);

        // last: the Control panel, then the Settings and Info windows lie over everything. #560: one window at a time
        // (opening one closes the others), and opening or closing one leaves the status line to the real state.
        control.attach(c -> {
            if (control.isOpen()) {
                if (settings.isOpen()) settings.toggle();
                if (info.isOpen()) info.toggle();
            }
            showUnlessWindow(c);
        });
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 170, SidePanel.TITLE + 13 + SidePanel.ROW + 4, c -> {
            if (settings.isOpen()) control.close();
            showUnlessWindow(c);
        });
        SidePanel.flatHeading(sb, 0, 0, 160, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        info.stats(this::infoStats).guide("chrono_crystal").info(TOOLKIT, root, 220, 0, this::infoLines, () -> Palette.BG.text(), c -> {
            if (info.isOpen()) control.close();
            showUnlessWindow(c);
        });
    }

    /**
     * #560: a side window's "Control opened" / "Settings closed" is not shown: the status line keeps the real state
     * ("Speeding up 52 blocks at 16x"); the window itself shows that it opened. Every other message shows as usual.
     */
    private void showUnlessWindow(Component c) {
        if (!windowMessage(c)) show(c);
    }

    /** True for the shared side-window open / close messages ({@code ui.draconicascension.side.opened / closed}). */
    static boolean windowMessage(Component c) {
        return c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && (t.getKey().equals("ui.draconicascension.side.opened") || t.getKey().equals("ui.draconicascension.side.closed"));
    }

    /** Sets the redstone mode the way Brandon's Core's own switch does (synced to the server), and says it. */
    private void cycleRs(int step) {
        int next = RedstoneControl.STANDARD.step(tile.getRSMode().index, step);
        tile.setRSMode(IRSSwitchable.RSMode.values()[next]);
        show(RedstoneButton.said(RedstoneControl.STANDARD.mode(next)));
    }

    private void toggleOn() {
        boolean on = !tile.on.get();
        send(ChronoTile.PKT_ON, on ? 1 : 0, tr("switch").append(": ").append(StatusBox.word(tr(on ? "on" : "off"), StatusState.on(on))));
    }

    private void send(int id, int value, Component said) {
        tile.sendPacketToServer(out -> out.writeInt(value), id);
        seqAtClick = tile.statusSeq.get();
        show(said);
    }

    private List<Component> radiusTip(int r) {
        return List.of(tr("radius.tip", r, 2 * r + 1), tr("radius.info", tile.radiusMax()).withStyle(ChatFormatting.GRAY));
    }

    private List<Component> modeTip(int k) {
        return List.of(tr("mode." + ChronoLogic.MODE_KEYS[k]), tr("mode." + ChronoLogic.MODE_KEYS[k] + ".info").withStyle(ChatFormatting.GRAY));
    }

    private static void place(GuiElement<?> e, GuiElement<?> root, int x, int y, int w, int h) {
        e.constrain(LEFT, relative(root.get(LEFT), x)).constrain(TOP, relative(root.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
    }

    private static int rgb(int argb) {
        return ListColours.on(argb) & 0xFFFFFF;
    }

    private long perBlock() {
        return tile.creative() ? 0 : ChronoLogic.costPerBlock(tile.tuning().baseCost(), tile.multiplier());
    }

    private Component op(long v) {
        return v <= 0 && tile.creative() ? tr("free") : Component.literal(NumberFormat.opt(v));
    }

    /** Stats card: speed, area, machines, growing blocks, power a tick, per block. */
    List<StatRows.Row> statRows() {
        int r = tile.radiusNow(), side = 2 * r + 1;
        return List.of(
                StatRows.row(tr("stat.speed"), tr("stat.speed.value", tile.multiplier())),
                StatRows.row(tr("stat.area"), tr("stat.area.value", side, side, side)),
                StatRows.row(tr("stat.machines"), Component.literal(Integer.toString(tile.machines.get()))),
                StatRows.row(tr("stat.growth"), Component.literal(Integer.toString(tile.growing.get()))),
                StatRows.row(tr("stat.cost"), op(tile.costNow.get()), rgb(GOLD)),
                StatRows.row(tr("stat.per_block"), op(perBlock())));
    }

    /** Status line 2: the power stored, and what a tick costs. */
    Component powerLine() {
        if (tile.creative()) return tr("power.creative");
        return tr("power", NumberFormat.op(tile.opStorage.getOPStored()), NumberFormat.opt(tile.costNow.get()));
    }

    /** Status line 1: a click's message, then the server's reply; else the Control's word, then the state (#488). */
    Component statusTop() {
        long now = ScreenClock.millis();
        int seq = tile.statusSeq.get();
        if (seq != lastSeq) {
            if (lastSeq != -1) serverUntil = now + 8000;
            lastSeq = seq;
        }
        boolean answered = seqAtClick != -1 && seq != seqAtClick;
        if (tile.status.get() != null && now < serverUntil && (answered || flash == null || now >= flashUntil)) return tile.status.get();
        if (flash != null && now < flashUntil) return flash.get();
        MutableComponent idle = control == null ? null : control.idleLine();
        if (idle != null && tile.state() != ChronoLogic.DISABLED) return idle;
        return StatusBox.text(tile.statusLine());
    }

    /** Info window's text: what it does, the power rule, the limits. */
    List<Component> infoLines() {
        List<Component> l = new ArrayList<>();
        l.add(tr("info.what"));
        l.add(tr("info.power"));
        l.add(tr("info.stack"));
        l.add(tr("info.limits"));
        return l;
    }

    /** The Info window's numbers: owner, speed, radius limit, power per block. */
    List<StatRows.Row> infoStats() {
        return List.of(
                StatRows.row(tr("info.owner"), Component.literal(tile.ownerName.get().isEmpty() ? "-" : tile.ownerName.get())),
                StatRows.row(tr("info.speed"), tr("stat.speed.value", tile.multiplier())),
                StatRows.row(tr("info.radius"), Component.literal(Integer.toString(tile.radiusMax()))),
                StatRows.row(tr("info.per_block"), op(perBlock())));
    }

    public static class Screen extends DaContainerScreen<ChronoMenu> {
        public Screen(ChronoMenu menu, Inventory inv, Component title) {
            super(menu, inv, new ChronoScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}

package dev.restjack.draconicascension.quarry.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.gadget.client.GadgetView;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryMenu;
import dev.restjack.draconicascension.quarry.QuarryTile;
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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;
import static dev.restjack.draconicascension.quarry.QuarryMath.State;

/**
 * Quarry Controller screen (#511 part 1), flat look like the Laser Drill and Shield settings: the energy bar on the left;
 * Lane (direction pills, "stop after" chunks with "-" / "+" and a type box, depth to Y the same way, Turn); the Job card
 * (chunk, layer, blocks mined, cost a block, items held); Start (Resume) / Stop / Clear; a soft status box (the state,
 * or the reply to a button). The side column: Settings (the look) and Info (what it does, the tier's numbers, the
 * guide page). The lane can change only while no job is set (Clear first).
 */
public class QuarryScreen extends ContainerGuiProvider<QuarryMenu> {
    static final String P = "screen.draconicascension.quarry.";
    private static final GuiToolkit TK = new GuiToolkit("screen.draconicascension.quarry");
    private static final int W = 240, X = 26, PILL_X = 64, CW = W - 6 - X;
    private static final int LANE_Y = 16, JOB_Y = LANE_Y + 13 + 4 * SidePanel.ROW + 2, CARD_Y = JOB_Y + 13,
            BUTTONS_Y = CARD_Y + StatRows.height(5) + 4, STATUS_Y = BUTTONS_Y + 20, H = STATUS_Y + 30;
    private static final long REPLY_MS = 3000;

    private QuarryTile tile;
    private Component flash;
    private long flashUntil;
    private int seenSeq = -1;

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
        GuiElement<?> root = gui.getRoot();
        TK.createHeading(root, gui.getGuiTitle(), true);

        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        SideButtons side = SideButtons.of(TK, root, W, 16).flat(true);
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        var energyBar = TK.createEnergyBar(root, tile.energy);
        energyBar.container().constrain(TOP, relative(root.get(TOP), 18)).constrain(LEFT, relative(root.get(LEFT), 6))
                .constrain(BOTTOM, relative(root.get(TOP), STATUS_Y - 4)).constrain(WIDTH, literal(14));

        // Lane
        SidePanel.flatHeading(root, X, LANE_Y, CW, tr("lane"));
        int y = LANE_Y + 13;
        label(root, X, y + 4, tr("dir"), this::dirTip);
        List<Supplier<Component>> dirs = new ArrayList<>();
        for (String d : QuarryMath.DIR_NAMES) dirs.add(() -> tr("dir." + d + ".short"));
        place(new SegmentStrip(root, dirs, () -> tile.dir.get(), this::pickDir, k -> dirTip()).usable(k -> editable()),
                root, X + PILL_X, y + 2, 96, 13);
        y += SidePanel.ROW;
        numberRow(root, y, tr("length"), this::lengthSpec, () -> tile.length.get(), this::lengthTyped, this::lengthStep,
                () -> tr("length.of", maxLength()), this::lengthTip);
        y += SidePanel.ROW;
        numberRow(root, y, tr("floor"), this::floorSpec, this::floorShown, this::floorTyped, this::floorStep,
                () -> tile.floor.get() == QuarryMath.FLOOR_BEDROCK ? tr("floor.bedrock") : tr("floor.y"), this::floorTip);
        y += SidePanel.ROW;
        SidePanel.flatToggleRow(root, X, y, () -> tile.turn.get(), this::toggleTurn, tr("turn"), this::turnTip);

        // Job
        SidePanel.flatHeading(root, X, JOB_Y, CW, tr("job"));
        place(StatRows.create(root, this::jobRows).setTooltip(this::jobTip), root, X, CARD_Y, CW, StatRows.height(5));
        int bw = (CW - 8) / 3;
        place(FlatButton.create(root, () -> tr(tile.jobOn.get() && !tile.running.get() ? "resume" : "start"))
                .setTooltip(this::startTip).setDisabled(() -> tile.running.get()).onPress(tile::requestStart), root, X, BUTTONS_Y, bw, 16);
        place(FlatButton.create(root, () -> tr("stop")).setTooltip(() -> List.of(tr("stop"), tr("stop.info").withStyle(ChatFormatting.GRAY)))
                .setDisabled(() -> !tile.running.get()).onPress(tile::requestStop), root, X + bw + 4, BUTTONS_Y, bw, 16);
        place(FlatButton.create(root, () -> tr("clear")).setTooltip(() -> List.of(tr("clear"), tr("clear.info").withStyle(ChatFormatting.GRAY)))
                .setDisabled(() -> tile.running.get() || !tile.jobOn.get() && !tile.finished.get()).onPress(tile::requestClear),
                root, X + 2 * (bw + 4), BUTTONS_Y, CW - 2 * (bw + 4), 16);
        place(SoftStatus.create(root, this::statusRow, this::secondLine).setTooltip(this::statusTip), root, 6, STATUS_Y, W - 12, 24);

        // last: the windows lie over everything
        int setW = 170;
        GuiElement<?> sb = settings.attach(TK, root, setW, SidePanel.TITLE + 13 + SidePanel.ROW + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, setW - 10, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        info.stats(this::infoStats).guide("crystal_quarry")
                .info(TK, root, 200, 0, this::infoLines, Palette.BG::text, this::show);
    }

    // ------------------------------------------------------------------ the lane settings

    private QuarryMath.Tuning tuning() {
        return tile.tuning();
    }

    private boolean editable() {
        return !tile.jobOn.get();
    }

    private int maxLength() {
        return Math.max(1, QuarryMath.maxLength(tuning(), tile.tier(), tile.turn.get()));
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

    private void send(int dir, int length, boolean turn, int floor) {
        tile.requestSettings(dir, length, turn, floor);
    }

    private void pickDir(int k) {
        if (locked() || k == tile.dir.get()) return;
        send(k, tile.length.get(), tile.turn.get(), tile.floor.get());
        show(tr("msg.dir", tr("dir." + QuarryMath.DIR_NAMES[k])));
    }

    private void toggleTurn() {
        if (locked()) return;
        boolean t = !tile.turn.get();
        int max = Math.max(1, QuarryMath.maxLength(tuning(), tile.tier(), t));
        send(tile.dir.get(), Math.min(tile.length.get(), max), t, tile.floor.get());
        show(tr(t ? "msg.turn.on" : "msg.turn.off"));
    }

    private NumberInput lengthSpec() {
        return NumberInput.items(1, maxLength());
    }

    private void lengthStep(int dir) {
        if (locked()) return;
        int before = tile.length.get(), after = lengthSpec().next(before, dir, NumberBox.shift(), NumberBox.ctrl());
        setLength(before, after);
    }

    private void lengthTyped(NumberInput.Typed t) {
        if (locked()) return;
        Component m = NumberBox.message(t, Long::toString);
        if (!t.ok()) {
            show(m);
            return;
        }
        setLength(tile.length.get(), (int) t.value());
        if (m != null) show(m);
    }

    private void setLength(int before, int after) {
        if (after == before) {
            show(after >= maxLength() ? tr("msg.length_max", maxLength()) : tr("msg.length_min"));
            return;
        }
        send(tile.dir.get(), after, tile.turn.get(), tile.floor.get());
        show(tr("msg.length", after, laneChunks(after)));
    }

    private int laneChunks(int length) {
        return new QuarryMath.Lane(tile.dir.get(), QuarryMath.width(tuning(), tile.tier()), length, tile.turn.get()).total();
    }

    private NumberInput floorSpec() {
        return NumberInput.numbers(minY(), maxY());
    }

    private long floorShown() {
        return tile.floor.get() == QuarryMath.FLOOR_BEDROCK ? minY() : tile.floor.get();
    }

    private void floorStep(int dir) {
        if (locked()) return;
        long before = floorShown(), after = floorSpec().next(before, dir, NumberBox.shift(), NumberBox.ctrl());
        setFloor(before, after);
    }

    private void floorTyped(NumberInput.Typed t) {
        if (locked()) return;
        Component m = NumberBox.message(t, Long::toString);
        if (!t.ok()) {
            show(m);
            return;
        }
        setFloor(floorShown(), t.value());
        if (m != null) show(m);
    }

    private void setFloor(long before, long after) {
        if (after == before) return;
        int f = after <= minY() ? QuarryMath.FLOOR_BEDROCK : (int) after;
        send(tile.dir.get(), tile.length.get(), tile.turn.get(), f);
        show(f == QuarryMath.FLOOR_BEDROCK ? tr("msg.floor.bedrock") : tr("msg.floor", f));
    }

    // ------------------------------------------------------------------ words

    private List<Component> lockedLine(List<Component> l) {
        if (!editable()) l.add(tr("msg.job_set").withStyle(GadgetView.good(false)));
        return l;
    }

    private List<Component> dirTip() {
        return lockedLine(new ArrayList<>(List.of(tr("dir"), tr("dir." + QuarryMath.DIR_NAMES[tile.dir.get()]).withStyle(GadgetView.value()),
                tr("dir.info").withStyle(ChatFormatting.GRAY))));
    }

    private List<Component> lengthTip() {
        List<Component> l = new ArrayList<>(List.of(tr("length"), tr("length.now", tile.length.get(), laneChunks(tile.length.get())).withStyle(GadgetView.value()),
                tr("length.info", QuarryMath.width(tuning(), tile.tier()), tuning().maxChunks()).withStyle(ChatFormatting.GRAY)));
        l.addAll(ScreenKit.hints(lengthSpec().hints(0)));
        return lockedLine(l);
    }

    private List<Component> floorTip() {
        List<Component> l = new ArrayList<>(List.of(tr("floor"), (tile.floor.get() == QuarryMath.FLOOR_BEDROCK ? tr("floor.bedrock")
                : tr("floor.now", tile.floor.get())).withStyle(GadgetView.value()), tr("floor.info").withStyle(ChatFormatting.GRAY)));
        l.addAll(ScreenKit.hints(floorSpec().hints(0)));
        return lockedLine(l);
    }

    private List<Component> turnTip() {
        return lockedLine(new ArrayList<>(List.of(tr("turn"), Component.translatable(tile.turn.get() ? "screen.draconicascension.gadget.on"
                : "screen.draconicascension.gadget.off").withStyle(GadgetView.good(tile.turn.get())), tr("turn.info").withStyle(ChatFormatting.GRAY))));
    }

    private List<StatRows.Row> jobRows() {
        Component none = Component.literal("-");
        boolean job = tile.jobOn.get();
        return List.of(
                StatRows.row(tr("row.chunk"), job ? tr("row.chunk.of", Math.min(tile.index.get() + 1, tile.total.get()), tile.total.get()) : none),
                StatRows.row(tr("row.layer"), job && tile.layer.get() != 0 ? tr("row.layer.y", tile.layer.get()) : none),
                StatRows.row(tr("row.mined"), Component.literal(NumberFormat.full(tile.mined.get()))),
                StatRows.row(tr("row.cost"), QuarryMath.creative(tile.tier()) ? tr("free") : job ? Component.literal(NumberFormat.op(tile.costNow.get())) : none),
                StatRows.row(tr("row.held"), Component.literal(NumberFormat.full(tile.held.get()))));
    }

    private List<Component> jobTip() {
        return List.of(tr("job"), tr("job.info").withStyle(ChatFormatting.GRAY),
                tr("job.fee", NumberFormat.decimal(tuning().feePercent()[tile.tier()])).withStyle(ChatFormatting.GOLD));
    }

    private List<Component> startTip() {
        List<Component> l = new ArrayList<>(List.of(tr("start"), tr("start.info").withStyle(ChatFormatting.GRAY)));
        if (!tile.jobOn.get()) l.add(tr("start.lane", laneChunks(tile.length.get()), tuning().maxChunks()).withStyle(ChatFormatting.GOLD));
        return l;
    }

    private List<Component> infoLines() {
        return List.of(Component.translatable("tooltip.draconicascension.quarry.controller"), tr("info.build"), tr("info.lane"),
                tr("info.output"), tr("info.power"), tr("info.waits"), tr("info.loading"));
    }

    private List<StatRows.Row> infoStats() {
        QuarryMath.Tuning u = tuning();
        int t = tile.tier();
        return List.of(
                StatRows.row(tr("info.tier"), Component.translatable("tooltip.draconicascension.quarry.tier." + QuarryMath.TIER_NAMES[t])),
                StatRows.row(tr("info.speed"), tr("info.speed.value", NumberFormat.decimal(QuarryMath.speed(u, t)))),
                StatRows.row(tr("info.width"), tr("info.chunks", QuarryMath.width(u, t))),
                StatRows.row(tr("info.heads"), Component.literal(Integer.toString(QuarryMath.HEADS[t]))),
                StatRows.row(tr("info.cost"), QuarryMath.creative(t) ? tr("free") : Component.literal(NumberFormat.op(QuarryMath.cost(u, t, 0)))),
                StatRows.row(tr("info.fee"), tr("info.fee.value", NumberFormat.decimal(u.feePercent()[t]))),
                StatRows.row(tr("info.store"), Component.literal(NumberFormat.op(QuarryMath.buffer(u, t)))),
                StatRows.row(tr("info.cap"), tr("info.chunks", u.maxChunks())),
                StatRows.row(tr("info.loading"), tr(u.chunkLoading() ? (u.onlyOwnerOnline() ? "info.loading.online" : "on") : "off")));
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

    /** The second line: where it mines now, or the lane the settings make. */
    private Component secondLine() {
        if (tile.jobOn.get())
            return tr("second.job", tile.chunkX.get(), tile.chunkZ.get(), NumberFormat.full(tile.energy.getOPStored()));
        return tr("second.lane", laneChunks(tile.length.get()), tr("dir." + QuarryMath.DIR_NAMES[tile.dir.get()]),
                tile.floor.get() == QuarryMath.FLOOR_BEDROCK ? tr("floor.bedrock") : tr("floor.now", tile.floor.get()));
    }

    private List<Component> statusTip() {
        return List.of(stateLine(), tr("state." + tile.stateNow().key() + ".info").withStyle(ChatFormatting.GRAY),
                tr("hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    // ------------------------------------------------------------------ layout helpers

    private interface Step {
        void step(int dir);
    }

    private void numberRow(GuiElement<?> root, int y, Component name, Supplier<NumberInput> spec, java.util.function.LongSupplier current,
                           java.util.function.Consumer<NumberInput.Typed> typed, Step step, Supplier<Component> after,
                           Supplier<List<Component>> tip) {
        label(root, X, y + 4, name, tip);
        place(FlatButton.create(root, () -> UiFont.pixel("-")).setTooltip(tip).setDisabled(() -> !editable()).onPress(() -> step.step(-1)),
                root, X + PILL_X, y + 3, 13, 12);
        var tf = NumberBox.create(TK, root, spec, current, Long::toString, typed);
        FlatButton.flatten(tf);
        place(tf.container(), root, X + PILL_X + 15, y + 3, 30, 12);
        tf.container().setTooltip(tip);
        place(FlatButton.create(root, () -> UiFont.pixel("+")).setTooltip(tip).setDisabled(() -> !editable()).onPress(() -> step.step(1)),
                root, X + PILL_X + 47, y + 3, 13, 12);
        place(new GuiText(root, after).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true).setTooltip(tip),
                root, X + PILL_X + 64, y + 5, CW - PILL_X - 64, 9);
    }

    private static void label(GuiElement<?> root, double x, double y, Component text, Supplier<List<Component>> tip) {
        place(new GuiText(root, () -> text).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true).setTooltip(tip),
                root, x, y, PILL_X - 4, 9);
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
    }
}

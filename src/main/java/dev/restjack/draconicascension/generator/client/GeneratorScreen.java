package dev.restjack.draconicascension.generator.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.FlatSlots;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatRows;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.ControlPanel;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.SidesPicker;
import dev.restjack.draconicascension.ui.SidesPopup;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiFluidTank;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import dev.restjack.draconicascension.generator.CompactGeneratorTile;
import dev.restjack.draconicascension.generator.GeneratorMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;
import static dev.restjack.draconicascension.generator.GeneratorLogic.*;

/**
 * Compact Generator screen, 236 x 210 (style rule: fits 320 x 240, a tooltip on every control, a status message on
 * every click): energy bar on the left; the 4 fuel slots on every tier, and the tank beside them on Draconic and
 * Chaotic (#117); a stats card; the five modes as one pill (#212); the side column (#86: Sides, the shared sides
 * picker in a window, #87; Redstone; Settings; Info); a soft status box (the state, or a click's message); the player
 * inventory. The charge slot is gone (#117).
 * <p>
 * #212 (#196): the flat look (style guide 1b): flat side column, windows, slots, the mode pill ({@link SegmentStrip}),
 * the stats card ({@link StatRows}) and the soft status box ({@link SoftStatus}). The comparator line moved to Info.
 */
public class GeneratorScreen extends ContainerGuiProvider<GeneratorMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.compact_generator");
    private static final int W = 236, H = 210;
    /** The stats card's left edge (right of the tank) and the row of the mode pill and the status box. */
    private static final int STATS_X = 94, MODE_Y = 80, STATUS_Y = 98;

    private CompactGeneratorTile tile;
    /** #488: the Control panel; the status line asks it first, so the status, the panel and the tab agree. */
    private ControlPanel control;
    private Supplier<Component> flash;
    private long flashUntil;

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return FlatWindow.root(gui); // #241: the flat window (style guide 1b)
    }

    private void show(Component c) {
        show(() -> c);
    }


    /** Sets the mode the way Brandon's Core's own switch did (synced to the server), and says it. */
    private void cycleRs(int step) {
        int next = RedstoneControl.STANDARD.step(tile.getRSMode().index, step);
        tile.setRSMode(IRSSwitchable.RSMode.values()[next]);
        show(RedstoneButton.said(RedstoneControl.STANDARD.mode(next)));
    }

    private void show(Supplier<Component> c) {
        flash = c;
        flashUntil = ScreenClock.millis() + dev.restjack.draconicascension.ui.StatusBox.FLASH_MS; // #161: the shared timer
    }

    private static String key(String k) {
        return "screen.draconicascension.compact_generator." + k;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<GeneratorMenu> screenAccess) {
        gui.initStandardGui(W, H);
        GeneratorMenu menu = screenAccess.getMenu();
        tile = menu.tile;
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);
        int t = tile.tier();

        // #86 / #100: title only in the header; Sides, Redstone, Settings and Info in the side column
        // #212: the flat look (style guide 1b): side column, windows, slots, mode pill, stats card, status box
        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        SidesPopup sidesWin = SidesPopup.create().flat(true);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        side.toggle(() -> FieldCrystalClient.TEX.get(SidesPopup.ICON), sidesWin::isOpen, () -> sidesWin.tip(sides(), faceCodes()), sidesWin::toggle);
        // #482: the shared Control tab (left click: the Control panel; right click: next mode)
        control = side.control(ControlPanel.create(RedstoneControl.STANDARD, () -> tile.getRSMode().index, this::cycleRs,
                () -> ControlPanel.signalAt(tile.getBlockPos())).info(() -> List.of(TOOLKIT.translate("redstone.info"))));
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        // Player inventory (flat slots drawn under every slot of the screen) and the status box above it.
        FlatSlots flatSlots = FlatSlots.under(root);
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(flatSlots::add);
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_CENTER, 0, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        // #212: the soft status box, one row: the state (why it is idle) or a click's message; the hint in its tooltip
        place(SoftStatus.create(root, this::statusRow, null).setTooltip(this::statusTip), root, 5, STATUS_Y, W - 10, 14);

        // Energy bar down the left (the charge slot under it went away in #117).
        var energyBar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        energyBar.container()
                .constrain(TOP, relative(root.get(TOP), 18))
                .constrain(LEFT, relative(root.get(LEFT), 6))
                .constrain(BOTTOM, relative(root.get(TOP), 94))
                .constrain(WIDTH, literal(14));

        // Fuel: 4 item slots on every tier; the tank beside them on the fluid tiers (#117).
        // #212: a "Fuel" label under the slots in place of the ghost icons (they were hard to make out)
        GuiSlots fuel = flatSlots.add(new GuiSlots(root, screenAccess, menu.fuel, 2))
                .setTooltip(() -> List.of(TOOLKIT.translate("fuel"), TOOLKIT.translate(burnsFluid(t) ? "fuel.info.fluid" : "fuel.info")
                        .withStyle(ChatFormatting.GRAY)));
        Constraints.placeInside(fuel, root, Constraints.LayoutPos.TOP_LEFT, 28, 18);
        place(new GuiText(root, () -> TOOLKIT.translate("fuel.label")).setTextColour(com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette.BG::text)
                .setShadow(false).setAlignment(Align.CENTER).setTrim(true), root, 28, 58, 36, 9);
        if (burnsFluid(t)) {
            GuiFluidTank.FluidTank tank = GuiFluidTank.simpleTank(root);
            tank.tank().setCapacity(() -> (long) Math.max(1, tile.tuning().tankMb()[t])).setFluidStack(tile::clientTank);
            tank.container().constrain(LEFT, relative(root.get(LEFT), 70)).constrain(TOP, relative(root.get(TOP), 18))
                    .constrain(WIDTH, literal(18)).constrain(HEIGHT, literal(58));
        }

        // Modes: one pill, the picked one filled (#212: was five toggles, each unpicked one with the red "off" corner).
        List<Supplier<Component>> words = new ArrayList<>();
        for (String k : MODE_KEYS) words.add(() -> TOOLKIT.translate("mode." + k + ".short"));
        place(new SegmentStrip(root, words, tile::modeIndex, this::pickMode, this::modeTip), root, 28, MODE_Y, W - 33, 14);

        // Stats (#212: a flat card, names left and values right; the state moved to the status box).
        place(StatRows.create(root, this::statRows).setTooltip(() -> List.of(TOOLKIT.translate("stats"),
                TOOLKIT.translate("stats.info").withStyle(ChatFormatting.GRAY))), root, STATS_X, 18, W - 5 - STATS_X, StatRows.height(5));

        // last: the windows lie over everything. Out sides (#117): the shared sides picker (#87).
        control.attach(this::show); // #482: over the page, under the other windows
        sidesWin.attach(TOOLKIT, root, sides(), this::show);
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 150, SidePanel.TITLE + 13 + SidePanel.ROW + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        // #204: the Info window grows to its text in both fonts
        // #256: what it does, its numbers (a stats card) and the Guide button
        info.stats(this::infoStats).guide("compact_generator")
                .info(TOOLKIT, root, 200, 0, this::infoLines, com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette.BG::text, this::show);
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> root, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(root.get(LEFT), x)).constrain(TOP, relative(root.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    /** The Info window's text (#256): what it does, then what the comparator reads. */
    private List<Component> infoLines() {
        return List.of(Component.translatable("tooltip.draconicascension.compact_generator.what"), TOOLKIT.translate("info.comparator.info"));
    }

    /** The Info window's numbers (#256: a stats card): what it makes and burns, and the comparator (#212: moved here from the main page). */
    private List<StatRows.Row> infoStats() {
        int t = tile.tier();
        return List.of(
                StatRows.row(TOOLKIT.translate("info.normal"), Component.literal(NumberFormat.opt(modeOutput(tile.tuning(), t, NORMAL)))),
                StatRows.row(TOOLKIT.translate("info.fuel"), TOOLKIT.translate("per_fuel.value", NumberFormat.decimal(tile.tuning().opPerBurnTick()[t]))), // #254: the card's unit
                StatRows.row(TOOLKIT.translate("info.kind"), TOOLKIT.translate(burnsFluid(t) ? "info.kind.fluid" : "info.kind.solid")),
                StatRows.row(TOOLKIT.translate("info.comparator"), Component.literal(Integer.toString(tile.comparator()))));
    }

    // ------------------------------------------------------------------ sides

    /** Out sides as saved ints for the shared picker: 1 = Out (pushes OP into the block there), 0 = Off. */
    private int[] faceCodes() {
        int[] c = new int[6];
        for (int f = 0; f < 6; f++) c[f] = faceOn(tile.faces.get(), f) ? 1 : 0;
        return c;
    }

    private SidesPicker sidesPicker;

    /** Out or Off by world side, one bit each (SideControl.OUT_ONLY, like the Solar Crystal); the server flips a side. */
    private SidesPicker sides() {
        if (sidesPicker != null) return sidesPicker;
        sidesPicker = SidesPicker.world(SideControl.OUT_ONLY, new SidesPicker.Host() {
            @Override
            public int code(int side) {
                return faceOn(tile.faces.get(), side) ? 1 : 0;
            }

            @Override
            public boolean change(int side, int code, boolean back) {
                if ((code == 1) != faceOn(tile.faces.get(), side))
                    tile.sendPacketToServer(out -> out.writeByte(side), CompactGeneratorTile.PKT_FACE);
                return true;
            }

            @Override
            public void say(Component message) {
                show(message);
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return TOOLKIT.translate("side." + SideControl.OUT_ONLY.code(mode));
            }

            @Override
            public Component detail(int side) {
                var l = tile.getLevel();
                if (l == null) return null;
                var state = l.getBlockState(tile.getBlockPos().relative(net.minecraft.core.Direction.from3DDataValue(side)));
                return state.isAir() ? null : TOOLKIT.translate("next_to", state.getBlock().getName());
            }

            @Override
            public List<Component> notes() {
                return List.of(TOOLKIT.translate("sides.info"));
            }
        }).look(SidesPicker.Look.theme(0xFFB0602F)).at(tile::getBlockPos, dev.restjack.draconicascension.ui.SidesNet.Flow.ENERGY); // 3D view (#182)
        return sidesPicker;
    }

    /** A click on the mode pill: the server sets the mode; the status box says it. */
    private void pickMode(int m) {
        tile.sendPacketToServer(out -> out.writeByte(m), CompactGeneratorTile.PKT_MODE);
        show(TOOLKIT.translate("mode").append(": ").append(TOOLKIT.translate("mode." + MODE_KEYS[m])));
    }

    /** A mode's tooltip: its full name, output, fuel value, and picked or not. */
    private List<Component> modeTip(int m) {
        boolean picked = tile.modeIndex() == m;
        return List.of(TOOLKIT.translate("mode." + MODE_KEYS[m]),
                TOOLKIT.translate("mode.output", NumberFormat.shortNum(modeOutput(tile.tuning(), tile.tier(), m))).withStyle(ChatFormatting.GOLD),
                TOOLKIT.translate("mode.fuel", NumberFormat.decimal(opPerBurnTick(tile.tuning(), tile.tier(), m))).withStyle(ChatFormatting.AQUA),
                TOOLKIT.translate(picked ? "mode.picked" : "mode.pick").withStyle(picked ? ChatFormatting.GREEN : ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ status and stats

    /** The state's lang key ending ({@link dev.restjack.draconicascension.generator.GeneratorLogic#stateKey}, #212). */
    private String stateKey() {
        // #488: the Control's own word (the same mode and signal as the tab and the panel), not the tile's synced flag
        return dev.restjack.draconicascension.generator.GeneratorLogic.stateKey(control == null || !control.stops(), tile.rate.get(),
                tile.opStorage.getOPStored(), tile.opStorage.getMaxOPStored(), tile.fuelOnHand(), tile.creative());
    }

    /** Running, idle or off: the state ({@link StatusState}, #101). */
    private StatusState state() {
        String k = stateKey();
        return k.equals("running") ? StatusState.WORKING : k.equals("off") ? StatusState.STOPPED : StatusState.WAITING;
    }

    /** The state line: the state's icon and words in its colour ("Running: 65.5k OP/t", "Idle (buffer full)"). */
    private MutableComponent stateLine() {
        String k = stateKey();
        if (k.equals("off")) { // #482: "Off (Always off)" or "Waiting for redstone (needs a signal)"
            MutableComponent idle = control == null ? null : control.idleLine();
            // #497: no panel yet: the same words from the saved mode, never a line of its own
            return idle != null ? idle : StatusBox.text(dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.stopLine(tile.getRSMode().index));
        }
        Component words = k.equals("running") ? TOOLKIT.translate("state.running.rate", NumberFormat.opt(tile.rate.get())) : TOOLKIT.translate("state." + k);
        return StatusBox.paint(words, state());
    }

    /** #212: the status row: a click's message for 2 s, else the state line. */
    private Component statusRow() {
        if (flash != null && ScreenClock.millis() < flashUntil) return flash.get();
        return stateLine();
    }

    private List<Component> statusTip() {
        return List.of(stateLine(), TOOLKIT.translate("hint").withStyle(ChatFormatting.GRAY));
    }

    /** The stats card: what it makes of the mode's most, the fuel value, fuel left, the buffer, and the tank. */
    private List<StatRows.Row> statRows() {
        int t = tile.tier(), m = tile.modeIndex();
        Tuning u = tile.tuning();
        long made = tile.rate.get();
        List<StatRows.Row> rows = new ArrayList<>();
        rows.add(StatRows.row(TOOLKIT.translate("row.making"),
                TOOLKIT.translate("making", NumberFormat.shortNum(made), NumberFormat.shortNum(modeOutput(u, t, m))), ListColours.value()));
        rows.add(StatRows.row(TOOLKIT.translate("row.fuel"), TOOLKIT.translate("per_fuel.value", NumberFormat.decimal(opPerBurnTick(u, t, m)))));
        long secs = secondsLeft(u, t, m, tile.fuelOnHand());
        // #181: the Creative generator needs no fuel. #212: running on the last bit of fuel reads "under 1 s", not "0 s"
        Component left = tile.creative() ? Component.literal("∞") : secs <= 0 && made > 0 ? TOOLKIT.translate("fuel_left.soon")
                : Component.literal(NumberFormat.duration(secs));
        rows.add(StatRows.row(TOOLKIT.translate("row.left"), left));
        long stored = tile.opStorage.getOPStored(), cap = Math.max(1, tile.opStorage.getMaxOPStored());
        rows.add(StatRows.row(TOOLKIT.translate("row.buffer"), Component.literal(NumberFormat.shortNum(stored) + " / " + NumberFormat.op(cap))));
        if (burnsFluid(t)) {
            var fs = tile.clientTank();
            rows.add(StatRows.row(TOOLKIT.translate("row.tank"), fs.isEmpty() ? TOOLKIT.translate("tank.none")
                    : Component.literal(fs.getHoverName().getString() + " " + NumberFormat.shortNum(fs.getAmount()) + " mB")));
        }
        return rows;
    }

    public static class Screen extends DaContainerScreen<GeneratorMenu> {
        public Screen(GeneratorMenu menu, Inventory inv, Component title) {
            super(menu, inv, new GeneratorScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}

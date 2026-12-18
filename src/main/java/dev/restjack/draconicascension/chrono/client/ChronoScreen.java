package dev.restjack.draconicascension.chrono.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.chrono.ChronoLogic;
import dev.restjack.draconicascension.chrono.ChronoMenu;
import dev.restjack.draconicascension.chrono.ChronoTile;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.ui.BoxArea;
import dev.restjack.draconicascension.ui.BoxPicker;
import dev.restjack.draconicascension.ui.ControlPanel;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.LocateButton;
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
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiFont;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Chrono Crystal screen (#512), flat look (style guide 1b), no slots. #559: laid out like the Field Crystal, 298 x 236:
 * the energy bar on the left; the cube's Rad / Off rows per axis (the shared {@link BoxArea}); the stats box top right
 * (top speed, the cube, machines and growing blocks sped up, power a tick); the On switch and what it speeds up
 * (Machines / Growth / Both); the list mode (All / Allow / Deny); the soft status box (the state, then the power stored);
 * and the list: each machine in the cube and one row for each kind of growing block, with a tick box, a Locate eye
 * (machines), the row's own speed (Off / 2x / 4x ... up to the top speed) and its power a tick. Side column: Control
 * (redstone), the Show range eye (the cube in the world), Settings (look, Show range) and Info. #560: one side window at
 * a time, and opening one leaves the status line to the real state.
 */
public class ChronoScreen extends ContainerGuiProvider<ChronoMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.chrono_crystal");
    private static final String P = "screen.draconicascension.chrono_crystal.";
    static final int W = 298, H = 236, ROW = 19, X = 24;
    static final int SWITCH_Y = 56, LIST_MODE_Y = 73, STATUS_Y = 90, STATUS_H = 24, HEAD_Y = 118, LIST_TOP = 128, LIST_ROWS = 5;
    /**
     * Row columns from the right edge (#587): the block's own draw, normal -> now (BLK_W, right-aligned), what the crystal
     * pays for the row (CHR_W, right-aligned), and the speed cell (SPD_X from the right, SPD_W wide).
     */
    static final int NAME_X = 25, SPD_W = 40, BLK_W = 64, CHR_W = 32, SPD_X = 3 + BLK_W + 4 + CHR_W + 4 + SPD_W;
    private static final int GOLD = 0xFFFFAA00, MARK = 0xFFFFD77A, VALUE = 0xFF7FE8DE, LOCATE_ON = 0xFF6A2FA8;

    private ChronoTile tile;
    private ControlPanel control;
    private Supplier<Component> flash;
    private long flashUntil;
    private int seqAtClick = -1, lastSeq = -1;
    private long serverUntil;
    /** The box rows' local copy until the server's answer (a click changes it at once). */
    private int[] pendingRad, pendingOff;
    private long pendingUntil;
    /** The list rows from the server's last look, by row key; a click changes the local copy until the next one. */
    private CompoundTag rowsSeen;
    private final Map<String, CompoundTag> rowMap = new HashMap<>();
    private GuiList<String> list;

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
        // #559: the eye shows the cube in the world (lit purple while it shows)
        side.toggle(() -> FieldCrystalClient.TEX.get(LocateButton.ICON), tile.showRange::get, this::showRangeTip, this::toggleShowRange,
                LocateButton.LIT_BG);
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        var energyBar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        place(energyBar.container(), root, 5, 16, 14, 84);

        // #559: the cube, per axis (Rad / Off), like the Field Crystal
        BoxArea.build(TOOLKIT, root, X, 16, new AreaHost(), () -> tr("area.note"), true);

        // the stats box (top right): top speed, the cube, what it speeds up, power a tick
        GuiElement<?> statBox = FlatButton.box(root).setTooltip(this::statsTip);
        place(statBox, root, W - 73, 16, 68, 6 * 11 + 4);
        List<Supplier<Component>> lines = List.of(
                () -> tr("stat.line.speed", tile.multiplier()),
                () -> tr("stat.area.value", size(0), size(1), size(2)),
                () -> tr("stat.line.machines", tile.machines.get()),
                () -> tr("stat.line.growth", tile.growing.get()),
                () -> tr("stat.line.chrono", tile.creative() ? tr("free") : Component.literal(NumberFormat.shortNum(tile.costNow.get())))
                        .withStyle(s -> s.withColor(rgb(GOLD))),
                () -> tr("stat.line.blocks", NumberFormat.shortNum(blocksExtra())).withStyle(s -> s.withColor(rgb(VALUE)))); // #587
        for (int i = 0; i < lines.size(); i++)
            place(new GuiText(statBox, lines.get(i)).setTextColour(ListColours::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                    statBox, 4, 3 + i * 11, 61, 9);

        // the On switch: off stops it by hand and takes no power; then what it speeds up
        SidePanel.flatToggleRow(root, X, SWITCH_Y - 3, tile.on::get, this::toggleOn, tr("switch.row"), () -> List.of(tr("switch"),
                StatusBox.word(tr(tile.on.get() ? "on" : "off"), StatusState.on(tile.on.get())), tr("switch.info").withStyle(ChatFormatting.GRAY)));
        List<Supplier<Component>> modes = new ArrayList<>();
        for (String k : ChronoLogic.MODE_KEYS) modes.add(() -> tr("mode." + k));
        int modeW = SegmentStrip.width(UiFont.current(), modes) + 6;
        place(new SegmentStrip(root, modes, tile::modeNow, k -> send(ChronoTile.PKT_MODE, k,
                tr("mode.set", tr("mode." + ChronoLogic.MODE_KEYS[k]))), this::modeTip), root, X + 72, SWITCH_Y, modeW, 13);

        // #559: the list mode, as the Field Crystal's
        List<Supplier<Component>> listWords = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            int m = i;
            listWords.add(() -> tr("list." + m));
        }
        int listW = SegmentStrip.width(UiFont.current(), listWords) + 6;
        SidePanel.label(root, X, LIST_MODE_Y + 3, tr("list"));
        place(new SegmentStrip(root, listWords, tile::listModeNow, k -> send(ChronoTile.PKT_LIST, k, tr("list.set", tr("list." + k))),
                this::listTip), root, X + 72, LIST_MODE_Y, listW, 13);

        GuiElement<?> status = SoftStatus.create(root, this::statusTop, this::powerLine);
        status.setTooltip(() -> List.of(statusTop(), powerLine(), tr("status.info").withStyle(ChatFormatting.GRAY)));
        place(status, root, X, STATUS_Y, W - 5 - X, STATUS_H);

        // #559: the list: column heads, the flat frame (a whole number of rows), the scroll bar
        GuiElement<?> frame = FlatButton.box(root);
        place(frame, root, 5, LIST_TOP, W - 21, LIST_ROWS * ROW + 2);
        int rowLeft = 6, rowRight = W - 17;
        place(new GuiText(root, this::head).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                .setTooltip(this::headTip), root, rowLeft + NAME_X, HEAD_Y, rowRight - SPD_X - 4 - (rowLeft + NAME_X), 9);
        place(new GuiText(root, tr("head.speed")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .setTooltip(() -> List.of(tr("tip.speed"), tr("tip.speed.info").withStyle(ChatFormatting.GRAY))), root, rowRight - SPD_X, HEAD_Y, SPD_W, 9);
        place(new GuiText(root, tr("head.chrono")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.RIGHT)
                .setTooltip(() -> List.of(tr("tip.power"))), root, rowRight - 3 - BLK_W - 4 - CHR_W, HEAD_Y, CHR_W, 9);
        place(new GuiText(root, tr("head.draw")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.RIGHT) // #587
                .setTooltip(() -> List.of(tr("tip.draw.head"), tr("tip.draw.info").withStyle(ChatFormatting.GRAY))), root, rowRight - 3 - BLK_W, HEAD_Y, BLK_W, 9);
        list = new GuiList<String>(frame).setDisplayBuilder((parent, key) -> new Row(parent, key)).setItemSpacing(0);
        Constraints.bind(list, frame, 1);
        new GuiText(frame, tr("empty")).setTextColour(ListColours::dim).setShadow(false).setEnabled(rowMap::isEmpty)
                .constrain(LEFT, match(frame.get(LEFT))).constrain(RIGHT, match(frame.get(RIGHT)))
                .constrain(TOP, relative(frame.get(TOP), 6)).constrain(HEIGHT, literal(9));
        var scroll = FlatButton.scrollBar(root, Axis.Y);
        scroll.container().constrain(TOP, match(frame.get(TOP))).constrain(BOTTOM, match(frame.get(BOTTOM)))
                .constrain(LEFT, relative(frame.get(RIGHT), 1)).constrain(WIDTH, literal(6));
        scroll.slider().setSliderState(list.scrollState()).setScrollableElement(list);

        // last: the Control panel, then the Settings and Info windows lie over everything. #560: one window at a time
        // (opening one closes the others), and opening or closing one leaves the status line to the real state.
        control.attach(c -> {
            if (control.isOpen()) {
                if (settings.isOpen()) settings.toggle();
                if (info.isOpen()) info.toggle();
            }
            showUnlessWindow(c);
        });
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 170, SidePanel.TITLE + 13 + 2 * SidePanel.ROW + 4, c -> {
            if (settings.isOpen()) control.close();
            showUnlessWindow(c);
        });
        SidePanel.flatHeading(sb, 0, 0, 160, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        // #560 / #559: the range view sits with the look in Settings, and on the eye in the side column
        SidePanel.flatToggleRow(sb, 0, 13 + SidePanel.ROW, tile.showRange::get, this::toggleShowRange, tr("show_range"), this::showRangeTip);
        info.stats(this::infoStats).guide("chrono_crystal").info(TOOLKIT, root, 220, 0, this::infoLines, () -> Palette.BG.text(), c -> {
            if (info.isOpen()) control.close();
            showUnlessWindow(c);
        });

        gui.onTick(this::refreshRows);
        refreshRows();
    }

    // ------------------------------------------------------------------ the cube

    private int size(int axis) {
        return BoxPicker.width(radius()[axis]);
    }

    private int[] radius() {
        return pendingRad != null && ScreenClock.millis() < pendingUntil ? pendingRad.clone() : tile.radiusAxes();
    }

    private int[] offset() {
        return pendingOff != null && ScreenClock.millis() < pendingUntil ? pendingOff.clone() : tile.offsetAxes();
    }

    /** The Chrono Crystal's side of the shared box rows (#109): its limits per axis, one packet per change. */
    private final class AreaHost implements BoxArea.Host {
        @Override public boolean editable() { return true; }
        @Override public boolean ready() { return true; }
        @Override public int[] radius() { return ChronoScreen.this.radius(); }
        @Override public int[] offset() { return ChronoScreen.this.offset(); }

        @Override
        public BoxPicker.Limits limits() {
            return BoxPicker.Limits.perAxis(tile.radiusMax(), tile.offsetMax());
        }

        @Override
        public void store(int[] radius, int[] offset) {
            pendingRad = radius.clone();
            pendingOff = offset.clone();
            pendingUntil = ScreenClock.millis() + 1500;
        }

        @Override
        public void say(Component message) {
            show(message);
        }

        @Override
        public void sendAxis(String which, int axis, int delta) {
            tile.sendPacketToServer(out -> out.writeByte(which.equals("rad") ? 0 : 1).writeByte(axis).writeInt(delta), ChronoTile.PKT_AXIS);
            seqAtClick = tile.statusSeq.get();
        }
    }

    // ------------------------------------------------------------------ the list

    /** Reads the server's rows when a new list came (the order: machines nearest first, then growing blocks). */
    private void refreshRows() {
        CompoundTag tag = tile.rows.get();
        if (tag == null || tag == rowsSeen) return;
        rowsSeen = tag;
        rowMap.clear();
        List<String> keys = new ArrayList<>();
        for (Tag t : tag.getListOrEmpty("l")) {
            if (!(t instanceof CompoundTag row)) continue;
            String key = key(row);
            rowMap.put(key, row.copy());
            keys.add(key);
        }
        if (list != null && !keys.equals(list.getList())) {
            list.getList().clear();
            list.getList().addAll(keys);
            list.markDirty();
        }
    }

    private static String key(CompoundTag row) {
        return machine(row) ? "m" + row.getLongOr("p", 0L) : "g" + row.getStringOr("b", "");
    }

    private static boolean machine(CompoundTag row) {
        return row.getByteOr("k", (byte) 0) == ChronoTile.ROW_MACHINE;
    }

    private static Block block(CompoundTag row) {
        Identifier id = Identifier.tryParse(row.getStringOr("b", ""));
        return id == null ? Blocks.AIR : BuiltInRegistries.BLOCK.getOptional(id).orElse(Blocks.AIR);
    }

    /** "Furnace", or for growing blocks "Wheat Crops (40)". */
    private static Component name(CompoundTag row) {
        Component n = block(row).getName();
        return machine(row) ? n : tr("row.count", n, row.getIntOr("n", 0));
    }

    private int rowSpeed(CompoundTag row) {
        return ChronoLogic.speed(row.getIntOr("s", ChronoLogic.SPEED_TOP), tile.multiplier());
    }

    /** #590: why the crystal leaves this row's block alone (a greyed row); {@link ChronoLogic#NOT_NONE}: it may speed it up. */
    private static int notReason(CompoundTag row) {
        return row.getByteOr("x", (byte) 0);
    }

    private boolean rowAllowed(CompoundTag row) {
        return ChronoLogic.allowed(tile.listModeNow(), row.getBooleanOr("t", false));
    }

    /** OP a tick for the blocks of a row it speeds up now. */
    private long rowCost(CompoundTag row) {
        int n = row.getIntOr("r", 0);
        if (n <= 0 || tile.creative() || tile.state() != ChronoLogic.RUNNING) return 0;
        return ChronoLogic.cost(tile.tuning().baseCost(), rowSpeed(row), n);
    }

    /** #587: the block's own measured draw, OP a tick (-1: it can't be read safely for this block). */
    private static long rowMeasured(CompoundTag row) {
        return row.contains("d") ? Math.max(0, row.getLongOr("d", 0L)) : -1;
    }

    /** #587: the speed the crystal runs this row's machine at now (1: not sped up by it). */
    private int rowRunning(CompoundTag row) {
        int sp = rowSpeed(row);
        return row.getIntOr("r", 0) > 0 && rowAllowed(row) && sp > 1 && notReason(row) == ChronoLogic.NOT_NONE ? sp : 1;
    }

    /** #587: what the blocks in the list draw on top of their normal rate because this crystal speeds them up. */
    private long blocksExtra() {
        long sum = 0;
        for (CompoundTag r : rowMap.values()) {
            long e = ChronoLogic.extraDraw(rowMeasured(r), rowRunning(r));
            sum = sum > Long.MAX_VALUE - e ? Long.MAX_VALUE : sum + e;
        }
        return sum;
    }

    /** #587: "Normal 32.4k OP/t · now 518k OP/t (measured) · Chrono 192 OP/t", or that the block's draw is not known. */
    private Component drawLine(CompoundTag row) {
        long d = rowMeasured(row);
        Component chrono = op(rowCost(row));
        if (d < 0) return tr("tip.draw.unknown", chrono).withStyle(ChatFormatting.GRAY);
        return tr("tip.draw", NumberFormat.opt(ChronoLogic.normalDraw(d, rowRunning(row))), NumberFormat.opt(d), chrono).withStyle(ChatFormatting.GRAY);
    }

    /** #587: the row's draw cell: "32.4k -> 518k" while sped up, the measured draw alone when not, "-" when not known. */
    private String drawCell(Font font, CompoundTag row) {
        long d = rowMeasured(row);
        if (d < 0) return "-";
        int sp = rowRunning(row);
        if (sp <= 1) return NumberFormat.shortNum(d);
        String normal = NumberFormat.shortNum(ChronoLogic.normalDraw(d, sp)), now = NumberFormat.shortNum(d);
        String wide = tr("row.draw", normal, now).getString();
        return font.width(wide) <= BLK_W ? wide : Texts.trim(font, normal + ">" + now, BLK_W);
    }

    private void writeRow(int id, CompoundTag row, java.util.function.Consumer<codechicken.lib.data.MCDataOutput> rest) {
        boolean m = machine(row);
        tile.sendPacketToServer(out -> {
            out.writeByte(m ? ChronoTile.ROW_MACHINE : ChronoTile.ROW_GROWTH);
            if (m) out.writeLong(row.getLongOr("p", 0L));
            else out.writeString(row.getStringOr("b", ""));
            rest.accept(out);
        }, id);
        seqAtClick = tile.statusSeq.get();
    }

    private void tickRow(CompoundTag row, boolean shift) {
        boolean on = !row.getBooleanOr("t", false);
        boolean same = shift && machine(row);
        int n = 0;
        for (CompoundTag r : rowMap.values()) {
            if (r == row || same && machine(r) && r.getStringOr("b", "").equals(row.getStringOr("b", ""))) {
                r.putBoolean("t", on);
                n++;
            }
        }
        show(tr(on ? "tick.on" : "tick.off", n > 1 ? n + " × " : "", block(row).getName()));
        writeRow(ChronoTile.PKT_TICK, row, out -> out.writeBoolean(on).writeBoolean(same));
    }

    private void stepRowSpeed(CompoundTag row, int dir) {
        int set = ChronoLogic.stepSpeed(row.getIntOr("s", ChronoLogic.SPEED_TOP), tile.multiplier(), dir);
        row.putInt("s", set);
        int sp = ChronoLogic.speed(set, tile.multiplier());
        show(tr("speed.set", block(row).getName(), speedWord(sp)));
        writeRow(ChronoTile.PKT_SPEED, row, out -> out.writeInt(set));
    }

    private static MutableComponent speedWord(int sp) {
        return sp <= 1 ? tr("off") : tr("stat.speed.value", sp);
    }

    private void locate(CompoundTag row) {
        BlockPos target = BlockPos.of(row.getLongOr("p", 0L));
        show(LocateButton.click(tile.getBlockPos(), target, block(row).getName()));
    }

    /** "In range (+40)": the head of the name column, and how many rows did not fit. */
    private Component head() {
        int more = rowsSeen == null ? 0 : rowsSeen.getIntOr("more", 0);
        MutableComponent c = tr("head.block");
        return more > 0 ? c.append(" ").append(tr("more", more)) : c;
    }

    private List<Component> headTip() {
        List<Component> tip = new ArrayList<>(List.of(tr("head.block"), tr("head.block.info").withStyle(ChatFormatting.GRAY)));
        int more = rowsSeen == null ? 0 : rowsSeen.getIntOr("more", 0);
        if (more > 0) tip.add(tr("more.info", more, rowMap.size()).withStyle(ChatFormatting.GRAY));
        return tip;
    }

    /** One row: [tick][eye] name .... speed  power. Drawn by hand, its columns under the heads. */
    private final class Row extends GuiElement<Row> implements BackgroundRender {
        private final String key;
        private double mx;

        Row(@NotNull GuiParent<?> parent, String key) {
            super(parent);
            this.key = key;
            constrain(HEIGHT, literal(ROW));
            setTooltip(this::tip);
            setTooltipDelay(5);
        }

        private CompoundTag row() {
            return rowMap.get(key);
        }

        /** 0 tick box, 4 locate eye, 1 name, 2 speed cell, 3 the Chrono power, 5 the block's own draw (#587). */
        private int zone(double x) {
            double fromLeft = x - xMin(), fromRight = xMax() - x;
            if (fromLeft < 13) return 0;
            if (fromLeft < NAME_X - 1) return 4;
            if (fromRight <= BLK_W + 5) return 5;
            if (fromRight <= BLK_W + 7 + CHR_W + 2) return 3;
            if (fromRight <= SPD_X) return 2;
            return 1;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            CompoundTag row = row();
            if (row == null || !isMouseOver()) return false;
            int z = zone(mouseX);
            if (notReason(row) != ChronoLogic.NOT_NONE && z != 4 && z != 1) return false; // #590: a greyed row has no tick or speed
            if (button == 0 && z == 0) tickRow(row, Minecraft.getInstance().hasShiftDown());
            else if (button == 0 && (z == 4 || z == 1) && machine(row)) locate(row);
            else if (z == 2 && (button == 0 || button == 1)) stepRowSpeed(row, button == 0 ? 1 : -1);
            else return false;
            UiSounds.Client.click();
            return true;
        }

        private boolean lit(CompoundTag row) {
            return machine(row) && LocateButton.isOn(BlockPos.of(row.getLongOr("p", 0L)));
        }

        private List<Component> tip() {
            CompoundTag row = row();
            if (row == null) return List.of();
            if (zone(mx) == 5) return List.of(tr("tip.draw.head"), drawLine(row), tr("tip.draw.info").withStyle(ChatFormatting.DARK_GRAY)); // #587
            if (notReason(row) != ChronoLogic.NOT_NONE && zone(mx) != 1 && zone(mx) != 4)
                return List.of(name(row).copy().withStyle(ChatFormatting.AQUA), stateLine(row)); // #590
            return switch (zone(mx)) {
                case 0 -> ScreenKit.hints(machine(row) ? KeyHints.of().click(P + "tip.tick").shiftClick(P + "tip.tick.all")
                        : KeyHints.of().click(P + "tip.tick"));
                case 2 -> {
                    List<Component> t = new ArrayList<>(List.of(tr("tip.speed"), speedWord(rowSpeed(row)).withStyle(ChatFormatting.GOLD),
                            tr("tip.speed.info", tile.multiplier()).withStyle(ChatFormatting.GRAY)));
                    t.addAll(ScreenKit.hints(KeyHints.of().click(P + "tip.speed.up").rightClick(P + "tip.speed.down")));
                    yield t;
                }
                case 3 -> List.of(tr("tip.power"), op(rowCost(row)).copy().withStyle(ChatFormatting.GOLD));
                case 4 -> machine(row) ? ScreenKit.hints(LocateButton.hint(lit(row))) : List.of();
                default -> {
                    List<Component> t = new ArrayList<>();
                    t.add(name(row).copy().withStyle(ChatFormatting.AQUA));
                    if (machine(row)) {
                        BlockPos p = BlockPos.of(row.getLongOr("p", 0L));
                        t.add(tr("tip.at", p.getX() + ", " + p.getY() + ", " + p.getZ()).withStyle(ChatFormatting.GRAY));
                    }
                    t.add(stateLine(row));
                    if (machine(row)) t.add(drawLine(row)); // #587
                    if (machine(row)) t.addAll(ScreenKit.hints(LocateButton.hint(lit(row))));
                    yield t;
                }
            };
        }

        /** Sped up at 8x / Off / left out by the list / a faster crystal has it. */
        private Component stateLine(CompoundTag row) {
            int why = notReason(row);
            if (why != ChronoLogic.NOT_NONE) return tr(ChronoLogic.notKey(why)).withStyle(ChatFormatting.GRAY);
            if (!rowAllowed(row)) return tr("tip.denied").withStyle(ChatFormatting.RED);
            int sp = rowSpeed(row);
            if (sp <= 1) return tr("tip.off").withStyle(ChatFormatting.RED);
            if (row.getBooleanOr("w", false) && row.getIntOr("r", 0) == 0) return tr("tip.taken").withStyle(ChatFormatting.GOLD);
            if (!machine(row)) return tr("tip.growth", row.getIntOr("r", 0), row.getIntOr("n", 0), sp).withStyle(ChatFormatting.GREEN);
            return tr("tip.running", sp).withStyle(ChatFormatting.GREEN);
        }

        @Override
        public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            CompoundTag row = row();
            if (row == null) return;
            Font font = render.font();
            boolean hover = isMouseOver(), tk = row.getBooleanOr("t", false), lit = lit(row), m = machine(row);
            int zone = zone(mouseX), sp = rowSpeed(row);
            boolean runs = row.getIntOr("r", 0) > 0 && rowAllowed(row) && sp > 1;
            boolean grey = notReason(row) != ChronoLogic.NOT_NONE; // #590: left alone, greyed
            double x = xMin(), y = yMin(), right = xMax(), mid = y + (ROW - 8) / 2.0;
            if (hover) render.rect(x, y, xSize(), ySize(), ListColours.hover());
            if (y > list.yMin() + 1) render.rect(x + 1, y, xSize() - 2, 1, (ListColours.edge() & 0xFFFFFF) | 0x50000000);

            FlatButton.checkBox(render, x + 2, y + (ROW - 9) / 2.0, 9, tk && !grey, hover && zone == 0 && !grey, !grey && tile.listModeNow() != ChronoLogic.LIST_ALL);
            if (m) {
                if (lit) FlatButton.rounded(render, x + 13, y + (ROW - 11) / 2.0, 11, 11, LOCATE_ON, 0);
                else if (hover && zone == 4) FlatButton.rounded(render, x + 13, y + (ROW - 11) / 2.0, 11, 11, ListColours.hover(), 0);
                render.texRect(UiIcons.Client.material(UiIcons.LOCATE_SMALL), x + 14.5, mid, 8, 8, lit ? 0xFFFFFFFF : ListColours.on(hover && zone == 4 ? 0xFFD0D0D0 : 0xFF8A8A8A));
            }

            // the name on one line (#563 rule: clipped, the whole name in the tooltip)
            int nameW = (int) (right - SPD_X - 4 - (x + NAME_X));
            int nameCol = ListColours.on(lit ? VALUE : grey ? ListColours.DARK_DIM : tk ? MARK : runs ? ListColours.DARK_TEXT : ListColours.DARK_DIM);
            render.drawString(Texts.trim(font, name(row).getString(), nameW), x + NAME_X, mid, nameCol, false);

            // the speed cell: a flat field, click faster, right-click slower
            double bx = right - SPD_X;
            if (grey) render.drawString("-", bx + 3, mid, ListColours.dim(), false);
            else {
                FlatButton.fieldBox(render, bx, y + (ROW - 13) / 2.0, SPD_W, 13, false, hover && zone == 2);
                String word = speedWord(sp).getString();
                render.drawString(Texts.trim(font, word, SPD_W - 6), bx + 3, mid, sp > 1 ? ListColours.on(0xFFE0A640) : ListColours.dim(), false);
            }

            // what the crystal pays for the row a tick
            long cost = rowCost(row);
            String pw = cost > 0 ? NumberFormat.shortNum(cost) : tile.creative() && runs ? tr("free").getString() : "-";
            double chrRight = right - 3 - BLK_W - 4;
            render.drawString(pw, chrRight - font.width(pw), mid, ListColours.on(cost > 0 ? GOLD : ListColours.DARK_DIM), false);
            // #587: the block's own draw, normal -> now (measured)
            String dw = drawCell(font, row);
            render.drawString(dw, right - 3 - font.width(dw), mid, ListColours.on(rowMeasured(row) > 0 && !grey ? VALUE : ListColours.DARK_DIM), false);
        }
    }

    // ------------------------------------------------------------------ switches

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

    private void toggleShowRange() {
        boolean on = !tile.showRange.get();
        send(ChronoTile.PKT_SHOW, on ? 1 : 0, tr("show_range").append(": ").append(StatusBox.word(tr(on ? "on" : "off"), StatusState.on(on))));
    }

    private List<Component> showRangeTip() {
        boolean on = tile.showRange.get();
        return List.of(tr("show_range"), StatusBox.word(tr(on ? "on" : "off"), StatusState.on(on)), tr("show_range.info").withStyle(ChatFormatting.GRAY));
    }

    private void send(int id, int value, Component said) {
        tile.sendPacketToServer(out -> out.writeInt(value), id);
        seqAtClick = tile.statusSeq.get();
        show(said);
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

    private List<Component> modeTip(int k) {
        return List.of(tr("mode." + ChronoLogic.MODE_KEYS[k]), tr("mode." + ChronoLogic.MODE_KEYS[k] + ".info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> listTip(int k) {
        List<Component> t = new ArrayList<>(List.of(tr("list." + k), tr("list." + k + ".info").withStyle(ChatFormatting.GRAY)));
        if (k != ChronoLogic.LIST_ALL && rowsSeen != null) t.add(1, tr("list.ticked", rowsSeen.getIntOr("tk", 0)).withStyle(ChatFormatting.GOLD));
        return t;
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

    /** The stats box's tooltip: its rows in full words. */
    private List<Component> statsTip() {
        List<Component> t = new ArrayList<>();
        t.add(tr("stats"));
        for (StatRows.Row r : statRows()) t.add(r.label().copy().append(": ").append(r.value()).withStyle(ChatFormatting.GRAY));
        t.add(tr("stats.info").withStyle(ChatFormatting.GRAY));
        return t;
    }

    /** Stats: top speed, area, machines, growing blocks, power a tick. */
    List<StatRows.Row> statRows() {
        return List.of(
                StatRows.row(tr("stat.speed"), tr("stat.speed.value", tile.multiplier())),
                StatRows.row(tr("stat.area"), tr("stat.area.value", size(0), size(1), size(2))),
                StatRows.row(tr("stat.machines"), Component.literal(Integer.toString(tile.machines.get()))),
                StatRows.row(tr("stat.growth"), Component.literal(Integer.toString(tile.growing.get()))),
                StatRows.row(tr("stat.cost"), op(tile.costNow.get()), rgb(GOLD)),
                StatRows.row(tr("stat.blocks"), Component.literal("+" + NumberFormat.opt(blocksExtra())), rgb(VALUE))); // #587
    }

    /** Status line 2: the power stored (the power a tick is in the stats box, so it is not said twice). */
    Component powerLine() {
        if (tile.creative()) return tr("power.creative");
        return tr("power.stored", NumberFormat.op(tile.opStorage.getOPStored()));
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

    /** Info window's text: what it does, the list, the power rule, the limits. */
    List<Component> infoLines() {
        List<Component> l = new ArrayList<>();
        l.add(tr("info.what"));
        l.add(tr("info.list"));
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

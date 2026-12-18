package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenPlaceholders;
import dev.restjack.draconicascension.ui.AnchorPopup;
import dev.restjack.draconicascension.ui.ChannelChip;
import dev.restjack.draconicascension.ui.ColourStrip;
import dev.restjack.draconicascension.ui.FilterEditor;
import dev.restjack.draconicascension.ui.FilterList;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatRow;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.ScrollMark;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.SidesIso;
import dev.restjack.draconicascension.ui.SidesNet;
import dev.restjack.draconicascension.ui.SidesPicker;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.TabWidths;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.weave.WeaveCard;
import dev.restjack.draconicascension.weave.WeaveDesignCard;
import dev.restjack.draconicascension.weave.WeaveLogic;
import dev.restjack.draconicascension.weave.WeaveSides;
import dev.restjack.draconicascension.weave.WeaveTapBlock;
import dev.restjack.draconicascension.weave.WeaveThreads;
import dev.restjack.draconicascension.weave.WeaveTile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Weave Relay / Weave I/O screen (#80, #185, #187, #194), 300 x 240 with the side column (#86: Alerts and Network on the
 * I/O, Settings with the comparator colour and the owner lock, Info).
 * <ul>
 *     <li>Top: the network name, its save button and the Links button (the links in its tooltip).</li>
 *     <li>Tabs: Items, Fluids, Redstone, each with how many sides use it. The 3D view and the side list show only the
 *     open tab.</li>
 *     <li>Left: the 3D view in select mode. Each face is painted in its channel colour (In and Out split corner to
 *     corner on a Both side), with arrows in for In and out for Out. Drag turns it; a click on a face picks that side.</li>
 *     <li>Right: the six sides. A row has the side and its block, the Off / In / Out / Both strip and a chip for each
 *     colour it uses (the arrow says In or Out); a click on a chip opens the colour strip there. A side whose block
 *     can't take the type is greyed with why. The picked row is lilac with a green bar.</li>
 *     <li>Under them: the picked side ("North · Chest · Items") and a row per direction it uses: the colour chip,
 *     Filter, Speed and More (items, fluids), or Normal / Inverted and the power level (redstone).</li>
 *     <li>#189: under the sides, the threads (made with the Crystal Binder), as more rows of the same kind ("Furnace",
 *     "top · 6 blocks"), after a line with how many there are and their reach. The list scrolls when they don't fit. A
 *     picked thread has the same direction rows, and a Cut button by its head.</li>
 *     <li>Status box: the state (always: what goes in and out, or why it waits), then links, crystals and threads.</li>
 *     <li>Network (side column): the colours in use (click one to name it) and the threads (click one to pick it) in the
 *     view's place.</li>
 * </ul>
 */
final class WeaveView extends GadgetView {
    private static final int W = WeaveIoLayout.W, H = 240;
    /** The view and list: top, size; the list's left and width; a list row; the detail rows. */
    /** The top row (tabs, Links). */
    private static final int TOP = 16;
    /** #324: the Links button's width; the tabs fill the row from 6 px in to 2 px before it, 2 px apart. */
    private static final int LINKS_W = WeaveIoLayout.LINKS_W, TABS_X = WeaveIoLayout.TABS_X, TAB_GAP = WeaveIoLayout.TAB_GAP, TABS_W = WeaveIoLayout.TABS_W;
    static final int VY = TOP + 19, VS = 126, SQ = dev.restjack.draconicascension.ui.SidesLayout.INLINE, LX = WeaveIoLayout.LIST_X, LW = WeaveIoLayout.LIST_W, ROW = SideRowLayout.ROW, DY = VY + VS + 4, R1 = DY + 12, R2 = R1 + 17;
    /** In a list row: the name column, the mode strip and the chips (names get 58 px: "Grass Block" fits). */
    private static final int STRIP_X = WeaveIoLayout.LIST_STRIP_X, STRIP_W = 80, CHIP_X = 146, CHIP_W = 12;
    /** The open tab's line: items, fluids, redstone (by type id). */
    private static final int[] TAB_LINE = {0xFFD8403A, 0xFFD9A441, 0xFF3E8EDE, 0xFFB45CE0};
    private static final int REDSTONE = WeaveSides.REDSTONE, ITEMS = WeaveSides.ITEMS, FLUIDS = WeaveSides.FLUIDS, ENERGY = WeaveSides.ENERGY;
    /** The tabs' order on screen. */
    private static final int[] TAB_ORDER = {ITEMS, FLUIDS, ENERGY, REDSTONE};
    private static final String[] TYPE_IDS = {WeaveCard.REDSTONE, "items", "fluids", "energy"};
    /** Lang prefix of this screen's hint effects. */
    private static final String HK = "screen.draconicascension.weave.";

    /** The side a Tap faces (its block), or -1 for a Relay or I/O. From the block, so it is right before the first reply. */
    private final int tapSide;
    private int side = -1, type = ITEMS, naming = -1; // naming: -1 = the network, else a dye id; side: a row (6 and up a thread, #189)
    /** #189: the side list's first shown row (it scrolls when the threads don't fit). */
    private int scroll;
    /** #189: list rows that are not a side or thread: the threads line, and a Tap's face line. */
    private static final int HEADER = -2, TAP_FACE = -3, NONE = -9;
    /** Rows the list shows at once. */
    private static final int SHOWN = VS / ROW;
    private boolean netView, typeChosen;
    private int hoverRow = -1;
    private String text = "";
    private boolean touched;
    private GuiTextField field;
    /** Copy / Paste in the More window: the copied direction's settings, and whether it was items / fluids or redstone. */
    private @Nullable JsonObject clip;
    private boolean clipMoves;

    WeaveView(BlockPos pos) {
        this(pos, tapSideAt(pos));
    }

    /** #491, screen export: a view whose Tap side is given ({@code -1} for a Relay or I/O), as there is no block to read. */
    WeaveView(BlockPos pos, int tapSide) {
        super(pos, "weave");
        this.tapSide = tapSide;
        if (tapSide >= 0) side = tapSide;
    }

    private static int tapSideAt(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        BlockState st = level == null ? null : level.getBlockState(pos);
        return st != null && st.getBlock() instanceof WeaveTapBlock ? st.getValue(WeaveTapBlock.FACING).ordinal() : -1;
    }

    @Override
    JsonObject placeholder() {
        return ScreenPlaceholders.weave(DyeColor.RED.getId());
    }

    /** #296, screen export only: open tab {@code tab} with row {@code row} picked, before the sample state comes. */
    void exportPick(int tab, int row) {
        type = tab;
        typeChosen = true;
        side = row;
    }

    @Override
    boolean stillThere(BlockEntity be) {
        return be instanceof WeaveTile;
    }

    @Override int width() { return W; }
    @Override int height() { return H; }

    @Override
    boolean clickMessages() {
        return false; // #187: line 1 is always the state
    }

    private boolean isTap() {
        return tapSide >= 0;
    }

    private boolean io() {
        return b("io");
    }

    // ------------------------------------------------------------------ build

    @Override
    void build(GuiElement<?> root) {
        // the top row: the tabs, then Links (the network's name is in Settings)
        GuiButton links = FlatButton.create(root, () -> tk.translate("links", i("links"), i("lmax"))).setTooltip(this::linksTip)
                .onPress(this::flipNet).setToggleMode(() -> netView);
        place(links, root, W - 6 - LINKS_W, TOP, LINKS_W, 15).setEnabled(this::io);

        // #214: a Relay has nothing to set here: what it does, then its links as a flat list (the Links button only
        // opened an empty Network view on a Relay)
        place(new RelayLinks(root), root, 6, TOP, W - 12, H - 28 - 4 - TOP).setEnabled(() -> !io());

        tabs(root);
        // the 3D view, the side list, or the Network view
        GuiElement<?> view = (isTap() ? tapPicker() : ioPicker()).element(root, 6, VY + (VS - SQ) / 2, SQ, SidesPicker.Layout.DRAWING);
        view.setEnabled(() -> io() && !netView);
        sideList(root);
        place(new NetView(root), root, 6, VY, W - 12, VS).setEnabled(() -> io() && netView);

        detail(root);
        // #328: the shared SoftStatus box: a long line 1 ("Working: Ore to smelt items in · Spare power energy in · Lights
        // redstone out") wraps onto row 2, and line 2 then shows in the tooltip only (the Links button and the list's
        // Threads line show its counts too)
        Supplier<Component> top = () -> loaded ? summary(true) : Component.translatable("screen.draconicascension.gadget.loading");
        place(SoftStatus.create(root, top, this::second).setTooltip(() -> List.of(Component.translatable("screen.draconicascension.gadget.status"),
                loaded ? summary(false) : top.get(), second(), Component.translatable("screen.draconicascension.gadget.status.info").withStyle(ChatFormatting.GRAY))),
                root, 6, H - 28, W - 12, StatusBox.TWO_LINES);
    }

    /** Items, Fluids, Energy, Redstone with "N on" each. #324: each tab as wide as its label (see {@link #tabLayout}). */
    private void tabs(GuiElement<?> root) {
        for (int k = 0; k < TAB_ORDER.length; k++) {
            int t = TAB_ORDER[k], at = k;
            GuiButton tab = FlatButton.tab(root, () -> tabText(t, tabLayout().shortLabels()), () -> TAB_LINE[t])
                    .setTooltip(() -> List.of(tk.translate("tab." + TYPE_IDS[t]), tk.translate("tab." + TYPE_IDS[t] + ".info").withStyle(ChatFormatting.GRAY),
                            tk.translate("tab.count", onCount(t)).withStyle(ChatFormatting.GRAY)))
                    .setToggleMode(() -> type == t).onPress(() -> {
                        type = t;
                        typeChosen = true;
                        closePopups();
                    });
            placeDyn(tab, root, () -> (double) (TABS_X + tabLayout().x(at, TAB_GAP)), TOP, () -> (double) tabLayout().widths()[at], 15);
            tab.setEnabled(() -> io() && !netView);
        }
        place(label(root, () -> tk.translate("net.title"), Align.LEFT).setEnabled(() -> io() && netView), root, 8, TOP + 4, 200, 9);
    }

    /** "Items 1 on", or with {@code brief} "Items 1" (#324: when the four full labels don't fit the row). */
    private Component tabText(int t, boolean brief) {
        int n = onCount(t);
        MutableComponent c = tk.translate("tab." + TYPE_IDS[t]).copy();
        if (n > 0) c.append(" ").append(tk.translate(brief ? "tab.on.short" : "tab.on", n).withStyle(ChatFormatting.DARK_GREEN));
        return c;
    }

    /**
     * #324: the tabs' widths from their labels in the font in use (they were fixed at 51 and 64 px, which cut "Items 1 on"
     * and "Redstone 1 on" while Fluids and Energy had room to spare). Worked out each frame: the counts and the font change.
     */
    private TabWidths.Layout tabLayout() {
        var f = dev.restjack.draconicascension.ui.UiFont.current();
        int[] full = new int[TAB_ORDER.length], brief = new int[TAB_ORDER.length];
        for (int k = 0; k < TAB_ORDER.length; k++) {
            full[k] = f.width(tabText(TAB_ORDER[k], false));
            brief[k] = f.width(tabText(TAB_ORDER[k], true));
        }
        return TabWidths.of(full, brief, TABS_W, TAB_GAP);
    }

    /** {@link #place} with a left edge and width that follow the screen's state. */
    private static <E extends GuiElement<?>> E placeDyn(E e, GuiElement<?> parent, Supplier<Double> x, double y, Supplier<Double> w, double h) {
        e.constrain(GeoParam.LEFT, Constraint.relative(parent.get(GeoParam.LEFT), x)).constrain(GeoParam.TOP, Constraint.relative(parent.get(GeoParam.TOP), y))
                .constrain(GeoParam.WIDTH, Constraint.dynamic(w)).constrain(GeoParam.HEIGHT, Constraint.literal(h));
        return e;
    }

    /**
     * The list's places: background and names (SideRows), then each place's strip and chips on top. #189: a place shows
     * whatever row the scroll puts there (a side or a thread).
     */
    private void sideList(GuiElement<?> root) {
        place(new SideRows(root), root, LX, VY, LW, VS).setEnabled(() -> io() && !netView);
        List<Supplier<Component>> words = List.of(() -> SidesPicker.word(SideControl.Mode.OFF), () -> SidesPicker.word(SideControl.Mode.IN),
                () -> SidesPicker.word(SideControl.Mode.OUT), () -> SidesPicker.word(SideControl.Mode.BOTH));
        for (int k = 0; k < SHOWN; k++) {
            int at = k;
            double y = VY + k * ROW;
            Supplier<Boolean> live = () -> io() && !netView && isRow(slotRow(at)) && rowShown(slotRow(at)) && can(slotRow(at), type);
            SegmentStrip strip = new SegmentStrip(root, words, () -> mode(slotRow(at), type), m -> setMode(slotRow(at), m), m -> modeTip(slotRow(at), m))
                    .usable(m -> modeOk(slotRow(at), m)).colour(() -> mode(slotRow(at), type) == WeaveSides.OFF ? -1 : dyeRgb(chipColour(slotRow(at), 0)));
            strip.setOpaque(true);
            place(strip, root, LX + STRIP_X, y + 3, STRIP_W, 12).setEnabled(live);
            ChannelChip a = new ChannelChip(root, () -> dyeRgb(chipColour(slotRow(at), 0)), () -> WeaveSides.hasIn(mode(slotRow(at), type)),
                    () -> openColour(slotRow(at), chipDir(slotRow(at), 0), LX + CHIP_X, y + 15), () -> chipTip(slotRow(at), chipDir(slotRow(at), 0)));
            a.setOpaque(true);
            place(a, root, LX + CHIP_X, y + 3, CHIP_W, 12).setEnabled(() -> live.get() && mode(slotRow(at), type) != WeaveSides.OFF);
            ChannelChip b = new ChannelChip(root, () -> dyeRgb(chipColour(slotRow(at), 1)), () -> false,
                    () -> openColour(slotRow(at), WeaveSides.OUT, LX + CHIP_X + CHIP_W + 2, y + 15), () -> chipTip(slotRow(at), WeaveSides.OUT));
            b.setOpaque(true);
            place(b, root, LX + CHIP_X + CHIP_W + 2, y + 3, CHIP_W, 12).setEnabled(() -> live.get() && mode(slotRow(at), type) == WeaveSides.BOTH);
        }
    }

    /** #189: the list's rows: the sides (a Tap: its one side and its face line), the threads line, then the threads. */
    private List<Integer> rows() {
        List<Integer> l = new ArrayList<>();
        if (isTap()) {
            l.add(tapSide);
            l.add(TAP_FACE);
        } else for (int sd : order()) l.add(sd);
        if (io()) {
            l.add(HEADER);
            for (int k = 0; k < threadCount(); k++) l.add(6 + k);
        }
        return l;
    }

    /** The row in list place {@code k} (0 at the top), or {@link #NONE}. */
    private int slotRow(int k) {
        List<Integer> l = rows();
        scroll = Math.clamp(scroll, 0, Math.max(0, l.size() - SHOWN));
        return k + scroll < l.size() ? l.get(k + scroll) : NONE;
    }

    /** Scrolls the list so row {@code sd} is shown. */
    private void showRow(int sd) {
        int at = rows().indexOf(sd);
        if (at < 0) return;
        if (at < scroll) scroll = at;
        else if (at >= scroll + SHOWN) scroll = at - SHOWN + 1;
    }

    /** #189: how many threads. */
    private int threadCount() {
        return Math.max(0, sd().size() - 6);
    }

    /** A side or a thread (not the threads line, a Tap's face line or an empty place). */
    private boolean isRow(int sd) {
        return sd >= 0 && sd < sd().size();
    }

    private static boolean thread(int sd) {
        return sd >= 6;
    }

    /** #189: may row {@code sd} use mode {@code m} in the open tab? A thread's redstone is Off or In only. */
    private boolean modeOk(int sd, int m) {
        return !thread(sd) || WeaveThreads.modeAllowed(type, m);
    }

    /** "North", or (#189) the block a thread goes to ("Furnace"). */
    private Component rowName(int sd) {
        return thread(sd) ? blockName(sideObj(sd)) : WeaveCard.targetName(sd);
    }

    /** #189: "top · 6 blocks" for a thread. */
    private Component threadWhere(int sd) {
        JsonObject o = sideObj(sd);
        return tk.translate("thread.where", Component.translatable("weave.draconicascension.face." + gi(o, "fc")), gi(o, "d"));
    }

    /** #189: the thread's block is gone or another block took its place. */
    private boolean threadGone(int sd) {
        JsonObject o = sideObj(sd);
        return thread(sd) && gb(o, "loaded") && !gs(o, "now").equals(gs(o, "b"));
    }

    /** The sides' order: Up, Down, North, South, West, East. A Tap's one side comes first (it is the only side shown). */
    private int[] order() {
        int[] o = {1, 0, 2, 3, 4, 5};
        if (!isTap()) return o;
        int[] t = new int[6];
        t[0] = tapSide;
        int n = 1;
        for (int sd : o) if (sd != tapSide) t[n++] = sd;
        return t;
    }

    private boolean rowShown(int sd) {
        return thread(sd) ? isRow(sd) : !isTap() || sd == tapSide;
    }

    /** Chip {@code k} of a row: the first is In when the side takes in, else Out; the second is Out (Both). */
    private int chipDir(int sd, int k) {
        return k == 0 && WeaveSides.hasIn(mode(sd, type)) ? WeaveSides.IN : WeaveSides.OUT;
    }

    private int chipColour(int sd, int k) {
        return gi(dir(sd, type, k == 0 ? chipDir(sd, 0) : WeaveSides.OUT), "c");
    }

    // ------------------------------------------------------------------ the picked side's rows

    /** The detail under the list: the head, then a row per direction the picked side uses. */
    private void detail(GuiElement<?> root) {
        Supplier<Boolean> shown = () -> io() && !netView && isRow(side);
        place(label(root, this::detailHead, Align.LEFT).setTooltip(this::detailHeadTip).setEnabled(shown), root, 8, DY, W - 30, 9);
        // #189: Cut on a picked thread
        GuiButton cut = FlatButton.icon(root, icon(() -> UiIcons.CLEAR.sprite())).onPress(() -> sendTo(new Tgt(side, type, WeaveSides.IN), "cut", null))
                .setTooltip(() -> withHints(List.of(tk.translate("thread.cut"), tk.translate("thread.cut.info").withStyle(ChatFormatting.GRAY)), KeyHints.of()));
        place(cut, root, W - 19, DY - 2, 13, 13).setEnabled(() -> shown.get() && thread(side));
        place(label(root, this::detailNote, Align.LEFT).setTextColour(() -> dim()).setEnabled(() -> shown.get() && rowCount() == 0), root, 8, R1 + 4, W - 16, 9);
        for (int k = 0; k < 2; k++) {
            int row = k;
            double y = row == 0 ? R1 : R2;
            Supplier<Boolean> on = () -> shown.get() && row < rowCount();
            Supplier<Boolean> mv = () -> on.get() && type != REDSTONE;
            Supplier<Boolean> red = () -> on.get() && type == REDSTONE;
            Supplier<Boolean> redOut = () -> red.get() && rowDir(row) == WeaveSides.OUT;
            Supplier<Boolean> redIn = () -> red.get() && rowDir(row) == WeaveSides.IN;
            place(new DirLabel(root, () -> rowDir(row)).setTooltip(() -> dirTip(rowDir(row))).setEnabled(on), root, WeaveIoLayout.DIR_X, y + 4, WeaveIoLayout.CHIP - WeaveIoLayout.DIR_X, 9);
            ChannelChip chip = new ChannelChip(root, () -> dyeRgb(gi(dir(side, type, rowDir(row)), "c")), () -> rowDir(row) == WeaveSides.IN,
                    () -> openColour(side, rowDir(row), WeaveIoLayout.CHIP, y + 15), () -> chipTip(side, rowDir(row)));
            place(chip, root, WeaveIoLayout.CHIP, y + 2, CHIP_W, 12).setEnabled(on);
            // items and fluids: Filter, Speed, More, the rate (#324: energy has no Filter, so its Speed, More and rate move
            // into its place and the rate has room for "1,280,000 RF/10 ticks")
            GuiButton filter = FlatButton.create(root, () -> filterShort(dir(side, type, rowDir(row))), FlatButton.FUNNEL)
                    .setTooltip(() -> filterTip(dir(side, type, rowDir(row)))).onPress(() -> openFilter(sideTgt(rowDir(row)), WeaveIoLayout.FILTER, y + 16));
            place(filter, root, WeaveIoLayout.FILTER, y + 1, WeaveIoLayout.FILTER_W, 14).setEnabled(() -> mv.get() && type != ENERGY); // #81: energy has no filter
            GuiButton speed = FlatButton.menu(root, () -> speedText(dir(side, type, rowDir(row))), FlatButton.GAUGE)
                    .setTooltip(() -> speedTip(rowDir(row))).onPress(() -> openSpeed(sideTgt(rowDir(row)), detailX(WeaveIoLayout.SPEED), y + 16));
            placeDyn(speed, root, () -> (double) detailX(WeaveIoLayout.SPEED), y + 1, () -> (double) WeaveIoLayout.SPEED_W, 14).setEnabled(mv);
            GuiButton more = FlatButton.create(root, () -> moreText(sideTgt(rowDir(row))), FlatButton.DOTS)
                    .setTooltip(() -> moreTip(sideTgt(rowDir(row)))).onPress(() -> openMore(sideTgt(rowDir(row)), detailX(WeaveIoLayout.MORE) - 54, y + 16));
            placeDyn(more, root, () -> (double) detailX(WeaveIoLayout.MORE), y + 1, () -> (double) WeaveIoLayout.MORE_W, 14).setEnabled(() -> mv.get() || redOut.get());
            placeDyn(label(root, () -> rateText(rowDir(row)), Align.LEFT).setTextColour(() -> dim()).setTooltip(() -> rateTip(rowDir(row))).setEnabled(mv),
                    root, () -> (double) detailX(WeaveIoLayout.RATE), y + 4, () -> (double) WeaveIoLayout.rateW(type == ENERGY), 9);
            // redstone: Normal / Inverted; In: what it does; Out: the power level and what it gives
            GuiButton inv = FlatButton.create(root, () -> tk.translate(gb(dir(side, type, rowDir(row)), "inv") ? "red.inverted" : "red.normal"))
                    .setTooltip(() -> invTip(rowDir(row))).onPress(() -> sendTo(sideTgt(rowDir(row)), "inv", null));
            place(inv, root, WeaveIoLayout.FILTER, y + 1, WeaveIoLayout.FILTER_W, 14).setEnabled(red);
            int redInX = WeaveIoLayout.FILTER + WeaveIoLayout.FILTER_W + 4;
            place(label(root, () -> redText(rowDir(row)), Align.LEFT).setTextColour(() -> dim()).setTooltip(() -> redTip(rowDir(row))).setEnabled(redIn),
                    root, redInX, y + 4, W - 6 - redInX, 9);
            GuiButton power = FlatButton.create(root, () -> powerText(gi(dir(side, type, WeaveSides.OUT), "pw")))
                    .setTooltip(this::powerTip)
                    .onPress(() -> sendTo(sideTgt(WeaveSides.OUT), "pw", null), GuiButton.LEFT_CLICK)
                    .onPress(() -> sendTo(sideTgt(WeaveSides.OUT), "pw", m -> m.addProperty("d", -1)), GuiButton.RIGHT_CLICK);
            place(power, root, WeaveIoLayout.SPEED, y + 1, WeaveIoLayout.SPEED_W, 14).setEnabled(redOut);
            place(label(root, () -> redText(WeaveSides.OUT), Align.LEFT).setTextColour(() -> dim()).setTooltip(() -> redTip(WeaveSides.OUT)).setEnabled(redOut),
                    root, WeaveIoLayout.RATE, y + 4,
                    WeaveIoLayout.rateW(false), 9);
        }
    }

    /** #324: a detail row part's left edge: one Filter slot further left on the Energy tab (it has no Filter). */
    private int detailX(int x) {
        return WeaveIoLayout.x(x, type == ENERGY);
    }

    /** How many direction rows the picked side shows: 0 (Off, or the block can't take the type), 1 or 2 (Both). */
    private int rowCount() {
        if (side < 0 || !can(side, type)) return 0;
        int m = mode(side, type);
        return m == WeaveSides.OFF ? 0 : m == WeaveSides.BOTH ? 2 : 1;
    }

    /** The direction of detail row {@code k}: the first is In when there is one. */
    private int rowDir(int k) {
        return k == 0 && WeaveSides.hasIn(mode(side, type)) ? WeaveSides.IN : WeaveSides.OUT;
    }

    // ------------------------------------------------------------------ side column (#86)

    @Override
    boolean flat() {
        return true;
    }

    @Override
    void sideButtons(SideButtons sb) {
        // #487: I/O and Tap only: the shared Control first (it pauses items, fluids and energy; redstone keeps working).
        // #491: always added, shown from the screen's own data like Alerts and Network (a hidden tab leaves no hole);
        // the client world has no block there in a screen export
        control(sb, dev.restjack.draconicascension.ui.RedstoneControl.STANDARD, () -> i("red"), this::cycleRed, () -> WeaveIoLayout.hasControl(s))
                .info(() -> List.of(tk.translate("control.info")));
        // I/O only: Alerts (what can't work), then the Network view
        sb.button(() -> FlatButton.hdSprite("alerts"), this::alertsTip, this::goToAlert, this::goToAlert).setEnabled(this::io);
        sb.toggle(() -> FlatButton.hdSprite("network"), () -> netView, this::netTip, this::flipNet).setEnabled(this::io);
    }

    @Override
    int settingsHeight() {
        return super.settingsHeight() + 3 * (4 + 12 + SidePanel.ROW) + DESIGN_H;
    }

    @Override
    void settings(GuiElement<?> body) {
        super.settings(body);
        int y = 34;
        // the network's name (or, after a click on a colour in the Network view, that colour's name): every crystal on it, and Jade
        place(new GuiRectangle(body).fill(FlatButton::divider), body, 0, y + 10, SETTINGS_W - 10, 1);
        place(label(body, this::nameLabel, Align.LEFT), body, 0, y, SETTINGS_W - 10, 9);
        var tf = FlatButton.field(tk, body, () -> tk.translate("name.hint"));
        place(tf.container(), body, 0, y + 12, SETTINGS_W - 30, 14);
        tf.container().setTooltip(() -> List.of(nameLabel(), tk.translate("name.info").withStyle(ChatFormatting.GRAY),
                tk.translate(naming < 0 ? "name.keys" : "name.keys.colour").withStyle(ChatFormatting.GRAY)));
        field = tf.field().setMaxLength(32).setEnterPressed(this::sendName);
        field.setTextState(TextState.create(() -> text, v -> {
            text = v;
            touched = true;
        }));
        place(FlatButton.icon(body, () -> FlatButton.hdSprite("pencil")).onPress(this::sendName).setTooltip(() -> List.of(tk.translate("name.set"),
                tk.translate("name.set.info").withStyle(ChatFormatting.GRAY))), body, SETTINGS_W - 28, y + 12, 16, 14);
        y += 4 + 12 + SidePanel.ROW;
        SidePanel.flatHeading(body, 0, y, SETTINGS_W - 10, tk.translate("cmp"));
        GuiButton cmp = FlatButton.swatch(body, () -> dyeRgb(i("cmp"))).setTooltip(this::cmpTip)
                .onPress(() -> act("cmp", 1), GuiButton.LEFT_CLICK).onPress(() -> act("cmp", -1), GuiButton.RIGHT_CLICK);
        place(cmp, body, 0, y + 12, 16, 16).setEnabled(this::io);
        place(label(body, () -> colourLabel(i("cmp")), Align.LEFT), body, 20, y + 16, SETTINGS_W - 30, 9).setEnabled(this::io);
        // #290: a Relay has no swatch, so its note starts at the left edge and wraps over two lines (it was cut with "...")
        place(wrapped(body, () -> tk.translate("cmp.relay")), body, 0, y + 12, SETTINGS_W - 10, 18).setEnabled(() -> !io());
        y += 4 + 12 + SidePanel.ROW;
        SidePanel.flatHeading(body, 0, y, SETTINGS_W - 10, Component.translatable("ui.draconicascension.side.permissions"));
        GuiButton lock = FlatButton.icon(body, () -> FlatButton.hdSprite(b("lock") ? "lock" : "lock_open")).onPress(this::flipLock)
                .setToggleMode(() -> b("lock")).setTooltip(this::lockTip);
        place(lock, body, 0, y + 12, 16, 16);
        place(label(body, () -> lockTip().get(0), Align.LEFT), body, 20, y + 16, SETTINGS_W - 30, 9);
        design(body, y + 4 + 12 + SidePanel.ROW);
    }

    /** #290: a left-aligned label that wraps (up to two lines in an 18 px high spot), for the Relay's notes in Settings. */
    private GuiText wrapped(GuiElement<?> body, Supplier<Component> text) {
        return label(body, text, Align.LEFT).setTrim(false).setWrap(true);
    }

    /** #81: height of the Design rows in Settings (#318: and the Saved designs row). */
    private static final int DESIGN_H = 4 + 12 + 12 + 16 + 16;

    /**
     * #81: Design rows (I/O and Tap): what the player's Crystal Binder holds, Copy to Binder, Paste from Binder and the
     * Binder's "keep my colours" toggle. Sneak-clicking a crystal with the Binder copies too.
     */
    private void design(GuiElement<?> body, int y) {
        SidePanel.flatHeading(body, 0, y, SETTINGS_W - 10, tk.translate("design"));
        place(label(body, this::designLine, Align.LEFT), body, 0, y + 14, SETTINGS_W - 10, 9).setEnabled(this::io);
        // #290: a Relay shows no Design buttons, so its note wraps over two lines in their room (pixel font cut it)
        place(wrapped(body, this::designLine), body, 0, y + 14, SETTINGS_W - 10, 18).setEnabled(() -> !io());
        int bw = WeaveIoLayout.DESIGN_BW; // #352: the widths live in WeaveIoLayout, so a test checks the labels
        GuiButton copy = FlatButton.create(body, () -> tk.translate("design.copy")).onPress(() -> designSend("dcopy"))
                .setTooltip(() -> List.of(tk.translate("design.copy"), tk.translate("design.copy.info").withStyle(ChatFormatting.GRAY)));
        place(copy, body, 0, y + 26, bw, 14).setEnabled(this::io);
        GuiButton paste = FlatButton.create(body, () -> tk.translate("design.paste")).onPress(() -> designSend("dpaste"))
                .setTooltip(() -> List.of(tk.translate("design.paste"), tk.translate("design.paste.info").withStyle(ChatFormatting.GRAY)));
        place(paste, body, bw + 2, y + 26, bw, 14).setEnabled(() -> io() && s.has("dz"));
        GuiButton keep = FlatButton.create(body, () -> tk.translate("design.keep")).onPress(() -> designSend("dkeep"))
                .setToggleMode(() -> dz("keep")).setTooltip(() -> List.of(tk.translate("design.keep.full"), onOff(dz("keep")),
                        tk.translate("design.keep.info").withStyle(ChatFormatting.GRAY)));
        place(keep, body, 2 * (bw + 2), y + 26, WeaveIoLayout.KEEP_W, 14).setEnabled(() -> io() && s.has("dz"));
        // #318: the Binder's saved designs, in a window over the screen (#352: short labels "Keep colours", "Designs";
        // the tooltips say them in full)
        GuiButton saved = FlatButton.menu(body, () -> tk.translate("list.open"), null).onPress(this::openList)
                .setTooltip(() -> List.of(tk.translate("list.open.full"), tk.translate("list.count", savedList().size(), WeaveDesignCard.LIST_MAX),
                        tk.translate("list.open.info").withStyle(ChatFormatting.GRAY)));
        place(saved, body, 0, y + 42, WeaveIoLayout.SAVED_W, 14).setEnabled(this::io);
        place(label(body, () -> b("bind") ? tk.translate("list.count", savedList().size(), WeaveDesignCard.LIST_MAX)
                : tk.translate("list.no_binder").withStyle(ChatFormatting.GRAY), Align.LEFT), body, 2 * (bw + 2), y + 45, SETTINGS_W - 10 - 2 * (bw + 2), 9).setEnabled(this::io);
        if (root != null) listWindow(listPop.attach(tk, root, () -> tk.translate("list.title"))); // after the Settings window, so it lies over it
    }

    // ------------------------------------------------------------------ saved designs (#318)

    /** #318: the Saved designs window: the list, a name box with Save, Paste / Rename / Delete, To card / From card. */
    private final AnchorPopup listPop = AnchorPopup.of(LIST_POP_W, 14 + LIST_BOX_H + 4 + 3 * (14 + 4));
    private static final int LIST_POP_W = 204, LIST_ROW = 14, LIST_BOX_H = WeaveDesignCard.LIST_MAX * LIST_ROW + 2;
    /** The screen's root, for windows built after the Settings window (so they lie over it). */
    private @Nullable GuiElement<?> root;
    /** The picked saved design (-1: none) and its name when picked, so a click on a list that changed does nothing. */
    private int listPick = -1;
    private String listName = "";
    private GuiTextField listField;

    private JsonArray savedList() {
        return s.has("dl") ? s.getAsJsonArray("dl") : new JsonArray();
    }

    private @Nullable JsonObject savedRow(int k) {
        JsonArray l = savedList();
        return k >= 0 && k < l.size() ? l.get(k).getAsJsonObject() : null;
    }

    /** The picked row, while it still has the name it had when picked. */
    private boolean picked() {
        JsonObject r = savedRow(listPick);
        return r != null && gs(r, "dn").equals(listName);
    }

    /** #351, screen export only: open the Saved designs window with row {@code row} picked (-1: none), after the sample state. */
    void exportList(int row) {
        JsonObject r = savedRow(row);
        listPick = r == null ? -1 : row;
        listName = r == null ? "" : gs(r, "dn");
        listText = listName;
        listPop.openAt((W - LIST_POP_W) / 2.0, 18);
    }

    private void openList() {
        if (!ready()) return;
        if (!b("bind")) {
            say(tk.translate("list.no_binder"));
            return;
        }
        closePopups();
        listPop.openAt((W - LIST_POP_W) / 2.0, 18);
    }

    private void listWindow(GuiElement<?> box) {
        GuiElement<?> list = place(FlatButton.box(box), box, 3, 14, LIST_POP_W - 6, LIST_BOX_H);
        for (int k = 0; k < WeaveDesignCard.LIST_MAX; k++) {
            int row = k;
            GuiButton r = FlatRow.create(list, () -> savedName(savedRow(row)), () -> row == listPick && picked(), () -> true)
                    .setTooltip(() -> savedTip(row)).onPress(() -> pickSaved(row));
            r.setEnabled(() -> savedRow(row) != null);
            place(r, list, 1, 1 + k * LIST_ROW, LIST_POP_W - 8, LIST_ROW);
        }
        place(label(list, () -> tk.translate("list.empty"), Align.LEFT).setTextColour(() -> dim()).setWrap(true).setTrim(false),
                list, 6, 4, LIST_POP_W - 18, 18).setEnabled(() -> savedList().isEmpty());
        int y = 14 + LIST_BOX_H + 4;
        var tf = FlatButton.field(tk, box, () -> tk.translate("list.name.hint"));
        place(tf.container(), box, 3, y, LIST_POP_W - 6 - 50, 14);
        tf.container().setTooltip(() -> List.of(tk.translate("list.name"), tk.translate("list.name.info", WeaveDesignCard.NAME_MAX).withStyle(ChatFormatting.GRAY)));
        listField = tf.field().setMaxLength(WeaveDesignCard.NAME_MAX).setEnterPressed(() -> listSend("lsave", false));
        listField.setTextState(TextState.create(() -> listText, v -> listText = v));
        place(button(box, "list.save", () -> true, () -> listSend("lsave", false)), box, LIST_POP_W - 51, y, 48, 14);
        y += 18;
        int bw = (LIST_POP_W - 6 - 4) / 3;
        place(button(box, "list.paste", this::picked, () -> listSend("lpaste", true)), box, 3, y, bw, 14);
        place(button(box, "list.rename", this::picked, () -> listSend("lren", true)), box, 3 + bw + 2, y, bw, 14);
        place(button(box, "list.delete", this::picked, () -> listSend("ldel", true)), box, 3 + 2 * (bw + 2), y, LIST_POP_W - 6 - 2 * (bw + 2), 14);
        y += 18;
        int cw = (LIST_POP_W - 6 - 2) / 2;
        place(button(box, "list.to_card", () -> picked() && b("cb"), () -> listSend("lcard", true)), box, 3, y, cw, 14);
        place(button(box, "list.from_card", () -> b("cw"), () -> listSend("lfrom", false)), box, 3 + cw + 2, y, LIST_POP_W - 6 - cw - 2, 14);
    }

    /** The name box's text in the Saved designs window. */
    private String listText = "";

    /** A window button with its name, what it does and (greyed) why it can't. */
    private GuiButton button(GuiElement<?> box, String key, Supplier<Boolean> can, Runnable press) {
        return FlatButton.create(box, () -> tk.translate(key)).onPress(() -> {
            if (can.get()) press.run();
            else say(tk.translate(key + ".cant"));
        }).setTooltip(() -> {
            List<Component> t = new ArrayList<>(List.of(tk.translate(key), tk.translate(key + ".info").withStyle(ChatFormatting.GRAY)));
            if (!can.get()) t.add(tk.translate(key + ".cant").withStyle(ChatFormatting.RED));
            return t;
        }).setDisabled(() -> !can.get());
    }

    private Component savedName(@Nullable JsonObject r) {
        if (r == null) return Component.empty();
        String n = gs(r, "dn");
        return n.isEmpty() ? Component.translatable(gs(r, "b")) : Component.literal(n);
    }

    private List<Component> savedTip(int k) {
        JsonObject r = savedRow(k);
        if (r == null) return List.of();
        return List.of(savedName(r), tk.translate("design.line", Component.translatable(gs(r, "b")), gi(r, "ns"), gi(r, "nt")).withStyle(ChatFormatting.GRAY),
                tk.translate(k == listPick && picked() ? "list.row.picked" : "list.row.pick").withStyle(ChatFormatting.GRAY));
    }

    private void pickSaved(int k) {
        JsonObject r = savedRow(k);
        if (r == null) return;
        listPick = k;
        listName = gs(r, "dn");
        listText = listName; // ready to rename
        say(tk.translate("list.picked", listName));
    }

    /** Sends a Saved designs action; {@code row}: it names the picked row. The typed name goes along as {@code v}. */
    private void listSend(String a, boolean row) {
        if (!ready()) return;
        JsonObject m = new JsonObject();
        if (row) {
            if (!picked()) {
                say(tk.translate("list.pick_first"));
                return;
            }
            m.addProperty("i", listPick);
            m.addProperty("n", listName);
        }
        m.addProperty("v", listText.strip());
        send(a, m);
        if (a.equals("ldel") || a.equals("lpaste")) listPick = -1;
        if (a.equals("lren")) listName = WeaveDesignCard.cleanName(listText);
        if (listField != null) listField.setFocus(false);
    }

    private boolean dz(String k) {
        return s.has("dz") && s.getAsJsonObject("dz").has(k) && s.getAsJsonObject("dz").get(k).getAsBoolean();
    }

    /** "Furnace line · 3 sides · 2 threads", or why there is nothing to paste. */
    private Component designLine() {
        if (!io()) return tk.translate("design.relay");
        if (!s.has("dz")) return tk.translate(b("bind") ? "design.empty" : "design.no_binder").withStyle(ChatFormatting.GRAY);
        JsonObject d = s.getAsJsonObject("dz");
        String n = d.has("n") ? d.get("n").getAsString() : "";
        Component name = n.isEmpty() ? Component.translatable(d.has("b") ? d.get("b").getAsString() : "") : Component.literal(n);
        boolean card = d.has("card") && d.get("card").getAsBoolean(); // #318: Paste reads a design card held in a hand first
        return tk.translate(card ? "design.line.card" : "design.line", name, d.has("ns") ? d.get("ns").getAsInt() : 0, d.has("nt") ? d.get("nt").getAsInt() : 0);
    }

    private void designSend(String a) {
        if (!ready()) return;
        send(a);
    }

    // ------------------------------------------------------------------ popups

    /** One direction of a row's type: a side's or (#189, row 6 and up) a thread's. */
    private record Tgt(int row, int type, int dir) {
        boolean thread() {
            return row >= 6;
        }
    }

    private Tgt sideTgt(int dir) {
        return new Tgt(side, type, dir);
    }

    /** What a target edits. */
    private @Nullable JsonObject data(@Nullable Tgt t) {
        return t == null ? null : dir(t.row, t.type, t.dir);
    }

    private boolean moves(Tgt t) {
        return data(t) != null && t.type != REDSTONE;
    }

    private final AnchorPopup colourPop = AnchorPopup.of(ColourStrip.WIDTH + 34, 14 + ColourStrip.HEIGHT + 4 + 14 + 4 + 18);
    /** #189: the colour window's Name box. */
    private String cnameText = "";
    private GuiTextField cnameField;
    private final AnchorPopup filterPop = AnchorPopup.of(170, 92);
    private final AnchorPopup speedPop = AnchorPopup.of(222, 14 + 4 * 12 + 26);
    private final AnchorPopup morePop = AnchorPopup.of(196, 14 + 4 * 16 + 4);
    private @Nullable Tgt popTgt;
    private String tagText = "";
    private GuiTextField tagField;

    private void closePopups() {
        listPop.close(); // #318
        colourPop.close();
        filterPop.close();
        speedPop.close();
        morePop.close();
    }

    private void openColour(int sd, int dir, double x, double y) {
        if (!ready()) return;
        side = sd;
        closePopups();
        popTgt = new Tgt(sd, type, dir);
        cnameText = channelName(gi(data(popTgt), "c"));
        colourPop.openAt(x - colourPop.width() / 2.0, y - 15 - colourPop.height() - 2); // #197: above the row, off the Filter row and status
    }

    private void openFilter(Tgt t, double x, double y) {
        if (!ready()) return;
        closePopups();
        popTgt = t;
        tagText = "";
        filterPop.openAt(x - 40, y - filterPop.height() - 18);
    }

    private void openSpeed(Tgt t, double x, double y) {
        if (!ready()) return;
        closePopups();
        popTgt = t;
        speedPop.openAt(x - 60, y - speedPop.height() - 18);
    }

    private void openMore(Tgt t, double x, double y) {
        if (!ready()) return;
        closePopups();
        popTgt = t;
        morePop.openAt(x, y - morePop.height() - 18);
    }

    @Override
    void windows(GuiElement<?> root) {
        this.root = root; // #318: the Saved designs window is attached after the Settings window
        colourWindow(colourPop.attach(tk, root, () -> popTitle("colour.title")));
        filterWindow(filterPop.attach(tk, root, () -> popTitle("filter.title")));
        speedWindow(speedPop.attach(tk, root, () -> popTitle("speed.title")));
        moreWindow(morePop.attach(tk, root, () -> popTitle("more.title")));
    }

    /** "North · In", "Furnace · In" (a thread). */
    private Component popTitle(String key) {
        Tgt t = popTgt;
        if (t == null) return Component.empty();
        return tk.translate(key, tk.translate("where", rowName(t.row), dirName(t.dir)));
    }

    private void colourWindow(GuiElement<?> box) {
        ColourStrip strip = new ColourStrip(box, WeaveLogic.ORDER, WeaveView::dyeRgb, () -> gi(data(popTgt), "c"), this::usedOnNet,
                dye -> WeaveLogic.slotOf(dye) >= i("cols"), this::pickColour, this::swatchTip);
        place(strip, box, 5, 14, ColourStrip.WIDTH, ColourStrip.HEIGHT);
        GuiButton same = FlatButton.create(box, () -> tk.translate("colour.same")).setTooltip(this::sameTip).onPress(() -> {
            int c = sameAsLinked();
            if (c >= 0) pickColour(c);
        });
        place(same, box, 5, 14 + ColourStrip.HEIGHT + 4, 80, 14);
        place(label(box, () -> tk.translate("colour.used"), Align.LEFT).setTextColour(() -> dim()).setTooltip(() -> List.of(tk.translate("colour.used.info"))),
                box, 89, 14 + ColourStrip.HEIGHT + 7, colourPop.width() - 93, 9);
        // #189: name the colour ("Raw ore"): every crystal on the network shows it on chips' tooltips, the status line and the Binder's messages
        int ny = 14 + ColourStrip.HEIGHT + 4 + 14 + 4;
        var tf = FlatButton.field(tk, box, null);
        place(tf.container(), box, 5, ny, colourPop.width() - 46, 14);
        tf.container().setTooltip(() -> List.of(tk.translate("colour.name"), tk.translate("colour.name.info").withStyle(ChatFormatting.GRAY)));
        cnameField = tf.field().setMaxLength(32).setEnterPressed(this::nameThisColour);
        cnameField.setTextState(TextState.create(() -> cnameText, v -> cnameText = v));
        place(FlatButton.create(box, () -> tk.translate("colour.name.set")).setTooltip(() -> List.of(tk.translate("colour.name"),
                tk.translate("colour.name.info").withStyle(ChatFormatting.GRAY))).onPress(this::nameThisColour), box, colourPop.width() - 38, ny, 33, 14);
    }

    /** #189: the Name box's text as the open colour's name on the network (empty: no name). */
    private void nameThisColour() {
        JsonObject d = data(popTgt);
        if (d == null || !mayEdit()) return;
        JsonObject m = new JsonObject();
        m.addProperty("v", cnameText.strip());
        m.addProperty("i", gi(d, "c"));
        send("cname", m);
        if (cnameField != null) cnameField.setFocus(false);
    }

    private void pickColour(int dye) {
        Tgt t = popTgt;
        colourPop.close();
        if (t == null) return;
        sendTo(t, "col", m -> m.addProperty("c", dye));
    }

    private void filterWindow(GuiElement<?> box) {
        List<Supplier<Component>> words = List.of(() -> tk.translate("fmo.1"), () -> tk.translate("fmo.2"), () -> tk.translate("fmo.0"));
        int[] codes = {1, 2, 0};
        SegmentStrip mode = new SegmentStrip(box, words, () -> {
            int m = gi(data(popTgt), "fmo");
            return m == 1 ? 0 : m == 2 ? 1 : 2;
        }, k -> sendTo(popTgt, "fmo", m -> m.addProperty("v", codes[k])), k -> List.of(tk.translate("fmo." + codes[k]),
                tk.translate("fmo." + codes[k] + ".info").withStyle(ChatFormatting.GRAY)));
        place(mode, box, 5, 14, 96, 12);
        place(new FilterSlots(box), box, 5, 30, 9 * 14, 14);
        place(label(box, this::filterLine, Align.LEFT).setTextColour(() -> dim()), box, 5, 47, filterPop.width() - 10, 9);
        var tf = FlatButton.field(tk, box, null);
        place(tf.container(), box, 5, 58, filterPop.width() - 40, 14);
        tf.container().setTooltip(() -> FilterEditor.typeTip(FilterList.ITEMS));
        tagField = tf.field().setMaxLength(64).setEnterPressed(this::addTag);
        tagField.setTextState(TextState.create(() -> tagText, v -> tagText = v));
        place(FlatButton.create(box, () -> tk.translate("filter.add")).setTooltip(() -> List.of(tk.translate("filter.add"),
                tk.translate("filter.add.info").withStyle(ChatFormatting.GRAY))).onPress(this::addTag), box, filterPop.width() - 33, 58, 28, 14);
        GuiButton held = FlatButton.create(box, () -> tk.translate("filter.held")).setTooltip(this::heldTip)
                .onPress(this::addHeld, GuiButton.LEFT_CLICK).onPress(this::nextHeld, GuiButton.RIGHT_CLICK);
        place(held, box, 5, 75, 40, 14);
        place(label(box, () -> tk.translate("filter.hint"), Align.LEFT).setTextColour(() -> dim()), box, 48, 78, filterPop.width() - 52, 9);
    }

    private void addTag() {
        String e = tagText.strip();
        if (e.isEmpty() || popTgt == null) return;
        var parsed = FilterList.parse(e, FilterList.ITEMS);
        if (!parsed.ok()) {
            say(Component.translatable(parsed.problem().key()));
            return;
        }
        sendTo(popTgt, "fadd", m -> m.addProperty("v", parsed.entry()));
        tagText = "";
        if (tagField != null) tagField.setFocus(false);
    }

    private void speedWindow(GuiElement<?> box) {
        place(new SpeedList(box), box, 3, 14, speedPop.width() - 6, 4 * 12);
        place(label(box, () -> tk.translate("speed.note1"), Align.LEFT).setTextColour(() -> dim()), box, 5, 14 + 4 * 12 + 3, speedPop.width() - 10, 9);
        place(label(box, () -> tk.translate("speed.note2"), Align.LEFT).setTextColour(() -> dim()), box, 5, 14 + 4 * 12 + 13, speedPop.width() - 10, 9);
    }

    private void moreWindow(GuiElement<?> box) {
        Supplier<Boolean> mv = () -> popTgt != null && moves(popTgt);
        Supplier<Boolean> red = () -> popTgt != null && !moves(popTgt);
        // items and fluids: Priority, Order, Face, Keep (an Out direction) and its Stock amount
        int y = 16;
        place(label(box, () -> tk.translate("opt.pr"), Align.LEFT).setEnabled(mv), box, 5, y + 3, 50, 9);
        GuiButton minus = FlatButton.create(box, () -> dev.restjack.draconicascension.ui.UiFont.pixel("-"))
                .setTooltip(() -> List.of(tk.translate("opt.pr"), tk.translate("opt.pr.down").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> sendTo(popTgt, "pr", m -> m.addProperty("v", Math.max(-9, gi(data(popTgt), "pr") - 1))));
        place(minus, box, 58, y, 14, 14).setEnabled(mv);
        place(label(box, () -> Component.literal(String.valueOf(gi(data(popTgt), "pr"))), Align.CENTER).setEnabled(mv), box, 72, y + 3, 18, 9);
        GuiButton plus = FlatButton.create(box, () -> dev.restjack.draconicascension.ui.UiFont.pixel("+"))
                .setTooltip(() -> List.of(tk.translate("opt.pr"), tk.translate("opt.pr.up").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> sendTo(popTgt, "pr", m -> m.addProperty("v", Math.min(9, gi(data(popTgt), "pr") + 1))));
        place(plus, box, 90, y, 14, 14).setEnabled(mv);
        place(label(box, () -> tk.translate("more.pr.hint"), Align.LEFT).setTextColour(() -> dim()).setEnabled(mv), box, 108, y + 3, 84, 9);
        y += 16;
        place(label(box, () -> tk.translate("more.order"), Align.LEFT).setEnabled(mv), box, 5, y + 3, 50, 9);
        SegmentStrip order = new SegmentStrip(box, List.of(() -> tk.translate("order.nearest"), () -> tk.translate("order.turns")),
                () -> gb(data(popTgt), "rr") ? 1 : 0, k -> sendTo(popTgt, "rr", m -> m.addProperty("v", k == 1)),
                k -> List.of(tk.translate(k == 0 ? "order.nearest" : "order.turns"), tk.translate(k == 0 ? "order.nearest.info" : "order.turns.info")
                        .withStyle(ChatFormatting.GRAY)));
        place(order, box, 58, y + 1, 110, 12).setEnabled(mv);
        y += 16;
        place(label(box, () -> tk.translate("opt.face"), Align.LEFT).setEnabled(mv), box, 5, y + 3, 50, 9);
        GuiButton face = FlatButton.create(box, this::faceText).setTooltip(this::faceTip)
                .onPress(() -> stepFace(1), GuiButton.LEFT_CLICK).onPress(() -> stepFace(-1), GuiButton.RIGHT_CLICK);
        place(face, box, 58, y, 64, 14).setEnabled(mv);
        GuiButton copy = FlatButton.create(box, () -> tk.translate("more.copy")).setTooltip(() -> List.of(tk.translate("more.copy"),
                tk.translate("more.copy.info").withStyle(ChatFormatting.GRAY))).onPress(this::copyDir);
        place(copy, box, 126, y, 32, 14).setEnabled(() -> popTgt != null);
        GuiButton paste = FlatButton.create(box, () -> tk.translate("more.paste")).setTooltip(this::pasteTip).onPress(this::pasteDir);
        place(paste, box, 160, y, 32, 14).setEnabled(() -> popTgt != null && clip != null && clipMoves == moves(popTgt));
        y += 16;
        // Keep (Stock) on an Out direction, and its amount
        GuiButton keep = FlatButton.create(box, () -> tk.translate(gb(data(popTgt), "keep") ? "keep.on" : "keep.off"))
                .setTooltip(() -> List.of(tk.translate("opt.keep"), tk.translate("opt.keep.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> sendTo(popTgt, "keep", null));
        place(keep, box, 5, y, 50, 14).setEnabled(() -> mv.get() && popTgt.dir == WeaveSides.OUT && popTgt.type != ENERGY); // #81: no Stock for energy
        GuiButton sk = FlatButton.create(box, this::stockText)
                .setTooltip(() -> withHints(List.of(tk.translate(popFluid() ? "opt.sk.fluid" : "opt.sk"), tk.translate(popFluid() ? "opt.sk.fluid.info" : "opt.sk.info")
                        .withStyle(ChatFormatting.GRAY)), KeyHints.of().click(HK + "hint.up").rightClick(HK + "hint.down").shiftClick(KeyHints.STEPS, 10)))
                .onPress(() -> sendTo(popTgt, "sk", m -> m.addProperty("big", shift())), GuiButton.LEFT_CLICK)
                .onPress(() -> sendTo(popTgt, "sk", m -> {
                    m.addProperty("d", -1);
                    m.addProperty("big", shift());
                }), GuiButton.RIGHT_CLICK);
        place(sk, box, 58, y, 64, 14).setEnabled(() -> mv.get() && gb(data(popTgt), "keep"));

        // redstone Out: Threshold, Toggle, Pulse, Delay
        String[] nums = {"th", "pu", "de"};
        for (int n = 0; n < 3; n++) {
            String k = nums[n];
            GuiButton b = FlatButton.create(box, () -> numText(k)).setTooltip(() -> optTip(k))
                    .onPress(() -> sendTo(popTgt, k, m -> m.addProperty("big", shift())), GuiButton.LEFT_CLICK)
                    .onPress(() -> sendTo(popTgt, k, m -> m.addProperty("d", -1)), GuiButton.RIGHT_CLICK);
            place(b, box, 5 + n * 62, 16, 60, 14).setEnabled(red);
        }
        GuiButton tog = FlatButton.create(box, () -> tk.translate(gb(data(popTgt), "tog") ? "tog.on" : "tog.off"))
                .setTooltip(() -> optTip("tog")).onPress(() -> sendTo(popTgt, "tog", null));
        place(tog, box, 5, 32, 60, 14).setEnabled(red);
        GuiButton rcopy = FlatButton.create(box, () -> tk.translate("more.copy")).setTooltip(() -> List.of(tk.translate("more.copy"),
                tk.translate("more.copy.info").withStyle(ChatFormatting.GRAY))).onPress(this::copyDir);
        place(rcopy, box, 126, 48, 32, 14).setEnabled(red);
        GuiButton rpaste = FlatButton.create(box, () -> tk.translate("more.paste")).setTooltip(this::pasteTip).onPress(this::pasteDir);
        place(rpaste, box, 160, 48, 32, 14).setEnabled(() -> red.get() && clip != null && !clipMoves);
    }

    private boolean popFluid() {
        Tgt t = popTgt;
        if (t == null) return false;
        return t.type == FLUIDS;
    }

    private void copyDir() {
        JsonObject d = data(popTgt);
        if (d == null) return;
        clip = new JsonObject();
        clipMoves = moves(popTgt);
        for (String k : new String[]{"fmo", "pr", "rr", "sp", "inv", "pw"}) if (d.has(k)) clip.add(k, d.get(k));
        if (d.has("fl")) clip.add("fl", d.get("fl").deepCopy());
    }

    private void pasteDir() {
        if (clip == null || popTgt == null) return;
        JsonObject p = clip.deepCopy();
        sendTo(popTgt, "paste", m -> m.add("p", p));
    }

    private List<Component> pasteTip() {
        List<Component> t = new ArrayList<>(List.of(tk.translate("more.paste")));
        t.add(tk.translate(clip == null ? "more.paste.empty" : "more.paste.info").withStyle(ChatFormatting.GRAY));
        return t;
    }

    private void stepFace(int d) {
        Tgt t = popTgt;
        JsonObject o = t == null ? null : typeObj(t.row, t.type);
        if (o == null) return;
        int k = Math.floorMod(gi(o, "face") + d, 6);
        sendTo(t, "face", m -> m.addProperty("k", k));
    }

    private Component faceText() {
        Tgt t = popTgt;
        JsonObject o = t == null ? null : typeObj(t.row, t.type);
        if (o == null) return Component.empty();
        int f = gi(o, "face");
        if (t.thread() ? f == gi(sideObj(t.row), "fc") : f == Direction.values()[t.row].getOpposite().ordinal()) return tk.translate(t.thread() ? "face.clicked" : "face.touching");
        return WeaveCard.targetName(f);
    }

    private List<Component> faceTip() {
        return withHints(List.of(tk.translate("opt.face"), faceText().copy().withStyle(value()),
                tk.translate("opt.face.both").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
    }

    // ------------------------------------------------------------------ data

    private static int gi(@Nullable JsonObject o, String k) {
        return o != null && o.has(k) ? o.get(k).getAsInt() : 0;
    }

    private static boolean gb(@Nullable JsonObject o, String k) {
        return o != null && o.has(k) && o.get(k).getAsBoolean();
    }

    private static String gs(@Nullable JsonObject o, String k) {
        return o != null && o.has(k) ? o.get(k).getAsString() : "";
    }

    private JsonArray sd() {
        return s.has("sd") ? s.getAsJsonArray("sd") : new JsonArray();
    }

    private @Nullable JsonObject sideObj(int i) {
        JsonArray a = sd();
        return i >= 0 && i < a.size() ? a.get(i).getAsJsonObject() : null;
    }

    private @Nullable JsonObject typeObj(int i, int t) {
        JsonObject o = sideObj(i);
        if (o == null || !o.has("t")) return null;
        JsonArray ts = o.getAsJsonArray("t");
        return t >= 0 && t < ts.size() ? ts.get(t).getAsJsonObject() : null;
    }

    private @Nullable JsonObject dir(int i, int t, int dir) {
        JsonObject o = typeObj(i, t);
        String k = dir == WeaveSides.IN ? "in" : "out";
        return o != null && o.has(k) ? o.getAsJsonObject(k) : null;
    }

    private int mode(int i, int t) {
        return WeaveSides.mode(gi(typeObj(i, t), "m"));
    }

    private boolean can(int i, int t) {
        return (gi(sideObj(i), "can") >> t & 1) != 0;
    }

    private int onCount(int t) {
        int n = 0;
        for (int i = 0; i < sd().size(); i++) if (rowShown(i) && can(i, t) && mode(i, t) != WeaveSides.OFF) n++;
        return n;
    }

    private int channel(int dye) {
        return s.has("ch") ? s.getAsJsonArray("ch").get(dye).getAsInt() : 0;
    }

    private String channelName(int dye) {
        return s.has("cn") ? s.getAsJsonArray("cn").get(dye).getAsString() : "";
    }

    static int dyeRgb(int dye) {
        return DyeColor.byId(dye).getTextureDiffuseColor() & 0xFFFFFF;
    }

    /** Is this colour used by any end on the network (the strip's white dot)? */
    private boolean usedOnNet(int dye) {
        if (!s.has("use")) return false;
        for (JsonElement e : s.getAsJsonArray("use")) if (e.getAsJsonObject().get("c").getAsInt() == dye) return true;
        return false;
    }

    /** The kind word of a type in the "use" list: "redstone", "item", "fluid". */
    private static String kindOf(int t) {
        return t == ITEMS ? WeaveCard.ITEM : t == FLUIDS ? WeaveCard.FLUID : t == ENERGY ? WeaveCard.ENERGY : WeaveCard.REDSTONE;
    }

    /**
     * "Same as linked": the colour of an end elsewhere on the network that pairs with this one (same type, the other
     * direction), the one most of them use; -1 when there is none.
     */
    private int sameAsLinked() {
        Tgt t = popTgt;
        if (t == null || !s.has("use")) return -1;
        String kind = kindOf(t.type);
        boolean wantOut = t.dir == WeaveSides.IN;
        Map<Integer, Integer> count = new LinkedHashMap<>();
        for (JsonElement e : s.getAsJsonArray("use")) {
            JsonObject u = e.getAsJsonObject();
            if (u.get("h").getAsBoolean() || !kind.equals(u.get("k").getAsString()) || u.get("o").getAsBoolean() != wantOut) continue;
            int c = u.get("c").getAsInt();
            if (WeaveLogic.slotOf(c) >= i("cols")) continue;
            count.merge(c, 1, Integer::sum);
        }
        int best = -1, most = 0;
        for (var e : count.entrySet()) if (e.getValue() > most) {
            best = e.getKey();
            most = e.getValue();
        }
        return best;
    }

    @Override
    void onReceive() {
        if (side >= 6 && !isRow(side) && io()) side = isTap() ? tapSide : -1; // #189: the picked thread was cut
        if (side < 0 && io()) { // first data: the first side in use, else the one facing the player
            for (int t : TAB_ORDER) for (int d : order()) if (side < 0 && can(d, t) && mode(d, t) != WeaveSides.OFF) {
                side = d;
                if (!typeChosen) type = t;
            }
            if (side < 0) side = SidesPicker.towardViewer();
            typeChosen = true;
        }
        if (!typeChosen && io()) { // a Tap: open the first tab in use
            for (int t : TAB_ORDER) if (!typeChosen && mode(side, t) != WeaveSides.OFF) type = t;
            typeChosen = true;
        }
        if (!touched && (field == null || !field.isFocused())) text = naming < 0 ? str("name") : channelName(naming);
    }

    // ------------------------------------------------------------------ the 3D view (#182, #187)

    private SidesPicker ioPicker;

    /** The crystal and its neighbours; a click picks a side. Faces in the open tab's channel colours. */
    private SidesPicker ioPicker() {
        if (ioPicker != null) return ioPicker;
        ioPicker = SidesPicker.world(SideControl.VAULT, new SidesPicker.Host() {
            @Override
            public int code(int sd) {
                return can(sd, type) ? mode(sd, type) : WeaveSides.OFF;
            }

            @Override
            public boolean change(int sd, int code, boolean back) {
                return false; // select mode: the list and the rows below change things
            }

            @Override
            public void say(Component message) {
                // #187: no click messages; the status box keeps the state
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return tk.translate("side." + mode.id);
            }

            @Override
            public @Nullable Component detail(int sd) {
                return blockName(sideObj(sd));
            }

            @Override
            public List<Component> notes() {
                return List.of(tk.translate("side.note"));
            }

            @Override
            public int[] paint(int sd) {
                if (!rowShown(sd) || !can(sd, type)) return new int[]{-1, -1};
                int m = mode(sd, type);
                return new int[]{WeaveSides.hasIn(m) ? dyeRgb(gi(dir(sd, type, WeaveSides.IN), "c")) : -1,
                        WeaveSides.hasOut(m) ? dyeRgb(gi(dir(sd, type, WeaveSides.OUT), "c")) : -1};
            }
        }).select(() -> netView || side >= 6 ? -1 : side, sd -> {
            if (!rowShown(sd)) return;
            side = sd;
            closePopups();
        }).iso(SidesIso.MEDIUM).sceneSize(SQ).noLegend()
                .at(() -> pos, () -> type == ITEMS ? SidesNet.Flow.ITEMS : type == FLUIDS ? SidesNet.Flow.FLUIDS
                        : type == ENERGY ? SidesNet.Flow.ENERGY : SidesNet.Flow.REDSTONE)
                .pointedBy(() -> hoverRow < 6 ? hoverRow : -1);
        return ioPicker;
    }

    private SidesPicker tapPicker;

    /**
     * Tap (#187): the block it sits on in the middle, the used face in the open tab's channel colours; a click picks the
     * face the items or fluids go through. Redstone always uses the face the Tap touches.
     */
    private SidesPicker tapPicker() {
        if (tapPicker != null) return tapPicker;
        tapPicker = SidesPicker.world(new SideControl(SideControl.Mode.OFF, SideControl.Mode.BOTH), new SidesPicker.Host() {
            @Override
            public int code(int f) {
                return usedFace() == f ? 1 : 0;
            }

            @Override
            public boolean change(int f, int code, boolean back) {
                return false;
            }

            @Override
            public void say(Component message) {
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return tk.translate(mode == SideControl.Mode.OFF ? "face.off" : "face.on");
            }

            @Override
            public MutableComponent word(SideControl.Mode mode) {
                return tk.translate(mode == SideControl.Mode.OFF ? "face.word.off" : "face.word.on");
            }

            @Override
            public int[] paint(int f) {
                if (f != usedFace() || !can(tapSide, type)) return new int[]{-1, -1};
                int m = mode(tapSide, type);
                return new int[]{WeaveSides.hasIn(m) ? dyeRgb(gi(dir(tapSide, type, WeaveSides.IN), "c")) : -1,
                        WeaveSides.hasOut(m) ? dyeRgb(gi(dir(tapSide, type, WeaveSides.OUT), "c")) : -1};
            }
        }).select(this::usedFace, this::pickFace).iso(SidesIso.MEDIUM).sceneSize(SQ).noLegend()
                .at(() -> pos.relative(Direction.values()[tapSide]), () -> type == FLUIDS ? SidesNet.Flow.FLUID_FACES
                        : type == ENERGY ? SidesNet.Flow.ENERGY_FACES : SidesNet.Flow.ITEM_FACES);
        return tapPicker;
    }

    /** The face of the Tap's block the open tab uses (redstone: the face the Tap touches). */
    private int usedFace() {
        int touching = Direction.values()[tapSide].getOpposite().ordinal();
        if (type == REDSTONE) return touching;
        JsonObject o = typeObj(tapSide, type);
        return o == null ? touching : gi(o, "face");
    }

    private void pickFace(int f) {
        closePopups();
        if (type == REDSTONE || f == usedFace() || !mayEdit() || !can(tapSide, type)) return;
        JsonObject m = new JsonObject();
        m.addProperty("i", tapSide);
        m.addProperty("t", type);
        m.addProperty("k", f);
        send("face", m);
    }

    /** The Tap's face line under its row. */
    private Component tapFaceText() {
        if (type == REDSTONE) return tk.translate("tap.face.redstone");
        int f = usedFace();
        return tk.translate("tap.face", f == Direction.values()[tapSide].getOpposite().ordinal() ? tk.translate("face.touching") : WeaveCard.targetName(f));
    }

    // ------------------------------------------------------------------ clicks

    private boolean mayEdit() {
        if (!ready()) return false;
        if (!b("edit")) {
            say("locked", str("owner"));
            return false;
        }
        return true;
    }

    private void act(String a, int d) {
        if (!mayEdit()) return;
        JsonObject m = new JsonObject();
        m.addProperty("d", d);
        send(a, m);
    }

    /** A change to a side's or thread's direction. */
    private void sendTo(@Nullable Tgt t, String a, @Nullable Consumer<JsonObject> extra) {
        if (t == null || !mayEdit() || data(t) == null) return;
        JsonObject m = new JsonObject();
        m.addProperty("i", t.row);
        m.addProperty("t", t.type);
        m.addProperty("dir", t.dir);
        m.addProperty("d", 1);
        if (extra != null) extra.accept(m);
        send(a, m);
        if (a.equals("cut")) closePopups();
    }

    private void setMode(int sd, int m) {
        side = sd;
        closePopups();
        if (!mayEdit() || !can(sd, type)) return;
        JsonObject msg = new JsonObject();
        msg.addProperty("i", sd);
        msg.addProperty("t", type);
        msg.addProperty("m", m);
        send("mode", msg);
    }

    private void flipNet() {
        netView = !netView;
        closePopups();
    }

    private void goToAlert() {
        List<int[]> a = alerts();
        if (a.isEmpty()) return;
        int[] f = a.get(0);
        netView = false;
        side = f[0];
        type = f[1];
        showRow(side);
    }

    private void flipLock() {
        if (!ready()) return;
        if (!b("own")) {
            say("lock.owner_only");
            return;
        }
        send("lock");
    }

    private void nameColour(int dye) {
        if (!ready()) return;
        naming = naming == dye ? -1 : dye;
        touched = false;
        text = naming < 0 ? str("name") : channelName(naming);
    }

    private void sendName() {
        if (!mayEdit()) return;
        JsonObject m = new JsonObject();
        m.addProperty("v", text);
        if (naming >= 0) m.addProperty("i", naming);
        send(naming < 0 ? "name" : "cname", m);
        touched = false;
        if (field != null) field.setFocus(false);
    }

    @Override
    boolean escape() {
        if (tagField != null && tagField.isFocused()) {
            tagField.setFocus(false);
            return true;
        }
        if (cnameField != null && cnameField.isFocused()) {
            cnameField.setFocus(false);
            return true;
        }
        if (colourPop.isOpen() || filterPop.isOpen() || speedPop.isOpen() || morePop.isOpen()) {
            closePopups();
            return true;
        }
        if (field != null && field.isFocused()) {
            field.setFocus(false);
            touched = false;
            text = naming < 0 ? str("name") : channelName(naming);
            return true;
        }
        return false;
    }

    @Override
    boolean typing() {
        return field != null && field.isFocused() || tagField != null && tagField.isFocused() || cnameField != null && cnameField.isFocused();
    }

    // the Held button: the held item (items) or the fluid in it (fluids), its mod, or one of its tags
    private final FilterEditor.HeldPicker heldItems = new FilterEditor.HeldPicker(FilterList.ITEMS);
    private int fluidChoice;
    private String fluidHeld = "";

    private static ItemStack hand() {
        var p = Minecraft.getInstance().player;
        return p == null ? ItemStack.EMPTY : p.getMainHandItem();
    }

    private List<String> fluidChoices() {
        var fs = net.neoforged.neoforge.transfer.fluid.FluidUtil.getFirstStackContained(hand());
        if (fs.isEmpty()) return List.of();
        var h = fs.getFluid().builtInRegistryHolder();
        String id = h.unwrapKey().map(k -> k.identifier().toString()).orElse("");
        if (!id.equals(fluidHeld)) {
            fluidHeld = id;
            fluidChoice = 0;
        }
        return FilterList.choices(id, h.tags().map(t -> t.location().toString()).toList(), FilterList.ITEMS);
    }

    private @Nullable String heldChoice() {
        if (!popFluid()) return heldItems.current(hand());
        List<String> c = fluidChoices();
        return c.isEmpty() ? null : c.get(Math.floorMod(fluidChoice, c.size()));
    }

    private void addHeld() {
        String e = heldChoice();
        if (e == null) return;
        sendTo(popTgt, "fadd", m -> m.addProperty("v", e));
    }

    private void nextHeld() {
        if (popFluid()) fluidChoice++;
        else heldItems.next(hand());
    }

    private List<Component> heldTip() {
        if (!popFluid()) return heldItems.tooltip(hand());
        List<Component> tip = new ArrayList<>(List.of(tk.translate("held.fluid")));
        String e = heldChoice();
        tip.add(e == null ? tk.translate("held.no_fluid").withStyle(ChatFormatting.RED)
                : tk.translate("held.adds", FilterEditor.describe(e, FilterList.ITEMS)).withStyle(ChatFormatting.AQUA));
        tip.addAll(hints(KeyHints.of().click(FilterEditor.HINT_ADD).rightClick(FilterEditor.HINT_NEXT)));
        return tip;
    }

    // ------------------------------------------------------------------ text

    private Component nameLabel() {
        return naming < 0 ? tk.translate("name.network") : tk.translate("name.colour", WeaveCard.colourName(naming));
    }

    /** The block a side touches or a thread goes to, or "nothing". */
    private Component blockName(@Nullable JsonObject c) {
        String b = gs(c, "b");
        return b.isEmpty() ? tk.translate("nothing") : Component.translatable(b);
    }

    private Component dirName(int dir) {
        return tk.translate(dir == WeaveSides.IN ? "in" : "out");
    }

    /** "⬇ In" / "⬆ Out". */
    private Component dirWord(int dir) {
        return tk.translate(dir == WeaveSides.IN ? "dir.in" : "dir.out");
    }

    private List<Component> dirTip(int dir) {
        return List.of(dirWord(dir), tk.translate((dir == WeaveSides.IN ? "dir.in." : "dir.out.") + TYPE_IDS[type] + ".info").withStyle(ChatFormatting.GRAY));
    }

    /** #189: a colour as the network named it ("Raw ore"), else its colour name ("Red"). */
    private Component colourWord(int dye) {
        String n = channelName(dye);
        return n.isEmpty() ? WeaveCard.colourName(dye) : Component.literal(n);
    }

    private Component colourLabel(int dye) {
        String n = channelName(dye);
        return n.isEmpty() ? WeaveCard.colourName(dye) : Component.literal(n).append(" (").append(WeaveCard.colourName(dye)).append(")");
    }

    private Component typeWord(int t) {
        return tk.translate("type." + TYPE_IDS[t]);
    }

    /** "a chest has no fluids", "nothing here takes items". */
    /** The list's short reason a side can't: "Empty", or "Grass Block · no items" (the long one is in the tooltip). */
    private Component shortCant(int sd, int t) {
        JsonObject o = sideObj(sd);
        if (gs(o, "b").isEmpty()) return tk.translate("row.empty");
        return tk.translate("row.no_type", blockName(o), typeWord(t));
    }

    private Component cantText(int sd, int t) {
        JsonObject o = sideObj(sd);
        if (gs(o, "b").isEmpty()) return tk.translate("cant.air", typeWord(t));
        return tk.translate("cant", blockName(o).getString().toLowerCase(Locale.ROOT), typeWord(t));
    }

    private List<Component> modeTip(int sd, int k) {
        SideControl.Mode m = SideControl.VAULT.mode(k);
        List<Component> t = new ArrayList<>(List.of(Component.empty().append(rowName(sd)).append(": ").append(SidesPicker.word(m))));
        t.add(tk.translate("mode." + m.id + "." + TYPE_IDS[type]).withStyle(ChatFormatting.GRAY));
        if (!modeOk(sd, k)) t.add(tk.translate("thread.no_power").withStyle(ChatFormatting.GOLD));
        if (k != WeaveSides.OFF && mode(sd, type) == WeaveSides.OFF) t.add(tk.translate("mode.colour_free").withStyle(ChatFormatting.GRAY));
        t.addAll(hints(KeyHints.of().click(HK + "hint.set")));
        return t;
    }

    private List<Component> chipTip(int sd, int dir) {
        JsonObject d = dir(sd, type, dir);
        return withHints(List.of(tk.translate("chip", dirName(dir)), colourLabel(gi(d, "c")).copy().withStyle(value()),
                tk.translate("chip.info").withStyle(ChatFormatting.GRAY)), KeyHints.of().click(HK + "hint.colour"));
    }

    private List<Component> swatchTip(int dye) {
        List<Component> t = new ArrayList<>(List.of(colourLabel(dye)));
        if (WeaveLogic.slotOf(dye) >= i("cols")) t.add(tk.translate("colour.locked", tierName(), i("cols")).withStyle(ChatFormatting.RED));
        else if (usedOnNet(dye)) t.add(tk.translate("colour.used.info").withStyle(ChatFormatting.GRAY));
        return t;
    }

    private Component tierName() {
        return tk.translate("tier." + Math.clamp(i("t"), 0, 3));
    }

    private List<Component> sameTip() {
        int c = sameAsLinked();
        List<Component> t = new ArrayList<>(List.of(tk.translate("colour.same")));
        t.add(c < 0 ? tk.translate("colour.same.none").withStyle(ChatFormatting.GOLD) : tk.translate("colour.same.is", colourLabel(c)).withStyle(value()));
        t.add(tk.translate("colour.same.info").withStyle(ChatFormatting.GRAY));
        return t;
    }

    private Component detailHead() {
        if (!isRow(side)) return Component.empty();
        if (thread(side)) return tk.translate("head.thread", blockName(sideObj(side)), threadWhere(side), WeaveCard.typeName(type));
        return tk.translate("head.side3", WeaveCard.targetName(side), blockName(sideObj(side)), WeaveCard.typeName(type));
    }

    private List<Component> detailHeadTip() {
        List<Component> t = new ArrayList<>(List.of(detailHead()));
        if (thread(side)) {
            String p = gs(sideObj(side), "p");
            if (!p.isEmpty()) t.add(Component.literal(p).withStyle(ChatFormatting.DARK_GRAY));
            if (threadGone(side)) t.add(tk.translate("thread.gone").withStyle(ChatFormatting.RED));
            t.add(tk.translate("head.thread.info").withStyle(ChatFormatting.GRAY));
        } else t.add(tk.translate(isTap() ? "head.tap.info" : "head.side.info").withStyle(ChatFormatting.GRAY));
        return t;
    }

    private Component detailNote() {
        if (side < 0) return Component.empty();
        if (!can(side, type)) return tk.translate("detail.cant", cantText(side, type));
        return tk.translate("detail.off");
    }

    private Component filterText(@Nullable JsonObject d) {
        int m = gi(d, "fmo");
        int n = d != null && d.has("fl") ? d.getAsJsonArray("fl").size() : 0;
        return m == 0 ? tk.translate("filter.btn.off") : tk.translate("filter.btn", tk.translate("fmo." + m), n);
    }

    /** The Filter button's value beside its funnel: "Off", or the mode and count ("Allow 3"). */
    private Component filterShort(@Nullable JsonObject d) {
        int m = gi(d, "fmo");
        int n = d != null && d.has("fl") ? d.getAsJsonArray("fl").size() : 0;
        return m == 0 ? tk.translate("filter.short.off") : tk.translate("filter.short", tk.translate("fmo." + m), n);
    }

    private List<Component> filterTip(@Nullable JsonObject d) {
        List<Component> t = new ArrayList<>(List.of(tk.translate("fmo"), filterText(d).copy().withStyle(value())));
        for (String e : filterOf(d)) t.add(Component.literal("- ").append(FilterEditor.describe(e, FilterList.ITEMS)).withStyle(ChatFormatting.GRAY));
        t.add(tk.translate("fmo.dir.info").withStyle(ChatFormatting.GRAY));
        t.addAll(hints(KeyHints.of().click(HK + "hint.open")));
        return t;
    }

    private static List<String> filterOf(@Nullable JsonObject d) {
        List<String> l = new ArrayList<>();
        if (d != null && d.has("fl")) for (var e : d.getAsJsonArray("fl")) l.add(e.getAsString());
        return l;
    }

    private Component filterLine() {
        List<String> f = filterOf(data(popTgt));
        if (f.isEmpty()) return tk.translate(popFluid() ? "filter.empty.fluid" : "filter.empty");
        List<String> names = new ArrayList<>();
        for (String e : f) names.add(FilterEditor.describe(e, FilterList.ITEMS).getString());
        return Component.literal(String.join(" · ", names));
    }

    private Component speedName(int sp) {
        return tk.translate("speed." + WeaveSides.SPEED_KEYS[WeaveSides.speed(sp)]);
    }

    /** #327: the Speed button's label, the speed as a share of the tier's amount ("1/4"; "Quarter" was cut). */
    private Component speedText(@Nullable JsonObject d) {
        return tk.translate("speed.btn." + WeaveSides.SPEED_KEYS[WeaveSides.speed(gi(d, "sp"))]);
    }

    private List<Component> speedTip(int dir) {
        JsonObject d = dir(side, type, dir);
        return withHints(List.of(tk.translate("speed"), speedName(gi(d, "sp")).copy().withStyle(value()),
                rateFull(type, gi(d, "sp")).copy().withStyle(value()),
                tk.translate(dir == WeaveSides.IN ? "speed.in.info" : "speed.out.info").withStyle(ChatFormatting.GRAY),
                tk.translate("speed.note").withStyle(ChatFormatting.GRAY)), KeyHints.of().click(HK + "hint.open"));
    }

    /**
     * The rate, or why the row can't move (#328: short words that fit the rate's 86 px in the pixel font, "Vault blocks
     * it" and "Nothing to pair"; {@link #rateTip} says what to do).
     */
    private Component rateText(int dir) {
        JsonObject d = dir(side, type, dir);
        if (gb(d, "vblock")) return tk.translate("rate.vault").withStyle(ChatFormatting.GOLD);
        if (gb(d, "far")) return tk.translate("rate.local").withStyle(ChatFormatting.GOLD); // #228
        if (gb(d, "lone")) return tk.translate("rate.lone").withStyle(ChatFormatting.GOLD);
        return type == ENERGY ? WeaveCard.energyRate(i("epm"), gi(dir(side, type, dir), "sp")) : WeaveCard.rate(type == FLUIDS, i("t"), gi(dir(side, type, dir), "sp"));
    }

    /** #328: a warning in the rate's place says why in its tooltip, as the Alerts button does; else the speed. */
    private List<Component> rateTip(int dir) {
        JsonObject d = dir(side, type, dir);
        if (gb(d, "vblock")) return List.of(tk.translate("rate.vault"),
                tk.translate(dir == WeaveSides.IN ? "problem.vault_in" : "problem.vault_out").withStyle(ChatFormatting.GRAY));
        if (gb(d, "far")) return List.of(tk.translate("rate.local"), tk.translate("problem.energy_far").withStyle(ChatFormatting.GRAY)); // #228
        if (gb(d, "lone")) return List.of(tk.translate("rate.lone"),
                tk.translate("problem.lone", colourWord(gi(d, "c")), dirName(1 - dir)).withStyle(ChatFormatting.GRAY));
        return speedTip(dir);
    }

    /** "64 items / 10 ticks · 128 items/s" for a type (#81: energy by this crystal's energy per move). */
    private Component rateFull(int t, int speed) {
        return t == ENERGY ? WeaveCard.energyRateFull(i("epm"), speed) : WeaveCard.rateFull(t == FLUIDS, i("t"), speed);
    }

    /** "More", with a dot when something in it is not the default. */
    private Component moreText(Tgt t) {
        JsonObject d = data(t);
        boolean changed;
        if (moves(t)) {
            JsonObject face = typeObj(t.row, t.type);
            boolean faceMoved = t.row >= 0 && gi(face, "face") != (t.thread() ? gi(sideObj(t.row), "fc") : Direction.values()[t.row].getOpposite().ordinal());
            changed = gi(d, "pr") != 0 || gb(d, "rr") || gb(d, "keep") || faceMoved;
        } else changed = gi(d, "th") != 0 || gb(d, "tog") || gi(d, "pu") != 0 || gi(d, "de") != 0;
        MutableComponent c = tk.translate("more").copy();
        if (changed) c.append(" ").append(Component.literal("•").withStyle(ChatFormatting.GREEN));
        return c;
    }

    private List<Component> moreTip(Tgt t) {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("more"), tk.translate(moves(t) ? "more.info" : "more.red.info").withStyle(ChatFormatting.GRAY)));
        tip.addAll(hints(KeyHints.of().click(HK + "hint.open")));
        return tip;
    }

    private List<Component> invTip(int dir) {
        return withHints(List.of(tk.translate("opt.inv"), tk.translate(dir == WeaveSides.IN ? "opt.inv.in.info" : "opt.inv.out.info").withStyle(ChatFormatting.GRAY)),
                KeyHints.of().click(HK + "hint.switch_inv"));
    }

    private Component powerText(int pw) {
        return pw == WeaveSides.POWER_SAME ? tk.translate("power.same") : tk.translate("power.n", pw);
    }

    private List<Component> powerTip() {
        return withHints(List.of(tk.translate("power"), powerText(gi(dir(side, type, WeaveSides.OUT), "pw")).copy().withStyle(value()),
                tk.translate("power.info").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
    }

    /**
     * Redstone: In "sends on Red with a signal"; Out "gives 15 now". #328: a problem shows in short words
     * ("Block is gone", "Protected", "Held: too fast"; Out has the rate's 86 px), in full in {@link #redTip}.
     */
    private Component redText(int dir) {
        JsonObject d = dir(side, type, dir);
        if (gb(d, "broken")) return tk.translate(gb(d, "prot") ? "problem.protected.short" : "problem.broken.short").withStyle(good(false)); // #192
        if (gb(d, "held")) return tk.translate("problem.held.short").withStyle(ChatFormatting.GOLD);
        if (dir == WeaveSides.IN) return tk.translate(gb(d, "inv") ? "red.in.desc.inv" : "red.in.desc", WeaveCard.colourName(gi(d, "c")));
        return tk.translate("red.out.desc", gi(d, "v"));
    }

    /** #328: a redstone row's problem in full; nothing when it has none. */
    private List<Component> redTip(int dir) {
        JsonObject d = dir(side, type, dir);
        String k = gb(d, "broken") ? gb(d, "prot") ? "problem.protected" : "problem.broken" : gb(d, "held") ? "problem.held" : null;
        return k == null ? List.of() : List.of(tk.translate(k + ".short"), tk.translate(k).withStyle(ChatFormatting.GRAY));
    }

    private Component numText(String k) {
        int v = gi(data(popTgt), k);
        if (k.equals("th")) return v == 0 ? tk.translate("th.off") : tk.translate("th.n", v);
        return v == 0 ? tk.translate(k + ".off") : tk.translate(k + ".n", v);
    }

    private List<Component> optTip(String k) {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("opt." + k), tk.translate("opt." + k + ".info").withStyle(ChatFormatting.GRAY)));
        if (!k.equals("tog")) {
            KeyHints h = KeyHints.of().click(HK + "hint.up").rightClick(HK + "hint.down");
            if (!k.equals("th")) h.shiftClick(KeyHints.STEPS, 10);
            tip.addAll(hints(h));
        }
        return tip;
    }

    private Component stockText() {
        return WeaveCard.amount(popFluid(), gi(data(popTgt), "sk"));
    }

    private List<Component> cmpTip() {
        return withHints(List.of(tk.translate("cmp"), colourLabel(i("cmp")).copy().withStyle(value()),
                tk.translate("cmp.info").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
    }

    private List<Component> netTip() {
        return List.of(tk.translate("net"), tk.translate(netView ? "net.on.info" : "net.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> linksTip() {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("links", i("links"), i("lmax")), tk.translate("links.info", i("range")).withStyle(ChatFormatting.GRAY)));
        if (s.has("lk")) for (var e : s.getAsJsonArray("lk")) {
            JsonObject l = e.getAsJsonObject();
            String b = l.get("b").getAsString(), n = l.get("n").getAsString();
            MutableComponent line = b.isEmpty() ? tk.translate(l.get("loaded").getAsBoolean() ? "links.gone" : "links.unloaded") : Component.translatable(b);
            line = Component.literal("- ").append(line).append(tk.translate("links.dist", l.get("d").getAsInt()));
            if (!n.isEmpty()) line.append(" \"" + n + "\"");
            if (!l.get("p").getAsString().isEmpty()) line.append(Component.literal("  " + l.get("p").getAsString()).withStyle(ChatFormatting.DARK_GRAY));
            tip.add(line.withStyle(l.get("ok").getAsBoolean() ? ChatFormatting.WHITE : ChatFormatting.RED));
        }
        if (!s.has("lk") || s.getAsJsonArray("lk").isEmpty()) tip.add(tk.translate("links.none").withStyle(ChatFormatting.GOLD));
        if (io()) tip.addAll(hints(KeyHints.of().click(HK + "hint.network")));
        return tip;
    }

    private List<Component> lockTip() {
        return List.of(tk.translate("toggle.lock"), onOff(b("lock")), tk.translate("toggle.lock.info").withStyle(ChatFormatting.GRAY));
    }

    /** Problems: {row, type} for each side or thread (row 6 and up, #189) direction that can't work. */
    private List<int[]> alerts() {
        List<int[]> a = new ArrayList<>();
        if (!io()) return a;
        for (int sd = 0; sd < sd().size(); sd++) {
            if (!rowShown(sd)) continue;
            for (int t : TAB_ORDER) {
                int m = mode(sd, t);
                if (m == WeaveSides.OFF) continue;
                boolean bad = !can(sd, t);
                for (int d = 0; d < 2; d++) if (WeaveSides.has(m, d) && (gb(dir(sd, t, d), "broken") || gb(dir(sd, t, d), "held") || gb(dir(sd, t, d), "lone") || gb(dir(sd, t, d), "vblock"))) bad = true;
                if (bad) a.add(new int[]{sd, t});
            }
        }
        return a;
    }

    /** The direction of row {@code sd}'s type {@code ty} that has nothing on its colour to pair with, or -1. */
    private int lone(int sd, int ty) {
        int m = mode(sd, ty);
        for (int d = 0; d < 2; d++) if (WeaveSides.has(m, d) && gb(dir(sd, ty, d), "lone")) return d;
        return -1;
    }

    /** The direction of row {@code sd}'s type {@code ty} that a vault's side setting refuses, or -1. */
    private int vaultBlock(int sd, int ty) {
        int m = mode(sd, ty);
        for (int d = 0; d < 2; d++) if (WeaveSides.has(m, d) && gb(dir(sd, ty, d), "vblock")) return d;
        return -1;
    }

    private List<Component> alertsTip() {
        List<Component> t = new ArrayList<>(List.of(tk.translate("alerts")));
        List<int[]> a = alerts();
        int links = i("links") == 0 && b("pair") ? 1 : i("links");
        if (links == 0) t.add(tk.translate("alerts.no_links").withStyle(ChatFormatting.GOLD));
        for (int[] e : a) {
            int sd = e[0], ty = e[1];
            Component where = tk.translate("where", rowName(sd), WeaveCard.typeName(ty));
            if (!can(sd, ty)) t.add(Component.empty().append(where).append(": ").append(cantText(sd, ty)).withStyle(ChatFormatting.RED));
            else if (vaultBlock(sd, ty) >= 0) {
                int d = vaultBlock(sd, ty);
                t.add(Component.empty().append(where).append(": ").append(tk.translate(d == WeaveSides.IN ? "problem.vault_in" : "problem.vault_out"))
                        .withStyle(ChatFormatting.GOLD));
            } else if (lone(sd, ty) >= 0) {
                int d = lone(sd, ty);
                t.add(Component.empty().append(where).append(": ").append(gb(dir(sd, ty, d), "far") ? tk.translate("problem.energy_far") // #228
                                : tk.translate("problem.lone", colourWord(gi(dir(sd, ty, d), "c")), dirName(1 - d)))
                        .withStyle(ChatFormatting.GOLD));
            } else {
                boolean held = gb(dir(sd, ty, WeaveSides.OUT), "held");
                boolean prot = gb(dir(sd, ty, WeaveSides.IN), "prot") || gb(dir(sd, ty, WeaveSides.OUT), "prot"); // #192
                t.add(Component.empty().append(where).append(": ").append(tk.translate(held ? "problem.held" : prot ? "problem.protected" : "problem.broken"))
                        .withStyle(held ? ChatFormatting.GOLD : ChatFormatting.RED));
            }
        }
        if (a.isEmpty() && links > 0) t.add(tk.translate("alerts.none").withStyle(good(true)));
        if (!a.isEmpty()) t.addAll(hints(KeyHints.of().click(HK + "hint.alert")));
        return t;
    }

    @Override
    int infoWidth() {
        return W - 20;
    }

    /**
     * #275: no least height: the window sizes to its text (#204 grows it for the eight paragraphs of a crystal). A
     * near-full-window floor left the relay's three short lines in a box that covered the block window's title.
     */
    @Override
    int infoHeight() {
        return 0;
    }

    /** An Info paragraph: a bold heading ("Redstone"), then the text in the panel colour. */
    private Component para(String head, Component text) {
        return Component.empty().append(tk.translate("info.h." + head).withStyle(ChatFormatting.BOLD)).append("  ")
                .append(text);
    }

    @Override
    List<Component> infoTip() {
        boolean io = io();
        List<Component> t = new ArrayList<>(List.of(title()));
        if (!io) {
            t.add(tk.translate("info.relay").withStyle(ChatFormatting.GRAY));
        } else {
            // #203: each paragraph starts with a bold heading
            t.add(para("sides", tk.translate(isTap() ? "info.tap" : "info.io")));
            t.add(para("redstone", tk.translate("info.redstone")));
            t.add(para("items", tk.translate("info.items")));
            t.add(para("fluids", tk.translate("info.fluids")));
            t.add(para("energy", tk.translate("info.energy", WeaveCard.energyRate(i("epm"), WeaveSides.MAX))));
            t.add(para("speed", tk.translate("info.speed", WeaveCard.rate(false, i("t"), WeaveSides.MAX), WeaveCard.rate(true, i("t"), WeaveSides.MAX))));
            t.add(para("threads", tk.translate("info.threads")));
        }
        // #272: the numbers (links, threads, colours, owner) are the stats card's rows (infoStats)
        return t;
    }

    @Override
    boolean hasInfoStats() {
        return true;
    }

    /** #272: the Info window's numbers, a stats card (they were a "Numbers" paragraph and an owner line): links, threads, colours, owner. */
    @Override
    List<StatRows.Row> infoStats() {
        List<StatRows.Row> rows = new ArrayList<>();
        rows.add(StatRows.row(tk.translate("info.row.links"), tk.translate("info.row.reach", i("lmax"), i("range"))));
        if (io()) rows.add(StatRows.row(tk.translate("info.row.threads"), tk.translate("info.row.reach", i("rmax"), i("rrange"))));
        rows.add(StatRows.row(tk.translate("info.row.colours"), Component.literal(String.valueOf(i("cols")))));
        rows.add(StatRows.row(tk.translate("info.row.owner"), Component.literal(str("owner").isEmpty() ? "-" : str("owner"))));
        return rows;
    }

    /**
     * Line 1: the state, always ("Working: Red items in · Cyan fluid out" or why it waits). #328: with {@code fit}, a
     * Working line that needs more than the box's two rows says each type and direction once, without the colours
     * ("Working: items in and out · energy in"); the tooltip has it in full.
     */
    /** #487: the Control's step (1 next, -1 back, or more for a pick in the panel), sent as one message. */
    private void cycleRed(int d) {
        if (!b("edit")) {
            say(tk.translate("locked", str("owner")));
            return;
        }
        int v = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.step(i("red"), d);
        s.addProperty("red", v);
        say(dev.restjack.draconicascension.ui.RedstoneButton.said(dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.mode(v)));
        JsonObject m = new JsonObject();
        m.addProperty("d", d);
        send("red", m);
    }

    private Component summary(boolean fit) {
        if (!b("edit")) return StatusBox.paint(tk.translate("locked", str("owner")), StatusState.STOPPED);
        Component idle = io() ? controlIdle() : null; // #487: the Control's state first, as the tab and the panel
        if (idle != null) return idle;
        if (!io()) {
            int links = i("links");
            return links == 0 ? StatusBox.paint(tk.translate("st.no_links"), StatusState.WAITING)
                    : StatusBox.paint(tk.translate("st.relay"), StatusState.WORKING);
        }
        int bad = 0, prot = 0, held = 0;
        Component lone = null, vault = null;
        List<String> parts = new ArrayList<>();
        boolean[][] used = new boolean[4][2]; // #328: [type][direction], for the short Working line
        List<Integer> all = new ArrayList<>();
        for (int sd : order()) all.add(sd);
        for (int k = 0; k < threadCount(); k++) all.add(6 + k); // #189
        for (int t : TAB_ORDER) for (int sd : all) {
            if (!rowShown(sd) || !can(sd, t)) continue;
            int m = mode(sd, t);
            for (int d = 0; d < 2; d++) {
                if (!WeaveSides.has(m, d)) continue;
                JsonObject o = dir(sd, t, d);
                if (gb(o, "broken")) bad++;
                if (gb(o, "prot")) prot++; // #192
                if (gb(o, "held")) held++;
                String p = tk.translate("st.part", colourWord(gi(o, "c")), tk.translate("st.type." + TYPE_IDS[t]), dirName(d).getString()
                        .toLowerCase(Locale.ROOT)).getString();
                if (!parts.contains(p)) parts.add(p);
                used[t][d] = true;
                if (gb(o, "vblock")) vault = tk.translate("st.vault", p, tk.translate(d == WeaveSides.IN ? "vault.extract" : "vault.insert"));
                else if (lone == null && gb(o, "far")) lone = tk.translate("st.energy_far", p); // #228: energy is local now
                else if (lone == null && gb(o, "lone")) lone = tk.translate("st.lone", p, dirName(1 - d));
            }
        }
        if (bad > 0) return StatusBox.paint(tk.translate(dev.restjack.draconicascension.ui.Plural.key(prot >= bad ? "st.protected" : "st.stopped", bad), bad), StatusState.STOPPED);
        if (held > 0) return StatusBox.paint(tk.translate("st.held", held), StatusState.WAITING);
        if (parts.isEmpty()) return StatusBox.paint(tk.translate("st.off"), StatusState.WAITING);
        int links = i("links") == 0 && b("pair") ? 1 : i("links"); // #69: an In / Out pair in this I/O needs no link
        if (links == 0) return StatusBox.paint(tk.translate("st.no_links"), StatusState.WAITING);
        if (vault != null) return StatusBox.paint(vault, StatusState.WAITING); // the vault's own side setting blocks it
        if (lone != null) return StatusBox.paint(lone, StatusState.WAITING); // nothing on its colour to move to or from
        Component full = StatusBox.paint(tk.translate("st.working", String.join(" · ", parts)), StatusState.WORKING);
        if (!fit || dev.restjack.draconicascension.ui.UiFont.current().split(full, StatusBox.softTextW(W - 12)).size() <= 2) return full;
        List<String> brief = new ArrayList<>();
        for (int t : TAB_ORDER) {
            String ty = tk.translate("st.type." + TYPE_IDS[t]).getString();
            if (used[t][WeaveSides.IN] && used[t][WeaveSides.OUT]) brief.add(tk.translate("st.brief.both", ty).getString());
            else for (int d = 0; d < 2; d++)
                if (used[t][d]) brief.add(tk.translate("st.brief", ty, dirName(d).getString().toLowerCase(Locale.ROOT)).getString());
        }
        return StatusBox.paint(tk.translate("st.working", String.join(" · ", brief)), StatusState.WORKING);
    }

    private Component second() {
        // #239: a Relay's heading already reads "Links 6/8", so its second line only counts the network's crystals
        if (!io()) return tk.translate(dev.restjack.draconicascension.ui.Plural.key("sum.net.relay", i("net")), i("net"));
        Component net = tk.translate(dev.restjack.draconicascension.ui.Plural.key("sum.net", i("net")), i("links"), i("lmax"), i("net"));
        return Component.empty().append(net).append(" · ").append(tk.translate("sum.threads", threadCount(), i("rmax")).withStyle(value()));
    }

    // ------------------------------------------------------------------ list parts

    /** The six side rows' fill, names and the greyed "can't" line; a click on a row picks it. Strips and chips lie on top. */
    /** #195: the row's direction, an HD arrow and "In" / "Out". */
    private final class DirLabel extends GuiElement<DirLabel> implements BackgroundRender {
        private final java.util.function.IntSupplier dir;

        DirLabel(@NotNull GuiParent<?> parent, java.util.function.IntSupplier dir) {
            super(parent);
            this.dir = dir;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            boolean in = dir.getAsInt() == WeaveSides.IN;
            int col = Palette.BG.text();
            (in ? FlatButton.ARROW_DOWN : FlatButton.ARROW_UP).draw(r, xMin(), yMin(), col);
            r.drawString(dirName(dir.getAsInt()), xMin() + WeaveIoLayout.DIR_TEXT, yMin(), col, false);
        }
    }

    private final class SideRows extends GuiElement<SideRows> implements BackgroundRender {
        private double mx = -1, my = -1;

        SideRows(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                if (footAt(mx, my) && threadCount() == 0) return List.of(tk.translate("threads.none.net", i("rrange"))); // #285
                int sd = rowAt(mx, my);
                return sd < 0 ? List.of() : rowTip(sd);
            });
        }

        private int rowAt(double x, double y) {
            int k = placeAt(x, y);
            if (k < 0) return -1;
            int sd = slotRow(k);
            return isRow(sd) && rowShown(sd) ? sd : -1;
        }

        /** #285: the mouse is on the threads line. */
        private boolean footAt(double x, double y) {
            int k = placeAt(x, y);
            return k >= 0 && slotRow(k) == HEADER;
        }

        /** The list place under the mouse, or -1. */
        private int placeAt(double x, double y) {
            int k = (int) Math.floor((y - yMin()) / ROW);
            return !isMouseOver() || x < xMin() || x >= xMax() || k < 0 || k >= SHOWN ? -1 : k;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            int hover = rowAt(mouseX, mouseY);
            hoverRow = hover;
            FlatButton.rounded(r, xMin() - 1, yMin() - 1, xSize() + 2, ySize() + 2, ListColours.bg(), ListColours.edge()); // #201
            for (int k = 0; k < SHOWN; k++) {
                int sd = slotRow(k);
                double y = yMin() + k * ROW;
                if (sd == HEADER) { // #189: "Threads 2/4 · up to 8 blocks"
                    // #285: one line with its own room under a rule, clear of the list's bottom edge (the how-to is its tooltip)
                    r.rect(xMin() + 2, y + SideRowLayout.FOOT_RULE_Y, xSize() - 4, 1, ListColours.edge());
                    r.drawString(Texts.trim(r.font(), tk.translate("threads.head", threadCount(), i("rmax"), i("rrange")).getString(), (int) xSize() - 8),
                            xMin() + 4, y + SideRowLayout.FOOT_TEXT_Y, ListColours.text(), false);
                    continue;
                }
                if (sd == TAP_FACE) { // a Tap: the face its items and fluids use
                    r.drawString(Texts.trim(r.font(), tapFaceText().getString(), (int) xSize() - 8), xMin() + 4, y + 1, ListColours.text(), false);
                    if (type != REDSTONE) r.drawString(Texts.trim(r.font(), tk.translate("tap.face.pick").getString(), (int) xSize() - 8),
                            xMin() + 4, y + 10, ListColours.dim(), false);
                    continue;
                }
                if (!isRow(sd)) continue;
                boolean picked = sd == side, shown = rowShown(sd), gone = threadGone(sd);
                if (picked) {
                    r.rect(xMin(), y, xSize(), ROW, ListColours.picked());
                    r.rect(xMin(), y, 2, ROW, ListColours.pickedBar());
                } else if (sd == hover) r.rect(xMin(), y, xSize(), ROW, ListColours.hover());
                int text = picked ? ListColours.pickedText() : shown ? ListColours.text() : ListColours.dim();
                int dimc = picked ? ListColours.pickedDim() : ListColours.dim();
                if (thread(sd)) { // #189: "Furnace" over "top · 6 blocks"; red when its block is gone or replaced
                    r.drawString(Texts.trim(r.font(), rowName(sd).getString(), STRIP_X - 6), xMin() + 4, y + 1, gone ? 0xFFE04040 : text, false);
                    r.drawString(Texts.trim(r.font(), threadWhere(sd).getString(), STRIP_X - 6), xMin() + 4, y + 10, dimc, false);
                } else if (shown && !can(sd, type)) {
                    // one line: the side, then why it can't ("Empty", "Grass Block · no items"), both centred in the row
                    // #324: a line too long for the row ("Redstone Lamp · no items" in the pixel font) wraps: the block over "no items"
                    r.drawString(WeaveCard.targetName(sd).getString(), xMin() + 4, y + 5, text, false);
                    int room = WeaveIoLayout.cantRoom();
                    String line = shortCant(sd, type).getString();
                    if (SideRowLayout.cantLines(r.font().width(line), room, gs(sideObj(sd), "b").isEmpty()) == 1)
                        r.drawString(Texts.trim(r.font(), line, room), xMin() + STRIP_X, y + 5, dimc, false);
                    else {
                        // #350: a long name drops its first words ("Compact Energy Core"); the row tooltip has it in full
                        r.drawString(SideRowLayout.cantName(blockName(sideObj(sd)).getString(), room, r.font()::width), xMin() + STRIP_X,
                                y + SideRowLayout.TOP_Y, dimc, false);
                        r.drawString(Texts.trim(r.font(), tk.translate("row.no_type.under", typeWord(type)).getString(), room), xMin() + STRIP_X,
                                y + SideRowLayout.UNDER_Y, dimc, false);
                    }
                } else if (SideRowLayout.lines(false, type == REDSTONE, true, gs(sideObj(sd), "b").isEmpty()) == 1) {
                    // #289: one line on every Redstone row, picked or not (the block is in the row tooltip and the line
                    // under the list); #194: an empty side reads "Empty" on one line (under the strip on Redstone)
                    r.drawString(WeaveCard.targetName(sd).getString(), xMin() + 4, y + SideRowLayout.ONE_Y, text, false);
                    if (type != REDSTONE) r.drawString(tk.translate("row.empty").getString(), xMin() + STRIP_X, y + SideRowLayout.ONE_Y, dimc, false);
                } else {
                    r.drawString(WeaveCard.targetName(sd).getString(), xMin() + 4, y + SideRowLayout.TOP_Y, text, false);
                    r.drawString(Texts.trim(r.font(), blockName(sideObj(sd)).getString(), STRIP_X - 6), xMin() + 4, y + SideRowLayout.UNDER_Y, dimc, false);
                }
            }
            int n = rows().size();
            if (n > SHOWN) { // #201: a rounded thumb inside the list, only when it scrolls; darker under the mouse
                double h = Math.max(10, ySize() * SHOWN / (double) n), top = yMin() + 1 + (ySize() - 2 - h) * scroll / (double) (n - SHOWN);
                boolean over = isMouseOver() && mouseX >= xMax() - 6;
                FlatButton.rounded(r, xMax() - 5, top, 4, h, over ? ListColours.text() : ListColours.dim(), 0);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int sd = rowAt(mouseX, mouseY);
            if (sd < 0) return false;
            side = sd;
            closePopups();
            UiSounds.Client.click();
            return true;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (!isMouseOver() || rows().size() <= SHOWN) return false;
            scroll += scrollY > 0 ? -1 : 1;
            closePopups();
            return true;
        }
    }

    private List<Component> rowTip(int sd) {
        Component head = thread(sd) ? tk.translate("head.thread2", blockName(sideObj(sd)), threadWhere(sd))
                : Component.empty().append(WeaveCard.targetName(sd)).append(" · ").append(blockName(sideObj(sd)));
        List<Component> t = new ArrayList<>(List.of(head));
        if (threadGone(sd)) t.add(tk.translate("thread.gone").withStyle(ChatFormatting.RED));
        if (!can(sd, type)) t.add(cantText(sd, type).copy().withStyle(ChatFormatting.GRAY));
        else {
            int m = mode(sd, type);
            if (m == WeaveSides.OFF) t.add(tk.translate("row.off", WeaveCard.typeName(type)).withStyle(ChatFormatting.GRAY));
            for (int d = 0; d < 2; d++) {
                if (!WeaveSides.has(m, d)) continue;
                JsonObject o = dir(sd, type, d);
                t.add(Component.empty().append(dirWord(d)).append(" ").append(colourLabel(gi(o, "c"))).withStyle(value()));
            }
        }
        t.addAll(hints(KeyHints.of().click(HK + "hint.pick_side")));
        return t;
    }

    /** Network view: the colours in use (left; click one to name it) and the threads (right, #189; click one to pick it in the list). */
    /**
     * #214: a Relay's page (style guide 1b, the flat look): the heading with the link count, what a Relay does, and its
     * links in a flat list of 18 px rows (the linked crystal, how far, its name; red when the link can't carry), with
     * the range under it.
     * <p>
     * #239: the description and the range line wrap to as many lines as they need and the list moves down under the
     * description ({@link RelayLayout}); with taller text the list shows fewer rows and scrolls.
     */
    private final class RelayLinks extends GuiElement<RelayLinks> implements BackgroundRender {
        static final int HEAD_H = RelayLayout.HEAD_H, TEXT_Y = RelayLayout.TEXT_Y, RH = RelayLayout.RH;
        private int scroll, shown = RelayLayout.MAX_ROWS;

        RelayLinks(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(WeaveView.this::linksTip);
        }

        private List<JsonObject> links() {
            List<JsonObject> l = new ArrayList<>();
            if (s.has("lk")) for (JsonElement e : s.getAsJsonArray("lk")) l.add(e.getAsJsonObject());
            return l;
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double sx, double sy) {
            if (!isMouseOver()) return false;
            scroll = Math.max(0, Math.min(Math.max(0, links().size() - shown), scroll - (int) Math.signum(sy)));
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            double x = xMin(), y = yMin(), w = xSize();
            int text = FlatButton.text(true);
            r.drawString(tk.translate("links", i("links"), i("lmax")).getString(), x + 2, y + 4, text, false);
            r.rect(x, y + HEAD_H + 1, w, 1, FlatButton.divider());
            Component what = tk.translate("relay.what"), range = tk.translate("relay.range", i("range"));
            int descLines = r.font().split(what, (int) w - 4).size(), rangeLines = r.font().split(range, (int) w - 4).size();
            shown = RelayLayout.rows((int) ySize(), descLines, rangeLines);
            r.drawWordWrap(what, x + 2, y + TEXT_Y + 2, (int) w - 4, text);
            double by = y + RelayLayout.boxY(descLines), bh = RelayLayout.boxH(shown);
            FlatButton.rounded(r, x, by, w, bh, ListColours.bg(), ListColours.edge());
            List<JsonObject> l = links();
            int dim = ListColours.dim();
            if (l.isEmpty()) {
                r.drawString(tk.translate("links.none").getString(), x + 4, by + 1 + PointText.ROW_TEXT, ListColours.on(0xFFFFD040), false);
                r.drawWordWrap(tk.translate("relay.link_how"), x + 4, by + 1 + RH + 2, (int) w - 8, dim);
            } else {
                scroll = Math.max(0, Math.min(scroll, Math.max(0, l.size() - shown)));
                for (int k = 0; k < shown && scroll + k < l.size(); k++) {
                    JsonObject o = l.get(scroll + k);
                    double ry = by + 1 + k * RH, ty = ry + PointText.ROW_TEXT;
                    boolean ok = o.get("ok").getAsBoolean();
                    String b = o.get("b").getAsString(), n = o.get("n").getAsString();
                    String name = b.isEmpty() ? tk.translate(o.get("loaded").getAsBoolean() ? "links.gone" : "links.unloaded").getString()
                            : Component.translatable(b).getString();
                    int colour = ok ? ListColours.text() : ListColours.on(0xFFFF6060);
                    String far = tk.translate("relay.dist", o.get("d").getAsInt()).getString();
                    int fw = r.font().width(far);
                    PointText.drawTrim(r, name, x + 6, ty, 130, colour);
                    if (!n.isEmpty()) PointText.drawTrim(r, "\"" + n + "\"", x + 140, ty, w - 140 - fw - 12, dim);
                    r.drawString(far, x + w - 8 - fw, ty, dim, false);
                    if (k > 0) r.rect(x + 4, ry, w - 8, 1, (ListColours.edge() & 0xFFFFFF) | 0x40000000);
                }
                ScrollMark.drawFlat(r, x + w - 3, by + 1, RH, shown, l.size(), scroll);
            }
            r.drawWordWrap(range, x + 2, y + RelayLayout.rangeY(descLines, shown), (int) w - 4, dim); // #239: wraps, not trimmed
        }
    }

    private final class NetView extends GuiElement<NetView> implements BackgroundRender {
        static final int ROW_C = 10, ROW_K = 12, HEAD = 11;
        private double mx = -1, my = -1;
        private int scrollC, scrollK;

        NetView(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                int c = colourAt(mx, my);
                if (c >= 0) return channelTip(c);
                int k = threadAtMouse(mx, my);
                if (k >= 0) {
                    JsonObject o = sideObj(6 + k);
                    return withHints(List.of(tk.translate("head.thread2", blockName(o), threadWhere(6 + k)),
                            Component.literal(gs(o, "p")).withStyle(ChatFormatting.DARK_GRAY)), KeyHints.of().click(HK + "hint.edit_thread"));
                }
                return List.of();
            });
        }

        private double half() {
            return Math.floor((xSize() - 4) / 2);
        }

        /** The colours with any end on the network, in channel order. */
        private List<Integer> colours() {
            List<Integer> l = new ArrayList<>();
            for (int dye : WeaveLogic.ORDER) if (usedOnNet(dye) || channel(dye) > 0 || !channelName(dye).isEmpty()) l.add(dye);
            return l;
        }

        private int rowsC() {
            return (int) ((ySize() - HEAD - 2) / ROW_C);
        }

        private int rowsK() {
            return (int) ((ySize() - HEAD - 2) / ROW_K);
        }

        private int colourAt(double x, double y) {
            if (!isMouseOver() || x < xMin() || x >= xMin() + half()) return -1;
            int k = (int) Math.floor((y - yMin() - HEAD - 1) / ROW_C);
            List<Integer> l = colours();
            return k >= 0 && k < rowsC() && k + scrollC < l.size() ? l.get(k + scrollC) : -1;
        }

        private int threadAtMouse(double x, double y) {
            double x0 = xMin() + half() + 4;
            if (!isMouseOver() || x < x0 || x >= xMax()) return -1;
            int k = (int) Math.floor((y - yMin() - HEAD - 1) / ROW_K);
            return k >= 0 && k < rowsK() && k + scrollK < threadCount() ? k + scrollK : -1;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            double hw = half(), x0 = xMin(), x1 = xMin() + hw + 4;
            FlatButton.rounded(r, x0, yMin(), hw, ySize(), ListColours.bg(), ListColours.edge()); // #201
            FlatButton.rounded(r, x1, yMin(), hw, ySize(), ListColours.bg(), ListColours.edge());
            r.drawString(Texts.trim(r.font(), tk.translate("net.colours").getString(), (int) hw - 6), x0 + 3, yMin() + 2, ListColours.dim(), false);
            r.drawString(Texts.trim(r.font(), tk.translate("net.threads", threadCount(), i("rmax")).getString(), (int) hw - 6), x1 + 3, yMin() + 2, ListColours.dim(), false);
            // colours
            List<Integer> cols = colours();
            scrollC = Math.clamp(scrollC, 0, Math.max(0, cols.size() - rowsC()));
            int hc = colourAt(mouseX, mouseY);
            if (cols.isEmpty()) wrap(r, tk.translate("net.none").getString(), x0 + 3, yMin() + HEAD + 2, (int) hw - 6);
            for (int k = 0; k < rowsC() && k + scrollC < cols.size(); k++) {
                int dye = cols.get(k + scrollC);
                double y = yMin() + HEAD + 1 + k * ROW_C;
                boolean picked = dye == naming;
                if (picked) {
                    r.rect(x0 + 1, y, hw - 2, ROW_C, ListColours.picked());
                    r.rect(x0 + 1, y, 2, ROW_C, ListColours.pickedBar());
                } else if (dye == hc) r.rect(x0 + 1, y, hw - 2, ROW_C, ListColours.hover());
                FlatButton.rounded(r, x0 + 4, y + 1, 7, 7, 0xFF000000 | dyeRgb(dye), FlatButton.darker(0xFF000000 | dyeRgb(dye)));
                String v = colourUse(dye);
                int vw = r.font().width(v);
                r.drawString(v, x0 + hw - 3 - vw, y + 1, picked ? ListColours.pickedDim() : ListColours.value(), false);
                String name = channelName(dye).isEmpty() ? WeaveCard.colourName(dye).getString() : channelName(dye);
                r.drawString(Texts.trim(r.font(), name, (int) (hw - 20 - vw)), x0 + 13, y + 1, picked ? ListColours.pickedText() : ListColours.text(), false);
            }
            // #189: the threads
            int nt = threadCount();
            scrollK = Math.clamp(scrollK, 0, Math.max(0, nt - rowsK()));
            int hk = threadAtMouse(mouseX, mouseY);
            if (nt == 0) wrap(r, tk.translate("threads.none.net", i("rrange")).getString(), x1 + 3, yMin() + HEAD + 2, (int) hw - 6);
            for (int k = 0; k < rowsK() && k + scrollK < nt; k++) {
                int idx = k + scrollK, row = 6 + idx;
                double y = yMin() + HEAD + 1 + k * ROW_K;
                boolean picked = row == side;
                if (picked) {
                    r.rect(x1 + 1, y, hw - 2, ROW_K, ListColours.picked());
                    r.rect(x1 + 1, y, 2, ROW_K, ListColours.pickedBar());
                } else if (idx == hk) r.rect(x1 + 1, y, hw - 2, ROW_K, ListColours.hover());
                int first = -1;
                String mode = "";
                for (int t : TAB_ORDER) if (first < 0 && mode(row, t) != WeaveSides.OFF) {
                    int d = WeaveSides.hasIn(mode(row, t)) ? WeaveSides.IN : WeaveSides.OUT;
                    first = gi(dir(row, t, d), "c");
                    mode = tk.translate("st.part", colourWord(first), tk.translate("st.type." + TYPE_IDS[t]), dirName(d).getString().toLowerCase(Locale.ROOT)).getString();
                }
                if (first >= 0) FlatButton.rounded(r, x1 + 4, y + 2, 7, 7, 0xFF000000 | dyeRgb(first), FlatButton.darker(0xFF000000 | dyeRgb(first)));
                if (mode.isEmpty()) mode = tk.translate("off").getString();
                int mw = Math.min(r.font().width(mode), (int) (hw / 2));
                r.drawString(Texts.trim(r.font(), mode, mw), x1 + hw - 3 - mw, y + 2, picked ? ListColours.pickedDim() : ListColours.value(), false);
                String what = blockName(sideObj(row)).getString();
                r.drawString(Texts.trim(r.font(), what, (int) (hw - 20 - mw)), x1 + 13, y + 2, threadGone(row) ? 0xFFE04040 : picked ? ListColours.pickedText() : ListColours.text(), false);
            }
        }

        /** Text wrapped to {@code w}, as many lines as fit (#187: the old empty text was cut off). */
        private void wrap(GuiRender r, String text, double x, double y, int w) {
            List<FormattedCharSequence> lines = r.font().split(Component.literal(text), w);
            for (int k = 0; k < lines.size() && y + k * 10 + 9 <= yMax(); k++) r.drawString(lines.get(k), (float) x, (float) (y + k * 10), ListColours.dim(), false);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int c = colourAt(mouseX, mouseY);
            if (c >= 0) {
                nameColour(c);
                if (naming >= 0) openSettings(); // the name box is in Settings
                UiSounds.Client.click();
                return true;
            }
            int k = threadAtMouse(mouseX, mouseY);
            if (k < 0) return false;
            side = 6 + k; // #189: pick the thread in the list
            netView = false;
            showRow(side);
            closePopups();
            UiSounds.Client.click();
            return true;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (!isMouseOver()) return false;
            int d = scrollY > 0 ? -1 : 1;
            if (mouseX < xMin() + half()) scrollC += d;
            else scrollK += d;
            return true;
        }
    }

    /** "redstone 15 · items": what a colour carries on the network. */
    private String colourUse(int dye) {
        boolean red = false, item = false, fluid = false, energy = false;
        if (s.has("use")) for (JsonElement e : s.getAsJsonArray("use")) {
            JsonObject u = e.getAsJsonObject();
            if (u.get("c").getAsInt() != dye) continue;
            switch (u.get("k").getAsString()) {
                case WeaveCard.ITEM -> item = true;
                case WeaveCard.FLUID -> fluid = true;
                case WeaveCard.ENERGY -> energy = true;
                default -> red = true;
            }
        }
        List<String> l = new ArrayList<>();
        if (red) l.add(tk.translate("use.red", channel(dye)).getString());
        if (item) l.add(tk.translate("st.type.items").getString());
        if (fluid) l.add(tk.translate("st.type.fluids").getString());
        if (energy) l.add(tk.translate("st.type.energy").getString());
        return String.join(" · ", l);
    }

    private List<Component> channelTip(int dye) {
        List<Component> tip = new ArrayList<>(List.of(colourLabel(dye).copy().withStyle(ChatFormatting.GOLD)));
        if (channel(dye) > 0) tip.add(tk.translate("channel.value", channel(dye)).withStyle(value()));
        if (s.has("use")) for (boolean out : new boolean[]{false, true}) {
            List<Component> who = new ArrayList<>();
            for (var e : s.getAsJsonArray("use")) {
                JsonObject u = e.getAsJsonObject();
                if (u.get("c").getAsInt() != dye || u.get("o").getAsBoolean() != out) continue;
                String b = u.get("b").getAsString();
                MutableComponent n = b.isEmpty() ? tk.translate("nothing") : Component.translatable(b);
                n = tk.translate("use.kind", n, tk.translate("st.type." + switch (u.get("k").getAsString()) {
                    case WeaveCard.ITEM -> "items";
                    case WeaveCard.FLUID -> "fluids";
                    case WeaveCard.ENERGY -> "energy";
                    default -> TYPE_IDS[REDSTONE];
                }));
                if (u.get("w").getAsBoolean()) n = tk.translate("use.wireless", n);
                if (u.get("h").getAsBoolean()) n = tk.translate("use.here", n);
                who.add(n);
            }
            if (who.isEmpty()) continue;
            MutableComponent line = tk.translate(out ? "use.takes" : "use.sends").withStyle(out ? ChatFormatting.GOLD : ChatFormatting.AQUA);
            for (int k = 0; k < who.size() && k < 6; k++) line.append(k == 0 ? " " : ", ").append(who.get(k));
            if (who.size() > 6) line.append(tk.translate("use.more", who.size() - 6));
            tip.add(line);
        }
        tip.add(tk.translate("channel.info").withStyle(ChatFormatting.GRAY));
        tip.addAll(hints(KeyHints.of().click(HK + "hint.name_colour")));
        return tip;
    }

    /** The Speed window's four rows: the speed and "64 items / 10 ticks · 128 items/s"; one click picks and closes. */
    private final class SpeedList extends GuiElement<SpeedList> implements BackgroundRender {
        static final int ROW_S = 12;
        private double mx = -1, my = -1;

        SpeedList(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                int k = at(mx, my);
                if (k < 0) return List.of();
                List<Component> t = new ArrayList<>(List.of(speedName(k), tk.translate("speed." + WeaveSides.SPEED_KEYS[k] + ".info").withStyle(ChatFormatting.GRAY)));
                if (capped(k)) t.add(tk.translate("thread.speed_cap").withStyle(ChatFormatting.GOLD));
                return t;
            });
        }

        /** #189: a thread moves at most at the server's thread speed (Half by default): the faster rows are greyed. */
        private boolean capped(int k) {
            return popTgt != null && popTgt.thread() && k < i("tspeed");
        }

        private int at(double x, double y) {
            int k = (int) Math.floor((y - yMin()) / ROW_S);
            return isMouseOver() && k >= 0 && k < WeaveSides.SPEEDS ? k : -1;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            int hover = at(mouseX, mouseY), cur = WeaveSides.speed(gi(data(popTgt), "sp"));
            r.borderRect(xMin(), yMin(), xSize(), ySize(), 1, ListColours.bg(), ListColours.edge());
            for (int k = 0; k < WeaveSides.SPEEDS; k++) {
                double y = yMin() + k * ROW_S;
                boolean picked = k == cur;
                if (picked) {
                    r.rect(xMin() + 1, y + 1, xSize() - 2, ROW_S - 1, ListColours.picked());
                    r.rect(xMin() + 1, y + 1, 2, ROW_S - 1, ListColours.pickedBar());
                } else if (k == hover) r.rect(xMin() + 1, y + 1, xSize() - 2, ROW_S - 1, ListColours.hover());
                r.drawString(speedName(k).getString(), xMin() + 5, y + 2, picked ? ListColours.pickedText() : capped(k) ? ListColours.dim() : ListColours.text(), false);
                String rate = rateFull(popTgt == null ? ITEMS : popTgt.type, k).getString();
                int w = r.font().width(rate);
                r.drawString(rate, xMax() - 4 - w, y + 2, picked ? ListColours.pickedDim() : ListColours.dim(), false);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int k = at(mouseX, mouseY);
            if (k < 0) return false;
            if (capped(k)) return true;
            Tgt t = popTgt;
            speedPop.close();
            sendTo(t, "sp", m -> m.addProperty("v", k));
            UiSounds.Client.click();
            return true;
        }
    }

    /** The Filter window's nine sunken slots: an item's icon, or "@" / "#" for a mod or tag; right-click one to remove it. */
    private final class FilterSlots extends GuiElement<FilterSlots> implements BackgroundRender {
        static final int SLOT = 14;
        private double mx = -1, my = -1;

        FilterSlots(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                int k = slotAt(mx, my);
                List<String> f = filterOf(data(popTgt));
                if (k < 0) return List.of();
                if (k >= f.size()) return List.of(tk.translate("fslot.empty"), tk.translate("fslot.empty.info2").withStyle(ChatFormatting.GRAY));
                return withHints(List.of(FilterEditor.describe(f.get(k), FilterList.ITEMS)), KeyHints.of().rightClick(HK + "hint.remove_entry"));
            });
        }

        private int slotAt(double x, double y) {
            if (!isMouseOver()) return -1;
            int k = (int) Math.floor((x - xMin()) / SLOT);
            return k >= 0 && k < WeaveLogic.CARD_FILTER_MAX ? k : -1;
        }

        private ItemStack icon(String entry) {
            Identifier id = Identifier.tryParse(entry);
            if (id == null || entry.startsWith("@") || entry.startsWith("#")) return ItemStack.EMPTY;
            var item = BuiltInRegistries.ITEM.getOptional(id);
            if (item.isPresent() && item.get() != net.minecraft.world.item.Items.AIR) return new ItemStack(item.get());
            var fl = BuiltInRegistries.FLUID.getOptional(id);
            return fl.map(f -> new ItemStack(f.getBucket())).orElse(ItemStack.EMPTY);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            List<String> f = filterOf(data(popTgt));
            int hover = slotAt(mouseX, mouseY);
            for (int k = 0; k < WeaveLogic.CARD_FILTER_MAX; k++) {
                double x = xMin() + k * SLOT;
                // #187: sunken slots in the theme's slot colours (they were white boxes)
                r.shadedRect(x, yMin(), SLOT - 1, SLOT, 1, Palette.Slot.accentDark(), Palette.Slot.accentLight(), Palette.Slot.fill());
                if (k == hover) r.rect(x + 1, yMin() + 1, SLOT - 3, SLOT - 2, 0x40FFFFFF);
                if (k >= f.size()) continue;
                ItemStack st = icon(f.get(k));
                if (!st.isEmpty()) r.renderItem(st, x + 0.5, yMin() + 1, 12);
                else {
                    String t = f.get(k).startsWith("#") ? "#" : f.get(k).startsWith("@") ? "@" : "?";
                    r.drawString(t, x + (SLOT - 1 - r.font().width(t)) / 2.0, yMin() + 3, Palette.Slot.text(), false);
                }
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int k = slotAt(mouseX, mouseY);
            if (k < 0) return false;
            if (button == 1 && k < filterOf(data(popTgt)).size()) {
                sendTo(popTgt, "fdel", m -> m.addProperty("k", k));
                UiSounds.Client.click();
            }
            return true;
        }
    }
}

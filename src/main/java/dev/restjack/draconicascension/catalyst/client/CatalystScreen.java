package dev.restjack.draconicascension.catalyst.client;

import static dev.restjack.draconicascension.gadget.client.GadgetView.good;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneOutputPicker;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.catalyst.CatalystBlock;
import dev.restjack.draconicascension.catalyst.CatalystLogic;
import dev.restjack.draconicascension.catalyst.CatalystTile;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Crystal Network Monitor screen (the Crystal Catalyst before #113), Brandon's Core modular GUI like the Field Crystal
 * and Fusion Conductor: DE energy bar (whole network), four view buttons (Graph, Crystals,
 * Machines, Alerts) and the only-problems filter (on the key row, #257); side column (#86): redstone output, Locate the selected crystal,
 * Settings (theme, Show flows in the world), Info; a totals box and a status box that shows the selected crystal. Crystal and machine rows have the Locate eye
 * (#91). Rates are OP/t only (owner, #113: the per-second toggle is gone). State is the snapshot JSON from CatalystNet, asked
 * for once a second while open. 298 x 236 (with the side column fits 320 x 240).
 * <p>
 * #211: the flat look (STYLE-GUIDE 1b): word tabs, a flat Only-problems switch, a key row (column heads with units, or
 * the graph's legend), two-line list rows, a details box (network totals, or the picked crystal) and a soft status box
 * that stays on every tab (line 1 the state, line 2 the counts).
 */
final class CatalystScreen extends DaScreen {
    private final View view;
    private int poll;

    CatalystScreen(BlockPos pos) {
        this(new View(pos));
    }

    private CatalystScreen(View view) {
        super(view);
        this.view = view;
        getModularGui().setGuiTitle(Component.translatable("block.draconicascension.crystal_catalyst"));
    }

    @Override
    public void tick() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !(mc.level.getBlockEntity(view.pos) instanceof CatalystTile)
                || mc.player.distanceToSqr(view.pos.getCenter()) > 15 * 15) {
            onClose();
            return;
        }
        super.tick();
        if (++poll >= 20) {
            poll = 0;
            CatalystClient.send(view.pos, "get");
        }
    }

    void receive(BlockPos pos, JsonObject msg) {
        if (pos.equals(view.pos)) view.receive(msg);
    }

    // ====================================================================================================== the GUI

    private static final class View implements GuiProvider {
        private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.crystal_catalyst");
        /** #211: list rows are two lines (a name over a dim line: where it is, or what feeds it), 20 px. */
        private static final int W = 298, H = 236, ROW = 20;
        /** #211 layout: tabs, key row, list / graph frame, details box, status box. */
        private static final int TAB_Y = 16, KEY_Y = 35, FRAME_Y = 47, FRAME_H = 107, DETAIL_Y = 157, DETAIL_H = 44, STATUS_Y = 205;
        private static final String[] TABS = {"graph", "nodes", "machines", "alerts"};
        /** Graph and row accents (dark-theme values; text on the list goes through {@code ListColours.on}, #177). */
        private static final int GOOD = 0xFF5FD38A, LOW = 0xFFE3B341, BAD = 0xFFE0585A, GREY = 0xFF777777, LINK = 0xFF2F9E4F, DASH = 0xFFC8FFD2,
                VALUE = 0xFF7FE8DE, TOUCH = 0xFF8A8F96;
        /** Remembered for the session. */
        private static int tab;
        private static boolean problemsOnly;
        /** Right end of a row: the Locate eye (10 px) and its gap. */
        private static final int EYE = 12;
        /** #257: the only-problems switch at the key row's right end: 12 px (an 8 px glyph). */
        static final int FILTER = 12;

        private final BlockPos pos;
        private JsonObject s;
        private boolean loaded;
        private int selected = -1;
        private List<CatalystLogic.Alert> alerts = List.of();
        private Set<Integer> problemNodes = Set.of();
        private CatalystLogic.Totals totals = new CatalystLogic.Totals(0, 0, 0, 0);
        private int[] columns = new int[0];
        private GuiList<Integer> list;
        private Component flash;
        private long flashUntil;

        View(BlockPos pos) {
            this.pos = pos;
            JsonObject cached = CatalystClient.LATEST.get(pos);
            s = cached != null ? cached : empty();
            if (cached != null) digest();
        }

        private static JsonObject empty() {
            JsonObject o = new JsonObject();
            o.add("n", new JsonArray());
            o.add("l", new JsonArray());
            o.add("mach", new JsonArray());
            o.addProperty("rs", 0);
            return o;
        }

        // -------------------------------------------------------------------------------------- build

        @Override
        public GuiElement<?> createRootElement(ModularGui gui) {
            GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
            GuiTexture bg = new GuiTexture(root.getContentElement(), BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
            Constraints.bind(bg, root.getContentElement());
            return root;
        }

        @Override
        public void buildGui(ModularGui gui) {
            gui.initStandardGui(W, H);
            GuiElement<?> root = gui.getRoot();
            TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

            // #86 / #100: title only in the header; Redstone output, Locate, Settings and Info in the side column
            SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
            SidePanel.pair(settings, info);
            SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
            side.button(icon(() -> "red_" + red()), this::redTip, () -> cycleRedstone(1), () -> cycleRedstone(-1));
            side.toggle(() -> FieldCrystalClient.TEX.get(LocateButton.ICON), () -> LocateButton.isOn(selectedPos()), this::locateTip, this::locateSelected);
            side.settings(settings::isOpen, settings::toggle);
            side.info(info::isOpen, info::toggle);

            // Energy bar: the whole network (core + every crystal buffer)
            var bar = TOOLKIT.createEnergyBar(root, null);
            bar.bar().setEnergy(() -> totals.stored()).setCapacity(() -> Math.max(1L, totals.capacity()));
            place(bar.container(), root, 5, TAB_Y, 14, FRAME_Y + FRAME_H - TAB_Y);

            // #211: word tabs (flat); the Alerts tab carries its count
            Font font = dev.restjack.draconicascension.ui.UiFont.current();
            int tx = 24;
            for (int i = 0; i < TABS.length; i++) {
                int t = i;
                int tw = font.width(TOOLKIT.translate("tab." + TABS[t]).getString() + (t == 3 ? " 00" : "")) + 10;
                GuiButton b = FlatButton.tab(root, () -> tabLabel(t), () -> FlatButton.ON).setToggleMode(() -> tab == t).onPress(() -> setTab(t))
                        .setTooltip(() -> List.of(TOOLKIT.translate("tab." + TABS[t]), TOOLKIT.translate("tab." + TABS[t] + ".info").withStyle(ChatFormatting.GRAY)));
                place(b, root, tx, TAB_Y, tw, 15);
                tx += tw + 2;
            }
            // #211: the key row: column heads with units on the lists, the legend on the graph
            int inner = W - 24 - 5 - 6 - 2;
            place(new KeyRow(root), root, 25, KEY_Y, inner, 9);
            // only problems: a view filter, a flat icon switch (blue while on) at the right end of the key row, over the
            // rows' eye column (#257: out of the tab row, #112: no toggles there); 2 px from the tabs and from the list
            place(FlatButton.icon(root, () -> FlatButton.hdSprite("funnel")).onPress(this::toggleProblems).setToggleMode(() -> problemsOnly)
                    .setTooltip(() -> tip("problems", problemsOnly)), root, W - 5 - FILTER, TAB_Y + 15 + 2, FILTER, FILTER);

            // Main panel: graph or list, a flat box and a flat scroll bar
            GuiElement<?> frame = FlatButton.box(root);
            place(frame, root, 24, FRAME_Y, W - 24 - 5 - 6, FRAME_H);
            Graph graph = new Graph(frame);
            Constraints.bind(graph, frame, 1);
            graph.setEnabled(() -> tab == 0);
            list = new GuiList<Integer>(frame).setDisplayBuilder((parent, key) -> new Row(parent, key)).setItemSpacing(0);
            Constraints.bind(list, frame, 1);
            list.setEnabled(() -> tab != 0);
            new GuiText(frame, this::emptyLine).setTextColour(ListColours::dim).setShadow(false)
                    .setEnabled(() -> tab != 0 && list.getList().isEmpty())
                    .constrain(LEFT, match(frame.get(LEFT))).constrain(RIGHT, match(frame.get(RIGHT)))
                    .constrain(TOP, relative(frame.get(TOP), 6)).constrain(HEIGHT, literal(9));
            var scroll = FlatButton.scrollBar(root, Axis.Y);
            scroll.container().constrain(TOP, match(frame.get(TOP))).constrain(BOTTOM, match(frame.get(BOTTOM)))
                    .constrain(LEFT, relative(frame.get(RIGHT), 1)).constrain(WIDTH, literal(5));
            scroll.container().setEnabled(() -> tab != 0);
            scroll.slider().setSliderState(list.scrollState()).setScrollableElement(list);

            // Details: the network totals, or the picked crystal (one line each, wrapped, never cut)
            GuiElement<?> detail = FlatButton.box(root);
            place(detail, root, 24, DETAIL_Y, W - 29, DETAIL_H);
            place(new Lines(detail, this::detailLines, ListColours::text, 4, 10), detail, 4, 3, W - 37, DETAIL_H - 4);

            // Status box (#211: soft, on every tab): line 1 the state (a click's message for 2 s), line 2 the counts
            GuiElement<?> status = new SoftStatus(root);
            place(status, root, 5, STATUS_Y, W - 10, 24);
            place(new Lines(status, this::statusLines, Palette.SubItem::text, 2, 10), status, 6, 3, W - 19, 20);

            // last: the Settings and Info windows lie over everything
            GuiElement<?> sb = settings.attach(TOOLKIT, root, 200, SidePanel.TITLE + 13 + 2 * SidePanel.ROW + 4, this::say);
            SidePanel.flatHeading(sb, 0, 0, 190, Component.translatable("ui.draconicascension.side.look"));
            SidePanel.flatThemeRow(sb, 0, 13, this::say);
            SidePanel.flatToggleRow(sb, 0, 13 + SidePanel.ROW, () -> CatalystClient.overlayOn(pos), this::toggleOverlay,
                    TOOLKIT.translate("toggle.overlay"), this::overlayTip);
            info.info(TOOLKIT, root, 240, 120, () -> {
                List<Component> tip = infoTip();
                return tip.subList(1, tip.size());
            }, Palette.BG::text, this::say);

            CatalystClient.send(pos, "get");
            refreshList();
        }

        private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
            e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                    .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
            return e;
        }

        private static Supplier<Material> icon(Supplier<String> name) {
            return () -> {
                String n = name.get();
                return FieldCrystalClient.TEX.get(n.contains("/") ? n : "catalyst/" + n);
            };
        }

        // -------------------------------------------------------------------------------------- state

        void receive(JsonObject msg) {
            s = msg;
            loaded = true;
            digest();
            if (selected >= CatalystLogic.nodes(s).size()) selected = -1;
            refreshList();
        }

        private void digest() {
            alerts = CatalystLogic.alerts(s);
            totals = CatalystLogic.totals(s);
            columns = CatalystLogic.columns(s);
            Set<Integer> p = new HashSet<>();
            for (var a : alerts) if (a.severity() >= CatalystLogic.WARN || a.key().equals("unloaded")) p.add(a.node());
            problemNodes = p;
        }

        private void refreshList() {
            if (list == null) return;
            List<Integer> keys = new ArrayList<>();
            if (tab == 1) {
                JsonArray nodes = CatalystLogic.nodes(s);
                for (int i = 0; i < nodes.size(); i++) {
                    String k = CatalystLogic.kind(nodes.get(i).getAsJsonObject());
                    if (k.equals(CatalystLogic.OTHER)) continue;
                    if (problemsOnly && !problemNodes.contains(i)) continue;
                    keys.add(i);
                }
            } else if (tab == 2) {
                JsonArray m = CatalystLogic.machines(s);
                for (int i = 0; i < m.size(); i++) {
                    if (problemsOnly && m.get(i).getAsJsonObject().get("s").getAsInt() == CatalystLogic.OK) continue;
                    keys.add(i);
                }
            } else if (tab == 3) {
                for (int i = 0; i < alerts.size(); i++) keys.add(i);
            }
            if (!keys.equals(list.getList())) {
                list.getList().clear();
                list.getList().addAll(keys);
                list.markDirty();
            }
        }

        private void say(String key, Object... args) {
            say(TOOLKIT.translate("msg." + key, args));
        }

        private void say(Component c) {
            flash = c;
            flashUntil = System.currentTimeMillis() + StatusBox.FLASH_MS; // #159: the shared timer
        }

        private void click() {
            UiSounds.Client.click();
        }

        private void setTab(int t) {
            tab = t;
            say("tab", TOOLKIT.translate("tab." + TABS[t]));
            if (list != null) list.getList().clear(); // rows are rebuilt: Alerts rows are two lines tall
            refreshList();
        }

        private void toggleOverlay() {
            boolean on = CatalystClient.toggleOverlay(pos);
            say(on ? "overlay_on" : "overlay_off");
        }

        /** The selected crystal's position, or null (nothing selected, or a limited view). */
        private BlockPos selectedPos() {
            JsonArray nodes = CatalystLogic.nodes(s);
            if (selected < 0 || selected >= nodes.size()) return null;
            return at(nodes.get(selected).getAsJsonObject());
        }

        private static BlockPos at(JsonObject o) {
            JsonArray p = o.has("p") ? o.getAsJsonArray("p") : null;
            return p == null || p.size() < 3 ? null : new BlockPos(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt());
        }

        /** Locate (#91) the selected crystal: 30 s, click again to stop, waypoint in chat. */
        private void locateSelected() {
            if (!loaded) {
                say(ScreenKit.loading());
                return;
            }
            BlockPos p = selectedPos();
            if (p == null) {
                say("locate_none");
                return;
            }
            say(LocateButton.click(pos, p, Component.literal(name(CatalystLogic.node(s, selected)))));
        }

        /** Locate a crystal or machine from its row's eye. */
        private void locate(BlockPos p, String name) {
            if (p != null) say(LocateButton.click(pos, p, Component.literal(name)));
        }

        private List<Component> locateTip() {
            BlockPos p = selectedPos();
            Component line = p == null ? TOOLKIT.translate("locate.none").withStyle(ChatFormatting.GRAY)
                    : TOOLKIT.translate("locate.selected", name(CatalystLogic.node(s, selected))).withStyle(ChatFormatting.LIGHT_PURPLE);
            return LocateButton.tooltip(LocateButton.isOn(p), line);
        }

        private List<Component> overlayTip() {
            List<Component> t = new ArrayList<>(tip("overlay", CatalystClient.overlayOn(pos)));
            t.addAll(ScreenKit.hints(KeyHints.of().click("screen.draconicascension.crystal_catalyst.toggle.overlay.hint")));
            return t;
        }

        private void toggleProblems() {
            problemsOnly = !problemsOnly;
            say(problemsOnly ? "problems_on" : "problems_off");
            refreshList();
        }

        private int red() {
            return s.has("rs") ? CatalystLogic.OUTPUT.load(s.get("rs").getAsInt()) : 0;
        }

        private void cycleRedstone(int d) {
            if (!loaded) {
                say(ScreenKit.loading());
                return;
            }
            if (s.has("edit") && !s.get("edit").getAsBoolean()) {
                say("locked");
                return;
            }
            int v = CatalystLogic.OUTPUT.step(red(), d);
            s.addProperty("rs", v);
            say(RedstoneOutputPicker.said(CatalystLogic.OUTPUT.option(v)));
            JsonObject m = new JsonObject();
            m.addProperty("a", "red");
            m.addProperty("d", d);
            CatalystClient.send(pos, m);
        }

        private void select(int node) {
            selected = node;
        }

        // -------------------------------------------------------------------------------------- text

        private List<Component> tip(String key, boolean on) {
            return List.of(TOOLKIT.translate("toggle." + key),
                    StatusBox.word(TOOLKIT.translate(on ? "on" : "off"), StatusState.on(on)),
                    TOOLKIT.translate("toggle." + key + ".info").withStyle(ChatFormatting.GRAY));
        }

        /** The shared redstone output tooltip (#148), with the comparator note. */
        private List<Component> redTip() {
            return RedstoneOutputPicker.tooltip(CatalystLogic.OUTPUT.option(red()), TOOLKIT.translate("toggle.red.info"));
        }

        private List<Component> infoTip() {
            List<Component> t = new ArrayList<>(List.of(Component.translatable("block.draconicascension.crystal_catalyst"),
                    Component.translatable("tooltip.draconicascension.crystal_catalyst.what").withStyle(ChatFormatting.GRAY),
                    TOOLKIT.translate("info.flow").withStyle(ChatFormatting.GRAY),
                    TOOLKIT.translate("info.comparator").withStyle(ChatFormatting.GRAY)));
            // #211: the redstone output and the click hint moved here from the status box (they are settings and help, not state)
            if (loaded) t.add(TOOLKIT.translate("sum.red", RedstoneOutputPicker.word(CatalystLogic.OUTPUT.option(red())),
                    s.has("cmp") ? s.get("cmp").getAsInt() : 0).withStyle(ChatFormatting.GRAY));
            t.add(TOOLKIT.translate("sum.hint").withStyle(ChatFormatting.GRAY));
            t.add(TOOLKIT.translate("key.info").withStyle(ChatFormatting.GRAY));
            t.addAll(ScreenKit.panelHints(CatalystBlock.USE_HINTS)); // #242: shown in the Info window, not a tooltip
            return t;
        }

        /** #243: a machine's state word for its tooltip: the state's icon and colour, grey when it is no state (Idle). */
        private static Component machineStateText(int st) {
            StatusState ms = CatalystLogic.machineState(st);
            MutableComponent w = TOOLKIT.translate("state." + st);
            return ms == null ? w.withStyle(ChatFormatting.GRAY) : StatusBox.paint(w, ms);
        }

        /** #211: a tab's word; the Alerts tab adds how many warnings and problems there are, in amber. */
        private Component tabLabel(int t) {
            MutableComponent c = TOOLKIT.translate("tab." + TABS[t]);
            long n = t == 3 && loaded ? CatalystLogic.warnings(s) : 0;
            if (n > 0) c.append(Component.literal(" " + n).withColor(ListColours.on(LOW) & 0xFFFFFF));
            return c;
        }

        private Component emptyLine() {
            if (!loaded) return TOOLKIT.translate("loading");
            if (CatalystLogic.isLimited(s)) return TOOLKIT.translate("empty.limited");
            return TOOLKIT.translate(tab == 3 ? "empty.alerts" : problemsOnly ? "empty.problems" : "empty.list");
        }

        /** A rate, OP/t only (#99, #113). */
        private static String flow(long opt) {
            return (opt < 0 ? "-" : "") + NumberFormat.opt(Math.abs(opt));
        }

        private static String amount(long op) {
            return NumberFormat.shortNum(Math.max(0, op));
        }

        /** #211: the details box: the picked crystal's lines, else the network totals (one line each, so nothing wraps into a cut). */
        private List<Component> detailLines() {
            if (!loaded) return List.of(TOOLKIT.translate("loading"));
            if (selected >= 0 && selected < CatalystLogic.nodes(s).size()) return nodeLines(selected, true);
            long net = totals.net();
            MutableComponent n = Component.literal((net > 0 ? "+" : "") + flow(net)).withColor(ListColours.on(net >= 0 ? GOOD : BAD) & 0xFFFFFF);
            String when = net == 0 || totals.secondsLeft() < 0 ? "-" : NumberFormat.duration(totals.secondsLeft());
            return List.of(TOOLKIT.translate("tot.stored", amount(totals.stored()), amount(totals.capacity()), (int) Math.round(totals.fill() * 100)),
                    TOOLKIT.translate("tot.flow", flow(totals.in()), flow(totals.out())),
                    TOOLKIT.translate("tot.net", n, TOOLKIT.translate(net >= 0 ? "tot.full" : "tot.empty"), when));
        }

        /** #211: line 1 the state (or a click's message for 2 s, wrapped over both lines when long), line 2 the counts. */
        private List<Component> statusLines() {
            if (flash != null && System.currentTimeMillis() < flashUntil) return List.of(flash);
            if (!loaded) return List.of(TOOLKIT.translate("loading"));
            return List.of(headLine(), countsLine());
        }

        /** The state colour of the status box's tint (-1 while loading). */
        private int statusRgb() {
            return loaded ? StatusBox.argb(CatalystLogic.statusState(s)) & 0xFFFFFF : -1;
        }

        /** The selected crystal's lines for the graph and row tooltips, empty lines left out. */
        private List<Component> nodeLines(int i) {
            return nodeLines(i, false);
        }

        /** The crystal's lines; {@code panel}: for the details box (list colours, #242), else for a tooltip. */
        private List<Component> nodeLines(int i, boolean panel) {
            List<Component> l = new ArrayList<>();
            for (int line = 0; line < 4; line++) {
                Component c = nodeLine(i, line, panel);
                if (!c.getString().isEmpty()) l.add(c);
            }
            return l;
        }

        /**
         * Status line 1 (#101, #211): the state with its icon. Not linked: says so; problems: "✖ 1 problem · 2 warnings" in
         * red; warnings only: "⌛ 2 warnings" in amber (a warning is never red); none: "✔ Working". Jade has its own line.
         */
        private Component headLine() {
            StatusState state = CatalystLogic.statusState(s);
            if (CatalystLogic.ownLinks(s) == 0) return StatusBox.paint(TOOLKIT.translate("sum.no_link"), state);
            long bad = CatalystLogic.isLimited(s) ? (s.has("nb") ? s.get("nb").getAsLong() : 0)
                    : alerts.stream().filter(a -> a.severity() >= CatalystLogic.BAD).count();
            long warns = Math.max(0, CatalystLogic.warnings(s) - bad);
            if (bad > 0) {
                MutableComponent c = Component.empty().append(count("problems", bad));
                if (warns > 0) c.append(" · ").append(count("warnings", warns));
                return StatusBox.paint(c, StatusState.STOPPED);
            }
            if (warns > 0) return StatusBox.paint(count("warnings", warns), StatusState.WAITING);
            return StatusBox.paint(Component.translatable(StatusState.WORKING.key()), StatusState.WORKING);
        }

        /** Status line 2 (#211): the counts (the header is the title only); a cut-off network says so instead. */
        private Component countsLine() {
            if (!CatalystLogic.isLimited(s) && s.has("trunc") && s.get("trunc").getAsBoolean()) return TOOLKIT.translate("sum.trunc", s.get("cap").getAsInt());
            int crystals = CatalystLogic.isLimited(s) ? s.get("nn").getAsInt() : Math.max(0, CatalystLogic.nodes(s).size() - 1);
            int machines = CatalystLogic.isLimited(s) ? s.get("nm").getAsInt() : CatalystLogic.machines(s).size();
            return TOOLKIT.translate("sum.counts", count("crystals", crystals), count("machines", machines));
        }

        /** "1 crystal" / "3 crystals" (#160). */
        private Component count(String noun, long n) {
            return TOOLKIT.translate(CatalystLogic.countKey(noun, n), n);
        }

        private Component nodeLine(int i, int line, boolean panel) {
            JsonObject n = CatalystLogic.node(s, i);
            String k = CatalystLogic.kind(n);
            switch (line) {
                case 0: {
                    // #242: in the details box the name takes the box's text colour and the position its grey (were
                    // WHITE / GRAY, made for the dark tooltip, so they near vanished on the light theme)
                    MutableComponent c = Component.literal(name(n));
                    MutableComponent at = Component.literal("  " + CatalystLogic.pos(n));
                    c.append(panel ? at.withColor(ListColours.dim() & 0xFFFFFF) : at.withStyle(ChatFormatting.GRAY));
                    return panel ? c : c.withStyle(ChatFormatting.WHITE);
                }
                case 1: {
                    if (k.equals(CatalystLogic.UNLOADED)) return TOOLKIT.translate("node.unloaded");
                    if (k.equals(CatalystLogic.CAT)) return TOOLKIT.translate("node.cat");
                    MutableComponent c = TOOLKIT.translate("node.charge", (int) Math.round(CatalystLogic.fill(n) * 100),
                            amount(n.get("e").getAsLong()), amount(n.get("m").getAsLong()));
                    if (n.has("links")) c.append("  ").append(TOOLKIT.translate("node.links", n.get("links").getAsInt(), n.get("max").getAsInt(), n.get("range").getAsInt()));
                    return c;
                }
                case 2: {
                    if (k.equals(CatalystLogic.UNLOADED) || k.equals(CatalystLogic.CAT)) return Component.empty();
                    if (k.equals(CatalystLogic.CORE)) return TOOLKIT.translate("node.core", n.get("tier").getAsInt());
                    return TOOLKIT.translate("node.flow", flow(CatalystLogic.linkIn(s, i)), flow(CatalystLogic.linkOut(s, i)));
                }
                default: {
                    // line 4: what this kind of crystal does beyond its links (own line so nothing gets cut)
                    if (k.equals(CatalystLogic.IO) && n.has("ext")) {
                        long ext = n.get("ext").getAsLong();
                        String on = n.has("on") ? I18n.get(n.get("on").getAsString()) : "?";
                        return TOOLKIT.translate(ext >= 0 ? "node.from_block" : "node.to_block", flow(Math.abs(ext)), on);
                    }
                    if (k.equals(CatalystLogic.FIELD)) return TOOLKIT.translate("node.field",
                            n.get("powered").getAsInt(), n.get("found").getAsInt(), n.get("limit").getAsInt(), flow(n.get("per").getAsLong()));
                    if (k.equals(CatalystLogic.WARD)) return TOOLKIT.translate("node.ward", n.get("chunks").getAsInt(), flow(n.get("draw").getAsLong()));
                    if (k.equals(CatalystLogic.WIRELESS)) {
                        long count = CatalystLogic.machines(s).asList().stream().filter(e -> e.getAsJsonObject().get("via").getAsInt() == i).count();
                        return TOOLKIT.translate("node.wireless", count);
                    }
                    return Component.empty();
                }
            }
        }

        private static String name(JsonObject n) {
            String k = CatalystLogic.kind(n);
            if (k.equals(CatalystLogic.UNLOADED)) return I18n.get("screen.draconicascension.crystal_catalyst.kind.unl");
            if (k.equals(CatalystLogic.CORE)) return I18n.get("screen.draconicascension.crystal_catalyst.kind.core");
            return n.has("name") ? I18n.get(n.get("name").getAsString()) : k;
        }

        /** Short full-size graph label for a node's kind. */
        private static String kindTag(JsonObject n) {
            return I18n.get("screen.draconicascension.crystal_catalyst.tag." + CatalystLogic.kind(n));
        }

        private static String machineName(JsonObject m) {
            return m.has("k") ? I18n.get(m.get("k").getAsString()) : I18n.get("screen.draconicascension.crystal_catalyst.kind.unl");
        }

        private static int fillColour(double f) {
            return f < 0.2 ? BAD : f < 0.5 ? LOW : GOOD;
        }

        private static int nodeColour(JsonObject n) {
            String k = CatalystLogic.kind(n);
            if (k.equals(CatalystLogic.UNLOADED)) return GREY;
            if (k.equals(CatalystLogic.CORE)) return 0xFFFF8A2A;
            if (k.equals(CatalystLogic.CAT)) return GOOD;
            if (k.equals(CatalystLogic.FIELD)) return 0xFF2FD6C8;
            if (k.equals(CatalystLogic.WARD)) return 0xFFFF6FB0;
            int t = n.has("tier") ? n.get("tier").getAsInt() : 0;
            return dev.restjack.draconicascension.ui.TierColours.argb(t); // #251: the shared tier palette
        }

        private static String fit(Font font, String text, int width) {
            return Texts.trim(font, text, width);
        }

        /**
         * Text lines at full size: each wrapped to the width while they all fit in {@code max} lines; otherwise one line
         * each, trimmed (only long names from other mods get there, and their rows / nodes have the full name in the tooltip).
         */
        private static void drawLines(GuiRender render, List<Component> text, double x, double y, int width, int max, double step, int colour) {
            Font font = render.font();
            List<FormattedCharSequence> out = new ArrayList<>();
            for (Component c : text) {
                List<FormattedCharSequence> parts = font.split(c, width);
                out.addAll(parts.isEmpty() ? List.of(FormattedCharSequence.EMPTY) : parts);
            }
            if (out.size() > max) {
                out.clear();
                for (Component c : text) out.add(font.width(c) <= width ? c.getVisualOrderText() : trim(font, c, width));
            }
            for (int i = 0; i < out.size() && i < max; i++) render.drawString(out.get(i), x, y + i * step, colour, false);
        }

        private static FormattedCharSequence trim(Font font, Component c, int width) {
            Component tail = Component.literal("...").setStyle(c.getStyle());
            FormattedText head = font.getSplitter().headByWidth(c, width - font.width(tail), c.getStyle());
            return Language.getInstance().getVisualOrder(FormattedText.composite(head, tail));
        }

        /** A box of text lines drawn by {@link #drawLines}. */
        private static final class Lines extends GuiElement<Lines> implements BackgroundRender {
            private final Supplier<List<Component>> text;
            private final IntSupplier colour;
            private final int max;
            private final double step;

            Lines(@NotNull GuiParent<?> parent, Supplier<List<Component>> text, IntSupplier colour, int max, double step) {
                super(parent);
                this.text = text;
                this.colour = colour;
                this.max = max;
                this.step = step;
            }

            @Override
            public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
                drawLines(render, text.get(), xMin(), yMin(), (int) xSize(), max, step, colour.getAsInt());
            }
        }

        // -------------------------------------------------------------------------------------- #211: key row, status

        /** Crystal row columns from the row's left, {@code w} wide (eye taken off): name end, charge, in, out (right edges). */
        private static double[] crystalCols(double w) {
            double out = w - 3, in = out - 50, pct = in - 46; // heads "In OP/t" / "Out OP/t" fit their column in the pixel font
            return new double[]{pct - 30, pct, in, out};
        }

        /** Machine row columns: name end, gets (right edge), state (left edge). */
        private static double[] machineCols(double w) {
            double state = w - 3 - 64, gets = state - 6; // #243: 64 px, room for the state's icon in front of the word
            return new double[]{gets - 44, gets, state};
        }

        private static final String K = "screen.draconicascension.crystal_catalyst.";

        /**
         * #211: the row over the box. On a list: the column heads with their units, lined up with the rows. On the graph:
         * a legend (link, touching, not loaded, charge bar); the tooltip says the rest (thickness, the running dot).
         * On Alerts: what the icons mean.
         */
        private final class KeyRow extends GuiElement<KeyRow> implements BackgroundRender {
            KeyRow(@NotNull GuiParent<?> parent) {
                super(parent);
                setTooltip(this::tip);
                setTooltipDelay(5);
            }

            private List<Component> tip() {
                if (tab != 0) return List.of();
                return List.of(TOOLKIT.translate("key.title"), TOOLKIT.translate("key.info").withStyle(ChatFormatting.GRAY));
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                Font font = r.font();
                double x = xMin(), y = yMin(), w = xSize() - EYE;
                int dim = ListColours.dim(), text = Palette.BG.text();
                switch (tab) {
                    case 0 -> {
                        double px = x + 1;
                        px = sample(r, font, px, y, I18n.get(K + "key.power"), 0, text);
                        px = sample(r, font, px, y, I18n.get(K + "key.touch"), 1, text);
                        px = sample(r, font, px, y, I18n.get(K + "key.unl"), 2, text);
                        sample(r, font, px, y, I18n.get(K + "key.charge"), 3, text);
                    }
                    case 1 -> {
                        double[] c = crystalCols(w);
                        r.drawString(I18n.get(K + "head.crystal"), x + 12, y, dim, false);
                        right(r, font, I18n.get(K + "head.charge"), x + c[1], y, dim);
                        right(r, font, I18n.get(K + "head.in"), x + c[2], y, dim);
                        right(r, font, I18n.get(K + "head.out"), x + c[3], y, dim);
                    }
                    case 2 -> {
                        double[] c = machineCols(w);
                        r.drawString(I18n.get(K + "head.machine"), x + 12, y, dim, false);
                        right(r, font, I18n.get(K + "head.gets"), x + c[1], y, dim);
                        r.drawString(I18n.get(K + "head.state"), x + c[2], y, dim, false);
                    }
                    default -> {
                        double px = x + 2;
                        for (StatusState st : new StatusState[]{StatusState.STOPPED, StatusState.WAITING}) {
                            r.drawString(StatusBox.icon(st), px, y, StatusBox.argb(st), false);
                            px += font.width(StatusBox.icon(st)) + 2;
                            String word = I18n.get(K + (st == StatusState.STOPPED ? "key.problem" : "key.warning"));
                            r.drawString(word, px, y, dim, false);
                            px += font.width(word) + 10;
                        }
                        r.rect(px, y + 1, 6, 6, GREY);
                        r.drawString(I18n.get(K + "key.note"), px + 9, y, dim, false);
                    }
                }
            }

            private void right(GuiRender r, Font font, String t, double rightEdge, double y, int colour) {
                r.drawString(t, rightEdge - font.width(t), y, colour, false);
            }

            /** One legend entry: a 10 px sample, then its word; returns where the next one starts. */
            private double sample(GuiRender r, Font font, double x, double y, String word, int kind, int text) {
                double my = y + 4;
                switch (kind) {
                    case 0 -> r.rect(x, my - 1, 10, 2, LINK);
                    case 1 -> dashed(r, x, my, x + 10, my, TOUCH, 3, 3);
                    case 2 -> dashed(r, x, my, x + 10, my, GREY, 1, 3);
                    default -> {
                        r.rect(x, my, 10, 1.5, 0xFF333333);
                        r.rect(x, my, 7, 1.5, GOOD);
                    }
                }
                r.drawString(word, x + 13, y, text, false);
                return x + 13 + font.width(word) + 10;
            }
        }

        /** The status box as a soft panel (#211, like the Weave screens): tinted by the state, a thin bar in its colour. */
        private final class SoftStatus extends GuiElement<SoftStatus> implements BackgroundRender {
            SoftStatus(@NotNull GuiParent<?> parent) {
                super(parent);
                setTooltip(() -> {
                    List<Component> t = new ArrayList<>(List.of(Component.translatable("screen.draconicascension.gadget.status")));
                    t.addAll(statusLines());
                    return t;
                });
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                StatusBox.soft(r, xMin(), yMin(), xSize(), ySize(), statusRgb());
            }
        }

        // -------------------------------------------------------------------------------------- graph view

        /**
         * Every crystal the walk reached, in columns by link distance from where power comes in. Line thickness = OP/t
         * on that link; a bright dot runs the way it flows. Small bar under each node = charge. Click to select.
         */
        private final class Graph extends GuiElement<Graph> implements BackgroundRender {
            private int hover = -1;

            Graph(@NotNull GuiParent<?> parent) {
                super(parent);
                setTooltip(this::tip);
                setTooltipDelay(5);
            }

            private double[][] layout() {
                JsonArray nodes = CatalystLogic.nodes(s);
                int n = nodes.size(), maxCol = 0;
                for (int c : columns) maxCol = Math.max(maxCol, c);
                int[] perCol = new int[maxCol + 1], seen = new int[maxCol + 1];
                for (int i = 0; i < n && i < columns.length; i++) perCol[columns[i]]++;
                double[][] xy = new double[n][];
                double padX = 14, padY = 10, w = xSize() - 2 * padX, h = ySize() - 2 * padY - 8;
                for (int i = 0; i < n && i < columns.length; i++) {
                    int c = columns[i];
                    double x = xMin() + padX + (maxCol == 0 ? w / 2 : w * c / maxCol);
                    double y = yMin() + padY + (perCol[c] == 1 ? h / 2 : h * seen[c] / (perCol[c] - 1));
                    seen[c]++;
                    xy[i] = new double[]{x, y};
                }
                return xy;
            }

            @Override
            public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
                if (!loaded) return;
                JsonArray nodes = CatalystLogic.nodes(s);
                if (nodes.size() != columns.length) return;
                double[][] xy = layout();
                long max = 1;
                for (JsonElement e : s.getAsJsonArray("l")) max = Math.max(max, Math.abs(e.getAsJsonArray().get(2).getAsLong()));
                double time = (System.currentTimeMillis() % 100000) / 1000.0;

                if (s.has("fl")) for (JsonElement e : s.getAsJsonArray("fl")) {
                    JsonArray f = e.getAsJsonArray();
                    double[] a = xy[f.get(0).getAsInt()], b = xy[f.get(1).getAsInt()];
                    dashed(render, a[0], a[1], b[0], b[1], TOUCH, 3, 3);
                }
                for (JsonElement e : s.getAsJsonArray("l")) {
                    JsonArray l = e.getAsJsonArray();
                    int a = l.get(0).getAsInt(), b = l.get(1).getAsInt();
                    long f = l.get(2).getAsLong();
                    double[] p = f >= 0 ? xy[a] : xy[b], q = f >= 0 ? xy[b] : xy[a];
                    boolean dim = problemsOnly && !problemNodes.contains(a) && !problemNodes.contains(b);
                    boolean unl = CatalystLogic.kind(nodes.get(a).getAsJsonObject()).equals(CatalystLogic.UNLOADED)
                            || CatalystLogic.kind(nodes.get(b).getAsJsonObject()).equals(CatalystLogic.UNLOADED);
                    double share = Math.sqrt(Math.abs(f) / (double) max);
                    int col = unl ? GREY : f == 0 ? 0xFF2A4A33 : LINK;
                    if (dim) col = (col & 0xFFFFFF) | 0x50000000;
                    if (unl) dashed(render, p[0], p[1], q[0], q[1], col, 1, 3); // #211: dotted, so it reads apart from Touching
                    else line(render, p[0], p[1], q[0], q[1], f == 0 ? 1 : 1 + 3 * share, col);
                    if (f != 0 && !unl && !dim) {
                        double u = (time * (0.3 + 1.2 * share)) % 1.0;
                        double x = p[0] + (q[0] - p[0]) * u, y = p[1] + (q[1] - p[1]) * u;
                        render.rect(x - 1.5, y - 1.5, 3, 3, DASH);
                    }
                }
                hover = -1;
                Font font = render.font();
                for (int i = 0; i < nodes.size(); i++) {
                    JsonObject n = nodes.get(i).getAsJsonObject();
                    String k = CatalystLogic.kind(n);
                    double x = xy[i][0], y = xy[i][1];
                    boolean dim = problemsOnly && !problemNodes.contains(i);
                    int size = k.equals(CatalystLogic.CORE) ? 9 : 7;
                    if (isMouseOver() && Math.abs(mouseX - x) <= 6 && Math.abs(mouseY - y) <= 6) hover = i;
                    int edge = nodeColour(n), fillC = k.equals(CatalystLogic.IO) ? (n.has("out") && n.get("out").getAsBoolean() ? 0xFFFFB347 : 0xFF4FA3FF) : ListColours.bg(); // #242: was a fixed near-black
                    if (dim) {
                        edge = (edge & 0xFFFFFF) | 0x60000000;
                        fillC = (fillC & 0xFFFFFF) | 0x60000000;
                    }
                    if (i == selected || i == hover) render.rect(x - size / 2.0 - 2, y - size / 2.0 - 2, size + 4, size + 4, i == selected ? FlatButton.ON : ListColours.text());
                    render.borderRect(x - size / 2.0, y - size / 2.0, size, size, 1.5, fillC, edge);
                    if (k.equals(CatalystLogic.WIRELESS)) render.rect(x - 1, y - 1, 2, 2, edge);
                    if (CatalystLogic.counts(n) && !dim) {
                        double f = CatalystLogic.fill(n);
                        render.rect(x - 6, y + size / 2.0 + 1.5, 12, 1.5, 0xFF333333);
                        render.rect(x - 6, y + size / 2.0 + 1.5, 12 * f, 1.5, fillColour(f));
                    }
                    int worst = -1;
                    for (var a : alerts) if (a.node() == i) worst = Math.max(worst, a.severity());
                    if (worst >= CatalystLogic.WARN && !dim) render.rect(x + size / 2.0, y - size / 2.0 - 2, 2.5, 2.5, worst == CatalystLogic.BAD ? BAD : LOW);
                }
                // short kind tags ("Relay", "Field"...) at full size, only when every tag fits between the columns;
                // the full name is always in the node's tooltip and the status box
                if (nodes.size() <= 14) {
                    int maxCol = 0, widest = 0, tallest = 1;
                    for (int c : columns) maxCol = Math.max(maxCol, c);
                    int[] perCol = new int[maxCol + 1];
                    for (int c : columns) tallest = Math.max(tallest, ++perCol[c]);
                    String[] tags = new String[nodes.size()];
                    for (int i = 0; i < tags.length; i++) {
                        tags[i] = kindTag(nodes.get(i).getAsJsonObject());
                        widest = Math.max(widest, font.width(tags[i]));
                    }
                    double room = maxCol == 0 ? xSize() : (xSize() - 28) / maxCol - 4;
                    double gap = tallest <= 1 ? 99 : (ySize() - 28) / (tallest - 1);
                    // #208: tags lie on a small backing in the box colour, so link lines don't cross them, and stay inside the box
                    if (widest <= room && gap >= 18) for (int i = 0; i < tags.length; i++) {
                        int tw = font.width(tags[i]);
                        double lx = Math.max(xMin() + 2, Math.min(xMax() - 2 - tw, xy[i][0] - tw / 2.0)), ly = xy[i][1] + 7;
                        render.rect(lx - 1, ly - 1, tw + 2, 10, ListColours.bg());
                        render.drawString(tags[i], lx, ly,
                                problemsOnly && !problemNodes.contains(i) ? 0x60000000 | (ListColours.text() & 0xFFFFFF) : ListColours.text(), false);
                    }
                }
            }

            private List<Component> tip() {
                if (hover < 0 || !loaded) return List.of();
                List<Component> t = new ArrayList<>();
                for (Component c : nodeLines(hover)) t.add(t.isEmpty() ? c : c.copy().withStyle(ChatFormatting.GRAY));
                for (var a : alerts) if (a.node() == hover) t.add(alertText(a));
                return t;
            }

            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
                if (!isMouseOver() || button != 0) return false;
                if (!loaded) {
                    say(ScreenKit.loading());
                    click();
                    return true;
                }
                select(hover);
                if (hover >= 0) say("selected", name(CatalystLogic.node(s, hover)));
                else say("deselected");
                click();
                return true;
            }
        }

        /**
         * A line as one rotated rectangle. (It used to be one small square per pixel, thousands of draws per frame on a
         * big network, which tanked FPS.) GuiRender rounds rect corners to whole units, so widths are whole numbers.
         */
        private static void line(GuiRender render, double x1, double y1, double x2, double y2, double w, int col) {
            double dx = x2 - x1, dy = y2 - y1, len = Math.sqrt(dx * dx + dy * dy);
            if (len < 0.5) return;
            int wi = Math.max(1, (int) Math.round(w));
            var pose = render.pose();
            pose.pushPose();
            pose.translate(x1, y1, 0);
            pose.mulPose(com.mojang.math.Axis.ZP.rotation((float) Math.atan2(dy, dx)));
            render.rect(0, -(wi / 2), Math.ceil(len), wi, col);
            pose.popPose();
        }

        /** Dashed line ({@code on} px drawn, {@code off} px gap; 1 / 3 is dotted): one rotated rectangle per dash. */
        private static void dashed(GuiRender render, double x1, double y1, double x2, double y2, int col, int on, int off) {
            double dx = x2 - x1, dy = y2 - y1, len = Math.sqrt(dx * dx + dy * dy);
            if (len < 0.5) return;
            var pose = render.pose();
            pose.pushPose();
            pose.translate(x1, y1, 0);
            pose.mulPose(com.mojang.math.Axis.ZP.rotation((float) Math.atan2(dy, dx)));
            for (int s = 0; s < len; s += on + off) render.rect(s, 0, Math.min(on, Math.ceil(len - s)), 1, col);
            pose.popPose();
        }

        /** The alert's words, no colour: "Relay 2: Empty". */
        private MutableComponent alertWords(CatalystLogic.Alert a) {
            Object[] args = a.args().clone();
            for (int i = 0; i < args.length; i++) if (args[i] instanceof String str && str.contains(".")) args[i] = I18n.get(str);
            MutableComponent where = a.node() >= 0 ? Component.literal(name(CatalystLogic.node(s, a.node())) + ": ") : Component.empty();
            return where.append(TOOLKIT.translate("alert." + a.key(), args));
        }

        /** The alert for its tooltip: problems and warnings with their state's icon and colour (#102), notes grey. */
        private Component alertText(CatalystLogic.Alert a) {
            StatusState st = CatalystLogic.alertState(a.severity());
            return st == null ? alertWords(a).withStyle(ChatFormatting.GRAY) : StatusBox.paint(alertWords(a), st);
        }

        // -------------------------------------------------------------------------------------- list rows

        /**
         * One row of the Crystals, Machines or Alerts view, drawn by hand. Click selects the crystal it belongs to; the
         * eye at the right end of a crystal or machine row is Locate (#91).
         */
        private final class Row extends GuiElement<Row> implements BackgroundRender {
            private final int key;
            private double mx;

            Row(@NotNull GuiParent<?> parent, int key) {
                super(parent);
                this.key = key;
                constrain(HEIGHT, literal(ROW)); // #211: every row two lines
                setTooltip(this::tip);
                setTooltipDelay(5);
            }

            private int node() {
                if (tab == 1) return key;
                if (tab == 2) {
                    JsonArray m = CatalystLogic.machines(s);
                    return key < m.size() ? m.get(key).getAsJsonObject().get("via").getAsInt() : -1;
                }
                return key < alerts.size() ? alerts.get(key).node() : -1;
            }

            /** The block this row's eye locates (a crystal or a machine), or null (Alerts rows, unloaded, the Monitor). */
            private BlockPos target() {
                if (tab == 1) {
                    JsonArray nodes = CatalystLogic.nodes(s);
                    if (key >= nodes.size()) return null;
                    JsonObject n = nodes.get(key).getAsJsonObject();
                    return CatalystLogic.kind(n).equals(CatalystLogic.CAT) ? null : at(n);
                }
                if (tab == 2) {
                    JsonArray ms = CatalystLogic.machines(s);
                    return key < ms.size() ? at(ms.get(key).getAsJsonObject()) : null;
                }
                return null;
            }

            private String targetName() {
                if (tab == 1) return name(CatalystLogic.node(s, key));
                return machineName(CatalystLogic.machines(s).get(key).getAsJsonObject());
            }

            private boolean onEye(double x) {
                return tab != 3 && x >= xMax() - EYE;
            }

            private List<Component> tip() {
                if (!loaded) return List.of();
                if (tab == 3 && key < alerts.size()) return List.of(alertText(alerts.get(key)));
                if (onEye(mx)) {
                    BlockPos p = target();
                    return p == null ? List.of() : LocateButton.tooltip(LocateButton.isOn(p), Component.literal(targetName()).withStyle(ChatFormatting.AQUA));
                }
                if (tab == 2) {
                    JsonArray ms = CatalystLogic.machines(s);
                    if (key >= ms.size()) return List.of();
                    JsonObject m = ms.get(key).getAsJsonObject();
                    JsonArray p = m.getAsJsonArray("p");
                    int via = m.get("via").getAsInt();
                    return List.of(Component.literal(machineName(m)).withStyle(ChatFormatting.AQUA),
                            TOOLKIT.translate("tip.at", p.get(0).getAsInt() + " " + p.get(1).getAsInt() + " " + p.get(2).getAsInt()).withStyle(ChatFormatting.GRAY),
                            TOOLKIT.translate("tip.via", via >= 0 && via < CatalystLogic.nodes(s).size() ? name(CatalystLogic.node(s, via)) : "?").withStyle(ChatFormatting.GRAY),
                            TOOLKIT.translate("tip.machine", flow(m.get("f").getAsLong()), flow(m.get("cap").getAsLong())).withStyle(ChatFormatting.GRAY),
                            machineStateText(m.get("s").getAsInt()));
                }
                int n = node();
                if (n < 0) return List.of();
                List<Component> t = new ArrayList<>();
                for (Component c : nodeLines(n)) t.add(t.isEmpty() ? c : c.copy().withStyle(ChatFormatting.GRAY));
                return t;
            }

            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
                if (!isMouseOver() || button != 0) return false;
                if (!loaded) {
                    say(ScreenKit.loading());
                    click();
                    return true;
                }
                if (onEye(mouseX) && target() != null) {
                    locate(target(), targetName());
                    click();
                    return true;
                }
                int n = node();
                select(n);
                if (n >= 0) say("selected", name(CatalystLogic.node(s, n)));
                else say("deselected");
                click();
                return true;
            }

            @Override
            public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
                if (!loaded) return;
                mx = mouseX;
                Font font = render.font();
                double x = xMin(), y = yMin(), w = xSize();
                // #211: the picked row lavender with a green bar on its left (style guide 1b "Lists"); hover a light tint
                picked = node() == selected && selected >= 0;
                if (picked) {
                    render.rect(x, y, w, ySize(), ListColours.picked());
                    render.rect(x, y + 1, 2, ySize() - 2, ListColours.pickedBar());
                } else if (isMouseOver()) render.rect(x, y, w, ySize(), ListColours.hover());
                if (tab == 1) crystalRow(render, font, x, y, w - EYE);
                else if (tab == 2) machineRow(render, font, x, y, w - EYE);
                else alertRow(render, font, x, y, w);
                if (tab != 3) {
                    BlockPos p = target();
                    LocateButton.drawEye(render, x + w - 11, y + 1, LocateButton.isOn(p), isMouseOver() && onEye(mouseX), p != null);
                }
            }

            private boolean picked;

            private int text() {
                return picked ? ListColours.pickedText() : ListColours.text();
            }

            private int dim() {
                return picked ? ListColours.pickedDim() : ListColours.dim();
            }

            /** An accent on this row: readable on the list box in both themes, and on the light picked fill. */
            private int accent(int colour) {
                return picked ? ListColours.on(colour, false) : ListColours.on(colour);
            }

            /**
             * #207: name over a dim second line with where the crystal is, so two crystals of one kind read apart; charge,
             * in and out on the first line under the key row's heads. Unloaded: "Not loaded" once (no repeat on the right).
             */
            private void crystalRow(GuiRender render, Font font, double x, double y, double w) {
                JsonArray nodes = CatalystLogic.nodes(s);
                if (key >= nodes.size()) return;
                JsonObject n = nodes.get(key).getAsJsonObject();
                render.rect(x + 3, y + 2, 6, 6, nodeColour(n));
                double[] c = crystalCols(w);
                String k = CatalystLogic.kind(n);
                boolean unl = k.equals(CatalystLogic.UNLOADED), cat = k.equals(CatalystLogic.CAT);
                double nameEnd = unl || cat ? x + w - 3 : x + c[0] - 4;
                render.drawString(fit(font, name(n), (int) (nameEnd - x - 12)), x + 12, y + 1, unl ? dim() : text(), false);
                String where = CatalystLogic.pos(n);
                if (cat) where = where + " · " + I18n.get("screen.draconicascension.crystal_catalyst.row.cat");
                render.drawString(fit(font, where, (int) (w - 15)), x + 12, y + 10, dim(), false);
                if (unl || cat) return;
                double f = CatalystLogic.fill(n);
                String pct = NumberFormat.percent(f * 100);
                render.drawString(pct, x + c[1] - font.width(pct), y + 1, accent(fillColour(f)), false);
                String in = shortFlow(CatalystLogic.linkIn(s, key)), out = shortFlow(CatalystLogic.linkOut(s, key));
                render.drawString(in, x + c[2] - font.width(in), y + 1, accent(VALUE), false);
                render.drawString(out, x + c[3] - font.width(out), y + 1, accent(VALUE), false);
            }

            /** #211: machine name and what it gets and its state; the second line names the crystal that feeds it. */
            private void machineRow(GuiRender render, Font font, double x, double y, double w) {
                JsonArray ms = CatalystLogic.machines(s);
                if (key >= ms.size()) return;
                JsonObject m = ms.get(key).getAsJsonObject();
                int st = m.get("s").getAsInt();
                String state = I18n.get("screen.draconicascension.crystal_catalyst.state." + st);
                // #243: a state word has its state's icon in front (never colour alone, #102); Idle / Unloaded stay grey
                StatusState mst = CatalystLogic.machineState(st);
                if (mst != null) state = StatusBox.prefixed(state, mst);
                double[] c = machineCols(w);
                int via = m.get("via").getAsInt();
                boolean hasVia = via >= 0 && via < CatalystLogic.nodes(s).size();
                if (hasVia) render.rect(x + 3, y + 2, 6, 6, nodeColour(CatalystLogic.node(s, via)));
                render.drawString(fit(font, machineName(m), (int) (c[0] - 16)), x + 12, y + 1, text(), false);
                String gets = shortFlow(m.get("f").getAsLong());
                render.drawString(gets, x + c[1] - font.width(gets), y + 1, accent(VALUE), false);
                render.drawString(fit(font, state, (int) (w - 3 - c[2])), x + c[2], y + 1, mst == null ? dim() : accent(StatusBox.onList(mst)), false);
                if (hasVia) {
                    String line = I18n.get("screen.draconicascension.crystal_catalyst.row.via", name(CatalystLogic.node(s, via)));
                    render.drawString(fit(font, line, (int) (w - 15)), x + 12, y + 10, dim(), false);
                }
            }

            private void alertRow(GuiRender render, Font font, double x, double y, double w) {
                if (key >= alerts.size()) return;
                CatalystLogic.Alert a = alerts.get(key);
                // #102: a problem or warning shows its state's icon (cross, hourglass) in its colour; a note a grey square
                StatusState st = CatalystLogic.alertState(a.severity());
                if (st == null) render.rect(x + 3, y + 2, 6, 6, GREY);
                else render.drawString(StatusBox.icon(st), x + 2, y + 1, StatusBox.argb(st), false);
                // two lines; only a very long crystal name from another mod can still need the "..." (full text in the tooltip)
                String t = alertWords(a).getString();
                int tw = (int) (w - 15);
                var lines = font.getSplitter().splitLines(t, tw, net.minecraft.network.chat.Style.EMPTY);
                String first = lines.isEmpty() ? t : lines.get(0).getString();
                String rest = lines.size() < 2 ? "" : t.substring(Math.min(t.length(), first.length())).strip();
                render.drawString(first, x + 12, y + 1, text(), false);
                if (!rest.isEmpty()) render.drawString(fit(font, rest, tw), x + 12, y + 10, text(), false);
            }

            private String shortFlow(long v) {
                return NumberFormat.shortNum(Math.abs(v));
            }
        }
    }
}

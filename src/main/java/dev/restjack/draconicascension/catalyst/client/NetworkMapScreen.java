package dev.restjack.draconicascension.catalyst.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.catalyst.CatalystLogic;
import dev.restjack.draconicascension.catalyst.NetworkMapText;
import dev.restjack.draconicascension.catalyst.MapFrame;
import dev.restjack.draconicascension.catalyst.NetworkMap;
import dev.restjack.draconicascension.catalyst.NetworkMapNet;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.ui.DaScreen;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiFont;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * The Network Map (#10 slice 3), opened from the Portal Tablet's Map button. Flat look (style guide 1b), 298 x 236 with
 * the side column. Left: your and your team's loaded Crystal Network Monitors, grouped by dimension, each with its state
 * icon, charge and warnings. Right: the picked Monitor's network seen from above (X right, Z down): crystals by kind,
 * links as lines as thick as their OP/t with a dot running the way power flows, the chunks its crystals stand in and
 * the chunks its Ward Crystals cover shaded, warnings marked; the wheel zooms at the mouse, drag pans, Fit shows it all.
 * The Warnings tab lists the Monitor's alerts and the link warnings. Under the map a stats card: the picked crystal
 * (kind, charge, in / out, range), or the network's totals. Side column: Locate (the picked crystal, else the Monitor),
 * Settings (theme), Info.
 * <p>
 * The map shows the Monitors' last readings; it never walks a network (#113). Data: {@link NetworkMapNet}, asked every
 * 2 s while open and at once on a new pick.
 */
public final class NetworkMapScreen extends DaScreen {
    private final View view;
    private int poll;

    NetworkMapScreen(Screen parent) {
        this(new View(), parent);
    }

    private NetworkMapScreen(View view, Screen parent) {
        super(view, parent);
        this.view = view;
        getModularGui().setGuiTitle(Component.translatable(View.K + "title"));
    }

    @Override
    public void tick() {
        if (Minecraft.getInstance().player == null) {
            onClose();
            return;
        }
        super.tick();
        if (++poll >= NetworkMapNet.POLL) {
            poll = 0;
            view.ask();
        }
    }

    void receive(JsonObject msg) {
        view.receive(msg);
    }

    // ====================================================================================================== the GUI

    static final class View implements GuiProvider {
        static final String K = "screen.draconicascension.network_map.";
        private static final String CAT = "screen.draconicascension.crystal_catalyst.";
        private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.network_map");
        private static final int W = 298, H = 236;
        /** Layout: tab row, list (left), map and stats card (right), status box. */
        private static final int TAB_Y = 16, BODY_Y = 34, LIST_X = 5, LIST_W = 100, MAP_X = 113, MAP_W = W - 5 - MAP_X, MAP_H = 110,
                CARD_Y = BODY_Y + MAP_H + 3, CARD_H = StatRows.height(4), STATUS_Y = 205, LIST_H = STATUS_Y - 4 - BODY_Y;
        /** List rows: a dimension heading, a Monitor (two lines). Warning rows are two lines too. */
        private static final int HEAD_ROW = 12, MON_ROW = 20, WARN_ROW = 20;
        /** Accents (dark-theme values; text on the list goes through {@code ListColours.on}). */
        private static final int GOOD = 0xFF5FD38A, LOW = 0xFFE3B341, BAD = 0xFFE0585A, GREY = 0xFF777777, LINK = 0xFF2F9E4F, DASH = 0xFFC8FFD2,
                WARD = 0xFFFF6FB0, VALUE = 0xFF7FE8DE;
        /** Remembered for the session. */
        private static int tab;
        private static String pickDim;
        private static int[] pickPos;

        private JsonObject map = new JsonObject();
        private boolean loaded;
        private String err = "";
        private int node = -1;
        private final MapFrame frame = new MapFrame();
        /** The network the frame was fitted to ("" = none yet): a new pick fits again. */
        private String fittedTo = "";
        private GuiList<Integer> list, warnList;
        private Component flash;
        private long flashUntil;

        // -------------------------------------------------------------------------------------- build

        @Override
        public GuiElement<?> createRootElement(ModularGui gui) {
            return FlatWindow.root(gui); // #241: the flat window (style guide 1b)
        }

        @Override
        public void buildGui(ModularGui gui) {
            gui.initStandardGui(W, H);
            GuiElement<?> root = gui.getRoot();
            TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

            // side column (#86): Locate, Settings (theme), Info
            SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
            SidePanel.pair(settings, info);
            SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
            side.toggle(() -> FieldCrystalClient.TEX.get(LocateButton.ICON), () -> LocateButton.isOn(locateDim(), locatePos()), this::locateTip, this::locate);
            side.settings(settings::isOpen, settings::toggle);
            side.info(info::isOpen, info::toggle);

            // word tabs over the right half: Map, Warnings (with its count); Fit at the row's end
            Font font = UiFont.current();
            String[] tabs = {"map", "warnings"};
            int tx = MAP_X;
            for (int i = 0; i < tabs.length; i++) {
                int t = i;
                int tw = font.width(TOOLKIT.translate("tab." + tabs[t]).getString() + (t == 1 ? " 00" : "")) + 10;
                GuiButton b = FlatButton.tab(root, () -> tabLabel(t), () -> FlatButton.ON).setToggleMode(() -> tab == t).onPress(() -> setTab(t))
                        .setTooltip(() -> List.of(TOOLKIT.translate("tab." + tabs[t]), TOOLKIT.translate("tab." + tabs[t] + ".info").withStyle(ChatFormatting.GRAY)));
                place(b, root, tx, TAB_Y, tw, 15);
                tx += tw + 2;
            }
            place(FlatButton.icon(root, () -> FlatButton.hdSprite("corner_fit")).onPress(this::fit)
                    .setTooltip(() -> List.of(TOOLKIT.translate("fit"), TOOLKIT.translate("fit.info").withStyle(ChatFormatting.GRAY))), root, W - 5 - 15, TAB_Y, 15, 15);
            // the list's heading, left of the tabs
            place(new GuiText(root, () -> TOOLKIT.translate("list")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(
                    com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align.LEFT), root, LIST_X + 1, TAB_Y + 4, LIST_W, 9);

            // Monitors list with a flat scroll bar
            GuiElement<?> lbox = FlatButton.box(root);
            place(lbox, root, LIST_X, BODY_Y, LIST_W, LIST_H);
            list = new GuiList<Integer>(lbox).setDisplayBuilder((parent, key) -> new MonRow(parent, key)).setItemSpacing(0);
            Constraints.bind(list, lbox, 1);
            new GuiText(lbox, this::emptyList).setTextColour(ListColours::dim).setShadow(false).setWrap(true)
                    .setEnabled(() -> list.getList().isEmpty())
                    .constrain(LEFT, relative(lbox.get(LEFT), 3)).constrain(RIGHT, relative(lbox.get(RIGHT), -3))
                    .constrain(TOP, relative(lbox.get(TOP), 4)).constrain(HEIGHT, literal(60));
            var lscroll = FlatButton.scrollBar(root, Axis.Y);
            lscroll.container().constrain(TOP, match(lbox.get(TOP))).constrain(BOTTOM, match(lbox.get(BOTTOM)))
                    .constrain(LEFT, relative(lbox.get(RIGHT), 1)).constrain(WIDTH, literal(5));
            lscroll.slider().setSliderState(list.scrollState()).setScrollableElement(list);

            // the map, or the Warnings list
            GuiElement<?> mbox = FlatButton.box(root);
            place(mbox, root, MAP_X, BODY_Y, MAP_W, MAP_H);
            MapView mv = new MapView(mbox);
            Constraints.bind(mv, mbox, 1);
            mv.setEnabled(() -> tab == 0);
            warnList = new GuiList<Integer>(mbox).setDisplayBuilder((parent, key) -> new WarnRow(parent, key)).setItemSpacing(0);
            Constraints.bind(warnList, mbox, 1);
            warnList.setEnabled(() -> tab == 1);
            new GuiText(mbox, this::emptyWarnings).setTextColour(ListColours::dim).setShadow(false)
                    .setEnabled(() -> tab == 1 && warnList.getList().isEmpty())
                    .constrain(LEFT, match(mbox.get(LEFT))).constrain(RIGHT, match(mbox.get(RIGHT)))
                    .constrain(TOP, relative(mbox.get(TOP), 6)).constrain(HEIGHT, literal(9));

            // stats card: the picked crystal, else the network
            StatRows card = StatRows.create(root, this::cardRows);
            place(card, root, MAP_X, CARD_Y, MAP_W, CARD_H);
            card.setTooltip(this::cardTip);

            // soft status box: line 1 the picked network's state (a click's message for 2 s), line 2 the counts
            SoftStatus status = SoftStatus.create(root, this::statusTop, this::statusSecond);
            place(status, root, 5, STATUS_Y, W - 10, 24);
            status.setTooltip(() -> List.of(Component.translatable("screen.draconicascension.gadget.status"), statusTop(), statusSecond()));

            // last: the Settings and Info windows lie over everything
            GuiElement<?> sb = settings.attach(TOOLKIT, root, 200, SidePanel.TITLE + 13 + SidePanel.ROW + 4, this::say);
            SidePanel.flatHeading(sb, 0, 0, 190, Component.translatable("ui.draconicascension.side.look"));
            SidePanel.flatThemeRow(sb, 0, 13, this::say);
            info.guide("network_map").info(TOOLKIT, root, 240, 120, this::infoLines, Palette.BG::text, this::say);

            ask();
            refresh();
        }

        private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
            e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                    .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
            return e;
        }

        // -------------------------------------------------------------------------------------- state

        /** Asks the server for the map, with the picked Monitor. */
        void ask() {
            JsonObject msg = new JsonObject();
            msg.addProperty("a", "get");
            if (pickDim != null && pickPos != null) {
                JsonObject sel = new JsonObject();
                sel.addProperty("d", pickDim);
                JsonArray p = new JsonArray();
                for (int v : pickPos) p.add(v);
                sel.add("p", p);
                msg.add("sel", sel);
            }
            CatalystClient.sendMap(msg);
        }

        void receive(JsonObject msg) {
            loaded = true;
            err = msg.has("err") ? msg.get("err").getAsString() : "";
            if (!err.isEmpty()) {
                map = new JsonObject();
                refresh();
                return;
            }
            map = msg;
            JsonObject row = picked();
            if (row != null) {
                pickDim = str(row, "dim");
                pickPos = pos(row);
                String key = pickDim + " " + pickPos[0] + " " + pickPos[1] + " " + pickPos[2];
                if (!key.equals(fittedTo) && row.has("n")) {
                    fittedTo = key;
                    node = -1;
                    fitTo(row);
                }
            }
            if (node >= nodes().size()) node = -1;
            refresh();
        }

        private JsonArray mons() {
            return map.has("mons") ? map.getAsJsonArray("mons") : new JsonArray();
        }

        /** The picked Monitor's row (the server's {@code sel}), or null. */
        private JsonObject picked() {
            int sel = map.has("sel") ? map.get("sel").getAsInt() : -1;
            JsonArray m = mons();
            return sel >= 0 && sel < m.size() ? m.get(sel).getAsJsonObject() : null;
        }

        private JsonArray nodes() {
            JsonObject row = picked();
            return row == null ? new JsonArray() : CatalystLogic.nodes(row);
        }

        private JsonArray links() {
            JsonObject row = picked();
            return row != null && row.has("l") ? row.getAsJsonArray("l") : new JsonArray();
        }

        /** The block position; 0 0 0 when missing or short (#271: a missing field never crashes the screen). */
        private static int[] pos(JsonObject o) {
            if (!hasPos(o)) return new int[3];
            JsonArray p = o.getAsJsonArray("p");
            return new int[]{p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt()};
        }

        private static boolean hasPos(JsonObject o) {
            return o != null && o.get("p") instanceof JsonArray p && p.size() >= 3;
        }

        /** Node positions as [x, z] pairs for the frame. */
        private int[][] points() {
            JsonArray n = nodes();
            int[][] out = new int[n.size()][];
            for (int i = 0; i < n.size(); i++) {
                JsonObject o = n.get(i).getAsJsonObject();
                if (hasPos(o)) out[i] = new int[]{pos(o)[0], pos(o)[2]};
            }
            return out;
        }

        private void fitTo(JsonObject row) {
            List<int[]> pts = new ArrayList<>();
            for (int[] p : points()) if (p != null) pts.add(p);
            if (pts.isEmpty()) {
                int[] p = pos(row);
                pts.add(new int[]{p[0], p[2]});
            }
            frame.fit(pts.toArray(new int[0][]));
        }

        private void fit() {
            JsonObject row = picked();
            click();
            if (row == null) {
                say(loaded ? TOOLKIT.translate("msg.none") : ScreenKit.loading());
                return;
            }
            fitTo(row);
            say(TOOLKIT.translate("msg.fit"));
        }

        /** Rebuilds the two lists' keys. Monitors list: -(i + 1) = the dimension heading before row i, i = row i. */
        private void refresh() {
            if (list != null) {
                List<Integer> keys = new ArrayList<>();
                JsonArray m = mons();
                String dim = null;
                for (int i = 0; i < m.size(); i++) {
                    String d = str(m.get(i).getAsJsonObject(), "dim");
                    if (!d.equals(dim)) keys.add(-(i + 1));
                    dim = d;
                    keys.add(i);
                }
                if (!keys.equals(list.getList())) {
                    list.getList().clear();
                    list.getList().addAll(keys);
                    list.markDirty();
                }
            }
            if (warnList != null) {
                List<Integer> keys = new ArrayList<>();
                for (int i = 0; i < warnings().size(); i++) keys.add(i);
                if (!keys.equals(warnList.getList())) {
                    warnList.getList().clear();
                    warnList.getList().addAll(keys);
                    warnList.markDirty();
                }
            }
        }

        private void pickMonitor(int i) {
            JsonObject row = mons().get(i).getAsJsonObject();
            pickDim = str(row, "dim");
            pickPos = pos(row);
            map.addProperty("sel", i); // shows at once; the server's answer brings its network
            node = -1;
            ask();
            say(TOOLKIT.translate("msg.picked", where(row)));
        }

        private void pickNode(int i) {
            node = i;
            if (i >= 0) say(TOOLKIT.translate("msg.node", name(nodes().get(i).getAsJsonObject())));
            else say(TOOLKIT.translate("msg.node_none"));
        }

        private void setTab(int t) {
            tab = t;
            say(TOOLKIT.translate("msg.tab", TOOLKIT.translate("tab." + (t == 0 ? "map" : "warnings"))));
            refresh();
        }

        private void say(Component c) {
            flash = c;
            flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS;
        }

        private static void click() {
            UiSounds.Client.click();
        }

        // -------------------------------------------------------------------------------------- warnings

        /** One row of the Warnings tab: severity ({@link CatalystLogic#BAD} ...), its node (-1 none), its words, where. */
        private record Warn(int severity, int node, MutableComponent words, String where) {}

        /** The Monitor's alerts, then the link warnings (broken to a block that is no crystal, out of range), worst first. */
        private List<Warn> warnings() {
            JsonObject row = picked();
            List<Warn> out = new ArrayList<>();
            if (row == null) return out;
            JsonArray n = CatalystLogic.nodes(row);
            if (row.has("al")) for (JsonElement e : row.getAsJsonArray("al")) {
                JsonObject a = e.getAsJsonObject();
                JsonArray args = a.get("a") instanceof JsonArray x ? x : new JsonArray();
                Object[] parts = new Object[args.size()];
                for (int i = 0; i < parts.length; i++) {
                    String s = args.get(i).getAsString();
                    parts[i] = s.contains(".") && I18n.exists(s) ? I18n.get(s) : s;
                }
                int i = CatalystLogic.has(a, "i") ? (int) num(a, "i") : -1;
                out.add(new Warn((int) num(a, "s"), i, Component.translatable(CAT + "alert." + str(a, "k"), parts), whereNode(n, i)));
            }
            JsonArray l = links();
            if (row.has("lw")) for (JsonElement e : row.getAsJsonArray("lw")) {
                JsonObject w = e.getAsJsonObject();
                String k = str(w, "k");
                if (!NetworkMap.countedLink(k)) continue; // the Monitor's own "chunk not loaded" note says it (#279)
                int li = CatalystLogic.has(w, "i") ? (int) num(w, "i") : -1;
                if (li < 0 || li >= l.size()) continue;
                int a = l.get(li).getAsJsonArray().get(0).getAsInt(), b = l.get(li).getAsJsonArray().get(1).getAsInt();
                if (a < 0 || a >= n.size() || b < 0 || b >= n.size()) continue;
                MutableComponent words = TOOLKIT.translate("link." + k, name(n.get(a).getAsJsonObject()), name(n.get(b).getAsJsonObject()), num(w, "len"));
                out.add(new Warn(CatalystLogic.WARN, a, words, whereNode(n, a)));
            }
            out.sort((x, y) -> Integer.compare(y.severity(), x.severity()));
            return out;
        }

        /** "Wyvern Relay Crystal · 12 64 -30" (empty for no node: a network-wide warning). */
        private static String whereNode(JsonArray n, int i) {
            if (i < 0 || i >= n.size()) return "";
            JsonObject o = n.get(i).getAsJsonObject();
            return name(o) + " · " + CatalystLogic.pos(o);
        }

        /** Link index -> its warning kind, for the map. */
        private String linkWarning(int li) {
            JsonObject row = picked();
            if (row == null || !row.has("lw")) return null;
            for (JsonElement e : row.getAsJsonArray("lw")) {
                JsonObject w = e.getAsJsonObject();
                if (CatalystLogic.has(w, "i") && num(w, "i") == li) return str(w, "k");
            }
            return null;
        }

        /** The worst alert severity on each node (-1 none). */
        private int[] worst() {
            JsonArray n = nodes();
            int[] out = new int[n.size()];
            java.util.Arrays.fill(out, -1);
            for (Warn w : warnings()) if (w.node() >= 0 && w.node() < out.length) out[w.node()] = Math.max(out[w.node()], w.severity());
            return out;
        }

        private Component warnText(Warn w) {
            StatusState st = CatalystLogic.alertState(w.severity());
            MutableComponent words = w.where().isEmpty() ? w.words().copy() : Component.literal(w.where() + ": ").append(w.words());
            return st == null ? words.withStyle(ChatFormatting.GRAY) : StatusBox.paint(words, st);
        }

        // -------------------------------------------------------------------------------------- text

        private Component tabLabel(int t) {
            MutableComponent c = TOOLKIT.translate("tab." + (t == 0 ? "map" : "warnings"));
            // #279: the same count as the row and the status line (notes are listed, not counted)
            JsonObject row = picked();
            long n = t == 1 && row != null && !noData(row) ? NetworkMapText.badge(num(row, "nw"), num(row, "nb")) : 0;
            if (n > 0) c.append(Component.literal(" " + n).withColor(ListColours.on(LOW) & 0xFFFFFF));
            return c;
        }

        /** #246: what there is to show; the status line says it once, the card and the map stay blank. */
        private NetworkMapText.Shown shown() {
            return NetworkMapText.shown(loaded, err, mons().size(), picked() != null);
        }

        private Component emptyList() {
            if (!loaded) return TOOLKIT.translate("loading");
            if (!err.isEmpty()) return Component.empty(); // #246: the status line says it
            return TOOLKIT.translate("empty.list");
        }

        private Component emptyWarnings() {
            JsonObject row = picked();
            if (!loaded) return TOOLKIT.translate("loading");
            if (row == null) return shown() == NetworkMapText.Shown.NONE_PICKED ? TOOLKIT.translate("empty.none") : Component.empty();
            if (row.has(CatalystLogic.LIMITED)) return TOOLKIT.translate("empty.limited");
            return TOOLKIT.translate("empty.warnings");
        }

        /** "Overworld", "The Nether": a lang key when there is one, else the id's path in words. */
        static String dimName(String dim) {
            String path = dim.contains(":") ? dim.substring(dim.indexOf(':') + 1) : dim;
            String key = K + "dim." + path.replace('/', '.');
            if (I18n.exists(key)) return I18n.get(key);
            StringBuilder b = new StringBuilder();
            for (String w : path.split("[_/]")) {
                if (w.isEmpty()) continue;
                if (b.length() > 0) b.append(' ');
                b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
            }
            return b.toString();
        }

        private static String where(JsonObject row) {
            int[] p = pos(row);
            return p[0] + " " + p[1] + " " + p[2];
        }

        private static String name(JsonObject n) {
            String k = CatalystLogic.kind(n);
            if (k.equals(CatalystLogic.UNLOADED)) return I18n.get(CAT + "kind.unl");
            if (k.equals(CatalystLogic.CORE)) return I18n.get(CAT + "kind.core");
            if (k.equals(CatalystLogic.CAT)) return I18n.get("block.draconicascension.crystal_catalyst");
            if (!str(n, "name").isEmpty()) return I18n.get(str(n, "name"));
            return I18n.get(CAT + "tag." + k);
        }

        private static String flow(long opt) {
            return (opt < 0 ? "-" : "") + NumberFormat.opt(Math.abs(opt));
        }

        /** A text field, or "" when missing (#271). */
        private static String str(JsonObject o, String k) {
            return o != null && o.get(k) instanceof com.google.gson.JsonPrimitive p && p.isString() ? p.getAsString() : "";
        }

        private static long num(JsonObject o, String k) {
            return CatalystLogic.num(o, k);
        }

        private StatusState state(JsonObject row) {
            return StatusState.of(row.has(StatusState.JSON) ? row.get(StatusState.JSON).getAsString() : null, StatusState.WAITING);
        }

        private boolean noData(JsonObject row) {
            return row.has(StatusState.JSON) && row.get(StatusState.JSON).getAsString().equals(NetworkMap.NO_DATA);
        }

        /** Status line 1: the picked network's state, as the Monitor says it (problems, warnings, working). */
        private Component statusTop() {
            if (flash != null && ScreenClock.millis() < flashUntil) return flash;
            if (!loaded) return ScreenKit.loading();
            if (!err.isEmpty()) return StatusBox.paint(TOOLKIT.translate("err." + err), StatusState.STOPPED);
            if (mons().isEmpty()) return StatusBox.paint(TOOLKIT.translate("sum.empty"), StatusState.WAITING); // #246
            JsonObject row = picked();
            if (row == null) return StatusBox.paint(TOOLKIT.translate("sum.none"), StatusState.WAITING);
            if (noData(row)) return StatusBox.paint(TOOLKIT.translate("sum.no_data"), StatusState.WAITING);
            StatusState st = state(row);
            if (num(row, "lk") == 0) return StatusBox.paint(Component.translatable(CAT + "sum.no_link"), st);
            long[] split = NetworkMapText.split(num(row, "nw"), num(row, "nb"));
            if (split[0] > 0) return StatusBox.paint(counts(row), StatusState.STOPPED);
            if (split[1] > 0) return StatusBox.paint(counts(row), StatusState.WAITING);
            return StatusBox.paint(Component.translatable(StatusState.WORKING.key()), StatusState.WORKING);
        }

        /** #246: "1 problem · 1 warning", the same split on the status line, a map row and its tooltip (empty for none). */
        private static MutableComponent counts(JsonObject row) {
            MutableComponent c = Component.empty();
            for (Object[] p : NetworkMapText.countParts(num(row, "nw"), num(row, "nb"))) {
                if (!c.getSiblings().isEmpty()) c.append(" · ");
                c.append(Component.translatable(CAT + p[0], p[1]));
            }
            return c;
        }

        /** Status line 2: how many Monitors in how many dimensions (and how many past the cap). */
        private Component statusSecond() {
            if (!loaded || !err.isEmpty() || mons().isEmpty()) return Component.empty();
            int n = mons().size(), dims = map.has("dims") ? map.getAsJsonObject("dims").size() : 0, more = map.has("more") ? map.get("more").getAsInt() : 0;
            MutableComponent c = TOOLKIT.translate("sum.count", n, dims);
            if (more > 0) c.append(" · ").append(TOOLKIT.translate("sum.more", more));
            return c;
        }

        private List<StatRows.Row> cardRows() {
            List<StatRows.Row> rows = new ArrayList<>();
            JsonObject row = picked();
            if (!loaded || row == null) {
                // #246: no tablet or no Monitors: blank (the status line says why)
                if (!loaded || shown() == NetworkMapText.Shown.NONE_PICKED) rows.add(StatRows.row(null, loaded ? TOOLKIT.translate("card.none") : ScreenKit.loading()));
                return rows;
            }
            JsonArray n = CatalystLogic.nodes(row);
            if (node >= 0 && node < n.size()) {
                JsonObject o = n.get(node).getAsJsonObject();
                String kind = CatalystLogic.kind(o);
                String tier = o.has("tier") && !kind.equals(CatalystLogic.CAT) && !kind.equals(CatalystLogic.CORE) ? tierName((int) num(o, "tier")) : "";
                // #246: the tier once ("Draconic Energy Relay Crystal", not "... · Draconic")
                rows.add(StatRows.row(TOOLKIT.translate("card.crystal"), Component.literal(NetworkMapText.withTier(name(o), tier))));
                if (o.has("m") && num(o, "m") > 0) rows.add(StatRows.row(TOOLKIT.translate("card.charge"), Component.literal(
                        NumberFormat.percent(100.0 * num(o, "e") / num(o, "m")) + " · " + NumberFormat.shortNum(num(o, "e")) + " / " + NumberFormat.op(num(o, "m")))));
                else rows.add(StatRows.row(TOOLKIT.translate("card.where"), Component.literal(CatalystLogic.pos(o))));
                rows.add(StatRows.row(TOOLKIT.translate("card.flow"), Component.literal(flow(CatalystLogic.linkIn(row, node)) + " / " + flow(CatalystLogic.linkOut(row, node))),
                        ListColours.on(VALUE)));
                rows.add(StatRows.row(TOOLKIT.translate("card.range"), o.has("rng") ? TOOLKIT.translate("card.blocks", num(o, "rng")) : Component.literal("-")));
                return rows;
            }
            rows.add(StatRows.row(TOOLKIT.translate("card.monitor"), Component.literal(where(row))));
            if (noData(row)) {
                rows.add(StatRows.row(null, TOOLKIT.translate("sum.no_data")));
                return rows;
            }
            long ts = num(row, "ts"), tc = num(row, "tc");
            rows.add(StatRows.row(TOOLKIT.translate("card.stored"), Component.literal(
                    NumberFormat.percent(tc <= 0 ? 0 : 100.0 * ts / tc) + " · " + NumberFormat.shortNum(ts) + " / " + NumberFormat.op(tc))));
            rows.add(StatRows.row(TOOLKIT.translate("card.flow"), Component.literal(flow(num(row, "tin")) + " / " + flow(num(row, "tout"))), ListColours.on(VALUE)));
            if (row.has(CatalystLogic.LIMITED)) rows.add(StatRows.row(null, TOOLKIT.translate("empty.limited")));
            else rows.add(StatRows.row(TOOLKIT.translate("card.chunks"), TOOLKIT.translate("card.chunks.value", num(row, "ch"), wardChunks(row).size())));
            return rows;
        }

        private List<Component> cardTip() {
            List<Component> t = new ArrayList<>();
            t.add(TOOLKIT.translate(node >= 0 ? "card.tip.crystal" : "card.tip.network"));
            for (StatRows.Row r : cardRows()) {
                MutableComponent c = Component.empty();
                if (r.label() != null) c.append(r.label()).append(": ");
                t.add(c.append(r.value()).withStyle(ChatFormatting.GRAY));
            }
            JsonObject row = picked();
            if (node < 0 && row != null && row.has("age")) t.add(TOOLKIT.translate("tip.age", NumberFormat.durationTicks(num(row, "age"))).withStyle(ChatFormatting.GRAY));
            t.add(TOOLKIT.translate("card.tip.info").withStyle(ChatFormatting.GRAY));
            return t;
        }

        private static String tierName(int t) {
            String[] names = {"drake", "wyvern", "draconic", "chaotic"};
            return I18n.get(K + "tier." + names[Math.max(0, Math.min(3, t))]);
        }

        private List<Component> infoLines() {
            List<Component> l = new ArrayList<>();
            for (String k : new String[]{"what", "list", "map", "warnings", "rate", "who"}) l.add(TOOLKIT.translate("info." + k));
            return l;
        }

        // -------------------------------------------------------------------------------------- Locate

        private String locateDim() {
            JsonObject row = picked();
            return row == null ? "" : str(row, "dim");
        }

        /** The picked crystal, else the Monitor itself; null for nothing picked or an unloaded node. */
        private BlockPos locatePos() {
            JsonObject row = picked();
            if (row == null) return null;
            JsonArray n = CatalystLogic.nodes(row);
            int[] p = node >= 0 && node < n.size() ? pos(n.get(node).getAsJsonObject()) : pos(row);
            return new BlockPos(p[0], p[1], p[2]);
        }

        private String locateName() {
            JsonArray n = nodes();
            return node >= 0 && node < n.size() ? name(n.get(node).getAsJsonObject()) : I18n.get("block.draconicascension.crystal_catalyst");
        }

        private void locate() {
            BlockPos p = locatePos();
            if (!loaded) {
                say(ScreenKit.loading());
                return;
            }
            if (p == null) {
                say(TOOLKIT.translate("msg.none"));
                return;
            }
            say(LocateButton.click(locateDim(), p, p, Component.literal(locateName())));
        }

        private List<Component> locateTip() {
            BlockPos p = locatePos();
            Component line = p == null ? TOOLKIT.translate("locate.none").withStyle(ChatFormatting.GRAY)
                    : TOOLKIT.translate("locate.what", locateName()).withStyle(ChatFormatting.LIGHT_PURPLE);
            return LocateButton.tooltip(p != null && LocateButton.isOn(locateDim(), p), line);
        }

        // -------------------------------------------------------------------------------------- drawing helpers

        private static int nodeColour(JsonObject n) {
            String k = CatalystLogic.kind(n);
            if (k.equals(CatalystLogic.UNLOADED) || k.equals(CatalystLogic.OTHER)) return GREY;
            if (k.equals(CatalystLogic.CORE)) return 0xFFFF8A2A;
            if (k.equals(CatalystLogic.CAT)) return GOOD;
            if (k.equals(CatalystLogic.FIELD)) return 0xFF2FD6C8;
            if (k.equals(CatalystLogic.WARD)) return WARD;
            int t = (int) num(n, "tier");
            return dev.restjack.draconicascension.ui.TierColours.argb(t); // #251: the shared tier palette
        }

        private static int fillColour(double f) {
            return f < 0.2 ? BAD : f < 0.5 ? LOW : GOOD;
        }

        /** A line as one rotated rectangle (as the Monitor's graph draws it). */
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

        /** Dashed line ({@code on} px drawn, {@code off} px gap). */
        private static void dashed(GuiRender render, double x1, double y1, double x2, double y2, int col, int on, int off) {
            double dx = x2 - x1, dy = y2 - y1, len = Math.sqrt(dx * dx + dy * dy);
            if (len < 0.5 || len > 4000) return;
            var pose = render.pose();
            pose.pushPose();
            pose.translate(x1, y1, 0);
            pose.mulPose(com.mojang.math.Axis.ZP.rotation((float) Math.atan2(dy, dx)));
            for (int s = 0; s < len; s += on + off) render.rect(s, 0, Math.min(on, Math.ceil(len - s)), 1, col);
            pose.popPose();
        }

        /** The picked network's Ward chunks as [cx, cz] pairs. */
        private static List<int[]> wardChunks(JsonObject row) {
            List<int[]> out = new ArrayList<>();
            if (row == null || !row.has("wc")) return out;
            JsonArray a = row.getAsJsonArray("wc");
            for (int i = 0; i + 1 < a.size(); i += 2) out.add(new int[]{a.get(i).getAsInt(), a.get(i + 1).getAsInt()});
            return out;
        }

        // -------------------------------------------------------------------------------------- the map

        /** The top-down view of the picked network. Click a crystal to pick it; drag pans, the wheel zooms. */
        private final class MapView extends GuiElement<MapView> implements BackgroundRender {
            private int hover = -1;
            private boolean down, dragged;
            private double lastX, lastY;

            MapView(@NotNull GuiParent<?> parent) {
                super(parent);
                setTooltip(this::tip);
                setTooltipDelay(5);
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                double x0 = xMin(), y0 = yMin();
                frame.size(xSize(), ySize());
                JsonObject row = picked();
                hover = -1;
                if (!loaded || row == null) {
                    // #246: blank with no tablet or no Monitors (the status line says why)
                    if (loaded && shown() != NetworkMapText.Shown.NONE_PICKED) return;
                    String t = I18n.get(K + (!loaded ? "loading" : "empty.none"));
                    r.drawString(Texts.trim(r.font(), t, (int) xSize() - 8), x0 + 4, y0 + 5, ListColours.dim(), false);
                    return;
                }
                if (!row.has("n")) {
                    String t = I18n.get(K + (row.has(CatalystLogic.LIMITED) ? "empty.limited" : noData(row) ? "sum.no_data" : "loading"));
                    r.drawString(Texts.trim(r.font(), t, (int) xSize() - 8), x0 + 4, y0 + 5, ListColours.dim(), false);
                    return;
                }
                r.pushScissorRect(x0, y0, xSize(), ySize());
                JsonArray nodes = CatalystLogic.nodes(row);
                int[][] pts = points();
                // chunk shading: crystal chunks, Ward chunks; the grid when its cells are big enough
                Set<Long> crystal = new HashSet<>();
                for (int[] p : pts) if (p != null) crystal.add(NetworkMap.chunk(p[0] >> 4, p[1] >> 4));
                double cs = 16 * frame.scale();
                for (int[] c : wardChunks(row)) r.rect(x0 + frame.screenX(c[0] * 16), y0 + frame.screenY(c[1] * 16), cs, cs, 0x30000000 | (WARD & 0xFFFFFF));
                for (long c : crystal) r.rect(x0 + frame.screenX(NetworkMap.chunkX(c) * 16), y0 + frame.screenY(NetworkMap.chunkZ(c) * 16), cs, cs,
                        0x28000000 | (ListColours.on(GOOD) & 0xFFFFFF));
                if (frame.gridShown()) {
                    int[] v = frame.chunksInView();
                    int grid = 0x30000000 | (ListColours.edge() & 0xFFFFFF);
                    for (int cx = v[0]; cx <= v[2] + 1 && cx - v[0] < 80; cx++) r.rect(x0 + frame.screenX(cx * 16), y0, 1, ySize(), grid);
                    for (int cz = v[1]; cz <= v[3] + 1 && cz - v[1] < 80; cz++) r.rect(x0, y0 + frame.screenY(cz * 16), xSize(), 1, grid);
                }
                // links: thickness by OP/t, a dot runs the way power goes; warnings dashed
                JsonArray links = links();
                long max = 1;
                for (JsonElement e : links) max = Math.max(max, Math.abs(e.getAsJsonArray().get(2).getAsLong()));
                double time = (ScreenClock.millis() % 100000) / 1000.0;
                for (int li = 0; li < links.size(); li++) {
                    JsonArray l = links.get(li).getAsJsonArray();
                    int a = l.get(0).getAsInt(), b = l.get(1).getAsInt();
                    if (a >= pts.length || b >= pts.length || pts[a] == null || pts[b] == null) continue;
                    long f = l.get(2).getAsLong();
                    int[] p = f >= 0 ? pts[a] : pts[b], q = f >= 0 ? pts[b] : pts[a];
                    double px = x0 + frame.screenX(p[0] + 0.5), py = y0 + frame.screenY(p[1] + 0.5), qx = x0 + frame.screenX(q[0] + 0.5), qy = y0 + frame.screenY(q[1] + 0.5);
                    String warn = linkWarning(li);
                    double share = Math.sqrt(Math.abs(f) / (double) max);
                    if (NetworkMap.LINK_UNLOADED.equals(warn)) dashed(r, px, py, qx, qy, GREY, 1, 3);
                    else if (warn != null) dashed(r, px, py, qx, qy, ListColours.on(warn.equals(NetworkMap.LINK_RANGE) ? LOW : BAD), 3, 2);
                    else line(r, px, py, qx, qy, f == 0 ? 1 : 1 + 3 * share, f == 0 ? 0xFF2A4A33 : LINK);
                    if (f != 0 && warn == null) {
                        double u = (time * (0.3 + 1.2 * share)) % 1.0;
                        r.rect(px + (qx - px) * u - 1.5, py + (qy - py) * u - 1.5, 3, 3, DASH);
                    }
                }
                // crystals: a square in the kind's colour, charge bar under it, warning corner
                int[] worst = worst();
                boolean in = isMouseOver();
                if (in) hover = frame.nearest(pts, mouseX - x0, mouseY - y0, 6);
                for (int i = 0; i < nodes.size(); i++) {
                    if (pts[i] == null) continue;
                    JsonObject n = nodes.get(i).getAsJsonObject();
                    String k = CatalystLogic.kind(n);
                    double x = x0 + frame.screenX(pts[i][0] + 0.5), y = y0 + frame.screenY(pts[i][1] + 0.5);
                    int size = k.equals(CatalystLogic.CORE) || k.equals(CatalystLogic.CAT) ? 9 : 7;
                    if (i == node || i == hover) r.rect(x - size / 2.0 - 2, y - size / 2.0 - 2, size + 4, size + 4, i == node ? FlatButton.ON : ListColours.text());
                    int edge = nodeColour(n);
                    // #242: a crystal is hollow in the map's own fill (was a fixed near-black, black squares on the light map)
                    r.borderRect(x - size / 2.0, y - size / 2.0, size, size, 1.5, k.equals(CatalystLogic.CAT) ? edge : ListColours.bg(), edge);
                    if (n.has("f")) {
                        double f = num(n, "f") / 1000.0;
                        r.rect(x - 6, y + size / 2.0 + 1.5, 12, 1.5, 0xFF333333);
                        r.rect(x - 6, y + size / 2.0 + 1.5, 12 * f, 1.5, fillColour(f));
                    }
                    if (worst[i] >= CatalystLogic.WARN) r.rect(x + size / 2.0, y - size / 2.0 - 2, 2.5, 2.5, worst[i] >= CatalystLogic.BAD ? BAD : LOW);
                }
                r.popScissor();
                // compass and scale, bottom left on a backing
                String scale = TOOLKIT.translate("scale", frame.gridShown() ? 16 : (int) Math.ceil(16 / frame.scale())).getString();
                Font font = r.font();
                r.rect(x0 + 1, y0 + ySize() - 11, font.width(scale) + 4, 10, ListColours.bg());
                r.drawString(scale, x0 + 3, y0 + ySize() - 10, ListColours.dim(), false);
            }

            private List<Component> tip() {
                JsonObject row = picked();
                if (row == null || !row.has("n")) return List.of();
                if (hover < 0 || hover >= nodes().size()) {
                    List<Component> t = new ArrayList<>(List.of(TOOLKIT.translate("map.tip"), TOOLKIT.translate("map.tip.info").withStyle(ChatFormatting.GRAY)));
                    t.addAll(ScreenKit.hints(dev.restjack.draconicascension.ui.KeyHints.of().click(K + "map.hint.pick").scroll(K + "map.hint.zoom").drag(K + "map.hint.move")));
                    return t;
                }
                JsonObject n = nodes().get(hover).getAsJsonObject();
                List<Component> t = new ArrayList<>();
                t.add(Component.literal(name(n)).withStyle(ChatFormatting.AQUA));
                t.add(TOOLKIT.translate("tip.at", CatalystLogic.pos(n)).withStyle(ChatFormatting.GRAY));
                if (n.has("f")) t.add(TOOLKIT.translate("tip.charge", NumberFormat.percent(num(n, "f") / 10.0)).withStyle(ChatFormatting.GRAY));
                t.add(TOOLKIT.translate("tip.flow", flow(CatalystLogic.linkIn(row, hover)), flow(CatalystLogic.linkOut(row, hover))).withStyle(ChatFormatting.GRAY));
                for (Warn w : warnings()) if (w.node() == hover) t.add(warnText(w));
                return t;
            }

            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
                if (!isMouseOver() || button != 0) return false;
                down = true;
                dragged = false;
                lastX = mouseX;
                lastY = mouseY;
                return true;
            }

            @Override
            public void mouseMoved(double mouseX, double mouseY) {
                super.mouseMoved(mouseX, mouseY);
                if (!down) return;
                if (!dragged && Math.hypot(mouseX - lastX, mouseY - lastY) < 3) return;
                dragged = true;
                frame.pan(mouseX - lastX, mouseY - lastY);
                lastX = mouseX;
                lastY = mouseY;
            }

            @Override
            public boolean mouseReleased(double mouseX, double mouseY, int button) {
                if (!down || button != 0) return false;
                down = false;
                if (dragged) return true;
                if (picked() == null || !picked().has("n")) {
                    say(loaded ? TOOLKIT.translate("msg.none") : ScreenKit.loading());
                    click();
                    return true;
                }
                pickNode(hover);
                click();
                return true;
            }

            @Override
            public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
                if (!isMouseOver() || scrollY == 0) return false;
                frame.zoomAt(mouseX - xMin(), mouseY - yMin(), scrollY > 0 ? 1.25 : 0.8);
                return true;
            }
        }

        // -------------------------------------------------------------------------------------- list rows

        /** A dimension heading (key -(i + 1)) or a Monitor row (key i): state icon and place, then charge and warnings. */
        private final class MonRow extends GuiElement<MonRow> implements BackgroundRender {
            private final int key;

            MonRow(@NotNull GuiParent<?> parent, int key) {
                super(parent);
                this.key = key;
                constrain(HEIGHT, literal(key < 0 ? HEAD_ROW : MON_ROW));
                setTooltip(this::tip);
                setTooltipDelay(5);
            }

            private JsonObject row() {
                int i = key < 0 ? -key - 1 : key;
                JsonArray m = mons();
                return i < m.size() ? m.get(i).getAsJsonObject() : null;
            }

            private boolean isPicked() {
                return key >= 0 && map.has("sel") && map.get("sel").getAsInt() == key;
            }

            private List<Component> tip() {
                JsonObject row = row();
                if (row == null) return List.of();
                String dim = str(row, "dim");
                if (key < 0) {
                    int n = map.has("dims") && map.getAsJsonObject("dims").has(dim) ? map.getAsJsonObject("dims").get(dim).getAsInt() : 0;
                    return List.of(Component.literal(dimName(dim)), TOOLKIT.translate("row.dim", n).withStyle(ChatFormatting.GRAY));
                }
                List<Component> t = new ArrayList<>();
                t.add(Component.literal(I18n.get("block.draconicascension.crystal_catalyst")).withStyle(ChatFormatting.AQUA));
                t.add(TOOLKIT.translate("tip.at", where(row) + " · " + dimName(dim)).withStyle(ChatFormatting.GRAY));
                if (noData(row)) t.add(TOOLKIT.translate("sum.no_data").withStyle(ChatFormatting.GRAY));
                else {
                    t.add(StatusBox.paint(Component.translatable(state(row).key()), state(row)));
                    MutableComponent counts = TOOLKIT.translate("tip.counts", num(row, "nn"), num(row, "nm"));
                    MutableComponent split = counts(row);
                    if (!split.getSiblings().isEmpty()) counts.append(" · ").append(split);
                    t.add(counts.withStyle(ChatFormatting.GRAY));
                    t.add(TOOLKIT.translate("tip.age", NumberFormat.durationTicks(num(row, "age"))).withStyle(ChatFormatting.GRAY));
                    if (row.has(CatalystLogic.LIMITED)) t.add(TOOLKIT.translate("empty.limited").withStyle(ChatFormatting.GRAY));
                }
                t.addAll(ScreenKit.hints(dev.restjack.draconicascension.ui.KeyHints.of().click(K + "row.hint")));
                return t;
            }

            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
                if (!isMouseOver() || button != 0 || key < 0) return false;
                pickMonitor(key);
                click();
                return true;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                JsonObject row = row();
                if (row == null) return;
                Font font = r.font();
                double x = xMin(), y = yMin(), w = xSize();
                if (key < 0) {
                    r.drawString(Texts.trim(font, dimName(str(row, "dim")), (int) w - 6), x + 3, y + 2, ListColours.dim(), false);
                    r.rect(x + 2, y + HEAD_ROW - 1, w - 4, 1, 0x40000000 | (ListColours.edge() & 0xFFFFFF));
                    return;
                }
                boolean picked = isPicked();
                if (picked) {
                    r.rect(x, y, w, ySize(), ListColours.picked());
                    r.rect(x, y + 1, 2, ySize() - 2, ListColours.pickedBar());
                } else if (isMouseOver()) r.rect(x, y, w, ySize(), ListColours.hover());
                int text = picked ? ListColours.pickedText() : ListColours.text(), dim = picked ? ListColours.pickedDim() : ListColours.dim();
                StatusState st = noData(row) ? StatusState.WAITING : state(row);
                String icon = StatusBox.icon(st);
                r.drawString(icon, x + 4, y + 1, picked ? ListColours.on(StatusBox.argb(st), false) : StatusBox.onList(st), false);
                r.drawString(Texts.trim(font, where(row), (int) w - 16), x + 6 + font.width(icon), y + 1, text, false);
                String second;
                if (noData(row)) second = I18n.get(K + "row.no_data");
                else {
                    // #246 / #279: the status line's split ("1 problem · 1 warning"); icons and numbers when the row is too narrow
                    long ts = num(row, "ts"), tc = num(row, "tc");
                    second = NetworkMapText.rowLine(NumberFormat.percent(tc <= 0 ? 0 : 100.0 * ts / tc), num(row, "nw"), num(row, "nb"),
                            (key, n) -> I18n.get(CAT + key, n), StatusBox.icon(StatusState.STOPPED), StatusBox.icon(StatusState.WAITING),
                            font::width, (int) w - 8);
                }
                r.drawString(Texts.trim(font, second, (int) w - 8), x + 6, y + 10, dim, false);
            }
        }

        /** One warning: its state icon and words (two lines when long), the crystal it is on; click picks that crystal. */
        private final class WarnRow extends GuiElement<WarnRow> implements BackgroundRender {
            private final int key;

            WarnRow(@NotNull GuiParent<?> parent, int key) {
                super(parent);
                this.key = key;
                constrain(HEIGHT, literal(WARN_ROW));
                setTooltip(() -> {
                    List<Warn> w = warnings();
                    if (key >= w.size()) return List.of();
                    List<Component> tip = new ArrayList<>(List.of(warnText(w.get(key))));
                    tip.addAll(ScreenKit.hints(dev.restjack.draconicascension.ui.KeyHints.of().click(K + "warn.hint")));
                    return tip;
                });
                setTooltipDelay(5);
            }

            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
                if (!isMouseOver() || button != 0) return false;
                List<Warn> w = warnings();
                if (key < w.size()) {
                    pickNode(w.get(key).node());
                    tab = 0;
                }
                click();
                return true;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                List<Warn> ws = warnings();
                if (key >= ws.size()) return;
                Warn w = ws.get(key);
                double x = xMin(), y = yMin(), wd = xSize();
                boolean picked = w.node() >= 0 && w.node() == node;
                if (picked) {
                    r.rect(x, y, wd, ySize(), ListColours.picked());
                    r.rect(x, y + 1, 2, ySize() - 2, ListColours.pickedBar());
                } else if (isMouseOver()) r.rect(x, y, wd, ySize(), ListColours.hover());
                Font font = r.font();
                StatusState st = CatalystLogic.alertState(w.severity());
                if (st != null) r.drawString(StatusBox.icon(st), x + 3, y + 1, picked ? ListColours.on(StatusBox.argb(st), false) : StatusBox.onList(st), false);
                else r.rect(x + 4, y + 2, 6, 6, GREY);
                int text = picked ? ListColours.pickedText() : ListColours.text(), dim = picked ? ListColours.pickedDim() : ListColours.dim();
                // #246: the alert lines are written to follow a crystal name; alone on a row they start with a capital
                r.drawString(Texts.trim(font, NetworkMapText.capitalise(w.words().getString()), (int) wd - 16), x + 13, y + 1, text, false);
                if (!w.where().isEmpty()) r.drawString(Texts.trim(font, w.where(), (int) wd - 16), x + 13, y + 10, dim, false);
            }
        }
    }
}

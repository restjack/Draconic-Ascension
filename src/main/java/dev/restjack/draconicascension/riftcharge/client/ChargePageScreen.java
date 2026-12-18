package dev.restjack.draconicascension.riftcharge.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.riftcharge.ChargeLogic;
import dev.restjack.draconicascension.riftcharge.ChargeLogic.Group;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;
import static dev.restjack.draconicascension.riftcharge.client.RiftUi.*;

/**
 * The player's charging page (#46-#48, #52), on a keybind (K by default): what gets charged and in what order, pinned
 * slots (click any slot of your inventory or Curios), below X%, skip batteries, pause, revoke all cards, and every
 * charger your Link Card is paired with: its state, Primary / Backup and priority, and a Locate eye.
 * Same look as the charger screen; 316 x 236.
 */
final class ChargePageScreen extends DaScreen {
    private final View view;
    private int poll;

    ChargePageScreen() {
        this(new View());
    }

    private ChargePageScreen(View view) {
        super(view);
        this.view = view;
        getModularGui().setGuiTitle(Component.translatable("screen.draconicascension.rift_page"));
    }

    @Override
    public void tick() {
        super.tick();
        if (++poll >= 10) {
            poll = 0;
            view.send("get", new JsonObject());
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE && view.belowField != null && view.belowField.isFocused()) {
            view.belowText = Integer.toString(view.integer("below"));
            view.belowField.setFocus(false);
            view.say("edit_cancelled");
            return true;
        }
        if (ChargeClient.PAGE_KEY.matches(event) && (view.belowField == null || !view.belowField.isFocused())) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    void receive(JsonObject msg) {
        view.receive(msg);
    }

    private static final class View implements GuiProvider {
        private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.rift_page");
        private static final String P = "screen.draconicascension.rift_page.";

        /** {@code tip} followed by its key hint lines (#104). */
        private static List<Component> withHints(List<Component> tip, KeyHints hints) {
            List<Component> out = new ArrayList<>(tip);
            out.addAll(ScreenKit.hints(hints));
            return out;
        }
        private static final String K = "screen.draconicascension.rift_page.";
        /** #210: list rows 18 px (style guide 1b). */
        private static final int W = 316, H = 236, ROW = 18;
        private static final String[] GROUP_ICONS = {"g_armor", "g_curios", "g_offhand", "g_hotbar", "g_main"};

        private JsonObject s = new JsonObject();
        private boolean loaded;
        private final RiftUi.Flash flash = new RiftUi.Flash();
        private GuiTextField belowField;
        private String belowText = "100";
        private final Map<String, JsonObject> rows = new HashMap<>();
        private GuiList<String> list;
        private long revokeArmed;

        // ------------------------------------------------------------------ build

        @Override
        public GuiElement<?> createRootElement(ModularGui gui) {
            return FlatWindow.root(gui); // #241: the flat window (style guide 1b)
        }

        @Override
        public void buildGui(ModularGui gui) {
            gui.initStandardGui(W, H);
            GuiElement<?> root = gui.getRoot();
            TOOLKIT.createHeading(root, gui.getGuiTitle(), true);
            // #176: theme and "i" moved from the header to the shared side column (#86)
            // #210: the flat look (style guide 1b)
            SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
            SidePanel.pair(settings, info);
            SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
            side.settings(settings::isOpen, settings::toggle);
            side.info(info::isOpen, info::toggle);

            // Row 1: groups | order | skip batteries | pause | below % | unpin | revoke all my cards
            for (Group g : Group.values()) {
                int bit = 1 << g.ordinal();
                place(toggle(TOOLKIT, root, () -> GROUP_ICONS[g.ordinal()], () -> toggleGroup(g), () -> (integer("groups") & bit) != 0,
                        () -> groupTip(g)), root, 5 + g.ordinal() * 18, 16, 16, 16);
            }
            place(button(TOOLKIT, root, () -> "order_" + ChargeLogic.ORDER_KEYS[Math.floorMod(integer("order"), ChargeLogic.ORDERS.length)],
                    () -> cycleOrder(1), () -> cycleOrder(-1), this::orderTip), root, 99, 16, 16, 16);
            place(toggle(TOOLKIT, root, () -> "battery", this::toggleSkip, this::skipping, this::skipTip), root, 117, 16, 16, 16);
            place(toggle(TOOLKIT, root, () -> UiIcons.PAUSE.sprite(), this::togglePause, () -> bool(s, "paused"),
                    () -> tip("pause", bool(s, "paused"))), root, 135, 16, 16, 16);
            Supplier<List<Component>> belowTip = () -> List.of(TOOLKIT.translate("below"), Component.literal(integer("below") + "%").withStyle(ChatFormatting.GOLD),
                    TOOLKIT.translate("below.info").withStyle(ChatFormatting.GRAY));
            place(new GuiTexture(root, icon(() -> "below")).setTooltip(belowTip), root, 157, 18, 12, 12); // #569: 24 px HD art drawn at 12, like the buttons
            var below = FlatButton.field(TOOLKIT, root, null);
            place(below.container(), root, 172, 18, 26, 12);
            below.container().setTooltip(belowTip);
            belowField = below.field().setMaxLength(3).setFilter(v -> v.matches("\\d*")).setOnEditComplete(this::applyBelow);
            belowField.setTextState(TextState.create(() -> belowText, v -> belowText = v));
            belowField.setEnterPressed(() -> belowField.setFocus(false));
            place(new GuiText(root, Component.literal("%")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTooltip(belowTip),
                    root, 200, 20, 8, 9);
            place(button(TOOLKIT, root, () -> UiIcons.UNPIN.sprite(), this::unpin, this::unpin, () -> List.of(TOOLKIT.translate("unpin"),
                    TOOLKIT.translate("unpin.info", pins().size()).withStyle(ChatFormatting.GRAY))), root, 212, 16, 16, 16);
            place(button(TOOLKIT, root, () -> "revoke", this::revoke, this::revoke, () -> List.of(TOOLKIT.translate("revoke").withStyle(ChatFormatting.RED),
                    TOOLKIT.translate("revoke.info").withStyle(ChatFormatting.GRAY))), root, 230, 16, 16, 16);

            // Inventory pin grid: armor 2x2 + offhand, main 3x9 + hotbar, Curios 5 wide
            new PinGrid(root);

            // Status box
            // #210: the soft status box, tinted by the state
            GuiElement<?> status = SoftStatus.create(root, this::statusLine, this::summaryLine)
                    .setTooltip(() -> List.of(TOOLKIT.translate("box"), statusLine().copy(), summaryLine().copy(),
                            TOOLKIT.translate("box.info").withStyle(ChatFormatting.GRAY)));
            place(status, root, 5, 116, W - 10, 24);

            // Charger list
            // #210: column heads over the row's parts (ChargerRow: state at 14, names at 14 + WORD_W + 1, P/B and priority
            // from the right); the list frame is 5 in and its rows 1 more
            Supplier<List<Component>> listTip = () -> List.of(TOOLKIT.translate("list"), TOOLKIT.translate("list.info").withStyle(ChatFormatting.GRAY));
            int rowX = 6, rowRight = W - 17;
            place(new GuiText(root, TOOLKIT.translate("col.state")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                    .setTooltip(listTip), root, rowX + 14, 143, ChargerRow.WORD_W, 9);
            place(new GuiText(root, this::head).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                    .setTooltip(listTip), root, rowX + 14 + ChargerRow.WORD_W + 1, 143, rowRight - ChargerRow.PB_X - 4 - (rowX + 14 + ChargerRow.WORD_W + 1), 9);
            place(new GuiText(root, TOOLKIT.translate("col.pb")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.CENTER)
                    .setTooltip(() -> List.of(TOOLKIT.translate("col.pb.tip"), TOOLKIT.translate("col.pb.info").withStyle(ChatFormatting.GRAY))),
                    root, rowRight - ChargerRow.PB_X - 2, 143, 18, 9);
            place(new GuiText(root, TOOLKIT.translate("col.prio")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.CENTER)
                    .setTooltip(() -> List.of(TOOLKIT.translate("col.prio.tip"), TOOLKIT.translate("tip.prio.info").withStyle(ChatFormatting.GRAY))),
                    root, rowRight - ChargerRow.PRIO_X - 1, 143, 16, 9);
            GuiRectangle frame = new GuiRectangle(root).rectangle(ListColours::bg, ListColours::edge);
            frame.constrain(LEFT, relative(root.get(LEFT), 5)).constrain(RIGHT, relative(root.get(RIGHT), -16))
                    .constrain(TOP, relative(root.get(TOP), 153)).constrain(BOTTOM, relative(root.get(BOTTOM), -5));
            list = new GuiList<String>(frame).setDisplayBuilder(ChargerRow::new).setItemSpacing(0);
            Constraints.bind(list, frame, 1);
            new GuiText(frame, TOOLKIT.translate("empty")).setTextColour(ListColours::dim).setShadow(false).setEnabled(() -> loaded && rows.isEmpty())
                    .constrain(LEFT, match(frame.get(LEFT))).constrain(RIGHT, match(frame.get(RIGHT)))
                    .constrain(TOP, relative(frame.get(TOP), 6)).constrain(HEIGHT, literal(9));
            var scroll = FlatButton.scrollBar(root, Axis.Y);
            scroll.container().constrain(TOP, match(frame.get(TOP))).constrain(BOTTOM, match(frame.get(BOTTOM)))
                    .constrain(LEFT, relative(frame.get(RIGHT), 1)).constrain(WIDTH, literal(10));
            scroll.slider().setSliderState(list.scrollState()).setScrollableElement(list);

            // last: the windows lie over everything
            GuiElement<?> sb = settings.attach(TOOLKIT, root, 150, SidePanel.TITLE + 13 + SidePanel.ROW + 4, flash::show);
            SidePanel.flatHeading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
            SidePanel.flatThemeRow(sb, 0, 13, flash::show);
            // #204: the Info window grows to its text in both fonts
            info.guide("rift_page").info(TOOLKIT, root, 240, 136, () -> infoTip().subList(1, infoTip().size()), Palette.BG::text, flash::show);

            send("get", new JsonObject());
        }

        // ------------------------------------------------------------------ state

        void send(String a, JsonObject m) {
            m.addProperty("s", "page");
            m.addProperty("a", a);
            ChargeClient.send(m);
        }

        void receive(JsonObject msg) {
            s = msg;
            loaded = true;
            if (msg.has("err")) flash.show(TOOLKIT.translate("err." + msg.get("err").getAsString()).withStyle(good(false)));
            if (belowField == null || !belowField.isFocused()) belowText = Integer.toString(integer("below"));
            rows.clear();
            List<String> keys = new ArrayList<>();
            for (JsonElement e : s.getAsJsonArray("list")) {
                JsonObject r = e.getAsJsonObject();
                rows.put(r.get("at").getAsString(), r);
                keys.add(r.get("at").getAsString());
            }
            if (list != null && !keys.equals(list.getList())) {
                list.getList().clear();
                list.getList().addAll(keys);
                list.markDirty();
            }
        }

        private String str(String k) {
            return s.has(k) ? s.get(k).getAsString() : "";
        }

        int integer(String k) {
            return s.has(k) ? s.get(k).getAsInt() : k.equals("below") ? 100 : k.equals("groups") ? ChargeLogic.ALL_GROUPS : 0;
        }

        private static boolean bool(JsonObject o, String k) {
            return o.has(k) && o.get(k).getAsBoolean();
        }

        private List<Integer> pins() {
            List<Integer> out = new ArrayList<>();
            if (s.has("pins")) for (JsonElement e : s.getAsJsonArray("pins")) out.add(e.getAsInt());
            return out;
        }

        private boolean skipping() {
            return bool(s, "skip") || bool(s, "force");
        }

        void say(String key, Object... args) {
            flash.show(TOOLKIT.translate("msg." + key, args));
        }

        /** False (and says so) until the first data from the server. */
        private boolean ready() {
            if (!loaded) flash.show(ScreenKit.loading());
            return loaded;
        }

        // ------------------------------------------------------------------ actions

        private void toggleGroup(Group g) {
            if (!ready()) return;
            int v = integer("groups") ^ (1 << g.ordinal());
            s.addProperty("groups", v);
            say("group_" + ((v & (1 << g.ordinal())) != 0 ? "on" : "off"), TOOLKIT.translate("group." + g.name().toLowerCase(Locale.ROOT)));
            JsonObject m = new JsonObject();
            m.addProperty("v", v);
            send("groups", m);
        }

        private void cycleOrder(int d) {
            if (!ready()) return;
            int v = Math.floorMod(integer("order") + d, ChargeLogic.ORDERS.length);
            s.addProperty("order", v);
            say("order", TOOLKIT.translate("order." + ChargeLogic.ORDER_KEYS[v]));
            JsonObject m = new JsonObject();
            m.addProperty("v", v);
            send("order", m);
        }

        private void toggleSkip() {
            if (!ready()) return;
            if (bool(s, "force")) {
                say("skip_forced");
                return;
            }
            boolean v = !bool(s, "skip");
            s.addProperty("skip", v);
            say(v ? "skip_on" : "skip_off");
            send("skip", new JsonObject());
        }

        private void togglePause() {
            if (!ready()) return;
            boolean v = !bool(s, "paused");
            s.addProperty("paused", v);
            say(v ? "pause_on" : "pause_off");
            send("pause", new JsonObject());
        }

        private void applyBelow() {
            if (!ready()) return;
            int v = belowText.isEmpty() ? 100 : Math.max(1, Math.min(100, Integer.parseInt(belowText)));
            belowText = Integer.toString(v);
            if (v == integer("below")) return;
            s.addProperty("below", v);
            say(v >= 100 ? "below_always" : "below_set", v);
            JsonObject m = new JsonObject();
            m.addProperty("v", v);
            send("below", m);
        }

        private void unpin() {
            if (!ready()) return;
            int n = pins().size();
            s.add("pins", new JsonArray());
            say(n > 0 ? "unpinned" : "no_pins", n);
            send("unpin", new JsonObject());
        }

        private void pin(int key, Component name) {
            if (!ready()) return;
            List<Integer> p = pins();
            boolean on = !p.contains(key);
            JsonArray a = new JsonArray();
            for (int k : p) if (k != key) a.add(k);
            if (on) a.add(key);
            s.add("pins", a);
            say(on ? (p.isEmpty() ? "pin_first" : "pin_on") : (a.isEmpty() ? "pin_last" : "pin_off"), name);
            JsonObject m = new JsonObject();
            m.addProperty("v", key);
            send("pin", m);
        }

        private void revoke() {
            if (!ready()) return;
            long now = ScreenClock.millis();
            if (now - revokeArmed > 3000) {
                revokeArmed = now;
                flash.show(TOOLKIT.translate("msg.revoke_confirm").withStyle(ChatFormatting.GOLD));
                return;
            }
            revokeArmed = 0;
            flash.show(TOOLKIT.translate("msg.revoked").withStyle(good(false)));
            send("revoke", new JsonObject());
        }

        private void slotPrimary(JsonObject r) {
            if (!ready()) return;
            if (!bool(r, "loaded")) {
                say("offline_edit");
                return;
            }
            boolean v = !bool(r, "pri");
            r.addProperty("pri", v);
            say(v ? "primary" : "backup", name(r));
            JsonObject m = new JsonObject();
            m.addProperty("at", r.get("at").getAsString());
            m.addProperty("pri", v);
            send("slot", m);
        }

        private void slotPriority(JsonObject r, int d) {
            if (!ready()) return;
            if (!bool(r, "loaded")) {
                say("offline_edit");
                return;
            }
            int before = r.get("p").getAsInt(), after = ChargeLogic.clampPriority(before + d);
            r.addProperty("p", after);
            say(after == before ? "prio_limit" : "prio_set", name(r), after);
            JsonObject m = new JsonObject();
            m.addProperty("at", r.get("at").getAsString());
            m.addProperty("d", d);
            send("slot", m);
        }

        private void locate(JsonObject r) {
            if (!r.has("x")) {
                say("hidden", dimName(r.get("dim").getAsString()));
                return;
            }
            var level = Minecraft.getInstance().level;
            BlockPos p = new BlockPos(r.get("x").getAsInt(), r.get("y").getAsInt(), r.get("z").getAsInt());
            if (level == null || !level.dimension().identifier().toString().equals(r.get("dim").getAsString())) {
                say("other_dim", dimName(r.get("dim").getAsString()), at(r));
                return;
            }
            flash.show(LocateButton.click(p, p, Component.literal(name(r)))); // shared Locate (#91)
        }

        // ------------------------------------------------------------------ text

        private List<Component> tip(String key, boolean on) {
            return List.of(TOOLKIT.translate(key), onOff(TOOLKIT, on), TOOLKIT.translate(key + ".info").withStyle(ChatFormatting.GRAY));
        }

        private List<Component> groupTip(Group g) {
            boolean on = (integer("groups") & (1 << g.ordinal())) != 0;
            String k = "group." + g.name().toLowerCase(Locale.ROOT);
            List<Component> t = new ArrayList<>(List.of(TOOLKIT.translate(k), onOff(TOOLKIT, on), TOOLKIT.translate(k + ".info").withStyle(ChatFormatting.GRAY)));
            if (g == Group.CURIOS && !bool(s, "curios")) t.add(TOOLKIT.translate("group.curios.none").withStyle(ChatFormatting.DARK_GRAY));
            return t;
        }

        private List<Component> orderTip() {
            String k = ChargeLogic.ORDER_KEYS[Math.floorMod(integer("order"), ChargeLogic.ORDERS.length)];
            return withHints(List.of(TOOLKIT.translate("order"), TOOLKIT.translate("order." + k).withStyle(ChatFormatting.GOLD),
                    TOOLKIT.translate("order.info").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
        }

        private List<Component> skipTip() {
            List<Component> t = new ArrayList<>(tip("skip", skipping()));
            if (bool(s, "force")) t.add(TOOLKIT.translate("skip.forced").withStyle(ChatFormatting.GOLD));
            return t;
        }

        private Component statusLine() {
            if (flash.get() != null) return flash.get();
            if (!loaded) return TOOLKIT.translate("loading");
            // #101: green = working, amber = waiting, red = stopped
            // #210: paused is the player's choice and one click undoes it: amber hourglass, not the red cross
            if (bool(s, "paused")) return StatusBox.paint(TOOLKIT.translate("sum.paused"), ChargeLogic.PAUSED);
            if (!str("lead").isEmpty())
                return StatusBox.paint(TOOLKIT.translate(bool(s, "leadPrimary") ? "sum.charging" : "sum.backup", str("lead"), NumberFormat.shortNum(s.get("sec").getAsLong() / 20)), StatusState.WORKING);
            if (rows.isEmpty()) return StatusBox.paint(TOOLKIT.translate("sum.no_chargers"), StatusState.WAITING);
            return StatusBox.paint(TOOLKIT.translate("sum.idle"), StatusState.WAITING);
        }

        /**
         * "Armor first · Batteries off · Below 80% · 2 pinned". #210: plain words with " · " between them, as the other
         * status boxes' line 2 (they ran together in four colours before).
         */
        private Component summaryLine() {
            MutableComponent c = Component.empty()
                    .append(TOOLKIT.translate("summary.order", TOOLKIT.translate("order." + ChargeLogic.ORDER_KEYS[Math.floorMod(integer("order"), 4)])))
                    .append(SEP).append(TOOLKIT.translate(skipping() ? "summary.skip" : "summary.batteries"))
                    .append(SEP).append(integer("below") >= 100 ? TOOLKIT.translate("summary.always") : TOOLKIT.translate("summary.below", integer("below")));
            int n = pins().size();
            if (n > 0) c.append(SEP).append(TOOLKIT.translate("summary.pinned", n));
            return c;
        }

        /** The gap between line 2's parts (#210). */
        private static final String SEP = " \u00b7 ";

        private Component head() {
            return TOOLKIT.translate("head", rows.size());
        }

        private List<Component> infoTip() {
            return List.of(TOOLKIT.translate("info.title"),
                    TOOLKIT.translate("info.what").withStyle(ChatFormatting.GRAY),
                    TOOLKIT.translate("info.pins").withStyle(ChatFormatting.GRAY),
                    TOOLKIT.translate("info.failover").withStyle(ChatFormatting.GRAY),
                    TOOLKIT.translate("info.privacy").withStyle(ChatFormatting.GRAY),
                    TOOLKIT.translate("info.key", ChargeClient.PAGE_KEY.getTranslatedKeyMessage()).withStyle(ChatFormatting.DARK_GRAY));
        }

        private static String name(JsonObject r) {
            String n = r.get("name").getAsString();
            if (!n.isEmpty()) return n;
            return Component.translatable(dev.restjack.draconicascension.ui.CreativeTier.blockKey(r.has("cr"), ChargeLogic.TIER_NAMES[r.get("tier").getAsInt()], dev.restjack.draconicascension.riftcharge.RiftCharge.FAMILY)).getString(); // #193
        }

        private static String at(JsonObject r) {
            return r.get("x").getAsInt() + ", " + r.get("y").getAsInt() + ", " + r.get("z").getAsInt();
        }

        private static String dimName(String dim) {
            int i = dim.indexOf(':');
            return i >= 0 ? dim.substring(i + 1) : dim;
        }

        // ------------------------------------------------------------------ pin grid

        /**
         * The player's own slots, live from the client inventory. Click = pin / unpin. Gold frame = pinned; dimmed = its
         * group is off; an energy bar under every item that holds power.
         */
        private final class PinGrid extends GuiElement<PinGrid> implements BackgroundRender {
            private record Cell(int key, double x, double y) {}

            private final List<Cell> cells = new ArrayList<>();
            private double mx, my;

            PinGrid(@NotNull GuiParent<?> parent) {
                super(parent);
                place(this, (GuiElement<?>) parent, 0, 34, W, 80); // own area only, so it never covers other controls' tooltips
                int y0 = 2;
                for (int i = 0; i < 4; i++) cells.add(new Cell(ChargeLogic.key(Group.ARMOR, 3 - i), 5 + (i % 2) * 18, y0 + (i / 2) * 18));
                cells.add(new Cell(ChargeLogic.key(Group.OFFHAND, 0), 5, y0 + 40));
                for (int i = 0; i < 27; i++) cells.add(new Cell(ChargeLogic.key(Group.MAIN, i), 45 + (i % 9) * 18, y0 + (i / 9) * 18));
                for (int i = 0; i < 9; i++) cells.add(new Cell(ChargeLogic.key(Group.HOTBAR, i), 45 + i * 18, y0 + 58));
                for (int i = 0; i < 20; i++) cells.add(new Cell(ChargeLogic.key(Group.CURIOS, i), 213 + (i % 5) * 18, y0 + (i / 5) * 18 + (i >= 15 ? 4 : 0)));
                setTooltip(this::tip);
                setTooltipDelay(5);
            }

            private static net.neoforged.neoforge.items.IItemHandlerModifiable curios() {
                return dev.restjack.draconicascension.riftcharge.ChargeService.curios(Minecraft.getInstance().player);
            }

            private ItemStack stack(int key) {
                return stack(key, ChargeLogic.groupOf(key) == Group.CURIOS ? curios() : null);
            }

            /** @param c the curios handler, resolved once by the caller (only read for curios keys) */
            private ItemStack stack(int key, net.neoforged.neoforge.items.IItemHandlerModifiable c) {
                var p = Minecraft.getInstance().player;
                if (p == null) return ItemStack.EMPTY;
                int i = ChargeLogic.indexOf(key);
                return switch (ChargeLogic.groupOf(key)) {
                    case ARMOR -> p.getInventory().getItem(36 + i);
                    case OFFHAND -> p.getInventory().getItem(40);
                    case HOTBAR -> p.getInventory().getItem(i);
                    case MAIN -> p.getInventory().getItem(9 + i);
                    case CURIOS -> c == null || i >= c.getSlots() ? ItemStack.EMPTY : c.getStackInSlot(i);
                };
            }

            private boolean exists(int key) {
                return ChargeLogic.groupOf(key) != Group.CURIOS || exists(key, curios());
            }

            private boolean exists(int key, net.neoforged.neoforge.items.IItemHandlerModifiable c) {
                return ChargeLogic.groupOf(key) != Group.CURIOS || (c != null && ChargeLogic.indexOf(key) < c.getSlots());
            }

            private Cell hit(double x, double y) {
                for (Cell c : cells) {
                    double cx = xMin() + c.x, cy = yMin() + c.y;
                    if (x >= cx && x < cx + 18 && y >= cy && y < cy + 18 && exists(c.key)) return c;
                }
                return null;
            }

            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
                Cell c = hit(mouseX, mouseY);
                if (c == null || button != 0) return false;
                pin(c.key, slotName(c.key));
                UiSounds.Client.click();
                return true;
            }

            private Component slotName(int key) {
                Group g = ChargeLogic.groupOf(key);
                int i = ChargeLogic.indexOf(key);
                return switch (g) {
                    case ARMOR -> TOOLKIT.translate("slot.armor." + i);
                    case OFFHAND -> TOOLKIT.translate("slot.offhand");
                    default -> TOOLKIT.translate("slot." + g.name().toLowerCase(Locale.ROOT), i + 1);
                };
            }

            private List<Component> tip() {
                Cell c = hit(mx, my);
                if (c == null) return List.of();
                ItemStack st = stack(c.key);
                boolean pinned = pins().contains(c.key), groupOn = (integer("groups") & (1 << ChargeLogic.groupOf(c.key).ordinal())) != 0;
                List<Component> t = new ArrayList<>();
                t.add(slotName(c.key).copy().withStyle(ChatFormatting.AQUA));
                if (!st.isEmpty()) {
                    t.add(st.getHoverName());
                    if (EnergyUtils.isEnergyItem(st)) t.add(Component.literal(NumberFormat.shortNum(EnergyUtils.getEnergyStored(st)) + " / "
                            + NumberFormat.op(EnergyUtils.getMaxEnergyStored(st))).withStyle(ChatFormatting.GOLD));
                    else t.add(TOOLKIT.translate("slot.no_energy").withStyle(ChatFormatting.DARK_GRAY));
                }
                if (!groupOn) t.add(TOOLKIT.translate("slot.group_off").withStyle(ChatFormatting.RED));
                t.add(TOOLKIT.translate(pinned ? "slot.pinned" : pins().isEmpty() ? "slot.all" : "slot.not_pinned")
                        .withStyle(pinned ? ChatFormatting.GOLD : ChatFormatting.GRAY));
                t.add(TOOLKIT.translate(pinned ? "slot.click_unpin" : "slot.click_pin").withStyle(ChatFormatting.DARK_GRAY));
                return t;
            }

            @Override
            public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
                mx = mouseX;
                my = mouseY;
                List<Integer> pins = pins();
                var curios = curios(); // once per frame, not twice per curio cell
                int groups = integer("groups");
                Font font = render.font();
                for (Cell c : cells) {
                    if (!exists(c.key, curios)) continue;
                    double x = xMin() + c.x, y = yMin() + c.y;
                    boolean pinned = pins.contains(c.key), on = (groups & (1 << ChargeLogic.groupOf(c.key).ordinal())) != 0;
                    FlatButton.slot(render, x, y); // #210: flat slot
                    ItemStack st = stack(c.key, curios);
                    if (!st.isEmpty()) {
                        render.renderItem(st, x + 1, y + 1);
                        var energy = EnergyUtils.getStorage(st); // one capability lookup per stack, not three
                        long max = energy == null ? 0 : energy.getMaxOPStored();
                        if (max > 0) {
                            double f = Math.min(1, energy.getOPStored() / (double) max);
                            render.rect(x + 2, y + 15, 14, 1, 0xFF333333);
                            render.rect(x + 2, y + 15, Math.max(1, 14 * f), 1, f >= 1 ? GOOD : VALUE);
                        }
                    }
                    if (!on || (!pins.isEmpty() && !pinned)) render.rect(x + 1, y + 1, 16, 16, UiIcons.OFF_DIM);
                    if (pinned) render.borderRect(x, y, 18, 18, 1, 0, pinFrame(com.brandon3055.brandonscore.BCConfig.darkMode)); // #242: darker on light
                    if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) render.rect(x + 1, y + 1, 16, 16, 0x40FFFFFF);
                }
                if (!bool(s, "curios")) render.drawString(RiftUi.fit(font, TOOLKIT.translate("grid.no_curios").getString(), 90),
                        xMin() + 213, yMin() + 6, ListColours.dim(), false);
            }
        }

        // ------------------------------------------------------------------ charger row

        /**
         * One charger: [eye] status · name · owner · where .... [P/B] [prio]. Click the eye or the name to locate it, the
         * P/B mark to switch Primary / Backup, the priority to step it (right-click = down).
         */
        private final class ChargerRow extends GuiElement<ChargerRow> implements BackgroundRender {
            static final int PB_X = 34, PRIO_X = 18;
            /** The status word's column, icon included (#179: 50 before the icon; "\u231b No power" is 59 px in the pixel font). */
            static final int WORD_W = 60;
            private final String key;
            private double mx;

            ChargerRow(@NotNull GuiParent<?> parent, String key) {
                super(parent);
                this.key = key;
                constrain(HEIGHT, literal(ROW));
                setTooltip(this::tip);
                setTooltipDelay(5);
            }

            private JsonObject row() {
                return rows.get(key);
            }

            /** 0 eye, 1 name, 2 P/B, 3 priority. */
            private int zone(double x) {
                double l = x - xMin(), r = xMax() - x;
                if (l < 12) return 0;
                if (r <= PRIO_X) return 3;
                if (r <= PB_X) return 2;
                return 1;
            }

            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
                JsonObject r = row();
                if (r == null || !isMouseOver() || !loaded) return false;
                int z = zone(mouseX);
                if (z == 3) slotPriority(r, button == 1 ? -1 : 1);
                else if (button != 0) return false;
                else if (z == 2) slotPrimary(r);
                else locate(r);
                UiSounds.Client.click();
                return true;
            }

            /** The row's state word with its mark in front: the state's icon (#102), or the grey idle mark on standby (#210). */
            private static String stateWord(String text, String st) {
                if (!ChargeLogic.pageIdle(st)) return StatusBox.prefixed(text, ChargeLogic.pageState(st));
                return net.minecraft.client.resources.language.I18n.get(P + "status.icon.idle") + " " + text;
            }

            private boolean lit(JsonObject r) {
                return r.has("x") && LocateButton.isOn(new BlockPos(r.get("x").getAsInt(), r.get("y").getAsInt(), r.get("z").getAsInt()));
            }

            private KeyHints locateHint(JsonObject r) {
                return LocateButton.hint(lit(r));
            }

            private List<Component> tip() {
                JsonObject r = row();
                if (r == null) return List.of();
                String st = r.get("st").getAsString().toLowerCase(Locale.ROOT);
                return switch (zone(mx)) {
                    case 0 -> ScreenKit.hints(locateHint(r));
                    case 2 -> withHints(List.of(TOOLKIT.translate(bool(r, "pri") ? "tip.primary" : "tip.backup")), KeyHints.of().click(P + "tip.pb.info"));
                    case 3 -> withHints(List.of(TOOLKIT.translate("tip.prio", r.get("p").getAsInt()), TOOLKIT.translate("tip.prio.info").withStyle(ChatFormatting.GRAY)),
                            KeyHints.of().click(P + "tip.prio.up").rightClick(P + "tip.prio.down"));
                    default -> {
                        List<Component> t = new ArrayList<>();
                        t.add(Component.literal(name(r)).withStyle(ChatFormatting.AQUA));
                        StatusState state = ChargeLogic.pageState(st); // #179: the state's icon and colour (#102); tooltips are dark
                        String word = stateWord(TOOLKIT.translate("status." + st).getString(), st);
                        t.add(ChargeLogic.pageIdle(st) ? Component.literal(word).withStyle(ChatFormatting.GRAY) : Component.literal(word).withColor(state.colour(true)));
                        t.add(TOOLKIT.translate("status." + st + ".info").withStyle(ChatFormatting.DARK_GRAY));
                        t.add(TOOLKIT.translate("tip.owner", r.get("owner").getAsString()).withStyle(ChatFormatting.GRAY));
                        t.add(r.has("x") ? TOOLKIT.translate("tip.at", at(r), dimName(r.get("dim").getAsString())).withStyle(ChatFormatting.GRAY)
                                : TOOLKIT.translate("tip.hidden", dimName(r.get("dim").getAsString())).withStyle(ChatFormatting.GRAY));
                        t.addAll(ScreenKit.hints(locateHint(r)));
                        yield t;
                    }
                };
            }

            @Override
            public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
                mx = mouseX;
                JsonObject r = row();
                if (r == null) return;
                Font font = render.font();
                double x = xMin(), y = yMin(), right = xMax();
                boolean hover = isMouseOver(), lit = lit(r);
                int zone = zone(mouseX);
                String st = r.get("st").getAsString();
                if (hover) render.rect(x, y, xSize(), ySize(), ListColours.hover());
                if (st.equals("ACTIVE")) render.rect(x, y + 2, 2, ySize() - 4, ListColours.pickedBar());
                // #210: 18 px rows, everything centred
                double ty = y + (ROW - 8) / 2.0;
                // eye
                LocateButton.drawEye(render, x + 2, y + (ROW - 9) / 2.0, lit, hover && zone == 0, r.has("x"));
                // status word: the shared state word, its icon in front (#179, the #102 rule)
                // #210: standby has its own grey idle mark, so it no longer shares offline's hourglass
                String word = stateWord(TOOLKIT.translate("status." + st.toLowerCase(Locale.ROOT) + ".short").getString(), st);
                render.drawString(RiftUi.fit(font, word, WORD_W), x + 14, ty, ChargeLogic.pageIdle(st) ? ListColours.dim() : StatusBox.onList(ChargeLogic.pageState(st)), false);
                // name · owner · where: only the names may shorten (both in full in the tooltip, with the dimension).
                // #207: when the names would be cut beside the place, the place goes on a second line
                String where = r.has("x") ? at(r) : TOOLKIT.translate("hidden_short").getString();
                double tx = x + 14 + WORD_W + 1;
                int room = (int) (right - PB_X - 4 - tx), colour = lit ? ListColours.on(VALUE) : ListColours.text();
                String name = name(r), owner = r.get("owner").getAsString();
                if (RiftUi.oneLine(font, name + "  " + owner, "  " + where, room))
                    render.drawString(name + "  " + owner + "  " + where, tx, ty, colour, false);
                else {
                    render.drawString(nameAndOwner(font, name, owner, room), tx, y + RiftUi.LINE1, colour, false);
                    render.drawString(RiftUi.fit(font, where, room), tx, y + RiftUi.LINE2, colour, false);
                }
                // P/B and priority: small flat buttons (#210), P picked blue
                double pb = right - PB_X;
                boolean pri = bool(r, "pri");
                int pc = FlatButton.face(render, pb, y + 3, 14, 12, hover && zone == 2, pri, true);
                render.drawString(pri ? "P" : "B", pb + 7 - font.width(pri ? "P" : "B") / 2.0, y + 5, pc, false);
                double px = right - PRIO_X;
                int prc = FlatButton.face(render, px, y + 3, 14, 12, hover && zone == 3, false, true);
                String prio = Integer.toString(r.get("p").getAsInt());
                render.drawString(prio, px + 7 - font.width(prio) / 2.0, y + 5, prc, false);
            }
        }
    }
}

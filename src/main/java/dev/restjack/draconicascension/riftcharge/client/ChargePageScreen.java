package dev.restjack.draconicascension.riftcharge.client;

import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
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
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Direction;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modulargui.templates.ButtonRow;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.fieldcrystal.client.FieldHighlight;
import dev.restjack.draconicascension.riftcharge.ChargeLogic;
import dev.restjack.draconicascension.riftcharge.ChargeLogic.Group;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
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
 * slots (click any slot of your inventory or Curios), below X%, skip batteries, pause, revoke all cards, the Rift Link
 * channel, and every charger holding your card with its state, Primary / Backup and priority, and a Locate eye.
 * Same look as the charger screen; 316 x 236.
 */
final class ChargePageScreen extends ModularGuiScreen {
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
        private static final String K = "screen.draconicascension.rift_page.";
        private static final int W = 316, H = 236, ROW = 11, HL_TICKS = 20 * 30, HL_RGB = 0xC890FF;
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
            ButtonRow buttons = ButtonRow.topRightInside(root, Direction.DOWN, 3, 3).setSpacing(1);
            buttons.addButton(TOOLKIT::createThemeButton);
            buttons.addButton(e -> TOOLKIT.createIconButton(e, 12, BCGuiTextures.getter("info_panel")).setTooltip(this::infoTip));

            // Row 1: groups | order | skip batteries | pause | below % | unpin | revoke | Rift Link channel
            for (Group g : Group.values()) {
                int bit = 1 << g.ordinal();
                place(toggle(TOOLKIT, root, () -> GROUP_ICONS[g.ordinal()], () -> toggleGroup(g), () -> (integer("groups") & bit) != 0,
                        () -> groupTip(g)), root, 5 + g.ordinal() * 18, 16, 16, 16);
            }
            place(button(TOOLKIT, root, () -> "order_" + ChargeLogic.ORDER_KEYS[Math.floorMod(integer("order"), ChargeLogic.ORDERS.length)],
                    () -> cycleOrder(1), () -> cycleOrder(-1), this::orderTip), root, 99, 16, 16, 16);
            place(toggle(TOOLKIT, root, () -> "battery", this::toggleSkip, this::skipping, this::skipTip), root, 117, 16, 16, 16);
            place(toggle(TOOLKIT, root, () -> "pause", this::togglePause, () -> bool(s, "paused"),
                    () -> tip("pause", bool(s, "paused"))), root, 135, 16, 16, 16);
            Supplier<List<Component>> belowTip = () -> List.of(TOOLKIT.translate("below"), Component.literal(integer("below") + "%").withStyle(ChatFormatting.GOLD),
                    TOOLKIT.translate("below.info").withStyle(ChatFormatting.GRAY));
            place(new GuiTexture(root, icon(() -> "below")).setTooltip(belowTip), root, 155, 16, 16, 16);
            var below = TOOLKIT.createTextField(root);
            place(below.container(), root, 172, 18, 26, 12);
            below.container().setTooltip(belowTip);
            belowField = below.field().setMaxLength(3).setFilter(v -> v.matches("\\d*")).setOnEditComplete(this::applyBelow);
            belowField.setTextState(TextState.create(() -> belowText, v -> belowText = v));
            belowField.setEnterPressed(() -> belowField.setFocus(false));
            place(new GuiText(root, Component.literal("%")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT), root, 200, 20, 8, 9);
            place(button(TOOLKIT, root, () -> "unpin", this::unpin, this::unpin, () -> List.of(TOOLKIT.translate("unpin"),
                    TOOLKIT.translate("unpin.info", pins().size()).withStyle(ChatFormatting.GRAY))), root, 212, 16, 16, 16);
            place(button(TOOLKIT, root, () -> "revoke", this::revoke, this::revoke, () -> List.of(TOOLKIT.translate("revoke").withStyle(ChatFormatting.RED),
                    TOOLKIT.translate("revoke.info").withStyle(ChatFormatting.GRAY))), root, 230, 16, 16, 16);
            place(button(TOOLKIT, root, () -> str("link").isEmpty() ? "no_channel" : "link", () -> cycleLink(1), () -> cycleLink(-1), this::linkTip),
                    root, 248, 16, 16, 16);
            place(new GuiText(root, this::linkShort).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                    .setTooltip(this::linkTip), root, 266, 20, W - 266 - 19, 9);

            // Inventory pin grid: armor 2x2 + offhand, main 3x9 + hotbar, Curios 5 wide
            new PinGrid(root);

            // Status box
            GuiRectangle status = new GuiRectangle(root).shadedRect(Palette.SubItem::accentLight, Palette.SubItem::accentDark, Palette.SubItem::fill);
            place(status, root, 5, 116, W - 10, 24);
            place(new GuiText(status, this::statusLine).setTextColour(Palette.SubItem::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                    status, 3, 3, W - 16, 9);
            place(new GuiText(status, this::summaryLine).setTextColour(Palette.SubItem::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                    status, 3, 13, W - 16, 9);

            // Charger list
            place(new GuiText(root, this::head).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                    .setTooltip(() -> List.of(TOOLKIT.translate("list"), TOOLKIT.translate("list.info").withStyle(ChatFormatting.GRAY))),
                    root, 6, 143, W - 30, 9);
            GuiRectangle frame = new GuiRectangle(root).rectangle(LIST_BG, LIST_EDGE);
            frame.constrain(LEFT, relative(root.get(LEFT), 5)).constrain(RIGHT, relative(root.get(RIGHT), -16))
                    .constrain(TOP, relative(root.get(TOP), 153)).constrain(BOTTOM, relative(root.get(BOTTOM), -5));
            list = new GuiList<String>(frame).setDisplayBuilder(ChargerRow::new).setItemSpacing(0);
            Constraints.bind(list, frame, 1);
            new GuiText(frame, TOOLKIT.translate("empty")).setTextColour(DIM).setShadow(false).setEnabled(() -> loaded && rows.isEmpty())
                    .constrain(LEFT, match(frame.get(LEFT))).constrain(RIGHT, match(frame.get(RIGHT)))
                    .constrain(TOP, relative(frame.get(TOP), 6)).constrain(HEIGHT, literal(9));
            var scroll = TOOLKIT.vanillaScrollBar(root, Axis.Y);
            scroll.container().constrain(TOP, match(frame.get(TOP))).constrain(BOTTOM, match(frame.get(BOTTOM)))
                    .constrain(LEFT, relative(frame.get(RIGHT), 1)).constrain(WIDTH, literal(10));
            scroll.slider().setSliderState(list.scrollState()).setScrollableElement(list);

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

        // ------------------------------------------------------------------ actions

        private void toggleGroup(Group g) {
            if (!loaded) return;
            int v = integer("groups") ^ (1 << g.ordinal());
            s.addProperty("groups", v);
            say("group_" + ((v & (1 << g.ordinal())) != 0 ? "on" : "off"), TOOLKIT.translate("group." + g.name().toLowerCase(Locale.ROOT)));
            JsonObject m = new JsonObject();
            m.addProperty("v", v);
            send("groups", m);
        }

        private void cycleOrder(int d) {
            if (!loaded) return;
            int v = Math.floorMod(integer("order") + d, ChargeLogic.ORDERS.length);
            s.addProperty("order", v);
            say("order", TOOLKIT.translate("order." + ChargeLogic.ORDER_KEYS[v]));
            JsonObject m = new JsonObject();
            m.addProperty("v", v);
            send("order", m);
        }

        private void toggleSkip() {
            if (!loaded) return;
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
            if (!loaded) return;
            boolean v = !bool(s, "paused");
            s.addProperty("paused", v);
            say(v ? "pause_on" : "pause_off");
            send("pause", new JsonObject());
        }

        private void applyBelow() {
            if (!loaded) return;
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
            if (!loaded) return;
            int n = pins().size();
            s.add("pins", new JsonArray());
            say(n > 0 ? "unpinned" : "no_pins", n);
            send("unpin", new JsonObject());
        }

        private void pin(int key, Component name) {
            if (!loaded) return;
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
            if (!loaded) return;
            long now = System.currentTimeMillis();
            if (now - revokeArmed > 3000) {
                revokeArmed = now;
                flash.show(TOOLKIT.translate("msg.revoke_confirm").withStyle(ChatFormatting.GOLD));
                return;
            }
            revokeArmed = 0;
            flash.show(TOOLKIT.translate("msg.revoked").withStyle(good(false)));
            send("revoke", new JsonObject());
        }

        private void cycleLink(int d) {
            if (!loaded) return;
            if (integer("lt") < 0 && str("link").isEmpty()) {
                say("no_module");
                return;
            }
            JsonArray chans = s.getAsJsonArray("chans");
            if (chans == null || chans.isEmpty()) {
                say(bool(s, "api") ? "no_channels" : "no_engine");
                return;
            }
            List<String> ids = new ArrayList<>();
            ids.add("");
            for (var c : chans) ids.add(c.getAsJsonObject().get("id").getAsString());
            int i = Math.floorMod(ids.indexOf(str("link")) + d, ids.size());
            s.addProperty("link", ids.get(i));
            String n = i == 0 ? "" : chans.get(i - 1).getAsJsonObject().get("n").getAsString();
            s.addProperty("linkName", n);
            say(i == 0 ? "link_none" : "link_set", n);
            JsonObject m = new JsonObject();
            m.addProperty("v", ids.get(i));
            send("link", m);
        }

        private void slotPrimary(JsonObject r) {
            if (!loaded) return;
            if (r.get("slot").getAsInt() < 0) {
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
            if (!loaded) return;
            if (r.get("slot").getAsInt() < 0) {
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
            say(FieldHighlight.toggle(p, p, HL_TICKS, HL_RGB) ? "locate_on" : "locate_off", name(r), at(r));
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
            return List.of(TOOLKIT.translate("order"), TOOLKIT.translate("order." + k).withStyle(ChatFormatting.GOLD),
                    TOOLKIT.translate("order.info").withStyle(ChatFormatting.GRAY));
        }

        private List<Component> skipTip() {
            List<Component> t = new ArrayList<>(tip("skip", skipping()));
            if (bool(s, "force")) t.add(TOOLKIT.translate("skip.forced").withStyle(ChatFormatting.GOLD));
            return t;
        }

        private Component linkShort() {
            if (integer("lt") < 0) return TOOLKIT.translate("link.no_module").withStyle(ChatFormatting.DARK_GRAY);
            if (str("link").isEmpty()) return TOOLKIT.translate("link.off").withStyle(ChatFormatting.GRAY);
            return Component.literal(str("linkName")).withStyle(good(bool(s, "linkOk")));
        }

        private List<Component> linkTip() {
            int lt = integer("lt");
            List<Component> t = new ArrayList<>();
            t.add(TOOLKIT.translate("link"));
            t.add(lt < 0 ? TOOLKIT.translate("link.no_module").withStyle(ChatFormatting.RED)
                    : TOOLKIT.translate("link.tier", Component.translatable("tech_level.draconicevolution." + ChargeLogic.TIER_NAMES[lt])).withStyle(ChatFormatting.GOLD));
            if (!str("link").isEmpty()) t.add(TOOLKIT.translate(bool(s, "linkOk") ? "link.ok" : "link.down", str("linkName"))
                    .withStyle(bool(s, "linkOk") ? ChatFormatting.GREEN : ChatFormatting.RED));
            t.add(TOOLKIT.translate("link.info").withStyle(ChatFormatting.GRAY));
            return t;
        }

        private Component statusLine() {
            if (flash.get() != null) return flash.get();
            if (!loaded) return TOOLKIT.translate("loading");
            if (bool(s, "paused")) return TOOLKIT.translate("sum.paused").withStyle(good(false));
            if (!str("lead").isEmpty())
                return TOOLKIT.translate(bool(s, "leadPrimary") ? "sum.charging" : "sum.backup", str("lead"), ChargeLogic.shortNumber(s.get("sec").getAsLong() / 20))
                        .withStyle(bool(s, "leadPrimary") ? good(true) : ChatFormatting.GOLD);
            if (rows.isEmpty() && integer("lt") < 0) return TOOLKIT.translate("sum.no_chargers");
            return TOOLKIT.translate("sum.idle");
        }

        /** "Order: Armor first  Batteries skipped  Below 80%  2 pinned" */
        private Component summaryLine() {
            MutableComponent c = Component.empty()
                    .append(TOOLKIT.translate("summary.order", TOOLKIT.translate("order." + ChargeLogic.ORDER_KEYS[Math.floorMod(integer("order"), 4)]).withStyle(value())))
                    .append("  ").append(TOOLKIT.translate(skipping() ? "summary.skip" : "summary.batteries").withStyle(good(!skipping())))
                    .append("  ").append(integer("below") >= 100 ? TOOLKIT.translate("summary.always") : TOOLKIT.translate("summary.below", integer("below")).withStyle(value()));
            int n = pins().size();
            if (n > 0) c.append("  ").append(TOOLKIT.translate("summary.pinned", n).withStyle(ChatFormatting.GOLD));
            return c;
        }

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
            return n.isEmpty() ? Component.translatable("block.draconicascension." + ChargeLogic.TIER_NAMES[r.get("tier").getAsInt()] + "_rift_charger").getString() : n;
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
                mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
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
                    if (EnergyUtils.isEnergyItem(st)) t.add(Component.literal(ChargeLogic.shortNumber(EnergyUtils.getEnergyStored(st)) + " / "
                            + ChargeLogic.shortNumber(EnergyUtils.getMaxEnergyStored(st)) + " OP").withStyle(ChatFormatting.GOLD));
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
                    render.texRect(BCGuiTextures.getThemed("slot"), x, y, 18, 18);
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
                    if (!on || (!pins.isEmpty() && !pinned)) render.rect(x + 1, y + 1, 16, 16, 0x90202020);
                    if (pinned) render.borderRect(x, y, 18, 18, 1, 0, 0xFFFFD77A);
                    if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) render.rect(x + 1, y + 1, 16, 16, 0x40FFFFFF);
                }
                if (!bool(s, "curios")) render.drawString(RiftUi.fit(font, TOOLKIT.translate("grid.no_curios").getString(), 90),
                        xMin() + 213, yMin() + 6, DIM, false);
            }
        }

        // ------------------------------------------------------------------ charger row

        /**
         * One charger: [eye] status · name · owner · where .... [P/B] [prio]. Click the eye or the name to locate it, the
         * P/B mark to switch Primary / Backup, the priority to step it (right-click = down).
         */
        private final class ChargerRow extends GuiElement<ChargerRow> implements BackgroundRender {
            private static final int PB_X = 34, PRIO_X = 18;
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
                mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
                return true;
            }

            private boolean lit(JsonObject r) {
                return r.has("x") && FieldHighlight.isOn(new BlockPos(r.get("x").getAsInt(), r.get("y").getAsInt(), r.get("z").getAsInt()));
            }

            private int statusColour(String st) {
                return switch (st) {
                    case "ACTIVE" -> GOOD;
                    case "STANDBY" -> VALUE;
                    case "NO_POWER", "OUT_OF_RANGE" -> WARN;
                    case "OFFLINE" -> DIM;
                    default -> BAD;
                };
            }

            private List<Component> tip() {
                JsonObject r = row();
                if (r == null) return List.of();
                String st = r.get("st").getAsString().toLowerCase(Locale.ROOT);
                return switch (zone(mx)) {
                    case 0 -> List.of(TOOLKIT.translate(lit(r) ? "tip.locate.off" : "tip.locate"));
                    case 2 -> List.of(TOOLKIT.translate(bool(r, "pri") ? "tip.primary" : "tip.backup"), TOOLKIT.translate("tip.pb.info").withStyle(ChatFormatting.GRAY));
                    case 3 -> List.of(TOOLKIT.translate("tip.prio", r.get("p").getAsInt()), TOOLKIT.translate("tip.prio.info").withStyle(ChatFormatting.GRAY));
                    default -> {
                        List<Component> t = new ArrayList<>();
                        t.add(Component.literal(name(r)).withStyle(ChatFormatting.AQUA));
                        t.add(TOOLKIT.translate("status." + st).withStyle(st.equals("active") ? ChatFormatting.GREEN : ChatFormatting.GRAY));
                        t.add(TOOLKIT.translate("status." + st + ".info").withStyle(ChatFormatting.DARK_GRAY));
                        t.add(TOOLKIT.translate("tip.owner", r.get("owner").getAsString()).withStyle(ChatFormatting.GRAY));
                        t.add(r.has("x") ? TOOLKIT.translate("tip.at", at(r), dimName(r.get("dim").getAsString())).withStyle(ChatFormatting.GRAY)
                                : TOOLKIT.translate("tip.hidden", dimName(r.get("dim").getAsString())).withStyle(ChatFormatting.GRAY));
                        t.add(TOOLKIT.translate(lit(r) ? "tip.locate.off" : "tip.locate").withStyle(ChatFormatting.DARK_AQUA));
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
                if (hover) render.rect(x, y, xSize(), ySize(), 0x30FFFFFF);
                if (st.equals("ACTIVE")) render.rect(x, y, 2, ySize(), GOOD);
                // eye
                if (lit) render.rect(x + 2, y + 1, 10, 9, LOCATE_ON);
                else if (hover && zone == 0) render.rect(x + 2, y + 1, 10, 9, 0x40FFFFFF);
                render.texRect(icon("locate"), x + 3, y + 1, 8, 8, r.has("x") ? (lit || (hover && zone == 0) ? 0xFFFFFFFF : 0xFFAAAAAA) : 0xFF555555);
                // status word
                String word = TOOLKIT.translate("status." + st.toLowerCase(Locale.ROOT) + ".short").getString();
                render.drawString(word, x + 14, y + 2, statusColour(st), false);
                // name · owner · where
                String where = r.has("x") ? at(r) : TOOLKIT.translate("hidden_short").getString();
                String text = name(r) + "  " + r.get("owner").getAsString() + "  " + where + " (" + dimName(r.get("dim").getAsString()) + ")";
                double tx = x + 14 + 50;
                render.drawString(fit(font, text, (int) (right - PB_X - 4 - tx)), tx, y + 2, lit ? VALUE : LIST_TEXT, false);
                // P/B and priority
                double pb = right - PB_X;
                boolean pri = bool(r, "pri");
                render.borderRect(pb, y + 1, 14, 9, 1, pri ? 0xFF1E5A2A : 0xFF5A3A0A, hover && zone == 2 ? 0xFFFFFFFF : pri ? GOOD : WARN);
                render.drawString(pri ? "P" : "B", pb + 5, y + 2, 0xFFFFFFFF, false);
                double px = right - PRIO_X;
                render.borderRect(px, y + 1, 14, 9, 1, 0xFF222222, hover && zone == 3 ? 0xFFFFFFFF : 0xFF555555);
                render.drawString(Integer.toString(r.get("p").getAsInt()), px + 5, y + 2, MARK, false);
            }
        }
    }
}

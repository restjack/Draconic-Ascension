package dev.restjack.draconicascension.riftcharge.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ChannelList;
import dev.restjack.draconicascension.ui.ChannelPicker;
import dev.restjack.draconicascension.ui.BoxArea;
import dev.restjack.draconicascension.ui.BoxPicker;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatSlots;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.SlotCount;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.riftcharge.ChargeLogic;
import dev.restjack.draconicascension.riftcharge.ChargerMenu;
import dev.restjack.draconicascension.riftcharge.ChargerTile;
import dev.restjack.draconicascension.riftmagnet.MagnetLogic;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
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
 * Rift Charger screen, Fusion Conductor style, 316 x 236 (fits 320 x 240): energy bar down the left side, the four item
 * slots of DE's Energy Transfuser left of the player inventory (#108: per slot its item's charge, a Charge / Discharge
 * button and the slot), the channel button and the name field, the area box grid (Wyvern up: radius + offset per
 * axis, like the Rift Magnet), the paired Link Card list (Draconic up: status, last second, Primary / Backup,
 * priority, Revoke), the status box (#249: at the bottom, right above the player inventory), and the player inventory.
 * Settings (#248): reset, theme, Show area and Show location as switches, who may charge as a pill, the area's
 * copy / paste / reset. Slots go through the menu; everything else is JSON
 * over ChargeNet, polled twice a second.
 */
public class ChargerScreen extends ContainerGuiProvider<ChargerMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.rift_charger");
    private static final String P = "screen.draconicascension.rift_charger.";
    private static final String K = "screen.draconicascension.rift_charger.";
    /** #210: list rows 18 px (style guide 1b). */
    private static final int W = 298, H = 236, ROW = 18;
    /**
     * #249: the rows top to bottom: channel and name, the area grid (or the Drake pad's two lines), the card list, then
     * the status box at the bottom, right above the player inventory's title (the inventory's top is
     * {@code H - 7 - 76}). {@code StatusBottomTest} checks the order.
     */
    static final int CHANNEL_Y = 16, AREA_Y = 35, LIST_Y = 73, LIST_H = 40, STATUS_Y = 116, STATUS_H = 24;
    /**
     * #283: the paired-cards list's flat scroll bar, inside the frame: 4 px wide, 1 px in from its right edge (as Ward
     * Spawns, #280). The rows end 1 px before the bar.
     */
    static final int LIST_BAR_W = 4, LIST_BAR_IN = 1, LIST_BAR_ROOM = LIST_BAR_W + LIST_BAR_IN + 1;
    /** #248: the Settings window's width (room for the who-may-charge label and its pill on one row). */
    static final int SETTINGS_W = 224;
    /** #248: the who-may-charge label and pill ({@code ScreenTextFitTest} checks the words fit in both fonts). */
    static final int ACCEPT_LABEL_W = 84, ACCEPT_PILL_W = 122;

    private ChargerTile tile;
    /** #487: the Control panel; the status line asks it first, so the status, the panel and the tab agree. */
    private dev.restjack.draconicascension.ui.ControlPanel control;
    private BlockPos pos;
    private JsonObject s = new JsonObject();
    private boolean loaded;
    private int poll;
    private final RiftUi.Flash flash = new RiftUi.Flash();
    private FlatSlots flatSlots;
    private BoxArea areaBox;
    private GuiTextField nameField;
    private String nameText = "";
    private final Map<String, JsonObject> rows = new HashMap<>();
    private GuiList<String> list;
    private String revokeArmed = "";
    private long revokeAt, resetArmed;

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return FlatWindow.root(gui); // #241: the flat window (style guide 1b)
    }

    private int tier() {
        return tile == null ? 0 : tile.tier;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<ChargerMenu> screenAccess) {
        gui.initStandardGui(W, H);
        ChargerMenu menu = screenAccess.getMenu();
        tile = menu.tile;
        pos = tile.getBlockPos();
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        // #86: title only in the header; Locate, the charging page, Settings and Info in the side column
        // #210: the flat look (style guide 1b): side column, windows, buttons, fields, slots, status box
        SidePanel settings = SidePanel.create("settings").flat(true), infoWin = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, infoWin);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        // #487: the shared Control tab first (house order: Sides, Control, Locate, block actions)
        control = side.control(dev.restjack.draconicascension.ui.ControlPanel.create(
                dev.restjack.draconicascension.ui.RedstoneControl.STANDARD, () -> integer("red"), this::cycleRed,
                () -> dev.restjack.draconicascension.ui.ControlPanel.signalAt(pos)).info(() -> List.of(TOOLKIT.translate("control.info"))));
        side.toggle(() -> FieldCrystalClient.TEX.get(LocateButton.ICON), () -> LocateButton.isOn(pos),
                () -> LocateButton.tooltip(LocateButton.isOn(pos)), this::locate);
        side.button(icon(() -> "page"), this::pageTip, this::openPage, this::openPage);
        side.settings(settings::isOpen, settings::toggle);
        side.info(infoWin::isOpen, infoWin::toggle);

        // Player inventory (flat slots drawn under every slot of the screen)
        FlatSlots flatSlots = FlatSlots.under(root);
        this.flatSlots = flatSlots;
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(flatSlots::add);
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_CENTER, 9, -7); // right of the item columns
        TOOLKIT.playerInvTitle(playInv.container());

        // The charger's energy bar down the left side
        var bar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        place(bar.container(), root, 5, 16, 14, 124);

        // Four item slots, as DE's Energy Transfuser (#108): per column the item's charge, the mode button, the slot
        for (int i = 0; i < ChargeLogic.SLOTS; i++) itemColumn(root, screenAccess, menu, i, 3 + 18 * i);

        // Channel | name (#86: who may charge, show location / area and reset moved to Settings; Locate and the page to the side)
        int y = CHANNEL_Y;
        place(button(TOOLKIT, root, () -> (str("ch").isEmpty() ? UiIcons.NO_CHANNEL : UiIcons.CHANNEL).sprite(), this::pickChannel, () -> cycleChannel(-1),
                this::channelTip), root, 24, y, 16, 16);
        place(new GuiText(root, TOOLKIT.translate("name")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .setTooltip(this::nameTip), root, 46, y + 4, 28, 9);
        var name = FlatButton.field(TOOLKIT, root, null);
        place(name.container(), root, 74, y + 2, W - 79, 12);
        name.container().setTooltip(this::nameTip);
        nameField = name.field().setMaxLength(32).setOnEditComplete(this::applyName);
        nameField.setTextState(TextState.create(() -> nameText, v -> nameText = v));
        nameField.setEnterPressed(() -> nameField.setFocus(false));

        // Area box grid (Wyvern up) or what a Drake pad does
        boolean area = tier() >= ChargeLogic.WYVERN;
        if (area) {
            // the shared box rows (#109); the outline shows only with "Show area" on (#166)
            // #210: copy / paste / reset of the area moved to Settings
            areaBox = BoxArea.build(TOOLKIT, root, 24, AREA_Y, new AreaHost(), () -> TOOLKIT.translate("box.step"), true);
        } else {
            place(new GuiText(root, TOOLKIT.translate("drake.pad")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                    .setTooltip(() -> List.of(TOOLKIT.translate("drake.pad"), TOOLKIT.translate("drake.pad.info").withStyle(ChatFormatting.GRAY))),
                    root, 24, AREA_Y + 4, W - 29, 9);
            place(new GuiText(root, TOOLKIT.translate("drake.upgrade")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                    .setTooltip(() -> List.of(TOOLKIT.translate("drake.upgrade"), TOOLKIT.translate("drake.upgrade.info").withStyle(ChatFormatting.GRAY))),
                    root, 24, AREA_Y + 18, W - 29, 9);
        }

        // Paired Link Cards (Draconic up)
        GuiRectangle frame = new GuiRectangle(root).rectangle(ListColours::bg, ListColours::edge).setTooltip(this::listTip);
        frame.constrain(LEFT, relative(root.get(LEFT), 24)).constrain(RIGHT, relative(root.get(RIGHT), -16))
                .constrain(TOP, relative(root.get(TOP), LIST_Y)).constrain(HEIGHT, literal(LIST_H));
        list = new GuiList<String>(frame).setDisplayBuilder(CardRow::new).setItemSpacing(0);
        // #283: the rows end LIST_BAR_ROOM px short of the frame's right edge, clear of the scroll bar inside it
        list.constrain(LEFT, relative(frame.get(LEFT), 1)).constrain(RIGHT, relative(frame.get(RIGHT), -LIST_BAR_ROOM))
                .constrain(TOP, relative(frame.get(TOP), 1)).constrain(BOTTOM, relative(frame.get(BOTTOM), -1));
        new GuiText(frame, () -> TOOLKIT.translate(ChargeLogic.canPair(tier()) ? "cards.empty" : "cards.none_" + ChargeLogic.TIER_NAMES[tier()]))
                .setTextColour(ListColours::dim).setShadow(false).setEnabled(() -> loaded && rows.isEmpty())
                .constrain(LEFT, relative(frame.get(LEFT), 4)).constrain(RIGHT, relative(frame.get(RIGHT), -4))
                .constrain(TOP, relative(frame.get(TOP), 6)).constrain(HEIGHT, literal(9));
        // #283: the flat bar inside the list frame at its right edge, as Ward Spawns (#280); it sat right of the frame
        var scroll = FlatButton.scrollBar(root, Axis.Y);
        scroll.container().constrain(TOP, match(frame.get(TOP))).constrain(BOTTOM, match(frame.get(BOTTOM)))
                .constrain(LEFT, relative(frame.get(RIGHT), -(LIST_BAR_W + LIST_BAR_IN))).constrain(WIDTH, literal(LIST_BAR_W));
        scroll.slider().setSliderState(list.scrollState()).setScrollableElement(list);

        // Status box (#210): the state first (last click's message, or what it does), then owner · channel; a soft box.
        // #249: at the bottom of the screen (style guide "Status box"), right above the player inventory
        GuiElement<?> info = SoftStatus.create(root, this::statusLine, () -> TOOLKIT.translate("box.head", str("owner"), channelText())).setTooltip(this::boxTip);
        place(info, root, 24, STATUS_Y, W - 29, STATUS_H);

        // last: the Settings and Info windows lie over everything
        control.attach(flash::show); // #487: over the page, under the other windows
        // #210: flat Settings rows; the area's copy / paste / reset joined them (Wyvern and up)
        // #248: on / off rows are switches, who may charge a pill (style guide 1b, as the Grinder and the Portal Pedestal)
        int extra = area ? 16 + SidePanel.ROW : 0;
        GuiElement<?> sb = settings.attach(TOOLKIT, root, SETTINGS_W, SidePanel.TITLE + 126 + extra + 4, flash::show);
        place(button(TOOLKIT, sb, () -> UiIcons.RESET.sprite(), this::reset, this::reset,
                () -> List.of(TOOLKIT.translate("reset"), TOOLKIT.translate("reset.info").withStyle(ChatFormatting.GRAY))), sb, 0, 0, 16, 16);
        SidePanel.label(sb, 20, 4, TOOLKIT.translate("reset"));
        int rowW = SETTINGS_W - 10;
        SidePanel.flatHeading(sb, 0, 22, rowW, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 35, flash::show);
        SidePanel.flatToggleRow(sb, 0, 53, () -> bool(s, "area"), () -> flip("area"),
                TOOLKIT.translate("toggle.area"), () -> tip("toggle.area", bool(s, "area")));
        SidePanel.flatHeading(sb, 0, 75, rowW, Component.translatable("ui.draconicascension.side.permissions"));
        // #248 (#214): a pick-one of three is a pill (Personal / Team / Public), not a cycling icon
        place(new GuiText(sb, TOOLKIT.translate("accept")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .setTrim(true).setTooltip(this::acceptTip), sb, 0, 92, ACCEPT_LABEL_W, 9);
        List<Supplier<Component>> accept = new ArrayList<>();
        for (int k = 0; k < 3; k++) {
            int part = k;
            accept.add(() -> TOOLKIT.translate("accept." + part));
        }
        place(new SegmentStrip(sb, accept, () -> Math.floorMod(integer("accept"), 3), this::setAccept, k -> acceptTip()),
                sb, ACCEPT_LABEL_W + 4, 90, ACCEPT_PILL_W, 13);
        SidePanel.flatToggleRow(sb, 0, 106, () -> bool(s, "show"), () -> flip("show"),
                TOOLKIT.translate("toggle.show"), () -> tip("toggle.show", bool(s, "show")));
        if (area) {
            SidePanel.flatHeading(sb, 0, 128, rowW, TOOLKIT.translate("area"));
            place(button(TOOLKIT, sb, () -> UiIcons.COPY.sprite(), () -> areaBox.copy(), () -> areaBox.copy(), () -> areaBox.copyTip()), sb, 0, 141, 16, 16);
            place(button(TOOLKIT, sb, () -> UiIcons.PASTE.sprite(), () -> areaBox.paste(), () -> areaBox.paste(), () -> areaBox.pasteTip()), sb, 18, 141, 16, 16);
            place(button(TOOLKIT, sb, () -> UiIcons.RESET.sprite(), () -> areaBox.reset(), () -> areaBox.reset(), () -> areaBox.resetTip()), sb, 36, 141, 16, 16);
            SidePanel.label(sb, 58, 145, TOOLKIT.translate("area.tools"));
        }
        // #204: the Info window grows to its parts in both fonts (it cut the last paragraph); #272: the tier's numbers in a
        // stats card under the text
        infoWin.stats(this::infoStats).guide("rift_charger").info(TOOLKIT, root, 240, 0, () -> infoTip().subList(1, infoTip().size()), () -> Palette.BG.text(), flash::show);

        gui.onTick(() -> {
            if (++poll >= 10) {
                poll = 0;
                send("get", new JsonObject());
            }
        });
        send("get", new JsonObject());
    }

    /** One Transfuser-style column at {@code x}, next to the player inventory: item charge bar, Charge / Discharge, slot. */
    private void itemColumn(GuiElement<?> root, ContainerScreenAccess<ChargerMenu> screenAccess, ChargerMenu menu, int i, int x) {
        Supplier<String> icon = () -> discharging(i) ? "slot_discharge" : "slot_charge";
        GuiSlots slot = flatSlots.add(GuiSlots.singleSlot(root, screenAccess, menu.slotGroups[i], 0))
                .setEmptyIcon(sl -> icon(ChargeIcons.slotHint(discharging(i))))
                .setTooltip(() -> slotTip(i));
        place(slot, root, x, H - 25, 18, 18);
        place(button(TOOLKIT, root, icon, () -> cycleMode(i), () -> cycleMode(i), () -> modeTip(i)), root, x + 1, H - 42, 16, 16);
        var itemBar = TOOLKIT.createEnergyBar(root, null);
        place(itemBar.container(), root, x + 5, H - 88, 8, 45);
        itemBar.bar().setItemSupplier(() -> tile.items.getStackInSlot(i))
                .setShaderEnabled(() -> com.brandon3055.brandonscore.utils.EnergyUtils.isEnergyItem(tile.items.getStackInSlot(i)));
    }

    /** Mode of slot {@code i}: the server's last word, or the block's own copy before the first answer. */
    private boolean discharging(int i) {
        if (s.has("modes") && s.getAsJsonArray("modes").size() > i) return s.getAsJsonArray("modes").get(i).getAsInt() == ChargeLogic.MODE_DISCHARGE;
        return tile != null && tile.mode(i) == ChargeLogic.MODE_DISCHARGE;
    }

    private void cycleMode(int i) {
        if (!editable()) return;
        int v = discharging(i) ? ChargeLogic.MODE_CHARGE : ChargeLogic.MODE_DISCHARGE;
        JsonArray m = s.has("modes") ? s.getAsJsonArray("modes") : null;
        if (m != null && m.size() > i) m.set(i, new com.google.gson.JsonPrimitive(v));
        say(v == ChargeLogic.MODE_DISCHARGE ? "mode_discharge" : "mode_charge", i + 1);
        JsonObject msg = new JsonObject();
        msg.addProperty("i", i);
        msg.addProperty("v", v);
        send("mode", msg);
    }

    private List<Component> slotTip(int i) {
        String k = discharging(i) ? "discharge" : "charge";
        return List.of(TOOLKIT.translate(k, i + 1), TOOLKIT.translate(k + ".info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> modeTip(int i) {
        String k = discharging(i) ? "discharge" : "charge";
        return withHints(List.of(TOOLKIT.translate("mode", i + 1), TOOLKIT.translate("mode." + k).withStyle(ChatFormatting.GOLD),
                TOOLKIT.translate("mode.info").withStyle(ChatFormatting.GRAY)), KeyHints.of().click(P + "mode.switch"));
    }

    // ------------------------------------------------------------------ state

    void receive(JsonObject msg) {
        if (msg.get("x").getAsInt() != pos.getX() || msg.get("y").getAsInt() != pos.getY() || msg.get("z").getAsInt() != pos.getZ()) return;
        s = msg;
        loaded = true;
        if (msg.has("err")) flash.show(Component.translatable(K + "err." + msg.get("err").getAsString()).withStyle(good(false)));
        if (nameField == null || !nameField.isFocused()) nameText = str("name");
        rows.clear();
        List<String> keys = new ArrayList<>();
        if (s.has("cards")) for (JsonElement e : s.getAsJsonArray("cards")) {
            JsonObject r = e.getAsJsonObject();
            rows.put(r.get("u").getAsString(), r);
            keys.add(r.get("u").getAsString());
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

    private long lng(String k) {
        return s.has(k) ? s.get(k).getAsLong() : 0;
    }

    private int integer(String k) {
        return s.has(k) ? s.get(k).getAsInt() : 0;
    }

    private static boolean bool(JsonObject o, String k) {
        return o.has(k) && o.get(k).getAsBoolean();
    }

    private int[] arr(String key) {
        int[] v = new int[3];
        if (s.has(key)) for (int k = 0; k < 3; k++) v[k] = s.getAsJsonArray(key).get(k).getAsInt();
        return v;
    }

    private int[] rad() {
        return arr("rad");
    }

    private void send(String a, JsonObject m) {
        m.addProperty("s", "charger");
        m.addProperty("a", a);
        m.addProperty("x", pos.getX());
        m.addProperty("y", pos.getY());
        m.addProperty("z", pos.getZ());
        ChargeClient.send(m);
    }

    /** #487: the Control's step (1 next, -1 back, or more for a pick in the panel), sent as one message. */
    private void cycleRed(int d) {
        if (!editable()) return;
        int v = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.step(integer("red"), d);
        s.addProperty("red", v);
        flash.show(dev.restjack.draconicascension.ui.RedstoneButton.said(dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.mode(v)));
        JsonObject m = new JsonObject();
        m.addProperty("d", d);
        send("red", m);
    }

    private void say(String key, Object... args) {
        flash.show(TOOLKIT.translate("msg." + key, args));
    }

    /** Settings only the owner (or team, or an operator) may change: say so instead of pretending. */
    private boolean editable() {
        if (!loaded) {
            flash.show(ScreenKit.loading());
            return false;
        }
        if (!bool(s, "edit")) {
            flash.show(dev.restjack.draconicascension.team.TeamAccess.blocked(str("owner"))); // issue #14: the shared line
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ actions

    private void applyName() {
        if (!loaded) {
            flash.show(ScreenKit.loading());
            return;
        }
        if (nameText.strip().equals(str("name"))) return;
        if (!bool(s, "edit")) {
            nameText = str("name");
            flash.show(dev.restjack.draconicascension.team.TeamAccess.blocked(str("owner"))); // issue #14: the shared line
            return;
        }
        s.addProperty("name", nameText.strip());
        say(nameText.isBlank() ? "name_cleared" : "name_set", nameText.strip());
        JsonObject m = new JsonObject();
        m.addProperty("v", nameText.strip());
        send("name", m);
    }

    private void flip(String key) {
        if (!editable()) return;
        if (key.equals("area") && tier() < ChargeLogic.WYVERN) {
            say("area_drake");
            return;
        }
        boolean v = !bool(s, key);
        s.addProperty(key, v);
        say(key + (v ? "_on" : "_off"));
        send(key, new JsonObject());
    }

    /** #248: a part of the who-may-charge pill (0 Personal, 1 Team, 2 Public; the saved number is unchanged). */
    private void setAccept(int v) {
        if (!editable() || v == Math.floorMod(integer("accept"), 3)) return;
        s.addProperty("accept", v);
        say("accept_" + v);
        JsonObject m = new JsonObject();
        m.addProperty("v", v);
        send("accept", m);
    }

    private void cycleChannel(int d) {
        if (!editable()) return;
        JsonArray chans = s.getAsJsonArray("chans");
        if (chans == null || chans.isEmpty()) {
            say(bool(s, "api") ? "no_channels" : "no_engine");
            return;
        }
        List<String> ids = new ArrayList<>();
        ids.add("");
        for (var c : chans) ids.add(c.getAsJsonObject().get("id").getAsString());
        int i = Math.floorMod(ids.indexOf(str("ch")) + d, ids.size());
        setChannel(ids.get(i), i == 0 ? "" : chans.get(i - 1).getAsJsonObject().get("n").getAsString());
    }

    /** Click on the channel button: the shared channel list (#93), with "No channel" first. */
    private void pickChannel() {
        if (!editable()) return;
        if (!bool(s, "api")) {
            say("no_engine");
            return;
        }
        ChannelPicker.open(TOOLKIT.translate("channel"), s.getAsJsonArray("chans"), str("ch"),
                row -> setChannel(row.get("id").getAsString(), row.has("n") ? row.get("n").getAsString() : ""));
    }

    private void setChannel(String id, String n) {
        s.addProperty("ch", id);
        s.addProperty("chn", n);
        say(id.isEmpty() ? "channel_none" : "channel_set", n);
        JsonObject m = new JsonObject();
        m.addProperty("v", id);
        send("ch", m);
    }

    /** Shared Locate (#91): this charger, 30 s, waypoint in chat. */
    private void locate() {
        var lvl = Minecraft.getInstance().level; // the block's own name: a Creative charger runs on Chaotic numbers (#181)
        Component name = lvl != null ? lvl.getBlockState(pos).getBlock().getName() : Component.translatable("block.draconicascension." + ChargeLogic.TIER_NAMES[tier()] + "_rift_charger");
        flash.show(LocateButton.click(pos, pos, name));
    }

    private void openPage() {
        var mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.closeContainer();
        ChargeClient.openPage();
    }

    private void reset() {
        if (!editable()) return;
        long now = ScreenClock.millis();
        if (now - resetArmed > 3000) {
            resetArmed = now;
            say("reset_confirm");
            return;
        }
        resetArmed = 0;
        say("reset_done");
        send("reset", new JsonObject());
    }

    private void putBox(int[] r, int[] o) {
        JsonArray jr = new JsonArray(), jo = new JsonArray();
        for (int k = 0; k < 3; k++) {
            jr.add(r[k]);
            jo.add(o[k]);
        }
        s.add("rad", jr);
        s.add("off", jo);
    }

    /** The charger's side of the shared box rows (#109): reach limits; paste is "box", reset is "boxreset". */
    private final class AreaHost implements BoxArea.Host {
        @Override
        public boolean editable() {
            return ChargerScreen.this.editable();
        }

        @Override
        public boolean ready() {
            if (!loaded) flash.show(ScreenKit.loading());
            return loaded;
        }

        @Override
        public int[] radius() {
            return rad();
        }

        @Override
        public int[] offset() {
            return arr("off");
        }

        @Override
        public BoxPicker.Limits limits() {
            return BoxPicker.Limits.reach(integer("rmax"));
        }

        @Override
        public void store(int[] radius, int[] offset) {
            putBox(radius, offset);
        }

        @Override
        public void say(Component message) {
            flash.show(message);
        }

        @Override
        public void sendAxis(String which, int axis, int delta) {
            JsonObject m = new JsonObject();
            m.addProperty("i", axis);
            m.addProperty("d", delta);
            send(which, m);
        }

        @Override
        public void sendBox(int[] radius, int[] offset) {
            JsonObject m = new JsonObject();
            m.add("rad", s.get("rad").deepCopy());
            m.add("off", s.get("off").deepCopy());
            send("box", m);
        }

        @Override
        public void sendReset() {
            send("boxreset", new JsonObject());
        }

        @Override
        public int resetRadius() {
            return integer("rdef");
        }
    }

    // card rows

    private void cardPrimary(JsonObject r) {
        if (!editable()) return;
        boolean v = !bool(r, "pri");
        r.addProperty("pri", v);
        say(v ? "primary" : "backup", r.get("who").getAsString());
        cardSend("pri", r, 0);
    }

    private void cardPriority(JsonObject r, int d) {
        if (!editable()) return;
        int before = r.get("p").getAsInt(), after = ChargeLogic.clampPriority(before + d);
        r.addProperty("p", after);
        if (after == before) say("prio_limit", ChargeLogic.MAX_PRIORITY);
        else say("prio_set", r.get("who").getAsString(), after);
        cardSend("p", r, d);
    }

    private void cardRevoke(JsonObject r) {
        if (!editable()) return;
        String u = r.get("u").getAsString();
        long now = ScreenClock.millis();
        if (!u.equals(revokeArmed) || now - revokeAt > 3000) {
            revokeArmed = u;
            revokeAt = now;
            flash.show(TOOLKIT.translate("msg.revoke_confirm", r.get("who").getAsString()).withStyle(ChatFormatting.GOLD));
            return;
        }
        revokeArmed = "";
        flash.show(TOOLKIT.translate("msg.revoked", r.get("who").getAsString()).withStyle(good(false)));
        cardSend("revoke", r, 0);
    }

    private void cardSend(String a, JsonObject r, int d) {
        JsonObject m = new JsonObject();
        m.addProperty("u", r.get("u").getAsString());
        m.addProperty("d", d);
        send(a, m);
    }

    // ------------------------------------------------------------------ text

    /** #209: the channel's colour (and the grey "none") made readable on the light theme's box too. */
    private Component channelText() {
        if (str("ch").isEmpty()) return TOOLKIT.translate("channel.none").withColor(ListColours.dim() & 0xFFFFFF);
        int c = 0xFF000000 | (integer("chc") == 0 ? 0xC890FF : integer("chc"));
        return Component.literal(str("chn")).withColor(ListColours.on(c) & 0xFFFFFF);
    }

    private Component statusLine() {
        if (flash.get() != null) return flash.get();
        if (!loaded) return TOOLKIT.translate("loading");
        // #487: stopped by the Control: "Off (Always off)" or "Waiting for redstone (needs a signal)", as the tab and the panel
        Component idle = control == null ? null : control.idleLine();
        if (idle != null) return idle;
        if (s.has("run") && !bool(s, "run")) return StatusBox.text(dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.stopLine(integer("red")));
        // #101: green = working, amber = waiting, red = stopped
        if (!bool(s, "paid")) return StatusBox.paint(TOOLKIT.translate("sum.no_upkeep", NumberFormat.shortNum(lng("upk"))), StatusState.STOPPED);
        if (lng("e") <= 0 && str("ch").isEmpty()) return StatusBox.paint(TOOLKIT.translate("sum.no_power"), StatusState.STOPPED);
        if (lng("sec") > 0) return StatusBox.paint(TOOLKIT.translate("sum.charging", NumberFormat.shortNum(lng("sec") / 20), NumberFormat.shortNum(lng("upk"))), StatusState.WORKING);
        return StatusBox.paint(TOOLKIT.translate("sum.ready_" + ChargeLogic.TIER_NAMES[tier()], MagnetLogic.size(rad())), StatusState.WORKING);
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : String.format(Locale.ROOT, "%.1f", v);
    }

    private List<Component> tip(String key, boolean on) {
        return List.of(TOOLKIT.translate(key), onOff(TOOLKIT, on), TOOLKIT.translate(key + ".info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> channelTip() {
        if (!bool(s, "api"))
            return List.of(TOOLKIT.translate("channel"), channelText().copy(), TOOLKIT.translate("channel.no_engine").withStyle(ChatFormatting.GRAY));
        return withHints(List.of(TOOLKIT.translate("channel"), channelText().copy(), TOOLKIT.translate("channel.info").withStyle(ChatFormatting.GRAY)),
                KeyHints.of().click(ChannelList.P_OPEN).rightClick(KeyHints.BACK));
    }

    /** {@code tip} followed by its key hint lines (#104). */
    private static List<Component> withHints(List<Component> tip, KeyHints hints) {
        List<Component> out = new ArrayList<>(tip);
        out.addAll(ScreenKit.hints(hints));
        return out;
    }

    private List<Component> acceptTip() {
        int v = Math.floorMod(integer("accept"), 3);
        return List.of(TOOLKIT.translate("accept"), TOOLKIT.translate("accept." + v).withStyle(ChatFormatting.GOLD),
                TOOLKIT.translate("accept.info").withStyle(ChatFormatting.GRAY));
    }

    /** "My charging page": also opened by its key (#108 names the key, so players find it without this screen). */
    private List<Component> pageTip() {
        return List.of(TOOLKIT.translate("page"), TOOLKIT.translate("page.info").withStyle(ChatFormatting.GRAY),
                TOOLKIT.translate("page.key", ChargeClient.pageKeyName()).withStyle(ChatFormatting.DARK_GRAY));
    }

    private List<Component> nameTip() {
        return List.of(TOOLKIT.translate("name.full"), TOOLKIT.translate("name.info").withStyle(ChatFormatting.GRAY));
    }

    /** Title, then the two box lines in full (long owner / channel names and messages are trimmed in the box), then the rates. */
    private List<Component> boxTip() {
        return List.of(TOOLKIT.translate("box"), TOOLKIT.translate("box.head", str("owner"), channelText()), statusLine().copy(),
                TOOLKIT.translate("box.info", NumberFormat.shortNum(lng("thr")), NumberFormat.shortNum(lng("cap"))).withStyle(ChatFormatting.GRAY),
                TOOLKIT.translate("box.rates", NumberFormat.shortNum(lng("sec") / 20), NumberFormat.shortNum(lng("upk"))).withStyle(ChatFormatting.GRAY),
                TOOLKIT.translate("summary.fee", trim(s.has("fee") ? s.get("fee").getAsDouble() : 0), trim(s.has("dfee") ? s.get("dfee").getAsDouble() : 0))
                        .withStyle(ChatFormatting.DARK_GRAY));
    }

    private List<Component> listTip() {
        if (!ChargeLogic.canPair(tier())) return List.of(TOOLKIT.translate("cards"), TOOLKIT.translate("cards.none_" + ChargeLogic.TIER_NAMES[tier()]).withStyle(ChatFormatting.GRAY));
        return List.of(TOOLKIT.translate("cards"), TOOLKIT.translate("cards.count", s.has("ncards") ? integer("ncards") : rows.size(), integer("ccap")).withStyle(ChatFormatting.GOLD),
                TOOLKIT.translate("cards.info", NumberFormat.shortNum(lng("cupk"))).withStyle(ChatFormatting.GRAY));
    }

    private List<Component> infoTip() {
        int t = tier();
        List<Component> out = new ArrayList<>();
        out.add(tile == null ? Component.empty() : tile.getBlockState().getBlock().getName());
        out.add(TOOLKIT.translate("info.pad").withStyle(ChatFormatting.GRAY));
        // #272: these two lines lost their numbers to the stats card (infoStats)
        if (t >= ChargeLogic.WYVERN) out.add(TOOLKIT.translate("info.area.text").withStyle(ChatFormatting.GRAY));
        if (t >= ChargeLogic.DRACONIC) out.add(TOOLKIT.translate("info.cards_" + ChargeLogic.TIER_NAMES[t] + ".text").withStyle(ChatFormatting.GRAY));
        out.add(TOOLKIT.translate("info.fee").withStyle(ChatFormatting.GRAY));
        out.add(TOOLKIT.translate("info.others", ChargeClient.pageKeyName()).withStyle(ChatFormatting.DARK_GRAY)); // #255: the bound key
        return out;
    }

    /** #272: the Info window's numbers, a stats card: the area's reach (Wyvern up), how many Link Cards and their upkeep (Draconic up). */
    private List<StatRows.Row> infoStats() {
        int t = tier();
        List<StatRows.Row> rows = new ArrayList<>();
        if (t >= ChargeLogic.WYVERN) rows.add(StatRows.row(TOOLKIT.translate("info.row.area"), TOOLKIT.translate("info.row.area.value", integer("rmax"))));
        if (t >= ChargeLogic.DRACONIC) {
            rows.add(StatRows.row(TOOLKIT.translate("info.row.cards"), Component.literal(String.valueOf(integer("ccap")))));
            rows.add(StatRows.row(TOOLKIT.translate("info.row.upkeep"), TOOLKIT.translate("info.row.upkeep.value", NumberFormat.shortNum(lng("cupk")))));
        }
        return rows;
    }

    // ------------------------------------------------------------------ card row

    /**
     * One paired card: status · player · code · OP/t .... [P/B] [prio] [x]. Click the name for details in the status
     * box, P/B to switch Primary / Backup, the priority to step it (right-click = down), x twice to revoke.
     */
    private final class CardRow extends GuiElement<CardRow> implements BackgroundRender {
        private static final int X_W = 12, PRIO_X = 28, PB_X = 44;
        /** The state word's column, icon included (#179: 48 before the icon; "\u2714 Charging" is 57 px in the pixel font). */
        private static final int WORD_W = 58;
        private final String key;
        private double mx;

        CardRow(@NotNull GuiParent<?> parent, String key) {
            super(parent);
            this.key = key;
            constrain(HEIGHT, literal(ROW));
            setTooltip(this::tip);
            setTooltipDelay(5);
        }

        private JsonObject row() {
            return rows.get(key);
        }

        /** 0 name, 1 P/B, 2 priority, 3 revoke. */
        private int zone(double x) {
            double r = xMax() - x;
            if (r <= X_W) return 3;
            if (r <= PRIO_X) return 2;
            if (r <= PB_X) return 1;
            return 0;
        }

        private String state(JsonObject r) {
            if (!bool(r, "ok")) return "refused";
            if (!bool(r, "on")) return "offline";
            if (!bool(r, "carried")) return "away";
            return r.get("last").getAsLong() > 0 ? "charging" : "ready";
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            JsonObject r = row();
            if (r == null || !isMouseOver() || !loaded) return false;
            int z = zone(mouseX);
            if (z == 2) cardPriority(r, button == 1 ? -1 : 1);
            else if (button != 0) return false;
            else if (z == 1) cardPrimary(r);
            else if (z == 3) cardRevoke(r);
            else say("card_" + state(r), r.get("who").getAsString(), r.get("code").getAsString(), NumberFormat.shortNum(r.get("last").getAsLong() / 20));
            UiSounds.Client.click();
            return true;
        }

        private List<Component> tip() {
            JsonObject r = row();
            if (r == null) return List.of();
            String st = state(r);
            return switch (zone(mx)) {
                case 1 -> withHints(List.of(TOOLKIT.translate(bool(r, "pri") ? "tip.primary" : "tip.backup"), TOOLKIT.translate("tip.pb.info").withStyle(ChatFormatting.GRAY)),
                        KeyHints.of().click(P + "tip.pb.switch"));
                case 2 -> withHints(List.of(TOOLKIT.translate("tip.prio", r.get("p").getAsInt()), TOOLKIT.translate("tip.prio.info").withStyle(ChatFormatting.GRAY)),
                        KeyHints.of().click(P + "tip.prio.up").rightClick(P + "tip.prio.down"));
                case 3 -> List.of(TOOLKIT.translate("tip.revoke").withStyle(ChatFormatting.RED), TOOLKIT.translate("tip.revoke.info").withStyle(ChatFormatting.GRAY));
                default -> List.of(Component.literal(r.get("who").getAsString()).withStyle(ChatFormatting.AQUA),
                        Component.literal(StatusBox.prefixed(TOOLKIT.translate("card." + st).getString(), ChargeLogic.cardState(st)))
                                .withColor(ChargeLogic.cardState(st).colour(true)), // #179: the state's icon and colour (#102); tooltips are dark
                        TOOLKIT.translate("card." + st + ".info").withStyle(ChatFormatting.DARK_GRAY),
                        TOOLKIT.translate("tip.code", r.get("code").getAsString()).withStyle(ChatFormatting.DARK_PURPLE),
                        TOOLKIT.translate("tip.last", NumberFormat.shortNum(r.get("last").getAsLong() / 20)).withStyle(ChatFormatting.GOLD));
            };
        }

        @Override
        public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            JsonObject r = row();
            if (r == null) return;
            Font font = render.font();
            double x = xMin(), y = yMin(), right = xMax();
            boolean hover = isMouseOver();
            int zone = zone(mouseX);
            String st = state(r);
            if (hover) render.rect(x, y, xSize(), ySize(), ListColours.hover());
            if (st.equals("charging")) render.rect(x, y + 2, 2, ySize() - 4, ListColours.pickedBar());
            // #179: the shared state word, its icon in front (#102); #210: 18 px rows, text centred
            double ty = y + (ROW - 8) / 2.0;
            StatusState state = ChargeLogic.cardState(st);
            String word = StatusBox.prefixed(TOOLKIT.translate("card." + st + ".short").getString(), state);
            render.drawString(fit(font, word, WORD_W), x + 4, ty, StatusBox.onList(state), false);
            // only the player name may shorten (full name in the tooltip); code and rate always show whole. #207: a name
            // that would be cut beside them goes on a line of its own, with the code and rate on the second line
            String tail = r.get("code").getAsString() + "  " + NumberFormat.opt(r.get("last").getAsLong() / 20);
            double tx = x + 4 + WORD_W + 4;
            int room = (int) (right - PB_X - 4 - tx);
            String who = r.get("who").getAsString();
            if (RiftUi.oneLine(font, who, "  " + tail, room))
                render.drawString(who + "  " + tail, tx, ty, ListColours.text(), false);
            else {
                render.drawString(fit(font, who, room), tx, y + RiftUi.LINE1, ListColours.text(), false);
                render.drawString(fit(font, tail, room), tx, y + RiftUi.LINE2, ListColours.text(), false);
            }
            // #210: P / B and the priority as small flat buttons (P picked blue); the revoke cross grey until pointed at or armed
            double pb = right - PB_X;
            boolean pri = bool(r, "pri");
            int pc = FlatButton.face(render, pb, y + 3, 14, 12, hover && zone == 1, pri, true);
            render.drawString(pri ? "P" : "B", pb + 7 - font.width(pri ? "P" : "B") / 2.0, y + 5, pc, false);
            double px = right - PRIO_X;
            int prc = FlatButton.face(render, px, y + 3, 14, 12, hover && zone == 2, false, true);
            String prio = Integer.toString(r.get("p").getAsInt());
            render.drawString(prio, px + 7 - font.width(prio) / 2.0, y + 5, prc, false);
            double rx = right - X_W;
            boolean armed = key.equals(revokeArmed) && ScreenClock.millis() - revokeAt <= 3000;
            FlatButton.cross(render, rx + 2, y + 5.5, 7, armed || (hover && zone == 3) ? ListColours.on(BAD) : ListColours.dim());
        }
    }

    public static class Screen extends DaContainerScreen<ChargerMenu> {
        private final ChargerScreen provider;

        public Screen(ChargerMenu menu, Inventory inv, Component title) {
            this(menu, inv, title, new ChargerScreen());
        }

        private Screen(ChargerMenu menu, Inventory inv, Component title, ChargerScreen provider) {
            super(menu, inv, provider);
            this.provider = provider;
            getModularGui().setGuiTitle(title);
        }

        void receive(JsonObject msg) {
            provider.receive(msg);
        }

        /** #236, #277: item counts on the flat slots, cut to fit, vanilla's look on both themes ({@link SlotCount}). */
        @Override
        protected void renderSlotContents(net.minecraft.client.gui.GuiGraphicsExtractor graphics, net.minecraft.world.item.ItemStack stack,
                                          net.minecraft.world.inventory.Slot slot, @org.jetbrains.annotations.Nullable String count) {
            super.renderSlotContents(graphics, stack, slot, "");
            SlotCount.draw(graphics, SlotCount.font(stack, font), stack, slot.x, slot.y, count);
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            // typing a name must not close the screen on the inventory key; Esc leaves the field first
            if (provider.nameField != null && provider.nameField.isFocused()) {
                if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                    provider.nameText = provider.str("name");
                    provider.nameField.setFocus(false);
                    provider.say("edit_cancelled");
                    return true;
                }
                return super.keyPressed(event);
            }
            return super.keyPressed(event);
        }
    }
}

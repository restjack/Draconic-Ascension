package dev.restjack.draconicascension.riftcharge.client;

import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiContainer;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Direction;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modulargui.templates.ButtonRow;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.fieldcrystal.client.FieldHighlight;
import dev.restjack.draconicascension.riftcharge.ChargeLogic;
import dev.restjack.draconicascension.riftcharge.ChargerMenu;
import dev.restjack.draconicascension.riftcharge.ChargerTile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;
import static dev.restjack.draconicascension.riftcharge.client.RiftUi.*;

/**
 * Rift Charger screen (#41, #44, #49, #50, #53), Fusion Conductor style: theme + info top right, energy bar with the
 * discharge / charge slots under it, the card grid, a selected-slot row (Primary / Backup, failover priority, per-card
 * rate, player priority), a row of 16 px toggles (channel, accepted cards, Dimensional cards, show location, highlight,
 * charging page, reset) plus the name field, a status box, and the player inventory. 316 x 236: fits 320 x 240.
 * Slots go through the menu; everything else is JSON over ChargeNet, polled twice a second.
 */
public class ChargerScreen extends ContainerGuiProvider<ChargerMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.rift_charger");
    private static final String K = "screen.draconicascension.rift_charger.";
    private static final int W = 316, H = 236, GRID_X = 24, GRID_Y = 16;
    private static final int HIGHLIGHT_TICKS = 20 * 30, HIGHLIGHT_RGB = 0xC890FF;

    private ChargerTile tile;
    private BlockPos pos;
    private JsonObject s = new JsonObject();
    private boolean loaded;
    private int sel, poll;
    private final RiftUi.Flash flash = new RiftUi.Flash();
    private GuiTextField nameField, rateField;
    private String nameText = "", rateText = "";

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
        GuiTexture bg = new GuiTexture(root.getContentElement(), BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
        Constraints.bind(bg, root.getContentElement());
        return root;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<ChargerMenu> screenAccess) {
        gui.initStandardGui(W, H);
        ChargerMenu menu = screenAccess.getMenu();
        tile = menu.tile;
        pos = tile.getBlockPos();
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        ButtonRow buttons = ButtonRow.topRightInside(root, Direction.DOWN, 3, 3).setSpacing(1);
        buttons.addButton(TOOLKIT::createThemeButton);
        buttons.addButton(e -> TOOLKIT.createIconButton(e, 12, BCGuiTextures.getter("info_panel")).setTooltip(this::infoTip));

        // Player inventory
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(e -> e.setSlotTexture(slot -> BCGuiTextures.getThemed("slot")));
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_CENTER, 0, -7);
        TOOLKIT.playerInvTitle(playInv.container());

        // Energy bar, discharge (battery in) and charge (item in) slots under it (#53)
        var bar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        place(bar.container(), root, 5, 16, 14, 54);
        GuiSlots dis = GuiSlots.singleSlot(root, screenAccess, menu.discharge, 0)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot")).setEmptyIcon(icon("slot_discharge"))
                .setTooltip(() -> List.of(TOOLKIT.translate("discharge"), TOOLKIT.translate("discharge.info").withStyle(ChatFormatting.GRAY)));
        place(dis, root, 3, 72, 18, 18);
        GuiSlots chg = GuiSlots.singleSlot(root, screenAccess, menu.charge, 0)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot")).setEmptyIcon(icon("slot_charge"))
                .setTooltip(() -> List.of(TOOLKIT.translate("charge"), TOOLKIT.translate("charge.info").withStyle(ChatFormatting.GRAY)));
        place(chg, root, 3, 92, 18, 18);

        // Card grid (6 per row) + the selected slot's frame
        GuiSlots grid = new GuiSlots(root, screenAccess, menu.cards, 6)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot")).setEmptyIcon(icon("slot_card"));
        grid.constrain(LEFT, relative(root.get(LEFT), GRID_X)).constrain(TOP, relative(root.get(TOP), GRID_Y));
        new SelFrame(root);

        // Info box right of the grid
        GuiRectangle info = TOOLKIT.shadedBorder(root).fill(Palette.Slot::fill).setTooltip(this::boxTip);
        place(info, root, 136, 16, W - 136 - 19, 36);
        List<Supplier<Component>> lines = List.of(
                () -> TOOLKIT.translate("box.owner", str("owner")),
                () -> TOOLKIT.translate("box.channel", channelText()),
                () -> TOOLKIT.translate("box.rates", ChargeLogic.shortNumber(lng("sec") / 20), ChargeLogic.shortNumber(lng("upk"))));
        for (int i = 0; i < lines.size(); i++)
            place(new GuiText(info, lines.get(i)).setTextColour(Palette.Slot::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                    info, 3, 2 + i * 11, W - 136 - 25, 9);

        // Selected slot: < > and its card
        place(button(TOOLKIT, root, () -> "prev", () -> select(-1), () -> select(-1),
                () -> List.of(TOOLKIT.translate("prev"), TOOLKIT.translate("select.info").withStyle(ChatFormatting.GRAY))), root, 24, 56, 16, 16);
        place(button(TOOLKIT, root, () -> "next", () -> select(1), () -> select(1),
                () -> List.of(TOOLKIT.translate("next"), TOOLKIT.translate("select.info").withStyle(ChatFormatting.GRAY))), root, 42, 56, 16, 16);
        place(new GuiText(root, this::slotLine).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                .setTooltip(this::slotTip), root, 62, 60, W - 67, 9);

        // Slot controls: Primary/Backup, failover priority, rate, player priority
        place(toggle(TOOLKIT, root, () -> bool(slot(), "pri") ? "primary" : "backup", this::togglePrimary, () -> bool(slot(), "pri"),
                this::primaryTip), root, 24, 76, 16, 16);
        stepper(root, 44, "prio", "p");
        GuiText rateLabel = new GuiText(root, TOOLKIT.translate("rate")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .setTooltip(this::rateTip);
        place(rateLabel, root, 118, 80, 24, 9);
        var rate = TOOLKIT.createTextField(root);
        place(rate.container(), root, 142, 78, 52, 12);
        rate.container().setTooltip(this::rateTip);
        rateField = rate.field().setMaxLength(12).setFilter(v -> v.matches("\\d*")).setOnEditComplete(this::applyRate);
        rateField.setTextState(TextState.create(() -> rateText, v -> rateText = v));
        rateField.setEnterPressed(() -> rateField.setFocus(false));
        stepper(root, 202, "pprio", "pp");

        // Toggle row: channel, accept, Dimensional, show location, highlight, charging page, reset | name
        place(button(TOOLKIT, root, () -> str("ch").isEmpty() ? "no_channel" : "channel", () -> cycleChannel(1), () -> cycleChannel(-1),
                this::channelTip), root, 24, 96, 16, 16);
        place(button(TOOLKIT, root, () -> "accept_" + Math.floorMod(integer("accept"), 3), () -> cycleAccept(1), () -> cycleAccept(2),
                this::acceptTip), root, 42, 96, 16, 16);
        place(toggle(TOOLKIT, root, () -> "dimensional", () -> flip("adim"), () -> bool(s, "adim"),
                () -> tip("toggle.adim", bool(s, "adim"))), root, 60, 96, 16, 16);
        place(toggle(TOOLKIT, root, () -> "show_loc", () -> flip("show"), () -> bool(s, "show"),
                () -> tip("toggle.show", bool(s, "show"))), root, 78, 96, 16, 16);
        place(toggle(TOOLKIT, root, () -> "highlight", this::toggleHighlight, () -> FieldHighlight.isOn(pos),
                () -> tip("toggle.highlight", FieldHighlight.isOn(pos))), root, 96, 96, 16, 16);
        place(button(TOOLKIT, root, () -> "page", this::openPage, this::openPage,
                () -> List.of(TOOLKIT.translate("page"), TOOLKIT.translate("page.info").withStyle(ChatFormatting.GRAY))), root, 114, 96, 16, 16);
        place(button(TOOLKIT, root, () -> "reset", this::reset, this::reset,
                () -> List.of(TOOLKIT.translate("reset"), TOOLKIT.translate("reset.info").withStyle(ChatFormatting.GRAY))), root, 132, 96, 16, 16);
        place(new GuiText(root, TOOLKIT.translate("name")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .setTooltip(this::nameTip), root, 154, 100, 28, 9);
        var name = TOOLKIT.createTextField(root);
        place(name.container(), root, 182, 98, W - 187, 12);
        name.container().setTooltip(this::nameTip);
        nameField = name.field().setMaxLength(32).setOnEditComplete(this::applyName);
        nameField.setTextState(TextState.create(() -> nameText, v -> nameText = v));
        nameField.setEnterPressed(() -> nameField.setFocus(false));

        // Status box
        GuiRectangle status = new GuiRectangle(root).shadedRect(Palette.SubItem::accentLight, Palette.SubItem::accentDark, Palette.SubItem::fill);
        place(status, root, 24, 114, W - 29, 24);
        place(new GuiText(status, this::statusLine).setTextColour(Palette.SubItem::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                status, 3, 3, W - 35, 9);
        place(new GuiText(status, this::summaryLine).setTextColour(Palette.SubItem::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                status, 3, 13, W - 35, 9);

        gui.onTick(() -> {
            if (++poll >= 10) {
                poll = 0;
                send("get", new JsonObject());
            }
        });
        send("get", new JsonObject());
    }

    /** "label [-] n [+]" for a 0-9 slot number (failover priority or player priority). */
    private void stepper(GuiElement<?> root, int x, String key, String field) {
        Supplier<List<Component>> tip = () -> List.of(TOOLKIT.translate(key), Component.literal(Integer.toString(integer(slot(), field))).withStyle(ChatFormatting.GOLD),
                TOOLKIT.translate(key + ".info").withStyle(ChatFormatting.GRAY));
        place(new GuiText(root, TOOLKIT.translate(key + ".short")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTooltip(tip),
                root, x, 80, 22, 9);
        place(TOOLKIT.createFlat3DButton(root, () -> Component.literal("-")).setTooltip(tip).onPress(() -> step(field, key, -1)), root, x + 22, 78, 12, 12);
        GuiRectangle box = TOOLKIT.shadedBorder(root).fill(Palette.Slot::fill).setTooltip(tip);
        place(box, root, x + 35, 78, 14, 12);
        place(new GuiText(box, () -> Component.literal(Integer.toString(integer(slot(), field)))).setTextColour(Palette.Slot::text).setShadow(false),
                box, 0, 2, 14, 9);
        place(TOOLKIT.createFlat3DButton(root, () -> Component.literal("+")).setTooltip(tip).onPress(() -> step(field, key, 1)), root, x + 50, 78, 12, 12);
    }

    // ------------------------------------------------------------------ state

    void receive(JsonObject msg) {
        if (msg.get("x").getAsInt() != pos.getX() || msg.get("y").getAsInt() != pos.getY() || msg.get("z").getAsInt() != pos.getZ()) return;
        s = msg;
        loaded = true;
        if (msg.has("err")) flash.show(Component.translatable(K + "err." + msg.get("err").getAsString()).withStyle(good(false)));
        if (nameField == null || !nameField.isFocused()) nameText = str("name");
        if (rateField == null || !rateField.isFocused()) rateText = rateText();
        if (sel >= cards()) sel = 0;
    }

    private int cards() {
        return s.has("slots") ? s.getAsJsonArray("slots").size() : tile == null ? 0 : tile.cards;
    }

    private JsonObject slot() {
        if (!s.has("slots") || sel >= s.getAsJsonArray("slots").size()) return new JsonObject();
        return s.getAsJsonArray("slots").get(sel).getAsJsonObject();
    }

    private String str(String k) {
        return s.has(k) ? s.get(k).getAsString() : "";
    }

    private long lng(String k) {
        return s.has(k) ? s.get(k).getAsLong() : 0;
    }

    private int integer(String k) {
        return integer(s, k);
    }

    private static int integer(JsonObject o, String k) {
        return o.has(k) ? o.get(k).getAsInt() : 0;
    }

    private static boolean bool(JsonObject o, String k) {
        return o.has(k) && o.get(k).getAsBoolean();
    }

    private String rateText() {
        long r = slot().has("r") ? slot().get("r").getAsLong() : 0;
        return r > 0 ? Long.toString(r) : "";
    }

    private void send(String a, JsonObject m) {
        m.addProperty("s", "charger");
        m.addProperty("a", a);
        m.addProperty("x", pos.getX());
        m.addProperty("y", pos.getY());
        m.addProperty("z", pos.getZ());
        ChargeClient.send(m);
    }

    private void say(String key, Object... args) {
        flash.show(TOOLKIT.translate("msg." + key, args));
    }

    /** Settings only the owner (or team, or an operator) may change: say so instead of pretending. */
    private boolean editable() {
        if (!loaded) return false;
        if (!bool(s, "edit")) {
            flash.show(TOOLKIT.translate("err.no_edit").withStyle(good(false)));
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ actions

    private void select(int d) {
        int n = Math.max(1, cards());
        sel = Math.floorMod(sel + d, n);
        rateText = rateText();
        say("selected", sel + 1, n);
    }

    private void togglePrimary() {
        if (!editable()) return;
        JsonObject sl = slot();
        boolean v = !bool(sl, "pri");
        sl.addProperty("pri", v);
        say(v ? "primary" : "backup", sel + 1);
        JsonObject m = new JsonObject();
        m.addProperty("i", sel);
        send("pri", m);
    }

    private void step(String field, String key, int d) {
        if (!editable()) return;
        JsonObject sl = slot();
        int step = Minecraft.getInstance().hasShiftDown() ? d * 5 : d;
        int before = integer(sl, field), after = ChargeLogic.clampPriority(before + step);
        sl.addProperty(field, after);
        if (after == before) say(key + "_limit", ChargeLogic.MAX_PRIORITY);
        else say(key + "_set", sel + 1, after);
        JsonObject m = new JsonObject();
        m.addProperty("i", sel);
        m.addProperty("d", step);
        send(field, m);
    }

    private void applyRate() {
        if (!loaded) return;
        long cap = lng("cap");
        long v = rateText.isEmpty() ? 0 : Math.min(cap, Long.parseLong(rateText.length() > 18 ? "999999999999999999" : rateText));
        long before = slot().has("r") ? slot().get("r").getAsLong() : 0;
        rateText = v > 0 ? Long.toString(v) : "";
        if (v == before) return;
        if (!bool(s, "edit")) {
            rateText = rateText();
            flash.show(TOOLKIT.translate("err.no_edit").withStyle(good(false)));
            return;
        }
        slot().addProperty("r", v);
        say(v > 0 ? "rate_set" : "rate_tier", sel + 1, String.format(Locale.ROOT, "%,d", v > 0 ? v : cap));
        JsonObject m = new JsonObject();
        m.addProperty("i", sel);
        m.addProperty("v", v);
        send("r", m);
    }

    private void applyName() {
        if (!loaded || nameText.strip().equals(str("name"))) return;
        if (!bool(s, "edit")) {
            nameText = str("name");
            flash.show(TOOLKIT.translate("err.no_edit").withStyle(good(false)));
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
        boolean v = !bool(s, key);
        s.addProperty(key, v);
        say(key + (v ? "_on" : "_off"));
        send(key, new JsonObject());
    }

    private void cycleAccept(int steps) {
        if (!editable()) return;
        int v = Math.floorMod(integer("accept") + steps, 3);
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
        String id = ids.get(i);
        s.addProperty("ch", id);
        String n = i == 0 ? "" : chans.get(i - 1).getAsJsonObject().get("n").getAsString();
        s.addProperty("chn", n);
        say(i == 0 ? "channel_none" : "channel_set", n);
        JsonObject m = new JsonObject();
        m.addProperty("v", id);
        send("ch", m);
    }

    private void toggleHighlight() {
        boolean on = FieldHighlight.toggle(pos, pos, HIGHLIGHT_TICKS, HIGHLIGHT_RGB);
        say(on ? "highlight_on" : "highlight_off");
    }

    private void openPage() {
        var mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.closeContainer();
        ChargeClient.openPage();
    }

    private long resetArmed;

    private void reset() {
        if (!editable()) return;
        long now = System.currentTimeMillis();
        if (now - resetArmed > 3000) {
            resetArmed = now;
            say("reset_confirm");
            return;
        }
        resetArmed = 0;
        say("reset_done");
        send("reset", new JsonObject());
    }

    // ------------------------------------------------------------------ text

    private Component channelText() {
        if (str("ch").isEmpty()) return TOOLKIT.translate("channel.none").withStyle(ChatFormatting.GRAY);
        return Component.literal(str("chn")).withStyle(st -> st.withColor(integer("chc") == 0 ? 0xC890FF : integer("chc")));
    }

    private Component slotLine() {
        JsonObject sl = slot();
        MutableComponent c = TOOLKIT.translate("slot", sel + 1, Math.max(1, cards())).append(" ");
        if (!sl.has("who")) return c.append(TOOLKIT.translate("slot.empty").withStyle(ChatFormatting.GRAY));
        c.append(Component.literal(sl.get("who").getAsString()).withStyle(value())).append(" · ").append(sl.get("code").getAsString())
                .append(" · ").append(TOOLKIT.translate(bool(sl, "dim") ? "kind.dimensional" : "kind.local"));
        if (!bool(sl, "ok")) c.append(" · ").append(TOOLKIT.translate("slot.refused").withStyle(good(false)));
        else if (!bool(sl, "valid")) c.append(" · ").append(TOOLKIT.translate("slot.revoked").withStyle(good(false)));
        else if (!bool(sl, "on")) c.append(" · ").append(TOOLKIT.translate("slot.away").withStyle(ChatFormatting.GRAY));
        else c.append(" · ").append(TOOLKIT.translate("slot.last", ChargeLogic.shortNumber(sl.get("last").getAsLong() / 20)).withStyle(good(true)));
        return c;
    }

    private Component statusLine() {
        if (flash.get() != null) return flash.get();
        if (!loaded) return TOOLKIT.translate("loading");
        if (!bool(s, "paid")) return TOOLKIT.translate("sum.no_upkeep", ChargeLogic.shortNumber(lng("upk"))).withStyle(good(false));
        int used = 0;
        for (var e : s.getAsJsonArray("slots")) if (e.getAsJsonObject().has("who")) used++;
        if (used == 0) return TOOLKIT.translate("sum.no_cards");
        if (lng("e") <= 0 && str("ch").isEmpty()) return TOOLKIT.translate("sum.no_power").withStyle(good(false));
        if (lng("sec") > 0) return TOOLKIT.translate("sum.charging", ChargeLogic.shortNumber(lng("sec") / 20), used).withStyle(good(true));
        return TOOLKIT.translate("sum.ready", used);
    }

    /** "Accept: Team  Dimensional  Location  Fee 10%" */
    private Component summaryLine() {
        return Component.empty()
                .append(TOOLKIT.translate("summary.accept", TOOLKIT.translate("accept." + Math.floorMod(integer("accept"), 3)).withStyle(value()))).append("  ")
                .append(TOOLKIT.translate("summary.adim").withStyle(good(bool(s, "adim")))).append("  ")
                .append(TOOLKIT.translate("summary.show").withStyle(good(bool(s, "show")))).append("  ")
                .append(TOOLKIT.translate("summary.fee", trim(s.has("fee") ? s.get("fee").getAsDouble() : 0), trim(s.has("dfee") ? s.get("dfee").getAsDouble() : 0)));
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : String.format(Locale.ROOT, "%.1f", v);
    }

    private List<Component> tip(String key, boolean on) {
        return List.of(TOOLKIT.translate(key), onOff(TOOLKIT, on), TOOLKIT.translate(key + ".info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> primaryTip() {
        boolean p = bool(slot(), "pri");
        return List.of(TOOLKIT.translate("primary"), TOOLKIT.translate(p ? "primary.on" : "primary.off").withStyle(p ? ChatFormatting.GREEN : ChatFormatting.GOLD),
                TOOLKIT.translate("primary.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> rateTip() {
        return List.of(TOOLKIT.translate("rate.full"), TOOLKIT.translate("rate.max", String.format(Locale.ROOT, "%,d", lng("cap"))).withStyle(ChatFormatting.GOLD),
                TOOLKIT.translate("rate.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> channelTip() {
        return List.of(TOOLKIT.translate("channel"), channelText().copy(), TOOLKIT.translate(bool(s, "api") ? "channel.info" : "channel.no_engine")
                .withStyle(ChatFormatting.GRAY));
    }

    private List<Component> acceptTip() {
        int v = Math.floorMod(integer("accept"), 3);
        return List.of(TOOLKIT.translate("accept"), TOOLKIT.translate("accept." + v).withStyle(ChatFormatting.GOLD),
                TOOLKIT.translate("accept.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> nameTip() {
        return List.of(TOOLKIT.translate("name.full"), TOOLKIT.translate("name.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> slotTip() {
        return List.of(TOOLKIT.translate("slot.tip"), TOOLKIT.translate("select.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> boxTip() {
        return List.of(TOOLKIT.translate("box"), TOOLKIT.translate("box.info", ChargeLogic.shortNumber(lng("thr")),
                ChargeLogic.shortNumber(lng("cap"))).withStyle(ChatFormatting.GRAY));
    }

    private List<Component> infoTip() {
        int t = tile == null ? 0 : tile.tier;
        Component range = t == ChargeLogic.WYVERN ? Component.translatable("tooltip.draconicascension.rift_charger.range.blocks", integer("range"))
                : Component.translatable("tooltip.draconicascension.rift_charger.range." + ChargeLogic.TIER_NAMES[t]);
        return List.of(tile == null ? Component.empty() : tile.getBlockState().getBlock().getName(),
                Component.translatable("tooltip.draconicascension.rift_charger.what").withStyle(ChatFormatting.GRAY),
                Component.translatable("tooltip.draconicascension.rift_charger.stats", ChargeLogic.CARD_SLOTS[t], range,
                        ChargeLogic.shortNumber(lng("cap"))).withStyle(ChatFormatting.GOLD),
                TOOLKIT.translate("info.cards").withStyle(ChatFormatting.GRAY),
                TOOLKIT.translate("info.failover").withStyle(ChatFormatting.GRAY),
                TOOLKIT.translate("info.fee").withStyle(ChatFormatting.GRAY),
                TOOLKIT.translate("info.others").withStyle(ChatFormatting.GRAY));
    }

    /** Purple frame around the selected card slot in the grid. */
    private final class SelFrame extends GuiElement<SelFrame> implements BackgroundRender {
        SelFrame(@NotNull GuiParent<?> parent) {
            super(parent);
            Constraints.bind(this, (GuiElement<?>) parent);
        }

        @Override
        public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
            if (cards() == 0) return;
            GuiElement<?> root = (GuiElement<?>) getParent();
            double x = root.xMin() + GRID_X + (sel % 6) * 18 - 1, y = root.yMin() + GRID_Y + (sel / 6) * 18 - 1;
            render.borderRect(x, y, 20, 20, 1, 0, 0xFFC890FF);
        }
    }

    public static class Screen extends ModularGuiContainer<ChargerMenu> {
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

        @Override
        public boolean keyPressed(KeyEvent event) {
            // typing a name or rate must not close the screen on the inventory key; Esc leaves the field first
            if (provider.nameField != null && provider.nameField.isFocused() || provider.rateField != null && provider.rateField.isFocused()) {
                if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                    if (provider.nameField.isFocused()) {
                        provider.nameText = provider.str("name");
                        provider.nameField.setFocus(false);
                    }
                    if (provider.rateField.isFocused()) {
                        provider.rateText = provider.rateText();
                        provider.rateField.setFocus(false);
                    }
                    provider.say("edit_cancelled");
                    return true;
                }
                return super.keyPressed(event);
            }
            return super.keyPressed(event);
        }
    }
}

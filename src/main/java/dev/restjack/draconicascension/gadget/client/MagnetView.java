package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.NumberBox;
import dev.restjack.draconicascension.ui.NumberInput;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import dev.restjack.draconicascension.riftmagnet.MagnetLogic;
import dev.restjack.draconicascension.riftmagnet.MagnetTile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Rift Magnet screen, 312 x 236 (fits 320 x 240): energy bar, area box grid (radius + offset per axis, copy / paste / reset), toggles (on, items, XP, area,
 * redstone, filter mode), power source picker (Rift channels from RiftApi, or cable only), status box, filter list with
 * a text field, output faces, XP tap and buffer eject.
 */
final class MagnetView extends GadgetView {
    private static final int W = 312, H = 236, ROW = 11;
    private static final String[] MODE_ICON = {"field_crystal/mode_all", "field_crystal/mode_allow", "field_crystal/mode_deny"};
    private static final int LIST_BG = 0xFF1A1A1A, LIST_EDGE = 0xFF555555, LIST_TEXT = 0xFFD0D0D0, DIM = 0xFF8A8A8A;

    private GuiList<Integer> list;
    private GuiTextField field;
    private String text = "";
    private static final String[] AXES = {"X", "Y", "Z"};

    MagnetView(BlockPos pos) {
        super(pos, "rift_magnet");
    }

    @Override
    JsonObject placeholder() {
        JsonObject o = new JsonObject();
        o.addProperty("t", 0);
        o.addProperty("m", 1L);
        JsonArray zero = new JsonArray();
        for (int k = 0; k < 3; k++) zero.add(0);
        o.add("rad", zero);
        o.add("off", zero.deepCopy());
        o.addProperty("rmax", 8);
        o.addProperty("state", "off");
        JsonArray push = new JsonArray(), near = new JsonArray();
        for (int i = 0; i < 6; i++) {
            push.add(false);
            near.add("");
        }
        o.add("push", push);
        o.add("near", near);
        o.add("filter", new JsonArray());
        o.add("chans", new JsonArray());
        return o;
    }

    @Override
    boolean stillThere(BlockEntity be) {
        return be instanceof MagnetTile;
    }

    @Override int width() { return W; }
    @Override int height() { return H; }

    @Override
    void build(GuiElement<?> root) {
        var bar = tk.createEnergyBar(root, null);
        bar.bar().setEnergy(() -> l("e")).setCapacity(() -> Math.max(1L, l("m")));
        place(bar.container(), root, 5, 16, 14, 74);

        // area box: axis header, Rad row, Off row (the Field Crystal's grid)
        for (int a = 0; a < 3; a++) {
            int axis = a;
            place(label(root, () -> Component.literal(AXES[axis] + "  " + (2 * rad(axis) + 1)), Align.CENTER)
                    .setTooltip(() -> List.of(tk.translate("box.width", AXES[axis], 2 * rad(axis) + 1))), root, 46 + a * 56, 16, 52, 8);
        }
        areaRow(root, "rad", 25);
        areaRow(root, "off", 38);

        // toggles
        place(toggle(root, () -> "power", () -> flip("on"), () -> b("on"), toggleTip("on", () -> b("on"))), root, 24, 53, 16, 16);
        place(toggle(root, () -> "items", () -> flip("items"), () -> b("items"), toggleTip("items", () -> b("items"))), root, 42, 53, 16, 16);
        place(toggle(root, () -> "xp", () -> flip("xpon"), () -> b("xpon"), toggleTip("xpon", () -> b("xpon"))), root, 60, 53, 16, 16);
        // claims and wards: set by the server config, shown in the status box's settings line (no switch since 1.8.0)
        place(toggle(root, () -> "area", () -> flip("area"), () -> b("area"), toggleTip("area", () -> b("area"))), root, 78, 53, 16, 16);
        place(cycleButton(root, () -> redMode().sprite(), () -> cycleRed(1), () -> cycleRed(-1), this::redTip), root, 96, 53, 16, 16);
        for (int m = 0; m < 3; m++) {
            int mode = m;
            place(toggle(root, () -> MODE_ICON[mode], () -> setMode(mode), () -> i("fmode") == mode, () -> modeTip(mode)), root, 122 + m * 18, 53, 16, 16);
        }

        // tier / stats box
        GuiRectangle box = tk.shadedBorder(root).fill(Palette.Slot::fill).setTooltip(() -> List.of(tk.translate("stats"),
                tk.translate("stats.info", NumberFormat.full(l("pitem")), NumberFormat.full(l("pxp"))).withStyle(ChatFormatting.GRAY)));
        place(box, root, W - 98, 16, 80, 47);
        List<java.util.function.Supplier<Component>> lines = List.of(
                () -> tk.translate("xp", NumberFormat.shortNum(l("xp")), NumberFormat.shortNum(l("xpmax"))),
                () -> tk.translate("slots", i("used"), i("slots")),
                () -> tk.translate("upkeep", NumberFormat.shortNum(l("upkeep"))),
                () -> tk.translate("reach", i("rmax")));
        for (int k = 0; k < lines.size(); k++)
            place(new GuiText(box, lines.get(k)).setTextColour(Palette.Slot::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true), box, 3, 3 + k * 11, 74, 9);

        // power source
        GuiButton src = tk.createFlat3DButton(root, this::sourceText).setTooltip(this::sourceTip)
                .onPress(() -> cycleChannel(1), GuiButton.LEFT_CLICK).onPress(() -> cycleChannel(-1), GuiButton.RIGHT_CLICK);
        place(src, root, 24, 72, 142, 14);
        place(iconButton(root, "ward_crystal/copy", this::copyBox, () -> List.of(tk.translate("box.copy"),
                tk.translate("box.copy.info").withStyle(ChatFormatting.GRAY))), root, 170, 71, 16, 16);
        place(iconButton(root, "ward_crystal/paste", this::pasteBox, this::pasteTip), root, 188, 71, 16, 16);
        place(iconButton(root, "rift_charge/reset", this::resetBox, () -> List.of(tk.translate("box.reset"),
                tk.translate("box.reset.info", i("rmax"), 2 * i("rmax") + 1).withStyle(ChatFormatting.GRAY))), root, 206, 71, 16, 16);
        new GuiRectangle(src).fill(() -> 0xFF000000 | channelColour()).setEnabled(() -> !str("chan").isEmpty())
                .constrain(LEFT, relative(src.get(LEFT), 3)).constrain(TOP, relative(src.get(TOP), 3))
                .constrain(WIDTH, literal(8)).constrain(HEIGHT, literal(8));

        statusBox(root, 24, 89, W - 29, this::summary, this::settingsLine);

        // filter: text field + add / hand / clear, list in a dark frame
        place(label(root, () -> tk.translate("filter.head", s.getAsJsonArray("filter").size(), MagnetLogic.FILTER_MAX), Align.LEFT)
                .setTooltip(() -> List.of(tk.translate("filter"), tk.translate("filter.info").withStyle(ChatFormatting.GRAY))), root, 24, 116, 150, 9);
        var tf = tk.createTextField(root);
        place(tf.container(), root, 24, 128, 104, 14);
        tf.container().setTooltip(() -> List.of(tk.translate("filter.type"), tk.translate("filter.type.info").withStyle(ChatFormatting.GRAY)));
        field = tf.field().setMaxLength(MagnetLogic.ENTRY_MAX).setEnterPressed(this::addTyped);
        field.setTextState(TextState.create(() -> text, v -> text = v));
        place(iconButton(root, "add", this::addTyped, () -> List.of(tk.translate("filter.add"),
                tk.translate("filter.add.info").withStyle(ChatFormatting.GRAY))), root, 130, 127, 16, 16);
        place(iconButton(root, "hand", this::addHand, this::handTip), root, 148, 127, 16, 16);
        place(iconButton(root, "clear", this::clearFilter, () -> List.of(tk.translate("filter.clear"),
                tk.translate("filter.clear.info").withStyle(ChatFormatting.GRAY))), root, 166, 127, 16, 16);
        GuiRectangle frame = new GuiRectangle(root).rectangle(LIST_BG, LIST_EDGE);
        place(frame, root, 24, 146, 147, H - 151);
        list = new GuiList<Integer>(frame).setDisplayBuilder((parent, idx) -> new EntryRow(parent, idx)).setItemSpacing(0);
        Constraints.bind(list, frame, 1);
        new GuiText(frame, () -> tk.translate(i("fmode") == MagnetLogic.FILTER_OFF ? "filter.empty_off" : "filter.empty")).setTextColour(DIM).setShadow(false)
                .setWrap(true).setEnabled(() -> loaded && s.getAsJsonArray("filter").isEmpty())
                .constrain(LEFT, relative(frame.get(LEFT), 4)).constrain(RIGHT, relative(frame.get(RIGHT), -4))
                .constrain(TOP, relative(frame.get(TOP), 6)).constrain(HEIGHT, literal(30));
        var scroll = tk.vanillaScrollBar(root, Axis.Y);
        place(scroll.container(), root, 172, 146, 10, H - 151);
        scroll.slider().setSliderState(list.scrollState()).setScrollableElement(list);
        scroll.container().setTooltip(() -> List.of(tk.translate("filter.scroll"), tk.translate("filter.scroll.info").withStyle(ChatFormatting.GRAY)));

        // right column: output faces, XP, buffer
        int rx = 192;
        place(label(root, () -> tk.translate("faces"), Align.LEFT).setTooltip(() -> List.of(tk.translate("faces"),
                tk.translate("faces.info").withStyle(ChatFormatting.GRAY))), root, rx, 116, 110, 9);
        for (Direction d : Direction.values()) {
            int f = d.ordinal();
            place(toggle(root, () -> "push", () -> togglePush(f), () -> pushOn(f), () -> faceTip(f)), root, rx + f * 18, 127, 16, 16);
            place(label(root, () -> tk.translate("face." + d.getSerializedName() + ".short"), Align.CENTER).setTooltip(() -> faceTip(f)), root, rx + f * 18, 145, 16, 9);
        }
        place(label(root, () -> tk.translate("xp.head", NumberFormat.full(l("xp"))), Align.LEFT).setTooltip(this::xpTip), root, rx, 158, 110, 9);
        place(iconButton(root, "take_xp", () -> takeXp(false), () -> List.of(tk.translate("take_all"),
                tk.translate("take_all.info").withStyle(ChatFormatting.GRAY))), root, rx, 169, 16, 16);
        place(iconButton(root, "take_level", () -> takeXp(true), () -> List.of(tk.translate("take_level"),
                tk.translate("take_level.info").withStyle(ChatFormatting.GRAY))), root, rx + 18, 169, 16, 16);
        place(toggle(root, () -> "liquid", () -> { if (ready()) say(b("liquid") ? "liquid_yes" : "liquid_no"); }, () -> b("liquid"), this::liquidTip), root, rx + 36, 169, 16, 16);
        place(label(root, () -> tk.translate("buffer.head", NumberFormat.full(l("count"))), Align.LEFT)
                .setTooltip(() -> List.of(tk.translate("buffer"), tk.translate("buffer.info").withStyle(ChatFormatting.GRAY))), root, rx, 190, 112, 9);
        place(iconButton(root, "eject", this::eject, () -> List.of(tk.translate("eject"),
                tk.translate("eject.info").withStyle(ChatFormatting.GRAY))), root, rx, 201, 16, 16);
        Supplier<List<Component>> pulledTip = () -> List.of(tk.translate("pulled.head"),
                tk.translate("pulled.info", NumberFormat.full(l("pulled")), NumberFormat.full(l("pulledxp"))).withStyle(ChatFormatting.GRAY));
        place(label(root, () -> tk.translate("pulled", NumberFormat.shortNum(l("pulled"))), Align.LEFT).setTooltip(pulledTip), root, rx + 20, 200, 92, 9);
        place(label(root, () -> tk.translate("pulled.xp", NumberFormat.shortNum(l("pulledxp"))), Align.LEFT).setTooltip(pulledTip), root, rx + 20, 210, 92, 9);
        place(label(root, () -> b("edit") ? Component.empty() : tk.translate("locked", str("owner")).withStyle(good(false)), Align.LEFT)
                .setTooltip(() -> b("edit") ? List.of() : List.of(tk.translate("locked", str("owner")), tk.translate("locked.info").withStyle(ChatFormatting.GRAY))), root, rx, 222, 112, 9);
    }

    // ------------------------------------------------------------------ state helpers

    private int red() {
        return RedstoneControl.STANDARD.load(i("red"));
    }

    private RedstoneControl.Mode redMode() {
        return RedstoneControl.STANDARD.mode(red());
    }

    private boolean pushOn(int f) {
        return s.getAsJsonArray("push").get(f).getAsBoolean();
    }

    private List<JsonObject> channels() {
        List<JsonObject> out = new ArrayList<>();
        for (JsonElement e : s.getAsJsonArray("chans")) out.add(e.getAsJsonObject());
        return out;
    }

    private JsonObject current() {
        if (s.has("cview")) return s.getAsJsonObject("cview");
        String id = str("chan");
        for (JsonObject c : channels()) if (c.get("id").getAsString().equals(id)) return c;
        return null;
    }

    private int channelColour() {
        JsonObject c = current();
        return c == null ? 0x808080 : c.get("c").getAsInt() & 0xFFFFFF;
    }

    private Component sourceText() {
        if (str("chan").isEmpty()) return tk.translate("source.cable");
        JsonObject c = current();
        return c == null ? tk.translate("source.missing") : tk.translate("source.channel", c.get("n").getAsString());
    }

    private List<Component> sourceTip() {
        List<Component> t = new ArrayList<>();
        t.add(tk.translate("source"));
        t.add(sourceText().copy().withStyle(ChatFormatting.AQUA));
        JsonObject c = current();
        if (!str("chan").isEmpty() && c != null)
            t.add(tk.translate("source.stored", NumberFormat.shortNum(c.get("st").getAsLong()), NumberFormat.shortNum(c.get("cap").getAsLong()),
                    c.get("on").getAsInt()).withStyle(ChatFormatting.GOLD));
        if (channels().isEmpty()) t.add(tk.translate("source.none").withStyle(ChatFormatting.GRAY));
        t.add(tk.translate("source.cable.info").withStyle(ChatFormatting.GRAY));
        if (!channels().isEmpty()) t.addAll(hints(KeyHints.of().click(lang + "source.info", channels().size()).rightClick(KeyHints.BACK)));
        return t;
    }

    private Component summary() {
        String st = str("state");
        return switch (st) {
            case "running" -> tk.translate("sum.box", MagnetLogic.size(rad()), NumberFormat.full(l("vol"))).withStyle(good(true));
            case "full" -> tk.translate("sum.full").withStyle(good(false));
            default -> tk.translate("sum." + st).withStyle(good(false));
        };
    }

    private Component settingsLine() {
        Component c = Component.empty()
                .append(tk.translate("summary.items").withStyle(good(b("items")))).append("  ")
                .append(tk.translate("summary.xp").withStyle(good(b("xpon")))).append("  ")
                .append(tk.translate(b("claimsok") ? "summary.claims" : "summary.claims_off").withStyle(good(b("claimsok")))).append("  ")
                .append(Component.translatable(RedstoneControl.LINE, RedstoneButton.word(redMode()).withStyle(value()))).append("  ")
                .append(tk.translate("summary.filter", tk.translate("summary.filter." + i("fmode")).withStyle(value())));
        return c;
    }

    @Override
    List<Component> infoTip() {
        List<Component> tip = new ArrayList<>(List.of(title(),
                Component.translatable("tooltip.draconicascension.rift_magnet.what").withStyle(ChatFormatting.GRAY),
                tk.translate("info.power").withStyle(ChatFormatting.GRAY),
                tk.translate("info.throw").withStyle(ChatFormatting.GRAY),
                tk.translate("info.break").withStyle(ChatFormatting.GRAY),
                tk.translate(b("claimsok") ? "info.claims" : "info.claims_off").withStyle(ChatFormatting.GRAY)));
        if (i("t") < 2) tip.add(Component.translatable("tooltip.draconicascension.rift_magnet.upgrade").withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }

    private List<Component> redTip() {
        return RedstoneButton.tooltip(redMode());
    }

    private List<Component> modeTip(int mode) {
        boolean on = i("fmode") == mode;
        return List.of(tk.translate("mode." + mode), Component.translatable(on ? "screen.draconicascension.gadget.selected"
                : "screen.draconicascension.gadget.select").withStyle(good(on)), tk.translate("msg.mode_" + mode).withStyle(ChatFormatting.GRAY));
    }

    private Component face(int f) {
        return tk.translate("face." + Direction.values()[f].getSerializedName());
    }

    private List<Component> faceTip(int f) {
        String k = s.getAsJsonArray("near").get(f).getAsString();
        return List.of(face(f).copy().withStyle(ChatFormatting.GOLD), onOff(pushOn(f)),
                tk.translate("next_to", k.isEmpty() ? tk.translate("near.none") : Component.translatable(k)).withStyle(ChatFormatting.GRAY),
                tk.translate("faces.info").withStyle(ChatFormatting.GRAY));
    }

    private List<Component> handTip() {
        String h = str("hand");
        return withHints(List.of(tk.translate("filter.hand"), h.isEmpty() ? tk.translate("filter.hand.empty").withStyle(ChatFormatting.RED)
                        : Component.literal(h).withStyle(ChatFormatting.AQUA)), KeyHints.of().shiftClick(lang + "filter.hand.info"));
    }

    private List<Component> xpTip() {
        return List.of(tk.translate("xp.tank"), tk.translate("xp.tank.info", NumberFormat.full(l("xp")), NumberFormat.full(l("xpmax"))).withStyle(ChatFormatting.GRAY));
    }

    private List<Component> liquidTip() {
        return List.of(tk.translate("liquid"), tk.translate(b("liquid") ? "liquid.yes" : "liquid.no").withStyle(good(b("liquid"))),
                tk.translate("liquid.info").withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ actions

    private boolean editable() {
        if (!ready()) return false;
        if (!b("edit")) {
            say(dev.restjack.draconicascension.team.TeamAccess.blocked(str("owner"))); // issue #14: the shared line
            return false;
        }
        return true;
    }

    /** One row of the area grid: label, then "-" [value] "+" per axis; steps and typed values from NumberInput (#88). */
    private void areaRow(GuiElement<?> root, String which, int y) {
        Supplier<List<Component>> tip = () -> withHints(List.of(tk.translate("box." + which), tk.translate("box." + which + ".info", i("rmax")).withStyle(ChatFormatting.GRAY),
                tk.translate("box.step").withStyle(ChatFormatting.GRAY)), areaSpec(which).hints(0));
        place(label(root, () -> tk.translate("box." + which + ".short"), Align.LEFT).setTooltip(tip), root, 24, y + 2, 20, 9);
        for (int a = 0; a < 3; a++) {
            int axis = a, x = 46 + a * 56;
            place(tk.createFlat3DButton(root, () -> Component.literal("-")).setTooltip(tip).onPress(() -> areaStep(which, axis, -1)), root, x, y, 12, 12);
            var box = NumberBox.create(tk, root, () -> areaSpec(which), () -> arr(which)[axis], Long::toString, t -> areaTyped(which, axis, t));
            place(box.container(), root, x + 13, y, 26, 12);
            box.container().setTooltip(() -> withHints(List.of(tk.translate("box." + which), tk.translate("box." + which + ".info", i("rmax")).withStyle(ChatFormatting.GRAY)), NumberInput.typeHints()));
            place(tk.createFlat3DButton(root, () -> Component.literal("+")).setTooltip(tip).onPress(() -> areaStep(which, axis, 1)), root, x + 40, y, 12, 12);
        }
    }

    private int[] arr(String key) {
        int[] v = new int[3];
        if (s.has(key)) for (int k = 0; k < 3; k++) v[k] = s.getAsJsonArray(key).get(k).getAsInt();
        return v;
    }

    private int[] rad() { return arr("rad"); }
    private int rad(int axis) { return rad()[axis]; }

    private void putBox(int[] r, int[] o) {
        JsonArray jr = new JsonArray(), jo = new JsonArray();
        for (int k = 0; k < 3; k++) {
            jr.add(r[k]);
            jo.add(o[k]);
        }
        s.add("rad", jr);
        s.add("off", jo);
    }

    /** The area's limits: radius 0 to the reach, offset within the reach (the radius then narrows it, MagnetLogic.clampBox). */
    private NumberInput areaSpec(String which) {
        int reach = i("rmax");
        return NumberInput.numbers(which.equals("rad") ? 0 : -reach, reach);
    }

    private void areaStep(String which, int axis, int sign) {
        if (!editable()) return;
        int before = arr(which)[axis];
        areaSet(which, axis, sign, areaSpec(which).next(before, sign, NumberBox.shift(), NumberBox.ctrl()), null);
    }

    private void areaTyped(String which, int axis, NumberInput.Typed t) {
        if (!editable()) return;
        if (!t.ok()) {
            say(NumberBox.message(t, Long::toString));
            return;
        }
        int before = arr(which)[axis];
        areaSet(which, axis, Long.compare(t.value(), before), (int) t.value(), t);
    }

    /** Moves one axis to {@code target}, keeps the box in reach, sends the change; {@code typed} is the typed value, if any. */
    private void areaSet(String which, int axis, int sign, int target, NumberInput.Typed typed) {
        int reach = i("rmax");
        int[] r = rad(), o = arr("off");
        int before = (which.equals("rad") ? r : o)[axis];
        (which.equals("rad") ? r : o)[axis] = target;
        int[] oldOff = o.clone();
        MagnetLogic.clampBox(r, o, reach);
        int after = (which.equals("rad") ? r : o)[axis];
        boolean snapped = typed != null && after != typed.asked();
        if (after == before) {
            if (snapped) say(NumberBox.message(new NumberInput.Typed(NumberInput.Result.SNAPPED, after, typed.asked(), typed.text()), Long::toString));
            else say(which.equals("rad") ? (sign > 0 ? "radius_limit" : "radius_min") : "offset_limit", AXES[axis], reach);
            return;
        }
        putBox(r, o);
        if (snapped) say(NumberBox.message(new NumberInput.Typed(NumberInput.Result.SNAPPED, after, typed.asked(), typed.text()), Long::toString));
        else if (which.equals("off")) say("offset_set", AXES[axis], after);
        else if (o[axis] != oldOff[axis]) say("radius_shifted", AXES[axis], after, 2 * after + 1, o[axis]);
        else say("radius_set", AXES[axis], after, 2 * after + 1);
        JsonObject m = new JsonObject();
        m.addProperty("i", axis);
        m.addProperty("d", after - before);
        send(which, m);
    }

    /** Copied box, shared by every magnet screen until the game closes. */
    private static int[] clipRad, clipOff;

    private void copyBox() {
        if (!ready()) return;
        clipRad = rad();
        clipOff = arr("off");
        say("box_copied", MagnetLogic.size(clipRad));
    }

    private List<Component> pasteTip() {
        return List.of(tk.translate("box.paste"), clipRad == null ? tk.translate("box.paste.none").withStyle(ChatFormatting.RED)
                        : tk.translate("box.paste.has", MagnetLogic.size(clipRad), clipOff[0], clipOff[1], clipOff[2]).withStyle(ChatFormatting.AQUA),
                tk.translate("box.paste.info").withStyle(ChatFormatting.GRAY));
    }

    private void pasteBox() {
        if (!editable()) return;
        if (clipRad == null) {
            say("box_paste_none");
            return;
        }
        int[] r = clipRad.clone(), o = clipOff.clone();
        MagnetLogic.clampBox(r, o, i("rmax"));
        putBox(r, o);
        say(java.util.Arrays.equals(r, clipRad) && java.util.Arrays.equals(o, clipOff) ? "box_pasted" : "box_pasted_clamped", MagnetLogic.size(r));
        JsonObject m = new JsonObject();
        JsonArray jr = new JsonArray(), jo = new JsonArray();
        for (int k = 0; k < 3; k++) {
            jr.add(r[k]);
            jo.add(o[k]);
        }
        m.add("rad", jr);
        m.add("off", jo);
        send("box", m);
    }

    private void resetBox() {
        if (!editable()) return;
        int m = i("rmax");
        putBox(new int[]{m, m, m}, new int[3]);
        say("box_reset", MagnetLogic.size(rad()));
        send("boxreset");
    }

    private void flip(String key) {
        if (!editable()) return;
        boolean on = !b(key);
        s.addProperty(key, on);
        say(key + (on ? "_on" : "_off"));
        send(key);
    }

    private void cycleRed(int step) {
        if (!editable()) return;
        int v = RedstoneControl.STANDARD.step(red(), step);
        s.addProperty("red", v);
        say(RedstoneButton.said(redMode()));
        JsonObject m = new JsonObject();
        m.addProperty("d", step);
        send("red", m);
    }

    private void setMode(int mode) {
        if (!editable()) return;
        s.addProperty("fmode", mode);
        say("mode_" + mode);
        JsonObject m = new JsonObject();
        m.addProperty("v", mode);
        send("fmode", m);
    }

    /** Cable only, then every channel the player may draw from, in the server's order. */
    private void cycleChannel(int step) {
        if (!editable()) return;
        List<JsonObject> chans = channels();
        if (chans.isEmpty()) {
            say(str("chan").isEmpty() ? "no_channels" : "source_cable");
            if (!str("chan").isEmpty()) setChannel("");
            return;
        }
        int at = -1;
        for (int k = 0; k < chans.size(); k++) if (chans.get(k).get("id").getAsString().equals(str("chan"))) at = k;
        int next = Math.floorMod(at + 1 + step, chans.size() + 1) - 1; // -1 = cable only
        if (next < 0) {
            say("source_cable");
            setChannel("");
        } else {
            say("source_channel", chans.get(next).get("n").getAsString());
            setChannel(chans.get(next).get("id").getAsString());
        }
    }

    private void setChannel(String id) {
        s.addProperty("chan", id);
        s.remove("cview");
        JsonObject m = new JsonObject();
        m.addProperty("v", id);
        send("chan", m);
    }

    private void addTyped() {
        if (!editable()) return;
        String e = MagnetLogic.normalize(text);
        if (e == null) {
            say(text.isBlank() ? "filter_type" : "filter_bad", text);
            return;
        }
        if (!addEntry(e)) return;
        text = "";
        JsonObject m = new JsonObject();
        m.addProperty("v", e);
        send("fadd", m);
    }

    private void addHand() {
        if (!editable()) return;
        String h = str("hand");
        if (h.isEmpty()) {
            say("hand_empty");
            return;
        }
        boolean mod = shift();
        String e = mod ? "@" + h.substring(0, h.indexOf(':')) : h;
        if (!addEntry(e)) return;
        JsonObject m = new JsonObject();
        m.addProperty("mod", mod);
        send("fhand", m);
    }

    /** Local copy first; false (with a message) when full or already there. */
    private boolean addEntry(String e) {
        JsonArray f = s.getAsJsonArray("filter");
        for (JsonElement x : f) if (x.getAsString().equals(e)) {
            say("filter_dupe", e);
            return false;
        }
        if (f.size() >= MagnetLogic.FILTER_MAX) {
            say("filter_full", MagnetLogic.FILTER_MAX);
            return false;
        }
        f.add(e);
        say("filter_added", e);
        if (i("fmode") == MagnetLogic.FILTER_OFF) say("filter_added_off", e);
        refreshList();
        return true;
    }

    private void removeEntry(int idx) {
        if (!editable()) return;
        JsonArray f = s.getAsJsonArray("filter");
        if (idx < 0 || idx >= f.size()) return;
        String e = f.remove(idx).getAsString();
        say("filter_removed", e);
        refreshList();
        JsonObject m = new JsonObject();
        m.addProperty("i", idx);
        send("fdel", m);
    }

    private void clearFilter() {
        if (!editable()) return;
        if (s.getAsJsonArray("filter").isEmpty()) {
            say("filter_already_empty");
            return;
        }
        s.add("filter", new JsonArray());
        say("filter_cleared");
        refreshList();
        send("fclear");
    }

    private void togglePush(int f) {
        if (!editable()) return;
        boolean on = !pushOn(f);
        s.getAsJsonArray("push").set(f, new JsonPrimitive(on));
        say(on ? "push_on" : "push_off", face(f));
        JsonObject m = new JsonObject();
        m.addProperty("i", f);
        send("push", m);
    }

    private void takeXp(boolean level) {
        if (!editable()) return;
        if (l("xp") <= 0) {
            say("xp_empty");
            return;
        }
        say(level ? "took_level" : "took_all", NumberFormat.full(l("xp")));
        JsonObject m = new JsonObject();
        m.addProperty("level", level);
        send("takexp", m);
    }

    private void eject() {
        if (!editable()) return;
        say(i("used") == 0 ? "buffer_empty" : "ejected", NumberFormat.full(l("count")));
        send("eject");
    }

    private boolean fieldFocused;

    @Override
    void tick() {
        boolean focused = field != null && field.isFocused();
        if (focused && !fieldFocused) say("filter_typing");
        fieldFocused = focused;
    }

    @Override
    void onReceive() {
        refreshList();
    }

    private void refreshList() {
        if (list == null) return;
        List<Integer> keys = new ArrayList<>();
        for (int k = 0; k < s.getAsJsonArray("filter").size(); k++) keys.add(k);
        if (!keys.equals(list.getList())) {
            list.getList().clear();
            list.getList().addAll(keys);
            list.markDirty();
        }
    }

    @Override
    boolean escape() {
        if (field != null && field.isFocused()) {
            field.setFocus(false);
            text = "";
            say("edit_cancelled");
            return true;
        }
        return false;
    }

    private static String fit(Font font, String t, int width) {
        if (font.width(t) <= width) return t;
        return font.plainSubstrByWidth(t, Math.max(0, width - font.width("..."))) + "...";
    }

    /** "Cobblestone", "Mod: create", "Tag: c:ores". */
    private Component describe(String e) {
        if (e.startsWith("@")) return tk.translate("kind.mod", e.substring(1));
        if (e.startsWith("#")) return tk.translate("kind.tag", e.substring(1));
        Identifier id = Identifier.tryParse(e);
        var item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        return item == null ? tk.translate("kind.unknown", e) : item.getDefaultInstance().getHoverName();
    }

    /** One filter entry: name, raw id dim on the right, a red × to remove. */
    private final class EntryRow extends GuiElement<EntryRow> implements BackgroundRender {
        private final int idx;
        private double mx;

        EntryRow(@NotNull GuiParent<?> parent, int idx) {
            super(parent);
            this.idx = idx;
            constrain(HEIGHT, literal(ROW));
            setTooltip(this::tip);
            setTooltipDelay(5);
        }

        private String entry() {
            JsonArray f = s.getAsJsonArray("filter");
            return idx < f.size() ? f.get(idx).getAsString() : null;
        }

        private boolean onX(double x) {
            return xMax() - x < 12;
        }

        private List<Component> tip() {
            String e = entry();
            if (e == null) return List.of();
            if (onX(mx)) return List.of(tk.translate("filter.remove"));
            return List.of(describe(e).copy().withStyle(ChatFormatting.AQUA), Component.literal(e).withStyle(ChatFormatting.GRAY),
                    tk.translate(i("fmode") == MagnetLogic.FILTER_DENY ? "filter.row.deny" : i("fmode") == MagnetLogic.FILTER_ALLOW
                            ? "filter.row.allow" : "filter.row.off").withStyle(ChatFormatting.GRAY),
                    tk.translate("filter.remove").withStyle(ChatFormatting.DARK_GRAY));
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (entry() == null || !isMouseOver() || button != 0 || !onX(mouseX)) return false;
            removeEntry(idx);
            mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
            return true;
        }

        @Override
        public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            String e = entry();
            if (e == null) return;
            Font font = render.font();
            double x = xMin(), y = yMin(), right = xMax();
            boolean hover = isMouseOver();
            if (hover) render.rect(x, y, xSize(), ySize(), 0x30FFFFFF);
            int colour = e.startsWith("#") ? 0xFFE0A640 : e.startsWith("@") ? 0xFFB070FF : LIST_TEXT;
            render.drawString(fit(font, describe(e).getString(), (int) (right - x - 16)), x + 3, y + 2,
                    i("fmode") == MagnetLogic.FILTER_OFF ? DIM : colour, false);
            boolean xHover = hover && onX(mouseX);
            render.drawString("×", right - 9, y + 2, xHover ? 0xFFFF5050 : 0xFFA03030, false);
        }
    }
}

package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ScreenPlaceholders;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.SideFrame;
import dev.restjack.draconicascension.ui.SidesPicker;
import dev.restjack.draconicascension.ui.SidesPopup;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ui.XpPanel;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ChannelList;
import dev.restjack.draconicascension.ui.ChannelPicker;
import dev.restjack.draconicascension.compat.JadeLines;
import dev.restjack.draconicascension.ui.FilterEditor;
import dev.restjack.draconicascension.ui.FilterList;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.BoxArea;
import dev.restjack.draconicascension.ui.BoxPicker;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Rift Magnet screen, 298 x 236 (with the side column fits 320 x 240): energy bar, area box grid (radius + offset per axis,
 * copy / paste / reset), toggles (on, items, XP, filter mode), power source picker (Rift channels from RiftApi, or cable
 * only), filter list with a text field, output faces, the shared XP panel (#125) and buffer eject, and the status box
 * at the bottom (#249). Side column (#86): output sides, Redstone, Settings (theme, Show area), Info.
 */
final class MagnetView extends GadgetView {
    private static final int W = 298, H = 236, ROW = 11;
    /**
     * #249: the filter and the right column start under the power source button; the status box sits at the bottom of
     * the screen ({@code H - 28}, as the Weave screens), under everything else. {@code StatusBottomTest} checks it.
     */
    static final int BODY_Y = 89, STATUS_Y = H - 28;
    private static final String[] MODE_ICON = {"field_crystal/mode_all", "field_crystal/mode_allow", "field_crystal/mode_deny"};

    private GuiList<Integer> list;
    private GuiTextField field;
    /** The area rows: copy / paste / reset sit in Settings (#210). */
    private BoxArea area;
    private String text = "";

    MagnetView(BlockPos pos) {
        super(pos, "rift_magnet");
    }

    @Override
    JsonObject placeholder() {
        return ScreenPlaceholders.magnet();
    }

    @Override
    boolean stillThere(BlockEntity be) {
        return be instanceof MagnetTile;
    }

    /** #210: the flat look (style guide 1b). */
    @Override
    boolean flat() {
        return true;
    }

    @Override int width() { return W; }
    @Override int height() { return H; }

    @Override
    void build(GuiElement<?> root) {
        var bar = tk.createEnergyBar(root, null);
        bar.bar().setEnergy(() -> l("e")).setCapacity(() -> Math.max(1L, l("m")));
        place(bar.container(), root, 5, 16, 14, 74);

        // area: the shared box rows (#109); the outline shows only with "Show area" on (#166)
        area = BoxArea.build(tk, root, 24, 16, new AreaHost(), () -> tk.translate("box.step"), true);

        // toggles
        place(toggle(root, () -> UiIcons.POWER.sprite(), () -> flip("on"), () -> b("on"), toggleTip("on", () -> b("on"))), root, 24, 53, 16, 16);
        place(toggle(root, () -> "items", () -> flip("items"), () -> b("items"), toggleTip("items", () -> b("items"))), root, 42, 53, 16, 16);
        place(toggle(root, () -> "xp", () -> flip("xpon"), () -> b("xpon"), toggleTip("xpon", () -> b("xpon"))), root, 60, 53, 16, 16);
        // claims and wards: set by the server config, shown in the status box's settings line (no switch since 1.8.0)
        // #86: Show area moved to Settings, Redstone to the side column
        // #210: the filter mode is a pick-one choice: a pill with words (Off / Allow / Deny), not three toggles
        List<Supplier<Component>> modeWords = List.of(() -> tk.translate("summary.filter.0"), () -> tk.translate("summary.filter.1"),
                () -> tk.translate("summary.filter.2"));
        place(new SegmentStrip(root, modeWords, () -> i("fmode"), this::setMode, this::modeTip), root, 84, 55, 96, 12);

        // tier / stats box: a soft card (#210: was a dark slot box, a black slab on the light theme)
        GuiElement<?> box = new Card(root);
        box.setTooltip(() -> List.of(tk.translate("stats"),
                JadeLines.xp(l("xp"), l("xpmax")).withStyle(GadgetView.value()), tk.translate("stats.info", NumberFormat.full(l("pitem")), NumberFormat.full(l("pxp"))).withStyle(ChatFormatting.GRAY)));
        place(box, root, W - 87, 16, 82, 47);
        // #156: no XP line in the box; the XP panel shows the tank, the tooltip says it in the shared XP words
        List<java.util.function.Supplier<Component>> lines = List.of(
                () -> tk.translate("slots", i("used"), i("slots")),
                () -> tk.translate("upkeep", NumberFormat.shortNum(l("upkeep"))),
                () -> tk.translate("reach", i("rmax")));
        for (int k = 0; k < lines.size(); k++)
            place(new GuiText(box, lines.get(k)).setTextColour(() -> FlatButton.text(true)).setShadow(false).setAlignment(Align.LEFT).setTrim(true), box, 4, 4 + k * 11, 74, 9);

        // power source
        // #210: copy / paste / reset of the area moved to Settings; the source button takes the row
        GuiButton src = FlatButton.create(root, this::sourceText).setTooltip(this::sourceTip)
                .onPress(this::pickChannel, GuiButton.LEFT_CLICK).onPress(() -> cycleChannel(-1), GuiButton.RIGHT_CLICK);
        place(src, root, 24, 72, 182, 14);
        new GuiRectangle(src).fill(() -> 0xFF000000 | channelColour()).setEnabled(() -> !str("chan").isEmpty())
                .constrain(LEFT, relative(src.get(LEFT), 3)).constrain(TOP, relative(src.get(TOP), 3))
                .constrain(WIDTH, literal(8)).constrain(HEIGHT, literal(8));

        // filter: text field + add / hand / clear, list in a dark frame
        place(label(root, () -> tk.translate("filter.head", FilterEditor.count(s.getAsJsonArray("filter").size(), MagnetLogic.FILTER_MAX)), Align.LEFT)
                .setTooltip(() -> List.of(tk.translate("filter"), tk.translate("filter.info").withStyle(ChatFormatting.GRAY))), root, 24, BODY_Y, 150, 9);
        var tf = FlatButton.field(tk, root, null);
        place(tf.container(), root, 24, BODY_Y + 12, 98, 14);
        tf.container().setTooltip(() -> FilterEditor.typeTip(MagnetLogic.SYNTAX));
        field = tf.field().setMaxLength(MagnetLogic.ENTRY_MAX).setEnterPressed(this::addTyped);
        field.setTextState(TextState.create(() -> text, v -> text = v));
        place(iconButton(root, UiIcons.ADD.sprite(), this::addTyped, () -> List.of(tk.translate("filter.add"),
                tk.translate("filter.add.info").withStyle(ChatFormatting.GRAY))), root, 124, BODY_Y + 11, 16, 16);
        place(cycleButton(root, () -> "hand", this::addHand, this::nextHeld, this::handTip), root, 142, BODY_Y + 11, 16, 16);
        place(iconButton(root, UiIcons.CLEAR.sprite(), this::clearFilter, FilterEditor::clearTip), root, 160, BODY_Y + 11, 16, 16);
        GuiRectangle frame = new GuiRectangle(root).rectangle(ListColours::bg, ListColours::edge);
        place(frame, root, 24, BODY_Y + 30, 141, STATUS_Y - 4 - (BODY_Y + 30));
        list = new GuiList<Integer>(frame).setDisplayBuilder((parent, idx) -> new EntryRow(parent, idx)).setItemSpacing(0);
        Constraints.bind(list, frame, 1);
        new GuiText(frame, () -> tk.translate(i("fmode") == MagnetLogic.FILTER_OFF ? "filter.empty_off" : "filter.empty")).setTextColour(ListColours::dim).setShadow(false)
                .setWrap(true).setEnabled(() -> loaded && s.getAsJsonArray("filter").isEmpty())
                .constrain(LEFT, relative(frame.get(LEFT), 4)).constrain(RIGHT, relative(frame.get(RIGHT), -4))
                .constrain(TOP, relative(frame.get(TOP), 6)).constrain(HEIGHT, literal(30));
        var scroll = FlatButton.scrollBar(root, Axis.Y);
        place(scroll.container(), root, 166, BODY_Y + 30, 10, STATUS_Y - 4 - (BODY_Y + 30));
        scroll.slider().setSliderState(list.scrollState()).setScrollableElement(list);
        scroll.container().setTooltip(() -> List.of(tk.translate("filter.scroll"), tk.translate("filter.scroll.info").withStyle(ChatFormatting.GRAY)));

        // right column: output faces, XP, buffer
        int rx = 180;
        place(label(root, () -> tk.translate("faces"), Align.LEFT).setTooltip(() -> List.of(tk.translate("faces"),
                tk.translate("faces.info").withStyle(ChatFormatting.GRAY))), root, rx, BODY_Y, 110, 9);
        // the shared sides picker (#87) opens from the side column; the Out sides here
        // #210: the side names in full ("Out: Down, West"), wrapped onto a second row, not single letters
        place(label(root, this::outSides, Align.LEFT).setTrim(false).setWrap(true).setTooltip(() -> List.of(tk.translate("faces"),
                tk.translate("faces.info").withStyle(ChatFormatting.GRAY))), root, rx, BODY_Y + 12, 112, 19);
        // the shared XP panel (#125): Take / Store, Click 1 level, Shift 10, Ctrl all
        XpPanel.build(tk, root, rx, BODY_Y + 41, 110, new XpPanel.Host() {
            @Override public long xp() { return l("xp"); }
            @Override public long tank() { return l("xpmax"); }
            @Override public boolean editable() { return MagnetView.this.editable(); }
            @Override public void say(Component message) { MagnetView.this.say(message); }
            @Override public void send(int op, int levels) { sendXp(op, levels); }
            @Override public Component comparator() { return XpPanel.comparatorOther(tk.translate("comparator")); }
        }, true);
        place(label(root, () -> tk.translate("buffer.head", NumberFormat.full(l("count"))), Align.LEFT)
                .setTooltip(() -> List.of(tk.translate("buffer"), tk.translate("buffer.info").withStyle(ChatFormatting.GRAY))), root, rx, BODY_Y + 74, 112, 9);
        place(iconButton(root, "eject", this::eject, () -> List.of(tk.translate("eject"),
                tk.translate("eject.info").withStyle(ChatFormatting.GRAY))), root, rx, BODY_Y + 85, 16, 16);
        Supplier<List<Component>> pulledTip = () -> List.of(tk.translate("pulled.head"),
                tk.translate("pulled.info", NumberFormat.full(l("pulled")), NumberFormat.full(l("pulledxp"))).withStyle(ChatFormatting.GRAY));
        place(label(root, () -> tk.translate("pulled", NumberFormat.shortNum(l("pulled"))), Align.LEFT).setTooltip(pulledTip), root, rx + 20, BODY_Y + 84, 92, 9);
        place(label(root, () -> tk.translate("pulled.xp", NumberFormat.shortNum(l("pulledxp"))), Align.LEFT).setTooltip(pulledTip), root, rx + 20, BODY_Y + 94, 92, 9);
        place(label(root, () -> b("edit") ? Component.empty() : tk.translate("locked", str("owner")).withStyle(good(false)), Align.LEFT)
                .setTooltip(() -> b("edit") ? List.of() : List.of(tk.translate("locked", str("owner")), tk.translate("locked.info").withStyle(ChatFormatting.GRAY))), root, rx, BODY_Y + 106, 112, 9);

        // #249: the status box at the bottom of the screen (style guide "Status box"); line 2 no longer repeats the
        // buffer and pulled counts shown in the right column
        statusBox(root, 24, STATUS_Y, W - 29, this::summary, this::settingsLine);
    }

    // ------------------------------------------------------------------ side column (#86)

    private final SidesPopup sidesWin = SidesPopup.create();

    @Override
    void sideButtons(SideButtons side) {
        side.toggle(() -> FieldCrystalClient.TEX.get(SidesPopup.ICON), sidesWin::isOpen, () -> sidesWin.tip(sides(), pushCodes()), sidesWin::toggle);
        control(side, RedstoneControl.STANDARD, this::red, this::cycleRed); // #482: the shared Control tab
    }

    @Override
    void windows(GuiElement<?> root) {
        sidesWin.attach(tk, root, sides(), this::say);
    }

    @Override
    int settingsHeight() {
        return super.settingsHeight() + SidePanel.ROW + 16 + SidePanel.ROW;
    }

    @Override
    void settings(GuiElement<?> body) {
        super.settings(body);
        // #248: a switch, as the Grinder's Show area (was a 16 px icon toggle)
        SidePanel.flatToggleRow(body, 0, 30, () -> b("area"), () -> flip("area"), tk.translate("toggle.area"), toggleTip("area", () -> b("area")));
        // #210: the area's copy / paste / reset (were on the main page)
        SidePanel.flatHeading(body, 0, 52, SETTINGS_W - 10, tk.translate("area"));
        place(iconButton(body, UiIcons.COPY.sprite(), () -> area.copy(), () -> area.copyTip()), body, 0, 66, 16, 16);
        place(iconButton(body, UiIcons.PASTE.sprite(), () -> area.paste(), () -> area.pasteTip()), body, 18, 66, 16, 16);
        place(iconButton(body, UiIcons.RESET.sprite(), () -> area.reset(), () -> area.resetTip()), body, 36, 66, 16, 16);
        SidePanel.label(body, 58, 70, tk.translate("area.tools"));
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
        t.addAll(hints(KeyHints.of().click(ChannelList.P_OPEN).rightClick(KeyHints.BACK)));
        return t;
    }

    private Component summary() {
        Component idle = controlIdle(); // #487: the Control's state first, as the tab and the panel
        if (idle != null) return idle;
        String st = str("state");
        // #487: a redstone stop says what the Control panel says
        Component words = st.equals("running") ? tk.translate("sum.box", MagnetLogic.size(rad()), NumberFormat.full(l("vol"))) : Component.translatable(MagnetLogic.summaryKey(st, red()));
        return StatusBox.paint(words, MagnetLogic.statusState(st, red())); // #101
    }

    /**
     * #210: line 2 is not the switches again (they show on their buttons). #249: nor the buffer and pulled counts (the
     * right column shows them): only the claims warning when claims are not checked, else empty.
     */
    private Component settingsLine() {
        return b("claimsok") ? Component.empty() : tk.translate("summary.claims_off").withStyle(good(false));
    }

    @Override
    List<Component> infoTip() {
        List<Component> tip = new ArrayList<>(List.of(title(),
                Component.translatable("tooltip.draconicascension.rift_magnet.what").withStyle(ChatFormatting.GRAY),
                tk.translate("info.power").withStyle(ChatFormatting.GRAY),
                tk.translate("info.throw").withStyle(ChatFormatting.GRAY),
                tk.translate("info.break").withStyle(ChatFormatting.GRAY),
                tk.translate(b("claimsok") ? "info.claims" : "info.claims_off").withStyle(ChatFormatting.GRAY)));
        if (MagnetLogic.canUpgrade(i("t"))) tip.add(Component.translatable("tooltip.draconicascension.rift_magnet.upgrade").withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }


    private List<Component> modeTip(int mode) {
        return FilterEditor.modeTip(FilterList.Mode.of(mode), i("fmode") == mode, tk.translate("msg.mode_" + mode));
    }

    /** Push faces as saved ints for the shared picker: 1 = Out (pushes the buffer there), 0 = Off. */
    private int[] pushCodes() {
        int[] c = new int[6];
        for (int f = 0; f < 6; f++) c[f] = pushOn(f) ? 1 : 0;
        return c;
    }

    /** "Out: Up, North" (the sides that push, #210: full names), or "All Off". */
    private Component outSides() {
        StringBuilder sb = new StringBuilder();
        for (int w : SideFrame.WORLD_LIST) if (pushOn(w)) sb.append(sb.length() == 0 ? "" : ", ").append(SidesPicker.worldName(w).getString());
        return sb.length() == 0 ? Component.translatable("ui.draconicascension.sides.all_off").withStyle(ChatFormatting.GRAY)
                : SidesPicker.word(SideControl.Mode.OUT).append(": " + sb);
    }

    private SidesPicker sidesPicker;

    private SidesPicker sides() {
        if (sidesPicker != null) return sidesPicker;
        sidesPicker = SidesPicker.world(SideControl.OUT_ONLY, new SidesPicker.Host() {
            @Override
            public int code(int side) {
                return pushOn(side) ? 1 : 0;
            }

            @Override
            public boolean change(int side, int code, boolean back) {
                if (!editable()) return false;
                if ((code == 1) == pushOn(side)) return true;
                s.getAsJsonArray("push").set(side, new JsonPrimitive(code == 1));
                JsonObject m = new JsonObject();
                m.addProperty("i", side);
                send("push", m);
                return true;
            }

            @Override
            public void say(Component message) {
                MagnetView.this.say(message);
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return tk.translate("side." + SideControl.OUT_ONLY.code(mode));
            }

            @Override
            public Component detail(int side) {
                String k = s.getAsJsonArray("near").get(side).getAsString();
                return tk.translate("next_to", k.isEmpty() ? tk.translate("near.none") : Component.translatable(k));
            }

            @Override
            public List<Component> notes() {
                return List.of(tk.translate("faces.info"));
            }
        }).look(SidesPicker.Look.theme(0xFF4F7AB8)).at(() -> pos, dev.restjack.draconicascension.ui.SidesNet.Flow.ITEMS); // 3D view (#182)
        return sidesPicker;
    }

    /** The "+ held item" picker (#120): the item in the main hand, its mod or one of its tags. */
    private final FilterEditor.HeldPicker held = new FilterEditor.HeldPicker(MagnetLogic.SYNTAX);

    private static net.minecraft.world.item.ItemStack hand() {
        var p = net.minecraft.client.Minecraft.getInstance().player;
        return p == null ? net.minecraft.world.item.ItemStack.EMPTY : p.getMainHandItem();
    }

    private List<Component> handTip() {
        return held.tooltip(hand());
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

    private int[] arr(String key) {
        int[] v = new int[3];
        if (s.has(key)) for (int k = 0; k < 3; k++) v[k] = s.getAsJsonArray(key).get(k).getAsInt();
        return v;
    }

    private int[] rad() { return arr("rad"); }

    private void putBox(int[] r, int[] o) {
        JsonArray jr = new JsonArray(), jo = new JsonArray();
        for (int k = 0; k < 3; k++) {
            jr.add(r[k]);
            jo.add(o[k]);
        }
        s.add("rad", jr);
        s.add("off", jo);
    }

    /** The magnet's side of the shared box rows (#109): reach limits; paste is "box", reset (to the full reach) "boxreset". */
    private final class AreaHost implements BoxArea.Host {
        @Override
        public boolean editable() {
            return MagnetView.this.editable();
        }

        @Override
        public boolean ready() {
            return MagnetView.this.ready();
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
            return BoxPicker.Limits.reach(i("rmax"));
        }

        @Override
        public void store(int[] radius, int[] offset) {
            putBox(radius, offset);
        }

        @Override
        public void say(Component message) {
            MagnetView.this.say(message);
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
            JsonArray jr = new JsonArray(), jo = new JsonArray();
            for (int k = 0; k < 3; k++) {
                jr.add(radius[k]);
                jo.add(offset[k]);
            }
            m.add("rad", jr);
            m.add("off", jo);
            send("box", m);
        }

        @Override
        public void sendReset() {
            send("boxreset");
        }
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

    /** Click on the power source button: the shared channel list (#93, #156), "No channel" first = cable only. */
    private void pickChannel() {
        if (!editable()) return;
        ChannelPicker.open(tk.translate("source"), s.getAsJsonArray("chans"), str("chan"), row -> {
            String id = row.get("id").getAsString();
            if (id.isEmpty()) say("source_cable");
            else say("source_channel", row.has("n") ? row.get("n").getAsString() : "");
            setChannel(id);
        });
    }

    /** Right-click: cable only, then every channel the player may draw from, in the server's order (one step back). */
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
        FilterList.Parsed p = FilterList.parse(text, MagnetLogic.SYNTAX);
        if (!p.ok()) {
            say(FilterEditor.problem(p.problem(), text.strip(), MagnetLogic.SYNTAX));
            return;
        }
        String e = p.entry();
        if (!addEntry(e)) return;
        text = "";
        JsonObject m = new JsonObject();
        m.addProperty("v", e);
        send("fadd", m);
    }

    /** Click: add the picked choice; Shift-click: the item's whole mod. Sent as a typed entry (the server checks it). */
    private void addHand() {
        if (!editable()) return;
        String e = shift() ? held.mod(hand()) : held.current(hand());
        if (e == null) {
            say(FilterEditor.heldEmpty());
            return;
        }
        if (!addEntry(e)) return;
        JsonObject m = new JsonObject();
        m.addProperty("v", e);
        send("fadd", m);
    }

    /** Right-click: the next choice (the item, its mod, its tags). */
    private void nextHeld() {
        held.next(hand());
        say(held.said(hand()));
    }

    /** Local copy first; false (with a message) when full or already there. */
    private boolean addEntry(String e) {
        JsonArray f = s.getAsJsonArray("filter");
        List<String> now = new ArrayList<>();
        for (JsonElement x : f) now.add(x.getAsString());
        FilterList.Added a = FilterList.check(now, e, MagnetLogic.FILTER_MAX);
        say(FilterEditor.added(a, e, MagnetLogic.SYNTAX));
        if (a != FilterList.Added.ADDED) return false;
        f.add(e);
        if (i("fmode") == MagnetLogic.FILTER_OFF) say("filter_added_off", FilterEditor.describe(e, MagnetLogic.SYNTAX));
        refreshList();
        return true;
    }

    private void removeEntry(int idx) {
        if (!editable()) return;
        JsonArray f = s.getAsJsonArray("filter");
        if (idx < 0 || idx >= f.size()) return;
        String e = f.remove(idx).getAsString();
        say(FilterEditor.removed(e, MagnetLogic.SYNTAX));
        refreshList();
        JsonObject m = new JsonObject();
        m.addProperty("i", idx);
        send("fdel", m);
    }

    private void clearFilter() {
        if (!editable()) return;
        if (s.getAsJsonArray("filter").isEmpty()) {
            say(FilterEditor.cleared(true));
            return;
        }
        s.add("filter", new JsonArray());
        say(FilterEditor.cleared(false));
        refreshList();
        send("fclear");
    }

    private void sendXp(int op, int levels) {
        JsonObject m = new JsonObject();
        m.addProperty("op", op);
        m.addProperty("n", levels);
        send("xp", m);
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
        return Texts.trim(font, t, width);
    }

    /** "Cobblestone", "Mod: create", "Tag: c:ores" (shared words, #120). */
    private Component describe(String e) {
        return FilterEditor.describe(e, MagnetLogic.SYNTAX);
    }

    /** #210: the stats card, a soft card in the flat look (both themes). */
    private static final class Card extends GuiElement<Card> implements BackgroundRender {
        Card(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            FlatButton.rounded(r, xMin(), yMin(), xSize(), ySize(), FlatButton.cardFill(), FlatButton.divider());
        }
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
            if (onX(mx)) return withHints(List.of(describe(e).copy().withStyle(ChatFormatting.AQUA)), KeyHints.of().click(FilterEditor.HINT_REMOVE));
            List<Component> tip = new ArrayList<>(FilterEditor.entryTip(e, MagnetLogic.SYNTAX, tk.translate(i("fmode") == MagnetLogic.FILTER_DENY ? "filter.row.deny"
                    : i("fmode") == MagnetLogic.FILTER_ALLOW ? "filter.row.allow" : "filter.row.off"), null));
            tip.add(tk.translate("filter.remove").withStyle(ChatFormatting.DARK_GRAY));
            return tip;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (entry() == null || !isMouseOver() || button != 0 || !onX(mouseX)) return false;
            removeEntry(idx);
            UiSounds.Client.click();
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
            if (hover) render.rect(x, y, xSize(), ySize(), ListColours.hover());
            int colour = ListColours.on(FilterEditor.colour(e, MagnetLogic.SYNTAX, ListColours.text()));
            render.drawString(fit(font, describe(e).getString(), (int) (right - x - 16)), x + 3, y + 2,
                    i("fmode") == MagnetLogic.FILTER_OFF ? ListColours.dim() : colour, false);
            // #210: the flat cross, grey until pointed at (a red × on every row read as errors)
            boolean xHover = hover && onX(mouseX);
            FlatButton.cross(render, right - 10, y + 2, 7, xHover ? ListColours.on(0xFFFF5050) : ListColours.dim());
        }
    }
}

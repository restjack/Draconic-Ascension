package dev.restjack.draconicascension.fieldcrystal.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.gadget.client.GadgetView;
import dev.restjack.draconicascension.ScreenPlaceholders;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.ControlPanel;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.BoxArea;
import dev.restjack.draconicascension.ui.BoxPicker;
import dev.restjack.draconicascension.ui.FilterEditor;
import dev.restjack.draconicascension.ui.FilterList;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.ui.SegmentStrip;
import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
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
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.fieldcrystal.FieldCrystalTile;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Field Crystal settings, built with Brandon's Core's modular GUI so it matches Draconic's own machine screens (layout
 * modelled on the Fusion Conductor): theme background, theme + info buttons top right, DE energy bar, 16 px icon
 * toggles (green = on, dimmed with a red corner = off), a status box, and a framed scroll list of machines.
 * No menu: state comes from FieldNet as JSON. Every control changes the local copy at once and flashes a 2 s line in
 * the status box saying what changed; the server's reply then replaces the local copy.
 * 312 x 236, so it fits the smallest scaled screen (320 x 240) at any GUI scale. Flat look (#211, STYLE-GUIDE 1b): flat side
 * column and windows, a word strip for the list mode, a soft status box, a flat list with 19 px rows and tick boxes. Icons are our own sprites
 * (tools/make_field_icons.py -> textures/gui/field_crystal/), drawn from our BC GUI atlas (FieldCrystalClient.TEX).
 */
final class FieldCrystalScreen extends DaScreen {
    private final View view;
    private int poll;

    FieldCrystalScreen(BlockPos pos) {
        this(new View(pos));
    }

    private FieldCrystalScreen(View view) {
        super(view);
        this.view = view;
        getModularGui().setGuiTitle(view.title());
    }

    @Override
    public void tick() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !(mc.level.getBlockEntity(view.pos) instanceof FieldCrystalTile)
                || mc.player.distanceToSqr(view.pos.getCenter()) > 15 * 15) {
            onClose();
            return;
        }
        super.tick();
        if (++poll >= 10) {
            poll = 0;
            view.send("get");
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE && view.escape()) return true;
        return super.keyPressed(event);
    }

    void receive(JsonObject msg) {
        view.receive(msg);
    }

    // ====================================================================================================== the GUI

    private static final class View implements GuiProvider {
        /** #487: the Control panel; the status line asks it first, so the status, the panel and the tab agree. */
        private ControlPanel control;
        private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.field_crystal");
        /** The lang prefix of {@link #TOOLKIT}, with the dot. */
        private static final String P = "screen.draconicascension.field_crystal.";
        private static final String K = "screen.draconicascension.field_crystal.";
        /** #86: 298 wide (was 312) so the side tab still fits 320. */
        private static final int W = 298, H = 236, ROW = 19;
        /** #211: the list frame's top; it holds a whole number of rows (#206-style: no half row at the bottom). */
        private static final int LIST_TOP = 114, LIST_ROWS = 6;
        /**
         * Row columns (row is W - 23 = 289 wide). From the left: tick box 0..12, locate eye 13..23, name from NAME_X.
         * From the right edge (left edge of each column): storage STO_X (STO_W wide), max box MAX_X (MAX_W wide),
         * last second LAST_X (right-aligned, 3 px pad). 4 px gaps between columns.
         */
        private static final int NAME_X = 25, STO_X = 155, STO_W = 70, MAX_X = 81, MAX_W = 42, LAST_X = 39, LAST_W = 32;
        private static final String[] MODE_KEYS = {"all", "allow", "deny"};
        private static final String[] SORT_KEYS = {"near", "empty"};
        /** Row accents (dark-theme values; text on the list goes through {@code ListColours.on}, #177). */
        private static final int MARK = 0xFFFFD77A, VALUE = 0xFF7FE8DE, FULL = 0xFF55E055, LOCATE_ON = 0xFF6A2FA8;
        /** 0 = nearest first (the server's order), 1 = emptiest first. Remembered for the session, not saved. */
        private static int sort;

        private final BlockPos pos;
        private JsonObject s;
        private boolean loaded;
        private final Map<Long, JsonObject> rows = new HashMap<>();
        private GuiList<Long> list;
        private GuiTextField defField, editField;
        private String defText = "";
        private boolean defFocused;
        private long rowEdit = Long.MIN_VALUE;
        private Component flash;
        private long flashUntil, flashAt;

        View(BlockPos pos) {
            this.pos = pos;
            var level = Minecraft.getInstance().level;
            s = placeholder(level != null && level.getBlockEntity(pos) instanceof FieldCrystalTile t ? t.getTier() : 0);
        }

        Component title() {
            var level = Minecraft.getInstance().level;
            return level == null ? Component.translatable("screen.draconicascension.field_crystal") : level.getBlockState(pos).getBlock().getName();
        }

        /** Shown until the first reply so every supplier has something to read; controls stay inert until then. */
        private static JsonObject placeholder(int tier) {
            return ScreenPlaceholders.fieldCrystal(tier);
        }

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

            // #86 / #100: title only in the header; Redstone, Settings and Info in the side column
            SidePanel settings = SidePanel.create("settings"), info = SidePanel.create("info");
            SidePanel.pair(settings, info);
            settings.flat(true);
            info.flat(true);
            SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
            // #482: the shared Control tab (left click: the Control panel; right click: next mode)
            control = side.control(ControlPanel.create(RedstoneControl.STANDARD, this::red, this::cycleRedstone,
                    () -> ControlPanel.signalAt(pos)));
            // #211 audit: Locate in the side column (the crystal and every machine it powers), not in the mode row
            side.toggle(() -> FieldCrystalClient.TEX.get(LocateButton.ICON), () -> LocateButton.isOn(pos),
                    () -> LocateButton.tooltip(LocateButton.isOn(pos), TOOLKIT.translate("locate.machines", poweredRows().size()).withStyle(ChatFormatting.LIGHT_PURPLE)),
                    this::locateAll);
            side.settings(settings::isOpen, settings::toggle);
            side.info(info::isOpen, info::toggle);

            // Energy bar down the left of the controls (DE's animated bar + its standard OP tooltip)
            var bar = TOOLKIT.createEnergyBar(root, null);
            bar.bar().setEnergy(() -> s.get("e").getAsLong()).setCapacity(() -> Math.max(1L, s.get("m").getAsLong()));
            place(bar.container(), root, 5, 16, 14, 84);

            // Area: the shared box rows (#109): axis header, Rad row, Off row; the outline shows only with "Show area" on (#166)
            BoxArea.build(TOOLKIT, root, 24, 16, new AreaHost(), null, true); // #230: flat like the Grinder, Magnet and Charger

            // Tier limits
            GuiElement<?> tierBox = FlatButton.box(root) // #211: the flat box
                    .setTooltip(() -> List.of(TOOLKIT.translate("tier"), TOOLKIT.translate("tier.info").withStyle(ChatFormatting.GRAY)));
            place(tierBox, root, W - 73, 16, 68, 36);
            List<Supplier<Component>> lines = List.of(
                    () -> Component.literal(NumberFormat.opt(FieldLogic.perMachineMax(tier()))),
                    () -> TOOLKIT.translate("at_once", FieldLogic.machineMax(tier())),
                    () -> TOOLKIT.translate("links", s.get("links").getAsInt(), FieldLogic.links(tier())));
            for (int i = 0; i < lines.size(); i++) {
                place(new GuiText(tierBox, lines.get(i)).setTextColour(ListColours::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                        tierBox, 4, 3 + i * 11, 61, 9);
            }

            // Mode row (#211): the list mode as one word strip (All | Allow | Deny), then the sort as a worded button
            // (#86: area and arcs moved to Settings, redstone and Locate to the side column)
            List<Supplier<Component>> modeWords = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                int mode = i;
                modeWords.add(() -> TOOLKIT.translate("mode." + mode));
            }
            int stripW = SegmentStrip.width(dev.restjack.draconicascension.ui.UiFont.current(), modeWords) + 6;
            place(new SegmentStrip(root, modeWords, () -> s.get("mode").getAsInt(), this::setMode, this::modeTip), root, 24, 57, stripW, 14);
            int sortW = Math.max(dev.restjack.draconicascension.ui.UiFont.current().width(TOOLKIT.translate("sort.near.short")),
                    dev.restjack.draconicascension.ui.UiFont.current().width(TOOLKIT.translate("sort.empty.short"))) + 20;
            GuiButton sortB = FlatButton.create(root, () -> TOOLKIT.translate(sort == 0 ? "sort.near.short" : "sort.empty.short"), FlatButton.ARROW_DOWN)
                    .setTooltip(this::sortTip).onPress(this::cycleSort, GuiButton.LEFT_CLICK).onPress(this::cycleSort, GuiButton.RIGHT_CLICK);
            place(sortB, root, 24 + stripW + 6, 57, sortW, 14);

            // Max per machine (the default every machine without its own max gets)
            Supplier<List<Component>> defTip = () -> List.of(TOOLKIT.translate("default_max"),
                    TOOLKIT.translate("default_max.info", NumberFormat.shortNum(FieldLogic.perMachineMax(tier()))).withStyle(ChatFormatting.GRAY));
            place(new GuiText(root, TOOLKIT.translate("default_max.tiny")).setTextColour(Palette.BG::text).setShadow(false)
                    .setAlignment(Align.RIGHT).setTrim(true).setTooltip(defTip), root, 182, 60, 31, 9);
            var def = FlatButton.field(TOOLKIT, root, null); // #211: the flat text field
            place(def.container(), root, 216, 57, 46, 14);
            def.container().setTooltip(defTip);
            defField = def.field().setMaxLength(7).setFilter(v -> v.matches("\\d*")).setOnEditComplete(this::applyDefault);
            defField.setTextState(TextState.create(() -> defText, v -> defText = v));
            defField.setEnterPressed(() -> defField.setFocus(false));
            place(new GuiText(root, TOOLKIT.translate("unit")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT),
                    root, 265, 60, 24, 9);

            // Status box (#211: the soft panel, tinted by the state): the state (or a click's message), then the counts
            StatusLines status = new StatusLines(root);
            place(status, root, 24, 76, W - 29, 24);

            // Machine list: column header, dark frame (like the Conductor's live view), scroll bar right of it
            GuiElement<?> frame = FlatButton.box(root); // #211: the flat list box, a whole number of rows tall
            place(frame, root, 5, LIST_TOP, W - 21, LIST_ROWS * ROW + 2);
            int rowLeft = 6, rowRight = W - 17; // frame edges minus its border
            // the column heads; the sorted column has a small arrow (#211 audit)
            place(new GuiText(root, this::head).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                    .setTooltip(this::headTip), root, rowLeft + NAME_X, 104, rowRight - STO_X - 4 - (rowLeft + NAME_X), 9);
            place(new GuiText(root, () -> sort == 1 ? TOOLKIT.translate("head.stored").append(" ▲") : TOOLKIT.translate("head.stored")).setTextColour(Palette.BG::text).setShadow(false)
                    .setAlignment(Align.LEFT).setTooltip(() -> List.of(TOOLKIT.translate("tip.storage"))), root, rowRight - STO_X, 104, STO_W, 9);
            place(new GuiText(root, TOOLKIT.translate("head.max")).setTextColour(Palette.BG::text).setShadow(false)
                    .setAlignment(Align.LEFT).setTooltip(() -> List.of(TOOLKIT.translate("tip.cap"))), root, rowRight - MAX_X, 104, MAX_W, 9);
            place(new GuiText(root, TOOLKIT.translate("head.last")).setTextColour(Palette.BG::text).setShadow(false)
                    .setAlignment(Align.RIGHT).setTooltip(() -> List.of(TOOLKIT.translate("tip.last"))), root, rowRight - 3 - LAST_W, 104, LAST_W, 9);

            list = new GuiList<Long>(frame).setDisplayBuilder((parent, key) -> new MachineRow(parent, key)).setItemSpacing(0);
            Constraints.bind(list, frame, 1);
            new GuiText(frame, TOOLKIT.translate("empty")).setTextColour(ListColours::dim).setShadow(false)
                    .setEnabled(() -> loaded && rows.isEmpty())
                    .constrain(LEFT, match(frame.get(LEFT))).constrain(RIGHT, match(frame.get(RIGHT)))
                    .constrain(TOP, relative(frame.get(TOP), 6)).constrain(HEIGHT, literal(9));
            var scroll = FlatButton.scrollBar(root, Axis.Y); // #211: the flat bar
            scroll.container().constrain(TOP, match(frame.get(TOP))).constrain(BOTTOM, match(frame.get(BOTTOM)))
                    .constrain(LEFT, relative(frame.get(RIGHT), 1)).constrain(WIDTH, literal(6));
            scroll.slider().setSliderState(list.scrollState()).setScrollableElement(list);

            // last: the Settings and Info windows lie over everything
            control.attach(this::say); // #482: over the page, under the other windows
            GuiElement<?> sb = settings.attach(TOOLKIT, root, 150, SidePanel.TITLE + 13 + 3 * SidePanel.ROW + 4, this::say);
            SidePanel.flatHeading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
            SidePanel.flatThemeRow(sb, 0, 13, this::say);
            SidePanel.flatToggleRow(sb, 0, 13 + SidePanel.ROW, () -> flag("arcs"), () -> toggle("arcs"),
                    TOOLKIT.translate("toggle.arcs"), () -> List.of(TOOLKIT.translate("toggle.arcs"), onOff(flag("arcs")), TOOLKIT.translate("toggle.arcs.info").withStyle(ChatFormatting.GRAY)));
            SidePanel.flatToggleRow(sb, 0, 13 + 2 * SidePanel.ROW, () -> flag("area"), () -> toggle("area"),
                    TOOLKIT.translate("toggle.area"), () -> List.of(TOOLKIT.translate("toggle.area"), onOff(flag("area")), TOOLKIT.translate("toggle.area.info").withStyle(ChatFormatting.GRAY)));
            // #204: the Info window grows to its parts in both fonts (the pixel font cut the last paragraph); #272: the tier's
            // numbers in a stats card under the text
            info.stats(this::infoStats).guide("field_crystal").info(TOOLKIT, root, 240, 0, () -> infoTip().subList(1, infoTip().size()), () -> Palette.BG.text(), this::say);

            gui.onTick(this::tick);
            send("get");
        }

        /** Pin an element at (x, y) inside {@code parent} with a fixed size. */
        private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
            e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                    .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
            return e;
        }

        /** 16 px toggle like the Conductor's: green with the icon when on; dimmed icon plus a red corner when off. */
        private GuiButton toggle(GuiElement<?> parent, String icon, Runnable press, Supplier<Boolean> state, String key) {
            GuiButton button = TOOLKIT.createFlat3DButton(parent, null).onPress(press).setToggleMode(state);
            if (key != null) button.setTooltip(() -> List.of(TOOLKIT.translate("toggle." + key), onOff(state.get()),
                    TOOLKIT.translate("toggle." + key + ".info").withStyle(ChatFormatting.GRAY)));
            UiIcons.Client.toggleLook(button, state, () -> Constraints.bind(new GuiTexture(button, icon(() -> icon)), button));
            return button;
        }

        /** Plain button whose icon shows the mode, like the Conductor's: click = next, right-click = back. */
        private GuiButton cycleButton(GuiElement<?> parent, Supplier<String> icon, Runnable next, Runnable back, Supplier<List<Component>> tip) {
            GuiButton b = TOOLKIT.createFlat3DButton(parent, null).setTooltip(tip)
                    .onPress(next, GuiButton.LEFT_CLICK)
                    .onPress(back, GuiButton.RIGHT_CLICK);
            Constraints.bind(new GuiTexture(b, icon(icon)), b);
            return b;
        }

        /** One of our 16 px sprites in textures/gui/field_crystal/. */
        private static Supplier<Material> icon(Supplier<String> name) {
            return () -> FieldCrystalClient.TEX.get("field_crystal/" + name.get());
        }

        // -------------------------------------------------------------------------------------- text

        private int tier() {
            return s.get("t").getAsInt();
        }

        private int red() {
            return RedstoneControl.STANDARD.load(s.get("red").getAsInt());
        }

        private RedstoneControl.Mode redMode() {
            return RedstoneControl.STANDARD.mode(red());
        }

        private boolean flag(String key) {
            return s.has(key) && s.get(key).getAsBoolean();
        }

        private static MutableComponent onOff(boolean on) {
            return StatusBox.word(TOOLKIT.translate(on ? "toggle.on" : "toggle.off"), StatusState.on(on));
        }

        /**
         * #120: the shared filter words. The crystal picks machines by position (ticks in the list), not by a typed filter,
         * so only the switch's name, tooltip and the count come from {@link FilterEditor}.
         */
        private List<Component> modeTip(int mode) {
            List<Component> tip = new ArrayList<>(FilterEditor.modeTip(FilterList.Mode.of(mode), s.get("mode").getAsInt() == mode,
                    TOOLKIT.translate("msg.mode_" + mode)));
            if (mode != FieldLogic.MODE_ALL) tip.add(1, tickCount().withStyle(ChatFormatting.GOLD));
            return tip;
        }

        /** "Entries: 3 / 1024": machines ticked in the list (#120 count). */
        private MutableComponent tickCount() {
            return FilterEditor.count(s.get("tkn").getAsInt(), s.get("tkmax").getAsInt());
        }

        private List<Component> infoTip() {
            // #209: the accent lines through ListColours.on, so they read on the light theme's window too
            return List.of(title(),
                    Component.translatable("tooltip.draconicascension.field_crystal.what").withStyle(st -> st.withColor(ListColours.on(0xFF55FFFF) & 0xFFFFFF)),
                    Component.translatable("tooltip.draconicascension.field_crystal.how").withStyle(ChatFormatting.GRAY),
                    TOOLKIT.translate("info.list").withStyle(ChatFormatting.GRAY),
                    TOOLKIT.translate("info.max").withStyle(ChatFormatting.GRAY),
                    TOOLKIT.translate("info.locate").withStyle(ChatFormatting.GRAY),
                    TOOLKIT.translate("info.life").withStyle(ChatFormatting.GRAY));
        }

        /** #272: the Info window's numbers, a stats card: the tier's most per machine, machines, widest area and links (was one gold line). */
        private List<StatRows.Row> infoStats() {
            int t = tier();
            return List.of(StatRows.row(TOOLKIT.translate("info.row.per_machine"), TOOLKIT.translate("info.row.per_machine.value", NumberFormat.shortNum(FieldLogic.perMachineMax(t)))),
                    StatRows.row(TOOLKIT.translate("info.row.machines"), Component.literal(String.valueOf(FieldLogic.machineMax(t)))),
                    StatRows.row(TOOLKIT.translate("info.row.area"), TOOLKIT.translate("info.row.area.value", 2 * FieldLogic.radiusMax(t) + 1)),
                    StatRows.row(TOOLKIT.translate("info.row.links"), Component.literal(String.valueOf(FieldLogic.links(t)))));
        }

        private Component statusLine() {
            if (flash != null && ScreenClock.millis() < flashUntil) return flash;
            if (!loaded) return TOOLKIT.translate("loading");
            // #101: green = working, amber = waiting, red = stopped
            if (s.has("edit") && !s.get("edit").getAsBoolean()) return StatusBox.paint(TOOLKIT.translate("locked", s.get("owner").getAsString()), StatusState.STOPPED);
            MutableComponent idle = control == null ? null : control.idleLine(); // #487: the Control's state first
            if (idle != null) return idle;
            boolean signal = s.get("sig").getAsBoolean();
            // the same line Jade shows (#138)
            return StatusBox.text(FieldLogic.status(red(), signal, s.get("e").getAsLong(), s.get("links").getAsInt(),
                    s.get("found").getAsInt(), s.get("powered").getAsInt(), FieldLogic.machineMax(tier())));
        }

        /**
         * #211 (#196 audit: state first, counts second): "Entries: 3 / 1024" (the ticks, only in an Allow or Deny list).
         * The switches are on the screen and in Settings, so line 2 no longer repeats them; #563: nor the links, which the
         * tier box at the top right shows.
         */
        private Component countsLine() {
            return s.get("mode").getAsInt() != FieldLogic.MODE_ALL ? tickCount() : Component.empty();
        }

        /** The listed machines this crystal powers now (the side Locate lights them with the crystal). */
        private List<BlockPos> poweredRows() {
            List<BlockPos> out = new ArrayList<>();
            for (JsonObject row : rows.values()) {
                if (!row.get("on").getAsBoolean()) continue;
                JsonArray p = row.getAsJsonArray("p");
                out.add(new BlockPos(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt()));
            }
            return out;
        }

        /** Side Locate (#211, shared Locate #91): the crystal (30 s, waypoint in chat) and, with the same look, each machine it powers. */
        private void locateAll() {
            say(LocateButton.click(pos, pos, title()));
            boolean nowOn = LocateButton.isOn(pos);
            for (BlockPos p : poweredRows()) LocateButton.also(pos, p, nowOn);
        }

        private int hidden() {
            return s.get("found").getAsInt() - rows.size();
        }

        /** "Allow list (+40)": the list mode (the shared filter name, #120), plus how many machines did not fit the list. */
        private Component head() {
            int mode = s.get("mode").getAsInt();
            MutableComponent c = mode == FieldLogic.MODE_ALL ? TOOLKIT.translate("head.0") : FilterEditor.modeName(FilterList.Mode.of(mode));
            return hidden() > 0 ? c.append(" ").append(TOOLKIT.translate("more", hidden())) : c;
        }

        private List<Component> headTip() {
            int mode = s.get("mode").getAsInt();
            List<Component> tip = new ArrayList<>(List.of(FilterEditor.modeName(FilterList.Mode.of(mode)),
                    TOOLKIT.translate("tip.sort." + SORT_KEYS[sort]).withStyle(ChatFormatting.GRAY)));
            if (mode != FieldLogic.MODE_ALL) tip.add(1, tickCount().withStyle(ChatFormatting.GOLD));
            if (hidden() > 0) tip.add(TOOLKIT.translate("more.info", hidden(), rows.size()).withStyle(ChatFormatting.GRAY));
            return tip;
        }

        private List<Component> redTip() {
            return RedstoneButton.tooltip(redMode());
        }

        private List<Component> sortTip() {
            return withHints(List.of(TOOLKIT.translate("toggle.sort"),
                    TOOLKIT.translate("toggle.sort." + SORT_KEYS[sort]).withStyle(ChatFormatting.GOLD),
                    TOOLKIT.translate("toggle.sort.info").withStyle(ChatFormatting.GRAY)), KeyHints.of().click(KeyHints.NEXT));
        }

        /** {@code tip} followed by its key hint lines (#104). */
        private static List<Component> withHints(List<Component> tip, KeyHints hints) {
            List<Component> out = new ArrayList<>(tip);
            out.addAll(ScreenKit.hints(hints));
            return out;
        }

        // -------------------------------------------------------------------------------------- network + state

        void send(String action) {
            send(action, new JsonObject());
        }

        private void send(String action, JsonObject msg) {
            if (!action.equals("get") && loaded && s.has("edit") && !s.get("edit").getAsBoolean()) {
                say(dev.restjack.draconicascension.team.TeamAccess.blocked(s.get("owner").getAsString())); // not ours: say so (issue #14 wording) and fetch the real state back
                action = "get";
                msg = new JsonObject();
            }
            msg.addProperty("a", action);
            FieldCrystalClient.send(pos, msg);
        }

        void receive(JsonObject msg) {
            if (msg.get("x").getAsInt() != pos.getX() || msg.get("y").getAsInt() != pos.getY() || msg.get("z").getAsInt() != pos.getZ()) return;
            s = msg;
            loaded = true;
            rows.clear();
            for (JsonElement e : s.getAsJsonArray("list")) rows.put(posKey(e.getAsJsonObject()), e.getAsJsonObject());
            refreshList();
            if (defField == null || !defField.isFocused()) defText = Integer.toString(s.get("def").getAsInt());
        }

        /** Server order is nearest first; "emptiest first" re-sorts by fill (stable, so ties stay nearest first). */
        private void refreshList() {
            List<Long> keys = new ArrayList<>();
            for (JsonElement e : s.getAsJsonArray("list")) keys.add(posKey(e.getAsJsonObject()));
            if (sort == 1) keys.sort(Comparator.comparingDouble(k -> FieldLogic.fill(stored(rows.get(k)), capacity(rows.get(k)))));
            // rebuild rows only when the order changes, and never under an open edit (it would lose the typing)
            if (list != null && rowEdit == Long.MIN_VALUE && !keys.equals(list.getList())) {
                list.getList().clear();
                list.getList().addAll(keys);
                list.markDirty();
            }
        }

        private static long stored(JsonObject row) {
            return row.has("st") ? row.get("st").getAsLong() : 0;
        }

        private static long capacity(JsonObject row) {
            return row.has("sm") ? row.get("sm").getAsLong() : 0;
        }

        private void say(String key, Object... args) {
            say(TOOLKIT.translate("msg." + key, args));
        }

        private void say(Component c) {
            flash = c;
            flashAt = ScreenClock.millis();
            flashUntil = flashAt + StatusBox.FLASH_MS; // #160: the shared timer
        }

        private void tick() {
            boolean focused = defField.isFocused();
            if (focused && !defFocused) say("type_default");
            defFocused = focused;
            if (rowEdit != Long.MIN_VALUE && (editField == null || !editField.isFocused())) {
                // clicked away: cancel, but a control pressed by the same click keeps its own message
                cancelRowEdit(ScreenClock.millis() - flashAt > 150);
            }
        }

        /** Esc while typing cancels the edit instead of closing the screen. */
        boolean escape() {
            if (rowEdit != Long.MIN_VALUE) {
                cancelRowEdit(true);
                return true;
            }
            if (defField != null && defField.isFocused()) {
                defText = Integer.toString(s.get("def").getAsInt());
                defField.setFocus(false); // runs applyDefault, which then sees no change
                say("edit_cancelled");
                return true;
            }
            return false;
        }

        // -------------------------------------------------------------------------------------- actions

        private static boolean shift() {
            return Minecraft.getInstance().hasShiftDown();
        }

        /** The Field Crystal's side of the shared box rows (#109): limits per axis, one "rad" / "off" message per change. */
        private final class AreaHost implements BoxArea.Host {
            @Override
            public boolean editable() {
                return ready();
            }

            @Override
            public boolean ready() {
                if (!loaded) say(ScreenKit.loading());
                return loaded;
            }

            @Override
            public int[] radius() {
                return axes("rad");
            }

            @Override
            public int[] offset() {
                return axes("off");
            }

            private int[] axes(String key) {
                int[] v = new int[3];
                if (loaded && s.has(key)) for (int i = 0; i < 3; i++) v[i] = s.getAsJsonArray(key).get(i).getAsInt();
                return v;
            }

            @Override
            public BoxPicker.Limits limits() {
                return FieldLogic.boxLimits(loaded ? tier() : 0);
            }

            @Override
            public void store(int[] radius, int[] offset) {
                JsonArray r = new JsonArray(), o = new JsonArray();
                for (int i = 0; i < 3; i++) {
                    r.add(radius[i]);
                    o.add(offset[i]);
                }
                s.add("rad", r);
                s.add("off", o);
            }

            @Override
            public void say(Component message) {
                View.this.say(message);
            }

            @Override
            public void sendAxis(String which, int axis, int delta) {
                JsonObject m = new JsonObject();
                m.addProperty("i", axis);
                m.addProperty("d", delta);
                send(which, m);
            }
        }

        private void toggle(String key) {
            if (!loaded) { say(ScreenKit.loading()); return; }
            boolean on = !flag(key);
            s.addProperty(key, on);
            say(key + (on ? "_on" : "_off"));
            send(key);
        }

        /** Click = next (+1), right-click = back (-1), in the shared order (#98). */
        private void cycleRedstone(int steps) {
            if (!loaded) { say(ScreenKit.loading()); return; }
            int v = RedstoneControl.STANDARD.step(red(), steps);
            s.addProperty("red", v);
            say(RedstoneButton.said(redMode()));
            JsonObject m = new JsonObject();
            m.addProperty("d", steps);
            send("red", m);
        }

        private void setMode(int mode) {
            if (!loaded) { say(ScreenKit.loading()); return; }
            s.addProperty("mode", mode);
            say("mode_" + mode);
            JsonObject m = new JsonObject();
            m.addProperty("v", mode);
            send("mode", m);
        }

        private void cycleSort() {
            sort = 1 - sort;
            say("sort_" + sort);
            if (loaded) refreshList();
        }

        /** Locate this machine in the world, or stop (shared Locate, #91: 30 s, waypoint in chat). */
        private void toggleHighlight(JsonObject row) {
            JsonArray p = row.getAsJsonArray("p");
            BlockPos target = new BlockPos(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt());
            say(dev.restjack.draconicascension.ui.LocateButton.click(pos, target, Component.translatable(row.get("k").getAsString())));
        }

        private void applyDefault() {
            if (!loaded) { say(ScreenKit.loading()); return; }
            int max = FieldLogic.perMachineMax(tier());
            int v = defText.isEmpty() ? max : (int) Math.min(Integer.MAX_VALUE, Long.parseLong(defText));
            int clamped = FieldLogic.clamp(v, 0, max);
            defText = Integer.toString(clamped);
            if (clamped == s.get("def").getAsInt() && clamped == v) return;
            s.addProperty("def", clamped);
            say(clamped < v ? "default_capped" : "default_set", NumberFormat.full(clamped));
            JsonObject m = new JsonObject();
            m.addProperty("v", clamped);
            send("def", m);
        }

        private void tickRow(JsonObject row, boolean shift) {
            boolean on = !row.get("tk").getAsBoolean();
            String block = row.get("b").getAsString(), name = I18n.get(row.get("k").getAsString());
            int count = 0;
            for (JsonObject r : rows.values()) {
                if (r == row || (shift && r.get("b").getAsString().equals(block))) {
                    r.addProperty("tk", on);
                    count++;
                }
            }
            say(on ? "tick_on" : "tick_off", count > 1 ? count + " × " + name : name);
            JsonObject m = new JsonObject();
            m.addProperty("v", on);
            m.addProperty("p", posKey(row));
            if (shift) m.addProperty("same", block);
            send("tick", m);
        }

        private void startRowEdit(JsonObject row, GuiTextField field) {
            if (editField != null && editField != field) editField.setFocus(false);
            rowEdit = posKey(row);
            editField = field;
            int c = row.get("c").getAsInt();
            field.setValue(c >= 0 ? Integer.toString(c) : "");
            field.setFocus(true);
            say("type_machine", I18n.get(row.get("k").getAsString()));
        }

        private void cancelRowEdit(boolean tell) {
            rowEdit = Long.MIN_VALUE;
            if (editField != null) editField.setFocus(false);
            editField = null;
            if (tell) say("edit_cancelled");
        }

        private void applyRowEdit() {
            JsonObject row = rows.get(rowEdit);
            String text = editField == null ? "" : editField.getValue();
            cancelRowEdit(false);
            if (row == null) return;
            int max = FieldLogic.perMachineMax(tier());
            int v = text.isEmpty() ? -1 : FieldLogic.clamp((int) Math.min(Integer.MAX_VALUE, Long.parseLong(text)), 0, max);
            row.addProperty("c", v);
            String name = I18n.get(row.get("k").getAsString());
            if (v < 0) say("cap_default", name);
            else say("cap_set", name, NumberFormat.full(v));
            JsonObject m = new JsonObject();
            m.addProperty("p", posKey(row));
            m.addProperty("v", v);
            send("cap", m);
        }

        private static long posKey(JsonObject row) {
            JsonArray p = row.getAsJsonArray("p");
            return BlockPos.asLong(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt());
        }

        private static String at(JsonObject row) {
            JsonArray p = row.getAsJsonArray("p");
            return p.get(0).getAsInt() + ", " + p.get(1).getAsInt() + ", " + p.get(2).getAsInt();
        }

        private static String fit(Font font, String text, int width) {
            return Texts.trim(font, text, width);
        }

        /** Word-wrapped to at most two lines; past that the second line ends in "..." (only very long machine names get there). */
        private static List<FormattedCharSequence> twoLines(Font font, Component c, int width) {
            List<FormattedCharSequence> l = font.split(c, width);
            if (l.size() <= 2) return l;
            String t = c.getString();
            String first = font.getSplitter().splitLines(t, width, Style.EMPTY).get(0).getString();
            String rest = t.substring(Math.min(t.length(), first.length())).strip();
            return List.of(l.get(0), Component.literal(fit(font, rest, width)).withStyle(c.getStyle()).getVisualOrderText());
        }

        /**
         * Status box (#211: the soft panel tinted by the state's colour): status line + counts line; a flash too long for
         * one line takes both lines for its 2 s instead of being cut. #209: a coloured line (Locate's green) goes through
         * {@code ListColours.on}, so it reads on the light theme's box.
         */
        private final class StatusLines extends GuiElement<StatusLines> implements BackgroundRender {
            StatusLines(@NotNull GuiParent<?> parent) {
                super(parent);
                setTooltip(() -> {
                    List<Component> tip = new ArrayList<>(List.of(Component.translatable("screen.draconicascension.gadget.status"), statusLine()));
                    if (!countsLine().getString().isEmpty()) tip.add(countsLine());
                    tip.add(Component.translatable("screen.draconicascension.gadget.status.info").withStyle(ChatFormatting.GRAY));
                    return tip;
                });
            }

            @Override
            public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
                Component top = statusLine();
                var col = top.getStyle().getColor();
                StatusBox.soft(render, xMin(), yMin(), xSize(), ySize(), col == null ? -1 : col.getValue());
                top = StatusBox.softText(top, col == null ? -1 : col.getValue()); // #283: reads on the tinted fill (both themes)
                Font font = render.font();
                int w = StatusBox.softTextW(xSize());
                List<FormattedCharSequence> lines = new ArrayList<>(twoLines(font, top, w));
                Component counts = countsLine();
                if (lines.size() < 2 && !counts.getString().isEmpty()) lines.add(twoLines(font, counts, w).get(0));
                for (int i = 0; i < lines.size(); i++) render.drawString(lines.get(i), xMin() + StatusBox.SOFT_TEXT_X, yMin() + 3 + i * 10, Palette.SubItem.text(), false);
            }
        }

        // -------------------------------------------------------------------------------------- list row

        /**
         * One machine: [tick][eye] name .... stored/cap + bar  [max box]  last s. Drawn by hand (cheap with 160 rows); the max box
         * shows a text field while it is being edited. Columns line up with the header above the frame.
         */
        private final class MachineRow extends GuiElement<MachineRow> implements BackgroundRender {
            private final long key;
            private final GuiTextField field;
            private double mx;

            MachineRow(@NotNull GuiParent<?> parent, long key) {
                super(parent);
                this.key = key;
                constrain(HEIGHT, literal(ROW));
                field = new GuiTextField(this).setTextColor(() -> FlatButton.text(true)).setShadow(false).setMaxLength(7)
                        .setFilter(v -> v.matches("\\d*")).setEnterPressed(View.this::applyRowEdit);
                field.setEnabled(() -> rowEdit == key);
                field.constrain(LEFT, relative(get(RIGHT), -(MAX_X - 3))).constrain(TOP, relative(get(TOP), 6))
                        .constrain(WIDTH, literal(MAX_W - 5)).constrain(HEIGHT, literal(8));
                setTooltip(this::tip);
                setTooltipDelay(5);
            }


            private JsonObject row() {
                return rows.get(key);
            }

            /** 0 tick box, 4 locate eye, 1 name, 5 storage, 2 max box, 3 last second (gaps belong to the column right of them). */
            private int zone(double x) {
                double fromLeft = x - xMin(), fromRight = xMax() - x;
                if (fromLeft < 13) return 0;
                if (fromLeft < NAME_X - 1) return 4;
                if (fromRight <= LAST_X) return 3;
                if (fromRight <= MAX_X) return 2;
                if (fromRight <= STO_X) return 5;
                return 1;
            }

            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
                JsonObject row = row();
                if (row == null || !isMouseOver() || button != 0 || !loaded) return false;
                int z = zone(mouseX);
                if (z == 0) tickRow(row, shift());
                else if (z == 4 || z == 1) toggleHighlight(row);
                else if (z == 2 && rowEdit != key) startRowEdit(row, field);
                else if (z == 3 || z == 5) say("row_hint", I18n.get(row.get("k").getAsString()));
                else return false;
                UiSounds.Client.click();
                return true;
            }

            private boolean lit() {
                JsonArray p = row().getAsJsonArray("p");
                return dev.restjack.draconicascension.ui.LocateButton.isOn(new BlockPos(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt()));
            }

            private KeyHints locateHint() {
                return dev.restjack.draconicascension.ui.LocateButton.hint(lit());
            }

            private List<Component> tip() {
                JsonObject row = row();
                if (row == null) return List.of();
                long st = stored(row), sm = capacity(row);
                return switch (zone(mx)) {
                    case 0 -> ScreenKit.hints(KeyHints.of().click(P + "tip.tick").shiftClick(P + "tip.tick.all"));
                    case 2 -> List.of(TOOLKIT.translate("head.max.full"), row.get("c").getAsInt() >= 0
                                    ? Component.literal(NumberFormat.fullOpt(row.get("c").getAsInt())).withStyle(ChatFormatting.GOLD)
                                    : TOOLKIT.translate("default_is", NumberFormat.full(s.get("def").getAsInt())).withStyle(ChatFormatting.GRAY),
                            TOOLKIT.translate("tip.cap").withStyle(ChatFormatting.GRAY));
                    case 3 -> FieldLogic.full(st, sm)
                            ? List.of(TOOLKIT.translate("tip.full").withStyle(ChatFormatting.GREEN),
                                    TOOLKIT.translate("tip.full.info").withStyle(ChatFormatting.GRAY))
                            : List.of(TOOLKIT.translate("tip.last"));
                    case 4 -> ScreenKit.hints(locateHint());
                    default -> {
                        List<Component> t = new ArrayList<>();
                        t.add(Component.translatable(row.get("k").getAsString()).withStyle(ChatFormatting.AQUA));
                        t.add(TOOLKIT.translate("tip.at", at(row)).withStyle(ChatFormatting.GRAY));
                        t.add(row.get("on").getAsBoolean() ? TOOLKIT.translate("tip.on").withStyle(ChatFormatting.GREEN)
                                : TOOLKIT.translate("tip.off").withStyle(ChatFormatting.RED));
                        t.add(sm > 0 ? TOOLKIT.translate("tip.stored", NumberFormat.full(st), NumberFormat.full(sm), (int) (100 * FieldLogic.fill(st, sm))).withStyle(ChatFormatting.GRAY)
                                : TOOLKIT.translate("tip.no_storage").withStyle(ChatFormatting.GRAY));
                        t.addAll(ScreenKit.hints(locateHint()));
                        yield t;
                    }
                };
            }

            /**
             * #211: a 19 px row in the flat look: a flat tick box, the locate eye, the name on one line (#563: cut with
             * "...", the whole name in the tooltip; it used to wrap, #207), storage with a thin bar, the max cell (its own max in gold, else the default
             * dimmed: no grey "default" box), the last second.
             */
            @Override
            public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
                mx = mouseX;
                JsonObject row = row();
                if (row == null) return;
                Font font = render.font();
                boolean on = row.get("on").getAsBoolean(), tk = row.get("tk").getAsBoolean(), hover = isMouseOver(), lit = lit();
                int c = row.get("c").getAsInt(), zone = zone(mouseX);
                long st = stored(row), sm = capacity(row);
                boolean full = FieldLogic.full(st, sm);
                double x = xMin(), y = yMin(), right = xMax(), mid = y + (ROW - 8) / 2.0;
                if (hover) render.rect(x, y, xSize(), ySize(), ListColours.hover());
                if (y > list.yMin() + 1) render.rect(x + 1, y, xSize() - 2, 1, (ListColours.edge() & 0xFFFFFF) | 0x50000000); // a faint divider

                // tick box, greyed in All mode where ticks do nothing
                FlatButton.checkBox(render, x + 2, y + (ROW - 9) / 2.0, 9, tk, hover && zone == 0, s.get("mode").getAsInt() != FieldLogic.MODE_ALL);

                // locate eye: purple while highlighting (like the Core Monitor's button), dim otherwise
                if (lit) FlatButton.rounded(render, x + 13, y + (ROW - 11) / 2.0, 11, 11, LOCATE_ON, 0);
                else if (hover && zone == 4) FlatButton.rounded(render, x + 13, y + (ROW - 11) / 2.0, 11, 11, ListColours.hover(), 0);
                render.texRect(UiIcons.Client.material(UiIcons.LOCATE_SMALL), x + 14.5, mid, 8, 8, lit ? 0xFFFFFFFF : ListColours.on(hover && zone == 4 ? 0xFFD0D0D0 : 0xFF8A8A8A));

                // name (full name + position are in the tooltip): #563: one line, cut with "..." when it is too long
                int nameW = (int) (right - STO_X - 4 - (x + NAME_X));
                int nameCol = ListColours.on(lit ? VALUE : tk ? MARK : on ? ListColours.DARK_TEXT : ListColours.DARK_DIM);
                render.drawString(fit(font, I18n.get(row.get("k").getAsString()), nameW), x + NAME_X, mid, nameCol, false);

                // machine storage: text, thin fill bar under it
                double sx = right - STO_X;
                render.drawString(fit(font, FieldLogic.storage(st, sm), STO_W), sx, mid - 2, ListColours.on(full ? FULL : ListColours.DARK_TEXT), false);
                if (sm > 0) {
                    FlatButton.rounded(render, sx, mid + 8, STO_W, 3, (ListColours.edge() & 0xFFFFFF) | 0x80000000, 0);
                    render.rect(sx + 1, mid + 9, Math.max(1, (STO_W - 2) * FieldLogic.fill(st, sm)), 1, ListColours.on(full ? FULL : VALUE));
                }

                // per-machine max: a flat field cell; its own max in gold, else the default it uses, dimmed
                double bx = right - MAX_X;
                boolean editing = rowEdit == key;
                if (editing || (hover && zone == 2) || c >= 0) FlatButton.fieldBox(render, bx, y + (ROW - 13) / 2.0, MAX_W, 13, editing, hover && zone == 2);
                if (!editing) {
                    String capText = NumberFormat.shortNum(c >= 0 ? c : s.get("def").getAsInt());
                    render.drawString(fit(font, capText, MAX_W - 6), bx + 3, mid, c >= 0 ? ListColours.on(0xFFE0A640) : ListColours.dim(), false);
                }

                // last second; a full machine says so instead of "off" / 0
                String last = full ? I18n.get(K + "full") : on ? NumberFormat.shortNum(row.get("s").getAsLong()) : I18n.get(K + "off_short");
                render.drawString(last, right - 3 - font.width(last), mid, ListColours.on(full ? FULL : on ? VALUE : ListColours.DARK_DIM), false);
            }
        }
    }
}

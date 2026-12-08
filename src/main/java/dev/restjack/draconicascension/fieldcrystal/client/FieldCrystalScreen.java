package dev.restjack.draconicascension.fieldcrystal.client;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.NumberBox;
import dev.restjack.draconicascension.ui.NumberInput;
import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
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
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import com.brandon3055.brandonscore.client.gui.modulargui.templates.ButtonRow;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.fieldcrystal.FieldCrystalTile;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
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
 * 312 x 236, so it fits the smallest scaled screen (320 x 240) at any GUI scale. Icons are our own sprites
 * (tools/make_field_icons.py -> textures/gui/field_crystal/), drawn from our BC GUI atlas (FieldCrystalClient.TEX).
 */
final class FieldCrystalScreen extends ModularGuiScreen {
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
        private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.field_crystal");
        /** The lang prefix of {@link #TOOLKIT}, with the dot. */
        private static final String P = "screen.draconicascension.field_crystal.";
        private static final String K = "screen.draconicascension.field_crystal.";
        private static final int W = 312, H = 236, ROW = 11;
        /**
         * Row columns (row is W - 23 = 289 wide). From the left: tick box 0..12, locate eye 13..23, name from NAME_X.
         * From the right edge (left edge of each column): storage STO_X (STO_W wide), max box MAX_X (MAX_W wide),
         * last second LAST_X (right-aligned, 3 px pad). 4 px gaps between columns.
         */
        private static final int NAME_X = 25, STO_X = 155, STO_W = 70, MAX_X = 81, MAX_W = 42, LAST_X = 39, LAST_W = 32;
        private static final String[] AXES = {"X", "Y", "Z"};
        private static final String[] MODE_KEYS = {"all", "allow", "deny"};
        private static final String[] SORT_KEYS = {"near", "empty"};
        private static final int LIST_BG = 0xFF1A1A1A, LIST_EDGE = 0xFF555555, LIST_TEXT = 0xFFD0D0D0, DIM = 0xFF8A8A8A,
                MARK = 0xFFFFD77A, VALUE = 0xFF7FE8DE, FULL = 0xFF55E055, BAR_BG = 0xFF333333, LOCATE_ON = 0xFF6A2FA8;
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
            JsonObject o = new JsonObject();
            o.addProperty("t", tier);
            o.addProperty("e", 0L);
            o.addProperty("m", FieldLogic.capacity(tier));
            JsonArray rad = new JsonArray(), off = new JsonArray();
            for (int i = 0; i < 3; i++) {
                rad.add(0);
                off.add(0);
            }
            o.add("rad", rad);
            o.add("off", off);
            o.addProperty("mode", 0);
            o.addProperty("def", FieldLogic.perMachineMax(tier));
            o.addProperty("red", 0);
            o.addProperty("sig", false);
            o.addProperty("area", false);
            o.addProperty("arcs", false);
            o.addProperty("links", 0);
            o.addProperty("found", 0);
            o.addProperty("powered", 0);
            o.addProperty("oxy", false);
            o.addProperty("food", false);
            o.addProperty("oxyok", true);
            o.addProperty("foodok", true);
            o.addProperty("foodp", 0);
            o.addProperty("foodmax", 0);
            o.addProperty("oxyop", 0);
            o.addProperty("foodop", 0);
            o.addProperty("aired", 0);
            o.addProperty("fed", 0);
            o.add("list", new JsonArray());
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

            ButtonRow buttons = ButtonRow.topRightInside(root, Direction.DOWN, 3, 3).setSpacing(1);
            buttons.addButton(e -> ScreenKit.themeButton(TOOLKIT, e, this::say));
            buttons.addButton(e -> TOOLKIT.createIconButton(e, 12, BCGuiTextures.getter("info_panel")).setTooltip(this::infoTip)
                    .onPress(() -> say("info")));

            // Energy bar down the left of the controls (DE's animated bar + its standard OP tooltip)
            var bar = TOOLKIT.createEnergyBar(root, null);
            bar.bar().setEnergy(() -> s.get("e").getAsLong()).setCapacity(() -> Math.max(1L, s.get("m").getAsLong()));
            place(bar.container(), root, 5, 16, 14, 84);

            // Area grid: axis header, Rad row, Off row
            for (int i = 0; i < 3; i++) {
                place(new GuiText(root, Component.literal(AXES[i])).setTextColour(Palette.BG::text).setShadow(false), root, 46 + i * 56, 16, 52, 8);
            }
            areaRow(root, "rad", 26);
            areaRow(root, "off", 40);

            // Tier limits
            GuiRectangle tierBox = TOOLKIT.shadedBorder(root).fill(Palette.Slot::fill)
                    .setTooltip(() -> List.of(TOOLKIT.translate("tier"), TOOLKIT.translate("tier.info").withStyle(ChatFormatting.GRAY)));
            place(tierBox, root, W - 86, 16, 68, 36);
            List<Supplier<Component>> lines = List.of(
                    () -> Component.literal(NumberFormat.shortNum(FieldLogic.perMachineMax(tier())) + " OP/t"),
                    () -> TOOLKIT.translate("at_once", FieldLogic.machineMax(tier())),
                    () -> TOOLKIT.translate("links", s.get("links").getAsInt(), FieldLogic.links(tier())));
            for (int i = 0; i < lines.size(); i++) {
                place(new GuiText(tierBox, lines.get(i)).setTextColour(Palette.Slot::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                        tierBox, 3, 3 + i * 11, 62, 9);
            }

            // Toggle row: area, arcs, redstone, oxygen, food (1.4.0) | All, Allow, Deny | sort
            place(toggle(root, "area", () -> toggle("area"), () -> flag("area"), "area"), root, 24, 56, 16, 16);
            place(toggle(root, "arcs", () -> toggle("arcs"), () -> flag("arcs"), "arcs"), root, 42, 56, 16, 16);
            place(RedstoneButton.create(TOOLKIT, root, this::redMode, () -> cycleRedstone(1), () -> cycleRedstone(-1), this::redTip), root, 60, 56, 16, 16);
            place(toggle(root, "oxygen", () -> lifeToggle("oxy"), () -> flag("oxy"), null).setTooltip(() -> lifeTip("oxy")), root, 78, 56, 16, 16);
            place(toggle(root, "food", () -> lifeToggle("food"), () -> flag("food"), null).setTooltip(() -> lifeTip("food")), root, 96, 56, 16, 16);
            for (int i = 0; i < 3; i++) {
                int mode = i;
                GuiButton b = toggle(root, "mode_" + MODE_KEYS[mode], () -> setMode(mode), () -> s.get("mode").getAsInt() == mode, null);
                place(b.setTooltip(() -> modeTip(mode)), root, 118 + i * 18, 56, 16, 16);
            }
            place(cycleButton(root, () -> "sort_" + SORT_KEYS[sort], this::cycleSort, this::cycleSort, this::sortTip), root, 176, 56, 16, 16);

            // Max per machine (the default every machine without its own max gets)
            Supplier<List<Component>> defTip = () -> List.of(TOOLKIT.translate("default_max"),
                    TOOLKIT.translate("default_max.info", NumberFormat.shortNum(FieldLogic.perMachineMax(tier()))).withStyle(ChatFormatting.GRAY));
            place(new GuiText(root, TOOLKIT.translate("default_max.tiny")).setTextColour(Palette.BG::text).setShadow(false)
                    .setAlignment(Align.RIGHT).setTrim(true).setTooltip(defTip), root, 196, 60, 31, 9);
            var def = TOOLKIT.createTextField(root);
            place(def.container(), root, 230, 58, 46, 12);
            def.container().setTooltip(defTip);
            defField = def.field().setMaxLength(7).setFilter(v -> v.matches("\\d*")).setOnEditComplete(this::applyDefault);
            defField.setTextState(TextState.create(() -> defText, v -> defText = v));
            defField.setEnterPressed(() -> defField.setFocus(false));
            place(new GuiText(root, TOOLKIT.translate("unit")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT),
                    root, 279, 60, 24, 9);

            // Status box (the Conductor's): flash or summary, then the settings words
            GuiRectangle status = new GuiRectangle(root)
                    .shadedRect(Palette.SubItem::accentLight, Palette.SubItem::accentDark, Palette.SubItem::fill);
            place(status, root, 24, 76, W - 29, 24);
            place(new StatusLines(status), status, 3, 3, W - 35, 19);

            // Machine list: column header, dark frame (like the Conductor's live view), scroll bar right of it
            GuiRectangle frame = new GuiRectangle(root).rectangle(LIST_BG, LIST_EDGE);
            frame.constrain(LEFT, relative(root.get(LEFT), 5)).constrain(RIGHT, relative(root.get(RIGHT), -16))
                    .constrain(TOP, relative(root.get(TOP), 113)).constrain(BOTTOM, relative(root.get(BOTTOM), -5));
            int rowLeft = 6, rowRight = W - 17; // frame edges minus its border
            place(new GuiText(root, this::head).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                    .setTooltip(this::headTip), root, rowLeft + NAME_X, 103, rowRight - STO_X - 4 - (rowLeft + NAME_X), 9);
            place(new GuiText(root, TOOLKIT.translate("head.stored")).setTextColour(Palette.BG::text).setShadow(false)
                    .setAlignment(Align.LEFT).setTooltip(() -> List.of(TOOLKIT.translate("tip.storage"))), root, rowRight - STO_X, 103, STO_W, 9);
            place(new GuiText(root, TOOLKIT.translate("head.max")).setTextColour(Palette.BG::text).setShadow(false)
                    .setAlignment(Align.LEFT).setTooltip(() -> List.of(TOOLKIT.translate("tip.cap"))), root, rowRight - MAX_X, 103, MAX_W, 9);
            place(new GuiText(root, TOOLKIT.translate("head.last")).setTextColour(Palette.BG::text).setShadow(false)
                    .setAlignment(Align.RIGHT).setTooltip(() -> List.of(TOOLKIT.translate("tip.last"))), root, rowRight - 3 - LAST_W, 103, LAST_W, 9);

            list = new GuiList<Long>(frame).setDisplayBuilder((parent, key) -> new MachineRow(parent, key)).setItemSpacing(0);
            Constraints.bind(list, frame, 1);
            new GuiText(frame, TOOLKIT.translate("empty")).setTextColour(DIM).setShadow(false)
                    .setEnabled(() -> loaded && rows.isEmpty())
                    .constrain(LEFT, match(frame.get(LEFT))).constrain(RIGHT, match(frame.get(RIGHT)))
                    .constrain(TOP, relative(frame.get(TOP), 6)).constrain(HEIGHT, literal(9));
            var scroll = TOOLKIT.vanillaScrollBar(root, Axis.Y);
            scroll.container().constrain(TOP, match(frame.get(TOP))).constrain(BOTTOM, match(frame.get(BOTTOM)))
                    .constrain(LEFT, relative(frame.get(RIGHT), 1)).constrain(WIDTH, literal(10));
            scroll.slider().setSliderState(list.scrollState()).setScrollableElement(list);

            gui.onTick(this::tick);
            send("get");
        }

        /** Pin an element at (x, y) inside {@code parent} with a fixed size. */
        private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
            e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                    .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
            return e;
        }

        /** One row of the area grid: label, then "-" [value] "+" per axis; steps and typed values from NumberInput (#88). */
        private void areaRow(GuiElement<?> root, String which, int y) {
            place(new GuiText(root, TOOLKIT.translate(which)).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT),
                    root, 24, y + 2, 20, 9);
            Supplier<List<Component>> tip = () -> withHints(List.of(TOOLKIT.translate("tip.area_" + which)), areaSpec(which).hints(0));
            Supplier<List<Component>> boxTip = () -> withHints(List.of(TOOLKIT.translate("tip.area_" + which)), NumberInput.typeHints());
            for (int i = 0; i < 3; i++) {
                int axis = i, x = 46 + i * 56;
                place(TOOLKIT.createFlat3DButton(root, () -> Component.literal("-")).setTooltip(tip)
                        .onPress(() -> areaStep(which, axis, -1)), root, x, y, 12, 12);
                var box = NumberBox.create(TOOLKIT, root, () -> areaSpec(which), () -> areaValue(which, axis), Long::toString,
                        t -> areaTyped(which, axis, t));
                place(box.container(), root, x + 13, y, 26, 12);
                box.container().setTooltip(boxTip);
                place(TOOLKIT.createFlat3DButton(root, () -> Component.literal("+")).setTooltip(tip)
                        .onPress(() -> areaStep(which, axis, 1)), root, x + 40, y, 12, 12);
            }
        }

        /** 16 px toggle like the Conductor's: green with the icon when on; dimmed icon plus a red corner when off. */
        private GuiButton toggle(GuiElement<?> parent, String icon, Runnable press, Supplier<Boolean> state, String key) {
            GuiButton button = TOOLKIT.createFlat3DButton(parent, null).onPress(press).setToggleMode(state);
            if (key != null) button.setTooltip(() -> List.of(TOOLKIT.translate("toggle." + key), onOff(state.get()),
                    TOOLKIT.translate("toggle." + key + ".info").withStyle(ChatFormatting.GRAY)));
            new GuiRectangle(button).fill(0xB040C040).setEnabled(state)
                    .constrain(LEFT, relative(button.get(LEFT), 1)).constrain(TOP, relative(button.get(TOP), 1))
                    .constrain(RIGHT, relative(button.get(RIGHT), -1)).constrain(BOTTOM, relative(button.get(BOTTOM), -1));
            Constraints.bind(new GuiTexture(button, icon(() -> icon)), button);
            new GuiRectangle(button).fill(0x90202020).setEnabled(() -> !state.get())
                    .constrain(LEFT, relative(button.get(LEFT), 1)).constrain(TOP, relative(button.get(TOP), 1))
                    .constrain(RIGHT, relative(button.get(RIGHT), -1)).constrain(BOTTOM, relative(button.get(BOTTOM), -1));
            new GuiRectangle(button).fill(0xFFD03030).setEnabled(() -> !state.get())
                    .constrain(RIGHT, relative(button.get(RIGHT), -1)).constrain(BOTTOM, relative(button.get(BOTTOM), -1))
                    .constrain(WIDTH, literal(4)).constrain(HEIGHT, literal(4));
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
            return s.get(key).getAsBoolean();
        }

        /** Green / red that stays readable on both themes' status box. */
        private static ChatFormatting good(boolean on) {
            return on ? (BCConfig.darkMode ? ChatFormatting.GREEN : ChatFormatting.DARK_GREEN)
                    : (BCConfig.darkMode ? ChatFormatting.RED : ChatFormatting.DARK_RED);
        }

        private static MutableComponent onOff(boolean on) {
            return TOOLKIT.translate(on ? "toggle.on" : "toggle.off").withStyle(good(on));
        }

        private List<Component> modeTip(int mode) {
            boolean on = s.get("mode").getAsInt() == mode;
            return List.of(TOOLKIT.translate("mode." + MODE_KEYS[mode]),
                    TOOLKIT.translate(on ? "toggle.selected" : "toggle.select").withStyle(good(on)),
                    TOOLKIT.translate("msg.mode_" + mode).withStyle(ChatFormatting.GRAY));
        }

        private List<Component> infoTip() {
            int t = tier();
            return List.of(title(),
                    Component.translatable("tooltip.draconicascension.field_crystal.what").withStyle(ChatFormatting.GRAY),
                    Component.translatable("tooltip.draconicascension.field_crystal.stats", NumberFormat.shortNum(FieldLogic.perMachineMax(t)),
                            FieldLogic.machineMax(t), 2 * FieldLogic.radiusMax(t) + 1, FieldLogic.links(t)).withStyle(ChatFormatting.GOLD),
                    TOOLKIT.translate("info.list").withStyle(ChatFormatting.GRAY),
                    TOOLKIT.translate("info.max").withStyle(ChatFormatting.GRAY),
                    TOOLKIT.translate("info.locate").withStyle(ChatFormatting.GRAY),
                    TOOLKIT.translate("info.life").withStyle(ChatFormatting.GRAY));
        }

        private Component statusLine() {
            if (flash != null && System.currentTimeMillis() < flashUntil) return flash;
            if (!loaded) return TOOLKIT.translate("loading");
            if (s.has("edit") && !s.get("edit").getAsBoolean()) return TOOLKIT.translate("locked", s.get("owner").getAsString()).withStyle(good(false));
            boolean signal = s.get("sig").getAsBoolean();
            int found = s.get("found").getAsInt(), powered = s.get("powered").getAsInt(), limit = FieldLogic.machineMax(tier());
            if (!FieldLogic.redstoneAllows(red(), signal)) return TOOLKIT.translate("sum.redstone").withStyle(good(false));
            if (s.get("e").getAsLong() <= 0)
                return TOOLKIT.translate(s.get("links").getAsInt() == 0 ? "sum.no_link" : "sum.empty").withStyle(good(false));
            if (found == 0) return TOOLKIT.translate("sum.none");
            if (powered >= limit && found > powered) return TOOLKIT.translate("sum.limit", powered, found, limit);
            return TOOLKIT.translate("sum.powering", powered, found);
        }

        /** "Area  Arcs  RS: Ignore  List: All": Area/Arcs green when on, red when off; the two modes highlighted. */
        private Component settingsLine() {
            ChatFormatting value = BCConfig.darkMode ? ChatFormatting.AQUA : ChatFormatting.DARK_BLUE;
            return Component.empty()
                    .append(TOOLKIT.translate("summary.area").withStyle(good(flag("area")))).append("  ")
                    .append(TOOLKIT.translate("summary.arcs").withStyle(good(flag("arcs")))).append("  ")
                    .append(TOOLKIT.translate("summary.oxy").withStyle(good(flag("oxy")))).append("  ")
                    .append(TOOLKIT.translate(flag("food") && s.get("foodp").getAsInt() <= 0 ? "summary.food_empty" : "summary.food")
                            .withStyle(good(flag("food") && s.get("foodp").getAsInt() > 0))).append("  ")
                    .append(Component.translatable(RedstoneControl.LINE, RedstoneButton.word(redMode()).withStyle(value))).append("  ")
                    .append(TOOLKIT.translate("summary.list", TOOLKIT.translate("summary.list." + s.get("mode").getAsInt()).withStyle(value)));
        }

        private int hidden() {
            return s.get("found").getAsInt() - rows.size();
        }

        /** "Allow · Machine (+40)": the list mode, plus how many machines did not fit the list. */
        private Component head() {
            MutableComponent c = TOOLKIT.translate("head." + s.get("mode").getAsInt());
            return hidden() > 0 ? c.append(" ").append(TOOLKIT.translate("more", hidden())) : c;
        }

        private List<Component> headTip() {
            List<Component> tip = new ArrayList<>(List.of(TOOLKIT.translate("mode." + MODE_KEYS[s.get("mode").getAsInt()]),
                    TOOLKIT.translate("tip.sort." + SORT_KEYS[sort]).withStyle(ChatFormatting.GRAY)));
            if (hidden() > 0) tip.add(TOOLKIT.translate("more.info", hidden(), rows.size()).withStyle(ChatFormatting.GRAY));
            return tip;
        }

        /** Oxygen / Food tooltip: name, On/Off, what it does and costs, the food buffer, and a line when the server turned it off. */
        private List<Component> lifeTip(String key) {
            List<Component> tip = new ArrayList<>(List.of(TOOLKIT.translate("toggle." + key), onOff(flag(key)),
                    TOOLKIT.translate("toggle." + key + ".info", NumberFormat.shortNum(s.get(key + "op").getAsLong())).withStyle(ChatFormatting.GRAY)));
            if (key.equals("food")) {
                tip.add(TOOLKIT.translate("toggle.food.stored", s.get("foodp").getAsInt(), s.get("foodmax").getAsInt()).withStyle(ChatFormatting.GOLD));
                tip.add(TOOLKIT.translate("toggle.food.fill").withStyle(ChatFormatting.GRAY));
                if (s.get("fed").getAsInt() > 0) tip.add(TOOLKIT.translate("toggle.food.fed", s.get("fed").getAsInt()).withStyle(ChatFormatting.DARK_AQUA));
            } else if (s.get("aired").getAsInt() > 0) {
                tip.add(TOOLKIT.translate("toggle.oxy.aired", s.get("aired").getAsInt()).withStyle(ChatFormatting.DARK_AQUA));
            }
            if (!flag(key + "ok")) tip.add(TOOLKIT.translate("toggle.disabled").withStyle(ChatFormatting.RED));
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
            flashAt = System.currentTimeMillis();
            flashUntil = flashAt + 2000;
        }

        private void tick() {
            boolean focused = defField.isFocused();
            if (focused && !defFocused) say("type_default");
            defFocused = focused;
            if (rowEdit != Long.MIN_VALUE && (editField == null || !editField.isFocused())) {
                // clicked away: cancel, but a control pressed by the same click keeps its own message
                cancelRowEdit(System.currentTimeMillis() - flashAt > 150);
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

        /** The area's limits for this tier: radius 0 to max, offset -max to max. */
        private NumberInput areaSpec(String which) {
            boolean rad = which.equals("rad");
            int t = loaded ? tier() : 0;
            int lim = rad ? FieldLogic.radiusMax(t) : FieldLogic.offsetMax(t);
            return NumberInput.numbers(rad ? 0 : -lim, lim);
        }

        private long areaValue(String which, int axis) {
            return loaded ? s.getAsJsonArray(which).get(axis).getAsInt() : 0;
        }

        private void areaStep(String which, int axis, int sign) {
            if (!loaded) { say(ScreenKit.loading()); return; }
            int before = (int) areaValue(which, axis);
            areaSet(which, axis, areaSpec(which).next(before, sign, NumberBox.shift(), NumberBox.ctrl()), null);
        }

        private void areaTyped(String which, int axis, NumberInput.Typed t) {
            if (!loaded) { say(ScreenKit.loading()); return; }
            if (!t.ok()) { say(NumberBox.message(t, Long::toString)); return; }
            areaSet(which, axis, (int) t.value(), t.result() == NumberInput.Result.SNAPPED ? t : null);
        }

        /** Sets one axis (already clamped) and sends the change; {@code snapped} says a typed value was out of range. */
        private void areaSet(String which, int axis, int after, NumberInput.Typed snapped) {
            boolean rad = which.equals("rad");
            int lim = rad ? FieldLogic.radiusMax(tier()) : FieldLogic.offsetMax(tier());
            JsonArray arr = s.getAsJsonArray(which);
            int before = arr.get(axis).getAsInt();
            arr.set(axis, new JsonPrimitive(after));
            if (snapped != null) say(NumberBox.message(snapped, Long::toString));
            else if (after == before) say(rad ? "radius_limit" : "offset_limit", AXES[axis], lim);
            else if (rad) say("radius_set", AXES[axis], after, 2 * after + 1);
            else say("offset_set", AXES[axis], after);
            if (after == before) return;
            JsonObject m = new JsonObject();
            m.addProperty("i", axis);
            m.addProperty("d", after - before);
            send(which, m);
        }

        private void toggle(String key) {
            if (!loaded) { say(ScreenKit.loading()); return; }
            boolean on = !flag(key);
            s.addProperty(key, on);
            say(key + (on ? "_on" : "_off"));
            send(key);
        }

        private void lifeToggle(String key) {
            if (!loaded) { say(ScreenKit.loading()); return; }
            if (!flag(key + "ok")) {
                say("disabled_" + key);
                return;
            }
            boolean on = !flag(key);
            s.addProperty(key, on);
            if (on && key.equals("food") && s.get("foodp").getAsInt() <= 0) say("food_on_empty");
            else say(key + (on ? "_on" : "_off"));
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

        /** Show / hide where this machine is in the world (client only, 10 s). */
        private void toggleHighlight(JsonObject row) {
            JsonArray p = row.getAsJsonArray("p");
            BlockPos target = new BlockPos(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt());
            String name = I18n.get(row.get("k").getAsString());
            if (FieldHighlight.toggle(pos, target)) say("highlight_on", name, at(row).replace(" ", ""));
            else say("highlight_off", name);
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
            if (font.width(text) <= width) return text;
            return font.plainSubstrByWidth(text, Math.max(0, width - font.width("..."))) + "...";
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

        /** Status box: status line + settings line; a flash too long for one line takes both lines for its 2 s instead of being cut. */
        private final class StatusLines extends GuiElement<StatusLines> implements BackgroundRender {
            StatusLines(@NotNull GuiParent<?> parent) {
                super(parent);
            }

            @Override
            public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
                Font font = render.font();
                List<FormattedCharSequence> lines = new ArrayList<>(twoLines(font, statusLine(), (int) xSize()));
                if (lines.size() < 2) lines.add(settingsLine().getVisualOrderText());
                for (int i = 0; i < lines.size(); i++) render.drawString(lines.get(i), xMin(), yMin() + i * 10, Palette.SubItem.text(), false);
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
                field = new GuiTextField(this).setTextColor(0xFFFFFFFF).setShadow(false).setMaxLength(7)
                        .setFilter(v -> v.matches("\\d*")).setEnterPressed(View.this::applyRowEdit);
                field.setEnabled(() -> rowEdit == key);
                field.constrain(LEFT, relative(get(RIGHT), -(MAX_X - 3))).constrain(TOP, relative(get(TOP), 2))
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
                mc().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
                return true;
            }

            private boolean lit() {
                JsonArray p = row().getAsJsonArray("p");
                return FieldHighlight.isOn(new BlockPos(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt()));
            }

            private KeyHints locateHint() {
                return KeyHints.of().click(P + (lit() ? "tip.locate.off" : "tip.locate"));
            }

            private List<Component> tip() {
                JsonObject row = row();
                if (row == null) return List.of();
                long st = stored(row), sm = capacity(row);
                return switch (zone(mx)) {
                    case 0 -> ScreenKit.hints(KeyHints.of().click(P + "tip.tick").shiftClick(P + "tip.tick.all"));
                    case 2 -> List.of(TOOLKIT.translate("head.max.full"), row.get("c").getAsInt() >= 0
                                    ? Component.literal(NumberFormat.full(row.get("c").getAsInt()) + " OP/t").withStyle(ChatFormatting.GOLD)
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
                double x = xMin(), y = yMin(), right = xMax();
                if (hover) render.rect(x, y, xSize(), ySize(), 0x30FFFFFF);

                // tick box, dimmed in All mode where ticks do nothing
                render.borderRect(x + 2, y + 1, 9, 9, 1, tk ? 0xFF40C040 : 0xFF2A2A2A,
                        hover && zone == 0 ? 0xFFFFFFFF : tk ? 0xFF2E8C2E : 0xFF6A6A6A);
                if (tk) render.drawString("✓", x + 3, y + 2, 0xFFFFFFFF, false);
                if (s.get("mode").getAsInt() == FieldLogic.MODE_ALL) render.rect(x + 2, y + 1, 9, 9, 0x80000000);

                // locate eye: purple while highlighting (like the Core Monitor's button), dim otherwise
                if (lit) render.rect(x + 13, y + 1, 10, 9, LOCATE_ON);
                else if (hover && zone == 4) render.rect(x + 13, y + 1, 10, 9, 0x40FFFFFF);
                render.texRect(icon(() -> "locate_small").get(), x + 14, y + 1, 8, 8, lit || (hover && zone == 4) ? 0xFFFFFFFF : 0xFF8A8A8A);

                // name (full name + position are in the tooltip)
                int nameW = (int) (right - STO_X - 4 - (x + NAME_X));
                render.drawString(fit(font, I18n.get(row.get("k").getAsString()), nameW), x + NAME_X, y + 2,
                        lit ? VALUE : tk ? MARK : on ? LIST_TEXT : DIM, false);

                // machine storage: text, thin fill bar under it
                double sx = right - STO_X;
                render.drawString(fit(font, FieldLogic.storage(st, sm), STO_W), sx, y + 1, full ? FULL : LIST_TEXT, false);
                if (sm > 0) {
                    render.rect(sx, y + 9, STO_W, 1, BAR_BG);
                    render.rect(sx, y + 9, Math.max(1, STO_W * FieldLogic.fill(st, sm)), 1, full ? FULL : VALUE);
                }

                // per-machine max: gold edge + text = its own max, grey = uses the default
                double bx = right - MAX_X;
                render.borderRect(bx, y + 1, MAX_W, 9, 1, 0xFF222222,
                        rowEdit == key || (hover && zone == 2) ? 0xFFFFFFFF : c >= 0 ? 0xFFE0A640 : 0xFF555555);
                if (rowEdit != key) {
                    String capText = c >= 0 ? NumberFormat.shortNum(c) : I18n.get(K + "default");
                    render.drawString(fit(font, capText, MAX_W - 4), bx + 3, y + 2, c >= 0 ? MARK : DIM, false);
                }

                // last second; a full machine says so instead of "off" / 0
                String last = full ? I18n.get(K + "full") : on ? NumberFormat.shortNum(row.get("s").getAsLong()) : I18n.get(K + "off_short");
                render.drawString(last, right - 3 - font.width(last), y + 2, full ? FULL : on ? VALUE : DIM, false);
            }
        }
    }
}

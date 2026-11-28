package dev.restjack.draconicascension.ward.client;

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
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Direction;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import com.brandon3055.brandonscore.client.gui.modulargui.templates.ButtonRow;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardLogic;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Ward Crystal screen. SPEC: the Ward Crystal mockup v3 (owner, 2026-11-27, "build must match this mockup"): same pages,
 * wording, icons, coordinates and colours. Fusion Conductor style like the Field Crystal (Brandon's Core modular GUI,
 * theme + info top right, DE energy bar, 16 px icon toggles green = on / grey + red corner = off, a status line for every
 * click, tooltips everywhere). 312 x 236, fits 320 x 240. Text that is wider than its box in Minecraft's font is scaled
 * down to fit (never cut). State comes from WardNet as JSON; every control changes the local copy at once.
 */
final class WardScreen extends ModularGuiScreen {
    private final View view;
    private int poll;

    WardScreen(BlockPos pos) {
        this(new View(pos));
    }

    private WardScreen(View view) {
        super(view);
        this.view = view;
        getModularGui().setGuiTitle(view.title());
    }

    @Override
    public void tick() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !(mc.level.getBlockEntity(view.pos) instanceof WardCrystalTile)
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

    void receive(JsonObject msg) {
        view.receive(msg);
    }

    // ====================================================================================================== the GUI

    private static final class View implements GuiProvider {
        private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.ward_crystal");
        private static final int W = 312, H = 236;
        private static final int MAP_X = 24, MAP_Y = 36, MAP_S = 166, BX = 194;
        // Mockup colours
        private static final int LIST_BG = 0xFF1A1A1A, LIST_EDGE = 0xFF555555, LIST_TEXT = 0xFFD0D0D0, DIM = 0xFF8A8A8A, GREY = 0xFFA8A8A8,
                VALUE = 0xFF7FD8FF, ROSE = 0xFFFF6FB0, LOADC = 0xFFFFB020, TEAM = 0xFF3FBF5A, OTHER = 0xFF4A8CFF, HEAT = 0xFFFF3A2A, AMBER_D = 0xFFFFC040;
        private static final String[] TABS = {"map", "spawns", "rules", "stats", "power"};
        private static final String[] TAB_ICONS = {"tab_map", "tab_spawns", "tab_rules", "tab_stats", "tab_power"};
        private static final String[] TOOLS = {"ward", "load", "erase"};
        private static final String[] PRESETS = {"base", "farm", "peace"};
        private static int tab, tool;

        final BlockPos pos;
        private JsonObject s;
        private boolean loaded, mapLoaded;
        private WardLogic.Tuning tu = WardLogic.Tuning.DEFAULT;
        private final LongLinkedOpenHashSet warded = new LongLinkedOpenHashSet(), loadedSet = new LongLinkedOpenHashSet();
        // map data
        private int vr = 2;
        private byte[] colours = new byte[0], claims = new byte[0], biomes = new byte[0];
        private List<String> claimNames = List.of(""), biomePalette = List.of();
        private int ownClaim;
        private long hover = Long.MIN_VALUE, marked = Long.MIN_VALUE;
        // drag paint
        private boolean dragging, dragAdd;
        private int dragTool, dragCount;
        private long dragLast = Long.MIN_VALUE;
        private final List<Integer> dragCells = new ArrayList<>();
        // status flash
        private Component flash;
        private long flashUntil;
        // mob list
        private GuiList<String> mobList;
        private GuiTextField search;
        private String searchText = "", lastSearch = "";
        private List<String> allMobs;

        View(BlockPos pos) {
            this.pos = pos;
            var level = Minecraft.getInstance().level;
            s = placeholder(level != null && level.getBlockEntity(pos) instanceof WardCrystalTile t ? t.getTier() : 0);
        }

        Component title() {
            var level = Minecraft.getInstance().level;
            return level == null ? Component.translatable("screen.draconicascension.ward_crystal") : level.getBlockState(pos).getBlock().getName();
        }

        private static JsonObject placeholder(int tier) {
            JsonObject o = new JsonObject();
            o.addProperty("t", tier);
            for (String k : new String[]{"e", "m", "draw", "total", "srv", "links", "in"}) o.addProperty(k, 0L);
            o.addProperty("st", WardLogic.RUN);
            o.addProperty("opts", WardLogic.DEFAULT_OPTS);
            for (String k : new String[]{"list", "red", "share", "refused"}) o.addProperty(k, 0);
            o.addProperty("units", 1.0);
            o.addProperty("sig", false);
            o.addProperty("lock", false);
            o.addProperty("edit", false);
            o.addProperty("owner", "");
            o.addProperty("bx", 8);
            o.addProperty("bz", 8);
            for (String k : new String[]{"w", "ld", "mobs", "cr", "mr", "spark"}) o.add(k, new JsonArray());
            return o;
        }

        // -------------------------------------------------------------------------------------- small helpers

        private static MutableComponent tr(String key, Object... args) {
            return TOOLKIT.translate(key, args);
        }

        private static MutableComponent tr(ChatFormatting f, String key, Object... args) {
            return TOOLKIT.translate(key, args).withStyle(f);
        }

        private static String str(String key, Object... args) {
            return tr(key, args).getString();
        }

        private int tier() {
            return s.get("t").getAsInt();
        }

        private String tierName() {
            return str("tier." + tier());
        }

        private int opts() {
            return s.get("opts").getAsInt();
        }

        private boolean has(int flag) {
            return WardLogic.has(opts(), flag);
        }

        private int st() {
            return s.get("st").getAsInt();
        }

        private boolean running() {
            return WardLogic.pays(st());
        }

        private int listMode() {
            return s.get("list").getAsInt();
        }

        private int range() {
            return tu.range()[tier()];
        }

        private int budget() {
            return tu.budget()[tier()];
        }

        private int loadCap() {
            return tu.extraLoaded()[tier()];
        }

        private boolean loading() {
            return has(WardLogic.LOADING) && tu.loadingAllowed();
        }

        private long cost() {
            double units = s.get("units").getAsDouble() + (warded.size() - countIn(s.getAsJsonArray("w")));
            return WardLogic.cost(tu, warded.size(), Math.max(1, units), opts(), loading() ? loadedSet.size() : 0);
        }

        private static int countIn(JsonArray a) {
            return a.size() / 2;
        }

        private static String sn(long v) {
            return WardLogic.shortNumber(v);
        }

        private static ChatFormatting good(boolean on) {
            return on ? (BCConfig.darkMode ? ChatFormatting.GREEN : ChatFormatting.DARK_GREEN) : (BCConfig.darkMode ? ChatFormatting.RED : ChatFormatting.DARK_RED);
        }

        /** Mockup status colours per theme: good / bad / amber / dim. */
        private static int th(String which) {
            boolean d = BCConfig.darkMode;
            return switch (which) {
                case "good" -> d ? 0xFF55E055 : 0xFF0F6A14;
                case "bad" -> d ? 0xFFFF6060 : 0xFF9A1010;
                case "amber" -> d ? 0xFFFFC040 : 0xFF7A4A00;
                default -> d ? 0xFF8A8A8A : 0xFF505050;
            };
        }

        private static MutableComponent onOff(boolean on) {
            return tr(on ? "on" : "off").withStyle(good(on));
        }

        private void say(Component c) {
            flash = c;
            flashUntil = System.currentTimeMillis() + 5000; // mockup: 5 s
        }

        private void say(String kind, String key, Object... args) {
            int col = th(kind);
            say(tr(key, args).withColor(col & 0xFFFFFF));
        }

        private boolean editable() {
            if (!loaded) return false;
            if (s.get("edit").getAsBoolean()) return true;
            say("bad", "msg.no_edit", str("share." + s.get("share").getAsInt()));
            return false;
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
            buttons.addButton(TOOLKIT::createThemeButton);
            buttons.addButton(e -> TOOLKIT.createIconButton(e, 12, BCGuiTextures.getter("info_panel")).setTooltip(this::infoTip)
                    .onPress(() -> say("good", "msg.info")));

            var bar = TOOLKIT.createEnergyBar(root, null);
            bar.bar().setEnergy(() -> s.get("e").getAsLong()).setCapacity(() -> Math.max(1L, s.get("m").getAsLong()));
            place(bar.container(), root, 5, 16, 14, 216);
            bar.container().setTooltip(this::barTip);
            bar.bar().setTooltip(this::barTip);

            // top row: pages | presets | redstone, sharing, owner lock | draw
            for (int i = 0; i < TABS.length; i++) {
                int t = i;
                toggle(root, 24 + i * 18, 16, () -> TAB_ICONS[t], () -> tab == t, () -> {
                    tab = t;
                    say("good", "msg.page", str("tab." + TABS[t]));
                }, () -> List.of(tr("tab." + TABS[t] + ".tip"), tr(ChatFormatting.GRAY, "tab." + TABS[t] + ".info")));
            }
            for (int i = 0; i < 3; i++) {
                int p = i;
                toggle(root, 122 + i * 18, 16, () -> "pre_" + PRESETS[p], () -> WardLogic.presetIs(opts(), listMode(), p), () -> preset(p),
                        () -> List.of(tr("preset", str("preset." + PRESETS[p])), tr(ChatFormatting.GRAY, "preset." + PRESETS[p] + ".info"),
                                tr(ChatFormatting.GRAY, "preset.click")));
            }
            cycle(root, 182, 16, () -> "red_" + s.get("red").getAsInt(), () -> cycleRed(1), () -> cycleRed(-1), this::redTip);
            cycle(root, 200, 16, () -> "share_" + s.get("share").getAsInt(), () -> cycleShare(1), () -> cycleShare(-1), this::shareTip);
            toggle(root, 218, 16, () -> "lock", () -> s.get("lock").getAsBoolean(), this::toggleLock,
                    () -> List.of(tr("lock"), onOff(s.get("lock").getAsBoolean()), tr(ChatFormatting.GRAY, "lock.info1"), tr(ChatFormatting.GRAY, "lock.info2")));
            label(root, 238, 20, 55, () -> Component.literal("−" + sn(cost()) + " OP/t"), () -> running() ? Palette.BG.text() : th("dim"), 2)
                    .setTooltip(() -> List.of(tr("draw"), tr(ChatFormatting.GRAY, "draw.info", sn(cost()), sn(cost() * 20)), tr(ChatFormatting.GRAY, "draw.more")));

            buildMap(root);
            buildSpawns(root);
            buildRules(root);
            buildStats(root);
            buildPower(root);

            GuiRectangle status = new GuiRectangle(root).shadedRect(Palette.SubItem::accentLight, Palette.SubItem::accentDark, Palette.SubItem::fill);
            place(status, root, 24, 208, 283, 24);
            status.setTooltip(() -> List.of(tr("status"), tr(ChatFormatting.GRAY, "status.info1"), tr(ChatFormatting.GRAY, "status.info2")));
            label(status, 3, 3, 277, this::statusLine, () -> Palette.SubItem.text(), 0);
            label(status, 3, 13, 277, this::settingsLine, () -> Palette.SubItem.text(), 0);

            gui.onTick(this::tick);
            send("map");
        }

        private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
            e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                    .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
            return e;
        }

        private static Supplier<Material> icon(Supplier<String> name) {
            return () -> FieldCrystalClient.TEX.get("ward_crystal/" + name.get());
        }

        private static void click() {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
        }

        /** 16 px toggle like the Conductor's: green with the icon when on; dimmed icon plus a red corner when off. */
        private GuiButton toggle(GuiElement<?> parent, double x, double y, Supplier<String> icon, Supplier<Boolean> state, Runnable press, Supplier<List<Component>> tip) {
            GuiButton button = TOOLKIT.createFlat3DButton(parent, null).onPress(press).setToggleMode(state);
            button.setTooltip(tip);
            place(button, parent, x, y, 16, 16);
            inset(new GuiRectangle(button).fill(0xB040C040).setEnabled(state), button);
            Constraints.bind(new GuiTexture(button, icon(icon)), button);
            inset(new GuiRectangle(button).fill(0x90202020).setEnabled(() -> !state.get()), button);
            new GuiRectangle(button).fill(0xFFD03030).setEnabled(() -> !state.get())
                    .constrain(RIGHT, relative(button.get(RIGHT), -1)).constrain(BOTTOM, relative(button.get(BOTTOM), -1))
                    .constrain(WIDTH, literal(4)).constrain(HEIGHT, literal(4));
            return button;
        }

        private static void inset(GuiRectangle r, GuiButton b) {
            r.constrain(LEFT, relative(b.get(LEFT), 1)).constrain(TOP, relative(b.get(TOP), 1))
                    .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1));
        }

        /** Plain button whose icon shows the mode: click = next, right-click = back. */
        private GuiButton cycle(GuiElement<?> parent, double x, double y, Supplier<String> icon, Runnable next, Runnable back, Supplier<List<Component>> tip) {
            GuiButton b = TOOLKIT.createFlat3DButton(parent, null).setTooltip(tip).onPress(next, GuiButton.LEFT_CLICK).onPress(back, GuiButton.RIGHT_CLICK);
            place(b, parent, x, y, 16, 16);
            Constraints.bind(new GuiTexture(b, icon(icon)), b);
            return b;
        }

        /** Plain action button (fill, clear). */
        private GuiButton action(GuiElement<?> parent, double x, double y, String icon, Runnable press, Supplier<List<Component>> tip) {
            GuiButton b = TOOLKIT.createFlat3DButton(parent, null).setTooltip(tip).onPress(press, GuiButton.LEFT_CLICK).onPress(press, GuiButton.RIGHT_CLICK);
            place(b, parent, x, y, 16, 16);
            Constraints.bind(new GuiTexture(b, icon(() -> icon)), b);
            return b;
        }

        /** A text line that scales down to fit its width (align 0 left, 1 centre, 2 right). */
        private Label label(GuiElement<?> parent, double x, double y, double w, Supplier<Component> text, IntSupplier colour, int align) {
            return place(new Label(parent, text, colour, align, 1F), parent, x, y, w, 9);
        }

        private Label small(GuiElement<?> parent, double x, double y, double w, Supplier<Component> text, IntSupplier colour) {
            return place(new Label(parent, text, colour, 0, 0.85F), parent, x, y, w, 8);
        }

        private Label plain(GuiElement<?> parent, double x, double y, double w, String key, Object... args) {
            return label(parent, x, y, w, () -> tr(key, args), () -> Palette.BG.text(), 0);
        }

        // ============================================================================================ Map page

        private void buildMap(GuiElement<?> root) {
            Supplier<Boolean> on = () -> tab == 0;
            GuiElement<?> page = page(root, on);
            place(new MapView(page), page, MAP_X - 0, MAP_Y, MAP_S, MAP_S);

            GuiRectangle box = TOOLKIT.shadedBorder(page).fill(Palette.Slot::fill);
            place(box, page, BX, 36, 99, 40);
            box.setTooltip(() -> List.of(tr("limits"), tr(ChatFormatting.GRAY, "limits.reach", range(), 2 * range() + 1, 2 * range() + 1),
                    tr(ChatFormatting.GRAY, "limits.max", budget(), loadCap()), tr(ChatFormatting.GRAY, "limits.server", tu.serverLoadedCap(), s.get("srv").getAsInt())));
            label(box, 3, 3, 93, () -> tr("chunks", warded.size(), budget()), () -> warded.size() >= budget() ? AMBER_D : Palette.Slot.text(), 0);
            label(box, 3, 13, 93, () -> tr("reach", range(), 2 * range() + 1, 2 * range() + 1), () -> Palette.Slot.text(), 0);
            label(box, 3, 23, 93, () -> loading() ? tr("loaded", loadedSet.size(), loadCap()) : tr("loading_off"), () -> loading() ? Palette.Slot.text() : GREY, 0);
            small(box, 3, 31, 93, () -> tr("server", s.get("srv").getAsInt(), tu.serverLoadedCap()), () -> GREY);

            for (int i = 0; i < 3; i++) {
                int t = i;
                toggle(page, BX + i * 18, 80, () -> t == 0 ? "paint_ward" : t == 1 ? "paint_load" : "erase", () -> tool == t, () -> {
                    if (t == 1 && !loading()) {
                        say("bad", "msg.loading_off_tool");
                        return;
                    }
                    tool = t;
                    say("good", "msg.tool", str("tool." + TOOLS[t]).toLowerCase(Locale.ROOT));
                }, () -> {
                    List<Component> l = new ArrayList<>(List.of(tr("tool." + TOOLS[t]), tr(ChatFormatting.GRAY, "tool." + TOOLS[t] + ".info")));
                    if (t == 1 && !loading()) l.add(tr(ChatFormatting.RED, "tool.load.needs"));
                    return l;
                });
            }
            action(page, BX + 54, 80, "fill", this::fill, () -> List.of(tr("fill"), tr(ChatFormatting.GRAY, "fill.info1"), tr(ChatFormatting.GRAY, "fill.info2")));
            action(page, BX + 72, 80, "clear", this::clearMap, () -> List.of(tr("clear"), tr(ChatFormatting.GRAY, "clear.info1"), tr(ChatFormatting.GRAY, "clear.info2")));
            optToggle(page, BX, 98, "claims", WardLogic.OV_CLAIMS, "ov_claims", null);
            optToggle(page, BX + 18, 98, "heat", WardLogic.OV_HEAT, "ov_heat", null);
            optToggle(page, BX + 36, 98, "anchor", WardLogic.LOADING, "loading", null);

            int[] sw = {ROSE, LOADC, TEAM, OTHER, HEAT};
            String[] lg = {"legend.warded", "legend.loaded", "legend.team", "legend.other", "legend.heat"};
            for (int i = 0; i < 5; i++) {
                int c = sw[i];
                place(new GuiRectangle(page).rectangle(c, 0xFF000000), page, BX, 120 + i * 10, 7, 7);
                plain(page, BX + 10, 119 + i * 10, 89, lg[i]);
            }
            GuiRectangle hb = new GuiRectangle(page).rectangle(LIST_BG, LIST_EDGE);
            place(hb, page, BX, 171, 99, 33);
            for (int i = 0; i < 3; i++) {
                int line = i;
                label(hb, 3, 2 + i * 9.5, 92, () -> hoverLine(line), () -> hoverColour(line), 0);
            }
        }

        private GuiElement<?> page(GuiElement<?> root, Supplier<Boolean> enabled) {
            GuiElement<?> p = new GuiRectangle(root).setEnabled(enabled);
            Constraints.bind(p, root);
            return p;
        }

        /** Toggle bound to one option flag; label / info lines from the lang file under "opt.<key>". */
        private GuiButton optToggle(GuiElement<?> parent, double x, double y, String icon, int flag, String key, String surcharge) {
            return toggle(parent, x, y, () -> icon, () -> has(flag), () -> toggleOpt(flag, key, surcharge), () -> optTip(flag, key, surcharge));
        }

        private List<Component> optTip(int flag, String key, String surcharge) {
            List<Component> l = new ArrayList<>(List.of(tr("opt." + key), onOff(has(flag))));
            if (surcharge != null && surcharge.startsWith("+")) l.add(tr(ChatFormatting.YELLOW, "cost_line", surcharge));
            for (int i = 1; i <= 3; i++) if (I18n.exists("screen.draconicascension.ward_crystal.opt." + key + ".info" + i)) l.add(tr(ChatFormatting.GRAY, "opt." + key + ".info" + i));
            if (flag == WardLogic.TP_PLAYER && !tu.playerLockAllowed()) l.add(tr(ChatFormatting.RED, "cfg_off"));
            if (flag == WardLogic.LOADING && !tu.loadingAllowed()) l.add(tr(ChatFormatting.RED, "cfg_off"));
            return l;
        }

        private void toggleOpt(int flag, String key, String surcharge) {
            if (!editable()) return;
            if (flag == WardLogic.TP_PLAYER && !tu.playerLockAllowed()) {
                say("bad", "msg.plock_off");
                return;
            }
            if (flag == WardLogic.LOADING && !tu.loadingAllowed()) {
                say("bad", "msg.load_off_cfg");
                return;
            }
            int o = opts() ^ flag;
            s.addProperty("opts", o);
            boolean now = WardLogic.has(o, flag);
            if (flag == WardLogic.LOADING && !now) {
                loadedSet.clear();
                if (tool == 1) tool = 0;
            }
            String word = str(now ? "on_lower" : "off_lower");
            if (surcharge != null && surcharge.startsWith("+"))
                say(now ? "good" : "bad", "msg.toggle_cost", str("opt." + key), word, (now ? "+" : "−") + surcharge.substring(1));
            else say(now ? "good" : "bad", "msg.toggle", str("opt." + key), word);
            JsonObject m = new JsonObject();
            m.addProperty("f", flag);
            send("opt", m);
        }

        // ---------------------------------------------------------------- map drawing + painting

        private int n() {
            return 2 * vr + 1;
        }

        private int cell() {
            return MAP_S / n();
        }

        private int ox() {
            return (MAP_S - cell() * n()) / 2;
        }

        private long cellAt(double mx, double my, double x0, double y0) {
            int c = cell(), i = (int) Math.floor((mx - x0 - ox()) / c), j = (int) Math.floor((my - y0 - ox()) / c);
            if (i < 0 || j < 0 || i >= n() || j >= n()) return Long.MIN_VALUE;
            return WardLogic.key(i - vr, j - vr);
        }

        private int claimAt(int dx, int dz) {
            int i = (dz + vr) * n() + dx + vr;
            return i >= 0 && i < claims.length ? claims[i] & 0xFF : 0;
        }

        /** 1 = your team, 2 = other team, 0 = none. */
        private int claimKind(int dx, int dz) {
            int c = claimAt(dx, dz) & 0x7F;
            return c == 0 ? 0 : c == ownClaim ? 1 : 2;
        }

        private boolean otherWard(int dx, int dz) {
            return (claimAt(dx, dz) & 0x80) != 0;
        }

        private double heat(int dx, int dz) {
            for (JsonElement e : s.getAsJsonArray("cr")) {
                JsonArray a = e.getAsJsonArray();
                if (a.get(0).getAsInt() == dx && a.get(1).getAsInt() == dz) return a.get(2).getAsInt();
            }
            return 0;
        }

        private String biomeName(int dx, int dz) {
            int i = (dz + vr) * n() + dx + vr;
            int b = i >= 0 && i < biomes.length ? biomes[i] & 0xFF : 255;
            if (b == 255 || b >= biomePalette.size()) return str("biome.unknown");
            Identifier id = Identifier.tryParse(biomePalette.get(b));
            if (id == null) return biomePalette.get(b);
            String k = "biome." + id.getNamespace() + "." + id.getPath();
            return I18n.exists(k) ? I18n.get(k) : id.getPath();
        }

        private List<Component> chunkLines(long k) {
            int dx = WardLogic.dx(k), dz = WardLogic.dz(k), cx = s.get("cx").getAsInt() + dx, cz = s.get("cz").getAsInt() + dz;
            List<Component> l = new ArrayList<>();
            l.add(tr("chunk", cx, cz));
            l.add(Component.literal(biomeName(dx, dz)).withStyle(ChatFormatting.GRAY));
            if (!WardLogic.inRange(dx, dz, range())) l.add(tr(ChatFormatting.RED, "out_of_range"));
            if (warded.contains(k)) l.add(running() ? tr(ChatFormatting.GREEN, "warded_rate", String.format(Locale.ROOT, "%.1f", heat(dx, dz)))
                    : tr(ChatFormatting.RED, "warded_down"));
            else l.add(tr(ChatFormatting.GRAY, "not_warded"));
            if (dx == 0 && dz == 0) l.add(tr(ChatFormatting.YELLOW, loading() ? "crystal_here_loaded" : "crystal_here"));
            if (loadedSet.contains(k)) l.add(tr(ChatFormatting.YELLOW, "kept_loaded", WardLogic.num(tu.scaled(tu.extraChunkLoad()))));
            int c = claimAt(dx, dz) & 0x7F;
            if (c > 0 && c < claimNames.size()) l.add(tr(ChatFormatting.GRAY, c == ownClaim ? "claim_yours" : "claim_other", claimNames.get(c)));
            if (otherWard(dx, dz)) l.add(tr(ChatFormatting.GRAY, "other_ward"));
            return l;
        }

        private Component hoverLine(int line) {
            if (hover == Long.MIN_VALUE) return tr(line == 0 ? "hover.1" : line == 1 ? "hover.2" : "hover.3");
            List<Component> l = chunkLines(hover);
            return line < l.size() ? l.get(line) : Component.empty();
        }

        private int hoverColour(int line) {
            if (line == 0) return Palette.BG.text() == 0 ? 0xFFFFFFFF : 0xFFFFFFFF;
            if (hover == Long.MIN_VALUE) return 0xFFCFCFCF;
            List<Component> l = chunkLines(hover);
            if (line >= l.size()) return 0xFFCFCFCF;
            var col = l.get(line).getStyle().getColor();
            if (col == null) return 0xFFCFCFCF;
            int v = col.getValue();
            if (v == 0x55FF55) return 0xFF55E055;
            if (v == 0xFF5555) return 0xFFFF6060;
            return 0xFFCFCFCF;
        }

        private void paintStart(long k, int button) {
            if (!editable()) return;
            dragTool = button == 1 ? 2 : tool;
            dragAdd = dragTool == 0 ? !warded.contains(k) : dragTool == 1 && !loadedSet.contains(k);
            dragging = true;
            dragCount = 0;
            dragCells.clear();
            dragLast = k;
            paint(k);
        }

        /** The mockup's tryPaint: same checks and messages, applied to the local copy; the server checks again. */
        private void paint(long k) {
            int dx = WardLogic.dx(k), dz = WardLogic.dz(k);
            String tn = tierName();
            boolean ok = false;
            if (!WardLogic.inRange(dx, dz, range())) {
                say("bad", "msg.out_of_range", tn, range(), range() == 1 ? "" : "s", 2 * range() + 1, 2 * range() + 1);
                return;
            }
            if (claimKind(dx, dz) == 2 && dragAdd && dragTool != 2 && tu.respectClaims()) {
                say("bad", "msg.other_claim", claimNames.get(claimAt(dx, dz) & 0x7F));
                return;
            }
            switch (dragTool) {
                case 0 -> {
                    if (dragAdd) {
                        var r = WardLogic.canWard(tu, tier(), dx, dz, warded.size(), warded.contains(k), false);
                        if (r == WardLogic.Paint.NO_BUDGET) {
                            say("bad", "msg.no_budget", budget(), budget());
                            return;
                        }
                        ok = r == WardLogic.Paint.OK && warded.add(k);
                    } else {
                        if (dx == 0 && dz == 0) {
                            say("bad", "msg.own_chunk");
                            return;
                        }
                        ok = warded.remove(k);
                        loadedSet.remove(k);
                    }
                }
                case 1 -> {
                    var r = dragAdd ? WardLogic.canLoad(tu, tier(), dx, dz, loading(), warded.contains(k), loadedSet.contains(k), loadedSet.size(), s.get("srv").getAsInt())
                            : WardLogic.Paint.OK;
                    switch (r) {
                        case LOADING_OFF -> say("bad", "msg.loading_off_tool");
                        case OWN_CHUNK -> say("bad", "msg.own_load", WardLogic.num(tu.scaled(tu.ownChunkLoad())));
                        case NOT_WARDED -> say("bad", "msg.ward_first");
                        case NO_LOAD_TIER -> say("bad", "msg.no_load_tier", tn);
                        case LOAD_CAP -> say("bad", "msg.load_cap", loadCap(), loadCap(), tn);
                        case SERVER_CAP -> say("bad", "msg.server_cap", tu.serverLoadedCap());
                        default -> {}
                    }
                    if (r != WardLogic.Paint.OK) return;
                    ok = dragAdd ? loadedSet.add(k) : loadedSet.remove(k);
                }
                default -> {
                    if (dx == 0 && dz == 0) {
                        say("bad", "msg.own_chunk");
                        return;
                    }
                    ok = warded.remove(k);
                    loadedSet.remove(k);
                }
            }
            if (!ok) return;
            dragCount++;
            dragCells.add(dx);
            dragCells.add(dz);
            String word = str(dragTool == 1 ? (dragAdd ? "w.loaded" : "w.unloaded") : dragTool == 2 || !dragAdd ? "w.removed" : "w.warded");
            boolean minus = dragTool == 2 || !dragAdd;
            say(minus ? "amber" : "good", "msg.painted", word, dragCount, dragCount > 1 ? "s" : "", warded.size(), budget(), loadedSet.size(), loadCap(), sn(cost()));
        }

        private void paintEnd() {
            if (!dragging) return;
            dragging = false;
            if (dragCells.isEmpty()) return;
            JsonObject m = new JsonObject();
            m.addProperty("tool", TOOLS[dragTool]);
            m.addProperty("add", dragTool != 2 && dragAdd);
            JsonArray c = new JsonArray();
            dragCells.forEach(c::add);
            m.add("c", c);
            send("paint", m);
            dragCells.clear();
        }

        private void fill() {
            if (!editable()) return;
            List<long[]> cand = new ArrayList<>();
            int r = range();
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    long k = WardLogic.key(dx, dz);
                    if (!warded.contains(k) && !(tu.respectClaims() && claimKind(dx, dz) == 2)) cand.add(new long[]{(long) dx * dx + (long) dz * dz, k});
                }
            cand.sort(Comparator.comparingLong(v -> v[0]));
            int added = 0;
            for (long[] v : cand) {
                if (warded.size() >= budget()) break;
                warded.add(v[1]);
                added++;
            }
            if (added > 0) say("good", "msg.filled", added, added > 1 ? "s" : "", warded.size(), budget());
            else say("amber", "msg.fill_none", warded.size(), budget());
            send("fill");
        }

        private void clearMap() {
            if (!editable()) return;
            warded.clear();
            warded.add(WardLogic.key(0, 0));
            loadedSet.clear();
            say("amber", "msg.cleared");
            send("clear");
        }

        /** FTB-Chunks style map: terrain, claims, wards, heat, loaded stripes, range square, crystal marker. */
        private final class MapView extends GuiElement<MapView> implements BackgroundRender {
            MapView(@NotNull GuiParent<?> parent) {
                super(parent);
                setTooltip(() -> hover == Long.MIN_VALUE ? List.of() : chunkLines(hover));
                setTooltipDelay(2);
            }

            @Override
            public boolean mouseClicked(double mx, double my, int button) {
                if (!isMouseOver() || !loaded) return false;
                long k = cellAt(mx, my, xMin(), yMin());
                if (k == Long.MIN_VALUE || (button != 0 && button != 1)) return false;
                click();
                paintStart(k, button);
                return true;
            }

            @Override
            public void mouseMoved(double mx, double my) {
                long k = isMouseOver() ? cellAt(mx, my, xMin(), yMin()) : Long.MIN_VALUE;
                hover = k;
                if (dragging && k != Long.MIN_VALUE && k != dragLast) {
                    dragLast = k;
                    paint(k);
                }
            }

            @Override
            public boolean mouseReleased(double mx, double my, int button) {
                paintEnd();
                return false;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                double x0 = xMin(), y0 = yMin();
                int n = n(), c = cell(), ox = ox(), side = n * c;
                r.rect(x0, y0, MAP_S, MAP_S, 0xFF101010);
                r.pushScissor(x0, y0, MAP_S, MAP_S);
                // terrain: 4 x 4 samples per chunk
                int sp = n * 4;
                double ss = c / 4.0;
                if (colours.length == sp * sp) {
                    for (int j = 0; j < sp; j++)
                        for (int i = 0; i < sp; i++) {
                            int packed = colours[j * sp + i] & 0xFF;
                            int argb = packed == 0 ? 0xFF2A2A2A : 0xFF000000 | MapColor.getColorFromPackedId(packed);
                            r.rect(x0 + ox + i * ss, y0 + ox + j * ss, ss + 0.01, ss + 0.01, argb);
                        }
                }
                boolean run = running(), claimsOn = has(WardLogic.OV_CLAIMS), heatOn = has(WardLogic.OV_HEAT);
                for (int j = 0; j < n; j++)
                    for (int i = 0; i < n; i++) {
                        int dx = i - vr, dz = j - vr;
                        long k = WardLogic.key(dx, dz);
                        double x = x0 + ox + i * c, y = y0 + ox + j * c;
                        int ck = claimKind(dx, dz);
                        if (claimsOn && ck != 0) r.rect(x, y, c, c, ck == 1 ? 0x473FBF5A : 0x574A8CFF);
                        if (otherWard(dx, dz)) dashed(r, x + 1, y + 1, c - 2, c - 2, 0xCCFF6FB0);
                        if (warded.contains(k)) {
                            r.rect(x, y, c, c, run ? 0x57FF6FB0 : 0x59787878);
                            if (heatOn && run) {
                                int a = (int) Math.round(Math.min(0.55, heat(dx, dz) / 22) * 255);
                                if (a > 0) r.rect(x, y, c, c, a << 24 | 0xFF2814);
                            }
                        }
                        if (loadedSet.contains(k)) stripes(r, x, y, c, LOADC);
                    }
                double lw = Math.max(0.8, c / 14.0);
                if (claimsOn) {
                    edges(r, x0, y0, (dx, dz) -> claimKind(dx, dz) == 1, TEAM, lw);
                    edges(r, x0, y0, (dx, dz) -> claimKind(dx, dz) == 2, OTHER, lw);
                }
                edges(r, x0, y0, (dx, dz) -> warded.contains(WardLogic.key(dx, dz)), run ? ROSE : 0xFF9A9A9A, lw);
                for (int i = 0; i <= n; i++) {
                    r.rect(x0 + ox + i * c - 0.25, y0 + ox, 0.5, side, 0x38000000);
                    r.rect(x0 + ox, y0 + ox + i * c - 0.25, side, 0.5, 0x38000000);
                }
                // range square (dashed white)
                int rg = range();
                double rx = x0 + ox + (vr - rg) * c, ry = y0 + ox + (vr - rg) * c, rs = (2 * rg + 1) * c;
                dashed(r, rx + 0.5, ry + 0.5, rs - 1, rs - 1, 0xFFFFFFFF);
                // crystal: diamond at its block position, black outline
                double cx = x0 + ox + vr * c, cy = y0 + ox + vr * c;
                double bx = cx + (s.get("bx").getAsInt() + 0.5) / 16 * c, by = cy + (s.get("bz").getAsInt() + 0.5) / 16 * c, rr = Math.max(2.2, c / 9.0);
                diamond(r, bx, by, rr + 1, 0xFF000000);
                diamond(r, bx, by, rr, ROSE);
                if (loading()) r.rect(cx + 1, cy + 1, Math.max(2, c / 7.0), Math.max(2, c / 7.0), LOADC);
                long hl = hover != Long.MIN_VALUE ? hover : marked;
                if (hl != Long.MIN_VALUE) {
                    double hx = x0 + ox + (WardLogic.dx(hl) + vr) * c, hy = y0 + ox + (WardLogic.dz(hl) + vr) * c;
                    r.borderRect(hx, hy, c, c, 1, 0, 0xFFFFFFFF);
                }
                if (!mapLoaded) r.drawString(str("map_loading"), x0 + 4, y0 + 4, 0xFFFFFFFF, true);
                r.popScissor();
            }

            private void edges(GuiRender r, double x0, double y0, CellTest in, int colour, double lw) {
                int n = n(), c = cell(), ox = ox();
                for (int j = 0; j < n; j++)
                    for (int i = 0; i < n; i++) {
                        int dx = i - vr, dz = j - vr;
                        if (!in.test(dx, dz)) continue;
                        double x = x0 + ox + i * c, y = y0 + ox + j * c;
                        if (!in.test(dx, dz - 1)) r.rect(x, y - lw / 2, c, lw, colour);
                        if (!in.test(dx, dz + 1)) r.rect(x, y + c - lw / 2, c, lw, colour);
                        if (!in.test(dx - 1, dz)) r.rect(x - lw / 2, y, lw, c, colour);
                        if (!in.test(dx + 1, dz)) r.rect(x + c - lw / 2, y, lw, c, colour);
                    }
            }

            private void dashed(GuiRender r, double x, double y, double w, double h, int colour) {
                for (double d = 0; d < w; d += 5) r.rect(x + d, y, Math.min(3, w - d), 1, colour);
                for (double d = 0; d < w; d += 5) r.rect(x + d, y + h - 1, Math.min(3, w - d), 1, colour);
                for (double d = 0; d < h; d += 5) r.rect(x, y + d, 1, Math.min(3, h - d), colour);
                for (double d = 0; d < h; d += 5) r.rect(x + w - 1, y + d, 1, Math.min(3, h - d), colour);
            }

            private void stripes(GuiRender r, double x, double y, int c, int colour) {
                double step = Math.max(3, c / 4.0), w = Math.max(0.6, c / 12.0);
                for (double sOff = -c; sOff < c; sOff += step)
                    for (int t = 0; t < c; t++) {
                        double px = x + sOff + t;
                        if (px >= x && px < x + c) r.rect(px, y + t, w, 1, colour);
                    }
            }

            private void diamond(GuiRender r, double cx, double cy, double rr, int colour) {
                for (double dy = -rr; dy <= rr; dy += 0.5) {
                    double half = rr - Math.abs(dy);
                    r.rect(cx - half, cy + dy, half * 2, 0.5, colour);
                }
            }
        }

        @FunctionalInterface
        private interface CellTest {
            boolean test(int dx, int dz);
        }

        // ============================================================================================ Spawns page

        private void buildSpawns(GuiElement<?> root) {
            GuiElement<?> page = page(root, () -> tab == 1);
            optToggle(page, 24, 36, "hostile", WardLogic.HOSTILE, "hostile", null);
            optToggle(page, 42, 36, "passive", WardLogic.PASSIVE, "passive", "+" + tu.passivePct() + "%");
            cycle(page, 60, 36, () -> "list_" + listMode(), () -> cycleList(1), () -> cycleList(-1),
                    () -> List.of(tr("list"), tr(ChatFormatting.YELLOW, "list." + listMode() + ".long"), tr(ChatFormatting.GRAY, "cycle.info")));
            optToggle(page, 78, 36, "spawner", WardLogic.SPAWNERS, "spawners", null);
            label(page, 100, 40, 193, this::spawnSummary, () -> listMode() == WardLogic.LIST_ALLOW ? th("amber") : Palette.BG.text(), 0);

            var field = TOOLKIT.createTextField(page);
            place(field.container(), page, 24, 57, 140, 13);
            search = field.field().setMaxLength(40).setSuggestion(tr("search"));
            search.setTextState(TextState.create(() -> searchText, v -> searchText = v));
            field.container().setTooltip(() -> List.of(tr("search.tip"), tr(ChatFormatting.GRAY, "search.info1"), tr(ChatFormatting.GRAY, "search.info2")));

            EggSlot slot = place(new EggSlot(page), page, 168, 54, 18, 18);
            slot.setTooltip(() -> List.of(tr("egg"), tr(ChatFormatting.GRAY, "egg.info1", str(listMode() == WardLogic.LIST_ALLOW ? "allow" : "deny")),
                    tr(ChatFormatting.GRAY, "egg.info2"), tr(ChatFormatting.GRAY, "egg.info3")));
            plain(page, 190, 59, 103, "egg.label");

            label(page, 26, 75, 80, () -> tr(listMode() == WardLogic.LIST_ALLOW ? "col.allow" : "col.mob"), () -> Palette.BG.text(), 0);
            plain(page, 150, 75, 50, "col.type");
            label(page, 220, 75, 62, () -> tr("col.blocked"), () -> Palette.BG.text(), 2);

            GuiRectangle frame = new GuiRectangle(page).rectangle(LIST_BG, LIST_EDGE);
            place(frame, page, 24, 85, 259, 119);
            mobList = new GuiList<String>(frame).setDisplayBuilder((parent, id) -> new MobRow(parent, id)).setItemSpacing(0);
            Constraints.bind(mobList, frame, 1);
            label(frame, 4, 6, 250, () -> tr("no_match", searchText), () -> DIM, 0).setEnabled(() -> mobList.getList().isEmpty());
            var scroll = TOOLKIT.vanillaScrollBar(page, Axis.Y);
            place(scroll.container(), page, 284, 85, 9, 119);
            scroll.slider().setSliderState(mobList.scrollState()).setScrollableElement(mobList);
        }

        private Component spawnSummary() {
            if (listMode() == WardLogic.LIST_ALLOW) {
                int n = s.getAsJsonArray("mobs").size();
                return tr("sum.allow", n, n == 1 ? "" : "s");
            }
            String h = str(has(WardLogic.HOSTILE) ? "sum.h_blocked" : "sum.h_allowed"), p = str(has(WardLogic.PASSIVE) ? "sum.p_blocked" : "sum.p_allowed");
            String l = listMode() == WardLogic.LIST_DENY ? str("sum.denied", s.getAsJsonArray("mobs").size()) : str("sum.list_off");
            return Component.literal(h + ", " + p + ", " + l);
        }

        private List<String> allMobs() {
            if (allMobs == null) {
                allMobs = new ArrayList<>();
                for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) {
                    if (t.getCategory() == MobCategory.MISC) continue;
                    allMobs.add(BuiltInRegistries.ENTITY_TYPE.getKey(t).toString());
                }
            }
            return allMobs;
        }

        private static int groupOrder(String id) {
            EntityType<?> t = type(id);
            if (t == null) return 9;
            return switch (t.getCategory()) {
                case MONSTER -> 0;
                case AMBIENT -> 1;
                case WATER_CREATURE, WATER_AMBIENT, UNDERGROUND_WATER_CREATURE, AXOLOTLS -> 2;
                default -> 3;
            };
        }

        private static EntityType<?> type(String id) {
            Identifier rl = Identifier.tryParse(id);
            return rl == null ? null : BuiltInRegistries.ENTITY_TYPE.getValue(rl);
        }

        private static String typeName(String id) {
            EntityType<?> t = type(id);
            return t == null ? id : t.getDescription().getString();
        }

        private static String groupName(String id) {
            return str("group." + groupOrder(id));
        }

        private boolean inList(String id) {
            for (JsonElement e : s.getAsJsonArray("mobs")) if (e.getAsString().equals(id)) return true;
            return false;
        }

        private double mobRate(String id) {
            for (JsonElement e : s.getAsJsonArray("mr")) {
                JsonArray a = e.getAsJsonArray();
                if (a.get(0).getAsString().equals(id)) return a.get(1).getAsInt();
            }
            return 0;
        }

        private boolean blockedHere(String id) {
            EntityType<?> t = type(id);
            if (t == null) return false;
            int g = t.getCategory() == MobCategory.MONSTER ? WardLogic.GROUP_HOSTILE : WardLogic.GROUP_PASSIVE;
            return WardLogic.blocksSpawn(opts(), listMode(), inList(id), g, WardLogic.REASON_NATURAL, false);
        }

        /** Order: blocked most first, then hostile / ambient / water / passive, then name. Filtered by the search box. */
        private void refreshMobList() {
            if (mobList == null) return;
            String q = searchText.trim().toLowerCase(Locale.ROOT);
            List<String> ids = new ArrayList<>();
            for (String id : allMobs()) if (q.isEmpty() || typeName(id).toLowerCase(Locale.ROOT).contains(q) || id.contains(q)) ids.add(id);
            ids.sort(Comparator.comparingDouble((String id) -> -mobRate(id)).thenComparingInt(View::groupOrder).thenComparing(View::typeName));
            if (!ids.equals(mobList.getList())) {
                mobList.getList().clear();
                mobList.getList().addAll(ids);
                mobList.markDirty();
            }
        }

        private void tickMob(String id) {
            if (!editable()) return;
            boolean on = !inList(id);
            JsonArray mobs = s.getAsJsonArray("mobs");
            if (on) mobs.add(id);
            else for (int i = 0; i < mobs.size(); i++) if (mobs.get(i).getAsString().equals(id)) mobs.remove(i--);
            if (listMode() == WardLogic.LIST_OFF) s.addProperty("list", WardLogic.LIST_DENY);
            say(on ? "good" : "amber", on ? "msg.mob_added" : "msg.mob_removed", typeName(id), str(listMode() == WardLogic.LIST_ALLOW ? "allow" : "deny"));
            JsonObject m = new JsonObject();
            m.addProperty("id", id);
            m.addProperty("v", on);
            send("mob", m);
        }

        private void cycleList(int d) {
            if (!editable()) return;
            int v = Math.floorMod(listMode() + d, 3);
            s.addProperty("list", v);
            say("good", "msg.list", str("list." + v + ".short"));
            JsonObject m = new JsonObject();
            m.addProperty("d", d);
            send("list", m);
        }

        private final class MobRow extends GuiElement<MobRow> implements BackgroundRender {
            private final String id;

            MobRow(@NotNull GuiParent<?> parent, String id) {
                super(parent);
                this.id = id;
                constrain(HEIGHT, literal(11));
                setTooltip(() -> List.of(Component.literal(typeName(id)), Component.literal(groupName(id)).withStyle(ChatFormatting.GRAY),
                        blockedHere(id) ? tr(ChatFormatting.RED, "blocked_here") : tr(ChatFormatting.GREEN, "allowed_here"),
                        listMode() == WardLogic.LIST_OFF ? tr(ChatFormatting.GRAY, "list_off_tip") : tr(ChatFormatting.GRAY, inList(id) ? "untick" : "tick")));
                setTooltipDelay(5);
            }

            @Override
            public boolean mouseClicked(double mx, double my, int button) {
                if (!isMouseOver() || button != 0 || !loaded) return false;
                click();
                tickMob(id);
                return true;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                double x = xMin(), y = yMin(), right = xMax();
                if (isMouseOver()) r.rect(x, y, xSize(), ySize(), 0x30FFFFFF);
                boolean ticked = inList(id);
                int mode = listMode();
                r.borderRect(x + 3, y + 1, 9, 9, 1, ticked ? (mode == WardLogic.LIST_ALLOW ? 0xFF40C040 : 0xFFC04040) : 0xFF2A2A2A,
                        ticked ? (mode == WardLogic.LIST_ALLOW ? 0xFF2E8C2E : 0xFF8C2E2E) : 0xFF6A6A6A);
                if (ticked) r.drawString(mode == WardLogic.LIST_ALLOW ? "✓" : "✕", x + 4, y + 2, 0xFFFFFFFF, false);
                if (mode == WardLogic.LIST_OFF) r.rect(x + 3, y + 1, 9, 9, 0xA0000000);
                EntityType<?> t = type(id);
                if (t != null) SpawnEggItem.byId(t).ifPresent(h -> r.renderItem(new ItemStack(h.value()), x + 15, y + 1, 8));
                Font font = r.font();
                drawFit(r, font, typeName(id), x + 26, y + 2, 98, LIST_TEXT, 0);
                drawFit(r, font, groupName(id), x + 126, y + 2, 62, DIM, 0);
                double rate = running() && blockedHere(id) ? mobRate(id) : 0;
                drawFit(r, font, rate > 0 ? String.format(Locale.ROOT, "%.1f", rate) : "—", x + 190, y + 2, right - x - 194, rate > 0 ? VALUE : 0xFF6A6A6A, 2);
            }
        }

        private final class EggSlot extends GuiElement<EggSlot> implements BackgroundRender {
            EggSlot(@NotNull GuiParent<?> parent) {
                super(parent);
            }

            @Override
            public boolean mouseClicked(double mx, double my, int button) {
                if (!isMouseOver() || button != 0 || !loaded) return false;
                click();
                if (!editable()) return true;
                var player = Minecraft.getInstance().player;
                EntityType<?> t = player == null ? null : SpawnEggItem.getType(player.getMainHandItem());
                if (t == null) {
                    say("bad", "msg.no_egg");
                    return true;
                }
                String id = BuiltInRegistries.ENTITY_TYPE.getKey(t).toString();
                if (!inList(id)) s.getAsJsonArray("mobs").add(id);
                if (listMode() == WardLogic.LIST_OFF) s.addProperty("list", WardLogic.LIST_DENY);
                say("good", "msg.egg", t.getDescription().getString(), str(listMode() == WardLogic.LIST_ALLOW ? "allow" : "deny"));
                send("egg");
                return true;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                double x = xMin(), y = yMin();
                r.shadedRect(x, y, 18, 18, 1, Palette.Slot.accentDark(), Palette.Slot.accentLight(), Palette.Slot.fill());
                var player = Minecraft.getInstance().player;
                ItemStack held = player == null ? ItemStack.EMPTY : player.getMainHandItem();
                if (SpawnEggItem.getType(held) != null) r.renderItem(held, x + 1, y + 1, 16);
                if (isMouseOver()) r.rect(x + 1, y + 1, 16, 16, 0x50FFFFFF);
            }
        }

        // ============================================================================================ Rules page

        private void buildRules(GuiElement<?> root) {
            GuiElement<?> page = page(root, () -> tab == 2);
            int[] y = {36};
            Runnable gap = () -> y[0] += 2;
            java.util.function.Consumer<String> head = k -> {
                label(page, 24, y[0] + 1, 200, () -> tr(k).withStyle(ChatFormatting.BOLD), () -> th("amber"), 0);
                y[0] += 10;
            };
            RuleLine line = (icon, flag, key, sur) -> {
                optToggle(page, 24, y[0], icon, flag, key, sur.get());
                label(page, 44, y[0] + 4, 206, () -> tr("opt." + key), () -> Palette.BG.text(), 0);
                label(page, 252, y[0] + 4, 41, () -> Component.literal(sur.get().startsWith("+") ? sur.get() : str(sur.get())), () -> th("dim"), 2);
                y[0] += 17;
            };
            head.accept("h.teleport");
            line.add("tp_leave", WardLogic.TP_LEAVE, "tp_leave", () -> "+" + tu.tpLeavePct() + "%");
            line.add("tp_enter", WardLogic.TP_ENTER, "tp_enter", () -> "+" + tu.tpEnterPct() + "%");
            line.add("tp_player", WardLogic.TP_PLAYER, "tp_player", () -> "+" + tu.tpPlayerPct() + "%");
            gap.run();
            head.accept("h.grief");
            line.add("g_pick", WardLogic.GRIEF_PICK, "grief_pick", () -> "+" + tu.griefPickPct() + "%");
            line.add("g_blast", WardLogic.GRIEF_BLAST, "grief_blast", () -> "+" + tu.griefBlastPct() + "%");
            gap.run();
            head.accept("h.extras");
            line.add("jm", WardLogic.JOURNEYMAP, "journeymap", () -> "free");
            line.add("sword", WardLogic.CLEAR, "clear", () -> "one_off");
            line.add("warn", WardLogic.WARN, "warn", () -> "free");
        }

        @FunctionalInterface
        private interface RuleLine {
            void add(String icon, int flag, String key, Supplier<String> surcharge);
        }

        // ============================================================================================ Stats page

        private long blockedNow() {
            if (!running()) return 0;
            long t = 0;
            for (JsonElement e : s.getAsJsonArray("cr")) t += e.getAsJsonArray().get(2).getAsInt();
            return t;
        }

        private void buildStats(GuiElement<?> root) {
            GuiElement<?> page = page(root, () -> tab == 3);
            GuiRectangle big = TOOLKIT.shadedBorder(page).fill(Palette.Slot::fill);
            place(big, page, 24, 36, 90, 40);
            big.setTooltip(() -> List.of(tr("big"), tr(ChatFormatting.GRAY, "big.info1"), tr(ChatFormatting.GRAY, "big.info2")));
            label(big, 3, 3, 84, () -> tr("big.label"), () -> Palette.Slot.text(), 0);
            place(new Label(big, () -> Component.literal(Long.toString(blockedNow())), () -> VALUE, 0, 1.75F), big, 3, 12, 84, 16);
            small(big, 3, 30, 84, () -> tr("since", sn(s.get("total").getAsLong())), () -> GREY);

            GuiRectangle graph = new GuiRectangle(page).rectangle(LIST_BG, LIST_EDGE);
            place(graph, page, 118, 36, 175, 40);
            graph.setTooltip(() -> List.of(tr("graph"), tr(ChatFormatting.GRAY, "graph.info1"), tr(ChatFormatting.GRAY, "graph.info2")));
            Constraints.bind(new Spark(graph), graph);

            plain(page, 24, 80, 132, "by_mob");
            plain(page, 160, 80, 133, "by_chunk");
            GuiRectangle fm = new GuiRectangle(page).rectangle(LIST_BG, LIST_EDGE), fc = new GuiRectangle(page).rectangle(LIST_BG, LIST_EDGE);
            place(fm, page, 24, 90, 132, 114);
            place(fc, page, 160, 90, 133, 114);
            label(fm, 4, 6, 124, () -> tr(running() ? "nothing_yet" : "not_running"), () -> DIM, 0).setEnabled(() -> s.getAsJsonArray("mr").isEmpty() || !running());
            for (int i = 0; i < 10; i++) {
                place(new StatRow(fm, i, true), fm, 0, 2 + i * 11, 132, 11);
                place(new StatRow(fc, i, false), fc, 0, 2 + i * 11, 133, 11);
            }
        }

        private final class Spark extends GuiElement<Spark> implements BackgroundRender {
            Spark(@NotNull GuiParent<?> parent) {
                super(parent);
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                JsonArray sp = s.getAsJsonArray("spark");
                if (sp.size() < 2) return;
                double x0 = xMin(), y0 = yMin(), w = xSize(), h = ySize();
                int max = 1;
                for (JsonElement e : sp) max = Math.max(max, e.getAsInt());
                double top = max * 1.1;
                int n = sp.size();
                double prevY = 0;
                for (int px = 0; px < (int) (w - 6); px++) {
                    double f = px / (w - 6) * (n - 1);
                    int i = (int) Math.floor(f);
                    double v = sp.get(i).getAsInt() + (i + 1 < n ? (sp.get(i + 1).getAsInt() - sp.get(i).getAsInt()) * (f - i) : 0);
                    double py = y0 + h - 4 - v / top * (h - 12);
                    r.rect(x0 + 2 + px, py, 1, y0 + h - 3 - py, 0x2E7FD8FF);
                    double a = px == 0 ? py : prevY;
                    r.rect(x0 + 2 + px, Math.min(a, py), 1, Math.abs(a - py) + 1, VALUE);
                    prevY = py;
                }
                double ly = y0 + h - 4 - sp.get(n - 1).getAsInt() / top * (h - 12);
                r.rect(x0 + w - 5.5, ly - 1.5, 3, 3, 0xFFFFFFFF);
                drawFit(r, r.font(), str("graph.30"), x0 + w - 40, y0 + 2, 36, DIM, 2, 0.8F);
            }
        }

        private final class StatRow extends GuiElement<StatRow> implements BackgroundRender {
            private final int index;
            private final boolean mob;

            StatRow(@NotNull GuiParent<?> parent, int index, boolean mob) {
                super(parent);
                this.index = index;
                this.mob = mob;
                setEnabled(() -> running() && index < s.getAsJsonArray(mob ? "mr" : "cr").size());
                setTooltip(this::tip);
            }

            private JsonArray row() {
                return s.getAsJsonArray(mob ? "mr" : "cr").get(index).getAsJsonArray();
            }

            private List<Component> tip() {
                JsonArray a = row();
                if (mob) {
                    int v = a.get(1).getAsInt();
                    return List.of(Component.literal(typeName(a.get(0).getAsString())), tr(ChatFormatting.GRAY, "rate", v),
                            tr(ChatFormatting.GRAY, "share_of", Math.round(100.0 * v / Math.max(1, blockedNow()))));
                }
                int dx = a.get(0).getAsInt(), dz = a.get(1).getAsInt();
                return List.of(tr("chunk", s.get("cx").getAsInt() + dx, s.get("cz").getAsInt() + dz), Component.literal(biomeName(dx, dz)).withStyle(ChatFormatting.GRAY),
                        tr(ChatFormatting.GRAY, "chunk_click"));
            }

            @Override
            public boolean mouseClicked(double mx, double my, int button) {
                if (mob || !isMouseOver() || button != 0) return false;
                click();
                JsonArray a = row();
                int dx = a.get(0).getAsInt(), dz = a.get(1).getAsInt();
                tab = 0;
                marked = WardLogic.key(dx, dz);
                say("good", "msg.chunk_marked", s.get("cx").getAsInt() + dx, s.get("cz").getAsInt() + dz, a.get(2).getAsInt());
                return true;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                JsonArray a = row();
                double x = xMin(), y = yMin();
                Font font = r.font();
                if (mob) {
                    int v = a.get(1).getAsInt(), top = s.getAsJsonArray("mr").get(0).getAsJsonArray().get(1).getAsInt();
                    drawFit(r, font, typeName(a.get(0).getAsString()), x + 3, y + 1, 60, LIST_TEXT, 0);
                    r.rect(x + 64, y + 2, Math.max(1, v / (double) Math.max(1, top) * 40), 6, VALUE);
                    drawFit(r, font, Integer.toString(v), x + 106, y + 1, 23, LIST_TEXT, 2);
                } else {
                    if (isMouseOver()) r.rect(x, y, xSize(), ySize(), 0x30FFFFFF);
                    drawFit(r, font, (s.get("cx").getAsInt() + a.get(0).getAsInt()) + ", " + (s.get("cz").getAsInt() + a.get(1).getAsInt()), x + 3, y + 1, 66, LIST_TEXT, 0);
                    drawFit(r, font, str("per_min", a.get(2).getAsInt()), x + 70, y + 1, 58, VALUE, 2);
                }
            }
        }

        // ============================================================================================ Power page

        private List<WardLogic.Row> rows() {
            double units = s.get("units").getAsDouble() + (warded.size() - countIn(s.getAsJsonArray("w")));
            return WardLogic.costRows(tu, warded.size(), Math.max(1, units), opts(), loading() ? loadedSet.size() : 0);
        }

        private void buildPower(GuiElement<?> root) {
            GuiElement<?> page = page(root, () -> tab == 4);
            GuiRectangle f = new GuiRectangle(page).rectangle(LIST_BG, LIST_EDGE);
            place(f, page, 24, 36, 269, 112);
            f.setTooltip(() -> List.of(tr("ptable"), tr(ChatFormatting.GRAY, "ptable.info1"), tr(ChatFormatting.GRAY, "ptable.info2")));
            label(f, 4, 3, 150, () -> tr("col.item"), () -> DIM, 0);
            label(f, 150, 3, 55, () -> tr("col.rate"), () -> DIM, 2);
            label(f, 208, 3, 57, () -> Component.literal("OP/t"), () -> DIM, 2);
            for (int i = 0; i < 9; i++) {
                int row = i;
                Supplier<Boolean> has = () -> row < rows().size();
                label(f, 4, 14 + i * 10, 150, () -> has.get() ? tr("row." + rows().get(row).key()) : Component.empty(), () -> LIST_TEXT, 0).setEnabled(has);
                label(f, 150, 14 + i * 10, 55, () -> has.get() ? Component.literal(rateText(rows().get(row))) : Component.empty(), () -> GREY, 2).setEnabled(has);
                label(f, 208, 14 + i * 10, 57, () -> has.get() ? Component.literal(sn(rows().get(row).value())) : Component.empty(), () -> LIST_TEXT, 2).setEnabled(has);
            }
            place(new TotalLine(f), f, 0, 0, 269, 112);

            GuiRectangle b = TOOLKIT.shadedBorder(page).fill(Palette.Slot::fill);
            place(b, page, 24, 152, 130, 52);
            b.setTooltip(() -> List.of(tr("buffer"), tr(ChatFormatting.GRAY, "buffer.info1", tu.graceSeconds()), tr(ChatFormatting.GRAY, "buffer.info2"),
                    tr(ChatFormatting.GRAY, "buffer.info3", tu.restartPercent())));
            label(b, 3, 3, 124, () -> tr("buffer.s", secondsLeft(), tu.graceSeconds()), () -> Palette.Slot.text(), 0);
            label(b, 3, 13, 124, () -> Component.literal(sn(s.get("e").getAsLong()) + " / " + sn(s.get("m").getAsLong()) + " OP"), () -> GREY, 0);
            place(new BufferBar(b), b, 3, 25, 123, 7);
            label(b, 3, 37, 124, () -> tr("comparator", WardLogic.comparator(s.get("e").getAsLong(), s.get("m").getAsLong())), () -> GREY, 0);

            GuiRectangle n = TOOLKIT.shadedBorder(page).fill(Palette.Slot::fill);
            place(n, page, 158, 152, 135, 52);
            n.setTooltip(() -> List.of(tr("net"), tr(ChatFormatting.GRAY, "net.info1"), tr(ChatFormatting.GRAY, "net.info2")));
            label(n, 3, 3, 129, () -> tr("linked", s.get("links").getAsInt(), s.get("links").getAsInt() == 1 ? "" : "s"), () -> Palette.Slot.text(), 0);
            label(n, 3, 13, 129, () -> tr("net_in", sn(s.get("in").getAsLong())), () -> s.get("in").getAsLong() > 0 ? GREY : 0xFFFF6060, 0);
            label(n, 3, 25, 129, () -> tr("state." + st()).withStyle(ChatFormatting.BOLD), this::stateColour, 0);
            small(n, 3, 37, 129, () -> tr("integrations"), () -> GREY);
        }

        private String rateText(WardLogic.Row r) {
            return r.rate().equals("flat") ? str("flat") : r.rate();
        }

        private int stateColour() {
            return switch (st()) {
                case WardLogic.RUN -> 0xFF55E055;
                case WardLogic.LOW -> 0xFFFFC040;
                default -> 0xFFFF6060;
            };
        }

        private int secondsLeft() {
            return WardLogic.secondsLeft(s.get("e").getAsLong(), Math.max(1, s.get("draw").getAsLong()));
        }

        private final class TotalLine extends GuiElement<TotalLine> implements BackgroundRender {
            TotalLine(@NotNull GuiParent<?> parent) {
                super(parent);
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                int ty = 14 + Math.min(9, rows().size()) * 10 + 2;
                double x = xMin(), y = yMin();
                r.rect(x + 4, y + ty - 1, 261, 1, 0xFF555555);
                Font font = r.font();
                drawFit(r, font, Component.literal(str("total")).withStyle(ChatFormatting.BOLD), x + 4, y + ty + 1, 150, 0xFFFFFFFF, 0, 1F);
                drawFit(r, font, Component.literal(sn(cost()) + " OP/t").withStyle(ChatFormatting.BOLD), x + 150, y + ty + 1, 115, VALUE, 2, 1F);
            }
        }

        private final class BufferBar extends GuiElement<BufferBar> implements BackgroundRender {
            BufferBar(@NotNull GuiParent<?> parent) {
                super(parent);
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                double fill = s.get("m").getAsLong() <= 0 ? 0 : Math.min(1, s.get("e").getAsLong() / (double) s.get("m").getAsLong());
                r.borderRect(xMin(), yMin(), xSize(), ySize(), 1, 0xFF111111, 0xFF555555);
                r.rect(xMin() + 1, yMin() + 1, Math.round((xSize() - 2) * fill), ySize() - 2, fill < 0.5 ? 0xFFE0A040 : 0xFF55E055);
            }
        }

        // ============================================================================================ text

        private List<Component> barTip() {
            long e = s.get("e").getAsLong(), m = s.get("m").getAsLong(), d = s.get("draw").getAsLong();
            return List.of(tr("bar"), tr(ChatFormatting.GRAY, "bar.info1", sn(e), sn(m)), tr(ChatFormatting.GRAY, "bar.info2", secondsLeft(), sn(d)),
                    tr(ChatFormatting.GRAY, "bar.info3"));
        }

        private List<Component> infoTip() {
            return List.of(title(), tr(ChatFormatting.GRAY, "info.1"), tr(ChatFormatting.GRAY, "info.2", range(), 2 * range() + 1, 2 * range() + 1, budget(), loadCap()),
                    tr(ChatFormatting.GRAY, "info.3"), tr(ChatFormatting.GRAY, "info.4", tu.graceSeconds()));
        }

        private List<Component> redTip() {
            int r = s.get("red").getAsInt();
            return List.of(tr("red"), tr(ChatFormatting.YELLOW, "red." + r), tr(ChatFormatting.GRAY, "cycle.info"), tr(ChatFormatting.GRAY, "red.comparator"));
        }

        private List<Component> shareTip() {
            int v = s.get("share").getAsInt();
            return List.of(tr("share"), tr(ChatFormatting.YELLOW, "share." + v), tr(ChatFormatting.GRAY, "share.info1"), tr(ChatFormatting.GRAY, "share.info2"),
                    tr(ChatFormatting.GRAY, "share.info3"), tr(ChatFormatting.GRAY, "share.owner", s.get("owner").getAsString()));
        }

        private Component statusLine() {
            int ps = st();
            if (!loaded) return tr("loading");
            if (ps == WardLogic.LOW) return tr("sum.low", secondsLeft()).withColor(th("amber") & 0xFFFFFF);
            if (ps == WardLogic.DOWN) return tr("sum.down").withColor(th("bad") & 0xFFFFFF);
            if (flash != null && System.currentTimeMillis() < flashUntil) return flash;
            if (ps == WardLogic.OFF) return tr(s.get("red").getAsInt() == WardLogic.RS_NEED_SIGNAL ? "sum.off" : "sum.off2").withColor(th("bad") & 0xFFFFFF);
            if (s.get("refused").getAsInt() > 0) return tr("sum.cap", s.get("refused").getAsInt(), tu.serverLoadedCap()).withColor(th("amber") & 0xFFFFFF);
            return tr("sum.run", warded.size(), budget(), blockedNow()).withColor(th("good") & 0xFFFFFF);
        }

        private Component settingsLine() {
            List<String> w = new ArrayList<>();
            if (listMode() == WardLogic.LIST_ALLOW) w.add(str("w.allow_only"));
            else {
                if (has(WardLogic.HOSTILE)) w.add(str("w.hostile"));
                if (has(WardLogic.PASSIVE)) w.add(str("w.passive"));
                if (listMode() == WardLogic.LIST_DENY) w.add(str("w.deny"));
            }
            if (has(WardLogic.TP_LEAVE) || has(WardLogic.TP_ENTER)) w.add(str("w.tp"));
            if (has(WardLogic.GRIEF_PICK) || has(WardLogic.GRIEF_BLAST)) w.add(str("w.grief"));
            if (loading()) w.add(str("w.loaded_n", 1 + loadedSet.size()));
            w.add(str("share." + s.get("share").getAsInt()) + (s.get("lock").getAsBoolean() ? " " + str("w.locked") : ""));
            return Component.literal(String.join(" · ", w));
        }

        // ============================================================================================ actions

        private void preset(int p) {
            if (!editable()) return;
            s.addProperty("opts", WardLogic.applyPreset(opts(), p));
            s.addProperty("list", WardLogic.LIST_OFF);
            say("good", "msg.preset", str("preset." + PRESETS[p]), str("preset." + PRESETS[p] + ".info").toLowerCase(Locale.ROOT));
            JsonObject m = new JsonObject();
            m.addProperty("v", p);
            send("preset", m);
        }

        private void cycleRed(int d) {
            if (!editable()) return;
            int v = Math.floorMod(s.get("red").getAsInt() + d, 3);
            s.addProperty("red", v);
            say(v == 1 ? "bad" : "good", "msg.red", str("red." + v + ".short"));
            JsonObject m = new JsonObject();
            m.addProperty("d", d);
            send("red", m);
        }

        private void cycleShare(int d) {
            if (!editable()) return;
            int v = Math.floorMod(s.get("share").getAsInt() + d, 3);
            s.addProperty("share", v);
            say("good", "msg.share", str("share." + v));
            JsonObject m = new JsonObject();
            m.addProperty("d", d);
            send("share", m);
        }

        private void toggleLock() {
            if (!editable()) return;
            boolean v = !s.get("lock").getAsBoolean();
            s.addProperty("lock", v);
            say(v ? "good" : "bad", "msg.toggle", str("lock"), str(v ? "on_lower" : "off_lower"));
            send("lock");
        }

        // ============================================================================================ network + state

        void send(String action) {
            send(action, new JsonObject());
        }

        private void send(String action, JsonObject msg) {
            msg.addProperty("a", action);
            WardClient.send(pos, msg);
        }

        void receive(JsonObject msg) {
            if (msg.get("x").getAsInt() != pos.getX() || msg.get("y").getAsInt() != pos.getY() || msg.get("z").getAsInt() != pos.getZ()) return;
            if (dragging) return; // keep the local paint until the drag is sent
            s = msg;
            loaded = true;
            tu = tuning(msg.getAsJsonObject("tu"));
            warded.clear();
            JsonArray w = msg.getAsJsonArray("w");
            for (int i = 0; i + 1 < w.size(); i += 2) warded.add(WardLogic.key(w.get(i).getAsInt(), w.get(i + 1).getAsInt()));
            loadedSet.clear();
            JsonArray l = msg.getAsJsonArray("ld");
            for (int i = 0; i + 1 < l.size(); i += 2) loadedSet.add(WardLogic.key(l.get(i).getAsInt(), l.get(i + 1).getAsInt()));
            if (msg.has("map")) {
                vr = msg.get("vr").getAsInt();
                colours = Base64.getDecoder().decode(msg.get("map").getAsString());
                claims = Base64.getDecoder().decode(msg.get("cl").getAsString());
                biomes = Base64.getDecoder().decode(msg.get("bi").getAsString());
                claimNames = new ArrayList<>();
                for (JsonElement e : msg.getAsJsonArray("cn")) claimNames.add(e.getAsString());
                biomePalette = new ArrayList<>();
                for (JsonElement e : msg.getAsJsonArray("bp")) biomePalette.add(e.getAsString());
                ownClaim = msg.get("ot").getAsInt();
                mapLoaded = true;
            }
            if (msg.has("err")) say("bad", "msg." + msg.get("err").getAsString(), str("share." + msg.get("share").getAsInt()));
            refreshMobList();
        }

        private static WardLogic.Tuning tuning(JsonObject t) {
            return new WardLogic.Tuning(ints(t, "range"), ints(t, "budget"), ints(t, "loaded"), t.get("per").getAsLong(), ints(t, "pct")[0], ints(t, "pct")[1],
                    ints(t, "pct")[2], ints(t, "pct")[3], ints(t, "pct")[4], ints(t, "pct")[5], t.get("own").getAsLong(), t.get("extra").getAsLong(),
                    t.get("clear").getAsLong(), t.get("grace").getAsInt(), t.get("restart").getAsInt(), t.get("cap").getAsInt(), t.get("allowLoad").getAsBoolean(),
                    t.get("claims").getAsBoolean(), t.get("plock").getAsBoolean(), t.get("mult").getAsDouble());
        }

        private static int[] ints(JsonObject o, String k) {
            JsonArray a = o.getAsJsonArray(k);
            int[] v = new int[a.size()];
            for (int i = 0; i < v.length; i++) v[i] = a.get(i).getAsInt();
            return v;
        }

        private void tick() {
            if (!lastSearch.equals(searchText)) {
                lastSearch = searchText;
                say("good", searchText.isEmpty() ? "msg.filter_clear" : "msg.filter", searchText);
                refreshMobList();
            }
            if (dragging && !Minecraft.getInstance().mouseHandler.isLeftPressed() && !Minecraft.getInstance().mouseHandler.isRightPressed()) paintEnd();
        }

        // ============================================================================================ scaled text

        static void drawFit(GuiRender r, Font font, String text, double x, double y, double w, int colour, int align) {
            drawFit(r, font, Component.literal(text), x, y, w, colour, align, 1F);
        }

        static void drawFit(GuiRender r, Font font, String text, double x, double y, double w, int colour, int align, float base) {
            drawFit(r, font, Component.literal(text), x, y, w, colour, align, base);
        }

        /** Draw at {@code base} scale, shrinking further if needed so the whole text fits {@code w}; never cut. */
        static void drawFit(GuiRender r, Font font, Component text, double x, double y, double w, int colour, int align, float base) {
            int tw = font.width(text);
            if (tw == 0) return;
            float scale = (float) Math.min(base, w / tw);
            double dw = tw * scale;
            double dx = align == 2 ? x + w - dw : align == 1 ? x + (w - dw) / 2 : x;
            double dy = y + (9 - 9 * scale) / 2 * (base < 1 ? 0 : 1);
            var pose = r.pose();
            pose.pushPose();
            pose.translate(dx, dy, 0);
            pose.scale(scale, scale, 1);
            r.drawString(text, 0, 0, colour, false);
            pose.popPose();
        }

        /** A line of text that keeps its wording: scaled down to fit when Minecraft's font runs wider than the mockup's. */
        private static final class Label extends GuiElement<Label> implements BackgroundRender {
            private final Supplier<Component> text;
            private final IntSupplier colour;
            private final int align;
            private final float base;

            Label(@NotNull GuiParent<?> parent, Supplier<Component> text, IntSupplier colour, int align, float base) {
                super(parent);
                this.text = text;
                this.colour = colour;
                this.align = align;
                this.base = base;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                drawFit(r, r.font(), text.get(), xMin(), yMin(), xSize(), colour.getAsInt(), align, base);
            }
        }
    }
}

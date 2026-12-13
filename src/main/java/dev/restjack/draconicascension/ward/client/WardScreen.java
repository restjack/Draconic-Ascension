package dev.restjack.draconicascension.ward.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import static dev.restjack.draconicascension.gadget.client.GadgetView.good;
import dev.restjack.draconicascension.ScreenPlaceholders;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.team.TeamRules;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.ControlPanel;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Direction;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.SegmentStrip;
import org.lwjgl.glfw.GLFW;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardLogic;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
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
 * click, tooltips everywhere). 312 x 236, fits 320 x 240. Text is never scaled down: long lines wrap to a second line,
 * and only names from other mods can end in "..." (their row tooltip has the full name). State comes from WardNet as JSON;
 * every control changes the local copy at once.
 */
final class WardScreen extends DaScreen {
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
        if (++poll % 10 == 0) {
            // the Wards page polls its list; the map page re-reads other crystals (and terrain) every 10 s
            // #111: a map asked for too soon after the last one comes back without it; ask again until it arrives
            if (poll >= 200 && View.tab == 0 || !view.mapLoaded) {
                poll = 0;
                view.send("map");
            } else view.send(View.tab == 5 ? "wards" : "get");
        }
    }

    void receive(JsonObject msg) {
        view.receive(msg);
    }

    // ====================================================================================================== the GUI

    private static final class View implements GuiProvider {
        /** #487: the Control panel; the status line asks it first, so the status, the panel and the tab agree. */
        private ControlPanel control;
        private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.ward_crystal");
        /** The lang prefix of {@link #TOOLKIT}, with the dot. */
        private static final String P = "screen.draconicascension.ward_crystal.";
        private static final int W = 312, H = 236;
        private static final int MAP_X = 24, MAP_Y = 36, MAP_S = 166, BX = 194;
        // Mockup colours
        /** List colours come from {@code ListColours} (#177); these are the screen's own accents. */
        private static final int ROSE = 0xFFFF6FB0, LOADC = 0xFFFFB020, TEAM = 0xFF3FBF5A, OTHER = 0xFF4A8CFF, HEAT = 0xFFFF3A2A, AMBER_D = 0xFFFFC040;
        private static final String[] TABS = {"map", "spawns", "rules", "stats", "power", "wards", "players"};
        /** Other crystals' markers / arrows. */
        private static final int OTHER_CRYSTAL = 0xFFC890FF;
        private static final String[] TIER_IDS = {"drake", "wyvern", "draconic", "chaotic"};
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
        // Shared textures (only one Ward screen is open at a time): map terrain, map overlays, stats sparkline.
        private static final Layer TERRAIN = new Layer("ward_map"), OVERLAY = new Layer("ward_map_overlay"), SPARK = new Layer("ward_spark");
        private static byte[] terrainFrom;
        // Overlay texture inputs: ovVer counts changes to warded / loaded / claims / heat; the rest are compared per frame.
        private int ovVer, ovBuilt = -1, ovVr, ovRange;
        private boolean ovRun, ovClaims, ovHeat;
        private double ovX, ovY;
        // Sparkline texture inputs
        private JsonArray sparkFrom;
        private double sparkX, sparkY;
        // heat per chunk ("cr" rows) and their sum, built on receive
        private final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap heatAt = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
        private long heatTotal;
        // Power page rows, rebuilt when their inputs change
        private List<WardLogic.Row> rowsCache;
        private JsonObject rowsS;
        private int rowsW, rowsL, rowsO;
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
        private boolean searchFocused;
        private List<String> allMobs;
        // map zoom (1..3) and pan, in screen pixels of the zoomed map
        private int zoom = 1;
        private double panX, panY, panLastX, panLastY;
        private boolean panning;
        // other crystals in view ("oc"): chunk -> indexes; focus = the one the hover panel / Locate button is about
        private List<JsonObject> others = List.of();
        private final Map<Long, List<Integer>> otherAt = new HashMap<>();
        private int focus = -1;
        // Wards page
        private JsonObject wl;
        private GuiList<Integer> wardRows;
        private static boolean pastePattern;

        View(BlockPos pos) {
            this.pos = pos;
            var level = Minecraft.getInstance().level;
            s = placeholder(level != null && level.getBlockEntity(pos) instanceof WardCrystalTile t ? t.getTier() : 0, pos);
        }

        Component title() {
            var level = Minecraft.getInstance().level;
            return level == null ? Component.translatable("screen.draconicascension.ward_crystal") : level.getBlockState(pos).getBlock().getName();
        }

        /** The state shown until the server's first reply; it needs every key a hover or paint reads (cx / cz: hovering the map before the reply crashed). */
        private static JsonObject placeholder(int tier, BlockPos pos) {
            return ScreenPlaceholders.ward(tier, pos.getX(), pos.getZ());
        }

        // -------------------------------------------------------------------------------------- small helpers

        private static MutableComponent tr(String key, Object... args) {
            return TOOLKIT.translate(key, args);
        }

        private static MutableComponent tr(ChatFormatting f, String key, Object... args) {
            return TOOLKIT.translate(key, args).withStyle(f);
        }

        /** {@code tip} followed by its key hint lines (#104). */
        private static List<Component> withHints(List<Component> tip, KeyHints hints) {
            List<Component> out = new ArrayList<>(tip);
            out.addAll(ScreenKit.hints(hints));
            return out;
        }

        private static String str(String key, Object... args) {
            return tr(key, args).getString();
        }

        private int tier() {
            return s.get("t").getAsInt();
        }

        private String tierName() {
            return tierOf(s); // #181
        }

        /** #193: a crystal's tier word from its JSON ("t", "cr"): "Creative" for a Creative crystal. */
        private static String tierOf(JsonObject o) {
            return str(dev.restjack.draconicascension.ui.CreativeTier.tierKey("tier.", o.has("cr"), o.get("t").getAsInt()));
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

        /** Status colours per theme: good / bad / amber / dim. */
        private static int th(String which) {
            boolean d = BCConfig.darkMode;
            return switch (which) {
                case "good" -> d ? 0xFF55E055 : 0xFF0F6A14;
                case "bad" -> d ? 0xFFFF6060 : 0xFF9A1010;
                case "amber" -> d ? 0xFFFFC040 : 0xFF7A4A00;
                default -> ListColours.dim(); // #179: the shared grey (was 0xFF8A8A8A on dark)
            };
        }

        private static MutableComponent onOff(boolean on) {
            return StatusBox.word(tr(on ? "on" : "off"), StatusState.on(on));
        }

        private void say(Component c) {
            flash = c;
            flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS; // #160: the shared 2 s (was 5 s)
        }

        private void say(String kind, String key, Object... args) {
            int col = th(kind);
            say(tr(key, args).withColor(col & 0xFFFFFF));
        }

        private boolean editable() {
            if (!loaded) {
                say(ScreenKit.loading());
                return false;
            }
            if (s.get("edit").getAsBoolean()) return true;
            // issue #14: the shared refusal line, naming the owner's team when the team may edit, else the owner
            boolean team = s.get("share").getAsInt() == 1 && !s.get("lock").getAsBoolean();
            String who = s.get("owner").getAsString();
            say(team ? dev.restjack.draconicascension.team.TeamAccess.blocked(who) : dev.restjack.draconicascension.team.TeamAccess.blockedPersonal(who));
            return false;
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
            TOOLKIT.createHeading(root, gui.getGuiTitle(), true); // #211: title only (the draw moved to the status box)

            // #86 / #100: title only in the header; Redstone, Locate, Settings and Info in the side column (#211: flat)
            SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
            SidePanel.pair(settings, info);
            SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
            // #482: the shared Control tab (left click: the Control panel; right click: next mode)
            control = side.control(ControlPanel.create(RedstoneControl.STANDARD, () -> s.get("red").getAsInt(), this::cycleRed,
                    () -> ControlPanel.signalAt(pos)).info(() -> List.of(tr("red.comparator"))));
            // #111: Locate sits apart from the paint tools, in the side column; #211: on every page, so the column stays the same
            side.toggle(UiIcons.Client.getter(UiIcons.LOCATE), this::focusLit, this::locateTip, () -> locate(focusCrystal()), LocateButton.LIT_BG);
            side.settings(settings::isOpen, settings::toggle);
            side.info(info::isOpen, info::toggle);

            var bar = TOOLKIT.createEnergyBar(root, null);
            bar.bar().setEnergy(() -> s.get("e").getAsLong()).setCapacity(() -> Math.max(1L, s.get("m").getAsLong()));
            place(bar.container(), root, 5, 16, 14, 216);
            bar.container().setTooltip(this::barTip);
            bar.bar().setTooltip(this::barTip);

            // #211: text tabs across the top (the presets moved to Settings, the draw to the status box)
            tabs(root);

            buildMap(root);
            buildSpawns(root);
            buildRules(root);
            buildStats(root);
            buildPower(root);
            buildWards(root);
            buildPlayers(root);

            // #211: the soft status box, tinted by the state; line 1 the state, line 2 draw and chunks (#206: short, fits both fonts)
            StatusPanel status = place(new StatusPanel(root), root, 24, 208, 283, 24);
            status.setTooltip(() -> List.of(tr("status"), statusLine(), secondLine(), settingsLine(), tr(ChatFormatting.GRAY, "status.info1"),
                    tr(ChatFormatting.GRAY, "status.info2")));

            // last: the Settings and Info windows lie over everything
            control.attach(this::say); // #482: over the page, under the other windows
            GuiElement<?> sb = settings.attach(TOOLKIT, root, 230, SidePanel.TITLE + SETTINGS_H + 4, this::say);
            buildSettings(sb);
            // #272: the tier's numbers in a stats card under the text; sized to its parts
            // #208: its top edge cut the Wards list's header row in half; it covers the row instead
            info.stats(this::infoStats).guide("ward_crystal").keepWhole(WARDS_HEADER).info(TOOLKIT, root, 240, 0, () -> infoTip().subList(1, infoTip().size()), () -> Palette.BG.text(), this::say);

            gui.onTick(this::tick);
            send("map");
        }

        /** Height of the Settings window's rows. */
        private static final int SETTINGS_H = 167;
        /** #208: the Wards list's header row (y {@link #WARDS_HEADER_Y}, 9 px), first and last pixel: Info's top edge never cuts it. */
        private static final int WARDS_HEADER_Y = 36;
        private static final int[] WARDS_HEADER = {WARDS_HEADER_Y, WARDS_HEADER_Y + 8};

        /** #211: the seven pages as flat text tabs; the open one is filled with a line under it. */
        private void tabs(GuiElement<?> root) {
            Font font = dev.restjack.draconicascension.ui.UiFont.current(); // the pixel font is the wider one: sized for it
            int words = 0;
            for (String t : TABS) words += font.width(tr("tab." + t));
            int pad = Math.max(4, Math.min(10, (W - 29 - 2 * (TABS.length - 1) - words) / TABS.length)), x = 24;
            for (int i = 0; i < TABS.length; i++) {
                int t = i, w = font.width(tr("tab." + TABS[t])) + pad;
                GuiButton tab = FlatButton.tab(root, () -> tr("tab." + TABS[t]), () -> FlatButton.ON).setToggleMode(() -> View.tab == t)
                        .onPress(() -> {
                            View.tab = t; // #211: no "page" message: the lit tab shows the page (status line 1 is the state)
                            if (t == 5) send("wards");
                        })
                        .setTooltip(() -> List.of(tr("tab." + TABS[t]), tr(ChatFormatting.GRAY, "tab." + TABS[t] + ".info")));
                place(tab, root, x, 17, w, 15);
                x += w + 2;
            }
        }

        /** #211: the flat Settings window: clipboard, presets, look, permissions. */
        private void buildSettings(GuiElement<?> sb) {
            int w = 222;
            // copy / paste (#86: from the Wards page): settings and the ward pattern between your crystals
            SidePanel.flatHeading(sb, 0, 0, w, Component.translatable("ui.draconicascension.side.clipboard"));
            action(sb, 0, 13, UiIcons.COPY.sprite(), this::copy, () -> List.of(tr("copy"), tr(ChatFormatting.GRAY, "copy.info1"), tr(ChatFormatting.GRAY, "copy.info2")));
            action(sb, 18, 13, UiIcons.PASTE.sprite(), this::paste, () -> List.of(tr("paste"), tr(ChatFormatting.GRAY, "paste.info1"),
                    tr(ChatFormatting.YELLOW, pastePattern ? "paste.with" : "paste.without"), tr(ChatFormatting.GRAY, "paste.info2")));
            switchRow(sb, 40, 13, w - 40, () -> pastePattern, () -> {
                pastePattern = !pastePattern;
                say(pastePattern ? "good" : "amber", "msg.pattern", str(pastePattern ? "on_lower" : "off_lower"));
            }, () -> tr("pattern"), () -> List.of(tr("pattern"), onOff(pastePattern), tr(ChatFormatting.GRAY, "pattern.info1"), tr(ChatFormatting.GRAY, "pattern.info2")));
            twoLine(sb, 0, 31, w, this::clipLine, () -> s.has("clip") ? Palette.BG.text() : th("dim"))
                    .setTooltip(() -> List.of(tr("clip"), tr(ChatFormatting.GRAY, "clip.info")));
            // #211: the presets (were on the main page's top row) and Reset, as worded buttons
            SidePanel.flatHeading(sb, 0, 52, w, tr("presets"));
            for (int i = 0; i < 3; i++) {
                int p = i;
                GuiButton b = FlatButton.create(sb, () -> tr("preset." + PRESETS[p])).setToggleMode(() -> WardLogic.presetIs(opts(), listMode(), p))
                        .onPress(() -> preset(p))
                        .setTooltip(() -> List.of(tr("preset", str("preset." + PRESETS[p])), tr(ChatFormatting.GRAY, "preset." + PRESETS[p] + ".info"),
                                tr(ChatFormatting.GRAY, "preset.click")));
                place(b, sb, i * 56, 65, 54, 16);
            }
            place(FlatButton.create(sb, () -> tr("reset.short")).onPress(this::resetAll)
                    .setTooltip(() -> List.of(tr("reset"), tr(ChatFormatting.GRAY, "reset.info1"), tr(ChatFormatting.GRAY, "reset.info2"))), sb, 168, 65, 54, 16);
            SidePanel.flatHeading(sb, 0, 86, w, Component.translatable("ui.draconicascension.side.look"));
            SidePanel.flatThemeRow(sb, 0, 99, this::say);
            SidePanel.flatHeading(sb, 0, 120, w, Component.translatable("ui.draconicascension.side.permissions"));
            // #211: the scope is a pick-one strip. #252: the shared Scope words, Public / Team / Personal; Public is greyed
            // (anyone may already look, and no ward lets anyone change it)
            label(sb, 0, 137, 48, () -> tr("scope"), () -> Palette.BG.text(), 0).setTooltip(() -> scopeTip(scope()));
            List<Supplier<Component>> shares = new ArrayList<>();
            for (TeamRules.Scope sc : SCOPE_STRIP) shares.add(() -> Component.translatable(sc.key()));
            SegmentStrip share = new SegmentStrip(sb, shares, () -> SCOPE_STRIP.indexOf(scope()), m -> {
                if (SCOPE_STRIP.get(m) != scope()) pickScope(SCOPE_STRIP.get(m));
            }, m -> scopeTip(SCOPE_STRIP.get(m))).usable(m -> SCOPE_STRIP.get(m) != TeamRules.Scope.PUBLIC);
            place(share, sb, 52, 133, Math.min(w - 52, SegmentStrip.width(dev.restjack.draconicascension.ui.UiFont.current(), shares)), 15);
            switchRow(sb, 0, 151, w, () -> s.get("lock").getAsBoolean(), this::toggleLock, () -> tr("lock"),
                    () -> List.of(tr("lock"), onOff(s.get("lock").getAsBoolean()), tr(ChatFormatting.GRAY, "lock.info1"), tr(ChatFormatting.GRAY, "lock.info2")));
        }

        private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
            e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                    .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
            return e;
        }

        /** "ward_crystal/x" by default, or a full path under textures/gui/ (a shared {@link UiIcons} sprite). */
        private static Supplier<Material> icon(Supplier<String> name) {
            return () -> {
                String n = name.get();
                return FieldCrystalClient.TEX.get(n.contains("/") ? n : "ward_crystal/" + n);
            };
        }

        private static void click() {
            UiSounds.Client.click();
        }

        /** #211: a 16 px flat icon toggle: filled blue with the icon while on, the plain button fill while off. */
        private GuiButton toggle(GuiElement<?> parent, double x, double y, Supplier<String> icon, Supplier<Boolean> state, Runnable press, Supplier<List<Component>> tip) {
            GuiButton button = FlatButton.icon(parent, icon(icon)).onPress(press).setToggleMode(state);
            button.setTooltip(tip);
            place(button, parent, x, y, 16, 16);
            return button;
        }

        /** #211: an on / off switch with its name on the right ({@code w} for both), 16 px high. */
        private GuiButton switchRow(GuiElement<?> parent, double x, double y, double w, Supplier<Boolean> state, Runnable press,
                                    Supplier<Component> name, Supplier<List<Component>> tip) {
            GuiButton b = FlatButton.switchButton(parent).onPress(press).setToggleMode(state).setTooltip(tip);
            place(b, parent, x, y + 3, FlatButton.SWITCH_W, FlatButton.SWITCH_H);
            label(parent, x + FlatButton.SWITCH_W + 4, y + 4, w - FlatButton.SWITCH_W - 4, name, () -> Palette.BG.text(), 0).setTooltip(tip);
            return b;
        }

        /** Plain flat icon button whose icon shows the mode: click = next, right-click = back. */
        private GuiButton cycle(GuiElement<?> parent, double x, double y, Supplier<String> icon, Runnable next, Runnable back, Supplier<List<Component>> tip) {
            GuiButton b = FlatButton.icon(parent, icon(icon)).setTooltip(tip).onPress(next, GuiButton.LEFT_CLICK).onPress(back, GuiButton.RIGHT_CLICK);
            place(b, parent, x, y, 16, 16);
            return b;
        }

        /** Plain flat icon action button (fill, clear). */
        private GuiButton action(GuiElement<?> parent, double x, double y, String icon, Runnable press, Supplier<List<Component>> tip) {
            GuiButton b = FlatButton.icon(parent, icon(() -> icon)).setTooltip(tip).onPress(press, GuiButton.LEFT_CLICK).onPress(press, GuiButton.RIGHT_CLICK);
            place(b, parent, x, y, 16, 16);
            return b;
        }

        /** A text line at full size (align 0 left, 1 centre, 2 right); see {@link #drawFit}. */
        private Label label(GuiElement<?> parent, double x, double y, double w, Supplier<Component> text, IntSupplier colour, int align) {
            return place(new Label(parent, text, colour, align, 1F), parent, x, y, w, 9);
        }

        /** One or two lines in an 18 px slot: a single line sits in the middle, a long one wraps. */
        private Wrap twoLine(GuiElement<?> parent, double x, double y, double w, Supplier<Component> text, IntSupplier colour) {
            return place(new Wrap(parent, () -> List.of(text.get()), colour, 9), parent, x, y, w, 18).centre();
        }

        private Label plain(GuiElement<?> parent, double x, double y, double w, String key, Object... args) {
            return label(parent, x, y, w, () -> tr(key, args), () -> Palette.BG.text(), 0);
        }

        // ============================================================================================ Map page

        private void buildMap(GuiElement<?> root) {
            Supplier<Boolean> on = () -> tab == 0;
            GuiElement<?> page = page(root, on);
            place(new MapView(page), page, MAP_X - 0, MAP_Y, MAP_S, MAP_S);

            GuiElement<?> box = FlatButton.box(page); // #211: the flat box
            place(box, page, BX, 36, 99, 40);
            box.setTooltip(() -> List.of(tr("limits"), tr(ChatFormatting.GRAY, "limits.reach", range(), 2 * range() + 1, 2 * range() + 1),
                    tr(ChatFormatting.GRAY, "limits.max", budget(), loadCap()), tr(ChatFormatting.GRAY, "limits.server", tu.serverLoadedCap(), s.get("srv").getAsInt())));
            label(box, 3, 2, 93, () -> tr("chunks", warded.size(), budget()), () -> warded.size() >= budget() ? ListColours.on(AMBER_D) : ListColours.text(), 0);
            label(box, 3, 11, 93, () -> tr("reach", range(), 2 * range() + 1, 2 * range() + 1), ListColours::text, 0);
            label(box, 3, 20, 93, () -> loading() ? tr("loaded", loadedSet.size(), loadCap()) : tr("loading_off"), () -> loading() ? ListColours.text() : ListColours.dim(), 0);
            label(box, 3, 29, 93, () -> tr("server", s.get("srv").getAsInt(), tu.serverLoadedCap()), ListColours::dim, 0);

            // #211: the paint tools are a pick-one: a strip with words (Load greyed while chunk loading is off)
            List<Supplier<Component>> tools = List.of(() -> tr("tool.ward.short"), () -> tr("tool.load.short"), () -> tr("tool.erase.short"));
            SegmentStrip tools0 = new SegmentStrip(page, tools, () -> tool, t -> {
                tool = t;
                say("good", "msg.tool", str("tool." + TOOLS[t]).toLowerCase(Locale.ROOT));
            }, t -> {
                List<Component> l = new ArrayList<>(List.of(tr("tool." + TOOLS[t]), tr(ChatFormatting.GRAY, "tool." + TOOLS[t] + ".info")));
                if (t == 1 && !loading()) l.add(tr(ChatFormatting.RED, "tool.load.needs"));
                // #176: the mouse keys as key hints, not prose in the description
                KeyHints h = KeyHints.of().click(P + "tool.hint.click");
                if (t == 2) h.rightClick(P + "tool.hint.right");
                return withHints(l, h.drag(P + "tool.hint.drag"));
            }).usable(t -> t != 1 || loading());
            place(tools0, page, BX, 80, 99, 15);
            action(page, BX, 98, "fill", this::fill, () -> List.of(tr("fill"), tr(ChatFormatting.GRAY, "fill.info1"), tr(ChatFormatting.GRAY, "fill.info2")));
            action(page, BX + 17, 98, UiIcons.CLEAR.sprite(), this::clearMap, () -> withHints(List.of(tr("clear")),
                    KeyHints.of().click(P + "clear.info1").rightClick(P + "clear.info2")));
            // #211: the view switches beside the actions (a gap between the two groups)
            optToggle(page, BX + 56, 98, "claims", WardLogic.OV_CLAIMS, "ov_claims", null);
            optToggle(page, BX + 73, 98, "heat", WardLogic.OV_HEAT, "ov_heat", null);
            optToggle(page, BX + 90, 98, "anchor", WardLogic.LOADING, "loading", null);
            action(page, BX + 34, 98, "zoom_reset", this::resetZoom, () -> {
                List<Component> l = withHints(List.of(tr("zoom"), tr(ChatFormatting.YELLOW, "zoom.now", zoom)), KeyHints.of().scroll(P + "zoom.hint_map"));
                l.add(tr(ChatFormatting.DARK_GRAY, "zoom.hint_pan")); // #176: middle-drag has no key hint; same line as the map's
                return l;
            });

            int[] sw = {ROSE, LOADC, TEAM, OTHER, HEAT};
            String[] lg = {"legend.warded", "legend.loaded", "legend.team", "legend.other", "legend.heat"};
            for (int i = 0; i < 5; i++) {
                int c = sw[i];
                place(new GuiRectangle(page).rectangle(c, FlatButton.darker(c)), page, BX, 120 + i * 10, 7, 7); // #211: no black outline
                plain(page, BX + 10, 119 + i * 10, 89, lg[i]);
            }
            GuiElement<?> hb = FlatButton.box(page);
            place(hb, page, BX, 171, 99, 33);
            // the hovered chunk's first lines, wrapped; the map tooltip has all of them
            place(new Wrap(hb, this::hoverLines, ListColours::dim, 9.5), hb, 3, 2, 92, 28);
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
            if (flag == WardLogic.OXYGEN || flag == WardLogic.FOOD) {
                l.add(2, tr(ChatFormatting.YELLOW, flag == WardLogic.OXYGEN ? "opt.oxygen.cost" : "opt.food.cost",
                        NumberFormat.shortNum(life().get(flag == WardLogic.OXYGEN ? "oxyop" : "foodop").getAsLong())));
                if (!lifeAllowed(flag)) l.add(tr(ChatFormatting.RED, "cfg_off"));
            }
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
            if ((flag == WardLogic.OXYGEN || flag == WardLogic.FOOD) && !lifeAllowed(flag) && !has(flag)) {
                say("bad", flag == WardLogic.OXYGEN ? "msg.oxy_off_cfg" : "msg.food_off_cfg");
                return;
            }
            int o = opts() ^ flag;
            s.addProperty("opts", o);
            boolean now = WardLogic.has(o, flag);
            if (flag == WardLogic.LOADING && !now) {
                loadedSet.clear();
                ovVer++;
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

        /** Chunk under the mouse; zoom / pan undone first, so painting, erasing and hover all hit the cell drawn there. */
        private long cellAt(double mx, double my, double x0, double y0) {
            double lx = (mx - x0 + panX) / zoom, ly = (my - y0 + panY) / zoom;
            return WardLogic.cellAt(lx, ly, cell(), ox(), vr);
        }

        // ---------------------------------------------------------------- zoom + pan

        private void clampPan() {
            double max = MAP_S * (zoom - 1);
            panX = Math.max(0, Math.min(max, panX));
            panY = Math.max(0, Math.min(max, panY));
        }

        /** Wheel: 1x / 2x / 3x, the point under the cursor stays put. */
        private void zoomAt(double mx, double my, double x0, double y0, int step) {
            int z = WardLogic.clamp(zoom + step, 1, 3);
            if (z == zoom) {
                say("amber", z == 3 ? "msg.zoom_max" : "msg.zoom_min");
                return;
            }
            double lx = (mx - x0 + panX) / zoom, ly = (my - y0 + panY) / zoom;
            zoom = z;
            panX = lx * zoom - (mx - x0);
            panY = ly * zoom - (my - y0);
            clampPan();
            say("good", "msg.zoom", zoom);
        }

        private void resetZoom() {
            if (zoom == 1) {
                say("amber", "msg.zoom_already");
                return;
            }
            zoom = 1;
            panX = panY = 0;
            say("good", "msg.zoom_reset");
        }

        private void pan(double dx, double dy) {
            panX += dx;
            panY += dy;
            clampPan();
        }

        // ---------------------------------------------------------------- other crystals

        private boolean mine(JsonObject o) {
            return o.get("mine").getAsBoolean();
        }

        private static BlockPos posOf(JsonObject o) {
            return new BlockPos(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt());
        }

        private static String at(JsonObject o) {
            return o.get("x").getAsInt() + ", " + o.get("y").getAsInt() + ", " + o.get("z").getAsInt();
        }

        private static String stateWord(int st) {
            return str("ostate." + WardLogic.clamp(st, 0, 3));
        }

        /** #243: the Wards list's short state word ("Low" for Low power) with the state's icon in front, so it fits its column. */
        private static String stateWordShort(int st) {
            return StatusBox.prefixed(str("ostate.short." + WardLogic.clamp(st, 0, 3)), WardLogic.statusState(st, false));
        }

        /** "Draconic Ward Crystal at 120, 64, -30", or "another team's ward" (no position for other teams). */
        private String otherName(JsonObject o) {
            return mine(o) ? str("other.named", tierOf(o), at(o)) : str("other.private");
        }

        private JsonObject focusCrystal() {
            return focus >= 0 && focus < others.size() ? others.get(focus) : null;
        }

        private boolean focusLit() {
            JsonObject o = focusCrystal();
            return o != null && mine(o) && LocateButton.isOn(posOf(o));
        }

        private boolean lit(JsonObject o) {
            return o.has("x") && LocateButton.isOn(posOf(o));
        }

        /** Locate a crystal (shared Locate, #91: 30 s, outline through walls + a line from this crystal, waypoint in chat), or stop. */
        private void locate(JsonObject o) {
            if (o == null) {
                say("amber", "msg.locate_none");
                return;
            }
            if (!o.has("x")) {
                say("bad", "msg.locate_private");
                return;
            }
            BlockPos p = posOf(o);
            if (p.equals(pos)) {
                say("amber", "msg.locate_self");
                return;
            }
            int t = Math.max(0, Math.min(TIER_IDS.length - 1, o.get("t").getAsInt()));
            say(LocateButton.click(pos, p, Component.translatable(dev.restjack.draconicascension.ui.CreativeTier.blockKey(o.has("cr"), TIER_IDS[t], "ward_crystal")))); // #193
        }

        private List<Component> locateTip() {
            JsonObject o = focusCrystal();
            Component which = o == null ? tr(ChatFormatting.YELLOW, "locate.none")
                    : !mine(o) ? tr(ChatFormatting.RED, "locate.private")
                    : Component.literal(otherName(o)).withStyle(ChatFormatting.LIGHT_PURPLE);
            return LocateButton.tooltip(focusLit(), which);
        }

        /** Hover lines for the other crystals covering a chunk: name + state, then position + owner (same team only). */
        private void otherLines(long k, List<Component> l) {
            for (int i : otherAt.getOrDefault(k, List.of())) {
                JsonObject o = others.get(i);
                if (!mine(o)) {
                    l.add(tr(ChatFormatting.LIGHT_PURPLE, "other.team_ward"));
                    continue;
                }
                l.add(tr(ChatFormatting.LIGHT_PURPLE, "other.line1", tierOf(o), stateWord(o.get("st").getAsInt())));
                l.add(tr(ChatFormatting.GRAY, "other.line2", at(o), o.get("o").getAsString()));
            }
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
            return heatAt.get(WardLogic.key(dx, dz));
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
            otherLines(k, l);
            l.add(Component.literal(biomeName(dx, dz)).withStyle(ChatFormatting.GRAY));
            if (!WardLogic.inRange(dx, dz, range())) l.add(tr(ChatFormatting.RED, "out_of_range"));
            if (warded.contains(k)) l.add(running() ? tr(ChatFormatting.GREEN, "warded_rate", NumberFormat.decimal(heat(dx, dz)))
                    : tr(ChatFormatting.RED, "warded_down"));
            else l.add(tr(ChatFormatting.GRAY, "not_warded"));
            if (dx == 0 && dz == 0) l.add(tr(ChatFormatting.YELLOW, loading() ? "crystal_here_loaded" : "crystal_here"));
            if (loadedSet.contains(k)) l.add(tr(ChatFormatting.YELLOW, "kept_loaded", NumberFormat.full(tu.scaled(tu.extraChunkLoad()))));
            int c = claimAt(dx, dz) & 0x7F;
            if (c > 0 && c < claimNames.size()) l.add(tr(ChatFormatting.GRAY, c == ownClaim ? "claim_yours" : "claim_other", claimNames.get(c)));
            if (otherWard(dx, dz)) l.add(tr(ChatFormatting.GRAY, tu.allowOverlap() ? "other_ward" : "other_ward_no"));
            return l;
        }

        /** Hover box lines, in the mockup's colours: first line white, then green / red / purple / light grey. */
        private List<Component> hoverLines() {
            List<Component> l = hover == Long.MIN_VALUE ? withHints(List.of(tr("hover.1")), KeyHints.of().rightClick(P + "hover.3").drag(P + "hover.2")) : chunkLines(hover);
            List<Component> out = new ArrayList<>();
            for (int i = 0; i < l.size(); i++) out.add(l.get(i).copy().withColor(hoverColour(l.get(i), i) & 0xFFFFFF));
            return out;
        }

        private int hoverColour(Component c, int line) {
            // #111: on the list box, so the list colours (the light theme's box is light grey)
            if (line == 0) return ListColours.text();
            if (hover == Long.MIN_VALUE) return ListColours.dim();
            var col = c.getStyle().getColor();
            if (col == null) return ListColours.dim();
            int v = col.getValue();
            if (v == 0x55FF55) return th("good");
            if (v == 0xFF5555) return th("bad");
            if (v == 0xFF55FF) return ListColours.on(OTHER_CRYSTAL);
            return ListColours.dim();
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
                say("bad", dev.restjack.draconicascension.ui.Plural.key("msg.out_of_range", range()), tn, range(), 2 * range() + 1, 2 * range() + 1);
                return;
            }
            if (claimKind(dx, dz) == 2 && dragAdd && dragTool != 2 && tu.respectClaims()) {
                say("bad", "msg.other_claim", claimNames.get(claimAt(dx, dz) & 0x7F));
                return;
            }
            switch (dragTool) {
                case 0 -> {
                    if (dragAdd) {
                        var r = WardLogic.canWard(tu, tier(), dx, dz, warded.size(), warded.contains(k), false, otherAt.containsKey(k));
                        if (r == WardLogic.Paint.OTHER_WARD) {
                            say("bad", "msg.other_ward", otherName(others.get(otherAt.get(k).get(0))));
                            return;
                        }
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
                        case OWN_CHUNK -> say("bad", "msg.own_load", NumberFormat.full(tu.scaled(tu.ownChunkLoad())));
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
            ovVer++;
            if (!ok) return;
            dragCount++;
            dragCells.add(dx);
            dragCells.add(dz);
            String word = str(dragTool == 1 ? (dragAdd ? "w.loaded" : "w.unloaded") : dragTool == 2 || !dragAdd ? "w.removed" : "w.warded");
            boolean minus = dragTool == 2 || !dragAdd;
            say(minus ? "amber" : "good", "msg.painted", word, dragCount, dragCount > 1 ? "s" : "", warded.size(), budget(), loadedSet.size(), loadCap(), NumberFormat.shortNum(cost()));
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
                    if (!warded.contains(k) && !(tu.respectClaims() && claimKind(dx, dz) == 2) && !(!tu.allowOverlap() && otherAt.containsKey(k))) cand.add(new long[]{(long) dx * dx + (long) dz * dz, k});
                }
            cand.sort(Comparator.comparingLong(v -> v[0]));
            ovVer++;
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
            ovVer++;
            say("amber", "msg.cleared");
            send("clear");
        }

        /** FTB-Chunks style map: terrain, claims, wards, heat, loaded stripes, range square, crystal marker. */
        private final class MapView extends GuiElement<MapView> implements BackgroundRender {
            MapView(@NotNull GuiParent<?> parent) {
                super(parent);
                setTooltip(() -> {
                    if (hover == Long.MIN_VALUE) return List.of();
                    List<Component> l = new ArrayList<>(chunkLines(hover));
                    // #111: what each mouse key does here, with the selected tool's name
                    KeyHints h = switch (tool) {
                        case 1 -> KeyHints.of().click(P + "hint.tool.load");
                        case 2 -> KeyHints.of().click(P + "hint.tool.erase");
                        default -> KeyHints.of().click(P + "hint.tool.ward");
                    };
                    l.addAll(ScreenKit.hints(h.rightClick(P + "hover.3").scroll(P + "zoom.hint").drag(P + "hover.2")));
                    if (zoom > 1) l.add(tr(ChatFormatting.DARK_GRAY, "zoom.hint_pan"));
                    return l;
                });
                setTooltipDelay(2);
            }

            @Override
            public boolean mouseClicked(double mx, double my, int button) {
                if (!isMouseOver()) return false;
                if (!loaded) {
                    click();
                    say(ScreenKit.loading());
                    return true;
                }
                if (button == 2) {
                    click();
                    if (zoom == 1) say("amber", "msg.pan_needs_zoom");
                    else {
                        panning = true;
                        panLastX = mx;
                        panLastY = my;
                        say("good", "msg.panning");
                    }
                    return true;
                }
                if (button != 0 && button != 1) return false;
                long k = cellAt(mx, my, xMin(), yMin());
                click();
                if (k == WardLogic.NO_CELL) {
                    // #111: the map's margin, outside any chunk, says so instead of doing nothing
                    say("amber", "msg.map_margin");
                    return true;
                }
                paintStart(k, button);
                return true;
            }

            @Override
            public void mouseMoved(double mx, double my) {
                if (panning) {
                    pan(panLastX - mx, panLastY - my);
                    panLastX = mx;
                    panLastY = my;
                }
                long k = isMouseOver() ? cellAt(mx, my, xMin(), yMin()) : Long.MIN_VALUE;
                hover = k;
                if (k != Long.MIN_VALUE) {
                    List<Integer> at = otherAt.get(k);
                    if (at != null) focus = at.stream().filter(i -> mine(others.get(i))).findFirst().orElse(at.get(0));
                }
                if (dragging && k != Long.MIN_VALUE && k != dragLast) {
                    dragLast = k;
                    paint(k);
                }
            }

            @Override
            public boolean mouseReleased(double mx, double my, int button) {
                if (button == 2) panning = false;
                paintEnd();
                return false;
            }

            @Override
            public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
                if (!isMouseOver() || scrollY == 0) return false;
                zoomAt(mx, my, xMin(), yMin(), scrollY > 0 ? 1 : -1);
                return true;
            }

            @Override
            public boolean keyPressed(int key, int scancode, int modifiers) {
                if (tab != 0 || zoom == 1) return false;
                double step = MAP_S / 8.0;
                switch (key) {
                    case GLFW.GLFW_KEY_LEFT -> pan(-step, 0);
                    case GLFW.GLFW_KEY_RIGHT -> pan(step, 0);
                    case GLFW.GLFW_KEY_UP -> pan(0, -step);
                    case GLFW.GLFW_KEY_DOWN -> pan(0, step);
                    default -> {
                        return false;
                    }
                }
                return true;
            }

            /**
             * Terrain as one texture: rebuilt only when the server sends a new map. Drawing it as 4 x 4 rectangles per
             * chunk (thousands of draw states every frame) dropped the game to ~13 fps on larger crystals.
             */
            private void terrain(GuiRender r, int sp, int x, int y, int size) {
                if (terrainFrom != colours) {
                    var img = TERRAIN.image(sp, sp);
                    for (int j = 0; j < sp; j++)
                        for (int i = 0; i < sp; i++) {
                            int packed = colours[j * sp + i] & 0xFF;
                            img.setPixel(i, j, packed == 0 ? 0xFF2A2A2A : 0xFF000000 | MapColor.getColorFromPackedId(packed));
                        }
                    TERRAIN.upload();
                    terrainFrom = colours;
                }
                TERRAIN.draw(r, x, y, size, size);
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                double x0 = xMin(), y0 = yMin();
                int n = n(), c = cell(), ox = ox();
                r.rect(x0, y0, MAP_S, MAP_S, 0xFF101010);
                r.pushScissorRect(x0, y0, MAP_S, MAP_S);
                // zoom: everything below is drawn in unzoomed map coordinates, scaled about the map corner and shifted by the pan
                var pose = r.pose();
                pose.pushPose();
                pose.translate(x0 - panX, y0 - panY, 0);
                pose.scale(zoom, zoom, 1);
                pose.translate(-x0, -y0, 0);
                // terrain: 4 x 4 samples per chunk
                int sp = n * 4;
                if (colours.length == sp * sp) terrain(r, sp, (int) (x0 + ox), (int) (y0 + ox), n * c);
                // claims, wards, heat, loaded stripes, edges, grid, range square: one texture, redrawn only when they change
                boolean run = running(), claimsOn = has(WardLogic.OV_CLAIMS), heatOn = has(WardLogic.OV_HEAT);
                int rg = range();
                if (ovBuilt != ovVer || ovX != x0 || ovY != y0 || ovVr != vr || ovRun != run || ovClaims != claimsOn || ovHeat != heatOn || ovRange != rg) {
                    ovBuilt = ovVer;
                    ovX = x0;
                    ovY = y0;
                    ovVr = vr;
                    ovRun = run;
                    ovClaims = claimsOn;
                    ovHeat = heatOn;
                    ovRange = rg;
                    overlay(OVERLAY.begin((int) x0, (int) y0, MAP_S + 1, MAP_S + 1), x0, y0, run, claimsOn, heatOn, rg);
                    OVERLAY.upload();
                }
                OVERLAY.draw(r, (int) x0, (int) y0, MAP_S + 1, MAP_S + 1);
                // crystal: diamond at its block position, black outline
                double cx = x0 + ox + vr * c, cy = y0 + ox + vr * c;
                double bx = cx + (s.get("bx").getAsInt() + 0.5) / 16 * c, by = cy + (s.get("bz").getAsInt() + 0.5) / 16 * c, rr = Math.max(2.2, c / 9.0);
                diamond(r, bx, by, rr + 1, 0xFF000000);
                diamond(r, bx, by, rr, ROSE);
                if (loading()) r.rect(cx + 1, cy + 1, Math.max(2, c / 7.0), Math.max(2, c / 7.0), LOADC);
                // other crystals of your team: their diamond where it sits; off the visible part an edge arrow (below)
                List<double[]> offView = new ArrayList<>();
                for (JsonObject o : others) {
                    if (!mine(o)) continue;
                    int x = o.get("x").getAsInt(), z = o.get("z").getAsInt();
                    double lx = ox + ((x >> 4) - s.get("cx").getAsInt() + vr) * c + ((x & 15) + 0.5) / 16 * c;
                    double ly = ox + ((z >> 4) - s.get("cz").getAsInt() + vr) * c + ((z & 15) + 0.5) / 16 * c;
                    double sx = lx * zoom - panX, sy = ly * zoom - panY;
                    int col = WardLogic.pays(o.get("st").getAsInt()) ? OTHER_CRYSTAL : 0xFF9A9A9A;
                    if (sx >= 0 && sy >= 0 && sx < MAP_S && sy < MAP_S) {
                        diamond(r, x0 + lx, y0 + ly, rr + 1, lit(o) ? 0xFFFFFFFF : 0xFF000000);
                        diamond(r, x0 + lx, y0 + ly, rr, col);
                    } else offView.add(new double[]{sx, sy, col});
                }
                long hl = hover != Long.MIN_VALUE ? hover : marked;
                if (hl != Long.MIN_VALUE) {
                    double hx = x0 + ox + (WardLogic.dx(hl) + vr) * c, hy = y0 + ox + (WardLogic.dz(hl) + vr) * c;
                    r.borderRect(hx, hy, c, c, 1.0, 0, 0xFFFFFFFF);
                }
                pose.popPose();
                double mid = MAP_S / 2.0;
                for (double[] a : offView) {
                    double dx = a[0] - mid, dy = a[1] - mid, len = Math.hypot(dx, dy);
                    if (len < 1) continue;
                    double ux = dx / len, uy = dy / len, t = Math.min((mid - 6) / Math.max(1e-6, Math.abs(dx)), (mid - 6) / Math.max(1e-6, Math.abs(dy)));
                    double px = x0 + mid + dx * t, py = y0 + mid + dy * t;
                    arrow(r, px, py, ux, uy, 4.6, 0xFF000000);
                    arrow(r, px, py, ux, uy, 3.6, (int) a[2]);
                }
                if (zoom > 1) {
                    // "2x" corner label and the mini outline of the part in view
                    String zl = zoom + "x";
                    r.rect(x0 + MAP_S - r.font().width(zl) - 5, y0 + 1, r.font().width(zl) + 4, 10, 0xB0000000);
                    r.drawString(zl, x0 + MAP_S - r.font().width(zl) - 3, y0 + 2, 0xFFFFFFFF, false);
                    double m = 28, mx = x0 + MAP_S - m - 2, my = y0 + MAP_S - m - 2;
                    r.borderRect(mx, my, m, m, 1, 0xA0000000, 0xFF8A8A8A);
                    double w = m / zoom;
                    r.borderRect(mx + panX / (MAP_S * zoom) * m, my + panY / (MAP_S * zoom) * m, w, w, 1, 0x40FFFFFF, 0xFFFFFFFF);
                }
                if (!mapLoaded) r.drawString(str("map_loading"), x0 + 4, y0 + 4, 0xFFFFFFFF, true);
                r.popScissor();
            }

            /** The overlay layers, drawn into the cached texture with the same rects (and pixel snapping) as on screen. */
            private void overlay(Layer r, double x0, double y0, boolean run, boolean claimsOn, boolean heatOn, int rg) {
                int n = n(), c = cell(), ox = ox(), side = n * c;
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
                double rx = x0 + ox + (vr - rg) * c, ry = y0 + ox + (vr - rg) * c, rs = (2 * rg + 1) * c;
                dashed(r, rx + 0.5, ry + 0.5, rs - 1, rs - 1, 0xFFFFFFFF);
            }

            /**
             * Small filled triangle pointing along (ux, uy), centred near (px, py): base 0.7 size behind, tip 1 size ahead,
             * base half width 0.8 size. Drawn as 1 px strips across the turned axis (was ~150 one-pixel dots, whose half
             * pixel overhang the 0.5 margin keeps).
             */
            private void arrow(GuiRender r, double px, double py, double ux, double uy, double size, int colour) {
                float a = (float) Math.atan2(uy, ux);
                double from = -size * 0.7 - 0.5, len = size * 1.7 + 1, half = size * 0.8;
                int k = (int) Math.ceil(len);
                for (int i = 0; i < k; i++) {
                    double hw = half * (1 - (i + 0.5) / k) + 0.5;
                    turned(r, px, py, a, from + i * len / k, -hw, len / k, hw * 2, colour);
                }
            }

            private void edges(Layer r, double x0, double y0, CellTest in, int colour, double lw) {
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

            private void dashed(Layer r, double x, double y, double w, double h, int colour) {
                for (double d = 0; d < w; d += 5) r.rect(x + d, y, Math.min(3, w - d), 1, colour);
                for (double d = 0; d < w; d += 5) r.rect(x + d, y + h - 1, Math.min(3, w - d), 1, colour);
                for (double d = 0; d < h; d += 5) r.rect(x, y + d, 1, Math.min(3, h - d), colour);
                for (double d = 0; d < h; d += 5) r.rect(x + w - 1, y + d, 1, Math.min(3, h - d), colour);
            }

            private void stripes(Layer r, double x, double y, int c, int colour) {
                double step = Math.max(3, c / 4.0), w = Math.max(1.0, c / 12.0);
                for (double sOff = -c; sOff < c; sOff += step)
                    for (int t = 0; t < c; t++) {
                        double px = x + sOff + t;
                        if (px >= x && px < x + c) r.rect(px, y + t, w, 1, colour);
                    }
            }

            /** Diamond of radius rr (centre to corner): one square turned 45 degrees. */
            private void diamond(GuiRender r, double cx, double cy, double rr, int colour) {
                double h = rr / Math.sqrt(2);
                turned(r, cx, cy, (float) (Math.PI / 4), -h, -h, h * 2, h * 2, colour);
            }
        }

        /**
         * One rect of any size in a frame turned by {@code a} radians about (cx, cy). The size comes from the pose, so
         * GuiRender's whole-pixel rounding of rect corners does not touch it.
         */
        private static void turned(GuiRender r, double cx, double cy, float a, double x, double y, double w, double h, int colour) {
            if (w <= 0 || h <= 0) return;
            var pose = r.pose();
            pose.pushPose();
            pose.translate(cx, cy, 0);
            pose.mulPose(com.mojang.math.Axis.ZP.rotation(a));
            pose.translate(x, y, 0);
            pose.scale((float) w, (float) h, 1);
            r.rect(0, 0, 1, 1, colour);
            pose.popPose();
        }

        /**
         * A cached GUI picture: drawn once in software with the same rects (corners cast to int, colours alpha blended,
         * same order) GuiRender would draw every frame, uploaded to a texture and then drawn with one blit per frame.
         */
        private static final class Layer {
            private final Identifier id;
            private net.minecraft.client.renderer.texture.DynamicTexture tex;
            // premultiplied RGBA canvas; (ox, oy) = the GUI pixel at its top left
            private float[] px = new float[0];
            private int w, h, ox, oy;

            Layer(String path) {
                id = Identifier.fromNamespaceAndPath("draconicascension", "dynamic/" + path);
            }

            /** The texture's image, a new texture when the size changed (registering it closes the old one). */
            com.mojang.blaze3d.platform.NativeImage image(int width, int height) {
                var img = tex == null ? null : tex.getPixels();
                if (img == null || img.getWidth() != width || img.getHeight() != height) {
                    tex = new net.minecraft.client.renderer.texture.DynamicTexture(() -> "draconicascension " + id.getPath(), width, height, false);
                    Minecraft.getInstance().getTextureManager().register(id, tex);
                }
                return tex.getPixels();
            }

            /** Start a clear canvas of width x height GUI pixels with GUI pixel (x, y) at its top left. */
            Layer begin(int x, int y, int width, int height) {
                ox = x;
                oy = y;
                w = width;
                h = height;
                if (px.length < w * h * 4) px = new float[w * h * 4];
                else java.util.Arrays.fill(px, 0, w * h * 4, 0F);
                return this;
            }

            /** Same as {@link GuiRender#rect(double, double, double, double, int)} (screen coordinates). */
            void rect(double x, double y, double width, double height, int argb) {
                double x1 = x + width, y1 = y + height;
                int l = Math.max(0, (int) Math.min(x, x1) - ox), r = Math.min(w, (int) Math.max(x, x1) - ox);
                int t = Math.max(0, (int) Math.min(y, y1) - oy), b = Math.min(h, (int) Math.max(y, y1) - oy);
                float a = (argb >>> 24) / 255F, keep = 1 - a;
                float cr = (argb >> 16 & 255) / 255F * a, cg = (argb >> 8 & 255) / 255F * a, cb = (argb & 255) / 255F * a;
                for (int j = t; j < b; j++)
                    for (int i = l; i < r; i++) {
                        int o = (j * w + i) * 4;
                        px[o] = cr + px[o] * keep;
                        px[o + 1] = cg + px[o + 1] * keep;
                        px[o + 2] = cb + px[o + 2] * keep;
                        px[o + 3] = a + px[o + 3] * keep;
                    }
            }

            /** Canvas (from {@link #begin}) to the texture. */
            void upload() {
                if (w > 0 && px.length >= w * h * 4) {
                    var img = image(w, h);
                    for (int j = 0; j < h; j++)
                        for (int i = 0; i < w; i++) {
                            int o = (j * w + i) * 4;
                            float a = px[o + 3];
                            img.setPixel(i, j, a <= 0 ? 0 : Math.round(a * 255) << 24 | channel(px[o], a) << 16 | channel(px[o + 1], a) << 8 | channel(px[o + 2], a));
                        }
                }
                tex.upload();
            }

            private static int channel(float premultiplied, float a) {
                return Math.min(255, Math.round(premultiplied / a * 255));
            }

            /** One blit at (x, y), width x height GUI pixels, under the current pose (zoom / pan live in r.pose()). */
            void draw(GuiRender r, int x, int y, int width, int height) {
                if (tex == null) return;
                r.flush(); // own strata, so the GUI renderer keeps painter order between this blit and the rects around it
                var g = r.guiGraphicsWrapper();
                var m = r.pose().last().pose();
                g.pose().pushMatrix();
                try {
                    g.pose().mul(new org.joml.Matrix3x2f(m.m00(), m.m01(), m.m10(), m.m11(), m.m30(), m.m31()));
                    g.blit(id, x, y, x + width, y + height, 0F, 1F, 0F, 1F);
                } finally {
                    g.pose().popMatrix();
                }
                r.flush();
            }
        }

        @FunctionalInterface
        private interface CellTest {
            boolean test(int dx, int dz);
        }

        // ============================================================================================ Spawns page

        /** #206: mob list rows; the list box is a whole number of them tall. */
        private static final int MOB_ROW = 12, MOB_ROWS = 9;
        /** #280: room the numbers column leaves at the row's right for the scroll bar inside the frame. */
        private static final int MOB_BAR_ROOM = 4;

        private void buildSpawns(GuiElement<?> root) {
            GuiElement<?> page = page(root, () -> tab == 1);
            // #211: the filters as worded switches (were four unlabelled icons), the list mode as a strip
            Font font = dev.restjack.draconicascension.ui.UiFont.current();
            String[] keys = {"hostile", "passive", "spawners"};
            int[] flags = {WardLogic.HOSTILE, WardLogic.PASSIVE, WardLogic.SPAWNERS};
            double x = 24;
            for (int i = 0; i < 3; i++) {
                int f = flags[i];
                String k = keys[i], sur = f == WardLogic.PASSIVE ? "+" + tu.passivePct() + "%" : null;
                int w = FlatButton.SWITCH_W + 4 + font.width(tr("spawn." + k));
                switchRow(page, x, 36, w, () -> has(f), () -> toggleOpt(f, k, sur), () -> tr("spawn." + k), () -> optTip(f, k, sur));
                x += w + 6;
            }
            List<Supplier<Component>> modes = List.of(() -> tr("list.word.0"), () -> tr("list.word.1"), () -> tr("list.word.2"));
            int sw = SegmentStrip.width(font, modes);
            SegmentStrip list = new SegmentStrip(page, modes, this::listMode, m -> {
                int d = m - listMode();
                if (d != 0) cycleList(d);
            }, m -> List.of(tr("list"), tr(ChatFormatting.YELLOW, "list." + m + ".long"), spawnSummary().copy().withStyle(ChatFormatting.GRAY)));
            place(list, page, 24, 56, sw, 15);

            // the search field heads the name column
            var field = FlatButton.field(TOOLKIT, page, () -> tr("search")); // #211: the flat field, its hint readable
            place(field.container(), page, 24, 74, 120, 14);
            search = field.field().setMaxLength(40);
            search.setTextState(TextState.create(() -> searchText, v -> searchText = v));
            field.container().setTooltip(() -> List.of(tr("search.tip"), tr(ChatFormatting.GRAY, "search.info1"), tr(ChatFormatting.GRAY, "search.info2")));

            // #211: the egg slot is a clear flat slot with a "+" and a label that says what to do
            Supplier<List<Component>> eggTip = () -> List.of(tr("egg"), tr(ChatFormatting.GRAY, "egg.info1", str(listMode() == WardLogic.LIST_ALLOW ? "allow" : "deny")),
                    tr(ChatFormatting.GRAY, "egg.info2"), tr(ChatFormatting.GRAY, "egg.info3"));
            double ex = 24 + sw + 8;
            EggSlot slot = place(new EggSlot(page), page, ex, 54, 18, 18);
            slot.setTooltip(eggTip);
            twoLine(page, ex + 22, 54, 293 - ex - 22, () -> tr("egg.label"), () -> Palette.BG.text()).setTooltip(eggTip);

            plain(page, 150, 78, 50, "col.type");
            label(page, 210, 78, 72 - MOB_BAR_ROOM, () -> tr("col.blocked"), () -> Palette.BG.text(), 2);

            GuiElement<?> frame = FlatButton.box(page);
            place(frame, page, 24, 90, 259, 2 + MOB_ROW * MOB_ROWS); // #206: whole rows, no half row at the bottom
            mobList = new GuiList<String>(frame).setDisplayBuilder((parent, id) -> new MobRow(parent, id)).setItemSpacing(0);
            Constraints.bind(mobList, frame, 1);
            place(new Wrap(frame, () -> List.of(tr("no_match", searchText)), ListColours::dim, 9), frame, 4, 6, 250, 18).setEnabled(() -> mobList.getList().isEmpty());
            // #280: the flat bar inside the list frame at its right edge (as the Rift Tank's list, #259); it sat 7 px right
            // of the frame, by the side buttons
            var scroll = FlatButton.scrollBar(page, Axis.Y);
            place(scroll.container(), page, 24 + 259 - 5, 90, 4, 2 + MOB_ROW * MOB_ROWS);
            scroll.slider().setSliderState(mobList.scrollState()).setScrollableElement(mobList);
        }

        private Component spawnSummary() {
            if (listMode() == WardLogic.LIST_ALLOW) {
                int n = s.getAsJsonArray("mobs").size();
                return tr(dev.restjack.draconicascension.ui.Plural.key("sum.allow", n), n);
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
                constrain(HEIGHT, literal(MOB_ROW));
                setTooltip(() -> List.of(Component.literal(typeName(id)), Component.literal(groupName(id)).withStyle(ChatFormatting.GRAY),
                        blockedHere(id) ? tr(ChatFormatting.RED, "blocked_here") : tr(ChatFormatting.GREEN, "allowed_here"),
                        listMode() == WardLogic.LIST_OFF ? tr(ChatFormatting.GRAY, "list_off_tip") : tr(ChatFormatting.GRAY, inList(id) ? "untick" : "tick")));
                setTooltipDelay(5);
            }

            @Override
            public boolean mouseClicked(double mx, double my, int button) {
                if (!isMouseOver() || button != 0) return false;
                click();
                tickMob(id); // before the first data this only says "loading" (editable())
                return true;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                double x = xMin(), y = yMin(), right = xMax();
                if (isMouseOver()) r.rect(x, y, xSize(), ySize(), ListColours.hover());
                boolean ticked = inList(id);
                int mode = listMode();
                // #211: the flat tick box (greyed while the list is off); the column head says Allow or Mob
                FlatButton.checkBox(r, x + 3, y + 1.5, 9, ticked, isMouseOver(), mode != WardLogic.LIST_OFF);
                EntityType<?> t = type(id);
                if (t != null) SpawnEggItem.byId(t).ifPresent(h -> r.renderItem(new ItemStack(h.value()), x + 15, y + 2, 8));
                Font font = r.font();
                drawFit(r, font, typeName(id), x + 26, y + 2, 98, ListColours.text(), 0);
                drawFit(r, font, groupName(id), x + 126, y + 2, 58, ListColours.dim(), 0);
                double rate = running() && blockedHere(id) ? mobRate(id) : 0;
                drawFit(r, font, rate > 0 ? NumberFormat.decimal(rate) : "—", x + 186, y + 2, right - x - 190 - MOB_BAR_ROOM, rate > 0 ? ListColours.value() : ListColours.dim(), 2);
            }
        }

        private final class EggSlot extends GuiElement<EggSlot> implements BackgroundRender {
            EggSlot(@NotNull GuiParent<?> parent) {
                super(parent);
            }

            @Override
            public boolean mouseClicked(double mx, double my, int button) {
                if (!isMouseOver() || button != 0) return false;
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
                FlatButton.slot(r, x, y); // #211: the flat slot
                var player = Minecraft.getInstance().player;
                ItemStack held = player == null ? ItemStack.EMPTY : player.getMainHandItem();
                if (SpawnEggItem.getType(held) != null) r.renderItem(held, x + 1, y + 1, 16);
                else r.drawString("+", x + 9 - r.font().width("+") / 2.0, y + 5, ListColours.dim(), false); // empty: a "+" says it takes something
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
            // #211: each rule has an on / off switch (the icon toggles did not read as switches)
            RuleLine line = (icon, flag, key, sur) -> {
                switchRow(page, 24, y[0], 226, () -> has(flag), () -> toggleOpt(flag, key, sur.get()), () -> tr("opt." + key), () -> optTip(flag, key, sur.get()));
                label(page, 252, y[0] + 4, 41, () -> sur.get().isEmpty() ? Component.empty() : Component.literal(sur.get().startsWith("+") ? sur.get() : str(sur.get())), () -> th("dim"), 2);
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
            // #133: the warning goes to the owner; the small team switch on the same row also sends it to the team
            optToggle(page, 276, y[0], UiIcons.SCOPE_TEAM.sprite(), WardLogic.WARN_TEAM, "warn_team", "free");
            line.add("warn", WardLogic.WARN, "warn", () -> "");
        }

        @FunctionalInterface
        private interface RuleLine {
            void add(String icon, int flag, String key, Supplier<String> surcharge);
        }

        // ============================================================================================ Stats page

        private long blockedNow() {
            return running() ? heatTotal : 0;
        }

        private void buildStats(GuiElement<?> root) {
            GuiElement<?> page = page(root, () -> tab == 3);
            GuiElement<?> big = FlatButton.box(page); // #211: flat boxes
            place(big, page, 24, 36, 90, 40);
            big.setTooltip(() -> List.of(tr("big"), tr(ChatFormatting.GRAY, "big.info1"), tr(ChatFormatting.GRAY, "big.info2")));
            label(big, 3, 3, 84, () -> tr("big.label"), ListColours::text, 0);
            place(new Label(big, () -> Component.literal(Long.toString(blockedNow())), () -> ListColours.value(), 0, 1.75F), big, 3, 12, 84, 16);
            label(big, 3, 30, 84, () -> tr("since", NumberFormat.shortNum(s.get("total").getAsLong())), ListColours::dim, 0);

            GuiElement<?> graph = FlatButton.box(page);
            place(graph, page, 118, 36, 175, 40);
            graph.setTooltip(() -> List.of(tr("graph"), tr(ChatFormatting.GRAY, "graph.info1"), tr(ChatFormatting.GRAY, "graph.info2")));
            Constraints.bind(new Spark(graph), graph);

            plain(page, 24, 80, 132, "by_mob");
            plain(page, 160, 80, 133, "by_chunk");
            GuiElement<?> fm = FlatButton.box(page), fc = FlatButton.box(page);
            place(fm, page, 24, 90, 132, 114);
            place(fc, page, 160, 90, 133, 114);
            label(fm, 4, 6, 124, () -> tr(running() ? "nothing_yet" : "not_running"), ListColours::dim, 0).setEnabled(() -> s.getAsJsonArray("mr").isEmpty() || !running());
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
                // the graph changes only with a new "spark" array (or when the window moves): drawn into a texture then
                int tw = (int) w + 1, th = (int) h + 1;
                if (sparkFrom != sp || sparkX != x0 || sparkY != y0 || SPARK.w != tw || SPARK.h != th) {
                    sparkFrom = sp;
                    sparkX = x0;
                    sparkY = y0;
                    graph(SPARK.begin((int) x0, (int) y0, tw, th), sp, x0, y0, w, h);
                    SPARK.upload();
                }
                SPARK.draw(r, (int) x0, (int) y0, tw, th);
                drawFit(r, r.font(), str("graph.30"), x0 + w - 40, y0 + 2, 36, ListColours.dim(), 2, 1F);
            }

            private void graph(Layer r, JsonArray sp, double x0, double y0, double w, double h) {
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
                    r.rect(x0 + 2 + px, Math.min(a, py), 1, Math.abs(a - py) + 1, ListColours.value());
                    prevY = py;
                }
                double ly = y0 + h - 4 - sp.get(n - 1).getAsInt() / top * (h - 12);
                r.rect(x0 + w - 5.5, ly - 1.5, 3, 3, 0xFFFFFFFF);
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
                    drawFit(r, font, typeName(a.get(0).getAsString()), x + 3, y + 1, 60, ListColours.text(), 0);
                    r.rect(x + 64, y + 2, Math.max(1, v / (double) Math.max(1, top) * 40), 6, ListColours.value());
                    drawFit(r, font, Integer.toString(v), x + 106, y + 1, 23, ListColours.text(), 2);
                } else {
                    if (isMouseOver()) r.rect(x, y, xSize(), ySize(), ListColours.hover());
                    drawFit(r, font, (s.get("cx").getAsInt() + a.get(0).getAsInt()) + ", " + (s.get("cz").getAsInt() + a.get(1).getAsInt()), x + 3, y + 1, 78, ListColours.text(), 0);
                    drawFit(r, font, str("per_min", a.get(2).getAsInt()), x + 82, y + 1, 46, ListColours.value(), 2);
                }
            }
        }

        // ============================================================================================ Power page

        /** Cost rows; ~55 lookups a frame, so rebuilt only when a new state arrives or the chunk counts / options change. */
        private List<WardLogic.Row> rows() {
            int o = opts();
            if (rowsCache == null || rowsS != s || rowsW != warded.size() || rowsL != loadedSet.size() || rowsO != o) {
                rowsS = s;
                rowsW = warded.size();
                rowsL = loadedSet.size();
                rowsO = o;
                double units = s.get("units").getAsDouble() + (warded.size() - countIn(s.getAsJsonArray("w")));
                rowsCache = WardLogic.costRows(tu, warded.size(), Math.max(1, units), o, loading() ? loadedSet.size() : 0);
            }
            return rowsCache;
        }

        private void buildPower(GuiElement<?> root) {
            GuiElement<?> page = page(root, () -> tab == 4);
            GuiElement<?> f = FlatButton.box(page);
            place(f, page, 24, 36, 269, 112);
            f.setTooltip(() -> List.of(tr("ptable"), tr(ChatFormatting.GRAY, "ptable.info1"), tr(ChatFormatting.GRAY, "ptable.info2")));
            label(f, 4, 3, 130, () -> tr("col.item"), ListColours::dim, 0);
            label(f, 136, 3, 69, () -> tr("col.rate"), ListColours::dim, 2);
            label(f, 208, 3, 57, () -> Component.literal(NumberFormat.rateUnit()), ListColours::dim, 2);
            for (int i = 0; i < 9; i++) {
                int row = i;
                Supplier<Boolean> has = () -> row < rows().size();
                label(f, 4, 14 + i * 10, 130, () -> has.get() ? tr("row." + rows().get(row).key()) : Component.empty(), ListColours::text, 0).setEnabled(has);
                label(f, 136, 14 + i * 10, 69, () -> has.get() ? Component.literal(rateText(rows().get(row))) : Component.empty(), ListColours::dim, 2).setEnabled(has);
                label(f, 208, 14 + i * 10, 57, () -> has.get() ? Component.literal(NumberFormat.shortNum(rows().get(row).value())) : Component.empty(), ListColours::text, 2).setEnabled(has);
            }
            place(new TotalLine(f), f, 0, 0, 269, 112);

            GuiElement<?> b = FlatButton.box(page);
            place(b, page, 24, 152, 130, 52);
            b.setTooltip(() -> List.of(tr("buffer"), tr(ChatFormatting.GRAY, "buffer.info1", NumberFormat.duration(tu.graceSeconds())), tr(ChatFormatting.GRAY, "buffer.info2"),
                    tr(ChatFormatting.GRAY, "buffer.info3", tu.restartPercent())));
            label(b, 3, 3, 124, () -> tr("buffer.s", NumberFormat.duration(secondsLeft()), NumberFormat.duration(tu.graceSeconds())), ListColours::text, 0);
            label(b, 3, 13, 124, () -> Component.literal(NumberFormat.shortNum(s.get("e").getAsLong()) + " / " + NumberFormat.op(s.get("m").getAsLong())), ListColours::dim, 0);
            place(new BufferBar(b), b, 3, 25, 123, 7);
            label(b, 3, 37, 124, () -> tr("comparator", WardLogic.comparator(s.get("e").getAsLong(), s.get("m").getAsLong())), ListColours::dim, 0);

            GuiElement<?> n = FlatButton.box(page);
            place(n, page, 158, 152, 135, 52);
            n.setTooltip(() -> List.of(tr("net"), tr(ChatFormatting.GRAY, "net.info1"), tr(ChatFormatting.GRAY, "net.info2")));
            label(n, 3, 3, 129, () -> tr(dev.restjack.draconicascension.ui.Plural.key("linked", s.get("links").getAsInt()), s.get("links").getAsInt()), ListColours::text, 0);
            label(n, 3, 13, 129, () -> tr("net_in", NumberFormat.shortNum(s.get("in").getAsLong())), () -> s.get("in").getAsLong() > 0 ? ListColours.dim() : ListColours.on(0xFFFF6060), 0);
            // #111: no bold (smears in the smooth font); #243: the state's icon in front, in its colour for the list box
            label(n, 3, 25, 129, () -> Component.literal(StatusBox.prefixed(str("state." + st()), runState())), () -> StatusBox.onList(runState()), 0);
            label(n, 3, 37, 129, () -> tr("integrations"), ListColours::dim, 0);
        }

        private String rateText(WardLogic.Row r) {
            return r.rate().equals("flat") ? str("flat") : r.rate();
        }

        /** #243: the run state as a status state (Running = working, Low power = waiting, No power / Off = stopped). */
        private StatusState runState() {
            return WardLogic.statusState(st(), false);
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
                r.rect(x + 4, y + ty - 1, 261, 1, ListColours.edge());
                Font font = r.font();
                // #111: no bold (it smears in the smooth font) and the list colours (white was lost on the light theme)
                drawFit(r, font, Component.literal(str("total")), x + 4, y + ty + 1, 150, ListColours.text(), 0, 1F);
                drawFit(r, font, Component.literal(NumberFormat.opt(cost())), x + 150, y + ty + 1, 115, ListColours.value(), 2, 1F);
            }
        }

        private final class BufferBar extends GuiElement<BufferBar> implements BackgroundRender {
            BufferBar(@NotNull GuiParent<?> parent) {
                super(parent);
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                double fill = s.get("m").getAsLong() <= 0 ? 0 : Math.min(1, s.get("e").getAsLong() / (double) s.get("m").getAsLong());
                FlatButton.track(r, xMin(), yMin(), xSize(), ySize()); // #211: the flat level bar
                if (fill > 0) r.rect(xMin() + 1, yMin() + 1, Math.max(1, Math.round((xSize() - 2) * fill)), ySize() - 2, fill < 0.5 ? 0xFFE0A040 : 0xFF46B35A);
            }
        }

        // ============================================================================================ Wards page (1.3.0)

        private void buildWards(GuiElement<?> root) {
            GuiElement<?> page = page(root, () -> tab == 5);
            // #86: copy / paste / pattern / reset moved to the Settings window; the list starts at the top

            // columns match WardRow (row x = frame x + 1 = 25); #276: WardColumns keeps them apart
            String[] cols = {"wcol.pos", "wcol.tier", "wcol.chunks", "wcol.draw", "wcol.state"};
            for (int i = 0; i < cols.length; i++) {
                int c = i;
                label(page, WardColumns.headerX(c), WARDS_HEADER_Y, WardColumns.w(c), () -> tr(cols[c]), () -> Palette.BG.text(), WardColumns.right(c) ? 2 : 0);
            }
            GuiElement<?> frame = FlatButton.box(page);
            place(frame, page, WardColumns.FRAME_X, 46, WardColumns.FRAME_W, 2 + 12 * 11); // whole rows (#206 style)
            frame.setTooltip(() -> List.of(tr("wlist"), tr(ChatFormatting.GRAY, "wlist.info1"), tr(ChatFormatting.GRAY, "wlist.info2")));
            wardRows = new GuiList<Integer>(frame).setDisplayBuilder((parent, i) -> new WardRow(parent, i)).setItemSpacing(0);
            Constraints.bind(wardRows, frame, 1);
            label(frame, 4, 6, 250, () -> tr(wl == null ? "loading" : "wlist.none"), ListColours::dim, 0).setEnabled(() -> wardRows.getList().isEmpty());
            // #283: the flat bar inside the list frame at its right edge, as Ward Spawns (#280); it sat right of the frame
            var scroll = FlatButton.scrollBar(page, Axis.Y);
            place(scroll.container(), page, WardColumns.BAR_X, 46, WardColumns.BAR_W, 2 + 12 * 11);
            scroll.slider().setSliderState(wardRows.scrollState()).setScrollableElement(wardRows);

            label(page, 24, 183, 200, this::totalsLine, () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("wtotal"), tr(ChatFormatting.GRAY, "wtotal.info")));
            label(page, 226, 183, 67, () -> tr("overlaps", wl == null ? 0 : wl.get("ov").getAsInt()),
                    () -> wl != null && wl.get("ov").getAsInt() > 0 ? th("amber") : th("good"), 2)
                    .setTooltip(() -> List.of(tr("overlaps.tip"), tr(ChatFormatting.GRAY, "overlaps.info1"), tr(ChatFormatting.GRAY, "overlaps.info2")));
            label(page, 24, 195, 269, () -> tr("wlist.foot"), () -> th("dim"), 0);
        }

        private JsonArray wardArray() {
            return wl == null ? new JsonArray() : wl.getAsJsonArray("l");
        }

        private void refreshWardRows() {
            if (wardRows == null) return;
            int n = wardArray().size();
            if (wardRows.getList().size() == n) return;
            wardRows.getList().clear();
            for (int i = 0; i < n; i++) wardRows.getList().add(i);
            wardRows.markDirty();
        }

        private Component clipLine() {
            if (!s.has("clip")) return tr("clip.empty");
            JsonObject c = s.getAsJsonObject("clip");
            return tr("clip.has", c.get("n").getAsInt(), tierOf(c), at(c));
        }

        private Component totalsLine() {
            JsonArray a = wardArray();
            int chunks = 0;
            long draw = 0;
            for (JsonElement e : a) {
                chunks += e.getAsJsonObject().get("n").getAsInt();
                draw += e.getAsJsonObject().get("d").getAsLong();
            }
            return tr(dev.restjack.draconicascension.ui.Plural.key("wtotals", a.size()), a.size(), chunks, NumberFormat.shortNum(draw));
        }

        private void copy() {
            if (!loaded) {
                say(ScreenKit.loading());
                return;
            }
            say("good", "msg.copied", warded.size());
            send("copy");
        }

        private void paste() {
            if (!loaded) {
                say(ScreenKit.loading());
                return;
            }
            if (!s.has("clip")) {
                say("bad", "msg.clip_empty");
                return;
            }
            if (!editable()) return;
            say("good", pastePattern ? "msg.pasting_pattern" : "msg.pasting");
            JsonObject m = new JsonObject();
            m.addProperty("pattern", pastePattern);
            send("paste", m);
        }

        private void resetAll() {
            if (!editable()) return;
            say("amber", "msg.reset_done");
            send("reset");
        }

        /** One crystal: [eye] position · tier · chunks used / budget · OP/t · status. Click = Locate (30 s). */
        private final class WardRow extends GuiElement<WardRow> implements BackgroundRender {
            private final int index;

            WardRow(@NotNull GuiParent<?> parent, int index) {
                super(parent);
                this.index = index;
                constrain(HEIGHT, literal(12)); // #211: a little roomier
                setTooltip(this::tip);
                setTooltipDelay(5);
            }

            private JsonObject row() {
                JsonArray a = wardArray();
                return index < a.size() ? a.get(index).getAsJsonObject() : null;
            }

            private List<Component> tip() {
                JsonObject o = row();
                if (o == null) return List.of();
                List<Component> l = new ArrayList<>();
                l.add(tr(ChatFormatting.LIGHT_PURPLE, "other.named", tierOf(o), at(o)));
                l.add(tr(ChatFormatting.GRAY, "wrow.owner", o.get("o").getAsString()));
                l.add(tr(ChatFormatting.GRAY, "wrow.use", o.get("n").getAsInt(), o.get("b").getAsInt(), NumberFormat.shortNum(o.get("d").getAsLong())));
                l.add(StatusBox.paint(Component.literal(stateWord(o.get("st").getAsInt())), WardLogic.statusState(o.get("st").getAsInt(), false))); // #243
                if (o.get("self").getAsBoolean()) l.add(tr(ChatFormatting.YELLOW, "wrow.self"));
                else l.addAll(ScreenKit.hints(LocateButton.hint(lit(o))));
                return l;
            }

            @Override
            public boolean mouseClicked(double mx, double my, int button) {
                JsonObject o = row();
                if (o == null || !isMouseOver() || button != 0) return false;
                click();
                locate(o);
                return true;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                JsonObject o = row();
                if (o == null) return;
                double x = xMin(), y = yMin();
                boolean self = o.get("self").getAsBoolean(), lit = lit(o), hover = isMouseOver();
                if (hover) r.rect(x, y, xSize(), ySize(), ListColours.hover());
                LocateButton.drawEye(r, x + 2, y + 1.5, lit, hover, true);
                Font font = r.font();
                int text = self ? ListColours.value() : ListColours.text(), st = o.get("st").getAsInt();
                // x, z only (the full position with y is in the tooltip) so it fits without shrinking
                // #276: the columns from WardColumns (every one at least 2 px from the next)
                drawFit(r, font, o.get("x").getAsInt() + ", " + o.get("z").getAsInt(), x + WardColumns.x(WardColumns.POS), y + 2, WardColumns.w(WardColumns.POS), text, 0);
                drawFit(r, font, tierOf(o), x + WardColumns.x(WardColumns.TIER), y + 2, WardColumns.w(WardColumns.TIER), text, 0);
                int n = o.get("n").getAsInt(), b = o.get("b").getAsInt();
                drawFit(r, font, n + "/" + b, x + WardColumns.x(WardColumns.CHUNKS), y + 2, WardColumns.w(WardColumns.CHUNKS), n >= b ? th("amber") : text, 2);
                drawFit(r, font, NumberFormat.shortNum(o.get("d").getAsLong()), x + WardColumns.x(WardColumns.DRAW), y + 2, WardColumns.w(WardColumns.DRAW), text, 2);
                // #243: the state's icon in front of a short word (never colour alone, #102); the full word is in the tooltip
                drawFit(r, font, stateWordShort(st), x + WardColumns.x(WardColumns.STATE), y + 2, WardColumns.w(WardColumns.STATE),
                        StatusBox.onList(WardLogic.statusState(st, false)), 0);
            }
        }

        // ============================================================================================ Players page (#110)

        /** Oxygen and Food numbers from the server ("life"). */
        private JsonObject life() {
            return s.getAsJsonObject("life");
        }

        private boolean lifeAllowed(int flag) {
            return life().get(flag == WardLogic.OXYGEN ? "oxyok" : "foodok").getAsBoolean();
        }

        private void buildPlayers(GuiElement<?> root) {
            GuiElement<?> page = page(root, () -> tab == 6);
            label(page, 24, 36, 269, () -> tr("h.players"), () -> th("amber"), 0); // #111 / #211: no bold (smears in the smooth font)
            // #206 item 3 / #211: a switch and its name, the cost on its own dim line under it (it was trimmed beside the name)
            int[] ys = {47, 69};
            int[] flags = {WardLogic.OXYGEN, WardLogic.FOOD};
            String[] keys = {"oxygen", "food"};
            for (int i = 0; i < 2; i++) {
                int f = flags[i];
                String k = keys[i];
                switchRow(page, 24, ys[i], 269, () -> has(f), () -> toggleOpt(f, k, null), () -> tr("opt." + k), () -> optTip(f, k, null));
                label(page, 48, ys[i] + 13, 245, () -> tr("opt." + k + ".cost", NumberFormat.shortNum(life().get(f == WardLogic.OXYGEN ? "oxyop" : "foodop").getAsLong())),
                        () -> lifeAllowed(f) ? th("dim") : th("bad"), 0);
            }

            // food store
            GuiElement<?> b = FlatButton.box(page);
            place(b, page, 24, 92, 269, 43);
            b.setTooltip(() -> List.of(tr("food.store"), tr(ChatFormatting.GRAY, "food.fill"), tr(ChatFormatting.GRAY, "food.refused"),
                    tr(ChatFormatting.GRAY, "food.broken")));
            label(b, 3, 3, 263, () -> tr("food.stored", NumberFormat.full(life().get("foodp").getAsLong()), NumberFormat.full(life().get("foodmax").getAsLong())),
                    ListColours::text, 0);
            place(new FoodBar(b), b, 3, 13, 263, 7);
            place(new Wrap(b, () -> List.of(tr("food.fill")), ListColours::dim, 10), b, 3, 23, 263, 19);

            // last second + how it is paid (#206 item 3: room for both paid lines in the pixel font, four lines)
            GuiElement<?> n = FlatButton.box(page);
            place(n, page, 24, 139, 269, 65);
            n.setTooltip(() -> List.of(tr("life.paid"), tr(ChatFormatting.GRAY, "life.paid.info1"), tr(ChatFormatting.GRAY, "life.paid.info2")));
            label(n, 3, 3, 263, () -> tr("life.last", life().get("aired").getAsInt(), life().get("fed").getAsInt()), ListColours::text, 0);
            // #243: the state's icon in front (never colour alone, #102)
            label(n, 3, 13, 263, () -> Component.literal(StatusBox.prefixed(str(running() ? "life.running" : "life.stopped"), StatusState.on(running()))),
                    () -> StatusBox.onList(StatusState.on(running())), 0);
            place(new Wrap(n, () -> List.of(tr("life.paid.info1"), tr("life.paid.info2")), ListColours::dim, 10), n, 3, 24, 263, 39);
        }

        private final class FoodBar extends GuiElement<FoodBar> implements BackgroundRender {
            FoodBar(@NotNull GuiParent<?> parent) {
                super(parent);
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                long p = life().get("foodp").getAsLong(), m = life().get("foodmax").getAsLong();
                double fill = m <= 0 ? 0 : Math.min(1, p / (double) m);
                FlatButton.track(r, xMin(), yMin(), xSize(), ySize()); // #211: the flat level bar
                if (fill > 0) r.rect(xMin() + 1, yMin() + 1, Math.max(1, Math.round((xSize() - 2) * fill)), ySize() - 2, 0xFFE0A040);
            }
        }

        // ============================================================================================ text

        private List<Component> barTip() {
            long e = s.get("e").getAsLong(), m = s.get("m").getAsLong(), d = s.get("draw").getAsLong();
            return List.of(tr("bar"), tr(ChatFormatting.GRAY, "bar.info1", NumberFormat.shortNum(e), NumberFormat.shortNum(m)), tr(ChatFormatting.GRAY, "bar.info2", NumberFormat.duration(secondsLeft()), NumberFormat.shortNum(d)),
                    tr(ChatFormatting.GRAY, "bar.info3"));
        }

        /** The Info window's text (#272: the numbers of info.2 and info.4 moved to {@link #infoStats}). */
        private List<Component> infoTip() {
            return List.of(title(), tr(ChatFormatting.GRAY, "info.1"), tr(ChatFormatting.GRAY, "info.3"), tr(ChatFormatting.GRAY, "info.5"));
        }

        /** #272: the Info window's numbers, a stats card: reach, most chunks, extra loaded, and how long it runs on its buffer. */
        private List<StatRows.Row> infoStats() {
            int side = 2 * range() + 1;
            return List.of(StatRows.row(tr("info.row.reach"), tr("info.row.reach.value", range(), side, side)),
                    StatRows.row(tr("info.row.budget"), Component.literal(String.valueOf(budget()))),
                    StatRows.row(tr("info.row.loaded"), Component.literal(String.valueOf(loadCap()))),
                    StatRows.row(tr("info.row.grace"), Component.literal(NumberFormat.duration(tu.graceSeconds()))));
        }

        private RedstoneControl.Mode redMode() {
            return RedstoneControl.STANDARD.mode(s.get("red").getAsInt());
        }

        /** #252: the strip's order, the shared Public / Team / Personal. */
        private static final List<TeamRules.Scope> SCOPE_STRIP = List.of(TeamRules.Scope.PUBLIC, TeamRules.Scope.TEAM, TeamRules.Scope.PERSONAL);

        /** #252: the saved sharing int as its Scope word (the old "Team views" shows as Personal: it always worked so). */
        private TeamRules.Scope scope() {
            return WardLogic.scope(s.get("share").getAsInt());
        }

        private static String scopeWord(TeamRules.Scope sc) {
            return Component.translatable(sc.key()).getString();
        }

        /** The scope tooltip: the label, the picked word, what {@code part} means, then who may look and the owner. */
        private List<Component> scopeTip(TeamRules.Scope part) {
            return List.of(tr("scope"), Component.translatable(scope().key()).withStyle(ChatFormatting.YELLOW),
                    tr(ChatFormatting.GRAY, "scope." + part.id() + ".info"), tr(ChatFormatting.GRAY, "scope.look"),
                    tr(ChatFormatting.GRAY, "scope.owner", s.get("owner").getAsString()));
        }

        private Component statusLine() {
            int ps = st();
            if (!loaded) return tr("loading");
            // #101; the same line Jade shows (#138)
            Component line = StatusBox.text(WardLogic.status(ps, s.get("refused").getAsInt(), tu.serverLoadedCap(), secondsLeft(), redMode(),
                    warded.size(), budget(), blockedNow()));
            if (control != null && control.stops()) line = control.idleLine(); // #487: the Control's state first, as the tab and the panel
            if (ps == WardLogic.LOW || ps == WardLogic.DOWN) return line;
            if (flash != null && ScreenClock.millis() < flashUntil) return flash;
            return line;
        }

        /**
         * #206 / #211: status line 2, counts only and short so it fits both fonts: what this crystal draws, its chunks, the
         * kept-loaded chunks. Parts drop from the end while the line is too wide (they are in the box's tooltip too).
         */
        private Component secondLine() {
            List<String> parts = new ArrayList<>();
            parts.add(str("line2.draw", NumberFormat.shortNum(cost())));
            parts.add(str("line2.chunks", warded.size(), budget()));
            if (loading()) parts.add(str("line2.loaded", loadedSet.size(), loadCap()));
            Font font = dev.restjack.draconicascension.ui.UiFont.current();
            String line = String.join(" · ", parts);
            while (parts.size() > 1 && font.width(line) > STATUS_ROOM) {
                parts.remove(parts.size() - 1);
                line = String.join(" · ", parts);
            }
            return Component.literal(line);
        }

        /** Text room in the status box (283 wide, text StatusBox.SOFT_TEXT_X in, 3 px from the right; #280). */
        private static final int STATUS_ROOM = 283 - StatusBox.SOFT_TEXT_X - 3;

        /** "On: Hostile · Deny list · TP lock ...": what is switched on, for the status box's tooltip. */
        private Component settingsLine() {
            List<String> w = new ArrayList<>();
            if (listMode() == WardLogic.LIST_ALLOW) w.add(str("w.allow_only"));
            else {
                if (has(WardLogic.HOSTILE) && has(WardLogic.PASSIVE)) w.add(str("w.all"));
                else if (has(WardLogic.HOSTILE)) w.add(str("w.hostile"));
                else if (has(WardLogic.PASSIVE)) w.add(str("w.passive"));
                if (listMode() == WardLogic.LIST_DENY) w.add(str("w.deny"));
            }
            if (has(WardLogic.TP_LEAVE) || has(WardLogic.TP_ENTER)) w.add(str("w.tp"));
            if (has(WardLogic.GRIEF_PICK) || has(WardLogic.GRIEF_BLAST)) w.add(str("w.grief"));
            if (loading()) w.add(str("w.loaded_n", 1 + loadedSet.size()));
            if (has(WardLogic.OXYGEN)) w.add(str("w.oxygen"));
            if (has(WardLogic.FOOD)) w.add(str("w.food"));
            // sharing last, and only while the line still fits (it is also on the sharing and lock buttons)
            String line = String.join(" · ", w);
            String share = scopeWord(scope()) + (s.get("lock").getAsBoolean() ? " " + str("w.locked") : "");
            return Component.literal(line.isEmpty() ? share : line + " · " + share).withStyle(ChatFormatting.GRAY);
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
            int v = RedstoneControl.STANDARD.step(s.get("red").getAsInt(), d);
            s.addProperty("red", v);
            say(RedstoneButton.said(redMode()));
            JsonObject m = new JsonObject();
            m.addProperty("d", d);
            send("red", m);
        }

        /** #252: pick Personal or Team; the server saves it as {@link WardLogic#share}. */
        private void pickScope(TeamRules.Scope sc) {
            if (!editable()) return;
            s.addProperty("share", WardLogic.share(sc));
            say("good", "msg.share", scopeWord(sc));
            JsonObject m = new JsonObject();
            m.addProperty("v", sc.ordinal());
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
            heatAt.clear();
            heatTotal = 0;
            if (msg.has("cr")) for (JsonElement e : msg.getAsJsonArray("cr")) {
                JsonArray a = e.getAsJsonArray();
                heatAt.putIfAbsent(WardLogic.key(a.get(0).getAsInt(), a.get(1).getAsInt()), a.get(2).getAsInt());
                heatTotal += a.get(2).getAsInt();
            }
            ovVer++;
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
                others = new ArrayList<>();
                otherAt.clear();
                if (msg.has("oc")) for (JsonElement e : msg.getAsJsonArray("oc")) {
                    JsonObject o = e.getAsJsonObject();
                    JsonArray c = o.getAsJsonArray("c");
                    for (int i = 0; i + 1 < c.size(); i += 2)
                        otherAt.computeIfAbsent(WardLogic.key(c.get(i).getAsInt(), c.get(i + 1).getAsInt()), x -> new ArrayList<>()).add(others.size());
                    others.add(o);
                }
                if (focus >= others.size()) focus = -1;
            }
            if (msg.has("wl")) {
                wl = msg.getAsJsonObject("wl");
                refreshWardRows();
            }
            if (msg.has("err")) say("bad", "msg." + msg.get("err").getAsString(), scopeWord(WardLogic.scope(msg.get("share").getAsInt())));
            if (msg.has("say")) reply(msg.getAsJsonObject("say"));
            refreshMobList();
        }

        /** Server answer to copy / paste / reset, with the real counts. */
        private void reply(JsonObject r) {
            JsonArray a = r.getAsJsonArray("n");
            int[] n = new int[a.size()];
            for (int i = 0; i < n.length; i++) n[i] = a.get(i).getAsInt();
            switch (r.get("k").getAsString()) {
                case "copied" -> say("good", "msg.copied", n[0]);
                case "pasted_filters" -> say("good", "msg.pasted_filters");
                case "pasted" -> {
                    List<String> why = new ArrayList<>();
                    String[] keys = {"skip.reach", "skip.budget", "skip.ward", "skip.claim"};
                    for (int i = 0; i < 4; i++) if (n[2 + i] > 0) why.add(str(keys[i], n[2 + i]));
                    say(n[0] == n[1] ? "good" : "amber", "msg.pasted", n[0], n[1], why.isEmpty() ? "" : " (" + String.join(", ", why) + ")");
                }
                case "reset" -> say("amber", "msg.reset_done");
                default -> {}
            }
        }

        private static WardLogic.Tuning tuning(JsonObject t) {
            return new WardLogic.Tuning(ints(t, "range"), ints(t, "budget"), ints(t, "loaded"), t.get("per").getAsLong(), ints(t, "pct")[0], ints(t, "pct")[1],
                    ints(t, "pct")[2], ints(t, "pct")[3], ints(t, "pct")[4], ints(t, "pct")[5], t.get("own").getAsLong(), t.get("extra").getAsLong(),
                    t.get("clear").getAsLong(), t.get("grace").getAsInt(), t.get("restart").getAsInt(), t.get("cap").getAsInt(), t.get("allowLoad").getAsBoolean(),
                    t.get("claims").getAsBoolean(), t.get("plock").getAsBoolean(), t.get("mult").getAsDouble(), t.has("overlap") && t.get("overlap").getAsBoolean());
        }

        private static int[] ints(JsonObject o, String k) {
            JsonArray a = o.getAsJsonArray(k);
            int[] v = new int[a.size()];
            for (int i = 0; i < v.length; i++) v[i] = a.get(i).getAsInt();
            return v;
        }

        private void tick() {
            boolean focused = search != null && search.isFocused();
            if (focused && !searchFocused) say("good", "msg.search");
            searchFocused = focused;
            if (!lastSearch.equals(searchText)) {
                lastSearch = searchText;
                say("good", searchText.isEmpty() ? "msg.filter_clear" : "msg.filter", searchText);
                refreshMobList();
            }
            if (dragging && !Minecraft.getInstance().mouseHandler.isLeftPressed() && !Minecraft.getInstance().mouseHandler.isRightPressed()) paintEnd();
            if (panning && !Minecraft.getInstance().mouseHandler.isMiddlePressed()) panning = false;
        }

        // ============================================================================================ text drawing

        static void drawFit(GuiRender r, Font font, String text, double x, double y, double w, int colour, int align) {
            drawFit(r, font, Component.literal(text), x, y, w, colour, align, 1F);
        }

        static void drawFit(GuiRender r, Font font, String text, double x, double y, double w, int colour, int align, float base) {
            drawFit(r, font, Component.literal(text), x, y, w, colour, align, base);
        }

        /**
         * Draw at {@code base} scale (1, or bigger for the big number), never scaled down (style rule). Layout and wording
         * are sized so text fits; only names from other mods (mob names) can be too wide, and they end in "..." with the
         * full name in their row's tooltip.
         */
        static void drawFit(GuiRender r, Font font, Component text, double x, double y, double w, int colour, int align, float base) {
            int tw = font.width(text);
            if (tw == 0) return;
            FormattedCharSequence line = tw * base <= w ? text.getVisualOrderText() : trim(font, text, (int) (w / base));
            double dw = font.width(line) * base;
            double dx = align == 2 ? x + w - dw : align == 1 ? x + (w - dw) / 2 : x;
            var pose = r.pose();
            pose.pushPose();
            pose.translate(dx, y, 0);
            pose.scale(base, base, 1);
            r.drawString(line, 0, 0, colour, false);
            pose.popPose();
        }

        private static FormattedCharSequence trim(Font font, Component c, int width) {
            Component tail = Component.literal("...").setStyle(c.getStyle());
            FormattedText head = font.getSplitter().headByWidth(c, width - font.width(tail), c.getStyle());
            return Language.getInstance().getVisualOrder(FormattedText.composite(head, tail));
        }

        /** Word-wrapped to at most {@code max} lines; past that the last line ends in "..." (only very long names get there). */
        static List<FormattedCharSequence> wrapped(Font font, Component c, int width, int max) {
            List<FormattedCharSequence> l = font.split(c, width);
            if (l.size() <= max) return l;
            String t = c.getString();
            int at = 0;
            var plain = font.getSplitter().splitLines(t, width, Style.EMPTY);
            for (int i = 0; i < max - 1; i++) {
                String part = plain.get(i).getString();
                at = Math.max(at, t.indexOf(part, at) + part.length());
            }
            List<FormattedCharSequence> out = new ArrayList<>(l.subList(0, max - 1));
            out.add(trim(font, Component.literal(t.substring(Math.min(at, t.length())).strip()).withStyle(c.getStyle()), width));
            return out;
        }

        /**
         * Lines of text at full size, each item word-wrapped. Items are added while they fit whole; an item that would not
         * fit is left out (the place that shows this box also has a tooltip with every line), except a first item, which
         * is wrapped into all the lines there are.
         */
        private static final class Wrap extends GuiElement<Wrap> implements BackgroundRender {
            private final Supplier<List<Component>> text;
            private final IntSupplier colour;
            private final double step;
            private boolean centre;

            Wrap(@NotNull GuiParent<?> parent, Supplier<List<Component>> text, IntSupplier colour, double step) {
                super(parent);
                this.text = text;
                this.colour = colour;
                this.step = step;
            }

            Wrap centre() {
                centre = true;
                return this;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                Font font = r.font();
                int w = (int) xSize(), max = Math.max(1, (int) ((ySize() - 9) / step) + 1);
                List<FormattedCharSequence> out = new ArrayList<>();
                for (Component c : text.get()) {
                    List<FormattedCharSequence> parts = wrapped(font, c, w, max - out.size());
                    if (parts.isEmpty()) continue;
                    if (out.size() + font.split(c, w).size() > max && !out.isEmpty()) break;
                    out.addAll(parts);
                    if (out.size() >= max) break;
                }
                double y = yMin() + (centre && out.size() == 1 ? (ySize() - 9) / 2 : 0);
                for (int i = 0; i < out.size(); i++) r.drawString(out.get(i), xMin(), y + i * step, colour.getAsInt(), false);
            }
        }

        /**
         * #211: the soft status box (the shared {@code StatusBox.soft}), tinted by line 1's colour. Line 1 is the state, or
         * a click's message for 2 s; line 2 {@link #secondLine}. A line 1 too long for one line takes both lines.
         */
        private final class StatusPanel extends GuiElement<StatusPanel> implements BackgroundRender {
            StatusPanel(@NotNull GuiParent<?> parent) {
                super(parent);
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                Component top = statusLine();
                var c = top.getStyle().getColor();
                int tint = c == null ? -1 : c.getValue();
                StatusBox.soft(r, xMin(), yMin(), xSize(), ySize(), tint);
                top = StatusBox.softText(top, tint); // #283: state colours read on the tinted fill
                Font font = r.font();
                int text = Palette.SubItem.text();
                List<FormattedCharSequence> lines = font.split(top, STATUS_ROOM);
                if (lines.size() > 1) {
                    for (int i = 0; i < 2; i++) r.drawString(lines.get(i), xMin() + StatusBox.SOFT_TEXT_X, yMin() + 3 + i * 10, text, false);
                    return;
                }
                if (!lines.isEmpty()) r.drawString(lines.get(0), xMin() + StatusBox.SOFT_TEXT_X, yMin() + 3, text, false);
                // #291: line 2 greyed when the ward is not running, lifted until it reads on the tint (the list grey did not)
                r.drawString(secondLine(), xMin() + StatusBox.SOFT_TEXT_X, yMin() + 13, StatusBox.softColour(running() ? text : ListColours.on(ListColours.DARK_DIM), tint), false);
            }
        }

        /** A line of text at full size; see {@link #drawFit}. */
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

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
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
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
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardLogic;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * The Ward Crystal screen's pages, state and drawing ({@link WardScreen} holds it; #667: it was the screen's inner
 * class). Each page's parts are in their own file: {@link WardMapTab}, {@link WardSpawnsTab}, {@link WardRulesTab},
 * {@link WardStatsTab}, {@link WardPowerTab}, {@link WardWardsTab} and {@link WardPlayersTab}; the small helpers they
 * share stay here.
 */
final class WardView implements GuiProvider {
    /** #487: the Control panel; the status line asks it first, so the status, the panel and the tab agree. */
    private ControlPanel control;
    static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.ward_crystal");
    /** The lang prefix of {@link #TOOLKIT}, with the dot. */
    static final String P = "screen.draconicascension.ward_crystal.";
    private static final int W = 312, H = 236;
    static final int MAP_X = 24, MAP_Y = 36, MAP_S = 166, BX = 194;
    // Mockup colours
    /** List colours come from {@code ListColours} (#177); these are the screen's own accents. */
    static final int ROSE = 0xFFFF6FB0, LOADC = 0xFFFFB020, TEAM = 0xFF3FBF5A, OTHER = 0xFF4A8CFF, HEAT = 0xFFFF3A2A, AMBER_D = 0xFFFFC040;
    private static final String[] TABS = {"map", "spawns", "rules", "stats", "power", "wards", "players"};
    /** Other crystals' markers / arrows. */
    static final int OTHER_CRYSTAL = 0xFFC890FF;
    static final String[] TIER_IDS = {"drake", "wyvern", "draconic", "chaotic"};
    static final String[] TOOLS = {"ward", "load", "erase"};
    private static final String[] PRESETS = {"base", "farm", "peace"};
    static int tab, tool;

    final BlockPos pos;
    JsonObject s;
    boolean loaded, mapLoaded;
    WardLogic.Tuning tu = WardLogic.Tuning.DEFAULT;
    final LongLinkedOpenHashSet warded = new LongLinkedOpenHashSet(), loadedSet = new LongLinkedOpenHashSet();
    // map data
    int vr = 2;
    byte[] colours = new byte[0], claims = new byte[0], biomes = new byte[0];
    // Shared textures (only one Ward screen is open at a time): map terrain, map overlays, stats sparkline.
    static final WardMapTab.Layer TERRAIN = new WardMapTab.Layer("ward_map"), OVERLAY = new WardMapTab.Layer("ward_map_overlay"), SPARK = new WardMapTab.Layer("ward_spark");
    static byte[] terrainFrom;
    // Overlay texture inputs: ovVer counts changes to warded / loaded / claims / heat; the rest are compared per frame.
    int ovVer, ovBuilt = -1, ovVr, ovRange;
    boolean ovRun, ovClaims, ovHeat;
    double ovX, ovY;
    // Sparkline texture inputs
    JsonArray sparkFrom;
    double sparkX, sparkY;
    // heat per chunk ("cr" rows) and their sum, built on receive
    final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap heatAt = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
    long heatTotal;
    // Power page rows, rebuilt when their inputs change
    List<WardLogic.Row> rowsCache;
    JsonObject rowsS;
    int rowsW, rowsL, rowsO;
    List<String> claimNames = List.of(""), biomePalette = List.of();
    int ownClaim;
    long hover = Long.MIN_VALUE, marked = Long.MIN_VALUE;
    // drag paint
    boolean dragging, dragAdd;
    int dragTool, dragCount;
    long dragLast = Long.MIN_VALUE;
    final List<Integer> dragCells = new ArrayList<>();
    // status flash
    private Component flash;
    private long flashUntil;
    // mob list
    GuiList<String> mobList;
    GuiTextField search;
    String searchText = "", lastSearch = "";
    private boolean searchFocused;
    List<String> allMobs;
    // map zoom (1..3) and pan, in screen pixels of the zoomed map
    int zoom = 1;
    double panX, panY, panLastX, panLastY;
    boolean panning;
    // other crystals in view ("oc"): chunk -> indexes; focus = the one the hover panel / Locate button is about
    List<JsonObject> others = List.of();
    final Map<Long, List<Integer>> otherAt = new HashMap<>();
    int focus = -1;
    // Wards page
    JsonObject wl;
    GuiList<Integer> wardRows;
    static boolean pastePattern;
    /** #667: the pages, one file each. */
    final WardMapTab mapTab = new WardMapTab(this);
    final WardSpawnsTab spawnsTab = new WardSpawnsTab(this);
    final WardRulesTab rulesTab = new WardRulesTab(this);
    final WardStatsTab statsTab = new WardStatsTab(this);
    final WardPowerTab powerTab = new WardPowerTab(this);
    final WardWardsTab wardsTab = new WardWardsTab(this);
    final WardPlayersTab playersTab = new WardPlayersTab(this);

    WardView(BlockPos pos) {
        this.pos = pos;
        var level = Minecraft.getInstance().level;
        s = placeholder(level != null && level.getBlockEntity(pos) instanceof WardCrystalTile t ? t.getTier() : 0, pos);
    }

    Component title() {
        var level = Minecraft.getInstance().level;
        return level == null ? Component.translatable("screen.draconicascension.ward_crystal") : level.getBlockState(pos).getBlock().getName();
    }

    /** The state shown until the server's first reply; it needs every key a hover or paint reads (cx / cz: hovering the map before the reply crashed). */
    static JsonObject placeholder(int tier, BlockPos pos) {
        return ScreenPlaceholders.ward(tier, pos.getX(), pos.getZ());
    }

    // -------------------------------------------------------------------------------------- small helpers

    static MutableComponent tr(String key, Object... args) {
        return TOOLKIT.translate(key, args);
    }

    static MutableComponent tr(ChatFormatting f, String key, Object... args) {
        return TOOLKIT.translate(key, args).withStyle(f);
    }

    /** {@code tip} followed by its key hint lines (#104). */
    static List<Component> withHints(List<Component> tip, KeyHints hints) {
        List<Component> out = new ArrayList<>(tip);
        out.addAll(ScreenKit.hints(hints));
        return out;
    }

    static String str(String key, Object... args) {
        return tr(key, args).getString();
    }

    int tier() {
        return s.get("t").getAsInt();
    }

    String tierName() {
        return tierOf(s); // #181
    }

    /** #193: a crystal's tier word from its JSON ("t", "cr"): "Creative" for a Creative crystal. */
    static String tierOf(JsonObject o) {
        return str(dev.restjack.draconicascension.ui.CreativeTier.tierKey("tier.", o.has("cr"), o.get("t").getAsInt()));
    }

    int opts() {
        return s.get("opts").getAsInt();
    }

    boolean has(int flag) {
        return WardLogic.has(opts(), flag);
    }

    int st() {
        return s.get("st").getAsInt();
    }

    boolean running() {
        return WardLogic.pays(st());
    }

    int listMode() {
        return s.get("list").getAsInt();
    }

    int range() {
        return tu.range()[tier()];
    }

    int budget() {
        return tu.budget()[tier()];
    }

    int loadCap() {
        return tu.extraLoaded()[tier()];
    }

    boolean loading() {
        return has(WardLogic.LOADING) && tu.loadingAllowed();
    }

    long cost() {
        double units = s.get("units").getAsDouble() + (warded.size() - countIn(s.getAsJsonArray("w")));
        return WardLogic.cost(tu, warded.size(), Math.max(1, units), opts(), loading() ? loadedSet.size() : 0);
    }

    static int countIn(JsonArray a) {
        return a.size() / 2;
    }

    /** Status colours per theme: good / bad / amber / dim. */
    static int th(String which) {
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

    void say(Component c) {
        flash = c;
        flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS; // #160: the shared 2 s (was 5 s)
    }

    void say(String kind, String key, Object... args) {
        int col = th(kind);
        say(tr(key, args).withColor(col & 0xFFFFFF));
    }

    boolean editable() {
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
        side.toggle(UiIcons.Client.getter(UiIcons.LOCATE), mapTab::focusLit, mapTab::locateTip, () -> mapTab.locate(mapTab.focusCrystal()), LocateButton.LIT_BG);
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        var bar = TOOLKIT.createEnergyBar(root, null);
        bar.bar().setEnergy(() -> s.get("e").getAsLong()).setCapacity(() -> Math.max(1L, s.get("m").getAsLong()));
        place(bar.container(), root, 5, 16, 14, 216);
        bar.container().setTooltip(this::barTip);
        bar.bar().setTooltip(this::barTip);

        // #211: text tabs across the top (the presets moved to Settings, the draw to the status box)
        tabs(root);

        mapTab.buildMap(root);
        spawnsTab.buildSpawns(root);
        rulesTab.buildRules(root);
        statsTab.buildStats(root);
        powerTab.buildPower(root);
        wardsTab.buildWards(root);
        playersTab.buildPlayers(root);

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
    static final int WARDS_HEADER_Y = 36;
    static final int[] WARDS_HEADER = {WARDS_HEADER_Y, WARDS_HEADER_Y + 8};

    /** #211: the seven pages as flat text tabs; the open one is filled with a line under it. */
    private void tabs(GuiElement<?> root) {
        Font font = dev.restjack.draconicascension.ui.UiFont.current(); // the pixel font is the wider one: sized for it
        int words = 0;
        for (String t : TABS) words += font.width(tr("tab." + t));
        int pad = Math.max(4, Math.min(10, (W - 29 - 2 * (TABS.length - 1) - words) / TABS.length)), x = 24;
        for (int i = 0; i < TABS.length; i++) {
            int t = i, w = font.width(tr("tab." + TABS[t])) + pad;
            GuiButton tab = FlatButton.tab(root, () -> tr("tab." + TABS[t]), () -> FlatButton.ON).setToggleMode(() -> WardView.tab == t)
                    .onPress(() -> {
                        WardView.tab = t; // #211: no "page" message: the lit tab shows the page (status line 1 is the state)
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
        action(sb, 0, 13, UiIcons.COPY.sprite(), wardsTab::copy, () -> List.of(tr("copy"), tr(ChatFormatting.GRAY, "copy.info1"), tr(ChatFormatting.GRAY, "copy.info2")));
        action(sb, 18, 13, UiIcons.PASTE.sprite(), wardsTab::paste, () -> List.of(tr("paste"), tr(ChatFormatting.GRAY, "paste.info1"),
                tr(ChatFormatting.YELLOW, pastePattern ? "paste.with" : "paste.without"), tr(ChatFormatting.GRAY, "paste.info2")));
        switchRow(sb, 40, 13, w - 40, () -> pastePattern, () -> {
            pastePattern = !pastePattern;
            say(pastePattern ? "good" : "amber", "msg.pattern", str(pastePattern ? "on_lower" : "off_lower"));
        }, () -> tr("pattern"), () -> List.of(tr("pattern"), onOff(pastePattern), tr(ChatFormatting.GRAY, "pattern.info1"), tr(ChatFormatting.GRAY, "pattern.info2")));
        twoLine(sb, 0, 31, w, wardsTab::clipLine, () -> s.has("clip") ? Palette.BG.text() : th("dim"))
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
        place(FlatButton.create(sb, () -> tr("reset.short")).onPress(wardsTab::resetAll)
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

    static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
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

    static void click() {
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
    GuiButton switchRow(GuiElement<?> parent, double x, double y, double w, Supplier<Boolean> state, Runnable press,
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
    GuiButton action(GuiElement<?> parent, double x, double y, String icon, Runnable press, Supplier<List<Component>> tip) {
        GuiButton b = FlatButton.icon(parent, icon(() -> icon)).setTooltip(tip).onPress(press, GuiButton.LEFT_CLICK).onPress(press, GuiButton.RIGHT_CLICK);
        place(b, parent, x, y, 16, 16);
        return b;
    }

    /** A text line at full size (align 0 left, 1 centre, 2 right); see {@link #drawFit}. */
    Label label(GuiElement<?> parent, double x, double y, double w, Supplier<Component> text, IntSupplier colour, int align) {
        return place(new Label(parent, text, colour, align, 1F), parent, x, y, w, 9);
    }

    /** One or two lines in an 18 px slot: a single line sits in the middle, a long one wraps. */
    Wrap twoLine(GuiElement<?> parent, double x, double y, double w, Supplier<Component> text, IntSupplier colour) {
        return place(new Wrap(parent, () -> List.of(text.get()), colour, 9), parent, x, y, w, 18).centre();
    }

    Label plain(GuiElement<?> parent, double x, double y, double w, String key, Object... args) {
        return label(parent, x, y, w, () -> tr(key, args), () -> Palette.BG.text(), 0);
    }

    GuiElement<?> page(GuiElement<?> root, Supplier<Boolean> enabled) {
        GuiElement<?> p = new GuiRectangle(root).setEnabled(enabled);
        Constraints.bind(p, root);
        return p;
    }

    /** Toggle bound to one option flag; label / info lines from the lang file under "opt.<key>". */
    GuiButton optToggle(GuiElement<?> parent, double x, double y, String icon, int flag, String key, String surcharge) {
        return toggle(parent, x, y, () -> icon, () -> has(flag), () -> toggleOpt(flag, key, surcharge), () -> optTip(flag, key, surcharge));
    }

    List<Component> optTip(int flag, String key, String surcharge) {
        List<Component> l = new ArrayList<>(List.of(tr("opt." + key), onOff(has(flag))));
        if (surcharge != null && surcharge.startsWith("+")) l.add(tr(ChatFormatting.YELLOW, "cost_line", surcharge));
        for (int i = 1; i <= 3; i++) if (I18n.exists("screen.draconicascension.ward_crystal.opt." + key + ".info" + i)) l.add(tr(ChatFormatting.GRAY, "opt." + key + ".info" + i));
        if (flag == WardLogic.TP_PLAYER && !tu.playerLockAllowed()) l.add(tr(ChatFormatting.RED, "cfg_off"));
        if (flag == WardLogic.LOADING && !tu.loadingAllowed()) l.add(tr(ChatFormatting.RED, "cfg_off"));
        if (flag == WardLogic.OXYGEN || flag == WardLogic.FOOD) {
            l.add(2, tr(ChatFormatting.YELLOW, flag == WardLogic.OXYGEN ? "opt.oxygen.cost" : "opt.food.cost",
                    NumberFormat.shortNum(playersTab.life().get(flag == WardLogic.OXYGEN ? "oxyop" : "foodop").getAsLong())));
            if (!playersTab.lifeAllowed(flag)) l.add(tr(ChatFormatting.RED, "cfg_off"));
        }
        return l;
    }

    void toggleOpt(int flag, String key, String surcharge) {
        if (!editable()) return;
        if (flag == WardLogic.TP_PLAYER && !tu.playerLockAllowed()) {
            say("bad", "msg.plock_off");
            return;
        }
        if (flag == WardLogic.LOADING && !tu.loadingAllowed()) {
            say("bad", "msg.load_off_cfg");
            return;
        }
        if ((flag == WardLogic.OXYGEN || flag == WardLogic.FOOD) && !playersTab.lifeAllowed(flag) && !has(flag)) {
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
    // ============================================================================================ text

    private List<Component> barTip() {
        long e = s.get("e").getAsLong(), m = s.get("m").getAsLong(), d = s.get("draw").getAsLong();
        return List.of(tr("bar"), tr(ChatFormatting.GRAY, "bar.info1", NumberFormat.shortNum(e), NumberFormat.shortNum(m)), tr(ChatFormatting.GRAY, "bar.info2", NumberFormat.duration(powerTab.secondsLeft()), NumberFormat.shortNum(d)),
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
    static final List<TeamRules.Scope> SCOPE_STRIP = List.of(TeamRules.Scope.PUBLIC, TeamRules.Scope.TEAM, TeamRules.Scope.PERSONAL);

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
        Component line = StatusBox.text(WardLogic.status(ps, s.get("refused").getAsInt(), tu.serverLoadedCap(), powerTab.secondsLeft(), redMode(),
                warded.size(), budget(), statsTab.blockedNow()));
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

    void send(String action, JsonObject msg) {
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
            wardsTab.refreshWardRows();
        }
        if (msg.has("err")) say("bad", "msg." + msg.get("err").getAsString(), scopeWord(WardLogic.scope(msg.get("share").getAsInt())));
        if (msg.has("say")) reply(msg.getAsJsonObject("say"));
        spawnsTab.refreshMobList();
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
            spawnsTab.refreshMobList();
        }
        if (dragging && !Minecraft.getInstance().mouseHandler.isLeftPressed() && !Minecraft.getInstance().mouseHandler.isRightPressed()) mapTab.paintEnd();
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
    static final class Wrap extends GuiElement<Wrap> implements BackgroundRender {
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
    static final class Label extends GuiElement<Label> implements BackgroundRender {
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

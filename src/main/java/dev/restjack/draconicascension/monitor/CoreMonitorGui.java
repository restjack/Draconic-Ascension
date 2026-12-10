package dev.restjack.draconicascension.monitor;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.Alerts;
import dev.restjack.draconicascension.ui.NumberBox;
import dev.restjack.draconicascension.ui.NumberInput;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneOutput;
import dev.restjack.draconicascension.ui.RedstoneOutputPicker;
import com.brandon3055.draconicevolution.client.gui.*; // was in this fork package before the split

import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.multiblock.EmptyPart;
import com.brandon3055.brandonscore.multiblock.MultiBlockDefinition;
import com.brandon3055.brandonscore.multiblock.MultiBlockManager;
import com.brandon3055.brandonscore.multiblock.MultiBlockPart;
import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.DraconicEvolution;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.ScreenKit;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongConsumer;
import java.util.function.LongFunction;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.BCConfig.darkMode;
import static dev.restjack.draconicascension.monitor.CoreMonitorLayout.*;

/**
 * eli.8 Core Monitor settings window, drawn like the mockups (artifact EH52817rQQMr5U8Gxmf923, boards Settings,
 * Controls, Pylons): grey panel with title and Done, tab chips, boxed sections with titles, toggles, radio buttons and
 * sliders, and a status box at the bottom (link state + a line that reports every click, like the other DA screens).
 * Stats is drawn like Logistic Networks' I/O Monitor. Follows Brandon's Core's light/dark theme. Every change goes to
 * the server, which checks the player is the owner, their team or an operator.
 * <p>
 * #123 (consistency pass, base of the Monitor family): one tab row (Display, Control, Pylons, Alerts, Redstone, Stats);
 * an Info page ("Watch and control an Energy Core", quick start, owner, computers); Locate is the shared eye on the
 * Control page; levels and limits use the shared number steps ({@link NumberInput}); alerts use the shared model
 * ({@link Alerts}) with a TEST per way; the redstone output uses {@link RedstoneOutput}.
 * <p>
 * #107 (the Monitor merge): one screen for every kind it watches. Elements built inside {@link #forKinds} show only for
 * those kinds: Energy Core pages Display, Control, Pylons, Alerts, Stats; Compact Core and Rift Display, Control,
 * Alerts. The Control page picks a Rift channel (the shared channel list, #93); the Alerts page holds every kind's
 * alarms (Rift: flow below, member offline, no source, someone joined, #96) and the bell; the Redstone page adds the
 * comparator and "Alarms work" (the Rift Meter's redstone control).
 * <p>
 * Side column (#86): Redstone (the Redstone page, out of the tab row), Locate the core, Settings (theme, and since #167
 * the "Name and background" box that was on the Display page), Info (the Info window since #212). 298 x 236, so with the side tab it fits the smallest scaled screen (320 x 240). Every control has a tooltip.
 * Everything is painted here (no BC textures): {@link #paint} adds a drawn element, {@link #click} a clickable one.
 * <p>
 * #212 (#196): the flat look (style guide 1b), drawn with the shared flat parts: the flat window ({@code FlatButton.panel})
 * with the title centred, the flat side column and Settings window, flat tabs ({@code FlatButton.tab}), cards
 * ({@code FlatButton.card}), switches for on / off rows, a {@link SegmentStrip} for each pick-one row (unit, graph,
 * background, stats range), flat buttons ({@code FlatButton.face}) for actions and the vertical pick-one lists, flat
 * fields, and the soft status box ({@link SoftStatus}: the state first, then where). Info is the shared Info window
 * that grows to its text (#204), not a page. The big Activate / Deactivate button is a "Core on" switch.
 */
public class CoreMonitorGui extends ContainerGuiProvider<CoreMonitorMenu> {
    private static final int W = 298, H = CoreMonitorLayout.H, PYLON_ROWS = CoreMonitorLayout.PYLON_ROWS;
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.core_monitor");
    private static final String K = "screen.draconicascension.core_monitor.";
    /** Tab ids (lang: {@code tab.<id>}, {@code tab.<id>.info}, {@code hint.<id>}). */
    private static final String[] TABS = {"display", "control", "pylons", "alerts", "redstone", "stats"};
    private static final int T_DISPLAY = 0, T_CONTROL = 1, T_PYLONS = 2, T_ALERTS = 3, T_REDSTONE = 4, T_STATS = 5;
    /** Not a tab: an element with this "tab" shows while the Settings window is open (#167). */
    private static final int T_SETTINGS = 100;
    /** The Settings window (#167: theme, then name and background): width and body height. */
    private static final int SET_W = 190, SET_BODY = 92;
    /** #212: the line under the open tab (the monitor's purple). */
    private static final int TAB_LINE = 0xFF8800FF;
    private static final String[] RANGE_SHORT = {"5m", "1h", "24h"};
    /** Levels in percent (warn, alarm, ETA target, reserve): steps 1 / 10 / 100 / 1000, clamped to 0-100. */
    private static final NumberInput PERCENT = NumberInput.numbers(0, 100);
    /** Core rate limits: steps of 1k OP/t; 0 (or "Unlimited") is no limit. */
    private static final NumberInput RATE = NumberInput.numbers(0, Long.MAX_VALUE).unit(1000).suffix(" " + dev.restjack.draconicascension.ui.EnergyUnit.RATE_TOKEN).unlimited(0);
    private static final int GOOD = 0xFF55FF55, BAD = 0xFFFF5555, AMBER = 0xFFFFAA00;
    private static int tab = 0; // remembered while the game runs
    private static int statRange = 0;
    /** #107: kind bits for {@link #forKinds} (1 << watch). */
    private static final int K_CORE = 1, K_COMPACT = 2, K_RIFT = 4, K_REACTOR = 8, K_CORES = K_CORE | K_COMPACT, K_ALL = 15;
    /** #15: reactor temperature alarm, steps of 100 C (0 = off), and fuel conversion in percent (0 = off). */
    private static final NumberInput TEMP = NumberInput.numbers(0, ReactorWatch.MAX_TEMP).unit(100).suffix(" C").unlimited(0);
    private Pending tempAbove, fuelAbove;
    /** Flow below: steps of 1k OP/t (0 = off), as the Rift Meter's. */
    private static final NumberInput FLOW = NumberInput.numbers(0, Long.MAX_VALUE).unit(1000).suffix(" " + dev.restjack.draconicascension.ui.EnergyUnit.RATE_TOKEN).unlimited(0);
    /** Kinds the elements being built show for (0 = every kind). */
    private int kindMask;
    private Pending flowBelow;

    private TileCoreMonitor tile;
    private SidePanel settings, infoWin;
    private ModularGui gui;
    private GuiElement<?> root;
    private int previewTier = -1, ticks;
    private GuiTextField nameField;
    private final List<Pending> pendings = new ArrayList<>();
    private Pending warn, alarm, target, limIn, limOut, reserve;
    private final List<GuiTextField> fields = new ArrayList<>();
    private GuiTextField focused;
    private Component flash;
    private int flashCol;
    private long flashUntil;

    public static class Screen extends DaContainerScreen<CoreMonitorMenu> {
        public Screen(CoreMonitorMenu menu, Inventory inv, Component title) {
            super(menu, inv, new CoreMonitorGui());
        }
    }

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return FlatWindow.root(gui); // #212 / #241: the shared flat window
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<CoreMonitorMenu> access) {
        tile = access.getMenu().tile;
        this.gui = gui;
        gui.initStandardGui(W, H);
        gui.setGuiTitle(tr("title"));
        gui.renderScreenBackground(true);
        root = gui.getRoot();

        // #159: the header is the title only (#100 rule); the panel size moved to Info. #212: centred, as every screen's
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);
        // #86: Redstone, Locate, Settings and Info in the side column (the "i" and Done buttons went; Esc closes)
        // #212: the flat column; Info is the shared Info window (it was a page over the tabs)
        settings = SidePanel.create("settings").flat(true);
        infoWin = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, infoWin);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        side.toggle(UiIcons.Client.getter(UiIcons.REDSTONE), () -> shown(T_REDSTONE),
                () -> tip(tr("tab.redstone"), tr("tab.redstone.info"), tr("hint.redstone")), () -> {
                    boolean back = shown(T_REDSTONE);
                    tab = back ? T_DISPLAY : T_REDSTONE;
                    good("msg.tab", tabName(tab));
                });
        side.toggle(() -> FieldCrystalClient.TEX.get(LocateButton.ICON), this::coreLit, () -> LocateButton.tooltip(coreLit(), tr("locate.info")), this::locateCore);
        side.settings(settings::isOpen, settings::toggle);
        side.info(infoWin::isOpen, infoWin::toggle);
        // #212: the soft status box: line 1 the state (or a click's message for 2 s), line 2 where it is
        SoftStatus box = SoftStatus.create(root, this::statusTop, () -> Component.literal(status().second()));
        box.setTooltip(() -> tip(tr("status"), status().top(), Component.literal(status().second()), tr("status.link1"), tr("status.link2"), tr("status.info")));
        Constraints.size(box, W - 16, 24);
        Constraints.placeInside(box, root, Constraints.LayoutPos.TOP_LEFT, 8, STATUS_Y);
        buildTabs();

        buildDisplay();
        buildControl();
        buildPylons();
        buildAlerts();
        buildRedstone();
        buildStats();

        gui.onTick(() -> {
            if (!tabOk(tab)) tab = T_DISPLAY; // #107: the kind changed (a page this kind has not)
            for (Pending p : pendings) p.settle();
            GuiTextField now = null;
            for (GuiTextField f : fields) if (f.isFocused()) now = f;
            if (now != null && now != focused) good(now == nameField ? "msg.type_look" : "msg.type_number");
            focused = now;
            if (++ticks % 20 != 0) return;
            if (shown(T_PYLONS)) requestPylons();
            if (shown(T_STATS)) requestStats();
        });
        gui.onTick(() -> {
            if (!settings.isOpen() && nameField != null && nameField.isFocused()) nameField.setFocus(false); // the window closed
        });
        if (tab == T_PYLONS) requestPylons();
        if (tab == T_STATS) requestStats();
        requestChannels();
        // last: the Settings and Info windows lie over everything
        int setH = SidePanel.TITLE + SET_BODY + 4;
        GuiElement<?> sb = settings.attach(TOOLKIT, root, SET_W, setH, c -> say(GOOD, c));
        SidePanel.flatHeading(sb, 0, 0, SET_W - 10, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, c -> say(GOOD, c));
        // #167: name and background, built after the window so they lie on it (same place as SidePanel's centred window)
        SidePanel.flatHeading(sb, 0, 34, SET_W - 10, tr("look"));
        SidePanel.label(sb, 0, 66, tr("bg"));
        buildLook((W - SET_W) / 2 + 4, (H - setH) / 2 + SidePanel.TITLE);
        // #123 / #212: Info (what it does, quick start, owner, computers) in the shared window that grows to its text (#204)
        // #272: the screen's size and the owner in a stats card under the text
        infoWin.stats(this::infoStats).guide("core_monitor").info(TOOLKIT, root, 260, 0, this::infoLines, com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette.BG::text, c -> say(GOOD, c));
    }

    /** Locate the core: the shared eye (#91), 30 s, click again to stop, waypoint in chat. */
    private void locateCore() {
        if (tile.watchesRift()) {
            amber("msg.no_locate_rift"); // a channel is no one place
            return;
        }
        if (!tile.isLinked()) {
            bad("msg.no_link");
            return;
        }
        Component core = !tile.name.get().isEmpty() ? Component.literal(tile.name.get()) : tile.watch() == CoreMonitorLogic.WATCH_COMPACT
                ? tr("compact_core") : tile.watchesReactor() ? tr("reactor.heading") : Component.translatable("block.draconicevolution.energy_core");
        say(GOOD, LocateButton.click(tile.linkDim.get(), tile.getBlockPos(), tile.linkPos.get(), core));
    }

    // ### Status line (every click reports here)

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(K + key, args);
    }

    private void say(int colour, Component message) {
        flash = message.copy();
        flashCol = colour;
        flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS; // #148: the shared 2 s (was 4 s)
    }

    private void good(String key, Object... args) { say(GOOD, tr(key, args)); }
    private void bad(String key, Object... args) { say(BAD, tr(key, args)); }
    private void amber(String key, Object... args) { say(AMBER, tr(key, args)); }

    /** Title line, then grey info lines. */
    private static List<Component> tip(Component title, Component... info) {
        List<Component> out = new ArrayList<>();
        out.add(title);
        for (Component c : info) out.add(c.copy().withStyle(ChatFormatting.GRAY));
        return out;
    }

    /** Title, a coloured state line, then grey info lines. */
    private static List<Component> tipState(Component title, Component state, Component... info) {
        List<Component> out = tip(title, info);
        out.add(1, state);
        return out;
    }

    private static Component onOff(boolean on) {
        return dev.restjack.draconicascension.ui.StatusBox.word(tr(on ? "on" : "off"), dev.restjack.draconicascension.ui.StatusState.on(on));
    }

    private String coords(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    /** #212: the status box's two lines: the state (its icon and colour) and where; {@code state} tints the box. */
    private record Status(Component top, String second) {}

    /** Line 1 (the state, or a click's message for 2 s): a good message plain, a problem in its state's colour and icon. */
    private Component statusTop() {
        if (flash != null && ScreenClock.millis() < flashUntil)
            return flashCol == BAD ? StatusBox.paint(flash, StatusState.STOPPED) : flashCol == AMBER ? StatusBox.paint(flash, StatusState.WAITING) : flash;
        return status().top();
    }

    /**
     * Line 1: what this monitor watches and its state, the state's icon in front (#102); line 2: where (#212: state
     * first; the place was on line 1 and the tab's hint on line 2).
     */
    private Status status() {
        if (tile.switchedOff()) return new Status(StatusBox.paint(tr("disabled"), StatusState.STOPPED), "");
        if (tile.watchesRift()) { // #107: the channel and its state word, then members online
            if (!tile.isLinked()) return new Status(StatusBox.paint(tr("link.rift_none"), StatusState.STOPPED), "");
            CoreMonitorLogic.Word kw = tile.word();
            return new Status(StatusBox.paint(tr("status.rift", tile.riftName.get().isEmpty() ? "?" : tile.riftName.get(), Component.translatable(kw.screenKey())), kw.state),
                    tr("status.members", tile.online.get(), tile.members.get()).getString());
        }
        if (!tile.isLinked()) return new Status(StatusBox.paint(tr("link.none"), StatusState.STOPPED), "");
        boolean live = tile.loaded.get();
        String dim = dev.restjack.draconicascension.vault.RiftListLogic.dimName(tile.linkDim.get()); // #254: "Overworld", not the raw path
        Component seen = tr(live ? "link.loaded" : notSeen("link.unloaded", "link.not_built"));
        // #101: linked and loaded = working, unloaded = waiting, not linked = stopped
        StatusState state = !live ? StatusState.WAITING : tile.watchesReactor() ? tile.word().state : StatusState.WORKING;
        Component top = tile.watchesReactor() // #15
                ? tr("status.reactor", Component.translatable(tile.word().screenKey()), seen)
                : tile.watch() == CoreMonitorLogic.WATCH_COMPACT ? tr("status.compact", tierName(tile), seen)
                : tr("status.core", tile.tier.get(), seen);
        return new Status(StatusBox.paint(top, state), tr("status.at", coords(tile.linkPos.get()), dim).getString());
    }

    /** True while the page {@code t} is the one on screen (its tab picked); T_SETTINGS: the Settings window is open. */
    private boolean shown(int t) {
        if (t == T_SETTINGS) return settings != null && settings.isOpen();
        return tab == t && tabOk(t);
    }

    /** #107: Pylons and Stats are Energy Core pages; every kind has the rest. */
    private boolean tabOk(int t) {
        return (t != T_PYLONS && t != T_STATS) || tile.watch() == CoreMonitorLogic.WATCH_CORE;
    }

    /** Kind bit of the tile now. */
    private int kindBit() {
        return 1 << tile.watch();
    }

    /** Builds elements that show only while the monitor watches one of {@code mask}'s kinds (#107). */
    private void forKinds(int mask, Runnable build) {
        int was = kindMask;
        kindMask = mask;
        build.run();
        kindMask = was;
    }

    /** The enable rule of an element built now: its page (-1 = every page) and the kinds being built for. */
    private Supplier<Boolean> visible(int onTab) {
        int km = kindMask;
        return () -> (onTab < 0 || shown(onTab)) && (km == 0 || (km & kindBit()) != 0);
    }

    /** "Drake" ... for a Compact Core's tier (0 Drake to 3 Chaotic), or "Creative" for the Creative core (#193). */
    private static String tierName(TileCoreMonitor tile) {
        return dev.restjack.draconicascension.ui.CreativeTier.tierName(tile.creativeCore.get(),
                tr("compact.tier." + Math.max(0, Math.min(3, (int) tile.tier.get())))).getString();
    }

    // ### Tabs

    private void buildTabs() {
        forKinds(K_CORE, () -> buildTabRow(true));
        forKinds(K_COMPACT | K_RIFT | K_REACTOR, () -> buildTabRow(false));
        // #212: a thin line under the flat tabs
        paint(8, 33, W - 16, 1, -1, (r, lx, ly, w, h, hov) -> r.rect(lx, ly, w, 1, FlatButton.divider()));
    }

    /** One tab row: every page ({@code core}) or the pages a Compact Core and a Rift channel have (#107). #212: flat tabs. */
    private void buildTabRow(boolean core) {
        int x = 8;
        for (int i = 0; i < TABS.length; i++) {
            if (i == T_REDSTONE) continue; // #86: the side column's Redstone button opens it
            if (!core && (i == T_PYLONS || i == T_STATS)) continue;
            int t = i, tw = tabWidth(i);
            GuiButton b = FlatButton.tab(root, () -> tr("tab." + TABS[t]), () -> TAB_LINE).setToggleMode(() -> shown(t)).onPress(() -> {
                tab = t;
                good("msg.tab", tabName(t));
                if (t == T_PYLONS) requestPylons();
                if (t == T_STATS) requestStats();
            }).setTooltip(() -> tip(tr("tab." + TABS[t]), tr("tab." + TABS[t] + ".info"), tr("hint." + TABS[t])));
            if (kindMask != 0) b.setEnabled(visible(-1));
            Constraints.size(b, tw, 15);
            Constraints.placeInside(b, root, Constraints.LayoutPos.TOP_LEFT, x, 18);
            x += tw + 2;
        }
    }

    private static String tabName(int t) {
        return tr("tab." + TABS[t]).getString();
    }

    private static int tabWidth(int t) {
        return font().width(tabName(t)) + 12;
    }

    // ### Display (mockup board "Settings")

    private void buildDisplay() {
        paint(8, 36, 146, 150, T_DISPLAY, (r, x, y, w, h, hov) -> fieldset(r, x, y, w, h, tr("show").getString()));
        String[] ids = {"header", "status", "percent", "bar", "stored", "inout", "net", "eta", "graph", "stats", "render", "frame"};
        int[] flags = {TileCoreMonitor.SHOW_HEADER, TileCoreMonitor.SHOW_STATUS, TileCoreMonitor.SHOW_PERCENT, TileCoreMonitor.SHOW_BAR,
                TileCoreMonitor.SHOW_STORED, TileCoreMonitor.SHOW_INOUT, TileCoreMonitor.SHOW_NET, TileCoreMonitor.SHOW_ETA,
                TileCoreMonitor.SHOW_GRAPH, TileCoreMonitor.SHOW_STATS, TileCoreMonitor.SHOW_RENDER, TileCoreMonitor.SHOW_FRAME};
        for (int i = 0; i < ids.length; i++) {
            int flag = flags[i];
            String name = tr("show." + ids[i]).getString();
            click(14, 48 + i * 11, 134, 10, T_DISPLAY, (r, x, y, w, h, hov) -> check(r, x, y, w, h, name, tile.isShown(flag), hov, false), () -> {
                good(tile.isShown(flag) ? "msg.hidden" : "msg.shown", name);
                tile.sendPacketToServer(o -> o.writeInt(tile.show.get() ^ flag), TileCoreMonitor.MSG_SHOW);
            }).setTooltip(() -> tipState(Component.literal(name), onOff(tile.isShown(flag)), tr("show.info")));
        }

        // Unit: a player choice (owner, from #99): Mine / OP / RF / FE / J; new monitors start on OP
        // #212: one pill per pick-one row (was radio dots over two rows)
        paint(160, 36, 130, 31, T_DISPLAY, (r, x, y, w, h, hov) -> fieldset(r, x, y, w, h, tr("unit").getString()));
        String[] units = {tr("unit.mine").getString(), "OP", "RF", "FE", "J"};
        strip(166, 49, 118, T_DISPLAY, tr("unit").getString(), "unit.info", units, () -> clamp(tile.unit.get(), 4), i -> sendLook(null, i, -1));

        paint(160, 71, 130, 31, T_DISPLAY, (r, x, y, w, h, hov) -> fieldset(r, x, y, w, h, tr("graph").getString()));
        strip(166, 84, 118, T_DISPLAY, tr("graph").getString(), "graph.info", new String[]{tr("graph.0").getString(), tr("graph.1").getString(), tr("graph.2").getString()},
                () -> clamp(tile.screenRange.get(), 2), i -> tile.sendPacketToServer(o -> o.writeByte(i), TileCoreMonitor.MSG_SCREEN_RANGE));

        // #207: "full / empty" had 38 px beside the stepper; it starts right after the stepper now
        paint(160, 106, 130, 31, T_DISPLAY, (r, x, y, w, h, hov) -> {
            fieldset(r, x, y, w, h, tr("target").getString());
            str(r, fit(target.value() == 0 ? tr("target.none").getString() : "%", w - 62), x + 62, y + 16, muted());
        });
        target = stepper(166, 119, 52, T_DISPLAY, PERCENT, () -> tile.target.get(), v -> Long.toString(v), v -> sendLook(null, -1, -1),
                tr("target"), tr("target.info1"), tr("target.info2"));

    }

    /**
     * The Settings window's name field, Save and background radios (#167; was on the Display page), drawn the monitor's
     * way: body top-left at (x, y) in the window. Their heading and label are the window's own (SidePanel).
     */
    private void buildLook(int x, int y) {
        nameField = input(x, y + 48, 130, T_SETTINGS, tile.name.get(), 32, () -> tip(tr("name"), tr("name.info")));
        click(x + 136, y + 47, 40, 14, T_SETTINGS, (r, bx, by, w, h, hov) -> button(r, bx, by, w, h, tr("save").getString(), false, hov, false), () -> {
            sendLook(nameField.getValue().trim(), -1, -1);
            good("msg.saved_look");
        }).setTooltip(() -> tip(tr("save_look"), tr("save_look.info")));
        strip(x, y + 78, 120, T_SETTINGS, tr("bg").getString(), "bg.info", new String[]{tr("bg.0").getString(), "75%", "50%"},
                () -> clamp(tile.bgAlpha.get(), 2), i -> sendLook(null, -1, i));
    }

    /**
     * Sends the look settings (name, unit, warn, alarm, ETA target, background); null / -1 = keep. Levels the player is
     * stepping send their new value, not the synced one that has not caught up yet.
     */
    private void sendLook(String name, int unit, int bg) {
        String n = name != null ? name : tile.name.get();
        int u = unit >= 0 ? unit : tile.unit.get(), b = bg >= 0 ? bg : tile.bgAlpha.get();
        int w = (int) warn.value(), a = (int) alarm.value(), t = (int) target.value();
        tile.sendPacketToServer(o -> { o.writeString(n); o.writeByte(u); o.writeByte(w); o.writeByte(a); o.writeByte(t); o.writeByte(b); }, TileCoreMonitor.MSG_LOOK);
    }

    // ### Control (mockup board "Controls")

    private void buildControl() {
        forKinds(K_CORE, this::buildCoreControl);
        forKinds(K_COMPACT, this::buildCompactControl);
        forKinds(K_RIFT, this::buildRiftControl);
        forKinds(K_REACTOR, this::buildReactorControl);
        // every core kind (and a reactor, #15): watch a Rift channel instead (#107)
        forKinds(K_CORES | K_REACTOR, () -> {
            paint(8, 116, 140, 10, T_CONTROL, (r, x, y, w, h, hov) -> str(r, tr("rift.heading").getString(), x, y, head()));
            click(8, 128, 140, 16, T_CONTROL, (r, x, y, w, h, hov) -> button(r, x, y, w, h, tr("rift.watch").getString(), false, hov, false),
                    this::pickChannel).setTooltip(() -> tip(tr("rift.watch"), tr("rift.watch.info"), tr("rift.not_member")));
        });
    }

    // ### Control for a Compact Core and a Rift channel (#107)

    private void buildCompactControl() {
        paint(8, 36, 140, 10, T_CONTROL, (r, x, y, w, h, hov) -> str(r, tr("compact_core").getString(), x, y, head()));
        paint(8, 48, 140, 52, T_CONTROL, (r, x, y, w, h, hov) -> {
            boolean live = tile.loaded.get();
            int tint = card(r, x, y, w, h, !tile.isLinked() ? CoreMonitorLogic.CARD_BAD : !live ? CoreMonitorLogic.CARD_IDLE : CoreMonitorLogic.CARD_ACTIVE);
            str(r, fit(tile.isLinked() ? tr("compact.tier_line", tierName(tile)).getString() : tr("card.unlinked").getString(), w - 12), x + 7, y + 5, cardText(tint));
            if (!tile.isLinked()) return;
            long net = tile.input.get() - tile.output.get();
            str(r, fit(tr("card.stored", NumberFormat.shortNum(tile.toUnit(tile.stored.get())), NumberFormat.shortNum(tile.toUnit(tile.capacity.get())), tile.unitName()).getString(), w - 12), x + 7, y + 17, cardText(tint));
            str(r, fit(tr("card.net", signed(net), tile.unitName()).getString(), w - 12), x + 7, y + 28, cardText(tint));
            str(r, fit(tr(live ? "card.running" : "card.last_values").getString(), w - 12), x + 7, y + 39, cardText(tint));
        }).setTooltip(() -> tip(tr("compact_core"), tr("compact.info")));
        paint(156, 36, 134, 80, T_CONTROL, (r, x, y, w, h, hov) -> r.drawWordWrap(tr("compact.link"), x, y, (int) w, muted()));
    }

    /** #15: the reactor's state and numbers (read only), how to link one, and how to keep it safe. */
    private void buildReactorControl() {
        paint(8, 36, 140, 10, T_CONTROL, (r, x, y, w, h, hov) -> str(r, tr("reactor.heading").getString(), x, y, head()));
        paint(8, 48, 140, 64, T_CONTROL, (r, x, y, w, h, hov) -> {
            boolean live = tile.loaded.get();
            CoreMonitorLogic.Word word = tile.word();
            int tint = card(r, x, y, w, h, !tile.isLinked() || live && word.state == StatusState.STOPPED ? CoreMonitorLogic.CARD_BAD
                    : !live ? CoreMonitorLogic.CARD_IDLE : CoreMonitorLogic.CARD_ACTIVE);
            if (!tile.isLinked()) {
                r.drawWordWrap(Component.literal(StatusBox.prefixed(tr("card.unlinked").getString(), StatusState.STOPPED)), x + 7, y + 5, (int) w - 12, cardWord(StatusState.STOPPED, tint));
                return;
            }
            ReactorReading rd = tile.reactorNow();
            str(r, fit(StatusBox.prefixed(Component.translatable(word.screenKey()).getString(), word.state), w - 12), x + 7, y + 4, cardWord(word.state, tint));
            str(r, fit(tr("reactor.card.temp", ReactorWatch.temp(rd.temperature())).getString(), w - 12), x + 7, y + 15, cardText(tint));
            str(r, fit(tr("reactor.card.field", NumberFormat.percent(rd.fieldPct()), NumberFormat.percent(rd.saturationPct())).getString(), w - 12), x + 7, y + 26, cardText(tint));
            str(r, fit(tr("reactor.card.fuel", NumberFormat.percent(rd.fuelPct())).getString(), w - 12), x + 7, y + 37, cardText(tint));
            str(r, fit(tr(live ? "reactor.card.net" : "card.last_values", signed(rd.net()), tile.unitName()).getString(), w - 12), x + 7, y + 48, cardText(tint));
        }).setTooltip(() -> tip(tr("reactor.heading"), tr("reactor.card.info")));
        paint(156, 36, 134, 150, T_CONTROL, (r, x, y, w, h, hov) -> {
            int ly = (int) y;
            for (Component c : new Component[]{tr("reactor.link"), tr("reactor.safe_note")}) {
                r.drawWordWrap(c, x, ly, (int) w, muted());
                ly += font().wordWrapHeight(c, (int) w) + 4;
            }
        });
    }

    private void buildRiftControl() {
        paint(8, 36, 140, 10, T_CONTROL, (r, x, y, w, h, hov) -> str(r, tr("rift.heading").getString(), x, y, head()));
        paint(8, 48, 140, 62, T_CONTROL, (r, x, y, w, h, hov) -> {
            boolean linked = tile.isLinked();
            CoreMonitorLogic.Word word = tile.word();
            int tint = card(r, x, y, w, h, !linked ? CoreMonitorLogic.CARD_BAD : tile.riftColour.get());
            String name = !linked ? tr("rift.none").getString() : tile.riftName.get().isEmpty() ? tr("rift.gone").getString() : tile.riftName.get();
            str(r, fit(name, w - 12), x + 7, y + 5, cardText(tint)); // #209: the channel's colour is the card's tint and bar
            if (!linked) {
                r.drawWordWrap(tr("rift.pick_hint"), x + 7, y + 17, (int) w - 12, cardText(tint));
                return;
            }
            str(r, fit(StatusBox.prefixed(Component.translatable(word.screenKey()).getString(), word.state), w - 12), x + 7, y + 16, cardWord(word.state, tint));
            str(r, fit(tr("rift.members", tile.online.get(), tile.members.get()).getString(), w - 12), x + 7, y + 27, cardText(tint));
            str(r, fit(tr("card.stored", NumberFormat.shortNum(tile.toUnit(tile.stored.get())), NumberFormat.shortNum(tile.toUnit(tile.capacity.get())), tile.unitName()).getString(), w - 12), x + 7, y + 38, cardText(tint));
            str(r, fit(tr("rift.flow", NumberFormat.shortNum(tile.toUnit(tile.input.get())), NumberFormat.shortNum(tile.toUnit(tile.output.get())), tile.unitName()).getString(), w - 12), x + 7, y + 49, cardText(tint));
        }).setTooltip(() -> tip(tr("rift.heading"), tr("rift.card.info"), tr("rift.not_member")));
        click(8, 114, 140, 16, T_CONTROL, (r, x, y, w, h, hov) -> button(r, x, y, w, h, tr(tile.isLinked() ? "rift.change" : "rift.pick").getString(), false, hov, false),
                this::pickChannel).setTooltip(() -> tip(tr(tile.isLinked() ? "rift.change" : "rift.pick"), tr("rift.watch.info")));
        paint(156, 36, 134, 120, T_CONTROL, (r, x, y, w, h, hov) -> {
            int ly = (int) y;
            for (Component c : new Component[]{tr("rift.what"), tr("rift.not_member"), tr("rift.core_link")}) {
                r.drawWordWrap(c, x, ly, (int) w, muted());
                ly += font().wordWrapHeight(c, (int) w) + 4;
            }
        });
    }

    private void requestChannels() {
        tile.sendPacketToServer(o -> {}, TileCoreMonitor.MSG_CHANNELS);
    }

    /** Opens the shared channel list (#93) over this screen; a pick (or "No channel") goes to the server. */
    private void pickChannel() {
        requestChannels();
        good("msg.pick_channel");
        dev.restjack.draconicascension.ui.ChannelPicker.open(tr("rift.pick_title"), tile.channelRows, tile.watchesRift() ? tile.riftChannel.get() : "", row -> {
            String id = row.has(dev.restjack.draconicascension.ui.ChannelRows.ID) ? row.get(dev.restjack.draconicascension.ui.ChannelRows.ID).getAsString() : "";
            tile.sendPacketToServer(o -> o.writeString(id), TileCoreMonitor.MSG_RIFT_PICK);
        });
    }

    private void buildCoreControl() {
        paint(8, 36, 140, 10, T_CONTROL, (r, x, y, w, h, hov) -> str(r, tr("power").getString(), x, y, head()));
        // #86: Locate the core is in the side column. #212: a soft card tinted by the core's state, the word with its icon
        paint(8, 48, 140, 40, T_CONTROL, (r, x, y, w, h, hov) -> {
            boolean on = tile.coreActive.get(), live = tile.loaded.get();
            StatusState st = !tile.isLinked() || !on ? StatusState.STOPPED : !live ? StatusState.WAITING : StatusState.WORKING;
            int tint = card(r, x, y, w, h, !tile.isLinked() || !live ? CoreMonitorLogic.CARD_IDLE : on ? CoreMonitorLogic.CARD_ACTIVE : CoreMonitorLogic.CARD_BAD);
            String word = StatusBox.prefixed(tr(!tile.isLinked() ? "card.unlinked" : !live ? notSeen("card.unloaded", "card.not_built") : on ? "card.active" : "card.inactive").getString(), st);
            int ww = font().width(word);
            str(r, word, x + w - 5 - ww, y + 5, cardWord(st, tint)); // #283: reads on the tinted card
            str(r, fit(tr("card.tier", tile.tier.get()).getString(), w - ww - 16), x + 7, y + 5, cardText(tint));
            long net = tile.input.get() - tile.output.get();
            String state = tr(!tile.isLinked() ? "card.link_first" : !live ? notSeen("card.last_values", "card.no_core") : on ? "card.running" : "card.stopped").getString();
            String amount = !tile.isLinked() ? "" : on
                    ? tr("card.net", signed(net), tile.unitName()).getString()
                    : tr("card.kept", NumberFormat.shortNum(tile.toUnit(tile.stored.get())), tile.unitName()).getString();
            str(r, fit(state, w - 12), x + 7, y + 16, cardText(tint));
            str(r, fit(amount, w - 12), x + 7, y + 27, cardText(tint));
        }).setTooltip(() -> tip(tr("power"), tr("power.info")));
        // #212: a "Core on" switch (was a big red "Deactivate core" button for a normal on / off)
        click(8, 92, 140, 14, T_CONTROL, (r, x, y, w, h, hov) -> check(r, x, y, w, h, tr("core_on").getString(), tile.coreActive.get(), hov, false),
                () -> {
                    if (!tile.isLinked()) bad("msg.no_link");
                    else if (!tile.loaded.get()) bad(notSeen("msg.not_loaded", "msg.not_built"));
                    else {
                        good(tile.coreActive.get() ? "msg.deactivating" : "msg.activating");
                        tile.sendPacketToServer(o -> {}, TileCoreMonitor.MSG_TOGGLE_CORE);
                    }
                }).setTooltip(() -> tipState(tr("core_on"), onOff(tile.coreActive.get()), tr(tile.coreActive.get() ? "deactivate" : "activate"),
                tr("toggle.info1"), tr("toggle.info2"), tr("toggle.info3")));

        // next tier preview: #212 / #207: the heading has the whole width (the < T > arrows went: click a tier below)
        paint(156, 36, 134, 10, T_CONTROL, (r, x, y, w, h, hov) -> str(r, fit(tr("preview").getString(), w), x, y, head()));
        paint(156, 50, 65, 36, T_CONTROL, (r, x, y, w, h, hov) -> {
            int cur = Math.max(1, tile.tier.get());
            FlatButton.card(r, x, y, w, h);
            str(r, fit(tr("tier_now", cur).getString(), w - 8), x + 4, y + 4, muted());
            str(r, fit(capText(cur), w - 8), x + 4, y + 15, ListColours.on(0xFFFFAA00));
            str(r, fit(tr("blocks", total(blockCounts(cur))).getString(), w - 8), x + 4, y + 26, muted());
        });
        paint(225, 50, 65, 36, T_CONTROL, (r, x, y, w, h, hov) -> {
            int t = preview(), cur = Math.max(1, tile.tier.get());
            FlatButton.card(r, x, y, w, h);
            str(r, fit(tr("tier_n", t).getString(), w - 8), x + 4, y + 4, muted());
            str(r, fit(capText(t), w - 8), x + 4, y + 15, ListColours.on(0xFF55FF55));
            long cap = capacity(t), now = capacity(cur);
            String ratio = (cap < 0 ? tr("ratio.unlimited") : now <= 0 || t == cur ? tr("ratio.current") : cap >= now
                    ? tr("ratio.times", NumberFormat.decimal(cap / (double) now)) : tr("ratio.percent", String.format(Locale.ROOT, "%.0f", cap * 100D / now))).getString();
            str(r, fit(ratio, w - 8), x + 4, y + 26, muted());
        });
        paint(156, 90, 134, 48, T_CONTROL, (r, x, y, w, h, hov) -> {
            FlatButton.card(r, x, y, w, h);
            int t = preview();
            str(r, fit(tr("needs", t).getString(), w - 10), x + 5, y + 4, head());
            int row = 0;
            for (var e : blockCounts(t).entrySet()) {
                if (row == 2) break;
                String amount = Integer.toString(e.getValue());
                int aw = font().width(amount);
                str(r, amount, x + w - 5 - aw, y + 15 + row * 10, ListColours.on(0xFF55FF55));
                str(r, fit(e.getKey().getName().getString(), w - aw - 16), x + 5, y + 15 + row * 10, text());
                row++;
            }
            str(r, fit(stabilizers(t), w - 10), x + 5, y + 15 + row * 10, text());
        }).setTooltip(this::needsTip);
        paint(156, TIER_Y - 10, 134, 10, T_CONTROL, (r, x, y, w, h, hov) -> str(r, tr("all_tiers").getString(), x, y, head()));
        for (int i = 0; i < TileEnergyCore.MAX_TIER; i++) {
            int t = i + 1;
            // #212: flat cells, the current tier picked blue, the previewed one lilac
            click(156 + (i % 2) * 68, TIER_Y + (i / 2) * PICK_STEP, 66, PICK_H, T_CONTROL, (r, x, y, w, h, hov) -> {
                int cur = Math.max(1, tile.tier.get()), c;
                if (t == cur || t != preview()) c = FlatButton.face(r, x, y, w, h, hov, t == cur, true);
                else {
                    FlatButton.rounded(r, x, y, w, h, ListColours.picked(), FlatButton.ON_EDGE);
                    c = ListColours.pickedText();
                }
                str(r, fit("T" + t + " · " + shortCap(t), w - 6), x + 3, y + (h - 8) / 2, c);
            }, () -> {
                previewTier = t;
                good("msg.preview", t);
            }).setTooltip(() -> tip(tr("tier_cap", t, capText(t)), tr("tier.info")));
        }
    }

    private static String stabilizers(int tier) {
        return tr(tier >= TileEnergyCore.ADV_STABILIZER_TIER ? "stabilizers_adv" : "stabilizers").getString();
    }

    /** Every block the previewed tier needs, with the change from the current tier. */
    private List<Component> needsTip() {
        int t = preview(), cur = Math.max(1, tile.tier.get());
        List<Component> out = new ArrayList<>();
        out.add(tr("needs", t));
        Map<Block, Integer> have = blockCounts(cur);
        for (var e : blockCounts(t).entrySet()) {
            int diff = e.getValue() - have.getOrDefault(e.getKey(), 0);
            out.add(Component.literal(e.getValue() + " × " + e.getKey().getName().getString()
                    + (t != cur && diff != 0 ? " (" + (diff > 0 ? "+" : "") + diff + ")" : "")).withStyle(ChatFormatting.GRAY));
        }
        out.add(Component.literal(stabilizers(t)).withStyle(ChatFormatting.GRAY));
        return out;
    }

    private int preview() {
        if (previewTier < 1) previewTier = Math.min(TileEnergyCore.MAX_TIER, Math.max(1, tile.tier.get() + 1));
        return previewTier;
    }

    private static long capacity(int tier) {
        Long[] caps = DEConfig.coreCapacity;
        return tier < 1 || tier > caps.length ? 0 : caps[tier - 1];
    }

    private String capText(int tier) {
        long c = capacity(tier);
        return c < 0 ? tr("unlimited").getString() : NumberFormat.shortNum(tile.toUnit(c)) + " " + tile.unitName();
    }

    /** #207: "∞" for an unlimited tier in the small tier cells ("Unlimited" was cut to "Unlimit..."); the tooltip says it in words. */
    private String shortCap(int tier) {
        long c = capacity(tier);
        return c < 0 ? "\u221e" : NumberFormat.shortNum(tile.toUnit(c));
    }

    private static int total(Map<Block, Integer> m) {
        int n = 0;
        for (int v : m.values()) n += v;
        return n;
    }

    private static final Map<Integer, Map<Block, Integer>> COUNTS = new java.util.HashMap<>();

    /** Blocks of each type in a tier's structure, not counting the core itself. */
    private static Map<Block, Integer> blockCounts(int tier) {
        return COUNTS.computeIfAbsent(tier, t -> {
            Map<Block, Integer> out = new LinkedHashMap<>();
            MultiBlockDefinition def = MultiBlockManager.getDefinition(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "energy_core_" + t));
            if (def == null) return out;
            for (MultiBlockPart part : def.getBlocks().values()) {
                if (part instanceof EmptyPart) continue;
                Block b = part.getFirstValidBlock();
                if (b == DEContent.ENERGY_CORE.get() || b.defaultBlockState().isAir()) continue;
                out.merge(b, 1, Integer::sum);
            }
            return out;
        });
    }

    // ### Pylons (mockup board "Pylons")

    private void requestPylons() {
        tile.sendPacketToServer(out -> {}, TileCoreMonitor.MSG_PYLONS);
    }

    private TileCoreMonitor.PylonRow pylon(int row) {
        var list = tile.clientPylons;
        return row < list.size() ? list.get(row) : null;
    }

    private void buildPylons() {
        // #212: a flat card; 18 px rows (style guide 1b); "N more" on the heading row
        paint(8, PYLONS_Y, W - 16, PYLONS_H, T_PYLONS, (r, x, y, w, h, hov) -> {
            fieldset(r, x, y, w, h, tr("pylons").getString());
            if (tile.clientPylons.isEmpty()) {
                str(r, fit(tr(tile.loaded.get() ? "pylons.none" : notSeen("pylons.unloaded", "pylons.not_built")).getString(), w - 12), x + 6, y + 16, muted());
            } else if (tile.clientPylons.size() > PYLON_ROWS) {
                String more = tr("pylons.more", tile.clientPylons.size() - PYLON_ROWS).getString();
                str(r, more, x + w - 6 - font().width(more), y + 3, muted());
            }
        });
        int rowW = W - 28;
        for (int i = 0; i < PYLON_ROWS; i++) {
            int row = i, ry = PYLON_ROW_Y + i * PYLON_ROW;
            paint(14, ry, rowW, PYLON_ROW, T_PYLONS, (r, x, y, w, h, hov) -> {
                var p = pylon(row);
                if (p == null) return;
                if (row > 0) r.rect(x, y, w, 1, FlatButton.divider());
                // #212: "0/t" for a pylon that moves nothing (was "-0/t"); the sign says the way, the colour only helps
                String rate = (p.rate() == 0 ? "" : p.input() ? "+" : "-") + NumberFormat.shortNum(tile.toUnit(p.rate())) + "/t";
                int rw = font().width(rate);
                str(r, rate, x + w - 80 - rw, y + 5, p.rate() == 0 ? muted() : ListColours.on(p.input() ? 0xFF55FF55 : 0xFFFF5555));
                str(r, fit(coords(p.pos()), w - 90 - rw), x + 4, y + 5, text());
            }).setTooltip(() -> {
                var p = pylon(row);
                return p == null ? List.of() : tip(tr("pylon_at", coords(p.pos())), tr(p.input() ? "pylon.input" : "pylon.output"));
            });
            GuiButton pinBtn = click(14 + rowW - 74, ry + 2, 16, 14, T_PYLONS, (r, x, y, w, h, hov) -> {
                var p = pylon(row);
                if (p == null) return;
                boolean lit = LocateButton.isOn(tile.linkDim.get(), p.pos());
                button(r, x, y, w, h, "", lit, hov, false);
                LocateButton.drawEye(r, x + 3, y + 2.5, lit, hov, true); // #242: the shared eye, tinted (white was lost on the light button)
            }, () -> {
                var p = pylon(row);
                if (p == null) {
                    say(AMBER, ScreenKit.loading());
                    return;
                }
                // Shared Locate (#91): through-walls box (30 s, click again to stop) and a chat waypoint; the server adds a particle column.
                say(GOOD, LocateButton.click(tile.linkDim.get(), tile.getBlockPos(), p.pos(), Component.translatable("block.draconicevolution.energy_pylon")));
                if (LocateButton.isOn(tile.linkDim.get(), p.pos())) tile.sendPacketToServer(o -> o.writePos(p.pos()), TileCoreMonitor.MSG_PYLON_LOCATE);
            });
            pinBtn.setTooltip(() -> {
                var p = pylon(row);
                return LocateButton.tooltip(p != null && LocateButton.isOn(tile.linkDim.get(), p.pos()));
            });
            pinBtn.setEnabled(() -> shown(T_PYLONS) && pylon(row) != null);
            // #212: an In | Out pill, the pylon's way picked (was an all-caps INPUT / OUTPUT button that read as a state)
            List<Component> ways = List.of(tr("pylon.in"), tr("pylon.out"));
            GuiButton flipBtn = click(14 + rowW - 54, ry + 2, 52, 14, T_PYLONS, (r, x, y, w, h, hov) -> {
                var p = pylon(row);
                if (p == null) return;
                SegmentStrip.draw(r, font(), x, y, w, h, ways, p.input() ? 0 : 1, hov ? (p.input() ? 1 : 0) : -1, k -> true, -1);
            }, () -> {
                var p = pylon(row);
                if (p == null) {
                    say(AMBER, ScreenKit.loading());
                    return;
                }
                good(p.input() ? "msg.to_output" : "msg.to_input", coords(p.pos()));
                tile.sendPacketToServer(o -> o.writePos(p.pos()), TileCoreMonitor.MSG_PYLON_FLIP);
            });
            flipBtn.setTooltip(() -> tip(tr("flip"), tr("flip.info")));
            flipBtn.setEnabled(() -> shown(T_PYLONS) && pylon(row) != null);
        }

        // Rate limits: the shared number steps (#88), steps of 1k OP/t; each change goes to the core at once
        // #208 / #207: each name sits above its stepper (they touched the "-" buttons) and the steppers are wide enough for "Unlimited"
        paint(8, LIM_Y, W - 16, LIM_H, T_PYLONS, (r, x, y, w, h, hov) -> {
            fieldset(r, x, y, w, h, tr("lim").getString());
            str(r, fit(tr("lim.in").getString(), 84), x + 6, y + 13, muted());
            str(r, fit(tr("lim.out").getString(), 84), x + 98, y + 13, muted());
            str(r, fit(tr("lim.reserve").getString(), 84), x + 190, y + 13, muted());
        }).setTooltip(() -> tip(tr("lim"), tr("lim.info1"), tr("lim.info2")));
        limIn = stepper(14, LIM_STEP_Y, 84, T_PYLONS, RATE, () -> tile.limIn.get(), this::rateText, v -> sendLimits(),
                tr("lim.in.tip"), tr("lim.info1"), tr("lim.info2"));
        limOut = stepper(106, LIM_STEP_Y, 84, T_PYLONS, RATE, () -> tile.limOut.get(), this::rateText, v -> sendLimits(),
                tr("lim.out.tip"), tr("lim.info1"), tr("lim.info2"));
        reserve = stepper(198, LIM_STEP_Y, 84, T_PYLONS, PERCENT, () -> tile.limReserve.get(), v -> Long.toString(v), v -> sendLimits(),
                tr("lim.reserve.tip"), tr("lim.reserve.info"));
    }

    /** "Unlimited" for 0, else the short number ("12.5k"). */
    private String rateText(long v) {
        return v <= 0 ? tr("unlimited").getString() : NumberFormat.shortNum(v);
    }

    /**
     * #175: the key for a core the monitor does not see: {@code unloaded} when its chunk is not loaded, {@code notBuilt}
     * when the chunk is loaded but no core is built at the linked spot.
     */
    private String notSeen(String unloaded, String notBuilt) {
        return tile.missing() == CoreMonitorLogic.Missing.NOT_BUILT ? notBuilt : unloaded;
    }

    /** Sends the three limits (the ones being stepped at their new value); needs a linked, loaded core. */
    private boolean sendLimits() {
        if (!tile.isLinked()) {
            bad("msg.no_link");
            return false;
        }
        if (!tile.loaded.get()) {
            bad(notSeen("msg.not_loaded", "msg.not_built"));
            return false;
        }
        long a = limIn.value(), b = limOut.value();
        int c = (int) reserve.value();
        tile.sendPacketToServer(o -> { o.writeLong(a); o.writeLong(b); o.writeByte(c); }, TileCoreMonitor.MSG_LIMITS);
        return true;
    }

    // ### Alerts (#123: the shared alert model, a TEST per way)

    /** #207: an alert way's name (switch and word) and its Test button; together they end at x 148 as before. */
    static final int ALERT_NAME_W = 102, ALERT_TEST_W = 30;

    private void buildAlerts() {
        paint(8, ALERTS_Y, 146, ALERTS_H, T_ALERTS, (r, x, y, w, h, hov) -> fieldset(r, x, y, w, h, tr("alerts.by").getString()));
        Alerts.Channel[] ways = Alerts.Channel.values();
        for (int i = 0; i < ways.length; i++) {
            Alerts.Channel c = ways[i];
            int y = ALERT_ROW_Y + i * PICK_STEP;
            String name = Component.translatable(c.key()).getString();
            // #207: the name gets 102 px and Test 30 px (were 98 and 34), so "Also to my team" shows whole in both fonts
            click(14, y, ALERT_NAME_W, PICK_H, T_ALERTS, (r, x, yy, w, h, hov) -> check(r, x, yy, w, h, name, Alerts.on(tile.alerts.get(), c), hov, false), () -> {
                boolean turningOn = !Alerts.on(tile.alerts.get(), c);
                int bits = Alerts.toggle(tile.alerts.get(), c);
                tile.sendPacketToServer(o -> { o.writeInt(bits); o.writeByte(tile.redstoneMode.get()); }, TileCoreMonitor.MSG_ALERTS);
                say(GOOD, Component.translatable(turningOn ? Alerts.MSG_ON : Alerts.MSG_OFF, name));
            }).setTooltip(() -> tipState(Component.literal(name), onOff(Alerts.on(tile.alerts.get(), c)), Component.translatable(c.info())));
            click(14 + ALERT_NAME_W + 2, y, ALERT_TEST_W, PICK_H, T_ALERTS, (r, x, yy, w, h, hov) -> button(r, x, yy, w, h, Component.translatable(Alerts.TEST).getString(), false, hov, !tile.isLinked()), () -> {
                if (!tile.isLinked()) {
                    bad("msg.no_link");
                    return;
                }
                tile.sendPacketToServer(o -> o.writeByte(c.bit), TileCoreMonitor.MSG_ALERT_TEST);
                say(GOOD, Component.translatable(Alerts.MSG_TESTED, name));
            }).setTooltip(() -> tip(Component.translatable(Alerts.TEST).append(" · " + name), Component.translatable(c == Alerts.Channel.TEAM ? Alerts.TEST_TEAM_INFO : Alerts.TEST_INFO)));
        }
        forKinds(K_CORE, () -> whenLines("alerts.when.low", "alerts.when.stabilizer", "alerts.when.off", "alerts.who"));
        forKinds(K_COMPACT, () -> whenLines("alerts.when.low", "alerts.who"));
        forKinds(K_RIFT, this::buildRiftWhen);
        forKinds(K_REACTOR, this::buildReactorWhen);

        paint(160, 36, 130, 70, T_ALERTS, (r, x, y, w, h, hov) -> {
            fieldset(r, x, y, w, h, tr("levels").getString());
            str(r, fit(tr("warn.line").getString(), w - 12), x + 6, y + 12, text());
            str(r, fit(tr("alarm.line").getString(), w - 12), x + 6, y + 40, text());
            str(r, "%", x + 82, y + 25, muted());
            str(r, "%", x + 82, y + 53, muted());
        });
        warn = stepper(166, 59, 52, T_ALERTS, PERCENT, () -> tile.warnAt.get(), v -> Long.toString(v), v -> {
            sendLook(null, -1, -1);
            good("msg.warn", v);
        }, tr("warn"), tr("warn.info"));
        alarm = stepper(166, 87, 52, T_ALERTS, PERCENT, () -> tile.alarmAt.get(), v -> Long.toString(v), v -> {
            sendLook(null, -1, -1);
            good("msg.alarm", v);
        }, tr("alarm"), tr("alarm.info"));
        // the bell at the block while the alarm rings (the Rift Meter's sound, now every kind's, #107)
        click(160, 110, 130, 10, T_ALERTS, (r, x, y, w, h, hov) -> check(r, x, y, w, h, tr("bell").getString(), tile.bell.get(), hov, false), () -> {
            boolean on = !tile.bell.get();
            sendAlarms(tile.flowBelow.get(), flags(AL_BELL, on), tile.alarmRedstone.get(), tile.comparatorMode.get());
            good(on ? "msg.bell_on" : "msg.bell_off");
        }).setTooltip(() -> tipState(tr("bell"), onOff(tile.bell.get()), tr("bell.info")));
        paint(160, 124, 130, 78, T_ALERTS, (r, x, y, w, h, hov) -> r.drawWordWrap(tr("levels.info"), x + 2, y + 2, (int) w - 4, muted()));
    }

    /** The "Alert when" box as plain lines (the Energy Core's and Compact Core's fixed conditions). */
    private void whenLines(String... keys) {
        paint(8, 104, 146, 98, T_ALERTS, (r, x, y, w, h, hov) -> {
            fieldset(r, x, y, w, h, tr("alerts.when").getString());
            int ly = (int) y + 12;
            for (String k : keys) {
                Component line = tr(k, alarm.value());
                r.drawWordWrap(line, x + 6, ly, (int) w - 12, k.equals("alerts.who") ? muted() : text());
                ly += font().wordWrapHeight(line, (int) w - 12) + 3;
            }
        });
    }

    private static final int AL_OFFLINE = TileCoreMonitor.AL_OFFLINE, AL_SOURCE = TileCoreMonitor.AL_SOURCE, AL_JOIN = TileCoreMonitor.AL_JOIN, AL_BELL = TileCoreMonitor.AL_BELL;

    /** The alarm flags now, with {@code bit} set to {@code on}. */
    private int flags(int bit, boolean on) {
        int f = (tile.onOffline.get() ? AL_OFFLINE : 0) | (tile.onSource.get() ? AL_SOURCE : 0) | (tile.onJoin.get() ? AL_JOIN : 0) | (tile.bell.get() ? AL_BELL : 0);
        return on ? f | bit : f & ~bit;
    }

    private void sendAlarms(long flowBelow, int flags, int alarmRs, int cmp) {
        tile.sendPacketToServer(o -> {
            o.writeLong(flowBelow);
            o.writeByte(flags);
            o.writeByte(alarmRs);
            o.writeByte(cmp);
        }, TileCoreMonitor.MSG_ALARMS);
    }

    /** A Rift channel's conditions (#96, the Rift Meter's alarms): store below the alarm level, flow below, a member offline, no source, someone joined. */
    private void buildRiftWhen() {
        paint(8, 104, 146, 98, T_ALERTS, (r, x, y, w, h, hov) -> {
            fieldset(r, x, y, w, h, tr("alerts.when").getString());
            str(r, fit(tr("alerts.when.rift_low", alarm.value()).getString(), w - 12), x + 6, y + 12, text());
            str(r, fit(tr("flow_below").getString(), w - 12), x + 6, y + 62, text());
        });
        String[] keys = {"offline", "source", "joined"};
        int[] bits = {AL_OFFLINE, AL_SOURCE, AL_JOIN};
        for (int i = 0; i < keys.length; i++) {
            String k = keys[i];
            int bit = bits[i];
            click(14, 126 + i * 12, 134, 10, T_ALERTS, (r, x, y, w, h, hov) -> check(r, x, y, w, h, tr("alerts.when." + k).getString(), (flags(0, false) & bit) != 0, hov, false), () -> {
                boolean on = (flags(0, false) & bit) == 0;
                sendAlarms(tile.flowBelow.get(), flags(bit, on), tile.alarmRedstone.get(), tile.comparatorMode.get());
                say(GOOD, Component.translatable(on ? Alerts.MSG_ON : Alerts.MSG_OFF, tr("alerts.when." + k)));
            }).setTooltip(() -> tipState(tr("alerts.when." + k), onOff((flags(0, false) & bit) != 0), tr("alerts.when." + k + ".info")));
        }
        flowBelow = stepper(14, 178, 134, T_ALERTS, FLOW, () -> tile.flowBelow.get(), v -> v <= 0 ? tr("off").getString() : NumberFormat.opt(v),
                v -> sendAlarms(v, flags(0, false), tile.alarmRedstone.get(), tile.comparatorMode.get()), tr("flow_below"), tr("flow_below.info"));
    }

    /**
     * #15: a reactor's conditions: the field below the alarm level, temperature above, fuel conversion at, and the
     * optional "Shut down on alarm" (Draconic's own Shutdown, off by default).
     */
    private void buildReactorWhen() {
        paint(8, 104, 146, 98, T_ALERTS, (r, x, y, w, h, hov) -> {
            fieldset(r, x, y, w, h, tr("alerts.when").getString());
            str(r, fit(tr("alerts.when.r_field", alarm.value()).getString(), w - 12), x + 6, y + 11, text());
            str(r, fit(tr("temp_above").getString(), w - 12), x + 6, y + 23, text());
            str(r, fit(tr("fuel_above").getString(), w - 12), x + 6, y + 49, text());
            str(r, "%", x + 98, y + 61, muted());
        });
        tempAbove = stepper(14, 137, 134, T_ALERTS, TEMP, () -> tile.tempAbove.get(), v -> v <= 0 ? tr("off").getString() : ReactorWatch.temp(v),
                v -> sendReactor(), tr("temp_above"), tr("temp_above.info"));
        fuelAbove = stepper(14, 163, 82, T_ALERTS, PERCENT, () -> tile.fuelAbove.get(), v -> v <= 0 ? tr("off").getString() : Long.toString(v),
                v -> sendReactor(), tr("fuel_above"), tr("fuel_above.info"));
        click(14, 184, 134, 10, T_ALERTS, (r, x, y, w, h, hov) -> check(r, x, y, w, h, tr("safety").getString(), tile.reactorSafety.get(), hov, false), () -> {
            boolean on = !tile.reactorSafety.get();
            sendReactor(on);
            good(on ? "msg.safety_on" : "msg.safety_off");
        }).setTooltip(() -> tipState(tr("safety"), onOff(tile.reactorSafety.get()), tr("safety.info1"), tr("safety.info2")));
    }

    private void sendReactor() {
        sendReactor(tile.reactorSafety.get());
    }

    /** The reactor alarms and the safety switch (the values being stepped, not the synced ones). */
    private void sendReactor(boolean safety) {
        int ta = (int) tempAbove.value(), fa = (int) fuelAbove.value();
        tile.sendPacketToServer(o -> { o.writeInt(ta); o.writeByte(fa); o.writeBoolean(safety); }, TileCoreMonitor.MSG_REACTOR);
    }

    // ### Redstone (#123: the shared redstone output, RedstoneOutput.MONITOR)

    private void buildRedstone() {
        RedstoneOutput out = RedstoneOutput.MONITOR;
        paint(8, REDSTONE_Y, 146, 12 + out.size() * REDSTONE_ROW, T_REDSTONE, (r, x, y, w, h, hov) -> fieldset(r, x, y, w, h, Component.translatable(RedstoneOutput.LABEL).getString()));
        for (int i = 0; i < out.size(); i++) {
            RedstoneOutput.Option o = out.option(i);
            int code = i;
            String word = RedstoneOutputPicker.word(o).getString();
            click(14, REDSTONE_Y + 12 + i * REDSTONE_ROW, 134, REDSTONE_ROW - 2, T_REDSTONE, (r, x, y, w, h, hov) -> check(r, x, y, w, h, word, out.load(tile.redstoneMode.get()) == code, hov, true), () -> {
                tile.sendPacketToServer(p -> { p.writeInt(tile.alerts.get()); p.writeByte(code); }, TileCoreMonitor.MSG_ALERTS);
                say(GOOD, RedstoneOutputPicker.said(o));
            }).setTooltip(() -> RedstoneOutputPicker.rowTooltip(o, out.load(tile.redstoneMode.get()) == code, tr("redstone.panels")));
        }
        // #207: the lines flow and wrap (the panels line was cut); #212: the signal in the value colour, not red
        paint(160, 36, 130, 84, T_REDSTONE, (r, x, y, w, h, hov) -> {
            RedstoneOutput.Option now = out.option(tile.redstoneMode.get());
            fieldset(r, x, y, w, h, RedstoneOutputPicker.word(now).getString());
            int ly = (int) y + 13, tw = (int) w - 12;
            Component info = Component.translatable(now.info());
            r.drawWordWrap(info, x + 6, ly, tw, text());
            ly += font().wordWrapHeight(info, tw) + 3;
            str(r, fit(RedstoneOutputPicker.now(tile.signalFrom(tile)).getString(), tw), x + 6, ly, ListColours.value());
            r.drawWordWrap(tr("redstone.panels"), x + 6, ly + 12, tw, muted());
        });

        // "Alarm works" (the Rift Meter's redstone control, now every kind's, #107)
        RedstoneControl rc = RedstoneControl.STANDARD;
        paint(8, ALARM_Y, 146, 12 + rc.size() * PICK_STEP, T_REDSTONE, (r, x, y, w, h, hov) -> fieldset(r, x, y, w, h, tr("alarm_works").getString()));
        for (int i = 0; i < rc.size(); i++) {
            int code = i;
            Component word = Component.translatable(rc.choice(i).key());
            click(14, ALARM_ROW_Y + i * PICK_STEP, 134, PICK_H, T_REDSTONE, (r, x, y, w, h, hov) -> check(r, x, y, w, h, word.getString(), rc.load(tile.alarmRedstone.get()) == code, hov, true), () -> {
                sendAlarms(tile.flowBelow.get(), flags(0, false), code, tile.comparatorMode.get());
                good("msg.pick", tr("alarm_works").getString(), word.getString());
            }).setTooltip(() -> tipState(Component.literal(tr("alarm_works").getString() + ": " + word.getString()),
                    tr(rc.load(tile.alarmRedstone.get()) == code ? "selected" : "select").withStyle(rc.load(tile.alarmRedstone.get()) == code ? ChatFormatting.GREEN : ChatFormatting.GOLD),
                    tr("alarm_works.info")));
        }

        // comparator: fill level; a Rift Monitor picks store, flow or members online (as the Rift Meter did)
        forKinds(K_CORES, () -> paint(160, 124, 130, 40, T_REDSTONE, (r, x, y, w, h, hov) -> {
            fieldset(r, x, y, w, h, tr("comparator").getString());
            r.drawWordWrap(tr("comparator.fill"), x + 6, y + 12, (int) w - 12, text());
        }));
        forKinds(K_REACTOR, () -> paint(160, 124, 130, 40, T_REDSTONE, (r, x, y, w, h, hov) -> { // #15
            fieldset(r, x, y, w, h, tr("comparator").getString());
            r.drawWordWrap(tr("comparator.temp"), x + 6, y + 12, (int) w - 12, text());
        }));
        forKinds(K_RIFT, () -> {
            paint(160, 124, 130, 14 + 3 * 12, T_REDSTONE, (r, x, y, w, h, hov) -> fieldset(r, x, y, w, h, tr("comparator").getString()));
            for (int i = 0; i < CoreMonitorLogic.CMP_IDS.length; i++) {
                int code = i;
                Component word = tr("comparator." + CoreMonitorLogic.CMP_IDS[i]);
                click(166, 136 + i * 12, 118, 10, T_REDSTONE, (r, x, y, w, h, hov) -> check(r, x, y, w, h, word.getString(), tile.comparatorMode.get() == code, hov, true), () -> {
                    sendAlarms(tile.flowBelow.get(), flags(0, false), tile.alarmRedstone.get(), code);
                    good("msg.pick", tr("comparator").getString(), word.getString());
                }).setTooltip(() -> tip(word, tr("comparator." + CoreMonitorLogic.CMP_IDS[code] + ".info")));
            }
        });
    }

    // ### Info (#123; #212: the shared Info window, it grows to its text, #204)

    /** What it does, quick start, who may change it and computers (#272: the screen's size and the owner moved to {@link #infoStats}). */
    private List<Component> infoLines() {
        return List.of(
                tr("info.what").withStyle(s -> s.withBold(true)),
                tr("info.more"),
                tr("info.start"),
                tile.owner.isNull() ? tr("info.no_owner") : tr("info.who"),
                tr("info.cc"));
    }

    /** #272: the Info window's numbers, a stats card: the screen's size (#159: was in the header) and the owner. */
    private List<StatRows.Row> infoStats() {
        int[] size = screenSize();
        return List.of(
                StatRows.row(tr("info.row.screen"), tr("info.row.screen.value", size[0], size[1])),
                StatRows.row(tr("info.row.owner"), tile.owner.isNull() ? tr("info.row.no_owner") : Component.literal(tile.ownerName.get())));
    }

    private boolean coreLit() {
        return tile.isLinked() && !tile.watchesRift() && LocateButton.isOn(tile.linkDim.get(), tile.linkPos.get());
    }

    // ### Stats (styled after Logistic Networks' I/O Monitor)

    private void requestStats() {
        tile.sendPacketToServer(out -> {}, TileCoreMonitor.MSG_STATS);
    }

    private void buildStats() {
        paint(8, 36, W - 16, 166, T_STATS, this::statsPanel);
        // #212: the range as one pill (was a third tab style)
        String[] ranges = RANGE_SHORT;
        List<Supplier<Component>> words = new ArrayList<>();
        for (String rg : ranges) words.add(() -> Component.literal(rg));
        SegmentStrip strip = new SegmentStrip(root, words, () -> statRange, rg -> {
            statRange = rg;
            good("msg.range", RANGE_SHORT[rg]);
        }, rg -> tip(tr("range", RANGE_SHORT[rg]), tr("range.info")));
        strip.setEnabled(visible(T_STATS));
        Constraints.size(strip, 78, 13);
        Constraints.placeInside(strip, root, Constraints.LayoutPos.TOP_LEFT, W - 20 - 78, 56);
    }

    /** #212: the stats page on a flat card in both themes (it was a dark slab on the light theme). */
    private void statsPanel(GuiRender r, double x, double y, double w, double h, boolean hov) {
        FlatButton.card(r, x, y, w, h);
        boolean live = tile.loaded.get();
        long net = tile.input.get() - tile.output.get();
        String unit = tile.unitName();
        String flow = tr("stats.flow").getString();
        str(r, flow, x + 8, y + 7, head());
        str(r, tr("stats.tier", tile.tier.get()).getString(), x + 8 + font().width(flow), y + 7, muted());
        StatusState ls = live ? StatusState.WORKING : StatusState.STOPPED;
        String badge = StatusBox.prefixed(tr(live ? "stats.live" : "stats.offline").getString(), ls);
        str(r, badge, x + w - 8 - font().width(badge), y + 7, StatusBox.argb(ls));
        String big = signed(net) + " " + unit + "/t";
        str(r, big, x + 8, y + 22, net == 0 ? muted() : ListColours.on(net > 0 ? 0xFF55FF55 : 0xFFFF5555));
        str(r, tr("stats.per_tick").getString(), x + 8 + font().width(big) + 8, y + 22, muted());

        // chart: the list box colours
        double cx = x + 46, cy = y + 38, cw = w - 54, ch = 78;
        FlatButton.rounded(r, cx - 1, cy - 1, cw + 2, ch + 2, ListColours.bg(), ListColours.edge());
        long[] d = tile.statSeries[statRange];
        long maxPos = 0, maxNeg = 0;
        for (long v : d) { maxPos = Math.max(maxPos, v); maxNeg = Math.max(maxNeg, -v); }
        long top = Math.max(maxPos, maxNeg == 0 ? 1 : 0), bottom = maxNeg;
        if (top == 0 && bottom == 0) top = 1;
        double zero = cy + ch * top / (double) (top + bottom);
        for (int g = 0; g <= 4; g++) {
            double gy = cy + ch * g / 4D;
            if (g > 0 && g < 4) r.fill(cx + 1, gy, cx + cw - 1, gy + 1, FlatButton.divider() & 0x60FFFFFF);
            long v = top - (top + bottom) * g / 4;
            String lab = NumberFormat.shortNum(tile.toUnit(v));
            str(r, lab, cx - 4 - font().width(lab), gy - 4, muted());
        }
        r.fill(cx + 1, zero, cx + cw - 1, zero + 1, ListColours.dim());
        if (d.length == 0) {
            String msg = tr(statRange == 0 ? "stats.no_history" : "stats.collecting").getString();
            str(r, msg, cx + (cw - font().width(msg)) / 2, cy + ch / 2 - 12, ListColours.dim());
        } else {
            int slots = 60, n = Math.min(slots, d.length);
            double bwid = cw / slots;
            for (int i = 0; i < n; i++) {
                long v = d[d.length - n + i];
                double bx = cx + (slots - n + i) * bwid;
                double bh = Math.abs(v) / (double) (top + bottom) * ch;
                if (v > 0) r.fill(bx + 0.5, zero - bh, bx + bwid - 0.5, zero, 0xFF4CD964);
                else if (v < 0) r.fill(bx + 0.5, zero + 1, bx + bwid - 0.5, zero + 1 + bh, 0xFFFF4D4D);
            }
        }
        str(r, "-" + RANGE_SHORT[statRange], cx, cy + ch + 3, muted());
        String nowWord = tr("stats.now").getString();
        str(r, nowWord, cx + cw - font().width(nowWord), cy + ch + 3, muted());

        // cards
        boolean none = tile.statMinutes == 0;
        String[] labels = {tr("stats.avg").getString(), tr("stats.peak_in").getString(), tr("stats.peak_out").getString(), tr("stats.low").getString()};
        String[] values = {none ? "-" : signed(tile.statAvg) + "/t", none ? "-" : "+" + NumberFormat.shortNum(tile.toUnit(tile.statPeakIn)) + "/t",
                none ? "-" : "-" + NumberFormat.shortNum(tile.toUnit(tile.statPeakOut)) + "/t",
                tile.statLow < 0 ? "-" : String.format(Locale.ROOT, "%.1f%%", tile.statLow)};
        double cardW = (w - 16 - 3 * 4) / 4, cardY = y + h - 34;
        for (int i = 0; i < 4; i++) {
            double kx = x + 8 + i * (cardW + 4);
            FlatButton.rounded(r, kx, cardY, cardW, 26, FlatButton.panelFill(), FlatButton.divider());
            str(r, fit(labels[i], cardW - 6), kx + 3, cardY + 4, muted());
            str(r, fit(values[i], cardW - 6), kx + 3, cardY + 15, text());
        }
    }

    // ### Building blocks

    @FunctionalInterface
    private interface Painter {
        void paint(GuiRender r, double x, double y, double w, double h, boolean hover);
    }

    /** A drawn element at (x, y) relative to the window, shown on one tab (-1 = always). */
    private GuiRectangle paint(int x, int y, int w, int h, int onTab, Painter p) {
        GuiRectangle e = new GuiRectangle(root) {
            @Override
            public void renderBackground(GuiRender r, double mx, double my, float pt) {
                p.paint(r, xMin(), yMin(), xSize(), ySize(), isMouseOver());
            }
        };
        if (onTab >= 0 || kindMask != 0) e.setEnabled(visible(onTab));
        Constraints.size(e, w, h);
        Constraints.placeInside(e, root, Constraints.LayoutPos.TOP_LEFT, x, y);
        return e;
    }

    /** A clickable drawn element. */
    private GuiButton click(int x, int y, int w, int h, int onTab, Painter p, Runnable onPress) {
        GuiButton b = new GuiButton(root).onPress(onPress);
        if (onTab >= 0 || kindMask != 0) b.setEnabled(visible(onTab));
        Constraints.size(b, w, h);
        Constraints.placeInside(b, root, Constraints.LayoutPos.TOP_LEFT, x, y);
        GuiRectangle look = new GuiRectangle(b) {
            @Override
            public void renderBackground(GuiRender r, double mx, double my, float pt) {
                p.paint(r, xMin(), yMin(), xSize(), ySize(), b.isMouseOver());
            }
        };
        Constraints.bind(look, b);
        return b;
    }

    /**
     * #212: a pick-one row as one pill ({@link SegmentStrip}; was radio dots): each part reports "Group: choice" and has
     * a tooltip with the group's info line.
     */
    private void strip(int x, int y, int w, int onTab, String group, String infoKey, String[] labels, IntSupplier selected, IntConsumer onPick) {
        List<Supplier<Component>> words = new ArrayList<>();
        for (String l : labels) words.add(() -> Component.literal(l));
        SegmentStrip strip = new SegmentStrip(root, words, selected, idx -> {
            onPick.accept(idx);
            good("msg.pick", group, labels[idx]);
        }, idx -> tipState(Component.literal(group + ": " + labels[idx]),
                tr(selected.getAsInt() == idx ? "selected" : "select").withStyle(selected.getAsInt() == idx ? ChatFormatting.GREEN : ChatFormatting.GOLD),
                tr(infoKey)));
        if (onTab >= 0 || kindMask != 0) strip.setEnabled(visible(onTab));
        Constraints.size(strip, w, 13);
        Constraints.placeInside(strip, root, Constraints.LayoutPos.TOP_LEFT, x, y);
    }

    private GuiTextField input(int x, int y, int w, int onTab, String value, int maxLength, Supplier<List<Component>> tooltip) {
        var f = FlatButton.flatField(root); // #212: the flat field; #283: no unused colours
        f.container().setEnabled(visible(onTab));
        f.container().setTooltip(tooltip);
        f.field().setMaxLength(maxLength).setTextState(TextState.simpleState(value));
        Constraints.size(f.container(), w, 12);
        Constraints.placeInside(f.container(), root, Constraints.LayoutPos.TOP_LEFT, x, y);
        fields.add(f.field());
        return f.field();
    }

    /** A value the player just changed: shown at once, until the synced value catches up (or 3 s pass). */
    private static final class Pending {
        final LongSupplier saved;
        long local;
        boolean set;
        long until;

        Pending(LongSupplier saved) {
            this.saved = saved;
        }

        long value() {
            return set ? local : saved.getAsLong();
        }

        void put(long v) {
            local = v;
            set = true;
            until = ScreenClock.millis() + 3000;
        }

        void settle() {
            if (set && (saved.getAsLong() == local || ScreenClock.millis() > until)) set = false;
        }
    }

    /**
     * The shared number input (#88) on this painted screen: "-" [value] "+". Click / Shift / Ctrl / Ctrl+Shift step
     * 1 / 10 / 100 / 1000 (times the setting's unit); click the value to type one ("2.5M", "max", "Unlimited").
     * {@code w} is the whole row's width. {@code set} sends the new value (read back through the returned
     * {@link Pending}).
     */
    private Pending stepper(int x, int y, int w, int onTab, NumberInput spec, LongSupplier saved, LongFunction<String> shownText, LongConsumer set,
                            Component name, Component... info) {
        Pending p = new Pending(saved);
        pendings.add(p);
        LongConsumer apply = v -> {
            p.put(v); // first, so set (sendLook / sendLimits) reads the new value
            set.accept(v);
        };
        for (int dir : new int[]{-1, 1}) {
            int bx = dir < 0 ? x : x + w - 12;
            click(bx, y, 12, 12, onTab, (r, xx, yy, ww, hh, hov) -> button(r, xx, yy, ww, hh, dir < 0 ? "-" : "+", false, hov, false), () -> {
                long now = p.value(), next = spec.next(now, dir, NumberBox.shift(), NumberBox.ctrl());
                if (next == now) {
                    amber("msg.at_limit", shownText.apply(now));
                    return;
                }
                apply.accept(next);
                good("msg.set_to", name.getString(), shownText.apply(next));
            }).setTooltip(() -> {
                List<Component> t = tip(name, info);
                t.addAll(ScreenKit.hints(spec.hints(dir)));
                return t;
            });
        }
        var f = FlatButton.flatField(root); // #212: the flat field; #283: no unused colours
        f.container().setEnabled(visible(onTab));
        f.container().setTooltip(() -> {
            List<Component> t = tip(name, info);
            t.add(Component.literal(NumberFormat.full(p.value())).withStyle(ChatFormatting.GOLD));
            t.addAll(ScreenKit.hints(NumberInput.typeHints()));
            return t;
        });
        GuiTextField field = f.field();
        String[] typing = {""};
        boolean[] was = {false};
        field.setMaxLength(16);
        field.setTextState(TextState.create(() -> {
            boolean focus = field.isFocused();
            if (focus && !was[0]) typing[0] = shownText.apply(p.value()); // start from the value
            was[0] = focus;
            return focus ? typing[0] : shownText.apply(p.value());
        }, v -> typing[0] = v));
        field.setOnEditComplete(() -> {
            String typed = typing[0];
            was[0] = false;
            if (typed.isBlank() || typed.equals(shownText.apply(p.value()))) return;
            NumberInput.Typed t = spec.typed(typed);
            Component msg = NumberBox.message(t, shownText);
            if (t.ok()) apply.accept(t.value());
            if (msg != null) say(t.ok() ? AMBER : BAD, msg);
            else good("msg.set_to", name.getString(), shownText.apply(t.value()));
        });
        field.setEnterPressed(() -> field.setFocus(false));
        Constraints.size(f.container(), w - 28, 12);
        Constraints.placeInside(f.container(), root, Constraints.LayoutPos.TOP_LEFT, x + 14, y);
        fields.add(field);
        return p;
    }

    // ### Drawing helpers (#212: the shared flat parts, both themes)

    /** Text on the flat window and its cards. */
    private static int text() { return FlatButton.text(true); }
    /** Headings (the same colour as text; the card's own heading row sets it apart). */
    private static int head() { return FlatButton.text(true); }
    private static int muted() { return ListColours.dim(); }
    /** Text on a soft card tinted toward {@code tint} (#291: lifted until it reads, as the state words). */
    private static int cardText(int tint) { return StatusBox.softColour(com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette.SubItem.text(), tint); }
    /** #291: a state word on a soft card tinted toward {@code tint}, in its state's colour lifted until it reads (#283). */
    private static int cardWord(StatusState state, int tint) { return StatusBox.softColour(StatusBox.argb(state), tint); }

    private static Font font() {
        return dev.restjack.draconicascension.ui.UiFont.current();
    }

    private static void str(GuiRender r, String s, double x, double y, int colour) {
        r.drawString(s, x, y, colour, false);
    }

    /** Last-resort trim; the layout is sized so normal values never need it. */
    private static String fit(String s, double w) {
        return Texts.trim(font(), s, w);
    }

    private static int clamp(int v, int max) {
        return Math.max(0, Math.min(max, v));
    }

    private String signed(long op) {
        return (op > 0 ? "+" : "") + NumberFormat.shortNum(tile.toUnit(op));
    }

    /** A group of controls: a flat card with its heading on its top row (was a bevelled "fieldset" box). */
    private static void fieldset(GuiRender r, double x, double y, double w, double h, String legend) {
        FlatButton.card(r, x, y, w, h, legend);
    }

    /** A flat button ({@code on}: the picked blue); a one-character label (- + < >) stays in the pixel font (#79). */
    private static void button(GuiRender r, double x, double y, double w, double h, String label, boolean on, boolean hover, boolean disabled) {
        int c = FlatButton.face(r, x, y, w, h, hover, on, !disabled);
        if (label.isEmpty()) return;
        if (label.length() == 1) {
            var icon = dev.restjack.draconicascension.ui.UiFont.pixel(label);
            r.drawString(icon, x + (w - font().width(icon)) / 2, y + (h - 8) / 2, c, false);
            return;
        }
        String l = fit(label, w - 6);
        str(r, l, x + (w - font().width(l)) / 2, y + (h - 8) / 2, c);
    }

    /**
     * #212: an on / off row is a switch ({@code FlatButton.switchBox}) and its name; a pick-one row in a list ({@code radio})
     * is a flat button, the picked one filled blue (were square boxes and radio dots).
     */
    private static void check(GuiRender r, double x, double y, double w, double h, String label, boolean on, boolean hover, boolean radio) {
        if (radio) {
            int c = FlatButton.face(r, x, y, w, h, hover, on, true);
            str(r, fit(label, w - 10), x + 5, y + (h - 8) / 2, c);
            return;
        }
        FlatButton.switchBox(r, x, y + (h - FlatButton.SWITCH_H) / 2, on, hover);
        str(r, fit(label, w - FlatButton.SWITCH_W - 4), x + FlatButton.SWITCH_W + 4, y + (h - 8) / 2, text());
    }

    /** A soft card tinted toward {@code border}'s colour, with its bar (status-like cards: link, Compact Core, reactor, channel). */
    /** A soft card tinted toward {@code border}; returns the tint (0xRRGGBB) for {@link #cardText} and {@link #cardWord}. */
    private static int card(GuiRender r, double x, double y, double w, double h, int border) {
        StatusBox.soft(r, x, y, w, h, border & 0xFFFFFF);
        return border & 0xFFFFFF;
    }

    /** Width x height of the screen this panel draws (same scan as the renderer). */
    private int[] screenSize() {
        Level level = tile.getLevel();
        if (level == null) return new int[]{1, 1};
        Direction facing = tile.getBlockState().getValue(CoreMonitor.FACING), right = facing.getCounterClockWise();
        BlockPos pos = tile.getBlockPos();
        int w = 1, h = 1;
        while (w < TileCoreMonitor.MAX_SIZE && isPanel(level, pos.relative(right, w), facing)) w++;
        while (h < TileCoreMonitor.MAX_SIZE && isPanel(level, pos.above(h), facing)) h++;
        return new int[]{w, h};
    }

    private static boolean isPanel(Level level, BlockPos pos, Direction facing) {
        var s = level.getBlockState(pos);
        return s.getBlock() instanceof CoreMonitor && s.getValue(CoreMonitor.FACING) == facing;
    }

}

package dev.restjack.draconicascension.monitor;

import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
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
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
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
 * the "Name and background" box that was on the Display page), Info (the Info page). 298 x 236, so with the side tab it fits the smallest scaled screen (320 x 240). Every control has a tooltip.
 * Everything is painted here (no BC textures): {@link #paint} adds a drawn element, {@link #click} a clickable one.
 */
public class CoreMonitorGui extends ContainerGuiProvider<CoreMonitorMenu> {
    private static final int W = 298, H = 236, PYLON_ROWS = 6;
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.core_monitor");
    private static final String K = "screen.draconicascension.core_monitor.";
    /** Tab ids (lang: {@code tab.<id>}, {@code tab.<id>.info}, {@code hint.<id>}). */
    private static final String[] TABS = {"display", "control", "pylons", "alerts", "redstone", "stats"};
    private static final int T_DISPLAY = 0, T_CONTROL = 1, T_PYLONS = 2, T_ALERTS = 3, T_REDSTONE = 4, T_STATS = 5;
    /** Not a tab: an element with this "tab" shows while the Settings window is open (#167). */
    private static final int T_SETTINGS = 100;
    /** The Settings window (#167: theme, then name and background): width and body height. */
    private static final int SET_W = 190, SET_BODY = 86;
    private static final String[] RANGE_SHORT = {"5m", "1h", "24h"};
    /** Levels in percent (warn, alarm, ETA target, reserve): steps 1 / 10 / 100 / 1000, clamped to 0-100. */
    private static final NumberInput PERCENT = NumberInput.numbers(0, 100);
    /** Core rate limits: steps of 1k OP/t; 0 (or "Unlimited") is no limit. */
    private static final NumberInput RATE = NumberInput.numbers(0, Long.MAX_VALUE).unit(1000).suffix(" OP/t").unlimited(0);
    private static final int GOOD = 0xFF55FF55, BAD = 0xFFFF5555, AMBER = 0xFFFFAA00;
    private static int tab = 0; // remembered while the game runs
    private static boolean info; // the Info page is open (over the tabs)
    private static int statRange = 0;
    /** #107: kind bits for {@link #forKinds} (1 << watch). */
    private static final int K_CORE = 1, K_COMPACT = 2, K_RIFT = 4, K_REACTOR = 8, K_CORES = K_CORE | K_COMPACT, K_ALL = 15;
    /** #15: reactor temperature alarm, steps of 100 C (0 = off), and fuel conversion in percent (0 = off). */
    private static final NumberInput TEMP = NumberInput.numbers(0, ReactorWatch.MAX_TEMP).unit(100).suffix(" C").unlimited(0);
    private Pending tempAbove, fuelAbove;
    /** Flow below: steps of 1k OP/t (0 = off), as the Rift Meter's. */
    private static final NumberInput FLOW = NumberInput.numbers(0, Long.MAX_VALUE).unit(1000).suffix(" OP/t").unlimited(0);
    /** Kinds the elements being built show for (0 = every kind). */
    private int kindMask;
    private Pending flowBelow;

    private TileCoreMonitor tile;
    private SidePanel settings;
    private ModularGui gui;
    private GuiElement<?> root;
    private int previewTier = -1, ticks;
    private GuiTextField nameField;
    private final List<Pending> pendings = new ArrayList<>();
    private Pending warn, alarm, target, limIn, limOut, reserve;
    private final List<GuiTextField> fields = new ArrayList<>();
    private GuiTextField focused;
    private String flash;
    private int flashCol;
    private long flashUntil;

    public static class Screen extends DaContainerScreen<CoreMonitorMenu> {
        public Screen(CoreMonitorMenu menu, Inventory inv, Component title) {
            super(menu, inv, new CoreMonitorGui());
        }
    }

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
        GuiRectangle bg = new GuiRectangle(root.getContentElement()) {
            @Override
            public void renderBackground(GuiRender r, double mx, double my, float pt) {
                panel(r, xMin(), yMin(), xSize(), ySize());
            }
        };
        Constraints.bind(bg, root.getContentElement());
        return root;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<CoreMonitorMenu> access) {
        tile = access.getMenu().tile;
        this.gui = gui;
        gui.initStandardGui(W, H);
        gui.setGuiTitle(Component.translatable("block.draconicascension.core_monitor"));
        gui.renderScreenBackground(true);
        root = gui.getRoot();

        // #159: the header is the title only (#100 rule); the panel size moved to the Info page.
        paint(8, 6, 220, 10, -1, (r, x, y, w, h, hov) -> r.drawString(tr("title").withStyle(s -> s.withBold(true)), x, y, head(), false));
        // #86: Redstone, Locate, Settings and Info in the side column (the "i" and Done buttons went; Esc closes)
        settings = SidePanel.create("settings");
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16);
        side.toggle(UiIcons.Client.getter(UiIcons.REDSTONE), () -> shown(T_REDSTONE),
                () -> tip(tr("tab.redstone"), tr("tab.redstone.info")), () -> {
                    boolean back = shown(T_REDSTONE);
                    tab = back ? T_DISPLAY : T_REDSTONE;
                    info = false;
                    good("msg.tab", tabName(tab));
                });
        side.toggle(() -> FieldCrystalClient.TEX.get(LocateButton.ICON), this::coreLit, () -> LocateButton.tooltip(coreLit(), tr("locate.info")), this::locateCore);
        side.settings(settings::isOpen, settings::toggle);
        side.info(() -> info, () -> {
            info = !info;
            if (settings.isOpen()) settings.toggle();
            say(GOOD, Component.translatable(info ? "screen.draconicascension.info.open" : "screen.draconicascension.info.closed"));
        });
        paint(8, H - 30, W - 16, 24, -1, this::statusBox)
                .setTooltip(() -> tip(tr("status"), tr("status.link1"), tr("status.link2"), tr("status.info")));
        buildTabs();

        buildDisplay();
        buildControl();
        buildPylons();
        buildAlerts();
        buildRedstone();
        buildStats();
        buildInfo();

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
        // last: the Settings window lies over everything
        int setH = SidePanel.TITLE + SET_BODY + 4;
        GuiElement<?> sb = settings.attach(TOOLKIT, root, SET_W, setH, c -> say(GOOD, c));
        SidePanel.heading(sb, 0, 0, SET_W - 10, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.themeRow(TOOLKIT, sb, 0, 12, c -> say(GOOD, c));
        // #167: name and background, built after the window so they lie on it (same place as SidePanel's centred window)
        SidePanel.heading(sb, 0, 34, SET_W - 10, tr("look"));
        SidePanel.label(sb, 0, 64, tr("bg"));
        buildLook((W - SET_W) / 2 + 4, (H - setH) / 2 + SidePanel.TITLE);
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
        flash = message.getString();
        flashCol = colour;
        flashUntil = System.currentTimeMillis() + StatusBox.FLASH_MS; // #148: the shared 2 s (was 4 s)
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

    private int linkColour() {
        boolean linked = tile.isLinked(), live = tile.loaded.get();
        if (linked && live && tile.ringing.get()) return 0xFFFF5555;
        return !linked ? 0xFFFF5555 : !live ? 0xFF6A6A78 : !tile.coreActive.get() || !tile.stabilizersOk.get() ? 0xFFFF5555 : 0xFF8800FF;
    }

    /** Line 1: what this monitor is linked to, the state's icon in front (#102). Line 2: the last click's message for 2 s, else a hint for the tab. */
    private void statusBox(GuiRender r, double x, double y, double w, double h, boolean hov) {
        card(r, x, y, w, h, linkColour());
        String line;
        StatusState state; // #101: linked and loaded = working, unloaded = waiting, not linked = stopped
        if (tile.switchedOff()) {
            line = tr("disabled").getString();
            state = StatusState.STOPPED;
        } else if (tile.watchesRift()) { // #107: the channel, its state word, members online
            CoreMonitorLogic.Word kw = tile.word();
            line = !tile.isLinked() ? tr("link.rift_none").getString()
                    : tr("link.rift", tile.riftName.get().isEmpty() ? "?" : tile.riftName.get(), Component.translatable(kw.key), tile.online.get(), tile.members.get()).getString();
            state = !tile.isLinked() ? StatusState.STOPPED : kw.state;
        } else if (!tile.isLinked()) {
            line = tr("link.none").getString();
            state = StatusState.STOPPED;
        } else {
            boolean live = tile.loaded.get();
            String dim = tile.linkDim.get();
            dim = dim.substring(dim.indexOf(':') + 1).replace("the_", "");
            line = tile.watchesReactor() // #15
                    ? tr("link.reactor", coords(tile.linkPos.get()), dim, tr(live ? "link.loaded" : notSeen("link.unloaded", "link.not_built")), Component.translatable(tile.word().key)).getString()
                    : tile.watch() == CoreMonitorLogic.WATCH_COMPACT
                    ? tr("link.compact", tierName(tile), coords(tile.linkPos.get()), dim, tr(live ? "link.loaded" : notSeen("link.unloaded", "link.not_built"))).getString()
                    : tr("link.line", tile.tier.get(), coords(tile.linkPos.get()), dim, tr(live ? "link.loaded" : notSeen("link.unloaded", "link.not_built"))).getString();
            state = !live ? StatusState.WAITING : tile.watchesReactor() ? tile.word().state : StatusState.WORKING;
        }
        str(r, fit(StatusBox.prefixed(line, state), w - 10), x + 5, y + 3, StatusBox.argb(state));
        boolean showFlash = flash != null && System.currentTimeMillis() < flashUntil;
        str(r, fit(showFlash ? flash : footer(), w - 10), x + 5, y + 13, showFlash ? flashCol : 0xFFAAAAAA);
    }

    private String footer() {
        return tr(info ? "hint.info" : "hint." + TABS[tab]).getString();
    }

    /** True while the page {@code t} is the one on screen (its tab picked and the Info page closed); T_SETTINGS: the Settings window is open. */
    private boolean shown(int t) {
        if (t == T_SETTINGS) return settings != null && settings.isOpen();
        return tab == t && !info && tabOk(t);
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
        // the line under the tabs, broken under the active one
        paint(8, 32, W - 16, 1, -1, (r, lx, ly, w, h, hov) -> {
            int cx = 8;
            for (int i = 0; i < TABS.length; i++) {
                if (i == T_REDSTONE || !tabOk(i)) continue;
                int tw = tabWidth(i);
                if (shown(i)) {
                    r.fill(lx, ly, root.xMin() + cx, ly + 1, outline());
                    r.fill(root.xMin() + cx + tw, ly, lx + w, ly + 1, outline());
                    return;
                }
                cx += tw + 2;
            }
            r.fill(lx, ly, lx + w, ly + 1, outline()); // Info page: an unbroken line
        });
    }

    /** One tab row: every page ({@code core}) or the pages a Compact Core and a Rift channel have (#107). */
    private void buildTabRow(boolean core) {
        int x = 8;
        for (int i = 0; i < TABS.length; i++) {
            if (i == T_REDSTONE) continue; // #86: the side column's Redstone button opens it
            if (!core && (i == T_PYLONS || i == T_STATS)) continue;
            int t = i, tw = tabWidth(i), tx = x;
            click(tx, 19, tw, 14, -1, (r, bx, by, w, h, hov) -> {
                boolean on = shown(t);
                if (on) {
                    r.fill(bx, by, bx + w, by + h, outline());
                    r.fill(bx + 1, by + 1, bx + w - 1, by + h + 1, panelBg());
                } else {
                    r.fill(bx, by + 1, bx + w, by + h, outline());
                    r.fill(bx + 1, by + 2, bx + w - 1, by + h - 1, hov ? lighten(btn()) : btn());
                }
                str(r, tabName(t), bx + 6, by + (on ? 3 : 4), on ? head() : 0xFFE8E8E8);
            }, () -> {
                tab = t;
                info = false;
                good("msg.tab", tabName(t));
                if (t == T_PYLONS) requestPylons();
                if (t == T_STATS) requestStats();
            }).setTooltip(() -> tip(tr("tab." + TABS[t]), tr("tab." + TABS[t] + ".info")));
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
        // two rows since the side column (#86) took the width
        paint(160, 36, 130, 39, T_DISPLAY, (r, x, y, w, h, hov) -> fieldset(r, x, y, w, h, tr("unit").getString()));
        String[] units = {tr("unit.mine").getString(), "OP", "RF", "FE", "J"};
        radios(166, 48, T_DISPLAY, tr("unit").getString(), "unit.info", units, 0, 3, () -> clamp(tile.unit.get(), 4), i -> sendLook(null, i, -1));
        radios(166, 60, T_DISPLAY, tr("unit").getString(), "unit.info", units, 3, 5, () -> clamp(tile.unit.get(), 4), i -> sendLook(null, i, -1));

        paint(160, 79, 130, 28, T_DISPLAY, (r, x, y, w, h, hov) -> fieldset(r, x, y, w, h, tr("graph").getString()));
        radios(166, 91, T_DISPLAY, tr("graph").getString(), "graph.info", new String[]{tr("graph.0").getString(), tr("graph.1").getString(), tr("graph.2").getString()},
                () -> clamp(tile.screenRange.get(), 2), i -> tile.sendPacketToServer(o -> o.writeByte(i), TileCoreMonitor.MSG_SCREEN_RANGE));

        paint(160, 111, 130, 28, T_DISPLAY, (r, x, y, w, h, hov) -> {
            fieldset(r, x, y, w, h, tr("target").getString());
            str(r, fit(target.value() == 0 ? tr("target.none").getString() : "%", w - 92), x + 92, y + 13, muted());
        });
        target = stepper(166, 123, 52, T_DISPLAY, PERCENT, () -> tile.target.get(), v -> Long.toString(v), v -> sendLook(null, -1, -1),
                tr("target"), tr("target.info1"), tr("target.info2"));

    }

    /**
     * The Settings window's name field, Save and background radios (#167; was on the Display page), drawn the monitor's
     * way: body top-left at (x, y) in the window. Their heading and label are the window's own (SidePanel).
     */
    private void buildLook(int x, int y) {
        nameField = input(x, y + 47, 130, T_SETTINGS, 0xFFE8E6F0, tile.name.get(), 32, () -> tip(tr("name"), tr("name.info")));
        click(x + 136, y + 46, 40, 14, T_SETTINGS, (r, bx, by, w, h, hov) -> button(r, bx, by, w, h, tr("save").getString(), btn(), hov, false), () -> {
            sendLook(nameField.getValue().trim(), -1, -1);
            good("msg.saved_look");
        }).setTooltip(() -> tip(tr("save_look"), tr("save_look.info")));
        radios(x, y + 75, T_SETTINGS, tr("bg").getString(), "bg.info", new String[]{tr("bg.0").getString(), "75%", "50%"},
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
            click(8, 128, 140, 16, T_CONTROL, (r, x, y, w, h, hov) -> button(r, x, y, w, h, tr("rift.watch").getString(), btn(), hov, false),
                    this::pickChannel).setTooltip(() -> tip(tr("rift.watch"), tr("rift.watch.info"), tr("rift.not_member")));
        });
    }

    // ### Control for a Compact Core and a Rift channel (#107)

    private void buildCompactControl() {
        paint(8, 36, 140, 10, T_CONTROL, (r, x, y, w, h, hov) -> str(r, tr("compact_core").getString(), x, y, head()));
        paint(8, 48, 140, 52, T_CONTROL, (r, x, y, w, h, hov) -> {
            boolean live = tile.loaded.get();
            card(r, x, y, w, h, !tile.isLinked() ? 0xFFFF5555 : !live ? 0xFF6A6A78 : 0xFF8800FF);
            str(r, fit(tile.isLinked() ? tr("compact.tier_line", tierName(tile)).getString() : tr("card.unlinked").getString(), w - 10), x + 5, y + 5, 0xFF55FFFF);
            if (!tile.isLinked()) return;
            long net = tile.input.get() - tile.output.get();
            str(r, fit(tr("card.stored", NumberFormat.shortNum(tile.toUnit(tile.stored.get())), NumberFormat.shortNum(tile.toUnit(tile.capacity.get())), tile.unitName()).getString(), w - 10), x + 5, y + 17, 0xFFAAAAAA);
            str(r, fit(tr("card.net", signed(net), tile.unitName()).getString(), w - 10), x + 5, y + 28, 0xFFAAAAAA);
            str(r, fit(tr(live ? "card.running" : "card.last_values").getString(), w - 10), x + 5, y + 39, 0xFFAAAAAA);
        }).setTooltip(() -> tip(tr("compact_core"), tr("compact.info")));
        paint(156, 36, 134, 80, T_CONTROL, (r, x, y, w, h, hov) -> r.drawWordWrap(tr("compact.link"), x, y, (int) w, muted()));
    }

    /** #15: the reactor's state and numbers (read only), how to link one, and how to keep it safe. */
    private void buildReactorControl() {
        paint(8, 36, 140, 10, T_CONTROL, (r, x, y, w, h, hov) -> str(r, tr("reactor.heading").getString(), x, y, head()));
        paint(8, 48, 140, 64, T_CONTROL, (r, x, y, w, h, hov) -> {
            boolean live = tile.loaded.get();
            CoreMonitorLogic.Word word = tile.word();
            card(r, x, y, w, h, !tile.isLinked() ? 0xFFFF5555 : !live ? 0xFF6A6A78 : word.state == StatusState.STOPPED ? 0xFFFF5555 : 0xFF8800FF);
            if (!tile.isLinked()) {
                r.drawWordWrap(tr("card.unlinked"), x + 5, y + 5, (int) w - 10, 0xFFFF5555);
                return;
            }
            ReactorReading rd = tile.reactorNow();
            str(r, fit(StatusBox.prefixed(Component.translatable(word.key).getString(), word.state), w - 10), x + 5, y + 4, StatusBox.argb(word.state));
            str(r, fit(tr("reactor.card.temp", ReactorWatch.temp(rd.temperature())).getString(), w - 10), x + 5, y + 15, 0xFFAAAAAA);
            str(r, fit(tr("reactor.card.field", NumberFormat.percent(rd.fieldPct()), NumberFormat.percent(rd.saturationPct())).getString(), w - 10), x + 5, y + 26, 0xFFAAAAAA);
            str(r, fit(tr("reactor.card.fuel", NumberFormat.percent(rd.fuelPct())).getString(), w - 10), x + 5, y + 37, 0xFFAAAAAA);
            str(r, fit(tr(live ? "reactor.card.net" : "card.last_values", signed(rd.net()), tile.unitName()).getString(), w - 10), x + 5, y + 48, 0xFFAAAAAA);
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
            card(r, x, y, w, h, !linked ? 0xFFFF5555 : 0xFF000000 | tile.riftColour.get());
            String name = !linked ? tr("rift.none").getString() : tile.riftName.get().isEmpty() ? tr("rift.gone").getString() : tile.riftName.get();
            str(r, fit(name, w - 10), x + 5, y + 5, !linked ? 0xFFFF5555 : 0xFF000000 | tile.riftColour.get());
            if (!linked) {
                r.drawWordWrap(tr("rift.pick_hint"), x + 5, y + 17, (int) w - 10, 0xFFAAAAAA);
                return;
            }
            str(r, fit(StatusBox.prefixed(Component.translatable(word.key).getString(), word.state), w - 10), x + 5, y + 16, StatusBox.argb(word.state));
            str(r, fit(tr("rift.members", tile.online.get(), tile.members.get()).getString(), w - 10), x + 5, y + 27, 0xFFAAAAAA);
            str(r, fit(tr("card.stored", NumberFormat.shortNum(tile.toUnit(tile.stored.get())), NumberFormat.shortNum(tile.toUnit(tile.capacity.get())), tile.unitName()).getString(), w - 10), x + 5, y + 38, 0xFFAAAAAA);
            str(r, fit(tr("rift.flow", NumberFormat.shortNum(tile.toUnit(tile.input.get())), NumberFormat.shortNum(tile.toUnit(tile.output.get())), tile.unitName()).getString(), w - 10), x + 5, y + 49, 0xFFAAAAAA);
        }).setTooltip(() -> tip(tr("rift.heading"), tr("rift.card.info"), tr("rift.not_member")));
        click(8, 114, 140, 16, T_CONTROL, (r, x, y, w, h, hov) -> button(r, x, y, w, h, tr(tile.isLinked() ? "rift.change" : "rift.pick").getString(), btn(), hov, false),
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
        paint(8, 36, 120, 10, T_CONTROL, (r, x, y, w, h, hov) -> str(r, tr("power").getString(), x, y, head()));
        // #86: Locate the core is in the side column
        paint(8, 48, 140, 40, T_CONTROL, (r, x, y, w, h, hov) -> {
            boolean on = tile.coreActive.get(), live = tile.loaded.get();
            r.fill(x, y, x + w, y + h, !tile.isLinked() || !live ? 0xFF6A6A78 : on ? 0xFF8800FF : 0xFFFF5555);
            r.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF0B0710);
            String word = tr(!tile.isLinked() ? "card.unlinked" : !live ? notSeen("card.unloaded", "card.not_built") : on ? "card.active" : "card.inactive").getString();
            int ww = font().width(word);
            str(r, word, x + w - 5 - ww, y + 5, !tile.isLinked() || !on ? 0xFFFF5555 : !live ? 0xFFAAAAAA : 0xFF55FF55);
            str(r, fit(tr("card.tier", tile.tier.get()).getString(), w - ww - 14), x + 5, y + 5, 0xFF55FFFF);
            long net = tile.input.get() - tile.output.get();
            String state = tr(!tile.isLinked() ? "card.link_first" : !live ? notSeen("card.last_values", "card.no_core") : on ? "card.running" : "card.stopped").getString();
            String amount = !tile.isLinked() ? "" : on
                    ? tr("card.net", signed(net), tile.unitName()).getString()
                    : tr("card.kept", NumberFormat.shortNum(tile.toUnit(tile.stored.get())), tile.unitName()).getString();
            str(r, fit(state, w - 10), x + 5, y + 16, 0xFFAAAAAA);
            str(r, fit(amount, w - 10), x + 5, y + 27, 0xFFAAAAAA);
        }).setTooltip(() -> tip(tr("power"), tr("power.info")));
        click(8, 92, 140, 18, T_CONTROL, (r, x, y, w, h, hov) -> button(r, x, y, w, h, tr(tile.coreActive.get() ? "deactivate" : "activate").getString(),
                        tile.coreActive.get() ? 0xFF8B3A3A : 0xFF3A7A3A, hov, !tile.isLinked() || !tile.loaded.get()),
                () -> {
                    if (!tile.isLinked()) bad("msg.no_link");
                    else if (!tile.loaded.get()) bad(notSeen("msg.not_loaded", "msg.not_built"));
                    else {
                        good(tile.coreActive.get() ? "msg.deactivating" : "msg.activating");
                        tile.sendPacketToServer(o -> {}, TileCoreMonitor.MSG_TOGGLE_CORE);
                    }
                }).setTooltip(() -> tip(tr(tile.coreActive.get() ? "deactivate" : "activate"),
                tr("toggle.info1"), tr("toggle.info2"), tr("toggle.info3")));

        // next tier preview
        paint(156, 36, 84, 10, T_CONTROL, (r, x, y, w, h, hov) -> str(r, fit(tr("preview").getString(), w), x, y, head()));
        click(242, 33, 13, 13, T_CONTROL, (r, x, y, w, h, hov) -> button(r, x, y, w, h, "<", btn(), hov, preview() <= 1), () -> {
            if (preview() <= 1) amber("msg.no_lower");
            else {
                previewTier = Math.max(1, preview() - 1);
                good("msg.preview", previewTier);
            }
        }).setTooltip(() -> tip(tr("prev")));
        paint(255, 36, 22, 10, T_CONTROL, (r, x, y, w, h, hov) -> { String s = "T" + preview(); str(r, s, x + (w - font().width(s)) / 2, y, text()); });
        click(277, 33, 13, 13, T_CONTROL, (r, x, y, w, h, hov) -> button(r, x, y, w, h, ">", btn(), hov, preview() >= TileEnergyCore.MAX_TIER), () -> {
            if (preview() >= TileEnergyCore.MAX_TIER) amber("msg.no_higher");
            else {
                previewTier = Math.min(TileEnergyCore.MAX_TIER, preview() + 1);
                good("msg.preview", previewTier);
            }
        }).setTooltip(() -> tip(tr("next")));
        paint(156, 50, 65, 36, T_CONTROL, (r, x, y, w, h, hov) -> {
            int cur = Math.max(1, tile.tier.get());
            card(r, x, y, w, h, 0xFF8800FF);
            str(r, tr("tier_now", cur).getString(), x + 4, y + 4, 0xFFAAAAAA);
            str(r, fit(capText(cur), w - 8), x + 4, y + 15, 0xFFFFAA00);
            str(r, fit(tr("blocks", total(blockCounts(cur))).getString(), w - 8), x + 4, y + 26, 0xFFAAAAAA);
        });
        paint(225, 50, 65, 36, T_CONTROL, (r, x, y, w, h, hov) -> {
            int t = preview(), cur = Math.max(1, tile.tier.get());
            card(r, x, y, w, h, t == cur ? 0xFF8800FF : 0xFF55FF55);
            str(r, tr("tier_n", t).getString(), x + 4, y + 4, 0xFFAAAAAA);
            str(r, fit(capText(t), w - 8), x + 4, y + 15, 0xFF55FF55);
            long cap = capacity(t), now = capacity(cur);
            String ratio = (cap < 0 ? tr("ratio.unlimited") : now <= 0 || t == cur ? tr("ratio.current") : cap >= now
                    ? tr("ratio.times", NumberFormat.decimal(cap / (double) now)) : tr("ratio.percent", String.format(Locale.ROOT, "%.0f", cap * 100D / now))).getString();
            str(r, fit(ratio, w - 8), x + 4, y + 26, 0xFFAAAAAA);
        });
        paint(156, 90, 134, 48, T_CONTROL, (r, x, y, w, h, hov) -> {
            r.fill(x, y, x + w, y + h, fieldCol());
            r.fill(x + 1, y + 1, x + w - 1, y + h - 1, subBg());
            int t = preview();
            str(r, tr("needs", t).getString(), x + 5, y + 4, head());
            int row = 0;
            for (var e : blockCounts(t).entrySet()) {
                if (row == 2) break;
                String amount = Integer.toString(e.getValue());
                int aw = font().width(amount);
                str(r, amount, x + w - 5 - aw, y + 15 + row * 10, darkMode ? 0xFF55FF55 : 0xFF2F6B2F);
                str(r, fit(e.getKey().getName().getString(), w - aw - 16), x + 5, y + 15 + row * 10, text());
                row++;
            }
            str(r, stabilizers(t), x + 5, y + 15 + row * 10, text());
        }).setTooltip(this::needsTip);
        paint(156, 142, 134, 10, T_CONTROL, (r, x, y, w, h, hov) -> str(r, tr("all_tiers").getString(), x, y, head()));
        for (int i = 0; i < TileEnergyCore.MAX_TIER; i++) {
            int t = i + 1;
            click(156 + (i % 2) * 68, 152 + (i / 2) * 12, 66, 11, T_CONTROL, (r, x, y, w, h, hov) -> {
                int cur = Math.max(1, tile.tier.get());
                int bg = t == cur ? 0xFF8800FF : t == preview() ? 0xFF2F6B2F : hov ? lighten(subBg()) : subBg();
                r.fill(x, y, x + w, y + h, bg);
                str(r, fit("T" + t + " · " + shortCap(t), w - 6), x + 3, y + 2, t == cur || t == preview() ? 0xFFFFFFFF : text());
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

    private String shortCap(int tier) {
        long c = capacity(tier);
        return c < 0 ? tr("unlimited").getString() : NumberFormat.shortNum(tile.toUnit(c));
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
        paint(8, 36, W - 16, 128, T_PYLONS, (r, x, y, w, h, hov) -> {
            fieldset(r, x, y, w, h, tr("pylons").getString());
            if (tile.clientPylons.isEmpty()) {
                str(r, tr(tile.loaded.get() ? "pylons.none" : notSeen("pylons.unloaded", "pylons.not_built")).getString(), x + 6, y + 14, muted());
            } else if (tile.clientPylons.size() > PYLON_ROWS) {
                str(r, tr("pylons.more", tile.clientPylons.size() - PYLON_ROWS).getString(), x + 6, y + h - 11, muted());
            }
        });
        int rowW = W - 28;
        for (int i = 0; i < PYLON_ROWS; i++) {
            int row = i, ry = 48 + i * 17;
            paint(14, ry, rowW, 16, T_PYLONS, (r, x, y, w, h, hov) -> {
                var p = pylon(row);
                if (p == null) return;
                card(r, x, y, w, h, p.input() ? 0xFF3A7A3A : 0xFF8B3A3A);
                String rate = (p.input() ? "+" : "-") + NumberFormat.shortNum(tile.toUnit(p.rate())) + "/t";
                int rw = font().width(rate);
                str(r, rate, x + w - 66 - rw, y + 4, p.rate() == 0 ? 0xFFAAAAAA : p.input() ? 0xFF55FF55 : 0xFFFF5555);
                str(r, fit(coords(p.pos()), w - 76 - rw), x + 5, y + 4, 0xFFE8E6F0);
            }).setTooltip(() -> {
                var p = pylon(row);
                return p == null ? List.of() : tip(tr("pylon_at", coords(p.pos())), tr(p.input() ? "pylon.input" : "pylon.output"));
            });
            GuiButton pinBtn = click(14 + rowW - 62, ry + 1, 14, 14, T_PYLONS, (r, x, y, w, h, hov) -> {
                var p = pylon(row);
                if (p == null) return;
                button(r, x, y, w, h, "", LocateButton.isOn(tile.linkDim.get(), p.pos()) ? LocateButton.LIT_BG : btn(), hov, false);
                r.texRect(dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient.TEX.get(LocateButton.ICON_SMALL), x + 3, y + 3, 8, 8);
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
            GuiButton flipBtn = click(14 + rowW - 46, ry + 1, 44, 14, T_PYLONS, (r, x, y, w, h, hov) -> {
                var p = pylon(row);
                if (p == null) return;
                button(r, x, y, w, h, tr(p.input() ? "pylon.input" : "pylon.output").getString(), p.input() ? 0xFF3A7A3A : 0xFF8B3A3A, hov, false);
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
        paint(8, 167, W - 16, 35, T_PYLONS, (r, x, y, w, h, hov) -> {
            fieldset(r, x, y, w, h, tr("lim").getString());
            str(r, tr("lim.in").getString(), x + 6, y + 15, text());
            str(r, tr("lim.out").getString(), x + 88, y + 15, text());
            str(r, tr("lim.reserve").getString(), x + 178, y + 15, text());
        }).setTooltip(() -> tip(tr("lim"), tr("lim.info1"), tr("lim.info2")));
        limIn = stepper(34, 181, 58, T_PYLONS, RATE, () -> tile.limIn.get(), this::rateText, v -> sendLimits(),
                tr("lim.in.tip"), tr("lim.info1"), tr("lim.info2"));
        limOut = stepper(124, 181, 58, T_PYLONS, RATE, () -> tile.limOut.get(), this::rateText, v -> sendLimits(),
                tr("lim.out.tip"), tr("lim.info1"), tr("lim.info2"));
        reserve = stepper(238, 181, 48, T_PYLONS, PERCENT, () -> tile.limReserve.get(), v -> Long.toString(v), v -> sendLimits(),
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

    private void buildAlerts() {
        paint(8, 36, 146, 64, T_ALERTS, (r, x, y, w, h, hov) -> fieldset(r, x, y, w, h, tr("alerts.by").getString()));
        Alerts.Channel[] ways = Alerts.Channel.values();
        for (int i = 0; i < ways.length; i++) {
            Alerts.Channel c = ways[i];
            int y = 48 + i * 12;
            String name = Component.translatable(c.key()).getString();
            click(14, y, 98, 10, T_ALERTS, (r, x, yy, w, h, hov) -> check(r, x, yy, w, h, name, Alerts.on(tile.alerts.get(), c), hov, false), () -> {
                boolean turningOn = !Alerts.on(tile.alerts.get(), c);
                int bits = Alerts.toggle(tile.alerts.get(), c);
                tile.sendPacketToServer(o -> { o.writeInt(bits); o.writeByte(tile.redstoneMode.get()); }, TileCoreMonitor.MSG_ALERTS);
                say(GOOD, Component.translatable(turningOn ? Alerts.MSG_ON : Alerts.MSG_OFF, name));
            }).setTooltip(() -> tipState(Component.literal(name), onOff(Alerts.on(tile.alerts.get(), c)), Component.translatable(c.info())));
            click(114, y - 1, 34, 12, T_ALERTS, (r, x, yy, w, h, hov) -> button(r, x, yy, w, h, Component.translatable(Alerts.TEST).getString(), btn(), hov, !tile.isLinked()), () -> {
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
        paint(8, 36, 146, 14 + out.size() * 14, T_REDSTONE, (r, x, y, w, h, hov) -> fieldset(r, x, y, w, h, Component.translatable(RedstoneOutput.LABEL).getString()));
        for (int i = 0; i < out.size(); i++) {
            RedstoneOutput.Option o = out.option(i);
            int code = i;
            String word = RedstoneOutputPicker.word(o).getString();
            click(14, 48 + i * 14, 134, 12, T_REDSTONE, (r, x, y, w, h, hov) -> check(r, x, y, w, h, word, out.load(tile.redstoneMode.get()) == code, hov, true), () -> {
                tile.sendPacketToServer(p -> { p.writeInt(tile.alerts.get()); p.writeByte(code); }, TileCoreMonitor.MSG_ALERTS);
                say(GOOD, RedstoneOutputPicker.said(o));
            }).setTooltip(() -> RedstoneOutputPicker.rowTooltip(o, out.load(tile.redstoneMode.get()) == code, tr("redstone.panels")));
        }
        paint(160, 36, 130, 84, T_REDSTONE, (r, x, y, w, h, hov) -> {
            RedstoneOutput.Option now = out.option(tile.redstoneMode.get());
            fieldset(r, x, y, w, h, RedstoneOutputPicker.word(now).getString());
            r.drawWordWrap(Component.translatable(now.info()), x + 6, y + 12, (int) w - 12, text());
            str(r, RedstoneOutputPicker.now(tile.signalFrom(tile)).getString(), x + 6, y + h - 24, 0xFFFF5555);
            str(r, fit(tr("redstone.panels").getString(), w - 12), x + 6, y + h - 13, muted());
        });

        // "Alarm works" (the Rift Meter's redstone control, now every kind's, #107)
        RedstoneControl rc = RedstoneControl.STANDARD;
        paint(8, 140, 146, 14 + rc.size() * 12, T_REDSTONE, (r, x, y, w, h, hov) -> fieldset(r, x, y, w, h, tr("alarm_works").getString()));
        for (int i = 0; i < rc.size(); i++) {
            int code = i;
            Component word = Component.translatable(rc.choice(i).key());
            click(14, 152 + i * 12, 134, 10, T_REDSTONE, (r, x, y, w, h, hov) -> check(r, x, y, w, h, word.getString(), rc.load(tile.alarmRedstone.get()) == code, hov, true), () -> {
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

    // ### Info page (#123; the Info side button of #86 takes it over)

    private void buildInfo() {
        paint(8, 36, W - 16, 166, -1, (r, x, y, w, h, hov) -> {
            if (!info) return;
            fieldset(r, x, y, w, h, tr("info").getString());
            int ly = (int) y + 12;
            int[] size = screenSize();
            Component[] lines = {
                    tr("info.what").withStyle(s -> s.withBold(true)),
                    tr("info.more"),
                    tr("info.start"),
                    tr("info.size", size[0], size[1]), // #159: was in the header
                    tile.owner.isNull() ? tr("info.no_owner") : tr("info.owner", tile.ownerName.get()),
                    tr("info.cc")};
            // #167: the gaps shrink so the text stays inside the box (it reached the bottom edge)
            int[] heights = new int[lines.length];
            for (int i = 0; i < lines.length; i++) heights[i] = font().wordWrapHeight(lines[i], (int) w - 12);
            int gap = CoreMonitorLogic.infoGap(heights, (int) (y + h) - 4 - ly, 4);
            for (int i = 0; i < lines.length; i++) {
                r.drawWordWrap(lines[i], x + 6, ly, (int) w - 12, text());
                ly += heights[i] + gap;
            }
        });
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
        for (int i = 0; i < 3; i++) {
            int rg = i;
            click(W - 20 - (3 - i) * 26, 56, 24, 12, T_STATS, (r, x, y, w, h, hov) -> {
                boolean on = statRange == rg;
                r.fill(x, y, x + w, y + h, on ? 0xFF3A3A48 : hov ? 0xFF2A2A34 : 0xFF1C1C22);
                if (on) r.fill(x, y + h - 1, x + w, y + h, 0xFF8800FF);
                String s = RANGE_SHORT[rg];
                str(r, s, x + (w - font().width(s)) / 2, y + 2, on ? 0xFFFFFFFF : 0xFF9A9AA8);
            }, () -> {
                statRange = rg;
                good("msg.range", RANGE_SHORT[rg]);
            }).setTooltip(() -> tip(tr("range", RANGE_SHORT[rg]), tr("range.info")));
        }
    }

    private void statsPanel(GuiRender r, double x, double y, double w, double h, boolean hov) {
        r.fill(x, y, x + w, y + h, 0xFF2B2B33);
        r.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF17171C);
        boolean live = tile.loaded.get();
        long net = tile.input.get() - tile.output.get();
        String unit = tile.unitName();
        String flow = tr("stats.flow").getString();
        str(r, flow, x + 8, y + 7, 0xFFFFFFFF);
        str(r, tr("stats.tier", tile.tier.get()).getString(), x + 8 + font().width(flow), y + 7, 0xFF9A9AA8);
        String badge = "● " + tr(live ? "stats.live" : "stats.offline").getString();
        int bw = font().width(badge) + 8;
        r.fill(x + w - 8 - bw, y + 5, x + w - 8, y + 17, live ? 0xFF16331F : 0xFF33161A);
        str(r, badge, x + w - 4 - bw, y + 7, live ? 0xFF55FF77 : 0xFFFF5555);
        String big = signed(net) + " " + unit + "/t";
        str(r, big, x + 8, y + 22, net > 0 ? 0xFF55FF55 : net < 0 ? 0xFFFF5555 : 0xFFAAAAAA);
        str(r, tr("stats.per_tick").getString(), x + 8 + font().width(big) + 8, y + 22, 0xFF6A6A78);

        // chart
        double cx = x + 46, cy = y + 38, cw = w - 54, ch = 78;
        r.fill(cx - 1, cy - 1, cx + cw + 1, cy + ch + 1, 0xFF2B2B33);
        r.fill(cx, cy, cx + cw, cy + ch, 0xFF101014);
        long[] d = tile.statSeries[statRange];
        long maxPos = 0, maxNeg = 0;
        for (long v : d) { maxPos = Math.max(maxPos, v); maxNeg = Math.max(maxNeg, -v); }
        long top = Math.max(maxPos, maxNeg == 0 ? 1 : 0), bottom = maxNeg;
        if (top == 0 && bottom == 0) top = 1;
        double zero = cy + ch * top / (double) (top + bottom);
        for (int g = 0; g <= 4; g++) {
            double gy = cy + ch * g / 4D;
            r.fill(cx, gy, cx + cw, gy + 1, 0xFF22222A);
            long v = top - (top + bottom) * g / 4;
            String lab = NumberFormat.shortNum(tile.toUnit(v));
            str(r, lab, cx - 4 - font().width(lab), gy - 4, 0xFF6A6A78);
        }
        r.fill(cx, zero, cx + cw, zero + 1, 0xFF4A4A58);
        if (d.length == 0) {
            String msg = tr(statRange == 0 ? "stats.no_history" : "stats.collecting").getString();
            str(r, msg, cx + (cw - font().width(msg)) / 2, cy + ch / 2 - 12, 0xFF9A9AA8);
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
        str(r, "-" + RANGE_SHORT[statRange], cx, cy + ch + 3, 0xFF6A6A78);
        String nowWord = tr("stats.now").getString();
        str(r, nowWord, cx + cw - font().width(nowWord), cy + ch + 3, 0xFF6A6A78);

        // cards
        boolean none = tile.statMinutes == 0;
        String[] labels = {tr("stats.avg").getString(), tr("stats.peak_in").getString(), tr("stats.peak_out").getString(), tr("stats.low").getString()};
        String[] values = {none ? "-" : signed(tile.statAvg) + "/t", none ? "-" : "+" + NumberFormat.shortNum(tile.toUnit(tile.statPeakIn)) + "/t",
                none ? "-" : "-" + NumberFormat.shortNum(tile.toUnit(tile.statPeakOut)) + "/t",
                tile.statLow < 0 ? "-" : String.format(Locale.ROOT, "%.1f%%", tile.statLow)};
        double cardW = (w - 16 - 3 * 4) / 4, cardY = y + h - 34;
        for (int i = 0; i < 4; i++) {
            double kx = x + 8 + i * (cardW + 4);
            r.fill(kx, cardY, kx + cardW, cardY + 26, 0xFF2B2B33);
            r.fill(kx + 1, cardY + 1, kx + cardW - 1, cardY + 25, 0xFF1F1F26);
            str(r, labels[i], kx + 3, cardY + 4, 0xFF9A9AA8);
            str(r, fit(values[i], cardW - 6), kx + 3, cardY + 15, 0xFFFFFFFF);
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

    /** One row of radio buttons; each reports "Group: choice" and has a tooltip with the group's info line. */
    private void radios(int x, int y, int onTab, String group, String infoKey, String[] labels, IntSupplier selected, IntConsumer onPick) {
        radios(x, y, onTab, group, infoKey, labels, 0, labels.length, selected, onPick);
    }

    /** Radios {@code from} (incl.) to {@code to} (excl.) of {@code labels} on one row: a long group spans two rows. */
    private void radios(int x, int y, int onTab, String group, String infoKey, String[] labels, int from, int to, IntSupplier selected, IntConsumer onPick) {
        int cx = x;
        for (int i = from; i < to; i++) {
            int idx = i, w = font().width(labels[i]) + 12;
            click(cx, y, w, 10, onTab, (r, bx, by, bw, bh, hov) -> check(r, bx, by, bw, bh, labels[idx], selected.getAsInt() == idx, hov, true), () -> {
                onPick.accept(idx);
                good("msg.pick", group, labels[idx]);
            }).setTooltip(() -> tipState(Component.literal(group + ": " + labels[idx]),
                    tr(selected.getAsInt() == idx ? "selected" : "select").withStyle(selected.getAsInt() == idx ? ChatFormatting.GREEN : ChatFormatting.GOLD),
                    tr(infoKey)));
            cx += w + 3;
        }
    }

    private GuiTextField input(int x, int y, int w, int onTab, int colour, String value, int maxLength, Supplier<List<Component>> tooltip) {
        var f = GuiTextField.create(root, 0xFF0B0710, 0xFF1E1E1E, colour | 0xFF000000); // alpha byte required, or the text is invisible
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
            until = System.currentTimeMillis() + 3000;
        }

        void settle() {
            if (set && (saved.getAsLong() == local || System.currentTimeMillis() > until)) set = false;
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
            click(bx, y, 12, 12, onTab, (r, xx, yy, ww, hh, hov) -> button(r, xx, yy, ww, hh, dir < 0 ? "-" : "+", btn(), hov, false), () -> {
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
        var f = GuiTextField.create(root, 0xFF0B0710, 0xFF1E1E1E, 0xFFFFFF55);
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

    // ### Drawing helpers (mockup colours; dark variants follow BC's theme)

    private static int panelBg() { return darkMode ? 0xFF2B2B33 : 0xFFC6C6C6; }
    private static int outline() { return 0xFF1E1E1E; }
    private static int text() { return darkMode ? 0xFFE0E0E0 : 0xFF303030; }
    private static int head() { return darkMode ? 0xFFEDE6FF : 0xFF3F3F3F; }
    private static int muted() { return darkMode ? 0xFF9A9AA8 : 0xFF4A4A4A; }
    private static int fieldCol() { return darkMode ? 0xFF55555F : 0xFF8B8B8B; }
    private static int btn() { return darkMode ? 0xFF4A4A56 : 0xFF8B8B8B; }
    private static int subBg() { return darkMode ? 0xFF22222A : 0xFFD6D6D6; }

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

    private static int mixCol(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    private static int lighten(int c) { return mixCol(c, 0xFFFFFF, 0.22F); }
    private static int darken(int c) { return mixCol(c, 0x000000, 0.35F); }

    /** The window: dark outline, grey body, light top-left and dark bottom-right bevel. */
    private static void panel(GuiRender r, double x, double y, double w, double h) {
        r.fill(x, y, x + w, y + h, outline());
        r.fill(x + 1, y + 1, x + w - 1, y + h - 1, panelBg());
        int hi = darkMode ? 0xFF45454F : 0xFFFFFFFF, lo = darkMode ? 0xFF17171C : 0xFF555555;
        r.fill(x + 1, y + 1, x + w - 1, y + 3, hi);
        r.fill(x + 1, y + 3, x + 3, y + h - 1, hi);
        r.fill(x + 3, y + h - 3, x + w - 1, y + h - 1, lo);
        r.fill(x + w - 3, y + 3, x + w - 1, y + h - 3, lo);
    }

    /** A grey-bordered box with its title sitting in the top line, like an HTML fieldset. */
    private static void fieldset(GuiRender r, double x, double y, double w, double h, String legend) {
        double top = y + 4;
        int c = fieldCol();
        r.fill(x, top, x + w, top + 1, c);
        r.fill(x, y + h - 1, x + w, y + h, c);
        r.fill(x, top, x + 1, y + h, c);
        r.fill(x + w - 1, top, x + w, y + h, c);
        int tw = font().width(legend);
        r.fill(x + 5, y, x + 11 + tw, y + 9, panelBg());
        str(r, legend, x + 8, y, head());
    }

    private static void button(GuiRender r, double x, double y, double w, double h, String label, int bg, boolean hover, boolean disabled) {
        int base = disabled ? (darkMode ? 0xFF33333A : 0xFFA6A6A6) : hover ? lighten(bg) : bg;
        r.fill(x, y, x + w, y + h, outline());
        r.fill(x + 1, y + 1, x + w - 1, y + h - 1, base);
        r.fill(x + 1, y + 1, x + w - 1, y + 2, lighten(base));
        r.fill(x + 1, y + 2, x + 2, y + h - 1, lighten(base));
        r.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, darken(base));
        r.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, darken(base));
        if (label.isEmpty()) return;
        if (label.length() == 1) { // #79: a one-character icon label (- + < >) stays in the pixel font
            var icon = dev.restjack.draconicascension.ui.UiFont.pixel(label);
            r.drawString(icon, x + (w - font().width(icon)) / 2, y + (h - 8) / 2, disabled ? 0xFF7A7A7A : 0xFFFFFFFF, false);
            return;
        }
        String l = fit(label, w - 6);
        str(r, l, x + (w - font().width(l)) / 2, y + (h - 8) / 2, disabled ? 0xFF7A7A7A : 0xFFFFFFFF);
    }

    /**
     * Toggle box (or radio button) with its label. Toggle: green when on; grey with a red corner when off (like Field
     * Crystal and DE's toggles). Radio: a green dot when picked.
     */
    private static void check(GuiRender r, double x, double y, double w, double h, String label, boolean on, boolean hover, boolean radio) {
        double by = y + (h - 8) / 2;
        if (radio) {
            r.fill(x, by, x + 8, by + 8, hover ? 0xFFFFFFFF : outline());
            r.fill(x + 1, by + 1, x + 7, by + 7, darkMode ? 0xFF15151A : 0xFFFFFFFF);
            if (on) r.fill(x + 2, by + 2, x + 6, by + 6, 0xFF40C040);
            int bg = panelBg(); // round it off a little
            r.fill(x, by, x + 1, by + 1, bg);
            r.fill(x + 7, by, x + 8, by + 1, bg);
            r.fill(x, by + 7, x + 1, by + 8, bg);
            r.fill(x + 7, by + 7, x + 8, by + 8, bg);
        } else if (on) {
            r.fill(x, by, x + 8, by + 8, hover ? 0xFFFFFFFF : 0xFF2E8C2E);
            r.fill(x + 1, by + 1, x + 7, by + 7, 0xFF40C040);
        } else {
            r.fill(x, by, x + 8, by + 8, hover ? 0xFFFFFFFF : outline());
            r.fill(x + 1, by + 1, x + 7, by + 7, 0xFF6A6A6A);
            r.fill(x + 4, by + 4, x + 7, by + 7, 0xFFD03030);
        }
        str(r, fit(label, w - 12), x + 11, y + (h - 8) / 2, text());
    }

    /** Dark card with a coloured border (status boxes, pylon rows, tier cards). */
    private static void card(GuiRender r, double x, double y, double w, double h, int border) {
        r.fill(x, y, x + w, y + h, border);
        r.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF0B0710);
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

package dev.restjack.draconicascension.grinder.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.ui.BoxArea;
import dev.restjack.draconicascension.ui.BoxPicker;
import dev.restjack.draconicascension.ui.ChannelList;
import dev.restjack.draconicascension.ui.ChannelPicker;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.SidesPicker;
import dev.restjack.draconicascension.ui.SidesPopup;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.SlotRole;
import dev.restjack.draconicascension.ui.XpPanel;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatEntityFilter;
import dev.restjack.draconicascension.ui.FlatSlots;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.SoftStatus;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.ControlPanel;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiItemStack;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modulargui.GuiEntityFilter;
import com.brandon3055.brandonscore.lib.entityfilter.FilterBase;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.grinder.FilterDiff;
import dev.restjack.draconicascension.grinder.GrinderLogic;
import dev.restjack.draconicascension.grinder.GrinderMenu;
import dev.restjack.draconicascension.grinder.MobGrinderTile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Mob Grinder tier screen, 316 x 236 (style rule: fits 320 x 240, a tooltip on every control, a status message on
 * every click, the filter's too through {@link FilterWatch}, toggles green when on and grey with a red corner when
 * off). Energy bar and Battery slot ({@link SlotRole#BATTERY}, #126) on the left; the entity filter (Brandon's Core's,
 * as on DE's grinder; a button makes it fill the window), or in its place the zone page (the shared box rows,
 * {@link BoxArea}, front-of-face anchor, #126); weapon slot, the Zone button, two toggles and the Rift channel
 * ({@link ChannelPicker}, #93) under it; the XP tank and the tier's stats bottom left; status line and player inventory
 * bottom right. Side column (#86): drop sides ({@link SidesPopup}, #87), Redstone, Settings (theme, Show area), Info.
 * <p>
 * #213 (#196): the flat look (style guide 1b): flat slots, buttons and toggles (the picked blue when on), the entity
 * filter in flat colours for both themes ({@link FlatEntityFilter}, #208 / #209), the window title kept above the big
 * filter, a soft status box (the state, then the kills) in place of the hint line, the stats box with the tier's numbers,
 * flat Settings and an Info window sized to its text.
 */
public class GrinderScreen extends ContainerGuiProvider<GrinderMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.mob_grinder");
    private static final String LANG = "screen.draconicascension.mob_grinder.";

    /** {@code tip} followed by its key hint lines (#104). */
    private static List<Component> withHints(List<Component> tip, KeyHints hints) {
        List<Component> out = new ArrayList<>(tip);
        out.addAll(ScreenKit.hints(hints));
        return out;
    }
    private static final int W = 298, H = 236;
    /** Width of the left column (XP tank, stats). */
    private static final int LW = 120;
    /** Stats box accents (dark-theme values), made readable on the light theme through {@code ListColours.on} (#209). */
    private static final int AQUA = 0xFF7FE8DE, GOLD = 0xFFFFAA00;
    /** #213: the status box right of the toggle row, above the inventory's title: x, y, height (two rows). */
    static final int STATUS_X = 140, STATUS_Y = 113, STATUS_H = 24;
    /**
     * #245: the large filter view ends this far above the window's bottom: the large-view status box (14 px high, 4 px
     * from the bottom) starts at 18, and 4 px of the backdrop lie between them.
     */
    static final int LARGE_FILTER_END = 22, LARGE_STATUS_H = 14, LARGE_STATUS_BOTTOM = 4;

    private MobGrinderTile tile;
    /** #488: the Control panel; the status line asks it first, so the status, the panel and the tab agree. */
    private ControlPanel control;
    private Supplier<Component> flash;
    private long flashUntil;
    private boolean largeView;
    /** The zone page is shown in place of the filter (#126). */
    private boolean zonePage;
    /** The box the screen last asked for, until the server's copy catches up (1 s). */
    private int[] pendingRad, pendingOff;
    private long pendingUntil;
    /** How long the screen shows the box it asked for (not a message timer; #161 named it). */
    private static final long PENDING_MS = 1000;

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return FlatWindow.root(gui); // #241: the flat window (style guide 1b)
    }

    private void show(Component c) {
        show(() -> c);
    }


    /** Sets the mode the way Brandon's Core's own switch did (synced to the server), and says it. */
    private void cycleRs(int step) {
        int next = RedstoneControl.STANDARD.step(tile.getRSMode().index, step);
        tile.setRSMode(IRSSwitchable.RSMode.values()[next]);
        show(RedstoneButton.said(RedstoneControl.STANDARD.mode(next)));
    }

    private void show(Supplier<Component> c) {
        flash = c;
        flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS; // #161: the shared timer
    }

    private static Component on(boolean v) {
        return StatusBox.word(TOOLKIT.translate(v ? "on" : "off"), StatusState.on(v));
    }

    private int[] rad() {
        return pendingRad != null && ScreenClock.millis() < pendingUntil ? pendingRad.clone() : tile.radius();
    }

    private int[] off() {
        return pendingOff != null && ScreenClock.millis() < pendingUntil ? pendingOff.clone() : tile.offset();
    }

    /** "11x11x11": blocks across on X, Y, Z. */
    private String zoneText() {
        return BoxPicker.size(rad());
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<GrinderMenu> screenAccess) {
        gui.initStandardGui(W, H);
        GrinderMenu menu = screenAccess.getMenu();
        tile = menu.tile;
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        // #86 / #100: title only in the header; Sides, Redstone, Settings and Info in the side column (#213: flat)
        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        SidesPopup sidesWin = SidesPopup.create().flat(true);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        side.toggle(() -> FieldCrystalClient.TEX.get(SidesPopup.ICON), sidesWin::isOpen, () -> sidesWin.tip(sides(), sideCodes()), sidesWin::toggle);
        // #482: the shared Control tab (left click: the Control panel; right click: next mode)
        control = side.control(ControlPanel.create(RedstoneControl.STANDARD, () -> tile.getRSMode().index, this::cycleRs,
                () -> ControlPanel.signalAt(tile.getBlockPos())).info(() -> List.of(TOOLKIT.translate("redstone.info"))));
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        // Player inventory bottom right (flat slots under every slot of the screen), the status box above it.
        FlatSlots flatSlots = FlatSlots.under(root);
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(flatSlots::add);
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_RIGHT, -5, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        // #213: the soft status box: the state (a click's message for 2.5 s), then the kills
        SoftStatus.create(root, this::statusTop, this::statusCounts).setTooltip(this::statusTip)
                .constrain(LEFT, relative(root.get(LEFT), STATUS_X)).constrain(RIGHT, relative(root.get(RIGHT), -5))
                .constrain(TOP, relative(root.get(TOP), STATUS_Y)).constrain(HEIGHT, literal(STATUS_H));

        // Energy bar down the left, the Battery slot under it (#126: the shared slot role, #112 / #124).
        GuiSlots charge = flatSlots.add(GuiSlots.singleSlot(root, screenAccess, menu.charge, 0))
                .setEmptyIcon(FieldCrystalClient.TEX.get(SlotRole.BATTERY.icon()))
                .setTooltip(() -> List.of(Component.translatable(SlotRole.BATTERY.lineKey(), TOOLKIT.translate("battery")),
                        TOOLKIT.translate("battery.sources").withStyle(ChatFormatting.GOLD),
                        Component.translatable(SlotRole.BATTERY.infoKey()).withStyle(ChatFormatting.GRAY)))
                .constrain(LEFT, relative(root.get(LEFT), 5))
                .constrain(TOP, relative(root.get(TOP), 92));
        var energyBar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        energyBar.container()
                .constrain(TOP, relative(root.get(TOP), 16))
                .constrain(LEFT, relative(root.get(LEFT), 7))
                .constrain(BOTTOM, relative(charge.get(TOP), -2))
                .constrain(WIDTH, literal(14));

        // Row under the filter: weapon, zone size, three toggles.
        GuiSlots weapon = flatSlots.add(GuiSlots.singleSlot(root, screenAccess, menu.weapon, 0))
                .setEmptyIcon(BCGuiTextures.get("slots/sword"))
                .setTooltip(() -> List.of(TOOLKIT.translate("weapon"), TOOLKIT.translate("weapon.info", GrinderLogic.roman(tile.looting())).withStyle(ChatFormatting.GRAY)))
                .constrain(LEFT, relative(root.get(LEFT), 26))
                .constrain(TOP, relative(root.get(TOP), 113));
        // Zone (#126): opens the zone page (the shared box rows) in place of the filter; again: back to the filter.
        GuiButton zone = FlatButton.create(root, () -> TOOLKIT.translate(zonePage ? "zone.filter" : "zone.button"))
                .setTooltip(() -> withHints(List.of(TOOLKIT.translate("zone", zoneText()),
                        TOOLKIT.translate("zone.front").withStyle(ChatFormatting.GOLD),
                        TOOLKIT.translate("zone.info").withStyle(ChatFormatting.GRAY)),
                        KeyHints.of().click(LANG + (zonePage ? "zone.to_filter" : "zone.to_zone"))))
                .onPress(() -> {
                    zonePage = !zonePage;
                    if (zonePage) largeView = false;
                    show(TOOLKIT.translate(zonePage ? "zone.opened" : "zone.closed", zoneText()));
                })
                .constrain(LEFT, relative(weapon.get(RIGHT), 2))
                .constrain(TOP, relative(root.get(TOP), 113))
                .constrain(WIDTH, literal(36))
                .constrain(HEIGHT, literal(16));
        // #86: Show area moved to Settings, the drop sides to the side column
        GuiButton pickItems = toggle(root, Items.HOPPER, tile.collectItems::get, () -> tile.requestSetting(MobGrinderTile.SET_ITEMS, 0), "items")
                .constrain(LEFT, relative(zone.get(RIGHT), 2)).constrain(TOP, match(zone.get(TOP)));
        GuiButton pickXp = toggle(root, Items.EXPERIENCE_BOTTLE, tile.collectXp::get, () -> tile.requestSetting(MobGrinderTile.SET_XP, 0), "xp")
                .constrain(LEFT, relative(pickItems.get(RIGHT), 1)).constrain(TOP, match(zone.get(TOP)));
        // Rift channel (#126 on the shared channel pick page, #93, with its Joined marker, #85)
        GuiButton chan = FlatButton.icon(root, () -> UiIcons.Client.material(tile.channelShown.get().isEmpty() ? UiIcons.NO_CHANNEL : UiIcons.CHANNEL))
                .setTooltip(this::channelTip)
                .onPress(this::pickChannel, GuiButton.LEFT_CLICK)
                .onPress(() -> setChannel("", ""), GuiButton.RIGHT_CLICK)
                .constrain(LEFT, relative(pickXp.get(RIGHT), 3)).constrain(TOP, match(zone.get(TOP)))
                .constrain(WIDTH, literal(16)).constrain(HEIGHT, literal(16));

        // XP tank (the shared XP panel, #125), then the stats.
        XpPanel.build(TOOLKIT, root, 5, 136, LW, new XpPanel.Host() {
            @Override public long xp() { return tile.xp(); }
            @Override public long tank() { return tile.tankSize(); }
            @Override public void say(Component message) { show(message); }
            @Override public void send(int op, int levels) { tile.sendPacketToServer(out -> out.writeByte(op).writeInt(levels), MobGrinderTile.PKT_XP); }
            @Override public Component comparator() { return XpPanel.comparatorTank(); }
        }, true);
        new StatsBox(root).constrain(LEFT, relative(root.get(LEFT), 5)).constrain(WIDTH, literal(LW))
                .constrain(TOP, relative(root.get(TOP), 171)).constrain(BOTTOM, relative(root.get(BOTTOM), -7));

        // Entity filter (made last so the large view covers everything; its button sits on top of it).
        buildZonePage(root);
        // #245: in the large view one opaque backdrop in the window's fill lies behind the filter and the status box under
        // it, so the stats and slots it covers never show through the gap or the rounded corners
        GuiRectangle largeBack = new GuiRectangle(root).fill(FlatButton::panelFill);
        largeBack.setOpaque(true);
        largeBack.setEnabled(() -> largeView && !zonePage);
        largeBack.constrain(TOP, relative(root.get(TOP), 16)).constrain(LEFT, relative(root.get(LEFT), 4))
                .constrain(RIGHT, relative(root.get(RIGHT), -4)).constrain(BOTTOM, relative(root.get(BOTTOM), -4));
        // #213: a flat list box; the big view starts under the heading, so the window's title stays in sight
        GuiElement<?> filterBG = FlatButton.box(root);
        filterBG.setOpaque(true);
        filterBG.constrain(TOP, relative(root.get(TOP), 16))
                .constrain(LEFT, relative(root.get(LEFT), () -> largeView ? 4D : 26D))
                .constrain(RIGHT, relative(root.get(RIGHT), () -> largeView ? -4D : -5D))
                .constrain(BOTTOM, relative(root.get(TOP), () -> largeView ? H - LARGE_FILTER_END : 110D));
        filterBG.setEnabled(() -> !zonePage);
        GuiEntityFilter filterUI = FlatEntityFilter.skin(new GuiEntityFilter(filterBG, tile.entityFilter));
        Constraints.bind(filterUI, filterBG, 2);
        // #213: a flat button with an arrow (up: make it big, down: back to small)
        GuiButton resize = FlatButton.create(root, null, (r, x, y, c) -> (largeView ? FlatButton.ARROW_DOWN : FlatButton.ARROW_UP).draw(r, x, y, c))
                .setTooltip(() -> List.of(TOOLKIT.translate(largeView ? "filter.small" : "filter.large"), TOOLKIT.translate("filter.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    largeView = !largeView;
                    show(TOOLKIT.translate(largeView ? "filter.large.done" : "filter.small.done"));
                });
        resize.setEnabled(() -> !zonePage);
        resize.constrain(WIDTH, literal(14)).constrain(HEIGHT, literal(14))
                .constrain(RIGHT, relative(filterBG.get(RIGHT), -2)).constrain(BOTTOM, relative(filterBG.get(BOTTOM), -2));
        // Brandon's Core's filter has no click hook: this sees clicks over it (and passes them on) and names each change.
        Constraints.bind(new FilterWatch(filterBG, resize), filterBG);
        // In the large view the filter covers the normal status line, so a second one shows under it.
        SoftStatus.create(root, this::statusTop, null).setTooltip(this::statusTip).setEnabled(() -> largeView)
                .constrain(LEFT, relative(root.get(LEFT), 4)).constrain(RIGHT, relative(root.get(RIGHT), -4))
                .constrain(BOTTOM, relative(root.get(BOTTOM), -LARGE_STATUS_BOTTOM)).constrain(HEIGHT, literal(LARGE_STATUS_H));

        // last: the windows lie over everything. Drop sides (#126 on the shared sides picker, #87).
        control.attach(this::show); // #482: over the page, under the other windows
        sidesWin.attach(TOOLKIT, root, sides(), this::show);
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 150, SidePanel.TITLE + 13 + 2 * SidePanel.ROW + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        SidePanel.flatToggleRow(sb, 0, 13 + SidePanel.ROW, tile.showArea::get, () -> {
            tile.requestSetting(MobGrinderTile.SET_SHOW_AREA, 0);
            show(() -> TOOLKIT.translate("show_area").append(": ").append(on(tile.showArea.get())));
        }, TOOLKIT.translate("show_area"), () -> List.of(TOOLKIT.translate("show_area").append(": ").append(on(tile.showArea.get())),
                TOOLKIT.translate("show_area.info").withStyle(ChatFormatting.GRAY)));
        // #272: what it does, then its numbers in a stats card (they were gold "Label: value" lines); #204: sized to its parts
        info.stats(this::infoStats).guide("mob_grinder").info(TOOLKIT, root, 200, 0, this::infoLines, Palette.BG::text, this::show);
    }

    /** Info window's text (#272): what it does (the block tooltip's line). */
    private List<Component> infoLines() {
        return List.of(Component.translatable("tooltip.draconicascension.mob_grinder.what"));
    }

    /** Info window's numbers (#86; #272: a stats card): zone, looting, speed, cost per health, tank. */
    private List<StatRows.Row> infoStats() {
        int w = GrinderLogic.zoneWidth(tile.maxSize());
        return List.of(
                StatRows.row(TOOLKIT.translate("info.zone"), Component.literal(w + "x" + w + "x" + w)),
                StatRows.row(TOOLKIT.translate("info.looting"), Component.literal(GrinderLogic.roman(tile.looting()))),
                StatRows.row(TOOLKIT.translate("info.speed"), TOOLKIT.translate("info.speed.value", NumberFormat.seconds(tile.tuning().interval()[tile.tier()]), tile.tuning().perStrike()[tile.tier()])),
                StatRows.row(TOOLKIT.translate("info.cost"), Component.literal(NumberFormat.fullOp(tile.opPerHealth()))),
                StatRows.row(TOOLKIT.translate("info.tank"), Component.literal(NumberFormat.full(tile.tankSize()))));
    }

    /** #213: status line 1: a click's message for 2.5 s, else the state in its colour with its icon (#101, #102). */
    private Component statusTop() {
        if (flash != null && ScreenClock.millis() < flashUntil) return flash.get();
        int st = tile.status.get();
        // #482: "Off (Always off)" or "Waiting for redstone (needs a signal)". #488: asked first, from the same mode and
        // signal as the Control tab and panel (not the synced status), so the line never says Running while the tab is red
        if (st != GrinderLogic.ST_DISABLED) {
            Component idle = control == null ? null : control.idleLine();
            if (idle != null) return idle;
            if (st == GrinderLogic.ST_OFF) st = GrinderLogic.ST_IDLE; // the server has not seen the signal change yet
        }
        return StatusBox.paint(TOOLKIT.translate("state." + GrinderLogic.stateKey(st)), GrinderLogic.statusState(st));
    }

    /** #213: status line 2: the kills so far. */
    private Component statusCounts() {
        return TOOLKIT.translate("stat.kills", NumberFormat.full(tile.kills.get()));
    }

    /** The status box's tooltip: both lines in full, then the hint the old line showed when idle. */
    private List<Component> statusTip() {
        return List.of(statusTop(), statusCounts(), TOOLKIT.translate("hint").withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ zone page (#126)

    /** The zone page over the filter's place: a heading, the shared box rows and Reset. */
    private void buildZonePage(GuiElement<?> root) {
        GuiElement<?> page = FlatButton.box(root); // #213: the flat list box
        page.setOpaque(true);
        page.setEnabled(() -> zonePage);
        page.constrain(TOP, relative(root.get(TOP), 16)).constrain(LEFT, relative(root.get(LEFT), 26))
                .constrain(RIGHT, relative(root.get(RIGHT), -5)).constrain(BOTTOM, relative(root.get(TOP), 110));
        new com.brandon3055.brandonscore.client.gui.modular.elements.GuiText(page, () -> TOOLKIT.translate("zone", zoneText()))
                .setTextColour(ListColours::text).setShadow(false).setAlignment(com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align.LEFT)
                .setTooltip(() -> List.of(TOOLKIT.translate("zone", zoneText()), TOOLKIT.translate("zone.front").withStyle(ChatFormatting.GOLD),
                        TOOLKIT.translate("zone.info").withStyle(ChatFormatting.GRAY)))
                .constrain(LEFT, relative(page.get(LEFT), 5)).constrain(TOP, relative(page.get(TOP), 5))
                .constrain(WIDTH, literal(W - 41)).constrain(HEIGHT, literal(9));
        new com.brandon3055.brandonscore.client.gui.modular.elements.GuiText(page, () -> TOOLKIT.translate("zone.front"))
                .setTextColour(ListColours::dim).setShadow(false).setAlignment(com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align.LEFT)
                .setTooltip(() -> List.of(TOOLKIT.translate("zone.front"), TOOLKIT.translate("zone.info").withStyle(ChatFormatting.GRAY)))
                .constrain(LEFT, relative(page.get(LEFT), 5)).constrain(TOP, relative(page.get(TOP), 15))
                .constrain(WIDTH, literal(W - 41)).constrain(HEIGHT, literal(9));
        BoxArea area = BoxArea.build(TOOLKIT, page, 5, 30, new ZoneHost(), () -> TOOLKIT.translate("zone.note"), true);
        GuiButton reset = FlatButton.create(page, () -> TOOLKIT.translate("zone.reset"))
                .setTooltip(() -> List.of(TOOLKIT.translate("zone.reset"), TOOLKIT.translate("zone.reset.info", BoxPicker.size(GrinderLogic.radiusFromSize(tile.maxSize())))
                        .withStyle(ChatFormatting.GRAY)))
                .onPress(area::reset);
        reset.constrain(LEFT, relative(page.get(LEFT), 5)).constrain(TOP, relative(page.get(TOP), 72))
                .constrain(WIDTH, literal(60)).constrain(HEIGHT, literal(14));
    }

    /** The zone page's link to the grinder: the box rows ask, the server clamps and syncs back. */
    private final class ZoneHost implements BoxArea.Host {
        @Override public boolean editable() { return true; } // the server checks the owner (audit L4)
        @Override public boolean ready() { return true; }
        @Override public int[] radius() { return rad(); }
        @Override public int[] offset() { return off(); }
        @Override public BoxPicker.Limits limits() { return tile.limits(); }
        @Override public BoxPicker.Anchor anchor() { return BoxPicker.Anchor.FRONT; }
        @Override public BoxPicker.Face face() { return tile.face(); }
        @Override public void say(Component message) { show(message); }

        @Override
        public void store(int[] radius, int[] offset) {
            pendingRad = radius.clone();
            pendingOff = offset.clone();
            pendingUntil = ScreenClock.millis() + PENDING_MS;
        }

        @Override
        public void sendAxis(String which, int axis, int delta) {
            tile.requestBox(which.equals("rad") ? MobGrinderTile.BOX_RAD : MobGrinderTile.BOX_OFF, axis, delta);
        }

        @Override
        public void sendReset() {
            tile.requestSetting(MobGrinderTile.SET_BOX_RESET, 0);
        }
    }

    // ------------------------------------------------------------------ drop sides (#126)

    private SidesPicker sidesPicker;

    private int[] sideCodes() {
        int[] c = new int[6];
        for (int i = 0; i < 6; i++) c[i] = GrinderLogic.sideOn(tile.dropSides.get(), i) ? 1 : 0;
        return c;
    }

    private SidesPicker sides() {
        if (sidesPicker != null) return sidesPicker;
        sidesPicker = SidesPicker.world(SideControl.OUT_ONLY, new SidesPicker.Host() {
            @Override
            public int code(int side) {
                return GrinderLogic.sideOn(tile.dropSides.get(), side) ? 1 : 0;
            }

            @Override
            public boolean change(int side, int code, boolean back) {
                if ((code == 1) == GrinderLogic.sideOn(tile.dropSides.get(), side)) return true;
                tile.requestSetting(MobGrinderTile.SET_SIDE, side);
                return true;
            }

            @Override
            public void say(Component message) {
                show(message);
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return TOOLKIT.translate(mode == SideControl.Mode.OUT ? "sides.out" : "sides.off");
            }

            @Override
            public List<Component> notes() {
                return List.of(TOOLKIT.translate("sides.info"));
            }
        }).at(tile::getBlockPos, dev.restjack.draconicascension.ui.SidesNet.Flow.ITEMS); // 3D view (#182)
        return sidesPicker;
    }

    // ------------------------------------------------------------------ Rift channel (#126)

    private Component channelText() {
        String id = tile.channelShown.get();
        if (id.isEmpty()) return Component.translatable("ui.draconicascension.channel.none").withStyle(ChatFormatting.GRAY);
        return Component.literal(tile.channelName.get()).withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    private List<Component> channelTip() {
        return withHints(List.of(TOOLKIT.translate("channel"), channelText().copy(),
                        TOOLKIT.translate("links", tile.links()).withStyle(ChatFormatting.GOLD),
                        TOOLKIT.translate("channel.info").withStyle(ChatFormatting.GRAY)),
                KeyHints.of().click(ChannelList.P_OPEN).rightClick(LANG + "channel.clear"));
    }

    /** Click on the channel button: the shared channel list (#93), with "No channel" first and the Joined marker (#85). */
    private void pickChannel() {
        ChannelPicker.open(TOOLKIT.translate("channel"), tile.channelRows, tile.channelShown.get(),
                row -> setChannel(row.get("id").getAsString(), row.has("n") ? row.get("n").getAsString() : ""));
    }

    private void setChannel(String id, String name) {
        if (id.isEmpty() && tile.channelShown.get().isEmpty()) {
            show(TOOLKIT.translate("channel.none_yet"));
            return;
        }
        tile.requestChannel(id);
        show(id.isEmpty() ? TOOLKIT.translate("channel.cleared") : TOOLKIT.translate("channel.set", name));
    }

    private GuiButton toggle(GuiElement<?> parent, Item icon, Supplier<Boolean> state, Runnable invert, String key) {
        // #213: the flat toggle, the picked blue when on
        GuiButton b = FlatButton.create(parent, null)
                .setTooltip(() -> List.of(TOOLKIT.translate(key).append(": ").append(on(state.get())), TOOLKIT.translate(key + ".info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    invert.run();
                    show(() -> TOOLKIT.translate(key).append(": ").append(on(state.get())));
                })
                .setToggleMode(state);
        Constraints.size(b, 16, 16);
        Constraints.bind(new GuiItemStack(b, new ItemStack(icon)).enableStackToolTip(false), b, 1);
        return b;
    }

    // ------------------------------------------------------------------ panels

    /** The tier's numbers: zone, Looting, speed and cost (#213: the state and kills moved to the status box). */
    private class StatsBox extends GuiElement<StatsBox> {
        StatsBox(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> List.of(TOOLKIT.translate("stats"), TOOLKIT.translate("stats.info").withStyle(ChatFormatting.GRAY)));
            Constraints.bind(FlatButton.box(this), this);
            SidePanel.text(this, 5, 4, LW - 9, 50, this::lines, ListColours::text);
        }

        private List<Component> lines() {
            int weaponLoot = tile.weaponLooting();
            int loot = GrinderLogic.looting(tile.looting(), weaponLoot);
            return List.of(TOOLKIT.translate("stat.zone", zoneText()),
                    TOOLKIT.translate(weaponLoot > tile.looting() ? "stat.looting.weapon" : "stat.looting", GrinderLogic.roman(loot))
                            .withColor(ListColours.on(AQUA) & 0xFFFFFF),
                    TOOLKIT.translate("stat.speed", GrinderLogic.rate(tile.killsPerSecond()), NumberFormat.full(tile.opPerHealth()))
                            .withColor(ListColours.on(GOLD) & 0xFFFFFF));
        }
    }

    /**
     * Status messages for the entity filter. Invisible and never takes a click (the filter under it still gets every
     * one). Each tick it compares the filter with its last look and names the change ("Filter: Hostile Mobs Only",
     * "Filter: added Filter Tamed"); changes come back from the server a tick or two after the click. A click over the
     * filter that changes nothing within half a second (opening the add menu, a text field) says so.
     */
    private class FilterWatch extends GuiElement<FilterWatch> {
        private static final String BC = "mod_gui.brandonscore.entity_filter";
        private final GuiElement<?> skip;
        private Map<Integer, FilterDiff.Node> last;
        private int age, clickWait = -1;

        FilterWatch(@NotNull GuiParent<?> parent, GuiElement<?> skip) {
            super(parent);
            this.skip = skip;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button, boolean consumed) {
            if (GuiRender.isInRect(xMin(), yMin(), xSize(), ySize(), mouseX, mouseY) && !skip.isMouseOver()) clickWait = 10;
            return super.mouseClicked(mouseX, mouseY, button, consumed);
        }

        @Override
        public void tick(double mouseX, double mouseY) {
            super.tick(mouseX, mouseY);
            Map<Integer, FilterDiff.Node> now = snapshot();
            if (now == null) return;
            FilterDiff.Change c = last == null ? null : FilterDiff.diff(last, now);
            last = now;
            // The first second is the server's sync of the filter, not a change.
            if (age++ < 20 || c == null) return;
            if (c.kind() != FilterDiff.Kind.NONE) {
                show(describe(c));
                clickWait = -1;
            } else if (clickWait > 0 && --clickWait == 0) {
                show(TOOLKIT.translate("filter.no_change"));
            }
        }

        private Map<Integer, FilterDiff.Node> snapshot() {
            var level = Minecraft.getInstance().level;
            if (level == null) return null;
            Map<Integer, FilterDiff.Node> m = new HashMap<>();
            for (FilterBase node : tile.entityFilter.nodeMap.values()) {
                CompoundTag tag = node.serializeNBT(level.registryAccess());
                tag.remove("node_id");
                tag.remove("sub_nodes");
                Map<String, String> fields = new TreeMap<>();
                for (String k : tag.keySet()) {
                    Tag t = tag.get(k);
                    fields.put(k, t instanceof StringTag(String v) ? v : t instanceof ByteTag(byte b) ? String.valueOf(b != 0) : String.valueOf(t));
                }
                m.put(node.getNodeId(), new FilterDiff.Node(node.getType().name().toLowerCase(Locale.ROOT), fields));
            }
            return m;
        }

        private Component describe(FilterDiff.Change c) {
            return switch (c.kind()) {
                case ADDED -> TOOLKIT.translate("filter.added", type(c.type()));
                case REMOVED -> TOOLKIT.translate("filter.removed", type(c.type()));
                case CLEARED -> TOOLKIT.translate("filter.cleared");
                case CHANGED -> TOOLKIT.translate("filter.set", setting(c));
                default -> TOOLKIT.translate("filter.changed");
            };
        }

        private Component type(String type) {
            return Component.translatable(BC + "." + type).withStyle(ChatFormatting.GOLD);
        }

        /** "Hostile Mobs Only", "Match All", "Include Tamable", "Filter Entity Type: minecraft:zombie", ... */
        private Component setting(FilterDiff.Change c) {
            String f = c.field(), v = c.value();
            if (f == null) return TOOLKIT.translate("filter.node_changed", type(c.type()));
            String key = switch (f) {
                case "include" -> BC + "." + c.type() + "." + v;
                case "and_group" -> BC + ".and_group.button." + v;
                case "tamable" -> BC + (c.type().equals("adults") ? ".non_ageable." : ".tamable.") + v;
                default -> null;
            };
            if (key != null) return Component.translatable(key).withStyle(ChatFormatting.GOLD);
            if (f.equals("name")) return type(c.type()).copy().append(": ")
                    .append(v == null || v.isEmpty() ? TOOLKIT.translate("filter.any") : Component.literal(v).withStyle(ChatFormatting.WHITE));
            return TOOLKIT.translate("filter.node_changed", type(c.type()));
        }
    }

    public static class Screen extends DaContainerScreen<GrinderMenu> {
        public Screen(GrinderMenu menu, Inventory inv, Component title) {
            super(menu, inv, new GrinderScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}

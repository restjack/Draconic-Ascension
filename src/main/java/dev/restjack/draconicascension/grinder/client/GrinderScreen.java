package dev.restjack.draconicascension.grinder.client;

import dev.restjack.draconicascension.gadget.client.GadgetView;
import dev.restjack.draconicascension.ui.Texts;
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
import dev.restjack.draconicascension.ui.SlotRole;
import dev.restjack.draconicascension.ui.XpPanel;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import com.brandon3055.brandonscore.BCConfig;
import dev.restjack.draconicascension.ui.RedstoneControl;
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
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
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
import net.minecraft.client.gui.Font;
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
    /** Box text colours that read on both themes' {@code Palette.SubItem} box (#154, STYLE-GUIDE palette rule). */
    private static int text() { return Palette.SubItem.text(); }
    private static int dim() { return GadgetView.dim(); }
    private static int aqua() { return BCConfig.darkMode ? 0xFF7FE8DE : 0xFF0000AA; }
    private static int gold() { return BCConfig.darkMode ? 0xFFFFAA00 : 0xFF8A5A00; }

    private MobGrinderTile tile;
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
        GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
        GuiTexture bg = new GuiTexture(root.getContentElement(), BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
        Constraints.bind(bg, root.getContentElement());
        return root;
    }

    private void show(Component c) {
        show(() -> c);
    }

    /** Redstone control (#98): Brandon's Core's RSMode index is the shared code (0 always on ... 3 always off). */
    private RedstoneControl.Mode rsMode() {
        return RedstoneControl.STANDARD.mode(tile.getRSMode().index);
    }

    /** Sets the mode the way Brandon's Core's own switch did (synced to the server), and says it. */
    private void cycleRs(int step) {
        int next = RedstoneControl.STANDARD.step(tile.getRSMode().index, step);
        tile.setRSMode(IRSSwitchable.RSMode.values()[next]);
        show(RedstoneButton.said(RedstoneControl.STANDARD.mode(next)));
    }

    private void show(Supplier<Component> c) {
        flash = c;
        flashUntil = System.currentTimeMillis() + StatusBox.FLASH_MS; // #161: the shared timer
    }

    private static Component on(boolean v) {
        return StatusBox.word(TOOLKIT.translate(v ? "on" : "off"), StatusState.on(v));
    }

    private int[] rad() {
        return pendingRad != null && System.currentTimeMillis() < pendingUntil ? pendingRad.clone() : tile.radius();
    }

    private int[] off() {
        return pendingOff != null && System.currentTimeMillis() < pendingUntil ? pendingOff.clone() : tile.offset();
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

        // #86 / #100: title only in the header; Sides, Redstone, Settings and Info in the side column
        SidePanel settings = SidePanel.create("settings"), info = SidePanel.create("info");
        SidePanel.pair(settings, info);
        SidesPopup sidesWin = SidesPopup.create();
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16);
        side.toggle(() -> FieldCrystalClient.TEX.get(SidesPopup.ICON), sidesWin::isOpen, () -> sidesWin.tip(sides(), sideCodes()), sidesWin::toggle);
        side.button(() -> FieldCrystalClient.TEX.get(rsMode().sprite()), () -> RedstoneButton.tooltip(rsMode(), TOOLKIT.translate("redstone.info")),
                () -> cycleRs(1), () -> cycleRs(-1));
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        // Player inventory bottom right, the status line above it.
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(e -> e.setSlotTexture(slot -> BCGuiTextures.getThemed("slot")));
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_RIGHT, -5, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        new StatusLine(root).constrain(LEFT, relative(root.get(LEFT), LW + 10)).constrain(RIGHT, relative(root.get(RIGHT), -5))
                .constrain(BOTTOM, relative(playInv.container().get(TOP), -12)).constrain(HEIGHT, literal(12));

        // Energy bar down the left, the Battery slot under it (#126: the shared slot role, #112 / #124).
        GuiSlots charge = GuiSlots.singleSlot(root, screenAccess, menu.charge, 0)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot"))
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
        GuiSlots weapon = GuiSlots.singleSlot(root, screenAccess, menu.weapon, 0)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot"))
                .setEmptyIcon(BCGuiTextures.get("slots/sword"))
                .setTooltip(() -> List.of(TOOLKIT.translate("weapon"), TOOLKIT.translate("weapon.info", GrinderLogic.roman(tile.looting())).withStyle(ChatFormatting.GRAY)))
                .constrain(LEFT, relative(root.get(LEFT), 26))
                .constrain(TOP, relative(root.get(TOP), 113));
        // Zone (#126): opens the zone page (the shared box rows) in place of the filter; again: back to the filter.
        GuiButton zone = TOOLKIT.createFlat3DButton(root, () -> TOOLKIT.translate(zonePage ? "zone.filter" : "zone.button"))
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
        GuiButton chan = TOOLKIT.createFlat3DButton(root, null).setTooltip(this::channelTip)
                .onPress(this::pickChannel, GuiButton.LEFT_CLICK)
                .onPress(() -> setChannel("", ""), GuiButton.RIGHT_CLICK)
                .constrain(LEFT, relative(pickXp.get(RIGHT), 3)).constrain(TOP, match(zone.get(TOP)))
                .constrain(WIDTH, literal(16)).constrain(HEIGHT, literal(16));
        Constraints.bind(new GuiTexture(chan, () -> UiIcons.Client.material(tile.channelShown.get().isEmpty() ? UiIcons.NO_CHANNEL : UiIcons.CHANNEL)), chan);

        // XP tank (the shared XP panel, #125), then the stats.
        XpPanel.build(TOOLKIT, root, 5, 136, LW, new XpPanel.Host() {
            @Override public long xp() { return tile.xp(); }
            @Override public long tank() { return tile.tankSize(); }
            @Override public void say(Component message) { show(message); }
            @Override public void send(int op, int levels) { tile.sendPacketToServer(out -> out.writeByte(op).writeInt(levels), MobGrinderTile.PKT_XP); }
            @Override public Component comparator() { return XpPanel.comparatorTank(); }
        });
        new StatsBox(root).constrain(LEFT, relative(root.get(LEFT), 5)).constrain(WIDTH, literal(LW))
                .constrain(TOP, relative(root.get(TOP), 171)).constrain(BOTTOM, relative(root.get(BOTTOM), -7));

        // Entity filter (made last so the large view covers everything; its button sits on top of it).
        buildZonePage(root);
        GuiRectangle filterBG = new GuiRectangle(root)
                .setOpaque(true)
                .shadedRect(Palette.Slot::accentDark, Palette.Slot::accentLight, Palette.Slot::fill)
                .constrain(TOP, relative(root.get(TOP), () -> largeView ? 4D : 16D))
                .constrain(LEFT, relative(root.get(LEFT), () -> largeView ? 4D : 26D))
                .constrain(RIGHT, relative(root.get(RIGHT), () -> largeView ? -4D : -5D))
                .constrain(BOTTOM, relative(root.get(TOP), () -> largeView ? H - 19D : 110D));
        filterBG.setEnabled(() -> !zonePage);
        GuiEntityFilter filterUI = new GuiEntityFilter(filterBG, tile.entityFilter)
                .setNodeBgBuilder(e -> new GuiRectangle(e).shadedRect(() -> Palette.Ctrl.accentLight(false), () -> Palette.Ctrl.accentDark(false), () -> Palette.Ctrl.fill(false)))
                .setTitleTextColour(Palette.Slot::text)
                .setScrollBarCustomizer(slider -> Constraints.bind(new GuiRectangle(slider).fill(Palette.SubItem::accentDark), slider.getSlider()))
                .initFilter();
        Constraints.bind(filterUI, filterBG, 2);
        GuiButton resize = TOOLKIT.createResizeButton(root)
                .setTooltip(() -> List.of(TOOLKIT.translate(largeView ? "filter.small" : "filter.large"), TOOLKIT.translate("filter.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    largeView = !largeView;
                    show(TOOLKIT.translate(largeView ? "filter.large.done" : "filter.small.done"));
                });
        resize.setEnabled(() -> !zonePage);
        resize.constrain(WIDTH, literal(12)).constrain(HEIGHT, literal(12))
                .constrain(RIGHT, relative(filterBG.get(RIGHT), -2)).constrain(BOTTOM, relative(filterBG.get(BOTTOM), -2));
        // Brandon's Core's filter has no click hook: this sees clicks over it (and passes them on) and names each change.
        Constraints.bind(new FilterWatch(filterBG, resize), filterBG);
        // In the large view the filter covers the normal status line, so a second one shows under it.
        new StatusLine(root).setEnabled(() -> largeView)
                .constrain(LEFT, relative(root.get(LEFT), 4)).constrain(RIGHT, relative(root.get(RIGHT), -4))
                .constrain(BOTTOM, relative(root.get(BOTTOM), -4)).constrain(HEIGHT, literal(12));

        // last: the windows lie over everything. Drop sides (#126 on the shared sides picker, #87).
        sidesWin.attach(TOOLKIT, root, sides(), this::show);
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 150, SidePanel.TITLE + 12 + 2 * SidePanel.ROW + 4, this::show);
        SidePanel.heading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.themeRow(TOOLKIT, sb, 0, 12, this::show);
        SidePanel.toggleRow(TOOLKIT, sb, 0, 30, UiIcons.Client.getter(UiIcons.AREA), tile.showArea::get, () -> {
            tile.requestSetting(MobGrinderTile.SET_SHOW_AREA, 0);
            show(() -> TOOLKIT.translate("show_area").append(": ").append(on(tile.showArea.get())));
        }, TOOLKIT.translate("show_area"), () -> List.of(TOOLKIT.translate("show_area").append(": ").append(on(tile.showArea.get())),
                TOOLKIT.translate("show_area.info").withStyle(ChatFormatting.GRAY)));
        GuiElement<?> ib = info.attach(TOOLKIT, root, 200, SidePanel.TITLE + 60, this::show);
        SidePanel.text(ib, 0, 0, 192, 56, this::infoLines, Palette.BG::text);
    }

    /** Info window (#86): zone, looting, speed, cost per health, tank. */
    private List<Component> infoLines() {
        int w = GrinderLogic.zoneWidth(tile.maxSize());
        return List.of(
                line("info.zone", Component.literal(w + "x" + w + "x" + w)),
                line("info.looting", Component.literal(GrinderLogic.roman(tile.looting()))),
                line("info.speed", TOOLKIT.translate("info.speed.value", NumberFormat.seconds(tile.tuning().interval()[tile.tier()]), tile.tuning().perStrike()[tile.tier()])),
                line("info.cost", Component.literal(NumberFormat.fullOp(tile.opPerHealth()))),
                line("info.tank", Component.literal(NumberFormat.full(tile.tankSize()))));
    }

    /** "Label: value", gold and grey. */
    private static Component line(String label, Component value) {
        return TOOLKIT.translate(label).withStyle(ChatFormatting.GOLD).append(": ").append(value.copy().withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ zone page (#126)

    /** The zone page over the filter's place: a heading, the shared box rows and Reset. */
    private void buildZonePage(GuiElement<?> root) {
        GuiRectangle page = new GuiRectangle(root).setOpaque(true)
                .shadedRect(Palette.Slot::accentDark, Palette.Slot::accentLight, Palette.Slot::fill);
        page.setEnabled(() -> zonePage);
        page.constrain(TOP, relative(root.get(TOP), 16)).constrain(LEFT, relative(root.get(LEFT), 26))
                .constrain(RIGHT, relative(root.get(RIGHT), -5)).constrain(BOTTOM, relative(root.get(TOP), 110));
        new com.brandon3055.brandonscore.client.gui.modular.elements.GuiText(page, () -> TOOLKIT.translate("zone", zoneText()))
                .setTextColour(Palette.Slot::text).setShadow(false).setAlignment(com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align.LEFT)
                .setTooltip(() -> List.of(TOOLKIT.translate("zone", zoneText()), TOOLKIT.translate("zone.front").withStyle(ChatFormatting.GOLD),
                        TOOLKIT.translate("zone.info").withStyle(ChatFormatting.GRAY)))
                .constrain(LEFT, relative(page.get(LEFT), 5)).constrain(TOP, relative(page.get(TOP), 5))
                .constrain(WIDTH, literal(W - 41)).constrain(HEIGHT, literal(9));
        new com.brandon3055.brandonscore.client.gui.modular.elements.GuiText(page, () -> TOOLKIT.translate("zone.front"))
                .setTextColour(() -> dim()).setShadow(false).setAlignment(com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align.LEFT)
                .setTooltip(() -> List.of(TOOLKIT.translate("zone.front"), TOOLKIT.translate("zone.info").withStyle(ChatFormatting.GRAY)))
                .constrain(LEFT, relative(page.get(LEFT), 5)).constrain(TOP, relative(page.get(TOP), 15))
                .constrain(WIDTH, literal(W - 41)).constrain(HEIGHT, literal(9));
        BoxArea area = BoxArea.build(TOOLKIT, page, 5, 30, new ZoneHost(), () -> TOOLKIT.translate("zone.note"));
        GuiButton reset = TOOLKIT.createFlat3DButton(page, () -> TOOLKIT.translate("zone.reset"))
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
            pendingUntil = System.currentTimeMillis() + PENDING_MS;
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
        GuiButton b = TOOLKIT.createFlat3DButton(parent, null)
                .setTooltip(() -> List.of(TOOLKIT.translate(key).append(": ").append(on(state.get())), TOOLKIT.translate(key + ".info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    invert.run();
                    show(() -> TOOLKIT.translate(key).append(": ").append(on(state.get())));
                })
                .setToggleMode(state);
        Constraints.size(b, 16, 16);
        UiIcons.Client.toggleLook(b, state, () -> Constraints.bind(new GuiItemStack(b, new ItemStack(icon)).enableStackToolTip(false), b, 1));
        return b;
    }

    // ------------------------------------------------------------------ panels

    private abstract static class Panel extends GuiElement<Panel> implements BackgroundRender {
        Panel(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        static String fit(Font font, String s, int w) {
            return Texts.trim(font, s, w);
        }
    }

    /** What it is doing, zone, Looting, speed, cost, kills. */
    private class StatsBox extends Panel {
        StatsBox(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> List.of(TOOLKIT.translate("stats"), TOOLKIT.translate("stats.info").withStyle(ChatFormatting.GRAY)));
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize();
            r.borderRect(x, y, w, ySize(), 1, Palette.SubItem.fill(), Palette.SubItem.accentDark());
            Font font = r.font();
            int tw = (int) w - 6;
            int st = tile.status.get();
            // #101: shared state colours (green working / amber waiting / red stopped), for the current theme
            // #102: the state's icon in front, so the line does not rest on the colour alone
            StatusState state = GrinderLogic.statusState(st);
            r.drawString(fit(font, StatusBox.prefixed(TOOLKIT.translate("state." + GrinderLogic.stateKey(st)).getString(), state), tw), x + 3, y + 3,
                    StatusBox.argb(state), false);
            r.drawString(fit(font, TOOLKIT.translate("stat.zone", zoneText()).getString(), tw), x + 3, y + 12, text(), false);
            int weaponLoot = tile.weaponLooting();
            int loot = GrinderLogic.looting(tile.looting(), weaponLoot);
            r.drawString(fit(font, TOOLKIT.translate(weaponLoot > tile.looting() ? "stat.looting.weapon" : "stat.looting", GrinderLogic.roman(loot)).getString(), tw),
                    x + 3, y + 21, aqua(), false);
            r.drawString(fit(font, TOOLKIT.translate("stat.speed", GrinderLogic.rate(tile.killsPerSecond()), NumberFormat.full(tile.opPerHealth())).getString(), tw),
                    x + 3, y + 30, gold(), false);
            r.drawString(fit(font, TOOLKIT.translate("stat.kills", NumberFormat.full(tile.kills.get())).getString(), tw), x + 3, y + 39, dim(), false);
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

    /** A click's message for 2.5 s, else a hint. */
    private class StatusLine extends Panel {
        StatusLine(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize(), h = ySize();
            r.borderRect(x, y, w, h, 1, Palette.SubItem.fill(), Palette.SubItem.accentDark());
            boolean live = flash != null && System.currentTimeMillis() < flashUntil;
            Component c = live ? flash.get() : TOOLKIT.translate("hint");
            r.drawString(fit(r.font(), c.getString(), (int) w - 6), x + 3, y + 2, live ? text() : dim(), false);
        }
    }

    public static class Screen extends DaContainerScreen<GrinderMenu> {
        public Screen(GrinderMenu menu, Inventory inv, Component title) {
            super(menu, inv, new GrinderScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}

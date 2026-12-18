package dev.restjack.draconicascension.solar.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.ControlPanel;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.draconicevolution.client.gui.DEToggles;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.compat.JadeLines;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatSlots;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.SidesPopup;
import dev.restjack.draconicascension.ui.SlotRole;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.SidesIso;
import dev.restjack.draconicascension.ui.SidesPicker;
import dev.restjack.draconicascension.solar.SolarCrystalTile;
import dev.restjack.draconicascension.solar.SolarLogic;
import dev.restjack.draconicascension.solar.SolarMenu;
import dev.restjack.draconicascension.ui.StatusState;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Solar Crystal screen (owner's mockup 2026-11-29), Fusion Conductor / Rift Charger style, 316 x 236: energy bar down the
 * left with the Upgrade slot under it ({@link SlotRole}, #112); the tab row (Power, Links, Sides pages only, #112); the
 * page; the player inventory with the status box beside it (state and output only, #101 / #112). Flat look (#211, STYLE-GUIDE
 * 1b): text tabs, flat side column, windows, boxes and buttons, a soft status box.
 * <p>
 * Side column (#86): Sides (opens the Sides page), Redstone, Locate, Settings (theme, Beams), Info (numbers and the help
 * text: bind, order). The comparator level is in the energy bar tooltip and in Jade only.
 * <ul>
 * <li>Power: sky dial (sun arc, crystal tilt, dawn-noon-dusk bar, "Sunset in 6:02" of the 10:00 day) and the factor table
 * (noon output, sunlight, weather, sky, night output, dimension, total, still to come today).</li>
 * <li>Links: one row per corner gem (bound relay, distance, share, unbind); sealed corners name the tier that opens them.</li>
 * <li>Sides: the shared sides picker (#87), Out or Off per side, and the order power goes out in.</li>
 * </ul>
 * Everything comes from the tile's synced fields and the client world clock; buttons send small tile packets.
 */
public class SolarScreen extends ContainerGuiProvider<SolarMenu> {
    /** #487: the Control panel; the status box asks it first, so the status, the panel and the tab agree. */
    private ControlPanel control;
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.solar_crystal");
    static final int W = 298, H = 236, CX = 24, CY = 37, CW = W - CX - 5, CH = 101;
    /** Accents (dark-theme values; text on the boxes goes through {@code ListColours.on}); box colours: {@code ListColours} (#177). */
    static final int GOLD = 0xFFFFAA00, AQUA = 0xFF7FE8DE,
            GOOD = 0xFF55E055, BAD = 0xFFE05555, PURPLE = 0xFFC48CFF, SKY_DAY = 0xFF1D3557, SKY_LOW = 0xFF2A2A4A, SKY_NIGHT = 0xFF0E1222;
    private static final String[] CORNERS = {"nw", "ne", "se", "sw"};
    /** The sides picker's width on the Sides page (#564: the shared square, list 96). */
    private static final int SIDES_W = dev.restjack.draconicascension.ui.SidesLayout.fullWidth(dev.restjack.draconicascension.ui.SidesLayout.INLINE);
    /** Links page (#211): the rows start under the header, 18 px each (style guide 1b), the flat unbind button in each. */
    private static final int LINK_TOP = 14, LINK_ROW = 18;

    /** Page a new screen opens on (the dev screen export sets it per shot). */
    static int startPage;

    private SolarCrystalTile tile;
    private int page = startPage;
    private final Flash flash = new Flash();
    /** Rest-of-phase estimate, refreshed once a second (it walks the rest of the day in 20-tick steps). */
    private long restCache, restAt = Long.MIN_VALUE;

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return FlatWindow.root(gui); // #241: the flat window (style guide 1b)
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<SolarMenu> screenAccess) {
        gui.initStandardGui(W, H);
        SolarMenu menu = screenAccess.getMenu();
        tile = menu.tile;
        GuiElement<?> root = gui.getRoot();
        GuiText heading = TOOLKIT.createHeading(root, gui.getGuiTitle(), true); // title only (#100): the output moved to the status box

        // #86 / #100: title only in the header; Sides, Redstone, Locate, Settings and Info in the side column
        SidePanel settings = SidePanel.create("settings"), info = SidePanel.create("info");
        SidePanel.pair(settings, info);
        settings.flat(true);
        info.flat(true);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        side.toggle(() -> FieldCrystalClient.TEX.get(SidesPopup.ICON), () -> page == 2,
                () -> List.of(TOOLKIT.translate("page.sides"), TOOLKIT.translate("page.sides.info").withStyle(ChatFormatting.GRAY)),
                () -> page = page == 2 ? 0 : 2);
        // #482: the shared Control tab (left click: the Control panel; right click: next mode)
        control = side.control(ControlPanel.create(RedstoneControl.STANDARD, tile.redstone::get, this::cycleRs,
                () -> ControlPanel.signalAt(tile.getBlockPos())));
        BlockPos self = tile.getBlockPos();
        side.toggle(() -> FieldCrystalClient.TEX.get(LocateButton.ICON), () -> LocateButton.isOn(self),
                () -> LocateButton.tooltip(LocateButton.isOn(self), TOOLKIT.translate(dev.restjack.draconicascension.ui.Plural.key("locate.links", tile.getLinks().size()), tile.getLinks().size()).withStyle(ChatFormatting.LIGHT_PURPLE)),
                this::locate);
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        // Tab row: pages only (#112), flat text tabs (#211); Sides: the side column (#86)
        int tx = CX;
        for (String[] t : new String[][]{{"0", "power"}, {"1", "links"}}) {
            int w = tabWidth("page." + t[1]);
            place(pageTab(root, Integer.parseInt(t[0]), t[1]), root, tx, CY - 18, w, 15);
            tx += w + 2;
        }

        // Pages
        place(new PowerPage(root), root, CX, CY, CW, CH).setEnabled(() -> page == 0);
        place(new LinksPage(root), root, CX, CY, CW, CH).setEnabled(() -> page == 1);
        for (int i = 0; i < 4; i++) {
            int idx = i;
            // #211: a flat button with the HD cross in each bound row (was an 8 px red square)
            GuiButton x = FlatButton.icon(root, () -> FlatButton.hdSprite("close"))
                    .setTooltipSingle(TOOLKIT.translate("links.unbind"))
                    .onPress(() -> {
                        tile.sendPacketToServer(out -> out.writeInt(idx), 10); // DE's "break link by index"
                        flash.show(TOOLKIT.translate("links.unbound", corner(idx)));
                    })
                    .setEnabled(() -> page == 1 && idx < tile.getLinks().size());
            place(x, root, CX + CW - 15, CY + LINK_TOP + idx * LINK_ROW + 3, 12, 12);
        }
        // Sides page: the shared sides picker (#87) on the left, the order power goes in on the right
        sides().element(root, CX, CY, SIDES_W, SidesPicker.Layout.FULL).setEnabled(() -> page == 2);
        place(new SidesPage(root), root, CX + SIDES_W + 4, CY, CW - SIDES_W - 4, CH).setEnabled(() -> page == 2);

        // Player inventory, status box beside it.
        // #569: the light flat slots like every other screen (were Brandon's Core's dark bevelled slots)
        FlatSlots flatSlots = FlatSlots.under(root);
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(flatSlots::add);
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_LEFT, CX, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        new StatusBox(root).constrain(LEFT, relative(playInv.container().get(RIGHT), 4)).constrain(RIGHT, relative(root.get(RIGHT), -5))
                .constrain(TOP, match(playInv.container().get(TOP))).constrain(BOTTOM, match(playInv.container().get(BOTTOM)));

        // Energy bar down the left side, the Upgrade slot under it (Fusion Conductor layout). The slot's label is the shared
        // role (#112, #124): Upgrade here, as the capacitor multiplies the buffer and is not used up.
        GuiSlots cap = flatSlots.add(GuiSlots.singleSlot(root, screenAccess, menu.capacitor, 0))
                .setEmptyIcon(FieldCrystalClient.TEX.get(SlotRole.UPGRADE.icon()))
                .setTooltip(this::slotTip)
                .constrain(LEFT, relative(root.get(LEFT), 5))
                .constrain(BOTTOM, relative(root.get(TOP), CY + CH));
        var energyBar = TOOLKIT.createEnergyBar(root, tile.storage());
        energyBar.container()
                .constrain(TOP, relative(root.get(TOP), CY))
                .constrain(LEFT, relative(root.get(LEFT), 5))
                .constrain(BOTTOM, relative(cap.get(TOP), -2))
                .constrain(WIDTH, literal(14));
        energyBar.container().setTooltip(this::barTip);
        energyBar.bar().setTooltip(this::barTip);

        // last: the Settings and Info windows lie over everything (flat, #211)
        control.attach(flash::show); // #482: over the page, under the other windows
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 150, SidePanel.TITLE + 13 + 2 * SidePanel.ROW + 4, flash::show);
        SidePanel.flatHeading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, flash::show);
        SidePanel.flatToggleRow(sb, 0, 13 + SidePanel.ROW, tile.beams::get, () -> {
            tile.sendPacketToServer(out -> {}, SolarCrystalTile.PKT_BEAMS);
            flash.show(DEToggles.onOff(key("beams"), !tile.beams.get()));
        }, TOOLKIT.translate("beams"), () -> List.of(TOOLKIT.translate("beams"), DEToggles.onOff(key("beams"), tile.beams.get()),
                TOOLKIT.translate("beams.info").withStyle(ChatFormatting.GRAY)));
        // #272: the numbers in a stats card under the help text; #204: sized to its parts
        info.stats(this::infoStats).guide("solar_crystal").info(TOOLKIT, root, 240, 0, this::infoLines, () -> Palette.BG.text(), flash::show);
    }

    /** Info window's text (#86): the help (bind, the order power goes out in). #272: the numbers moved to {@link #infoStats}. */
    private List<Component> infoLines() {
        List<Component> out = new java.util.ArrayList<>();
        out.add(TOOLKIT.translate("links.help1").withStyle(ChatFormatting.GRAY));
        out.add(TOOLKIT.translate("links.help2").withStyle(ChatFormatting.GRAY));
        out.add(TOOLKIT.translate("sides.order").withStyle(st -> st.withColor(ListColours.on(GOLD) & 0xFFFFFF)));
        for (String k : new String[]{"sides.order1", "sides.order2", "sides.order3"}) out.add(TOOLKIT.translate(k).withStyle(ChatFormatting.GRAY));
        return out;
    }

    /** #272: the Info window's numbers, a stats card: owner, noon output, links. */
    private List<StatRows.Row> infoStats() {
        return List.of(
                StatRows.row(TOOLKIT.translate("info.owner"), Component.literal(tile.ownerName.get().isEmpty() ? "-" : tile.ownerName.get())),
                StatRows.row(TOOLKIT.translate("info.peak"), Component.literal(NumberFormat.opt(peak()))),
                StatRows.row(TOOLKIT.translate("info.links"), Component.literal(tile.getLinks().size() + " / " + tile.maxLinks())));
    }

    /** "Upgrade: bigger buffer", the multiplier now, the capacitor table, what Upgrade means (#112, STYLE-GUIDE "Slots"). */
    private List<Component> slotTip() {
        int[] m = tile.tuning().capMult();
        return List.of(Component.translatable(SlotRole.UPGRADE.lineKey(), TOOLKIT.translate("capacitor")),
                TOOLKIT.translate("capacitor.mult", m[tile.capTier()]).withStyle(ChatFormatting.DARK_PURPLE),
                TOOLKIT.translate("capacitor.info", m[1], m[2], m[3]).withStyle(ChatFormatting.GRAY),
                Component.translatable(SlotRole.UPGRADE.infoKey()).withStyle(ChatFormatting.GRAY));
    }

    /** Buffer: stored, how many nights it lasts, the comparator level (#112: the comparator only here and in Jade). */
    private List<Component> barTip() {
        long stored = tile.stored(), cap = tile.capacity();
        return List.of(TOOLKIT.translate("bar"),
                JadeLines.stored(stored, cap).withStyle(ChatFormatting.GRAY),
                TOOLKIT.translate("reserve", SolarLogic.nightsText(SolarLogic.nightsLasting(cap, tile.output.get(), peak()))).withStyle(ChatFormatting.GRAY),
                TOOLKIT.translate("comparator", tile.comparator()).withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ helpers

    private static String key(String k) {
        return "screen.draconicascension.solar_crystal." + k;
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    private long peak() {
        return tile.tuning().peak()[tile.getTier()];
    }

    private boolean on(int face) {
        return (tile.faces.get() & (1 << face)) != 0;
    }

    private SidesPicker sidesPicker;

    /** Output faces by world side: Out (sends power into the block there) or Off; saved as one bit each. */
    private SidesPicker sides() {
        if (sidesPicker != null) return sidesPicker;
        sidesPicker = SidesPicker.world(SideControl.OUT_ONLY, new SidesPicker.Host() {
            @Override
            public int code(int side) {
                return on(side) ? 1 : 0;
            }

            @Override
            public boolean change(int side, int code, boolean back) {
                if ((code == 1) != on(side)) tile.sendPacketToServer(out -> out.writeByte(side), SolarCrystalTile.PKT_FACE);
                return true;
            }

            @Override
            public void say(Component message) {
                flash.show(message);
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return TOOLKIT.translate("side." + SideControl.OUT_ONLY.code(mode));
            }

            @Override
            public Component detail(int side) {
                Level l = tile.getLevel();
                if (l == null) return null;
                var state = l.getBlockState(tile.getBlockPos().relative(net.minecraft.core.Direction.from3DDataValue(side)));
                return state.isAir() ? null : state.getBlock().getName();
            }

            @Override
            public List<Component> notes() {
                return List.of(TOOLKIT.translate("page.sides.info"));
            }
        }).iso(SidesIso.MEDIUM).look(SidesPicker.Look.theme(0xFFB8902F))
                .at(tile::getBlockPos, dev.restjack.draconicascension.ui.SidesNet.Flow.ENERGY); // 3D view (#182)
        return sidesPicker;
    }

    private Component corner(int i) {
        return TOOLKIT.translate("corner." + CORNERS[i]);
    }

    private long clock() {
        Level l = tile.getLevel();
        return l == null ? 6000 : l.getOverworldClockTime();
    }

    /**
     * A page tab (#211: a flat text tab, the open one filled with the blue line under it). A tab click puts no page name
     * in the status box (#112: state only); the open tab shows the page.
     */
    private GuiButton pageTab(GuiElement<?> root, int p, String name) {
        String k = key("page." + name);
        return FlatButton.tab(root, () -> Component.translatable(k), () -> FlatButton.ON).onPress(() -> page = p).setToggleMode(() -> page == p)
                .setTooltip(() -> List.of(Component.translatable(k), Component.translatable(k + ".info").withStyle(ChatFormatting.GRAY)));
    }

    /** A tab's width: its word in the wider font (the pixel one) and 5 px a side. */
    private static int tabWidth(String k) {
        return dev.restjack.draconicascension.ui.UiFont.current().width(TOOLKIT.translate(k)) + 10;
    }

    private RedstoneControl.Mode rsMode() {
        return RedstoneControl.STANDARD.mode(tile.redstone.get());
    }

    private void cycleRs(int step) {
        int next = RedstoneControl.STANDARD.step(tile.redstone.get(), step);
        tile.sendPacketToServer(out -> out.writeByte(next), SolarCrystalTile.PKT_REDSTONE);
        flash.show(RedstoneButton.said(RedstoneControl.STANDARD.mode(next)));
    }

    /** Shared Locate (#91): the crystal (30 s, waypoint in chat) and, with the same look, every bound relay. */
    private void locate() {
        BlockPos self = tile.getBlockPos();
        flash.show(LocateButton.click(self, self, tile.getBlockState().getBlock().getName()));
        boolean nowOn = LocateButton.isOn(self);
        for (BlockPos p : tile.getLinks()) LocateButton.also(self, p, nowOn);
    }

    private static String fit(Font font, String text, int width) {
        return Texts.trim(font, text, width);
    }

    private static String weatherWord(int w) {
        return w == SolarLogic.THUNDER ? "thunder" : w == SolarLogic.RAIN ? "rain" : "clear";
    }

    private long rest() {
        long now = clock();
        if (Math.abs(now - restAt) >= 20) {
            restAt = now;
            restCache = SolarLogic.rest(tile.tuning(), tile.getTier(), now, tile.dim.get(), tile.sky.get(), tile.weather.get());
        }
        return restCache;
    }

    /** 2 s message in the status box after a click. */
    private static final class Flash {
        private Component text;
        private long until;

        void show(Component c) {
            text = c;
            until = ScreenClock.millis() + dev.restjack.draconicascension.ui.StatusBox.FLASH_MS; // #160: the shared timer
        }

        Component get() {
            return ScreenClock.millis() < until ? text : null;
        }
    }

    // ------------------------------------------------------------------ pages

    private abstract static class Panel extends GuiElement<Panel> implements BackgroundRender {
        Panel(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        void box(GuiRender r, double x, double y, double w, double h) {
            FlatButton.rounded(r, x, y, w, h, ListColours.bg(), ListColours.edge()); // #211: the flat list box
        }
    }

    /** Sky dial (left) and factor table (right). */
    private class PowerPage extends Panel {
        PowerPage(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), dw = 122, h = ySize(); // dial narrower since the side column (#86): the table keeps its room
            dial(r, x, y, dw, h);
            table(r, x + dw + 4, y, xSize() - dw - 4, h);
        }

        private void dial(GuiRender r, double x, double y, double w, double h) {
            long t = clock();
            boolean day = SolarLogic.isDay(t);
            double sun = SolarLogic.sun(t), ph = SolarLogic.phase(t);
            // the sky picture stays dark in both themes, so its text keeps the dark-theme colours (#177)
            FlatButton.rounded(r, x, y, w, h, day ? (sun > 0.2 ? SKY_DAY : SKY_LOW) : SKY_NIGHT, ListColours.DARK_EDGE);
            Font font = r.font();
            // #211 audit: the clock only; the weather is a row of the factor table
            r.drawString(SolarLogic.clock(t), x + 3, y + 3, ListColours.DARK_TEXT, false);
            String sp = day ? TOOLKIT.translate("dial.sun", Math.round(sun * 100)).getString() : TOOLKIT.translate("dial.night").getString();
            r.drawString(sp, x + w - 3 - font.width(sp), y + 3, AQUA, false);
            String left = TOOLKIT.translate(day ? "dial.sunset" : "dial.sunrise", NumberFormat.durationTicks(SolarLogic.ticksLeft(t))).getString();
            r.drawString(left, x + 3, y + 13, day ? GOLD : PURPLE, false);
            // #211 audit: no "/ 10 min" day length after the countdown any more ("Sunset in 5 min / 10 min" read like a fraction)

            // Arc: horizon at hy, the sun (or moon) rides a half ellipse; the part already travelled is coloured.
            double cx = x + w / 2, hy = y + h - 26, rx = w / 2 - 10, ry = hy - (y + 26);
            r.rect(x + 4, hy, w - 8, 1, 0xFF3A4A63);
            for (int i = 0; i <= 40; i++) {
                double a = Math.PI * i / 40, px = cx - rx * Math.cos(a), py = hy - ry * Math.sin(a);
                r.rect(px - 0.5, py - 0.5, 1, 1, i / 40D <= ph ? (day ? GOLD : PURPLE) : 0xFF5D6F8C);
            }
            double a = Math.PI * ph, sx = cx - rx * Math.cos(a), sy = hy - ry * Math.sin(a);
            int orb = day ? 0xFFFFD28A : 0xFFD3D1C7;
            r.rect(sx - 5, sy - 5, 10, 10, (orb & 0x00FFFFFF) | 0x40000000);
            r.rect(sx - 3, sy - 3, 6, 6, orb);

            // The crystal under the arc, leaning toward the sun while it works from it.
            double tilt = Math.toRadians(SolarRenderer.targetAim(t, tile.status.get())), ccx = cx, ccy = hy - 8;
            float[] c = SolarModel.TIER[Math.max(0, Math.min(3, tile.getTier()))];
            int col = 0xFF000000 | Math.round(255 * c[0]) << 16 | Math.round(255 * c[1]) << 8 | Math.round(255 * c[2]);
            for (int i = -7; i <= 7; i++) {
                double k = 1 - Math.abs(i) / 8D;
                double px = ccx + Math.sin(tilt) * i, py = ccy - Math.cos(tilt) * i;
                r.rect(px - 2 * k, py - 0.75, 4 * k, 1.5, col);
            }
            if (day && tile.status.get() == SolarLogic.RUN && tile.beams.get())
                for (int i = 1; i < 12; i++) {
                    double f = i / 12D;
                    if (i % 2 == 0) r.rect(sx + (ccx - sx) * f - 0.5, sy + (ccy - 7 - sy) * f - 0.5, 1, 1, 0xFFFFD28A);
                }

            // Day bar: dawn - noon - dusk (dusk - midnight - dawn at night).
            double by = hy + 6, bw = w - 8;
            r.borderRect(x + 4, by, bw, 6, 1, 0xFF0D1526, 0xFF3A4A63);
            r.rect(x + 5, by + 1, (bw - 2) * ph, 4, day ? GOLD : PURPLE);
            r.rect(x + 4 + bw / 2, by - 1, 1, 8, 0xFF5D6F8C);
            r.rect(x + 4 + bw * ph - 0.5, by - 2, 1.5, 10, 0xFFFFFFFF);
            String[] labels = day ? new String[]{"dawn", "noon", "dusk"} : new String[]{"dusk", "midnight", "dawn"};
            String l0 = TOOLKIT.translate("dial." + labels[0]).getString(), l1 = TOOLKIT.translate("dial." + labels[1]).getString(),
                    l2 = TOOLKIT.translate("dial." + labels[2]).getString();
            r.drawString(l0, x + 4, by + 9, ListColours.DARK_DIM, false);
            r.drawString(l1, cx - font.width(l1) / 2D, by + 9, ListColours.DARK_DIM, false);
            r.drawString(l2, x + w - 4 - font.width(l2), by + 9, ListColours.DARK_DIM, false);
        }

        private void table(GuiRender r, double x, double y, double w, double h) {
            box(r, x, y, w, h);
            Font font = r.font();
            SolarLogic.Tuning u = tile.tuning();
            int tier = tile.getTier();
            long pk = peak(), t = clock();
            double sun = tile.creative() ? 1 : SolarLogic.sun(t), floor = u.nightFloor()[tier]; // #181: Creative sees noon
            boolean sky = tile.sky.get();
            int wx = tile.weather.get(), d = tile.dim.get(), st = tile.status.get();
            double wm = wx == SolarLogic.THUNDER ? u.thunder() : wx == SolarLogic.RAIN ? u.rain() : 1;
            boolean dark = st == SolarLogic.DARK;
            // Three columns, both number columns right-aligned: rate ends RATE_GAP px left of the value column.
            final double RATE_GAP = 36;
            double rx = x + w - 3, rateRight = rx - RATE_GAP;
            int row = 0;
            String[][] rows = {
                    {TOOLKIT.translate("f.factor").getString(), TOOLKIT.translate("f.rate").getString(), NumberFormat.rateUnit()},
                    {TOOLKIT.translate("f.peak").getString(), "", NumberFormat.shortNum(pk)}, // #207: the tier is in the title, not here
                    {TOOLKIT.translate("f.sun").getString(), dark ? "" : d == SolarLogic.DIM_FIXED ? "100%" : NumberFormat.percent(sun * 100), dark ? "-" : NumberFormat.shortNum(Math.round(pk * (d == SolarLogic.DIM_FIXED ? 1 : sun)))},
                    {TOOLKIT.translate("f.weather", TOOLKIT.translate("weather." + weatherWord(wx)).getString()).getString(), "x" + trim(wm), ""},
                    {TOOLKIT.translate("f.sky").getString(), TOOLKIT.translate(sky ? "f.open" : "f.blocked").getString(), ""},
                    {TOOLKIT.translate("f.floor").getString(), NumberFormat.percent(floor * 100), st == SolarLogic.NIGHT ? NumberFormat.shortNum(Math.round(pk * floor * wm)) : TOOLKIT.translate("f.idle").getString()},
                    {TOOLKIT.translate("f.dim").getString(), "", TOOLKIT.translate("dim." + d).getString()},
            };
            for (String[] rw : rows) {
                boolean header = row == 0;
                int colour = header ? ListColours.dim() : (row == 5 && st != SolarLogic.NIGHT) ? ListColours.dim() : ListColours.text();
                if (row == 4) colour = sky || tier == 3 ? ListColours.text() : ListColours.on(BAD);
                double ty = y + 3 + row * 9.5;
                double labelRoom = (rw[1].isEmpty() ? rx - font.width(rw[2]) : rateRight - font.width(rw[1])) - x - 6;
                r.drawString(fit(font, rw[0], (int) labelRoom), x + 3, ty, colour, false);
                r.drawString(rw[1], rateRight - font.width(rw[1]), ty, colour, false);
                r.drawString(rw[2], rx - font.width(rw[2]), ty, colour, false);
                row++;
            }
            double ty = y + 3 + row * 9.5 + 2;
            r.rect(x + 3, ty - 2, w - 6, 1, ListColours.text());
            // The Total row stays even though the status box also shows the output (#157): it is the result of the
            // factor rows above, and a breakdown without its result reads as unfinished.
            String total = NumberFormat.opt(tile.output.get());
            r.drawString(TOOLKIT.translate("f.total").getString(), x + 3, ty, ListColours.on(0xFFFFFFFF), false);
            r.drawString(total, rx - font.width(total), ty, ListColours.on(AQUA), false);
            String rest = "~" + NumberFormat.op(rest());
            String rl = TOOLKIT.translate(SolarLogic.isDay(t) ? "f.rest_day" : "f.rest_night").getString();
            r.drawString(rl, x + 3, ty + 10, ListColours.dim(), false);
            // #208: the amount never runs into its label; when both don't fit on one row it takes the next one
            double restY = font.width(rl) + 6 + font.width(rest) <= w - 6 ? ty + 10 : ty + 19;
            r.drawString(rest, rx - font.width(rest), restY, ListColours.on(GOLD), false);
        }

        private String trim(double v) {
            return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
        }
    }

    /** One row per corner gem: bound relay, distance, its share; unbound; sealed (opens at a higher tier). */
    private class LinksPage extends Panel {
        LinksPage(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize();
            Font font = r.font();
            box(r, x, y, w, LINK_TOP + 4 * LINK_ROW + 2);
            r.drawString(TOOLKIT.translate("links.corner").getString(), x + 3, y + 4, ListColours.dim(), false);
            r.drawString(TOOLKIT.translate("links.relay").getString(), x + 46, y + 4, ListColours.dim(), false);
            r.drawString(TOOLKIT.translate("links.dist").getString(), x + 170, y + 4, ListColours.dim(), false);
            String op = NumberFormat.rateUnit();
            r.drawString(op, x + w - 20 - font.width(op), y + 4, ListColours.dim(), false);
            List<BlockPos> links = tile.getLinks();
            int n = links.size(), max = tile.maxLinks();
            long each = n == 0 ? 0 : tile.toLinks.get() / n;
            for (int i = 0; i < 4; i++) {
                double ty = y + LINK_TOP + i * LINK_ROW + 5;
                if (i > 0) r.rect(x + 2, ty - 5, w - 4, 1, (ListColours.edge() & 0xFFFFFF) | 0x60000000); // a faint row divider
                if (i < n) {
                    BlockPos p = links.get(i);
                    Level l = tile.getLevel();
                    String name = l == null ? TOOLKIT.translate("links.relay").getString() : l.getBlockState(p).getBlock().getName().getString();
                    r.drawString("◆ " + corner(i).getString(), x + 3, ty, ListColours.on(PURPLE), false);
                    r.drawString(fit(font, name, 119), x + 46, ty, ListColours.on(GOOD), false);
                    r.drawString(Math.round(Math.sqrt(p.distSqr(tile.getBlockPos()))) + " m", x + 170, ty, ListColours.text(), false);
                    String s = NumberFormat.shortNum(each);
                    r.drawString(s, x + w - 20 - font.width(s), ty, ListColours.on(AQUA), false);
                } else if (i < max) {
                    r.drawString("◇ " + corner(i).getString(), x + 3, ty, ListColours.dim(), false);
                    r.drawString(TOOLKIT.translate("links.unbound_row").getString(), x + 46, ty, ListColours.on(GOLD), false);
                } else {
                    r.drawString("■ " + corner(i).getString(), x + 3, ty, ListColours.dim(), false);
                    r.drawString(TOOLKIT.translate("links.sealed", TOOLKIT.translate("tier." + SolarLogic.TIER_NAMES[i]).getString()).getString(), x + 46, ty, ListColours.dim(), false);
                }
            }
            // #112: the bind help moved to the info panel (Info, #86)
            r.drawString(TOOLKIT.translate("links.sent", NumberFormat.shortNum(tile.toLinks.get())).getString(), x + 1, y + LINK_TOP + 4 * LINK_ROW + 6, Palette.BG.text(), false);
        }
    }

    /** Beside the sides picker: the live rate to the sides (#112: the order panel moved to the info panel, Info #86). */
    private class SidesPage extends Panel {
        SidesPage(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize();
            Font font = r.font();
            int ly = 0;
            for (var line : font.split(TOOLKIT.translate("sides.sent", NumberFormat.shortNum(tile.toFaces.get())), (int) w - 2)) {
                if (ly >= 2) break;
                r.drawString(line, x + 1, y + 3 + ly * 10, Palette.BG.text(), false);
                ly++;
            }
        }
    }

    /**
     * Beside the inventory (#101, #112): the state in its colour, then the output now. Nothing the screen shows elsewhere
     * (no sunrise time, buffer, links or comparator); a click's message takes the top line for 2 s.
     */
    private class StatusBox extends Panel {
        StatusBox(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize(), h = ySize();
            Font font = r.font();
            int st = SolarLogic.clamp(tile.status.get(), 0, SolarLogic.STATUS_KEYS.length - 1);
            boolean stopped = control != null && control.stops(); // #487: the Control's state first, as the tab and the panel
            StatusState state = stopped ? control.idleState() : SolarLogic.statusState(st, tile.redstone.get());
            int sc = dev.restjack.draconicascension.ui.StatusBox.argb(state); // #101
            // #211: the soft status panel, tinted toward the state's colour; #280: text StatusBox.SOFT_TEXT_X in
            dev.restjack.draconicascension.ui.StatusBox.soft(r, x, y, w, h, sc & 0xFFFFFF);
            int text = Palette.SubItem.text(), tx = dev.restjack.draconicascension.ui.StatusBox.SOFT_TEXT_X, tw = dev.restjack.draconicascension.ui.StatusBox.softTextW(w);
            Component f = flash.get();
            int line = 0;
            if (f != null) {
                List<net.minecraft.util.FormattedCharSequence> lines = font.split(f, tw);
                for (; line < lines.size() && line < 3; line++) r.drawString(lines.get(line), x + tx, y + 4 + line * 10, text, false);
            } else {
                // #102: the state's icon starts the line, so it does not rest on the colour alone
                // #283: the state colour lifted until it reads on the tinted fill
                Component painted = dev.restjack.draconicascension.ui.StatusBox.softText((stopped ? control.idleLine() : dev.restjack.draconicascension.ui.StatusBox.paint(Component.translatable(SolarLogic.stateKey(st, tile.redstone.get())), state)), sc & 0xFFFFFF);
                for (var l : font.split(painted, tw)) {
                    if (line >= 3) break;
                    r.drawString(l, x + tx, y + 4 + line++ * 10, dev.restjack.draconicascension.ui.StatusBox.softColour(sc, sc & 0xFFFFFF), false);
                }
            }
            // #207: the output wraps rather than trims
            for (var l : font.split(TOOLKIT.translate("output", NumberFormat.shortNum(tile.output.get())), tw)) {
                if (y + 6 + line * 10 + 9 > y + h) break;
                r.drawString(l, x + tx, y + 6 + line++ * 10, text, false);
            }
        }
    }

    public static class Screen extends DaContainerScreen<SolarMenu> {
        public Screen(SolarMenu menu, Inventory inv, Component title) {
            super(menu, inv, new SolarScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}

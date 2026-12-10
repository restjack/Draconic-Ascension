package dev.restjack.draconicascension.generator.client;

import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiIcons;
import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.SidesPicker;
import dev.restjack.draconicascension.ui.SidesPopup;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiFluidTank;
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
import dev.restjack.draconicascension.generator.CompactGeneratorTile;
import dev.restjack.draconicascension.generator.GeneratorMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;
import static dev.restjack.draconicascension.generator.GeneratorLogic.*;

/**
 * Compact Generator screen, 236 x 206 (style rule: fits 320 x 240, a tooltip on every control, a status message on
 * every click): energy bar on the left; the 4 fuel slots on every tier, and the tank beside them on Draconic and
 * Chaotic (#117); five mode buttons (picked = green, others grey with a red corner); a stats box; the side column (#86:
 * Sides, the shared sides picker in a window, #87; Redstone; Settings; Info); the player inventory; a status
 * line above it. The charge slot is gone (#117).
 */
public class GeneratorScreen extends ContainerGuiProvider<GeneratorMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.compact_generator");
    private static final int W = 236, H = 206;
    /** Accents (dark-theme values; drawn through {@code ListColours.on}); box colours: {@code ListColours} (#177). */
    private static final int GOLD = 0xFFFFAA00, AQUA = 0xFF7FE8DE;
    private static final String[] MODE_SHORT = {"E+", "E", "N", "P", "P+"};

    private CompactGeneratorTile tile;
    private Supplier<Component> flash;
    private long flashUntil;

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
        flashUntil = System.currentTimeMillis() + dev.restjack.draconicascension.ui.StatusBox.FLASH_MS; // #161: the shared timer
    }

    private static String key(String k) {
        return "screen.draconicascension.compact_generator." + k;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<GeneratorMenu> screenAccess) {
        gui.initStandardGui(W, H);
        GeneratorMenu menu = screenAccess.getMenu();
        tile = menu.tile;
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);
        int t = tile.tier();

        // #86 / #100: title only in the header; Sides, Redstone, Settings and Info in the side column
        SidePanel settings = SidePanel.create("settings"), info = SidePanel.create("info");
        SidePanel.pair(settings, info);
        SidesPopup sidesWin = SidesPopup.create();
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16);
        side.toggle(() -> FieldCrystalClient.TEX.get(SidesPopup.ICON), sidesWin::isOpen, () -> sidesWin.tip(sides(), faceCodes()), sidesWin::toggle);
        side.button(() -> FieldCrystalClient.TEX.get(rsMode().sprite()), () -> RedstoneButton.tooltip(rsMode(), TOOLKIT.translate("redstone.info")),
                () -> cycleRs(1), () -> cycleRs(-1));
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        // Player inventory and the status line above it.
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(e -> e.setSlotTexture(slot -> BCGuiTextures.getThemed("slot")));
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_CENTER, 0, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        new StatusLine(root).constrain(LEFT, relative(root.get(LEFT), 5)).constrain(RIGHT, relative(root.get(RIGHT), -5))
                .constrain(BOTTOM, relative(playInv.container().get(TOP), -12)).constrain(HEIGHT, literal(12));

        // Energy bar down the left (the charge slot under it went away in #117).
        var energyBar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        energyBar.container()
                .constrain(TOP, relative(root.get(TOP), 18))
                .constrain(LEFT, relative(root.get(LEFT), 6))
                .constrain(BOTTOM, relative(root.get(TOP), 94))
                .constrain(WIDTH, literal(14));

        // Fuel: 4 item slots on every tier; the tank beside them on the fluid tiers (#117).
        GuiSlots fuel = new GuiSlots(root, screenAccess, menu.fuel, 2)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot"))
                .setEmptyIcon(BCGuiTextures.get("slots/fuel"))
                .setTooltip(() -> List.of(TOOLKIT.translate("fuel"), TOOLKIT.translate(burnsFluid(t) ? "fuel.info.fluid" : "fuel.info")
                        .withStyle(ChatFormatting.GRAY)));
        Constraints.placeInside(fuel, root, Constraints.LayoutPos.TOP_LEFT, 28, 18);
        if (burnsFluid(t)) {
            GuiFluidTank.FluidTank tank = GuiFluidTank.simpleTank(root);
            tank.tank().setCapacity(() -> (long) Math.max(1, tile.tuning().tankMb()[t])).setFluidStack(tile::clientTank);
            tank.container().constrain(LEFT, relative(root.get(LEFT), 70)).constrain(TOP, relative(root.get(TOP), 18))
                    .constrain(WIDTH, literal(18)).constrain(HEIGHT, literal(58));
        }

        // Modes.
        for (int m = 0; m < 5; m++) {
            GuiButton b = modeButton(root, m);
            b.constrain(LEFT, relative(root.get(LEFT), 28 + m * 20)).constrain(TOP, relative(root.get(TOP), 80));
        }

        // Stats.
        new StatsBox(root).constrain(LEFT, relative(root.get(LEFT), 132)).constrain(RIGHT, relative(root.get(RIGHT), -5))
                .constrain(TOP, relative(root.get(TOP), 18)).constrain(HEIGHT, literal(80));
        // #176: the state line trims in this narrow box ("Idle (no fuel or the bu..."): its full text on hover
        new GuiRectangle(root).setTooltip(() -> List.of(StatusBox.paint(TOOLKIT.translate(stateKey()), state())))
                .constrain(LEFT, relative(root.get(LEFT), 132)).constrain(RIGHT, relative(root.get(RIGHT), -5))
                .constrain(TOP, relative(root.get(TOP), 18)).constrain(HEIGHT, literal(12));

        // last: the windows lie over everything. Out sides (#117): the shared sides picker (#87).
        sidesWin.attach(TOOLKIT, root, sides(), this::show);
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 150, SidePanel.TITLE + 12 + SidePanel.ROW + 4, this::show);
        SidePanel.heading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.themeRow(TOOLKIT, sb, 0, 12, this::show);
        GuiElement<?> ib = info.attach(TOOLKIT, root, 200, SidePanel.TITLE + 40, this::show);
        SidePanel.text(ib, 0, 0, 192, 36, () -> List.of(
                line("info.normal", Component.literal(NumberFormat.opt(modeOutput(tile.tuning(), t, NORMAL)))),
                line("info.fuel", Component.literal(tile.tuning().opPerBurnTick()[t] + " OP")),
                line("info.kind", TOOLKIT.translate(burnsFluid(t) ? "info.kind.fluid" : "info.kind.solid"))), com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette.BG::text);
    }

    /** "Label: value", gold and grey, for the Info window. */
    private static Component line(String label, Component value) {
        return TOOLKIT.translate(label).withStyle(ChatFormatting.GOLD).append(": ").append(value.copy().withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ sides

    /** Out sides as saved ints for the shared picker: 1 = Out (pushes OP into the block there), 0 = Off. */
    private int[] faceCodes() {
        int[] c = new int[6];
        for (int f = 0; f < 6; f++) c[f] = faceOn(tile.faces.get(), f) ? 1 : 0;
        return c;
    }

    private SidesPicker sidesPicker;

    /** Out or Off by world side, one bit each (SideControl.OUT_ONLY, like the Solar Crystal); the server flips a side. */
    private SidesPicker sides() {
        if (sidesPicker != null) return sidesPicker;
        sidesPicker = SidesPicker.world(SideControl.OUT_ONLY, new SidesPicker.Host() {
            @Override
            public int code(int side) {
                return faceOn(tile.faces.get(), side) ? 1 : 0;
            }

            @Override
            public boolean change(int side, int code, boolean back) {
                if ((code == 1) != faceOn(tile.faces.get(), side))
                    tile.sendPacketToServer(out -> out.writeByte(side), CompactGeneratorTile.PKT_FACE);
                return true;
            }

            @Override
            public void say(Component message) {
                show(message);
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return TOOLKIT.translate("side." + SideControl.OUT_ONLY.code(mode));
            }

            @Override
            public Component detail(int side) {
                var l = tile.getLevel();
                if (l == null) return null;
                var state = l.getBlockState(tile.getBlockPos().relative(net.minecraft.core.Direction.from3DDataValue(side)));
                return state.isAir() ? null : TOOLKIT.translate("next_to", state.getBlock().getName());
            }

            @Override
            public List<Component> notes() {
                return List.of(TOOLKIT.translate("sides.info"));
            }
        }).look(SidesPicker.Look.theme(0xFFB0602F)).at(tile::getBlockPos, dev.restjack.draconicascension.ui.SidesNet.Flow.ENERGY); // 3D view (#182)
        return sidesPicker;
    }

    private GuiButton modeButton(GuiElement<?> parent, int m) {
        Supplier<Boolean> picked = () -> tile.modeIndex() == m;
        GuiButton b = TOOLKIT.createFlat3DButton(parent, () -> Component.literal(MODE_SHORT[m]))
                .setTooltip(() -> List.of(TOOLKIT.translate("mode." + MODE_KEYS[m]),
                        TOOLKIT.translate("mode.output", NumberFormat.shortNum(modeOutput(tile.tuning(), tile.tier(), m))).withStyle(ChatFormatting.GOLD),
                        TOOLKIT.translate("mode.fuel", NumberFormat.decimal(opPerBurnTick(tile.tuning(), tile.tier(), m)))
                                .withStyle(ChatFormatting.AQUA),
                        TOOLKIT.translate(picked.get() ? "mode.picked" : "mode.pick").withStyle(picked.get() ? ChatFormatting.GREEN : ChatFormatting.GRAY)))
                .onPress(() -> {
                    tile.sendPacketToServer(out -> out.writeByte(m), CompactGeneratorTile.PKT_MODE);
                    show(TOOLKIT.translate("mode").append(": ").append(TOOLKIT.translate("mode." + MODE_KEYS[m]).withStyle(ChatFormatting.GOLD)));
                })
                .setToggleMode(picked);
        Constraints.size(b, 18, 14);
        UiIcons.Client.wordLook(b, picked);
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

    /** Running, idle or off: the state ({@link StatusState}, #101). */
    private StatusState state() {
        return tile.rate.get() > 0 ? StatusState.WORKING : tile.isTileEnabled() ? StatusState.WAITING : StatusState.STOPPED;
    }

    /** The state line's lang key (short name; the stats box trims it, the hover shows it all, #176). */
    private String stateKey() {
        return tile.rate.get() > 0 ? "state.running" : tile.isTileEnabled() ? "state.idle" : "state.off";
    }

    /** What it makes, the mode's most, the fuel value, fuel left, the buffer and the comparator level. */
    private class StatsBox extends Panel {
        StatsBox(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize(), h = ySize();
            r.borderRect(x, y, w, h, 1, ListColours.bg(), ListColours.edge());
            Font font = r.font();
            int tw = (int) w - 6, t = tile.tier(), m = tile.modeIndex();
            Tuning u = tile.tuning();
            long made = tile.rate.get();
            // #101: shared state colours, for the box's theme (#177). #179: the state's icon in front (#102)
            r.drawString(fit(font, StatusBox.prefixed(TOOLKIT.translate(stateKey()).getString(), state()), tw), x + 3, y + 3, 0xFF000000 | state().colour(BCConfig.darkMode), false);
            r.drawString(fit(font, TOOLKIT.translate("making", NumberFormat.shortNum(made), NumberFormat.shortNum(modeOutput(u, t, m))).getString(), tw), x + 3, y + 13, ListColours.on(GOLD), false);
            r.drawString(fit(font, TOOLKIT.translate("per_fuel", NumberFormat.decimal(opPerBurnTick(u, t, m))).getString(), tw),
                    x + 3, y + 23, ListColours.on(AQUA), false);
            long secs = secondsLeft(u, t, m, tile.fuelOnHand());
            String left = tile.creative() ? "∞" : NumberFormat.duration(secs); // #181: the Creative generator needs no fuel
            r.drawString(fit(font, TOOLKIT.translate("fuel_left", left).getString(), tw), x + 3, y + 33, ListColours.text(), false);
            long stored = tile.opStorage.getOPStored(), cap = Math.max(1, tile.opStorage.getMaxOPStored());
            r.drawString(fit(font, NumberFormat.shortNum(stored) + " / " + NumberFormat.op(cap), tw), x + 3, y + 45, ListColours.text(), false);
            r.rect(x + 3, y + 55, w - 6, 3, 0xFF111111);
            r.rect(x + 3, y + 55, (w - 6) * Math.min(1, stored / (double) cap), 3, 0xFF4CCF4C);
            if (burnsFluid(t)) {
                var fs = tile.clientTank();
                String fluid = fs.isEmpty() ? TOOLKIT.translate("tank.empty").getString() : fs.getHoverName().getString() + " " + NumberFormat.shortNum(fs.getAmount()) + " mB";
                r.drawString(fit(font, fluid, tw), x + 3, y + 61, ListColours.dim(), false);
            }
            r.drawString(fit(font, TOOLKIT.translate("comparator", tile.comparator()).getString(), tw), x + 3, Math.min(y + 71, y + h - 10), ListColours.dim(), false);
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
            r.borderRect(x, y, w, h, 1, ListColours.bg(), ListColours.edge());
            Component c = flash != null && System.currentTimeMillis() < flashUntil ? flash.get() : TOOLKIT.translate("hint");
            r.drawString(fit(r.font(), c.getString(), (int) w - 6), x + 3, y + 2, flash != null && System.currentTimeMillis() < flashUntil ? ListColours.text() : ListColours.dim(), false);
        }
    }

    public static class Screen extends DaContainerScreen<GeneratorMenu> {
        public Screen(GeneratorMenu menu, Inventory inv, Component title) {
            super(menu, inv, new GeneratorScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}

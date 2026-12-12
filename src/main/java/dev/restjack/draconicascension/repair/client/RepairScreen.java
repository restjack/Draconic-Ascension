package dev.restjack.draconicascension.repair.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.repair.RepairLogic;
import dev.restjack.draconicascension.repair.RepairMenu;
import dev.restjack.draconicascension.repair.RepairStationTile;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import dev.restjack.draconicascension.ui.FlatBar;
import dev.restjack.draconicascension.ui.FlatSlots;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.TierColours;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;
import static dev.restjack.draconicascension.repair.RepairLogic.State;

/**
 * Repair Station screen (#421), 236 x 200 in the flat look (style guide 1b), like the Compact Generator's: the energy
 * bar on the left; the item slot with its durability bar under it; a stats card (durability, the next point's price,
 * energy to finish, speed, and the worn count when the server counts it); the side column (Redstone, Settings, Info); a
 * soft status box (the state, or a click's message); the player inventory.
 */
public class RepairScreen extends ContainerGuiProvider<RepairMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.repair_station");
    private static final int W = 236, H = 200;
    /** The stats card's left edge, and the row of the status box. */
    private static final int STATS_X = 70, STATUS_Y = 88;

    private RepairStationTile tile;
    private Supplier<Component> flash;
    private long flashUntil;

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return FlatWindow.root(gui);
    }

    private void show(Component c) {
        flash = () -> c;
        flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS;
    }

    /** Redstone control (#98): Brandon's Core's RSMode index is the shared code (0 always on ... 3 always off). */
    private RedstoneControl.Mode rsMode() {
        return RedstoneControl.STANDARD.mode(tile.getRSMode().index);
    }

    private void cycleRs(int step) {
        int next = RedstoneControl.STANDARD.step(tile.getRSMode().index, step);
        tile.setRSMode(IRSSwitchable.RSMode.values()[next]);
        show(RedstoneButton.said(RedstoneControl.STANDARD.mode(next)));
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<RepairMenu> screenAccess) {
        gui.initStandardGui(W, H);
        RepairMenu menu = screenAccess.getMenu();
        tile = menu.tile;
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        // #86 / #100: title only in the header; Redstone, Settings and Info in the side column
        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        side.button(() -> FieldCrystalClient.TEX.get(rsMode().sprite()), () -> RedstoneButton.tooltip(rsMode(), TOOLKIT.translate("redstone.info")),
                () -> cycleRs(1), () -> cycleRs(-1));
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        FlatSlots flatSlots = FlatSlots.under(root);
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(flatSlots::add);
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_CENTER, 0, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        place(SoftStatus.create(root, this::statusRow, null).setTooltip(this::statusTip), root, 5, STATUS_Y, W - 10, 14);

        var energyBar = TOOLKIT.createEnergyBar(root, tile.energy);
        energyBar.container()
                .constrain(TOP, relative(root.get(TOP), 18))
                .constrain(LEFT, relative(root.get(LEFT), 6))
                .constrain(BOTTOM, relative(root.get(TOP), 84))
                .constrain(WIDTH, literal(14));

        // The item slot, its durability bar and a label under it.
        GuiSlots slot = flatSlots.add(new GuiSlots(root, screenAccess, menu.input, 1))
                .setTooltip(() -> List.of(TOOLKIT.translate("slot"), TOOLKIT.translate("slot.info").withStyle(ChatFormatting.GRAY)));
        Constraints.placeInside(slot, root, Constraints.LayoutPos.TOP_LEFT, 35, 26);
        place(FlatBar.create(root, this::durabilityShare, () -> TierColours.argb(tile.tier() + 1)).setTooltip(this::durabilityTip), root, 30, 48, 28, 4);
        place(new GuiText(root, () -> TOOLKIT.translate("slot.label")).setTextColour(GuiToolkit.Palette.BG::text)
                .setShadow(false).setAlignment(Align.CENTER).setTrim(true), root, 26, 56, 36, 9);

        place(StatRows.create(root, this::statRows).setTooltip(() -> List.of(TOOLKIT.translate("stats"),
                TOOLKIT.translate("stats.info").withStyle(ChatFormatting.GRAY))), root, STATS_X, 18, W - 5 - STATS_X, StatRows.height(5));

        GuiElement<?> sb = settings.attach(TOOLKIT, root, 150, SidePanel.TITLE + 13 + SidePanel.ROW + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        info.stats(this::infoStats).guide("repair_station")
                .info(TOOLKIT, root, 200, 0, this::infoLines, GuiToolkit.Palette.BG::text, this::show);
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> root, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(root.get(LEFT), x)).constrain(TOP, relative(root.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    private ItemStack item() {
        return tile.items.getStackInSlot(0);
    }

    /** Durability left, 0 to 1; below 0 (no bar) when the slot holds nothing with durability. */
    private double durabilityShare() {
        ItemStack s = item();
        if (s.isEmpty() || !s.isDamageableItem() || s.getMaxDamage() <= 0) return -1;
        return 1 - s.getDamageValue() / (double) s.getMaxDamage();
    }

    private List<Component> durabilityTip() {
        ItemStack s = item();
        if (s.isEmpty() || !s.isDamageableItem()) return List.of(TOOLKIT.translate("durability"), TOOLKIT.translate("durability.none").withStyle(ChatFormatting.GRAY));
        return List.of(TOOLKIT.translate("durability"), durability(s).copy().withStyle(ChatFormatting.GOLD));
    }

    private static Component durability(ItemStack s) {
        int max = s.getMaxDamage();
        return Component.literal(NumberFormat.full(max - s.getDamageValue()) + " / " + NumberFormat.full(max));
    }

    /** The Info window's text: what it does, what it skips, the redstone output. */
    private List<Component> infoLines() {
        return List.of(Component.translatable("tooltip.draconicascension.repair_station.what"), TOOLKIT.translate("info.skips"),
                TOOLKIT.translate("info.redstone"));
    }

    /** The Info window's numbers: speed, base price, store, and what this tier takes. */
    private List<StatRows.Row> infoStats() {
        RepairLogic.Tuning u = tile.tuning();
        int t = tile.tier();
        return List.of(
                StatRows.row(TOOLKIT.translate("info.speed"), TOOLKIT.translate("speed.value", NumberFormat.full(RepairLogic.speed(u, t) * 20L))),
                StatRows.row(TOOLKIT.translate("info.base"), Component.literal(NumberFormat.op(u.opPerPoint()))),
                StatRows.row(TOOLKIT.translate("info.store"), Component.literal(NumberFormat.op(RepairLogic.buffer(u, t)))),
                StatRows.row(TOOLKIT.translate("info.takes"), TOOLKIT.translate("takes." + RepairLogic.TIER_NAMES[t])));
    }

    // ------------------------------------------------------------------ status and stats

    private static StatusState colour(State s) {
        return switch (s) {
            case REPAIRING, DONE -> StatusState.WORKING;
            case EMPTY, NO_POWER -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }

    /** The state line: "Repairing: 80 a second", "Done", "Skipped (runs on energy)". */
    private MutableComponent stateLine() {
        State s = tile.stateNow();
        Component words = s == State.REPAIRING ? TOOLKIT.translate("state.repairing.rate", NumberFormat.full(tile.rate.get() * 20L))
                : TOOLKIT.translate("state." + s.key());
        return StatusBox.paint(words, colour(s));
    }

    private Component statusRow() {
        if (flash != null && ScreenClock.millis() < flashUntil) return flash.get();
        return stateLine();
    }

    private List<Component> statusTip() {
        return List.of(stateLine(), TOOLKIT.translate("hint").withStyle(ChatFormatting.GRAY));
    }

    /** The stats card: durability, the next point, energy to finish, speed, worn (when counted). */
    private List<StatRows.Row> statRows() {
        RepairLogic.Tuning u = tile.tuning();
        ItemStack s = item();
        boolean has = !s.isEmpty() && s.isDamageableItem();
        Component none = Component.literal("-");
        List<StatRows.Row> rows = new ArrayList<>();
        rows.add(StatRows.row(TOOLKIT.translate("row.durability"), has ? durability(s) : none));
        rows.add(StatRows.row(TOOLKIT.translate("row.point"), tile.cost.get() > 0 ? Component.literal(NumberFormat.op(tile.cost.get())) : none));
        rows.add(StatRows.row(TOOLKIT.translate("row.finish"), tile.toFinish.get() > 0 ? Component.literal(NumberFormat.op(tile.toFinish.get())) : none,
                ListColours.value()));
        rows.add(StatRows.row(TOOLKIT.translate("row.speed"), TOOLKIT.translate("speed.value", NumberFormat.full(RepairLogic.speed(u, tile.tier()) * 20L))));
        rows.add(StatRows.row(TOOLKIT.translate("row.worn"), !u.worn() ? TOOLKIT.translate("worn.off")
                : Component.literal(Integer.toString(has ? RepairLogic.wornCount(u, RepairStationTile.worn(s)) : 0))));
        return rows;
    }

    public static class Screen extends DaContainerScreen<RepairMenu> {
        public Screen(RepairMenu menu, Inventory inv, Component title) {
            super(menu, inv, new RepairScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}

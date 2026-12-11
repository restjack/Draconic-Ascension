package dev.restjack.draconicascension.spawner.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.spawner.SoulSpawnerTile;
import dev.restjack.draconicascension.spawner.SpawnerLogic;
import dev.restjack.draconicascension.spawner.SpawnerMenu;
import dev.restjack.draconicascension.spawner.SpawnerStatus;
import dev.restjack.draconicascension.ui.DaContainerScreen;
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
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Soul Spawner screen (#227), 236 wide, flat look (style guide 1b): the energy bar on the left; a stats card with the
 * mob, tier, energy, the next spawn, the batch and rate, the cost of one mob and mobs made; the Upgrades spot under it
 * (empty until #313); a soft status box saying why it waits ({@link SpawnerStatus}); the side column: Redstone (Always
 * on / With signal / Without signal, {@link SpawnerLogic#REDSTONE}), Settings (theme) and Info (what it does, its
 * numbers, the Guide row). No player inventory: there are no slots yet (#313 adds both).
 */
public class SpawnerScreen extends ContainerGuiProvider<SpawnerMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.soul_spawner");
    /** Left edge of the cards (right of the energy bar), the Upgrades row and the status box row. */
    private static final int CARD_X = 26, UPGRADES_Y = 18 + StatRows.height(7) + 4, STATUS_Y = UPGRADES_Y + StatRows.height(1) + 4;
    static final int W = 236, H = STATUS_Y + 14 + 6;

    private SoulSpawnerTile tile;
    private Supplier<Component> flash;
    private long flashUntil;

    /** The client's game time through {@link ScreenClock} (fixed while the export runs, #282). */
    private static long gameTime() {
        var l = net.minecraft.client.Minecraft.getInstance().level;
        return l == null ? ScreenClock.ticks(0L) : ScreenClock.ticks(l.getGameTime());
    }

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return FlatWindow.root(gui); // #241: the flat window
    }

    private void show(Component c) {
        flash = () -> c;
        flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS;
    }

    // ------------------------------------------------------------------ redstone

    private RedstoneControl.Mode rsMode() {
        return SpawnerLogic.REDSTONE.mode(tile.redstoneCode());
    }

    /** Sets the mode through Brandon's Core's client control (the menu checks the owner), and says it. */
    private void cycleRs(int step) {
        int next = SpawnerLogic.REDSTONE.step(tile.redstoneCode(), step);
        tile.setRedstone(next);
        show(RedstoneButton.said(SpawnerLogic.REDSTONE.mode(next)));
    }

    // ------------------------------------------------------------------ build

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<SpawnerMenu> screenAccess) {
        gui.initStandardGui(W, H);
        tile = screenAccess.getMenu().tile;
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        // #86 / #100: title only in the header; Redstone, Settings and Info in the flat side column
        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        side.button(() -> FieldCrystalClient.TEX.get(rsMode().sprite()), () -> RedstoneButton.tooltip(rsMode(), TOOLKIT.translate("redstone.info")),
                () -> cycleRs(1), () -> cycleRs(-1));
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        // Energy bar down the left ({E} words from the shared bar, #301).
        var energyBar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        energyBar.container()
                .constrain(TOP, relative(root.get(TOP), 18))
                .constrain(LEFT, relative(root.get(LEFT), 6))
                .constrain(BOTTOM, relative(root.get(TOP), STATUS_Y - 4))
                .constrain(WIDTH, literal(14));

        // The stats card: mob, tier, energy, next spawn, batch, cost, mobs made.
        place(StatRows.create(root, this::statRows).setTooltip(() -> List.of(TOOLKIT.translate("stats"),
                TOOLKIT.translate("stats.info").withStyle(ChatFormatting.GRAY))), root, CARD_X, 18, W - 5 - CARD_X, StatRows.height(7));
        // #227: the spot #313 fills with upgrade slots
        place(StatRows.create(root, () -> List.of(StatRows.row(TOOLKIT.translate("upgrades"), TOOLKIT.translate("upgrades.none"))))
                .setTooltip(() -> List.of(TOOLKIT.translate("upgrades"), TOOLKIT.translate("upgrades.info").withStyle(ChatFormatting.GRAY))),
                root, CARD_X, UPGRADES_Y, W - 5 - CARD_X, StatRows.height(1));

        // The status box: the state and why it waits, or a click's message for 2 s.
        place(SoftStatus.create(root, this::statusRow, null).setTooltip(this::statusTip), root, CARD_X, STATUS_Y, W - 5 - CARD_X, 14);

        // last: the windows lie over everything
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 150, SidePanel.TITLE + 13 + SidePanel.ROW + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        // #256: what it does, its numbers (a stats card) and the Guide row
        info.stats(this::infoStats).guide("soul_spawner")
                .info(TOOLKIT, root, 200, 0, this::infoLines, GuiToolkit.Palette.BG::text, this::show);
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> root, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(root.get(LEFT), x)).constrain(TOP, relative(root.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    // ------------------------------------------------------------------ status

    private SpawnerStatus status() {
        return SpawnerStatus.of(tile.status.get());
    }

    /** The state line: its icon and words in its colour ("Waiting (too many mobs nearby)"). */
    private MutableComponent stateLine() {
        SpawnerStatus s = status();
        return StatusBox.paint(Component.translatable(s.key()), s.state);
    }

    private Component statusRow() {
        if (flash != null && ScreenClock.millis() < flashUntil) return flash.get();
        return stateLine();
    }

    private List<Component> statusTip() {
        return List.of(stateLine(), TOOLKIT.translate("hint").withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ cards

    /** Ticks to the next try, or -1 while it is not running. */
    long ticksToNext() {
        long at = tile.nextAt.get();
        if (at < 0 || status() != SpawnerStatus.RUNNING) return -1;
        return Math.max(0, at - gameTime());
    }

    private List<StatRows.Row> statRows() {
        int t = tile.tier();
        SpawnerLogic.Tuning u = tile.tuning();
        List<StatRows.Row> rows = new ArrayList<>();
        Identifier mob = tile.mobId();
        rows.add(StatRows.row(TOOLKIT.translate("row.mob"), mob == null ? TOOLKIT.translate("mob.none") : SoulSpawnerTile.mobName(mob.toString()),
                ListColours.value()));
        rows.add(StatRows.row(TOOLKIT.translate("row.tier"), TOOLKIT.translate("tier." + (tile.creative() ? "creative" : SpawnerLogic.TIER_NAMES[t]))));
        rows.add(StatRows.row(TOOLKIT.translate("row.energy"), tile.creative() ? TOOLKIT.translate("energy.free")
                : TOOLKIT.translate("energy.value", NumberFormat.shortNum(tile.opStorage.getOPStored()), NumberFormat.shortNum(tile.opStorage.getMaxOPStored()))));
        long next = ticksToNext();
        rows.add(StatRows.row(TOOLKIT.translate("row.next"), next < 0 ? TOOLKIT.translate("next.none")
                : TOOLKIT.translate("next.value", NumberFormat.seconds(next))));
        rows.add(StatRows.row(TOOLKIT.translate("row.batch"), TOOLKIT.translate("batch.value", u.perSpawn()[t],
                NumberFormat.decimal(SpawnerLogic.mobsPerSecond(u.minDelay()[t], u.maxDelay()[t], u.perSpawn()[t])))));
        long cost = tile.mobCost.get();
        rows.add(StatRows.row(TOOLKIT.translate("row.cost"), tile.creative() ? TOOLKIT.translate("energy.free")
                : cost < 0 ? TOOLKIT.translate("cost.none") : TOOLKIT.translate("cost.value", NumberFormat.shortNum(cost))));
        rows.add(StatRows.row(TOOLKIT.translate("row.made"), Component.literal(NumberFormat.shortNum(tile.spawned.get()))));
        return rows;
    }

    /** The Info window's text (#256): what it does, then the reasons and redstone. */
    private List<Component> infoLines() {
        return List.of(Component.translatable("tooltip.draconicascension.soul_spawner.what"), TOOLKIT.translate("info.text"));
    }

    /** The Info window's numbers: the tier's area, wait, caps and power. */
    private List<StatRows.Row> infoStats() {
        int t = tile.tier();
        SpawnerLogic.Tuning u = tile.tuning();
        List<StatRows.Row> rows = new ArrayList<>();
        int side = SpawnerLogic.SPAWN_RANGE * 2 + 1, high = SpawnerLogic.SPAWN_DOWN + SpawnerLogic.SPAWN_UP + 1;
        rows.add(StatRows.row(TOOLKIT.translate("info.area"), TOOLKIT.translate("info.area.value", side, high, side)));
        rows.add(StatRows.row(TOOLKIT.translate("info.delay"), TOOLKIT.translate("info.delay.value", NumberFormat.seconds(u.minDelay()[t]),
                NumberFormat.seconds(Math.max(u.minDelay()[t], u.maxDelay()[t])))));
        rows.add(StatRows.row(TOOLKIT.translate("info.local"), TOOLKIT.translate("info.local.value", u.localCap()[t])));
        rows.add(StatRows.row(TOOLKIT.translate("info.nearby"), Component.literal(Integer.toString(u.maxMobsNearby()))));
        if (!tile.creative()) {
            rows.add(StatRows.row(TOOLKIT.translate("info.per_health"), TOOLKIT.translate("cost.value", NumberFormat.shortNum(u.opPerHealth()[t]))));
            rows.add(StatRows.row(TOOLKIT.translate("info.input"), Component.literal(NumberFormat.opt(u.input()[t]))));
        }
        return rows;
    }

    public static class Screen extends DaContainerScreen<SpawnerMenu> {
        public Screen(SpawnerMenu menu, Inventory inv, Component title) {
            super(menu, inv, new SpawnerScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}

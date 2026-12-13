package dev.restjack.draconicascension.spawner.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.spawner.SoulSpawnerTile;
import dev.restjack.draconicascension.spawner.SpawnerLogic;
import dev.restjack.draconicascension.spawner.SpawnerMenu;
import dev.restjack.draconicascension.spawner.SpawnerStatus;
import dev.restjack.draconicascension.spawner.SpawnerUpgrades;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatSlots;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberBox;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.NumberInput;
import dev.restjack.draconicascension.ui.ControlPanel;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.UiFont;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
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
 * numbers, the Guide row).
 * <p>
 * #314: the card's Mob cap row ("12 / 36": its mob near, the cap) and the cap stepper in Settings (- [value] +, the
 * shared number steps and typed box, 1 to the tier's {@code localCap}); the server checks the owner and clamps.
 * <p>
 * #313: the Upgrades row holds the five card slots (flat slots, a red bar on the ones this tier lacks, "2 of 5 work"),
 * and the player inventory sits at the bottom, so the window is 238 high. The card's rates, the cost and the Info
 * window's area, wait and player check follow the cards ({@link SoulSpawnerTile#effect()}).
 */
public class SpawnerScreen extends ContainerGuiProvider<SpawnerMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.soul_spawner");
    /** Left edge of the cards (right of the energy bar), the Upgrades row and the status box row. */
    private static final int CARD_X = 26, CARD_ROWS = 8, UPGRADES_Y = 18 + StatRows.height(CARD_ROWS) + 2, STATUS_Y = UPGRADES_Y + 18 + 2;
    /** #313: where the card slots start (right of the "Upgrades" word) and the player inventory's height with its title. */
    private static final int SLOTS_X = CARD_X + 48, INVENTORY_H = 15 + 76 + 7;
    static final int W = 236, H = STATUS_Y + 14 + INVENTORY_H;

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
        // #482: the shared Control tab (left click: the Control panel; right click: next mode)
        ControlPanel control = side.control(ControlPanel.create(SpawnerLogic.REDSTONE, () -> tile.redstoneCode(), this::cycleRs,
                () -> ControlPanel.signalAt(tile.getBlockPos())).info(() -> List.of(TOOLKIT.translate("redstone.info"))));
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
                TOOLKIT.translate("stats.info").withStyle(ChatFormatting.GRAY))), root, CARD_X, 18, W - 5 - CARD_X, StatRows.height(CARD_ROWS));
        // #313: the Upgrades row (the word, five flat card slots, "2 of 5 work") and the player inventory
        FlatSlots flatSlots = FlatSlots.under(root);
        SpawnerMenu menu = screenAccess.getMenu();
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(flatSlots::add);
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_CENTER, 0, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        place(new GuiText(root, () -> TOOLKIT.translate("upgrades")).setTextColour(GuiToolkit.Palette.BG::text).setShadow(false)
                .setAlignment(Align.LEFT).setTrim(true).setTooltip(this::upgradesTip), root, CARD_X + 1, UPGRADES_Y + 5, SLOTS_X - CARD_X - 3, 9);
        GuiSlots cards = flatSlots.add(new GuiSlots(root, screenAccess, menu.upgrades, SpawnerUpgrades.MAX_SLOTS)).setTooltip(this::upgradesTip);
        Constraints.placeInside(cards, root, Constraints.LayoutPos.TOP_LEFT, SLOTS_X, UPGRADES_Y);
        place(new LockMarks(root), root, SLOTS_X, UPGRADES_Y, 18 * SpawnerUpgrades.MAX_SLOTS, 18);
        int hintX = SLOTS_X + 18 * SpawnerUpgrades.MAX_SLOTS + 4;
        place(new GuiText(root, () -> TOOLKIT.translate("upgrades.slots", tile.upgradeSlots(), SpawnerUpgrades.MAX_SLOTS))
                .setTextColour(GuiToolkit.Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true).setTooltip(this::upgradesTip),
                root, hintX, UPGRADES_Y + 5, W - 5 - hintX, 9);

        // The status box: the state and why it waits, or a click's message for 2 s.
        place(SoftStatus.create(root, this::statusRow, null).setTooltip(this::statusTip), root, CARD_X, STATUS_Y, W - 5 - CARD_X, 14);

        // last: the windows lie over everything
        control.attach(this::show); // #482: over the page, under the other windows
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 150, SidePanel.TITLE + 13 + SidePanel.ROW + 4 + 13 + SidePanel.ROW + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        capRow(sb, 13 + SidePanel.ROW + 4);
        // #256: what it does, its numbers (a stats card) and the Guide row
        info.stats(this::infoStats).guide("soul_spawner")
                .info(TOOLKIT, root, 200, 0, this::infoLines, GuiToolkit.Palette.BG::text, this::show);
    }

    // ------------------------------------------------------------------ upgrades (#313)

    /** The Upgrades row's tooltip: what the slots take, how many work here, and the cards in use. */
    private List<Component> upgradesTip() {
        List<Component> tip = new ArrayList<>();
        tip.add(TOOLKIT.translate("upgrades"));
        tip.add(TOOLKIT.translate("upgrades.info", tile.upgradeSlots(), SpawnerUpgrades.MAX_SLOTS).withStyle(ChatFormatting.GRAY));
        var on = tile.activeCards();
        tip.add((on.isEmpty() ? TOOLKIT.translate("upgrades.none") : TOOLKIT.translate("upgrades.on", SoulSpawnerTile.cardList(on)))
                .withStyle(ChatFormatting.DARK_GRAY));
        if (tile.effect().costPercent() > 0)
            tip.add(TOOLKIT.translate("upgrades.cost", tile.effect().costPercent()).withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }

    /** #313: the Rift Vault's locked-socket mark: a red bar across each empty card slot this tier lacks. */
    private final class LockMarks extends GuiElement<LockMarks> implements BackgroundRender {
        LockMarks(GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            for (int i = tile.upgradeSlots(); i < SpawnerUpgrades.MAX_SLOTS; i++) {
                if (!tile.upgrades.getStackInSlot(i).isEmpty()) continue;
                double sx = xMin() + i * 18, sy = yMin();
                for (int d = 2; d < 16; d++) r.rect(sx + d, sy + 17 - d, 2, 1, 0xC0A03030);
            }
        }
    }

    // ------------------------------------------------------------------ mob cap (#314)

    /** The cap's limits: 1 to the tier's {@code localCap} in the server config (the screen reads the synced numbers). */
    private NumberInput capSpec() {
        return NumberInput.numbers(1, tile.maxCap());
    }

    /** Settings: the "Mob cap" heading, then - [value] + and "of 36 at most". */
    private void capRow(GuiElement<?> sb, int y) {
        SidePanel.flatHeading(sb, 0, y, 140, TOOLKIT.translate("cap"));
        int row = y + 13;
        place(stepButton(sb, "-", -1), sb, 0, row, 14, 16);
        var box = FlatButton.flatten(NumberBox.create(TOOLKIT, sb, this::capSpec, () -> tile.localCap(), Long::toString, this::typedCap));
        box.container().setTooltip(() -> {
            List<Component> tip = new ArrayList<>(capTip("cap"));
            tip.addAll(ScreenKit.hints(NumberInput.typeHints()));
            return tip;
        });
        place(box.container(), sb, 15, row, 32, 16);
        place(stepButton(sb, "+", 1), sb, 48, row, 14, 16);
        SidePanel.label(sb, 66, row + 4, TOOLKIT.translate("cap.most", tile.maxCap()));
    }

    private GuiButton stepButton(GuiElement<?> parent, String text, int dir) {
        return FlatButton.create(parent, () -> UiFont.pixel(text)).setTooltip(() -> {
            List<Component> tip = new ArrayList<>(capTip(dir < 0 ? "cap.less" : "cap.more"));
            tip.addAll(ScreenKit.hints(capSpec().hints(dir)));
            return tip;
        }).onPress(() -> setCap(capSpec().next(tile.localCap(), dir, NumberBox.shift(), NumberBox.ctrl()), null));
    }

    private List<Component> capTip(String name) {
        return List.of(TOOLKIT.translate(name), TOOLKIT.translate("cap.info", tile.maxCap()).withStyle(ChatFormatting.GRAY));
    }

    /** A typed cap (#88): unreadable text changes nothing, out of range snaps to the limit. */
    private void typedCap(NumberInput.Typed typed) {
        Component m = NumberBox.message(typed, Long::toString);
        if (!typed.ok()) {
            show(m);
            return;
        }
        setCap((int) typed.value(), m);
    }

    /** Asks the server for the cap (it checks the owner and clamps) and says it. */
    private void setCap(int v, Component msg) {
        tile.requestCap(v);
        show(msg != null ? msg : TOOLKIT.translate("cap.now", v));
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
        int st = tile.status.get(), rs = tile.redstoneCode(); // #494: a Control stop in the Control panel's words
        return StatusBox.paint(Component.translatable(SpawnerLogic.lineKey(st, rs)), SpawnerLogic.lineState(st, rs));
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
        SpawnerUpgrades.Effect fx = tile.effect(); // #313: the cards' rates
        rows.add(StatRows.row(TOOLKIT.translate("row.batch"), TOOLKIT.translate("batch.value", fx.perSpawn(),
                NumberFormat.decimal(fx.mobsPerSecond()))));
        long cost = tile.mobCost.get();
        rows.add(StatRows.row(TOOLKIT.translate("row.cost"), tile.creative() ? TOOLKIT.translate("energy.free")
                : cost < 0 ? TOOLKIT.translate("cost.none") : TOOLKIT.translate("cost.value", NumberFormat.shortNum(cost))));
        rows.add(StatRows.row(TOOLKIT.translate("row.made"), Component.literal(NumberFormat.shortNum(tile.spawned.get()))));
        // #314: its mob near against the cap (Jade says the same)
        rows.add(StatRows.row(TOOLKIT.translate("row.cap"), SoulSpawnerTile.capLine(tile.mobId() != null ? tile.localCount.get() : -1, tile.localCap())));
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
        SpawnerUpgrades.Effect fx = tile.effect(); // #313: with the cards
        int side = fx.spawnRange() * 2 + 1, high = SpawnerLogic.SPAWN_DOWN + SpawnerLogic.SPAWN_UP + 1;
        rows.add(StatRows.row(TOOLKIT.translate("info.area"), TOOLKIT.translate("info.area.value", side, high, side)));
        rows.add(StatRows.row(TOOLKIT.translate("info.delay"), TOOLKIT.translate("info.delay.value", NumberFormat.seconds(fx.minDelay()),
                NumberFormat.seconds(fx.maxDelay()))));
        rows.add(StatRows.row(TOOLKIT.translate("info.player"), fx.playerRange() > 0
                ? TOOLKIT.translate("info.player.value", fx.playerRange()) : TOOLKIT.translate("info.player.none")));
        rows.add(StatRows.row(TOOLKIT.translate("info.local"), TOOLKIT.translate("info.local.value", u.localCap()[t])));
        rows.add(StatRows.row(TOOLKIT.translate("info.nearby"), Component.literal(Integer.toString(u.maxMobsNearby()))));
        if (!tile.creative()) {
            rows.add(StatRows.row(TOOLKIT.translate("info.per_health"), TOOLKIT.translate("cost.value", NumberFormat.shortNum(u.opPerHealth()[t]))));
            if (fx.costPercent() > 0) rows.add(StatRows.row(TOOLKIT.translate("info.upgrade_cost"), TOOLKIT.translate("info.upgrade_cost.value", fx.costPercent())));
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

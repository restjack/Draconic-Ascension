package dev.restjack.draconicascension.celestial.client;

import dev.restjack.draconicascension.ui.Plural;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusState;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberBox;
import dev.restjack.draconicascension.ui.NumberInput;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.celestial.CelestialMenu;
import dev.restjack.draconicascension.celestial.CelestialTile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;
import static dev.restjack.draconicascension.celestial.CelestialLogic.*;

/**
 * Celestial Manipulator screen (Wyvern / Draconic / Chaotic), 300 x 206 (style rule: fits 320 x 240, a tooltip on
 * every control, a status message on every click, picked = green, others grey with a red corner, no cut text).
 * Rows: weather + skips (in Strength mode the signal for each under it, #122); days, redstone, toggles; weather lock
 * (Draconic+); time speed (Chaotic). Energy bar on the left, a stats box on the right, the status box at the bottom.
 * Action icons are DA's own, from the shared sheet ({@code UiIcons.celestial}, #174; were Draconic Evolution's). The Team lock and Chat toggles stay in the Options group
 * until the side buttons (#86) take them: Team lock to Permissions, Chat to Settings.
 * <p>
 * #213 (#196): the flat look (style guide 1b): flat icon buttons (the picked blue while their skip runs, greyed when they
 * can't run now; the tooltip says why), flat Stop, days and redstone action, word strips for the weather lock and time
 * speed, a flat stats box, the soft status box (the state, then the clock and weather), flat Settings (switch rows) and
 * an Info window sized to its text. The Creative manipulator's no-cooldown rule (#193) is the server's; nothing here.
 */
public class CelestialScreen extends ContainerGuiProvider<CelestialMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.celestial");
    private static final int W = 298, H = 206;
    /** Top of row 2 (days, redstone, options) and row 3 (weather lock, stats box); row 1's Strength table sits above. */
    private static final int ROW2 = 61, ROW3 = 93;
    /** Accents (dark-theme values; drawn through {@code ListColours.on}); box colours: {@code ListColours} (#177). */
    private static final int GOLD = 0xFFFFAA00, AQUA = 0xFF7FE8DE,
            GREEN = 0xFF55E055, RED = 0xFFE05555;

    private CelestialTile tile;
    private Supplier<Component> flash;
    private long flashUntil;
    /** statusSeq when the last click was sent; a newer one means the server answered. */
    private int seqAtClick = -1, lastSeq = -1;
    private long serverUntil;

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

    private void show(Supplier<Component> c) {
        flash = c;
        flashUntil = System.currentTimeMillis() + dev.restjack.draconicascension.ui.StatusBox.FLASH_MS; // #161: the shared timer
    }

    /** Local message now; the server's reply replaces it when it comes. */
    private void sent(Component c) {
        seqAtClick = tile.statusSeq.get();
        show(c);
    }

    private static MutableComponent tr(String k, Object... args) {
        return TOOLKIT.translate(k, args);
    }

    /** {@code tip} followed by the "Click: next" hint line (#104). */
    private static List<Component> withNext(List<Component> tip) {
        List<Component> out = new ArrayList<>(tip);
        out.addAll(ScreenKit.hints(KeyHints.of().click(KeyHints.NEXT)));
        return out;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<CelestialMenu> screenAccess) {
        gui.initStandardGui(W, H);
        tile = screenAccess.getMenu().tile;
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);
        int t = tile.tier();

        // #86 / #100: title only in the header; Redstone, Settings and Info in the side column
        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        side.button(() -> {
                    String sp = RS.choice(tile.rsModeIndex()).sprite();
                    return FieldCrystalClient.TEX.get(sp == null ? UiIcons.REDSTONE.sprite() : sp);
                }, () -> tile.rsModeIndex() == RS_PULSE ? RedstoneButton.tooltip(RS.choice(RS_PULSE), tr("rs.pulse.info"))
                        : RedstoneButton.tooltip(RS.choice(tile.rsModeIndex())), () -> rsStep(1), () -> rsStep(-1));
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        // Energy bar down the left.
        var energyBar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        energyBar.container().constrain(TOP, relative(root.get(TOP), 18)).constrain(LEFT, relative(root.get(LEFT), 5))
                .constrain(HEIGHT, literal(132)).constrain(WIDTH, literal(14));

        // Row 1: weather and skips.
        label(root, "row.weather", 24, 18, 60);
        for (int a = CLEAR; a <= STORM; a++) actionButton(root, a, 24 + a * 20, 28);
        label(root, "row.skip", 90, 18, 140);
        for (int a = SUNRISE; a <= SKIP_DAYS; a++) actionButton(root, a, 90 + (a - SUNRISE) * 20, 28);
        GuiButton stop = FlatButton.create(root, () -> tr("stop"))
                .setTooltip(() -> List.of(tr("stop"), tr("stop.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    tile.sendPacketToServer(out -> out.writeByte(CelestialTile.STOP), CelestialTile.PKT_ACTION);
                    sent(tr("sent", tr("stop")));
                });
        place(stop, root, 232, 28, 40, 18);

        // Strength mode: the signal -> action table under the buttons (#122): 1-10 under each action, 11-15 under Stop.
        for (int a = CLEAR; a <= SKIP_DAYS; a++) strengthMark(root, a, (a < SUNRISE ? 24 + a * 20 : 90 + (a - SUNRISE) * 20) - 1, 20);
        strengthMark(root, -2, 232, 40);

        // Row 2: days, redstone, toggles.
        label(root, "row.days", 24, ROW2, 62);
        // days: the shared number steps and typed box (#88), 1 to the tier's max
        GuiButton less = smallButton(root, "-", () -> daysTip("days.less", -1, t), () -> stepDays(-1, t));
        place(less, root, 24, ROW2 + 10, 14, 16);
        var daysBox = FlatButton.flatten(NumberBox.create(TOOLKIT, root, () -> daysSpec(t), () -> tile.pickedDays(), Long::toString, typed -> typedDays(typed)));
        place(daysBox.container(), root, 39, ROW2 + 10, 32, 16);
        daysBox.container().setTooltip(() -> {
            List<Component> tip = new ArrayList<>(List.of(tr("days"), tr(Plural.key("days.info", tile.tuning().maxDays()[t]), tile.tuning().maxDays()[t]).withStyle(ChatFormatting.GRAY)));
            tip.addAll(ScreenKit.hints(NumberInput.typeHints()));
            return tip;
        });
        GuiButton more = smallButton(root, "+", () -> daysTip("days.more", 1, t), () -> stepDays(1, t));
        place(more, root, 72, ROW2 + 10, 14, 16);

        // #86: the redstone mode is in the side column; the action a pulse does stays here
        label(root, "rs.action", 92, ROW2, 90);
        // #213: a flat icon button, the action's name beside it (grey while the redstone mode is not Pulse)
        GuiButton rsAct = FlatButton.icon(root, () -> UiIcons.Client.material(UiIcons.celestial(tile.rsActionIndex())));
        Supplier<List<Component>> rsTip = () -> withNext(tile.rsModeIndex() == RS_PULSE
                        ? List.of(tr("rs.action"), CelestialTile.label(tile.rsActionIndex()).copy().withStyle(ChatFormatting.GOLD))
                        : List.of(tr("rs.action"), CelestialTile.label(tile.rsActionIndex()).copy().withStyle(ChatFormatting.GOLD),
                                tr("rs.action.unused").withStyle(ChatFormatting.GRAY)));
        rsAct.setTooltip(rsTip).onPress(() -> {
                    int next = (tile.rsActionIndex() + 1) % ACTIONS;
                    setting(CelestialTile.SET_RS_ACTION, next, tr("rs.action").append(": ").append(CelestialTile.label(next).copy().withStyle(ChatFormatting.GOLD)));
                });
        place(rsAct, root, 92, ROW2 + 10, 16, 16);
        TextBox rsName = new TextBox(root, () -> CelestialTile.label(tile.rsActionIndex()).getString(),
                () -> tile.rsModeIndex() == RS_PULSE ? ListColours.text() : ListColours.dim());
        rsName.setTooltip(rsTip);
        place(rsName, root, 112, ROW2 + 14, 76, 9);

        // #86: Team lock and Chat notice moved to Settings

        // Row 3: weather lock (Draconic+).
        label(root, hasLock(t) ? "row.lock" : "row.lock.locked", 24, ROW3, 164);
        if (hasLock(t)) {
            // #213: a word strip (pick one), in place of four radio buttons
            List<Supplier<Component>> words = new ArrayList<>();
            for (String k : LOCK_KEYS) words.add(() -> tr("lock." + k));
            SegmentStrip lock = new SegmentStrip(root, words, () -> tile.lockIndex(),
                    l -> setting(CelestialTile.SET_LOCK, l, tr("lock").append(": ").append(tr("lock." + LOCK_KEYS[l]).withStyle(ChatFormatting.GOLD))),
                    l -> picked(List.of(tr("lock"), tr("lock." + LOCK_KEYS[l]).withStyle(ChatFormatting.GOLD),
                            tr(l == LOCK_OFF ? "lock.off.info" : "lock.on.info", NumberFormat.shortNum(tile.tuning().lockPerTick()[t])).withStyle(ChatFormatting.GRAY)),
                            tile.lockIndex() == l));
            place(lock, root, 24, ROW3 + 10, LOCK_STRIP_W, 14);
        }

        // Row 4: time speed (Chaotic).
        // with the lock row locked too (Wyvern) its one line leaves room: no empty gap between the two notes
        int row4 = hasLock(t) ? ROW3 + 30 : ROW3 + 14;
        label(root, hasSpeed(t) ? "row.speed" : "row.speed.locked", 24, row4, 164);
        if (hasSpeed(t)) {
            List<Supplier<Component>> words = new ArrayList<>();
            for (String label : RATE_LABELS) words.add(() -> Component.literal(label));
            SegmentStrip speed = new SegmentStrip(root, words, () -> tile.speedIndex(),
                    s -> setting(CelestialTile.SET_SPEED, s, tr("speed").append(": ").append(Component.literal(RATE_LABELS[s] + "x").withStyle(ChatFormatting.GOLD))),
                    s -> picked(List.of(tr("speed"), Component.literal(RATE_LABELS[s] + "x").withStyle(ChatFormatting.GOLD),
                            tr(s == NORMAL_RATE ? "speed.normal.info" : s == 0 ? "speed.stop.info" : "speed.info",
                                    NumberFormat.shortNum(speedCost(tile.tuning(), s))).withStyle(ChatFormatting.GRAY),
                            tr("speed.crops").withStyle(ChatFormatting.GRAY)), tile.speedIndex() == s));
            place(speed, root, 24, row4 + 10, SPEED_STRIP_W, 14);
        }

        // Stats box (right) and status box (bottom).
        // #213: a flat box of wrapped lines; the comparator moved to its tooltip
        GuiElement<?> stats = FlatButton.box(root);
        stats.setTooltip(() -> List.of(tr("stats"), tr("stats.info").withStyle(ChatFormatting.GRAY),
                tr("stat.comparator", tile.comparator()).withStyle(ChatFormatting.GOLD), tr("stats.comparator").withStyle(ChatFormatting.GRAY)));
        place(stats, root, 191, ROW3, 102, 66);
        SidePanel.text(stats, 4, 4, 95, 60, this::statLines, ListColours::text);
        // #213: the soft status box: the state (a click's message, then the server's reply), then the clock and weather
        GuiElement<?> status = SoftStatus.create(root, this::statusTop, this::clockLine);
        status.setTooltip(() -> List.of(statusTop(), clockLine(), tr("status.info").withStyle(ChatFormatting.GRAY), tr("hint").withStyle(ChatFormatting.GRAY)));
        place(status, root, 5, H - 5 - STATUS_H, W - 10, STATUS_H);

        // last: the Settings and Info windows lie over everything
        // #213: flat headings and switch rows
        int optY = 13 + SidePanel.ROW + 4, permY = optY + 13 + SidePanel.ROW + 4;
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 170, SidePanel.TITLE + permY + 13 + SidePanel.ROW + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, 160, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        SidePanel.flatHeading(sb, 0, optY, 160, tr("row.options"));
        SidePanel.flatToggleRow(sb, 0, optY + 13, tile.notice::get,
                () -> setting(CelestialTile.SET_NOTICE, tile.notice.get() ? 0 : 1, onOff("notice", !tile.notice.get())), tr("notice"),
                () -> switchTip("notice", tile.notice.get()));
        SidePanel.flatHeading(sb, 0, permY, 160, Component.translatable("ui.draconicascension.side.permissions"));
        SidePanel.flatToggleRow(sb, 0, permY + 13, tile.ownerOnly::get,
                () -> setting(CelestialTile.SET_OWNER_ONLY, tile.ownerOnly.get() ? 0 : 1, onOff("owner_only", !tile.ownerOnly.get())), tr("owner_only"),
                () -> switchTip("owner_only", tile.ownerOnly.get()));
        // #204 / #209: sized to its text; gold labels made readable on the light theme, values in the window's colour
        info.info(TOOLKIT, root, 220, 44, () -> List.of(
                line("info.owner", Component.literal(tile.ownerName.get().isEmpty() ? "-" : tile.ownerName.get())),
                line("info.rule", tr("rule." + RULE_NAMES[tile.rule()].toLowerCase(java.util.Locale.ROOT))),
                line("info.weather", Component.literal(NumberFormat.shortNum(tile.tuning().weatherCost()[t]) + " / " + NumberFormat.op(tile.tuning().stormCost()[t]))),
                line("info.skip", tr(Plural.key("info.skip.value", tile.tuning().maxDays()[t]), tile.tuning().opPerSkippedTick()[t], tile.tuning().maxDays()[t]))), () -> Palette.BG.text(), this::show);
    }

    /** #213 layout: the weather lock and time speed strips' widths, the status box's height (two rows). */
    static final int LOCK_STRIP_W = 164, SPEED_STRIP_W = 164, STATUS_H = 24;

    /** A strip part's tooltip ends in "Picked" or "Click to pick". */
    private static List<Component> picked(List<Component> tip, boolean on) {
        List<Component> l = new ArrayList<>(tip);
        l.add(tr(on ? "picked" : "pick").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        return l;
    }

    private static List<Component> switchTip(String key, boolean on) {
        return List.of(tr(key), dev.restjack.draconicascension.ui.StatusBox.word(tr(on ? "on" : "off"), StatusState.on(on)),
                tr(key + ".info").withStyle(ChatFormatting.GRAY));
    }

    /** "Label: value" for the Info window: #209, the label gold through {@code ListColours.on}, the value in the window's colour. */
    private static Component line(String label, Component value) {
        return Component.empty().append(tr(label).withColor(ListColours.on(GOLD) & 0xFFFFFF)).append(": ").append(value);
    }

    // ------------------------------------------------------------------ controls

    private static void place(GuiElement<?> e, GuiElement<?> root, int x, int y, int w, int h) {
        e.constrain(LEFT, relative(root.get(LEFT), x)).constrain(TOP, relative(root.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
    }

    private NumberInput daysSpec(int t) {
        return NumberInput.numbers(1, Math.max(1, tile.tuning().maxDays()[t]));
    }

    private List<Component> daysTip(String name, int dir, int t) {
        List<Component> tip = new ArrayList<>(List.of(tr(name), tr(Plural.key("days.info", tile.tuning().maxDays()[t]), tile.tuning().maxDays()[t]).withStyle(ChatFormatting.GRAY)));
        tip.addAll(ScreenKit.hints(daysSpec(t).hints(dir)));
        return tip;
    }

    /** A typed day count (#88): unreadable text changes nothing, out of range snaps to the limit. */
    private void typedDays(NumberInput.Typed typed) {
        Component m = NumberBox.message(typed, Long::toString);
        if (!typed.ok()) {
            show(m);
            return;
        }
        setting(CelestialTile.SET_DAYS, (int) typed.value(), m != null ? m : tr("days.now", typed.value()));
    }

    private void rsStep(int dir) {
        int next = RS.step(tile.rsModeIndex(), dir);
        setting(CelestialTile.SET_RS_MODE, next, RedstoneButton.said(RS.choice(next)));
    }

    /**
     * One cell of the Strength table (#122): the signal under an action button ("1" ... "10"), or "11-15" under Stop
     * ({@code action} -2). Shown only in Strength mode.
     */
    private void strengthMark(GuiElement<?> root, int action, int x, int w) {
        String text = action < 0 ? STOP_STRENGTH + "-15" : Integer.toString(strengthFor(action));
        TextBox mark = new TextBox(root, () -> text, GOLD, true);
        mark.setEnabled(() -> tile.rsModeIndex() == RS_STRENGTH);
        mark.setTooltip(() -> List.of(tr("strength.cell", text), (action < 0 ? tr("stop") : CelestialTile.label(action).copy()).withStyle(ChatFormatting.GOLD),
                tr("strength.cell.info").withStyle(ChatFormatting.GRAY)));
        place(mark, root, x, 48, w, 9);
    }

    private void stepDays(int dir, int t) {
        int v = daysSpec(t).next(tile.pickedDays(), dir, NumberBox.shift(), NumberBox.ctrl());
        setting(CelestialTile.SET_DAYS, v, tr("days.now", v));
    }

    private void setting(int which, int value, Component msg) {
        tile.sendPacketToServer(out -> {
            out.writeByte(which);
            out.writeInt(value);
        }, CelestialTile.PKT_SET);
        sent(msg);
    }

    private static Component onOff(String key, boolean on) {
        return tr(key).append(": ").append(dev.restjack.draconicascension.ui.StatusBox.word(tr(on ? "on" : "off"), StatusState.on(on)));
    }

    private void label(GuiElement<?> root, String key, int x, int y, int w) {
        TextBox l = new TextBox(root, () -> tr(key).getString(), ListColours.DARK_DIM);
        l.setTooltip(() -> List.of(tr(key), tr(key + ".info").withStyle(ChatFormatting.GRAY)));
        place(l, root, x, y, w, 9);
    }

    private static GuiButton smallButton(GuiElement<?> root, String text, Supplier<List<Component>> tip, Runnable press) {
        return FlatButton.create(root, () -> dev.restjack.draconicascension.ui.UiFont.pixel(text)).setTooltip(tip).onPress(press);
    }

    /**
     * 18 px action icon (DA's sheet, #174). #213: a flat icon button, the picked blue while its skip runs, greyed when it
     * can't run now (the tooltip says why, in red).
     */
    private void actionButton(GuiElement<?> root, int action, int x, int y) {
        Supplier<Boolean> running = () -> tile.active.get() && tile.runAction.get() == action;
        GuiButton b = FlatButton.icon(root, UiIcons.Client.getter(UiIcons.celestial(action)));
        b.setTooltip(() -> tooltip(action)).setTooltipDelay(0)
                .setToggleMode(running)
                .setDisabled(() -> !running.get() && why(action) != null)
                .onPress(() -> {
                    tile.sendPacketToServer(out -> out.writeByte(action), CelestialTile.PKT_ACTION);
                    sent(tr("sent", CelestialTile.label(action)));
                });
        place(b, root, x, y, 18, 18);
    }

    /** Why an action can't start now (client view; the server checks again), or null. */
    private @Nullable Component why(int action) {
        if (tile.active.get()) return tr("why.busy");
        if (tile.cooldown.get() > 0) return tr("why.cooldown", NumberFormat.duration(tile.cooldown.get()));
        String already = already(action, tile.raining.get(), tile.thundering.get());
        if (already != null) return tr("why." + already);
        if (isWeather(action) && hasLock(tile.tier()) && tile.lockIndex() != LOCK_OFF) return tr("why.lock");
        long cost = tile.costOf(action), have = tile.opStorage.getOPStored();
        if (have < cost) return tr("why.power", NumberFormat.shortNum(cost), NumberFormat.shortNum(have));
        return null;
    }

    private List<Component> tooltip(int action) {
        List<Component> list = new ArrayList<>();
        list.add(CelestialTile.label(action));
        if (action == SKIP_DAYS) list.add(tr(Plural.key("skip_days", tile.pickedDays()), tile.pickedDays()).withStyle(ChatFormatting.GRAY));
        if (tile.rsModeIndex() == RS_STRENGTH) list.add(tr("strength.cell", strengthFor(action)).withStyle(ChatFormatting.GRAY));
        list.add(tr("cost", NumberFormat.shortNum(tile.costOf(action))).withStyle(ChatFormatting.GOLD));
        if (!isWeather(action)) list.add(tr("takes", NumberFormat.duration(skipSeconds(tile.tuning(), tile.tier(), tile.skipLength(action)))).withStyle(ChatFormatting.GRAY));
        Component no = why(action);
        if (no != null) list.add(no.copy().withStyle(ChatFormatting.RED));
        return list;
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

    /** One line of text (labels, the days value). */
    private class TextBox extends Panel {
        private final Supplier<String> text;
        private final java.util.function.IntSupplier colour;
        private final boolean centred;

        TextBox(@NotNull GuiParent<?> parent, Supplier<String> text, int colour) {
            this(parent, text, colour, false);
        }

        TextBox(@NotNull GuiParent<?> parent, Supplier<String> text, int colour, boolean centred) {
            this(parent, text, () -> ListColours.on(colour), centred);
        }

        /** #213: a colour asked each frame (already for the theme). */
        TextBox(@NotNull GuiParent<?> parent, Supplier<String> text, java.util.function.IntSupplier colour) {
            this(parent, text, colour, false);
        }

        private TextBox(@NotNull GuiParent<?> parent, Supplier<String> text, java.util.function.IntSupplier colour, boolean centred) {
            super(parent);
            this.text = text;
            this.colour = colour;
            this.centred = centred;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            Font font = r.font();
            String s = fit(font, text.get(), (int) xSize());
            double y = yMin() + Math.max(0, (ySize() - 8) / 2);
            if (ySize() > 10) r.borderRect(xMin(), yMin(), xSize(), ySize(), 1, ListColours.bg(), ListColours.edge());
            double x = ySize() > 10 || centred ? xMin() + (xSize() - font.width(s)) / 2 : xMin();
            r.drawString(s, x, y, colour.getAsInt(), false);
        }
    }

    /** Stats box lines (#213): stored OP, weather lock, time speed, a running skip or the cooldown, each in its colour. */
    private List<Component> statLines() {
        int t = tile.tier();
        int ls = tile.lockState.get(), ss = tile.speedState.get();
        // "Weather lock" in full (#122): one name on the screen, Jade and the guide
        MutableComponent lock = hasLock(t) ? tr("stat.lock", tr("lock." + LOCK_KEYS[tile.lockIndex()])) : tr("stat.lock.none");
        MutableComponent sp = hasSpeed(t) ? tr("stat.speed", RATE_LABELS[tile.speedIndex()] + "x")
                : tr("stat.world_speed", RATE_LABELS[rateIndex(tile.worldRate.get())] + "x");
        int cd = tile.cooldown.get();
        // a running skip shows here (and in the status box and Jade), not on the comparator (#122)
        MutableComponent ready = tile.active.get() ? tr("stat.running") : cd > 0 ? tr("stat.cooldown", NumberFormat.duration(cd)) : tr("stat.ready");
        return List.of(
                Component.literal(NumberFormat.op(tile.opStorage.getOPStored())).withColor(rgb(GOLD)),
                lock.withColor(rgb(stateColour(ls))),
                hasSpeed(t) ? sp.withColor(rgb(stateColour(ss))) : sp.withColor(ListColours.dim() & 0xFFFFFF),
                ready.withColor(rgb(tile.active.get() ? AQUA : cd > 0 ? GOLD : GREEN)));
    }

    /** An accent for the theme ({@code ListColours.on}) as the RGB a text colour takes. */
    private static int rgb(int argb) {
        return ListColours.on(argb) & 0xFFFFFF;
    }

    private static int stateColour(int s) {
        return switch (s) {
            case CelestialTile.ST_ON -> GREEN;
            case CelestialTile.ST_NO_POWER, CelestialTile.ST_HELD, CelestialTile.ST_DISABLED -> RED;
            case CelestialTile.ST_CYCLE_OFF -> GOLD;
            default -> ListColours.DARK_DIM;
        };
    }

    /** Status line 2 (#213): the clock and the weather (they were the stats box's first line). */
    private Component clockLine() {
        long time = tile.getLevel() == null ? 0 : tile.getLevel().getOverworldClockTime();
        return Component.literal(clock(time) + "  ").append(tr(tile.raining.get() && tile.thundering.get() ? "word.storm"
                : tile.raining.get() ? "word.rain" : "word.clear"));
    }

    /**
     * Status line 1: a click's message, then the server's reply (8 s); else what holds the lock / speed back (#101), else
     * a running skip, the wait or Ready, each in its state colour with its icon (#102). The owner is in Info (#213).
     */
    private Component statusTop() {
        long now = System.currentTimeMillis();
        int seq = tile.statusSeq.get();
        if (seq != lastSeq) {
            if (lastSeq != -1) serverUntil = now + 8000;
            lastSeq = seq;
        }
        boolean answered = seqAtClick != -1 && seq != seqAtClick;
        if (tile.status.get() != null && now < serverUntil && (answered || flash == null || now >= flashUntil)) return tile.status.get();
        if (flash != null && now < flashUntil) return flash.get();
        StatusState state = stateOf();
        if (state != null) return dev.restjack.draconicascension.ui.StatusBox.paint(stateLine(), state);
        int cd = tile.cooldown.get();
        if (tile.active.get()) return dev.restjack.draconicascension.ui.StatusBox.paint(tr("stat.running"), StatusState.WORKING);
        if (cd > 0) return dev.restjack.draconicascension.ui.StatusBox.paint(tr("stat.cooldown", NumberFormat.duration(cd)), StatusState.WAITING);
        return dev.restjack.draconicascension.ui.StatusBox.paint(tr("stat.ready"), StatusState.WORKING);
    }

    /** #101: what holds the lock / speed back, as a status colour; null when nothing does. */
    private StatusState stateOf() {
        int ls = tile.lockState.get(), ss = tile.speedState.get();
        if (ls == CelestialTile.ST_HELD || ss == CelestialTile.ST_HELD) return StatusState.WAITING;
        if (ls == CelestialTile.ST_NO_POWER || ss == CelestialTile.ST_NO_POWER || ss == CelestialTile.ST_CYCLE_OFF
                || ls == CelestialTile.ST_DISABLED || ss == CelestialTile.ST_DISABLED) return StatusState.STOPPED;
        return null;
    }

    private Component stateLine() {
        int ls = tile.lockState.get(), ss = tile.speedState.get();
        if (ls == CelestialTile.ST_HELD || ss == CelestialTile.ST_HELD) return tr("held", tile.heldBy.get().replace('|', ' '));
        if (ls == CelestialTile.ST_NO_POWER || ss == CelestialTile.ST_NO_POWER) return tr("no_power");
        if (ss == CelestialTile.ST_CYCLE_OFF) return tr("cycle_off");
        return tr("disabled");
    }

    public static class Screen extends DaContainerScreen<CelestialMenu> {
        public Screen(CelestialMenu menu, Inventory inv, Component title) {
            super(menu, inv, new CelestialScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}

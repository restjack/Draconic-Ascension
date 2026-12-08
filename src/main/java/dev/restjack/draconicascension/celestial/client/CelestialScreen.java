package dev.restjack.draconicascension.celestial.client;

import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusState;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiContainer;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.draconicevolution.client.DEGuiTextures;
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
 * Action icons are Draconic Evolution's own (its GUI atlas). The Team lock and Chat toggles stay in the Options group
 * until the side buttons (#86) take them: Team lock to Permissions, Chat to Settings.
 */
public class CelestialScreen extends ContainerGuiProvider<CelestialMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.celestial");
    private static final int W = 298, H = 206;
    /** Top of row 2 (days, redstone, options) and row 3 (weather lock, stats box); row 1's Strength table sits above. */
    private static final int ROW2 = 61, ROW3 = 93;
    private static final int BG = 0xFF1A1A1A, EDGE = 0xFF555555, TEXT = 0xFFD0D0D0, DIM = 0xFF8A8A8A, GOLD = 0xFFFFAA00, AQUA = 0xFF7FE8DE,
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
        SidePanel settings = SidePanel.create("settings"), info = SidePanel.create("info");
        SidePanel.pair(settings, info);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16);
        side.button(() -> {
                    String sp = RS.choice(tile.rsModeIndex()).sprite();
                    return FieldCrystalClient.TEX.get(sp == null ? "gadget/redstone" : sp);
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
        GuiButton stop = TOOLKIT.createFlat3DButton(root, () -> tr("stop"))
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
        var daysBox = NumberBox.create(TOOLKIT, root, () -> daysSpec(t), () -> tile.pickedDays(), Long::toString, typed -> typedDays(typed));
        place(daysBox.container(), root, 39, ROW2 + 10, 32, 16);
        daysBox.container().setTooltip(() -> {
            List<Component> tip = new ArrayList<>(List.of(tr("days"), tr("days.info", tile.tuning().maxDays()[t]).withStyle(ChatFormatting.GRAY)));
            tip.addAll(ScreenKit.hints(NumberInput.typeHints()));
            return tip;
        });
        GuiButton more = smallButton(root, "+", () -> daysTip("days.more", 1, t), () -> stepDays(1, t));
        place(more, root, 72, ROW2 + 10, 14, 16);

        // #86: the redstone mode is in the side column; the action a pulse does stays here
        label(root, "rs.action", 92, ROW2, 90);
        GuiButton rsAct = TOOLKIT.createIconButton(root, 16, () -> DEGuiTextures.get("celestial_manipulator/" + KEYS[tile.rsActionIndex()]));
        rsAct.setTooltip(() -> withNext(tile.rsModeIndex() == RS_PULSE
                        ? List.of(tr("rs.action"), CelestialTile.label(tile.rsActionIndex()).copy().withStyle(ChatFormatting.GOLD))
                        : List.of(tr("rs.action"), CelestialTile.label(tile.rsActionIndex()).copy().withStyle(ChatFormatting.GOLD),
                                tr("rs.action.unused").withStyle(ChatFormatting.GRAY))))
                .onPress(() -> {
                    int next = (tile.rsActionIndex() + 1) % ACTIONS;
                    setting(CelestialTile.SET_RS_ACTION, next, tr("rs.action").append(": ").append(CelestialTile.label(next).copy().withStyle(ChatFormatting.GOLD)));
                });
        place(rsAct, root, 92, ROW2 + 10, 16, 16);
        new GuiRectangle(rsAct).fill(0x90202020).setEnabled(() -> tile.rsModeIndex() != RS_PULSE)
                .constrain(LEFT, relative(rsAct.get(LEFT), 1)).constrain(TOP, relative(rsAct.get(TOP), 1))
                .constrain(RIGHT, relative(rsAct.get(RIGHT), -1)).constrain(BOTTOM, relative(rsAct.get(BOTTOM), -1));

        // #86: Team lock and Chat notice moved to Settings

        // Row 3: weather lock (Draconic+).
        label(root, hasLock(t) ? "row.lock" : "row.lock.locked", 24, ROW3, 164);
        if (hasLock(t)) {
            for (int i = 0; i < LOCK_KEYS.length; i++) {
                int l = i;
                GuiButton b = radio(root, () -> tr("lock." + LOCK_KEYS[l]), () -> tile.lockIndex() == l,
                        () -> List.of(tr("lock"), tr("lock." + LOCK_KEYS[l]).withStyle(ChatFormatting.GOLD),
                                tr(l == LOCK_OFF ? "lock.off.info" : "lock.on.info", NumberFormat.shortNum(tile.tuning().lockPerTick()[t])).withStyle(ChatFormatting.GRAY)),
                        () -> setting(CelestialTile.SET_LOCK, l, tr("lock").append(": ").append(tr("lock." + LOCK_KEYS[l]).withStyle(ChatFormatting.GOLD))));
                place(b, root, 24 + i * 41, ROW3 + 10, 40, 14);
            }
        }

        // Row 4: time speed (Chaotic).
        // with the lock row locked too (Wyvern) its one line leaves room: no empty gap between the two notes
        int row4 = hasLock(t) ? ROW3 + 30 : ROW3 + 14;
        label(root, hasSpeed(t) ? "row.speed" : "row.speed.locked", 24, row4, 164);
        if (hasSpeed(t)) {
            for (int i = 0; i < RATES.length; i++) {
                int s = i;
                GuiButton b = radio(root, () -> Component.literal(RATE_LABELS[s]), () -> tile.speedIndex() == s,
                        () -> List.of(tr("speed"), Component.literal(RATE_LABELS[s] + "x").withStyle(ChatFormatting.GOLD),
                                tr(s == NORMAL_RATE ? "speed.normal.info" : s == 0 ? "speed.stop.info" : "speed.info",
                                        NumberFormat.shortNum(speedCost(tile.tuning(), s))).withStyle(ChatFormatting.GRAY),
                                tr("speed.crops").withStyle(ChatFormatting.DARK_GRAY)),
                        () -> setting(CelestialTile.SET_SPEED, s, tr("speed").append(": ").append(Component.literal(RATE_LABELS[s] + "x").withStyle(ChatFormatting.GOLD))));
                place(b, root, 24 + i * 23, row4 + 10, 22, 14);
            }
        }

        // Stats box (right) and status box (bottom).
        StatsBox stats = new StatsBox(root);
        stats.setTooltip(() -> List.of(tr("stats"), tr("stats.info").withStyle(ChatFormatting.GRAY), tr("stats.comparator").withStyle(ChatFormatting.GRAY)));
        place(stats, root, 191, ROW3, 102, 66);
        StatusBox status = new StatusBox(root);
        status.setTooltip(() -> List.of(tr("status"), tr("status.info").withStyle(ChatFormatting.GRAY)));
        place(status, root, 5, 163, 288, 38);

        // last: the Settings and Info windows lie over everything
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 170, SidePanel.TITLE + 12 + SidePanel.ROW + 4 + 12 + SidePanel.ROW + 4 + 12 + SidePanel.ROW + 4, this::show);
        SidePanel.heading(sb, 0, 0, 160, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.themeRow(TOOLKIT, sb, 0, 12, this::show);
        SidePanel.heading(sb, 0, 34, 160, tr("row.options"));
        place(toggle(sb, "notice", tile.notice::get, () -> setting(CelestialTile.SET_NOTICE, tile.notice.get() ? 0 : 1,
                onOff("notice", !tile.notice.get()))), sb, 0, 46, 28, 16);
        SidePanel.label(sb, 32, 50, tr("notice"));
        SidePanel.heading(sb, 0, 68, 160, Component.translatable("ui.draconicascension.side.permissions"));
        place(toggle(sb, "owner_only", tile.ownerOnly::get, () -> setting(CelestialTile.SET_OWNER_ONLY, tile.ownerOnly.get() ? 0 : 1,
                onOff("owner_only", !tile.ownerOnly.get()))), sb, 0, 80, 28, 16);
        SidePanel.label(sb, 32, 84, tr("owner_only"));
        GuiElement<?> ib = info.attach(TOOLKIT, root, 220, SidePanel.TITLE + 48, this::show);
        SidePanel.text(ib, 0, 0, 212, 44, () -> List.of(
                line("info.owner", Component.literal(tile.ownerName.get().isEmpty() ? "-" : tile.ownerName.get())),
                line("info.rule", tr("rule." + RULE_NAMES[tile.rule()].toLowerCase(java.util.Locale.ROOT))),
                line("info.weather", Component.literal(NumberFormat.shortNum(tile.tuning().weatherCost()[t]) + " / " + NumberFormat.shortNum(tile.tuning().stormCost()[t]) + " OP")),
                line("info.skip", tr("info.skip.value", tile.tuning().opPerSkippedTick()[t], tile.tuning().maxDays()[t]))), () -> Palette.BG.text());
    }

    /** "Label: value", gold and grey, for the Info window. */
    private static Component line(String label, Component value) {
        return tr(label).withStyle(ChatFormatting.GOLD).append(": ").append(value.copy().withStyle(ChatFormatting.GRAY));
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
        List<Component> tip = new ArrayList<>(List.of(tr(name), tr("days.info", tile.tuning().maxDays()[t]).withStyle(ChatFormatting.GRAY)));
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
        return tr(key).append(": ").append(tr(on ? "on" : "off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private void label(GuiElement<?> root, String key, int x, int y, int w) {
        TextBox l = new TextBox(root, () -> tr(key).getString(), DIM);
        l.setTooltip(() -> List.of(tr(key), tr(key + ".info").withStyle(ChatFormatting.GRAY)));
        place(l, root, x, y, w, 9);
    }

    private static GuiButton smallButton(GuiElement<?> root, String text, Supplier<List<Component>> tip, Runnable press) {
        return TOOLKIT.createFlat3DButton(root, () -> Component.literal(text)).setTooltip(tip).onPress(press);
    }

    /** On/off toggle: green when on, grey with a red corner when off. */
    private static GuiButton toggle(GuiElement<?> root, String key, Supplier<Boolean> state, Runnable press) {
        GuiButton b = TOOLKIT.createFlat3DButton(root, () -> tr(key + ".short"))
                .setTooltip(() -> List.of(tr(key), tr(state.get() ? "on" : "off").withStyle(state.get() ? ChatFormatting.GREEN : ChatFormatting.RED),
                        tr(key + ".info").withStyle(ChatFormatting.GRAY)))
                .onPress(press).setToggleMode(state);
        marks(b, state);
        return b;
    }

    /** Pick-one button: picked = green, others grey with a red corner. */
    private static GuiButton radio(GuiElement<?> root, Supplier<Component> text, Supplier<Boolean> picked, Supplier<List<Component>> tip, Runnable press) {
        GuiButton b = TOOLKIT.createFlat3DButton(root, text).setTooltip(() -> {
            List<Component> l = new ArrayList<>(tip.get());
            l.add(tr(picked.get() ? "picked" : "pick").withStyle(picked.get() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            return l;
        }).onPress(press).setToggleMode(picked);
        marks(b, picked);
        return b;
    }

    private static void marks(GuiButton b, Supplier<Boolean> on) {
        new GuiRectangle(b).fill(0x7040C040).setEnabled(on)
                .constrain(LEFT, relative(b.get(LEFT), 1)).constrain(TOP, relative(b.get(TOP), 1))
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1));
        new GuiRectangle(b).fill(0xFFD03030).setEnabled(() -> !on.get())
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1))
                .constrain(WIDTH, literal(3)).constrain(HEIGHT, literal(3));
    }

    /** 18 px action icon (DE's): blue while it runs, red corner when it can't run now (tooltip says why). */
    private void actionButton(GuiElement<?> root, int action, int x, int y) {
        GuiButton b = TOOLKIT.createIconButton(root, 18, DEGuiTextures.getter("celestial_manipulator/" + KEYS[action]));
        b.setTooltip(() -> tooltip(action)).setTooltipDelay(0)
                .onPress(() -> {
                    tile.sendPacketToServer(out -> out.writeByte(action), CelestialTile.PKT_ACTION);
                    sent(tr("sent", CelestialTile.label(action)));
                });
        place(b, root, x, y, 18, 18);
        new GuiRectangle(b).fill(0x7040A0FF).setEnabled(() -> tile.active.get() && tile.runAction.get() == action)
                .constrain(LEFT, relative(b.get(LEFT), 1)).constrain(TOP, relative(b.get(TOP), 1))
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1));
        new GuiRectangle(b).fill(0xFFD03030).setEnabled(() -> why(action) != null && !(tile.active.get() && tile.runAction.get() == action))
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1))
                .constrain(WIDTH, literal(4)).constrain(HEIGHT, literal(4));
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
        if (action == SKIP_DAYS) list.add(tr("skip_days", tile.pickedDays()).withStyle(ChatFormatting.GRAY));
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
        private final int colour;
        private final boolean centred;

        TextBox(@NotNull GuiParent<?> parent, Supplier<String> text, int colour) {
            this(parent, text, colour, false);
        }

        TextBox(@NotNull GuiParent<?> parent, Supplier<String> text, int colour, boolean centred) {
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
            if (ySize() > 10) r.borderRect(xMin(), yMin(), xSize(), ySize(), 1, BG, EDGE);
            double x = ySize() > 10 || centred ? xMin() + (xSize() - font.width(s)) / 2 : xMin();
            r.drawString(s, x, y, colour, false);
        }
    }

    /** Time, weather, stored OP, weather lock, time speed, cooldown. */
    private class StatsBox extends Panel {
        StatsBox(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize();
            r.borderRect(x, y, w, ySize(), 1, BG, EDGE);
            Font font = r.font();
            int tw = (int) w - 6;
            long time = tile.getLevel() == null ? 0 : tile.getLevel().getOverworldClockTime();
            String weather = tr(tile.raining.get() && tile.thundering.get() ? "word.storm" : tile.raining.get() ? "word.rain" : "word.clear").getString();
            r.drawString(fit(font, clock(time) + "  " + weather, tw), x + 3, y + 3, TEXT, false);
            r.drawString(fit(font, NumberFormat.shortNum(tile.opStorage.getOPStored()) + " OP", tw), x + 3, y + 13, GOLD, false);
            int t = tile.tier();
            int ls = tile.lockState.get(), ss = tile.speedState.get();
            // "Weather lock" in full (#122): one name on the screen, Jade and the guide
            String lock = hasLock(t) ? tr("stat.lock", tr("lock." + LOCK_KEYS[tile.lockIndex()])).getString() : tr("stat.lock.none").getString();
            r.drawString(fit(font, lock, tw), x + 3, y + 23, stateColour(ls), false);
            String sp = hasSpeed(t) ? tr("stat.speed", RATE_LABELS[tile.speedIndex()] + "x").getString()
                    : tr("stat.world_speed", RATE_LABELS[rateIndex(tile.worldRate.get())] + "x").getString();
            r.drawString(fit(font, sp, tw), x + 3, y + 33, hasSpeed(t) ? stateColour(ss) : DIM, false);
            int cd = tile.cooldown.get();
            // a running skip shows here (and in the status box and Jade), not on the comparator (#122)
            String ready = tile.active.get() ? tr("stat.running").getString()
                    : cd > 0 ? tr("stat.cooldown", NumberFormat.duration(cd)).getString() : tr("stat.ready").getString();
            r.drawString(fit(font, ready, tw), x + 3, y + 43, tile.active.get() ? AQUA : cd > 0 ? GOLD : GREEN, false);
            r.drawString(fit(font, tr("stat.comparator", tile.comparator()).getString(), tw), x + 3, y + 53, DIM, false);
        }

        private int stateColour(int s) {
            return switch (s) {
                case CelestialTile.ST_ON -> GREEN;
                case CelestialTile.ST_NO_POWER, CelestialTile.ST_HELD, CelestialTile.ST_DISABLED -> RED;
                case CelestialTile.ST_CYCLE_OFF -> GOLD;
                default -> DIM;
            };
        }
    }

    /** A click's message, then the server's reply (8 s), else a summary; a second line says what holds the lock / speed. */
    private class StatusBox extends Panel {
        StatusBox(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize();
            r.borderRect(x, y, w, ySize(), 1, BG, EDGE);
            Font font = r.font();
            int tw = (int) w - 6;
            long now = System.currentTimeMillis();
            int seq = tile.statusSeq.get();
            if (seq != lastSeq) {
                if (lastSeq != -1) serverUntil = now + 8000;
                lastSeq = seq;
            }
            Component main;
            int colour = TEXT;
            boolean answered = seqAtClick != -1 && seq != seqAtClick;
            if (tile.status.get() != null && now < serverUntil && (answered || flash == null || now >= flashUntil)) {
                main = tile.status.get();
            } else if (flash != null && now < flashUntil) {
                main = flash.get();
            } else {
                main = tr("ready", tile.ownerName.get().isEmpty() ? "-" : tile.ownerName.get());
                colour = DIM;
            }
            List<String> lines = wrap(font, main.getString(), tw);
            for (int i = 0; i < Math.min(2, lines.size()); i++) r.drawString(lines.get(i), x + 3, y + 3 + i * 10, colour, false);
            StatusState state = stateOf();
            // state only (#101): the toggles' summary line went, the buttons show them
            // #102: a coloured state line starts with the state's icon
            r.drawString(fit(font, state == null ? stateLine() : dev.restjack.draconicascension.ui.StatusBox.prefixed(stateLine(), state), tw), x + 3, y + 25,
                    state == null ? DIM : dev.restjack.draconicascension.ui.StatusBox.argb(state), false);
        }

        /** #101: what holds the lock / speed back, as a status colour; null when nothing does (the hint line stays grey). */
        private StatusState stateOf() {
            int ls = tile.lockState.get(), ss = tile.speedState.get();
            if (ls == CelestialTile.ST_HELD || ss == CelestialTile.ST_HELD) return StatusState.WAITING;
            if (ls == CelestialTile.ST_NO_POWER || ss == CelestialTile.ST_NO_POWER || ss == CelestialTile.ST_CYCLE_OFF
                    || ls == CelestialTile.ST_DISABLED || ss == CelestialTile.ST_DISABLED) return StatusState.STOPPED;
            return null;
        }

        private String stateLine() {
            int ls = tile.lockState.get(), ss = tile.speedState.get();
            if (ls == CelestialTile.ST_HELD || ss == CelestialTile.ST_HELD) return tr("held", tile.heldBy.get().replace('|', ' ')).getString();
            if (ls == CelestialTile.ST_NO_POWER || ss == CelestialTile.ST_NO_POWER) return tr("no_power").getString();
            if (ss == CelestialTile.ST_CYCLE_OFF) return tr("cycle_off").getString();
            if (ls == CelestialTile.ST_DISABLED || ss == CelestialTile.ST_DISABLED) return tr("disabled").getString();
            return tr("hint").getString();
        }

        private List<String> wrap(Font font, String s, int w) {
            List<String> out = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String word : s.split(" ")) {
                String next = line.isEmpty() ? word : line + " " + word;
                if (font.width(next) > w && !line.isEmpty()) {
                    out.add(line.toString());
                    line = new StringBuilder(word);
                } else line = new StringBuilder(next);
            }
            if (!line.isEmpty()) out.add(line.toString());
            if (out.size() > 2) out.set(1, fit(font, out.get(1) + " " + String.join(" ", out.subList(2, out.size())), w));
            for (int i = 0; i < out.size(); i++) out.set(i, fit(font, out.get(i), w));
            return out;
        }
    }

    public static class Screen extends ModularGuiContainer<CelestialMenu> {
        public Screen(CelestialMenu menu, Inventory inv, Component title) {
            super(menu, inv, new CelestialScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}

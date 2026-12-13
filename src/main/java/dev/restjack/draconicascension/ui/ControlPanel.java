package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * The shared Control panel (#482), opened by the Control side tab ({@link SideButtons#control}). The block's modes as list
 * rows (icon and word, the picked row lavender with the green bar and a tick; a block's own modes, Pulse or the
 * Celestial Manipulator's, are more rows), then the soft status box (the state: Running / Waiting for redstone / Off,
 * then why) and the signal row (a lamp, "Signal", a 15-cell bar and the number). It sits beside the side column, under
 * the title band. Keys while it is open: 1-9 pick a row, Esc closes it (then the screen).
 * <p>
 * The modes, words and saved ints are {@link RedstoneControl}'s. A pick is sent as one step of the block's own redstone
 * message ({@link RedstoneControl#delta}), so the saved int and the server's checks stay as they were on each block.
 * Build: {@link #create}, {@link SideButtons#control} in the side column, then {@link #attach} after the screen's own parts
 * and before the Settings and Info windows. Client only, Brandon's Core screens.
 */
public final class ControlPanel {
    /** Width, one row, the inner margin. */
    public static final int W = 137, ROW = 16, PAD = 5;
    /** The list's top (under the title band), the status box and the signal row's heights. */
    public static final int LIST_Y = SidePanel.TITLE, STATUS_H = StatusBox.TWO_LINES, SIGNAL_H = 7;
    /** The signal bar: 15 cells of 2 px with 1 px between. */
    public static final int CELLS = 15, CELL_W = 2, BAR_W = CELLS * (CELL_W + 1) - 1;

    private static final String P = RedstoneControl.CONTROL;

    private final RedstoneControl control;
    private final IntSupplier code, signal;
    private final IntConsumer step;
    private Supplier<List<Component>> info = List::of;
    private Consumer<Component> say = c -> {};
    private boolean open;
    private GuiElement<?> root;
    /** The panel's right edge and top, from the window's left and top. */
    private int right, top;

    private ControlPanel(RedstoneControl control, IntSupplier code, IntConsumer step, IntSupplier signal) {
        this.control = control;
        this.code = code;
        this.step = step;
        this.signal = signal;
    }

    /**
     * A panel for a block with {@code control}'s modes: {@code code} is its saved int now, {@code step} sends the block's
     * own step message (1 = next, -1 = back, or more steps for a pick), {@code signal} the redstone signal it gets now
     * (0-15, {@link #signalAt}).
     */
    public static ControlPanel create(RedstoneControl control, IntSupplier code, IntConsumer step, IntSupplier signal) {
        return new ControlPanel(control, code, step, signal);
    }

    /** The block's own note lines (grey) in the tab's tooltip ("When off, it burns nothing"). */
    public ControlPanel info(Supplier<List<Component>> lines) {
        this.info = lines;
        return this;
    }

    /** The redstone signal (0-15) a block at {@code pos} gets now, read from the client's world. */
    public static int signalAt(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        return level == null || pos == null ? 0 : Math.max(0, Math.min(15, level.getBestNeighborSignal(pos)));
    }

    /** Dev screen export only: the next panel {@link #attach}ed opens at once. */
    private static boolean exportOpen;

    /** Dev screen export only: {@code make}, but the screen it builds opens its Control panel. */
    public static <T> Supplier<T> exportOpen(Supplier<T> make) {
        return () -> {
            exportOpen = true;
            return make.get();
        };
    }

    /** The panel's height for {@code rows} mode rows. */
    public static int height(int rows) {
        return LIST_Y + rows * ROW + 2 + 4 + STATUS_H + 5 + SIGNAL_H + PAD;
    }

    public RedstoneControl control() {
        return control;
    }

    private int code() {
        return control.load(code.getAsInt());
    }

    private int signal() {
        return Math.max(0, Math.min(15, signal.getAsInt()));
    }

    public boolean isOpen() {
        return open;
    }

    /** Opens or closes the panel (the tab's left click) and says so on the status line. */
    public void toggle() {
        open = !open;
        say.accept(Component.translatable("ui.draconicascension.side." + (open ? "opened" : "closed"), Component.translatable(P)));
    }

    public void close() {
        if (!open) return;
        open = false;
        say.accept(Component.translatable("ui.draconicascension.side.closed", Component.translatable(P)));
    }

    /** The tab's right click: {@code d} steps (1 next, -1 back) without opening the panel. */
    public void stepMode(int d) {
        step.accept(d);
    }

    /** Picks the mode saved as {@code target} (a row click or a number key). */
    public void pick(int target) {
        if (target < 0) return;
        int d = control.delta(code(), target);
        if (d != 0) step.accept(d);
    }

    /** The tab's icon: the mode's Control icon (#482: power sign, lit torch, unlit torch, crossed power sign). */
    public Material tabIcon() {
        return FieldCrystalClient.TEX.get(RedstoneControl.tabIcon(control.choice(code())));
    }

    /** The tab is red only while the control is what stops the block (waiting for redstone). */
    public boolean red() {
        return control.red(code(), signal());
    }

    /** The state line, in its colour with its icon: "Running", "Waiting for redstone", "Off". */
    public MutableComponent stateLine() {
        RedstoneControl.State s = control.state(code(), signal());
        return StatusBox.paint(Component.translatable(s.key()), s.status);
    }

    /**
     * The block's status line while the control stops it: "Off (Always off)" (red) or "Waiting for redstone (needs a
     * signal)" (amber); null while the control lets it run (keep the block's own line).
     */
    public static @org.jetbrains.annotations.Nullable MutableComponent idleLine(RedstoneControl control, int code, int signal) {
        String k = control.idleKey(code, signal);
        return k == null ? null : StatusBox.paint(Component.translatable(k), control.state(code, signal).status);
    }

    /**
     * #488: {@link #idleLine(RedstoneControl, int, int)} for this panel's block, from the same mode and signal as the tab
     * and the panel. A screen's status line asks this first, so it never says Running while the tab is red.
     */
    public @org.jetbrains.annotations.Nullable MutableComponent idleLine() {
        return idleLine(control, code(), signal());
    }

    /** #487: the colour of {@link #idleLine()}: red for Off, amber for Waiting for redstone (green while it may run). */
    public StatusState idleState() {
        return control.state(code(), signal()).status;
    }

    /** #488: true when the control stops the block now (Off or Waiting for redstone), as the tab and the panel show it. */
    public boolean stops() {
        return control.stops(code(), signal());
    }

    /** Why: "Needs a signal", "Set to Always off". */
    public Component reason() {
        return Component.translatable(control.reasonKey(code(), signal()));
    }

    /** The tab's tooltip: "Control", the mode (gold), the state, the block's own lines, then the key hints. */
    public List<Component> tabTip() {
        List<Component> t = new ArrayList<>();
        t.add(Component.translatable(P));
        t.add(RedstoneButton.word(control.choice(code())).withStyle(ChatFormatting.GOLD));
        t.add(stateLine());
        for (Component c : info.get()) t.add(c.copy().withStyle(ChatFormatting.GRAY));
        t.addAll(ScreenKit.hints(KeyHints.of().click("ui.draconicascension.control.hint.open").rightClick(KeyHints.NEXT).shiftRightClick(KeyHints.BACK)));
        return t;
    }

    /** A mode row's tooltip: its word, its info line (Pulse, a block's own mode), then the number keys. */
    private List<Component> rowTip(RedstoneControl.Choice c) {
        List<Component> t = new ArrayList<>();
        t.add(RedstoneButton.word(c));
        if (c == RedstoneControl.Mode.PULSE) t.add(Component.translatable(RedstoneControl.PULSE_INFO).withStyle(ChatFormatting.GRAY));
        if (c instanceof RedstoneControl.Extra e && e.info() != null) t.add(Component.translatable(e.info()).withStyle(ChatFormatting.GRAY));
        t.add(Component.translatable(P + ".mode.info").withStyle(ChatFormatting.GRAY));
        t.add(keysLine());
        return t;
    }

    /** "Keys: 1 to 4 pick a mode, Esc closes the panel" (the panel's info, #482). */
    private Component keysLine() {
        return Component.translatable(P + ".keys", control.choices().size()).withStyle(ChatFormatting.GRAY);
    }

    /** Where it goes: called by {@link SideButtons#control}; {@code right} is the panel's right edge from the window's left. */
    void place(GuiElement<?> root, int right, int top) {
        this.root = root;
        this.right = right;
        this.top = top;
    }

    /**
     * Builds the panel (hidden until the tab opens it). Call after the screen's own parts and before the Settings and
     * Info windows, so it lies over the page and they lie over it. {@code say}: the screen's status line.
     */
    public void attach(Consumer<Component> say) {
        if (root == null) throw new IllegalStateException("ControlPanel.attach before SideButtons.control");
        this.say = say;
        if (exportOpen) {
            exportOpen = false;
            open = true;
        }
        List<RedstoneControl.Choice> rows = control.choices();
        int h = height(rows.size());
        GuiElement<?> win = new Frame(root);
        win.setOpaque(true);
        win.setEnabled(() -> open);
        win.constrain(LEFT, dynamic(() -> root.xMin() + right - W)).constrain(TOP, dynamic(() -> root.yMin() + top))
                .constrain(WIDTH, literal(W)).constrain(HEIGHT, literal(h));
        new GuiText(win, () -> Component.translatable(P)).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .constrain(LEFT, relative(win.get(LEFT), 5)).constrain(TOP, relative(win.get(TOP), 4))
                .constrain(WIDTH, literal(W - 24)).constrain(HEIGHT, literal(9));
        GuiButton x = FlatButton.close(win).setTooltip(() -> List.of(Component.translatable("ui.draconicascension.side.close"))).onPress(this::close);
        x.constrain(RIGHT, relative(win.get(RIGHT), -3)).constrain(TOP, relative(win.get(TOP), 3))
                .constrain(WIDTH, literal(10)).constrain(HEIGHT, literal(10));

        int lw = W - 2 * PAD;
        place(FlatButton.box(win), win, PAD, LIST_Y, lw, rows.size() * ROW + 2);
        for (int i = 0; i < rows.size(); i++) {
            RedstoneControl.Choice c = rows.get(i);
            int target = control.code(c);
            Supplier<Material> icon = c.sprite() == null ? null : () -> FieldCrystalClient.TEX.get(c.sprite());
            GuiButton b = FlatRow.iconRow(win, icon, () -> RedstoneButton.word(c), () -> code() == target)
                    .setTooltip(() -> rowTip(c)).onPress(() -> pick(target));
            place(b, win, PAD + 1, LIST_Y + 1 + i * ROW, lw - 2, ROW);
        }
        int y = LIST_Y + rows.size() * ROW + 2 + 4;
        place(SoftStatus.create(win, this::stateLine, this::reason), win, PAD, y, lw, STATUS_H);
        y += STATUS_H + 5;
        place(new SignalRow(win, this::signal).setTooltip(() -> List.of(Component.translatable(P + ".signal"),
                Component.translatable(P + ".signal.info").withStyle(ChatFormatting.GRAY))), win, PAD, y, lw, SIGNAL_H + 1);
        place(new Keys(win), win, 0, 0, 0, 0);
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    /** The lamp's colour: dark at 0, redstone red getting brighter with the strength. */
    static int lampColour(int signal, boolean dark) {
        if (signal <= 0) return dark ? 0xFF4A3A36 : 0xFF6A5550;
        return SoftTint.mix(0xFF8C1A10, 0xFFFF3A20, signal / 15.0) | 0xFF000000;
    }

    /** A cell of the signal bar: lit cells red (brighter to the right), the rest the track colour. */
    static int cellColour(int i, int signal, boolean dark) {
        if (i < signal) return SoftTint.mix(0xFFB02010, 0xFFFF4A2A, i / 14.0) | 0xFF000000;
        return dark ? 0xFF22242C : 0xFFC9CCDA;
    }

    /** The number's colour: the house value blue (light) or cyan (dark). */
    static int valueColour(boolean dark) {
        return dark ? 0xFF55FFFF : 0xFF0000AA;
    }

    /** The flat frame: title band as on the Settings and Info windows. */
    private static final class Frame extends GuiElement<Frame> implements BackgroundRender {
        Frame(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            FlatButton.frame(r, xMin(), yMin(), xSize(), ySize(), 16);
        }
    }

    /** The lamp, "Signal", the 15-cell bar and the number on the right. */
    private static final class SignalRow extends GuiElement<SignalRow> implements BackgroundRender {
        private static final String[] LAMP = {"..###..", ".#####.", "#######", "#######", "#######", ".#####.", "..###.."};
        private final IntSupplier signal;

        SignalRow(@NotNull GuiParent<?> parent, IntSupplier signal) {
            super(parent);
            this.signal = signal;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            boolean dark = BCConfig.darkMode;
            int s = signal.getAsInt();
            double x = xMin(), y = yMin();
            int c = lampColour(s, dark), rim = dark ? 0xFF1C1C22 : 0xFF3A2E2C;
            for (int j = 0; j < 7; j++)
                for (int i = 0; i < 7; i++) {
                    if (LAMP[j].charAt(i) != '#') continue;
                    boolean edge = j == 0 || j == 6 || i == 0 || i == 6 || (i == 1 || i == 5) && (j == 1 || j == 5);
                    r.rect(x + i, y + j, 1, 1, edge ? rim : c);
                }
            if (s > 0) r.rect(x + 2, y + 2, 1, 1, SoftTint.mix(c, 0xFFFFE0A0, 0.7) | 0xFF000000);
            var f = r.font();
            String word = Component.translatable(P + ".signal").getString();
            r.drawString(word, x + 11, y, dark ? 0xFF909090 : 0xFF505050, false);
            double bx = x + 11 + f.width(word) + 5;
            for (int i = 0; i < CELLS; i++) r.rect(bx + i * (CELL_W + 1), y + 1, CELL_W, 5, cellColour(i, s, dark));
            String v = Integer.toString(s);
            r.drawString(v, xMax() - f.width(v), y, valueColour(dark), false);
        }
    }

    /** Keys while the panel is open: Esc closes it (the screen stays), 1-9 pick a row. */
    private final class Keys extends GuiElement<Keys> {
        Keys(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public boolean keyPressed(int key, int scancode, int modifiers) {
            if (!open) return false;
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                close();
                return true;
            }
            int n = key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9 ? key - GLFW.GLFW_KEY_0
                    : key >= GLFW.GLFW_KEY_KP_1 && key <= GLFW.GLFW_KEY_KP_9 ? key - GLFW.GLFW_KEY_KP_0 : -1;
            int target = control.byKey(n);
            if (target < 0) return false;
            pick(target);
            return true;
        }
    }
}

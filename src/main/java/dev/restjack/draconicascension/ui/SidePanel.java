package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * The Settings or Info window (#86) of a screen without pages: opened by the {@link SideButtons} gear or "i", it lies
 * over the screen (a dim cover closes it on a click, like {@link SidesPopup}). Settings and Info of one screen are
 * {@link #pair paired}: opening one closes the other. Build: {@link #create} early (the side buttons need it), then
 * {@link #attach} last in the build and add the content to the body it returns. Parts every Settings window shares:
 * {@link #themeRow}, {@link #toggleRow}; Info text: {@link #text}. Client only, Brandon's Core screens.
 */
public final class SidePanel {
    private static final String P = "ui.draconicascension.side.";
    /** Height of one row (a 16 px button and its name), and the title band. */
    public static final int ROW = 18, TITLE = 18;

    /** Dev screen export only: the window ("settings" / "info") the next built screen opens with. */
    private static String exportOpen;

    /** Dev screen export only: {@code make}, but the screen it builds opens its {@code window} ("settings" / "info"). */
    public static <T> Supplier<T> exportOpen(String window, Supplier<T> make) {
        return () -> {
            exportOpen = window;
            return make.get();
        };
    }

    private final String nameKey;
    private boolean open;
    private SidePanel other;
    private Consumer<Component> say = c -> {};
    /** #197: the flat frame and close X (Weave screens first). */
    private boolean flat;

    private SidePanel(String nameKey) {
        this.nameKey = nameKey;
    }

    /** A window called {@code ui.draconicascension.side.<name>} ("settings" or "info"). */
    public static SidePanel create(String name) {
        return new SidePanel(P + name);
    }

    /** Draws this window in the flat style (#197). */
    public SidePanel flat(boolean flat) {
        this.flat = flat;
        return this;
    }

    /** Settings and Info of one screen: opening one closes the other. */
    public static void pair(SidePanel a, SidePanel b) {
        a.other = b;
        b.other = a;
    }

    public boolean isOpen() {
        return open;
    }

    /** Opens or closes the window and says so on the screen's status line. */
    public void toggle() {
        open = !open;
        if (open && other != null) other.open = false;
        say.accept(Component.translatable(P + (open ? "opened" : "closed"), Component.translatable(nameKey)));
    }

    private void close() {
        open = false;
        say.accept(Component.translatable(P + "closed", Component.translatable(nameKey)));
    }

    /**
     * Adds the cover and a {@code w} x {@code h} window (title band included) centred on {@code root}; returns its
     * body (4 px inside, under the title) for the content. Call last in the build, so the window lies over everything.
     */
    public GuiElement<?> attach(GuiToolkit tk, GuiElement<?> root, int w, int h, Consumer<Component> say) {
        return attach(tk, root, w, () -> h, say);
    }

    /**
     * #204 / #210: as {@link #attach(GuiToolkit, GuiElement, int, int, Consumer)}, the height asked each frame (an Info
     * window sized to its text with {@link #textHeight}); never taller than {@code root}.
     */
    public GuiElement<?> attach(GuiToolkit tk, GuiElement<?> root, int w, java.util.function.IntSupplier height, Consumer<Component> say) {
        java.util.function.IntSupplier hs = () -> (int) Math.min(height.getAsInt(), root.ySize());
        this.say = say;
        if (exportOpen != null && nameKey.equals(P + exportOpen)) {
            open = true;
            exportOpen = null;
        }
        Shade shade = new Shade(root, this::close);
        shade.setOpaque(true).setEnabled(() -> open);
        Constraints.bind(shade, root);

        GuiElement<?> win = flat ? new FlatFrame(root) : new GuiRectangle(root)
                .shadedRect(Palette.BG::accentLight, Palette.BG::accentDark, Palette.BG::fill);
        win.setOpaque(true);
        win.setEnabled(() -> open);
        win.constrain(LEFT, dynamic(() -> root.xMin() + Math.round((root.xSize() - w) / 2)))
                .constrain(TOP, dynamic(() -> root.yMin() + Math.round((root.ySize() - hs.getAsInt()) / 2)))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, dynamic(() -> (double) hs.getAsInt()));
        new GuiText(win, () -> Component.translatable(nameKey)).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .constrain(LEFT, relative(win.get(LEFT), 5)).constrain(TOP, relative(win.get(TOP), 4))
                .constrain(WIDTH, literal(w - 24)).constrain(HEIGHT, literal(9));
        GuiButton x = (flat ? FlatButton.close(win) : tk.createFlat3DButton(win, () -> UiFont.pixel("x")))
                .setTooltip(() -> List.of(Component.translatable(P + "close"))).onPress(this::close);
        x.constrain(RIGHT, relative(win.get(RIGHT), -3)).constrain(TOP, relative(win.get(TOP), 3))
                .constrain(WIDTH, literal(10)).constrain(HEIGHT, literal(10));

        GuiElement<?> body = new GuiRectangle(win);
        body.constrain(LEFT, relative(win.get(LEFT), 4)).constrain(TOP, relative(win.get(TOP), TITLE))
                .constrain(RIGHT, relative(win.get(RIGHT), -4)).constrain(BOTTOM, relative(win.get(BOTTOM), -4));
        return body;
    }

    // ------------------------------------------------------------------------------------------ shared parts

    /** A small heading ("Look", "Permissions") at (x, y). */
    public static void heading(GuiElement<?> body, double x, double y, double w, Component text) {
        place(new GuiText(body, () -> text).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT), body, x, y, w, 9);
    }

    /** #199: a heading with a thin line under it (flat Settings windows). */
    public static void flatHeading(GuiElement<?> body, double x, double y, double w, Component text) {
        heading(body, x, y, w, text);
        place(new GuiRectangle(body).fill(FlatButton::divider), body, x, y + 10, w, 1);
    }

    /** #199: the light / dark row as a flat button with the HD half-moon icon. */
    public static void flatThemeRow(GuiElement<?> body, double x, double y, Consumer<Component> say) {
        Supplier<Component> next = () -> Component.translatable(BCConfig.darkMode ? "screen.draconicascension.theme.light" : "screen.draconicascension.theme.dark");
        GuiButton b = FlatButton.icon(body, () -> FlatButton.hdSprite("theme"))
                .setTooltip(() -> List.of(Component.translatable(P + "theme"), next.get().copy().withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    say.accept(next.get());
                    BCConfig.modifyClientProperty("darkMode", e -> e.setBoolean(!BCConfig.darkMode));
                });
        place(b, body, x, y, 16, 16);
        label(body, x + 20, y + 4, Component.translatable(P + "theme"));
    }

    /** The light / dark theme row every Settings window has: one theme for every screen (Brandon's Core's). */
    public static void themeRow(GuiToolkit tk, GuiElement<?> body, double x, double y, Consumer<Component> say) {
        Supplier<Component> next = () -> Component.translatable(BCConfig.darkMode ? "screen.draconicascension.theme.light" : "screen.draconicascension.theme.dark");
        GuiButton b = tk.createFlat3DButton(body, null)
                .setTooltip(() -> List.of(Component.translatable(P + "theme"), next.get().copy().withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    say.accept(next.get());
                    BCConfig.modifyClientProperty("darkMode", e -> e.setBoolean(!BCConfig.darkMode));
                });
        place(b, body, x, y, 16, 16);
        Constraints.bind(new GuiTexture(b, BCGuiTextures.themedGetter("theme")), b, 2);
        label(body, x + 20, y + 4, Component.translatable(P + "theme"));
    }

    /**
     * A switch row: the house toggle (green with the icon when on, dimmed with a red corner when off) and its name.
     * {@code tip}: the switch's tooltip.
     */
    public static GuiButton toggleRow(GuiToolkit tk, GuiElement<?> body, double x, double y, Supplier<Material> icon, Supplier<Boolean> on,
                                      Runnable click, Component name, Supplier<List<Component>> tip) {
        GuiButton b = tk.createFlat3DButton(body, null).onPress(click).setToggleMode(on).setTooltip(tip);
        place(b, body, x, y, 16, 16);
        UiIcons.Client.toggleLook(b, on, () -> Constraints.bind(new GuiTexture(b, icon), b));
        label(body, x + 20, y + 4, name);
        return b;
    }

    /**
     * #204: the Info window sized to its text in the screen's font (both fonts: it is measured every frame), never cut:
     * at least {@code minH} px of text room, at most what the screen's height leaves. Call last in the build, like
     * {@link #attach}; {@code w} is the window's width, the text gets {@code w - 8}.
     */
    public GuiElement<?> info(GuiToolkit tk, GuiElement<?> root, int w, int minH, Supplier<List<Component>> lines, IntSupplier colour,
                              Consumer<Component> say) {
        GuiElement<?> body = attach(tk, root, w, () -> TITLE + 4 + fitHeight(lines.get(), w - 8, minH), say);
        Lines text = new Lines(body, lines, colour);
        Constraints.bind(text, body);
        return body;
    }

    /** #204: the text room an Info window needs for {@code lines} at {@code w} px, from {@code minH} up to what the screen leaves. */
    public static int fitHeight(List<Component> lines, int w, int minH) {
        int need = textHeight(UiFont.current(), lines, w);
        int screen = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledHeight();
        return Math.max(minH, Math.min(need, screen - TITLE - 12));
    }

    /** #204: the height {@link #text} takes for {@code lines} at {@code w} px in {@code font}: 10 px a line, the gaps between paragraphs. */
    public static int textHeight(net.minecraft.client.gui.Font font, List<Component> lines, int w) {
        int y = 0, gap = 0;
        for (Component c : lines) {
            y += gap + 10 * Math.max(1, font.split(c, w).size());
            gap = c.getStyle().isBold() ? 1 : 3;
        }
        return y;
    }

    /**
     * #211: a switch row for flat Settings windows: the flat on / off switch and its name (the flat look's
     * {@link #toggleRow}). {@code tip}: the switch's tooltip.
     */
    public static GuiButton flatToggleRow(GuiElement<?> body, double x, double y, Supplier<Boolean> on, Runnable click, Component name,
                                          Supplier<List<Component>> tip) {
        GuiButton b = FlatButton.switchButton(body).onPress(click).setToggleMode(on).setTooltip(tip);
        place(b, body, x, y + 3, FlatButton.SWITCH_W, FlatButton.SWITCH_H);
        label(body, x + FlatButton.SWITCH_W + 4, y + 4, name);
        return b;
    }

    /**
     * #210: a switch row in the flat look: a 16 px flat icon button, the picked blue while {@code on}, and its name.
     */
    public static GuiButton flatToggleRow(GuiElement<?> body, double x, double y, Supplier<Material> icon, Supplier<Boolean> on,
                                          Runnable click, Component name, Supplier<List<Component>> tip) {
        GuiButton b = FlatButton.icon(body, icon).onPress(click).setToggleMode(on).setTooltip(tip);
        place(b, body, x, y, 16, 16);
        label(body, x + 20, y + 4, name);
        return b;
    }

    /**
     * #204: the height {@link #text} needs for {@code lines} in {@code w} px with the screen's font (the same steps it
     * draws with: 10 px a row, 3 px after a paragraph, 1 after a bold heading).
     */
    public static int textHeight(List<Component> lines, int w) {
        net.minecraft.client.gui.Font f = UiFont.current();
        int[] rows = new int[lines.size()];
        boolean[] bold = new boolean[lines.size()];
        for (int i = 0; i < rows.length; i++) {
            rows[i] = f.split(lines.get(i), w).size();
            bold[i] = lines.get(i).getStyle().isBold();
        }
        return InfoHeight.text(rows, bold);
    }

    /**
     * #204: an Info window that grows with its text: the window's height for {@code lines} {@code w} px wide (the title
     * band and the 4 px edge included), at least {@code min}. Use with the IntSupplier {@link #attach}.
     */
    public static int windowHeight(List<Component> lines, int w, int min) {
        return InfoHeight.window(TITLE, textHeight(lines, w), min);
    }

    /** #204: {@link #text} filling the whole body (the window sized with {@link #windowHeight}). */
    public static void textFill(GuiElement<?> body, Supplier<List<Component>> lines, IntSupplier colour) {
        Constraints.bind(new Lines(body, lines, colour), body);
    }

    /** Wrapped lines at full size (never shrunk), each in its own colour; {@code h} is the room it may take. */
    public static void text(GuiElement<?> body, double x, double y, double w, double h, Supplier<List<Component>> lines, IntSupplier colour) {
        place(new Lines(body, lines, colour), body, x, y, w, h);
    }

    /**
     * A row's name, left of nothing, 9 px high (put it 4 px under a 16 px button's top). It trims at the window's own
     * right edge (#176; it used to trim at a fixed 200 px, past the edge of narrower windows).
     */
    public static void label(GuiElement<?> body, double x, double y, Component text) {
        GuiText t = place(new GuiText(body, () -> text).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true), body, x, y, 200, 9);
        t.constrain(WIDTH, dynamic(() -> Math.max(0, body.xSize() - x)));
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    /** Wrapped text lines; a line's own colour (a styled Component) wins over {@code colour}. */
    private static final class Lines extends GuiElement<Lines> implements BackgroundRender {
        private final Supplier<List<Component>> lines;
        private final IntSupplier colour;

        Lines(@NotNull GuiParent<?> parent, Supplier<List<Component>> lines, IntSupplier colour) {
            super(parent);
            this.lines = lines;
            this.colour = colour;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double y = yMin();
            for (Component c : lines.get()) {
                // #111: tooltip lines come grey (made for the dark tooltip); on the panel they take its own colour
                var col = c.getStyle().getColor();
                if (col != null && (col.getValue() == 0xAAAAAA || col.getValue() == 0x555555)) c = c.copy().withStyle(st -> st.withColor((net.minecraft.network.chat.TextColor) null));
                for (FormattedCharSequence part : r.font().split(c, (int) xSize())) {
                    if (y + 9 > yMax()) return;
                    r.drawString(part, xMin(), y, colour.getAsInt(), false);
                    y += 10;
                }
                y += c.getStyle().isBold() ? 1 : 3; // #203: a heading sits close to its paragraph
            }
        }
    }

    /** The flat frame (#197): title band 16 px. */
    private static final class FlatFrame extends GuiElement<FlatFrame> implements BackgroundRender {
        FlatFrame(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            FlatButton.frame(r, xMin(), yMin(), xSize(), ySize(), 16);
        }
    }

    /** The dim cover: eats clicks and hovers under the window, closes it on a click. */
    private static final class Shade extends GuiElement<Shade> implements BackgroundRender {
        private final Runnable onClick;

        Shade(@NotNull GuiParent<?> parent, Runnable onClick) {
            super(parent);
            this.onClick = onClick;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            r.rect(xMin(), yMin(), xSize(), ySize(), 0x90000000);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!isMouseOver()) return false;
            onClick.run();
            return true;
        }
    }
}

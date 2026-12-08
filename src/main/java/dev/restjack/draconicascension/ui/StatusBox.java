package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import dev.restjack.draconicascension.ScreenKit;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

/**
 * Status box (#101): the box at the bottom of a screen. It shows the state only, in the state's colour ({@link StatusState}:
 * green = working, amber = waiting, red = stopped); for 2 s after a click its top line shows what the click did instead
 * ({@link #say}). One screen keeps one instance. STYLE-GUIDE section 1, "Status box".
 * <p>
 * Brandon's Core screens draw their box with their own elements and colour the state line with {@link #paint}, so every
 * screen uses the same colours. Client only.
 */
public final class StatusBox {
    /** How long a click's message stays on the top line. */
    public static final long FLASH_MS = 2000;
    /** Box height with one or two lines of text. */
    public static final int ONE_LINE = 14, TWO_LINES = 24;

    private @Nullable Component flash;
    private long flashUntil;
    private int x, y, w, h;

    /** Shows a click's message on the top line for {@link #FLASH_MS}. */
    public void say(Component message) {
        flash = message;
        flashUntil = System.currentTimeMillis() + FLASH_MS;
    }

    /** The state's text colour on the current theme (0xRRGGBB). */
    public static int colour(StatusState state) {
        return state.colour(BCConfig.darkMode);
    }

    /** A copy of a status line in its state's colour. */
    public static MutableComponent paint(Component line, StatusState state) {
        return line.copy().withColor(colour(state));
    }

    /** A {@link StatusLine}'s words in its state's colour. */
    public static MutableComponent text(StatusLine line) {
        return paint(Component.translatable(line.key(), line.argArray()), line.state());
    }

    /** Tells the player the screen has no data yet ({@link ScreenKit#loading()}). */
    public void loading() {
        say(ScreenKit.loading());
    }

    /** The top line now: the last click's message while it lasts, else the state. */
    public Component top(Component state) {
        return flash != null && System.currentTimeMillis() < flashUntil ? flash : state;
    }

    /** Draws the box with one line ({@code second} null) or two; long lines are trimmed (show the full text in a tooltip when {@link #hovered}). */
    public void draw(GuiGraphicsExtractor g, Font font, int x, int y, int w, Component state, @Nullable Component second) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = second == null ? ONE_LINE : TWO_LINES;
        Panel.subBox(g, x, y, w, h);
        Component top = top(state);
        int colour = top.getStyle().getColor() == null ? Palette.SubItem.text() : 0xFF000000 | top.getStyle().getColor().getValue();
        g.text(font, Texts.trim(font, top.getString(), w - 6), x + 3, y + 3, colour, false);
        if (second != null) g.text(font, Texts.trim(font, second.getString(), w - 6), x + 3, y + 13, Palette.SubItem.text(), false);
    }

    /** As {@link #draw(GuiGraphicsExtractor, Font, int, int, int, Component, Component)}, the state line in its state's colour. */
    public void draw(GuiGraphicsExtractor g, Font font, int x, int y, int w, StatusState kind, Component state, @Nullable Component second) {
        draw(g, font, x, y, w, paint(state, kind), second);
    }

    /** Is the mouse over the box as last drawn. */
    public boolean hovered(double mouseX, double mouseY) {
        return w > 0 && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }
}

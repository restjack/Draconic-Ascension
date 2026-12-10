package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import dev.restjack.draconicascension.ScreenKit;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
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
 * <p>
 * Never colour alone (#102): {@link #paint} and {@link #prefixed} start the line with the state's icon
 * ({@link StatusState#icon}: tick, hourglass, cross), so the state reads without the colour. Hand-drawn text takes
 * {@link #prefixed} and {@link #argb}; a word that already names the state ("On", "Off") takes {@link #word}.
 * {@code StatusColourTest} fails on a state colour used without them.
 */
public final class StatusBox {
    /** How long a click's message stays on the top line. */
    public static final long FLASH_MS = 2000;
    /**
     * A pop-up with a click's message (the Rift Vault's toasts) fades out over the last this many ms of {@link #FLASH_MS},
     * so it goes when the status line's message goes (#167; they had their own 2.2 s).
     */
    public static final long FADE_MS = 400;

    /** Alpha (0-255) of a pop-up message {@code ageMs} old: full, then fading out over the last {@link #FADE_MS} of {@link #FLASH_MS}. */
    public static int fadeAlpha(long ageMs) {
        if (ageMs < 0 || ageMs <= FLASH_MS - FADE_MS) return 255;
        if (ageMs >= FLASH_MS) return 0;
        return (int) (255 - (ageMs - (FLASH_MS - FADE_MS)) * 255 / FADE_MS);
    }
    /** Box height with one or two lines of text. */
    public static final int ONE_LINE = 14, TWO_LINES = 24;
    /** {@link #soft}: the state bar on the left, its x and width inside the box. */
    public static final int BAR_X = 2, BAR_W = 2;
    /**
     * #280: where the text starts in a {@link #soft} box: 3 px clear of the state bar (it was 6, 2 px clear, and the bar
     * read as touching the state's icon). Text is {@link #softTextW} wide.
     */
    public static final int SOFT_TEXT_X = BAR_X + BAR_W + 3;

    /** #280: the text width in a {@link #soft} box {@code w} wide: from {@link #SOFT_TEXT_X} to 3 px short of the right edge. */
    public static int softTextW(double w) {
        return (int) w - SOFT_TEXT_X - 3;
    }

    private @Nullable Component flash;
    private long flashUntil;
    private int x, y, w, h;

    /** Shows a click's message on the top line for {@link #FLASH_MS}. */
    public void say(Component message) {
        flash = message;
        flashUntil = System.currentTimeMillis() + FLASH_MS;
    }

    /**
     * The state's text colour on the current theme (0xRRGGBB). Only for this package (the Core Monitor moved in #148):
     * elsewhere use {@link #paint}, {@link #word} or {@link #prefixed} with {@link #argb}.
     */
    public static int colour(StatusState state) {
        return state.colour(BCConfig.darkMode);
    }

    /** The state's colour as 0xAARRGGBB for hand-drawn text that starts with {@link #prefixed} (#102). */
    public static int argb(StatusState state) {
        return 0xFF000000 | colour(state);
    }

    /**
     * The state's colour for a state word on a list box ({@link ListColours}), 0xAARRGGBB: the dark-theme
     * colour, darkened on the light list box until it reads ({@link ListColours#on}). Draw the word with {@link #prefixed}
     * (#179: the Charging page and Charger card rows).
     */
    public static int onList(StatusState state) {
        return ListColours.on(0xFF000000 | state.colour(true));
    }

    /**
     * #243: a state word on a list box as a text: the state's icon in front ("\u2714 Ready"), in {@link #onList(StatusState)}.
     * For list rows that take a {@code Component}; hand-drawn strings use {@link #prefixed} with {@link #onList(StatusState)}.
     * Adding it twice adds one icon.
     */
    public static MutableComponent onList(Component text, StatusState state) {
        int rgb = onList(state) & 0xFFFFFF;
        if (text.getString().startsWith(icon(state))) return text.copy().withColor(rgb);
        return Component.translatable(state.icon()).append(" ").append(text.copy()).withColor(rgb);
    }

    /** The state's icon as text ("\u2714"), from the lang file (#102). */
    public static String icon(StatusState state) {
        return I18n.get(state.icon());
    }

    /** Hand-drawn text with the state's icon in front ("\u2714 Charging"); draw it in {@link #argb} (#102). Trim after, not before. */
    public static String prefixed(String text, StatusState state) {
        String icon = icon(state);
        return text.startsWith(icon) ? text : icon + " " + text;
    }

    /** A copy of a status line in its state's colour, the state's icon in front (#102). Painting twice adds one icon. */
    public static MutableComponent paint(Component line, StatusState state) {
        if (line.getString().startsWith(icon(state))) return line.copy().withColor(colour(state));
        return Component.translatable(state.icon()).append(" ").append(line.copy()).withColor(colour(state));
    }

    /**
     * A word that itself names the state ("On", "Off", "Online") in the state's colour, no icon: the word already says
     * it (#102). Not for a line that only says why ("Buffer empty"): that takes {@link #paint}.
     */
    public static MutableComponent word(Component word, StatusState state) {
        return word.copy().withColor(colour(state));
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
        int colour = top.getStyle().getColor() == null ? TextInk.box() : 0xFF000000 | top.getStyle().getColor().getValue();
        g.text(font, Texts.trim(font, top.getString(), w - 6), x + 3, y + 3, colour, false);
        if (second != null) g.text(font, Texts.trim(font, second.getString(), w - 6), x + 3, y + 13, TextInk.box(), false);
    }

    /**
     * #231: the flat look's status box ({@link #soft}) for a plain vanilla screen: one line ({@code second} null) or two,
     * tinted by the top line's colour, text {@link #SOFT_TEXT_X} in, long lines trimmed (show the full text in a tooltip when
     * {@link #hovered}). Same flash and hover as {@link #draw(GuiGraphicsExtractor, Font, int, int, int, Component, Component)}.
     */
    public void drawFlat(GuiGraphicsExtractor g, Font font, int x, int y, int w, Component state, @Nullable Component second) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = second == null ? ONE_LINE : TWO_LINES;
        Component top = top(state);
        int tint = SoftStatus.tint(top);
        soft(com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender.convert(g), x, y, w, h, tint);
        int colour = top.getStyle().getColor() == null ? TextInk.box() : softColour(top.getStyle().getColor().getValue(), tint); // #283
        int ty = second == null ? y + (h - 8) / 2 : y + 3;
        g.text(font, Texts.trim(font, top.getString(), softTextW(w)), x + SOFT_TEXT_X, ty, colour, false);
        if (second != null) g.text(font, Texts.trim(font, second.getString(), softTextW(w)), x + SOFT_TEXT_X, y + 13, TextInk.box(), false);
    }

    /** As {@link #draw(GuiGraphicsExtractor, Font, int, int, int, Component, Component)}, the state line in its state's colour. */
    public void draw(GuiGraphicsExtractor g, Font font, int x, int y, int w, StatusState kind, Component state, @Nullable Component second) {
        draw(g, font, x, y, w, paint(state, kind), second);
    }

    /**
     * A soft status panel (Weave screens): the theme's box colour tinted a little toward the state's colour {@code rgb}
     * (-1: no tint), rounded corners, a faint edge and a 2 px bar in the state's colour on the left. Text goes
     * {@link #SOFT_TEXT_X} in, {@link #softTextW} wide.
     * <p>
     * #280: plain words after the state on the state line take {@link #detail}, not a list grey (it did not read on the tint).
     */
    public static void soft(com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender r, double x, double y, double w, double h, int rgb) {
        int base = SoftTint.base(Palette.SubItem.fill(), BCConfig.darkMode); // #283: a little darker on the dark theme
        FlatButton.rounded(r, x, y, w, h, SoftTint.fill(base, rgb), SoftTint.edge(base, rgb));
        if (rgb >= 0) r.rect(x + BAR_X, y + 3, BAR_W, h - 6, 0xFF000000 | rgb);
    }

    /**
     * #280: plain words after the state on a {@link #soft} box's state line ("\u00b7 Main Store 3 tanks"), in the box's
     * own text colour, as line 2: a list grey does not read on the tinted fill ({@link SoftTint}).
     */
    public static MutableComponent detail(Component words) {
        return words.copy().withColor(Palette.SubItem.text() & 0xFFFFFF);
    }

    /** #283: the fill of a {@link #soft} box tinted toward {@code tint} (-1: none) on the current theme. */
    public static int softFill(int tint) {
        return SoftTint.fill(SoftTint.base(Palette.SubItem.fill(), BCConfig.darkMode), tint);
    }

    /**
     * #283: a text colour (a state's, 0xRRGGBB or 0xAARRGGBB) for a {@link #soft} box tinted toward {@code tint}: lighter
     * (dark theme) or darker (light) until it reads ({@link SoftTint#text}). The bar keeps the plain colour.
     */
    public static int softColour(int colour, int tint) {
        return SoftTint.text(colour, softFill(tint), BCConfig.darkMode);
    }

    /**
     * #283: {@code line} with every colour in it made to read on a {@link #soft} box tinted toward {@code tint}
     * ({@link #softColour}); text without a colour is left as is. Take the tint from the line before this
     * ({@link SoftStatus#tint}).
     */
    public static MutableComponent softText(Component line, int tint) {
        boolean dark = BCConfig.darkMode;
        int fill = softFill(tint);
        MutableComponent out = Component.empty();
        line.visit((style, part) -> {
            var c = style.getColor();
            out.append(Component.literal(part).withStyle(c == null ? style : style.withColor(SoftTint.text(c.getValue(), fill, dark) & 0xFFFFFF)));
            return java.util.Optional.empty();
        }, net.minecraft.network.chat.Style.EMPTY);
        return out;
    }

    /** #283: as {@link #softText(Component, int)}, tinted by the line's own colour ({@link SoftStatus#tint}). */
    public static MutableComponent softText(Component line) {
        return softText(line, SoftStatus.tint(line));
    }

    /** Is the mouse over the box as last drawn. */
    public boolean hovered(double mouseX, double mouseY) {
        return w > 0 && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }
}

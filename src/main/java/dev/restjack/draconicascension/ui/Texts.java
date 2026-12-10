package dev.restjack.draconicascension.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Text helpers for drawing parts (#144, cut-off names #103): text that does not fit is trimmed with "...", never
 * scaled down, and the full text goes in the tooltip. This is the one trim for every DA screen and list (rows, columns,
 * labels, wheels); the logic is the plain-Java {@link TextTrim} with the font's widths. Client only.
 * <p>
 * Pattern for a list row: draw {@code Texts.trim(font, name, w)}; the row's tooltip starts with the full name (most
 * rows do anyway), or adds {@link #fullIfTrimmed} when it would not.
 */
public final class Texts {
    private Texts() {}

    public static final String ELLIPSIS = TextTrim.ELLIPSIS;

    /** The text, or as much as fits in {@code width} pixels followed by "...". */
    public static String trim(Font font, String text, int width) {
        return TextTrim.trim(font::width, text, width);
    }

    /** #280: {@code head} trimmed so {@code tail} after it stays whole within {@code width} ({@link TextTrim#trimHead}). */
    public static String trimHead(Font font, String head, String tail, int width) {
        return TextTrim.trimHead(font::width, head, tail, width);
    }

    /** #214 (#207): a short name in one or two lines of {@code width} pixels ({@link TextTrim#twoLines}). */
    public static String[] twoLines(Font font, String text, double width) {
        return TextTrim.twoLines(font::width, text, (int) Math.floor(width));
    }

    /** {@link #trim(Font, String, int)} for layouts measured in doubles (rounded down, so it never overflows). */
    public static String trim(Font font, String text, double width) {
        return trim(font, text, (int) Math.floor(width));
    }

    /** A trimmed component keeps its style (colour, bold); its parts' own styles are flattened to the outer one. */
    public static Component trim(Font font, Component text, int width) {
        if (font.width(text) <= width) return text;
        return Component.literal(trim(font, text.getString(), width)).withStyle(text.getStyle());
    }

    /**
     * #257: the words alone, without the colours or styles of the text or its parts, so the caller's colour shows (a status
     * line built from another mod's coloured text).
     */
    public static net.minecraft.network.chat.MutableComponent unstyled(Component text) {
        return Component.literal(text.getString());
    }

    /** True when {@link #trim} would cut the text. */
    public static boolean trimmed(Font font, String text, int width) {
        return TextTrim.trimmed(font::width, text, width);
    }

    /** The full text as a tooltip line when {@link #trim} cuts it, else nothing: add it to a tooltip that lacks it. */
    public static List<Component> fullIfTrimmed(Font font, String text, int width) {
        return trimmed(font, text, width) ? List.of(Component.literal(text)) : List.of();
    }

    /** {@link TextTrim#splitRight} with the font's widths of the longest texts in each column. */
    public static int splitRight(Font font, int total, Iterable<String> left, Iterable<String> right, int minLeft, int minRight) {
        return TextTrim.splitRight(total, widest(font, left), widest(font, right), minLeft, minRight);
    }

    private static int widest(Font font, Iterable<String> texts) {
        int w = 0;
        for (String t : texts) w = Math.max(w, font.width(t));
        return w;
    }
}

package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.ui.TextTrim;

/**
 * Plain-text helpers that keep Jade lines short. Jade draws each line on one row; at GUI scale 2 on a 1440p screen a
 * line much over {@link #MAX_CHARS} characters spills under the debug text and minimaps. No Minecraft classes, so it
 * is unit tested.
 */
public final class JadeText {
    private JadeText() {}

    /** Budget for one Jade line, in characters of the normal Minecraft font (about 250 px at GUI scale 2). */
    public static final int MAX_CHARS = 45;
    /** Budget for a name (player or channel) shown after a short label such as "Owner: ". */
    public static final int NAME_CHARS = 28;
    /** Side order shown to players: front, back, left, right, top, bottom (the vault's relative sides, run 2f). */
    private static final int[] SIDE_ORDER = {0, 1, 2, 3, 4, 5};

    /**
     * {@code text} cut to {@code max} characters, ending in "..." when it was cut: the shared trim of
     * {@link TextTrim} (#103, #153), counted in characters because Jade's line budget
     * is in characters.
     */
    public static String fit(String text, int max) {
        return TextTrim.trim(String::length, text, max);
    }

    /**
     * The sides of a block on one short line, grouped by mode: "Sides: Both U D · In N · Out S W · Off E", or
     * "Sides: Both (all)" when every side is the same. At most 4 groups and 6 letters, so it stays near 40 characters.
     *
     * @param prefix      the label, e.g. "Sides:"
     * @param modes       the mode of each side by 3D data value (down, up, north, south, west, east); missing ones are skipped
     * @param sideLetters a short name for each side, by 3D data value
     * @param modeWords   a short word for each mode, by mode number
     * @param groupOrder  the modes in the order their groups are listed
     * @param all         the text after the mode word when every side has the same mode, e.g. "(all)"
     */
    public static String compactSides(String prefix, int[] modes, String[] sideLetters, String[] modeWords, int[] groupOrder, String all) {
        int n = Math.min(6, modes.length);
        if (n == 0) return prefix;
        boolean same = n == 6;
        for (int i = 1; i < n && same; i++) same = modes[i] == modes[0];
        if (same) return prefix + " " + word(modeWords, modes[0]) + " " + all;
        StringBuilder b = new StringBuilder(prefix);
        boolean first = true;
        for (int mode : groupOrder) {
            StringBuilder letters = new StringBuilder();
            for (int side : SIDE_ORDER) if (side < n && modes[side] == mode) letters.append(' ').append(sideLetters[side]);
            if (letters.isEmpty()) continue;
            b.append(first ? " " : " · ").append(word(modeWords, mode)).append(letters);
            first = false;
        }
        return b.toString();
    }

    private static String word(String[] words, int mode) {
        return mode >= 0 && mode < words.length ? words[mode] : "?";
    }
}

package dev.restjack.draconicascension.showcase;

import java.util.Locale;

/**
 * #409: one screen look for the screen captures: theme, font and GUI scale, written as one word such as
 * {@code dark-pixel-gui2} or {@code light-smooth-gui3}. The same word starts each picture's file name
 * ({@code tools/capture_de_screens.py}) and is the argument of the dev-only {@code /da devlook} ({@link DevLook}).
 * Pure: no game classes, so it is unit tested.
 *
 * @param dark   Brandon's Core dark theme (false: light)
 * @param smooth DA's smooth screen text (false: the pixel font); Draconic's own text is always pixel
 * @param scale  the GUI scale, 1 to 6
 */
public record LookSpec(boolean dark, boolean smooth, int scale) {
    public static final int MIN_SCALE = 1, MAX_SCALE = 6;

    public LookSpec {
        if (scale < MIN_SCALE || scale > MAX_SCALE) throw new IllegalArgumentException("GUI scale " + scale + " is not 1 to 6");
    }

    /** The word for this look: {@code <dark|light>-<pixel|smooth>-gui<scale>}. */
    public String token() {
        return (dark ? "dark" : "light") + "-" + (smooth ? "smooth" : "pixel") + "-gui" + scale;
    }

    /** The look a word names (any case), or null when it is not {@code <dark|light>-<pixel|smooth>-gui<1..6>}. */
    public static LookSpec parse(String word) {
        if (word == null) return null;
        String[] p = word.trim().toLowerCase(Locale.ROOT).split("-");
        if (p.length != 3) return null;
        Boolean dark = switch (p[0]) {
            case "dark" -> true;
            case "light" -> false;
            default -> null;
        };
        Boolean smooth = switch (p[1]) {
            case "smooth" -> true;
            case "pixel" -> false;
            default -> null;
        };
        if (dark == null || smooth == null || !p[2].matches("gui[0-9]")) return null;
        int scale = p[2].charAt(3) - '0';
        if (scale < MIN_SCALE || scale > MAX_SCALE) return null;
        return new LookSpec(dark, smooth, scale);
    }
}

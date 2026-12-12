package dev.restjack.draconicascension.showcase;

import java.util.regex.Pattern;

/**
 * #409: the picture names {@code /da devshot} ({@link DevShot}) takes: lower case letters, digits, '_' and '-', not
 * starting with '-', at most 100 (no path, no dots). No Minecraft classes, so it is unit tested.
 */
public final class ShotName {
    private ShotName() {}

    private static final Pattern NAME = Pattern.compile("[a-z0-9_][a-z0-9_-]{0,99}");

    /** True for a name {@code /da devshot} takes. */
    public static boolean valid(String name) {
        return name != null && NAME.matcher(name).matches();
    }
}

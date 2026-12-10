package dev.restjack.draconicascension.ui;

/**
 * Real plural lang keys (#254), never "link(s)". A count of exactly 1 uses the key with {@code _one} on the end
 * ("1 link"), any other count the plain key ("0 links", "2 links"). Both keys sit side by side in en_us.json;
 * {@code WordingTest} checks every {@code _one} key has its plain partner. Plain Java, safe on both sides.
 */
public final class Plural {
    /** The ending of the singular key. */
    public static final String ONE = "_one";

    private Plural() {}

    /** {@code key} for any count but 1, {@code key + "_one"} for 1. */
    public static String key(String key, long n) {
        return n == 1 ? key + ONE : key;
    }
}

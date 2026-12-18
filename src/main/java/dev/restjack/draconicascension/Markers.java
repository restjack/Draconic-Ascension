package dev.restjack.draconicascension;

/**
 * Retrogen done-markers: one 1024-bit map per 32x32-chunk region, as 256 hex chars (empty = all zero).
 * Byte i is hex[2i..2i+1]; chunk bit b = (cx & 31) + (cz & 31) * 32 is bit (b & 7) of byte (b >> 3).
 * Same layout as the old KubeJS retrogen so its markers import as-is.
 */
final class Markers {
    private Markers() {}

    private static final String ZERO = "0".repeat(256);

    static int bit(int cx, int cz) { return (cx & 31) + (cz & 31) * 32; }

    /** Audit L26: anything that is not 256 hex digits (a damaged save, null) reads as all zeros instead of throwing. */
    static String norm(String hex) {
        if (hex == null || hex.length() != 256) return ZERO;
        for (int i = 0; i < 256; i++) if (Character.digit(hex.charAt(i), 16) < 0) return ZERO;
        return hex;
    }

    static boolean isSet(String hex, int cx, int cz) {
        hex = norm(hex);
        int b = bit(cx, cz);
        return (Integer.parseInt(hex.substring((b >> 3) * 2, (b >> 3) * 2 + 2), 16) & (1 << (b & 7))) != 0;
    }

    static String set(String hex, int cx, int cz) {
        char[] h = norm(hex).toCharArray();
        int b = bit(cx, cz), i = (b >> 3) * 2;
        String v = String.format("%02x", Integer.parseInt(new String(h, i, 2), 16) | (1 << (b & 7)));
        h[i] = v.charAt(0);
        h[i + 1] = v.charAt(1);
        return new String(h);
    }

    /** #549: how many chunks the map marks done (0 to 1024). */
    static int count(String hex) {
        hex = norm(hex);
        int n = 0;
        for (int i = 0; i < 256; i += 2) n += Integer.bitCount(Integer.parseInt(hex.substring(i, i + 2), 16));
        return n;
    }

    static String or(String a, String b) {
        a = norm(a);
        b = norm(b);
        StringBuilder s = new StringBuilder(256);
        for (int i = 0; i < 256; i += 2)
            s.append(String.format("%02x", Integer.parseInt(a.substring(i, i + 2), 16) | Integer.parseInt(b.substring(i, i + 2), 16)));
        return s.toString();
    }
}

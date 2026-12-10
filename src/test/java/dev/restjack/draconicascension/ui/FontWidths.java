package dev.restjack.draconicascension.ui;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Text widths for layout tests (#65, #79), in GUI pixels, in both looks DA's screens can have: Minecraft's pixel font
 * (advance widths of its ASCII glyphs, as {@code RiftListLayoutTest}; anything else counted as 9, the widest) and the
 * smooth font of "Smooth screen text" (Roboto Regular at size 9, read from the jar's own TTF: each advance is
 * {@code advanceWidth * 9 / (ascent - descent)}, as Minecraft's TrueType provider scales it, summed and rounded up).
 * Characters the smooth font skips or lacks fall back to the pixel width, as in game.
 */
public final class FontWidths {
    static final Path TTF = Path.of("src/main/resources/assets/draconicascension/font/roboto-medium.ttf");
    static final Path UI_JSON = Path.of("src/main/resources/assets/draconicascension/font/ui.json");
    private static final float SIZE = 9f;
    private static Map<Integer, Integer> advances;
    private static float scale;
    private static String skip;

    private FontWidths() {
    }

    /** Minecraft's pixel font. */
    public static int pixel(String s) {
        int w = 0;
        for (char c : s.toCharArray()) w += pixelChar(c);
        return w;
    }

    private static int pixelChar(int c) {
        if (c > 126) return 9;
        return switch (c) {
            case ' ', '"', '(', ')', '*', 'I', '[', ']', 't', '{', '}' -> 4;
            case '!', '\'', ',', '.', ':', ';', 'i', '|' -> 2;
            case '`', 'l' -> 3;
            case '<', '>', 'f', 'k' -> 5;
            case '@', '~' -> 7;
            default -> 6;
        };
    }

    /** DA's smooth font (Roboto Medium, font/ui.json). */
    public static int smooth(String s) {
        load();
        float w = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            Integer a = skip.indexOf(cp) >= 0 ? null : advances.get(cp);
            w += a == null ? pixelChar(cp) : a * scale;
        }
        return (int) Math.ceil(w);
    }

    /** The wider of the two looks: a text fits a spot when this fits. */
    public static int widest(String s) {
        return Math.max(pixel(s), smooth(s));
    }

    private static synchronized void load() {
        if (advances != null) return;
        try {
            String json = Files.readString(UI_JSON);
            int k = json.indexOf("\"skip\"");
            int a = json.indexOf('"', json.indexOf(':', k) + 1), b = json.indexOf('"', a + 1);
            skip = k < 0 ? "" : json.substring(a + 1, b);
            advances = parse(ByteBuffer.wrap(Files.readAllBytes(TTF)));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** cmap (format 4) and hmtx of a TrueType file: code point to advance width in font units. */
    private static Map<Integer, Integer> parse(ByteBuffer d) {
        Map<String, Integer> tables = new HashMap<>();
        int n = d.getShort(4) & 0xFFFF;
        for (int i = 0; i < n; i++) {
            int o = 12 + 16 * i;
            tables.put(new String(new byte[]{d.get(o), d.get(o + 1), d.get(o + 2), d.get(o + 3)}), d.getInt(o + 8));
        }
        int hhea = tables.get("hhea"), hmtx = tables.get("hmtx"), cmap = tables.get("cmap");
        int ascent = d.getShort(hhea + 4), descent = d.getShort(hhea + 6), metrics = d.getShort(hhea + 34) & 0xFFFF;
        scale = SIZE / (ascent - descent);
        Map<Integer, Integer> out = new HashMap<>();
        int count = d.getShort(cmap + 2) & 0xFFFF;
        for (int t = 0; t < count; t++) {
            int platform = d.getShort(cmap + 4 + 8 * t) & 0xFFFF, enc = d.getShort(cmap + 6 + 8 * t) & 0xFFFF;
            int s = cmap + d.getInt(cmap + 8 + 8 * t);
            if (platform != 3 || enc != 1 || (d.getShort(s) & 0xFFFF) != 4) continue;
            int segs = (d.getShort(s + 6) & 0xFFFF) / 2;
            int ends = s + 14, starts = ends + 2 * segs + 2, deltas = starts + 2 * segs, offsets = deltas + 2 * segs;
            for (int k = 0; k < segs; k++) {
                int end = d.getShort(ends + 2 * k) & 0xFFFF, start = d.getShort(starts + 2 * k) & 0xFFFF;
                int delta = d.getShort(deltas + 2 * k), ro = d.getShort(offsets + 2 * k) & 0xFFFF;
                for (int c = start; c <= end && c != 0xFFFF; c++) {
                    int g;
                    if (ro == 0) g = (c + delta) & 0xFFFF;
                    else {
                        g = d.getShort(offsets + 2 * k + ro + 2 * (c - start)) & 0xFFFF;
                        if (g != 0) g = (g + delta) & 0xFFFF;
                    }
                    if (g == 0) continue;
                    int m = Math.min(g, metrics - 1);
                    out.put(c, d.getShort(hmtx + 4 * m) & 0xFFFF);
                }
            }
        }
        return out;
    }
}

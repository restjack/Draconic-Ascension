package dev.restjack.draconicascension.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

/**
 * Text widths for layout tests (#65, #79), in GUI pixels, in both looks DA's screens can have: Minecraft's pixel font
 * (advance widths of its ASCII glyphs, as {@code RiftListLayoutTest}, and the change dot "•"; anything else counted as
 * 9, the widest) and the
 * smooth font of "Smooth screen text" (Roboto Medium at size 9, as the game draws it: {@link #smooth}). Characters the
 * smooth font skips or lacks fall back to the pixel width, as in game. Icon characters (#568) have the width of DA's
 * glyph sheet ({@link IconSheet}) in both.
 */
public final class FontWidths {
    static final Path TTF = Path.of("src/main/resources/assets/draconicascension/font/roboto-medium.ttf");
    static final Path UI_JSON = Path.of("src/main/resources/assets/draconicascension/font/ui.json");
    /** Written by {@code tools/FontAdvances.java} from FreeType, the way the game loads the font. */
    static final Path ADVANCES = Path.of("src/test/resources/font/roboto-medium-advances.txt");
    /**
     * GUI scales {@link #smooth} checks: 2 and 3, the ones DA's 320x240 screens are played and exported at, and (#328) 1,
     * where the smooth font draws up to about 3% wider.
     */
    static final int[] SCALES = {1, 2, 3};
    private static Map<Integer, int[]> advances;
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
        int icon = IconSheet.advance(c); // #568: icon characters come from DA's glyph sheet in both looks
        if (icon > 0) return icon;
        if (c == '\u2022') return 3; // "•" (#327): 2 px wide in the game's nonlatin_european.png, plus 1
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

    /**
     * DA's smooth font (Roboto Medium, font/ui.json) as the game draws it (#327): the widest of GUI scales 1, 2 and 3 (#328: 1 too). At
     * GUI scale N a DA screen uses the font with oversample N ({@code UiFont}), so FreeType renders it at
     * {@code round(9 * N)} px per em, auto-hinted, with each advance a whole screen pixel; the game divides by N. The
     * advances come from {@code src/test/resources/font/roboto-medium-advances.txt}. (Before #327 this scaled by ascent
     * minus descent and read Roboto about 15% narrow.)
     */
    public static int smooth(String s) {
        int w = 0;
        for (int scale : SCALES) w = Math.max(w, smoothAt(s, scale));
        return w;
    }

    /** {@link #smooth} at one GUI scale (1 to 6), rounded up to whole GUI pixels. */
    public static int smoothAt(String s, int guiScale) {
        if (guiScale < 1 || guiScale > 6) throw new IllegalArgumentException("GUI scale " + guiScale);
        load();
        int px = 0; // screen pixels at this scale
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            int[] a = skip.indexOf(cp) >= 0 || IconSheet.advance(cp) > 0 ? null : advances.get(cp);
            px += a == null ? pixelChar(cp) * guiScale : a[guiScale - 1];
        }
        return (px + guiScale - 1) / guiScale;
    }

    /** The wider of the two looks: a text fits a spot when this fits. */
    public static int widest(String s) {
        return Math.max(pixel(s), smooth(s));
    }

    /**
     * #327: texts drawn side by side in the same font (a tier name, then an owner): the wider of the two looks for the
     * whole line. Adding {@link #widest} of each part mixes the looks (the pixel font's wide tier name with the smooth
     * font's wide W's) and counts a line wider than either font draws it.
     */
    public static int widestLine(String... parts) {
        int p = 0, s = 0;
        for (String t : parts) {
            p += pixel(t);
            s += smooth(t);
        }
        return Math.max(p, s);
    }

    private static synchronized void load() {
        if (advances != null) return;
        try {
            String json = Files.readString(UI_JSON);
            int k = json.indexOf("\"skip\"");
            int a = json.indexOf('"', json.indexOf(':', k) + 1), b = json.indexOf('"', a + 1);
            skip = k < 0 ? "" : json.substring(a + 1, b);
            String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(TTF)));
            Map<Integer, int[]> out = new HashMap<>();
            boolean matches = false;
            for (String line : Files.readAllLines(ADVANCES)) {
                if (line.startsWith("# ttf sha256 ")) matches = line.substring(13).trim().equals(sha);
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] p = line.trim().split(" ");
                int[] adv = new int[p.length - 1];
                for (int i = 1; i < p.length; i++) adv[i - 1] = Integer.parseInt(p[i]);
                out.put(Integer.parseInt(p[0], 16), adv);
            }
            if (!matches)
                throw new IllegalStateException(ADVANCES + " is not from the font in " + TTF + ": run tools/FontAdvances.java again");
            advances = out;
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

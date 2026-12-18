package dev.restjack.draconicascension.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DA's icon glyph sheet (#568) as the game loads it: the {@code bitmap} provider first in a DA font file
 * ({@code font/ui*.json}, {@code font/pixel*.json}) and its PNG ({@code tools/make_font_icons.py}). Advances follow the
 * game's {@code BitmapProvider}: the last column with any alpha, times height / cell height, rounded, plus 1.
 */
final class IconSheet {
    static final Path FONTS = Path.of("src/main/resources/assets/draconicascension/font");
    static final Path TEXTURES = Path.of("src/main/resources/assets/draconicascension/textures");

    /** The provider's settings and per-character advance (GUI px) and cell (in the PNG). */
    record Sheet(String file, int height, int ascent, int cell, BufferedImage image, Map<Integer, int[]> cells,
                 Map<Integer, Integer> advances) {
    }

    private static final Map<String, Sheet> CACHE = new LinkedHashMap<>();

    private IconSheet() {
    }

    /** The bitmap provider of one DA font file (e.g. "ui.json"), or null if its first provider is not a bitmap. */
    static synchronized Sheet of(String fontFile) {
        if (CACHE.containsKey(fontFile)) return CACHE.get(fontFile);
        Sheet s;
        try {
            s = load(FONTS.resolve(fontFile));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        CACHE.put(fontFile, s);
        return s;
    }

    /** The advance of {@code cp} in the GUI scale 2 sheet (font/ui.json), or -1 if the sheet has no such glyph. */
    static int advance(int cp) {
        Integer a = of("ui.json").advances().get(cp);
        return a == null ? -1 : a;
    }

    private static Sheet load(Path font) throws IOException {
        JsonObject json = JsonParser.parseString(Files.readString(font)).getAsJsonObject();
        JsonObject p = json.getAsJsonArray("providers").get(0).getAsJsonObject();
        if (!"bitmap".equals(p.get("type").getAsString())) return null;
        String file = p.get("file").getAsString();
        String[] id = file.split(":", 2);
        BufferedImage img = ImageIO.read(TEXTURES.resolve(id[1]).toFile());
        List<int[]> rows = new ArrayList<>();
        for (JsonElement r : p.getAsJsonArray("chars")) rows.add(r.getAsString().codePoints().toArray());
        int cols = rows.getFirst().length;
        for (int[] r : rows)
            if (r.length != cols) throw new IllegalStateException(font + ": chars rows of different lengths");
        int cw = img.getWidth() / cols, ch = img.getHeight() / rows.size();
        int height = p.get("height").getAsInt();
        float scale = (float) height / ch;
        Map<Integer, int[]> cells = new LinkedHashMap<>();
        Map<Integer, Integer> adv = new LinkedHashMap<>();
        for (int y = 0; y < rows.size(); y++)
            for (int x = 0; x < cols; x++) {
                int c = rows.get(y)[x];
                if (c == 0) continue;
                cells.put(c, new int[]{x * cw, y * ch, cw, ch});
                adv.put(c, (int) (0.5 + usedWidth(img, x * cw, y * ch, cw, ch) * scale) + 1);
            }
        return new Sheet(file, height, p.get("ascent").getAsInt(), ch, img, cells, adv);
    }

    private static int usedWidth(BufferedImage img, int x0, int y0, int w, int h) {
        for (int x = w - 1; x >= 0; x--)
            for (int y = 0; y < h; y++)
                if ((img.getRGB(x0 + x, y0 + y) >>> 24) != 0) return x + 1;
        return 0;
    }

    /** The provider's {@code chars} as one string (unused cells left out). */
    static String chars(Sheet s) {
        StringBuilder b = new StringBuilder();
        for (int c : s.cells().keySet()) b.appendCodePoint(c);
        return b.toString();
    }
}

package dev.restjack.draconicascension.deco;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/**
 * #371: the Crystal Glass pieces (tools/make_deco_connect.py glass) join without seams, at 16x and in both HD packs:
 * the lone block has the frame all round; the "u" piece only along its top and bottom, the "v" piece only along its
 * left and right, the middle none, the inside corner only a little square in each corner; the glass inside repeats
 * along x + y, so its streaks run on from block to block; tinted glass is darker and less see-through than plain.
 * #378: the same for Clear Crystal Glass, whose glass is one even colour (no streaks).
 */
class CrystalGlassArtTest {
    private static final String DECO = "assets/draconicascension/textures/block/deco/";
    private static final List<Path> ROOTS = List.of(Path.of("src/main/resources"), Path.of("src/hdpack"), Path.of("src/hdpack64"));
    private static final int FRAME_W = 2; // make_deco_connect.FRAME_W, in 16x pixels

    private static BufferedImage read(Path root, String name) throws IOException {
        Path p = root.resolve(DECO + name + ".png");
        assertTrue(Files.exists(p), "missing " + p);
        return ImageIO.read(p.toFile());
    }

    private static int alpha(BufferedImage img, int x, int y) {
        return img.getRGB(x, y) >>> 24;
    }

    /** True when (x, y) is in the frame band of one of {@code edges} ("ltrb"). */
    private static boolean inFrame(int n, int x, int y, String edges) {
        int w = FRAME_W * n / 16;
        return edges.contains("l") && x < w || edges.contains("r") && x >= n - w || edges.contains("t") && y < w || edges.contains("b") && y >= n - w;
    }

    @Test
    void piecesFrameOnlyTheirOpenSides() throws IOException {
        for (Path root : ROOTS)
            for (String t : DecoIds.TIERS)
                for (String look : List.of("", "clear_", "tinted_")) {
                    String src = look + "crystal_glass_" + t;
                    var pieces = new java.util.LinkedHashMap<String, String>();
                    pieces.put(src, "ltrb");
                    pieces.put("join/" + src + "_u", "tb");
                    pieces.put("join/" + src + "_v", "lr");
                    pieces.put("join/" + src + "_m", "");
                    int n = -1;
                    for (var e : pieces.entrySet()) {
                        BufferedImage img = read(root, e.getKey());
                        if (n < 0) n = img.getWidth();
                        assertEquals(n, img.getWidth(), e.getKey());
                        assertEquals(n, img.getHeight(), e.getKey());
                        for (int y = 0; y < n; y++)
                            for (int x = 0; x < n; x++) {
                                boolean frame = inFrame(n, x, y, e.getValue());
                                assertEquals(frame, alpha(img, x, y) == 255, root + " " + e.getKey() + " (" + x + ", " + y + "): "
                                        + (frame ? "the frame is solid" : "the glass is see-through"));
                            }
                    }
                    BufferedImage corner = read(root, src), u = read(root, "join/" + src + "_u"), v = read(root, "join/" + src + "_v");
                    int w = FRAME_W * n / 16;
                    for (int x = w; x < n - w; x++)
                        for (int y : new int[]{0, n - 1})
                            assertEquals(corner.getRGB(x, y), u.getRGB(x, y), root + " " + src + ": the u frame goes on from the lone block's frame");
                    for (int y = w; y < n - w; y++)
                        for (int x : new int[]{0, n - 1})
                            assertEquals(corner.getRGB(x, y), v.getRGB(x, y), root + " " + src + ": the v frame goes on from the lone block's frame");
                    BufferedImage in = read(root, "join/" + src + "_i");
                    for (int y = 0; y < n; y++)
                        for (int x = 0; x < n; x++) {
                            boolean cornerSquare = (x < w || x >= n - w) && (y < w || y >= n - w);
                            assertEquals(cornerSquare, alpha(in, x, y) == 255, root + " " + src + "_i (" + x + ", " + y + "): frame only in the corners");
                        }
                }
    }

    /** The glass inside depends on x + y only, so a middle piece tiles with no seam and its streaks run on. */
    @Test
    void glassRunsOnAcrossBlocks() throws IOException {
        for (Path root : ROOTS)
            for (String t : DecoIds.TIERS)
                for (String look : List.of("", "clear_", "tinted_")) {
                    BufferedImage m = read(root, "join/" + look + "crystal_glass_" + t + "_m");
                    int n = m.getWidth();
                    for (int y = 0; y < n; y++)
                        for (int x = 0; x < n; x++)
                            assertEquals(m.getRGB(x, y), m.getRGB((x + 1) % n, (y + n - 1) % n), root + " " + look + t + " (" + x + ", " + y + ")");
                }
    }

    /**
     * #378: Clear Crystal Glass has no streaks: every glass pixel of every piece is the same colour, and it is clearer
     * than the plain Crystal Glass (lower alpha) but not fully clear (it shows a faint tint, so the glass reads as glass).
     */
    @Test
    void clearGlassHasNoStreaks() throws IOException {
        for (Path root : ROOTS)
            for (String t : DecoIds.TIERS) {
                String src = "clear_crystal_glass_" + t;
                int glass = read(root, "join/" + src + "_m").getRGB(0, 0);
                for (String piece : List.of(src, "join/" + src + "_u", "join/" + src + "_v", "join/" + src + "_m", "join/" + src + "_i")) {
                    BufferedImage img = read(root, piece);
                    for (int y = 0; y < img.getHeight(); y++)
                        for (int x = 0; x < img.getWidth(); x++)
                            if (alpha(img, x, y) < 255)
                                assertEquals(glass, img.getRGB(x, y), root + " " + piece + " (" + x + ", " + y + "): no streaks");
                }
                int plain = alpha(read(root, "join/crystal_glass_" + t + "_m"), 0, 0), clear = glass >>> 24;
                assertTrue(clear > 0 && clear < plain, root + " " + t + ": clear alpha " + clear + ", plain " + plain);
            }
    }

    @Test
    void tintedIsDarkerAndLessClear() throws IOException {
        for (Path root : ROOTS)
            for (String t : DecoIds.TIERS) {
                BufferedImage plain = read(root, "join/crystal_glass_" + t + "_m"), tinted = read(root, "join/tinted_crystal_glass_" + t + "_m");
                int pa = alpha(plain, 0, 0), ta = alpha(tinted, 0, 0);
                assertTrue(ta > pa + 60, root + " " + t + ": tinted alpha " + ta + ", plain " + pa);
                assertTrue(pa > 0, root + " " + t + ": plain glass is not fully clear (it shows its tint)");
                int pb = (plain.getRGB(0, 0) & 0xFF) + (plain.getRGB(0, 0) >> 8 & 0xFF) + (plain.getRGB(0, 0) >> 16 & 0xFF);
                int tb = (tinted.getRGB(0, 0) & 0xFF) + (tinted.getRGB(0, 0) >> 8 & 0xFF) + (tinted.getRGB(0, 0) >> 16 & 0xFF);
                assertTrue(tb < pb, root + " " + t + ": tinted glass is darker");
            }
    }
}

package dev.restjack.draconicascension.client;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/**
 * Issue #219: the halo behind the Pedestal orb and the status glow in every crystal's core ({@link StatusGlowRenderer})
 * are drawn with vanilla's {@code eyes} type, which blends by alpha in this Minecraft. A glow kept in the grey of opaque
 * pixels drew as a dark / tinted round disc over the Rift Crystal. So in the 16x texture and both HD packs: white
 * everywhere it shows, see-through corners, and the glow itself in the alpha (soft, strongest in the middle).
 * Made by tools/make_crystal_shapes.py --textures (16x) and tools/make_hd_handdrawn.py (HD).
 */
class HaloTextureTest {
    private static final String HALO = "assets/draconicascension/textures/block/pedestal_halo.png";
    private static final List<Path> FILES = List.of(Path.of("src/main/resources").resolve(HALO),
            Path.of("src/hdpack").resolve(HALO), Path.of("src/hdpack64").resolve(HALO));

    @Test
    void haloKeepsItsGlowInTheAlpha() throws IOException {
        for (Path f : FILES) {
            BufferedImage img = ImageIO.read(f.toFile());
            assertNotNull(img, f.toString());
            int w = img.getWidth(), h = img.getHeight();
            for (int[] c : new int[][]{{0, 0}, {w - 1, 0}, {0, h - 1}, {w - 1, h - 1}}) {
                assertEquals(0, img.getRGB(c[0], c[1]) >>> 24, f + ": corners stay see-through");
            }
            int soft = 0;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int argb = img.getRGB(x, y), a = argb >>> 24;
                    if (a == 0) continue;
                    assertEquals(0xFFFFFF, argb & 0xFFFFFF, f + " (" + x + ", " + y + "): white where it shows, so the colour tints it");
                    assertTrue(a < 255, f + " (" + x + ", " + y + "): no fully opaque pixel, or the halo draws as a solid disc");
                    if (a < 128) soft++;
                }
            }
            assertTrue(soft > w * h / 8, f + ": the alpha fades out (a soft glow), not a hard 0 / 255 edge");
            int middle = img.getRGB(w / 2, h / 2) >>> 24, edge = img.getRGB(w / 2, 1) >>> 24;
            assertTrue(middle > 200 && middle > 4 * edge, f + ": strongest in the middle (" + middle + " vs edge " + edge + ")");
        }
    }
}

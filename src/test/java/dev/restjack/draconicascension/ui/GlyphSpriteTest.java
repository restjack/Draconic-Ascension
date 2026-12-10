package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #234: white glyph sprites on flat icon buttons are tinted to the text colour; coloured sprites are drawn as they are.
 * Every HD sprite must be in one of the two groups, and {@link GlyphSprites#NAMES} must hold exactly the white ones.
 */
class GlyphSpriteTest {
    private static final Path HD = Path.of("src/main/resources/assets/draconicascension/textures/gui/ui/hd");
    /** Coloured art with a dark outline ({@code tools/make_hd_icons.py}). */
    private static final Set<String> COLOURED = Set.of("alerts", "network", "info", "theme", "lock", "lock_open");

    private static Set<String> sprites() throws IOException {
        Set<String> out = new TreeSet<>();
        try (Stream<Path> files = Files.list(HD)) {
            files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".png")).forEach(n -> out.add(n.substring(0, n.length() - 4)));
        }
        return out;
    }

    /** True when every visible pixel is white (or near white at a smoothed edge). */
    private static boolean white(String name) throws IOException {
        BufferedImage img = ImageIO.read(HD.resolve(name + ".png").toFile());
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                if ((argb >>> 24) < 16) continue;
                if (((argb >> 16) & 255) < 224 || ((argb >> 8) & 255) < 224 || (argb & 255) < 224) return false;
            }
        return true;
    }

    @Test
    void everySpriteIsSorted() throws IOException {
        Set<String> all = new TreeSet<>(GlyphSprites.NAMES);
        all.addAll(COLOURED);
        assertEquals(sprites(), all, "a new HD sprite must be listed as a glyph (GlyphSprites.NAMES) or as coloured art");
    }

    @Test
    void glyphsAreWhiteAndColouredAreNot() throws IOException {
        for (String n : GlyphSprites.NAMES) assertTrue(white(n), n + " is a glyph but not white art");
        for (String n : COLOURED) assertFalse(white(n), n + " is coloured art but all white");
    }

    @Test
    void glyphSpriteReadsTheTexturePath() {
        assertTrue(GlyphSprites.isGlyph("gui/ui/hd/pencil"));
        assertTrue(GlyphSprites.isGlyph("gui/ui/hd/corner_fit"));
        assertTrue(GlyphSprites.isGlyph("hd/close"));
        assertFalse(GlyphSprites.isGlyph("gui/ui/thd/close"));
        assertFalse(GlyphSprites.isGlyph("gui/ui/hd/theme"));
        assertFalse(GlyphSprites.isGlyph("gui/ui/pencil"));
        assertFalse(GlyphSprites.isGlyph("gui/ui/hd/pencil_big"));
    }
}

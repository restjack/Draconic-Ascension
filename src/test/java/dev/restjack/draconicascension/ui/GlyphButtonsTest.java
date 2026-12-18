package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.vault.RiftListLayout;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #569: controls that showed a text character (the vault list's search, sort and row buttons, the sides cube's "no side"
 * mark, the Portal Tablet and Pedestal page buttons, the Fusion Conductor's arrow) draw HD glyph sprites instead
 * ({@code tools/make_hd_sprites.py}). The sprites exist at their size, those screens no longer draw the characters, and
 * the glyphs fit their buttons.
 */
class GlyphButtonsTest {
    private static final Path HD = Path.of("src/main/resources/assets/draconicascension/textures/gui/ui/hd");
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final String CHARS = "⌕▾↑↓✎✕◀▶→";
    private static final List<String> FILES = List.of("vault/client/RiftListScreen.java", "ui/SidesPicker.java",
            "gadget/client/TabletPointsPage.java", "gadget/client/PedestalPointsPage.java", "fusion/FusionConductorGui.java");
    private static final Pattern STRING = Pattern.compile("\"(?:[^\"\\\\\\n]|\\\\.)*\"");

    @Test
    void theNewGlyphSpritesExist() throws IOException {
        for (Map.Entry<String, Integer> e : Map.of("arrow_left", 16, "arrow_right", 16, "search", 16, "flow_arrow", 32).entrySet()) {
            Path p = HD.resolve(e.getKey() + ".png");
            assertTrue(Files.exists(p), "missing " + p);
            BufferedImage img = ImageIO.read(p.toFile());
            assertEquals(e.getValue(), img.getWidth(), e.getKey());
            assertEquals(e.getValue(), img.getHeight(), e.getKey());
            assertTrue(GlyphSprites.NAMES.contains(e.getKey()), e.getKey() + " is a tinted glyph");
        }
    }

    @Test
    void theButtonsNoLongerDrawCharacters() throws IOException {
        List<String> bad = new ArrayList<>();
        for (String f : FILES) {
            String src = Files.readString(SRC.resolve(f)).replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
            Matcher m = STRING.matcher(src);
            while (m.find()) if (m.group().codePoints().anyMatch(c -> CHARS.indexOf(c) >= 0)) bad.add(f + ": " + m.group());
        }
        assertEquals(List.of(), bad, "draw these with FlatButton's HD glyphs (ARROW_LEFT, SEARCH, PENCIL, cross ...)");
    }

    @Test
    void theVaultListGlyphsFitTheirBoxes() {
        assertTrue(RiftListLayout.TOOLS_H >= 3 + 8 + 2, "the tools row holds an 8 px glyph at y + 3");
        assertTrue(RiftListLayout.DIR_W >= 8 + 4, "the direction button holds the 8 px arrow");
        // sort: the label is fitted to SORT_W - 14 from x + 4, the caret glyph (art from 1.6 px into its 8 px box) at SORT_W - 10
        assertTrue(4 + (RiftListLayout.SORT_W - 14) <= RiftListLayout.SORT_W - 10 + 1, "the sort label stops before the caret");
        assertTrue(RiftListLayout.SORT_W - 10 + 8 <= RiftListLayout.SORT_W, "the caret stays inside the sort box");
    }

    @Test
    void thePageButtonsHoldTheirArrow() throws IOException {
        Pattern place = Pattern.compile("FlatButton\\.ARROW_(?:LEFT|RIGHT)\\).*?, page, \\d+, \\d+, (\\d+), (\\d+)\\);");
        for (String f : List.of("gadget/client/TabletPointsPage.java", "gadget/client/PedestalPointsPage.java")) {
            Matcher m = place.matcher(Files.readString(SRC.resolve(f)));
            int n = 0;
            while (m.find()) {
                n++;
                assertTrue(Integer.parseInt(m.group(1)) >= 12 && Integer.parseInt(m.group(2)) >= 12, f + ": an 8 px arrow needs a 12 px button");
            }
            assertEquals(2, n, f + ": previous and next page buttons");
        }
    }
}

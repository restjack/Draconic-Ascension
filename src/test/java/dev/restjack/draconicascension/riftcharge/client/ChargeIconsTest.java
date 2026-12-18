package dev.restjack.draconicascension.riftcharge.client;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #569: the Rift Charger's icons redrawn in the HD style ({@code tools/make_hd_sprites.py}). Every redrawn name has its
 * 24 px HD file and still has its old 16 px file (keep-art rule); the empty-slot hints are 32 px; the screens' short
 * names go to the HD file.
 */
class ChargeIconsTest {
    private static final Path DIR = Path.of("src/main/resources/assets/draconicascension/textures/gui/rift_charge");

    private static int size(Path p) throws IOException {
        BufferedImage img = ImageIO.read(p.toFile());
        assertEquals(img.getWidth(), img.getHeight(), p + " is square");
        return img.getWidth();
    }

    @Test
    void everyRedrawHasItsHdFileAndKeepsTheOldArt() throws IOException {
        for (String n : ChargeIcons.HD) {
            Path hd = DIR.resolve("hd/" + n + ".png"), old = DIR.resolve(n + ".png");
            assertTrue(Files.exists(hd), "HD redraw missing: " + hd);
            assertEquals(24, size(hd), n + ": 24 px HD art (drawn at 12)");
            assertTrue(Files.exists(old), "the old art stays (keep-art rule): " + old);
        }
        for (boolean d : new boolean[]{false, true}) {
            Path hint = DIR.resolve(ChargeIcons.slotHint(d) + ".png");
            assertTrue(Files.exists(hint), "slot hint missing: " + hint);
            assertEquals(32, size(hint), hint + ": 32 px (drawn at 16 in the slot)");
        }
    }

    @Test
    void shortNamesGoToTheHdFile() {
        assertEquals("rift_charge/hd/g_armor", ChargeIcons.path("g_armor"));
        assertEquals("rift_charge/hd/slot_charge_big", ChargeIcons.path(ChargeIcons.slotHint(false)));
        assertEquals("rift_charge/highlight", ChargeIcons.path("highlight"), "a name with no redraw keeps its old file");
        assertEquals("ui/pause", ChargeIcons.path("ui/pause"), "a full path stays as it is");
    }

    @Test
    void theScreensUseOnlyRedrawnNames() throws IOException {
        // the short icon names the charger screens draw (an icon supplier "() -> name", the group list): each has a redraw
        String src = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/riftcharge/client/ChargePageScreen.java"))
                + Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/riftcharge/client/ChargerScreen.java"));
        java.util.List<String> names = new java.util.ArrayList<>();
        var m = java.util.regex.Pattern.compile("\\(\\) -> \"([a-z_]+)\"").matcher(src);
        while (m.find()) names.add(m.group(1));
        var g = java.util.regex.Pattern.compile("GROUP_ICONS = \\{([^}]*)}").matcher(src);
        assertTrue(g.find(), "the group icon list");
        var q = java.util.regex.Pattern.compile("\"([a-z_]+)\"").matcher(g.group(1));
        while (q.find()) names.add(q.group(1));
        for (String k : dev.restjack.draconicascension.riftcharge.ChargeLogic.ORDER_KEYS) names.add("order_" + k);
        names.add("slot_charge");
        names.add("slot_discharge");
        int found = 0;
        for (String n : names) {
            if (!Files.exists(DIR.resolve(n + ".png"))) continue; // a word, not an icon
            found++;
            assertTrue(ChargeIcons.HD.contains(n), n + " is drawn but has no HD redraw");
        }
        assertTrue(found >= 14, "found the icon names (" + found + ")");
    }
}

package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * #493: Brandon's Core's look-at HUD box draws even with the game's HUD off, so it showed up in the wiki block pictures
 * of every block with HUD text. tools/capture_wiki.py turns it off in Brandon's Core's HUD settings file before the
 * game starts, and puts the file back after. This checks the tool still writes all three boxes off, at the path
 * Brandon's Core reads, around the game run.
 */
class CaptureHudOffTest {
    static final Path TOOL = Path.of("tools/capture_wiki.py");

    @Test
    void captureTurnsBrandonsCoreHudOff() throws IOException {
        String py = Files.readString(TOOL, StandardCharsets.UTF_8);
        assertTrue(py.contains("Path(\"config\") / \"brandon3055\" / \"hud_settings.json\""),
                "capture_wiki.py must write Brandon's Core's config/brandon3055/hud_settings.json");
        for (String box : new String[] {"item_hud", "block_hud", "block_item_hud"}) {
            assertTrue(py.matches("(?s).*\"brandonscore:" + box + "\": \"\\{enabled:0b,.*"),
                    "capture_wiki.py must turn brandonscore:" + box + " off");
        }
        int off = py.indexOf("old_hud = bc_hud_off(run_dir)");
        int game = py.indexOf("subprocess.run(mctest + [\"--scripts\", str(script)");
        int back = py.indexOf("bc_hud_restore(run_dir, old_hud)");
        assertTrue(off >= 0 && off < game && game < back,
                "run_steps must turn the HUD off before the capture run and restore it after");
    }
}

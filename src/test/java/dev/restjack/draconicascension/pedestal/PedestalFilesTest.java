package dev.restjack.draconicascension.pedestal;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The pedestal's and the tablet's GuideME pages show all four tiers, each with its recipe (GuideME only since #82).
 */
class PedestalFilesTest {
    private static final String[] KINDS = {"pedestal", "tablet"};

    private static String read(String path) throws Exception {
        try (InputStream in = PedestalFilesTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "missing " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void guideShowsEveryTier() throws Exception {
        for (String kind : KINDS) {
            String md = read("assets/draconicevolution/guides/draconicevolution/guide/equipment/dislocator_" + kind + ".md");
            for (String tier : PedestalLogic.TIER_NAMES) {
                String id = "draconicascension:" + tier + "_dislocator_" + kind;
                assertTrue(md.contains(id), "GuideME " + kind + " page shows " + id);
                assertTrue(md.contains("<Recipe id=\"draconicascension:" + kind + "/" + tier + "_dislocator_" + kind + "\""), "GuideME " + kind + " recipe " + tier);
            }
        }
    }
}

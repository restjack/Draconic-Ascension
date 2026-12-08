package dev.restjack.draconicascension.pedestal;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The pedestal's and the tablet's GuideME pages show all four tiers, each with its recipe (GuideME only since #82).
 * Their shown names are Portal Pedestal and Portal Tablet (#124; ids stay), and an empty pedestal says how points get
 * in (#84).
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

    private static final String LANG = "assets/draconicascension/lang/en_us.json";
    private static final String QUESTS = "draconicascension/install/config/ftbquests/quests/lang/en_us/chapters/draconic_ascension.json5";
    private static final String GUIDE = "assets/draconicevolution/guides/draconicevolution/guide/";

    /** #124: the shown names; block and item ids keep "dislocator". */
    @Test
    void shownNamesArePortalPedestalAndPortalTablet() throws Exception {
        JsonObject lang = JsonParser.parseString(read(LANG)).getAsJsonObject();
        for (String tier : PedestalLogic.TIER_NAMES) {
            String t = Character.toUpperCase(tier.charAt(0)) + tier.substring(1);
            assertEquals(t + " Portal Pedestal", lang.get("block.draconicascension." + tier + "_dislocator_pedestal").getAsString());
            assertEquals(t + " Portal Tablet", lang.get("item.draconicascension." + tier + "_dislocator_tablet").getAsString());
        }
        assertEquals("Portal Tablet", lang.get("screen.draconicascension.dislocator_tablet.title").getAsString());
        assertEquals("Portal Pedestal", lang.get("config.jade.plugin_draconicascension.dislocator_pedestal").getAsString());
        // no old name left in the lang file (but the JEI search aliases, #137), the quests or the guide's names (the
        // pedestal page may say what it was called)
        for (var e : lang.entrySet()) if (!e.getKey().startsWith(dev.restjack.draconicascension.compat.OldNames.KEY))
            for (String old : new String[]{"Advanced Dislocator Pedestal", "Draconic Tablet", "Dislocator Tablet"})
                assertFalse(e.getValue().getAsString().contains(old), e.getKey() + " still says " + old);
        String quests = read(QUESTS);
        for (String old : new String[]{"Advanced Dislocator Pedestal", "Draconic Tablet", "Dislocator Tablet", "Wyvern Dislocator Pedestal",
                "Draconic Dislocator Pedestal", "Chaotic Dislocator Pedestal"})
            assertFalse(quests.contains(old), "quests still say " + old);
        assertTrue(read(GUIDE + "equipment/dislocator_pedestal.md").contains("title: \"Portal Pedestal\""));
        assertTrue(read(GUIDE + "equipment/dislocator_tablet.md").contains("title: \"Portal Tablet\""));
    }

    /** #84: an empty pedestal says how points get in, and the guide and the block tooltip say it too. */
    @Test
    void emptyPedestalShowsTheWay() throws Exception {
        JsonObject lang = JsonParser.parseString(read(LANG)).getAsJsonObject();
        assertEquals("Right-click me with a Dislocator to add its points",
                lang.get("screen.draconicascension.dislocator_pedestal.sum.no_points").getAsString());
        assertTrue(lang.get("tooltip.draconicascension.dislocator_pedestal.add").getAsString().contains("Dislocator"));
        String md = read(GUIDE + "equipment/dislocator_pedestal.md");
        assertTrue(md.contains("## Quick start"), "guide quick start");
        assertTrue(md.indexOf("**Right-click the pedestal with a Dislocator**") < md.indexOf("**Add points page**"),
                "the guide leads with the right-click");
        // the info panel's quick start: 1. power it, 2. add points, 3. open a portal
        for (String[] k : new String[][]{{"info.power", "1. Power it"}, {"info.add", "2. Add points"}, {"info.open", "3. Open a portal"}})
            assertTrue(lang.get("screen.draconicascension.dislocator_pedestal." + k[0]).getAsString().startsWith(k[1]), k[0]);
    }
}

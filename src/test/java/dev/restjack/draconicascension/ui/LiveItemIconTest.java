package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #382 follow-up (job 382c): the screen export must never draw a compass, recovery compass or clock as an item (their
 * picture reads the live level, which the export's stand-in levels don't have: the {@code laser_wheel_no_modules} shot
 * crashed on the Laser Drill wheel's Undo slice). {@link LiveItemIcon} draws them as a fixed frame there.
 */
class LiveItemIconTest {
    private static final Path MAIN = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Pattern LIVE_ITEM = Pattern.compile("Items\\.(RECOVERY_COMPASS|COMPASS|CLOCK)\\b");
    /** Files that use a live-world item as a screen icon, and the drawing code that draws their icons. */
    private static final List<String> USERS = List.of("laserdrill/client/LaserDrillStrip.java", "gadget/client/TabletWheelView.java",
            "gadget/client/PedestalWheelView.java");
    private static final List<String> DRAWERS = List.of("client/RadialWheel.java", "gadget/client/PointText.java");

    @Test
    void liveItemsHaveAFixedFrame() {
        assertEquals("minecraft:item/recovery_compass_16", LiveItemIcon.frame("minecraft:recovery_compass"));
        assertEquals("minecraft:item/compass_16", LiveItemIcon.frame("minecraft:compass"));
        assertEquals("minecraft:item/clock_00", LiveItemIcon.frame("minecraft:clock"));
        assertNull(LiveItemIcon.frame("minecraft:stone"));
        assertNull(LiveItemIcon.frame("minecraft:lodestone"));
    }

    /** Each frame is the item's own texture; the GameTest {@code live_item_icon_atlas} checks the files are in the items atlas. */
    @Test
    void framesAreTheItemsOwnTextures() {
        for (String id : List.of("minecraft:recovery_compass", "minecraft:compass", "minecraft:clock"))
            assertTrue(LiveItemIcon.frame(id).startsWith("minecraft:item/" + id.substring("minecraft:".length()) + "_"), id);
    }

    @Test
    void drawUsesTheTextureId() throws IOException {
        String text = Files.readString(MAIN.resolve("ui/LiveItemIcon.java"));
        assertTrue(text.contains("Material.fromAtlas(atlas(), frame)"), "the fixed frame must use LiveItemIcon.atlas()");
        // AtlasIds.ITEMS is the atlas definition id (minecraft:items); BC's Material.fromAtlas -> AtlasManager.get needs the
        // texture id (TextureAtlas.LOCATION_ITEMS), or the export throws "Invalid atlas texture id" (job 382d). Unit tests
        // have no Minecraft classes; the GameTest live_item_icon_atlas checks the real id.
        assertTrue(text.contains("return TextureAtlas.LOCATION_ITEMS;"), "LiveItemIcon.atlas() must be the items atlas texture id");
        assertFalse(text.contains("AtlasIds"), "AtlasIds are atlas definition ids; Material.fromAtlas needs the texture id");
    }

    @Test
    void drawSwapsOnlyDuringTheExport() throws IOException {
        String text = Files.readString(MAIN.resolve("ui/LiveItemIcon.java"));
        assertTrue(text.contains("ScreenExport.running() ? frame("), "the fixed frame must be for the export only");
        assertTrue(text.contains("else r.renderItem(stack, x, y);"), "in play the real item must be drawn");
    }

    @Test
    void wheelIconsGoThroughLiveItemIcon() throws IOException {
        for (String f : DRAWERS) {
            String text = Files.readString(MAIN.resolve(f));
            assertTrue(text.contains("LiveItemIcon.draw("), f + " must draw icons with LiveItemIcon.draw");
            assertFalse(text.contains("renderItem(icon"), f + " draws an icon with renderItem; use LiveItemIcon.draw (#382)");
        }
    }

    @Test
    void noOtherScreenUsesALiveItem() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String rel = MAIN.relativize(p).toString().replace('\\', '/');
                if (USERS.contains(rel) || !rel.contains("client/")) continue;
                if (LIVE_ITEM.matcher(Files.readString(p)).find())
                    bad.add(rel + ": uses a compass or clock; draw it with LiveItemIcon.draw and add the file to LiveItemIconTest.USERS (#382)");
            }
        }
        assertEquals(List.of(), bad);
    }
}

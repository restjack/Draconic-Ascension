package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.data.AtlasIds;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * #382 follow-up (job 382d): the screen export draws the compass / recovery compass / clock as a fixed sprite with
 * BC's {@code Material.fromAtlas(LiveItemIcon.atlas(), frame)}. That asks the client's {@code AtlasManager}, which finds
 * an atlas by its texture id ({@code AtlasConfig.textureId}, e.g. {@code minecraft:textures/atlas/items.png}). Job 382c
 * passed {@code AtlasIds.ITEMS} ({@code minecraft:items}, the atlas definition id) and the export threw "Invalid atlas
 * texture id: minecraft:items". These tests read the atlas list the manager registers from (no client needed) and the
 * vanilla atlas definition and textures.
 */
public final class LiveItemIconGameTests {
    private LiveItemIconGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("live_item_icon_atlas", DAGameTests.AIR_5x4x5, 20, LiveItemIconGameTests::atlas),
                new DAGameTests.Test("live_item_icon_frames", DAGameTests.AIR_5x4x5, 20, LiveItemIconGameTests::frames));
    }

    /** LiveItemIcon.atlas() is a texture id AtlasManager registers, and it is the items atlas's. */
    static void atlas(GameTestHelper helper) {
        List<Identifier> textures = new ArrayList<>();
        Identifier definition = null;
        try {
            Field known = AtlasManager.class.getDeclaredField("KNOWN_ATLASES");
            known.setAccessible(true);
            for (Object c : (List<?>) known.get(null)) {
                Identifier tex = (Identifier) c.getClass().getMethod("textureId").invoke(c);
                textures.add(tex);
                if (tex.equals(LiveItemIcon.atlas())) definition = (Identifier) c.getClass().getMethod("definitionLocation").invoke(c);
            }
        } catch (ReflectiveOperationException e) {
            helper.fail("cannot read AtlasManager.KNOWN_ATLASES: " + e);
            return;
        }
        helper.assertTrue(textures.contains(LiveItemIcon.atlas()), LiveItemIcon.atlas() + " is not an atlas texture id; known: " + textures);
        helper.assertValueEqual(AtlasIds.ITEMS, definition, "atlas behind LiveItemIcon.atlas()");
        helper.assertFalse(textures.contains(AtlasIds.ITEMS), "a definition id is not a texture id (the 382c crash)");
        helper.succeed();
    }

    /** The items atlas loads textures/item as item/..., and the three frame textures are there. */
    static void frames(GameTestHelper helper) {
        try {
            // The test server hides client assets from the class loader (it only finds DE's and NeoForge's items.json),
            // so read the vanilla copy from the jar that holds the client classes.
            String def = vanilla(helper, "assets/minecraft/atlases/items.json");
            if (def == null) return;
            helper.assertTrue(def.replaceAll("\\s", "").contains("{\"type\":\"minecraft:directory\",\"prefix\":\"item/\",\"source\":\"item\"}"),
                    "the items atlas no longer loads textures/item as item/...: " + def);
            for (String id : List.of("minecraft:recovery_compass", "minecraft:compass", "minecraft:clock")) {
                String frame = LiveItemIcon.frame(id);
                helper.assertTrue(frame != null && frame.startsWith("minecraft:item/"), id + " frame " + frame);
                if (vanilla(helper, "assets/minecraft/textures/" + frame.substring("minecraft:".length()) + ".png") == null) return;
            }
        } catch (java.io.IOException e) {
            helper.fail(e.toString());
            return;
        }
        helper.succeed();
    }

    /** A file of the vanilla client jar (the jar or folder AtlasManager.class comes from), or null after failing the test. */
    private static String vanilla(GameTestHelper helper, String path) throws java.io.IOException {
        String self = "net/minecraft/client/resources/model/sprite/AtlasManager.class";
        java.net.URL cls = AtlasManager.class.getResource("AtlasManager.class");
        String url = cls == null ? "" : cls.toString();
        if (!url.endsWith(self)) { helper.fail("cannot find the client jar: " + url); return null; }
        try (InputStream in = java.net.URI.create(url.substring(0, url.length() - self.length()) + path).toURL().openStream()) {
            return new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
        } catch (java.io.FileNotFoundException e) {
            helper.fail(path + " is not in the vanilla client jar");
            return null;
        }
    }
}

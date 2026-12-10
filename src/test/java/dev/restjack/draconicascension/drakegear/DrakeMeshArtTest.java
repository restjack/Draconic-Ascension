package dev.restjack.draconicascension.drakegear;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.drakegear.client.DrakeChestpieceLayout;
import dev.restjack.draconicascension.drakegear.client.DrakeChestpieceLayout.Box;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #180: DA's own Drake gear meshes. The held models ({@code models/item/drake_mesh/}, from
 * {@code tools/make_drake_meshes.py}) are wired into the items behind the client option, use only DA's parts sheet,
 * and have the display contexts a held item needs; the worn chestpiece's boxes ({@link DrakeChestpieceLayout}) sit on
 * painted pixels of its texture and never share texture space by accident.
 */
class DrakeMeshArtTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/draconicascension");
    private static final Path MESHES = ASSETS.resolve("models/item/drake_mesh");
    private static final List<String> MODELS = List.of("pickaxe", "sword", "bow", "bow_pulling_0", "bow_pulling_1", "bow_pulling_2", "chestpiece");
    private static final Set<String> HELD = Set.of("firstperson_righthand", "firstperson_lefthand", "thirdperson_righthand",
            "thirdperson_lefthand", "ground", "fixed");

    private static JsonObject json(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    @Test
    void itemsSwitchBetweenOwnAndDraconic() throws IOException {
        for (String piece : List.of("pickaxe", "sword", "bow", "chestpiece")) {
            JsonObject model = json(ASSETS.resolve("items/drake_" + piece + ".json")).getAsJsonObject("model");
            assertEquals("minecraft:select", model.get("type").getAsString(), piece);
            assertEquals("gui", model.getAsJsonArray("cases").get(0).getAsJsonObject().get("when").getAsString(), piece + ": the inventory keeps the flat icon");
            JsonObject fallback = model.getAsJsonObject("fallback");
            assertEquals("minecraft:condition", fallback.get("type").getAsString(), piece);
            assertEquals("draconicascension:drake_own_look", fallback.get("property").getAsString(), piece);
            assertEquals("draconicascension:drake_tool", fallback.getAsJsonObject("on_false").get("type").getAsString(), piece + ": Draconic's look one switch away");
            List<String> own = new ArrayList<>();
            collectModels(fallback.get("on_true"), own);
            assertFalse(own.isEmpty(), piece);
            for (String id : own) {
                assertTrue(id.startsWith("draconicascension:item/drake_mesh/"), piece + " uses " + id);
                assertTrue(Files.exists(MESHES.resolve(id.substring(id.lastIndexOf('/') + 1) + ".json")), "missing " + id);
            }
            if (piece.equals("bow")) assertEquals(4, own.size(), "the bow's idle look and three pull stages");
        }
    }

    private static void collectModels(JsonElement e, List<String> out) {
        if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("type") && o.get("type").getAsString().equals("minecraft:model")) out.add(o.get("model").getAsString());
            for (var entry : o.entrySet()) collectModels(entry.getValue(), out);
        } else if (e.isJsonArray()) {
            for (JsonElement c : e.getAsJsonArray()) collectModels(c, out);
        }
    }

    @Test
    void meshesAreSound() throws IOException {
        assertTrue(Files.exists(ASSETS.resolve("textures/item/drake_gear_parts.png")), "the parts sheet");
        for (String name : MODELS) {
            JsonObject m = json(MESHES.resolve(name + ".json"));
            for (var t : m.getAsJsonObject("textures").entrySet())
                assertEquals("draconicascension:item/drake_gear_parts", t.getValue().getAsString(), name + ": only DA's parts sheet");
            assertTrue(m.getAsJsonObject("display").keySet().containsAll(HELD), name + ": every held, ground and frame view");
            JsonArray els = m.getAsJsonArray("elements");
            assertTrue(els.size() >= 8, name + ": a real mesh");
            int glowing = 0;
            for (JsonElement e : els) {
                JsonObject el = e.getAsJsonObject();
                for (String end : List.of("from", "to"))
                    for (JsonElement c : el.getAsJsonArray(end))
                        assertTrue(c.getAsDouble() >= -16 && c.getAsDouble() <= 32, name + ": element outside Minecraft's -16..32 box");
                if (el.has("rotation")) {
                    JsonObject r = el.getAsJsonObject("rotation");
                    assertTrue(r.has("origin") && r.has("z") && !r.has("axis"), name + ": a free z turn (Euler form)");
                }
                if (el.has("light_emission")) {
                    int l = el.get("light_emission").getAsInt();
                    assertTrue(l >= 0 && l <= 15, name);
                    glowing++;
                }
                JsonObject faces = el.getAsJsonObject("faces");
                assertEquals(6, faces.size(), name);
                for (var f : faces.entrySet()) {
                    JsonArray uv = f.getValue().getAsJsonObject().getAsJsonArray("uv");
                    for (JsonElement c : uv) assertTrue(c.getAsDouble() >= 0 && c.getAsDouble() <= 16, name + ": uv inside the sheet");
                    assertEquals("#parts", f.getValue().getAsJsonObject().get("texture").getAsString(), name);
                }
            }
            assertTrue(glowing > 0, name + ": the gems glow");
        }
    }

    /**
     * Every element is turned only about z, so all front and back faces lie in planes of constant z. Two elements whose
     * front (or back) faces share a plane and overlap would flicker (z-fighting, as ModelOverlapTest checks for blocks).
     */
    @Test
    void noFrontFacesFight() throws IOException {
        List<String> bad = new ArrayList<>();
        for (String name : MODELS) {
            JsonArray els = json(MESHES.resolve(name + ".json")).getAsJsonArray("elements");
            for (int i = 0; i < els.size(); i++)
                for (int j = i + 1; j < els.size(); j++) {
                    JsonObject a = els.get(i).getAsJsonObject(), b = els.get(j).getAsJsonObject();
                    for (String end : List.of("from", "to"))
                        if (Math.abs(a.getAsJsonArray(end).get(2).getAsDouble() - b.getAsJsonArray(end).get(2).getAsDouble()) < 1e-3
                                && overlap(outline(a), outline(b)))
                            bad.add(name + ": elements " + i + " and " + j + " (" + end + " face)");
                }
        }
        assertTrue(bad.isEmpty(), "z-fighting faces:\n" + String.join("\n", bad));
        JsonObject one = JsonParser.parseString("{\"from\":[0,0,7],\"to\":[4,4,9]}").getAsJsonObject();
        JsonObject turned = JsonParser.parseString("{\"from\":[2,2,7],\"to\":[6,6,9],\"rotation\":{\"origin\":[4,4,8],\"x\":0,\"y\":0,\"z\":45}}").getAsJsonObject();
        JsonObject apart = JsonParser.parseString("{\"from\":[5,0,7],\"to\":[9,4,9]}").getAsJsonObject();
        assertTrue(overlap(outline(one), outline(turned)), "the check sees an overlap");
        assertFalse(overlap(outline(one), outline(apart)), "and a gap");
    }

    /** The element's outline seen from the front: its x-y rectangle turned about z round its origin. */
    private static double[][] outline(JsonObject el) {
        JsonArray f = el.getAsJsonArray("from"), t = el.getAsJsonArray("to");
        double x0 = f.get(0).getAsDouble(), y0 = f.get(1).getAsDouble(), x1 = t.get(0).getAsDouble(), y1 = t.get(1).getAsDouble();
        double[][] p = {{x0, y0}, {x1, y0}, {x1, y1}, {x0, y1}};
        if (!el.has("rotation")) return p;
        JsonObject r = el.getAsJsonObject("rotation");
        double a = Math.toRadians(r.get("z").getAsDouble()), c = Math.cos(a), s = Math.sin(a);
        double ox = r.getAsJsonArray("origin").get(0).getAsDouble(), oy = r.getAsJsonArray("origin").get(1).getAsDouble();
        for (double[] q : p) {
            double x = q[0] - ox, y = q[1] - oy;
            q[0] = x * c - y * s + ox;
            q[1] = x * s + y * c + oy;
        }
        return p;
    }

    /** Separating axis test for two convex quads; touching edges do not count. */
    private static boolean overlap(double[][] a, double[][] b) {
        for (double[][] poly : List.of(a, b))
            for (int i = 0; i < 4; i++) {
                double nx = poly[(i + 1) % 4][1] - poly[i][1], ny = poly[i][0] - poly[(i + 1) % 4][0];
                double minA = Double.MAX_VALUE, maxA = -Double.MAX_VALUE, minB = Double.MAX_VALUE, maxB = -Double.MAX_VALUE;
                for (double[] q : a) { double d = nx * q[0] + ny * q[1]; minA = Math.min(minA, d); maxA = Math.max(maxA, d); }
                for (double[] q : b) { double d = nx * q[0] + ny * q[1]; minB = Math.min(minB, d); maxB = Math.max(maxB, d); }
                if (maxA <= minB + 1e-6 || maxB <= minA + 1e-6) return false;
            }
        return true;
    }

    @Test
    void wornBoxesSitOnPaintedPixels() throws IOException {
        BufferedImage img = ImageIO.read(ASSETS.resolve("textures/entity/drake_chestpiece.png").toFile());
        int size = DrakeChestpieceLayout.TEXTURE_SIZE;
        assertEquals(size, img.getWidth());
        assertEquals(size, img.getHeight());
        Map<Long, Box> owner = new HashMap<>();
        for (Box b : DrakeChestpieceLayout.BOXES) {
            for (int[] r : faces(b)) {
                for (int y = r[1]; y < r[1] + r[3]; y++)
                    for (int x = r[0]; x < r[0] + r[2]; x++) {
                        assertTrue(x < size && y < size, b.name() + " runs off the texture");
                        assertTrue((img.getRGB(x, y) >>> 24) > 0, b.name() + ": clear pixel at " + x + "," + y
                                + " (run tools/make_drake_meshes.py after changing DrakeChestpieceLayout)");
                        Box other = owner.putIfAbsent(((long) x << 32) | y, b);
                        if (other != null && other != b)
                            assertTrue(other.u() == b.u() && other.v() == b.v() && other.w() == b.w() && other.h() == b.h() && other.d() == b.d(),
                                    b.name() + " and " + other.name() + " overlap on the texture");
                    }
            }
        }
        assertTrue(DrakeChestpieceLayout.BOXES.stream().anyMatch(Box::glow), "some boxes glow");
    }

    /** Minecraft's box unwrap of a model box: up, down, then the four sides. */
    private static List<int[]> faces(Box b) {
        int u = b.u(), v = b.v(), w = b.w(), h = b.h(), d = b.d();
        return List.of(new int[]{u + d, v, w, d}, new int[]{u + d + w, v, w, d}, new int[]{u, v + d, d, h},
                new int[]{u + d, v + d, w, h}, new int[]{u + d + w, v + d, d, h}, new int[]{u + d + w + d, v + d, w, h});
    }

    @Test
    void clientOptionAndWornSwitch() throws IOException {
        assertEquals(DrakeLook.OWN, DrakeLook.DEFAULT, "picked for the owner: DA's own look by default");
        String look = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/LookConfig.java"));
        assertTrue(look.contains(".defineEnum(\"drakeLook\", DrakeLook.DEFAULT)"), "the client option");
        String gear = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/drakegear/DrakeGear.java"));
        assertTrue(gear.contains("return LookConfig.drakeLook() == DrakeLook.DRACONIC && wornVisible(entity, stack, slot);"),
                "Brandon's Core draws Draconic's worn model only in the Draconic look");
        String layer = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/drakegear/client/DrakeWornLayer.java"));
        assertTrue(layer.contains("LookConfig.drakeLook() != DrakeLook.OWN") && layer.contains("item.wornVisible(entity, stack, slot)"),
                "DA's worn layer draws only in the own look, with Draconic's Curios visibility rule");
    }
}

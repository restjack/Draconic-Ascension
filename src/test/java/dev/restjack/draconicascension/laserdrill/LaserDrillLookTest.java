package dev.restjack.draconicascension.laserdrill;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/**
 * #375 part 5: the Laser Drill's look in numbers ({@link LaserDrillLook}: spin-up, ring and crystal turns, bob, the
 * beam's sway and width, the Chaotic arcs, the outline box, the hum), and its files: the item definitions (flat icon in
 * a GUI slot, on the ground and in a frame; the shaft and the head renderer in a hand), the shaft textures, the hum.
 */
class LaserDrillLookTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/draconicascension");
    private static final float TWO_PI = (float) (Math.PI * 2);

    @Test
    void spinUpEasesBothWaysAndSnapsAtTheEnds() {
        float s = 0;
        for (int i = 0; i < 5; i++) s = LaserDrillLook.spinUp(s, true);
        assertTrue(s > 0.6F && s < 1F, "about half a second to most of the spin: " + s);
        for (int i = 0; i < 40; i++) s = LaserDrillLook.spinUp(s, true);
        assertEquals(1F, s);
        float down = LaserDrillLook.spinUp(1F, false);
        assertTrue(down < 1F && down > 0.5F, "slows, not stops: " + down);
        for (int i = 0; i < 40; i++) down = LaserDrillLook.spinUp(down, false);
        assertEquals(0F, down);
        assertEquals(0F, LaserDrillLook.extraTurn(0F));
        assertEquals(LaserDrillLook.RING_DRILLING, LaserDrillLook.extraTurn(1F));
        assertTrue(LaserDrillLook.RING_DRILLING > 5 * LaserDrillLook.RING_IDLE, "the rings spin much faster while drilling");
    }

    @Test
    void anglesStayInOneTurnAndMove() {
        for (float t : new float[]{0, 1, 999.5F, 123_456.7F}) {
            for (float extra : new float[]{0, 3, 900}) {
                float r = LaserDrillLook.ringAngle(t, extra), c = LaserDrillLook.crystalAngle(t, extra);
                assertTrue(r >= 0 && r < TWO_PI, "ring " + r);
                assertTrue(c >= 0 && c < TWO_PI, "crystal " + c);
            }
        }
        assertNotEquals(LaserDrillLook.ringAngle(10, 0), LaserDrillLook.ringAngle(11, 0), "the rings turn when idle");
        assertNotEquals(LaserDrillLook.ringAngle(10, 0), LaserDrillLook.ringAngle(10, 1), "and further with the drilling extra");
        assertEquals(1F, LaserDrillLook.wrap(1F + TWO_PI), 1e-5F);
        assertEquals(TWO_PI - 1F, LaserDrillLook.wrap(-1F), 1e-5F);
    }

    @Test
    void bobIsSmallAndRepeats() {
        float max = 0;
        for (int t = 0; t < 200; t++) max = Math.max(max, Math.abs(LaserDrillLook.bob(t)));
        assertTrue(max <= LaserDrillLook.BOB + 1e-6F && max > LaserDrillLook.BOB * 0.9F);
        assertEquals(LaserDrillLook.bob(7), LaserDrillLook.bob(7 + LaserDrillLook.BOB_TICKS), 1e-4F);
    }

    @Test
    void headSitsOnTheIconsHeadAndRingsTurnAboutTheShaft() {
        assertEquals(0.71875F, LaserDrillLook.HEAD_X);
        assertEquals(0.71875F, LaserDrillLook.HEAD_Y);
        assertEquals(1F, LaserDrillLook.AXIS_X * LaserDrillLook.AXIS_X + LaserDrillLook.AXIS_Y * LaserDrillLook.AXIS_Y
                + LaserDrillLook.AXIS_Z * LaserDrillLook.AXIS_Z, 1e-5F, "unit axis");
        assertTrue(LaserDrillLook.RING_INNER[0] < LaserDrillLook.RING_OUTER[0]);
        assertTrue(LaserDrillLook.HEAD_X + LaserDrillLook.RING_OUTER[0] <= 1F && LaserDrillLook.HEAD_Y + LaserDrillLook.RING_OUTER[0] <= 1F,
                "the rings stay inside the item's square");
        assertEquals(-1, LaserDrillLook.ringTint(0));
        assertEquals(-1, LaserDrillLook.ringTint(2));
        assertNotEquals(-1, LaserDrillLook.ringTint(LaserDrillMath.CHAOTIC), "Chaotic: black steel");
    }

    @Test
    void beamLagsAgainstTheTurnAndSwellsWithMovement() {
        assertTrue(LaserDrillLook.lag(10) < 0 && LaserDrillLook.lag(-10) > 0, "against the turn");
        assertEquals(-LaserDrillLook.MAX_LAG, LaserDrillLook.lag(1000));
        assertEquals(LaserDrillLook.MAX_LAG, LaserDrillLook.lag(-1000));
        assertEquals(0F, LaserDrillLook.lag(0));
        assertEquals(0F, LaserDrillLook.motion(0, 0));
        assertEquals(1F, LaserDrillLook.motion(90, 1), 1e-6F);
        assertTrue(LaserDrillLook.motion(15, 0) > LaserDrillLook.motion(0, 0.15F), "turning counts more than walking");
        assertEquals(5F, LaserDrillLook.ease(0, 10, 0.5F));
        float still = LaserDrillLook.beamWidth(0, 0, 0), moving = LaserDrillLook.beamWidth(0, 0, 1);
        assertEquals(LaserDrillLook.BEAM_WIDTH, still, 1e-6F);
        assertEquals(LaserDrillLook.BEAM_WIDTH * 1.35F, moving, 1e-6F);
        for (int t = 0; t < 100; t++) {
            float w = LaserDrillLook.beamWidth(t, 7, 0.5F);
            assertTrue(w >= LaserDrillLook.BEAM_WIDTH * 0.9F - 1e-6F && w <= LaserDrillLook.BEAM_WIDTH * 1.45F + 1e-6F, "width " + w);
        }
        assertTrue(LaserDrillLook.BEAM_WIDTH > 0.06F, "thicker than part 1's beam");
    }

    @Test
    void arcsAreFixedPerSeedLeaveTheFaceAndStayClose() {
        float[][] a = LaserDrillLook.arcs(42, 0, 1, 0), b = LaserDrillLook.arcs(42, 0, 1, 0), c = LaserDrillLook.arcs(43, 0, 1, 0);
        assertEquals(LaserDrillLook.ARCS, a.length);
        assertTrue(Arrays.deepEquals(a, b), "same seed, same arcs (every frame between two jumps)");
        assertFalse(Arrays.deepEquals(a, c), "the next jump has a new shape");
        for (long seed = 0; seed < 50; seed++) {
            for (float[] arc : LaserDrillLook.arcs(seed, 0, 1, 0)) {
                assertEquals((LaserDrillLook.ARC_KINKS + 1) * 3, arc.length);
                assertEquals(0F, arc[0]);
                assertEquals(0F, arc[1]);
                assertEquals(0F, arc[2]);
                int last = arc.length - 3;
                assertTrue(arc[last + 1] >= -0.1F * LaserDrillLook.ARC_REACH, "goes out of the top face, not into the block");
                for (int k = 0; k < arc.length; k += 3) {
                    double d = Math.sqrt(arc[k] * arc[k] + arc[k + 1] * arc[k + 1] + arc[k + 2] * arc[k + 2]);
                    assertTrue(d <= LaserDrillLook.ARC_REACH * 1.25, "close to the hit: " + d);
                }
            }
        }
    }

    @Test
    void outlineBoxCoversTheBlocks() {
        assertNull(LaserDrillLook.bounds(List.of()));
        List<LaserDrillMath.P> area = LaserDrillMath.area(new LaserDrillMath.P(10, 64, -5), 1, true, 1, 2); // the top face, 3x3, 2 deep
        assertArrayEquals(new int[]{9, 63, -6, 12, 65, -3}, LaserDrillLook.bounds(area));
        assertArrayEquals(new int[]{0, 0, 0, 1, 1, 1}, LaserDrillLook.bounds(List.of(new LaserDrillMath.P(0, 0, 0))));
        assertTrue(LaserDrillLook.outlineAlpha(true) > LaserDrillLook.outlineAlpha(false), "bright while drilling");
    }

    @Test
    void humRisesWithTheTierAndFollowsTheVolume() {
        for (int t = 1; t < LaserDrillMath.TIERS; t++) assertTrue(LaserDrillLook.humPitch(t) > LaserDrillLook.humPitch(t - 1));
        assertTrue(LaserDrillLook.humPitch(0) >= 0.5F && LaserDrillLook.humPitch(LaserDrillMath.CHAOTIC) <= 2F, "inside the game's pitch range");
        assertEquals(0F, LaserDrillLook.humVolume(0));
        assertEquals(0.4F, LaserDrillLook.humVolume(LaserDrillMath.MAX_VOLUME), 1e-6F);
        assertEquals(0.2F, LaserDrillLook.humVolume(50), 1e-6F);
    }

    // ------------------------------------------------------------------ files

    @Test
    void itemDefinitionsShowTheFlatIconInSlotsAndTheHeadInHand() throws IOException {
        for (int t = 0; t < LaserDrillMath.TIERS; t++) {
            String name = LaserDrillMath.TIER_NAMES[t] + "_laser_drill";
            JsonObject model = JsonParser.parseString(Files.readString(ASSETS.resolve("items/" + name + ".json"))).getAsJsonObject().getAsJsonObject("model");
            assertEquals("minecraft:select", model.get("type").getAsString());
            assertEquals("minecraft:display_context", model.get("property").getAsString());
            JsonObject flat = model.getAsJsonArray("cases").get(0).getAsJsonObject();
            assertEquals("[\"gui\",\"ground\",\"fixed\"]", flat.getAsJsonArray("when").toString());
            assertEquals("draconicascension:item/" + name, flat.getAsJsonObject("model").get("model").getAsString());
            JsonObject held = model.getAsJsonObject("fallback");
            assertEquals("minecraft:composite", held.get("type").getAsString());
            JsonObject special = held.getAsJsonArray("models").get(1).getAsJsonObject();
            assertEquals("draconicascension:laser_drill", special.getAsJsonObject("model").get("type").getAsString());
            assertEquals(t, special.getAsJsonObject("model").get("tier").getAsInt());
            assertEquals("draconicascension:item/" + name + "_held", special.get("base").getAsString());
            JsonObject heldModel = JsonParser.parseString(Files.readString(ASSETS.resolve("models/item/" + name + "_held.json"))).getAsJsonObject();
            assertEquals("draconicascension:item/" + name + "_shaft", heldModel.getAsJsonObject("textures").get("layer0").getAsString());
        }
    }

    /** #401: the Creative drill: Chaotic's head renderer with its Creative pink crystal (#503), its own icon and shaft, in both HD packs. */
    @Test
    void creativeDrillHasItsOwnLook() throws IOException {
        String name = "creative_laser_drill";
        JsonObject model = JsonParser.parseString(Files.readString(ASSETS.resolve("items/" + name + ".json"))).getAsJsonObject().getAsJsonObject("model");
        assertEquals("draconicascension:item/" + name, model.getAsJsonArray("cases").get(0).getAsJsonObject().getAsJsonObject("model").get("model").getAsString());
        JsonObject special = model.getAsJsonObject("fallback").getAsJsonArray("models").get(1).getAsJsonObject().getAsJsonObject("model");
        assertEquals(LaserDrillMath.CHAOTIC, special.get("tier").getAsInt());
        assertTrue(special.get("creative").getAsBoolean());
        JsonObject heldModel = JsonParser.parseString(Files.readString(ASSETS.resolve("models/item/" + name + "_held.json"))).getAsJsonObject();
        assertEquals("draconicascension:item/" + name + "_shaft", heldModel.getAsJsonObject("textures").get("layer0").getAsString());
        assertTrue(heldModel.has("display"), "held like the Chaotic drill");
        for (String f : new String[]{name + ".png", name + "_shaft.png"}) {
            assertTrue(Files.exists(ASSETS.resolve("textures/item/" + f)), f);
            for (String pack : new String[]{"src/hdpack", "src/hdpack64"})
                assertTrue(Files.exists(Path.of(pack, "assets/draconicascension/textures/item/" + f)), pack + " " + f);
        }
        assertNotEquals(dev.restjack.draconicascension.ui.TierColours.rgb(LaserDrillMath.CHAOTIC), LaserDrillLook.CREATIVE_RGB, "a beam of its own");
    }

    @Test
    void shaftTexturesAreTheIconWithoutTheHead() throws IOException {
        for (String tier : LaserDrillMath.TIER_NAMES) {
            BufferedImage icon = ImageIO.read(ASSETS.resolve("textures/item/" + tier + "_laser_drill.png").toFile());
            BufferedImage shaft = ImageIO.read(ASSETS.resolve("textures/item/" + tier + "_laser_drill_shaft.png").toFile());
            assertEquals(16, shaft.getWidth());
            assertEquals(16, shaft.getHeight());
            int iconHead = 0, shaftHead = 0, shaftBody = 0;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    boolean head = Math.hypot(x + 0.5 - 11.5, y + 0.5 - 4.5) < 2.0;
                    if (head && (icon.getRGB(x, y) >>> 24) > 0) iconHead++;
                    if (head && (shaft.getRGB(x, y) >>> 24) > 0) shaftHead++;
                    if (x < 8 && y > 7 && (shaft.getRGB(x, y) >>> 24) > 0) shaftBody++;
                }
            }
            assertTrue(iconHead >= 6, tier + ": the icon has its crystal");
            assertEquals(0, shaftHead, tier + ": the shaft leaves the head to the renderer");
            assertTrue(shaftBody > 10, tier + ": the shaft is there");
        }
    }

    /** Part 5b: the drills (icon and shaft), every laser module glyph and the module chips under them are in both HD packs. */
    @Test
    void hdPacksHaveTheDrillAndItsModules() throws IOException {
        List<String> want = new java.util.ArrayList<>();
        for (String tier : LaserDrillMath.TIER_NAMES) {
            want.add("item/" + tier + "_laser_drill.png");
            want.add("item/" + tier + "_laser_drill_shaft.png");
            want.add("module/base_" + tier + ".png");
        }
        try (var files = Files.list(ASSETS.resolve("textures/module"))) {
            files.map(f -> f.getFileName().toString()).filter(n -> n.contains("_laser_")).forEach(n -> want.add("module/" + n));
        }
        assertTrue(want.size() >= 12 + 20, "the drills, the chips and the 20 module glyphs: " + want.size());
        for (int scale : new int[]{2, 4}) {
            Path pack = Path.of(scale == 2 ? "src/hdpack" : "src/hdpack64", "assets/draconicascension/textures");
            for (String rel : want) {
                Path hd = pack.resolve(rel);
                assertTrue(Files.exists(hd), hd + " (run tools/make_hd_pack.py)");
                BufferedImage img = ImageIO.read(hd.toFile());
                assertEquals(16 * scale, img.getWidth(), hd.toString());
            }
        }
    }

    @Test
    void humIsAVanillaSoundWithASubtitle() throws IOException {
        JsonObject sounds = JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"))).getAsJsonObject();
        JsonObject hum = sounds.getAsJsonObject("item.laser_drill.hum");
        assertNotNull(hum);
        JsonObject sound = hum.getAsJsonArray("sounds").get(0).getAsJsonObject();
        assertEquals("event", sound.get("type").getAsString(), "a vanilla sound event, no DA sound file");
        assertTrue(sound.get("name").getAsString().startsWith("minecraft:"));
        String key = hum.get("subtitle").getAsString();
        assertTrue(JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"))).getAsJsonObject().has(key), key);
    }
}

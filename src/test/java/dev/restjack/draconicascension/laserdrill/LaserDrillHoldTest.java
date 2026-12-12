package dev.restjack.draconicascension.laserdrill;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** #402: the beam starts at the first-person crystal; the forward push while firing. */
class LaserDrillHoldTest {
    private static final double E = 1e-9;

    private static double[] crystal(boolean right, float push, double[] sway, double[] bob, double k) {
        return LaserDrillHold.firstPerson(LaserDrillHold.handPose(right, 0F, push), LaserDrillHold.crystalOnItem(0F), sway, bob, k);
    }

    @Test
    void matrixMathsHoldsTogether() {
        double[] m = LaserDrillHold.mul(LaserDrillHold.translate(1, 2, 3), LaserDrillHold.mul(LaserDrillHold.rotY(30), LaserDrillHold.scale(2, 0.5, 1)));
        double[] p = {0.3, -0.7, 1.1};
        double[] back = LaserDrillHold.apply(LaserDrillHold.invert(m), LaserDrillHold.apply(m, p));
        for (int i = 0; i < 3; i++) assertEquals(p[i], back[i], 1e-12);
        double[] x = LaserDrillHold.apply(LaserDrillHold.rotY(90), new double[]{0, 0, -1});
        assertEquals(-1, x[0], E); // a quarter turn left about y takes forward (-z) to the left (-x), as Axis.YP
        double[] z = LaserDrillHold.apply(LaserDrillHold.rotX(90), new double[]{0, 1, 0});
        assertEquals(1, z[2], E);
    }

    @Test
    void rightHandCrystalSitsRightBelowAndInFront() {
        double[] none = LaserDrillHold.identity();
        double[] r = crystal(true, 0F, none, none, 1);
        assertTrue(r[0] > 0.2 && r[1] < 0 && r[2] < -0.4, "right, below the middle, in front: " + java.util.Arrays.toString(r));
        double[] l = crystal(false, 0F, none, none, 1);
        assertTrue(l[0] < -0.2 && l[1] < 0 && l[2] < -0.4, "left hand: on the left " + java.util.Arrays.toString(l));
        // the crystal is up and to the inside of the hand's place (the drill's head is at the top of the held item)
        assertTrue(r[1] > LaserDrillHold.ARM_Y, "above the hand's place: " + r[1]);
        // the old guessed start (0.3 right, 0.2 down, 0.6 forward) was below and left of the crystal on screen (in the
        // pose of the time, vanilla's handheld; #397 then made the drill smaller)
        double[] vanilla = LaserDrillHold.firstPerson(LaserDrillHold.handPose(true, 0F, 0F, LaserDrillHold.VANILLA_FIRST_PERSON_RIGHT),
                LaserDrillHold.crystalOnItem(0F), none, none, 1);
        double[] old = LaserDrillHold.screen(new double[]{0.3, -0.2, -0.6}, 70, 16 / 9.0), then = LaserDrillHold.screen(vanilla, 70, 16 / 9.0);
        assertTrue(old[0] < then[0] && old[1] < then[1], "the owner saw it start below-left of the crystal");
        // #397: smaller, towards the hand (the drill's foot, at the bottom-right): the crystal on screen sits lower
        double[] now = LaserDrillHold.screen(r, 70, 16 / 9.0);
        assertTrue(now[1] < then[1] - 0.1 && now[0] > 0.5, "lower, still on the hand's side: " + java.util.Arrays.toString(now)
                + " was " + java.util.Arrays.toString(then));
    }

    @Test
    void sameScreenSpotForEveryFovAndWhileBobbing() {
        double[] sway = LaserDrillHold.sway(4F, -7F);
        for (float fov : new float[]{30, 70, 90, 110, 140}) {
            for (float walk : new float[]{0F, 0.3F, 1.7F}) {
                double[] bob = LaserDrillHold.viewBob(walk, 0.1F);
                double k = LaserDrillHold.fovScale(fov, LaserDrillHold.HUD_FOV);
                double[] hand = LaserDrillHold.handPose(true, 0.1F, 0.5F), item = LaserDrillHold.crystalOnItem(13F);
                // where the hand renderer draws the crystal: hud projection of bob * sway * hand * item
                double[] drawn = LaserDrillHold.screen(LaserDrillHold.apply(LaserDrillHold.mul(bob, LaserDrillHold.mul(sway, hand)), item),
                        LaserDrillHold.HUD_FOV, 16 / 9.0);
                // where the world draws the beam's start: the world projection of bob * the point
                double[] start = LaserDrillHold.firstPerson(hand, item, sway, bob, k);
                double[] seen = LaserDrillHold.screen(LaserDrillHold.apply(bob, start), fov, 16 / 9.0);
                assertArrayEquals(drawn, seen, 1e-9, "fov " + fov + " walk " + walk);
            }
        }
    }

    /** #397: the smaller held drill (and vanilla's old pose), both hands, bob on and off: the beam still starts on the crystal's pixel. */
    @Test
    void sameScreenSpotAtTheSmallerHeldSizeBothHands() {
        float[][] poses = {LaserDrillHold.FIRST_PERSON_RIGHT, LaserDrillHold.VANILLA_FIRST_PERSON_RIGHT};
        double[] sway = LaserDrillHold.sway(-3F, 5F);
        for (float[] right : poses) {
            for (boolean isRight : new boolean[]{true, false}) {
                double[] hand = LaserDrillHold.handPose(isRight, 0.2F, 0.7F, isRight ? right : LaserDrillHold.leftOf(right));
                double[] item = LaserDrillHold.crystalOnItem(29F);
                for (float fov : new float[]{30, 50, 70, 90, 110, 140}) {
                    for (boolean bobOn : new boolean[]{true, false}) {
                        double[] bob = bobOn ? LaserDrillHold.viewBob(0.9F, 0.08F) : LaserDrillHold.identity();
                        double[] drawn = LaserDrillHold.screen(LaserDrillHold.apply(LaserDrillHold.mul(bob, LaserDrillHold.mul(sway, hand)), item),
                                LaserDrillHold.HUD_FOV, 16 / 9.0);
                        double[] start = LaserDrillHold.firstPerson(hand, item, sway, bob, LaserDrillHold.fovScale(fov, LaserDrillHold.HUD_FOV));
                        double[] seen = LaserDrillHold.screen(LaserDrillHold.apply(bob, start), fov, 16 / 9.0);
                        assertArrayEquals(drawn, seen, 1e-9, "scale " + right[6] + " right " + isRight + " fov " + fov + " bob " + bobOn);
                    }
                }
            }
        }
        // the default pose is the smaller one
        assertArrayEquals(LaserDrillHold.handPose(false, 0F, 0F), LaserDrillHold.handPose(false, 0F, 0F, LaserDrillHold.FIRST_PERSON_LEFT), E);
    }

    /** #397: a quarter smaller, the grip stays where vanilla held it (both hands), so the drill shrinks towards the hand. */
    @Test
    void smallerDrillKeepsItsGrip() {
        float[] old = LaserDrillHold.VANILLA_FIRST_PERSON_RIGHT, now = LaserDrillHold.FIRST_PERSON_RIGHT;
        double[] grip = {LaserDrillHold.GRIP[0], LaserDrillHold.GRIP[1], LaserDrillHold.GRIP[2]};
        for (boolean right : new boolean[]{true, false}) {
            double[] was = LaserDrillHold.handPose(right, 0F, 0F, right ? old : LaserDrillHold.leftOf(old));
            double[] is = LaserDrillHold.handPose(right, 0F, 0F, right ? now : LaserDrillHold.leftOf(now));
            double[] g0 = LaserDrillHold.apply(was, grip), g1 = LaserDrillHold.apply(is, grip);
            for (int i = 0; i < 3; i++) assertEquals(g0[i], g1[i], 1e-3, "grip kept, right " + right + " axis " + i);
            double[] c0 = LaserDrillHold.apply(was, LaserDrillHold.crystalOnItem(0F)), c1 = LaserDrillHold.apply(is, LaserDrillHold.crystalOnItem(0F));
            assertEquals(LaserDrillHold.FIRST_PERSON_SHRINK * dist(g0, c0), dist(g1, c1), 1e-3, "the head comes a quarter nearer the hand");
        }
    }

    private static double dist(double[] a, double[] b) {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }

    @Test
    void atTheHandsOwnFovTheBobCancels() {
        double[] none = LaserDrillHold.identity(), sway = LaserDrillHold.sway(2F, 3F);
        double[] still = crystal(true, 0F, sway, none, 1), bobbing = crystal(true, 0F, sway, LaserDrillHold.viewBob(0.4F, 0.1F), 1);
        assertArrayEquals(still, bobbing, 1e-9);
        double[] wide = crystal(true, 0F, sway, none, 2);
        assertEquals(still[0] * 2, wide[0], E, "a wider view moves it out sideways");
        assertEquals(still[1] * 2, wide[1], E);
        assertEquals(still[2], wide[2], E, "at the same depth");
    }

    @Test
    void pushMovesTheCrystalForwardOnly() {
        double[] none = LaserDrillHold.identity();
        double[] rest = crystal(true, 0F, none, none, 1), pushed = crystal(true, 1F, none, none, 1);
        assertEquals(rest[0], pushed[0], E);
        assertEquals(rest[1], pushed[1], E);
        assertEquals(rest[2] - LaserDrillHold.PUSH, pushed[2], 1e-6, "forward is -z");
        assertTrue(LaserDrillHold.PUSH <= 0.1F, "subtle");
        assertEquals(0.07F * LaserDrillHold.FIRST_PERSON_SHRINK, LaserDrillHold.PUSH, 1e-6F, "#397: scaled with the smaller drill");
    }

    @Test
    void pushEasesInFastAndBackSlower() {
        float p = 0;
        int in = 0;
        while (p < 1F) {
            p = LaserDrillHold.push(p, true);
            in++;
        }
        int out = 0;
        while (p > 0F) {
            p = LaserDrillHold.push(p, false);
            out++;
        }
        assertTrue(in >= 3 && in <= 10, "in over a few ticks: " + in);
        assertTrue(out > in && out <= 30, "back slower, within a second and a half: " + out);
        assertEquals(1F, LaserDrillHold.push(1F, true), "steady while firing: no shake on a long dig");
        assertEquals(0F, LaserDrillHold.push(0F, false));
        assertEquals(0F, LaserDrillHold.pushOffset(0F));
        assertEquals(LaserDrillHold.PUSH, LaserDrillHold.pushOffset(1F), 1e-7F);
        float last = 0;
        for (int i = 1; i <= 20; i++) {
            float o = LaserDrillHold.pushOffset(i / 20F);
            assertTrue(o >= last, "never moves back while the push grows");
            last = o;
        }
    }

    @Test
    void crystalIsTheRenderersHead() {
        double[] c = LaserDrillHold.crystalOnItem(0F);
        assertEquals(LaserDrillLook.HEAD_X, c[0], 1e-6);
        assertEquals(LaserDrillLook.HEAD_Y, c[1], 1e-6);
        assertEquals(LaserDrillLook.HEAD_Z, c[2], 1e-6);
        double[] b = LaserDrillHold.crystalOnItem(LaserDrillLook.BOB_TICKS / 4);
        assertEquals(LaserDrillLook.HEAD_X + LaserDrillLook.AXIS_X * LaserDrillLook.BOB, b[0], 1e-6, "bobs along the shaft");
    }

    /**
     * The held pose's numbers are the held model's display block (#397: every tier sets first person only; the rest is
     * the parent's, {@code minecraft:item/handheld}).
     */
    @Test
    void firstPersonNumbersMatchTheHeldModels() throws Exception {
        for (String tier : LaserDrillMath.TIER_NAMES) {
            JsonObject model = JsonParser.parseString(Files.readString(Path.of(
                    "src/main/resources/assets/draconicascension/models/item/" + tier + "_laser_drill_held.json"))).getAsJsonObject();
            assertEquals("minecraft:item/handheld", model.get("parent").getAsString(), tier);
            assertTrue(model.has("display"), tier + ": sets the smaller first-person pose");
            JsonObject d = model.getAsJsonObject("display");
            check(tier, d.getAsJsonObject("firstperson_righthand"), LaserDrillHold.FIRST_PERSON_RIGHT);
            check(tier, d.getAsJsonObject("firstperson_lefthand"), LaserDrillHold.FIRST_PERSON_LEFT);
            assertEquals(2, d.size(), tier + ": third person, ground, frame and GUI stay the parent's");
        }
        float[] r = LaserDrillHold.FIRST_PERSON_RIGHT, v = LaserDrillHold.VANILLA_FIRST_PERSON_RIGHT;
        for (int i = 0; i < 3; i++) {
            assertEquals(v[i], r[i], 0F, "same turn as vanilla's handheld");
            assertEquals(v[6 + i] * LaserDrillHold.FIRST_PERSON_SHRINK, r[6 + i], 0.005F, "a quarter smaller");
        }
        assertEquals(1.13F, r[3], 0F, "same sideways place");
        assertArrayEquals(LaserDrillHold.leftOf(r), LaserDrillHold.FIRST_PERSON_LEFT, "the left hand mirrors the right");
        assertFalse(LaserDrillHold.FIRST_PERSON_LEFT[1] == LaserDrillHold.FIRST_PERSON_RIGHT[1]);
    }

    private static void check(String tier, JsonObject t, float[] want) {
        assertTrue(t != null, tier + ": the display block sets both first-person hands");
        String[] keys = {"rotation", "translation", "scale"};
        for (int k = 0; k < 3; k++)
            for (int i = 0; i < 3; i++)
                assertEquals(want[k * 3 + i], t.getAsJsonArray(keys[k]).get(i).getAsFloat(), 1e-6F, tier + " " + keys[k]);
    }
}

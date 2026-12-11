package dev.restjack.draconicascension.deco;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #365: the maths that turns the Decorative Crystal's captured Still look into chunk-mesh vertices. The block renderer
 * draws a vertex v at pose(camera) x place(facing, tilt, style) x v and lights it in the entity shader; the static mesh
 * stores place x v (the chunk adds the block's place) and the same light worked out once. These check the two agree
 * within a small epsilon, with the placement steps rebuilt here in doubles (the client's PoseStack is not on the test
 * classpath).
 */
class DecoStaticGeoTest {
    private static final double EPS = 1e-5;

    // ---------------------------------------------------------------- the block renderer's placement, in doubles

    /** A 4x4 matrix, row-major doubles, as the pose stack would multiply it (m = m x step). */
    private static double[][] identity() {
        return new double[][]{{1, 0, 0, 0}, {0, 1, 0, 0}, {0, 0, 1, 0}, {0, 0, 0, 1}};
    }

    private static double[][] mul(double[][] a, double[][] b) {
        double[][] r = new double[4][4];
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 4; j++)
                for (int k = 0; k < 4; k++) r[i][j] += a[i][k] * b[k][j];
        return r;
    }

    private static double[][] translate(double x, double y, double z) {
        double[][] t = identity();
        t[0][3] = x;
        t[1][3] = y;
        t[2][3] = z;
        return t;
    }

    private static double[][] rotX(double deg) {
        double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
        return new double[][]{{1, 0, 0, 0}, {0, c, -s, 0}, {0, s, c, 0}, {0, 0, 0, 1}};
    }

    private static double[][] rotY(double deg) {
        double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
        return new double[][]{{c, 0, s, 0}, {0, 1, 0, 0}, {-s, 0, c, 0}, {0, 0, 0, 1}};
    }

    /** DecoLooks.place, step by step (facing: down, up, north, south, west, east). */
    private static double[][] place(int facing, boolean tilted, int style) {
        int xs = facing == 1 ? 0 : facing == 0 ? 2 : 1;
        int ys = facing == 3 ? 2 : facing == 5 ? 1 : facing == 4 ? 3 : 0;
        double[][] m = identity();
        if (xs != 0 || ys != 0) {
            m = mul(m, translate(0.5, 0.5, 0.5));
            if (ys != 0) m = mul(m, rotY(-90 * ys));
            if (xs != 0) m = mul(m, rotX(-90 * xs));
            m = mul(m, translate(-0.5, -0.5, -0.5));
        }
        if (tilted) {
            double foot = DecoCrystalLook.FOOT / 16;
            m = mul(m, translate(0.5, foot, 0.5));
            m = mul(m, rotX(-DecoCrystalLook.TILT_DEG));
            m = mul(m, translate(-0.5, -foot, -0.5));
        }
        return mul(m, translate(0, DecoCrystalLook.SHIFT[style] / 16, 0));
    }

    /** The matrix as joml's get(float[]) gives it: column-major floats. */
    private static float[] columnMajor(double[][] m) {
        float[] f = new float[16];
        for (int c = 0; c < 4; c++)
            for (int r = 0; r < 4; r++) f[c * 4 + r] = (float) m[r][c];
        return f;
    }

    private static double[] apply(double[][] m, double x, double y, double z) {
        return new double[]{m[0][0] * x + m[0][1] * y + m[0][2] * z + m[0][3], m[1][0] * x + m[1][1] * y + m[1][2] * z + m[1][3],
                m[2][0] * x + m[2][1] * y + m[2][2] * z + m[2][3]};
    }

    /** Some look-space points: the crystal's foot, its top, a corner of its ring and points off the axis. */
    private static final float[] POINTS = {0.5F, 0.1875F, 0.5F, 0.5F, 1.2F, 0.5F, 0.1F, 0.6F, 0.9F, -0.25F, 0.3F, 1.25F, 0.73F, 0.01F, 0.27F};

    @Test
    void staticVerticesSitWhereTheBlockRendererDrawsThem() {
        for (int style = 0; style < DecoCrystalLook.STYLES.size(); style++)
            for (int facing = 0; facing < 6; facing++)
                for (boolean tilted : new boolean[]{false, true}) {
                    double[][] m = place(facing, tilted, style);
                    float[] cm = columnMajor(m), out = new float[POINTS.length];
                    for (int i = 0; i < POINTS.length; i += 3) {
                        DecoStaticGeo.placePoint(cm, POINTS, i, out, i);
                        // the block renderer: the camera pose (a translation to the block) times place times the vertex;
                        // the chunk mesh adds the same block offset, so the vertex inside the block must match
                        double[] want = apply(m, POINTS[i], POINTS[i + 1], POINTS[i + 2]);
                        for (int a = 0; a < 3; a++)
                            assertEquals(want[a], out[i + a], EPS, "style " + style + " facing " + facing + " tilt " + tilted + " point " + i / 3);
                    }
                }
    }

    @Test
    void theFootStandsOnTheFaceItWasPlacedOn() {
        // the untilted foot centre (0.5, 0, 0.5) before the shift: the block's face centre the crystal stands on
        double[][] want = {{0.5, 1, 0.5}, {0.5, 0, 0.5}, {0.5, 0.5, 1}, {0.5, 0.5, 0}, {1, 0.5, 0.5}, {0, 0.5, 0.5}};
        for (int facing = 0; facing < 6; facing++) {
            double[][] m = place(facing, false, DecoCrystalLook.CONDUCTOR); // shift 0
            float[] out = new float[3];
            DecoStaticGeo.placePoint(columnMajor(m), new float[]{0.5F, 0F, 0.5F}, 0, out, 0);
            for (int a = 0; a < 3; a++) assertEquals(want[facing][a], out[a], EPS, "facing " + facing);
        }
    }

    @Test
    void normalsTurnWithThePlacementAndStayUnitLength() {
        for (int facing = 0; facing < 6; facing++)
            for (boolean tilted : new boolean[]{false, true}) {
                double[][] m = place(facing, tilted, 0);
                // the normal matrix of a turn-and-move pose is its 3x3 turn (column-major)
                float[] n9 = new float[9];
                for (int c = 0; c < 3; c++)
                    for (int r = 0; r < 3; r++) n9[c * 3 + r] = (float) m[r][c];
                float[] in = {0, 2, 0, 0.6F, 0, 0.8F}, out = new float[6];
                DecoStaticGeo.placeNormal(n9, in, 0, out, 0);
                DecoStaticGeo.placeNormal(n9, in, 3, out, 3);
                for (int v = 0; v < 2; v++) {
                    double x = in[v * 3], y = in[v * 3 + 1], z = in[v * 3 + 2], len = Math.sqrt(x * x + y * y + z * z);
                    double[] want = apply(m, x / len, y / len, z / len), origin = apply(m, 0, 0, 0);
                    for (int a = 0; a < 3; a++) assertEquals(want[a] - origin[a], out[v * 3 + a], EPS, "facing " + facing + " tilt " + tilted);
                }
            }
    }

    // ---------------------------------------------------------------- light

    @Test
    void diffuseIsTheEntityShadersLight() {
        double l0y = 1 / Math.sqrt(0.04 + 1 + 0.49); // both lights have y 1 over the same length
        assertEquals(Math.min(1, 2 * l0y * 0.6 + 0.4), DecoStaticGeo.diffuse(0, 1, 0), 1e-6, "a face up");
        assertEquals(0.4, DecoStaticGeo.diffuse(0, -1, 0), 1e-6, "a face down: ambient only");
        // the lights lean opposite ways along z, so north and south faces get the same; east and west too
        assertEquals(DecoStaticGeo.diffuse(0, 0, 1), DecoStaticGeo.diffuse(0, 0, -1), 1e-6);
        assertEquals(DecoStaticGeo.diffuse(1, 0, 0), DecoStaticGeo.diffuse(-1, 0, 0), 1e-6);
        for (float x = -1; x <= 1; x += 0.25F)
            for (float z = -1; z <= 1; z += 0.25F) {
                float y = (float) Math.sqrt(Math.max(0, 1 - x * x - z * z));
                float d = DecoStaticGeo.diffuse(x, y, z);
                assertTrue(d >= 0.4F - 1e-6 && d <= 1F, "in range: " + d);
            }
    }

    @Test
    void shadeKeepsAlphaAndMatchesTheShaderWithinOneStep() {
        int[] colours = {0xFFFFFFFF, 0x80FF8040, 0x40123456, 0xFF000000, 0xC0A0B0C0};
        for (int c : colours)
            for (float f = 0.4F; f <= 1F; f += 0.05F) {
                int s = DecoStaticGeo.shade(c, f);
                assertEquals(c >>> 24, s >>> 24, "alpha kept");
                for (int shift : new int[]{16, 8, 0}) {
                    double shader = (c >> shift & 255) * f; // the entity shader: vertex colour x light, at full float precision
                    assertEquals(shader, s >> shift & 255, 0.5 + 1e-6, "channel " + shift + " of " + Integer.toHexString(c) + " at " + f);
                }
            }
        assertEquals(0xFFFFFFFF, DecoStaticGeo.shade(0xFFFFFFFF, 1F));
    }

    @Test
    void emissionKeepsTheLookOwnLightButNotTheWorldMarker() {
        assertEquals(15, DecoStaticGeo.emission(0x00F000F0), "full bright");
        assertEquals(15, DecoStaticGeo.emission(0xF000F0), "the item's full bright");
        assertEquals(7, DecoStaticGeo.emission(0x00000070));
        assertEquals(0, DecoStaticGeo.emission(DecoStaticGeo.WORLD_LIGHT), "the world's light: none of its own");
        assertNotEquals(15, DecoStaticGeo.WORLD_LIGHT >> 4 & 15, "the marker is not a full-bright light");
    }

    // ---------------------------------------------------------------- texture corners, faces, lines, keys

    @Test
    void wrapUvMovesAQuadIntoOneCopyOfTheTexture() {
        float[] inside = {0.1F, 0.2F, 0.9F, 0.2F, 0.9F, 0.8F, 0.1F, 0.8F};
        float[] copy = inside.clone();
        DecoStaticGeo.wrapUv(copy, 0);
        assertArrayEquals(inside, copy, "already inside: unchanged");
        float[] shifted = {2.1F, -0.8F, 2.9F, -0.8F, 2.9F, -0.2F, 2.1F, -0.2F};
        DecoStaticGeo.wrapUv(shifted, 0);
        float[] want = {0.1F, 0.2F, 0.9F, 0.2F, 0.9F, 0.8F, 0.1F, 0.8F};
        for (int i = 0; i < 8; i++) assertEquals(want[i], shifted[i], 1e-5, "corner value " + i);
        float[] wide = {0.5F, 0F, 1.5F, 0F, 1.5F, 1F, 0.5F, 1F};
        DecoStaticGeo.wrapUv(wide, 0);
        for (float v : wide) assertTrue(v >= 0 && v <= 1, "clamped into the texture: " + v);
    }

    @Test
    void faceIsTheNearestDirection() {
        assertEquals(0, DecoStaticGeo.face(0, -1, 0));
        assertEquals(1, DecoStaticGeo.face(0.2F, 0.9F, 0.1F));
        assertEquals(2, DecoStaticGeo.face(0.1F, 0.2F, -0.9F));
        assertEquals(3, DecoStaticGeo.face(0, 0, 1));
        assertEquals(4, DecoStaticGeo.face(-1, 0.1F, 0));
        assertEquals(5, DecoStaticGeo.face(0.8F, 0.3F, -0.4F));
    }

    @Test
    void windingNormalIsCounterClockwiseFront() {
        float[] up = {0, 0, 0, 0, 0, 1, 1, 0, 1, 1, 0, 0}; // a floor quad as Minecraft winds the up face
        float[] n = DecoStaticGeo.windingNormal(up, 0);
        assertArrayEquals(new float[]{0, 1, 0}, n, 1e-6F);
        assertArrayEquals(new float[]{0, -1, 0}, DecoStaticGeo.windingNormal(DecoStaticGeo.reversed(up), 0), 1e-6F);
    }

    @Test
    void tubesFaceOutwardAroundTheLine() {
        float[][] lines = {{0, 0, 0, 0, 1, 0}, {0.1F, 0.2F, 0.3F, 0.7F, 0.4F, 0.2F}, {0, 0, 0, 0, 0.2F, 0.9F}, {0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F}};
        for (float[] l : lines) {
            float[][] t = DecoStaticGeo.tube(l[0], l[1], l[2], l[3], l[4], l[5], DecoStaticGeo.LINE_HALF);
            double dx = l[3] - l[0], dy = l[4] - l[1], dz = l[5] - l[2], len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1e-5) {
                assertNull(t, "a point has no tube");
                continue;
            }
            assertEquals(48, t[0].length);
            assertEquals(12, t[1].length);
            dx /= len;
            dy /= len;
            dz /= len;
            for (int q = 0; q < 4; q++) {
                float[] w = DecoStaticGeo.windingNormal(t[0], q * 12);
                double dot = w[0] * t[1][q * 3] + w[1] * t[1][q * 3 + 1] + w[2] * t[1][q * 3 + 2];
                assertEquals(1, dot, 1e-4, "side " + q + " faces out");
                // the outward normal points away from the line, across it
                assertEquals(0, t[1][q * 3] * dx + t[1][q * 3 + 1] * dy + t[1][q * 3 + 2] * dz, 1e-5, "normal across the line");
                for (int k = 0; k < 4; k++) {
                    int o = q * 12 + k * 3;
                    double px = t[0][o] - l[0], py = t[0][o + 1] - l[1], pz = t[0][o + 2] - l[2];
                    double along = px * dx + py * dy + pz * dz;
                    double off = Math.sqrt(Math.max(0, px * px + py * py + pz * pz - along * along));
                    assertEquals(DecoStaticGeo.LINE_HALF * Math.sqrt(2), off, 1e-6, "corner on the tube's edge");
                    assertTrue(along > -1e-5 && along < len + 1e-5, "corner between the ends");
                }
            }
        }
    }

    @Test
    void keysRoundTripAndAreAllDifferent() {
        Set<Integer> seen = new HashSet<>();
        for (int style = 0; style < DecoCrystalLook.STYLES.size(); style++)
            for (int tier = 0; tier < 4; tier++)
                for (int facing = 0; facing < DecoStaticGeo.FACINGS; facing++)
                    for (boolean tilted : new boolean[]{false, true}) {
                        int key = DecoStaticGeo.key(style, tier, facing, tilted);
                        assertTrue(key >= 0 && key < DecoStaticGeo.KEYS, "key " + key);
                        assertTrue(seen.add(key), "key used twice: " + key);
                        assertEquals(style, DecoStaticGeo.keyStyle(key));
                        assertEquals(tier, DecoStaticGeo.keyTier(key));
                        assertEquals(facing, DecoStaticGeo.keyFacing(key));
                        assertEquals(tilted, DecoStaticGeo.keyTilted(key));
                    }
        assertEquals(DecoStaticGeo.KEYS, seen.size());
    }

    @Test
    void theFrozenFrameIsTheItemsFrame() {
        assertEquals(DecoCrystalLook.stillTime(0.25F), DecoStaticGeo.stillTime());
    }

    @Test
    void fitPutsTheLookInTheIconsBlock() { // #367
        float[][] boxes = {{0.3F, -0.1F, 0.3F, 0.7F, 0.6F, 0.7F}, {-0.2F, 0F, -0.2F, 1.2F, 0.3F, 1.2F}, {0.45F, 0.2F, 0.45F, 0.55F, 0.25F, 0.55F}};
        for (float[] b : boxes) {
            float[] f = DecoStaticGeo.fit(b);
            float longest = Math.max(b[3] - b[0], Math.max(b[4] - b[1], b[5] - b[2]));
            assertEquals(DecoStaticGeo.ICON_FILL, longest * f[0], 1e-5, "the longest side fills the icon");
            for (int a = 0; a < 3; a++) {
                float lo = b[a] * f[0] + f[1 + a], hi = b[3 + a] * f[0] + f[1 + a];
                assertEquals(0.5, (lo + hi) / 2, 1e-5, "centred on axis " + a);
                assertTrue(lo >= -1e-5 && hi <= 1 + 1e-5, "inside the block on axis " + a);
            }
        }
        assertNull(DecoStaticGeo.fit(null), "no box yet");
        assertNull(DecoStaticGeo.fit(new float[]{0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F}), "a point");
    }

    @Test
    void onlyTheMonitorAndChaosIconsDiffer() { // #368
        for (int style = 0; style < DecoCrystalLook.STYLES.size(); style++) {
            assertEquals(style == DecoCrystalLook.CATALYST, DecoStaticGeo.iconCrystalOnly(style), "crystal-only icon box: " + DecoCrystalLook.STYLES.get(style));
            assertEquals(style == DecoCrystalLook.CHAOS, DecoStaticGeo.iconLifted(style), "lifted icon: " + DecoCrystalLook.STYLES.get(style));
        }
    }

    @Test
    void theChaosLiftIsBrightestOnTopAndAddsLight() { // #368
        assertEquals(6, DecoStaticGeo.LIFT.length);
        for (float l : DecoStaticGeo.LIFT) assertTrue(l >= 0.2F && l <= 0.9F, "adds clear light, not a white-out: " + l);
        for (int d = 0; d < 6; d++)
            if (d != 1) assertTrue(DecoStaticGeo.LIFT[1] > DecoStaticGeo.LIFT[d], "the top catches the most light");
        assertTrue(DecoStaticGeo.LIFT[0] < DecoStaticGeo.LIFT[2], "the bottom the least");
        int c = DecoStaticGeo.shade(0xFF000000 | DecoStaticGeo.LIFT_RGB, DecoStaticGeo.LIFT[1]);
        assertTrue((c >> 16 & 255) > 2 * (c >> 8 & 255) && (c >> 16 & 255) > 2 * (c & 255), "red, toward the Chaos veins");
        assertTrue((c >> 16 & 255) >= 200, "the top is clearly lit: " + Integer.toHexString(c));
    }

    @Test
    void theChaosLiftTakesALightTierTint() { // #370
        int[] de = {0x00CCFF, 0xCC1AFF, 0xFFB333, 0xFF1F1F};
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int c : de) {
            int l = DecoStaticGeo.liftRgb(c);
            seen.add(l);
            assertTrue((l >> 16 & 255) >= 150, "still mostly the Chaos red: " + Integer.toHexString(l));
        }
        assertEquals(4, seen.size(), "each tier's icon differs");
        int drake = DecoStaticGeo.liftRgb(de[0]);
        assertTrue((drake & 255) > (DecoStaticGeo.LIFT_RGB & 255), "Drake leans blue");
        assertEquals(DecoStaticGeo.LIFT_RGB, DecoStaticGeo.liftRgb(DecoStaticGeo.LIFT_RGB), "its own colour stays");
    }

    @Test
    void theMonitorIconTintIsTheTierColourLiftedTowardWhite() { // #368
        assertEquals(0.45F, DecoStaticGeo.iconTint(0F), 1e-6, "black: lifted to mid grey");
        assertEquals(1F, DecoStaticGeo.iconTint(1F), 1e-6, "full stays full");
        float prev = -1;
        for (float c = 0; c <= 1F; c += 0.1F) {
            float t = DecoStaticGeo.iconTint(c);
            assertTrue(t >= c && t > prev, "lighter than the tier colour and in the same order");
            prev = t;
            assertTrue(t / DecoStaticGeo.FAR_TINT * DecoStaticGeo.FAR_TINT <= 1F + 1e-6, "the far tint gets the lifted colour back");
        }
    }

    @Test
    void liftShellFacesPointOutward() { // #368
        float o = DecoStaticGeo.LIFT_OUT;
        float[][] want = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};
        for (float[] b : DecoStaticGeo.CHAOS_BOXES) {
            float[] box = {b[0] - o, b[1] - o, b[2] - o, b[3] + o, b[4] + o, b[5] + o};
            for (int d = 0; d < 6; d++) {
                assertArrayEquals(want[d], DecoStaticGeo.windingNormal(DecoStaticGeo.boxFace(box, d), 0), 1e-6F, "face " + d);
                assertEquals(d, DecoStaticGeo.face(want[d][0], want[d][1], want[d][2]));
            }
            for (int a = 0; a < 3; a++) assertTrue(box[a] < b[a] && box[3 + a] > b[3 + a], "the shell is outside the prism");
        }
    }
}

package dev.restjack.draconicascension.client;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #359: the GPU steel path's maths ({@link SteelMath}, the twin of {@code shaders/core/steel_gpu.vsh}) against the old
 * path's. Nothing can draw here (no graphics card); the in-game check ({@code SteelDraw.check}, the bench's shot run)
 * holds the same maths against Minecraft's own {@code BufferBuilder} with real poses.
 */
class SteelMathTest {
    private static final Path VSH = Path.of("src/main/resources/assets/draconicascension/shaders/core/steel_gpu.vsh");
    private static final Path JAVA = Path.of("src/main/java/dev/restjack/draconicascension/client/SteelDraw.java");

    /** Minecraft 26.1.2's BufferBuilder.normalIntValue, copied: (byte) ((int) (Mth.clamp(c, -1, 1) * 127) & 0xFF). */
    private static byte oldNormalByte(float c) {
        float clamped = c < -1F ? -1F : Math.min(c, 1F);
        return (byte) ((int) (clamped * 127.0F) & 0xFF);
    }

    @Test
    void normalBytesAreTheOldOnes() {
        for (int i = -1200; i <= 1200; i++) {
            float c = i / 1000F;
            assertEquals(oldNormalByte(c), (byte) SteelMath.normalByte(c), "component " + c);
        }
        for (float c : new float[]{-0.0F, 0.0F, -0.004F, 0.004F, 1F / 127F, -1F / 127F, 0.99999F, -0.99999F, Float.MIN_VALUE})
            assertEquals(oldNormalByte(c), (byte) SteelMath.normalByte(c), "component " + c);
        // the shader's trunc(clamp(c) * 127) is the same number: truncation toward zero, not rounding
        assertEquals(0, SteelMath.normalByte(-0.007F));
        assertEquals(126, SteelMath.normalByte(0.999F));
    }

    @Test
    void positionIsThePoseTimesTheVertex() {
        // column-major: a turn of 90 degrees about y, then a move by (2, 3, 4)
        float[] m = {0, 0, -1, 0, 0, 1, 0, 0, 1, 0, 0, 0, 2, 3, 4, 1};
        float[] out = new float[3];
        SteelMath.position(m, 1, 0, 0, out);
        assertArrayEquals(new float[]{2, 3, 3}, out);
        SteelMath.position(m, 0, 0, 1, out);
        assertArrayEquals(new float[]{3, 3, 4}, out);
    }

    @Test
    void normalIsTurnedAndNormalisedOnlyWhenNotTrusted() {
        float[] turn = {0, 0, -1, 0, 1, 0, 1, 0, 0}; // 90 degrees about y
        int[] out = new int[3];
        SteelMath.normal(turn, true, 1, 0, 0, out);
        assertArrayEquals(new int[]{0, 0, -127}, out);
        float[] twice = {2, 0, 0, 0, 2, 0, 0, 0, 2};
        SteelMath.normal(twice, true, 0.5F, 0, 0, out); // trusted: kept as it is (1.0)
        assertArrayEquals(new int[]{127, 0, 0}, out);
        SteelMath.normal(twice, false, 0.3F, 0.4F, 0, out); // not trusted: normalised to (0.6, 0.8)
        assertArrayEquals(new int[]{oldNormalByte(0.6F), oldNormalByte(0.8F), 0}, out);
    }

    /** The old path: a ring's vertices turned on the CPU (the pose, then the byte), against the twin with the same pose. */
    @Test
    void aTurnedRingGivesTheOldBytes() {
        int seg = 32;
        float r = 0.3F, w = 0.03F, h = 0.012F, ri = r - w;
        List<float[]> verts = new ArrayList<>(); // x, y, z, nx, ny, nz
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = a0 + Math.PI * 2 / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float cm = (float) Math.cos((a0 + a1) / 2), sm = (float) Math.sin((a0 + a1) / 2);
            verts.add(new float[]{c0 * r, h, s0 * r, 0, 1, 0});
            verts.add(new float[]{c1 * ri, -h, s1 * ri, 0, -1, 0});
            verts.add(new float[]{c0 * r, h, s0 * r, cm, 0, sm});
            verts.add(new float[]{c1 * ri, -h, s1 * ri, -cm, 0, -sm});
        }
        float[] pos = new float[3];
        int[] nb = new int[3];
        for (int k = 0; k < 50; k++) {
            float yaw = k * 0.37F, tilt = 0.15F + k * 0.01F, bx = -20 + k * 0.9F, by = -3.5F + k * 0.1F, bz = 7 - k * 0.3F;
            float[][] rot = mul(rotY(yaw), rotX(tilt));
            float[] m = {rot[0][0], rot[1][0], rot[2][0], 0, rot[0][1], rot[1][1], rot[2][1], 0, rot[0][2], rot[1][2], rot[2][2], 0,
                    bx + 0.5F, by + 0.62F, bz + 0.5F, 1};
            float[] n = {rot[0][0], rot[1][0], rot[2][0], rot[0][1], rot[1][1], rot[2][1], rot[0][2], rot[1][2], rot[2][2]};
            for (float[] v : verts) {
                SteelMath.position(m, v[0], v[1], v[2], pos);
                // the old path: Matrix4f.transformPosition (m00 x + (m10 y + (m20 z + m30)))
                for (int row = 0; row < 3; row++) {
                    float old = m[row] * v[0] + (m[4 + row] * v[1] + (m[8 + row] * v[2] + m[12 + row]));
                    assertEquals(Float.floatToRawIntBits(old), Float.floatToRawIntBits(pos[row]));
                }
                SteelMath.normal(n, true, v[3], v[4], v[5], nb);
                for (int row = 0; row < 3; row++) {
                    float old = n[row] * v[3] + (n[3 + row] * v[4] + n[6 + row] * v[5]); // Matrix3f.transform, trusted
                    assertEquals(oldNormalByte(old), (byte) nb[row]);
                }
            }
        }
    }

    private static float[][] rotY(float a) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        return new float[][]{{c, 0, s}, {0, 1, 0}, {-s, 0, c}};
    }

    private static float[][] rotX(float a) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        return new float[][]{{1, 0, 0}, {0, c, -s}, {0, s, c}};
    }

    private static float[][] mul(float[][] a, float[][] b) {
        float[][] o = new float[3][3];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) o[i][j] += a[i][k] * b[k][j];
        return o;
    }

    @Test
    void vertexLayoutIsTheEntityFormatWithFloatNormals() {
        ByteBuffer b = ByteBuffer.allocate(SteelMath.VERTEX_BYTES).order(ByteOrder.LITTLE_ENDIAN);
        SteelMath.vertex(b, 1F, 2F, 3F, 0x80112233, 0.25F, 0.75F, 0x000A0000, 0x00F000F0, 0F, 1F, 0F);
        assertEquals(SteelMath.VERTEX_BYTES, b.position());
        assertEquals(1F, b.getFloat(0));
        assertEquals(3F, b.getFloat(8));
        assertArrayEquals(new byte[]{0x11, 0x22, 0x33, (byte) 0x80}, new byte[]{b.get(12), b.get(13), b.get(14), b.get(15)}, "colour R, G, B, A");
        assertEquals(0.25F, b.getFloat(16));
        assertEquals(0, b.getShort(24)); // overlay u
        assertEquals(10, b.getShort(26)); // overlay v (NO_OVERLAY is 0, 10)
        assertEquals(240, b.getShort(28)); // light block
        assertEquals(240, b.getShort(30)); // light sky
        assertEquals(1F, b.getFloat(36));
    }

    @Test
    void uniformBlockIsStd140() {
        ByteBuffer b = ByteBuffer.allocate(SteelMath.UBO_BYTES).order(ByteOrder.LITTLE_ENDIAN);
        float[] m = new float[16];
        for (int i = 0; i < 16; i++) m[i] = i + 1;
        float[] n = {1, 2, 3, 4, 5, 6, 7, 8, 9};
        SteelMath.uniform(b, m, n, true);
        assertEquals(SteelMath.UBO_BYTES, b.position());
        for (int i = 0; i < 16; i++) assertEquals(i + 1F, b.getFloat(i * 4));
        // PartNormal: column c, row r at 64 + (c * 4 + r) * 4; the 3x3 in the upper left, 1 in the corner
        assertEquals(1F, b.getFloat(64));
        assertEquals(3F, b.getFloat(64 + 2 * 4));
        assertEquals(0F, b.getFloat(64 + 3 * 4));
        assertEquals(4F, b.getFloat(64 + 4 * 4));
        assertEquals(9F, b.getFloat(64 + (2 * 4 + 2) * 4));
        assertEquals(1F, b.getFloat(64 + 15 * 4));
        assertEquals(1F, b.getFloat(128));
        assertEquals(0F, b.getFloat(132), "not tinted");
        SteelMath.uniform(b.clear(), m, n, false);
        assertEquals(0F, b.getFloat(128));
    }

    /** #425: a tinted part (the Compact Core's inner sphere) carries its colour and light in PartFlags.yzw and PartTint. */
    @Test
    void tintedPartCarriesItsColourAndLight() {
        ByteBuffer b = ByteBuffer.allocate(SteelMath.UBO_BYTES).order(ByteOrder.LITTLE_ENDIAN);
        float[] m = new float[16], n = new float[9];
        int argb = 0xFF0C3F40, light = 140 + 73 | 5 << 16;
        SteelMath.uniform(b, m, n, true, true, argb, light);
        assertEquals(SteelMath.UBO_BYTES, b.position());
        assertEquals(1F, b.getFloat(132), "tinted");
        assertEquals(213F, b.getFloat(136), "light, first short");
        assertEquals(5F, b.getFloat(140), "light, second short");
        // the colour as the card reads the old path's colour bytes (R, G, B, A, each byte / 255)
        ByteBuffer v = ByteBuffer.allocate(SteelMath.VERTEX_BYTES).order(ByteOrder.LITTLE_ENDIAN);
        SteelMath.vertex(v, 0, 0, 0, argb, 0, 0, 0, light, 0, 1, 0);
        for (int k = 0; k < 4; k++) assertEquals((v.get(12 + k) & 0xFF) / 255F, b.getFloat(144 + k * 4), "tint channel " + k);
        // and the light as the old path's two shorts
        assertEquals(v.getShort(28), (short) b.getFloat(136));
        assertEquals(v.getShort(30), (short) b.getFloat(140));
        // the plain block is the untinted one
        ByteBuffer plain = ByteBuffer.allocate(SteelMath.UBO_BYTES).order(ByteOrder.LITTLE_ENDIAN);
        SteelMath.uniform(plain, m, n, true);
        ByteBuffer off = ByteBuffer.allocate(SteelMath.UBO_BYTES).order(ByteOrder.LITTLE_ENDIAN);
        SteelMath.uniform(off, m, n, true, false, argb, light);
        assertEquals(plain.flip(), off.flip(), "untinted ignores the tint");
    }

    /** The shader's block has the fields the Java writes, in order, std140 (mat4, mat4, vec4, vec4: 160 bytes). */
    @Test
    void shaderBlockMatchesTheJava() throws IOException {
        String vsh = Files.readString(VSH);
        Matcher block = Pattern.compile("layout\\(std140\\)\\s+uniform\\s+(\\w+)\\s*\\{([^}]*)}").matcher(vsh);
        assertTrue(block.find());
        assertTrue(Files.readString(JAVA).contains("static final String BLOCK = \"" + block.group(1) + "\""), "SteelDraw binds the block by its name");
        Matcher f = Pattern.compile("(\\w+)\\s+(\\w+)\\s*;").matcher(block.group(2).replaceAll("//[^\\n]*", ""));
        List<String> fields = new ArrayList<>();
        int size = 0;
        while (f.find()) {
            fields.add(f.group(1) + " " + f.group(2));
            size += switch (f.group(1)) {
                case "mat4" -> 64;
                case "vec4" -> 16;
                default -> throw new AssertionError("unexpected type " + f.group(1));
            };
        }
        assertEquals(List.of("mat4 PartModel", "mat4 PartNormal", "vec4 PartFlags", "vec4 PartTint"), fields);
        assertEquals(SteelMath.UBO_BYTES, size);
    }

    /** The shader does what the twin does: the pose on the position, the normal matrix, normalise unless trusted, the byte. */
    @Test
    void shaderUsesThePlacedPositionAndTheRoundedNormal() throws IOException {
        String main = Files.readString(VSH);
        main = main.substring(main.indexOf("void main()"));
        assertTrue(main.contains("vec3 pos = (PartModel * vec4(Position, 1.0)).xyz;"));
        assertTrue(main.contains("vec3 normal = mat3(PartNormal) * Normal;"));
        assertTrue(main.contains("if (PartFlags.x < 0.5) {"));
        assertTrue(main.contains("normal = trunc(clamp(normal, -1.0, 1.0) * 127.0) / 127.0;"));
        assertTrue(main.contains("gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);"));
        // #425: the colour and light are the buffer's unless the part is tinted; past that choice the raw ones are never read
        assertTrue(main.contains("vec4 color = tinted ? PartTint : Color;"));
        assertTrue(main.contains("ivec2 light2 = tinted ? ivec2(PartFlags.zw) : UV2;"));
        String afterChoice = main.substring(main.indexOf("ivec2 light2"));
        afterChoice = afterChoice.substring(afterChoice.indexOf(';') + 1);
        assertFalse(Pattern.compile("\\bColor\\b").matcher(afterChoice).find(), "raw Color used past the tint choice");
        assertFalse(Pattern.compile("\\bUV2\\b").matcher(afterChoice).find(), "raw UV2 used past the tint choice");
        assertTrue(main.contains("fog_spherical_distance(pos)") && main.contains("fog_cylindrical_distance(pos)"), "fog from the placed position");
        // after the two lines that use them, the raw Position and Normal are never read again (the light uses the rounded normal)
        String rest = main.substring(main.indexOf("normal = trunc"));
        assertFalse(Pattern.compile("\\bPosition\\b").matcher(rest).find(), "raw Position used after placing");
        assertFalse(Pattern.compile("\\bNormal\\b").matcher(rest).find(), "raw Normal used after rounding");
        // every entity.vsh branch is there (the fragment stage is Minecraft's core/entity.fsh, which reads these)
        for (String s : new String[]{"PER_FACE_LIGHTING", "NO_CARDINAL_LIGHTING", "EMISSIVE", "NO_OVERLAY", "APPLY_TEXTURE_MATRIX",
                "vertexPerFaceColorBack", "vertexPerFaceColorFront", "vertexColor", "lightMapColor", "overlayColor", "texCoord0",
                "sphericalVertexDistance", "cylindricalVertexDistance"})
            assertTrue(Files.readString(VSH).contains(s), s);
    }
}

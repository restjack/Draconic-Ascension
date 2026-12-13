package dev.restjack.draconicascension.client;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #260: the batched crystal shader draw ({@link AuroraBatchLayout}), checked without a graphics card: the entry packing, the
 * GLSL block against the Java offsets, how crystals are grouped into draws, the draw order, and that each crystal's
 * vertices are the ones the old per-crystal draw sent, float for float.
 */
class AuroraBatchTest {
    private static final Path SHADERS = Path.of("src/main/resources/assets/draconicascension/shaders");

    @Test
    void entryHoldsWhatTheOldBlockHeld() {
        ByteBuffer e = AuroraBatchLayout.newEntries();
        assertEquals(ByteOrder.nativeOrder(), e.order(), "Brandon's Core uploads native byte order");
        assertEquals(AuroraBatchLayout.EXTRA_BYTES, e.limit(), "the whole block is bound every draw");
        float[] m = new float[16];
        for (int i = 0; i < 16; i++) m[i] = i * 1.5F - 7.25F;
        AuroraBatchLayout.put(e, 5, m, 0.1F, 0.2F, 0.3F, 0.75F, true);
        AuroraBatchLayout.put(e, 6, m, 0.4F, 0.5F, 0.6F, 0F, false);
        int at = 5 * AuroraBatchLayout.STRIDE;
        // the matrix in column order, as BCUniform.writeMatrix writes the pose at offset 0 of the old block
        for (int i = 0; i < 16; i++) assertEquals(Float.floatToRawIntBits(m[i]), Float.floatToRawIntBits(e.getFloat(at + i * 4)), "ModelMat[" + i + "]");
        assertArrayEquals(new float[]{0.1F, 0.2F, 0.3F, 1F}, floats(e, at + AuroraBatchLayout.TIER_COLOUR, 4), "TierColour: rgb and strength 1, as AuroraShader.set");
        assertArrayEquals(new float[]{0.75F, -1F, 0F, 0F}, floats(e, at + AuroraBatchLayout.FAR_FLIP, 4), "far and the y flip of AuroraShader.cached(true)");
        int next = 6 * AuroraBatchLayout.STRIDE;
        assertArrayEquals(new float[]{0F, 1F, 0F, 0F}, floats(e, next + AuroraBatchLayout.FAR_FLIP, 4), "not flipped");
        assertEquals(0F, e.getFloat(4 * AuroraBatchLayout.STRIDE), "other slots untouched");
        assertThrows(IndexOutOfBoundsException.class, () -> AuroraBatchLayout.put(e, AuroraBatchLayout.SLOTS, m, 0, 0, 0, 0, false));
    }

    @Test
    void blockFitsEveryCard() {
        assertEquals(AuroraLayout.SIZE + AuroraBatchLayout.SLOTS * AuroraBatchLayout.STRIDE, AuroraBatchLayout.BLOCK_BYTES);
        assertTrue(AuroraBatchLayout.BLOCK_BYTES <= AuroraBatchLayout.GL_MIN_BLOCK_LIMIT, "over OpenGL's smallest block limit");
        assertEquals(0, AuroraBatchLayout.STRIDE % 16, "std140 array stride");
    }

    /** The batched GLSL block: Brandon's Core's 176 bytes (Time at 96), then the entries at the Java offsets. */
    @Test
    void glslBlockMatchesTheJavaOffsets() throws IOException {
        String text = Files.readString(SHADERS.resolve("include/" + AuroraBatchLayout.PARAMS)).replaceAll("//[^\\n]*", "");
        Matcher struct = Pattern.compile("struct\\s+AuroraCrystal\\s*\\{([^}]*)}").matcher(text);
        assertTrue(struct.find(), "no AuroraCrystal struct");
        Map<String, Integer> entry = layout(struct.group(1));
        assertEquals(Map.of("ModelMat", AuroraBatchLayout.MODEL_MAT, "TierColour", AuroraBatchLayout.TIER_COLOUR, "FarFlip", AuroraBatchLayout.FAR_FLIP), entry);
        Matcher block = Pattern.compile("layout\\(std140\\)\\s+uniform\\s+(\\w+)\\s*\\{([^}]*)}").matcher(text);
        assertTrue(block.find(), "no std140 block");
        assertEquals(AuroraLayout.BLOCK, block.group(1), "Brandon's Core binds its buffer by this name");
        String body = block.group(2);
        Matcher arr = Pattern.compile("AuroraCrystal\\s+Crystals\\[" + AuroraBatchLayout.SLOTS_DEFINE + "]\\s*;").matcher(body);
        assertTrue(arr.find(), "the entries array, sized by the define");
        Map<String, Integer> shared = layout(body.substring(0, arr.start()));
        assertEquals(AuroraLayout.TIME, shared.get("Time"), "the clock where Brandon's Core writes it");
        assertEquals(AuroraLayout.OFFSETS.length, shared.size(), "the same fields as aurora_params.glsl");
        int end = shared.values().stream().mapToInt(Integer::intValue).max().orElse(0) + 64; // last field is a mat4
        assertEquals(AuroraLayout.SIZE, end, "entries start right after Brandon's Core's block");
    }

    @Test
    void bothStagesHaveTheBatchedPath() throws IOException {
        String vsh = Files.readString(SHADERS.resolve(AuroraLayout.SHADER + ".vsh")), fsh = Files.readString(SHADERS.resolve(AuroraLayout.SHADER + ".fsh"));
        for (String s : List.of(vsh, fsh)) {
            assertTrue(s.contains("#ifdef " + AuroraBatchLayout.DEFINE), "no batched path");
            assertTrue(s.contains("#moj_import <draconicascension:" + AuroraBatchLayout.PARAMS + ">"), "batched block not imported");
        }
        assertTrue(vsh.contains("Crystals[int(UV0.x)]"), "a vertex finds its crystal by UV0.x");
        assertTrue(vsh.contains("flat out vec4 batchTierColour;") && fsh.contains("flat in vec4 batchTierColour;"));
        assertTrue(vsh.contains("flat out float batchFar;") && fsh.contains("flat in float batchFar;"));
        assertTrue(fsh.contains("#define TierColour batchTierColour") && fsh.contains("#define Far batchFar"),
                "the fragment maths stays the same text; only where colour and distance come from changes");
    }

    /** Grouping: one frame's crystals fill draws of SLOTS; a new frame, a drawn draw or another collector opens a new one. */
    @Test
    void crystalsGroupIntoDraws() {
        Object level = new Object(), preview = new Object();
        assertEquals(List.of(128, 72), group(200, 1, level));
        assertEquals(List.of(1), group(1, 1, level));
        assertEquals(List.of(128, 128, 1), group(257, 1, level));
        int n = AuroraBatchLayout.SLOTS;
        assertFalse(AuroraBatchLayout.needsNewDraw(1, false, 7, level, 7, level));
        assertTrue(AuroraBatchLayout.needsNewDraw(n, false, 7, level, 7, level), "full");
        assertTrue(AuroraBatchLayout.needsNewDraw(1, true, 7, level, 7, level), "already drawn");
        assertTrue(AuroraBatchLayout.needsNewDraw(1, false, 7, level, 8, level), "next frame");
        assertTrue(AuroraBatchLayout.needsNewDraw(1, false, 7, level, 7, preview), "another collector");
    }

    /** The draws AuroraBatch.add opens for {@code count} crystals in one frame, as their sizes. */
    private static List<Integer> group(int count, long frame, Object owner) {
        List<Integer> draws = new ArrayList<>();
        int used = 0;
        for (int i = 0; i < count; i++) {
            if (draws.isEmpty() || AuroraBatchLayout.needsNewDraw(used, false, frame, owner, frame, owner)) {
                draws.add(0);
                used = 0;
            }
            used++;
            draws.set(draws.size() - 1, used);
        }
        return draws;
    }

    @Test
    void drawsFarthestFirst() {
        float[] xyz = {1, 0, 0, /**/ 0, 0, 9, /**/ -3, 0, 0, /**/ 0, 9, 0, /**/ 2, 0, 0};
        int[] five = AuroraBatchLayout.backToFront(xyz, 5, new int[AuroraBatchLayout.SLOTS]);
        assertArrayEquals(new int[]{1, 3, 2, 4, 0}, Arrays.copyOf(five, 5), "farthest first; equal distances keep slot order");
        Random r = new Random(260);
        float[] many = new float[AuroraBatchLayout.SLOTS * 3];
        for (int i = 0; i < many.length; i++) many[i] = r.nextFloat() * 80 - 40;
        int[] order = AuroraBatchLayout.backToFront(many, AuroraBatchLayout.SLOTS, new int[AuroraBatchLayout.SLOTS]);
        boolean[] seen = new boolean[AuroraBatchLayout.SLOTS];
        for (int i = 0; i < order.length; i++) {
            assertFalse(seen[order[i]], "each slot once");
            seen[order[i]] = true;
            if (i > 0) assertTrue(d2(many, order[i - 1]) >= d2(many, order[i]), "not farthest first at " + i);
        }
    }

    /**
     * The geometry is built on the CPU once (the cached crystal). The old draw sent each vertex's x, y, z, u, v as captured
     * (Brandon's Core's ExtractedModel.submit, shader branch: no transform); the batched draw sends the same x, y, z and v
     * bit for bit, and the slot as u (the shader never read UV0 before).
     */
    @Test
    void verticesMatchTheOldDrawFloatForFloat() {
        Random r = new Random(174);
        float[] xyzuv = new float[96 * 5];
        for (int i = 0; i < xyzuv.length; i++) xyzuv[i] = (r.nextFloat() - 0.5F) * 2.2F;
        xyzuv[0] = -0F; // a signed zero stays a signed zero
        List<float[]> old = new ArrayList<>(), batched = new ArrayList<>();
        for (int o = 0; o < xyzuv.length; o += 5) old.add(new float[]{xyzuv[o], xyzuv[o + 1], xyzuv[o + 2], xyzuv[o + 3], xyzuv[o + 4]});
        AuroraBatchLayout.vertices(xyzuv, 37, (x, y, z, u, v) -> batched.add(new float[]{x, y, z, u, v}));
        assertEquals(old.size(), batched.size());
        for (int i = 0; i < old.size(); i++) {
            float[] a = old.get(i), b = batched.get(i);
            for (int k : new int[]{0, 1, 2, 4}) assertEquals(Float.floatToRawIntBits(a[k]), Float.floatToRawIntBits(b[k]), "vertex " + i + " float " + k);
            assertEquals(37F, b[3], "u = slot");
        }
    }

    private static float d2(float[] xyz, int s) {
        return xyz[s * 3] * xyz[s * 3] + xyz[s * 3 + 1] * xyz[s * 3 + 1] + xyz[s * 3 + 2] * xyz[s * 3 + 2];
    }

    private static float[] floats(ByteBuffer b, int at, int n) {
        float[] out = new float[n];
        for (int i = 0; i < n; i++) out[i] = b.getFloat(at + i * 4);
        return out;
    }

    /** std140 offsets of the fields declared in {@code body} (types this block uses only). */
    private static Map<String, Integer> layout(String body) {
        Map<String, Integer> out = new LinkedHashMap<>();
        int offset = 0;
        Matcher f = Pattern.compile("(\\w+)\\s+(\\w+)\\s*;").matcher(body);
        while (f.find()) {
            int[] sa = switch (f.group(1)) {
                case "float", "int" -> new int[]{4, 4};
                case "vec4", "ivec4" -> new int[]{16, 16};
                case "mat4" -> new int[]{64, 16};
                default -> throw new AssertionError("type not handled here: " + f.group(1));
            };
            offset = (offset + sa[1] - 1) / sa[1] * sa[1];
            out.put(f.group(2), offset);
            offset += sa[0];
        }
        return out;
    }
}

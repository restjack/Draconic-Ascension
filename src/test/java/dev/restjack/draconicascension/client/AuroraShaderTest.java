package dev.restjack.draconicascension.client;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Issue #174: DA's crystal shader (the Caustic veins look since #441). Nothing can draw it in a unit test (no graphics card), so this checks what can
 * be checked without one: the three GLSL files exist and hang together (version line, imports, matching in / out
 * names, balanced brackets), the parameter block's std140 layout matches the offsets {@link AuroraShader} writes
 * ({@link AuroraLayout}), the shader reads its parameters, and every crystal renderer uses it on both draw paths.
 */
class AuroraShaderTest {
    private static final Path SHADERS = Path.of("src/main/resources/assets/draconicascension/shaders");
    private static final Path JAVA = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path VSH = SHADERS.resolve(AuroraLayout.SHADER + ".vsh");
    private static final Path FSH = SHADERS.resolve(AuroraLayout.SHADER + ".fsh");
    private static final Path PARAMS = SHADERS.resolve("include/" + AuroraLayout.PARAMS);
    private static final Set<String> MINECRAFT_INCLUDES = Set.of("projection.glsl", "dynamictransforms.glsl");

    @Test
    void parameterBlockMatchesTheJavaOffsets() throws IOException {
        String text = Files.readString(PARAMS);
        Matcher block = Pattern.compile("layout\\(std140\\)\\s+uniform\\s+(\\w+)\\s*\\{([^}]*)}").matcher(text);
        assertTrue(block.find(), "no std140 uniform block in " + PARAMS);
        assertEquals(AuroraLayout.BLOCK, block.group(1), "Brandon's Core binds its buffer by this name");
        Map<String, Integer> fields = new LinkedHashMap<>();
        int offset = 0;
        Matcher f = Pattern.compile("(\\w+)\\s+(\\w+)\\s*;").matcher(block.group(2).replaceAll("//[^\\n]*", ""));
        while (f.find()) {
            int[] sizeAlign = std140(f.group(1));
            offset = (offset + sizeAlign[1] - 1) / sizeAlign[1] * sizeAlign[1];
            fields.put(f.group(2), offset);
            offset += sizeAlign[0];
        }
        assertEquals(List.of(AuroraLayout.FIELDS), new ArrayList<>(fields.keySet()), "field names / order");
        for (int i = 0; i < AuroraLayout.FIELDS.length; i++)
            assertEquals(AuroraLayout.OFFSETS[i], fields.get(AuroraLayout.FIELDS[i]), "offset of " + AuroraLayout.FIELDS[i]);
        assertEquals(AuroraLayout.SIZE, offset, "the block must fill Brandon's Core's buffer exactly");
        assertEquals(0, AuroraLayout.MODEL_MAT, "Brandon's Core writes the pose at offset 0");
        assertEquals(96, AuroraLayout.TIME, "Brandon's Core's time uniform sits at offset 96");
    }

    /** size and alignment in bytes (std140) of the types the block uses. */
    private static int[] std140(String type) {
        return switch (type) {
            case "float", "int" -> new int[]{4, 4};
            case "vec2", "ivec2" -> new int[]{8, 8};
            case "vec4", "ivec4" -> new int[]{16, 16};
            case "mat4" -> new int[]{64, 16};
            default -> throw new AssertionError("type not handled here: " + type);
        };
    }

    @Test
    void stagesAreWellFormedAndMatch() throws IOException {
        String vsh = Files.readString(VSH), fsh = Files.readString(FSH);
        for (Path p : List.of(VSH, FSH)) {
            String s = Files.readString(p);
            assertTrue(s.startsWith("#version 330\n"), p + ": first line must be #version 330");
            assertTrue(s.contains("void main()"), p + ": no main");
            assertBalanced(p, s, '{', '}');
            assertBalanced(p, s, '(', ')');
            assertTrue(s.contains("#moj_import <draconicascension:" + AuroraLayout.PARAMS + ">"), p + ": must import the parameter block");
            Matcher imp = Pattern.compile("#moj_import <(\\w+):([\\w./]+)>").matcher(s);
            while (imp.find()) {
                if (imp.group(1).equals("minecraft")) assertTrue(MINECRAFT_INCLUDES.contains(imp.group(2)), p + ": unexpected include " + imp.group());
                else {
                    assertEquals("draconicascension", imp.group(1), p + ": only DA's and Minecraft's includes: " + imp.group());
                    assertTrue(Files.exists(SHADERS.resolve("include/" + imp.group(2))), p + ": include missing: " + imp.group());
                }
            }
            assertFalse(s.toLowerCase().contains("draconicevolution"), p + ": DA's own shader, nothing from Draconic Evolution");
        }
        Map<String, String> outs = decls(vsh, "out"), ins = decls(fsh, "in");
        assertEquals(outs, ins, "the vertex stage's outputs must be the fragment stage's inputs (name and type)");
        assertEquals(Map.of("Position", "vec3", "UV0", "vec2"), decls(vsh, "in"), "POSITION_TEX attributes");
        assertEquals(Map.of("fragColor", "vec4"), decls(fsh, "out"));
        for (String u : List.of("ModelMat", "LocalMat", "ModelViewMat", "ProjMat")) assertTrue(vsh.contains(u), "vertex stage does not use " + u);
        for (String u : List.of("TierColour", "Time", "Far")) assertTrue(fsh.contains(u), "fragment stage does not use " + u);
        assertTrue(fsh.contains("fragColor ="), "fragment stage never writes its colour");
    }

    @Test
    void fragmentFollowsTheApprovedMockup() throws IOException {
        String fsh = Files.readString(FSH).replaceAll("\\s+", " ");
        // #441: the owner's pick D "Caustic veins" (2026-12-12) replaced pick C "Heartbeat"; its key lines
        for (String line : List.of("float ang = (abs(p.x) + abs(p.z) > 1e-6) ? atan(p.z, p.x) : 0.0;",
                "vec2 uv = vec2((ang + PI) / (2.0 * PI) * CELLS, p.y * 2.2 - flow);",
                "for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {",
                "vec2 id = vec2(wrapCell(cell.x + g.x), wrapCell(cell.y + g.y));",
                "vec2 o = 0.5 + 0.3 * sin(6.2831853 * (sway + vec2(h1, h2)));",
                "if (d < d1) { d2 = d1; d1 = d; } else if (d < d2) { d2 = d; }",
                "float vein = 1.0 - smoothstep(0.0, 0.15 / sharp, d2 - d1);",
                "vec3 body = mix(bc * 0.22, bc.yzx * 0.12, smoothstep(-0.5, 0.5, p.y));",
                "c = c * lit + bc * rim * 0.7;", "pow(clamp(1.0 - abs(dot(nView, toEye)), 0.0, 1.0), 2.0)"))
            assertTrue(fsh.contains(line), "fragment stage lost the mockup line: " + line);
        assertFalse(fsh.contains("ang * 3.0"), "the aurora ribbons are gone since #441");
        assertFalse(fsh.contains("float beat"), "the heartbeat is gone since #441 (owner: too distracting)");
        assertFalse(fsh.contains("normalize(cross"), "normalize of a facet cross product is undefined when it is zero; use safeNormalize");
    }

    /**
     * #441: time enters the fragment stage only as {@code fract(t / period)} with the periods of
     * {@link AuroraLayout#PERIODS}, and {@link AuroraLayout#WRAP_SECONDS} is a whole number of each, so the look at
     * t = WRAP_SECONDS is the look at t = 0 and the clock wrap shows no jump.
     */
    @Test
    void clockWrapIsAWholeNumberOfEveryPeriod() throws IOException {
        String code = Files.readString(FSH).replaceAll("//[^\n]*", "");
        Matcher m = Pattern.compile("fract\\(t / ([0-9.]+)\\)").matcher(code);
        List<Double> used = new ArrayList<>();
        while (m.find()) used.add(Double.parseDouble(m.group(1)));
        assertEquals(List.of(AuroraLayout.SWAY_SECONDS, AuroraLayout.FLOW_SECONDS), used, "the shader's periods are AuroraLayout.PERIODS");
        int uses = 0;
        Matcher tm = Pattern.compile("\\bt\\b").matcher(code);
        while (tm.find()) uses++;
        assertEquals(1 + used.size(), uses, "t is used only in fract(t / period) (plus its one assignment)");
        for (double period : AuroraLayout.PERIODS) {
            double turns = AuroraLayout.WRAP_SECONDS / period;
            assertEquals(Math.rint(turns), turns, 1e-9, "WRAP_SECONDS is not a whole number of " + period + " s");
        }
        // the flow moves CELLS (6) cells a period and the web repeats every 6 cells up, so its wrap is seamless too
        assertTrue(code.contains("float flow = fract(t / 60.0) * CELLS;") && code.contains("const float CELLS = 6.0;"));
        // the clock itself wraps to the same phase: one tick before and after the wrap are one tick apart in every period
        for (double period : AuroraLayout.PERIODS) {
            double before = AuroraLayout.seconds(AuroraLayout.WRAP_SECONDS * 20 - 1) / period, after = AuroraLayout.seconds(AuroraLayout.WRAP_SECONDS * 20 + 1) / period;
            double step = (after - Math.floor(after)) - (before - Math.floor(before));
            assertEquals(0.1 / period, step < 0 ? step + 1 : step, 1e-4, "phase jump at the wrap for " + period + " s");
        }
    }

    /** #441: GLSL leaves smoothstep undefined when edge0 >= edge1, so every call with number edges has them in order. */
    @Test
    void smoothstepEdgesAreInOrder() throws IOException {
        String code = Files.readString(FSH).replaceAll("//[^\n]*", ""); // comments may quote the mockup
        Matcher m = Pattern.compile("smoothstep\\(\\s*([0-9.]+)\\s*,\\s*([0-9.]+)").matcher(code);
        while (m.find())
            assertTrue(Double.parseDouble(m.group(1)) < Double.parseDouble(m.group(2)), "smoothstep edges out of order: " + m.group());
        assertFalse(code.matches("(?s).*smoothstep\\(\\s*[0-9.]+\\s*/.*"), "a computed first edge may pass the second");
    }

    @Test
    void clockInSecondsAndWraps() {
        assertEquals(1F, AuroraLayout.seconds(20), 1e-6);
        assertEquals(0.5F, AuroraLayout.seconds(10), 1e-6);
        assertEquals(1F, AuroraLayout.seconds(AuroraLayout.WRAP_SECONDS * 20 + 20), 1e-3);
        assertEquals(AuroraLayout.WRAP_SECONDS - 1, AuroraLayout.seconds(-20), 1e-3);
        float late = AuroraLayout.seconds(20 * 60 * 60 * 20 + 7); // 20 hours in
        assertTrue(late >= 0 && late < AuroraLayout.WRAP_SECONDS);
    }

    @Test
    void shaderWritesTheLayoutOffsets() throws IOException {
        String java = Files.readString(JAVA.resolve("client/AuroraShader.java"));
        for (String c : List.of("AuroraLayout.TIER_COLOUR", "AuroraLayout.FAR", "AuroraLayout.LOCAL_MAT", "AuroraLayout.SHADER", "AuroraLayout.BLOCK", "getTimeUniform()"))
            assertTrue(java.contains(c), "AuroraShader does not use " + c);
    }

    /** Every DA crystal draws the crystal shader on both paths: the cached block crystal and the item / uncached path (#174). */
    @Test
    void everyCrystalUsesTheAuroraOnBothPaths() throws IOException {
        Map<String, List<String>> files = Map.of(
                "ward/client/WardModel.java", List.of("cache.crystal(", "CrystalCache.bind("),
                "fieldcrystal/client/FieldCrystalModel.java", List.of("cache.crystal(", "CrystalCache.bind("),
                "rift/client/RiftModel.java", List.of("cache.crystal(", "CrystalCache.bind("),
                "catalyst/client/CatalystModel.java", List.of("cache.crystal(", "CrystalCache.bind("),
                "solar/client/SolarModel.java", List.of("CrystalCache.bind("), // the Solar block is drawn through emit() too, no cache
                "fusion/RenderTileFusionConductor.java", List.of("cache.crystal(", "CrystalCache.bind("));
        for (var e : files.entrySet()) {
            String s = Files.readString(JAVA.resolve(e.getKey()));
            for (String call : e.getValue()) assertTrue(s.contains(call), e.getKey() + " does not call " + call);
            assertFalse(s.contains("cache.shader("), e.getKey() + ": old DE shader path");
        }
        String cache = Files.readString(JAVA.resolve("client/CrystalCache.java"));
        assertTrue(cache.contains("AuroraShader.type()") && cache.contains("LookConfig.animatedCrystals()"), "CrystalCache must use the aurora and honour the client switch");
    }

    private static Map<String, String> decls(String src, String kind) {
        Map<String, String> out = new LinkedHashMap<>();
        Matcher m = Pattern.compile("(?m)^" + kind + "\\s+(\\w+)\\s+(\\w+)\\s*;").matcher(src);
        while (m.find()) out.put(m.group(2), m.group(1));
        return out;
    }

    private static void assertBalanced(Path p, String s, char open, char close) {
        int depth = 0;
        for (char c : s.replaceAll("//[^\\n]*", "").toCharArray()) {
            if (c == open) depth++;
            if (c == close) depth--;
            assertTrue(depth >= 0, p + ": unbalanced " + open + close);
        }
        assertEquals(0, depth, p + ": unbalanced " + open + close);
    }
}

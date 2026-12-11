package dev.restjack.draconicascension.client;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #359 crash on the owner's PC: a texture's first load (a write to the card) ran while SteelDraw's render pass was open
 * ("Close the existing render pass before performing additional commands"). Nothing can open a pass here (no graphics
 * card), so this reads SteelDraw: its one render pass lives in {@code recordPass}, which may only bind and draw; every
 * texture lookup, buffer and uniform write happens in {@code draw} before it.
 */
class SteelDrawPassTest {
    private static final Path JAVA = Path.of("src/main/java/dev/restjack/draconicascension/client/SteelDraw.java");

    /** What the pass may call: open it, scissor, pipeline, the default uniforms and slices made before, textures resolved before, draw. */
    private static final Set<String> ALLOWED = Set.of("createRenderPass", "getDevice", "createCommandEncoder", "empty", "enabled",
            "enableScissor", "x", "y", "width", "height", "setPipeline", "pipeline", "bindDefaultUniforms", "setUniform", "textures",
            "bindTexture", "getKey", "getValue", "textureView", "sampler", "drawMultipleIndexed", "draws", "of");

    private static String body(String src, String signature) {
        int at = src.indexOf(signature);
        assertTrue(at >= 0, "no " + signature);
        int open = src.indexOf('{', src.indexOf(')', at + signature.length()));
        int depth = 0;
        for (int i = open; i < src.length(); i++) {
            char c = src.charAt(i);
            if (c == '{') depth++;
            else if (c == '}' && --depth == 0) return src.substring(open + 1, i);
        }
        throw new AssertionError("unbalanced " + signature);
    }

    @Test
    void theOnlyRenderPassIsInRecordPass() throws IOException {
        String src = Files.readString(JAVA);
        assertEquals(1, Pattern.compile("createRenderPass\\(").matcher(src).results().count(), "one render pass in SteelDraw");
        assertTrue(body(src, "private static void recordPass(").contains("createRenderPass("));
    }

    @Test
    void recordPassOnlyBindsAndDraws() throws IOException {
        String pass = body(Files.readString(JAVA), "private static void recordPass(").replaceAll("//[^\\n]*", "").replaceAll("\"[^\"]*\"", "\"\"");
        Set<String> bad = new TreeSet<>();
        Matcher m = Pattern.compile("(\\w+)\\s*\\(").matcher(pass);
        while (m.find()) if (!ALLOWED.contains(m.group(1)) && !Set.of("if", "for", "try").contains(m.group(1))) bad.add(m.group(1));
        assertEquals(Set.of(), bad, "calls in the open render pass that may write to the card");
        for (String no : new String[]{"getTextures", "getTexture", "createBuffer", "mapBuffer", "writeUniform", "writeTransform",
                "getSequentialBuffer", "getBuffer", "writeToTexture", "upload"})
            assertFalse(pass.contains(no), no + " inside the render pass");
    }

    @Test
    void drawPreparesEverythingBeforeThePass() throws IOException {
        String draw = body(Files.readString(JAVA), "private static void draw(Part[] parts");
        int pass = draw.indexOf("recordPass(");
        assertTrue(pass > 0, "draw records the pass");
        for (String before : new String[]{"getTextures()", "writeUniforms(", "getSequentialBuffer(", "getBuffer(", "writeTransform("}) {
            int at = draw.indexOf(before);
            assertTrue(at >= 0 && at < pass, before + " must come before the pass");
        }
        // textures are also loaded when a mesh is made (block entity submit, no pass open)
        assertTrue(body(Files.readString(JAVA), "private static Mesh build(").contains("getTextures()"));
    }
}

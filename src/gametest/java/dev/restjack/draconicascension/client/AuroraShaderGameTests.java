package dev.restjack.draconicascension.client;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.gametest.framework.GameTestHelper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Issue #174: DA's aurora crystal shader ships with the mod. The test server has no screen, so the shader can't be drawn
 * here; this checks that its three files are in the loaded mod and name the parameters {@link AuroraLayout} writes.
 * The look itself is checked in game.
 */
public final class AuroraShaderGameTests {
    private AuroraShaderGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("aurora_shader_files_ship", DAGameTests.AIR_5x4x5, 20, AuroraShaderGameTests::filesShip));
    }

    static void filesShip(GameTestHelper helper) {
        String base = "/assets/draconicascension/shaders/";
        String params = read(helper, base + "include/" + AuroraLayout.PARAMS);
        String vsh = read(helper, base + AuroraLayout.SHADER + ".vsh");
        String fsh = read(helper, base + AuroraLayout.SHADER + ".fsh");
        helper.assertTrue(params.contains("uniform " + AuroraLayout.BLOCK), "aurora_params.glsl has no " + AuroraLayout.BLOCK + " block");
        for (String f : AuroraLayout.FIELDS) helper.assertTrue(params.contains(" " + f + ";"), "aurora_params.glsl lacks " + f);
        for (String s : new String[]{vsh, fsh})
            helper.assertTrue(s.contains("#moj_import <draconicascension:" + AuroraLayout.PARAMS + ">"), "a stage does not import the parameters");
        helper.assertTrue(fsh.contains("TierColour") && fsh.contains("Time") && fsh.contains("Far"), "fragment stage does not read its parameters");
        helper.assertTrue(vsh.contains("LocalMat") && vsh.contains("ModelMat"), "vertex stage does not read its matrices");
        helper.succeed();
    }

    private static String read(GameTestHelper helper, String path) {
        try (InputStream in = AuroraShaderGameTests.class.getResourceAsStream(path)) {
            helper.assertTrue(in != null, "missing from the mod: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(path, e);
        }
    }
}

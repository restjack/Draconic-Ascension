package dev.restjack.draconicascension.client;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #431 (owner: "go on GPU glass for Solar Crystals"): the Solar Crystal's see-through shell and gems use the GPU glass
 * draw whenever "GPU steel" or "GPU glass" is on; "GPU glass" keeps its default and meaning for every other part. The
 * switch rules are pure ({@link SteelMath}); the wiring is read from the source (nothing can draw here). The in-game
 * check (the bench's {@code shot_solar_glass_gpu}) holds the Solar parts' vertices against the old path.
 */
class SolarGpuGlassTest {
    private static final Path MAIN = Path.of("src/main/java/dev/restjack/draconicascension");

    @Test
    void solarGlassFollowsGpuSteelOrGpuGlass() {
        assertTrue(SteelMath.solarGlassOnCard(true, false), "GPU steel on, GPU glass off: Solar glass on the card");
        assertTrue(SteelMath.solarGlassOnCard(true, true), "default (both on)");
        assertTrue(SteelMath.solarGlassOnCard(false, true));
        assertFalse(SteelMath.solarGlassOnCard(false, false), "both off: the whole old path, to compare");
    }

    @Test
    void aChosenPartIsGlassOnly() {
        // a part not chosen: the two switches as before
        assertTrue(SteelMath.steelOnCard(true, false));
        assertFalse(SteelMath.steelOnCard(false, false));
        assertFalse(SteelMath.glassOnCard(false, false), "other glass keeps \"GPU glass\" (on by default since 2026-12-18)");
        assertTrue(SteelMath.glassOnCard(true, false));
        // chosen (the Solar glass): glass always, steel never
        assertTrue(SteelMath.glassOnCard(false, true));
        assertFalse(SteelMath.steelOnCard(true, true));
    }

    @Test
    void theDefaultsStay() throws IOException {
        String look = Files.readString(MAIN.resolve("LookConfig.java"));
        assertTrue(look.contains("GPU_GLASS_DEFAULT = true;"), "\"GPU glass\" is on by default (owner's look check, #431)");
        assertTrue(look.contains("GPU_STEEL_DEFAULT = true;"));
        assertTrue(look.contains("SteelMath.solarGlassOnCard(gpuSteel(), gpuGlass())"), "solarGpuGlass uses the tested rule");
        assertTrue(look.contains("if (benchSolarGlass != null) return benchSolarGlass;"));
    }

    @Test
    void theSolarRendererSendsShellAndGemsOnly() throws IOException {
        String r = Files.readString(MAIN.resolve("solar/client/SolarRenderer.java"));
        assertTrue(r.contains("state.glassOnCard = dev.restjack.draconicascension.LookConfig.solarGpuGlass();"));
        assertTrue(r.contains("CachedGeo.submit(poseStack, collector, state.shell, SolarModel.shellMat(state.aim, state.time, MAT), state.glassOnCard);"));
        assertTrue(r.contains("i < state.bound ? state.gemLit : state.gemDim, SolarModel.gemMat(i, state.time, MAT), state.glassOnCard);"));
        // the core, posts and rings keep their path; only two calls pass the glass choice
        assertEquals(2, r.split("state\\.glassOnCard\\);", -1).length - 1);
        assertTrue(r.contains("CachedGeo.submit(poseStack, collector, state.core, SolarModel.coreMat(state.aim, state.time, MAT));"));
        assertTrue(r.contains("CachedGeo.submit(poseStack, collector, state.posts, null);"));
    }

    @Test
    void onlyTheSolarRendererChoosesGlass() throws IOException {
        List<String> users = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String s = Files.readString(f);
                if (s.contains("solarGpuGlass()") || s.contains("takeGlass(")) users.add(MAIN.relativize(f).toString().replace('\\', '/'));
            }
        }
        users.sort(null);
        // LookConfig defines it, SteelDraw / CachedGeo carry it, the bench reports it, the Solar renderer uses it
        assertEquals(List.of("LookConfig.java", "bench/client/ClientBench.java", "client/CachedGeo.java", "client/SteelDraw.java",
                "solar/client/SolarRenderer.java"), users);
    }

    @Test
    void theFallbacksStay() throws IOException {
        String draw = Files.readString(MAIN.resolve("client/SteelDraw.java"));
        String take = draw.substring(draw.indexOf("private static boolean take("));
        take = take.substring(0, take.indexOf("Part p = next("));
        // outside the level window, without the trusted-normals field, with a shader-pack mod, or another collector (icons,
        // screen previews): the old path, for the chosen glass as for every part
        assertTrue(take.contains("if (!open || !ready() || shaderPackMod()) return false;"));
        assertTrue(take.contains("if (collector != mc.gameRenderer.getFeatureRenderDispatcher().getSubmitNodeStorage()) return false;"));
        assertTrue(take.contains("SteelMath.glassOnCard(LookConfig.gpuGlass(), chosen)"));
        String geo = Files.readString(MAIN.resolve("client/CachedGeo.java"));
        assertTrue(geo.contains("if (glassOnCard && SteelDraw.takeGlass(pose, collector, model, mat)) return;\n        submit(pose, collector, model, mat);"),
                "a chosen part the card cannot take is written as before");
    }
}

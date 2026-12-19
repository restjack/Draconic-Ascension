package dev.restjack.draconicascension.client;

import dev.restjack.draconicascension.bench.DePlan;
import dev.restjack.draconicascension.bench.PerfPlan;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #596 follow-up (owner: "Yes to both"): the Compact Energy Core's see-through shell on the GPU glass draw behind its own
 * client switch "GPU shell" (on by default since the owner's look check, 2026-12-18, and only with "GPU steel" on). The
 * rule is pure ({@link SteelMath}); the wiring is read from the source (nothing can draw here). The bench kinds ending
 * {@link PerfPlan#GPU_SHELL} turn it on for their run only, and the kinds they are compared with turn it off for theirs,
 * with the same layout.
 */
class CoreGpuShellTest {
    private static final Path MAIN = Path.of("src/main/java/dev/restjack/draconicascension");

    @Test
    void onlyWithItsSwitchAndGpuSteel() {
        assertFalse(SteelMath.coreShellOnCard(false, true), "GPU shell off: the old path");
        assertFalse(SteelMath.coreShellOnCard(false, false));
        assertFalse(SteelMath.coreShellOnCard(true, false), "GPU steel off still gives the whole old path");
        assertTrue(SteelMath.coreShellOnCard(true, true), "default (GPU shell and GPU steel on)");
    }

    @Test
    void onByDefaultAndWired() throws IOException {
        String look = Files.readString(MAIN.resolve("LookConfig.java"));
        assertTrue(look.contains("CORE_GPU_SHELL_DEFAULT = true;"), "\"GPU shell\" is on by default (owner's look check)");
        assertTrue(look.contains(".define(\"gpuShell\", CORE_GPU_SHELL_DEFAULT)"));
        assertTrue(look.contains("if (benchCoreGpuShell != null) return benchCoreGpuShell;"));
        assertTrue(look.contains("SteelMath.coreShellOnCard(on, gpuSteel())"), "coreGpuShell uses the tested rule");
        String core = Files.readString(MAIN.resolve("gadget/client/CoreRenderer.java"));
        assertTrue(core.contains("s.shellOnCard = LookConfig.coreGpuShell();"));
        assertTrue(core.contains("shellGeo.submitTinted(pose, collector, s.shellColour, FULL_BRIGHT, s.shellOnCard)"));
        assertTrue(core.contains("extractCore(s, RenderLod.within(d, RenderLod.CORE_SHELL));"), "the shell is still left out past 32 blocks");
        String geo = Files.readString(MAIN.resolve("client/CachedGeo.java"));
        assertTrue(geo.contains("if (glassOnCard && !anyShader && SteelDraw.takeGlassTinted(pose, collector, still, null, argb, light)) return;\n"
                + "        submitTinted(pose, collector, argb, light);"), "off (or where the card cannot take it): exactly the old call");
        String draw = Files.readString(MAIN.resolve("client/SteelDraw.java"));
        assertTrue(draw.contains("return take(pose, collector, model, mat, true, argb, light, true);"), "tinted, and chosen for the glass draw");
    }

    @Test
    void benchKindsTurnItOnForTheirRunOnly() throws IOException {
        for (String base : List.of("compact_cores", "de_generator_sinks")) {
            PerfPlan.Kind off = kind(base), on = kind(base + PerfPlan.GPU_SHELL);
            assertFalse(PerfPlan.gpuShell(off), base);
            assertTrue(PerfPlan.gpuShell(on), on.name());
            assertEquals(Boolean.TRUE, PerfPlan.benchGpuShell(on), on.name());
            assertEquals(Boolean.FALSE, PerfPlan.benchGpuShell(off), base + ": off for its run, so the pair still compares off and on");
            assertTrue(on.client(), on.name());
            assertFalse(on.server(), on.name() + ": client only (a server draws nothing)");
            assertEquals(off.work(), on.work());
            assertEquals(off.count(), on.count());
            assertEquals(PerfPlan.layout(off), PerfPlan.layout(on), on.name() + ": the same blocks, only the switch differs");
        }
        // every other kind follows the setting
        for (PerfPlan.Kind k : PerfPlan.kinds()) {
            if (!List.of("compact_cores", "de_generator_sinks").contains(k.name()) && !PerfPlan.gpuShell(k)) assertNull(PerfPlan.benchGpuShell(k), k.name());
        }
        String bench = Files.readString(MAIN.resolve("bench/client/ClientBench.java"));
        assertTrue(bench.contains("LookConfig.benchCoreGpuShell = PerfPlan.benchGpuShell(k);"));
        assertEquals(DePlan.scene(kind("de_generator_sinks")).type(), DePlan.scene(kind("de_generator_sinks_gpushell")).type());
        assertEquals(List.of("baseline", "compact_cores", "compact_cores_gpushell"),
                PerfPlan.select("compact_cores,compact_cores_gpushell", false).stream().map(PerfPlan.Kind::name).toList());
        assertThrows(IllegalArgumentException.class, () -> PerfPlan.select("compact_cores_gpushell", true));
    }

    private static PerfPlan.Kind kind(String name) {
        return PerfPlan.kinds().stream().filter(k -> k.name().equals(name)).findFirst().orElseThrow();
    }
}

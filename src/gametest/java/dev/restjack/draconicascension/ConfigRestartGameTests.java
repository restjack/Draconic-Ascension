package dev.restjack.draconicascension;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * #77: the options placed blocks read only when they load are marked {@code .worldRestart()} (the Config screen asks for
 * a restart, and NeoForge keeps the old value until then), each says so in its comment, and no other option is marked.
 * #165: ticketRadius is no longer marked (an open portal keeps the radius it was opened with); the energy buffers stay
 * marked, and a store above a lowered buffer is clamped when it loads.
 */
public final class ConfigRestartGameTests {
    private ConfigRestartGameTests() {}

    /** Every world-restart option, as "file:path" (tiers spelled out). */
    static final Set<String> WORLD = new TreeSet<>(List.of(
            "common:rift.bufferTicks", "common:rift.chunkLoadingPerPlayer",
            "common:riftMagnet.drake.energyBuffer", "common:riftMagnet.wyvern.energyBuffer",
            "common:riftMagnet.draconic.energyBuffer", "common:riftMagnet.chaotic.energyBuffer",
            "server:elevator.drake.buffer", "server:elevator.wyvern.buffer",
            "server:elevator.draconic.buffer", "server:elevator.chaotic.buffer",
            "server:launchPad.drake.buffer", "server:launchPad.wyvern.buffer",
            "server:launchPad.draconic.buffer", "server:launchPad.chaotic.buffer",
            "server:riftCharging.drake.buffer", "server:riftCharging.wyvern.buffer",
            "server:riftCharging.draconic.buffer", "server:riftCharging.chaotic.buffer",
            "server:riftVault.pushPull.store", "server:riftVault.remote.terminalStore"));

    static {
        for (String t : new String[]{"drake", "wyvern", "draconic", "chaotic"})
            for (String k : new String[]{"range", "maxChunks", "extraLoadedChunks"}) WORLD.add("common:wardCrystal." + t + "." + k);
    }

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("config_restart_marks", DAGameTests.AIR_5x4x5, 20, ConfigRestartGameTests::marks));
    }

    static void marks(GameTestHelper helper) {
        Set<String> found = new TreeSet<>();
        List<String> problems = new ArrayList<>();
        collect("common", ConfigFiles.COMMON.getSpec(), "", found, problems);
        collect("server", ConfigFiles.SERVER.getSpec(), "", found, problems);
        collect("client", ConfigFiles.CLIENT.getSpec(), "", found, problems);
        if (!found.equals(WORLD)) problems.add("marked " + found + " but expected " + WORLD);
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    private static void collect(String file, UnmodifiableConfig spec, String prefix, Set<String> found, List<String> problems) {
        for (Map.Entry<String, Object> e : spec.valueMap().entrySet()) {
            String path = prefix + e.getKey();
            if (e.getValue() instanceof UnmodifiableConfig sub) {
                collect(file, sub, path + ".", found, problems);
            } else if (e.getValue() instanceof ModConfigSpec.ValueSpec vs) {
                String comment = vs.getComment() == null ? "" : vs.getComment();
                switch (vs.restartType()) {
                    case WORLD -> {
                        found.add(file + ":" + path);
                        if (!comment.contains(ConfigFiles.WORLD_RESTART)) problems.add(file + ":" + path + " has no restart note");
                    }
                    case GAME -> problems.add(file + ":" + path + " needs a game restart (only the start-up file may)");
                    case NONE -> {
                        if (comment.contains(ConfigFiles.WORLD_RESTART)) problems.add(file + ":" + path + " says restart but is not marked");
                    }
                }
            }
        }
    }
}

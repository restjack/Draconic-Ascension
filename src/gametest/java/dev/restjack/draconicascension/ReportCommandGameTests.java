package dev.restjack.draconicascension;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.stream.Collectors;

import static dev.restjack.draconicascension.CommandGameTests.run;

/**
 * #453: {@code /da report} on the server answers with the version lines and every section; a non-op can't run it.
 * #464: DA's line is this build's version, dev marker included.
 */
public final class ReportCommandGameTests {
    private ReportCommandGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("report_command_has_versions", DAGameTests.AIR_5x4x5, 20, ReportCommandGameTests::hasVersions));
    }

    static void hasVersions(GameTestHelper helper) {
        CommandGameTests.Recorder r = run(helper, true, "da report");
        helper.assertValueEqual(r.keys().get(0), "command.draconicascension.report.title", "click-to-copy title");
        List<String> lines = r.lines.stream().map(Component::getString).collect(Collectors.toList());
        for (String start : List.of("- Minecraft: 26.", "- NeoForge: 26.", "- Draconic Ascension: ", "- Draconic Evolution: ",
                "- Brandon's Core: ", "- CodeChicken Lib: ", "- Other mods: ", "- On: ", "**Config changed from the defaults**",
                "**Last DA warnings and errors**"))
            helper.assertTrue(lines.stream().anyMatch(l -> l.startsWith(start)), "a line starting " + start + " in " + lines);
        helper.assertTrue(lines.stream().noneMatch(l -> l.contains("not loaded")), "every named mod is loaded: " + lines);
        // #464: DA's line shows this build's version (dev builds X.Y.Z-dev+<commit>, -Prelease builds X.Y.Z)
        String expected = System.getProperty("draconicascension.expectedVersion");
        if (expected != null)
            helper.assertTrue(lines.contains("- Draconic Ascension: " + expected), "DA version " + expected + " in " + lines);

        CommandGameTests.Recorder player = run(helper, false, "da report");
        helper.assertTrue(player.keys().stream().noneMatch(k -> k != null && k.startsWith("command.draconicascension.report.")),
                "a non-op never reaches the command: " + player.keys());
        helper.succeed();
    }
}

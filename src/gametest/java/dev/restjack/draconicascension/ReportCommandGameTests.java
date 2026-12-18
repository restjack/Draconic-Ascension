package dev.restjack.draconicascension;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.stream.Collectors;

import static dev.restjack.draconicascension.CommandGameTests.run;

/**
 * #453: {@code /da report} on the server answers with the version lines and every section.
 * #464: DA's line is this build's version, dev marker included.
 * #550: a non-op gets the short version (versions and switches only), sees only help and report under {@code /da},
 * and can't run the rest of {@code /da}.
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

        // #550: the short version for a player
        CommandGameTests.Recorder player = run(helper, false, "da report");
        helper.assertValueEqual(player.keys().get(0), "command.draconicascension.report.title", "a player gets a report too");
        List<String> short_ = player.lines.stream().map(Component::getString).collect(Collectors.toList());
        for (String start : List.of("- Minecraft: 26.", "- NeoForge: 26.", "- Draconic Ascension: ", "- Draconic Evolution: ",
                "- Brandon's Core: ", "- CodeChicken Lib: ", "- On: ", "- Off: "))
            helper.assertTrue(short_.stream().anyMatch(l -> l.startsWith(start)), "a line starting " + start + " in " + short_);
        for (String part : List.of("Config changed", "warnings and errors", "- Side: ", "- Other mods: ", "(default "))
            helper.assertTrue(short_.stream().noneMatch(l -> l.contains(part)), "no " + part + " in the short version: " + short_);
        helper.assertTrue(short_.size() < lines.size(), "shorter than an op's");

        CommandGameTests.Recorder help = run(helper, false, "da");
        helper.assertValueEqual(help.lines.size(), 3, "a player's /da: title, /da help and /da report");
        for (String cmd : List.of("da feature", "da config list common", "da export", "da ward list", "da celestial", "da retrogen",
                "da chunks", "da quarry list"))
            helper.assertTrue(run(helper, false, cmd).keys().stream().noneMatch(k -> k != null && k.startsWith("command.draconicascension.")
                    && !k.equals("command.draconicascension.usage")), "a player can't run /" + cmd);
        helper.succeed();
    }
}

package dev.restjack.draconicascension;

import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

import static dev.restjack.draconicascension.CommandGameTests.run;

/**
 * #549: {@code /da retrogen} counts a chunk marked done, shows the counts the status has, and the plain form names
 * only the last chunk's dimension ({@code show} adds its place). Status and command run in the same tick, so no
 * other chunk is done in between.
 */
public final class RetrogenCommandGameTests {
    private RetrogenCommandGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("retrogen_command_counts", DAGameTests.AIR_5x4x5, 20, RetrogenCommandGameTests::counts));
    }

    static void counts(GameTestHelper h) {
        var server = h.getLevel().getServer();
        Retrogen.Status before = Retrogen.status(server);
        // a chunk near the world's edge that no test loads: marking it done adds one
        Retrogen.markDoneForTest(server, "minecraft:overworld", 1_800_001, -1_800_001);
        Retrogen.Status s = Retrogen.status(server);
        h.assertValueEqual(s.done(), before.done() + 1, "one more chunk done");
        Retrogen.markDoneForTest(server, "minecraft:overworld", 1_800_001, -1_800_001);
        h.assertValueEqual(Retrogen.status(server).done(), s.done(), "the same chunk twice counts once");

        CommandGameTests.Recorder r = run(h, true, "da retrogen");
        String last = s.lastDim() == null ? "command.draconicascension.retrogen.last_none" : "command.draconicascension.retrogen.last";
        h.assertValueEqual(r.keys(), List.of("command.draconicascension.retrogen.title",
                "command.draconicascension.retrogen." + (s.on() ? "on" : "off"), "command.draconicascension.retrogen.done",
                "command.draconicascension.retrogen.waiting", "command.draconicascension.retrogen.run", last), "every line");
        h.assertValueEqual(r.lines.get(2).getString(), "Chunks done: " + NumberFormat.full(s.done()), "the done count");
        h.assertTrue(r.lines.get(3).getString().endsWith(": " + NumberFormat.full(s.waiting())) || Retrogen.status(server).waiting() != s.waiting(),
                "the waiting count: " + r.lines.get(3).getString());

        CommandGameTests.Recorder show = run(h, true, "da retrogen show");
        String lastShow = s.lastDim() == null ? "command.draconicascension.retrogen.last_none" : "command.draconicascension.retrogen.last_at";
        h.assertValueEqual(show.keys().get(5), lastShow, "show: the last chunk's place");

        CommandGameTests.Recorder player = run(h, false, "da retrogen");
        h.assertTrue(player.keys().stream().noneMatch(k -> k != null && k.startsWith("command.draconicascension.retrogen.")), "ops only");
        h.succeed();
    }
}

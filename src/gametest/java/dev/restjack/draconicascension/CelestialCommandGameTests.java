package dev.restjack.draconicascension;

import dev.restjack.draconicascension.celestial.CelestialData;
import dev.restjack.draconicascension.celestial.CelestialLogic;
import dev.restjack.draconicascension.celestial.CelestialTile;
import dev.restjack.draconicascension.celestial.Celestials;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

import static dev.restjack.draconicascension.CommandGameTests.run;

/**
 * #548: {@code /da celestial} lists a block set to lock the weather, and {@code clear <dimension> <pos>} clears its
 * setting and lets go of the shared claim. The weather lock is one claim for the whole server (another test's block
 * may hold it), so the test sets and clears within one tick and puts the saved holder back as it was.
 */
public final class CelestialCommandGameTests {
    private CelestialCommandGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("celestial_command_status_and_clear", DAGameTests.AIR_5x4x5, 40, CelestialCommandGameTests::statusAndClear));
    }

    static void statusAndClear(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 1, 2), abs = h.absolutePos(rel);
        h.setBlock(rel, Celestials.CREATIVE.get());
        CelestialTile t = h.getBlockEntity(rel, CelestialTile.class);
        String dim = h.getLevel().dimension().identifier().toString();
        String at = " " + dim + " " + abs.getX() + " " + abs.getY() + " " + abs.getZ();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(CelestialTile.loaded().contains(t), "the block is in the loaded list"))
                .thenExecute(() -> {
                    CommandGameTests.Recorder before = run(h, true, "da celestial");
                    h.assertTrue(before.lines.stream().noneMatch(l -> l.getString().contains(abs.toShortString())), "not listed while nothing is set");

                    CelestialData d = CelestialData.get(h.getLevel().getServer());
                    String prevHolder = d.lockHolder;
                    long prevSeen = d.lockSeen;
                    try {
                        t.lock.set((byte) CelestialLogic.LOCK_CLEAR);
                        d.lockHolder = t.holderKey(); // as if it held the lock (no tick runs in between)
                        CommandGameTests.Recorder status = run(h, true, "da celestial");
                        h.assertValueEqual(status.keys().get(0), "command.draconicascension.celestial.title", "status title");
                        h.assertTrue(status.lines.stream().anyMatch(l -> l.getString().contains(abs.toShortString()) && l.getString().contains("in effect")),
                                "the block is listed, its lock in effect: " + status.lines);

                        CommandGameTests.Recorder clear = run(h, true, "da celestial clear" + at);
                        h.assertValueEqual(clear.keys(), List.of("command.draconicascension.celestial.cleared_block"), "clear one: done");
                        h.assertTrue(t.lockIndex() == CelestialLogic.LOCK_OFF && t.speedIndex() == CelestialLogic.NORMAL_RATE, "lock off, normal speed");
                        h.assertTrue(d.lockHolder.isEmpty(), "the shared claim is let go");
                        h.assertValueEqual(run(h, true, "da celestial clear" + at).keys(),
                                List.of("command.draconicascension.celestial.nothing_here"), "clear twice: nothing set");
                        h.assertTrue(run(h, true, "da celestial").lines.stream().noneMatch(l -> l.getString().contains(abs.toShortString())), "no longer listed");
                        h.assertValueEqual(run(h, true, "da celestial clear" + " " + dim + " " + abs.getX() + " " + (abs.getY() + 1) + " " + abs.getZ()).keys(),
                                List.of("command.draconicascension.celestial.unknown"), "no block there");
                        CommandGameTests.Recorder player = run(h, false, "da celestial");
                        h.assertTrue(player.keys().stream().noneMatch(k -> k != null && k.startsWith("command.draconicascension.celestial.")), "ops only");
                    } finally {
                        d.lockHolder = prevHolder; // the shared saved claim is put back as it was
                        d.lockSeen = prevSeen;
                    }
                })
                .thenSucceed();
    }
}

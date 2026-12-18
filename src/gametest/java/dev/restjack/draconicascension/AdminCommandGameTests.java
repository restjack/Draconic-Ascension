package dev.restjack.draconicascension;

import dev.restjack.draconicascension.quarry.QuarryGameTests;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryTile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

import static dev.restjack.draconicascension.CommandGameTests.run;

/**
 * The admin commands for DA blocks: {@code /da chunks} (#544). A running Crystal Quarry stands for a block holding
 * chunk tickets; numbers go on the quarry (never the shared config).
 */
public final class AdminCommandGameTests {
    private AdminCommandGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(new DAGameTests.Test("admin_chunks_list_and_release", box, 300, AdminCommandGameTests::chunksListAndRelease));
    }

    /** Does a line hold this text anywhere: as literal text, in a translated line's arguments or in its parts? */
    static boolean has(Component c, String text) {
        if (c.getContents() instanceof PlainTextContents p && p.text().contains(text)) return true;
        if (c.getContents() instanceof TranslatableContents t)
            for (Object a : t.getArgs())
                if (a instanceof Component ac ? has(ac, text) : String.valueOf(a).contains(text)) return true;
        for (Component s : c.getSiblings()) if (has(s, text)) return true;
        return false;
    }

    static boolean any(CommandGameTests.Recorder r, String text) {
        return r.lines.stream().anyMatch(l -> has(l, text));
    }

    /** A slow Creative quarry job on F with chunk loading on (on the block): it holds its own chunk and F. */
    static QuarryTile loadingQuarry(GameTestHelper h, QuarryGameTests.Site s) {
        for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        for (int i = 0; i < 8; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = QuarryGameTests.build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = QuarryGameTests.fast(1).withLoading(true, false);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        QuarryGameTests.laneToF(h, t, s, 1);
        return t;
    }

    static String xyz(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    /**
     * #544: the running quarry is listed (all, and under {@code quarry}, not under {@code ward}); a wrong kind and a
     * position with nothing there are refused; release drops its tickets.
     */
    static void chunksListAndRelease(GameTestHelper h) {
        QuarryGameTests.Site s = QuarryGameTests.site(h);
        QuarryTile t = loadingQuarry(h, s);
        BlockPos at = h.absolutePos(s.controller());
        String dim = h.getLevel().dimension().identifier().toString();
        String where = dim + " " + xyz(at);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> h.assertTrue(t.start(null) == null, "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.heldChunks(), 2, "running: its own chunk and F"))
                .thenExecute(() -> {
                    CommandGameTests.Recorder all = run(h, true, "da chunks");
                    h.assertValueEqual(all.keys().get(0), "command.draconicascension.chunks.title", "the list's title");
                    h.assertTrue(any(all, where), "the quarry is listed: " + all.lines);
                    h.assertTrue(any(run(h, true, "da chunks quarry"), where), "listed under quarry");
                    h.assertTrue(!any(run(h, true, "da chunks ward"), where), "not under ward");
                    h.assertValueEqual(run(h, true, "da chunks nothing").keys(), List.of("command.draconicascension.chunks.unknown_kind"), "a wrong kind");
                    h.assertValueEqual(run(h, true, "da chunks release " + dim + " " + xyz(at.below())).keys(),
                            List.of("command.draconicascension.chunks.none_at"), "nothing holds chunks under the quarry");
                    CommandGameTests.Recorder rel = run(h, true, "da chunks release " + where);
                    h.assertValueEqual(rel.keys(), List.of("command.draconicascension.chunks.released", "command.draconicascension.chunks.released_note"),
                            "released, with the note");
                    h.assertValueEqual(t.heldChunks(), 0, "its tickets are gone");
                    h.assertTrue(!any(run(h, true, "da chunks quarry"), where), "no longer listed");
                })
                .thenSucceed();
    }
}

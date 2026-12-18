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
 * The admin commands for DA blocks: {@code /da chunks} (#544), {@code /da quarry} (#545),
 * {@code /da owner} (#546). A running Crystal Quarry stands for a block holding
 * chunk tickets; numbers go on the quarry (never the shared config).
 */
public final class AdminCommandGameTests {
    private AdminCommandGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(new DAGameTests.Test("admin_chunks_list_and_release", box, 300, AdminCommandGameTests::chunksListAndRelease),
                new DAGameTests.Test("admin_quarry_list_show_stop_start", box, 300, AdminCommandGameTests::quarryCommands),
                new DAGameTests.Test("admin_owner_show_set_clear", box, 40, AdminCommandGameTests::ownerCommands));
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

    /**
     * #545: the running quarry (owned by a test player) is listed, also under its owner's name and not under another
     * name; show answers with its details; stop pauses it and a second stop is refused; start carries on; a position
     * with no quarry is refused.
     */
    static void quarryCommands(GameTestHelper h) {
        QuarryGameTests.Site s = QuarryGameTests.site(h);
        QuarryTile t = loadingQuarry(h, s);
        java.util.UUID id = java.util.UUID.randomUUID();
        String name = "da-oq-" + id.toString().substring(0, 6);
        t.owner.placed(new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(id, name)));
        BlockPos at = h.absolutePos(s.controller());
        String dim = h.getLevel().dimension().identifier().toString();
        String where = dim + " " + xyz(at);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> h.assertTrue(t.start(null) == null, "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.RUNNING, "running"))
                .thenExecute(() -> {
                    CommandGameTests.Recorder all = run(h, true, "da quarry list");
                    h.assertValueEqual(all.keys().get(0), "command.draconicascension.quarry.title", "the list's title");
                    h.assertTrue(any(all, where), "the quarry is listed: " + all.lines);
                    h.assertTrue(any(run(h, true, "da quarry list " + name), where), "listed under its owner");
                    h.assertValueEqual(run(h, true, "da quarry list nobody_545").keys(), List.of("command.draconicascension.quarry.none_of"),
                            "another name: none");
                    CommandGameTests.Recorder show = run(h, true, "da quarry show " + where);
                    h.assertValueEqual(show.keys(), List.of("command.draconicascension.quarry.show.title", "command.draconicascension.quarry.show.state",
                            "command.draconicascension.quarry.show.area", "command.draconicascension.quarry.show.heads",
                            "command.draconicascension.quarry.show.modules", "command.draconicascension.quarry.show.chunk",
                            "command.draconicascension.quarry.show.buffer", "command.draconicascension.quarry.show.progress",
                            "command.draconicascension.quarry.show.energy", "command.draconicascension.quarry.show.error.none"), "show's lines");
                    h.assertTrue(any(show, name), "show names the owner");
                    h.assertValueEqual(run(h, true, "da quarry show " + dim + " " + xyz(at.below())).keys(),
                            List.of("command.draconicascension.quarry.not_quarry"), "no quarry under it");
                    h.assertValueEqual(run(h, true, "da quarry stop " + where).keys(), List.of("command.draconicascension.quarry.stopped"), "stop");
                    h.assertTrue(!t.running.get(), "paused");
                    h.assertValueEqual(run(h, true, "da quarry stop " + where).keys(), List.of("command.draconicascension.quarry.refused"),
                            "a second stop: not running");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.STOPPED, "stopped"))
                .thenExecute(() -> {
                    h.assertValueEqual(run(h, true, "da quarry start " + where).keys(), List.of("command.draconicascension.quarry.started"), "start");
                    h.assertTrue(t.running.get(), "running again");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.RUNNING, "it carries on"))
                .thenSucceed();
    }

    /** Runs a command as an op in the test's own level (for a position given without a dimension). */
    static CommandGameTests.Recorder runHere(GameTestHelper h, String command) {
        var server = h.getLevel().getServer();
        CommandGameTests.Recorder r = new CommandGameTests.Recorder();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSource(r).withLevel(h.getLevel()), command);
        return r;
    }

    /**
     * #546: a quarry controller (a {@link dev.restjack.draconicascension.MachineOwner} machine) with no owner; handed to a
     * player; shown; cleared. A Rift Crystal points to /rift set; a Ward Crystal keeps its owner; a stone block has none.
     */
    static void ownerCommands(GameTestHelper h) {
        QuarryGameTests.Site s = QuarryGameTests.site(h);
        QuarryTile t = QuarryGameTests.build(h, s, QuarryMath.DRAKE, false);
        String at = xyz(h.absolutePos(s.controller()));
        BlockPos rift = new BlockPos(1, 1, 1), ward = new BlockPos(3, 1, 1), stone = new BlockPos(5, 1, 1);
        h.setBlock(rift, dev.restjack.draconicascension.rift.RiftContent.CRYSTALS.get(dev.restjack.draconicascension.rift.RiftLogic.WYVERN).get());
        h.setBlock(ward, dev.restjack.draconicascension.ward.WardCrystals.CREATIVE.get());
        h.setBlock(stone, Blocks.STONE);
        String name = "da-ow-" + java.util.UUID.randomUUID().toString().substring(0, 6);
        String k = "command.draconicascension.owner.";
        h.assertValueEqual(runHere(h, "da owner " + at).keys(), List.of(k + "nobody"), "no owner yet");
        h.assertValueEqual(runHere(h, "da owner " + at + " " + name).keys(), List.of(k + "set"), "handed over");
        h.assertValueEqual(t.owner.name(), name, "the new owner's name");
        h.assertTrue(t.owner.get() != null, "the new owner's id");
        CommandGameTests.Recorder show = runHere(h, "da owner " + at);
        h.assertValueEqual(show.keys(), List.of(k + "show"), "shown");
        h.assertTrue(any(show, name), "show names the owner: " + show.lines);
        h.assertValueEqual(runHere(h, "da owner " + at + " clear").keys(), List.of(k + "cleared"), "cleared");
        h.assertTrue(t.owner.get() == null && t.owner.name().isEmpty(), "no owner now");
        h.assertValueEqual(runHere(h, "da owner " + xyz(h.absolutePos(rift)) + " " + name).keys(), List.of(k + "rift"), "a Rift Crystal: use /rift set");
        h.assertValueEqual(runHere(h, "da owner " + xyz(h.absolutePos(ward)) + " clear").keys(), List.of(k + "fixed"), "a Ward Crystal keeps its owner");
        h.assertValueEqual(runHere(h, "da owner " + xyz(h.absolutePos(stone))).keys(), List.of(k + "none"), "stone: no owner");
        h.assertValueEqual(runHere(h, "da owner " + xyz(h.absolutePos(stone)) + " " + name).keys(), List.of(k + "none"), "stone: nothing to change");
        h.assertValueEqual(runHere(h, "da owner").keys().get(0), "command.draconicascension.usage", "/da owner alone: usage");
        h.succeed();
    }
}

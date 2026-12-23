package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.boxInF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.player;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;
import static dev.restjack.draconicascension.quarry.QuarryOwnModuleGameTests.put;
import static dev.restjack.draconicascension.quarry.QuarryOwnModuleGameTests.quarry;

/**
 * #554: the Heads setting. A Chaotic quarry with two Extra Heads runs 1, 2 or 3 heads: the pick is clamped to 1 .. the
 * most, refused for a player who may not use the quarry, kept sensible when Extra Heads come out or go in, saved, and the
 * heads that really mine (and the power a block) follow it.
 */
public final class QuarryHeadsGameTests {
    private QuarryHeadsGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_heads_setting_clamp", box, 40, QuarryHeadsGameTests::clamp),
                new DAGameTests.Test("quarry_heads_setting_save", box, 40, QuarryHeadsGameTests::save),
                new DAGameTests.Test("quarry_heads_setting_mining", box, 400, QuarryHeadsGameTests::mining),
                new DAGameTests.Test("quarry_heads_go_down_together", box, 600, QuarryHeadsGameTests::downTogether), // #557
                new DAGameTests.Test("quarry_speed_config_update", box, 20, QuarryHeadsGameTests::speedConfigUpdate)); // #572
    }

    private static QuarryTile chaotic(GameTestHelper h, Site s) {
        QuarryTile t = quarry(h, s, QuarryMath.CHAOTIC, 2);
        put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        return t;
    }

    /** 1 .. the most, the most saved as all; refused for another player; Extra Heads out (clamped down) and in again. */
    static void clamp(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = chaotic(h, s);
        h.assertValueEqual(t.maxHeads(), 3, "two Extra Heads: three at most");
        h.assertValueEqual(t.activeHeads(), 3, "all three at first");
        h.assertValueEqual(t.modulePercent(), 20, "two Extra Heads paid for");
        ok(h, t.setHeads(null, 2), "two heads");
        h.assertValueEqual(t.activeHeads(), 2, "two in use");
        h.assertValueEqual((int) t.headsSet.get(), 2, "saved as 2");
        h.assertValueEqual(t.modulePercent(), 10, "one Extra Head paid for");
        h.assertValueEqual(t.activeModules().heads(), 2, "the modules at work give two heads");
        h.assertValueEqual(t.switchedModules().heads(), 3, "both Extra Heads still switched on");
        ok(h, t.setHeads(null, 0), "below 1");
        h.assertValueEqual(t.activeHeads(), 1, "clamped to 1");
        h.assertTrue(!t.activeModules().has(QuarryModules.Kind.EXTRA_HEAD), "no Extra Head at work");
        ok(h, t.setHeads(null, 9), "over the most");
        h.assertValueEqual(t.activeHeads(), 3, "clamped to 3");
        h.assertValueEqual((int) t.headsSet.get(), QuarryHeads.ALL, "the most saves as all");
        // another player may not change it
        FakePlayer owner = player(h), other = player(h);
        h.assertTrue(t.mayEdit(owner), "the first player claims it");
        t.testReplies = new ArrayList<>();
        String[] r = new String[1];
        t.testAsPacket(other, () -> r[0] = t.setHeads(other, 1));
        h.assertValueEqual(r[0], "locked", "refused for another player");
        h.assertValueEqual(t.activeHeads(), 3, "unchanged");
        // two of three, then an Extra Head out: 2 is the most now; out again: 1; one back in: all again (two)
        ok(h, t.setHeads(owner, 2), "the owner picks two");
        ok(h, t.takeModule(null, 0), "an Extra Head out");
        h.assertValueEqual(t.maxHeads(), 2, "one Extra Head: two at most");
        h.assertValueEqual(t.activeHeads(), 2, "two in use");
        h.assertValueEqual((int) t.headsSet.get(), QuarryHeads.ALL, "2 is the most now: all");
        ok(h, t.setHeads(null, 1), "one head");
        ok(h, t.switchModule(null, QuarryModules.Kind.EXTRA_HEAD, false), "Extra Head off");
        h.assertValueEqual(t.activeHeads(), 1, "switched off: one");
        h.assertValueEqual((int) t.headsSet.get(), QuarryHeads.ALL, "1 is the most now: all");
        ok(h, t.switchModule(null, QuarryModules.Kind.EXTRA_HEAD, true), "Extra Head on");
        h.assertValueEqual(t.activeHeads(), 2, "all again: two");
        ok(h, t.setHeads(null, 1), "one head");
        put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        h.assertValueEqual(t.maxHeads(), 3, "an Extra Head in: three at most");
        h.assertValueEqual(t.activeHeads(), 1, "the pick is kept");
        h.succeed();
    }

    /** Saved with the quarry and on the dropped controller; a saved pick at or over the most loads as all. */
    static void save(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = chaotic(h, s);
        ok(h, t.setHeads(null, 2), "two heads");
        CompoundTag saved = t.save.data(false);
        h.assertValueEqual(saved.getIntOr("heads_use", -1), 2, "saved");
        h.assertValueEqual(t.save.data(true).getIntOr("heads_use", -1), 2, "on the dropped controller");
        ok(h, t.setHeads(null, 3), "all");
        h.assertTrue(!t.save.data(false).contains("heads_use"), "all is not written");
        t.save.load(saved, false);
        h.assertValueEqual(t.activeHeads(), 2, "loaded: two");
        h.assertValueEqual((int) t.headsSet.get(), 2, "loaded: saved as 2");
        saved.putInt("heads_use", 3);
        t.save.load(saved, false);
        h.assertValueEqual((int) t.headsSet.get(), QuarryHeads.ALL, "3 is the most: all");
        saved.putInt("heads_use", 1);
        saved.remove("mods");
        t.save.load(saved, false);
        h.assertValueEqual(t.maxHeads(), 1, "no Extra Heads in this save");
        h.assertValueEqual((int) t.headsSet.get(), QuarryHeads.ALL, "1 is the most there: all");
        h.succeed();
    }

    /**
     * A box of F (4 wide, 2 high, 2 long) set to two heads of three: two heads mine, the extra one its strip (the east
     * half); set to one mid job, one head finishes it; every block is mined once.
     */
    static void mining(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int x = 0; x < 4; x++)
            for (int y = 1; y <= 2; y++)
                for (int z = 0; z < 2; z++) h.setBlock(s.inF(x, y, z), Blocks.COBBLESTONE);
        QuarryTile t = chaotic(h, s);
        boxInF(h, t, s, 0, 1, 0, 3, 2, 1);
        ok(h, t.setHeads(null, 2), "two heads");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertTrue(t.heads() >= 2 && t.headStrip(1) != null && t.mined.get() >= 2, "both heads at work"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.heads(), 2, "two heads mine, not three");
                    h.assertValueEqual(t.headPieces().length, 2, "two cursors");
                    QuarryMath.Part strip = t.headStrip(1);
                    int[] piece = QuarryTile.framePiece(t.frame.get());
                    h.assertTrue(strip != null && piece != null && strip.x0() > piece[0] && strip.x1() == piece[2], "the extra head's strip is the east half");
                    ok(h, t.setHeads(null, 1), "one head");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.heads(), 1, "one head mines"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 16L, "every block mined once");
                    for (int x = 0; x < 4; x++)
                        for (int y = 1; y <= 2; y++)
                            for (int z = 0; z < 2; z++) h.assertBlockPresent(Blocks.AIR, s.inF(x, y, z));
                })
                .thenSucceed();
    }

    /**
     * #557: two heads share F; the first head's strip (north half) has a layer more on top. The second head waits until
     * the first has mined down to its layer, and then each layer is mined across the whole piece before the next one
     * down: the blocks come out top layer first, so the pit floor stays even. Both heads still mine (each its own strip).
     */
    static void downTogether(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                for (int y = 1; y <= 2; y++) h.setBlock(s.inF(x, y, z), Blocks.COBBLESTONE);
                if (z < 8 && x < 4) h.setBlock(s.inF(x, 3, z), Blocks.COBBLESTONE);
            }
        QuarryTile t = quarry(h, s, QuarryMath.DRACONIC, 60);
        put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        boxInF(h, t, s, 0, 1, 0, 15, 3, 15);
        t.testLog = new ArrayList<>();
        int z0 = h.absolutePos(s.inF(0, 0, 0)).getZ();
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    List<net.minecraft.core.BlockPos> log = t.testLog;
                    h.assertValueEqual(log.size(), 16 * 16 * 2 + 32, "every block mined once");
                    boolean north = false, south = false;
                    for (int k = 1; k < log.size(); k++) {
                        h.assertTrue(log.get(k).getY() <= log.get(k - 1).getY(), "a layer down only once the layer above is mined: block " + k
                                + " at y " + log.get(k).getY() + " after y " + log.get(k - 1).getY());
                    }
                    for (var p : log) {
                        int z = p.getZ() - z0;
                        north |= z < 8 && p.getY() == log.getLast().getY();
                        south |= z >= 8 && p.getY() == log.getLast().getY();
                    }
                    h.assertTrue(north && south, "both strips mined on the bottom layer");
                })
                .thenSucceed();
    }

    /**
     * #572: an old server file (no crystalQuarry.configVersion) with Drake and Chaotic at the old default speeds and
     * Wyvern changed by its admin: the update moves Drake and Chaotic to the new defaults, keeps Wyvern, saves the
     * version, and does nothing the second time. Run on an in-memory file, never the real config.
     */
    static void speedConfigUpdate(GameTestHelper h) {
        var c = com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        c.set(List.of("crystalQuarry", "drake", "blocksPerSecond"), 2.0);
        c.set(List.of("crystalQuarry", "wyvern", "blocksPerSecond"), 5.0);
        c.set(List.of("crystalQuarry", "chaotic", "blocksPerSecond"), 64.0);
        var r = dev.restjack.draconicascension.ConfigFiles.migrateServerFile(c);
        h.assertTrue(r != null && r.changed().equals(List.of("drake", "chaotic")), "drake and chaotic moved: " + (r == null ? null : r.changed()));
        h.assertValueEqual(((Number) c.get(List.of("crystalQuarry", "drake", "blocksPerSecond"))).doubleValue(), 1.0, "drake");
        h.assertValueEqual(((Number) c.get(List.of("crystalQuarry", "wyvern", "blocksPerSecond"))).doubleValue(), 5.0, "the admin's wyvern kept");
        h.assertValueEqual(((Number) c.get(List.of("crystalQuarry", "chaotic", "blocksPerSecond"))).doubleValue(), 16.0, "chaotic");
        h.assertValueEqual(((Number) c.get(List.of("crystalQuarry", QuarrySpeedMigration.VERSION_KEY))).intValue(), 1, "version saved");
        h.assertTrue(dev.restjack.draconicascension.ConfigFiles.migrateServerFile(c) == null, "it runs once");
        h.succeed();
    }
}

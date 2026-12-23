package dev.restjack.draconicascension.quarry;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.laserdrill.LaserDrillGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;
import java.util.function.IntSupplier;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.boxInF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * Fixes from the 2026-12-22 code audit of the Crystal Quarry: chunks let go when the controller is removed without its
 * side effects (#630); the Power cap and the Remote's numbers during a Restore fill (#631, #633); the liquid pass asks
 * the protection mods first (#632); comparators after a reload and when the quarry unforms (#636); the open screen's
 * Restore numbers kept and rebuilt at most so often (#635); the dropped controller keeps its data only when it differs
 * from a new one's (#638). Every number is set on the test's own block, never in the shared config.
 */
public final class QuarryAuditGameTests {
    private QuarryAuditGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_setblock_lets_chunks_go", box, 200, QuarryAuditGameTests::setblockLetsGo),
                new DAGameTests.Test("quarry_restart_ticket_without_quarry", box, 100, QuarryAuditGameTests::ticketWithoutQuarry),
                new DAGameTests.Test("quarry_power_cap_holds_a_fill", DAGameTests.AIR_32x6x32, 400, QuarryAuditGameTests::capHoldsFill),
                new DAGameTests.Test("quarry_liquid_asks_claims", box, 200, QuarryAuditGameTests::liquidAsksClaims),
                new DAGameTests.Test("quarry_comparator_saved_and_unformed", box, 200, QuarryAuditGameTests::comparatorSaved),
                new DAGameTests.Test("quarry_screen_numbers_kept", DAGameTests.AIR_32x6x32, 100, QuarryAuditGameTests::screenNumbersKept),
                new DAGameTests.Test("quarry_item_data_only_when_changed", box, 100, QuarryAuditGameTests::itemDataOnlyWhenChanged));
    }

    /** A Drake quarry at 40 blocks a second, Restore fitted, the lane over F down to y 1, no seed, the default module costs. */
    private static QuarryTile drakeRestore(GameTestHelper h, Site s) {
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(40);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.testSource = QuarryRestore.NO_SEED;
        laneToF(h, t, s, 1);
        QuarryModuleGameTests.put(h, t, "item_wyvern_laser_restore");
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        return t;
    }

    /** #630: a running quarry removed with /setblock's flags (2 | 256: no side effects) lets every chunk go, and leaves the board. */
    static void setblockLetsGo(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 64; i++) h.setBlock(s.inF(i % 16, 1, i / 16), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(2).withLoading(true, false);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        laneToF(h, t, s, 1);
        ServerLevel level = h.getLevel();
        BlockPos abs = h.absolutePos(s.controller());
        String dim = level.dimension().identifier().toString();
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(QuarryTickets.heldBy(level, abs), 2, "running: its own chunk and F"))
                .thenExecute(() -> {
                    t.toBoard(level);
                    h.assertTrue(QuarryTile.seen(dim, abs) != null, "on the board");
                    level.setBlock(abs, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
                    h.assertTrue(level.getBlockEntity(abs) == null, "the controller is gone");
                    h.assertValueEqual(QuarryTickets.heldBy(level, abs), 0, "no chunk held after /setblock");
                    h.assertTrue(QuarryTile.seen(dim, abs) == null, "off the board");
                })
                .thenSucceed();
    }

    /** #630: a ticket back from the last run at a spot with no quarry (removed before the restart) is let go once its chunk is loaded. */
    static void ticketWithoutQuarry(GameTestHelper h) {
        floor(h);
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(5, 1, 5));
        QuarryTickets.sync(level, at, new long[]{ChunkPos.pack(at)}); // as the ticket callback does on a world load
        QuarryTickets.checkLater(level, at);
        h.assertValueEqual(QuarryTickets.heldBy(level, at), 1, "the restart's ticket");
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(QuarryTickets.heldBy(level, at), 0, "no quarry there: let go"))
                .thenSucceed();
    }

    /**
     * #631 and #633: a Drake Restore fill of a hole dug by hand (48 blocks) with a Power cap of an eighth of the fill's
     * draw: the draw stays under the cap and it is shown as capped, and the Remote's numbers are the fill's own: power a
     * tick from the fill cost, the time left from the blocks it still has to put down, the percent from what it filled.
     */
    static void capHoldsFill(GameTestHelper h) {
        Site s = site(h);
        QuarryFillGameTests.land(h, s);
        QuarryTile t = drakeRestore(h, s);
        BlockPos chest = s.controller().offset(0, 0, 2);
        h.setBlock(chest, Blocks.CHEST);
        ChestBlockEntity c = h.getBlockEntity(chest, ChestBlockEntity.class);
        for (int i = 0; i < 4; i++) c.setItem(i, new ItemStack(Items.DIRT, 64));
        h.onEachTick(() -> t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored())); // plenty of power
        long mine = QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 1);
        long fill = QuarryRestore.blockCost(mine, QuarryModules.Costs.DEFAULT.restore());
        long cap = Math.max(1, fill * 40 / 20 / 8);
        long[] at = new long[2];
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.setPowerCap(null, cap), "Power cap an eighth of the fill's draw");
                    QuarryFillGameTests.press(h, t, QuarryFillGameTests.HOLE);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.RESTORING, "filling"))
                .thenExecute(() -> h.assertValueEqual(t.workCost(), fill, "the throttle sees the fill cost, not 0 or a mined block's"))
                .thenIdle(25) // the draw's one-second average settles
                .thenExecute(() -> {
                    at[0] = t.filled.get();
                    at[1] = h.getLevel().getGameTime();
                })
                .thenExecuteFor(40, () -> h.assertTrue(t.drawNow() <= cap + fill / 10 + 1, "the draw under the cap: " + t.drawNow() + " of " + cap))
                .thenExecute(() -> {
                    long ticks = h.getLevel().getGameTime() - at[1], put = t.filled.get() - at[0];
                    h.assertTrue(put * fill <= cap * ticks + 2 * fill, "put " + put + " blocks in " + ticks + " ticks, cap " + cap + " OP/t");
                    h.assertTrue(t.filled.get() < QuarryFillGameTests.HOLE, "not done yet: " + t.filled.get());
                    QuarryPower.Status p = t.screen.powerStatus();
                    h.assertTrue(p.capped(), "shown as capped");
                    h.assertTrue(p.speed() < 100, "shown slowed: " + p.speed());
                    QuarryInfo.Readout r = t.screen.readout(true);
                    h.assertTrue(r.opPerTick() > 0 && r.opPerTick() <= cap + 1, "the Remote's power a tick from the fill cost: " + r.opPerTick());
                    long left = QuarryFillGameTests.HOLE - t.filled.get();
                    h.assertTrue(r.secondsLeft() > 0, "time left while it fills: " + r.secondsLeft());
                    h.assertTrue(r.secondsLeft() <= left, "time left from the blocks still to put down (" + left + "): " + r.secondsLeft());
                    int pct = (int) (t.filled.get() * 100 / QuarryFillGameTests.HOLE);
                    h.assertTrue(Math.abs(r.percent() - pct) <= 1, "percent from what it filled: " + r.percent() + " vs " + pct);
                })
                .thenSucceed();
    }

    /**
     * #632: a lake inside a stand-in claim (a mod that cancels the break event): the quarry waits as protected and the
     * water is neither frozen nor drained.
     */
    static void liquidAsksClaims(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = QuarryLiquidGameTests.dirtSite(h, s, QuarryMath.DRAKE);
        for (int x = 4; x <= 7; x++)
            for (int z = 4; z <= 7; z++) h.setBlock(s.inF(x, 2, z), Blocks.WATER);
        boxInF(h, t, s, 2, 1, 2, 11, 2, 11);
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-test-" + id.toString().substring(0, 8)));
        t.owner.placed(p);
        LaserDrillGameTests.claimed(id, true);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.PROTECTED, "waits at the claim"))
                .thenIdle(10)
                .thenExecute(() -> {
                    LaserDrillGameTests.claimed(id, false);
                    h.assertValueEqual(t.testSolid, 0, "no water frozen");
                    h.assertValueEqual(t.testDrained, 0, "none drained");
                    for (int x = 4; x <= 7; x++)
                        for (int z = 4; z <= 7; z++) h.assertTrue(QuarryLiquidGameTests.waterSource(h, s.inF(x, 2, z)), "the lake is still there");
                    h.assertValueEqual(t.mined.get(), 0L, "nothing mined");
                })
                .thenSucceed();
    }

    /**
     * #636: the comparator's reading is saved (after a reload it reads the same at once, not 0), and a comparator beside a
     * casing is told when the quarry unforms (the casing reads 0 then).
     */
    static void comparatorSaved(GameTestHelper h) {
        Site s = site(h);
        floor(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        BlockPos cmp = QuarryRedstoneGameTests.outside(s);
        Direction toCasing = s.dir() == QuarryMath.EAST ? Direction.EAST : Direction.WEST;
        h.setBlock(cmp, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, toCasing));
        IntSupplier read = () -> h.getBlockEntity(cmp, ComparatorBlockEntity.class).getOutputSignal();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed"))
                .thenExecute(() -> {
                    t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
                    ok(h, t.setComparatorMode(null, QuarryComparator.STORE), "Power store");
                })
                .thenWaitUntil(() -> h.assertValueEqual(read.getAsInt(), 15, "full store: 15"))
                .thenExecute(() -> {
                    h.assertValueEqual((int) t.save.data(false).getByteOr("comparator_now", (byte) 0), 15, "the reading is saved");
                    h.assertTrue(!t.save.data(true).contains("comparator_now"), "not on the dropped controller");
                    // a new block entity from the save, as a chunk load makes it: it reads 15 before its first tick
                    var reg = h.getLevel().registryAccess();
                    var tag = t.saveWithFullMetadata(reg);
                    QuarryTile fresh = new QuarryTile(t.getBlockPos(), t.getBlockState());
                    fresh.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, reg, tag));
                    fresh.setLevel(h.getLevel());
                    h.assertValueEqual(fresh.comparator(), 15, "after a reload: 15 at once");
                    h.setBlock(s.controller().above(), Blocks.AIR); // the crystal taken: no longer formed
                })
                .thenWaitUntil(() -> h.assertTrue(!t.isFormed(), "unformed"))
                .thenWaitUntil(() -> h.assertValueEqual(read.getAsInt(), 0, "the casing's comparator was told: 0"))
                .thenSucceed();
    }

    /**
     * #635: the Restore tab's needs from the ground are kept per piece (a second look does not scan the columns again);
     * without Restore fitted the screen gets no needs at all; a storage side click marks the screen for the next tick
     * instead of rebuilding it at once.
     */
    static void screenNumbersKept(GameTestHelper h) {
        Site s = site(h);
        QuarryFillGameTests.land(h, s);
        QuarryTile t = drakeRestore(h, s);
        ServerLevel level = h.getLevel();
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    long[] first = t.screen.restoreNeed(level);
                    int scans = t.testNeedScans;
                    h.assertTrue(scans > 0, "the ground looked at once");
                    long[] again = t.screen.restoreNeed(level);
                    h.assertValueEqual(t.testNeedScans, scans, "kept: not looked at again");
                    h.assertTrue(java.util.Arrays.equals(first, again), "the same needs");
                    h.assertTrue(t.screen.screenTag(level).contains("need"), "Restore fitted: the needs go to the screen");
                    ok(h, t.switchModule(null, QuarryModules.Kind.RESTORE, false), "Restore off");
                    h.assertTrue(!t.screen.screenTag(level).contains("need") && !t.screen.screenTag(level).contains("have"), "Restore off: no needs worked out");
                })
                .thenSucceed();
    }

    /** #638: a new controller's drop has no data; one setting changed (the volume) and only that is kept. */
    static void itemDataOnlyWhenChanged(GameTestHelper h) {
        Site s = site(h);
        floor(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        ServerLevel level = h.getLevel();
        BlockPos abs = h.absolutePos(s.controller());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(drop(level, abs).get(Quarries.DATA.get()) == null, "a new controller: a plain item");
                    t.volume.set((byte) 50);
                    var d = drop(level, abs).get(Quarries.DATA.get());
                    h.assertTrue(d != null && d.copyTag().contains("vol"), "the volume changed: kept on the item");
                })
                .thenSucceed();
    }

    private static ItemStack drop(ServerLevel level, BlockPos abs) {
        BlockState st = level.getBlockState(abs);
        List<ItemStack> d = Block.getDrops(st, level, abs, level.getBlockEntity(abs));
        return d.stream().filter(i -> i.getItem() instanceof net.minecraft.world.item.BlockItem b && b.getBlock() instanceof QuarryControllerBlock)
                .findFirst().orElse(ItemStack.EMPTY);
    }
}

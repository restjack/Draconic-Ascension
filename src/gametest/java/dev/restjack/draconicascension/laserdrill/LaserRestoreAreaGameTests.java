package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.DraconicAscension;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.drill;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.install;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.u;

/**
 * #438: the Restore module's area restore. Each test gives its fake player its own seed copy and limits (per player:
 * tests run side by side, so nothing global is changed). The box is columns x 2 to 6, z 5 to 7 (relative) over a stone
 * floor at y 0, from y 1 to 4; the seed had stone at y 1 and grass at y 2, with a cave at (4, 1, 6). {@code
 * perf_laser_restore_area} times a 64x64 job on real seed copies far from the other tests (its own batch).
 */
public final class LaserRestoreAreaGameTests {
    private LaserRestoreAreaGameTests() {}

    /** Small limits so a job takes a few ticks: box side 16, 4 columns and 8 blocks a tick, Undo 1000. */
    static final LaserRestore.Limits LIM = new LaserRestore.Limits(16, 4, 8, 1000);
    /** Spots the box gets: 15 columns of 2, but the seed's cave, the cobblestone and the chest. */
    static final int SPOTS = 15 * 2 - 3;

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_restore_area_corners", DAGameTests.AIR_9x5x9, 20, LaserRestoreAreaGameTests::corners),
                new DAGameTests.Test("laser_restore_area_core_rule", DAGameTests.AIR_9x5x9, 20, LaserRestoreAreaGameTests::coreRule),
                new DAGameTests.Test("laser_restore_area_stops_and_resumes", DAGameTests.AIR_9x5x9, 120, LaserRestoreAreaGameTests::stopsAndResumes),
                new DAGameTests.Test("laser_restore_area_cancel", DAGameTests.AIR_9x5x9, 40, LaserRestoreAreaGameTests::cancel),
                new DAGameTests.Test("laser_restore_area_undo", DAGameTests.AIR_9x5x9, 40, LaserRestoreAreaGameTests::undo),
                new DAGameTests.Test("laser_restore_area_tiers", DAGameTests.AIR_5x4x5, 20, LaserRestoreAreaGameTests::tiers),
                new DAGameTests.Test("laser_restore_area_take_out", DAGameTests.AIR_9x5x9, 40, LaserRestoreAreaGameTests::takeOut), // #467
                new DAGameTests.Test("laser_restore_area_unloaded", DAGameTests.AIR_9x5x9, 80, LaserRestoreAreaGameTests::unloaded),
                new DAGameTests.Test("laser_restore_area_flat", DAGameTests.AIR_9x5x9, 40, LaserRestoreAreaGameTests::flat), // #472
                new DAGameTests.Test("perf_laser_restore_area", DAGameTests.AIR_5x4x5, PERF_TICKS, LaserRestoreAreaGameTests::perf));
    }

    // ------------------------------------------------------------------ helpers

    /** A Chaotic drill with a Restore module, Area on, full of energy (or empty). */
    static ItemStack chaotic(boolean energy) {
        ItemStack st = drill(3, energy ? LaserDrillMath.capacity(u(), 3) : 0, false);
        install(st, LaserModuleGameTests.module("wyvern_laser_restore"));
        LaserDrillRestore.setSettings(st, LaserRestore.Settings.DEFAULT.withArea(true));
        return st;
    }

    /** A survival player holding {@code stack}, with {@code dirt} dirt, the test's seed and {@link #LIM}; the box's floor. */
    static FakePlayer setup(GameTestHelper h, ItemStack stack, int dirt) {
        FakePlayer p = player(h, stack);
        for (int x = 2; x <= 6; x++) for (int z = 5; z <= 7; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        if (dirt > 0) p.getInventory().add(new ItemStack(Items.DIRT, dirt));
        LaserDrills.State s = LaserDrills.of(p);
        s.restoreSource = new LaserRestoreGameTests.FakeSource(
                new LaserRestoreGameTests.FakeCopy(h, 2, true, new BlockPos(4, 1, 6), null, Blocks.IRON_ORE), LaserRestore.Verdict.OK, false);
        s.areaLimits = LIM;
        return p;
    }

    /** Marks the box's two corners; returns what the second did. */
    static LaserRestoreArea.Mark start(GameTestHelper h, FakePlayer p, ItemStack stack) {
        LaserRestoreArea.Mark first = LaserRestoreArea.mark(p, stack, h.absolutePos(new BlockPos(2, 1, 5)), LIM);
        h.assertValueEqual(first, LaserRestoreArea.Mark.FIRST, "the first corner");
        return LaserRestoreArea.mark(p, stack, h.absolutePos(new BlockPos(6, 4, 7)), LIM);
    }

    /** Ticks the job (all in this game tick) until it ends or {@code stop} says so; the job as it is then (null: ended). */
    static LaserRestore.@Nullable Area run(GameTestHelper h, FakePlayer p, ItemStack stack, Predicate<LaserRestore.Area> stop) {
        LaserRestore.Area a = null;
        for (int i = 0; i < 200; i++) {
            a = LaserRestoreArea.tick(h.getLevel(), p, stack, LIM, false);
            if (a == null || stop.test(a)) return a;
        }
        return a;
    }

    static boolean is(GameTestHelper h, int x, int y, int z, net.minecraft.world.level.block.Block b) {
        return h.getBlockState(new BlockPos(x, y, z)).is(b);
    }

    /** The box as the job leaves it: grass at y 2, dirt at y 1, but the cave, the cobblestone and the chest; nothing higher. */
    static void assertFilled(GameTestHelper h) {
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++) {
                h.assertTrue(is(h, x, 2, z, Blocks.GRASS_BLOCK), "grass on top at " + x + "," + z);
                for (int y = 3; y <= 4; y++) h.assertTrue(is(h, x, y, z, Blocks.AIR), "never above the seed's top at " + x + "," + y + "," + z);
                h.assertTrue(is(h, x, 0, z, Blocks.STONE), "the floor untouched");
            }
        h.assertTrue(is(h, 4, 1, 6, Blocks.AIR), "the seed's cave stays open");
        h.assertTrue(is(h, 5, 1, 6, Blocks.COBBLESTONE), "never replaces a block");
        h.assertTrue(is(h, 6, 1, 7, Blocks.CHEST), "never touches a block entity");
        h.assertTrue(is(h, 2, 1, 5, Blocks.DIRT), "dirt under the grass");
    }

    /** Filled spots in the box (y 1 to 4; a cobblestone or chest the test put there is not counted). */
    static int filled(GameTestHelper h) {
        int n = 0;
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++)
                for (int y = 1; y <= 4; y++) {
                    var st = h.getBlockState(new BlockPos(x, y, z));
                    if (!st.isAir() && !st.is(Blocks.COBBLESTONE) && !st.is(Blocks.CHEST)) n++;
                }
        return n;
    }

    // ------------------------------------------------------------------ the tests

    /**
     * Corners and the box limit: the first corner is kept on the drill; a second corner making a box wider than the
     * limit is refused (the first stays); one inside starts the job. A second drill can't start another job while one
     * runs; sneak + use cancels it, then the other may. Sneak + use with only a first corner forgets it.
     */
    static void corners(GameTestHelper h) {
        ItemStack stack = chaotic(true);
        FakePlayer p = setup(h, stack, 0);
        h.assertTrue(LaserRestoreArea.on(stack), "a Chaotic drill with Area on is in Area mode");
        LaserRestore.Limits four = new LaserRestore.Limits(4, 4, 8, 1000);
        h.assertValueEqual(LaserRestoreArea.mark(p, stack, h.absolutePos(new BlockPos(2, 1, 5)), four), LaserRestoreArea.Mark.FIRST, "first corner");
        LaserRestore.Area first = LaserDrillRestore.area(stack);
        h.assertTrue(first != null && !first.running(), "the first corner is on the drill");
        h.assertValueEqual(LaserRestoreArea.mark(p, stack, h.absolutePos(new BlockPos(6, 4, 7)), four), LaserRestoreArea.Mark.TOO_BIG, "5 across, limit 4");
        h.assertValueEqual(LaserDrillRestore.area(stack), first, "the first corner stays");
        h.assertValueEqual(LaserRestoreArea.mark(p, stack, h.absolutePos(new BlockPos(5, 4, 7)), four), LaserRestoreArea.Mark.STARTED, "4 across fits");
        LaserRestore.Area job = LaserDrillRestore.area(stack);
        h.assertTrue(job != null && job.running() && job.total() == 4 * 3, "the job: 4 x 3 columns");
        h.assertValueEqual(job.maxY() - job.minY() + 1, 4, "4 high");
        h.assertValueEqual(LaserRestoreArea.mark(p, stack, h.absolutePos(new BlockPos(3, 1, 5)), four), LaserRestoreArea.Mark.RUNNING, "a running job keeps its box");
        // a second drill: busy while the first job runs
        ItemStack other = chaotic(true);
        LaserRestoreArea.mark(p, other, h.absolutePos(new BlockPos(2, 1, 5)), four);
        h.assertValueEqual(LaserRestoreArea.mark(p, other, h.absolutePos(new BlockPos(3, 1, 6)), four), LaserRestoreArea.Mark.BUSY, "one job at a time");
        h.assertTrue(LaserRestoreArea.cancel(p, stack), "sneak + use cancels it");
        h.assertTrue(LaserDrillRestore.area(stack) == null, "gone from the drill");
        h.assertValueEqual(LaserRestoreArea.mark(p, other, h.absolutePos(new BlockPos(3, 1, 6)), four), LaserRestoreArea.Mark.STARTED, "now the other may");
        LaserRestoreArea.cancel(p, other);
        LaserRestoreArea.mark(p, stack, h.absolutePos(new BlockPos(2, 1, 5)), four);
        h.assertTrue(LaserRestoreArea.cancel(p, stack) && LaserDrillRestore.area(stack) == null, "sneak + use forgets a first corner");
        h.assertTrue(!LaserRestoreArea.cancel(p, stack), "nothing to cancel");
        h.assertValueEqual(LaserRestore.Limits.DEFAULT.maxSide(), 64, "the config's default box: 64 across");
        h.succeed();
    }

    /**
     * The background job fills the box with the beam's rule: only spots empty now and solid in the seed, never replacing a
     * block or touching a block entity, never above the seed's top, never the seed's cave; items from the inventory and
     * energy from the drill. Halfway the drill is saved and loaded and given to a new player (a restart): the job goes on
     * from the drill and finishes.
     */
    static void coreRule(GameTestHelper h) {
        ItemStack stack = chaotic(true);
        FakePlayer p = setup(h, stack, 64);
        h.setBlock(new BlockPos(5, 1, 6), Blocks.COBBLESTONE);
        h.setBlock(new BlockPos(6, 1, 7), Blocks.CHEST);
        LaserDrillItem item = (LaserDrillItem) stack.getItem();
        long before = item.getEnergyStored(stack);
        h.assertValueEqual(start(h, p, stack), LaserRestoreArea.Mark.STARTED, "the job starts");
        for (int i = 0; i < 3; i++) LaserRestoreArea.tick(h.getLevel(), p, stack, LIM, false);
        int half = filled(h);
        h.assertTrue(half > 0 && half < SPOTS, "a few columns a tick: " + half + " after 3 ticks");
        // a restart: the drill saved and loaded, a new player (no live state)
        LaserRestore.Area mid = LaserDrills.of(p).area();
        ItemStack loaded = LaserPowerGameTests.saveAndLoad(h, stack);
        LaserRestore.Area saved = LaserDrillRestore.area(loaded);
        h.assertTrue(saved != null && saved.running() && saved.id() == mid.id(), "the job is saved on the drill");
        FakePlayer p2 = setup(h, loaded, 64);
        LaserRestore.Area end = run(h, p2, loaded, a -> false);
        h.assertTrue(end == null, "the job ended");
        h.assertTrue(LaserDrillRestore.area(loaded) == null, "and left the drill");
        assertFilled(h);
        h.assertValueEqual(filled(h), SPOTS, "every spot the rule allows, once");
        h.assertValueEqual(64 - p.getInventory().countItem(Items.DIRT) + 64 - p2.getInventory().countItem(Items.DIRT), SPOTS, "one dirt a block");
        h.assertTrue(item.getEnergyStored(loaded) < before, "it used energy");
        h.succeed();
    }

    /**
     * #467: Take out while a job runs is allowed: the job keeps going (same job, still running) and takes its blocks
     * from the inventory, where they now are. One dirt a block in all, none lost or made twice.
     */
    static void takeOut(GameTestHelper h) {
        ItemStack stack = chaotic(true);
        FakePlayer p = setup(h, stack, 0);
        h.setBlock(new BlockPos(5, 1, 6), Blocks.COBBLESTONE);
        h.setBlock(new BlockPos(6, 1, 7), Blocks.CHEST);
        LaserDrillRestore.setStore(stack, LaserRestore.Store.EMPTY.plus("minecraft:dirt", 40));
        h.assertValueEqual(start(h, p, stack), LaserRestoreArea.Mark.STARTED, "the job starts");
        LaserRestoreArea.tick(h.getLevel(), p, stack, LIM, false);
        int first = filled(h);
        int inStore = LaserDrillRestore.store(stack).count("minecraft:dirt");
        h.assertTrue(first > 0 && inStore == 40 - first, "the first tick used the store: " + first);
        LaserRestore.Area before = LaserDrillRestore.area(stack);
        h.assertValueEqual(LaserDrillRestore.takeOut(p, 0), LaserDrillRestore.TakeOut.ALL, "taken out while the job runs");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), inStore, "the store's dirt in the inventory");
        LaserRestore.Area after = LaserDrillRestore.area(stack);
        h.assertTrue(after != null && after.running() && before != null && after.id() == before.id(), "the same job still runs");
        h.assertTrue(run(h, p, stack, a -> false) == null, "the job ended");
        assertFilled(h);
        h.assertValueEqual(filled(h), SPOTS, "every spot filled");
        h.assertValueEqual(40 - p.getInventory().countItem(Items.DIRT) - LaserDrillRestore.store(stack).total(), SPOTS, "one dirt a block, none lost");
        h.succeed();
    }

    /**
     * Stops when energy or blocks run out, and goes on by itself once there is some again: no energy, nothing placed;
     * charged, it fills until the 5 dirt are gone and says which item it needs; with more dirt it finishes.
     */
    static void stopsAndResumes(GameTestHelper h) {
        ItemStack stack = chaotic(false);
        FakePlayer p = setup(h, stack, 5);
        h.assertValueEqual(start(h, p, stack), LaserRestoreArea.Mark.STARTED, "the job starts");
        h.startSequence()
                .thenExecute(() -> {
                    LaserRestore.Area a = run(h, p, stack, x -> x.state() != LaserRestore.AreaStatus.RUNNING);
                    h.assertTrue(a != null && a.state() == LaserRestore.AreaStatus.NO_POWER, "no energy: stopped, " + a);
                    h.assertValueEqual(filled(h), 0, "nothing placed");
                    h.assertValueEqual(LaserDrillRestore.area(stack).state(), LaserRestore.AreaStatus.NO_POWER, "the drill shows why");
                    com.brandon3055.brandonscore.api.power.IOPStorage op = com.brandon3055.brandonscore.utils.EnergyUtils.getStorage(stack);
                    op.modifyEnergyStored(LaserDrillMath.capacity(u(), 3) - op.getOPStored()); // charged
                })
                .thenExecuteAfter(LaserRestore.AREA_RETRY + 1, () -> {
                    LaserRestore.Area a = run(h, p, stack, x -> x.state() != LaserRestore.AreaStatus.RUNNING);
                    h.assertTrue(a != null && a.state() == LaserRestore.AreaStatus.NO_ITEMS, "charged: it goes on until the dirt is gone, " + a);
                    h.assertValueEqual(a.missing(), "minecraft:dirt", "it needs dirt");
                    h.assertValueEqual(filled(h), 5, "the 5 dirt went down");
                    h.assertValueEqual(a.placed(), 5, "5 placed");
                    p.getInventory().add(new ItemStack(Items.DIRT, 64));
                    a = LaserRestoreArea.tick(h.getLevel(), p, stack, LIM, false);
                    h.assertTrue(a != null && a.state() == LaserRestore.AreaStatus.NO_ITEMS && filled(h) == 5, "it waits before it tries again");
                })
                .thenExecuteAfter(LaserRestore.AREA_RETRY + 1, () -> {
                    h.assertTrue(run(h, p, stack, x -> false) == null, "with dirt again it finishes");
                    h.assertValueEqual(filled(h), 15 * 2 - 1, "every spot (no cobblestone or chest here)");
                })
                .thenSucceed();
    }

    /**
     * Cancel: the job stops, its blocks stay. With an Undo of 10 blocks, Undo takes back those 10 (over a few ticks,
     * highest first), gives their dirt back and leaves the rest.
     */
    static void cancel(GameTestHelper h) {
        ItemStack stack = chaotic(true);
        FakePlayer p = setup(h, stack, 64);
        LaserDrills.State s = LaserDrills.of(p);
        LaserRestore.Limits small = new LaserRestore.Limits(16, 4, 8, 10);
        LaserRestoreArea.mark(p, stack, h.absolutePos(new BlockPos(2, 1, 5)), small);
        h.assertValueEqual(LaserRestoreArea.mark(p, stack, h.absolutePos(new BlockPos(6, 4, 7)), small), LaserRestoreArea.Mark.STARTED, "started");
        // #470: tick until more is placed than the Undo keeps. How much a tick places depends on where the box sits on the
        // chunk grid (the job works chunk by chunk, and the test's place in the world changes each run), so no fixed count.
        LaserRestore.Area a = null;
        for (int i = 0; i < 20 && filled(h) <= 10; i++) a = LaserRestoreArea.tick(h.getLevel(), p, stack, small, false);
        int placed = filled(h);
        h.assertTrue(placed > 10, "more placed than the Undo keeps: " + placed);
        h.assertTrue(a != null && a.running(), "the job still runs: " + a);
        h.assertValueEqual(s.areaUndoBlocks(), 10, "the Undo keeps 10");
        h.assertTrue(LaserRestoreArea.cancel(p, stack), "cancelled");
        h.assertTrue(LaserDrillRestore.area(stack) == null && s.area() == null, "the job is gone");
        h.assertTrue(LaserRestoreArea.tick(h.getLevel(), p, stack, small, false) == null, "nothing runs");
        h.assertValueEqual(filled(h), placed, "its blocks stay");
        int dirt = p.getInventory().countItem(Items.DIRT);
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.status(), LaserDrillUndo.Status.AREA, "Undo takes the area job");
        h.assertTrue(r.truncated(), "and says part of it can't be undone");
        for (int i = 0; i < 20 && s.areaTakeBack != null; i++) LaserRestoreArea.playerTick(p);
        h.assertTrue(s.areaTakeBack == null, "taken back");
        h.assertValueEqual(filled(h), placed - 10, "the 10 it kept went, the rest stay");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), dirt + 10, "their dirt is given back");
        h.succeed();
    }

    /**
     * One Undo for the whole job: after it finishes, Undo takes back every block (a share a tick) and gives every dirt
     * back. Undo while a job runs stops it first.
     */
    static void undo(GameTestHelper h) {
        ItemStack stack = chaotic(true);
        FakePlayer p = setup(h, stack, 64);
        LaserDrills.State s = LaserDrills.of(p);
        start(h, p, stack);
        h.assertTrue(run(h, p, stack, a -> false) == null, "done");
        h.assertValueEqual(filled(h), 15 * 2 - 1, "filled");
        h.assertValueEqual(s.areaUndoBlocks(), 15 * 2 - 1, "one Undo holds the whole job");
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.status(), LaserDrillUndo.Status.AREA, "Undo takes the area job");
        h.assertValueEqual(r.kept(), 15 * 2 - 1, "all of it");
        for (int i = 0; i < 20 && s.areaTakeBack != null; i++) LaserRestoreArea.playerTick(p);
        h.assertValueEqual(filled(h), 0, "all taken back");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 64, "every dirt given back");
        h.assertTrue(LaserDrillUndo.undo(p, 0).status() != LaserDrillUndo.Status.AREA, "only once");
        // Undo while a job runs: it stops first
        start(h, p, stack);
        h.startSequence()
                .thenExecuteAfter(LaserUndo.COOLDOWN + 1, () -> {
                    LaserRestoreArea.tick(h.getLevel(), p, stack, LIM, false);
                    h.assertTrue(filled(h) > 0, "the new job placed some");
                    h.assertValueEqual(LaserDrillUndo.undo(p, 0).status(), LaserDrillUndo.Status.AREA, "Undo takes the running job");
                    h.assertTrue(LaserDrillRestore.area(stack) == null && s.area() == null, "and stops it");
                    for (int i = 0; i < 20 && s.areaTakeBack != null; i++) LaserRestoreArea.playerTick(p);
                    h.assertTrue(LaserRestoreArea.tick(h.getLevel(), p, stack, LIM, false) == null, "nothing runs");
                    h.assertValueEqual(filled(h), 0, "taken back");
                })
                .thenSucceed();
    }

    /**
     * Tier gating: Area needs a Chaotic drill (or the Creative drill); on Wyvern and Draconic drills it is locked (what is
     * saved stays) and use digs or restores as before; the wheel's packet can't switch it on there.
     */
    static void tiers(GameTestHelper h) {
        LaserRestore.Settings area = LaserRestore.Settings.DEFAULT.withArea(true);
        for (int tier = 1; tier <= 3; tier++) {
            ItemStack st = drill(tier, 0, false);
            install(st, LaserModuleGameTests.module("wyvern_laser_restore"));
            LaserDrillRestore.setSettings(st, area);
            h.assertValueEqual(LaserDrillRestore.effective(st).area(), tier >= 3, "tier " + tier + ": Area " + (tier >= 3 ? "works" : "locked"));
            h.assertValueEqual(LaserRestoreArea.on(st), tier >= 3, "tier " + tier + ": Area mode");
            h.assertTrue(LaserDrillRestore.settings(st).area(), "tier " + tier + ": what is saved stays");
            ItemStack fresh = drill(tier, 0, false);
            install(fresh, LaserModuleGameTests.module("wyvern_laser_restore"));
            LaserDrillNet.set(fresh, tier, LaserDrillMath.K_RESTORE, area.pack());
            h.assertValueEqual(LaserDrillRestore.settings(fresh).area(), tier >= 3, "tier " + tier + ": the wheel's packet");
        }
        ItemStack creative = new ItemStack(LaserDrills.CREATIVE.get());
        LaserDrillBuiltIn.fill(creative);
        LaserModules.setOn(creative, LaserModules.RESTORE, true);
        LaserDrillRestore.setSettings(creative, area);
        h.assertTrue(LaserRestoreArea.on(creative), "the Creative drill has Area");
        ItemStack off = chaotic(false);
        LaserModules.setOn(off, LaserModules.RESTORE, false);
        h.assertTrue(!LaserRestoreArea.on(off), "the Restore module switched off: no Area mode");
        h.succeed();
    }

    /**
     * #472: an area job on a superflat world fills from the layer list (stone, bedrock, dirt, grass from relative y 0):
     * dirt and grass back, the bedrock layer's spots left open, nothing over the top; one dirt a block. With the void
     * preset the second corner is refused with the "can't be read" message.
     */
    static void flat(GameTestHelper h) {
        ItemStack stack = chaotic(true);
        FakePlayer p = setup(h, stack, 64);
        LaserDrills.State s = LaserDrills.of(p);
        FlatTerrain.Source flat = LaserRestoreGameTests.flat(h, Blocks.STONE, Blocks.BEDROCK, Blocks.DIRT, Blocks.GRASS_BLOCK);
        s.restoreSource = new LaserRestoreGameTests.FakeSource(flat.copy(0, 0), LaserRestore.Verdict.OK, false);
        h.assertValueEqual(start(h, p, stack), LaserRestoreArea.Mark.STARTED, "the job starts");
        h.assertTrue(run(h, p, stack, a -> false) == null, "the job ended");
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++) {
                h.assertTrue(is(h, x, 0, z, Blocks.STONE), "the floor untouched");
                h.assertTrue(is(h, x, 1, z, Blocks.AIR), "bedrock is never placed at " + x + "," + z);
                h.assertTrue(is(h, x, 2, z, Blocks.DIRT), "dirt at " + x + "," + z);
                h.assertTrue(is(h, x, 3, z, Blocks.GRASS_BLOCK), "grass on top at " + x + "," + z);
                h.assertTrue(is(h, x, 4, z, Blocks.AIR), "nothing over the top layer");
            }
        h.assertValueEqual(64 - p.getInventory().countItem(Items.DIRT), 30, "one dirt a block");
        ItemStack other = chaotic(true);
        FakePlayer q = setup(h, other, 0);
        LaserDrills.of(q).restoreSource = LaserRestoreGameTests.flat(h, Blocks.AIR);
        h.assertValueEqual(start(h, q, other), LaserRestoreArea.Mark.UNSUPPORTED, "the void preset: refused");
        h.succeed();
    }

    /**
     * Only loaded chunks: a chunk that is not loaded waits (its columns stay empty) while the others are filled; with
     * none left loaded the job waits, and goes on once the chunk is loaded again. Asking about a far chunk never loads
     * it.
     */
    static void unloaded(GameTestHelper h) {
        ItemStack stack = chaotic(true);
        FakePlayer p = setup(h, stack, 64);
        LaserDrills.State s = LaserDrills.of(p);
        BlockPos corner = h.absolutePos(new BlockPos(2, 1, 5));
        long off = LaserRestore.chunkKey(corner.getX() >> 4, corner.getZ() >> 4);
        s.areaLoaded = k -> k != off; // the first corner's chunk counts as not loaded
        start(h, p, stack);
        h.startSequence()
                .thenExecute(() -> {
                    LaserRestore.Area a = run(h, p, stack, x -> x.state() != LaserRestore.AreaStatus.RUNNING);
                    h.assertTrue(a != null && a.state() == LaserRestore.AreaStatus.WAIT_CHUNKS, "waits for the chunk: " + a);
                    for (int x = 2; x <= 6; x++)
                        for (int z = 5; z <= 7; z++) {
                            BlockPos c = h.absolutePos(new BlockPos(x, 2, z));
                            boolean inOff = LaserRestore.chunkKey(c.getX() >> 4, c.getZ() >> 4) == off;
                            h.assertValueEqual(is(h, x, 2, z, Blocks.GRASS_BLOCK), !inOff, "column " + x + "," + z + (inOff ? " waits" : " filled"));
                        }
                    // the real check never loads a chunk
                    int far = 200_000;
                    h.assertTrue(!h.getLevel().hasChunk(far, far), "a far chunk is not loaded");
                    h.assertTrue(!LaserRestoreArea.loaded(h.getLevel(), s, LaserRestore.chunkKey(far, far)), "it counts as not loaded");
                    h.assertTrue(!h.getLevel().hasChunk(far, far), "and asking did not load it");
                    s.areaLoaded = null; // loaded again
                })
                .thenExecuteAfter(LaserRestore.AREA_RETRY + 1, () -> {
                    h.assertTrue(run(h, p, stack, x -> false) == null, "it finishes");
                    h.assertValueEqual(filled(h), 15 * 2 - 1, "every spot");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the performance check

    /**
     * Ticks the perf check may take. A 64x64x8 job at the default 16 columns and 64 blocks a tick works for about 800
     * ticks; the GameTest server runs ticks as fast as it can, so the seconds the seed copies take (off the thread) are
     * many more ticks here than at 20 a second.
     */
    static final int PERF_TICKS = 100_000;
    /** Where it runs: chunk (PERF_CX, PERF_CZ) and up, far from every other test; 4x4 chunks of box and a ring around. */
    static final int PERF_CX = 30_000, PERF_CZ = 30_000, PERF_SIDE = 64, PERF_HIGH = 8;

    /**
     * #438 performance: a 64x64 column, 8 high job (the config's default biggest box) far from the other tests, on real
     * seed copies (the overworld's noise generator, seed 438, made off the server thread by {@link SeedTerrain}'s own
     * worker, so their cost is in the wait, not the tick), the config's default work a tick (16 columns, 64 blocks).
     * The flat test world is all air where the copy has deepslate, so nearly every spot is filled: the heaviest job of
     * that size. The seed check runs as usual; its verdict (the flat ground is far under the seed's) is taken as OK.
     * Each tick of the job is timed (what it adds to the server's tick), then the whole-job Undo the same way. The
     * numbers go to the log and {@code da-perf.txt} ("DA-PERF laser_restore_area").
     */
    static void perf(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ItemStack stack = new ItemStack(LaserDrills.CREATIVE.get()); // free: the cost measured is the world's, not the inventory's
        LaserDrillBuiltIn.fill(stack);
        LaserModules.setOn(stack, LaserModules.RESTORE, true);
        LaserDrillRestore.setSettings(stack, LaserRestore.Settings.DEFAULT.withArea(true));
        FakePlayer p = player(h, stack);
        LaserDrills.State s = LaserDrills.of(p);
        LaserRestore.Limits lim = new LaserRestore.Limits(PERF_SIDE, LaserRestore.AREA_COLUMNS, LaserRestore.AREA_BLOCKS, LaserRestore.AREA_UNDO);
        s.areaLimits = lim;
        s.restoreSource = realSource(level, 438L);
        int chunks = PERF_SIDE / 16;
        List<long[]> forced = new ArrayList<>();
        long[] times = new long[PERF_TICKS];
        boolean[] waiting = new boolean[PERF_TICKS];
        int[] n = {0}, waitSeed = {0};
        long[] wall = {0};
        long[] undoNs = {0, 0, 0}; // total, max, ticks
        int[] top = {0};
        h.startSequence()
                .thenExecute(() -> { // set up, untimed: the box's chunks and a ring around them loaded (the test's doing, never the job's)
                    for (int cx = PERF_CX - 1; cx <= PERF_CX + chunks; cx++)
                        for (int cz = PERF_CZ - 1; cz <= PERF_CZ + chunks; cz++) {
                            level.setChunkForced(cx, cz, true);
                            level.getChunk(cx, cz);
                            forced.add(new long[]{cx, cz});
                        }
                    int x0 = PERF_CX << 4, z0 = PERF_CZ << 4;
                    top[0] = level.getHeight(Heightmap.Types.WORLD_SURFACE, x0, z0);
                    LaserRestoreArea.mark(p, stack, new BlockPos(x0, top[0], z0), lim);
                    LaserRestoreArea.Mark m = LaserRestoreArea.mark(p, stack, new BlockPos(x0 + PERF_SIDE - 1, top[0] + PERF_HIGH - 1, z0 + PERF_SIDE - 1), lim);
                    h.assertValueEqual(m, LaserRestoreArea.Mark.STARTED, "the job starts");
                    wall[0] = System.nanoTime();
                })
                .thenWaitUntil(() -> {
                    long t0 = System.nanoTime();
                    LaserRestore.Area a = LaserRestoreArea.tick(level, p, stack, lim, false);
                    long dt = System.nanoTime() - t0;
                    if (n[0] < times.length) times[n[0]++] = dt;
                    if (a != null && a.state() == LaserRestore.AreaStatus.WAIT_SEED) {
                        waitSeed[0]++;
                        if (n[0] <= times.length) waiting[n[0] - 1] = true;
                    }
                    h.assertTrue(a == null, "still running");
                })
                .thenExecute(() -> {
                    double secs = (System.nanoTime() - wall[0]) / 1e9;
                    int ticks = n[0], working = ticks - waitSeed[0];
                    h.assertTrue(s.areaUndoBlocks() > PERF_SIDE * PERF_SIDE, "it filled the box: " + s.areaUndoBlocks() + " blocks");
                    long sum = 0, max = 0;
                    for (int i = 0; i < ticks; i++) {
                        sum += times[i];
                        max = Math.max(max, times[i]);
                    }
                    long[] sorted = java.util.Arrays.copyOf(times, ticks);
                    java.util.Arrays.sort(sorted);
                    int maxAt = 0;
                    for (int i = 0; i < ticks; i++) if (times[i] == max) maxAt = i;
                    note(String.format(java.util.Locale.ROOT, "DA-PERF laser_restore_area slowest ticks: %.3f / %.3f / %.3f ms, p99 %.3f ms; the slowest was tick %d of %d (%s)%n",
                            sorted[ticks - 1] / 1e6, sorted[Math.max(0, ticks - 2)] / 1e6, sorted[Math.max(0, ticks - 3)] / 1e6,
                            sorted[Math.min(ticks - 1, ticks * 99 / 100)] / 1e6, maxAt, ticks, waiting[maxAt] ? "waiting for seed copies" : "working"));
                    note(String.format(java.util.Locale.ROOT,
                            "DA-PERF laser_restore_area: %dx%d columns x %d high, %d blocks placed; %d ticks in %.1f s (the test server runs flat out),"
                                    + " %d of them working (%.1f s at 20 TPS), %d waiting for seed copies (%d chunks, made off the server thread);"
                                    + " job per tick mean %.3f ms, median %.3f ms, p95 %.3f ms, max %.3f ms; working ticks mean %.3f ms (16 columns, 64 blocks a tick)%n",
                            PERF_SIDE, PERF_SIDE, PERF_HIGH, s.areaUndoBlocks(), ticks, secs, working, working / 20.0, waitSeed[0], forced.size(),
                            sum / 1e6 / Math.max(1, ticks), sorted[ticks / 2] / 1e6, sorted[Math.min(ticks - 1, ticks * 95 / 100)] / 1e6, max / 1e6,
                            workNs(times, ticks, waiting) / 1e6 / Math.max(1, working)));
                    LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
                    h.assertValueEqual(r.status(), LaserDrillUndo.Status.FAR, "the Undo is far from the test's player");
                    // the Undo, from the middle of the box: its take-back timed a tick at a time
                    p.snapTo((PERF_CX << 4) + PERF_SIDE / 2.0, top[0] + PERF_HIGH, (PERF_CZ << 4) + PERF_SIDE / 2.0, 0F, 0F);
                    s.lastUndo = Long.MIN_VALUE;
                    long t0 = System.nanoTime();
                    r = LaserDrillUndo.undo(p, 0);
                    long dt = System.nanoTime() - t0;
                    undoNs[0] += dt;
                    undoNs[1] = Math.max(undoNs[1], dt);
                    undoNs[2]++;
                    h.assertValueEqual(r.status(), LaserDrillUndo.Status.AREA, "the whole job's Undo");
                })
                .thenWaitUntil(() -> {
                    long t0 = System.nanoTime();
                    LaserRestoreArea.playerTick(p);
                    long dt = System.nanoTime() - t0;
                    undoNs[0] += dt;
                    undoNs[1] = Math.max(undoNs[1], dt);
                    undoNs[2]++;
                    h.assertTrue(s.areaTakeBack == null, "taking back");
                })
                .thenExecute(() -> {
                    note(String.format(java.util.Locale.ROOT, "DA-PERF laser_restore_area undo: %d ticks, per tick mean %.3f ms, max %.3f ms (256 blocks a tick)%n",
                            undoNs[2], undoNs[0] / 1e6 / Math.max(1, undoNs[2]), undoNs[1] / 1e6));
                    int x0 = PERF_CX << 4, z0 = PERF_CZ << 4;
                    h.assertTrue(level.getBlockState(new BlockPos(x0 + 5, top[0], z0 + 5)).isAir(), "taken back");
                    for (long[] c : forced) level.setChunkForced((int) c[0], (int) c[1], false);
                })
                .thenSucceed();
    }

    /**
     * Real seed copies for the perf checks: the overworld's noise generator with {@code seed}, made off the server thread
     * by {@link SeedTerrain}'s own worker. The seed check runs as usual (its cost is in the timing); its verdict is taken
     * as OK (the flat test ground is far under the seed's). #486's preview perf uses it too.
     */
    static SeedTerrain.Source realSource(ServerLevel level, long seed) {
        var ra = level.registryAccess();
        var settings = ra.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        var preset = ra.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
        NoiseBasedChunkGenerator gen = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromPreset(preset), settings);
        RandomState rs = RandomState.create(settings.value(), ra.lookupOrThrow(Registries.NOISE), seed);
        SeedTerrain.Source real = SeedTerrain.of(level, gen, rs, seed);
        return new SeedTerrain.Source() {
            @Override
            public boolean supported() {
                return real.supported();
            }

            @Override
            public SeedTerrain.@Nullable Copy copy(int cx, int cz) {
                return real.copy(cx, cz);
            }

            @Override
            public boolean failed(int cx, int cz) {
                return real.failed(cx, cz);
            }

            @Override
            public LaserRestore.@Nullable Verdict verdict(ServerLevel l, int cx, int cz) {
                LaserRestore.Verdict v = real.verdict(l, cx, cz); // its cost is in the timing
                return v == null ? null : LaserRestore.Verdict.OK;
            }
        };
    }

    /** The time of the ticks that were not waiting for seed copies. */
    private static long workNs(long[] times, int ticks, boolean[] waiting) {
        long t = 0;
        for (int i = 0; i < ticks; i++) if (!waiting[i]) t += times[i];
        return t;
    }

    /** One more result line for the log and {@code da-perf.txt} (as the perf GameTests write). */
    static void note(String text) {
        DraconicAscension.LOG.info("\n{}", text);
        try {
            Files.writeString(Path.of("da-perf.txt"), text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            DraconicAscension.LOG.warn("could not write da-perf.txt: {}", e.toString());
        }
    }
}

package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.laserdrill.LaserFilter;
import dev.restjack.draconicascension.laserdrill.LaserRestore;
import dev.restjack.draconicascension.ui.SideControl;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.boxInF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.countIn;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;
import static dev.restjack.draconicascension.quarry.QuarryModuleGameTests.put;
import static dev.restjack.draconicascension.quarry.QuarryRestoreGameTests.assertLand;
import static dev.restjack.draconicascension.quarry.QuarryRestoreGameTests.cheap;
import static dev.restjack.draconicascension.quarry.QuarryRestoreGameTests.land;

/**
 * #517: the Restore tab and the storage sides. The settings (material, item switches, source, reserve, timing) and the
 * modes of the storage touching the casings (Output / Input / Both / Off). Each test mines chunk F of land (stone at y 1,
 * dirt 2 to 4, grass at 5: 1,024 dirt and 256 stone to put back) unless it says otherwise. Numbers for a test go on its
 * own block, never in the shared config.
 */
public final class QuarryRestoreTabGameTests {
    private QuarryRestoreTabGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x6x32;
        return List.of(
                new DAGameTests.Test("quarry_restore_mined_only", box, 600, QuarryRestoreTabGameTests::minedOnly),
                new DAGameTests.Test("quarry_restore_storage_only", box, 600, QuarryRestoreTabGameTests::storageOnly),
                new DAGameTests.Test("quarry_restore_reserve", box, 600, QuarryRestoreTabGameTests::reserve),
                new DAGameTests.Test("quarry_restore_switches", box, 600, QuarryRestoreTabGameTests::switches),
                new DAGameTests.Test("quarry_restore_original", DAGameTests.AIR_32x4x32, 300, QuarryRestoreTabGameTests::original),
                new DAGameTests.Test("quarry_restore_estimate", box, 100, QuarryRestoreTabGameTests::estimate),
                new DAGameTests.Test("quarry_sides_defaults", DAGameTests.AIR_32x4x32, 100, QuarryRestoreTabGameTests::defaults),
                new DAGameTests.Test("quarry_sides_on_item", DAGameTests.AIR_32x4x32, 100, QuarryRestoreTabGameTests::onItem),
                new DAGameTests.Test("quarry_sides_reset", DAGameTests.AIR_32x4x32, 100, QuarryRestoreTabGameTests::neighbourResets),
                new DAGameTests.Test("quarry_restore_chunk_each", DAGameTests.AIR_32x4x32, 400, QuarryRestoreTabGameTests::chunkEach),
                new DAGameTests.Test("quarry_restore_buffer", box, 600, QuarryRestoreTabGameTests::bufferKeepsFiller),
                new DAGameTests.Test("quarry_restore_old_save", DAGameTests.AIR_32x4x32, 100, QuarryRestoreTabGameTests::oldSave),
                new DAGameTests.Test("quarry_restore_two_heads", DAGameTests.AIR_32x4x32, 400, QuarryRestoreTabGameTests::twoHeads));
    }

    // ------------------------------------------------------------------ helpers

    /** A formed Wyvern quarry with the Restore module, set to mine F down to y 1, no seed (the plain shape). */
    static QuarryTile ready(GameTestHelper h, Site s) {
        QuarryTile t = build(h, s, QuarryMath.WYVERN, true);
        t.testTuning = cheap(400);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.testSource = QuarryRestore.NO_SEED;
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        laneToF(h, t, s, 1);
        put(h, t, "item_wyvern_laser_restore");
        return t;
    }

    /** Places touching the casing on the side away from F: three chests that never touch each other. */
    static BlockPos spot(Site s, int k) {
        return s.controller().offset(k - 1, 0, k == 1 ? 2 : -2);
    }

    static BlockPos chest(GameTestHelper h, BlockPos at, ItemStack... items) {
        h.setBlock(at, Blocks.CHEST);
        Container c = h.getBlockEntity(at, ChestBlockEntity.class);
        for (int i = 0; i < items.length; i++) c.setItem(i, items[i].copy());
        return at;
    }

    static int key(GameTestHelper h, QuarryTile t, BlockPos rel) {
        BlockPos a = h.absolutePos(rel), c = t.getBlockPos();
        return QuarrySides.key(a.getX() - c.getX(), a.getY() - c.getY(), a.getZ() - c.getZ());
    }

    static SideControl.Mode mode(GameTestHelper h, QuarryTile t, BlockPos rel) {
        return t.sideMode(h.getLevel(), h.absolutePos(rel));
    }

    /** Steps the storage at {@code rel} until it is {@code want}. */
    static void setMode(GameTestHelper h, QuarryTile t, BlockPos rel, SideControl.Mode want) {
        for (int i = 0; i < 4 && mode(h, t, rel) != want; i++) ok(h, t.stepSide(null, key(h, t, rel), 1), "step side");
        h.assertValueEqual(mode(h, t, rel), want, "side mode");
    }

    static void settings(QuarryTile t, QuarryRestoreSettings s) {
        t.setRestore(null, s);
    }

    static ItemStack st(Item i, int n) {
        return new ItemStack(i, n);
    }

    // ------------------------------------------------------------------ source, switches, reserve, Original

    /**
     * Mined only: the pass fills the land from the dirt and stone it dug (kept back in its buffer) and never takes from
     * the Both chest beside it, which holds dirt and stone of its own.
     */
    static void minedOnly(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        QuarryTile t = ready(h, s);
        BlockPos both = chest(h, spot(s, 0), st(Items.DIRT, 64), st(Items.STONE, 64));
        setMode(h, t, both, SideControl.Mode.BOTH);
        settings(t, QuarryRestoreSettings.DEFAULT.withSource(QuarryRestoreSettings.MINED));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    assertLand(h, s, null, (x, z) -> false);
                    h.assertValueEqual(t.restored(), 1_280L, "all back");
                    h.assertValueEqual(t.testFromStorage, 0, "nothing from storage");
                    h.assertValueEqual(t.testFromBuffer, 1_280, "all from the buffer");
                    h.assertValueEqual(countIn(h, both, Items.DIRT), 64, "its dirt kept");
                    h.assertValueEqual(countIn(h, both, Items.STONE), 64, "its stone kept");
                })
                .thenSucceed();
    }

    /**
     * Storage only: nothing is kept back, the drops go to the Output chest and the pass takes everything from the Input
     * chest. The Input chest gets no drops; the Output chest's own stone and the Off chest are never taken from, and the
     * Off chest gets nothing.
     */
    static void storageOnly(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        QuarryTile t = ready(h, s);
        ItemStack[] fill = new ItemStack[20];
        for (int i = 0; i < 16; i++) fill[i] = st(Items.DIRT, 64);
        for (int i = 16; i < 20; i++) fill[i] = st(Items.COBBLESTONE, 64);
        BlockPos in = chest(h, spot(s, 0), fill);
        BlockPos out = chest(h, spot(s, 1), st(Items.STONE, 64));
        BlockPos off = chest(h, spot(s, 2), st(Items.STONE, 64));
        setMode(h, t, in, SideControl.Mode.IN);
        h.assertValueEqual(mode(h, t, out), SideControl.Mode.OUT, "a chest is Output at first");
        setMode(h, t, off, SideControl.Mode.OFF);
        settings(t, QuarryRestoreSettings.DEFAULT.withSource(QuarryRestoreSettings.STORAGE));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenIdle(11)
                .thenExecute(() -> {
                    assertLand(h, s, null, (x, z) -> false);
                    h.assertValueEqual(t.testFromBuffer, 0, "no buffer");
                    h.assertValueEqual(t.testFromStorage, 1_280, "all from storage");
                    h.assertValueEqual(countIn(h, in, Items.DIRT), 0, "the Input chest gave its dirt and got none");
                    h.assertValueEqual(countIn(h, in, Items.COBBLESTONE), 0, "and its cobblestone");
                    h.assertValueEqual(countIn(h, out, Items.DIRT), 1_024, "the drops went to Output");
                    h.assertValueEqual(countIn(h, out, Items.COBBLESTONE), 256, "the cobblestone too");
                    h.assertValueEqual(countIn(h, out, Items.STONE), 64, "Output is never taken from");
                    h.assertValueEqual(countIn(h, off, Items.STONE), 64, "Off is left alone");
                    h.assertValueEqual(countIn(h, off, Items.DIRT), 0, "and gets no drops");
                })
                .thenSucceed();
    }

    /**
     * The reserve: one stack of each item never leaves storage. The cobblestone is voided (Filter), so the stone layer
     * comes from the Input chest's 128 stone: 64 taken, 64 kept, 192 spots left open.
     */
    static void reserve(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        QuarryTile t = ready(h, s);
        put(h, t, "item_drake_laser_filter");
        ok(h, t.useFilter(null, new LaserFilter.Filter(true, LaserFilter.CHEST, List.of(new LaserFilter.Rule(0, "minecraft:cobblestone", "", LaserFilter.VOID)))),
                "filter rules");
        BlockPos in = chest(h, spot(s, 0), st(Items.STONE, 64), st(Items.STONE, 64));
        setMode(h, t, in, SideControl.Mode.IN);
        chest(h, spot(s, 1));
        settings(t, QuarryRestoreSettings.DEFAULT.withReserve(1));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(countIn(h, in, Items.STONE), 64, "a stack kept back");
                    h.assertValueEqual(t.testFromStorage, 64, "64 taken");
                    h.assertValueEqual(t.restoreMissing(), 192, "the rest of the stone layer left open");
                    h.assertValueEqual(t.restored(), 1_024L + 64, "dirt, grass and 64 stone put back");
                })
                .thenSucceed();
    }

    /**
     * The item switches: dirt off. The dirt it digs goes to Output (not kept back), the dirt and grass spots stay open,
     * and the stone layer comes back from the cobblestone (on).
     */
    static void switches(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        QuarryTile t = ready(h, s);
        BlockPos out = chest(h, spot(s, 0));
        settings(t, QuarryRestoreSettings.DEFAULT.withSwitch(QuarryRestoreSettings.DIRT, false));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.restoreMissing(), 1_024, "the dirt and grass spots left open");
                    h.assertValueEqual(t.restored(), 256L, "the stone layer back");
                    h.assertValueEqual(countIn(h, out, Items.DIRT), 1_024, "the dirt went to Output");
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            h.assertBlockPresent(Blocks.STONE, s.inF(x, 1, z));
                            h.assertBlockPresent(Blocks.AIR, s.inF(x, 2, z));
                        }
                })
                .thenSucceed();
    }

    /**
     * Original: four andesite blocks come back as andesite (Dirt and stone would put stone), from the andesite it dug
     * (its switch on), and each costs moduleCost.restoreOriginal percent of what Dirt and stone costs (300% on this
     * block). With Dirt and stone the same land would take stone.
     */
    static void original(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 0), Blocks.ANDESITE);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(400);
        t.testCosts = QuarryModules.Costs.DEFAULT.withRestoreOriginal(300);
        t.testSource = QuarryRestore.NO_SEED;
        chest(h, spot(s, 0));
        laneToF(h, t, s, 1);
        put(h, t, "item_wyvern_laser_restore");
        settings(t, QuarryRestoreSettings.DEFAULT.withMaterial(LaserRestore.ORIGINAL).withSwitch(QuarryRestoreSettings.ANDESITE, true));
        long mine = QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 1), plain = QuarryRestore.blockCost(mine, 10);
        long each = LaserRestore.blockCost(plain, LaserRestore.ORIGINAL, 300);
        h.assertValueEqual(each, 3 * plain, "Original costs 300% here");
        t.energy.modifyEnergyStored(4 * mine + 4 * each + 7 - t.energy.getOPStored());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    for (int i = 0; i < 4; i++) h.assertBlockPresent(Blocks.ANDESITE, s.inF(i, 1, 0));
                    h.assertValueEqual(t.testRestoreOriginal, 4, "four with Original");
                    h.assertValueEqual(t.energy.getOPStored(), 7L, "4 mined and 4 put back at 300%");
                })
                .thenSucceed();
    }

    /**
     * The estimate before a job: F's land needs 1,024 dirt (the grass comes from dirt) and 256 stone. What it has: the
     * Both chest's 100 dirt less the one-stack reserve (36) and its 10 cobblestone; the Output chest's dirt does not count.
     */
    static void estimate(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        QuarryTile t = ready(h, s);
        BlockPos both = chest(h, spot(s, 0), st(Items.DIRT, 64), st(Items.DIRT, 36), st(Items.COBBLESTONE, 10));
        chest(h, spot(s, 1), st(Items.DIRT, 64));
        setMode(h, t, both, SideControl.Mode.BOTH);
        settings(t, QuarryRestoreSettings.DEFAULT.withReserve(1));
        long[] need = t.restoreNeed(h.getLevel()), have = t.restoreHave(h.getLevel());
        h.assertValueEqual(need[QuarryRestoreSettings.NEED_DIRT], 1_024L, "dirt needed");
        h.assertValueEqual(need[QuarryRestoreSettings.NEED_STONE], 256L, "stone needed");
        h.assertValueEqual(need[QuarryRestoreSettings.NEED_SAND], 0L, "no sand");
        h.assertValueEqual(have[QuarryRestoreSettings.NEED_DIRT], 36L, "dirt to hand, less the reserve");
        h.assertValueEqual(have[QuarryRestoreSettings.NEED_STONE], 0L, "10 cobblestone is under the reserve");
        settings(t, QuarryRestoreSettings.DEFAULT);
        have = t.restoreHave(h.getLevel());
        h.assertValueEqual(have[QuarryRestoreSettings.NEED_STONE], 10L, "no reserve: the cobblestone counts");
        settings(t, QuarryRestoreSettings.DEFAULT.withSource(QuarryRestoreSettings.MINED));
        have = t.restoreHave(h.getLevel());
        h.assertValueEqual(have[QuarryRestoreSettings.NEED_DIRT], 0L, "mined only: storage does not count");
        h.succeed();
    }

    // ------------------------------------------------------------------ the storage sides

    /** A Rift Vault is Both at first, a chest Output; a tag on screen lists both. */
    static void defaults(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.WYVERN, true);
        BlockPos chest = chest(h, spot(s, 0));
        BlockPos vault = spot(s, 1);
        h.setBlock(vault, dev.restjack.draconicascension.vault.RiftVaults.BLOCKS.getFirst().get());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(mode(h, t, vault), SideControl.Mode.BOTH, "a Rift Vault is Both");
                    h.assertValueEqual(mode(h, t, chest), SideControl.Mode.OUT, "a chest is Output");
                    h.assertTrue(t.sides().isEmpty(), "defaults are not kept");
                    var n = t.screenTag(h.getLevel()).getList("n").orElseThrow();
                    h.assertTrue(n.size() >= 2, "the screen lists the storage: " + n.size());
                })
                .thenSucceed();
    }

    /** A chest set to Input stays Input when the controller is broken and placed again (the setting is on the item). */
    static void onItem(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        BlockPos chest = chest(h, spot(s, 0));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    setMode(h, t, chest, SideControl.Mode.IN);
                    settings(t, QuarryRestoreSettings.DEFAULT.withReserve(3));
                    var level = h.getLevel();
                    BlockPos abs = h.absolutePos(s.controller());
                    List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(abs), level, abs, level.getBlockEntity(abs));
                    ItemStack drop = drops.getFirst();
                    h.setBlock(s.controller(), Blocks.AIR);
                    h.setBlock(s.controller(), Quarries.CONTROLLERS.get(QuarryMath.DRAKE).get());
                    QuarryTile back = h.getBlockEntity(s.controller(), QuarryTile.class);
                    back.testFeature = true;
                    back.applyComponentsFromItemStack(drop);
                    h.assertValueEqual(back.restoreSettings().reserve(), 3, "the Restore tab is back");
                    h.assertValueEqual(mode(h, back, chest), SideControl.Mode.IN, "the chest is still Input");
                })
                .thenSucceed();
    }

    /** A chest set to Input is replaced by a barrel: the barrel is Output (the default); a new chest there is Output too. */
    static void neighbourResets(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        BlockPos at = chest(h, spot(s, 0));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    setMode(h, t, at, SideControl.Mode.IN);
                    h.setBlock(at, Blocks.BARREL);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(mode(h, t, at), SideControl.Mode.OUT, "a barrel in its place: Output");
                    h.assertTrue(t.sides().isEmpty(), "the old setting is gone");
                    setMode(h, t, at, SideControl.Mode.IN);
                    h.setBlock(at, Blocks.AIR);
                })
                .thenIdle(2)
                .thenExecute(() -> h.setBlock(at, Blocks.CHEST))
                .thenIdle(2)
                .thenExecute(() -> h.assertValueEqual(mode(h, t, at), SideControl.Mode.OUT, "removed and a chest put back: Output"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ timing

    /** Two pieces of a box: three dirt in a column of the controller's own chunk and three in F (y 1 to 3). */
    static void twoPieces(GameTestHelper h, Site s, QuarryTile t) {
        int ox = QuarryOwnModuleGameTests.ownX(s), fx = ox < 0 ? 0 : 15;
        for (int y = 1; y <= 3; y++) {
            h.setBlock(s.inF(ox, y, 0), Blocks.DIRT);
            h.setBlock(s.inF(fx, y, 0), Blocks.DIRT);
        }
        boxInF(h, t, s, Math.min(ox, fx), 1, 0, Math.max(ox, fx), 3, 0);
    }

    static void assertColumns(GameTestHelper h, Site s) {
        int ox = QuarryOwnModuleGameTests.ownX(s), fx = ox < 0 ? 0 : 15;
        for (int y = 1; y <= 3; y++) {
            h.assertBlockPresent(Blocks.DIRT, s.inF(ox, y, 0));
            h.assertBlockPresent(Blocks.DIRT, s.inF(fx, y, 0));
        }
    }

    /**
     * Chunk by chunk (the default): the head fills the first piece back before it moves to the second, so when it starts
     * on the second, three blocks are back and at most one more is mined.
     */
    static void chunkEach(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.WYVERN, true);
        t.testTuning = cheap(20);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.testSource = QuarryRestore.NO_SEED;
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        chest(h, spot(s, 0));
        twoPieces(h, s, t);
        put(h, t, "item_wyvern_laser_restore");
        h.assertValueEqual(t.restoreSettings().timing(), QuarryRestoreSettings.CHUNK, "chunk by chunk at first");
        long[] seen = new long[2];
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertTrue(t.headPieces()[0] >= 1, "on the second piece"))
                .thenExecute(() -> {
                    seen[0] = t.restored();
                    seen[1] = t.mined.get();
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(seen[0], 3L, "the first piece filled before the second");
                    h.assertTrue(seen[1] <= 4, "the second barely started: " + seen[1]);
                    h.assertValueEqual(t.restored(), 6L, "both back");
                    h.assertValueEqual(t.testPiecesRestored[0], 2, "two pieces filled by the head");
                    assertColumns(h, s);
                })
                .thenSucceed();
    }

    /**
     * The buffer keeps the filler; only extras and ores reach Output. Four dirt of the land are iron ore: the ore goes
     * out, and the four dirt it is short of come from the Input chest (it tops up the buffer).
     */
    static void bufferKeepsFiller(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 3, 5), Blocks.IRON_ORE);
        QuarryTile t = ready(h, s);
        BlockPos in = chest(h, spot(s, 0), st(Items.DIRT, 10));
        setMode(h, t, in, SideControl.Mode.IN);
        BlockPos out = chest(h, spot(s, 1));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenIdle(11)
                .thenExecute(() -> {
                    assertLand(h, s, null, (x, z) -> false);
                    h.assertValueEqual(t.restoreMissing(), 0, "none short");
                    h.assertValueEqual(countIn(h, out, Items.RAW_IRON), 4, "the ore went out");
                    h.assertValueEqual(countIn(h, out, Items.DIRT), 0, "no dirt went out");
                    h.assertValueEqual(countIn(h, out, Items.COBBLESTONE), 0, "no cobblestone went out");
                    h.assertValueEqual(countIn(h, in, Items.DIRT), 6, "four dirt from Input");
                    h.assertValueEqual(t.testFromStorage, 4, "four from storage");
                    h.assertValueEqual(t.bufferTotal(), 0L, "the buffer is empty at the end");
                })
                .thenSucceed();
    }

    /** A save from before #517 with Restore fitted loads as After the job, every item on, its storage Both. */
    static void oldSave(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.WYVERN, true);
        put(h, t, "item_wyvern_laser_restore");
        BlockPos chest = chest(h, spot(s, 0));
        CompoundTag old = t.data(false);
        old.remove("rset");
        t.load(old, false);
        h.assertValueEqual(t.restoreSettings().timing(), QuarryRestoreSettings.AFTER, "after the job");
        h.assertValueEqual(t.restoreSettings().switches(), QuarryRestoreSettings.ALL_SWITCHES, "every item");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(mode(h, t, chest), SideControl.Mode.BOTH, "its chest is Both");
                    h.assertTrue(!t.sides().isEmpty(), "kept for good");
                    CompoundTag none = t.data(false);
                    none.remove("rset");
                    none.remove("mods");
                    t.load(none, false);
                    h.assertValueEqual(t.restoreSettings(), QuarryRestoreSettings.DEFAULT, "an old save without Restore: the new defaults");
                })
                .thenSucceed();
    }

    /** Draconic with an Extra Head, chunk by chunk: each head fills back its own piece. */
    static void twoHeads(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRACONIC, true);
        t.testTuning = cheap(20);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.testSource = QuarryRestore.NO_SEED;
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        chest(h, spot(s, 0));
        twoPieces(h, s, t);
        put(h, t, "item_wyvern_laser_restore");
        QuarryOwnModuleGameTests.put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.restored(), 6L, "both back");
                    h.assertValueEqual(t.testPiecesRestored[0], 1, "the built-in head filled one");
                    h.assertValueEqual(t.testPiecesRestored[1], 1, "the Extra Head filled the other");
                    assertColumns(h, s);
                })
                .thenSucceed();
    }
}

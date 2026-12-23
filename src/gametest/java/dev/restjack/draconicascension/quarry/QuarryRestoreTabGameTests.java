package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.laserdrill.LaserFilter;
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
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;
import static dev.restjack.draconicascension.quarry.QuarryModuleGameTests.put;
import static dev.restjack.draconicascension.quarry.QuarryRestoreGameTests.assertLand;
import static dev.restjack.draconicascension.quarry.QuarryRestoreGameTests.cheap;
import static dev.restjack.draconicascension.quarry.QuarryRestoreGameTests.land;

/**
 * #517, #527 redesign: the Restore tab (Put land back Off / As it digs, Fill with) and the storage sides. Off is the
 * default; As it digs fills each chunk before the quarry moves on; the blocks come from the storage in any mode but
 * Off, dirt and stone as fed; both need the Restore module; old saves map to the new settings. Each test mines chunk F
 * of land (stone at y 1, dirt 2 to 4, grass at 5: 1,024 dirt and 256 stone to put back) unless it says otherwise.
 * Numbers for a test go on its own block, never in the shared config.
 */
public final class QuarryRestoreTabGameTests {
    private QuarryRestoreTabGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x6x32;
        return List.of(
                new DAGameTests.Test("quarry_restore_off_default", box, 600, QuarryRestoreTabGameTests::offByDefault),
                new DAGameTests.Test("quarry_restore_needs_module", box, 600, QuarryRestoreTabGameTests::needsModule),
                new DAGameTests.Test("quarry_restore_from_storage", box, 600, QuarryRestoreTabGameTests::fromStorage),
                new DAGameTests.Test("quarry_restore_stone_only", box, 900, QuarryRestoreTabGameTests::stoneOnly),
                new DAGameTests.Test("quarry_restore_estimate", box, 100, QuarryRestoreTabGameTests::estimate),
                new DAGameTests.Test("quarry_sides_defaults", DAGameTests.AIR_32x4x32, 100, QuarryRestoreTabGameTests::defaults),
                new DAGameTests.Test("quarry_sides_on_item", DAGameTests.AIR_32x4x32, 100, QuarryRestoreTabGameTests::onItem),
                new DAGameTests.Test("quarry_sides_reset", DAGameTests.AIR_32x4x32, 100, QuarryRestoreTabGameTests::neighbourResets),
                new DAGameTests.Test("quarry_restore_chunk_each", DAGameTests.AIR_32x4x32, 400, QuarryRestoreTabGameTests::chunkEach),
                new DAGameTests.Test("quarry_restore_old_save", DAGameTests.AIR_32x4x32, 100, QuarryRestoreTabGameTests::oldSave),
                new DAGameTests.Test("quarry_restore_two_heads", DAGameTests.AIR_32x4x32, 400, QuarryRestoreTabGameTests::twoHeads));
    }

    // ------------------------------------------------------------------ helpers

    /** A formed Wyvern quarry with the Restore module, set to mine F down to y 1, no seed (the plain shape), As it digs. */
    static QuarryTile ready(GameTestHelper h, Site s) {
        QuarryTile t = build(h, s, QuarryMath.WYVERN, true);
        t.testTuning = cheap(400);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.testSource = QuarryRestore.NO_SEED;
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        laneToF(h, t, s, 1);
        put(h, t, "item_wyvern_laser_restore");
        asItDigs(t);
        return t;
    }

    /** Put land back: As it digs. */
    static void asItDigs(QuarryTile t) {
        settings(t, QuarryRestoreSettings.DEFAULT.withPutBack(QuarryRestoreSettings.PUT_AS_DIGS));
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

    static void fillChest(GameTestHelper h, BlockPos at, Item item, int n) {
        Container c = h.getBlockEntity(at, ChestBlockEntity.class);
        for (int i = 0; i < c.getContainerSize() && n > 0; i++) {
            if (!c.getItem(i).isEmpty()) continue;
            int k = Math.min(64, n);
            c.setItem(i, st(item, k));
            n -= k;
        }
    }

    // ------------------------------------------------------------------ Put land back, the module, where the blocks come from

    /** Off by default: with the module fitted, a dig leaves its hole and every drop goes to Output. */
    static void offByDefault(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        QuarryTile t = build(h, s, QuarryMath.WYVERN, true);
        t.testTuning = cheap(400);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.testSource = QuarryRestore.NO_SEED;
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        laneToF(h, t, s, 1);
        put(h, t, "item_wyvern_laser_restore");
        BlockPos out = chest(h, spot(s, 0));
        h.assertValueEqual(t.restoreSettings(), QuarryRestoreSettings.DEFAULT, "a new quarry: the defaults");
        h.assertFalse(t.restoreSettings().asItDigs(), "Off");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenIdle(11)
                .thenExecute(() -> {
                    h.assertValueEqual(t.restored(), 0L, "nothing put back");
                    h.assertBlockPresent(Blocks.AIR, s.inF(3, 1, 3));
                    h.assertBlockPresent(Blocks.AIR, s.inF(3, 5, 3));
                    h.assertValueEqual(countIn(h, out, Items.DIRT), 1_024, "the dirt went to Output");
                    h.assertValueEqual(countIn(h, out, Items.COBBLESTONE), 256, "the cobblestone too");
                })
                .thenSucceed();
    }

    /**
     * No Restore module: As it digs does nothing (the hole stays), and the Restore button says it needs the module.
     * With the module switched off on the Modules page it is the same.
     */
    static void needsModule(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        QuarryTile t = build(h, s, QuarryMath.WYVERN, true);
        t.testTuning = cheap(400);
        t.testSource = QuarryRestore.NO_SEED;
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        laneToF(h, t, s, 1);
        chest(h, spot(s, 0));
        asItDigs(t);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.restored(), 0L, "no module: nothing put back");
                    h.assertBlockPresent(Blocks.AIR, s.inF(3, 5, 3));
                    h.assertValueEqual(t.fillArea(null), "restore_only.module", "the Restore button needs the module");
                    put(h, t, "item_wyvern_laser_restore");
                    ok(h, t.switchModule(null, QuarryModules.Kind.RESTORE, false), "Restore switched off");
                    h.assertValueEqual(t.fillArea(null), "restore_only.module", "switched off: the same");
                    h.assertFalse(t.jobOn.get(), "no fill started");
                })
                .thenSucceed();
    }

    /**
     * The blocks come from the storage, in any mode but Off: the drops go to the Output chest and come back from there;
     * the In chest's 64 dirt are not needed and stay (the held items and the chests together keep them); the Off chest is
     * never taken from and gets nothing. Cobblestone goes down as stone.
     */
    static void fromStorage(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        QuarryTile t = ready(h, s);
        BlockPos in = chest(h, spot(s, 0), st(Items.DIRT, 64));
        BlockPos out = chest(h, spot(s, 1));
        BlockPos off = chest(h, spot(s, 2), st(Items.STONE, 64));
        setMode(h, t, in, SideControl.Mode.IN);
        h.assertValueEqual(mode(h, t, out), SideControl.Mode.OUT, "a chest is Output at first");
        setMode(h, t, off, SideControl.Mode.OFF);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenIdle(11)
                .thenExecute(() -> {
                    assertLand(h, s, null, (x, z) -> false);
                    h.assertValueEqual(t.restored(), 1_280L, "all back");
                    h.assertValueEqual(countIn(h, in, Items.DIRT) + countIn(h, out, Items.DIRT), 64, "the dirt it dug went back, 64 left");
                    h.assertValueEqual(countIn(h, in, Items.COBBLESTONE) + countIn(h, out, Items.COBBLESTONE), 0, "the cobblestone went back as stone");
                    h.assertValueEqual(countIn(h, off, Items.STONE), 64, "Off is left alone");
                    h.assertValueEqual(countIn(h, off, Items.DIRT), 0, "and gets no drops");
                })
                .thenSucceed();
    }

    /**
     * Stone only (the Filter voids the dirt): the 256 cobblestone it dug fill the bottom layer, then it waits for blocks
     * ("Waiting for blocks"). With 1,024 cobblestone more in the chest it carries on, and every spot, the top too, is
     * stone: only stone gives only stone.
     */
    static void stoneOnly(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        QuarryTile t = ready(h, s);
        BlockPos out = chest(h, spot(s, 0));
        put(h, t, "item_drake_laser_filter");
        ok(h, t.useFilter(null, new LaserFilter.Filter(true, LaserFilter.CHEST, List.of(new LaserFilter.Rule(0, "minecraft:dirt", "", LaserFilter.VOID)))),
                "filter rules");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_BLOCKS, "waits for blocks"))
                .thenIdle(10)
                .thenExecute(() -> {
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_BLOCKS, "still waiting");
                    h.assertValueEqual(t.restored(), 256L, "the bottom layer from its cobblestone");
                    h.assertTrue(t.jobOn.get(), "the job is kept");
                    for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) h.assertBlockPresent(Blocks.STONE, s.inF(x, 1, z));
                    fillChest(h, out, Items.COBBLESTONE, 1_024);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done once more arrived"))
                .thenExecute(() -> {
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++)
                            for (int y = 1; y <= 5; y++) h.assertBlockPresent(Blocks.STONE, s.inF(x, y, z));
                    h.assertValueEqual(t.restored(), 1_280L, "all back, as stone");
                })
                .thenSucceed();
    }

    /**
     * The needs and has: F's land needs 1,024 dirt (the grass comes from dirt) and 256 stone. What it has: the Both
     * chest's 100 dirt and 10 cobblestone and the Output chest's 64 dirt (any mode but Off); the Off chest's stone does
     * not count.
     */
    static void estimate(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        QuarryTile t = ready(h, s);
        BlockPos both = chest(h, spot(s, 0), st(Items.DIRT, 64), st(Items.DIRT, 36), st(Items.COBBLESTONE, 10));
        chest(h, spot(s, 1), st(Items.DIRT, 64));
        BlockPos off = chest(h, spot(s, 2), st(Items.STONE, 64));
        setMode(h, t, both, SideControl.Mode.BOTH);
        setMode(h, t, off, SideControl.Mode.OFF);
        long[] need = t.screen.restoreNeed(h.getLevel()), have = t.screen.restoreHave(h.getLevel());
        h.assertValueEqual(need[QuarryRestoreSettings.NEED_DIRT], 1_024L, "dirt needed");
        h.assertValueEqual(need[QuarryRestoreSettings.NEED_STONE], 256L, "stone needed");
        h.assertValueEqual(have[QuarryRestoreSettings.NEED_DIRT], 164L, "dirt to hand");
        h.assertValueEqual(have[QuarryRestoreSettings.NEED_STONE], 10L, "the cobblestone counts as stone, the Off chest not");
        h.assertValueEqual(QuarryFill.missing(need, have), 1_280L - 174L, "short in all");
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
                    var n = t.screen.screenTag(h.getLevel()).getList("n").orElseThrow();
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
                    settings(t, QuarryRestoreSettings.DEFAULT.withPutBack(QuarryRestoreSettings.PUT_AS_DIGS));
                    var level = h.getLevel();
                    BlockPos abs = h.absolutePos(s.controller());
                    List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(abs), level, abs, level.getBlockEntity(abs));
                    ItemStack drop = drops.getFirst();
                    h.setBlock(s.controller(), Blocks.AIR);
                    h.setBlock(s.controller(), Quarries.CONTROLLERS.get(QuarryMath.DRAKE).get());
                    QuarryTile back = h.getBlockEntity(s.controller(), QuarryTile.class);
                    back.testFeature = true;
                    back.applyComponentsFromItemStack(drop);
                    h.assertTrue(back.restoreSettings().asItDigs(), "the Restore tab is back");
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

    // ------------------------------------------------------------------ As it digs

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
            QuarryFixGameTests.soil(h, s.inF(ox, y, 0));
            QuarryFixGameTests.soil(h, s.inF(fx, y, 0));
        }
    }

    /**
     * As it digs: the head fills the first piece back before it moves to the second, so when it starts on the second,
     * three blocks are back and at most one more is mined.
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
        h.assertValueEqual(t.restoreSettings().putBack(), QuarryRestoreSettings.PUT_OFF, "Off at first");
        asItDigs(t);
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
     * #527 redesign, the NBT load test: a Restore tab saved before the redesign (Material, Each chunk / After job, Take
     * from, Reserve, item switches, Picked) with the Restore module fitted loads as As it digs and Dirt and stone; the
     * old buffer's items go to the held items (nothing is lost); the Setup page's old Fill switch is dropped. Without the
     * module it loads as Off. A save from before #517 (no tab) with the module: As it digs, its storage Both.
     */
    static void oldSave(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.WYVERN, true);
        put(h, t, "item_wyvern_laser_restore");
        BlockPos chest = chest(h, spot(s, 0));
        CompoundTag old = t.save.data(false);
        CompoundTag rset = new CompoundTag();
        rset.putByte("mat", (byte) 1);
        rset.putInt("sw", 0x7FF);
        rset.putByte("src", (byte) 2);
        rset.putInt("res", 3);
        rset.putByte("time", (byte) 1);
        rset.putByte("fill", (byte) 1);
        old.put("rset", rset);
        CompoundTag buf = new CompoundTag();
        buf.putLong("minecraft:dirt", 100);
        buf.putLong("minecraft:cobblestone", 30);
        old.put("buffer", buf);
        old.putBoolean("restore_only", true);
        long heldBefore = t.held.get();
        t.save.load(old, false);
        h.assertValueEqual(t.restoreSettings(), new QuarryRestoreSettings(QuarryRestoreSettings.PUT_AS_DIGS, QuarryRestoreSettings.FILL_DIRT_STONE),
                "module fitted: As it digs; Picked: Dirt and stone");
        h.assertValueEqual((long) t.held.get(), heldBefore + 130, "the old buffer's 130 items are held for Output");
        CompoundTag saved = t.save.data(false);
        h.assertFalse(saved.contains("buffer"), "no buffer saved");
        h.assertFalse(saved.contains("restore_only"), "the old Fill switch is gone");
        h.assertTrue(saved.getCompound("rset").orElseThrow().contains("put"), "saved in the new form");
        CompoundTag noModule = saved.copy();
        noModule.put("rset", rset.copy());
        noModule.remove("mods");
        t.save.load(noModule, false);
        h.assertValueEqual(t.restoreSettings().putBack(), QuarryRestoreSettings.PUT_OFF, "no module: Off");
        CompoundTag before517 = saved.copy();
        before517.remove("rset");
        t.save.load(before517, false);
        h.assertValueEqual(t.restoreSettings(), new QuarryRestoreSettings(QuarryRestoreSettings.PUT_AS_DIGS, QuarryRestoreSettings.FILL_LIKE_BEFORE),
                "before #517 with the module: As it digs, Like before");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(mode(h, t, chest), SideControl.Mode.BOTH, "its chest is Both");
                    h.assertTrue(!t.sides().isEmpty(), "kept for good");
                    CompoundTag none = t.save.data(false);
                    none.remove("rset");
                    none.remove("mods");
                    t.save.load(none, false);
                    h.assertValueEqual(t.restoreSettings(), QuarryRestoreSettings.DEFAULT, "an old save without Restore: the new defaults");
                })
                .thenSucceed();
    }

    /** Draconic with an Extra Head, As it digs: each piece is filled back once both heads mined it (#520). */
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
        asItDigs(t);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.restored(), 6L, "both back");
                    // #520: the heads mine each piece together; #595: each fills back its own strip, but a piece one
                    // column wide is one strip, the built-in head's, so the Extra Head waits
                    h.assertValueEqual(t.testPiecesRestored[0], 2, "the built-in head filled both");
                    h.assertValueEqual(t.testPiecesRestored[1], 0, "the Extra Head waited");
                    assertColumns(h, s);
                })
                .thenSucceed();
    }
}

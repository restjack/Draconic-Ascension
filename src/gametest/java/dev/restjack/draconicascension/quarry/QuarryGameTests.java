package dev.restjack.draconicascension.quarry;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * #511 part 1: the Crystal Quarry on the server. Forming and unforming (the job kept), the lane's mining order and depth,
 * output into a chest touching a casing, holding items when the chest is full (nothing dropped), the power cost with
 * the distance fee, the chunk cap, chunk loading counts, waiting at a stranger's Ward Crystal and at the world border,
 * what it steps over, the job kept on the dropped controller, and the feature switch off.
 * <p>
 * Every test uses the 32 x 32 box, which always holds one whole chunk (F): the quarry stands in the chunk next to it and
 * mines F, so it never touches blocks outside the box. Numbers for one test go on its own block
 * ({@link QuarryTile#testTuning}, {@link QuarryTile#testFeature}), never in the shared config (#484).
 */
public final class QuarryGameTests {
    private QuarryGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_forms_and_unforms", box, 100, QuarryGameTests::formsAndUnforms),
                new DAGameTests.Test("quarry_lane_order_and_depth", box, 200, QuarryGameTests::orderAndDepth),
                new DAGameTests.Test("quarry_output_to_chest", box, 200, QuarryGameTests::outputToChest),
                new DAGameTests.Test("quarry_full_holds_items", box, 200, QuarryGameTests::fullHolds),
                new DAGameTests.Test("quarry_power_cost", box, 200, QuarryGameTests::powerCost),
                new DAGameTests.Test("quarry_chunk_cap", box, 40, QuarryGameTests::chunkCap),
                new DAGameTests.Test("quarry_chunk_loading", box, 300, QuarryGameTests::chunkLoading),
                new DAGameTests.Test("quarry_waits_at_ward", box, 300, QuarryGameTests::waitsAtWard),
                new DAGameTests.Test("quarry_world_border", box, 20, QuarryGameTests::worldBorder),
                new DAGameTests.Test("quarry_steps_over", box, 200, QuarryGameTests::stepsOver),
                new DAGameTests.Test("quarry_item_keeps_job", box, 100, QuarryGameTests::itemKeepsJob),
                new DAGameTests.Test("quarry_feature_off", box, 60, QuarryGameTests::featureOff));
    }

    // ------------------------------------------------------------------ the site

    /**
     * Where a test builds: F's corner (relative, y 0), the controller (relative, y 1) in the chunk beside F, and the
     * direction from it to F. The side of the box with more room outside F takes the quarry.
     */
    public record Site(BlockPos f, BlockPos controller, int dir) {
        /** A block of F (relative): {@code x}, {@code z} 0 to 15. */
        public BlockPos inF(int x, int y, int z) {
            return f.offset(x, y, z);
        }

        /** The casing west or east of the controller, away from F (where a chest above it is out of the way). */
        public BlockPos backCasing() {
            return controller.offset(dir == QuarryMath.EAST ? -1 : 1, 0, 0);
        }
    }

    public static Site site(GameTestHelper h) {
        BlockPos zero = h.absolutePos(BlockPos.ZERO);
        int fx = (((zero.getX() + 15) >> 4) << 4) - zero.getX(), fz = (((zero.getZ() + 15) >> 4) << 4) - zero.getZ();
        BlockPos f = new BlockPos(fx, 0, fz);
        if (fx >= 4) return new Site(f, new BlockPos(fx - 2, 1, fz + 8), QuarryMath.EAST);
        return new Site(f, new BlockPos(fx + 17, 1, fz + 8), QuarryMath.WEST);
    }

    /** A stone floor under the whole box. */
    static void floor(GameTestHelper h) {
        for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    /** Fills F from y {@code y0} to {@code y1} (relative) with {@code block}. */
    static void fillF(GameTestHelper h, Site s, int y0, int y1, Block block) {
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = y0; y <= y1; y++) h.setBlock(s.inF(x, y, z), block);
    }

    /** The 3x3 multiblock of {@code tier} at the site; {@code crystal}: with the crystal on top. */
    public static QuarryTile build(GameTestHelper h, Site s, int tier, boolean crystal) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (dx != 0 || dz != 0) h.setBlock(s.controller.offset(dx, 0, dz), Quarries.CASING.get());
        h.setBlock(s.controller, Quarries.CONTROLLERS.get(tier).get());
        if (crystal) h.setBlock(s.controller.above(), Quarries.CRYSTAL.get());
        QuarryTile t = h.getBlockEntity(s.controller, QuarryTile.class);
        t.testFeature = true;
        return t;
    }

    /** Fast numbers for a test: lane 1 wide, this speed, no chunk loading unless asked. */
    public static QuarryMath.Tuning fast(double speed) {
        return QuarryMath.Tuning.DEFAULT.withWidth(1).withSpeed(speed).withLoading(false, false);
    }

    /** Lane settings for F: one chunk, down to relative y {@code floorRel}. */
    public static void laneToF(GameTestHelper h, QuarryTile t, Site s, int floorRel) {
        int floorY = h.absolutePos(new BlockPos(0, floorRel, 0)).getY();
        h.assertTrue(t.settings(null, s.dir, 1, false, floorY) == null, "lane settings taken");
    }

    static void ok(GameTestHelper h, String refused, String what) {
        h.assertTrue(refused == null, what + " (refused: " + refused + ")");
    }

    static FakePlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-q-" + id.toString().substring(0, 6)));
    }

    static int countIn(GameTestHelper h, BlockPos chest, net.minecraft.world.item.Item item) {
        Container c = h.getBlockEntity(chest, ChestBlockEntity.class);
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(item)) n += c.getItem(i).getCount();
        return n;
    }

    static List<ItemEntity> itemsOnGround(GameTestHelper h) {
        BlockPos a = h.absolutePos(BlockPos.ZERO), b = h.absolutePos(new BlockPos(31, 3, 31));
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(a.getCenter(), b.getCenter()).inflate(4));
    }

    // ------------------------------------------------------------------ tests

    /**
     * Casings and controller without the crystal: not formed, Start refused. The crystal goes on: formed (block state
     * lit). A job starts; a casing is broken: not formed again, the job kept (still set, still Start-ed); the casing goes
     * back: formed and running.
     */
    static void formsAndUnforms(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        h.setBlock(s.inF(0, 1, 0), Blocks.DIRT); // something to mine, so the job stays set
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, false);
        t.testTuning = fast(0.05);
        laneToF(h, t, s, 1);
        BlockPos corner = s.controller.offset(1, 0, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(!t.isFormed(), "no crystal: not formed");
                    h.assertValueEqual(t.start(null), "not_formed", "Start refused while not formed");
                    h.setBlock(s.controller.above(), Quarries.CRYSTAL.get());
                })
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "the crystal on top forms it"))
                .thenExecute(() -> {
                    h.assertTrue(h.getBlockState(s.controller).getValue(QuarryControllerBlock.FORMED), "the controller's block state is lit");
                    ok(h, t.start(null), "Start");
                    h.setBlock(corner, Blocks.AIR);
                })
                .thenWaitUntil(() -> h.assertTrue(!t.isFormed(), "a casing broken: not formed"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.NOT_FORMED, "state");
                    h.assertTrue(t.jobOn.get() && t.running.get(), "the job is kept");
                    h.setBlock(corner, Quarries.CASING.get());
                })
                .thenWaitUntil(() -> h.assertTrue(t.isFormed() && t.stateNow() != QuarryMath.State.NOT_FORMED, "formed again, carrying on"))
                .thenSucceed();
    }

    /**
     * F filled with cobblestone from y 1 to 3, floor at y 2: it mines y 3 then y 2, each layer whole before the next,
     * x fastest then z; y 1 and the floor under it stay. The job finishes and a chest above a casing holds it all.
     */
    static void orderAndDepth(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 3, Blocks.COBBLESTONE);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(4000);
        t.testLog = new ArrayList<>();
        BlockPos chest = s.backCasing().above();
        h.setBlock(chest, Blocks.CHEST); // 27 stacks: room for the 512 blocks
        laneToF(h, t, s, 2);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "the job finishes"))
                .thenExecute(() -> {
                    List<BlockPos> log = t.testLog;
                    h.assertValueEqual(log.size(), 512, "two layers of a chunk mined");
                    BlockPos fAbs = h.absolutePos(s.inF(0, 0, 0));
                    for (int i = 0; i < log.size(); i++) {
                        BlockPos p = log.get(i);
                        int layer = i / 256, cell = i % 256;
                        BlockPos want = fAbs.offset(cell & 15, 3 - layer, cell >> 4);
                        if (!p.equals(want)) {
                            h.fail("block " + i + " mined at " + p + ", wanted " + want + " (top down, x then z)");
                            return;
                        }
                    }
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            h.assertBlockPresent(Blocks.COBBLESTONE, s.inF(x, 1, z));
                            h.assertBlockPresent(Blocks.STONE, s.inF(x, 0, z));
                        }
                    h.assertValueEqual(countIn(h, chest, Items.COBBLESTONE), 512, "the chest holds what it mined");
                    h.assertValueEqual(t.heldChunks(), 0, "no chunks held");
                })
                .thenSucceed();
    }

    /** A few blocks in F; the drops go into a chest touching the casing next to F (its side, not the top). */
    static void outputToChest(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 6; i++) h.setBlock(s.inF(i, 1, 3), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(200);
        BlockPos chest = s.controller.offset(0, 0, 2); // touches the south (or north) middle casing
        h.setBlock(chest, Blocks.CHEST);
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(countIn(h, chest, Items.DIRT), 6, "six dirt in the chest");
                    h.assertTrue(itemsOnGround(h).isEmpty(), "nothing on the ground");
                })
                .thenSucceed();
    }

    /**
     * The chest is full: it mines one block, holds the drop and waits (Output full), dropping nothing. Room is made: the
     * held item goes in and it carries on to the end.
     */
    static void fullHolds(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(200);
        BlockPos chest = s.backCasing().above();
        h.setBlock(chest, Blocks.CHEST);
        Container c = h.getBlockEntity(chest, ChestBlockEntity.class);
        for (int i = 0; i < c.getContainerSize(); i++) c.setItem(i, new ItemStack(Items.STICK, 64));
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.OUTPUT_FULL, "waits: output full"))
                .thenIdle(20)
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 1L, "one block mined, then it waits");
                    h.assertValueEqual(t.held.get(), 1, "the dirt is held");
                    h.assertTrue(itemsOnGround(h).isEmpty(), "nothing dropped");
                    c.setItem(0, ItemStack.EMPTY);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "room made: it carries on to the end"))
                .thenExecute(() -> {
                    h.assertValueEqual(countIn(h, chest, Items.DIRT), 4, "all four in the chest");
                    h.assertValueEqual(t.held.get(), 0, "nothing held");
                    h.assertTrue(itemsOnGround(h).isEmpty(), "nothing dropped");
                })
                .thenSucceed();
    }

    /**
     * Drake, F one chunk away: each block costs 5,000 OP plus 2%: 5,100. With OP for three blocks and 100 over, it mines
     * three, then waits for power with 100 left. More power: it carries on.
     */
    static void powerCost(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 5; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(40);
        long each = QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 1);
        h.assertValueEqual(each, 5_100L, "Drake cost a block one chunk away");
        h.assertValueEqual(QuarryMath.cost(t.testTuning, QuarryMath.CHAOTIC, 10), 2_750L, "Chaotic ten chunks away: +1% a chunk");
        h.assertValueEqual(QuarryMath.cost(t.testTuning, QuarryMath.CREATIVE, 10), 0L, "Creative is free");
        t.energy.modifyEnergyStored(3 * each + 100 - t.energy.getOPStored());
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_POWER, "waits for power"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 3L, "three blocks paid for");
                    h.assertValueEqual(t.energy.getOPStored(), 100L, "100 OP left");
                    h.assertValueEqual(t.costPerBlock(), each, "the screen's cost a block");
                    t.energy.modifyEnergyStored(10 * each);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "power back: it finishes"))
                .thenExecute(() -> h.assertValueEqual(t.mined.get(), 5L, "all five mined"))
                .thenSucceed();
    }

    /**
     * The 144-chunk cap (here 4 on the block): the lane length is kept to 4 (2 with Turn); a lane set under a bigger
     * cap is refused at Start once the cap is smaller; the cap counts the whole width (3 wide: 1 along).
     */
    static void chunkCap(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(1).withCap(4);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    t.settings(null, s.dir, 9, false, QuarryMath.FLOOR_BEDROCK);
                    h.assertValueEqual(t.length.get(), 4, "length kept to the cap");
                    t.settings(null, s.dir, 9, true, QuarryMath.FLOOR_BEDROCK);
                    h.assertValueEqual(t.length.get(), 2, "with Turn: half");
                    t.testTuning = fast(1).withCap(4).withWidth(3);
                    t.settings(null, s.dir, 9, false, QuarryMath.FLOOR_BEDROCK);
                    h.assertValueEqual(t.length.get(), 1, "3 wide: one along");
                    t.testTuning = fast(1).withCap(8);
                    t.settings(null, s.dir, 8, false, QuarryMath.FLOOR_BEDROCK);
                    t.testTuning = fast(1).withCap(4);
                    h.assertValueEqual(t.start(null), "too_big", "a lane over the cap is refused");
                    h.assertTrue(!t.jobOn.get(), "no job");
                    h.assertValueEqual(QuarryMath.Tuning.DEFAULT.maxChunks(), 144, "the default cap");
                })
                .thenSucceed();
    }

    /**
     * Chunk loading on (on the block): no power, its own chunk only (1); power: its own and F (2); the job done: none.
     */
    static void chunkLoading(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 40; i++) h.setBlock(s.inF(i % 16, 1, i / 16), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(40).withLoading(true, false);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        t.energy.modifyEnergyStored(-t.energy.getOPStored());
        laneToF(h, t, s, 1);
        ServerLevel level = h.getLevel();
        long own = net.minecraft.world.level.ChunkPos.pack(h.absolutePos(s.controller));
        long f = net.minecraft.world.level.ChunkPos.pack(h.absolutePos(s.inF(0, 0, 0)));
        BlockPos owner = h.absolutePos(s.controller);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(t.heldChunks(), 0, "idle: no chunks held");
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_POWER, "no power"))
                .thenIdle(1)
                .thenExecute(() -> {
                    h.assertValueEqual(t.heldChunks(), 1, "out of power: its own chunk only");
                    h.assertTrue(QuarryTickets.holds(level, owner, own), "the controller's chunk");
                    t.energy.modifyEnergyStored(t.energy.getMaxOPStored());
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.RUNNING, "power: it runs"))
                .thenIdle(1)
                .thenExecute(() -> {
                    h.assertValueEqual(t.heldChunks(), 2, "running: its own chunk and F");
                    h.assertTrue(QuarryTickets.holds(level, owner, f), "F held");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenIdle(1)
                .thenExecute(() -> h.assertValueEqual(t.heldChunks(), 0, "done: every chunk let go"))
                .thenSucceed();
    }

    /**
     * A stranger's Creative Ward Crystal in F: the quarry waits (Protected) and mines nothing; the ward goes: it mines.
     */
    static void waitsAtWard(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 6), Blocks.DIRT);
        BlockPos ward = s.inF(8, 1, 8);
        h.setBlock(ward, dev.restjack.draconicascension.ward.WardCrystals.CREATIVE.get());
        CompoundTag wt = new CompoundTag();
        wt.putString("wc_owner", UUID.randomUUID().toString());
        h.getBlockEntity(ward, dev.restjack.draconicascension.ward.WardCrystalTile.class).readExtraNBT(wt);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.owner.placed(player(h));
        t.testTuning = fast(200);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.PROTECTED, "a stranger's ward: it waits"))
                .thenIdle(10)
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 0L, "nothing mined under the ward");
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.PROTECTED, "still waiting (not skipped)");
                    h.setBlock(ward, Blocks.AIR);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "the ward gone: it mines"))
                .thenExecute(() -> h.assertValueEqual(t.mined.get(), 4L, "four mined"))
                .thenSucceed();
    }

    /** Outside the world border it waits (the border check itself; the test moves no border). */
    static void worldBorder(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos inside = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos outside = new BlockPos((int) Math.ceil(level.getWorldBorder().getMaxX()) + 16, inside.getY(), inside.getZ());
        h.assertTrue(QuarryWorld.waitAt(level, inside, null, null) == null, "inside the border: no wait");
        h.assertValueEqual(QuarryWorld.waitAt(level, outside, null, null), QuarryMath.State.BORDER, "outside: waits at the border");
        h.assertValueEqual(QuarryMath.loadedChunks(QuarryMath.State.BORDER), 2, "waiting at the border keeps F loaded");
        h.succeed();
    }

    /** Bedrock and a chest with an item in it are stepped over (left in place); the dirt beside them is mined. */
    static void stepsOver(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        h.setBlock(s.inF(0, 1, 0), Blocks.BEDROCK);
        h.setBlock(s.inF(1, 1, 0), Blocks.CHEST);
        ((Container) h.getBlockEntity(s.inF(1, 1, 0), ChestBlockEntity.class)).setItem(0, new ItemStack(Items.DIAMOND));
        h.setBlock(s.inF(3, 1, 0), Blocks.DIRT);
        h.setBlock(s.inF(4, 1, 0), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(200);
        BlockPos out = s.backCasing().above();
        h.setBlock(out, Blocks.CHEST);
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertBlockPresent(Blocks.BEDROCK, s.inF(0, 1, 0));
                    h.assertBlockPresent(Blocks.CHEST, s.inF(1, 1, 0));
                    h.assertBlockNotPresent(Blocks.DIRT, s.inF(3, 1, 0));
                    h.assertValueEqual(t.mined.get(), 2L, "only the dirt mined");
                    h.assertValueEqual(countIn(h, out, Items.DIRT), 2, "the dirt in the output chest");
                })
                .thenSucceed();
    }

    /**
     * A stopped job with items held is broken: the dropped controller carries the job, the held items and the OP; placed
     * again it has them back (stopped, ready to carry on).
     */
    static void itemKeepsJob(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 6; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(20);
        t.energy.modifyEnergyStored(1_000_000L - t.energy.getOPStored());
        laneToF(h, t, s, 1);
        ServerLevel level = h.getLevel();
        BlockPos abs = h.absolutePos(s.controller);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.OUTPUT_FULL, "no output: it mines one and holds it"))
                .thenExecute(() -> {
                    ok(h, t.stop(null), "Stop");
                    long op = t.energy.getOPStored();
                    int held = t.held.get();
                    h.assertTrue(held >= 1, "items held");
                    BlockState st = level.getBlockState(abs);
                    List<ItemStack> drops = Block.getDrops(st, level, abs, level.getBlockEntity(abs));
                    ItemStack drop = drops.stream().filter(d -> d.is(Quarries.CONTROLLER_ITEMS.get(QuarryMath.DRAKE).get())).findFirst().orElse(ItemStack.EMPTY);
                    h.assertTrue(!drop.isEmpty(), "the controller drops");
                    h.assertTrue(drops.size() == 1, "only the controller drops (the held items stay on it)");
                    CompoundTag data = drop.get(Quarries.DATA.get()).copyTag();
                    h.assertTrue(data.getBooleanOr("job", false), "the job on the item");
                    h.assertValueEqual(data.getLongOr("e", 0L), op, "the OP on the item");
                    h.setBlock(s.controller, Blocks.AIR);
                    h.setBlock(s.controller, Quarries.CONTROLLERS.get(QuarryMath.DRAKE).get());
                    QuarryTile back = h.getBlockEntity(s.controller, QuarryTile.class);
                    back.applyComponentsFromItemStack(drop);
                    h.assertTrue(back.jobOn.get() && !back.running.get(), "placed again: the job is back, stopped");
                    h.assertValueEqual(back.held.get(), held, "the held items are back");
                    h.assertValueEqual(back.energy.getOPStored(), op, "the OP is back");
                    h.assertValueEqual(back.mined.get(), t.mined.get(), "blocks mined so far");
                })
                .thenSucceed();
    }

    /** The feature switch off (on this block): placed quarries stay inert, Start is refused, nothing is mined. */
    static void featureOff(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 3; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(200);
        laneToF(h, t, s, 1);
        ok(h, t.start(null), "Start while on");
        t.testFeature = false;
        h.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.FEATURE_OFF, "switched off");
                    h.assertValueEqual(t.mined.get(), 0L, "nothing mined");
                    ok(h, t.stop(null), "Stop");
                    h.assertValueEqual(t.start(null), "feature_off", "Start refused");
                    h.assertValueEqual(t.heldChunks(), 0, "no chunks held");
                })
                .thenSucceed();
    }
}

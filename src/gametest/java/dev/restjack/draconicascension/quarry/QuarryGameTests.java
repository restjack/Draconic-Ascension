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
 * #511 parts 1 and 2: the Crystal Quarry on the server. Forming and unforming (the job kept), the lane's mining order and depth,
 * output into a chest touching a casing, holding items when the chest is full (nothing dropped), the power cost with
 * the distance fee, the chunk cap, chunk loading counts, waiting at a stranger's Ward Crystal and at the world border,
 * what it steps over, the job kept on the dropped controller, and the feature switch off. Part 2: a box's extents and
 * order, the presets, a box above the controller, a tunnel's floor and lights (and without blocks), depth in every mode,
 * the cap per queued job, the queue moving on, the forgotten-owner pause, and marking a box with the Laser Drill.
 * Part 3: the frame animation's synced state (the piece, the fill only every {@link QuarryFrame#SYNC_GAP} ticks) and its
 * events (an ore flash at most every {@link QuarryFrame#ORE_GAP} ticks, none for plain stone, one finish).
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
                new DAGameTests.Test("quarry_ward_after_job", box, 300, QuarryGameTests::wardAfterJob),
                new DAGameTests.Test("quarry_world_border", box, 20, QuarryGameTests::worldBorder),
                new DAGameTests.Test("quarry_steps_over", box, 200, QuarryGameTests::stepsOver),
                new DAGameTests.Test("quarry_item_keeps_job", box, 100, QuarryGameTests::itemKeepsJob),
                new DAGameTests.Test("quarry_feature_off", box, 60, QuarryGameTests::featureOff),
                // part 2
                new DAGameTests.Test("quarry_box_extents_and_order", box, 200, QuarryGameTests::boxExtentsAndOrder),
                new DAGameTests.Test("quarry_box_presets", box, 300, QuarryGameTests::boxPresets),
                new DAGameTests.Test("quarry_box_above_controller", box, 200, QuarryGameTests::boxAboveController),
                new DAGameTests.Test("quarry_tunnel_floor_and_lights", box, 300, QuarryGameTests::tunnelFloorAndLights),
                new DAGameTests.Test("quarry_tunnel_skips_without_blocks", box, 200, QuarryGameTests::tunnelSkips),
                new DAGameTests.Test("quarry_depth_every_mode", box, 40, QuarryGameTests::depthEveryMode),
                new DAGameTests.Test("quarry_queue_cap_per_job", box, 40, QuarryGameTests::queueCapPerJob),
                new DAGameTests.Test("quarry_queue_advances", box, 300, QuarryGameTests::queueAdvances),
                new DAGameTests.Test("quarry_forgotten_owner", box, 300, QuarryGameTests::forgottenOwner),
                new DAGameTests.Test("quarry_corner_marking", box, 60, QuarryGameTests::cornerMarking),
                // part 3
                new DAGameTests.Test("quarry_frame_state", box, 300, QuarryGameTests::frameState),
                new DAGameTests.Test("quarry_fx_events", box, 300, QuarryGameTests::fxEvents));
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
        h.assertTrue(t.settings(null, s.dir, 1, floorY) == null, "lane settings taken");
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
     * The 144-chunk cap (here 4 on the block): the lane length is kept to 4; a lane set under a bigger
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
                    t.settings(null, s.dir, 9, QuarryMath.FLOOR_BEDROCK);
                    h.assertValueEqual(t.length.get(), 4, "length kept to the cap");
                    t.testTuning = fast(1).withCap(4).withWidth(3);
                    t.settings(null, s.dir, 9, QuarryMath.FLOOR_BEDROCK);
                    h.assertValueEqual(t.length.get(), 1, "3 wide: one along");
                    t.testTuning = fast(1).withCap(8);
                    t.settings(null, s.dir, 8, QuarryMath.FLOOR_BEDROCK);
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

    /**
     * The job was set first: a stranger's Creative Ward Crystal put in F afterwards does not stop it (what stood there
     * before the ward keeps working for its owner). It mines all four, and a stop and start keeps the job's time.
     */
    static void wardAfterJob(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 6), Blocks.DIRT);
        BlockPos ward = s.inF(8, 1, 8);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.owner.placed(player(h));
        t.testTuning = fast(200);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.start(null), "Start");
                    ok(h, t.stop(null), "Stop at once (nothing mined yet)");
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    h.setBlock(ward, dev.restjack.draconicascension.ward.WardCrystals.CREATIVE.get());
                    CompoundTag wt = new CompoundTag();
                    wt.putString("wc_owner", UUID.randomUUID().toString());
                    h.getBlockEntity(ward, dev.restjack.draconicascension.ward.WardCrystalTile.class).readExtraNBT(wt);
                })
                .thenWaitUntil(() -> h.assertTrue(h.getBlockEntity(ward, dev.restjack.draconicascension.ward.WardCrystalTile.class).active(), "the ward is on"))
                .thenExecute(() -> ok(h, t.start(null), "Start again (resumed)"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "a ward painted after the job: it mines"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 4L, "four mined");
                    h.setBlock(ward, Blocks.AIR);
                })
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

    /**
     * Bedrock and a chest with an item in it are stepped over (left in place); the dirt beside them is mined. (#535: no
     * pause at the chest; it goes on the Finds list, {@code QuarryInfoGameTests}.)
     */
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
                    QuarryFixGameTests.noSoil(h, s.inF(3, 1, 0));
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

    // ------------------------------------------------------------------ part 2

    /** The controller's absolute Y. */
    static int py(GameTestHelper h, Site s) {
        return h.absolutePos(s.controller).getY();
    }

    /** A box of F (relative F corners, inclusive) as a setup placed by hand. */
    static void boxInF(GameTestHelper h, QuarryTile t, Site s, int x0, int y0, int z0, int x1, int y1, int z1) {
        ok(h, t.markBox(null, h.absolutePos(s.inF(x0, y0, z0)), h.absolutePos(s.inF(x1, y1, z1))), "box set");
    }

    /**
     * A box of F marked from (2, 1, 3) to (9, 3, 7) with F full of cobblestone (y 1 to 3): it mines exactly the box, top
     * layer first, x fastest then z, and nothing round it.
     */
    static void boxExtentsAndOrder(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 3, Blocks.COBBLESTONE);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(4000);
        t.testLog = new ArrayList<>();
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    boxInF(h, t, s, 9, 3, 7, 2, 1, 3);
                    h.assertValueEqual((int) t.mode.get(), QuarryMath.BOX, "box mode");
                    h.assertValueEqual(t.bw.get(), 8, "width");
                    h.assertValueEqual(t.bl.get(), 5, "length");
                    h.assertValueEqual(t.bh.get(), 3, "height");
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    List<BlockPos> log = t.testLog;
                    h.assertValueEqual(log.size(), 8 * 5 * 3, "the box's blocks");
                    BlockPos f = h.absolutePos(s.inF(0, 0, 0));
                    for (int i = 0; i < log.size(); i++) {
                        int layer = i / 40, cell = i % 40;
                        BlockPos want = f.offset(2 + cell % 8, 3 - layer, 3 + cell / 8);
                        if (!log.get(i).equals(want)) {
                            h.fail("block " + i + " mined at " + log.get(i) + ", wanted " + want + " (top down, x then z)");
                            return;
                        }
                    }
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++)
                            for (int y = 1; y <= 3; y++) {
                                boolean in = x >= 2 && x <= 9 && z >= 3 && z <= 7;
                                if (in) h.assertBlockNotPresent(Blocks.COBBLESTONE, s.inF(x, y, z));
                                else h.assertBlockPresent(Blocks.COBBLESTONE, s.inF(x, y, z));
                            }
                })
                .thenSucceed();
    }

    /**
     * Presets on an 8 x 3 x 8 box on F's side with its depth at the controller's level: Flatten (#586: the Flatten shape,
     * level just under that Y) mines from the sky down to that Y on the side (8 x 8 x 3 of dirt, the rest stays); Clear sky is centred on the controller up to the
     * sky; Basement runs down from just under the controller from its corner.
     */
    static void boxPresets(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 3, Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(4000);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        h.setBlock(s.backCasing().above().above(), Blocks.CHEST);
        int py = py(h, s), maxY = h.getLevel().getMaxY();
        QuarryMath.Spec base = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).onSide(s.dir()).resized(8, 3, 8);
        base = base.withBox(base.side(), base.bx(), 0, base.bz(), 8, 3, 8);
        QuarryMath.Spec b0 = base;
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.setup(null, QuarryMath.preset(b0, QuarryMath.CLEAR_SKY, py, maxY)), "Clear sky");
                    int[] sky = t.planOf(t.setup()).bounds();
                    BlockPos c = h.absolutePos(s.controller);
                    h.assertValueEqual(sky[0], c.getX() - 3, "sky: centred (west edge)");
                    h.assertValueEqual(sky[3], c.getX() + 4, "sky: centred (east edge)");
                    h.assertValueEqual(sky[1], py, "sky: from the depth Y");
                    h.assertValueEqual(sky[4], maxY, "sky: to the top of the world");
                    ok(h, t.setup(null, QuarryMath.preset(b0, QuarryMath.BASEMENT, py, maxY)), "Basement");
                    int[] cellar = t.planOf(t.setup()).bounds();
                    h.assertValueEqual(cellar[4], py - 1, "basement: from just under the controller");
                    h.assertValueEqual(cellar[1], py - 3, "basement: its height kept");
                    ok(h, t.setup(null, QuarryMath.preset(b0, QuarryMath.FLATTEN, py, maxY)), "Flatten mountain");
                    h.assertValueEqual(t.setup().mode(), QuarryMath.FLAT, "flatten: the Flatten shape (#586)");
                    h.assertValueEqual(t.planOf(t.setup()).bounds()[4], maxY, "flatten: from the sky");
                    h.assertValueEqual(t.planOf(t.setup()).bounds()[1], py, "flatten: down to the depth Y");
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 8L * 8 * 3, "8 x 8 x 3 flattened");
                    int left = 0;
                    for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 1; y <= 3; y++)
                        if (QuarryFixGameTests.isSoil(h, s.inF(x, y, z))) left++;
                    h.assertValueEqual(left, 16 * 16 * 3 - 8 * 8 * 3, "the rest of F stays");
                    h.assertBlockPresent(Blocks.STONE, s.inF(0, 0, 0));
                })
                .thenSucceed();
    }

    /** A 6 x 2 x 6 box whose bottom is one above the controller (a hillside cut): y 2 and 3 go, y 1 stays. */
    static void boxAboveController(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 3, Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(4000);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        QuarryMath.Spec b = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).onSide(s.dir()).resized(6, 2, 6);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.setup(null, b.withBox(b.side(), b.bx(), 1, b.bz(), 6, 2, 6)), "a box above the controller");
                    h.assertValueEqual(t.by.get(), 1, "its bottom one above");
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 72L, "6 x 6 x 2");
                    int y1 = 0;
                    for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) if (QuarryFixGameTests.isSoil(h, s.inF(x, 1, z))) y1++;
                    h.assertValueEqual(y1, 256, "the controller's level stays");
                })
                .thenSucceed();
    }

    /** Relative position {@code along} blocks out from the controller and {@code across} to the right, at relative y. */
    static BlockPos tunnelAt(Site s, int along, int across, int y) {
        int dx = QuarryMath.dx(s.dir()), dz = QuarryMath.dz(s.dir());
        return new BlockPos(s.controller.getX() + dx * along - dz * across, y, s.controller.getZ() + dz * along + dx * across);
    }

    /**
     * A 3 x 3 tunnel 16 long through F (dirt), its floor at the controller's level, floor and lights on: it mines 3 x 3 x
     * 16, fills the holes in the floor (air and water) from the chest and puts torches on the left wall at 6 and 14
     * blocks out. Nothing is skipped.
     */
    static void tunnelFloorAndLights(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 3, Blocks.DIRT);
        BlockPos hole = tunnelAt(s, 5, 0, 0), wet = tunnelAt(s, 9, 1, 0);
        h.setBlock(hole, Blocks.AIR);
        h.setBlock(wet, Blocks.WATER);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(4000);
        BlockPos chest = s.backCasing().above();
        h.setBlock(chest, Blocks.CHEST);
        Container c = h.getBlockEntity(chest, ChestBlockEntity.class);
        c.setItem(0, new ItemStack(Items.COBBLESTONE, 16));
        c.setItem(1, new ItemStack(Items.TORCH, 8));
        h.setBlock(s.backCasing().above().above(), Blocks.CHEST);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.setup(null, QuarryMath.Spec.DEFAULT.withMode(QuarryMath.TUNNEL).withLane(s.dir(), 4, QuarryMath.FLOOR_BEDROCK)
                            .withTunnel(3, 16, 0, true)), "tunnel setup");
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 3L * 3 * 16, "3 x 3 x 16");
                    for (int a = 2; a < 18; a++)
                        for (int c2 = -1; c2 <= 1; c2++)
                            for (int y = 1; y <= 3; y++) {
                                BlockState b = h.getBlockState(tunnelAt(s, a, c2, y));
                                h.assertTrue(b.isAir() || b.is(Blocks.TORCH), "the tunnel is open at " + a + "," + c2 + "," + y);
                            }
                    h.assertTrue(h.getBlockState(hole).isSolid(), "the hole in the floor is filled");
                    h.assertTrue(h.getBlockState(wet).isSolid(), "the water in the floor is filled");
                    h.assertBlockPresent(Blocks.TORCH, tunnelAt(s, 6, -1, 1));
                    h.assertBlockPresent(Blocks.TORCH, tunnelAt(s, 14, -1, 1));
                    QuarryFixGameTests.soil(h, tunnelAt(s, 6, -2, 1));
                    h.assertTrue(!t.skipped.get(), "nothing skipped");
                })
                .thenSucceed();
    }

    /** The same tunnel through air with an empty chest: the hole stays, no torches, and it says the floor was skipped. */
    static void tunnelSkips(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        BlockPos hole = tunnelAt(s, 5, 0, 0);
        h.setBlock(hole, Blocks.AIR);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(4000);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.setup(null, QuarryMath.Spec.DEFAULT.withMode(QuarryMath.TUNNEL).withLane(s.dir(), 4, QuarryMath.FLOOR_BEDROCK)
                            .withTunnel(3, 16, 0, true)), "tunnel setup");
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertTrue(h.getBlockState(hole).isAir(), "no blocks: the hole stays");
                    h.assertBlockNotPresent(Blocks.TORCH, tunnelAt(s, 6, -1, 1));
                    h.assertTrue(t.skipped.get(), "it says the floor and lights were skipped");
                })
                .thenSucceed();
    }

    /**
     * Depth in every mode: a new Lane goes down to bedrock (the world's lowest Y); a Box's bottom is its depth and never
     * below the world; a Tunnel's floor Y is its depth, kept inside the world.
     */
    static void depthEveryMode(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(1);
        int minY = h.getLevel().getMinY(), maxY = h.getLevel().getMaxY(), py = py(h, s);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(t.floor.get(), QuarryMath.FLOOR_BEDROCK, "a new controller: down to bedrock");
                    h.assertValueEqual(t.planOf(t.setup()).part(0).bottom(), minY, "the lane's bottom: the world's lowest Y");
                    QuarryMath.Spec b = t.setup().withMode(QuarryMath.BOX);
                    ok(h, t.setup(null, b.withBox(b.side(), b.bx(), -5000, b.bz(), b.bw(), 5000, b.bl())), "a box far down");
                    h.assertValueEqual(py + t.by.get(), minY, "the box's bottom kept inside the world");
                    h.assertValueEqual(t.planOf(t.setup()).part(0).bottom(), minY, "the box mines down to its depth");
                    ok(h, t.setup(null, t.setup().withMode(QuarryMath.TUNNEL).withTunnel(5, 10, 1, true)), "a tunnel at Y + 1");
                    h.assertValueEqual(t.planOf(t.setup()).part(0).bottom(), py + 1, "the tunnel's floor is its depth");
                    ok(h, t.setup(null, t.setup().withTunnel(5, 10, 9999, true)), "a tunnel too high");
                    h.assertValueEqual(py + t.ty.get(), maxY - 4, "kept inside the world");
                    // a setup saves and loads whole (the dropped controller, the queue, the screen's packet)
                    QuarryMath.Spec all = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.TUNNEL).withLane(QuarryMath.WEST, 9, 12)
                            .withBox(QuarryMath.SIDE_MARKED, 3, -7, 9, 25, 30, 40).withTunnel(7, 300, -20, false);
                    h.assertValueEqual(QuarrySpecs.load(QuarrySpecs.save(all)), all, "saved and loaded");
                    h.assertValueEqual(QuarrySpecs.load(new CompoundTag()), QuarryMath.Spec.DEFAULT, "nothing saved: the defaults");
                })
                .thenSucceed();
    }

    /**
     * Each queued job has its own cap (here 4 on the block): two lanes of 4 chunks queue (8 in all), a box of 6 chunks is
     * refused; up, down and remove work; the queue holds at most six.
     */
    static void queueCapPerJob(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(1).withCap(4);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.settings(null, QuarryMath.NORTH, 4, QuarryMath.FLOOR_BEDROCK), "lane 4");
                    ok(h, t.queueAdd(null), "the first lane queues");
                    ok(h, t.settings(null, QuarryMath.SOUTH, 4, QuarryMath.FLOOR_BEDROCK), "lane 4 south");
                    ok(h, t.queueAdd(null), "the second queues too: each job has its own cap");
                    QuarryMath.Spec b = t.setup().withMode(QuarryMath.BOX).resized(32, 4, 32);
                    ok(h, t.setup(null, b.withBox(QuarryMath.SIDE_MARKED, 0, 0, 0, 32, 4, 40)), "a 32 x 40 box");
                    h.assertValueEqual(t.queueAdd(null), "too_big", "a box of 6 chunks is refused");
                    h.assertValueEqual(t.queued().size(), 2, "two waiting");
                    ok(h, t.queueMove(null, 1, -1), "move the second up");
                    h.assertValueEqual(t.queued().get(0).dir(), QuarryMath.SOUTH, "south first now");
                    ok(h, t.queueRemove(null, 0), "remove it");
                    h.assertValueEqual(t.queued().size(), 1, "one left");
                    h.assertValueEqual(t.queued().get(0).dir(), QuarryMath.NORTH, "north left");
                    ok(h, t.setup(null, t.setup().withMode(QuarryMath.LANE).withLane(QuarryMath.EAST, 1, QuarryMath.FLOOR_BEDROCK)), "lane 1");
                    for (int i = 1; i < QuarryMath.QUEUE_MAX; i++) ok(h, t.queueAdd(null), "queue " + i);
                    h.assertValueEqual(t.queueAdd(null), "queue_full", "six at most");
                })
                .thenSucceed();
    }

    /** Two boxes of F: the first runs, the queued one starts by itself when it finishes, and both are mined. */
    static void queueAdvances(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 1, Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(400);
        t.testLog = new ArrayList<>();
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    boxInF(h, t, s, 10, 1, 10, 14, 1, 14);
                    ok(h, t.queueAdd(null), "the second box queued");
                    boxInF(h, t, s, 0, 1, 0, 3, 1, 3);
                    ok(h, t.start(null), "the first box starts");
                })
                .thenWaitUntil(() -> {
                    h.assertTrue(t.queued().isEmpty(), "the queued job started");
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "both done");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(t.testLog.size(), 16 + 25, "both boxes mined");
                    QuarryFixGameTests.noSoil(h, s.inF(0, 1, 0));
                    QuarryFixGameTests.noSoil(h, s.inF(14, 1, 14));
                    QuarryFixGameTests.soil(h, s.inF(7, 1, 7));
                    h.assertValueEqual(t.mined.get(), 25L, "the counter is the last job's");
                })
                .thenSucceed();
    }

    /**
     * The owner (offline) last seen 8 days ago with a 7-day limit: the job pauses (Forgotten) and lets every chunk go;
     * seen a day ago, it carries on.
     */
    static void forgottenOwner(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 3, Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.owner.placed(player(h));
        t.testTuning = fast(2).withLoading(true, false).withForgotten(7);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        long day = 86_400_000L;
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.start(null), "Start");
                    t.ownerSeen = System.currentTimeMillis() - 8 * day;
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FORGOTTEN, "forgotten: paused"))
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(t.heldChunks(), 0, "every chunk let go");
                    h.assertTrue(t.running.get() && t.jobOn.get(), "the job is kept");
                    t.ownerSeen = System.currentTimeMillis() - day;
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.RUNNING, "seen a day ago: it carries on"))
                .thenExecute(() -> {
                    ok(h, t.stop(null), "Stop");
                    h.assertValueEqual(QuarryMath.Tuning.DEFAULT.forgottenDays(), 7, "the default: 7 days");
                })
                .thenSucceed();
    }

    /**
     * Marking with the Laser Drill: sneak + use on the controller links, two corners set the box (Box mode, placed by
     * hand) and end the link; a box wider than the tier is refused and keeps the first corner; using the controller
     * again cancels.
     */
    static void cornerMarking(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        FakePlayer p = player(h);
        ItemStack drill = new ItemStack(dev.restjack.draconicascension.laserdrill.LaserDrills.all().get(0));
        BlockPos ctrl = h.absolutePos(s.controller);
        BlockPos a = h.absolutePos(s.inF(1, 1, 2)), b = h.absolutePos(s.inF(10, 3, 6));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(QuarryMarker.link(p, drill, ctrl), QuarryMarker.Mark.LINKED, "linked");
                    h.assertTrue(QuarryMarker.active(drill), "the drill marks now");
                    h.assertValueEqual(QuarryMarker.mark(p, drill, a), QuarryMarker.Mark.FIRST, "first corner");
                    h.assertValueEqual(QuarryMarker.first(drill), a, "kept on the drill");
                    h.assertValueEqual(QuarryMarker.mark(p, drill, a.offset(40, 0, 0)), QuarryMarker.Mark.REFUSED, "40 wide: over Drake's 32");
                    h.assertValueEqual(QuarryMarker.first(drill), a, "the first corner stays");
                    h.assertValueEqual(QuarryMarker.mark(p, drill, b), QuarryMarker.Mark.SET, "second corner");
                    h.assertTrue(!QuarryMarker.active(drill), "the link ends");
                    h.assertValueEqual((int) t.mode.get(), QuarryMath.BOX, "box mode");
                    h.assertValueEqual((int) t.side.get(), QuarryMath.SIDE_MARKED, "placed by hand");
                    int[] bounds = t.planOf(t.setup()).bounds();
                    h.assertValueEqual(bounds[0], a.getX(), "west edge");
                    h.assertValueEqual(bounds[3], b.getX(), "east edge");
                    h.assertValueEqual(bounds[1], a.getY(), "bottom");
                    h.assertValueEqual(bounds[4], b.getY(), "top");
                    h.assertValueEqual(bounds[2], a.getZ(), "north edge");
                    h.assertValueEqual(bounds[5], b.getZ(), "south edge");
                    QuarryMarker.link(p, drill, ctrl);
                    h.assertValueEqual(QuarryMarker.link(p, drill, ctrl), QuarryMarker.Mark.CANCELLED, "the same controller again cancels");
                    h.assertTrue(!QuarryMarker.active(drill), "no link");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ part 3: the frame animation

    /**
     * F's cobblestone y 1 to 3 at 10 blocks a tick (77 ticks): the frame names F's piece while it runs; the fill (and the
     * power flag) change at most once every {@link QuarryFrame#SYNC_GAP} ticks (without the limit the fill would step
     * about 16 times) and never go back; Creative is never low on power. Finished: the piece stays (the client folds it
     * home); cleared: the frame is empty.
     */
    static void frameState(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 3, Blocks.COBBLESTONE);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(200);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        BlockPos f0 = h.absolutePos(s.inF(0, 0, 0));
        int[] last = {-1}, changes = {0}, ticks = {0};
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> {
                    if (t.stateNow() != QuarryMath.State.FINISHED) {
                        ticks[0]++;
                        int[] piece = QuarryTile.framePiece(t.frame.get());
                        h.assertTrue(piece != null, "a running job names its piece");
                        h.assertTrue(piece[0] == f0.getX() && piece[1] == f0.getZ() && piece[2] == f0.getX() + 15 && piece[3] == f0.getZ() + 15,
                                "the piece is F");
                        int fill = t.fill.get();
                        h.assertTrue(fill >= last[0], "the fill never goes back");
                        if (fill != last[0] && last[0] >= 0) changes[0]++;
                        last[0] = fill;
                        h.assertTrue(!t.lowPower.get(), "Creative is never low on power");
                    }
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done");
                })
                .thenExecute(() -> {
                    h.assertTrue(ticks[0] >= 40, "it took a while (" + ticks[0] + " ticks)");
                    int most = ticks[0] / QuarryFrame.SYNC_GAP + 1;
                    h.assertTrue(changes[0] >= 1 && changes[0] <= most, "the fill changed " + changes[0] + " times in " + ticks[0] + " ticks (at most " + most + ")");
                    h.assertTrue(QuarryTile.framePiece(t.frame.get()) != null, "finished: the last piece stays for the fold home");
                    ok(h, t.clear(null), "Clear");
                    h.assertTrue(QuarryTile.framePiece(t.frame.get()) == null, "cleared: no frame");
                })
                .thenSucceed();
    }

    /**
     * Cobblestone at y 2 and 3, iron ore at y 1: no ore flash while it mines the stone; 256 ores give a flash at most
     * every {@link QuarryFrame#ORE_GAP} ticks; the finish sends one event.
     */
    static void fxEvents(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 2, 3, Blocks.COBBLESTONE);
        fillF(h, s, 1, 1, Blocks.IRON_ORE);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(200);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        long[] first = {-1};
        int[] ticks = {0};
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> {
                    if (t.stateNow() != QuarryMath.State.FINISHED) {
                        if (t.testOres == 0) h.assertValueEqual(t.testOreFx, 0, "no flash for stone");
                        else {
                            if (first[0] < 0) first[0] = h.getLevel().getGameTime();
                            ticks[0]++;
                        }
                        h.assertValueEqual(t.testFinishFx, 0, "no finish while it runs");
                    }
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(t.testOres, 256, "every ore mined");
                    int most = ticks[0] / QuarryFrame.ORE_GAP + 1;
                    h.assertTrue(t.testOreFx >= 1 && t.testOreFx <= most,
                            t.testOreFx + " ore flashes in " + ticks[0] + " ticks (at most " + most + ")");
                    h.assertValueEqual(t.testFinishFx, 1, "one finish event");
                })
                .thenSucceed();
    }
}

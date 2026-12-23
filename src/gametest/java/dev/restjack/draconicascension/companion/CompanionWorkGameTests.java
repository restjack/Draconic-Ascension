package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static dev.restjack.draconicascension.companion.CompanionGameTests.companions;
import static dev.restjack.draconicascension.companion.CompanionGameTests.floor;
import static dev.restjack.draconicascension.companion.CompanionGameTests.player;
import static dev.restjack.draconicascension.companion.CompanionLoopGameTests.charger;
import static dev.restjack.draconicascension.companion.CompanionLoopGameTests.drop;
import static dev.restjack.draconicascension.companion.CompanionLoopGameTests.fill;
import static dev.restjack.draconicascension.companion.CompanionLoopGameTests.items;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.order;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.pickUp;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.placeAt;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.placeItem;
import static dev.restjack.draconicascension.companion.CompanionRoleGameTests.reload;

/**
 * #613 part 4: the Farmer and Collector. A hoe or hopper links the nearest chest (refused with none near); a Farmer
 * harvests a ripe wheat into its chest and plants it again, leaves young crops, uses bone meal sparingly, is stopped by
 * a claim (a cancelled break event) and by the farming switch (set on the companion, never the global config); a
 * Collector puts dropped items and XP away, but never an item flagged PreventRemoteMovement or one whose pickup delay
 * runs; the role and the link survive a pick-up, a save, death, the seed and the regrowth; the crop and seed rules.
 */
public final class CompanionWorkGameTests {
    private CompanionWorkGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("companion_work_link", DAGameTests.AIR_9x5x9, 40, CompanionWorkGameTests::link),
                new DAGameTests.Test("companion_farmer_harvests", DAGameTests.AIR_9x5x9, 600, CompanionWorkGameTests::farmerHarvests),
                new DAGameTests.Test("companion_farmer_bonemeal_sparing", DAGameTests.AIR_9x5x9, 400, CompanionWorkGameTests::bonemealSparing),
                new DAGameTests.Test("companion_farmer_protected", DAGameTests.AIR_9x5x9, 400, CompanionWorkGameTests::farmerProtected),
                new DAGameTests.Test("companion_farmer_switch_off", DAGameTests.AIR_9x5x9, 400, CompanionWorkGameTests::farmingOff),
                new DAGameTests.Test("companion_collector_items", DAGameTests.AIR_9x5x9, 600, CompanionWorkGameTests::collectorItems),
                new DAGameTests.Test("companion_collector_pickup_delay", DAGameTests.AIR_9x5x9, 600, CompanionWorkGameTests::collectorPickupDelay),
                new DAGameTests.Test("companion_work_kept", DAGameTests.AIR_9x5x9, 300, CompanionWorkGameTests::workKept),
                new DAGameTests.Test("companion_crop_rules", DAGameTests.AIR_5x4x5, 20, CompanionWorkGameTests::cropRules),
                new DAGameTests.Test("companion_work_cost", DAGameTests.AIR_32x4x32, 500, CompanionWorkGameTests::workCost));
    }

    private static final BlockPos CHEST = new BlockPos(4, 1, 4);
    private static final BlockPos NEAR = new BlockPos(3, 0, 3);

    static Container chest(GameTestHelper h) {
        h.setBlock(CHEST, Blocks.CHEST);
        return (Container) h.getBlockEntity(CHEST, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
    }

    static int count(Container c, Item item) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(item)) n += c.getItem(i).getCount();
        return n;
    }

    /** A crop on farmland: the farmland at {@code at} (floor level 0), the crop on top. */
    static BlockPos crop(GameTestHelper h, BlockPos at, int age) {
        h.setBlock(at, Blocks.FARMLAND);
        BlockPos up = at.above();
        h.setBlock(up, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, age));
        return up;
    }

    /**
     * A Farmer (or Collector, with a hopper) of a new owner, next to the chest, with farming on for it and a work radius
     * of 4, so it never works the tests next to it (they run side by side).
     */
    static CrystalCompanion worker(GameTestHelper h, FakePlayer p, ItemStack tool) {
        CrystalCompanion c = placeAt(h, p, NEAR, 9);
        c.work.testFarming = true;
        c.work.testRadius = 4; // its area stays inside the 9x9 test, off the tests next to it
        order(c, p, tool);
        h.assertTrue(c.chest() != null && c.chest().pos().equals(h.absolutePos(CHEST)), "linked to the chest");
        return c;
    }

    /** A hoe links the nearest chest and makes a Farmer, a hopper a Collector; with no chest near it is refused. */
    static void link(GameTestHelper h) {
        floor(h, 9);
        chest(h);
        FakePlayer p = player(h);
        CrystalCompanion c = placeAt(h, p, NEAR, 9);
        order(c, p, new ItemStack(Items.IRON_HOE));
        h.assertValueEqual(c.role(), CompanionRules.Role.FARMER, "a hoe: Farmer");
        h.assertValueEqual(c.chest(), GlobalPos.of(h.getLevel().dimension(), h.absolutePos(CHEST)), "the nearest chest");
        h.assertTrue(c.hasHome() && c.getHomePosition().equals(h.absolutePos(CHEST)), "its chest is its home");
        order(c, p, new ItemStack(Items.HOPPER));
        h.assertValueEqual(c.role(), CompanionRules.Role.COLLECTOR, "a hopper: Collector");
        h.assertValueEqual(c.chest().pos(), h.absolutePos(CHEST), "the same chest");
        order(c, p, new ItemStack(Items.BONE));
        h.assertValueEqual(c.role(), CompanionRules.Role.FOLLOW, "a bone: Follow again");
        h.assertFalse(c.hasHome(), "no home when following");

        FakePlayer q = player(h);
        CrystalCompanion far = placeAt(h, q, new BlockPos(0, 0, 8), 9); // more than 4 blocks from the chest
        order(far, q, new ItemStack(Items.IRON_HOE));
        h.assertValueEqual(far.role(), CompanionRules.Role.FOLLOW, "no chest near: refused");
        h.assertTrue(far.chest() == null, "nothing linked");
        c.discard();
        far.discard();
        h.succeed();
    }

    /** A ripe wheat goes into the chest and is planted again; a young one next to it is left alone; no farmland trampled. */
    static void farmerHarvests(GameTestHelper h) {
        floor(h, 9);
        Container box = chest(h);
        box.setItem(0, new ItemStack(Items.WHEAT_SEEDS, 5));
        BlockPos ripe = crop(h, new BlockPos(7, 0, 4), 7), young = crop(h, new BlockPos(7, 0, 6), 2);
        FakePlayer p = player(h);
        CrystalCompanion c = worker(h, p, new ItemStack(Items.IRON_HOE));
        h.onEachTick(() -> {
            h.assertBlockPresent(Blocks.FARMLAND, ripe.below());
            h.assertBlockPresent(Blocks.FARMLAND, young.below());
            h.assertBlockPresent(Blocks.WHEAT, young);
        });
        h.succeedWhen(() -> {
            h.assertTrue(count(box, Items.WHEAT) >= 1, "the wheat is in the chest");
            BlockState s = h.getBlockState(ripe);
            h.assertTrue(s.is(Blocks.WHEAT) && s.getValue(CropBlock.AGE) == 0, "planted again: " + s);
            int seeds = count(box, Items.WHEAT_SEEDS);
            h.assertTrue(seeds >= 4 && seeds <= 7, "one seed from the chest, the harvest's seeds in: " + seeds);
            h.assertTrue(h.getBlockState(young).getValue(CropBlock.AGE) >= 2, "the young crop is left alone");
            h.assertValueEqual(c.work.status(h.getLevel()), CompanionRules.WorkStatus.WORKING, "working");
            c.discard();
        });
    }

    /** Bone meal from the chest goes on young crops, but no more than one every few seconds. */
    static void bonemealSparing(GameTestHelper h) {
        floor(h, 9);
        Container box = chest(h);
        box.setItem(0, new ItemStack(Items.BONE_MEAL, 64));
        box.setItem(1, new ItemStack(Items.WHEAT_SEEDS, 64));
        for (int z = 2; z <= 6; z += 2) crop(h, new BlockPos(7, 0, z), 0);
        FakePlayer p = player(h);
        CrystalCompanion c = worker(h, p, new ItemStack(Items.IRON_HOE));
        int ticks = 300;
        h.runAfterDelay(ticks, () -> {
            int used = 64 - count(box, Items.BONE_MEAL);
            h.assertTrue(used >= 1, "it used bone meal");
            h.assertTrue(used <= ticks / CompanionRules.BONEMEAL_EVERY + 1, "sparingly: " + used + " in " + ticks + " ticks");
            c.discard();
            h.succeed();
        });
    }

    private static final Set<UUID> CLAIMED = ConcurrentHashMap.newKeySet();
    private static boolean listening;

    /** A stand-in claim: every break event of a player in {@link #CLAIMED} is cancelled. */
    static synchronized void listenForClaims() {
        if (listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener((BreakBlockEvent e) -> {
            if (e.getPlayer() != null && CLAIMED.contains(e.getPlayer().getUUID())) e.setCanceled(true);
        });
    }

    /** A claim (a cancelled break event, sent as the owner) stops the harvest: the crop stays ripe, the chest empty. */
    static void farmerProtected(GameTestHelper h) {
        listenForClaims();
        floor(h, 9);
        Container box = chest(h);
        BlockPos ripe = crop(h, new BlockPos(7, 0, 4), 7);
        FakePlayer p = player(h);
        CLAIMED.add(p.getUUID());
        CrystalCompanion c = worker(h, p, new ItemStack(Items.IRON_HOE));
        h.runAfterDelay(300, () -> {
            try {
                BlockState s = h.getBlockState(ripe);
                h.assertTrue(s.is(Blocks.WHEAT) && s.getValue(CropBlock.AGE) == 7, "the crop is still there, ripe");
                h.assertValueEqual(count(box, Items.WHEAT), 0, "nothing in the chest");
                h.assertValueEqual(c.work.status(h.getLevel()), CompanionRules.WorkStatus.PROTECTED, "it says why");
            } finally {
                CLAIMED.remove(p.getUUID());
                c.discard();
            }
            h.succeed();
        });
    }

    /** The farming switch off (for this companion, so the server config is left alone): no harvest, it says why. */
    static void farmingOff(GameTestHelper h) {
        floor(h, 9);
        Container box = chest(h);
        BlockPos ripe = crop(h, new BlockPos(6, 0, 4), 7);
        FakePlayer p = player(h);
        CrystalCompanion c = worker(h, p, new ItemStack(Items.IRON_HOE));
        c.work.testFarming = false;
        h.runAfterDelay(200, () -> {
            h.assertValueEqual(h.getBlockState(ripe).getValue(CropBlock.AGE), 7, "still ripe");
            h.assertValueEqual(count(box, Items.WHEAT), 0, "nothing harvested");
            h.assertValueEqual(c.work.status(h.getLevel()), CompanionRules.WorkStatus.FARMING_OFF, "farming is off");
            h.assertValueEqual(c.work.jobsDone, 0L, "no jobs");
            c.discard();
            h.succeed();
        });
    }

    /** Dropped items go into the chest and XP into the Collector; an item flagged PreventRemoteMovement stays. */
    static void collectorItems(GameTestHelper h) {
        floor(h, 9);
        Container box = chest(h);
        FakePlayer p = player(h);
        CrystalCompanion c = worker(h, p, new ItemStack(Items.HOPPER));
        h.assertValueEqual(c.role(), CompanionRules.Role.COLLECTOR, "a Collector");
        drop(h, new ItemStack(Items.COBBLESTONE, 12), new Vec3(7.5, 1.2, 7.5));
        ItemEntity kept = drop(h, new ItemStack(Items.DIAMOND, 1), new Vec3(1.5, 1.2, 7.5));
        kept.getPersistentData().putBoolean(CompanionRules.PREVENT_REMOTE_MOVEMENT, true);
        ServerLevel level = h.getLevel();
        Vec3 o = h.absoluteVec(new Vec3(6.5, 1.2, 2.5));
        ExperienceOrb orb = new ExperienceOrb(level, o.x, o.y, o.z, 5);
        orb.setDeltaMovement(Vec3.ZERO); // an orb starts with a little random push; keep it on the test floor
        level.addFreshEntity(orb);
        h.onEachTick(() -> h.assertTrue(kept.isAlive() && count(box, Items.DIAMOND) == 0, "the flagged item is never taken"));
        h.succeedWhen(() -> {
            h.assertValueEqual(count(box, Items.COBBLESTONE), 12, "the cobblestone is in the chest (" + c.work.describe() + ", xp " + c.storedXp() + ")");
            h.assertValueEqual(c.storedXp(), 5, "it holds the XP for its owner");
            h.assertValueEqual(items(h, 9, Items.COBBLESTONE).size(), 0, "none left on the ground");
            c.discard();
            kept.discard();
        });
    }

    /** An item whose pickup delay runs is left; once the delay is over it is put away. */
    static void collectorPickupDelay(GameTestHelper h) {
        floor(h, 9);
        Container box = chest(h);
        FakePlayer p = player(h);
        CrystalCompanion c = worker(h, p, new ItemStack(Items.HOPPER));
        ItemEntity e = drop(h, new ItemStack(Items.APPLE, 3), new Vec3(6.5, 1.2, 6.5));
        e.setPickUpDelay(160);
        h.startSequence()
                .thenIdle(140)
                .thenExecute(() -> {
                    h.assertTrue(e.isAlive(), "still on the ground while its delay runs");
                    h.assertValueEqual(count(box, Items.APPLE), 0, "not in the chest yet");
                })
                .thenWaitUntil(() -> h.assertValueEqual(count(box, Items.APPLE), 3, "put away after the delay"))
                .thenExecute(c::discard)
                .thenSucceed();
    }

    /**
     * The role and the linked chest go onto the item and come back when placed, survive a save, go into the core when
     * it dies, and come back from the seed's regrowth.
     */
    static void workKept(GameTestHelper h) {
        floor(h, 9);
        chest(h);
        FakePlayer p = player(h);
        CrystalCompanion c = worker(h, p, new ItemStack(Items.IRON_HOE));
        GlobalPos linked = c.chest();
        ItemStack item = pickUp(h, c, p);
        CompanionData d = item.get(Companions.DATA.get());
        h.assertValueEqual(d.role(), CompanionRules.Role.FARMER, "the item keeps Farmer");
        h.assertValueEqual(d.chest().orElse(null), linked, "the item keeps the chest");
        CrystalCompanion again = placeItem(h, p, item, new BlockPos(6, 0, 6), 9);
        h.assertValueEqual(again.role(), CompanionRules.Role.FARMER, "Farmer after placing");
        h.assertValueEqual(again.chest(), linked, "the same chest after placing");
        h.assertTrue(again.hasHome() && again.getHomePosition().equals(linked.pos()), "back at its chest");
        CrystalCompanion back = reload(h, again);
        h.assertValueEqual(back.chest(), linked, "the chest after a save and a load");
        h.assertValueEqual(back.role(), CompanionRules.Role.FARMER, "Farmer after a load");
        again.kill(h.getLevel());
        BlockPos chargerAt = new BlockPos(1, 1, 7);
        CompanionChargerTile t = charger(h, chargerAt);
        fill(t);
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(items(h, 9, Companions.CORE.get()).size(), 1, "a core"))
                .thenExecute(() -> {
                    ItemEntity core = items(h, 9, Companions.CORE.get()).get(0);
                    CompanionData cd = core.getItem().get(Companions.DATA.get());
                    h.assertValueEqual(cd.chest().orElse(null), linked, "the core keeps the chest");
                    h.assertValueEqual(cd.role(), CompanionRules.Role.FARMER, "and the role");
                    core.discard();
                    ItemStack seed = CompanionLoop.stack(CompanionLoop.SEED, cd); // as the ritual makes it (same data)
                    t.insert(p, seed);
                    t.progressTo(CompanionChargerTile.regrowTicks() - 3);
                })
                .thenWaitUntil(() -> h.assertValueEqual(companions(h, 9).stream().filter(x -> x.isAlive()).count(), 1L, "regrown"))
                .thenExecute(() -> {
                    CrystalCompanion r = companions(h, 9).stream().filter(x -> x.isAlive()).findFirst().orElseThrow();
                    h.assertValueEqual(r.role(), CompanionRules.Role.FARMER, "Farmer after regrowing");
                    h.assertValueEqual(r.chest(), linked, "the same chest after regrowing");
                    r.discard();
                })
                .thenSucceed();
    }

    /** Which blocks are crops, when they are ripe, and the item that plants each. */
    static void cropRules(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Map<Block, Item> seeds = Map.of(Blocks.WHEAT, Items.WHEAT_SEEDS, Blocks.CARROTS, Items.CARROT, Blocks.POTATOES, Items.POTATO,
                Blocks.BEETROOTS, Items.BEETROOT_SEEDS);
        int x = 0;
        for (Map.Entry<Block, Item> e : seeds.entrySet()) {
            BlockPos at = new BlockPos(x++, 1, 1);
            h.setBlock(at.below(), Blocks.FARMLAND);
            CropBlock crop = (CropBlock) e.getKey();
            h.setBlock(at, crop.getStateForAge(crop.getMaxAge()));
            BlockState s = h.getBlockState(at);
            h.assertTrue(CompanionWork.isCrop(s) && CompanionWork.isRipe(s), e.getKey() + " ripe");
            h.assertValueEqual(CompanionWork.seedFor(level, h.absolutePos(at), s), e.getValue(), e.getKey() + " is planted by");
            BlockState young = crop.getStateForAge(0);
            h.assertFalse(CompanionWork.isRipe(young), e.getKey() + " young");
        }
        BlockPos wart = new BlockPos(0, 1, 3);
        h.setBlock(wart.below(), Blocks.SOUL_SAND);
        h.setBlock(wart, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3));
        BlockState w = h.getBlockState(wart);
        h.assertTrue(CompanionWork.isCrop(w) && CompanionWork.isRipe(w), "nether wart ripe");
        h.assertValueEqual(CompanionWork.seedFor(level, h.absolutePos(wart), w), Items.NETHER_WART, "nether wart is planted by");
        h.assertFalse(CompanionWork.isRipe(Blocks.NETHER_WART.defaultBlockState()), "young nether wart");
        h.assertFalse(CompanionWork.isCrop(Blocks.SHORT_GRASS.defaultBlockState()), "grass is no crop");
        h.assertFalse(CompanionWork.isCrop(Blocks.MELON.defaultBlockState()), "a melon is no crop (its stem tells the fruit apart, part 6)");
        h.succeed();
    }

    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    /**
     * The server bench note (docs/BENCH.md, "Crystal Companion work"): a Farmer at a full 17 x 17 field of young wheat
     * (289 known crops, no bone meal) and a Collector next to 40 items it may not take (the filter runs on each every
     * second), both standing still (no AI, so only the work's own scans and job picks run, called here and timed). The
     * scans stay within their budget; the times are logged as "DA-PERF companion_work".
     */
    static void workCost(GameTestHelper h) {
        int size = 32, mid = 16, r = CompanionConfig.workRadius();
        floor(h, size);
        BlockPos chestAt = new BlockPos(mid, 1, mid), chest2 = new BlockPos(mid + 2, 1, mid);
        h.setBlock(chestAt, Blocks.CHEST);
        h.setBlock(chest2, Blocks.CHEST);
        for (int x = mid - r; x <= mid + r; x++)
            for (int z = mid - r; z <= mid + r; z++) {
                if (Math.abs(x - mid) <= 2 && z == mid) continue; // the chests and the companions' spots
                if (x < 0 || z < 0 || x >= size || z >= size) continue;
                crop(h, new BlockPos(x, 0, z), 1);
            }
        FakePlayer p = player(h);
        CrystalCompanion farmer = placeAt(h, p, new BlockPos(mid - 1, 0, mid), size);
        CrystalCompanion collector = placeAt(h, p, new BlockPos(mid + 1, 0, mid), size);
        farmer.work.testFarming = true;
        order(farmer, p, new ItemStack(Items.IRON_HOE));
        order(collector, p, new ItemStack(Items.HOPPER));
        h.assertTrue(farmer.chest() != null && farmer.chest().pos().equals(h.absolutePos(chestAt)), "the Farmer's chest");
        h.assertTrue(collector.chest() != null, "the Collector's chest");
        farmer.setNoAi(true);
        collector.setNoAi(true);
        for (int i = 0; i < 40; i++) {
            ItemEntity e = drop(h, new ItemStack(Items.STICK), new Vec3(mid + 3.5 + (i % 5), 1.6, mid - 4.5 + i / 5));
            e.getPersistentData().putBoolean(CompanionRules.PREVENT_REMOTE_MOVEMENT, true);
        }
        ServerLevel level = h.getLevel();
        long[] total = new long[2], max = new long[2];
        int[] ticks = {0};
        int run = 400;
        h.onEachTick(() -> {
            if (ticks[0] >= run) return;
            ticks[0]++;
            CrystalCompanion[] both = {farmer, collector};
            for (int i = 0; i < 2; i++) {
                long t0 = System.nanoTime();
                both[i].work.tick(level);
                long dt = System.nanoTime() - t0;
                total[i] += dt;
                max[i] = Math.max(max[i], dt);
            }
        });
        h.runAfterDelay(run + 5, () -> {
            long bound = (long) (run / CompanionRules.SCAN_EVERY + 1) * CompanionRules.SCAN_MAX;
            h.assertTrue(farmer.work.scannedBlocks <= bound, "scans within budget: " + farmer.work.scannedBlocks + " > " + bound);
            h.assertTrue(farmer.work.cropsKnown() >= 250, "the field was found: " + farmer.work.cropsKnown());
            // #624: no bone meal in the chest, so no young crop is checked for it; each pick reads at most CROP_READS_MAX crops
            h.assertValueEqual(farmer.work.bonemealChecks, 0L, "no bone-meal checks with none in the chest");
            long reads = (long) (run / CompanionRules.JOB_EVERY + 1) * CompanionRules.CROP_READS_MAX;
            h.assertTrue(farmer.work.cropReads > 0 && farmer.work.cropReads <= reads, "crop reads within budget: " + farmer.work.cropReads + " > " + reads);
            h.assertValueEqual(collector.work.jobsDone, 0L, "no flagged item taken");
            String line = String.format(java.util.Locale.ROOT,
                    "DA-PERF companion_work: farmer %d crops, mean %.4f ms, max %.3f ms a tick; collector 40 items, mean %.4f ms, max %.3f ms a tick; %d blocks scanned in %d ticks",
                    farmer.work.cropsKnown(), total[0] / 1e6 / run, max[0] / 1e6, total[1] / 1e6 / run, max[1] / 1e6, farmer.work.scannedBlocks, run);
            LOG.info(line);
            h.assertTrue(total[0] / run < 1_000_000L && total[1] / run < 1_000_000L, "under 1 ms a tick on average: " + line);
            farmer.discard();
            collector.discard();
            for (ItemEntity e : items(h, size, Items.STICK)) e.discard();
            h.succeed();
        });
    }
}

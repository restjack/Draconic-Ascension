package dev.restjack.draconicascension.chrono;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * #512: the Chrono Crystal in a real world. Each tier makes a furnace exactly its multiplier times as fast and pays
 * exactly base x 1.5 x multiplier a tick for it; random ticks make sugar cane grow faster; no power, no speed-up; crystals
 * do not stack, and only a powered one claims the blocks (#512 follow-up); the blocked tag and list; the server cap; a stranger's ward; the feature switch. Every crystal gets its
 * numbers and switch through its own test fields: no global config is changed.
 */
public final class ChronoGameTests {
    private ChronoGameTests() {}

    /** Ticks a furnace is watched for. */
    static final int WINDOW = 10;
    static final long BASE = 10;

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> list = new ArrayList<>();
        for (int tier = 0; tier < ChronoLogic.TIERS; tier++) {
            int t = tier;
            list.add(new DAGameTests.Test("chrono_speed_" + ChronoLogic.TIER_NAMES[t], DAGameTests.AIR_9x5x9, 200, h -> speedAndPower(h, t)));
        }
        list.add(new DAGameTests.Test("chrono_speed_creative", DAGameTests.AIR_9x5x9, 200, ChronoGameTests::creativeIsFreeAtTheCap));
        list.add(new DAGameTests.Test("chrono_growth", DAGameTests.AIR_9x5x9, 200, ChronoGameTests::growth));
        list.add(new DAGameTests.Test("chrono_no_power", DAGameTests.AIR_9x5x9, 200, ChronoGameTests::noPower));
        list.add(new DAGameTests.Test("chrono_no_stacking", DAGameTests.AIR_9x5x9, 200, ChronoGameTests::noStacking));
        list.add(new DAGameTests.Test("chrono_unpowered_stronger", DAGameTests.AIR_9x5x9, 200, ChronoGameTests::unpoweredStrongerLetsWeakerRun));
        list.add(new DAGameTests.Test("chrono_tie", DAGameTests.AIR_9x5x9, 200, ChronoGameTests::tie));
        list.add(new DAGameTests.Test("chrono_blocked", DAGameTests.AIR_9x5x9, 200, ChronoGameTests::blocked));
        list.add(new DAGameTests.Test("chrono_cap", DAGameTests.AIR_9x5x9, 200, ChronoGameTests::cap));
        list.add(new DAGameTests.Test("chrono_ward", DAGameTests.AIR_32x4x32, 200, ChronoGameTests::ward));
        list.add(new DAGameTests.Test("chrono_ward_later", DAGameTests.AIR_32x4x32, 200, ChronoGameTests::wardLater));
        list.add(new DAGameTests.Test("chrono_feature_off", DAGameTests.AIR_9x5x9, 200, ChronoGameTests::featureOff));
        list.addAll(ChronoBurstGameTests.tests()); // #513
        list.addAll(ChronoRowGameTests.tests()); // #559
        list.addAll(ChronoChaosGameTests.tests()); // #566
        list.addAll(ChronoListGameTests.tests()); // #590
        list.addAll(ChronoMeterGameTests.tests()); // #587
        return list;
    }

    // ------------------------------------------------------------------ helpers

    /** A crystal of {@code tier} (4 = Creative) at {@code rel}: feature on for it alone, radius 1, machines only, full of power. */
    static ChronoTile crystal(GameTestHelper h, BlockPos rel, int tier, ChronoLogic.Tuning u) {
        h.setBlock(rel, Chronos.block(tier));
        ChronoTile t = h.getBlockEntity(rel, ChronoTile.class);
        t.testSwitch = true;
        t.testTuning = u;
        t.radius.set((byte) 1);
        t.mode.set((byte) ChronoLogic.MODE_MACHINES);
        t.opStorage.modifyEnergyStored(t.opStorage.getMaxOPStored());
        return t;
    }

    static ChronoLogic.Tuning tuning() {
        return ChronoLogic.Tuning.DEFAULT.withBase(BASE);
    }

    /** A furnace smelting raw iron with coal. */
    static AbstractFurnaceBlockEntity furnace(GameTestHelper h, BlockPos rel) {
        h.setBlock(rel, Blocks.FURNACE);
        AbstractFurnaceBlockEntity f = h.getBlockEntity(rel, AbstractFurnaceBlockEntity.class);
        f.setItem(0, new ItemStack(Items.RAW_IRON, 64));
        f.setItem(1, new ItemStack(Items.COAL, 16));
        return f;
    }

    private static Field cookingTimer, cookingTotalTime;

    /** A furnace's smelting done so far, in ticks: an item's cooking time for each item out, plus the item in progress. */
    static long work(AbstractFurnaceBlockEntity f) {
        try {
            if (cookingTimer == null) {
                cookingTimer = AbstractFurnaceBlockEntity.class.getDeclaredField("cookingTimer");
                cookingTimer.setAccessible(true);
                cookingTotalTime = AbstractFurnaceBlockEntity.class.getDeclaredField("cookingTotalTime");
                cookingTotalTime.setAccessible(true);
            }
            return f.getItem(2).getCount() * (long) cookingTotalTime.getInt(f) + cookingTimer.getInt(f);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Watches furnaces for {@link #WINDOW} ticks after a short settle; {@code check} gets the work each did. */
    static void watch(GameTestHelper h, List<AbstractFurnaceBlockEntity> furnaces, List<ChronoTile> crystals, Check check) {
        long[] w0 = new long[furnaces.size()], e0 = new long[crystals.size()];
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    for (int i = 0; i < w0.length; i++) w0[i] = work(furnaces.get(i));
                    for (int i = 0; i < e0.length; i++) e0[i] = crystals.get(i).opStorage.getOPStored();
                })
                .thenIdle(WINDOW)
                .thenExecute(() -> {
                    long[] dw = new long[w0.length], de = new long[e0.length];
                    for (int i = 0; i < w0.length; i++) dw[i] = work(furnaces.get(i)) - w0[i];
                    for (int i = 0; i < e0.length; i++) de[i] = e0[i] - crystals.get(i).opStorage.getOPStored();
                    check.check(dw, de);
                })
                .thenSucceed();
    }

    interface Check {
        void check(long[] work, long[] paid);
    }

    // ------------------------------------------------------------------ tests

    /** Each tier: the furnace does exactly multiplier x the work, and the crystal pays exactly base x 1.5 x multiplier a tick. */
    static void speedAndPower(GameTestHelper h, int tier) {
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), tier, tuning());
        var f = furnace(h, new BlockPos(5, 1, 4));
        int mult = ChronoLogic.MULTIPLIER[tier];
        watch(h, List.of(f), List.of(c), (work, paid) -> {
            h.assertValueEqual(c.state(), ChronoLogic.RUNNING, "running");
            h.assertValueEqual(c.machinesForTest(), 1, "one machine");
            h.assertValueEqual(work[0], (long) WINDOW * mult, "the furnace runs " + mult + "x");
            h.assertValueEqual(paid[0], WINDOW * BASE * 3 * mult / 2, "pays base x 1.5 x " + mult + " a tick");
        });
    }

    /** Creative: the cap's speed, nothing paid. */
    static void creativeIsFreeAtTheCap(GameTestHelper h) {
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), 4, tuning());
        var f = furnace(h, new BlockPos(5, 1, 4));
        watch(h, List.of(f), List.of(c), (work, paid) -> {
            h.assertValueEqual(work[0], (long) WINDOW * 16, "Creative runs at the cap (16)");
            h.assertValueEqual(paid[0], 0L, "Creative pays nothing");
        });
    }

    /** Sugar cane in range gets multiplier - 1 extra random ticks for every vanilla one; one out of range only the vanilla ones. */
    static void growth(GameTestHelper h) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        BlockPos in = new BlockPos(5, 2, 4), out = new BlockPos(1, 2, 1);
        for (BlockPos p : List.of(in, out)) {
            BlockPos sand = p.below(), water = sand.south();
            h.setBlock(sand, Blocks.SAND);
            for (BlockPos wall : List.of(water.east(), water.west(), water.south())) h.setBlock(wall, Blocks.STONE);
            h.setBlock(water, Blocks.WATER); // a source walled in on the stone floor
            h.setBlock(p, Blocks.SUGAR_CANE);
        }
        ChronoTile c = crystal(h, new BlockPos(4, 2, 4), 1, tuning()); // Wyvern: 4x
        c.mode.set((byte) ChronoLogic.MODE_GROWTH);
        c.testRandomTickSpeed = ChronoLogic.SECTION_BLOCKS; // one vanilla random tick a block a tick, so the extra ones are exact
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    h.assertValueEqual(c.growthForTest(), 1, "the sugar cane in range is the one growing block");
                    h.assertValueEqual(c.state(), ChronoLogic.RUNNING, "running");
                })
                .thenIdle(4)
                .thenExecute(() -> {
                    int age = h.getBlockState(in).getValue(SugarCaneBlock.AGE);
                    int far = h.getBlockState(out).getValue(SugarCaneBlock.AGE);
                    // 3 extra random ticks a tick for at least 4 ticks: 12 or more (it started before the wait), plus the few vanilla ones
                    h.assertTrue(age >= 12 || h.getBlockState(in.above()).is(Blocks.SUGAR_CANE), "the cane in range grew fast (age " + age + ")");
                    h.assertTrue(far <= 2, "the cane out of range grew at the vanilla rate (age " + far + ")");
                })
                .thenSucceed();
    }

    /** No power: no speed-up, and the status says so. */
    static void noPower(GameTestHelper h) {
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), 3, tuning());
        c.opStorage.modifyEnergyStored(-c.opStorage.getOPStored());
        var f = furnace(h, new BlockPos(5, 1, 4));
        watch(h, List.of(f), List.of(c), (work, paid) -> {
            h.assertValueEqual(c.state(), ChronoLogic.NO_POWER, "waits for power");
            h.assertValueEqual(work[0], (long) WINDOW, "the furnace at its own speed");
            h.assertValueEqual(c.costNow.get(), BASE * 3 * 16 / 2, "the status shows what a tick needs");
        });
    }

    /**
     * A Drake and a Chaotic crystal both reach the furnace: the Chaotic one speeds it up (16x, not 18x); the Drake one
     * idles. Then the Chaotic one is switched off: it claims nothing now, and the Drake one takes the furnace (2x).
     */
    static void noStacking(GameTestHelper h) {
        ChronoTile drake = crystal(h, new BlockPos(3, 1, 4), 0, tuning());
        ChronoTile chaotic = crystal(h, new BlockPos(5, 1, 4), 3, tuning());
        var f = furnace(h, new BlockPos(4, 1, 4));
        long[] w0 = new long[1], e0 = new long[2];
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    w0[0] = work(f);
                    e0[0] = drake.opStorage.getOPStored();
                    e0[1] = chaotic.opStorage.getOPStored();
                })
                .thenIdle(WINDOW)
                .thenExecute(() -> {
                    h.assertValueEqual(work(f) - w0[0], (long) WINDOW * 16, "the highest tier wins; no stacking");
                    h.assertValueEqual(drake.machinesForTest(), 0, "the Drake crystal leaves it to the Chaotic one");
                    h.assertValueEqual(drake.state(), ChronoLogic.IDLE, "and idles");
                    h.assertValueEqual(e0[0] - drake.opStorage.getOPStored(), 0L, "the Drake one pays nothing");
                    h.assertValueEqual(e0[1] - chaotic.opStorage.getOPStored(), WINDOW * BASE * 3 * 16 / 2, "the Chaotic one pays for it");
                    chaotic.on.set(false);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    w0[0] = work(f);
                    e0[0] = drake.opStorage.getOPStored();
                })
                .thenIdle(WINDOW)
                .thenExecute(() -> {
                    h.assertFalse(chaotic.claims(), "a switched-off crystal claims nothing");
                    h.assertValueEqual(work(f) - w0[0], (long) WINDOW * 2, "switched off, the Chaotic one leaves the furnace to the Drake one");
                    h.assertValueEqual(drake.state(), ChronoLogic.RUNNING, "the Drake one runs");
                    h.assertValueEqual(e0[0] - drake.opStorage.getOPStored(), WINDOW * BASE * 3 * 2 / 2, "and pays for it");
                })
                .thenSucceed();
    }

    /**
     * #512 follow-up: only a powered crystal claims. An empty Chaotic crystal and a full Drake one reach the furnace: the
     * Drake one speeds it up (2x) and pays; the Chaotic one waits. Once the Chaotic one is filled it takes the furnace
     * back (16x) and the Drake one idles.
     */
    static void unpoweredStrongerLetsWeakerRun(GameTestHelper h) {
        ChronoTile drake = crystal(h, new BlockPos(3, 1, 4), 0, tuning());
        ChronoTile chaotic = crystal(h, new BlockPos(5, 1, 4), 3, tuning());
        chaotic.opStorage.modifyEnergyStored(-chaotic.opStorage.getOPStored());
        var f = furnace(h, new BlockPos(4, 1, 4));
        long[] w0 = new long[1], e0 = new long[2];
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    w0[0] = work(f);
                    e0[0] = drake.opStorage.getOPStored();
                })
                .thenIdle(WINDOW)
                .thenExecute(() -> {
                    h.assertValueEqual(chaotic.state(), ChronoLogic.NO_POWER, "the Chaotic one waits for power");
                    h.assertFalse(chaotic.claims(), "and claims nothing");
                    h.assertValueEqual(drake.machinesForTest(), 1, "the Drake one has the furnace");
                    h.assertValueEqual(work(f) - w0[0], (long) WINDOW * 2, "the weaker powered crystal speeds it up");
                    h.assertValueEqual(e0[0] - drake.opStorage.getOPStored(), WINDOW * BASE * 3 * 2 / 2, "and pays for it");
                    chaotic.opStorage.modifyEnergyStored(chaotic.opStorage.getMaxOPStored());
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    w0[0] = work(f);
                    e0[0] = drake.opStorage.getOPStored();
                    e0[1] = chaotic.opStorage.getOPStored();
                })
                .thenIdle(WINDOW)
                .thenExecute(() -> {
                    h.assertTrue(chaotic.claims(), "filled, the Chaotic one claims again");
                    h.assertValueEqual(work(f) - w0[0], (long) WINDOW * 16, "and speeds the furnace up, alone");
                    h.assertValueEqual(drake.state(), ChronoLogic.IDLE, "the Drake one idles");
                    h.assertValueEqual(e0[0] - drake.opStorage.getOPStored(), 0L, "and pays nothing");
                    h.assertValueEqual(e0[1] - chaotic.opStorage.getOPStored(), WINDOW * BASE * 3 * 16 / 2, "the Chaotic one pays");
                })
                .thenSucceed();
    }

    /** Two Wyvern crystals reach the furnace: one speeds it up (4x), always the same one, and only it pays. */
    static void tie(GameTestHelper h) {
        ChronoTile a = crystal(h, new BlockPos(3, 1, 4), 1, tuning());
        ChronoTile b = crystal(h, new BlockPos(5, 1, 4), 1, tuning());
        var f = furnace(h, new BlockPos(4, 1, 4));
        boolean aWins = ChronoLogic.beats(4, h.absolutePos(new BlockPos(3, 1, 4)).asLong(), 4, h.absolutePos(new BlockPos(5, 1, 4)).asLong());
        watch(h, List.of(f), List.of(a, b), (work, paid) -> {
            h.assertValueEqual(work[0], (long) WINDOW * 4, "a tie: still 4x, not 7x");
            h.assertValueEqual(a.machinesForTest() + b.machinesForTest(), 1, "one of them has it");
            h.assertValueEqual((aWins ? a : b).machinesForTest(), 1, "the one at the lower position");
            h.assertValueEqual(paid[0] + paid[1], WINDOW * BASE * 3 * 4 / 2, "only one pays");
        });
    }

    /** The tag keeps a spawner out; the config list keeps out a furnace by id (a missing tag and mod do nothing); a blast furnace still runs. */
    static void blocked(GameTestHelper h) {
        h.setBlock(new BlockPos(4, 1, 5), Blocks.SPAWNER);
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), 0, tuning().withBlocked(List.of("minecraft:furnace", "#draconicascension:chrono_test_none", "@nosuchmod")));
        var f = furnace(h, new BlockPos(5, 1, 4));
        h.setBlock(new BlockPos(3, 1, 4), Blocks.BLAST_FURNACE);
        var bf = h.getBlockEntity(new BlockPos(3, 1, 4), AbstractFurnaceBlockEntity.class);
        bf.setItem(0, new ItemStack(Items.RAW_IRON, 64));
        bf.setItem(1, new ItemStack(Items.COAL, 16));
        watch(h, List.of(f, bf), List.of(c), (work, paid) -> {
            h.assertTrue(c.blocked(Blocks.SPAWNER.defaultBlockState()), "the spawner is in draconicascension:chrono_blocked");
            h.assertTrue(c.blocked(Blocks.FURNACE.defaultBlockState()), "the furnace is on the list");
            h.assertFalse(c.blocked(Blocks.BLAST_FURNACE.defaultBlockState()), "the blast furnace is not");
            h.assertValueEqual(c.machinesForTest(), 1, "only the blast furnace is sped up");
            h.assertValueEqual(work[0], (long) WINDOW, "the listed furnace runs at its own speed");
            h.assertValueEqual(work[1], (long) WINDOW * 2, "the blast furnace runs 2x");
        });
    }

    /** A cap of 4: a Chaotic crystal runs at 4x and pays for 4x. */
    static void cap(GameTestHelper h) {
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), 3, tuning().withCap(4));
        var f = furnace(h, new BlockPos(5, 1, 4));
        watch(h, List.of(f), List.of(c), (work, paid) -> {
            h.assertValueEqual(work[0], (long) WINDOW * 4, "capped at 4x");
            h.assertValueEqual(paid[0], WINDOW * BASE * 3 * 4 / 2, "pays for 4x");
        });
    }

    /** A stranger's Creative Ward Crystal over the chunk keeps the crystal out; the owner's own ward does not. */
    static void ward(GameTestHelper h) {
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        int fx = ((o.getX() + 15) >> 4 << 4) - o.getX(), fz = ((o.getZ() + 15) >> 4 << 4) - o.getZ();
        UUID me = UUID.randomUUID();
        BlockPos wardAt = new BlockPos(fx + 8, 1, fz + 12);
        h.setBlock(wardAt, dev.restjack.draconicascension.ward.WardCrystals.CREATIVE.get());
        CompoundTag wt = new CompoundTag();
        wt.putString("wc_owner", UUID.randomUUID().toString());
        h.getBlockEntity(wardAt, dev.restjack.draconicascension.ward.WardCrystalTile.class).readExtraNBT(wt);
        ChronoTile c = crystal(h, new BlockPos(fx + 8, 1, fz + 8), 3, tuning());
        c.ownerForTest(me, "da-chrono");
        var f = furnace(h, new BlockPos(fx + 9, 1, fz + 8));
        long[] w = new long[1];
        h.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    c.scanForTest();
                    h.assertValueEqual(c.machinesForTest(), 0, "a stranger's ward keeps it out");
                    h.assertValueEqual(c.state(), ChronoLogic.IDLE, "nothing to speed up");
                    w[0] = work(f);
                })
                .thenIdle(WINDOW)
                .thenExecute(() -> {
                    h.assertValueEqual(work(f) - w[0], (long) WINDOW, "the furnace at its own speed");
                    CompoundTag mine = new CompoundTag();
                    mine.putString("wc_owner", me.toString());
                    h.getBlockEntity(wardAt, dev.restjack.draconicascension.ward.WardCrystalTile.class).readExtraNBT(mine);
                    c.scanForTest();
                    h.assertValueEqual(c.machinesForTest(), 1, "the owner's own ward lets it in");
                })
                .thenSucceed();
    }

    /**
     * A placed crystal that was there first: a stranger's ward painted over its chunk afterwards does not keep it out;
     * the same crystal counted as placed after the ward is kept out.
     */
    static void wardLater(GameTestHelper h) {
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        int fx = ((o.getX() + 15) >> 4 << 4) - o.getX(), fz = ((o.getZ() + 15) >> 4 << 4) - o.getZ();
        BlockPos wardAt = new BlockPos(fx + 8, 1, fz + 12);
        ChronoTile c = crystal(h, new BlockPos(fx + 8, 1, fz + 8), 3, tuning());
        c.ownerForTest(UUID.randomUUID(), "da-chrono");
        furnace(h, new BlockPos(fx + 9, 1, fz + 8));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    c.scanForTest();
                    h.assertValueEqual(c.machinesForTest(), 1, "no ward yet: it speeds up the furnace");
                    c.placedSinceForTest(h.getLevel().getGameTime() - 1); // placed a tick before the ward (a tie goes to the ward)
                    h.setBlock(wardAt, dev.restjack.draconicascension.ward.WardCrystals.CREATIVE.get());
                    CompoundTag wt = new CompoundTag();
                    wt.putString("wc_owner", UUID.randomUUID().toString());
                    h.getBlockEntity(wardAt, dev.restjack.draconicascension.ward.WardCrystalTile.class).readExtraNBT(wt);
                })
                .thenWaitUntil(() -> h.assertTrue(h.getBlockEntity(wardAt, dev.restjack.draconicascension.ward.WardCrystalTile.class).active(), "the ward is on"))
                .thenIdle(3)
                .thenExecute(() -> {
                    c.scanForTest();
                    h.assertValueEqual(c.machinesForTest(), 1, "placed before the ward: a stranger's ward painted later does not keep it out");
                    c.placedSinceForTest(h.getLevel().getGameTime());
                    c.scanForTest();
                    h.assertValueEqual(c.machinesForTest(), 0, "placed after the ward: the ward keeps it out");
                })
                .thenSucceed();
    }

    /** The feature switched off: it stops (Disabled) and the furnace runs at its own speed. */
    static void featureOff(GameTestHelper h) {
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), 3, tuning());
        c.testSwitch = false;
        var f = furnace(h, new BlockPos(5, 1, 4));
        watch(h, List.of(f), List.of(c), (work, paid) -> {
            h.assertValueEqual(c.state(), ChronoLogic.DISABLED, "switched off on this server");
            h.assertValueEqual(work[0], (long) WINDOW, "the furnace at its own speed");
            h.assertValueEqual(paid[0], 0L, "nothing paid");
        });
    }
}

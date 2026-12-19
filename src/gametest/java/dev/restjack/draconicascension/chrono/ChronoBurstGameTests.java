package dev.restjack.draconicascension.chrono;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.shield.ShieldEnergy;
import dev.restjack.draconicascension.shield.ShieldGauntlets;
import dev.restjack.draconicascension.shield.ShieldService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * #513: the Chrono burst of a Shield Gauntlet with the Chrono Burst Module, in a real world. It makes a furnace exactly
 * its multiplier times as fast for its time and pays exactly base x 1.5 x multiplier a tick from the gauntlet; the cap
 * lowers it; the cooldown; the blocked tag and list; a stranger's ward; the feature switch (at the start and in the
 * middle); no stacking with a crystal (a faster one keeps the machine, a slower one leaves it); fitting the module (a
 * Curios slot stands in through {@code ShieldService.State#testCurios}); too little charge. Each fake player gets its
 * own numbers ({@link ChronoBurst#testRules}): no global config is changed.
 */
public final class ChronoBurstGameTests {
    private ChronoBurstGameTests() {}

    static final int WINDOW = ChronoGameTests.WINDOW;
    static final long BASE = ChronoGameTests.BASE;
    static final BlockPos FURNACE = new BlockPos(4, 1, 4);

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> list = new ArrayList<>();
        list.add(new DAGameTests.Test("chrono_burst_speed", DAGameTests.AIR_9x5x9, 200, ChronoBurstGameTests::speedAndCost));
        list.add(new DAGameTests.Test("chrono_burst_cap", DAGameTests.AIR_9x5x9, 200, ChronoBurstGameTests::cap));
        list.add(new DAGameTests.Test("chrono_burst_cooldown", DAGameTests.AIR_9x5x9, 200, ChronoBurstGameTests::cooldown));
        list.add(new DAGameTests.Test("chrono_burst_blocked", DAGameTests.AIR_9x5x9, 100, ChronoBurstGameTests::blocked));
        list.add(new DAGameTests.Test("chrono_burst_ward", DAGameTests.AIR_32x4x32, 100, ChronoBurstGameTests::ward));
        list.add(new DAGameTests.Test("chrono_burst_switch_off", DAGameTests.AIR_9x5x9, 200, ChronoBurstGameTests::switchOff));
        list.add(new DAGameTests.Test("chrono_burst_crystals", DAGameTests.AIR_9x5x9, 200, ChronoBurstGameTests::crystals));
        list.add(new DAGameTests.Test("chrono_burst_fit", DAGameTests.AIR_9x5x9, 200, ChronoBurstGameTests::fit));
        list.add(new DAGameTests.Test("chrono_burst_no_power", DAGameTests.AIR_9x5x9, 100, ChronoBurstGameTests::noPower));
        return list;
    }

    // ------------------------------------------------------------------ helpers

    /** A Wyvern Shield Gauntlet, full, with the module in it. */
    static ItemStack gauntlet() {
        ItemStack s = new ItemStack(ShieldGauntlets.ITEM_LIST.get(dev.restjack.draconicascension.shield.ShieldMath.WYVERN).get());
        s.set(ShieldGauntlets.OP.get(), Long.MAX_VALUE / 4);
        s.set(Chronos.BURST.get(), ChronoBurstData.INSTALLED);
        return s;
    }

    /** A fake player with {@code offhand} in its off hand and its own burst numbers. */
    static FakePlayer wearer(GameTestHelper h, ItemStack offhand, ChronoBurst.Rules rules) {
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-burst-" + id.toString().substring(0, 6)));
        BlockPos abs = h.absolutePos(new BlockPos(4, 1, 2));
        p.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0F, 0F);
        p.setItemInHand(InteractionHand.OFF_HAND, offhand);
        ChronoBurst.testRules(p, rules);
        return p;
    }

    static ChronoBurst.Rules rules(int mult, int ticks, int cooldown) {
        return new ChronoBurst.Rules(ChronoGameTests.tuning(), new ChronoLogic.Burst(mult, ticks, cooldown), true);
    }

    /** A start or fit answer: null (done) or the reason, compared without assertValueEqual's null trap. */
    static void same(GameTestHelper h, String got, String want, String what) {
        h.assertTrue(java.util.Objects.equals(got, want), what + ": got " + got + ", want " + want);
    }

    static long cost(int mult) {
        return BASE * 3 * mult / 2;
    }

    // ------------------------------------------------------------------ tests

    /** 4x for 40 ticks: the furnace does exactly 4x the work and the gauntlet pays exactly base x 1.5 x 4 a tick; after it, 1x. */
    static void speedAndCost(GameTestHelper h) {
        var f = ChronoGameTests.furnace(h, FURNACE);
        ItemStack g = gauntlet();
        FakePlayer p = wearer(h, g, rules(4, 40, 60));
        long[] w0 = new long[1], e0 = new long[1];
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> same(h, ChronoBurst.startAt(p, h.absolutePos(FURNACE)), null, "the burst starts"))
                .thenIdle(3)
                .thenExecute(() -> {
                    w0[0] = ChronoGameTests.work(f);
                    e0[0] = ShieldEnergy.stored(p.getOffhandItem());
                })
                .thenIdle(WINDOW)
                .thenExecute(() -> {
                    h.assertValueEqual(ChronoGameTests.work(f) - w0[0], (long) WINDOW * 4, "the furnace runs 4x");
                    h.assertValueEqual(e0[0] - ShieldEnergy.stored(p.getOffhandItem()), WINDOW * cost(4), "the gauntlet pays base x 1.5 x 4 a tick");
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    h.assertValueEqual(ChronoBurst.running(p), 0, "the burst is over after its 40 ticks");
                    w0[0] = ChronoGameTests.work(f);
                    e0[0] = ShieldEnergy.stored(p.getOffhandItem());
                })
                .thenIdle(WINDOW)
                .thenExecute(() -> {
                    h.assertValueEqual(ChronoGameTests.work(f) - w0[0], (long) WINDOW, "then the furnace runs at its own speed");
                    h.assertValueEqual(e0[0] - ShieldEnergy.stored(p.getOffhandItem()), 0L, "and nothing is paid");
                    ChronoBurst.testRules(p, null);
                })
                .thenSucceed();
    }

    /** A server cap of 2 with a burst of 4: 2x, and it pays for 2x. */
    static void cap(GameTestHelper h) {
        var f = ChronoGameTests.furnace(h, FURNACE);
        FakePlayer p = wearer(h, gauntlet(), new ChronoBurst.Rules(ChronoGameTests.tuning().withCap(2), new ChronoLogic.Burst(4, 100, 0), true));
        long[] w0 = new long[1], e0 = new long[1];
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> same(h, ChronoBurst.startAt(p, h.absolutePos(FURNACE)), null, "the burst starts"))
                .thenIdle(3)
                .thenExecute(() -> {
                    h.assertValueEqual(ChronoBurst.running(p), 2, "capped at 2x");
                    w0[0] = ChronoGameTests.work(f);
                    e0[0] = ShieldEnergy.stored(p.getOffhandItem());
                })
                .thenIdle(WINDOW)
                .thenExecute(() -> {
                    h.assertValueEqual(ChronoGameTests.work(f) - w0[0], (long) WINDOW * 2, "the furnace runs 2x");
                    h.assertValueEqual(e0[0] - ShieldEnergy.stored(p.getOffhandItem()), WINDOW * cost(2), "and the gauntlet pays for 2x");
                    ChronoBurst.stop(p, "left");
                    ChronoBurst.testRules(p, null);
                })
                .thenSucceed();
    }

    /** A burst of 20 ticks and a wait of 40 after it: a second press runs into "running", then "cooldown", then starts. */
    static void cooldown(GameTestHelper h) {
        ChronoGameTests.furnace(h, FURNACE);
        FakePlayer p = wearer(h, gauntlet(), rules(4, 20, 40));
        long[] start = new long[1];
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    start[0] = h.getLevel().getGameTime();
                    same(h, ChronoBurst.startAt(p, h.absolutePos(FURNACE)), null, "the burst starts");
                    ChronoBurstData d = p.getOffhandItem().get(Chronos.BURST.get());
                    h.assertValueEqual(d.end(), start[0] + 20, "it ends after its 20 ticks");
                    h.assertValueEqual(d.ready(), start[0] + 60, "the next one 40 ticks after that");
                    same(h, ChronoBurst.startAt(p, h.absolutePos(FURNACE)), "running", "one burst at a time");
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    h.assertValueEqual(ChronoBurst.running(p), 0, "over");
                    same(h, ChronoBurst.startAt(p, h.absolutePos(FURNACE)), "cooldown", "waits for the cooldown");
                })
                .thenWaitUntil(() -> h.assertTrue(h.getLevel().getGameTime() >= start[0] + 60, "the cooldown is over"))
                .thenExecute(() -> {
                    same(h, ChronoBurst.startAt(p, h.absolutePos(FURNACE)), null, "after the cooldown it starts again");
                    ChronoBurst.stop(p, "left");
                    ChronoBurst.testRules(p, null);
                })
                .thenSucceed();
    }

    /** The tag keeps a spawner out; the list keeps a furnace out; a blast furnace is fine; air is no machine. */
    static void blocked(GameTestHelper h) {
        ChronoGameTests.furnace(h, FURNACE);
        h.setBlock(new BlockPos(3, 1, 4), Blocks.SPAWNER);
        h.setBlock(new BlockPos(5, 1, 4), Blocks.BLAST_FURNACE);
        FakePlayer p = wearer(h, gauntlet(), new ChronoBurst.Rules(ChronoGameTests.tuning().withBlocked(List.of("minecraft:furnace")),
                new ChronoLogic.Burst(4, 100, 0), true));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    same(h, ChronoBurst.startAt(p, h.absolutePos(new BlockPos(3, 1, 4))), "blocked", "the spawner is in the tag");
                    same(h, ChronoBurst.startAt(p, h.absolutePos(FURNACE)), "blocked", "the furnace is on the list");
                    same(h, ChronoBurst.startAt(p, h.absolutePos(new BlockPos(4, 2, 4))), "no_machine", "air ticks nothing");
                    same(h, ChronoBurst.startAt(p, null), "no_target", "nothing aimed at");
                    same(h, ChronoBurst.startAt(p, h.absolutePos(new BlockPos(5, 1, 4))), null, "the blast furnace is fine");
                    ChronoBurst.stop(p, "left");
                    ChronoBurst.testRules(p, null);
                })
                .thenSucceed();
    }

    /** A stranger's Creative Ward Crystal over the chunk keeps the burst out; the wearer's own ward does not. */
    static void ward(GameTestHelper h) {
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        int fx = ((o.getX() + 15) >> 4 << 4) - o.getX(), fz = ((o.getZ() + 15) >> 4 << 4) - o.getZ();
        BlockPos wardAt = new BlockPos(fx + 8, 1, fz + 12), at = new BlockPos(fx + 9, 1, fz + 8);
        h.setBlock(wardAt, dev.restjack.draconicascension.ward.WardCrystals.CREATIVE.get());
        CompoundTag wt = new CompoundTag();
        wt.putString("wc_owner", UUID.randomUUID().toString());
        h.getBlockEntity(wardAt, dev.restjack.draconicascension.ward.WardCrystalTile.class).readExtraNBT(wt);
        ChronoGameTests.furnace(h, at);
        FakePlayer p = wearer(h, gauntlet(), rules(4, 100, 0));
        h.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    same(h, ChronoBurst.startAt(p, h.absolutePos(at)), "guarded", "a stranger's ward keeps it out");
                    CompoundTag mine = new CompoundTag();
                    mine.putString("wc_owner", p.getUUID().toString());
                    h.getBlockEntity(wardAt, dev.restjack.draconicascension.ward.WardCrystalTile.class).readExtraNBT(mine);
                    same(h, ChronoBurst.startAt(p, h.absolutePos(at)), null, "the wearer's own ward lets it in");
                    ChronoBurst.stop(p, "left");
                    ChronoBurst.testRules(p, null);
                })
                .thenSucceed();
    }

    /** The feature off: refused. Switched off during a burst: it stops at once, the furnace is back to 1x and the wait starts. */
    static void switchOff(GameTestHelper h) {
        var f = ChronoGameTests.furnace(h, FURNACE);
        FakePlayer p = wearer(h, gauntlet(), new ChronoBurst.Rules(ChronoGameTests.tuning(), new ChronoLogic.Burst(4, 100, 40), false));
        long[] w0 = new long[1], off = new long[1];
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    same(h, ChronoBurst.startAt(p, h.absolutePos(FURNACE)), "disabled", "the feature is off");
                    ChronoBurst.testRules(p, rules(4, 100, 40));
                    same(h, ChronoBurst.startAt(p, h.absolutePos(FURNACE)), null, "on: it starts");
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    ChronoBurst.testRules(p, new ChronoBurst.Rules(ChronoGameTests.tuning(), new ChronoLogic.Burst(4, 100, 40), false));
                    off[0] = h.getLevel().getGameTime();
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(ChronoBurst.running(p), 0, "switched off, the burst stops");
                    ChronoBurstData d = p.getOffhandItem().get(Chronos.BURST.get());
                    h.assertTrue(d.ready() >= off[0] + 40 && d.ready() <= off[0] + 41, "the wait starts when it stops (ready " + d.ready() + ")");
                    w0[0] = ChronoGameTests.work(f);
                })
                .thenIdle(WINDOW)
                .thenExecute(() -> {
                    h.assertValueEqual(ChronoGameTests.work(f) - w0[0], (long) WINDOW, "the furnace at its own speed");
                    ChronoBurst.testRules(p, null);
                })
                .thenSucceed();
    }

    /**
     * No stacking with crystals. A running Chaotic crystal (16x) on the furnace: the burst (4x) is refused. A running
     * Drake crystal (2x) on another: the burst takes it (4x, not 6x), and the Drake crystal leaves it and pays nothing.
     */
    static void crystals(GameTestHelper h) {
        var f = ChronoGameTests.furnace(h, new BlockPos(2, 1, 4));
        ChronoGameTests.furnace(h, new BlockPos(6, 1, 4));
        ChronoTile chaotic = ChronoGameTests.crystal(h, new BlockPos(7, 1, 4), 3, ChronoGameTests.tuning());
        ChronoTile drake = ChronoGameTests.crystal(h, new BlockPos(1, 1, 4), 0, ChronoGameTests.tuning());
        FakePlayer p = wearer(h, gauntlet(), rules(4, 100, 0));
        long[] w0 = new long[1], e0 = new long[1];
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    h.assertTrue(chaotic.claims() && drake.claims(), "both crystals run");
                    same(h, ChronoBurst.startAt(p, h.absolutePos(new BlockPos(6, 1, 4))), "crystal", "a faster crystal keeps its furnace");
                    same(h, ChronoBurst.startAt(p, h.absolutePos(new BlockPos(2, 1, 4))), null, "a slower one does not");
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    w0[0] = ChronoGameTests.work(f);
                    e0[0] = drake.opStorage.getOPStored();
                })
                .thenIdle(WINDOW)
                .thenExecute(() -> {
                    h.assertValueEqual(ChronoGameTests.work(f) - w0[0], (long) WINDOW * 4, "the burst's 4x, not 6x");
                    h.assertValueEqual(drake.machinesForTest(), 0, "the Drake crystal leaves the furnace to the burst");
                    h.assertValueEqual(e0[0] - drake.opStorage.getOPStored(), 0L, "and pays nothing");
                    ChronoBurst.stop(p, "left");
                    ChronoBurst.testRules(p, null);
                })
                .thenSucceed();
    }

    /**
     * Fitting: no gauntlet worn, refused; a gauntlet in a (test) Curios slot takes the module and uses one up; a second
     * module is refused. Then a burst runs from the Curios slot and pays from that gauntlet.
     */
    static void fit(GameTestHelper h) {
        ChronoGameTests.furnace(h, FURNACE);
        FakePlayer p = wearer(h, ItemStack.EMPTY, rules(4, 100, 0));
        ItemStack modules = new ItemStack(Chronos.MODULE.get(), 2);
        ItemStack g = gauntlet();
        g.remove(Chronos.BURST.get());
        ItemStackHandler curios = new ItemStackHandler(1);
        long[] e0 = new long[1];
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    same(h, ChronoBurst.install(p, modules), "no_gauntlet", "no gauntlet worn");
                    curios.setStackInSlot(0, g);
                    ShieldService.of(p).testCurios = curios;
                    same(h, ChronoBurst.startAt(p, h.absolutePos(FURNACE)), "no_module", "no module yet");
                    same(h, ChronoBurst.install(p, modules), null, "fitted");
                    h.assertValueEqual(modules.getCount(), 1, "one module used");
                    h.assertTrue(curios.getStackInSlot(0).has(Chronos.BURST.get()), "the worn gauntlet has it");
                    same(h, ChronoBurst.install(p, modules), "already", "a second one is refused");
                    h.assertValueEqual(modules.getCount(), 1, "and not used");
                    e0[0] = ShieldEnergy.stored(curios.getStackInSlot(0));
                    same(h, ChronoBurst.startAt(p, h.absolutePos(FURNACE)), null, "a burst from the Curios slot");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    h.assertValueEqual(e0[0] - ShieldEnergy.stored(curios.getStackInSlot(0)), 5 * cost(4), "paid from that gauntlet");
                    ChronoBurst.stop(p, "left");
                    ChronoBurst.testRules(p, null);
                })
                .thenSucceed();
    }

    /** Less charge than a tick's price: refused. Enough for two ticks: it runs two, then stops, out of charge. */
    static void noPower(GameTestHelper h) {
        ChronoGameTests.furnace(h, FURNACE);
        ItemStack g = gauntlet();
        g.set(ShieldGauntlets.OP.get(), cost(4) - 1);
        FakePlayer p = wearer(h, g, rules(4, 100, 0));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    same(h, ChronoBurst.startAt(p, h.absolutePos(FURNACE)), "no_power", "can't pay a tick");
                    p.getOffhandItem().set(ShieldGauntlets.OP.get(), cost(4) * 2);
                    same(h, ChronoBurst.startAt(p, h.absolutePos(FURNACE)), null, "two ticks' worth: it starts");
                })
                .thenIdle(4)
                .thenExecute(() -> {
                    h.assertValueEqual(ChronoBurst.running(p), 0, "out of charge, it stops");
                    h.assertValueEqual(ShieldEnergy.stored(p.getOffhandItem()), 0L, "after two paid ticks, never half");
                    ChronoBurst.testRules(p, null);
                })
                .thenSucceed();
    }
}

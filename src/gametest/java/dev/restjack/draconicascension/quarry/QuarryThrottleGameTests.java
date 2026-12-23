package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.Dismantle;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fillF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #520 option 5, Auto-throttle: on a thin power line (2,000 OP a tick for a Drake quarry that draws 10,200 at full
 * speed) it keeps running, slowed to about 20%, never waiting for power and with no "no power" alert; off, the same
 * quarry stops and starts as before. Option 6, the Power cap: a capped quarry with a full store draws no more than the
 * cap. Both settings are saved with the quarry and kept by the wrench; a new quarry has neither.
 */
public final class QuarryThrottleGameTests {
    private QuarryThrottleGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_throttle_low_input_keeps_running", box, 400, h -> lowInput(h, true)),
                new DAGameTests.Test("quarry_throttle_off_stops_and_starts", box, 400, h -> lowInput(h, false)),
                new DAGameTests.Test("quarry_power_cap_holds_the_draw", box, 400, QuarryThrottleGameTests::capHolds),
                new DAGameTests.Test("quarry_throttle_settings_kept", box, 100, QuarryThrottleGameTests::settingsKept));
    }

    /** OP a tick that comes in on the thin line. */
    static final long IN = 2_000;

    /** Drake, F one chunk away, 40 blocks a second: 5,100 OP a block, 10,200 OP a tick at full speed; F's two layers of dirt. */
    private static QuarryTile drake(GameTestHelper h, Site s) {
        floor(h);
        fillF(h, s, 1, 2, Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(40);
        t.alerts = new QuarryInfo.Tracker(2, 6000);
        t.testAlerts = new java.util.ArrayList<>();
        ok(h, t.setAlerts(null, QuarryInfo.ALERTS_ALL), "Alerts on");
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        return t;
    }

    static void lowInput(GameTestHelper h, boolean auto) {
        Site s = site(h);
        QuarryTile t = drake(h, s);
        h.assertTrue(!t.autoThrottle.get() && t.powerCap.get() == 0, "a new quarry: Auto-throttle off, no cap");
        if (auto) ok(h, t.setAutoThrottle(null, true), "Auto-throttle on");
        t.energy.modifyEnergyStored(-t.energy.getOPStored());
        h.onEachTick(() -> t.energy.modifyEnergyStored(IN)); // the thin line
        long[] at = new long[1];
        boolean[] waited = new boolean[1];
        var seq = h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"));
        if (!auto) {
            seq.thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_POWER, "off: it waits for power (as before)"))
                    .thenExecute(() -> at[0] = t.mined.get())
                    .thenWaitUntil(() -> h.assertTrue(t.mined.get() > at[0], "and starts again once a block is paid for"))
                    .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_POWER, "and stops again"))
                    .thenExecute(() -> h.assertValueEqual(t.slowPct.get() & 0xFF, 100, "off: never slowed"))
                    .thenSucceed();
            return;
        }
        seq.thenIdle(40) // fills its small reserve and settles
                .thenExecute(() -> at[0] = t.mined.get())
                .thenExecuteFor(200, () -> {
                    QuarryMath.State st = t.stateNow();
                    if (st == QuarryMath.State.NO_POWER) waited[0] = true;
                    h.assertTrue(st != QuarryMath.State.NO_POWER, "Auto-throttle: never waiting for power (" + st + ")");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.RUNNING, "running, slowed");
                    long mined = t.mined.get() - at[0];
                    // 2,000 OP a tick buys 0.39 blocks a tick: about 78 blocks in 200 ticks
                    h.assertTrue(mined >= 60 && mined <= 100, "mines at the power coming in: " + mined + " blocks in 200 ticks");
                    int pct = t.slowPct.get() & 0xFF;
                    h.assertTrue(pct >= 12 && pct <= 28, "shown as slowed to about 20%: " + pct);
                    QuarryPower.Status p = t.screen.powerStatus();
                    h.assertTrue(p.slowed() && !p.capped(), "slowed for power, not capped");
                    h.assertTrue(t.energy.getOPStored() > 0, "a little kept in the store: " + t.energy.getOPStored());
                    h.assertValueEqual(QuarryInfoGameTests.count(t, QuarryInfo.Cause.POWER), 0L, "no \"no power\" alert while slowed");
                    h.assertTrue(!waited[0], "never waited");
                })
                .thenSucceed();
    }

    /** A cap of 2,550 OP a tick (a quarter of its full-speed draw) with the store kept full: it mines at a quarter speed. */
    static void capHolds(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = drake(h, s);
        long cost = QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 1), cap = 2_550;
        ok(h, t.setPowerCap(null, cap), "Power cap 2,550 OP/t");
        h.onEachTick(() -> t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored())); // plenty of power
        long[] at = new long[2];
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenIdle(30)
                .thenExecute(() -> {
                    at[0] = t.mined.get();
                    at[1] = h.getLevel().getGameTime();
                })
                .thenExecuteFor(200, () -> h.assertTrue(t.drawNow() <= cap + cost / 20, "the draw under the cap: " + t.drawNow()))
                .thenExecute(() -> {
                    long ticks = h.getLevel().getGameTime() - at[1], used = (t.mined.get() - at[0]) * cost;
                    h.assertTrue(used <= cap * ticks + 2 * cost, "used " + used + " OP in " + ticks + " ticks, cap " + cap + " OP/t");
                    h.assertTrue(used >= cap * ticks * 8 / 10, "and mines up to it: " + used + " OP in " + ticks + " ticks");
                    QuarryPower.Status p = t.screen.powerStatus();
                    h.assertTrue(p.capped() && !p.slowed(), "capped, not slowed for power");
                    h.assertValueEqual(p.speed(), 25, "at a quarter speed");
                    h.assertValueEqual(p.capOpt(), cap, "the cap in the status");
                    h.assertValueEqual(QuarryPower.level(t.stateNow(), p), QuarryPower.Level.OK, "a cap is no power problem");
                })
                .thenSucceed();
    }

    /** Saved and loaded, and picked up with a wrench and placed again: both settings back. Off and no cap leave nothing. */
    static void settingsKept(GameTestHelper h) {
        Site s = site(h);
        floor(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        h.assertTrue(!t.save.data(true).contains("throttle") && !t.save.data(true).contains("power_cap"), "defaults: nothing saved");
        ok(h, t.setAutoThrottle(null, true), "Auto-throttle on");
        ok(h, t.setPowerCap(null, 12_345), "Power cap");
        ok(h, t.setPowerCap(null, t.powerCap.get()), "set again");
        h.assertValueEqual(t.save.data(false).getLongOr("power_cap", 0L), 12_345L, "saved");
        QuarryPowerGameTests.reload(h, t);
        h.assertTrue(t.autoThrottle.get(), "Auto-throttle after a reload");
        h.assertValueEqual(t.powerCap.get(), 12_345L, "the cap after a reload");
        ServerLevel level = h.getLevel();
        BlockPos abs = h.absolutePos(s.controller());
        BlockState st = level.getBlockState(abs);
        List<ItemStack> drops = Dismantle.asWrench(() -> {
            List<ItemStack> d = Block.getDrops(st, level, abs, level.getBlockEntity(abs));
            level.removeBlock(abs, false);
            return d;
        });
        h.assertValueEqual(drops.size(), 1, "the controller");
        h.setBlock(s.controller(), Quarries.CONTROLLERS.get(QuarryMath.DRAKE).get());
        QuarryTile back = h.getBlockEntity(s.controller(), QuarryTile.class);
        back.applyComponentsFromItemStack(drops.getFirst());
        h.assertTrue(back.autoThrottle.get(), "Auto-throttle kept by the wrench");
        h.assertValueEqual(back.powerCap.get(), 12_345L, "the cap kept by the wrench");
        ok(h, back.setPowerCap(null, -5), "no cap");
        h.assertValueEqual(back.powerCap.get(), 0L, "below 0: no cap");
        ok(h, back.setPowerCap(null, Long.MAX_VALUE), "a huge cap");
        h.assertValueEqual(back.powerCap.get(), QuarryTile.POWER_CAP_MAX, "clamped");
        // the Remote's and Jade's tag carries the speed and the cap; at full speed it adds nothing
        QuarryPower.Status p = new QuarryPower.Status(2_550, 20_000, 9_000_000, 10_000_000, false, 25, 2_550, true);
        QuarryInfo.Readout r = new QuarryInfo.Readout(QuarryMath.State.RUNNING.ordinal(), 41, 3_600, 2_550, 75, 0, 2, 3, true, 0, p);
        h.assertValueEqual(QuarryInfo.Readout.load(r.save()).power(), p, "speed and cap synced");
        QuarryPower.Status plain = new QuarryPower.Status(3_100, 1_100, 1_000_000, 2_000_000, false);
        var tag = r.withPower(plain).save();
        h.assertTrue(!tag.contains("pspd") && !tag.contains("pcapo"), "full speed, no cap: nothing more sent");
        h.assertValueEqual(QuarryInfo.Readout.load(tag).power(), plain, "plain status back");
        h.succeed();
    }
}

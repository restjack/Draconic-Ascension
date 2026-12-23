package dev.restjack.draconicascension.monitor;

import com.brandon3055.draconicevolution.blocks.reactor.tileentity.TileReactorCore;
import com.brandon3055.draconicevolution.init.DEContent;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.ui.Alerts;
import dev.restjack.draconicascension.ui.RedstoneOutput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * #15: a Monitor set to Reactor (watch 3). A mock reactor stands in for Draconic's (its numbers are set by the test):
 * the Monitor reads it, rings, gives redstone, and presses Shutdown only with "Shut down on alarm" on. One test links a
 * real Draconic reactor core and checks the Monitor reads it without changing it.
 */
public final class ReactorMonitorGameTests {
    private ReactorMonitorGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("reactor_monitor_reads_mock", DAGameTests.AIR_5x4x5, 200, ReactorMonitorGameTests::readsMock),
                new DAGameTests.Test("reactor_monitor_safety", DAGameTests.AIR_9x5x9, 200, ReactorMonitorGameTests::safety),
                new DAGameTests.Test("reactor_monitor_real_core", DAGameTests.AIR_5x4x5, 200, ReactorMonitorGameTests::realCore),
                new DAGameTests.Test("reactor_monitor_alerts_no_cooldown", DAGameTests.AIR_5x4x5, 20, ReactorMonitorGameTests::alertsNoCooldown));
    }

    /** A mock reactor: every number settable, counts Shutdown presses. */
    static final class Mock implements ReactorSource {
        volatile String state = "RUNNING";
        volatile double temp = 5000, field = 50, maxField = 100, fuelLeft = 75, fuelConverted = 25, gen = 1000, fieldIn = 200;
        volatile long sat = 40, maxSat = 100;
        volatile int shutdowns;

        @Override public String state() { return state; }
        @Override public double temperature() { return temp; }
        @Override public double field() { return field; }
        @Override public double maxField() { return maxField; }
        @Override public long saturation() { return sat; }
        @Override public long maxSaturation() { return maxSat; }
        @Override public double fuelLeft() { return fuelLeft; }
        @Override public double fuelConverted() { return fuelConverted; }
        @Override public double generation() { return gen; }
        @Override public double fieldInput() { return fieldIn; }
        @Override public boolean canStop() { return state.equals("RUNNING") || state.equals("WARMING_UP"); }
        @Override public void shutDown() { if (canStop()) { shutdowns++; state = "STOPPING"; } }
    }

    private static FakePlayer fake(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-rx-" + id.toString().substring(0, 6)));
    }

    private static void same(GameTestHelper h, Object got, Object want, String what) {
        h.assertTrue(java.util.Objects.equals(got, want), what + ": got " + got + ", want " + want);
    }

    /** Places a Monitor panel at {@code at} and links it to a mock reactor at {@code reactor}. */
    private static TileCoreMonitor monitorOnMock(GameTestHelper h, FakePlayer p, BlockPos at, BlockPos reactor, Mock m) {
        h.setBlock(at, DAContent.CORE_MONITOR.get());
        GlobalPos gp = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(reactor));
        DeReactorSource.mock(gp, m);
        TileCoreMonitor mon = h.getBlockEntity(at, TileCoreMonitor.class);
        mon.linkScreen(gp, p);
        return mon;
    }

    /** #650: a Monitor's reactor alarms keep the margin but have no 30 s wait; its core and Rift alarms keep it. */
    static void alertsNoCooldown(GameTestHelper h) {
        h.setBlock(new BlockPos(2, 1, 2), DAContent.CORE_MONITOR.get());
        MonitorAlerts al = h.getBlockEntity(new BlockPos(2, 1, 2), TileCoreMonitor.class).alerting;
        for (Alerts.Edge e : new Alerts.Edge[] {al.fieldEdge, al.tempEdge, al.fuelEdge, al.critEdge})
            same(h, e.cooldown(), 0L, "a reactor alarm's cool-down");
        for (Alerts.Edge e : new Alerts.Edge[] {al.lowEdge, al.stabEdge, al.offEdge, al.flowEdge, al.offlineEdge, al.sourceEdge})
            same(h, e.cooldown(), Alerts.COOLDOWN_TICKS, "a core or Rift alarm's cool-down");
        h.assertTrue(al.fieldEdge != al.lowEdge, "a reactor's field has its own edge");
        al.resetRift();
        same(h, al.flowEdge.cooldown(), Alerts.COOLDOWN_TICKS, "a new Rift channel's edges");
        h.succeed();
    }

    static void readsMock(GameTestHelper h) {
        FakePlayer p = fake(h);
        BlockPos at = new BlockPos(2, 1, 2), rx = new BlockPos(2, 1, 4);
        Mock m = new Mock();
        TileCoreMonitor mon = monitorOnMock(h, p, at, rx, m);
        GlobalPos gp = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(rx));
        same(h, mon.watch(), CoreMonitorLogic.WATCH_REACTOR, "watch after the link");
        same(h, (int) mon.alarmAt.get(), ReactorWatch.FIELD_DEFAULT, "a default 10% alarm level moves to 20% on a reactor link");
        mon.redstoneMode.set((byte) RedstoneOutput.MONITOR.code(RedstoneOutput.ON_WHILE_ALARM));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(mon.loaded.get(), "the mock reactor was never read"))
                .thenExecute(() -> {
                    same(h, mon.word(), CoreMonitorLogic.Word.R_RUNNING, "word");
                    same(h, mon.fillPercent(), 50.0, "big percent is the field");
                    same(h, mon.stored.get(), 40L, "stored is the saturation");
                    same(h, mon.input.get() - mon.output.get(), 800L, "net is generation minus field input");
                    same(h, mon.comparatorOut(), ReactorWatch.comparator(ReactorReading.of(m)), "comparator reads the temperature");
                    h.assertFalse(mon.ringing.get(), "rings while all is fine");
                    m.field = 10; // below 20%
                })
                .thenWaitUntil(() -> h.assertTrue(mon.ringing.get(), "a field at 10% did not ring"))
                .thenExecute(() -> {
                    same(h, mon.word(), CoreMonitorLogic.Word.R_FIELD_LOW, "word with a low field");
                    BlockPos abs = h.absolutePos(at);
                    same(h, h.getLevel().getBlockState(abs).getSignal(h.getLevel(), abs, Direction.UP), 15, "On while the alarm rings");
                    same(h, m.shutdowns, 0, "Shutdown pressed with the safety off");
                    DeReactorSource.mock(gp, null);
                })
                .thenWaitUntil(() -> h.assertFalse(mon.loaded.get(), "a reactor that is gone still reads as loaded"))
                .thenExecute(() -> same(h, mon.fillPercent(), 10.0, "the last field value stays"))
                .thenSucceed();
    }

    static void safety(GameTestHelper h) {
        FakePlayer p = fake(h);
        BlockPos onAt = new BlockPos(1, 1, 1), offAt = new BlockPos(7, 1, 7);
        Mock on = new Mock(), off = new Mock();
        TileCoreMonitor a = monitorOnMock(h, p, onAt, new BlockPos(1, 1, 4), on);
        TileCoreMonitor b = monitorOnMock(h, p, offAt, new BlockPos(7, 1, 4), off);
        GlobalPos ga = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(1, 1, 4)));
        GlobalPos gb = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(7, 1, 4)));
        h.assertFalse(a.reactorSafety.get(), "the safety starts off");
        a.reactorSafety.set(true);
        on.temp = 9000; // above the default 8000 C
        off.temp = 9000;
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(a.ringing.get() && b.ringing.get(), "a 9000 C reactor did not ring"))
                .thenWaitUntil(() -> same(h, on.shutdowns, 1, "Shutdown presses with the safety on"))
                .thenExecute(() -> {
                    same(h, on.state, "STOPPING", "state after the Monitor's Shutdown");
                    same(h, off.shutdowns, 0, "Shutdown pressed with the safety off");
                })
                .thenIdle(45) // two more checks: still one press (once per alarm, and a stopping reactor cannot stop)
                .thenExecute(() -> {
                    same(h, on.shutdowns, 1, "presses after more checks");
                    same(h, a.word(), CoreMonitorLogic.Word.R_HOT, "word while too hot");
                    DeReactorSource.mock(ga, null);
                    DeReactorSource.mock(gb, null);
                })
                .thenSucceed();
    }

    /** A real (lone, so not built) Draconic reactor core: the binder finds it, the Monitor reads it and changes nothing. */
    static void realCore(GameTestHelper h) {
        FakePlayer p = fake(h);
        BlockPos at = new BlockPos(2, 1, 2), rx = new BlockPos(2, 1, 4);
        h.setBlock(rx, DEContent.REACTOR_CORE.get());
        TileReactorCore core = h.getBlockEntity(rx, TileReactorCore.class);
        same(h, DeReactorSource.coreOf(core), h.absolutePos(rx), "the binder's core position");
        h.setBlock(at, DAContent.CORE_MONITOR.get());
        TileCoreMonitor mon = h.getBlockEntity(at, TileCoreMonitor.class);
        mon.linkScreen(GlobalPos.of(h.getLevel().dimension(), h.absolutePos(rx)), p);
        same(h, mon.watch(), CoreMonitorLogic.WATCH_REACTOR, "watch after linking a real reactor core");
        TileReactorCore.ReactorState before = core.reactorState.get();
        double fuel = core.reactableFuel.get();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(mon.loaded.get(), "the real reactor was never read"))
                .thenExecute(() -> {
                    same(h, (int) mon.reactorState.get(), ReactorWatch.State.of(core.reactorState.get().name()).ordinal(), "state copied");
                    h.assertTrue(Math.abs(mon.reactorTemp.get() - core.temperature.get()) < 1, "temperature copied: got " + mon.reactorTemp.get() + ", reactor " + core.temperature.get());
                    same(h, core.reactorState.get(), before, "reading changed the reactor's state");
                    same(h, core.reactableFuel.get(), fuel, "reading changed the reactor's fuel");
                    h.assertFalse(mon.ringing.get(), "a cold reactor rang");
                })
                .thenSucceed();
    }
}

package dev.restjack.draconicascension.monitor;

import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyPylon;
import com.brandon3055.draconicevolution.init.DEContent;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * Core Monitor fixes from the 2026-12-22 code audit: #652 a core that is off after a reload still lists its pylons;
 * #655 a non-origin panel finds its origin from a cache and looks again once the screen changes; #648 a change to the core
 * needs access to it on every change, and a stranger's joined panel keeps its own link and owner; #649 the core's limits
 * go with the screen that set them.
 */
public final class MonitorAuditGameTests {
    private MonitorAuditGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("monitor_pylons_of_an_off_core", DAGameTests.AIR_5x4x5, 200, MonitorAuditGameTests::pylonsOfAnOffCore),
                new DAGameTests.Test("monitor_origin_cached", DAGameTests.AIR_5x4x5, 20, MonitorAuditGameTests::originCached),
                new DAGameTests.Test("monitor_target_access", DAGameTests.AIR_5x4x5, 20, MonitorAuditGameTests::targetAccess),
                new DAGameTests.Test("monitor_limits_go_with_the_screen", DAGameTests.AIR_5x4x5, 20, MonitorAuditGameTests::limitsGo),
                new DAGameTests.Test("monitor_limits_new_origin", DAGameTests.AIR_5x4x5, 200, MonitorAuditGameTests::limitsNewOrigin), // #684
                new DAGameTests.Test("monitor_limits_handed_over", DAGameTests.AIR_5x4x5, 20, MonitorAuditGameTests::limitsHandedOver)); // #684
    }

    private static void same(GameTestHelper h, Object got, Object want, String what) {
        h.assertTrue(java.util.Objects.equals(got, want), what + ": got " + got + ", want " + want);
    }

    /**
     * #652: Draconic does not save a core's pylon set and a pylon adds itself only while the core is on. A pylon bound
     * to a core that is off, with the set empty (as after a restart), shows on the Monitor once it checks the core.
     */
    static void pylonsOfAnOffCore(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-mp-" + id.toString().substring(0, 6)));
        BlockPos corePos = new BlockPos(1, 1, 1), pylonPos = new BlockPos(3, 1, 3), monitorPos = new BlockPos(1, 1, 3);
        h.setBlock(corePos, DEContent.ENERGY_CORE.get());
        h.setBlock(pylonPos, DEContent.ENERGY_PYLON.get());
        h.setBlock(monitorPos, DAContent.CORE_MONITOR.get());
        TileCoreMonitor m = h.getBlockEntity(monitorPos, TileCoreMonitor.class);
        if (m.switchedOff()) { // Energy Core watching is off in this test server's config: nothing to read
            h.succeed();
            return;
        }
        TileEnergyCore core = h.getBlockEntity(corePos, TileEnergyCore.class);
        TileEnergyPylon pylon = h.getBlockEntity(pylonPos, TileEnergyPylon.class);
        BlockPos coreAbs = h.absolutePos(corePos), pylonAbs = h.absolutePos(pylonPos);
        pylon.coreOffset.set(pylonAbs.subtract(coreAbs)); // bound to the core, as it was before the restart
        core.pylons.clear();
        h.assertFalse(core.active.get(), "the core starts off");
        same(h, pylon.getCore(), core, "the pylon is bound to the core");
        same(h, MonitorPylons.bound(core), List.of(pylonAbs), "the pylons found around the core");
        m.linkScreen(GlobalPos.of(h.getLevel().dimension(), coreAbs), p);
        h.startSequence()
                .thenWaitUntil(() -> same(h, (int) m.pylonCount.get(), 1, "pylon count of the off core"))
                .thenExecute(() -> h.assertTrue(core.pylons.contains(pylonAbs), "the core's set holds the pylon, so it can be flipped"))
                .thenSucceed();
    }

    /** #655: one walk, then the cache; a panel that goes makes the next look-up walk again and find the new origin. */
    static void originCached(GameTestHelper h) {
        var state = DAContent.CORE_MONITOR.get().defaultBlockState().setValue(CoreMonitor.FACING, Direction.NORTH);
        // facing north, a panel's left is east (+x): the bottom-left panel is the one at the larger x
        BlockPos bl = new BlockPos(2, 1, 2), br = new BlockPos(1, 1, 2), tl = new BlockPos(2, 2, 2), tr = new BlockPos(1, 2, 2);
        for (BlockPos at : List.of(bl, br, tl, tr)) h.setBlock(at, state);
        TileCoreMonitor top = h.getBlockEntity(tr, TileCoreMonitor.class);
        TileCoreMonitor origin = h.getBlockEntity(bl, TileCoreMonitor.class);
        h.assertTrue(origin.isOriginPanel(), "the bottom-left panel is the origin");
        h.assertFalse(top.isOriginPanel(), "the top-right panel is not");
        int before = top.originWalks;
        for (int i = 0; i < 5; i++) same(h, top.cachedOrigin(), origin, "look-up " + i);
        same(h, top.originWalks - before, 1, "walks for 5 look-ups with no change");
        h.setBlock(tl, Blocks.AIR);
        same(h, top.cachedOrigin(), origin, "the origin after the top-left panel went");
        same(h, top.originWalks - before, 2, "a panel went: one more walk");
        h.setBlock(bl, Blocks.AIR);
        TileCoreMonitor now = h.getBlockEntity(br, TileCoreMonitor.class);
        same(h, top.cachedOrigin(), now, "the old origin went: the panel below is the origin now");
        same(h, top.originWalks - before, 3, "and one more walk");
        h.succeed();
    }

    private static FakePlayer fake(GameTestHelper h, String tag) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-" + tag + "-" + id.toString().substring(0, 6)));
    }

    private static void sendLimits(TileCoreMonitor m, FakePlayer p, long in, long out, int reserve) {
        codechicken.lib.data.MCDataByteBuf data = new codechicken.lib.data.MCDataByteBuf(io.netty.buffer.Unpooled.buffer());
        data.writeLong(in);
        data.writeLong(out);
        data.writeByte(reserve);
        m.receivePacketFromClient(data, p, TileCoreMonitor.MSG_LIMITS);
    }

    /**
     * #648: a core in a claim of another team can't be changed through a Monitor any more (the claim comes from a
     * test-only table, as FTB Chunks is not on the test server); linking only takes the panels the linker may change.
     */
    static void targetAccess(GameTestHelper h) {
        FakePlayer a = fake(h, "ma"), b = fake(h, "mb");
        BlockPos corePos = new BlockPos(1, 1, 1), mine = new BlockPos(1, 1, 3), theirs = new BlockPos(2, 1, 3);
        var state = DAContent.CORE_MONITOR.get().defaultBlockState().setValue(CoreMonitor.FACING, Direction.NORTH);
        h.setBlock(corePos, DEContent.ENERGY_CORE.get());
        h.setBlock(mine, state);
        h.setBlock(theirs, state);
        TileCoreMonitor m = h.getBlockEntity(mine, TileCoreMonitor.class), o = h.getBlockEntity(theirs, TileCoreMonitor.class);
        m.owner.set(a.getUUID());
        o.owner.set(b.getUUID());
        same(h, TileCoreMonitor.connectedPanels(h.getLevel(), h.absolutePos(mine)).size(), 2, "the two panels are one screen");
        TileEnergyCore core = h.getBlockEntity(corePos, TileEnergyCore.class);
        GlobalPos at = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(corePos));
        same(h, m.linkScreen(at, a), 1, "only the linker's own panel is linked");
        h.assertFalse(o.isLinked(), "the stranger's joined panel keeps its own (no) link");
        same(h, o.owner.get(), b.getUUID(), "and its owner");
        h.assertTrue(MonitorAccess.mayChangeTarget(m, a), "an unclaimed core: the owner may change it");
        try {
            MonitorAccess.TEST_CLAIMS.put(at, b.getUUID());
            h.assertFalse(MonitorAccess.mayChangeTarget(m, a), "claimed by another team: no more");
            h.assertFalse(MonitorAccess.ownerMayChangeTarget(m), "nor may the Monitor act for its owner (safety, computers)");
            h.assertTrue(MonitorAccess.mayChange(b.getUUID(), h.getLevel(), h.absolutePos(corePos)), "the claim's owner may");
            if (!m.switchedOff()) {
                sendLimits(m, a, 0, 100, 50);
                same(h, core.limitOut.get(), 0L, "the limits packet is refused");
                same(h, (int) core.reserve.get(), 0, "and sets no reserve");
            }
        } finally {
            MonitorAccess.TEST_CLAIMS.remove(at);
        }
        if (!m.switchedOff()) {
            sendLimits(m, a, 0, 100, 50);
            same(h, core.limitOut.get(), 100L, "unclaimed again: the limits are set");
            core.limitOut.set(0L);
            core.reserve.set((byte) 0);
        }
        h.succeed();
    }

    /**
     * #684: screen A set the core's limits; screen B watches the same core and set none. A panel added below B's only
     * panel becomes B's origin panel: it takes B's link but does not claim A's limits, and breaking it leaves them.
     */
    static void limitsNewOrigin(GameTestHelper h) {
        FakePlayer a = fake(h, "mo");
        var state = DAContent.CORE_MONITOR.get().defaultBlockState().setValue(CoreMonitor.FACING, Direction.NORTH);
        BlockPos corePos = new BlockPos(1, 1, 1), atA = new BlockPos(3, 1, 3), atB = new BlockPos(1, 2, 3), below = new BlockPos(1, 1, 3);
        h.setBlock(corePos, DEContent.ENERGY_CORE.get());
        h.setBlock(atA, state);
        h.setBlock(atB, state);
        TileCoreMonitor ma = h.getBlockEntity(atA, TileCoreMonitor.class), mb = h.getBlockEntity(atB, TileCoreMonitor.class);
        ma.owner.set(a.getUUID());
        mb.owner.set(a.getUUID());
        TileEnergyCore core = h.getBlockEntity(corePos, TileEnergyCore.class);
        GlobalPos at = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(corePos));
        same(h, ma.linkScreen(at, a), 1, "screen A is one panel");
        same(h, mb.linkScreen(at, a), 1, "screen B is one panel");
        core.limitOut.set(100L); // screen A sets the limits (as its packet does)
        ma.limitsSet.set(true);
        h.setBlock(below, state);
        TileCoreMonitor added = h.getBlockEntity(below, TileCoreMonitor.class);
        h.assertTrue(added.isOriginPanel() && !mb.isOriginPanel(), "the added panel is B's origin now");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(added.isLinked(), "the added panel takes B's link"))
                .thenIdle(45) // two of its once-a-second polls as the origin
                .thenExecute(() -> {
                    h.assertTrue(added.limitsChecked.get(), "the added panel needs no check for old saves");
                    h.assertFalse(added.limitsSet.get(), "it does not claim screen A's limits");
                    h.setBlock(below, Blocks.AIR);
                    same(h, core.limitOut.get(), 100L, "breaking it leaves screen A's limits");
                    h.setBlock(atA, Blocks.AIR);
                    same(h, core.limitOut.get(), 0L, "breaking screen A clears them");
                })
                .thenSucceed();
    }

    /**
     * #684: a screen saved with the limits on its origin panel only (the old one-time check) hands them over when that
     * panel is broken, and they go with the last panel; a panel added to a screen that holds them holds them too; the
     * one-time check of an old screen marks every panel of it.
     */
    static void limitsHandedOver(GameTestHelper h) {
        FakePlayer a = fake(h, "mh");
        var state = DAContent.CORE_MONITOR.get().defaultBlockState().setValue(CoreMonitor.FACING, Direction.NORTH);
        // facing north, a panel's left is east (+x): the origin is the one at the larger x
        BlockPos corePos = new BlockPos(1, 1, 1), origin = new BlockPos(3, 1, 3), right = new BlockPos(2, 1, 3), top = new BlockPos(3, 2, 3);
        h.setBlock(corePos, DEContent.ENERGY_CORE.get());
        h.setBlock(origin, state);
        h.setBlock(right, state);
        TileCoreMonitor o = h.getBlockEntity(origin, TileCoreMonitor.class), r = h.getBlockEntity(right, TileCoreMonitor.class);
        o.owner.set(a.getUUID());
        r.owner.set(a.getUUID());
        TileEnergyCore core = h.getBlockEntity(corePos, TileEnergyCore.class);
        GlobalPos at = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(corePos));
        same(h, o.linkScreen(at, a), 2, "a screen of two panels");
        h.assertTrue(o.isOriginPanel() && !r.isOriginPanel(), "the origin panel");
        // as an old save loads: neither panel checked yet, the core has limits
        core.limitOut.set(100L);
        o.limitsChecked.set(false);
        r.limitsChecked.set(false);
        o.checkOldLimits(true);
        h.assertTrue(o.limitsSet.get() && r.limitsSet.get() && r.limitsChecked.get(), "the old check marks the whole screen");
        // as a save made by the old check: only the origin panel holds them
        r.limitsSet.set(false);
        h.setBlock(origin, Blocks.AIR);
        same(h, core.limitOut.get(), 100L, "the origin panel broken: the limits stay");
        h.assertTrue(r.limitsSet.get(), "the panel left holds them now");
        h.setBlock(right, Blocks.AIR);
        same(h, core.limitOut.get(), 0L, "the last panel broken: the limits go");

        // a panel added to a screen holding the limits holds them too (it copies them with the link)
        h.setBlock(origin, state);
        TileCoreMonitor one = h.getBlockEntity(origin, TileCoreMonitor.class);
        one.owner.set(a.getUUID());
        one.linkScreen(at, a);
        core.limitOut.set(100L);
        one.limitsSet.set(true);
        h.setBlock(top, state);
        TileCoreMonitor added = h.getBlockEntity(top, TileCoreMonitor.class);
        added.copyFromForTest(one);
        h.assertTrue(added.limitsSet.get() && added.limitsChecked.get(), "the added panel holds them");
        h.setBlock(origin, Blocks.AIR);
        same(h, core.limitOut.get(), 100L, "one of two broken: the limits stay");
        h.setBlock(top, Blocks.AIR);
        same(h, core.limitOut.get(), 0L, "the last one broken: the limits go");
        h.succeed();
    }

    /** #649: the screen that set the core's limits takes them along when it is broken or linked elsewhere. */
    static void limitsGo(GameTestHelper h) {
        FakePlayer a = fake(h, "ml");
        BlockPos corePos = new BlockPos(1, 1, 1), at1 = new BlockPos(1, 1, 3), at2 = new BlockPos(2, 1, 3);
        var state = DAContent.CORE_MONITOR.get().defaultBlockState().setValue(CoreMonitor.FACING, Direction.NORTH);
        h.setBlock(corePos, DEContent.ENERGY_CORE.get());
        h.setBlock(at1, state);
        h.setBlock(at2, state);
        TileCoreMonitor m = h.getBlockEntity(at1, TileCoreMonitor.class), n = h.getBlockEntity(at2, TileCoreMonitor.class);
        m.owner.set(a.getUUID());
        n.owner.set(a.getUUID());
        TileEnergyCore core = h.getBlockEntity(corePos, TileEnergyCore.class);
        GlobalPos at = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(corePos));
        same(h, m.linkScreen(at, a), 2, "a screen of two panels");
        if (m.switchedOff()) { // the packet is off with Energy Core watching off: set them as it would
            core.limitOut.set(100L);
            m.limitsSet.set(true);
            n.limitsSet.set(true);
        } else {
            sendLimits(m, a, 0, 100, 0);
        }
        same(h, core.limitOut.get(), 100L, "limit set");
        h.assertTrue(m.limitsSet.get() && n.limitsSet.get(), "every panel of the screen holds them");
        h.setBlock(at2, Blocks.AIR);
        same(h, core.limitOut.get(), 100L, "one panel of two broken: the limits stay");
        h.setBlock(at1, Blocks.AIR);
        same(h, core.limitOut.get(), 0L, "the last panel broken: the limits go");

        h.setBlock(at1, state);
        TileCoreMonitor again = h.getBlockEntity(at1, TileCoreMonitor.class);
        again.owner.set(a.getUUID());
        again.linkScreen(at, a);
        core.limitIn.set(200L);
        again.limitsSet.set(true);
        GlobalPos elsewhere = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(3, 1, 1)));
        again.linkScreen(elsewhere, a);
        same(h, core.limitIn.get(), 0L, "linked to something else: the limits go");
        h.assertFalse(again.limitsSet.get(), "and the panel holds none");

        GlobalPos far = GlobalPos.of(h.getLevel().dimension(), new BlockPos(4_000_000, 64, 4_000_000));
        CoreLimits.clear(h.getLevel().getServer(), far);
        h.assertTrue(CoreLimits.waiting(h.getLevel().getServer(), far), "a core not loaded waits for its chunk");
        CoreLimits.forget(h.getLevel().getServer(), far);
        h.succeed();
    }
}

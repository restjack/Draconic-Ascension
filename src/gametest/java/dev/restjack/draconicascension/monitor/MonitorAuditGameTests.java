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
 * #655 a non-origin panel finds its origin from a cache and looks again once the screen changes.
 */
public final class MonitorAuditGameTests {
    private MonitorAuditGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("monitor_pylons_of_an_off_core", DAGameTests.AIR_5x4x5, 200, MonitorAuditGameTests::pylonsOfAnOffCore),
                new DAGameTests.Test("monitor_origin_cached", DAGameTests.AIR_5x4x5, 20, MonitorAuditGameTests::originCached));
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
        same(h, TileCoreMonitor.boundPylons(core), List.of(pylonAbs), "the pylons found around the core");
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
}

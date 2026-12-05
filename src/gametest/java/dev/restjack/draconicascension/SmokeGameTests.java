package dev.restjack.draconicascension;

import dev.restjack.draconicascension.monitor.TileCoreMonitor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

/** Smoke test (job 22, run 1): proves the whole path, DE + BC + CCL loaded, DA's blocks registered, a test runs. */
final class SmokeGameTests {
    private SmokeGameTests() {}

    static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("smoke_place_core_monitor", DAGameTests.AIR_5x4x5, 40, SmokeGameTests::placeCoreMonitor));
    }

    /** Place a Core Monitor (a DA block built on DE's machine properties) and read it back, with its block entity. */
    static void placeCoreMonitor(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, DAContent.CORE_MONITOR.get());
        helper.assertBlockPresent(DAContent.CORE_MONITOR.get(), pos);
        TileCoreMonitor tile = helper.getBlockEntity(pos, TileCoreMonitor.class);
        helper.assertTrue(tile.getType() == DAContent.TILE_CORE_MONITOR.get(), "Core Monitor has the wrong block entity type");
        helper.succeed();
    }
}

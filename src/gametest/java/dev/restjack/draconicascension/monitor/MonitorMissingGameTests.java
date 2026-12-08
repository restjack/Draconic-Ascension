package dev.restjack.draconicascension.monitor;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * #175: a Monitor linked to a spot whose chunk is loaded but with no core there says "Core not built" (NOT_BUILT); one
 * linked to a spot in a chunk that is not loaded keeps "Core not loaded" (NOT_LOADED).
 */
public final class MonitorMissingGameTests {
    private MonitorMissingGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("monitor_core_not_built", DAGameTests.AIR_5x4x5, 200, MonitorMissingGameTests::notBuiltOrNotLoaded));
    }

    private static void same(GameTestHelper h, Object got, Object want, String what) {
        h.assertTrue(java.util.Objects.equals(got, want), what + ": got " + got + ", want " + want);
    }

    static void notBuiltOrNotLoaded(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-mm-" + id.toString().substring(0, 6)));
        BlockPos here = new BlockPos(1, 1, 1), far = new BlockPos(3, 1, 3);
        h.setBlock(here, DAContent.CORE_MONITOR.get());
        h.setBlock(far, DAContent.CORE_MONITOR.get());
        TileCoreMonitor a = h.getBlockEntity(here, TileCoreMonitor.class), b = h.getBlockEntity(far, TileCoreMonitor.class);
        if (a.switchedOff()) { // Energy Core watching is off in this test server's config: nothing to read
            h.succeed();
            return;
        }
        // a: an empty spot inside the test area (its chunk is loaded); b: a spot 1,000,000 blocks away (never loaded)
        a.linkScreen(GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(1, 1, 3))), p);
        b.linkScreen(GlobalPos.of(h.getLevel().dimension(), h.absolutePos(far).offset(1_000_000, 0, 1_000_000)), p);
        same(h, a.missing(), CoreMonitorLogic.Missing.NOT_LOADED, "right after the link, before a check");
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(a.chunkLoaded.get(), "the empty spot's chunk never read as loaded"))
                .thenExecute(() -> {
                    same(h, a.missing(), CoreMonitorLogic.Missing.NOT_BUILT, "no core at a loaded spot");
                    same(h, a.word(), CoreMonitorLogic.Word.NOT_BUILT, "word with no core at a loaded spot");
                    same(h, b.missing(), CoreMonitorLogic.Missing.NOT_LOADED, "a spot in an unloaded chunk");
                    same(h, b.word(), CoreMonitorLogic.Word.NOT_LOADED, "word for a spot in an unloaded chunk");
                })
                .thenSucceed();
    }
}

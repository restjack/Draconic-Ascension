package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.boxInF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;
import static dev.restjack.draconicascension.quarry.QuarryOwnModuleGameTests.quarry;

/** #570: the sweep when a piece is mined: what fell into the pit after the head went by is mined too. */
public final class QuarrySweepGameTests {
    private QuarrySweepGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(new DAGameTests.Test("quarry_sweep_fallen_sand", box, 600, QuarrySweepGameTests::fallenSand));
    }

    /**
     * A Box of F (4 x 2 x 4, y 1 to 2) without Clean Cut. Once the head has gone past a spot of the top layer, sand is
     * dropped in from above the Box top (as sand that slides in later would): it lands on the layer the head already
     * mined. When the piece is done the sweep has mined it; the floor is clear and the end message says how many.
     */
    static void fallenSand(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int x = 0; x < 4; x++)
            for (int y = 1; y <= 2; y++)
                for (int z = 0; z < 4; z++) h.setBlock(s.inF(x, y, z), Blocks.COBBLESTONE);
        QuarryTile t = quarry(h, s, QuarryMath.DRACONIC, 4);
        boxInF(h, t, s, 0, 1, 0, 3, 2, 3);
        BlockPos spot = s.inF(1, 2, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertBlockPresent(Blocks.AIR, spot))
                .thenExecute(() -> {
                    h.assertBlockPresent(Blocks.COBBLESTONE, s.inF(1, 1, 1));
                    h.setBlock(s.inF(1, 3, 1), Blocks.SAND); // over the Box top: it falls into the pit
                })
                .thenWaitUntil(() -> h.assertBlockPresent(Blocks.SAND, spot))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    for (int x = 0; x < 4; x++)
                        for (int y = 1; y <= 3; y++)
                            for (int z = 0; z < 4; z++) h.assertBlockPresent(Blocks.AIR, s.inF(x, y, z));
                    h.assertTrue(t.testSweeps > 0, "the piece was swept");
                    h.assertValueEqual(t.mined.get(), 33L, "the 32 blocks and the sand");
                    h.assertTrue(t.status.get().getContents() instanceof TranslatableContents tc && tc.getKey().endsWith(".swept"),
                            "the end message says what the sweep mined: " + t.status.get());
                })
                .thenSucceed();
    }
}

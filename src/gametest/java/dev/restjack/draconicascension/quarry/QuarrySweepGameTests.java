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

/**
 * #570: the sweep when a piece is mined: what fell into the pit after the head went by is mined too. #571: Keep
 * structures and geodes mines fossils, like mineshafts.
 */
public final class QuarrySweepGameTests {
    private QuarrySweepGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(new DAGameTests.Test("quarry_sweep_fallen_sand", box, 600, QuarrySweepGameTests::fallenSand),
                new DAGameTests.Test("quarry_keep_mines_fossil", box, 400, QuarrySweepGameTests::fossil)); // #571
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

    /**
     * #571: with Keep structures and geodes on (the default), a fossil in the area (bone blocks with coal ore, as the
     * game makes them) is mined like any other blocks; a structure named as a fossil or a mineshaft is not kept, a
     * building is.
     */
    static void fossil(GameTestHelper h) {
        h.assertTrue(QuarryWorld.minedAnyway(false, "minecraft:fossil"), "a fossil structure is mined");
        h.assertTrue(QuarryWorld.minedAnyway(false, "somemod:big_fossil_bones"), "a mod's fossil is mined");
        h.assertTrue(QuarryWorld.minedAnyway(false, "somemod:mineshaft_deep"), "a mod's mineshaft is mined");
        h.assertTrue(QuarryWorld.minedAnyway(true, "minecraft:mineshaft"), "a mineshaft is mined");
        h.assertTrue(!QuarryWorld.minedAnyway(false, "minecraft:stronghold"), "a stronghold is kept");
        h.assertTrue(!QuarryWorld.minedAnyway(false, "minecraft:ancient_city"), "an ancient city is kept");
        floor(h);
        Site s = site(h);
        for (int x = 0; x < 3; x++)
            for (int y = 1; y <= 3; y++)
                for (int z = 0; z < 3; z++) h.setBlock(s.inF(x, y, z), (x + y + z) % 3 == 0 ? Blocks.COAL_ORE : Blocks.BONE_BLOCK);
        QuarryTile t = quarry(h, s, QuarryMath.DRACONIC, 40);
        h.assertTrue(t.keepFinds.get(), "Keep structures and geodes is on");
        boxInF(h, t, s, 0, 1, 0, 2, 3, 2);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    for (int x = 0; x < 3; x++)
                        for (int y = 1; y <= 3; y++)
                            for (int z = 0; z < 3; z++) h.assertBlockPresent(Blocks.AIR, s.inF(x, y, z));
                    h.assertValueEqual(t.mined.get(), 27L, "the whole fossil mined");
                })
                .thenSucceed();
    }
}

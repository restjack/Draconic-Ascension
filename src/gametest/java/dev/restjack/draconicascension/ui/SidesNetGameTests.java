package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/** #182: what the 3D sides view asks the server: which neighbours take items. A chest yes, stone and air no. */
public final class SidesNetGameTests {
    private SidesNetGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("sides3d_neighbour_takes_items", DAGameTests.AIR_5x4x5, 20, SidesNetGameTests::takesItems));
    }

    static void takesItems(GameTestHelper helper) {
        BlockPos mid = new BlockPos(2, 1, 2);
        helper.setBlock(mid, Blocks.STONE);
        helper.setBlock(mid.north(), Blocks.CHEST);
        helper.setBlock(mid.east(), Blocks.STONE);
        int bits = SidesNet.bits(helper.getLevel(), helper.absolutePos(mid), SidesNet.Flow.ITEMS);
        helper.assertTrue((bits >> Direction.NORTH.get3DDataValue() & 1) == 1, "chest takes items");
        helper.assertTrue((bits >> Direction.EAST.get3DDataValue() & 1) == 0, "stone takes no items");
        helper.assertTrue((bits >> Direction.WEST.get3DDataValue() & 1) == 0, "air takes no items");
        helper.succeed();
    }
}

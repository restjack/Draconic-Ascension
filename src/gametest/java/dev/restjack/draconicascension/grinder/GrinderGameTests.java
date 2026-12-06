package dev.restjack.draconicascension.grinder;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;

import java.util.List;

/** Mob Grinder save checks (1.9.0). */
public final class GrinderGameTests {
    private GrinderGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("grinder_keeps_op_in_world_save", DAGameTests.AIR_5x4x5, 40, GrinderGameTests::keepsOp));
    }

    /** A placed grinder's OP goes into its world save and comes back (before 1.9.0 it was lost on reload). */
    static void keepsOp(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 3);
        helper.setBlock(a, MobGrinders.BLOCK_LIST.getFirst().get());
        helper.setBlock(b, MobGrinders.BLOCK_LIST.getFirst().get());
        MobGrinderTile from = helper.getBlockEntity(a, MobGrinderTile.class), to = helper.getBlockEntity(b, MobGrinderTile.class);
        from.opStorage.modifyEnergyStored(123_456);
        CompoundTag tag = new CompoundTag();
        from.writeExtraNBT(tag);
        to.readExtraNBT(tag);
        helper.assertValueEqual(to.opStorage.getOPStored(), 123_456L, "OP after save and load");
        helper.succeed();
    }
}

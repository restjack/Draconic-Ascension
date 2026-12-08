package dev.restjack.draconicascension;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.Half;

import java.util.List;

/**
 * Migrations (#145): the GameTest template for "old save loads as the new thing, nothing lost". Vanilla blocks stand in
 * for DA ones (test-only fakes): oak stairs play a removed block, a chest plays a tile whose extra slot went away.
 * A real removal copies a test, uses its own blocks and {@link LoadMigrations#moveOf} instead of the fake lookup.
 */
public final class MigrationGameTests {
    private MigrationGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("migration_block_loads_as_new_block_and_state", DAGameTests.AIR_5x4x5, 40, MigrationGameTests::blockMove),
                new DAGameTests.Test("migration_removed_slot_items_kept", DAGameTests.AIR_5x4x5, 40, MigrationGameTests::removedSlot));
    }

    /** The "old" block becomes the new block: the move's state value is set, a shared value (facing) is kept, others untouched. */
    static void blockMove(GameTestHelper helper) {
        BlockPos old = new BlockPos(2, 1, 2), other = new BlockPos(1, 1, 2);
        helper.setBlock(old, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
        helper.setBlock(other, Blocks.STONE);
        Migrations.BlockMove move = new Migrations.BlockMove("minecraft:spruce_stairs", Migrations.parseState("half=top"));
        int moved = LoadMigrations.convert(helper.getLevel(), helper.absolutePos(new BlockPos(0, 0, 0)), helper.absolutePos(new BlockPos(4, 3, 4)),
                b -> b == Blocks.OAK_STAIRS ? move : null);
        helper.assertTrue(moved == 1, "one block moved, got " + moved);
        var now = helper.getBlockState(old);
        helper.assertTrue(now.is(Blocks.SPRUCE_STAIRS), "loads as the new block");
        helper.assertTrue(now.getValue(StairBlock.FACING) == Direction.EAST, "keeps its facing");
        helper.assertTrue(now.getValue(StairBlock.HALF) == Half.TOP, "gets the move's state");
        helper.assertBlockPresent(Blocks.STONE, other);
        helper.succeed();
    }

    /** Items from a removed slot go into the kept slots; what does not fit drops on the block. Nothing is lost. */
    static void removedSlot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(pos, ChestBlockEntity.class);
        for (int s = 1; s < chest.getContainerSize(); s++) chest.setItem(s, new ItemStack(Items.COBBLESTONE, 64)); // one free slot
        List<ItemStack> removed = List.of(new ItemStack(Items.DIAMOND, 3), ItemStack.EMPTY, new ItemStack(Items.EMERALD, 5));
        LoadMigrations.moveOrDrop(helper.getLevel(), helper.absolutePos(pos), removed, s -> HopperBlockEntity.addItem(null, chest, s, null));
        helper.assertTrue(chest.getItem(0).is(Items.DIAMOND) && chest.getItem(0).getCount() == 3, "the first item moved into the free slot");
        helper.succeedWhen(() -> {
            var drops = helper.getEntities(EntityType.ITEM);
            helper.assertTrue(drops.stream().filter(e -> e.getItem().is(Items.EMERALD)).mapToInt(e -> e.getItem().getCount()).sum() == 5,
                    "the item that did not fit dropped on the block, all 5");
        });
    }
}

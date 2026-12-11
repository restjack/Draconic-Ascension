package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.properties.WallSide;

import java.util.List;

/**
 * #354: the plain stone walls of the building sets: all sixteen are walls that join, carry the tags and drop themselves;
 * DA walls join Crystal Fences (both ways) and Crystal Fence Gates.
 */
public final class DecoWallGameTests {
    private DecoWallGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("deco_stone_walls_join_and_tags", DAGameTests.AIR_5x4x5, 40, DecoWallGameTests::joinAndTags),
                new DAGameTests.Test("deco_stone_walls_drop_themselves", DAGameTests.AIR_5x4x5, 40, DecoWallGameTests::dropThemselves),
                new DAGameTests.Test("deco_walls_join_crystal_fences_and_gates", DAGameTests.AIR_5x4x5, 40, DecoWallGameTests::joinFencesAndGates));
    }

    private static final BlockPos A = new BlockPos(1, 1, 2), B = new BlockPos(2, 1, 2);

    /** Four walls per tier (polished, brick, tile, chiseled); a wall placed next to another joins it; each has the wall and pickaxe tags. */
    static void joinAndTags(GameTestHelper helper) {
        helper.assertTrue(Deco.STONE_WALLS.size() == 16, "16 stone walls, got " + Deco.STONE_WALLS.size());
        for (var holder : Deco.STONE_WALLS) {
            WallBlock wall = holder.get();
            var state = wall.defaultBlockState();
            helper.assertTrue(state.is(BlockTags.WALLS) && state.is(BlockTags.MINEABLE_WITH_PICKAXE), holder.getId() + " block tags");
            helper.assertTrue(new ItemStack(wall).is(ItemTags.WALLS), holder.getId() + " item tag");
            helper.setBlock(A, wall);
            helper.setBlock(B, wall); // placing B updates A's east side
            helper.assertTrue(helper.getBlockState(A).getValue(WallBlock.EAST) != WallSide.NONE, holder.getId() + " joins the wall next to it");
            helper.setBlock(A, Blocks.AIR);
            helper.setBlock(B, Blocks.AIR);
        }
        helper.succeed();
    }

    /**
     * A wall with a Crystal Fence on one side and a Crystal Fence Gate (side on to the wall, as vanilla needs) on the
     * other joins both, and the fence joins the wall back. Every tier, a stone wall and the Crystal Wall.
     */
    static void joinFencesAndGates(GameTestHelper helper) {
        BlockPos wallPos = new BlockPos(2, 1, 2), fencePos = wallPos.east(), gatePos = wallPos.west();
        for (int tier = 0; tier < 4; tier++) {
            var id = DecoIds.ids(DecoIds.TIERS[tier]);
            for (String k : List.of("brick_wall", "wall")) {
                Block wall = Deco.ALL.get(id.get(k)).get();
                helper.assertTrue(wall instanceof DecoWallBlock, id.get(k) + " is a DA wall");
                helper.setBlock(wallPos, wall);
                Block fence = Deco.FENCES.get(tier).get();
                helper.setBlock(fencePos, Block.updateFromNeighbourShapes(fence.defaultBlockState(), helper.getLevel(), helper.absolutePos(fencePos)));
                helper.setBlock(gatePos, Deco.GATES.get(tier).get().defaultBlockState().setValue(FenceGateBlock.FACING, Direction.NORTH));
                BlockState w = helper.getBlockState(wallPos);
                helper.assertTrue(w.getValue(WallBlock.EAST) != WallSide.NONE, id.get(k) + " joins the Crystal Fence: " + w);
                helper.assertTrue(w.getValue(WallBlock.WEST) != WallSide.NONE, id.get(k) + " joins the Crystal Fence Gate: " + w);
                helper.assertTrue(helper.getBlockState(fencePos).getValue(CrossCollisionBlock.WEST), "the Crystal Fence joins " + id.get(k));
                // a wall placed after the fence also finds it
                helper.setBlock(wallPos, Blocks.AIR);
                helper.setBlock(wallPos, Block.updateFromNeighbourShapes(wall.defaultBlockState(), helper.getLevel(), helper.absolutePos(wallPos)));
                helper.assertTrue(helper.getBlockState(wallPos).getValue(WallBlock.EAST) != WallSide.NONE, id.get(k) + " placed next to a fence joins it");
                for (BlockPos p : List.of(wallPos, fencePos, gatePos)) helper.setBlock(p, Blocks.AIR);
            }
        }
        helper.succeed();
    }

    /** Breaking each wall (with drops) drops one of it. */
    static void dropThemselves(GameTestHelper helper) {
        for (var holder : Deco.STONE_WALLS) {
            helper.setBlock(A, holder.get());
            helper.getLevel().destroyBlock(helper.absolutePos(A), true);
            helper.assertTrue(helper.getBlockState(A).isAir(), "broken: " + holder.getId());
        }
        helper.runAfterDelay(5, () -> {
            for (var holder : Deco.STONE_WALLS) {
                Item item = holder.get().asItem();
                int count = helper.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
                helper.assertTrue(count == 1, holder.getId() + ": one wall dropped, got " + count);
            }
            helper.succeed();
        });
    }
}

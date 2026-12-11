package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;

import static dev.restjack.draconicascension.deco.StonePillarBlock.AXIS;
import static dev.restjack.draconicascension.deco.StonePillarBlock.PART;

/**
 * #355: Stone Pillars join along their axis (each axis, each tier) and end under a capital; Stone Capitals close the
 * sides that touch a full block; vanilla and DA walls and fences join both; each drops itself. #364: a Stone Base ends a
 * standing pillar at the bottom, so a pillar between a base and a capital shows no caps; walls join it, it drops itself.
 */
public final class DecoPillarGameTests {
    private DecoPillarGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("deco_pillars_join_on_each_axis", DAGameTests.AIR_5x4x5, 40, DecoPillarGameTests::joinOnEachAxis),
                new DAGameTests.Test("deco_pillars_place_like_logs", DAGameTests.AIR_5x4x5, 40, DecoPillarGameTests::placeLikeLogs),
                new DAGameTests.Test("deco_pillar_turns_keep_the_run", DAGameTests.AIR_5x4x5, 40, DecoPillarGameTests::turnsKeepTheRun),
                new DAGameTests.Test("deco_capitals_end_pillars_and_close_sides", DAGameTests.AIR_5x4x5, 40, DecoPillarGameTests::capitals),
                new DAGameTests.Test("deco_bases_end_pillars_at_the_bottom", DAGameTests.AIR_9x5x9, 40, DecoPillarGameTests::bases),
                new DAGameTests.Test("deco_walls_and_fences_join_pillars", DAGameTests.AIR_5x4x5, 40, DecoPillarGameTests::wallsAndFencesJoin),
                new DAGameTests.Test("deco_pillars_capitals_and_bases_drop_themselves", DAGameTests.AIR_5x4x5, 40, DecoPillarGameTests::dropThemselves));
    }

    private static Block pillar(int tier) {
        return Deco.PILLARS.get(tier).get();
    }

    private static Block capital(int tier) {
        return Deco.CAPITALS.get(tier).get();
    }

    private static Block base(int tier) {
        return Deco.BASES.get(tier).get();
    }

    /** Sets {@code state} at {@code pos} with its own joins worked out first (as placing it would). */
    private static void put(GameTestHelper helper, BlockPos pos, BlockState state) {
        helper.setBlock(pos, Block.updateFromNeighbourShapes(state, helper.getLevel(), helper.absolutePos(pos)));
    }

    private static StonePillarBlock.Part part(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(PART);
    }

    private static void clear(GameTestHelper helper) {
        clear(helper, 4);
    }

    /** Air in x and z 0-4, y 1 to {@code top - 1}. */
    private static void clear(GameTestHelper helper, int top) {
        for (int x = 0; x < 5; x++)
            for (int y = 1; y < top; y++)
                for (int z = 0; z < 5; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
    }

    /**
     * Every tier, every axis: three pillars in a line read bottom, middle, top (bottom towards down / north / west); a
     * single one is single; taking the middle one out leaves two singles; a pillar on another axis or of another tier
     * next to the run does not join it.
     */
    static void joinOnEachAxis(GameTestHelper helper) {
        BlockPos mid = new BlockPos(2, 2, 2);
        for (int tier = 0; tier < 4; tier++) {
            Block p = pillar(tier);
            for (Direction.Axis axis : Direction.Axis.values()) {
                Direction after = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
                BlockPos first = mid.relative(after.getOpposite()), last = mid.relative(after);
                BlockState s = p.defaultBlockState().setValue(AXIS, axis);
                put(helper, first, s);
                helper.assertTrue(part(helper, first) == StonePillarBlock.Part.SINGLE, p + " " + axis + ": one pillar alone shows both caps");
                put(helper, mid, s);
                put(helper, last, s);
                String run = p + " " + axis + ": ";
                helper.assertTrue(part(helper, first) == StonePillarBlock.Part.BOTTOM, run + "first is the bottom, got " + part(helper, first));
                helper.assertTrue(part(helper, mid) == StonePillarBlock.Part.MIDDLE, run + "middle, got " + part(helper, mid));
                helper.assertTrue(part(helper, last) == StonePillarBlock.Part.TOP, run + "last is the top, got " + part(helper, last));
                helper.setBlock(mid, Blocks.AIR);
                helper.assertTrue(part(helper, first) == StonePillarBlock.Part.SINGLE && part(helper, last) == StonePillarBlock.Part.SINGLE,
                        run + "the middle taken out leaves two singles");
                // another axis in the gap: no join; another tier in the gap: no join
                Direction.Axis other = axis == Direction.Axis.Y ? Direction.Axis.X : Direction.Axis.Y;
                put(helper, mid, s.setValue(AXIS, other));
                helper.assertTrue(part(helper, first) == StonePillarBlock.Part.SINGLE, run + "a pillar on another axis does not join");
                put(helper, mid, pillar((tier + 1) % 4).defaultBlockState().setValue(AXIS, axis));
                helper.assertTrue(part(helper, first) == StonePillarBlock.Part.SINGLE, run + "another tier does not join");
                clear(helper);
            }
        }
        helper.succeed();
    }

    /** A player places a pillar on each face of a block: it takes that face's axis, like a log, and joins the pillar it is placed on. */
    static void placeLikeLogs(GameTestHelper helper) {
        FakePlayer player = DecoGameTests.fake(helper, "pillar");
        BlockPos base = new BlockPos(2, 2, 2);
        put(helper, base, pillar(0).defaultBlockState());
        for (Direction face : Direction.values()) {
            ItemStack stack = new ItemStack(pillar(0));
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            BlockPos abs = helper.absolutePos(base);
            Vec3 hit = Vec3.atCenterOf(abs).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, abs, false)));
            BlockState placed = helper.getBlockState(base.relative(face));
            helper.assertTrue(placed.is(pillar(0)), "placed on the " + face + " face");
            helper.assertTrue(placed.getValue(AXIS) == face.getAxis(), "a pillar on the " + face + " face lies along " + face.getAxis() + ": " + placed);
            boolean joinsBase = face.getAxis() == Direction.Axis.Y;
            helper.assertTrue(placed.getValue(PART) != StonePillarBlock.Part.SINGLE == joinsBase,
                    face + ": joins the standing pillar it is placed on only along its own axis: " + placed);
        }
        helper.succeed();
    }

    /** Turned or mirrored (structures), a run keeps its caps at its ends: the ends swap when the axis turns to face the other way. */
    static void turnsKeepTheRun(GameTestHelper helper) {
        BlockState zBottom = pillar(0).defaultBlockState().setValue(AXIS, Direction.Axis.Z).setValue(PART, StonePillarBlock.Part.BOTTOM);
        // the join was towards south (+z); a quarter turn clockwise moves south to west (-x): now the top of an x run
        BlockState cw = zBottom.rotate(Rotation.CLOCKWISE_90);
        helper.assertTrue(cw.getValue(AXIS) == Direction.Axis.X && cw.getValue(PART) == StonePillarBlock.Part.TOP, "clockwise: " + cw);
        BlockState ccw = zBottom.rotate(Rotation.COUNTERCLOCKWISE_90);
        helper.assertTrue(ccw.getValue(AXIS) == Direction.Axis.X && ccw.getValue(PART) == StonePillarBlock.Part.BOTTOM, "counter-clockwise: " + ccw);
        BlockState flipped = zBottom.mirror(Mirror.LEFT_RIGHT);
        helper.assertTrue(flipped.getValue(AXIS) == Direction.Axis.Z && flipped.getValue(PART) == StonePillarBlock.Part.TOP, "mirrored: " + flipped);
        BlockState y = pillar(0).defaultBlockState().setValue(PART, StonePillarBlock.Part.BOTTOM);
        helper.assertTrue(y.rotate(Rotation.CLOCKWISE_180) == y, "standing pillars do not change when turned");
        BlockState capital = capital(0).defaultBlockState().setValue(StoneCapitalBlock.CLOSED.get(Direction.NORTH), true);
        BlockState capCw = capital.rotate(Rotation.CLOCKWISE_90);
        helper.assertTrue(capCw.getValue(StoneCapitalBlock.CLOSED.get(Direction.EAST)) && !capCw.getValue(StoneCapitalBlock.CLOSED.get(Direction.NORTH)),
                "a capital's closed side turns with it: " + capCw);
        helper.succeed();
    }

    /**
     * A capital on a standing pillar ends it (the pillar shows its bottom cap only), every tier; a capital beside a
     * lying pillar does not. Two capitals side by side close the sides they share; a stone block closes a side too;
     * taking the neighbour away opens it again.
     */
    static void capitals(GameTestHelper helper) {
        BlockPos low = new BlockPos(2, 1, 2), top = low.above();
        for (int tier = 0; tier < 4; tier++) {
            put(helper, low, pillar(tier).defaultBlockState());
            put(helper, top, capital((tier + 1) % 4).defaultBlockState());
            helper.assertTrue(part(helper, low) == StonePillarBlock.Part.BOTTOM, pillar(tier) + ": a capital on top ends the pillar, got " + part(helper, low));
            helper.setBlock(top, Blocks.AIR);
            helper.assertTrue(part(helper, low) == StonePillarBlock.Part.SINGLE, pillar(tier) + ": capital gone, both caps again");
            clear(helper);
        }
        put(helper, low, pillar(0).defaultBlockState().setValue(AXIS, Direction.Axis.X));
        put(helper, low.east(), capital(0).defaultBlockState());
        helper.assertTrue(part(helper, low) == StonePillarBlock.Part.SINGLE, "a capital at the end of a lying pillar does not join it");
        clear(helper);

        BlockPos a = new BlockPos(1, 2, 2), b = a.east();
        put(helper, a, capital(0).defaultBlockState());
        helper.assertTrue(!closed(helper, a, Direction.EAST) && !closed(helper, a, Direction.NORTH), "a capital alone has every side open");
        put(helper, b, capital(2).defaultBlockState());
        helper.assertTrue(closed(helper, a, Direction.EAST) && closed(helper, b, Direction.WEST), "two capitals side by side close the shared side");
        helper.assertTrue(!closed(helper, a, Direction.WEST) && !closed(helper, b, Direction.EAST), "their outer sides stay open");
        helper.setBlock(a.north(), Blocks.STONE);
        helper.assertTrue(closed(helper, a, Direction.NORTH), "a stone block closes the side");
        helper.setBlock(a.north(), Blocks.OAK_FENCE);
        helper.assertTrue(!closed(helper, a, Direction.NORTH), "a fence is not a full block: the side opens");
        helper.setBlock(b, Blocks.AIR);
        helper.assertTrue(!closed(helper, a, Direction.EAST), "the neighbour gone: the side opens again");
        helper.succeed();
    }

    /**
     * #364, every tier: a base under a standing pillar ends the run at the bottom (the pillar keeps its top cap only),
     * any tier of base; taking it away gives the bottom cap back. A base over a pillar or at the end of a lying pillar
     * does not end it. Base, pillar, pillar, capital: both pillars show no caps, placed bottom up or top down; base,
     * pillar, capital: the one pillar shows none. Bases side by side close the side they share, like capitals, and a
     * closed side turns with the base.
     */
    static void bases(GameTestHelper helper) {
        BlockPos low = new BlockPos(2, 1, 2);
        for (int tier = 0; tier < 4; tier++) {
            String p = pillar(tier) + ": ";
            put(helper, low, base((tier + 1) % 4).defaultBlockState());
            put(helper, low.above(), pillar(tier).defaultBlockState());
            helper.assertTrue(part(helper, low.above()) == StonePillarBlock.Part.TOP, p + "a base under it ends the run at the bottom, got " + part(helper, low.above()));
            put(helper, low.above(2), pillar(tier).defaultBlockState());
            helper.assertTrue(part(helper, low.above()) == StonePillarBlock.Part.MIDDLE && part(helper, low.above(2)) == StonePillarBlock.Part.TOP,
                    p + "a run of two on a base: no bottom cap");
            put(helper, low.above(3), capital(tier).defaultBlockState());
            helper.assertTrue(part(helper, low.above()) == StonePillarBlock.Part.MIDDLE && part(helper, low.above(2)) == StonePillarBlock.Part.MIDDLE,
                    p + "between a base and a capital: no caps, got " + part(helper, low.above()) + " " + part(helper, low.above(2)));
            helper.setBlock(low, Blocks.AIR);
            helper.assertTrue(part(helper, low.above()) == StonePillarBlock.Part.BOTTOM, p + "base gone, the bottom cap is back");
            clear(helper, 5);
            // top down: capital, then pillar under it, then the base under that
            put(helper, low.above(2), capital(tier).defaultBlockState());
            put(helper, low.above(), pillar(tier).defaultBlockState());
            helper.assertTrue(part(helper, low.above()) == StonePillarBlock.Part.BOTTOM, p + "under a capital alone: the bottom cap only");
            put(helper, low, base(tier).defaultBlockState());
            helper.assertTrue(part(helper, low.above()) == StonePillarBlock.Part.MIDDLE, p + "base, pillar, capital: no caps, got " + part(helper, low.above()));
            clear(helper, 5);
            // a base over a pillar does not end it
            put(helper, low, pillar(tier).defaultBlockState());
            put(helper, low.above(), base(tier).defaultBlockState());
            helper.assertTrue(part(helper, low) == StonePillarBlock.Part.SINGLE, p + "a base on top of a pillar does not end it");
            clear(helper, 5);
        }
        put(helper, low, pillar(0).defaultBlockState().setValue(AXIS, Direction.Axis.X));
        put(helper, low.west(), base(0).defaultBlockState());
        helper.assertTrue(part(helper, low) == StonePillarBlock.Part.SINGLE, "a base at the end of a lying pillar does not join it");
        clear(helper, 5);

        BlockPos a = new BlockPos(1, 2, 2), b = a.east();
        put(helper, a, base(0).defaultBlockState());
        helper.assertTrue(!closed(helper, a, Direction.EAST) && !closed(helper, a, Direction.NORTH), "a base alone has every side open");
        put(helper, b, base(3).defaultBlockState());
        helper.assertTrue(closed(helper, a, Direction.EAST) && closed(helper, b, Direction.WEST), "two bases side by side close the shared side");
        helper.assertTrue(!closed(helper, a, Direction.WEST), "the outer side stays open");
        helper.setBlock(b, Blocks.AIR);
        helper.assertTrue(!closed(helper, a, Direction.EAST), "the neighbour gone: the side opens again");
        BlockState turned = base(0).defaultBlockState().setValue(StoneCapitalBlock.CLOSED.get(Direction.NORTH), true).rotate(Rotation.CLOCKWISE_90);
        helper.assertTrue(turned.getValue(StoneCapitalBlock.CLOSED.get(Direction.EAST)) && !turned.getValue(StoneCapitalBlock.CLOSED.get(Direction.NORTH)),
                "a base's closed side turns with it: " + turned);
        helper.succeed();
    }

    private static boolean closed(GameTestHelper helper, BlockPos pos, Direction side) {
        BooleanProperty p = StoneCapitalBlock.CLOSED.get(side);
        return helper.getBlockState(pos).getValue(p);
    }

    /**
     * A wall or fence placed against a pillar (standing and lying), a capital or a base (#364) joins it: vanilla's cobblestone wall and
     * oak fence, a DA stone wall, a Crystal Wall and a Crystal Fence. Every tier.
     */
    static void wallsAndFencesJoin(GameTestHelper helper) {
        BlockPos block = new BlockPos(2, 1, 2), next = block.east();
        for (int tier = 0; tier < 4; tier++) {
            var id = DecoIds.ids(DecoIds.TIERS[tier]);
            List<BlockState> targets = List.of(pillar(tier).defaultBlockState(), pillar(tier).defaultBlockState().setValue(AXIS, Direction.Axis.X),
                    pillar(tier).defaultBlockState().setValue(AXIS, Direction.Axis.Z), capital(tier).defaultBlockState(), base(tier).defaultBlockState());
            List<Block> joiners = List.of(Blocks.COBBLESTONE_WALL, Blocks.OAK_FENCE, Deco.ALL.get(id.get("brick_wall")).get(),
                    Deco.ALL.get(id.get("wall")).get(), Deco.FENCES.get(tier).get());
            for (BlockState target : targets)
                for (Block joiner : joiners) {
                    put(helper, block, target);
                    put(helper, next, joiner.defaultBlockState());
                    BlockState s = helper.getBlockState(next);
                    boolean joined = joiner instanceof WallBlock ? s.getValue(WallBlock.WEST) != WallSide.NONE : s.getValue(CrossCollisionBlock.WEST);
                    helper.assertTrue(joined, joiner + " joins " + target);
                    // placed the other way round: the wall or fence first, then the pillar or capital next to it
                    helper.setBlock(block, Blocks.AIR);
                    BlockState alone = helper.getBlockState(next);
                    boolean open = joiner instanceof WallBlock ? alone.getValue(WallBlock.WEST) == WallSide.NONE : !alone.getValue(CrossCollisionBlock.WEST);
                    helper.assertTrue(open, joiner + " lets go when the block goes");
                    put(helper, block, target);
                    s = helper.getBlockState(next);
                    joined = joiner instanceof WallBlock ? s.getValue(WallBlock.WEST) != WallSide.NONE : s.getValue(CrossCollisionBlock.WEST);
                    helper.assertTrue(joined, joiner + " joins " + target + " placed after it");
                    helper.setBlock(next, Blocks.AIR);
                    helper.setBlock(block, Blocks.AIR);
                }
        }
        helper.succeed();
    }

    /** Breaking each pillar, capital and base (with drops) drops one of it, whatever its part or sides. */
    static void dropThemselves(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1);
        List<Block> blocks = new java.util.ArrayList<>();
        for (int tier = 0; tier < 4; tier++) {
            blocks.add(pillar(tier));
            blocks.add(capital(tier));
            blocks.add(base(tier));
        }
        for (Block b : blocks) {
            put(helper, a, b.defaultBlockState());
            helper.getLevel().destroyBlock(helper.absolutePos(a), true);
            helper.assertTrue(helper.getBlockState(a).isAir(), "broken: " + b);
        }
        helper.runAfterDelay(5, () -> {
            for (Block b : blocks) {
                Item item = b.asItem();
                int count = helper.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
                helper.assertTrue(count == 1, b + ": one dropped, got " + count);
            }
            helper.succeed();
        });
    }
}

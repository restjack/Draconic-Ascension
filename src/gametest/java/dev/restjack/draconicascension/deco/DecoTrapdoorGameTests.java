package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.Map;

/** #349: the Crystal Trapdoors: placing top and bottom half, opening by hand and by redstone, the drop, and old saves. */
public final class DecoTrapdoorGameTests {
    private DecoTrapdoorGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("deco_trapdoor_place_top_and_bottom", DAGameTests.AIR_5x4x5, 40, DecoTrapdoorGameTests::placeTopAndBottom),
                new DAGameTests.Test("deco_trapdoor_hand_and_redstone", DAGameTests.AIR_5x4x5, 60, DecoTrapdoorGameTests::handAndRedstone),
                new DAGameTests.Test("deco_trapdoor_break_drops_one", DAGameTests.AIR_5x4x5, 40, DecoTrapdoorGameTests::breakDropsOne),
                new DAGameTests.Test("deco_trapdoor_old_saves_unaffected", DAGameTests.AIR_5x4x5, 40, DecoTrapdoorGameTests::oldSaves));
    }

    /** Four spots apart from each other (no redstone block touches two), one per tier. */
    private static final List<BlockPos> SPOTS = List.of(new BlockPos(0, 1, 0), new BlockPos(4, 1, 0), new BlockPos(0, 1, 4), new BlockPos(4, 1, 4));

    private static TrapDoorBlock trapdoor(int tier) {
        return Deco.TRAPDOORS.get(tier).get();
    }

    private static boolean open(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(TrapDoorBlock.OPEN);
    }

    /**
     * A player places a trapdoor with its item by clicking {@code face} of the block at {@code on}, at height {@code y}
     * (0 to 1) of that face: it lands on the block next to that face.
     */
    private static void place(GameTestHelper helper, FakePlayer p, int tier, BlockPos on, Direction face, double y) {
        ItemStack stack = new ItemStack(trapdoor(tier));
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos abs = helper.absolutePos(on);
        Vec3 hit = Vec3.atCenterOf(abs).add(face.getStepX() * 0.5, face.getStepY() * 0.5 + (face.getAxis().isHorizontal() ? y - 0.5 : 0), face.getStepZ() * 0.5);
        stack.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, abs, false)));
    }

    /**
     * Every tier: on a floor it is the bottom half, under a ceiling the top half. On a wall the half follows where the
     * wall was clicked (high: top, low: bottom) and it faces away from the wall. Placed shut.
     */
    static void placeTopAndBottom(GameTestHelper helper) {
        FakePlayer p = DecoGameTests.fake(helper, "trapdoor");
        for (int tier = 0; tier < 4; tier++) {
            BlockPos floor = new BlockPos(tier, 0, 0), ceiling = new BlockPos(tier, 3, 2);
            helper.setBlock(floor, Blocks.STONE);
            helper.setBlock(ceiling, Blocks.STONE);
            place(helper, p, tier, floor, Direction.UP, 0.5);
            place(helper, p, tier, ceiling, Direction.DOWN, 0.5);
            BlockState low = helper.getBlockState(floor.above()), high = helper.getBlockState(ceiling.below());
            helper.assertTrue(low.is(trapdoor(tier)) && low.getValue(TrapDoorBlock.HALF) == Half.BOTTOM, "tier " + tier + ": on a floor, the bottom half: " + low);
            helper.assertTrue(high.is(trapdoor(tier)) && high.getValue(TrapDoorBlock.HALF) == Half.TOP, "tier " + tier + ": under a ceiling, the top half: " + high);
            helper.assertTrue(!low.getValue(TrapDoorBlock.OPEN) && !high.getValue(TrapDoorBlock.OPEN), "tier " + tier + ": placed shut");
        }
        BlockPos wallHigh = new BlockPos(4, 1, 4), wallLow = new BlockPos(4, 2, 4);
        helper.setBlock(wallHigh, Blocks.STONE);
        helper.setBlock(wallLow, Blocks.STONE);
        place(helper, p, 2, wallHigh, Direction.NORTH, 0.75);
        place(helper, p, 2, wallLow, Direction.NORTH, 0.25);
        BlockState a = helper.getBlockState(wallHigh.north()), b = helper.getBlockState(wallLow.north());
        helper.assertTrue(a.is(trapdoor(2)) && a.getValue(TrapDoorBlock.HALF) == Half.TOP && a.getValue(TrapDoorBlock.FACING) == Direction.NORTH,
                "a wall clicked high: the top half, facing away from the wall: " + a);
        helper.assertTrue(b.is(trapdoor(2)) && b.getValue(TrapDoorBlock.HALF) == Half.BOTTOM && b.getValue(TrapDoorBlock.FACING) == Direction.NORTH,
                "a wall clicked low: the bottom half, facing away from the wall: " + b);
        helper.succeed();
    }

    /**
     * Every tier, top and bottom half: a hand opens and shuts it (mobs and wind charges don't: the block set says "not by
     * hand", like iron), and a redstone signal opens it and shuts it again when it goes.
     */
    static void handAndRedstone(GameTestHelper helper) {
        helper.assertTrue(!CrystalOpenings.BLOCK_SET.canOpenByHand() && !CrystalOpenings.BLOCK_SET.canOpenByWindCharge(),
                "an iron trapdoor to mobs and wind charges");
        for (int tier = 0; tier < 4; tier++)
            helper.setBlock(SPOTS.get(tier), trapdoor(tier).defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.EAST)
                    .setValue(TrapDoorBlock.HALF, tier % 2 == 0 ? Half.BOTTOM : Half.TOP));
        FakePlayer p = DecoGameTests.fake(helper, "trapdoor");
        for (BlockPos pos : SPOTS) {
            DecoGameTests.click(helper, p, pos, false);
            helper.assertTrue(open(helper, pos), "a hand opens it: " + helper.getBlockState(pos));
            DecoGameTests.click(helper, p, pos, false);
            helper.assertTrue(!open(helper, pos), "a hand shuts it: " + helper.getBlockState(pos));
        }
        helper.startSequence()
                .thenExecute(() -> SPOTS.forEach(pos -> helper.setBlock(power(pos), Blocks.REDSTONE_BLOCK)))
                .thenWaitUntil(() -> SPOTS.forEach(pos -> helper.assertTrue(open(helper, pos)
                        && helper.getBlockState(pos).getValue(TrapDoorBlock.POWERED), "a signal opens it: " + pos)))
                .thenExecute(() -> SPOTS.forEach(pos -> helper.setBlock(power(pos), Blocks.AIR)))
                .thenWaitUntil(() -> SPOTS.forEach(pos -> helper.assertTrue(!open(helper, pos), "no signal shuts it: " + pos)))
                .thenSucceed();
    }

    /** The redstone block spot next to {@code pos}, inside the test area, touching no other trapdoor. */
    private static BlockPos power(BlockPos pos) {
        return pos.getZ() == 0 ? pos.south() : pos.north();
    }

    /** Breaking a trapdoor (with drops, as a player in survival), top or bottom half, drops one trapdoor. */
    static void breakDropsOne(GameTestHelper helper) {
        for (int tier = 0; tier < 4; tier++) {
            helper.setBlock(SPOTS.get(tier), trapdoor(tier).defaultBlockState().setValue(TrapDoorBlock.HALF, tier % 2 == 0 ? Half.BOTTOM : Half.TOP)
                    .setValue(TrapDoorBlock.OPEN, tier >= 2));
            helper.getLevel().destroyBlock(helper.absolutePos(SPOTS.get(tier)), true);
            helper.assertTrue(helper.getBlockState(SPOTS.get(tier)).isAir(), "broken: " + SPOTS.get(tier));
        }
        helper.runAfterDelay(5, () -> {
            for (int tier = 0; tier < 4; tier++) {
                Item item = trapdoor(tier).asItem();
                int count = helper.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
                helper.assertTrue(count == 1, "tier " + tier + ": one trapdoor dropped, got " + count);
            }
            helper.succeed();
        });
    }

    /**
     * Old saves: the deco blocks saved before #349 load as they were (the trapdoors only add new ids), and a trapdoor
     * saved with its properties loads with every one.
     */
    static void oldSaves(GameTestHelper helper) {
        BlockState door = load("draconicascension:drake_crystal_door",
                Map.of("facing", "south", "half", "lower", "hinge", "left", "open", "true", "powered", "false"));
        helper.assertTrue(door.is(Deco.DOORS.get(0).get()) && door.getValue(DoorBlock.OPEN) && door.getValue(DoorBlock.FACING) == Direction.SOUTH,
                "a saved door loads as it was");
        BlockState gate = load("draconicascension:chaotic_crystal_fence_gate",
                Map.of("facing", "north", "in_wall", "false", "open", "false", "powered", "false", "up", "false", "down", "false"));
        helper.assertTrue(gate.is(Deco.GATES.get(3).get()) && !gate.getValue(CrystalGateBlock.OPEN), "a saved gate loads as it was");
        for (String t : DecoIds.TIERS)
            for (var e : DecoIds.ids(t).entrySet())
                helper.assertTrue(Deco.ALL.containsKey(e.getValue()), "every deco id is still registered: " + e.getValue());
        BlockState trap = load("draconicascension:wyvern_crystal_trapdoor",
                Map.of("facing", "west", "half", "top", "open", "true", "powered", "true", "waterlogged", "true"));
        helper.assertTrue(trap.is(trapdoor(1)) && trap.getValue(TrapDoorBlock.FACING) == Direction.WEST && trap.getValue(TrapDoorBlock.HALF) == Half.TOP
                && trap.getValue(TrapDoorBlock.OPEN) && trap.getValue(TrapDoorBlock.POWERED) && trap.getValue(TrapDoorBlock.WATERLOGGED),
                "a saved trapdoor loads with its properties: " + trap);
        helper.succeed();
    }

    private static BlockState load(String name, Map<String, String> properties) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", name);
        CompoundTag props = new CompoundTag();
        properties.forEach(props::putString);
        tag.put("Properties", props);
        return BlockState.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }
}

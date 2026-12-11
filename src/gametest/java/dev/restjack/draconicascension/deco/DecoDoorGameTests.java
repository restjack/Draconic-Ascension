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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.Map;

/** #298: the Crystal Doors: placing, opening by hand and by redstone, the drop, and old saves; #362: double doors. */
public final class DecoDoorGameTests {
    private DecoDoorGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("deco_door_place_makes_both_halves", DAGameTests.AIR_5x4x5, 40, DecoDoorGameTests::placeBothHalves),
                new DAGameTests.Test("deco_door_hand_and_redstone_move_both_halves", DAGameTests.AIR_5x4x5, 60, DecoDoorGameTests::handAndRedstone),
                new DAGameTests.Test("deco_door_break_drops_one_door", DAGameTests.AIR_5x4x5, 40, DecoDoorGameTests::breakDropsOne),
                new DAGameTests.Test("deco_door_old_saves_unaffected", DAGameTests.AIR_5x4x5, 40, DecoDoorGameTests::oldSaves),
                new DAGameTests.Test("deco_door_double_by_hand", DAGameTests.AIR_5x4x5, 40, DecoDoorGameTests::doubleByHand),
                new DAGameTests.Test("deco_door_double_by_redstone", DAGameTests.AIR_5x4x5, 100, DecoDoorGameTests::doubleByRedstone),
                new DAGameTests.Test("deco_door_double_needs_a_true_partner", DAGameTests.AIR_5x4x5, 40, DecoDoorGameTests::singles));
    }

    /** Sets a closed door (both halves, as placing does) on stone at {@code low}. */
    private static void door(GameTestHelper helper, BlockPos low, int tier, Direction facing) {
        door(helper, low, Deco.DOORS.get(tier).get().defaultBlockState(), facing, DoorHingeSide.LEFT);
    }

    /** Sets a closed door of {@code base}'s block (both halves) with {@code facing} and {@code hinge} on stone at {@code low}. */
    private static void door(GameTestHelper helper, BlockPos low, BlockState base, Direction facing, DoorHingeSide hinge) {
        helper.setBlock(low.below(), Blocks.STONE);
        BlockState s = base.setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HINGE, hinge);
        helper.setBlock(low, s.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(low.above(), s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private static boolean open(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(DoorBlock.OPEN);
    }

    /** True when both halves of the door at {@code low} are {@code open}. */
    private static boolean whole(GameTestHelper helper, BlockPos low, boolean open) {
        return open(helper, low) == open && open(helper, low.above()) == open;
    }

    /**
     * #362: a double door facing north at {@code a} (left hinge) and {@code a.east()} (right hinge), so each is on the
     * other's side away from its hinge.
     */
    private static void doubleDoor(GameTestHelper helper, BlockPos a, int tier) {
        BlockState base = Deco.DOORS.get(tier).get().defaultBlockState();
        door(helper, a, base, Direction.NORTH, DoorHingeSide.LEFT);
        door(helper, a.east(), base, Direction.NORTH, DoorHingeSide.RIGHT);
    }

    /** #362: using either door, at either half, opens and closes both doors, all four halves. */
    static void doubleByHand(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 2), b = a.east();
        doubleDoor(helper, a, 0);
        helper.assertTrue(CrystalDoorBlock.partner(helper.getLevel(), helper.absolutePos(a), helper.getBlockState(a)) != null,
                "the left-hinged door finds its partner");
        FakePlayer p = DecoGameTests.fake(helper, "door");
        DecoGameTests.click(helper, p, a, false);
        helper.assertTrue(whole(helper, a, true) && whole(helper, b, true), "using one door opens both, both halves");
        DecoGameTests.click(helper, p, b.above(), false);
        helper.assertTrue(whole(helper, a, false) && whole(helper, b, false), "using the other door's upper half closes both");
        DecoGameTests.click(helper, p, a.above(), false);
        helper.assertTrue(whole(helper, a, true) && whole(helper, b, true), "the upper half of the first door opens both");
        DecoGameTests.click(helper, p, b, false);
        helper.assertTrue(whole(helper, a, false) && whole(helper, b, false), "the lower half of the second door closes both");
        helper.succeed();
    }

    /**
     * #362: a signal at either door moves both. Picked rule: the pair stays open while either door gets a signal and
     * closes when the last one stops.
     */
    static void doubleByRedstone(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 2), b = a.east(), atA = a.west(), atB = b.east().above();
        doubleDoor(helper, a, 1);
        helper.startSequence()
                .thenExecute(() -> helper.setBlock(atA, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> helper.assertTrue(whole(helper, a, true) && whole(helper, b, true), "a signal at one door opens both"))
                .thenExecute(() -> helper.setBlock(atA, Blocks.AIR))
                .thenWaitUntil(() -> helper.assertTrue(whole(helper, a, false) && whole(helper, b, false), "no signal closes both"))
                .thenExecute(() -> helper.setBlock(atB, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> helper.assertTrue(whole(helper, a, true) && whole(helper, b, true), "a signal at the other door's upper half opens both"))
                .thenExecute(() -> helper.setBlock(atA, Blocks.REDSTONE_BLOCK))
                .thenIdle(2)
                .thenExecute(() -> helper.setBlock(atB, Blocks.AIR))
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(whole(helper, a, true) && whole(helper, b, true), "still open while one door has a signal"))
                .thenExecute(() -> helper.setBlock(atA, Blocks.AIR))
                .thenWaitUntil(() -> helper.assertTrue(whole(helper, a, false) && whole(helper, b, false), "the last signal stopping closes both"))
                .thenSucceed();
    }

    /**
     * #362: a door stays single next to a door with the same hinge, another facing, or a vanilla door with the mirrored
     * hinge: using it moves only itself, and so does a signal.
     */
    static void singles(GameTestHelper helper) {
        BlockState crystal = Deco.DOORS.get(2).get().defaultBlockState();
        BlockPos same = new BlockPos(0, 1, 0), turned = new BlockPos(0, 1, 2), vanilla = new BlockPos(2, 1, 4);
        door(helper, same, crystal, Direction.NORTH, DoorHingeSide.LEFT);
        door(helper, same.east(), crystal, Direction.NORTH, DoorHingeSide.LEFT);
        door(helper, turned, crystal, Direction.NORTH, DoorHingeSide.LEFT);
        door(helper, turned.east(), crystal, Direction.SOUTH, DoorHingeSide.RIGHT);
        door(helper, vanilla, crystal, Direction.NORTH, DoorHingeSide.LEFT);
        door(helper, vanilla.east(), Blocks.IRON_DOOR.defaultBlockState(), Direction.NORTH, DoorHingeSide.RIGHT);
        FakePlayer p = DecoGameTests.fake(helper, "door");
        for (BlockPos d : List.of(same, turned, vanilla)) {
            helper.assertTrue(CrystalDoorBlock.partner(helper.getLevel(), helper.absolutePos(d), helper.getBlockState(d)) == null,
                    "no partner at " + d);
            DecoGameTests.click(helper, p, d, false);
            helper.assertTrue(whole(helper, d, true) && whole(helper, d.east(), false), "only the used door opens at " + d);
        }
        DecoGameTests.click(helper, p, same.east(), false);
        helper.assertTrue(whole(helper, same.east(), true) && whole(helper, same, true), "the same-hinge neighbour opens alone");
        DecoGameTests.click(helper, p, same.east(), false);
        helper.assertTrue(whole(helper, same.east(), false) && whole(helper, same, true), "and closes alone");
        DecoGameTests.click(helper, p, vanilla, false);
        helper.assertTrue(whole(helper, vanilla, false), "closed again before the signal");
        BlockPos power = vanilla.west();
        helper.startSequence()
                .thenExecute(() -> helper.setBlock(power, Blocks.REDSTONE_BLOCK))
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(whole(helper, vanilla, true) && whole(helper, vanilla.east(), false),
                        "a signal at the crystal door leaves the iron door shut"))
                .thenSucceed();
    }

    /** A player places a door with its item: the lower half where clicked, the upper half on it, same facing. */
    static void placeBothHalves(GameTestHelper helper) {
        BlockPos floor = new BlockPos(2, 0, 2), low = floor.above(), high = low.above();
        helper.setBlock(floor, Blocks.STONE);
        FakePlayer p = DecoGameTests.fake(helper, "door");
        ItemStack stack = new ItemStack(Deco.DOORS.get(2).get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.placeAt(p, stack, floor, Direction.UP);
        BlockState a = helper.getBlockState(low), b = helper.getBlockState(high);
        helper.assertTrue(a.is(Deco.DOORS.get(2).get()) && a.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER, "the lower half is placed: " + a);
        helper.assertTrue(b.is(Deco.DOORS.get(2).get()) && b.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER, "the upper half is placed: " + b);
        helper.assertTrue(a.getValue(DoorBlock.FACING) == b.getValue(DoorBlock.FACING) && a.getValue(DoorBlock.HINGE) == b.getValue(DoorBlock.HINGE),
                "both halves face and hinge the same way");
        helper.assertTrue(!a.getValue(DoorBlock.OPEN) && !b.getValue(DoorBlock.OPEN), "placed closed");
        helper.succeed();
    }

    /**
     * Using either half opens and closes both, and so does a redstone signal at the lower half (on, then off). A door is
     * not opened by hand under vanilla's rule (its block set says no, so mobs leave it alone): the door does it itself.
     */
    static void handAndRedstone(GameTestHelper helper) {
        BlockPos low = new BlockPos(2, 1, 2), high = low.above(), power = low.west();
        door(helper, low, 0, Direction.NORTH);
        helper.assertTrue(!CrystalOpenings.BLOCK_SET.canOpenByHand(), "mobs treat it as an iron door");
        helper.assertTrue(!DoorBlock.isWoodenDoor(helper.getBlockState(low)), "not a wooden door to villagers or zombies");
        FakePlayer p = DecoGameTests.fake(helper, "door");
        DecoGameTests.click(helper, p, low, false);
        helper.assertTrue(open(helper, low) && open(helper, high), "using the lower half opens both halves");
        DecoGameTests.click(helper, p, high, false);
        helper.assertTrue(!open(helper, low) && !open(helper, high), "using the upper half closes both halves");
        helper.startSequence()
                .thenExecute(() -> helper.setBlock(power, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> helper.assertTrue(open(helper, low) && open(helper, high), "a signal opens both halves"))
                .thenExecute(() -> helper.setBlock(power, Blocks.AIR))
                .thenWaitUntil(() -> helper.assertTrue(!open(helper, low) && !open(helper, high), "no signal closes both halves"))
                .thenExecute(() -> helper.setBlock(high.east(), Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> helper.assertTrue(open(helper, low) && open(helper, high), "a signal at the upper half opens both too"))
                .thenSucceed();
    }

    /** Breaking either half (with drops, as a player in survival) drops one door and removes both halves. */
    static void breakDropsOne(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 3);
        door(helper, a, 1, Direction.SOUTH);
        door(helper, b, 1, Direction.EAST);
        helper.getLevel().destroyBlock(helper.absolutePos(a), true); // the lower half
        helper.getLevel().destroyBlock(helper.absolutePos(b.above()), true); // the upper half
        for (BlockPos p : List.of(a, a.above(), b, b.above()))
            helper.assertTrue(helper.getBlockState(p).isAir(), "both halves are gone: " + p);
        Item door = Deco.DOORS.get(1).get().asItem();
        helper.runAfterDelay(5, () -> {
            int count = helper.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem).filter(s -> s.is(door)).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(count == 2, "one door per broken door (two doors broken), got " + count);
            helper.succeed();
        });
    }

    /**
     * Old saves: the deco blocks saved before #298 load as they were (the doors only add new ids), and a door saved
     * with its halves loads with every property.
     */
    static void oldSaves(GameTestHelper helper) {
        BlockState gate = load("draconicascension:wyvern_crystal_fence_gate",
                Map.of("facing", "east", "in_wall", "false", "open", "true", "powered", "false", "up", "true", "down", "false"));
        helper.assertTrue(gate.is(Deco.GATES.get(1).get()) && gate.getValue(CrystalGateBlock.OPEN) && gate.getValue(CrystalGateBlock.UP),
                "a saved gate loads as it was");
        BlockState fence = load("draconicascension:drake_crystal_fence", Map.of("north", "true", "east", "false", "south", "true",
                "west", "false", "waterlogged", "false"));
        helper.assertTrue(fence.is(Deco.ALL.get("drake_crystal_fence").get()), "a saved fence loads as it was");
        for (String t : DecoIds.TIERS)
            for (var e : DecoIds.ids(t).entrySet())
                helper.assertTrue(Deco.ALL.containsKey(e.getValue()), "every deco id is still registered: " + e.getValue());
        BlockState door = load("draconicascension:chaotic_crystal_door",
                Map.of("facing", "west", "half", "upper", "hinge", "right", "open", "true", "powered", "false"));
        helper.assertTrue(door.is(Deco.DOORS.get(3).get()) && door.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER
                && door.getValue(DoorBlock.HINGE) == DoorHingeSide.RIGHT && door.getValue(DoorBlock.OPEN)
                && door.getValue(DoorBlock.FACING) == Direction.WEST, "a saved door half loads with its properties");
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

package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;

/**
 * #372: the Dragon Busts and Dragon Heads. A bust looks back at the player who places it; a head clicked onto the side
 * of a block hangs there facing out, and on a floor looks back at the player; the hit box turns with the facing. On a
 * Trophy Pedestal a bust is put on like any item and faces the player who put it there, saved with the pedestal (an old
 * pedestal save loads facing north). Both drop themselves.
 * <p>
 * #377: a signal opens the jaw at once and it keeps opening and shutting; no signal shuts it and it stays shut (on the
 * floor, on a wall, and placed next to a signal). A Trophy Pedestal keeps its own signal for a seated statue's jaw.
 */
public final class DecoStatueGameTests {
    private DecoStatueGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("deco_statue_placing_faces", DAGameTests.AIR_5x4x5, 40, DecoStatueGameTests::placing),
                new DAGameTests.Test("deco_statue_on_pedestal_faces_player", DAGameTests.AIR_5x4x5, 40, DecoStatueGameTests::onPedestal),
                new DAGameTests.Test("deco_statue_drops_itself", DAGameTests.AIR_5x4x5, 40, DecoStatueGameTests::drops),
                new DAGameTests.Test("deco_statue_jaw_moves_on_redstone", DAGameTests.AIR_5x4x5, 200, DecoStatueGameTests::jaw),
                new DAGameTests.Test("deco_statue_wall_head_jaw_and_placing_powered", DAGameTests.AIR_5x4x5, 200, DecoStatueGameTests::wallJaw),
                new DAGameTests.Test("deco_statue_pedestal_signal", DAGameTests.AIR_5x4x5, 100, DecoStatueGameTests::pedestalSignal));
    }

    private static Block block(String id) {
        return Deco.ALL.get(id).get();
    }

    private static Direction facing(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(HorizontalDirectionalBlock.FACING);
    }

    /** A player looking {@code look} (yaw: south 0, west 90, north 180, east 270). */
    private static FakePlayer looking(GameTestHelper helper, Direction look) {
        FakePlayer p = DecoGameTests.fake(helper, "statue");
        p.setYRot(look.toYRot());
        p.setYHeadRot(look.toYRot());
        return p;
    }

    static void placing(GameTestHelper helper) {
        helper.assertValueEqual(Deco.STATUES.size(), 8, "a bust and a head per tier");
        // a bust on the floor, placed by a player looking south: it faces north, at them
        FakePlayer p = looking(helper, Direction.SOUTH);
        ItemStack bust = new ItemStack(block("wyvern_dragon_bust"));
        p.setItemInHand(InteractionHand.MAIN_HAND, bust);
        helper.placeAt(p, bust, new BlockPos(1, 0, 1), Direction.UP);
        helper.assertTrue(facing(helper, new BlockPos(1, 1, 1)) == Direction.NORTH, "the bust looks back at the player");
        // a head clicked onto the east side of a stone block hangs there facing east, whichever way the player looks
        helper.setBlock(new BlockPos(2, 1, 3), Blocks.STONE);
        ItemStack head = new ItemStack(block("chaotic_dragon_head"));
        p.setItemInHand(InteractionHand.MAIN_HAND, head);
        helper.placeAt(p, head, new BlockPos(2, 1, 3), Direction.EAST);
        helper.assertTrue(helper.getBlockState(new BlockPos(3, 1, 3)).getBlock() == block("chaotic_dragon_head"), "the head is placed");
        helper.assertTrue(facing(helper, new BlockPos(3, 1, 3)) == Direction.EAST, "the head faces out from the block it hangs on");
        // a head on the floor looks back at the player (looking west here: it faces east)
        FakePlayer w = looking(helper, Direction.WEST);
        ItemStack floorHead = new ItemStack(block("drake_dragon_head"));
        w.setItemInHand(InteractionHand.MAIN_HAND, floorHead);
        helper.placeAt(w, floorHead, new BlockPos(0, 0, 3), Direction.UP);
        helper.assertTrue(facing(helper, new BlockPos(0, 1, 3)) == Direction.EAST, "a head on the floor faces the player");
        // the hit box turns with the facing: the wall head's plaque is against the block it hangs on (its west side)
        var shape = helper.getBlockState(new BlockPos(3, 1, 3)).getShape(helper.getLevel(), helper.absolutePos(new BlockPos(3, 1, 3)),
                CollisionContext.empty());
        helper.assertTrue(!shape.isEmpty() && shape.bounds().minX == 0, "the head's box touches the block it hangs on: " + shape.bounds());
        helper.succeed();
    }

    static void onPedestal(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, Deco.PEDESTALS.get(2).get());
        TrophyPedestalTile tile = helper.getBlockEntity(pos, TrophyPedestalTile.class);
        helper.assertValueEqual(tile.face(), TrophyPedestalRules.FACE_DEFAULT, "a new pedestal faces north");
        FakePlayer p = looking(helper, Direction.NORTH);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block("draconic_dragon_bust"), 2));
        DecoGameTests.click(helper, p, pos, false);
        helper.assertTrue(tile.item().is(block("draconic_dragon_bust").asItem()) && tile.item().getCount() == 1, "one bust put on");
        helper.assertValueEqual(tile.face(), Direction.SOUTH.get2DDataValue(), "it faces the player (who looks north)");
        var regs = helper.getLevel().registryAccess();
        CompoundTag saved = tile.saveCustomOnly(regs);
        helper.assertValueEqual(saved.getIntOr(TrophyPedestalRules.FACE_KEY, -1), Direction.SOUTH.get2DDataValue(), "the facing is saved");
        // the same pedestal loaded again keeps it; an old save (no face key) loads facing north
        tile.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, regs, saved));
        helper.assertValueEqual(tile.face(), Direction.SOUTH.get2DDataValue(), "loaded again: still south");
        CompoundTag old = new CompoundTag();
        old.store("item", ItemStack.CODEC, RegistryOps.create(NbtOps.INSTANCE, regs), new ItemStack(block("drake_dragon_head")));
        tile.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, regs, old));
        helper.assertValueEqual(tile.face(), TrophyPedestalRules.FACE_DEFAULT, "an old save faces north");
        helper.assertTrue(tile.item().is(block("drake_dragon_head").asItem()), "and keeps its item");
        // taking it back gives the bust to the player as any item
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        DecoGameTests.click(helper, p, pos, false);
        helper.assertTrue(tile.item().isEmpty(), "taken back");
        helper.succeed();
    }

    static void drops(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2);
        for (var holder : Deco.STATUES) {
            Block b = holder.get();
            helper.setBlock(at, b);
            List<ItemStack> drops = Block.getDrops(helper.getBlockState(at), helper.getLevel(), helper.absolutePos(at), null);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(b.asItem()) && drops.getFirst().getCount() == 1, b + " drops itself: " + drops);
        }
        helper.succeed();
    }

    private static boolean open(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(DragonStatueBlock.OPEN);
    }

    private static boolean powered(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(DragonStatueBlock.POWERED);
    }

    /** #377: a bust on the floor: the signal opens the jaw, it opens and shuts while powered, and shuts for good without. */
    static void jaw(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 1, 2), signal = at.east();
        helper.setBlock(at, block("draconic_dragon_bust"));
        helper.assertTrue(!open(helper, at) && !powered(helper, at), "no signal: shut");
        int[] bites = {0};
        helper.startSequence()
                .thenIdle(2 * DragonStatueRules.JAW_TICKS)
                .thenExecute(() -> helper.assertTrue(!open(helper, at), "no signal: still shut, nothing ticks"))
                .thenExecute(() -> helper.setBlock(signal, Blocks.REDSTONE_BLOCK))
                .thenExecute(() -> helper.assertTrue(powered(helper, at) && open(helper, at), "the signal opens the jaw at once"))
                .thenWaitUntil(() -> helper.assertTrue(!open(helper, at), "then it shuts"))
                .thenWaitUntil(() -> helper.assertTrue(open(helper, at), "and opens again while the signal stays"))
                .thenWaitUntil(() -> helper.assertTrue(!open(helper, at), "and shuts again"))
                .thenExecute(() -> helper.setBlock(signal, Blocks.AIR))
                .thenExecute(() -> helper.assertTrue(!powered(helper, at) && !open(helper, at), "no signal: shut at once"))
                .thenExecute(() -> {
                    helper.setBlock(signal, Blocks.REDSTONE_BLOCK); // on, then off in the same tick: no stray bite later
                    helper.setBlock(signal, Blocks.AIR);
                })
                .thenExecuteFor(3 * DragonStatueRules.JAW_TICKS, () -> {
                    if (open(helper, at)) bites[0]++;
                })
                .thenExecute(() -> helper.assertValueEqual(bites[0], 0, "without a signal the jaw stays shut"))
                .thenSucceed();
    }

    /** #377: a head hung on a block with a signal on it bites; a bust placed next to a signal starts at once. */
    static void wallJaw(GameTestHelper helper) {
        BlockPos wall = new BlockPos(2, 1, 3), head = wall.east(), bustAt = new BlockPos(1, 1, 1);
        helper.setBlock(wall, Blocks.STONE);
        FakePlayer p = looking(helper, Direction.WEST);
        ItemStack h = new ItemStack(block("wyvern_dragon_head"));
        p.setItemInHand(InteractionHand.MAIN_HAND, h);
        helper.placeAt(p, h, wall, Direction.EAST);
        helper.assertTrue(!open(helper, head), "hung with no signal: shut");
        // a bust placed next to a redstone block starts biting without any neighbour change
        helper.setBlock(bustAt.north(), Blocks.REDSTONE_BLOCK);
        ItemStack b = new ItemStack(block("drake_dragon_bust"));
        p.setItemInHand(InteractionHand.MAIN_HAND, b);
        helper.placeAt(p, b, bustAt.below(), Direction.UP);
        helper.assertTrue(powered(helper, bustAt) && open(helper, bustAt), "placed next to a signal: open at once");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(!open(helper, bustAt), "and it shuts after a moment"))
                .thenWaitUntil(() -> helper.assertTrue(open(helper, bustAt), "and bites again"))
                .thenExecute(() -> helper.setBlock(head.below(), Blocks.REDSTONE_BLOCK))
                .thenExecute(() -> helper.assertTrue(powered(helper, head) && open(helper, head), "the wall head's signal opens its jaw"))
                .thenWaitUntil(() -> helper.assertTrue(!open(helper, head), "then shuts"))
                .thenWaitUntil(() -> helper.assertTrue(open(helper, head), "and opens again"))
                .thenExecute(() -> helper.setBlock(head.below(), Blocks.AIR))
                .thenExecute(() -> helper.assertTrue(!open(helper, head) && !powered(helper, head), "no signal: shut"))
                .thenSucceed();
    }

    /** #377: the pedestal keeps its own signal (a seated statue's jaw follows it on the client); old saves load unpowered. */
    static void pedestalSignal(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2), signal = pos.west();
        helper.setBlock(pos, Deco.PEDESTALS.get(1).get());
        helper.assertTrue(!helper.getBlockState(pos).getValue(TrophyPedestalBlock.POWERED), "a new pedestal: no signal");
        FakePlayer p = looking(helper, Direction.NORTH);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block("chaotic_dragon_head")));
        DecoGameTests.click(helper, p, pos, false);
        TrophyPedestalTile tile = helper.getBlockEntity(pos, TrophyPedestalTile.class);
        helper.assertTrue(TrophyPedestalBlock.seatsStatue(tile.item()), "the head sits on the plate");
        helper.setBlock(signal, Blocks.REDSTONE_BLOCK);
        helper.assertTrue(helper.getBlockState(pos).getValue(TrophyPedestalBlock.POWERED), "the signal is kept on the pedestal");
        helper.assertTrue(tile.item().is(block("chaotic_dragon_head").asItem()), "the head stays on");
        helper.setBlock(signal, Blocks.AIR);
        helper.assertTrue(!helper.getBlockState(pos).getValue(TrophyPedestalBlock.POWERED), "and dropped when it goes");
        helper.assertTrue(!TrophyPedestalBlock.seatsStatue(new ItemStack(Blocks.STONE)), "other items still float");
        helper.succeed();
    }
}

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
 */
public final class DecoStatueGameTests {
    private DecoStatueGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("deco_statue_placing_faces", DAGameTests.AIR_5x4x5, 40, DecoStatueGameTests::placing),
                new DAGameTests.Test("deco_statue_on_pedestal_faces_player", DAGameTests.AIR_5x4x5, 40, DecoStatueGameTests::onPedestal),
                new DAGameTests.Test("deco_statue_drops_itself", DAGameTests.AIR_5x4x5, 40, DecoStatueGameTests::drops));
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
}

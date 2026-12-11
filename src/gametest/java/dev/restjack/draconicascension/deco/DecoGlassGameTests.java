package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * #371: Crystal Glass joins the very same glass into one framed group (a window shows one outer frame), plain and tinted
 * never mix, nor do tiers; the concave block of an L gets the frame's inside corner; faces between two of the same
 * glass are not drawn; the tinted one stops light; both drop themselves.
 * #378: Clear Crystal Glass joins only itself too (not the plain or tinted glass), lets light through and drops itself.
 */
public final class DecoGlassGameTests {
    private DecoGlassGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("deco_glass_window_one_frame", DAGameTests.AIR_5x4x5, 40, DecoGlassGameTests::window),
                new DAGameTests.Test("deco_glass_inside_corner_of_l", DAGameTests.AIR_5x4x5, 40, DecoGlassGameTests::insideCorner),
                new DAGameTests.Test("deco_glass_culls_light_and_drops", DAGameTests.AIR_5x4x5, 40, DecoGlassGameTests::glassLike),
                new DAGameTests.Test("deco_glass_clear_joins_only_itself", DAGameTests.AIR_5x4x5, 40, DecoGlassGameTests::clear)); // #378
    }

    private static Block block(String id) {
        return Deco.ALL.get(id).get();
    }

    /** The joined sides of the block at {@code pos}, as "down up ..." (Direction order). */
    private static String sides(GameTestHelper helper, BlockPos pos) {
        BlockState s = helper.getBlockState(pos);
        StringBuilder out = new StringBuilder();
        for (Direction d : Direction.values())
            if (s.getValue(JoinSides.PROPS.get(d))) out.append(out.isEmpty() ? "" : " ").append(d.getSerializedName());
        return out.toString();
    }

    private static void expect(GameTestHelper helper, BlockPos pos, String want, String what) {
        String got = sides(helper, pos);
        helper.assertTrue(got.equals(want), what + ": joined sides '" + got + "', want '" + want + "'");
    }

    /**
     * A 3 x 3 window of Drake glass: the middle joins on its four sides in the wall, the corners on two, the edges on
     * three, so the frame runs round the outside only. Tinted Drake glass and Wyvern glass beside it stay apart;
     * breaking the middle opens the group again.
     */
    static void window(GameTestHelper helper) {
        Block glass = block("drake_crystal_glass");
        helper.assertTrue(JoinSides.single(glass.defaultBlockState()) == glass.defaultBlockState(), "the default state is a lone block");
        for (int x = 0; x < 3; x++)
            for (int y = 1; y < 4; y++) helper.setBlock(new BlockPos(x, y, 2), glass);
        helper.setBlock(new BlockPos(3, 2, 2), block("drake_tinted_crystal_glass"));
        helper.setBlock(new BlockPos(1, 2, 3), block("wyvern_crystal_glass"));
        expect(helper, new BlockPos(1, 2, 2), "down up west east", "middle");
        expect(helper, new BlockPos(0, 1, 2), "up east", "bottom west corner");
        expect(helper, new BlockPos(2, 3, 2), "down west", "top east corner");
        expect(helper, new BlockPos(1, 3, 2), "down west east", "top edge");
        expect(helper, new BlockPos(2, 2, 2), "down up west", "east edge (tinted glass east of it does not join)");
        expect(helper, new BlockPos(3, 2, 2), "", "the tinted glass");
        expect(helper, new BlockPos(1, 2, 3), "", "the Wyvern glass");
        BlockState middle = helper.getBlockState(new BlockPos(1, 2, 2));
        for (Direction d : List.of(Direction.NORTH, Direction.SOUTH))
            for (DecoJoin.Side du : DecoJoin.axes(DecoJoin.Side.valueOf(d.name()))[0])
                for (DecoJoin.Side dv : DecoJoin.axes(DecoJoin.Side.valueOf(d.name()))[1])
                    helper.assertTrue(DecoJoin.piece(JoinSides.mask(middle), DecoJoin.Side.valueOf(d.name()), du, dv, true) == DecoJoin.Piece.MIDDLE,
                            "the middle block's " + d + " face is all glass, no frame");
        helper.setBlock(new BlockPos(1, 2, 2), Blocks.AIR);
        expect(helper, new BlockPos(1, 1, 2), "west east", "bottom edge after the middle went");
        expect(helper, new BlockPos(0, 2, 2), "down up", "west edge after the middle went");
        helper.succeed();
    }

    private static String corners(GameTestHelper helper, BlockPos pos) {
        int c = JoinSides.innerCorners(helper.getBlockState(pos), helper.getLevel(), helper.absolutePos(pos));
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < DecoJoin.PAIRS.size(); i++)
            if ((c & 1 << i) != 0) out.append(out.isEmpty() ? "" : " ").append(DecoJoin.PAIRS.get(i).modelName());
        return out.toString();
    }

    private static void expectCorners(GameTestHelper helper, BlockPos pos, String want, String what) {
        String got = corners(helper, pos);
        helper.assertTrue(got.equals(want), what + ": inside corners '" + got + "', want '" + want + "'");
    }

    /**
     * An L of Tinted Chaotic glass in a wall: the block in the bend is joined up and east, the diagonal is empty, so its
     * north and south faces draw the frame's inside corner; plain glass on the diagonal leaves it, the same glass closes it.
     */
    static void insideCorner(GameTestHelper helper) {
        Block glass = block("chaotic_tinted_crystal_glass");
        BlockPos bend = new BlockPos(0, 1, 2);
        for (BlockPos p : List.of(bend, bend.above(), bend.above(2), bend.east(), bend.east(2))) helper.setBlock(p, glass);
        expect(helper, bend, "up east", "the block in the bend");
        expectCorners(helper, bend, "z_east_up", "the block in the bend");
        expectCorners(helper, bend.above(), "", "an arm");
        helper.setBlock(bend.east().above(), block("chaotic_crystal_glass"));
        expectCorners(helper, bend, "z_east_up", "plain glass on the diagonal is not the same glass");
        helper.setBlock(bend.east().above(), glass);
        expectCorners(helper, bend, "", "the same glass on the diagonal fills the corner");
        helper.succeed();
    }

    /**
     * Glass-like: a face next to the same glass is not drawn (but next to the tinted or another tier's glass it is),
     * plain glass lets light through and tinted glass stops it, neither carries redstone, mobs don't spawn on them,
     * they break by hand and drop themselves.
     */
    static void glassLike(GameTestHelper helper) {
        Block glass = block("draconic_crystal_glass"), tinted = block("draconic_tinted_crystal_glass"), other = block("wyvern_crystal_glass");
        BlockPos a = new BlockPos(1, 1, 2), b = a.east();
        helper.setBlock(a, glass);
        helper.setBlock(b, glass);
        BlockState sa = helper.getBlockState(a), sb = helper.getBlockState(b);
        helper.assertTrue(sa.skipRendering(sb, Direction.EAST), "the face between two of the same glass is not drawn");
        helper.assertTrue(!sa.skipRendering(tinted.defaultBlockState(), Direction.EAST), "the face next to tinted glass is drawn");
        helper.assertTrue(!sa.skipRendering(other.defaultBlockState(), Direction.EAST), "the face next to another tier is drawn");
        helper.assertTrue(sa.propagatesSkylightDown() && sa.getLightDampening() == 0, "plain glass lets light through");
        BlockState st = tinted.defaultBlockState();
        helper.assertTrue(!st.propagatesSkylightDown() && st.getLightDampening() == 15, "tinted glass stops light");
        helper.assertTrue(!sa.isRedstoneConductor(helper.getLevel(), helper.absolutePos(a)), "glass doesn't carry redstone");
        helper.assertTrue(!sa.requiresCorrectToolForDrops() && !st.requiresCorrectToolForDrops(), "breaks by hand");
        for (Block g : List.of(glass, tinted)) {
            helper.setBlock(a, g);
            List<ItemStack> drops = Block.getDrops(helper.getBlockState(a), helper.getLevel(), helper.absolutePos(a), null);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(g.asItem()) && drops.getFirst().getCount() == 1,
                    g + " drops itself: " + drops);
        }
        helper.succeed();
    }

    /**
     * #378: a 2 x 2 window of Clear Drake glass joins into one frame; plain Drake glass beside it and tinted Drake glass
     * above it stay apart, and so does Clear Wyvern glass; the faces between two clear glass blocks are not drawn, but
     * the face next to the plain glass is; it lets light through, breaks by hand and drops itself.
     */
    static void clear(GameTestHelper helper) {
        Block clear = block("drake_clear_crystal_glass"), plain = block("drake_crystal_glass");
        for (int x = 1; x < 3; x++)
            for (int y = 1; y < 3; y++) helper.setBlock(new BlockPos(x, y, 2), clear);
        helper.setBlock(new BlockPos(0, 1, 2), plain);
        helper.setBlock(new BlockPos(1, 3, 2), block("drake_tinted_crystal_glass"));
        helper.setBlock(new BlockPos(2, 1, 3), block("wyvern_clear_crystal_glass"));
        expect(helper, new BlockPos(1, 1, 2), "up east", "bottom west (plain glass west of it does not join)");
        expect(helper, new BlockPos(1, 2, 2), "down east", "top west (tinted glass above it does not join)");
        expect(helper, new BlockPos(2, 1, 2), "up west", "bottom east (Wyvern clear glass south of it does not join)");
        expect(helper, new BlockPos(0, 1, 2), "", "the plain glass");
        expect(helper, new BlockPos(2, 1, 3), "", "the Wyvern clear glass");
        BlockState s = helper.getBlockState(new BlockPos(1, 1, 2));
        helper.assertTrue(s.skipRendering(helper.getBlockState(new BlockPos(2, 1, 2)), Direction.EAST), "the face between two clear glass is not drawn");
        helper.assertTrue(!s.skipRendering(plain.defaultBlockState(), Direction.WEST), "the face next to plain glass is drawn");
        helper.assertTrue(s.propagatesSkylightDown() && s.getLightDampening() == 0, "clear glass lets light through");
        helper.assertTrue(!s.requiresCorrectToolForDrops(), "breaks by hand");
        List<ItemStack> drops = Block.getDrops(s, helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 2)), null);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(clear.asItem()) && drops.getFirst().getCount() == 1, "drops itself: " + drops);
        helper.succeed();
    }
}

package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.Config;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Decorative blocks that connect (issue #71): groups join, tiers never mix, lanterns stack, the switch turns it off;
 * the concave block of an L gets an inside corner (#221).
 */
public final class DecoJoinGameTests {
    private DecoJoinGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("deco_join_lamps_into_one", DAGameTests.AIR_5x4x5, 40, DecoJoinGameTests::lamps),
                new DAGameTests.Test("deco_join_rune_and_polished_panels", DAGameTests.AIR_5x4x5, 40, DecoJoinGameTests::panels),
                new DAGameTests.Test("deco_join_lanterns_stack", DAGameTests.AIR_5x4x5, 60, DecoJoinGameTests::lanterns),
                new DAGameTests.Test("deco_join_switch_off", DAGameTests.AIR_5x4x5, 40, DecoJoinGameTests::switchOff),
                new DAGameTests.Test("deco_join_inside_corner_of_l", DAGameTests.AIR_5x4x5, 40, DecoJoinGameTests::insideCorner));
    }

    private static Block block(String id) {
        return Deco.ALL.get(id).get();
    }

    /** The joined sides of the block at {@code pos}, as "east up ..." (Direction order). */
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

    /** A 2 x 2 wall of Drake lamps joins into one; a Wyvern lamp next to it does not; breaking one opens the group. */
    static void lamps(GameTestHelper helper) {
        Block drake = block("drake_rift_lamp"), wyvern = block("wyvern_rift_lamp");
        helper.assertTrue(JoinSides.single(drake.defaultBlockState()) == drake.defaultBlockState(), "the default state (an old save) is single");
        BlockPos a = new BlockPos(1, 1, 2);
        for (BlockPos p : List.of(a, a.east(), a.above(), a.east().above())) helper.setBlock(p, drake);
        helper.setBlock(a.east(2), wyvern);
        expect(helper, a, "up east", "bottom left lamp");
        expect(helper, a.east(), "up west", "bottom right lamp (the Wyvern lamp east of it does not join)");
        expect(helper, a.east().above(), "down west", "top right lamp");
        expect(helper, a.east(2), "", "the Wyvern lamp");
        helper.setBlock(a.west(), block("drake_inverted_rift_lamp"));
        expect(helper, a, "up east", "the old inverted lamp is its own block: no join");
        helper.setBlock(a.east().above(), Blocks.AIR);
        expect(helper, a.above(), "down", "top left lamp after its neighbour went");
        expect(helper, a.east(), "west", "bottom right lamp after its neighbour went");
        helper.setBlock(a.west(), Blocks.REDSTONE_BLOCK); // lighting a lamp keeps its joins
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getBlockState(a).getLightEmission() == 15, "the powered lamp is lit");
            expect(helper, a, "up east", "the lit lamp");
        });
    }

    /** A 3 x 3 floor of rune stone: the middle joins on its four sides; polished stone next to it is a group of its own. */
    static void panels(GameTestHelper helper) {
        Block rune = block("chaotic_rift_rune_stone"), polished = block("polished_chaotic_stone"), other = block("polished_drake_stone");
        for (int x = 0; x < 3; x++)
            for (int z = 0; z < 3; z++) helper.setBlock(new BlockPos(x, 1, z), rune);
        helper.setBlock(new BlockPos(3, 1, 1), polished);
        helper.setBlock(new BlockPos(4, 1, 1), polished);
        helper.setBlock(new BlockPos(3, 1, 2), other);
        expect(helper, new BlockPos(1, 1, 1), "north south west east", "middle rune stone");
        expect(helper, new BlockPos(0, 1, 0), "south east", "corner rune stone");
        expect(helper, new BlockPos(2, 1, 1), "north south west", "rune stone next to polished stone");
        expect(helper, new BlockPos(3, 1, 1), "east", "polished stone: joins only polished stone of its tier");
        expect(helper, new BlockPos(3, 1, 2), "", "the Drake polished stone");
        helper.succeed();
    }

    /** Three Draconic lanterns stand on each other as one pillar; a Wyvern lantern can't stand on them; breaking the bottom one drops the rest. */
    static void lanterns(GameTestHelper helper) {
        PillarLanternBlock lantern = Deco.LANTERNS.get(2).get(), wyvern = Deco.LANTERNS.get(1).get();
        BlockPos floor = new BlockPos(2, 0, 2), a = floor.above(), b = a.above(), c = b.above();
        helper.setBlock(floor, Blocks.STONE);
        for (BlockPos p : List.of(a, b, c)) helper.setBlock(p, lantern);
        BlockState sa = helper.getBlockState(a), sb = helper.getBlockState(b), sc = helper.getBlockState(c);
        helper.assertTrue(!sa.getValue(PillarLanternBlock.DOWN) && sa.getValue(PillarLanternBlock.UP), "bottom: joined up only");
        helper.assertTrue(sb.getValue(PillarLanternBlock.DOWN) && sb.getValue(PillarLanternBlock.UP), "middle: joined both ways");
        helper.assertTrue(sc.getValue(PillarLanternBlock.DOWN) && !sc.getValue(PillarLanternBlock.UP), "top: joined down only");
        helper.assertTrue(sb.canSurvive(helper.getLevel(), helper.absolutePos(b)), "a lantern stands on the same lantern");
        helper.assertTrue(!wyvern.defaultBlockState().canSurvive(helper.getLevel(), helper.absolutePos(c.above())),
                "a Wyvern lantern can't stand on a Draconic one");
        helper.assertTrue(DecoJoin.stack(sb.getValue(PillarLanternBlock.DOWN), sb.getValue(PillarLanternBlock.UP)) == DecoJoin.Stack.MIDDLE, "middle piece");
        helper.setBlock(a, Blocks.AIR);
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.AIR, b);
            helper.assertBlockPresent(Blocks.AIR, c);
        });
    }

    /** With [decorativeBlocks] connect off, new blocks stay single. */
    static void switchOff(GameTestHelper helper) {
        Block lamp = block("draconic_rift_lamp");
        BlockPos a = new BlockPos(1, 1, 2);
        Config.DECO_CONNECT.set(false);
        try {
            helper.setBlock(a, lamp);
            helper.setBlock(a.east(), lamp);
            expect(helper, a, "", "switch off: the first lamp");
            expect(helper, a.east(), "", "switch off: the second lamp");
        } finally {
            Config.DECO_CONNECT.set(true);
        }
        helper.setBlock(a.above(), lamp);
        expect(helper, a.above(), "down", "switch on again: a new lamp joins");
        helper.succeed();
    }

    /** The inside-corner quarter pairs of the block at {@code pos}, as "y_east_north ..." (#221). */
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
     * #221: an L of three blocks. On the floor (x east, z south): the corner block is joined north and east, the
     * diagonal north-east is empty, so the north-east quarter of its top (and bottom) face is the inside corner; the
     * two arm blocks have none. Lamps (normal and old inverted), rune stone and polished stone, in several tiers; a
     * standing wall L too. Another tier on the diagonal still leaves the corner; the same block there closes it.
     */
    static void insideCorner(GameTestHelper helper) {
        List<String> blocks = List.of("drake_rift_lamp", "wyvern_inverted_rift_lamp", "draconic_rift_rune_stone", "polished_chaotic_stone");
        List<BlockPos> corners = List.of(new BlockPos(0, 1, 1), new BlockPos(3, 1, 1), new BlockPos(0, 1, 4), new BlockPos(3, 1, 4));
        for (int n = 0; n < blocks.size(); n++) {
            Block b = block(blocks.get(n));
            BlockPos corner = corners.get(n), north = corner.north(), east = corner.east();
            for (BlockPos p : List.of(north, corner, east)) helper.setBlock(p, b);
            expect(helper, corner, "north east", blocks.get(n) + " corner block");
            expectCorners(helper, corner, "y_east_north", blocks.get(n) + " corner block");
            expectCorners(helper, north, "", blocks.get(n) + " north arm");
            expectCorners(helper, east, "", blocks.get(n) + " east arm");
        }
        // the Drake lamp L: a Wyvern lamp on the diagonal leaves the corner, a Drake lamp there closes it (a 2 x 2)
        BlockPos corner = new BlockPos(0, 1, 1);
        helper.setBlock(corner.north().east(), block("wyvern_rift_lamp"));
        expectCorners(helper, corner, "y_east_north", "another tier on the diagonal");
        helper.setBlock(corner.north().east(), block("drake_rift_lamp"));
        expectCorners(helper, corner, "", "the diagonal filled");
        // a wall L (front faces north / south): corner at the bottom, arms up and east
        Block wall = block("draconic_rift_lamp");
        BlockPos w = new BlockPos(2, 2, 2);
        for (BlockPos p : List.of(w, w.above(), w.west())) helper.setBlock(p, wall);
        expect(helper, w, "up west", "wall corner block");
        expectCorners(helper, w, "z_west_up", "wall corner block");
        helper.succeed();
    }
}

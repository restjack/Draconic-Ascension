package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;

/**
 * #356: the Glyph Tile: the rune cycles, the glow follows the signal, it works as a pressure plate, and writes little.
 * #363: tiles in a filled square join: the right places, one rune, split when a tile goes, one glow, one pressure plate,
 * and still only real changes are written.
 */
public final class DecoGlyphGameTests {
    private DecoGlyphGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("deco_glyph_rune_cycles_both_ways", DAGameTests.AIR_5x4x5, 40, DecoGlyphGameTests::runeCycles),
                new DAGameTests.Test("deco_glyph_light_follows_signal", DAGameTests.AIR_20x4x5, 60, DecoGlyphGameTests::lightFollowsSignal),
                new DAGameTests.Test("deco_glyph_pressure_plate", DAGameTests.AIR_5x4x5, 160, DecoGlyphGameTests::pressurePlate),
                new DAGameTests.Test("deco_glyph_clock_writes_only_changes", DAGameTests.AIR_5x4x5, 80, DecoGlyphGameTests::clockWrites),
                new DAGameTests.Test("deco_glyph_square_forms_and_splits", DAGameTests.AIR_9x5x9, 40, DecoGlyphGameTests::squareFormsAndSplits),
                new DAGameTests.Test("deco_glyph_square_shares_signal", DAGameTests.AIR_20x4x5, 80, DecoGlyphGameTests::squareSharesSignal),
                new DAGameTests.Test("deco_glyph_square_pressure_plate", DAGameTests.AIR_9x5x9, 160, DecoGlyphGameTests::squarePressurePlate),
                new DAGameTests.Test("deco_glyph_square_clock_writes_only_changes", DAGameTests.AIR_9x5x9, 80, DecoGlyphGameTests::squareClockWrites));
    }

    private static BlockState tile(int tier) {
        return Deco.GLYPHS.get(tier).get().defaultBlockState();
    }

    /** Empty hand: next rune; sneak: the one before, wrapping round both ways; holding a block leaves the rune alone. */
    static void runeCycles(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, tile(1));
        FakePlayer p = DecoGameTests.fake(helper, "glyph");
        int last = GlyphRules.RUNE_KEYS.length - 1;
        DecoGameTests.click(helper, p, pos, false);
        helper.assertValueEqual(helper.getBlockState(pos).getValue(GlyphTileBlock.RUNE), 1, "rune after a click");
        DecoGameTests.click(helper, p, pos, true);
        helper.assertValueEqual(helper.getBlockState(pos).getValue(GlyphTileBlock.RUNE), 0, "rune after sneak + click");
        DecoGameTests.click(helper, p, pos, true);
        helper.assertValueEqual(helper.getBlockState(pos).getValue(GlyphTileBlock.RUNE), last, "sneak + click wraps to the last rune");
        DecoGameTests.click(helper, p, pos, false);
        helper.assertValueEqual(helper.getBlockState(pos).getValue(GlyphTileBlock.RUNE), 0, "a click wraps to the first rune");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
        DecoGameTests.click(helper, p, pos, false);
        helper.assertValueEqual(helper.getBlockState(pos).getValue(GlyphTileBlock.RUNE), 0, "holding a block: the rune stays");
        helper.assertTrue(helper.getBlockState(pos).getLightEmission() == 0, "a rune change does not light it");
        helper.succeed();
    }

    /**
     * Redstone dust lines of different lengths end in a tile: signal 1, 8 and 15 give block light 1, 8 and 15; a tile
     * with no signal stays dark. Tiles of every tier.
     */
    static void lightFollowsSignal(GameTestHelper helper) {
        // row z, dust count (a redstone block at x 0, dust from x 1, the tile right after the last dust)
        int[][] rows = {{0, 15}, {2, 8}, {4, 1}};
        int[] expect = {1, 8, 15};
        for (int x = 0; x < 20; x++)
            for (int z = 0; z < 5; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        BlockPos[] tiles = new BlockPos[rows.length];
        for (int i = 0; i < rows.length; i++) {
            int z = rows[i][0], n = rows[i][1];
            tiles[i] = new BlockPos(n + 1, 1, z);
            helper.setBlock(tiles[i], tile(i));
            for (int x = 1; x <= n; x++) helper.setBlock(new BlockPos(x, 1, z), Blocks.REDSTONE_WIRE);
            helper.setBlock(new BlockPos(0, 1, z), Blocks.REDSTONE_BLOCK);
        }
        BlockPos dark = new BlockPos(18, 1, 4);
        helper.setBlock(dark, tile(3));
        helper.succeedWhen(() -> {
            for (int i = 0; i < rows.length; i++) {
                BlockState s = helper.getBlockState(tiles[i]);
                helper.assertValueEqual(s.getValue(GlyphTileBlock.POWER), expect[i], "signal into the tile of row " + i);
                helper.assertValueEqual(s.getLightEmission(), expect[i], "block light of the tile with signal " + expect[i]);
            }
            helper.assertValueEqual(helper.getBlockState(dark).getLightEmission(), 0, "block light with no signal");
        });
    }

    /**
     * A pig on the tile presses it: the tile gives a signal (a Redstone Lamp beside it lights) and lights at 15, and its
     * state is written once while the pig stays (the re-check every 20 ticks writes nothing). After the pig is gone it
     * lets go within the plate time; the lamp goes out. The neighbour tile does not light from it.
     */
    static void pressurePlate(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2), lamp = pos.east(), other = pos.west();
        for (int x = 0; x < 5; x++)
            for (int z = 0; z < 5; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        helper.setBlock(pos, tile(2));
        helper.setBlock(other, tile(0));
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        helper.assertFalse(helper.getBlockState(pos).getValue(GlyphTileBlock.PRESSED), "not pressed at first");
        Entity pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos.above());
        int[] writes = {0}, tick = {0}, pressedAt = {-1}, releasedAt = {-1};
        BlockState[] last = {helper.getBlockState(pos)};
        helper.onEachTick(() -> {
            int t = tick[0]++;
            BlockState s = helper.getBlockState(pos);
            if (s != last[0]) writes[0]++;
            last[0] = s;
            if (pressedAt[0] < 0 && s.getValue(GlyphTileBlock.PRESSED)) pressedAt[0] = t;
            if (t == 70) pig.discard();
            if (t > 70 && releasedAt[0] < 0 && !s.getValue(GlyphTileBlock.PRESSED)) releasedAt[0] = t;
        });
        helper.runAfterDelay(65, () -> {
            helper.assertTrue(pressedAt[0] >= 0, "the pig pressed the tile");
            BlockState s = helper.getBlockState(pos);
            helper.assertValueEqual(s.getLightEmission(), 15, "a pressed tile's light");
            helper.assertTrue(helper.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "the lamp beside a pressed tile is lit");
            helper.assertValueEqual(helper.getBlockState(other).getLightEmission(), 0, "the tile next to it stays dark");
            helper.assertValueEqual(writes[0], 1, "state writes while the pig stands on it");
        });
        helper.runAfterDelay(70 + GlyphTileBlock.PRESSED_TIME + 15, () -> {
            helper.assertTrue(releasedAt[0] > 70 && releasedAt[0] <= 70 + GlyphTileBlock.PRESSED_TIME + 2, "released within the plate time, at " + releasedAt[0]);
            helper.assertValueEqual(helper.getBlockState(pos).getLightEmission(), 0, "dark again");
            helper.assertFalse(helper.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "the lamp went out");
            helper.assertValueEqual(writes[0], 2, "state writes in all: pressed and released");
            helper.succeed();
        });
    }

    /**
     * #264 guard for the tile: a redstone clock flipping 20 times next to a tile writes its state 20 times (each flip
     * changes the signal); a tile that also has a steady redstone block beside it keeps signal 15 and writes nothing.
     */
    static void clockWrites(GameTestHelper helper) {
        BlockPos clock = new BlockPos(2, 1, 2), flipping = clock.west(), steady = clock.east();
        helper.setBlock(flipping, tile(0));
        helper.setBlock(steady, tile(3));
        helper.setBlock(steady.east(), Blocks.REDSTONE_BLOCK);
        BlockPos[] watched = {flipping, steady};
        BlockState[] last = new BlockState[2];
        int[] writes = new int[2], tick = {0}, flips = {0};
        for (int i = 0; i < 2; i++) last[i] = helper.getBlockState(watched[i]);
        helper.onEachTick(() -> {
            int t = tick[0]++;
            if (t < 40 && t % 2 == 0) {
                helper.setBlock(clock, (t / 2) % 2 == 0 ? Blocks.REDSTONE_BLOCK : Blocks.AIR);
                flips[0]++;
            }
            for (int i = 0; i < 2; i++) {
                BlockState s = helper.getBlockState(watched[i]);
                if (s != last[i]) writes[i]++;
                last[i] = s;
            }
        });
        helper.runAfterDelay(55, () -> {
            helper.assertValueEqual(flips[0], 20, "clock flips");
            helper.assertValueEqual(writes[0], 20, "state writes of the tile on the clock");
            helper.assertValueEqual(writes[1], 0, "state writes of the tile that keeps signal 15");
            helper.assertValueEqual(helper.getBlockState(steady).getLightEmission(), 15, "the steady tile stays lit");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- #363: rune squares

    /** Places a filled square of tiles row by row (the corner first, with the given rune). */
    private static void square(GameTestHelper helper, int tier, int x0, int z0, int n, int rune) {
        for (int z = z0; z < z0 + n; z++)
            for (int x = x0; x < x0 + n; x++)
                helper.setBlock(new BlockPos(x, 1, z), x == x0 && z == z0 ? tile(tier).setValue(GlyphTileBlock.RUNE, rune) : tile(tier));
    }

    private static int part(GameTestHelper helper, int x, int z) {
        return helper.getBlockState(new BlockPos(x, 1, z)).getValue(GlyphTileBlock.PART);
    }

    /**
     * A 3 x 3 laid tile by tile joins: each tile has its place and the corner's rune; a click on any tile turns the
     * whole square's rune; a 2 x 2 next to a single tile of the same tier joins without it, and a tile of another tier
     * beside the square stays out; breaking the middle tile leaves eight single tiles.
     */
    static void squareFormsAndSplits(GameTestHelper helper) {
        square(helper, 1, 2, 2, 3, 4);
        for (int x = 2; x < 5; x++)
            for (int z = 2; z < 5; z++) {
                helper.assertValueEqual(part(helper, x, z), GlyphRules.part(3, x - 2, z - 2), "place of the tile at " + x + " " + z);
                helper.assertValueEqual(helper.getBlockState(new BlockPos(x, 1, z)).getValue(GlyphTileBlock.RUNE), 4, "the corner's rune at " + x + " " + z);
            }
        BlockPos other = new BlockPos(5, 1, 3);
        helper.setBlock(other, tile(3));
        helper.assertValueEqual(part(helper, 5, 3), 0, "a tile of another tier stays single");
        helper.assertValueEqual(part(helper, 4, 3), GlyphRules.part(3, 2, 1), "and the square stays as it was");
        FakePlayer p = DecoGameTests.fake(helper, "glyph");
        DecoGameTests.click(helper, p, new BlockPos(3, 1, 4), false);
        for (int x = 2; x < 5; x++)
            for (int z = 2; z < 5; z++)
                helper.assertValueEqual(helper.getBlockState(new BlockPos(x, 1, z)).getValue(GlyphTileBlock.RUNE), 5, "one click turns the whole square");
        helper.assertValueEqual(helper.getBlockState(other).getValue(GlyphTileBlock.RUNE), 0, "but not the tile of another tier");
        square(helper, 2, 0, 6, 2, 0);
        helper.setBlock(new BlockPos(2, 1, 6), tile(2));
        helper.assertValueEqual(part(helper, 1, 7), GlyphRules.part(2, 1, 1), "the 2 x 2 joined");
        helper.assertValueEqual(part(helper, 2, 6), 0, "the tile next to the 2 x 2 stays single");
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.AIR);
        for (int x = 2; x < 5; x++)
            for (int z = 2; z < 5; z++)
                if (x != 3 || z != 3) helper.assertValueEqual(part(helper, x, z), 0, "after the middle broke, single at " + x + " " + z);
        helper.setBlock(new BlockPos(3, 1, 3), tile(1));
        helper.assertValueEqual(part(helper, 4, 4), GlyphRules.part(3, 2, 2), "put back: the 3 x 3 again");
        helper.succeed();
    }

    /**
     * Redstone dust gives signal 8 to one tile of a 3 x 3: all nine tiles glow at 8 (block light 8); the tile of
     * another tier beside it stays dark. With the redstone block gone, the whole square goes dark.
     */
    static void squareSharesSignal(GameTestHelper helper) {
        for (int x = 0; x < 20; x++)
            for (int z = 0; z < 5; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        square(helper, 0, 9, 1, 3, 0);
        BlockPos other = new BlockPos(12, 1, 2);
        helper.setBlock(other, tile(2));
        BlockPos source = new BlockPos(0, 1, 2);
        for (int x = 1; x <= 8; x++) helper.setBlock(new BlockPos(x, 1, 2), Blocks.REDSTONE_WIRE);
        helper.setBlock(source, Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(20, () -> {
            for (int x = 9; x < 12; x++)
                for (int z = 1; z < 4; z++) {
                    BlockState s = helper.getBlockState(new BlockPos(x, 1, z));
                    helper.assertValueEqual(s.getValue(GlyphTileBlock.POWER), 8, "signal of the tile at " + x + " " + z);
                    helper.assertValueEqual(s.getLightEmission(), 8, "block light of the tile at " + x + " " + z);
                }
            helper.assertValueEqual(helper.getBlockState(other).getLightEmission(), 0, "the tile of another tier stays dark");
            helper.setBlock(source, Blocks.AIR);
        });
        helper.runAfterDelay(40, () -> {
            for (int x = 9; x < 12; x++)
                for (int z = 1; z < 4; z++)
                    helper.assertValueEqual(helper.getBlockState(new BlockPos(x, 1, z)).getLightEmission(), 0, "dark again at " + x + " " + z);
            helper.succeed();
        });
    }

    /**
     * A pig on the corner of a 3 x 3 presses the whole square: every tile is pressed and lit at 15 (written once each)
     * and a lamp beside the far corner lights. When the pig is gone the square lets go within the plate time, the lamp
     * goes out, and each tile was written twice in all.
     */
    static void squarePressurePlate(GameTestHelper helper) {
        for (int x = 0; x < 9; x++)
            for (int z = 0; z < 9; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        square(helper, 2, 2, 2, 3, 1);
        BlockPos lamp = new BlockPos(5, 1, 4);
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        List<BlockPos> tiles = new java.util.ArrayList<>();
        for (int x = 2; x < 5; x++)
            for (int z = 2; z < 5; z++) tiles.add(new BlockPos(x, 1, z));
        Entity pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 2, 2));
        int[] writes = new int[tiles.size()], tick = {0}, releasedAt = {-1};
        BlockState[] last = new BlockState[tiles.size()];
        for (int i = 0; i < last.length; i++) last[i] = helper.getBlockState(tiles.get(i));
        helper.onEachTick(() -> {
            int t = tick[0]++;
            for (int i = 0; i < last.length; i++) {
                BlockState s = helper.getBlockState(tiles.get(i));
                if (s != last[i]) writes[i]++;
                last[i] = s;
            }
            if (t == 70) pig.discard();
            if (t > 70 && releasedAt[0] < 0 && !helper.getBlockState(tiles.get(8)).getValue(GlyphTileBlock.PRESSED)) releasedAt[0] = t;
        });
        helper.runAfterDelay(65, () -> {
            for (int i = 0; i < last.length; i++) {
                BlockState s = helper.getBlockState(tiles.get(i));
                helper.assertTrue(s.getValue(GlyphTileBlock.PRESSED), "pressed: " + tiles.get(i));
                helper.assertValueEqual(s.getLightEmission(), 15, "light of " + tiles.get(i));
                helper.assertValueEqual(writes[i], 1, "writes of " + tiles.get(i) + " while the pig stands");
            }
            helper.assertTrue(helper.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "the lamp by the far corner is lit");
        });
        helper.runAfterDelay(70 + GlyphTileBlock.PRESSED_TIME + 15, () -> {
            helper.assertTrue(releasedAt[0] > 70 && releasedAt[0] <= 70 + GlyphTileBlock.PRESSED_TIME + 2, "released within the plate time, at " + releasedAt[0]);
            for (int i = 0; i < last.length; i++) {
                helper.assertFalse(helper.getBlockState(tiles.get(i)).getValue(GlyphTileBlock.PRESSED), "let go: " + tiles.get(i));
                helper.assertValueEqual(writes[i], 2, "writes of " + tiles.get(i) + " in all");
            }
            helper.assertFalse(helper.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "the lamp went out");
            helper.succeed();
        });
    }

    /**
     * #264 guard for a square: a clock flipping 20 times beside one tile of a 2 x 2 writes each of its four tiles 20
     * times (each flip changes the square's signal), and the single tile beside the square is never written.
     */
    static void squareClockWrites(GameTestHelper helper) {
        square(helper, 0, 2, 2, 2, 0);
        BlockPos clock = new BlockPos(1, 1, 2), single = new BlockPos(4, 1, 2);
        helper.setBlock(single, tile(0));
        helper.assertValueEqual(part(helper, 4, 2), 0, "the tile beside the 2 x 2 is single");
        BlockPos[] watched = {new BlockPos(2, 1, 2), new BlockPos(3, 1, 2), new BlockPos(2, 1, 3), new BlockPos(3, 1, 3), single};
        BlockState[] last = new BlockState[watched.length];
        int[] writes = new int[watched.length], tick = {0}, flips = {0};
        for (int i = 0; i < watched.length; i++) last[i] = helper.getBlockState(watched[i]);
        helper.onEachTick(() -> {
            int t = tick[0]++;
            if (t < 40 && t % 2 == 0) {
                helper.setBlock(clock, (t / 2) % 2 == 0 ? Blocks.REDSTONE_BLOCK : Blocks.AIR);
                flips[0]++;
            }
            for (int i = 0; i < watched.length; i++) {
                BlockState s = helper.getBlockState(watched[i]);
                if (s != last[i]) writes[i]++;
                last[i] = s;
            }
        });
        helper.runAfterDelay(55, () -> {
            helper.assertValueEqual(flips[0], 20, "clock flips");
            for (int i = 0; i < 4; i++) helper.assertValueEqual(writes[i], 20, "state writes of the square tile " + watched[i]);
            helper.assertValueEqual(writes[4], 0, "state writes of the single tile beside the square");
            helper.succeed();
        });
    }
}

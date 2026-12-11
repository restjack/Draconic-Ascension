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

/** #356: the Glyph Tile: the rune cycles, the glow follows the signal, it works as a pressure plate, and writes little. */
public final class DecoGlyphGameTests {
    private DecoGlyphGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("deco_glyph_rune_cycles_both_ways", DAGameTests.AIR_5x4x5, 40, DecoGlyphGameTests::runeCycles),
                new DAGameTests.Test("deco_glyph_light_follows_signal", DAGameTests.AIR_20x4x5, 60, DecoGlyphGameTests::lightFollowsSignal),
                new DAGameTests.Test("deco_glyph_pressure_plate", DAGameTests.AIR_5x4x5, 160, DecoGlyphGameTests::pressurePlate),
                new DAGameTests.Test("deco_glyph_clock_writes_only_changes", DAGameTests.AIR_5x4x5, 80, DecoGlyphGameTests::clockWrites));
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
}

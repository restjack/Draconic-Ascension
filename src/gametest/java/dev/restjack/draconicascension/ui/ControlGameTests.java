package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IRSSwitchable.RSMode;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.generator.CompactGeneratorTile;
import dev.restjack.draconicascension.generator.CompactGenerators;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

/**
 * #482: the shared Control on a real machine, one test per mode. A Compact Generator with no signal and one with a
 * redstone block beside it: each runs exactly when the shared table says ({@link RedstoneControl#runs}), and the Control
 * state the panel shows and the red tab follow the signal the block really gets (red only while it waits for redstone,
 * never for Always off). No config is changed (GameTests run side by side).
 */
public final class ControlGameTests {
    private ControlGameTests() {}

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> out = new ArrayList<>();
        for (RedstoneControl.Mode m : RedstoneControl.STANDARD.modes())
            out.add(new DAGameTests.Test("control_generator_" + m.id, DAGameTests.AIR_5x4x5, 40, h -> mode(h, m)));
        out.add(new DAGameTests.Test("control_signal_before_placing", DAGameTests.AIR_5x4x5, 40, ControlGameTests::signalFirst)); // #488
        return out;
    }

    private static final BlockPos QUIET = new BlockPos(0, 1, 2), POWERED = new BlockPos(3, 1, 2), RS_BLOCK = new BlockPos(4, 1, 2);

    private static CompactGeneratorTile place(GameTestHelper h, BlockPos pos, int code) {
        h.setBlock(pos, CompactGenerators.BLOCK_LIST.get(0).get());
        CompactGeneratorTile t = h.getBlockEntity(pos, CompactGeneratorTile.class);
        t.setRSMode(RSMode.values()[code]); // Brandon's Core's index is the shared code (#98)
        return t;
    }

    static void mode(GameTestHelper h, RedstoneControl.Mode m) {
        RedstoneControl c = RedstoneControl.STANDARD;
        int code = c.code(m);
        CompactGeneratorTile quiet = place(h, QUIET, code), powered = place(h, POWERED, code);
        h.setBlock(RS_BLOCK, Blocks.REDSTONE_BLOCK);
        h.succeedWhen(() -> {
            int sq = h.getLevel().getBestNeighborSignal(h.absolutePos(QUIET)), sp = h.getLevel().getBestNeighborSignal(h.absolutePos(POWERED));
            h.assertTrue(sq == 0, "the quiet generator gets no signal (" + sq + ")");
            h.assertTrue(sp == 15, "the powered generator gets 15 (" + sp + ")");
            h.assertTrue(quiet.isTileEnabled() == c.runs(code, false), m.id + " without a signal: runs " + quiet.isTileEnabled());
            h.assertTrue(powered.isTileEnabled() == c.runs(code, true), m.id + " with a signal: runs " + powered.isTileEnabled());
            // what the panel shows: Running while it may run, Off for Always off, else Waiting (and only then a red tab)
            for (int sig : new int[]{sq, sp}) {
                RedstoneControl.State s = c.state(code, sig);
                boolean runs = c.runs(code, sig > 0);
                h.assertTrue(runs == (s == RedstoneControl.State.RUNNING), m.id + " signal " + sig + ": state " + s);
                h.assertTrue(c.red(code, sig) == (!runs && m != RedstoneControl.Mode.ALWAYS_OFF), m.id + " signal " + sig + ": red tab");
            }
            // the mode is saved on the block: it comes back from the tile's save data
            h.assertTrue(quiet.getRSMode().index == code && powered.getRSMode().index == code, m.id + ": the mode stays");
        });
    }

    /**
     * #488: a machine placed next to a redstone block that is already there gets no neighbour update, and Brandon's Core
     * read the signal only on one, so it ran with Without signal while its Control tab said "Waiting for redstone". Each
     * Brandon's Core machine with the Control now reads the signal on its first tick: it agrees with the signal the
     * Control panel shows (the one {@code getBestNeighborSignal} gives).
     */
    static void signalFirst(GameTestHelper h) {
        Block[] blocks = {CompactGenerators.BLOCK_LIST.get(0).get(), dev.restjack.draconicascension.grinder.MobGrinders.BLOCK_LIST.get(0).get(),
                dev.restjack.draconicascension.repair.RepairStations.BLOCK_LIST.get(0).get(),
                dev.restjack.draconicascension.enchanter.Enchanters.BLOCK_LIST.get(0).get(),
                dev.restjack.draconicascension.spawner.SoulSpawners.BLOCK_LIST.get(0).get()};
        BlockPos rs = new BlockPos(2, 1, 2);
        BlockPos[] at = {new BlockPos(1, 1, 2), new BlockPos(3, 1, 2), new BlockPos(2, 1, 1), new BlockPos(2, 1, 3), new BlockPos(2, 2, 2)};
        h.setBlock(rs, Blocks.REDSTONE_BLOCK);
        int without = RedstoneControl.STANDARD.code(RedstoneControl.Mode.WITHOUT_SIGNAL);
        TileBCore[] tiles = new TileBCore[blocks.length];
        for (int i = 0; i < blocks.length; i++) {
            h.setBlock(at[i], blocks[i]);
            tiles[i] = h.getBlockEntity(at[i], TileBCore.class);
            tiles[i].setRSMode(RSMode.values()[without]);
        }
        h.succeedWhen(() -> {
            for (int i = 0; i < blocks.length; i++) {
                int sig = h.getLevel().getBestNeighborSignal(h.absolutePos(at[i]));
                String name = blocks[i].getName().getString();
                h.assertTrue(sig == 15, name + " gets 15 (" + sig + ")");
                h.assertTrue(RedstoneControl.STANDARD.stops(without, sig), name + ": the Control says it waits");
                h.assertTrue(!tiles[i].isTileEnabled() == RedstoneControl.STANDARD.stops(without, sig),
                        name + " runs while its Control says Waiting for redstone");
            }
        });
    }
}

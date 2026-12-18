package dev.restjack.draconicascension.chrono;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.GameTickIO;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.riftmagnet.MagnetTile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.chrono.ChronoGameTests.*;

/**
 * #587: the real power and speed of a DA machine a Chrono Crystal speeds up. A Rift Magnet (a steady upkeep a tick)
 * under a Wyvern crystal measures 4x its upkeep in its own store (the game-tick meter), carries the Chrono tag (4x),
 * and the crystal's list rows add up: the crystal's own cost plus the blocks' extra draw. One outside the cube reads
 * its normal upkeep. The server switch for DA blocks (set on this crystal's own numbers) stops it, a furnace still runs.
 */
public final class ChronoMeterGameTests {
    private ChronoMeterGameTests() {}

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> list = new ArrayList<>();
        list.add(new DAGameTests.Test("chrono_measured_power", DAGameTests.AIR_9x5x9, 200, ChronoMeterGameTests::measuredPower));
        list.add(new DAGameTests.Test("chrono_da_switch", DAGameTests.AIR_9x5x9, 200, ChronoMeterGameTests::daSwitch));
        return list;
    }

    static MagnetTile magnet(GameTestHelper h, BlockPos rel) {
        h.setBlock(rel, Gadgets.MAGNETS.get(0).get());
        MagnetTile m = h.getBlockEntity(rel, MagnetTile.class);
        m.energy.modifyEnergyStored(m.energy.getMaxOPStored() - m.energy.getOPStored());
        return m;
    }

    static CompoundTag machineRow(ChronoTile c, BlockPos abs) {
        CompoundTag rows = c.rows.get();
        if (rows == null) return null;
        for (Tag t : rows.getListOrEmpty("l"))
            if (t instanceof CompoundTag r && r.getByteOr("k", (byte) 0) == ChronoTile.ROW_MACHINE && r.getLongOr("p", 0L) == abs.asLong()) return r;
        return null;
    }

    static void measuredPower(GameTestHelper h) {
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), 1, tuning());
        c.testViewed = true;
        MagnetTile in = magnet(h, new BlockPos(5, 1, 4)), out = magnet(h, new BlockPos(0, 1, 0));
        BlockPos inAbs = h.absolutePos(new BlockPos(5, 1, 4)), outAbs = h.absolutePos(new BlockPos(0, 1, 0));
        h.startSequence()
                .thenIdle(GameTickIO.SPAN + 25) // the crystal looks at its cube, then a whole second is measured
                .thenExecute(() -> {
                    long upIn = in.upkeep(), upOut = out.upkeep();
                    h.assertTrue(upIn > 0 && upOut > 0, "the magnets have an upkeep");
                    h.assertValueEqual(c.state(), ChronoLogic.RUNNING, "the crystal runs");
                    h.assertValueEqual(ChronoSpeed.at(h.getLevel(), inAbs), 4, "the Chrono tag: 4x");
                    h.assertValueEqual(ChronoSpeed.at(h.getLevel(), outAbs), 1, "outside the cube: not sped up");
                    long dIn = ChronoSpeed.measuredDraw(in), dOut = ChronoSpeed.measuredDraw(out);
                    h.assertValueEqual(dIn, 4 * upIn, "measured: 4x the upkeep");
                    h.assertValueEqual(dOut, upOut, "measured: its own upkeep");
                    c.scanForTest(); // the list rows now, with the measured draw
                    CompoundTag row = machineRow(c, inAbs);
                    h.assertTrue(row != null && row.contains("d"), "the magnet's row has its measured draw");
                    long d = row.getLongOr("d", 0L);
                    h.assertValueEqual(ChronoLogic.normalDraw(d, 4), upIn, "normal: its upkeep");
                    h.assertValueEqual(ChronoLogic.extraDraw(d, 4), 3 * upIn, "the blocks' extra draw: 3x the upkeep");
                    h.assertValueEqual(c.costNow.get(), ChronoLogic.costPerBlock(BASE, 4), "the crystal's own cost: one block at 4x");
                    c.on.set(false);
                })
                .thenIdle(2)
                .thenExecute(() -> h.assertValueEqual(ChronoSpeed.at(h.getLevel(), inAbs), 1, "switched off: the tag goes"))
                .thenSucceed();
    }

    static void daSwitch(GameTestHelper h) {
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), 1, tuning().withDaBlocks(false));
        c.testViewed = true;
        magnet(h, new BlockPos(5, 1, 4));
        var f = furnace(h, new BlockPos(3, 1, 4));
        BlockPos magAbs = h.absolutePos(new BlockPos(5, 1, 4));
        watch(h, List.of(f), List.of(c), (work, paid) -> {
            h.assertValueEqual(c.machinesForTest(), 1, "only the furnace is sped up");
            h.assertValueEqual(work[0], (long) WINDOW * 4, "the furnace runs 4x");
            h.assertValueEqual(ChronoSpeed.at(h.getLevel(), magAbs), 1, "the magnet is not sped up");
            CompoundTag row = machineRow(c, magAbs);
            h.assertTrue(row != null, "the magnet has a greyed row");
            h.assertValueEqual((int) row.getByteOr("x", (byte) 0), ChronoLogic.NOT_SERVER, "blocked by the server");
            h.assertValueEqual(c.notReason(Blocks.FURNACE.defaultBlockState()), ChronoLogic.NOT_NONE, "vanilla blocks stay speedable");
            h.assertValueEqual(ChronoLogic.Tuning.DEFAULT.daBlocks(), true, "by default DA blocks can be sped up");
            // the per-block way: only the listed Quarry is left alone
            ChronoLogic.Tuning onlyQuarry = tuning().withBlocked(List.of("draconicascension:chaotic_quarry_controller"));
            h.assertValueEqual(ChronoTile.notReason(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                    net.minecraft.resources.Identifier.parse("draconicascension:chaotic_quarry_controller")).defaultBlockState(), onlyQuarry), ChronoLogic.NOT_SERVER, "the listed Quarry");
            h.assertValueEqual(ChronoTile.notReason(Gadgets.MAGNETS.get(0).get().defaultBlockState(), onlyQuarry), ChronoLogic.NOT_NONE, "the magnet is not listed");
        });
    }
}

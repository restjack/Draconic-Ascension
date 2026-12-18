package dev.restjack.draconicascension.quarry;

import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalDirectIO;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #562: a Draconic Evolution Energy I/O Crystal set to output, sitting on the Quarry Crystal (or on a casing), fills the
 * quarry to 100%, and keeps doing so after the quarry is broken and formed again and after the controller is reloaded.
 * The I/O crystal only gives power to a block that has a block entity, so the parts need one ({@link QuarryPartTile}).
 */
public final class QuarryPowerGameTests {
    private QuarryPowerGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_io_crystal_fills_through_controller", box, 400, h -> fills(h, CONTROLLER)),
                new DAGameTests.Test("quarry_io_crystal_fills_through_crystal", box, 400, h -> fills(h, CRYSTAL)),
                new DAGameTests.Test("quarry_io_crystal_fills_through_casing", box, 400, h -> fills(h, CASING)));
    }

    /** Which part the I/O crystal gives power to. */
    static final int CONTROLLER = 0, CRYSTAL = 1, CASING = 2;

    /** The part (relative) and the I/O crystal's spot and facing for it: under the controller, on the crystal, on a casing. */
    static BlockPos part(Site s, int where) {
        return where == CONTROLLER ? s.controller() : where == CRYSTAL ? s.controller().above() : s.backCasing();
    }

    /** A saved block entity loaded again, as a world reload does (a fresh read of its saved data). */
    static void reload(GameTestHelper h, net.minecraft.world.level.block.entity.BlockEntity be) {
        var reg = h.getLevel().registryAccess();
        var tag = be.saveWithFullMetadata(reg);
        be.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, reg, tag));
    }

    /** A Wyvern I/O crystal at {@code at}, facing {@code face} (the block it gives power to), set to Output, full. */
    static TileCrystalDirectIO ioCrystal(GameTestHelper h, BlockPos at, Direction face) {
        h.setBlock(at, DEContent.WYVERN_IO_CRYSTAL.get());
        TileCrystalDirectIO io = h.getBlockEntity(at, TileCrystalDirectIO.class);
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putByte("tech_level", (byte) 1); // Wyvern: sets the store's size for its tier, as placing does
        io.readExtraNBT(tag);
        io.outputMode.set(true);
        io.updateRotation(face);
        refill(io);
        return io;
    }

    static void refill(TileCrystalDirectIO io) {
        io.modifyEnergyStored(io.getMaxEnergyStored() - io.getEnergyStored());
    }

    /** Leaves the quarry {@code gap} OP short of full. */
    static void drain(QuarryTile t, long gap) {
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - gap - t.energy.getOPStored());
    }

    static void fills(GameTestHelper h, int where) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CHAOTIC, true);
        BlockPos at = where == CONTROLLER ? s.controller().below() : part(s, where).above();
        TileCrystalDirectIO io = ioCrystal(h, at, where == CONTROLLER ? Direction.UP : Direction.DOWN);
        long gap = Math.max(1, io.getMaxEnergyStored() / 2);
        BlockPos corner = s.controller().offset(1, 0, 1);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed"))
                .thenExecute(() -> drain(t, gap))
                .thenWaitUntil(() -> {
                    refill(io);
                    h.assertValueEqual(t.energy.getOPStored(), t.energy.getMaxOPStored(), "filled to 100% by the I/O crystal");
                })
                // broken and formed again
                .thenExecute(() -> h.setBlock(corner, Blocks.AIR))
                .thenWaitUntil(() -> h.assertTrue(!t.isFormed(), "a casing gone: not formed"))
                .thenExecute(() -> h.setBlock(corner, Quarries.CASING.get()))
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed again"))
                .thenExecute(() -> drain(t, gap))
                .thenWaitUntil(() -> {
                    refill(io);
                    h.assertValueEqual(t.energy.getOPStored(), t.energy.getMaxOPStored(), "after re-forming: filled to 100%");
                })
                // saved and loaded again: the controller and the I/O crystal; a part saved before it had a block entity
                .thenExecute(() -> {
                    reload(h, t);
                    reload(h, io);
                    if (where != CONTROLLER) h.getLevel().removeBlockEntity(h.absolutePos(part(s, where)));
                    for (int dx = -1; dx <= 1; dx++)
                        for (int dz = -1; dz <= 1; dz++) h.getLevel().invalidateCapabilities(h.absolutePos(s.controller().offset(dx, 0, dz)));
                    h.getLevel().invalidateCapabilities(h.absolutePos(s.controller().above()));
                    drain(t, gap);
                })
                .thenWaitUntil(() -> {
                    refill(io);
                    h.assertValueEqual(t.energy.getOPStored(), t.energy.getMaxOPStored(), "after a reload: filled to 100%");
                })
                .thenSucceed();
    }
}

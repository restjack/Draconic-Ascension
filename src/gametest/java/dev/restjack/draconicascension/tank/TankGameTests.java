package dev.restjack.draconicascension.tank;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;

/**
 * Rift Tanks (#11): two tanks with the same colours share their fluid through pipes; an unlinked tank takes nothing;
 * Drain only refuses fluid in; Cauldron mode fills the cauldron below. Each test uses its own colours, so their
 * channels never meet.
 */
public final class TankGameTests {
    private TankGameTests() {}


    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("rift_tank_shares_fluid", DAGameTests.AIR_9x5x9, 100, TankGameTests::shares),
                new DAGameTests.Test("rift_tank_unlinked_refuses", DAGameTests.AIR_9x5x9, 100, TankGameTests::unlinked),
                new DAGameTests.Test("rift_tank_drain_only", DAGameTests.AIR_9x5x9, 100, TankGameTests::drainOnly),
                new DAGameTests.Test("rift_tank_cauldron_mode", DAGameTests.AIR_9x5x9, 200, TankGameTests::cauldron),
                new DAGameTests.Test("rift_tank_side_fluid", DAGameTests.AIR_9x5x9, 100, TankGameTests::sideFluid),
                new DAGameTests.Test("rift_tank_shared_power", DAGameTests.AIR_9x5x9, 100, TankGameTests::sharedPower),
                new DAGameTests.Test("rift_tank_idle_no_save", DAGameTests.AIR_9x5x9, 100, TankGameTests::idleNoSave));
    }

    static TankTile place(GameTestHelper h, int tier, BlockPos at) {
        h.setBlock(at, Tanks.block(tier));
        return h.getBlockEntity(at, TankTile.class);
    }

    static ResourceHandler<FluidResource> handler(GameTestHelper h, BlockPos at, Direction side) {
        return h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(at), side);
    }

    static int insert(ResourceHandler<FluidResource> r, FluidResource f, int mb) {
        try (Transaction tx = Transaction.openRoot()) {
            int in = r.insert(f, mb, tx);
            tx.commit();
            return in;
        }
    }

    static int extract(ResourceHandler<FluidResource> r, FluidResource f, int mb) {
        try (Transaction tx = Transaction.openRoot()) {
            int out = r.extract(f, mb, tx);
            tx.commit();
            return out;
        }
    }

    /** Water piped into tank A comes out of tank B, three blocks away; lava goes into its own slot. */
    static void shares(GameTestHelper h) {
        BlockPos a = new BlockPos(2, 1, 4), b = new BlockPos(6, 1, 4);
        TankTile ta = place(h, 0, a), tb = place(h, 0, b);
        ta.keyForTest(DyeColor.RED.getId(), DyeColor.RED.getId(), DyeColor.BLUE.getId());
        tb.keyForTest(DyeColor.RED.getId(), DyeColor.RED.getId(), DyeColor.BLUE.getId());
        tb.sideForTest(Direction.UP, TankLogic.OUT);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 5000) == 5000, "water not taken in");
                    h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.LAVA), 2000) == 2000, "lava not taken in");
                    h.assertTrue(extract(handler(h, b, Direction.UP), FluidResource.of(Fluids.WATER), 3000) == 3000, "water not shared");
                    h.assertTrue(extract(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 1000) == 0, "an In side gave fluid out");
                    var ch = ta.channel();
                    h.assertTrue(ch != null && ch == tb.channel(), "not one channel");
                    h.assertTrue(ch.store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true) == 2000, "water left: " + ch.store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true));
                    h.assertTrue(ch.members.size() == 2, "members: " + ch.members.size());
                })
                .thenSucceed();
    }

    static void unlinked(GameTestHelper h) {
        BlockPos a = new BlockPos(4, 1, 4);
        place(h, 0, a);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 1000) == 0, "an unlinked tank took fluid"))
                .thenSucceed();
    }

    static void drainOnly(GameTestHelper h) {
        BlockPos a = new BlockPos(4, 1, 4);
        TankTile t = place(h, 1, a);
        t.keyForTest(DyeColor.GREEN.getId(), DyeColor.GREEN.getId(), DyeColor.GREEN.getId());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    t.modeForTest(TankLogic.DRAIN);
                    h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 1000) == 0, "drain only took fluid in");
                    t.modeForTest(TankLogic.NORMAL);
                    h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 1000) == 1000, "normal mode refused fluid");
                })
                .thenSucceed();
    }

    /** A side set to water takes only water and gives only water; another side still takes anything. */
    static void sideFluid(GameTestHelper h) {
        BlockPos a = new BlockPos(4, 1, 4);
        TankTile t = place(h, 1, a);
        t.keyForTest(DyeColor.CYAN.getId(), DyeColor.CYAN.getId(), DyeColor.CYAN.getId());
        t.sideForTest(Direction.UP, TankLogic.BOTH);
        t.sideFluidForTest(Direction.UP, "minecraft:water");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.LAVA), 1000) == 0, "a water side took lava");
                    h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 1000) == 1000, "a water side refused water");
                    h.assertTrue(insert(handler(h, a, Direction.NORTH), FluidResource.of(Fluids.LAVA), 1000) == 1000, "an any side refused lava");
                    h.assertTrue(extract(handler(h, a, Direction.UP), FluidResource.of(Fluids.LAVA), 1000) == 0, "a water side gave lava");
                    h.assertTrue(extract(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 1000) == 1000, "a water side kept its water");
                })
                .thenSucceed();
    }

    /** Energy put into one tank lands in the channel's pool, which every tank on it pays from. */
    static void sharedPower(GameTestHelper h) {
        BlockPos a = new BlockPos(2, 1, 4), b = new BlockPos(6, 1, 4);
        TankTile ta = place(h, 0, a), tb = place(h, 0, b);
        ta.keyForTest(DyeColor.LIME.getId(), DyeColor.LIME.getId(), DyeColor.LIME.getId());
        tb.keyForTest(DyeColor.LIME.getId(), DyeColor.LIME.getId(), DyeColor.LIME.getId());
        ta.opStorage.receiveOP(5000, false);
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    var ch = tb.channel();
                    h.assertTrue(ch != null && ch == ta.channel(), "not one channel");
                    h.assertTrue(ch.op == 5000, "pool: " + ch.op);
                    h.assertTrue(ta.opStorage.getOPStored() == 0, "tank kept its energy");
                    h.assertTrue(tb.status(ch) == ta.status(ch), "tanks disagree on power");
                })
                .thenSucceed();
    }

    static void cauldron(GameTestHelper h) {
        BlockPos a = new BlockPos(4, 2, 4), below = new BlockPos(4, 1, 4);
        h.setBlock(below, Blocks.CAULDRON);
        TankTile t = place(h, 0, a);
        t.keyForTest(DyeColor.YELLOW.getId(), DyeColor.BLACK.getId(), DyeColor.WHITE.getId());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 4000);
                    t.modeForTest(TankLogic.CAULDRON);
                })
                .thenWaitUntil(() -> h.assertTrue(h.getBlockState(below).is(Blocks.WATER_CAULDRON), "cauldron not filled: " + h.getBlockState(below)))
                .thenExecute(() -> h.assertTrue(t.channel().store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true) == 3000, "water not taken from the channel"))
                .thenSucceed();
    }

    /**
     * #386: an idle channel no longer marks rift_tank.dat changed every minute; a real change, a new slot or a
     * transaction that moved fluid still does, a transaction that moved nothing does not.
     */
    static void idleNoSave(GameTestHelper h) {
        TankChannels d = new TankChannels();
        TankChannels.Channel c = new TankChannels.Channel("test386", 0, 2, 1000);
        c.owner = d;
        FluidResource water = FluidResource.of(Fluids.WATER);
        c.store.fill(water, 500, false);
        for (int i = 0; i < TankLogic.SAMPLES; i++) c.sample();
        h.assertTrue(d.isDirty(), "the first hour did not save");
        d.setDirty(false);
        for (int i = 0; i < 2 * TankLogic.SAMPLES + 3; i++) c.sample();
        h.assertFalse(d.isDirty(), "an idle channel saved");
        try (Transaction tx = Transaction.openRoot()) {
            c.journal.touch(tx);
            tx.commit();
        }
        h.assertFalse(d.isDirty(), "a transaction that moved nothing saved");
        try (Transaction tx = Transaction.openRoot()) {
            c.journal.touch(tx);
            c.store.fill(water, 100, false);
            tx.commit();
        }
        h.assertTrue(d.isDirty(), "a transaction that moved fluid did not save");
        d.setDirty(false);
        c.sample();
        h.assertTrue(d.isDirty(), "a new level did not save");
        for (int i = 0; i < TankLogic.SAMPLES; i++) c.sample();
        d.setDirty(false);
        c.store.grow(3);
        c.sample();
        h.assertTrue(d.isDirty(), "a new slot's history did not save");
        h.succeed();
    }
}

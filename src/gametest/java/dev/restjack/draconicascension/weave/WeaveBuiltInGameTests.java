package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardCrystals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * #669: blocks with a built-in crystal join the Crystal Weave without a Weave I/O. A Ward Crystal linked to a Relay
 * with the Binder takes a link slot, keeps its ports through a save, lights a lamp at a linked I/O for low power and
 * for a threat, goes inert (and the Binder refuses) while the switch is off, and the link goes on both ends when
 * either end is broken. The quarry crystal's items port is in {@code QuarryWeaveGameTests}. The switch is held on for
 * these tests only ({@link WeaveBuiltIns#holdOnForTest}); the shared config is never changed.
 */
public final class WeaveBuiltInGameTests {
    private WeaveBuiltInGameTests() {}

    private static final int RED = DyeColor.RED.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_builtin_link", DAGameTests.AIR_9x5x9, 40, WeaveBuiltInGameTests::link),
                new DAGameTests.Test("weave_builtin_ward_low_power", DAGameTests.AIR_9x5x9, 200, WeaveBuiltInGameTests::lowPower),
                new DAGameTests.Test("weave_builtin_ward_threat", DAGameTests.AIR_9x5x9, 400, WeaveBuiltInGameTests::threat),
                new DAGameTests.Test("weave_builtin_switch_off", DAGameTests.AIR_9x5x9, 200, WeaveBuiltInGameTests::switchOff),
                new DAGameTests.Test("weave_builtin_break_cleanup", DAGameTests.AIR_9x5x9, 200, WeaveBuiltInGameTests::breakCleanup));
    }

    static WardCrystalTile ward(GameTestHelper h, BlockPos at, boolean creative) {
        h.setBlock(at, creative ? WardCrystals.CREATIVE.get() : WardCrystals.BLOCK_LIST.get(0).get());
        return h.getBlockEntity(at, WardCrystalTile.class);
    }

    /**
     * The Binder links a Drake Ward Crystal to a Drake Relay (2 links): one slot taken, both ends list each other; its
     * ports load back from a save; with the other slot taken by a crystal a second ward is refused; a second click unlinks.
     */
    static void link(GameTestHelper h) {
        WeaveBuiltIns.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        WeaveTile relay = WeaveGameTests.place(h, false, 0, new BlockPos(1, 1, 1));
        WeaveTile io = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 5));
        BlockPos w1 = h.absolutePos(new BlockPos(5, 1, 1)), w2 = h.absolutePos(new BlockPos(5, 1, 5));
        WardCrystalTile a = ward(h, new BlockPos(5, 1, 1), false), b = ward(h, new BlockPos(5, 1, 5), false);
        relay.test().builtInForTest(p, w1);
        h.assertValueEqual(relay.builtInLinks(), List.of(w1), "the Relay lists the ward");
        h.assertValueEqual(a.weaveRelay(), relay.getBlockPos(), "the ward lists the Relay");
        h.assertValueEqual(relay.linkCount(), 1, "one link slot taken");
        relay.test().portForTest(p, 0, WeaveBuiltIns.WARD_LOW, RED);
        int[] port = relay.test().portState(0, WeaveBuiltIns.WARD_LOW);
        h.assertTrue(port[0] == 1 && port[1] == RED, "low power port on, red");
        // save and load into another Relay's block entity: the link and its ports come back
        CompoundTag tag = new CompoundTag();
        relay.writeExtraNBT(tag);
        WeaveTile copy = WeaveGameTests.place(h, false, 0, new BlockPos(3, 1, 3));
        copy.readExtraNBT(tag);
        h.assertValueEqual(copy.builtInLinks(), List.of(w1), "the link loads back");
        int[] loaded = copy.test().portState(0, WeaveBuiltIns.WARD_LOW);
        h.assertTrue(loaded[0] == 1 && loaded[1] == RED, "its port loads back on and red");
        h.assertTrue(copy.test().portState(0, WeaveBuiltIns.WARD_THREAT)[0] == 0, "the other ports stay off");
        h.setBlock(new BlockPos(3, 1, 3), Blocks.AIR);
        // the Relay's second slot goes to a crystal link: a second ward is refused
        relay.test().linkForTest(io);
        relay.test().builtInForTest(p, w2);
        h.assertValueEqual(relay.builtInLinks(), List.of(w1), "no free slot: refused");
        h.assertTrue(b.weaveRelay() == null, "the refused ward lists nothing");
        // a second click unlinks on both ends
        relay.test().builtInForTest(p, w1);
        h.assertTrue(relay.builtInLinks().isEmpty() && a.weaveRelay() == null, "unlinked on both ends");
        h.assertValueEqual(relay.linkCount(), 1, "the crystal link stays");
        WeaveBuiltIns.releaseForTest();
        h.succeed();
    }

    /** Relay + I/O with a lamp on red; an unpowered ward's Low power port on red: the lamp lights over the Weave. */
    static void lowPower(GameTestHelper h) {
        WeaveBuiltIns.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        WardCrystalTile w = ward(h, new BlockPos(1, 1, 1), false);
        WeaveTile relay = WeaveGameTests.place(h, false, 0, new BlockPos(1, 1, 4));
        WeaveTile io = WeaveGameTests.place(h, true, 0, new BlockPos(4, 1, 4));
        BlockPos lamp = new BlockPos(5, 1, 4);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        io.test().sideForTest(Direction.EAST, true, RED);
        relay.test().linkForTest(io);
        relay.test().builtInForTest(p, w.getBlockPos());
        relay.test().portForTest(p, 0, WeaveBuiltIns.WARD_LOW, RED);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WeaveGameTests.lit(h, lamp), "lamp not lit by the ward's low power"))
                .thenExecute(() -> h.assertValueEqual(relay.test().portState(0, WeaveBuiltIns.WARD_LOW)[2], 15, "the port reads 15"))
                .thenExecute(() -> h.assertValueEqual(relay.channels()[RED], 15, "red is 15 on the network"))
                .thenExecute(WeaveBuiltIns::releaseForTest)
                .thenSucceed();
    }

    /** A Creative ward (always powered) turns a mob away: its Threat port lights the lamp. */
    static void threat(GameTestHelper h) {
        WeaveBuiltIns.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        WardCrystalTile w = ward(h, new BlockPos(1, 1, 1), true);
        WeaveTile relay = WeaveGameTests.place(h, false, 3, new BlockPos(1, 1, 4));
        WeaveTile io = WeaveGameTests.place(h, true, 0, new BlockPos(4, 1, 4));
        BlockPos lamp = new BlockPos(5, 1, 4);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        io.test().sideForTest(Direction.EAST, true, RED);
        relay.test().linkForTest(io);
        relay.test().builtInForTest(p, w.getBlockPos());
        relay.test().portForTest(p, 0, WeaveBuiltIns.WARD_THREAT, RED);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(w.active(), "the Creative ward runs"))
                .thenExecute(w::testBlocked) // natural spawns it turns away count too, so the test does not wait for it to go off (WeaveBuiltInsTest)
                .thenWaitUntil(() -> h.assertTrue(WeaveGameTests.lit(h, lamp), "lamp not lit by the threat"))
                .thenExecute(() -> h.assertValueEqual(relay.test().portState(0, WeaveBuiltIns.WARD_THREAT)[2], 15, "the port reads 15"))
                .thenExecute(WeaveBuiltIns::releaseForTest)
                .thenSucceed();
    }

    /**
     * A working link (low power on red lights the lamp). With the switch off (a test-only override, never the config):
     * a network pass gives the lamp 0 and marks the port broken, the screen builds, the Binder neither unlinks it nor
     * links another ward, and the link stays saved; switched on again it works as before.
     */
    static void switchOff(GameTestHelper h) {
        WeaveBuiltIns.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        WardCrystalTile w = ward(h, new BlockPos(1, 1, 1), false);
        WardCrystalTile other = ward(h, new BlockPos(7, 1, 1), false);
        WeaveTile relay = WeaveGameTests.place(h, false, 1, new BlockPos(1, 1, 4));
        WeaveTile io = WeaveGameTests.place(h, true, 0, new BlockPos(4, 1, 4));
        h.setBlock(new BlockPos(5, 1, 4), Blocks.REDSTONE_LAMP);
        io.test().sideForTest(Direction.EAST, true, RED);
        relay.test().linkForTest(io);
        relay.test().builtInForTest(p, w.getBlockPos());
        relay.test().portForTest(p, 0, WeaveBuiltIns.WARD_LOW, RED);
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(io.sideOutput(Direction.EAST), 15, "the lamp side"))
                .thenExecute(() -> WeaveBuiltIns.withSwitchForTest(false, () -> {
                    h.assertFalse(WeaveBuiltIns.enabled(), "the override is off");
                    WeaveNet.recompute(relay);
                    h.assertValueEqual(io.sideOutput(Direction.EAST), 0, "off: the port gives 0");
                    h.assertValueEqual(relay.test().portState(0, WeaveBuiltIns.WARD_LOW)[3], 1, "off: the port shows as not working");
                    h.assertTrue(relay.screenState(p).getAsJsonArray("bi").size() == 1, "the screen still lists it");
                    relay.test().builtInForTest(p, w.getBlockPos());
                    h.assertValueEqual(relay.builtInLinks(), List.of(w.getBlockPos()), "off: the Binder does not unlink it");
                    relay.test().builtInForTest(p, other.getBlockPos());
                    h.assertTrue(other.weaveRelay() == null && relay.builtInLinks().size() == 1, "off: the Binder links nothing new");
                    h.assertValueEqual(w.weaveRelay(), relay.getBlockPos(), "the link stays saved on the ward");
                }))
                .thenExecute(() -> {
                    WeaveNet.recompute(relay);
                    h.assertValueEqual(io.sideOutput(Direction.EAST), 15, "on again: it works as before");
                })
                .thenExecute(WeaveBuiltIns::releaseForTest)
                .thenSucceed();
    }

    /**
     * Breaking the ward drops it from the Relay; breaking the Relay makes a second ward forget it. A one-way link (left
     * while one end was not loaded) is dropped on each end by its slow check (#658's rule).
     */
    static void breakCleanup(GameTestHelper h) {
        WeaveBuiltIns.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        WeaveTile relay = WeaveGameTests.place(h, false, 0, new BlockPos(1, 1, 1));
        WeaveTile relay2 = WeaveGameTests.place(h, false, 0, new BlockPos(1, 1, 7));
        WardCrystalTile a = ward(h, new BlockPos(5, 1, 1), false), b = ward(h, new BlockPos(5, 1, 4), false);
        WardCrystalTile c = ward(h, new BlockPos(5, 1, 7), false);
        relay.test().builtInForTest(p, a.getBlockPos());
        relay2.test().builtInForTest(p, b.getBlockPos());
        relay2.test().builtInForTest(p, c.getBlockPos());
        h.assertTrue(relay.builtInLinks().size() == 1 && relay2.builtInLinks().size() == 2, "three links made");
        h.destroyBlock(new BlockPos(5, 1, 1));
        h.assertTrue(relay.builtInLinks().isEmpty(), "the broken ward left the Relay");
        h.destroyBlock(new BlockPos(1, 1, 7));
        h.assertTrue(b.weaveRelay() == null && c.weaveRelay() == null, "the wards forgot the broken Relay");
        // one-way on each side: the ward lists a Relay that does not list it, and a Relay lists a ward that does not list it
        WardCrystalTile d = ward(h, new BlockPos(7, 1, 4), false);
        relay.test().builtInForTest(p, d.getBlockPos());
        d.setWeaveRelay(null); // as if the ward had been broken and placed again while the Relay was away
        b.setWeaveRelay(relay.getBlockPos()); // as if the Relay had dropped it while the ward was away
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(relay.builtInLinks().isEmpty(), "the Relay still lists a ward that does not list it"))
                .thenWaitUntil(() -> h.assertTrue(b.weaveRelay() == null, "the ward still lists a Relay that does not list it"))
                .thenExecute(WeaveBuiltIns::releaseForTest)
                .thenSucceed();
    }
}

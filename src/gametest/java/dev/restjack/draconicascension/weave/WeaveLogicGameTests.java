package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;

import java.util.List;

/**
 * #670: Weave Logic Cards. Two levers on one I/O through an AND card to a lamp at a linked I/O, all on Weave colours;
 * a Timer's pulses; a NOT card fed its own output (a loop) settles a pass at a time and the clock guard holds it;
 * settings and state through a save and Take; the switch off (an override, never the shared config). The switch is
 * held on for these tests only ({@link WeaveLogicCards#holdOnForTest}).
 */
public final class WeaveLogicGameTests {
    private WeaveLogicGameTests() {}

    private static final int RED = DyeColor.RED.getId(), BLUE = DyeColor.BLUE.getId(), GREEN = DyeColor.GREEN.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_logic_and_lamp", DAGameTests.AIR_9x5x9, 200, WeaveLogicGameTests::andLamp),
                new DAGameTests.Test("weave_logic_timer", DAGameTests.AIR_9x5x9, 200, WeaveLogicGameTests::timer),
                new DAGameTests.Test("weave_logic_loop", DAGameTests.AIR_9x5x9, 200, WeaveLogicGameTests::loop),
                new DAGameTests.Test("weave_logic_save_take", DAGameTests.AIR_9x5x9, 40, WeaveLogicGameTests::saveTake),
                new DAGameTests.Test("weave_logic_switch_off", DAGameTests.AIR_9x5x9, 200, WeaveLogicGameTests::switchOff));
    }

    private static BlockPos lever(GameTestHelper h, BlockPos at) {
        h.setBlock(at.below(), Blocks.STONE);
        h.setBlock(at, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        return at;
    }

    private static void flip(GameTestHelper h, BlockPos lever, boolean on) {
        h.setBlock(lever, h.getBlockState(lever).setValue(LeverBlock.POWERED, on));
    }

    /** A with a lever on red (west) and one on blue (north); B linked, its east lamp on green; A's AND card: red and blue to green. */
    private record AndRig(WeaveTile a, WeaveTile b, BlockPos leverA, BlockPos leverB, BlockPos lamp, ServerPlayer p) {}

    private static AndRig andRig(GameTestHelper h) {
        ServerPlayer p = WeaveGameTests.player(h);
        WeaveTile a = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 4));
        WeaveTile b = WeaveGameTests.place(h, true, 0, new BlockPos(6, 1, 4));
        BlockPos la = lever(h, new BlockPos(0, 1, 4)), lb = lever(h, new BlockPos(1, 1, 3)), lamp = new BlockPos(7, 1, 4);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        a.test().sideForTest(Direction.WEST, false, RED);
        a.test().sideForTest(Direction.NORTH, false, BLUE);
        b.test().sideForTest(Direction.EAST, true, GREEN);
        a.test().linkForTest(b);
        a.test().logicForTest(p, new WeaveGates.Settings(WeaveGates.Gate.AND, RED, BLUE, GREEN, 0, 0));
        return new AndRig(a, b, la, lb, lamp, p);
    }

    static void andLamp(GameTestHelper h) {
        WeaveLogicCards.holdOnForTest();
        AndRig r = andRig(h);
        h.assertValueEqual(r.a().test().logicCards().size(), 1, "the card went in");
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> h.assertFalse(WeaveGameTests.lit(h, r.lamp()), "lamp on before any lever"))
                .thenExecute(() -> flip(h, r.leverA(), true))
                .thenIdle(3)
                .thenExecute(() -> {
                    h.assertValueEqual(r.a().channels()[RED], 15, "red on");
                    h.assertFalse(WeaveGameTests.lit(h, r.lamp()), "one lever: AND stays off");
                    flip(h, r.leverB(), true);
                })
                .thenWaitUntil(() -> h.assertTrue(WeaveGameTests.lit(h, r.lamp()), "both levers: the lamp lights over the Weave"))
                .thenExecute(() -> {
                    h.assertValueEqual(r.b().channels()[GREEN], 15, "green is 15 at B");
                    int[] j = r.a().logicParts();
                    h.assertTrue(j.length == 11 && j[6] == 15 && j[7] == 15 && j[8] == 15, "Jade: reads 15 and 15, gives 15");
                    flip(h, r.leverA(), false);
                })
                .thenWaitUntil(() -> h.assertFalse(WeaveGameTests.lit(h, r.lamp()), "a lever off: the lamp goes off"))
                .thenExecute(WeaveLogicCards::releaseForTest)
                .thenSucceed();
    }

    /** A Timer of 20 ticks on green, a lamp side on green: on for 10, off for 10, on again 20 ticks after it first came on. */
    static void timer(GameTestHelper h) {
        WeaveLogicCards.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        WeaveTile io = WeaveGameTests.place(h, true, 0, new BlockPos(4, 1, 4));
        h.setBlock(new BlockPos(5, 1, 4), Blocks.REDSTONE_LAMP);
        io.test().sideForTest(Direction.EAST, true, GREEN);
        io.test().logicForTest(p, new WeaveGates.Settings(WeaveGates.Gate.TIMER, RED, WeaveGates.NONE, GREEN, 20, 0));
        long[] t = new long[3];
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(io.sideOutput(Direction.EAST), 15, "timer on"))
                .thenWaitUntil(() -> h.assertValueEqual(io.sideOutput(Direction.EAST), 0, "timer off"))
                .thenExecute(() -> t[0] = h.getLevel().getGameTime())
                .thenWaitUntil(() -> h.assertValueEqual(io.sideOutput(Direction.EAST), 15, "timer on again"))
                .thenExecute(() -> t[1] = h.getLevel().getGameTime())
                .thenWaitUntil(() -> h.assertValueEqual(io.sideOutput(Direction.EAST), 0, "timer off again"))
                .thenExecute(() -> {
                    t[2] = h.getLevel().getGameTime();
                    h.assertTrue(Math.abs(t[1] - t[0] - 10) <= 1, "off for " + (t[1] - t[0]) + " ticks, not 10");
                    h.assertTrue(Math.abs(t[2] - t[1] - 10) <= 1, "on for " + (t[2] - t[1]) + " ticks, not 10");
                })
                .thenExecute(WeaveLogicCards::releaseForTest)
                .thenSucceed();
    }

    /**
     * NOT(green) to green: a loop. It flips once per pass (the network runs again next tick, never twice in one tick),
     * the clock guard holds it once it changed clockLimit times in a second, it stays put while held, and it runs
     * again the next second.
     */
    static void loop(GameTestHelper h) {
        WeaveLogicCards.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        WeaveTile io = WeaveGameTests.place(h, true, 0, new BlockPos(4, 1, 4));
        io.test().logicForTest(p, new WeaveGates.Settings(WeaveGates.Gate.NOT, GREEN, WeaveGates.NONE, GREEN, 0, 0));
        int[] seen = new int[2];
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(io.test().logicCards().getFirst().st.held, "the clock guard holds the loop"))
                .thenExecute(() -> {
                    WeaveGates.State st = io.test().logicCards().getFirst().st;
                    h.assertValueEqual(st.changes, WeaveConfig.tuning().clockLimit(), "held after clockLimit changes");
                    seen[0] = st.output;
                    seen[1] = io.channels()[GREEN];
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    h.assertValueEqual(io.test().logicCards().getFirst().st.output, seen[0], "held: the output stays");
                    h.assertValueEqual(io.channels()[GREEN], seen[1], "held: the colour stays");
                    h.assertFalse(io.test().dirtyForTest(), "held: no pass waiting");
                })
                .thenWaitUntil(() -> h.assertFalse(io.test().logicCards().getFirst().st.held, "it runs again the next second"))
                .thenExecute(WeaveLogicCards::releaseForTest)
                .thenSucceed();
    }

    /** A Counter's settings and count go through a save; Take gives the card back with its settings and frees the slot. */
    static void saveTake(GameTestHelper h) {
        WeaveLogicCards.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        WeaveTile io = WeaveGameTests.place(h, true, 1, new BlockPos(1, 1, 1));
        WeaveGates.Settings s = new WeaveGates.Settings(WeaveGates.Gate.COUNTER, RED, BLUE, GREEN, 5, 0);
        io.test().logicForTest(p, s);
        io.test().logicCards().getFirst().st.count = 3;
        CompoundTag tag = new CompoundTag();
        io.writeExtraNBT(tag);
        WeaveTile copy = WeaveGameTests.place(h, true, 1, new BlockPos(5, 1, 5));
        copy.readExtraNBT(tag);
        h.assertValueEqual(copy.test().logicCards().size(), 1, "the card loads back");
        h.assertValueEqual(copy.test().logicCards().getFirst().s, s, "its settings load back");
        h.assertValueEqual(copy.test().logicCards().getFirst().st.count, 3, "its count loads back");
        // the Logic view's clicks: the target up one, then Take
        io.test().logicClick(p, "gn", 0, 1);
        h.assertValueEqual(io.test().logicCards().getFirst().s.n(), 6, "the target steps up");
        h.assertValueEqual(io.test().logicCards().getFirst().st.count, 3, "a number change keeps the count");
        io.test().logicClick(p, "gtake", 0, 1);
        h.assertTrue(io.test().logicCards().isEmpty(), "the slot is free");
        ItemStack back = ItemStack.EMPTY;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++)
            if (p.getInventory().getItem(i).getItem() instanceof WeaveLogicCardItem) back = p.getInventory().getItem(i);
        h.assertFalse(back.isEmpty(), "the card came back to the player");
        h.assertValueEqual(WeaveLogicCardItem.settings(back), s.withNumber(6), "it keeps its settings");
        // a Wyvern I/O has 4 slots: the fifth card is refused
        for (int k = 0; k < 5; k++) io.test().logicForTest(p, s);
        h.assertValueEqual(io.test().logicCards().size(), 4, "four slots on a Wyvern I/O");
        WeaveLogicCards.releaseForTest();
        h.succeed();
    }

    /** The AND rig lights its lamp; with the switch off (an override) the card gives 0, no card goes in, and on again it works. */
    static void switchOff(GameTestHelper h) {
        WeaveLogicCards.holdOnForTest();
        AndRig r = andRig(h);
        h.startSequence()
                .thenExecute(() -> {
                    flip(h, r.leverA(), true);
                    flip(h, r.leverB(), true);
                })
                .thenWaitUntil(() -> h.assertValueEqual(r.b().sideOutput(Direction.EAST), 15, "the lamp side is on"))
                .thenExecute(() -> WeaveLogicCards.withSwitchForTest(false, () -> {
                    h.assertFalse(WeaveLogicCards.enabled(), "the override is off");
                    WeaveNet.recompute(r.a());
                    h.assertValueEqual(r.b().sideOutput(Direction.EAST), 0, "off: the card gives 0");
                    h.assertValueEqual(r.a().logicParts()[10], 3, "off: Jade says switched off");
                    r.a().test().logicForTest(r.p(), WeaveGates.Settings.DEFAULT);
                    h.assertValueEqual(r.a().test().logicCards().size(), 1, "off: no card goes in");
                    h.assertFalse(r.a().screenState(r.p()).get("gon").getAsBoolean(), "the screen says off");
                }))
                .thenExecute(() -> {
                    WeaveNet.recompute(r.a());
                    h.assertValueEqual(r.b().sideOutput(Direction.EAST), 15, "on again: it works as before");
                })
                .thenExecute(WeaveLogicCards::releaseForTest)
                .thenSucceed();
    }
}

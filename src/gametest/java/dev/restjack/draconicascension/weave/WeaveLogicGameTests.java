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
                new DAGameTests.Test("weave_logic_switch_off", DAGameTests.AIR_9x5x9, 200, WeaveLogicGameTests::switchOff),
                new DAGameTests.Test("weave_logic_lower_tier", DAGameTests.AIR_9x5x9, 40, WeaveLogicGameTests::lowerTier), // #685
                new DAGameTests.Test("weave_logic_click_ids", DAGameTests.AIR_9x5x9, 40, WeaveLogicGameTests::clickIds)); // #685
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

    /**
     * #685: a card set in a high-tier I/O goes into a Drake I/O: every colour the Drake tier can't use moves to one it
     * can (A and Out on one colour stay on one colour); a card that fits goes in as it is.
     */
    static void lowerTier(GameTestHelper h) {
        WeaveLogicCards.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        WeaveTile drake = WeaveGameTests.place(h, true, 0, new BlockPos(1, 1, 1));
        WeaveLogic.Tuning u = drake.tuning();
        int high = -1; // the last colour in channel order: no Drake I/O has it unless the server gives it all 16
        for (int c : WeaveLogic.ORDER) if (!WeaveLogic.colourAllowed(u, 0, c)) high = c;
        if (high < 0) { // this server lets a Drake I/O use every colour: nothing to move
            WeaveLogicCards.releaseForTest();
            h.succeed();
            return;
        }
        WeaveGates.Settings s = new WeaveGates.Settings(WeaveGates.Gate.AND, high, RED, high, 0, 0);
        drake.test().logicForTest(p, s);
        WeaveGates.Settings in = drake.test().logicCards().getFirst().s;
        h.assertTrue(WeaveLogic.colourAllowed(u, 0, in.a()), "A moved to a Drake colour: " + in.a());
        h.assertTrue(WeaveLogic.colourAllowed(u, 0, in.out()), "Out moved to a Drake colour: " + in.out());
        h.assertValueEqual(in.a(), in.out(), "A and Out still share a colour");
        h.assertValueEqual(in.b(), RED, "B fitted already and stays");
        h.assertValueEqual(in.gate(), s.gate(), "the gate stays");
        WeaveGates.Settings fits = new WeaveGates.Settings(WeaveGates.Gate.OR, RED, BLUE, GREEN, 0, 0);
        drake.test().logicForTest(p, fits);
        h.assertValueEqual(drake.test().logicCards().get(1).s, fits, "a card that fits goes in as it is");
        WeaveLogicCards.releaseForTest();
        h.succeed();
    }

    /**
     * #685: Logic view clicks name a card by its id, not its slot. Three cards; one player takes the first out. Another
     * player's screen still shows the old list and clicks Take on what it shows as the second card: that card comes out,
     * not the one that moved up into its slot. A click on a card that is gone changes nothing.
     */
    static void clickIds(GameTestHelper h) {
        WeaveLogicCards.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        WeaveTile io = WeaveGameTests.place(h, true, 1, new BlockPos(1, 1, 1));
        WeaveGates.Settings s0 = new WeaveGates.Settings(WeaveGates.Gate.AND, RED, BLUE, GREEN, 0, 0),
                s1 = new WeaveGates.Settings(WeaveGates.Gate.OR, RED, BLUE, GREEN, 0, 0),
                s2 = new WeaveGates.Settings(WeaveGates.Gate.XOR, RED, BLUE, GREEN, 0, 0);
        for (WeaveGates.Settings s : List.of(s0, s1, s2)) io.test().logicForTest(p, s);
        List<WeaveGates.Card> before = List.copyOf(io.test().logicCards());
        h.assertValueEqual(before.size(), 3, "three cards in");
        h.assertTrue(before.get(0).id != before.get(1).id && before.get(1).id != before.get(2).id, "each card has its own id");
        // the ids go to the screen
        var lg = io.screenState(p).getAsJsonArray("lg");
        h.assertValueEqual(lg.get(1).getAsJsonObject().get("id").getAsInt(), before.get(1).id, "the screen gets the second card's id");
        io.test().logicClickId(p, "gtake", before.get(0).id, 1); // the first player takes card 1
        io.test().logicClickId(p, "gtake", before.get(1).id, 1); // the second player's screen still shows the old list
        h.assertValueEqual(io.test().logicCards().size(), 1, "one card left");
        h.assertValueEqual(io.test().logicCards().getFirst().s, s2, "the clicked card came out, not the one that moved up");
        io.test().logicClickId(p, "ggate", before.get(0).id, 1);
        io.test().logicClickId(p, "gtake", before.get(1).id, 1);
        h.assertValueEqual(io.test().logicCards().size(), 1, "clicks on cards that are gone do nothing");
        h.assertValueEqual(io.test().logicCards().getFirst().s, s2, "and change no other card");
        WeaveLogicCards.releaseForTest();
        h.succeed();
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

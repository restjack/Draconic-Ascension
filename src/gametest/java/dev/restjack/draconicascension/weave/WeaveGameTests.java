package dev.restjack.draconicascension.weave;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * Crystal Weave GameTests (#80): a lever-to-lamp link over the Weave, a wireless card, both ways through a Relay
 * (and the chain cut when the Relay goes, as for an unloaded one), strongest wins and the comparator, the clock guard,
 * sides guessed from the block, and a stranger's screen clicks.
 */
public final class WeaveGameTests {
    private WeaveGameTests() {}

    private static final int RED = DyeColor.RED.getId(), BLUE = DyeColor.BLUE.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_redstone_send", DAGameTests.AIR_9x5x9, 100, WeaveGameTests::send),
                new DAGameTests.Test("weave_remote_target", DAGameTests.AIR_9x5x9, 100, WeaveGameTests::remote),
                new DAGameTests.Test("weave_relay_both_ways", DAGameTests.AIR_9x5x9, 140, WeaveGameTests::bothWays),
                new DAGameTests.Test("weave_strongest_wins", DAGameTests.AIR_9x5x9, 60, WeaveGameTests::strongest),
                new DAGameTests.Test("weave_clock_guard", DAGameTests.AIR_5x4x5, 100, WeaveGameTests::clockGuard),
                new DAGameTests.Test("weave_auto_sides", DAGameTests.AIR_9x5x9, 100, WeaveGameTests::autoSides),
                new DAGameTests.Test("weave_team_lock", DAGameTests.AIR_5x4x5, 20, WeaveGameTests::teamLock));
    }

    static WeaveTile place(GameTestHelper h, boolean io, int tier, BlockPos at) {
        h.setBlock(at, (io ? Weave.IOS : Weave.RELAYS).get(tier).get());
        return h.getBlockEntity(at, WeaveTile.class);
    }

    static boolean lit(GameTestHelper h, BlockPos lamp) {
        return h.getBlockState(lamp).getValue(RedstoneLampBlock.LIT);
    }

    /** Redstone block on A's east side, lamp on B's west side, both on red: the lamp follows the block. */
    static void send(GameTestHelper h) {
        WeaveTile a = place(h, true, 0, new BlockPos(1, 1, 4));
        WeaveTile b = place(h, true, 0, new BlockPos(7, 1, 4));
        BlockPos source = new BlockPos(2, 1, 4), lamp = new BlockPos(6, 1, 4);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        a.test().sideForTest(Direction.EAST, false, RED);
        b.test().sideForTest(Direction.WEST, true, RED);
        a.test().linkForTest(b);
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> h.assertFalse(lit(h, lamp), "lamp on before any signal"))
                .thenExecute(() -> h.setBlock(source, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> h.assertTrue(lit(h, lamp), "lamp not lit by the Weave"))
                .thenExecute(() -> {
                    h.assertTrue(b.sideOutput(Direction.WEST) == 15, "B gives " + b.sideOutput(Direction.WEST) + " west");
                    h.assertTrue(b.channels()[RED] == 15, "red not 15 on B");
                    h.setBlock(source, Blocks.AIR);
                })
                .thenWaitUntil(() -> h.assertFalse(lit(h, lamp), "lamp still lit after the source went"))
                .thenSucceed();
    }

    /** A lever three blocks from A (not touching it), Binder-linked as remote target 1, read In: flipping it lights B's lamp. Remote targets are In only. */
    static void remote(GameTestHelper h) {
        BlockPos lever = new BlockPos(1, 1, 1);
        h.setBlock(lever.below(), Blocks.STONE);
        h.setBlock(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        WeaveTile a = place(h, true, 0, new BlockPos(3, 1, 4));
        WeaveTile b = place(h, true, 0, new BlockPos(7, 1, 4));
        BlockPos lamp = new BlockPos(6, 1, 4);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        a.test().wirelessForTest(h.absolutePos(lever), RED);
        b.test().sideForTest(Direction.WEST, true, RED);
        a.test().linkForTest(b);
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> h.setBlock(lever, h.getBlockState(lever).setValue(LeverBlock.POWERED, true)))
                .thenWaitUntil(() -> h.assertTrue(lit(h, lamp), "lamp not lit by the remote lever"))
                .thenExecute(() -> {
                    h.assertTrue(a.cardValue(6) == 15, "wireless reading " + a.cardValue(6));
                    h.setBlock(lever, h.getBlockState(lever).setValue(LeverBlock.POWERED, false));
                })
                .thenWaitUntil(() -> h.assertFalse(lit(h, lamp), "lamp still lit after the lever went off"))
                .thenSucceed();
    }

    /** A -> Relay -> B on red, B -> Relay -> A on blue; breaking the Relay cuts the chain (B's red goes to 0). */
    static void bothWays(GameTestHelper h) {
        WeaveTile a = place(h, true, 1, new BlockPos(1, 1, 4));
        WeaveTile r = place(h, false, 1, new BlockPos(4, 1, 4));
        WeaveTile b = place(h, true, 1, new BlockPos(7, 1, 4));
        BlockPos lampA = new BlockPos(1, 1, 5), lampB = new BlockPos(7, 1, 5);
        h.setBlock(lampA, Blocks.REDSTONE_LAMP);
        h.setBlock(lampB, Blocks.REDSTONE_LAMP);
        a.test().sideForTest(Direction.NORTH, false, RED);
        a.test().sideForTest(Direction.SOUTH, true, BLUE);
        b.test().sideForTest(Direction.NORTH, false, BLUE);
        b.test().sideForTest(Direction.SOUTH, true, RED);
        a.test().linkForTest(r);
        r.test().linkForTest(b);
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> h.setBlock(new BlockPos(1, 1, 3), Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> h.assertTrue(lit(h, lampB), "red did not reach B through the Relay"))
                .thenExecute(() -> {
                    h.assertFalse(lit(h, lampA), "blue on before B sends it");
                    h.assertTrue(r.channels()[RED] == 15, "the Relay doesn't know red");
                    h.setBlock(new BlockPos(7, 1, 3), Blocks.REDSTONE_BLOCK);
                })
                .thenWaitUntil(() -> h.assertTrue(lit(h, lampA), "blue did not come back to A"))
                .thenExecute(() -> h.setBlock(new BlockPos(4, 1, 4), Blocks.AIR))
                .thenWaitUntil(() -> h.assertFalse(lit(h, lampB), "B still gets red with the Relay gone"))
                .thenExecute(() -> h.assertTrue(b.links().isEmpty(), "B kept its link to the broken Relay"))
                .thenSucceed();
    }

    /** Two In cards on red reading 14 and 13 (dust lines from redstone blocks): red is 14, so is the comparator. */
    static void strongest(GameTestHelper h) {
        BlockPos at = new BlockPos(4, 1, 4);
        for (int z = 1; z <= 7; z++) h.setBlock(new BlockPos(4, 0, z), Blocks.STONE);
        WeaveTile a = place(h, true, 2, at);
        h.setBlock(new BlockPos(4, 1, 1), Blocks.REDSTONE_BLOCK);
        h.setBlock(new BlockPos(4, 1, 2), Blocks.REDSTONE_WIRE);
        h.setBlock(new BlockPos(4, 1, 3), Blocks.REDSTONE_WIRE); // 14 into the I/O's north side
        h.setBlock(new BlockPos(4, 1, 8), Blocks.REDSTONE_BLOCK);
        for (int z = 5; z <= 7; z++) h.setBlock(new BlockPos(4, 1, z), Blocks.REDSTONE_WIRE); // 13 into its south side
        a.test().sideForTest(Direction.NORTH, false, RED);
        a.test().sideForTest(Direction.SOUTH, false, RED);
        a.test().sideForTest(Direction.EAST, true, RED);
        BlockPos abs = h.absolutePos(at);
        h.succeedWhen(() -> {
            int n = Direction.NORTH.ordinal(), s = Direction.SOUTH.ordinal();
            h.assertTrue(a.cardValue(n) == 14, "north reading " + a.cardValue(n));
            h.assertTrue(a.cardValue(s) == 13, "south reading " + a.cardValue(s));
            h.assertTrue(a.channels()[RED] == 14, "red is " + a.channels()[RED]);
            h.assertTrue(a.sideOutput(Direction.EAST) == 14, "east output " + a.sideOutput(Direction.EAST));
            int cmp = h.getLevel().getBlockState(abs).getAnalogOutputSignal(h.getLevel(), abs, Direction.EAST);
            h.assertTrue(cmp == 14, "comparator " + cmp);
        });
    }

    /**
     * No settings at all: a lever next to A guesses In, a lamp next to B guesses Out, both on red, so linking them is
     * enough. A side the player set keeps its mode when the block changes; "auto" makes it follow the block again.
     */
    static void autoSides(GameTestHelper h) {
        WeaveTile a = place(h, true, 0, new BlockPos(1, 1, 4));
        WeaveTile b = place(h, true, 0, new BlockPos(7, 1, 4));
        BlockPos lever = new BlockPos(2, 1, 4), lamp = new BlockPos(6, 1, 4);
        h.setBlock(lever.below(), Blocks.STONE);
        h.setBlock(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        a.test().linkForTest(b);
        int east = Direction.EAST.ordinal(), west = Direction.WEST.ordinal();
        h.startSequence()
                .thenWaitUntil(() -> {
                    h.assertTrue(a.rowOn(east) && !a.card(east).out(), "lever side not In");
                    h.assertTrue(b.rowOn(west) && b.card(west).out(), "lamp side not Out");
                    h.assertFalse(a.rowOn(Direction.NORTH.ordinal()), "an empty side is not Off");
                })
                .thenExecute(() -> h.setBlock(lever, h.getBlockState(lever).setValue(LeverBlock.POWERED, true)))
                .thenWaitUntil(() -> h.assertTrue(lit(h, lamp), "lamp not lit by the guessed sides"))
                .thenExecute(() -> {
                    ServerPlayer p = player(h);
                    clickMode(b, p, west, WeaveSides.OFF); // Out -> Off, set by the player
                    h.setBlock(lamp, Blocks.AIR);
                    h.setBlock(lamp, Blocks.REDSTONE_LAMP);
                    h.assertFalse(b.rowOn(west), "a set side changed with the block");
                    click(b, p, "auto", west);
                    h.assertTrue(b.rowOn(west) && b.card(west).out() && !b.rowSet(west), "auto did not follow the lamp");
                })
                .thenSucceed();
    }

    /** A source flipped every tick drives an Out card: the clock guard holds it. */
    static void clockGuard(GameTestHelper h) {
        WeaveTile a = place(h, true, 0, new BlockPos(2, 1, 2));
        BlockPos source = new BlockPos(3, 1, 2);
        a.test().sideForTest(Direction.EAST, false, RED);
        a.test().sideForTest(Direction.WEST, true, RED);
        int[] tick = {0};
        h.onEachTick(() -> h.setBlock(source, ++tick[0] % 2 == 0 ? Blocks.REDSTONE_BLOCK : Blocks.AIR));
        h.succeedWhen(() -> h.assertTrue(a.cardHeld(Direction.WEST.ordinal()), "the Out side was not held after " + tick[0] + " ticks"));
    }

    /** The first editor claims an unowned I/O; a stranger's clicks then change nothing; the owner's lock is owner-only. */
    static void teamLock(GameTestHelper h) {
        WeaveTile a = place(h, true, 0, new BlockPos(2, 1, 2));
        a.test().sideForTest(Direction.EAST, false, RED);
        ServerPlayer owner = player(h), stranger = player(h);
        int east = Direction.EAST.ordinal();
        click(a, owner, "mode", east);
        h.assertTrue(a.card(east).out(), "the owner's click did nothing");
        click(a, stranger, "mode", east);
        click(a, stranger, "lock", -1);
        h.assertTrue(a.card(east).out() && a.rowOn(east), "a stranger switched the side");
        h.assertTrue(a.ownerName().equals(owner.getGameProfile().name()), "owner not claimed: " + a.ownerName());
        h.assertFalse(a.screenState(stranger).get("edit").getAsBoolean(), "the stranger's screen says edit");
        h.assertTrue(a.screenState(stranger).get("name").getAsString().isEmpty(), "the stranger sees the name");
        click(a, owner, "lock", -1);
        h.assertTrue(a.screenState(owner).get("lock").getAsBoolean(), "the owner could not lock it");
        h.succeed();
    }

    static ServerPlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-test-" + id.toString().substring(0, 8)));
    }

    /** #187: the side's redstone mode strip: Off / In / Out / Both. */
    static void clickMode(WeaveTile t, ServerPlayer p, int i, int mode) {
        JsonObject m = new JsonObject();
        m.addProperty("a", "mode");
        m.addProperty("i", i);
        m.addProperty("m", mode);
        t.action(p, m);
    }

    /** #187: a setting of one direction ({@code dir}) of side {@code i}'s {@code type}, with the value {@code v}. */
    static void clickDir(WeaveTile t, ServerPlayer p, int i, int type, int dir, String action, Object v) {
        JsonObject m = new JsonObject();
        m.addProperty("a", action);
        m.addProperty("i", i);
        m.addProperty("t", type);
        m.addProperty("dir", dir);
        if (v instanceof Number n) m.addProperty("v", n);
        else if (v instanceof Boolean x) m.addProperty("v", x);
        else if (v != null) m.addProperty("v", v.toString());
        t.action(p, m);
    }

    static void click(WeaveTile t, ServerPlayer p, String action, int i) {
        JsonObject m = new JsonObject();
        m.addProperty("a", action);
        if (i >= 0) m.addProperty("i", i);
        m.addProperty("d", 1);
        t.action(p, m);
    }
}

package dev.restjack.draconicascension.grinder;

import codechicken.lib.data.MCDataByteBuf;
import codechicken.lib.data.MCDataInput;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/**
 * Mob Grinder XP request GameTest (job 22, part C, run 3). The take / store request is a private packet handler
 * ({@code MobGrinderTile.receiveXpRequest}); the test calls it by reflection with the bytes a client would send, so no
 * main code changes. A rename of the handler fails the test loudly.
 */
public final class GrinderXpGameTests {
    private GrinderXpGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("grinder_xp_requests", DAGameTests.AIR_5x4x5, 40, GrinderXpGameTests::xpRequests));
    }

    static ServerPlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-test-" + id.toString().substring(0, 8)));
    }

    private static Method handler;

    /** Sends the XP packet body (op byte, levels int) to the server-side handler, as {@code player}. */
    static void request(GameTestHelper h, MobGrinderTile t, ServerPlayer player, int op, int levels) {
        try {
            if (handler == null) {
                Method m = MobGrinderTile.class.getDeclaredMethod("receiveXpRequest", MCDataInput.class, ServerPlayer.class);
                m.setAccessible(true);
                handler = m;
            }
            MCDataByteBuf data = new MCDataByteBuf(Unpooled.buffer());
            data.writeByte(op).writeInt(levels);
            handler.invoke(t, data, player);
        } catch (InvocationTargetException e) {
            throw new RuntimeException("XP handler threw for op " + op + ", levels " + levels, e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("MobGrinderTile.receiveXpRequest(MCDataInput, ServerPlayer) not found; update this test", e);
        }
    }

    /** The player's XP in points (level + progress), as the handler counts it. */
    static long points(ServerPlayer p) {
        return GrinderLogic.totalXp(p.experienceLevel) + Math.round(p.experienceProgress * p.getXpNeededForNextLevel());
    }

    /** Equal within 2 points (the player's progress is a float). */
    static void near(GameTestHelper h, long actual, long expected, String what) {
        h.assertTrue(Math.abs(actual - expected) <= 2, what + ": expected " + expected + ", got " + actual);
    }

    static void xpRequests(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 1, 2);
        ServerPlayer owner = player(h);
        ItemStack stack = new ItemStack(MobGrinders.ITEM_LIST.get(GrinderLogic.WYVERN).get());
        owner.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.placeAt(owner, stack, at.below(), Direction.UP);
        MobGrinderTile t = h.getBlockEntity(at, MobGrinderTile.class);
        h.assertTrue(owner.getUUID().equals(t.owner.get()), "grinder owner is not the placer");
        int tank = t.tankSize();
        h.assertTrue(tank >= 2_000, "tank too small for the test: " + tank);
        h.assertValueEqual(t.xp(), 0, "new grinder XP");

        // 1. store "all" with a huge client number: clamped to 10,000 levels, so every level of a level-30 player moves
        owner.setExperienceLevels(30);
        long start = points(owner);
        h.assertValueEqual(start, GrinderLogic.totalXp(30), "level 30 in points");
        h.assertValueEqual(GrinderLogic.clampLevels(Integer.MAX_VALUE), GrinderLogic.MAX_REQUEST_LEVELS, "clamp of Integer.MAX_VALUE");
        request(h, t, owner, MobGrinderTile.XP_STORE, Integer.MAX_VALUE);
        h.assertValueEqual(t.xp(), (int) start, "tank after storing Integer.MAX_VALUE levels from level 30");
        h.assertValueEqual(owner.experienceLevel, 0, "owner level after storing all");
        h.assertValueEqual(points(owner), 0L, "owner points after storing all");

        // 2. a neighbour may neither drain nor fill the tank
        ServerPlayer neighbour = player(h);
        neighbour.setExperienceLevels(5);
        long nb = points(neighbour);
        request(h, t, neighbour, MobGrinderTile.XP_TAKE, 0);
        request(h, t, neighbour, MobGrinderTile.XP_TAKE, Integer.MAX_VALUE);
        request(h, t, neighbour, MobGrinderTile.XP_STORE, 0);
        h.assertValueEqual(t.xp(), (int) start, "tank after the neighbour's requests");
        h.assertValueEqual(points(neighbour), nb, "neighbour points after refused requests");

        // 3. take with a huge number: the whole tank, never below 0, and nothing is lost
        request(h, t, owner, MobGrinderTile.XP_TAKE, Integer.MAX_VALUE);
        h.assertValueEqual(t.xp(), 0, "tank after taking Integer.MAX_VALUE levels");
        near(h, points(owner), start, "owner points after taking it all back");

        // 4. -5 means "all" (clamped to 0): store everything again
        request(h, t, owner, MobGrinderTile.XP_STORE, -5);
        h.assertValueEqual(t.xp(), (int) start, "tank after storing -5 (= all)");
        h.assertValueEqual(points(owner), 0L, "owner points after storing -5 (= all)");

        // 5. take one level at a time: every step moves XP, the tank never goes below 0, and the loop ends at 0
        int steps = 0;
        while (t.xp() > 0) {
            int before = t.xp();
            request(h, t, owner, MobGrinderTile.XP_TAKE, 1);
            steps++;
            h.assertTrue(t.xp() < before, "take 1 level moved nothing at step " + steps + " (tank " + before + ")");
            h.assertTrue(t.xp() >= 0, "tank went below 0: " + t.xp());
            h.assertTrue(steps <= 30, "taking one level at a time from level 0 needed more than 30 steps");
            near(h, points(owner) + t.xp(), start, "points (player + tank) at step " + steps);
        }
        h.assertValueEqual(steps, 30, "steps to empty a level-30 tank one level at a time");
        // an empty tank gives nothing more, whatever the number
        request(h, t, owner, MobGrinderTile.XP_TAKE, 1);
        request(h, t, owner, MobGrinderTile.XP_TAKE, Integer.MAX_VALUE);
        request(h, t, owner, MobGrinderTile.XP_TAKE, 0);
        h.assertValueEqual(t.xp(), 0, "empty tank after more takes");
        near(h, points(owner), start, "owner points after taking from an empty tank");

        // 6. a 10,001-level request from a level-10,001 player: the tank fills exactly to its size, no further
        owner.setExperienceLevels(10_001);
        owner.experienceProgress = 0F;
        long big = points(owner);
        request(h, t, owner, MobGrinderTile.XP_STORE, 10_001);
        h.assertValueEqual(t.xp(), tank, "tank after storing 10,001 levels (fills to its size)");
        long after = points(owner);
        h.assertTrue(Math.abs(after + tank - big) <= 2, "points (player + tank) changed: " + big + " -> " + (after + tank));
        h.assertTrue(owner.experienceLevel > 0, "owner level went to " + owner.experienceLevel);
        int levelFull = owner.experienceLevel;
        request(h, t, owner, MobGrinderTile.XP_STORE, 10_001);
        request(h, t, owner, MobGrinderTile.XP_STORE, Integer.MAX_VALUE);
        h.assertValueEqual(t.xp(), tank, "full tank after more stores");
        h.assertValueEqual(owner.experienceLevel, levelFull, "owner level after storing into a full tank");

        // 7. and take it all out again: the tank ends at 0, not below
        request(h, t, owner, MobGrinderTile.XP_TAKE, Integer.MAX_VALUE);
        h.assertValueEqual(t.xp(), 0, "tank after taking a full tank");
        h.assertTrue(Math.abs(points(owner) - big) <= 2, "owner points after taking a full tank: " + points(owner) + ", had " + big);
        h.succeed();
    }
}

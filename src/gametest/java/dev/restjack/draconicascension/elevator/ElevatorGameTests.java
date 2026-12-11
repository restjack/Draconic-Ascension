package dev.restjack.draconicascension.elevator;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * #358: the Elevator Crystal's server handler ({@link ElevatorBlock#use}, what the jump / sneak packet runs) with a
 * fake player in a tall shaft: up and down to the nearest crystal with yaw and pitch kept, energy taken from the crystal
 * left, no move with no energy (Creative needs none), the per-player cooldown, a target with no room skipped or
 * refused, and nothing for a player who is not on a crystal.
 */
public final class ElevatorGameTests {
    private ElevatorGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("elevator_up_and_down", DAGameTests.AIR_5x24x5, 100, ElevatorGameTests::upAndDown),
                new DAGameTests.Test("elevator_no_power", DAGameTests.AIR_5x24x5, 60, ElevatorGameTests::noPower),
                new DAGameTests.Test("elevator_cooldown", DAGameTests.AIR_5x24x5, 60, ElevatorGameTests::cooldown),
                new DAGameTests.Test("elevator_blocked_target", DAGameTests.AIR_5x24x5, 60, ElevatorGameTests::blocked));
    }

    static final int X = 2, Z = 2;

    static ElevatorMath.Tuning u() {
        return ElevatorConfig.tuning();
    }

    /** An Elevator Crystal of {@code tier} (4 = Creative) at height {@code y} of the shaft, holding {@code energy}. */
    static ElevatorTile crystal(GameTestHelper h, int y, int tier, long energy) {
        BlockPos at = new BlockPos(X, y, Z);
        ElevatorBlock b = tier >= ElevatorMath.TIERS ? Elevators.CREATIVE.get() : Elevators.BLOCK_LIST.get(tier).get();
        h.setBlock(at, b.defaultBlockState());
        ElevatorTile t = h.getBlockEntity(at, ElevatorTile.class);
        t.energy.modifyEnergyStored(energy - t.energy.getOPStored());
        return t;
    }

    /** A fake player standing on top of the crystal at height {@code y}, looking a set way. */
    static FakePlayer player(GameTestHelper h, int y) {
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-lift-" + id.toString().substring(0, 6)));
        BlockPos abs = h.absolutePos(new BlockPos(X, y, Z));
        p.snapTo(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 0.5, 123F, 20F);
        return p;
    }

    /** The shaft height the player's feet are on (the crystal under them is one below). */
    static double feet(GameTestHelper h, FakePlayer p) {
        return p.getY() - h.absolutePos(BlockPos.ZERO).getY();
    }

    static void at(GameTestHelper h, FakePlayer p, int crystalY, String what) {
        h.assertTrue(Math.abs(feet(h, p) - (crystalY + 1)) < 1e-6, what + ": on the crystal at " + crystalY + " (feet at " + feet(h, p) + ")");
        BlockPos abs = h.absolutePos(new BlockPos(X, crystalY, Z));
        h.assertTrue(Math.abs(p.getX() - (abs.getX() + 0.5)) < 1e-6 && Math.abs(p.getZ() - (abs.getZ() + 0.5)) < 1e-6, what + ": in its middle");
    }

    /**
     * Crystals at 1, 6 and 12 (Drake, Wyvern, Drake) with a stone floor between 6 and 12: up to the nearest one, up again
     * through the floor, then down; yaw and pitch kept; each trip paid by the crystal left, the others untouched.
     */
    static void upAndDown(GameTestHelper h) {
        long cost = ElevatorMath.cost(u(), 0, false), wyvernCost = ElevatorMath.cost(u(), 1, false), full = 20 * wyvernCost;
        ElevatorTile low = crystal(h, 1, 0, full), mid = crystal(h, 6, 1, full), top = crystal(h, 12, 0, full);
        for (int y = 9; y <= 10; y++) h.setBlock(new BlockPos(X, y, Z), Blocks.STONE);
        FakePlayer p = player(h, 1);
        h.assertValueEqual(ElevatorBlock.use(p, true), ElevatorBlock.Result.MOVED, "jump on the lowest");
        at(h, p, 6, "first trip up");
        h.assertValueEqual(p.getYRot(), 123F, "yaw kept");
        h.assertValueEqual(p.getXRot(), 20F, "pitch kept");
        h.assertValueEqual(low.energy.getOPStored(), full - cost, "the crystal left paid");
        h.assertValueEqual(mid.energy.getOPStored(), full, "the one reached did not");
        int gap = u().cooldown() + 1;
        h.runAfterDelay(gap, () -> {
            h.assertValueEqual(ElevatorBlock.use(p, true), ElevatorBlock.Result.MOVED, "jump on the middle one");
            at(h, p, 12, "through the floor");
            h.assertValueEqual(mid.energy.getOPStored(), full - wyvernCost, "the Wyvern one paid its own cost");
        });
        h.runAfterDelay(2 * gap, () -> {
            h.assertValueEqual(ElevatorBlock.use(p, true), ElevatorBlock.Result.NO_TARGET, "nothing above the top one");
            at(h, p, 12, "stays on top");
        });
        h.runAfterDelay(3 * gap, () -> {
            h.assertValueEqual(ElevatorBlock.use(p, false), ElevatorBlock.Result.MOVED, "sneak on the top one");
            at(h, p, 6, "down again");
            h.assertValueEqual(top.energy.getOPStored(), full - cost, "the top one paid the trip down");
            h.assertValueEqual(low.energy.getOPStored(), full - cost, "the lowest paid only once");
            h.succeed();
        });
    }

    /** No energy: no move and the result says so; one trip's energy: one move and an empty crystal. Creative needs none. */
    static void noPower(GameTestHelper h) {
        long cost = ElevatorMath.cost(u(), 2, false);
        ElevatorTile t = crystal(h, 1, 2, 0);
        crystal(h, 6, 2, 0);
        FakePlayer p = player(h, 1);
        h.assertValueEqual(ElevatorBlock.use(p, true), ElevatorBlock.Result.NO_POWER, "no energy");
        at(h, p, 1, "no move without energy");
        h.runAfterDelay(ElevatorBlock.TRY_GAP + 1, () -> {
            t.energy.modifyEnergyStored(cost);
            h.assertValueEqual(ElevatorBlock.use(p, true), ElevatorBlock.Result.MOVED, "one trip's energy");
            at(h, p, 6, "moved");
            h.assertValueEqual(t.energy.getOPStored(), 0L, "the trip took exactly its cost");
            crystal(h, 12, ElevatorMath.TIERS, 0);
            crystal(h, 18, ElevatorMath.TIERS, 0);
            FakePlayer c = player(h, 12);
            h.assertValueEqual(ElevatorBlock.use(c, true), ElevatorBlock.Result.MOVED, "Creative moves with no energy");
            at(h, c, 18, "Creative trip");
            h.succeed();
        });
    }

    /** After a trip the same player waits the cooldown (another player does not); then it works again. */
    static void cooldown(GameTestHelper h) {
        long full = ElevatorMath.cost(u(), 3, false) * 10;
        crystal(h, 1, 3, full);
        crystal(h, 6, 3, full);
        FakePlayer p = player(h, 1), other = player(h, 1);
        h.assertValueEqual(ElevatorBlock.use(p, true), ElevatorBlock.Result.MOVED, "first trip");
        h.assertValueEqual(ElevatorBlock.use(p, false), ElevatorBlock.Result.COOLDOWN, "the same tick: one jump is one floor");
        at(h, p, 6, "still up");
        h.assertValueEqual(ElevatorBlock.use(other, true), ElevatorBlock.Result.MOVED, "another player is not held back");
        int cd = u().cooldown();
        h.runAfterDelay(cd - 2, () -> h.assertValueEqual(ElevatorBlock.use(p, false), ElevatorBlock.Result.COOLDOWN, "just before the end"));
        h.runAfterDelay(cd + ElevatorBlock.TRY_GAP, () -> {
            h.assertValueEqual(ElevatorBlock.use(p, false), ElevatorBlock.Result.MOVED, "after the cooldown");
            at(h, p, 1, "back down");
            h.succeed();
        });
    }

    /**
     * The only crystal above has a block on top: no move, the result says it is blocked. With another crystal higher up
     * the blocked one is skipped. A player beside the crystals (not on one) gets nothing.
     */
    static void blocked(GameTestHelper h) {
        long full = ElevatorMath.cost(u(), 0, false) * 10;
        crystal(h, 1, 0, full);
        crystal(h, 6, 0, full);
        h.setBlock(new BlockPos(X, 8, Z), Blocks.STONE); // 2 above the target: not enough room
        FakePlayer p = player(h, 1);
        h.assertValueEqual(ElevatorBlock.use(p, true), ElevatorBlock.Result.BLOCKED, "the only target has no room");
        at(h, p, 1, "no move");
        FakePlayer off = player(h, 1);
        BlockPos beside = h.absolutePos(new BlockPos(0, 1, 0));
        off.snapTo(beside.getX() + 0.5, beside.getY() + 1, beside.getZ() + 0.5);
        h.assertValueEqual(ElevatorBlock.use(off, true), ElevatorBlock.Result.SKIPPED, "not standing on a crystal");
        h.runAfterDelay(ElevatorBlock.TRY_GAP + 1, () -> {
            crystal(h, 14, 0, full);
            h.assertValueEqual(ElevatorBlock.use(p, true), ElevatorBlock.Result.MOVED, "skips the blocked one");
            at(h, p, 14, "on the next one up");
            h.succeed();
        });
    }
}

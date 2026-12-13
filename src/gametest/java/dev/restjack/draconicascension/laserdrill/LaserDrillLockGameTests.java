package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.aim;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.count;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.drill;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.u;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.wall;
import static dev.restjack.draconicascension.laserdrill.LaserDrillModeGameTests.set;

/**
 * #406: sneak while firing locks the dig to the outline (server side, a fake player). Tunnel: look away and the line
 * still goes, the block looked at stays; let go of sneak and the dig follows the aim again. Area: look away and the
 * locked square still goes; walk out of range and the lock lets go and stays off while sneaking. Vein never locks.
 */
public final class LaserDrillLockGameTests {
    private LaserDrillLockGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_drill_lock_tunnel", DAGameTests.AIR_9x5x9, 40, LaserDrillLockGameTests::tunnel),
                new DAGameTests.Test("laser_drill_lock_release", DAGameTests.AIR_9x5x9, 40, LaserDrillLockGameTests::release),
                new DAGameTests.Test("laser_drill_lock_area_range", DAGameTests.AIR_9x5x9, 40, LaserDrillLockGameTests::areaRange),
                new DAGameTests.Test("laser_drill_lock_not_vein", DAGameTests.AIR_9x5x9, 40, LaserDrillLockGameTests::notVein));
    }

    /** A Tunnel drill (1x1, 8 long) aimed straight down a line of 7 stone at z 2 to 8, a stone to the left at (2, 2, 1). */
    private static FakePlayer tunnelSetUp(GameTestHelper h, ItemStack stack) {
        set(stack, LaserDrillMath.K_MODE, LaserDrillMath.TUNNEL);
        set(stack, LaserDrillMath.K_LENGTH, 8);
        FakePlayer p = player(h, stack);
        for (int z = 2; z <= 8; z++) h.setBlock(new BlockPos(4, 2, z), Blocks.STONE);
        h.setBlock(new BlockPos(2, 2, 1), Blocks.STONE);
        p.snapTo(p.getX(), p.getY(), p.getZ(), 0F, 0F);
        return p;
    }

    /** Sneak and fire down the line, then look left at the other stone: the whole line goes, the other stone stays. */
    static void tunnel(GameTestHelper h) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), false);
        FakePlayer p = tunnelSetUp(h, stack);
        p.setShiftKeyDown(true);
        int ticks = LaserDrillMath.breakTicks(u(), 0, 1.5F, 0), broken = 0;
        broken += LaserDrillItem.drillTick(p, stack).broken();
        h.assertTrue(LaserDrills.of(p).locked(), "sneak while firing locks");
        aim(h, p, new BlockPos(2, 2, 1));
        for (int i = 1; i < 7 * ticks; i++) { // exactly: past the line the beam would reach outside the test
            broken += LaserDrillItem.drillTick(p, stack).broken();
            h.assertTrue(LaserDrills.of(p).locked(), "still locked, tick " + i);
        }
        h.assertValueEqual(broken, 7, "the whole locked line");
        for (int z = 2; z <= 8; z++) h.assertBlockPresent(Blocks.AIR, new BlockPos(4, 2, z));
        h.assertBlockPresent(Blocks.STONE, new BlockPos(2, 2, 1));
        h.succeed();
    }

    /** Locked, then sneak let go while looking left: unlocked, the stone looked at goes and the line stays. */
    static void release(GameTestHelper h) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), false);
        FakePlayer p = tunnelSetUp(h, stack);
        p.setShiftKeyDown(true);
        LaserDrillItem.drillTick(p, stack);
        h.assertTrue(LaserDrills.of(p).locked(), "locked");
        int sent = LaserDrills.of(p).locksSent;
        aim(h, p, new BlockPos(2, 2, 1));
        p.setShiftKeyDown(false);
        int ticks = LaserDrillMath.breakTicks(u(), 0, 1.5F, 0), broken = 0;
        for (int i = 0; i < ticks; i++) broken += LaserDrillItem.drillTick(p, stack).broken();
        h.assertFalse(LaserDrills.of(p).locked(), "sneak let go unlocks");
        h.assertValueEqual(LaserDrills.of(p).lockPhase(), LaserDrillLock.Phase.OFF, "off");
        h.assertTrue(LaserDrills.of(p).locksSent > sent, "the unlock is told to the watchers");
        h.assertValueEqual(broken, 1, "the stone looked at");
        h.assertBlockPresent(Blocks.AIR, new BlockPos(2, 2, 1));
        for (int z = 2; z <= 8; z++) h.assertBlockPresent(Blocks.STONE, new BlockPos(4, 2, z));
        h.succeed();
    }

    /**
     * Area 3x3: locked on the wall, then looking left the square still goes. Locked again on a new wall, then moved out
     * of range: the lock lets go, the cracks go, and it stays off while sneaking until sneak is let go.
     */
    static void areaRange(GameTestHelper h) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), true);
        FakePlayer p = player(h, stack);
        wall(h, p, Blocks.STONE);
        p.setShiftKeyDown(true);
        int ticks = LaserDrillMath.breakTicks(u(), 0, 1.5F, 0), broken = 0;
        broken += LaserDrillItem.drillTick(p, stack).broken();
        h.assertTrue(LaserDrills.of(p).locked(), "locked on the wall");
        p.snapTo(p.getX(), p.getY(), p.getZ(), 90F, 0F); // left, at the air
        for (int i = 1; i < ticks; i++) broken += LaserDrillItem.drillTick(p, stack).broken();
        h.assertValueEqual(broken, 9, "the locked square, looking away");
        h.assertValueEqual(count(h, Blocks.STONE), 0, "the wall is gone");

        // a new wall, locked, then the player is moved out of the drill's range of it
        p.setShiftKeyDown(false);
        LaserDrillItem.drillTick(p, stack);
        wall(h, p, Blocks.STONE);
        p.setShiftKeyDown(true);
        LaserDrillItem.drillTick(p, stack);
        h.assertTrue(LaserDrills.of(p).locked(), "locked on the new wall");
        h.assertTrue(LaserDrills.of(p).working() > 0, "cracking");
        int range = LaserDrillMath.range(u(), 0, LaserDrills.settings(stack).range(), 0);
        p.snapTo(p.getX(), p.getY(), p.getZ() - range - 4, 0F, -90F); // and looking up at the sky, so nothing else is hit
        LaserDrillItem.drillTick(p, stack);
        h.assertFalse(LaserDrills.of(p).locked(), "out of range lets go");
        h.assertValueEqual(LaserDrills.of(p).lockPhase(), LaserDrillLock.Phase.DROPPED, "waits for sneak to be let go");
        h.assertValueEqual(LaserDrills.of(p).working(), 0, "the cracks go");
        p.snapTo(p.getX(), p.getY(), p.getZ() + range + 4, 0F, 0F);
        aim(h, p, new BlockPos(4, 2, 4));
        LaserDrillItem.drillTick(p, stack);
        h.assertValueEqual(LaserDrills.of(p).lockPhase(), LaserDrillLock.Phase.DROPPED, "back in range, still not locked while sneaking");
        p.setShiftKeyDown(false);
        LaserDrillItem.drillTick(p, stack);
        h.assertValueEqual(LaserDrills.of(p).lockPhase(), LaserDrillLock.Phase.OFF, "sneak let go");
        h.succeed();
    }

    /** Vein: sneaking while firing at an ore never locks. */
    static void notVein(GameTestHelper h) {
        ItemStack stack = drill(0, LaserDrillMath.capacity(u(), 0), false);
        set(stack, LaserDrillMath.K_MODE, LaserDrillMath.VEIN);
        FakePlayer p = player(h, stack);
        h.setBlock(new BlockPos(4, 2, 4), Blocks.IRON_ORE);
        aim(h, p, new BlockPos(4, 2, 4));
        p.setShiftKeyDown(true);
        LaserDrillItem.drillTick(p, stack);
        h.assertFalse(LaserDrills.of(p).locked(), "Vein is not locked");
        h.assertValueEqual(LaserDrills.of(p).lockPhase(), LaserDrillLock.Phase.OFF, "off");
        h.succeed();
    }
}

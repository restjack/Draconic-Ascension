package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.tank.TankChannels;
import dev.restjack.draconicascension.tank.TankTile;
import dev.restjack.draconicascension.tank.Tanks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import java.util.List;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.aim;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.energy;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.u;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.drillWith;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.mineOne;

/**
 * #375 part 3b: the Laser Drill's world modules, Tank Link and Ore Ping, with the fake player of
 * {@link LaserDrillGameTests}. Light Placer puts a torch from the inventory on a dark spot (not too near the last, not
 * where it is light, none without torches); Freeze turns lava beside a broken block to stone and water to packed ice;
 * Fill Holes fills the ring around each tunnel layer from the inventory; Tank Link pulls lava and water into a linked
 * Rift Tank and, on "fluids and XP", the ore's XP too, then unlinks; Ore Ping finds a diamond ore, takes its energy and
 * fires only at the air.
 */
public final class LaserWorldGameTests {
    private LaserWorldGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_module_light", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::light),
                new DAGameTests.Test("laser_module_freeze", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::freeze),
                new DAGameTests.Test("laser_module_fill", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::fill),
                new DAGameTests.Test("laser_module_tank_link", DAGameTests.AIR_9x5x9, 100, LaserWorldGameTests::tankLink),
                new DAGameTests.Test("laser_module_ore_ping", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::orePing));
    }

    /** Light Placer: a torch on a dark spot, none within 6 blocks of it, none in the light, none without torches. */
    static void light(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_light");
        FakePlayer p = player(h, stack);
        p.getInventory().add(new ItemStack(Items.TORCH, 2));
        var s = LaserDrills.of(p);
        BlockPos spot = new BlockPos(4, 1, 6), near = new BlockPos(4, 1, 8), far = new BlockPos(4, 1, 0);
        for (BlockPos q : List.of(spot, near)) h.setBlock(q.below(), Blocks.STONE);
        BlockPos at = LaserDrillWorld.placeLight(h.getLevel(), p, s, List.of(h.absolutePos(spot)), q -> 0, false);
        h.assertValueEqual(at, h.absolutePos(spot), "a torch on the dark spot");
        h.assertBlockPresent(Blocks.TORCH, spot);
        h.assertValueEqual(p.getInventory().countItem(Items.TORCH), 1, "one torch used");
        h.assertTrue(LaserDrillWorld.placeLight(h.getLevel(), p, s, List.of(h.absolutePos(near)), q -> 0, false) == null, "2 blocks on: too close");
        h.assertTrue(LaserDrillWorld.placeLight(h.getLevel(), p, s, List.of(h.absolutePos(far)), q -> 12, false) == null, "light 12: no torch");
        p.getInventory().clearContent();
        h.assertTrue(LaserDrillWorld.placeLight(h.getLevel(), p, s, List.of(h.absolutePos(far)), q -> 0, false) == null, "no torches left");
        h.assertBlockPresent(Blocks.AIR, far);
        h.assertTrue(LaserDrillWorld.placeLight(h.getLevel(), p, s, List.of(h.absolutePos(far)), q -> 0, true) != null, "creative needs none");
        h.assertBlockPresent(Blocks.TORCH, far);
        // the beam leaves the module's torches alone
        LaserDrillItem.Aim aim = new LaserDrillItem.Aim(h.getLevel(), p, u(), LaserDrills.settings(stack), 0, 0, 12, null);
        aim.keepTorches = true;
        h.assertTrue(!aim.takes(h.absolutePos(spot), h.getLevel().getBlockState(h.absolutePos(spot))), "a torch is left alone");
        aim.keepTorches = false;
        h.assertTrue(aim.takes(h.absolutePos(spot), h.getLevel().getBlockState(h.absolutePos(spot))), "without the module it would be mined");
        h.succeed();
    }

    /** Freeze: lava behind the broken block turns to stone, water beside it to packed ice. */
    static void freeze(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_freeze");
        FakePlayer p = player(h, stack);
        h.setBlock(new BlockPos(4, 2, 5), Blocks.LAVA);
        h.setBlock(new BlockPos(3, 2, 4), Blocks.WATER);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertBlockPresent(Blocks.STONE, new BlockPos(4, 2, 5));
        h.assertBlockPresent(Blocks.PACKED_ICE, new BlockPos(3, 2, 4));
        h.assertValueEqual(LaserDrills.of(p).lastWorld.frozen(), 2, "two frozen");
        h.succeed();
    }

    /** Fill Holes, Tunnel 1x1: a line of 3 stone; each layer's ring (walls, roof, floor, a water gap too) gets cobblestone. */
    static void fill(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_fill");
        LaserDrillNet.set(stack, 0, LaserDrillMath.K_MODE, LaserDrillMath.TUNNEL);
        LaserDrillNet.set(stack, 0, LaserDrillMath.K_DEPTH, 8);
        FakePlayer p = player(h, stack);
        p.getInventory().add(new ItemStack(Items.COBBLESTONE, 64));
        for (int z = 2; z <= 4; z++) h.setBlock(new BlockPos(4, 2, z), Blocks.STONE);
        h.setBlock(new BlockPos(5, 2, 3), Blocks.WATER);
        p.snapTo(p.getX(), p.getY(), p.getZ(), 0F, 0F);
        int broken = 0;
        for (int i = 0; i < 200 && broken < 3; i++) broken += LaserDrillItem.drillTick(p, stack).broken();
        h.assertValueEqual(broken, 3, "the line is dug");
        for (int z = 2; z <= 4; z++) {
            h.assertBlockPresent(Blocks.AIR, new BlockPos(4, 2, z));
            for (BlockPos q : List.of(new BlockPos(3, 2, z), new BlockPos(5, 2, z), new BlockPos(4, 3, z), new BlockPos(4, 1, z)))
                h.assertBlockPresent(Blocks.COBBLESTONE, q);
        }
        h.assertValueEqual(p.getInventory().countItem(Items.COBBLESTONE), 64 - 12, "twelve used");
        h.assertBlockPresent(Blocks.AIR, new BlockPos(3, 3, 2)); // no corners
        h.succeed();
    }

    /** Tank Link: link a Rift Tank, lava and water go into its channel; "fluids and XP" puts the ore's XP there; unlink. */
    static void tankLink(GameTestHelper h) {
        BlockPos tankAt = new BlockPos(7, 1, 7);
        h.setBlock(tankAt, Tanks.block(0));
        TankTile tank = h.getBlockEntity(tankAt, TankTile.class);
        // a key of its own: channels are shared by key across every test (the Rift Tank tests use others)
        tank.keyForTest(DyeColor.MAGENTA.getId(), DyeColor.LIGHT_BLUE.getId(), DyeColor.MAGENTA.getId());
        h.startSequence().thenIdle(2).thenExecute(() -> {
            ItemStack stack = drillWith(0, "drake_laser_tank_link", "drake_laser_xp", "drake_laser_freeze");
            FakePlayer p = player(h, stack);
            h.assertTrue(LaserDrillTank.use(p, stack, h.absolutePos(tankAt)), "a Rift Tank");
            h.assertTrue(LaserDrillTank.link(stack) != null, "linked");
            h.assertTrue(!LaserDrillTank.use(p, stack, h.absolutePos(new BlockPos(4, 0, 1))), "stone is no tank");
            TankChannels.Channel ch = tank.channel();
            h.setBlock(new BlockPos(4, 2, 5), Blocks.WATER);
            h.setBlock(new BlockPos(3, 2, 4), Blocks.LAVA);
            mineOne(h, p, stack, Blocks.STONE);
            h.assertBlockPresent(Blocks.AIR, new BlockPos(4, 2, 5));
            h.assertBlockPresent(Blocks.AIR, new BlockPos(3, 2, 4));
            h.assertValueEqual(ch.store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true), 1000L, "a bucket of water in the channel");
            h.assertValueEqual(ch.store.drain(FluidResource.of(Fluids.LAVA), Long.MAX_VALUE, true), 1000L, "a bucket of lava in the channel");
            h.assertValueEqual(LaserDrills.of(p).lastWorld.frozen(), 0, "the tank took them, nothing froze");
            // fluids only: the XP goes to the player
            int before = p.totalExperience;
            mineOne(h, p, stack, Blocks.DIAMOND_ORE);
            h.assertTrue(p.totalExperience > before, "Tank on fluids: XP to the player");
            h.assertValueEqual(ch.xp, 0L, "none in the tank");
            h.assertTrue(LaserDrillNet.set(stack, 0, LaserDrillMath.K_TANK, LaserDrillMath.TANK_XP), "Tank: fluids and XP");
            before = p.totalExperience;
            mineOne(h, p, stack, Blocks.DIAMOND_ORE);
            h.assertTrue(ch.xp >= 3, "the ore's XP in the tank: " + ch.xp);
            h.assertValueEqual(p.totalExperience, before, "none to the player");
            // Tank off: Freeze takes the water instead
            h.assertTrue(LaserDrillNet.set(stack, 0, LaserDrillMath.K_TANK, LaserDrillMath.TANK_OFF), "Tank off");
            h.setBlock(new BlockPos(4, 2, 5), Blocks.WATER);
            mineOne(h, p, stack, Blocks.STONE);
            h.assertBlockPresent(Blocks.PACKED_ICE, new BlockPos(4, 2, 5));
            h.assertTrue(LaserDrillTank.use(p, stack, h.absolutePos(tankAt)), "the same channel again");
            h.assertTrue(LaserDrillTank.link(stack) == null, "unlinked");
        }).thenSucceed();
    }

    /** Ore Ping: finds the diamond ore and not the stone, pays its energy, waits 2 s, refuses without energy; only at the air. */
    static void orePing(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_ping");
        FakePlayer p = player(h, stack);
        BlockPos ore = new BlockPos(6, 2, 6);
        h.setBlock(ore, Blocks.DIAMOND_ORE);
        h.setBlock(new BlockPos(2, 2, 6), Blocks.STONE);
        List<net.minecraft.core.BlockPos> found = LaserDrillPing.scan(h.getLevel(), h.absolutePos(new BlockPos(4, 2, 1)), 8);
        h.assertTrue(found.contains(h.absolutePos(ore)), "the diamond ore is found");
        h.assertTrue(!found.contains(h.absolutePos(new BlockPos(2, 2, 6))), "stone isn't");
        h.assertTrue(LaserDrillPing.scan(h.getLevel(), h.absolutePos(new BlockPos(4, 2, 1)), 3).isEmpty(), "3 blocks don't reach it");
        // aiming at a block: no ping (the beam fires); at the air while sneaking: a ping
        aim(h, p, new BlockPos(4, 0, 2));
        p.setShiftKeyDown(true);
        h.assertTrue(!LaserDrillPing.wants(h.getLevel(), p, stack), "a block in range: the drill fires");
        LaserDrillNet.set(stack, 0, LaserDrillMath.K_RANGE, 4); // a 4-block beam, so the test's barrier walls are out of reach
        p.snapTo(p.getX(), p.getY(), p.getZ(), -90F, 0F); // along +x: 4.5 blocks of air to the test's barrier wall
        h.assertTrue(LaserDrillPing.wants(h.getLevel(), p, stack), "the air: a ping");
        p.setShiftKeyDown(false);
        h.assertTrue(!LaserDrillPing.wants(h.getLevel(), p, stack), "not sneaking: no ping");
        p.setShiftKeyDown(true);
        long before = energy(stack);
        h.assertValueEqual(LaserDrillPing.ping(p, stack), LaserDrillPing.Result.DONE, "pinged");
        h.assertValueEqual(before - energy(stack), LaserDrillConfig.extras().pingCost(), "the ping's energy");
        h.assertTrue(LaserDrills.of(p).lastPingFound >= 1, "found the ore");
        h.assertValueEqual(LaserDrillPing.ping(p, stack), LaserDrillPing.Result.WAIT, "again at once: wait");
        ItemStack empty = LaserDrillGameTests.drill(0, 0, false);
        LaserDrillGameTests.install(empty, LaserModuleGameTests.module("drake_laser_ping"));
        p.setItemInHand(InteractionHand.MAIN_HAND, empty);
        LaserDrills.of(p).lastPing = Long.MIN_VALUE;
        h.assertValueEqual(LaserDrillPing.ping(p, empty), LaserDrillPing.Result.NO_POWER, "no energy: no ping");
        h.succeed();
    }
}

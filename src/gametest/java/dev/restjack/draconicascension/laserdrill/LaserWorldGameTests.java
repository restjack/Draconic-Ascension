package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.tank.TankChannels;
import dev.restjack.draconicascension.tank.TankTile;
import dev.restjack.draconicascension.tank.Tanks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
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
 * fires only at the air. #417: Liquid Void clears lava and water in the dig area after the tank and Freeze.
 */
public final class LaserWorldGameTests {
    private LaserWorldGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_module_light", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::light),
                new DAGameTests.Test("laser_module_freeze", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::freeze),
                new DAGameTests.Test("laser_freeze_flowing_cleared", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::freezeFlowingCleared),
                new DAGameTests.Test("laser_module_fill", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::fill),
                new DAGameTests.Test("laser_module_tank_link", DAGameTests.AIR_9x5x9, 100, LaserWorldGameTests::tankLink),
                new DAGameTests.Test("laser_module_ore_ping", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::orePing),
                new DAGameTests.Test("laser_module_liquid_void", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::liquidVoid),
                new DAGameTests.Test("laser_liquid_void_lava", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::liquidVoidLava),
                new DAGameTests.Test("laser_liquid_void_freeze_wins", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::liquidVoidFreezeWins),
                new DAGameTests.Test("laser_liquid_void_tank_first", DAGameTests.AIR_9x5x9, 100, LaserWorldGameTests::liquidVoidTankFirst),
                new DAGameTests.Test("laser_liquid_void_claim", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::liquidVoidClaim),
                new DAGameTests.Test("laser_tank_link_claim", DAGameTests.AIR_9x5x9, 100, LaserWorldGameTests::tankLinkClaim),
                new DAGameTests.Test("laser_freeze_fill_entity", DAGameTests.AIR_9x5x9, 40, LaserWorldGameTests::freezeFillEntity));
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

    /**
     * #681: Freeze turns only source blocks solid: flowing water and lava beside the broken block are cleared without
     * leaving a block, so no packed ice comes from flowing water; the source beside it still turns to packed ice.
     */
    static void freezeFlowingCleared(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_freeze");
        FakePlayer p = player(h, stack);
        BlockPos flowingWater = new BlockPos(3, 2, 4), flowingLava = new BlockPos(5, 2, 4), source = new BlockPos(4, 2, 5);
        h.setBlock(flowingWater, Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 3));
        h.setBlock(flowingLava, Blocks.LAVA.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 2));
        h.setBlock(source, Blocks.WATER);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertBlockPresent(Blocks.AIR, flowingWater);
        h.assertBlockPresent(Blocks.AIR, flowingLava);
        h.assertBlockPresent(Blocks.PACKED_ICE, source);
        h.assertValueEqual(LaserDrills.of(p).lastWorld.frozen(), 3, "one frozen, two cleared");
        h.succeed();
    }

    /** Fill Holes, Tunnel 1x1: a line of 3 stone; each layer's ring (walls, roof, floor, a water gap too) gets cobblestone. */
    static void fill(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_fill");
        LaserDrillNet.set(stack, 0, LaserDrillMath.K_MODE, LaserDrillMath.TUNNEL);
        LaserDrillNet.set(stack, 0, LaserDrillMath.K_LENGTH, 8);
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

    /** #417: a Drake drill with Draconic's AOE module (a 3x3 dig area) and {@code modules}. */
    static ItemStack areaDrill(String... modules) {
        ItemStack s = LaserDrillGameTests.drill(0, LaserDrillMath.capacity(u(), 0), true);
        for (String m : modules) LaserDrillGameTests.install(s, LaserModuleGameTests.module(m));
        return s;
    }

    /** #417: a flowing block of {@code source} (water or lava), level 3. */
    static BlockState flowing(net.minecraft.world.level.block.Block source) {
        return source.defaultBlockState().setValue(LiquidBlock.LEVEL, 3);
    }

    /**
     * #417: the drill digs into a water pocket. Water in the dig area (the 3x3 around the stone: a source beside it, one
     * above, flowing water on the other side) is cleared; the water behind the stone (beside the area, not in it) stays.
     * Each block cleared costs its +5% of a block. What counts: water and lava, source or flowing; not a waterlogged
     * block, not a plain one. Switched off on the wheel, it clears nothing.
     */
    static void liquidVoid(GameTestHelper h) {
        ItemStack stack = areaDrill("drake_laser_liquid_void");
        FakePlayer p = player(h, stack);
        h.assertTrue(LaserModules.active(stack).liquidVoid(), "on when fitted");
        BlockPos side = new BlockPos(3, 2, 4), above = new BlockPos(4, 3, 4), other = new BlockPos(5, 2, 4), behind = new BlockPos(4, 2, 5);
        h.setBlock(side, Blocks.WATER);
        h.setBlock(above, Blocks.WATER);
        h.setBlock(other, flowing(Blocks.WATER));
        h.setBlock(behind, Blocks.WATER);
        long full = energy(stack), block = LaserModules.perBlock(stack, 0, false);
        h.assertValueEqual(LaserModules.perBlock(stack, 0, false), LaserModules.perBlock(drillWith(0), 0, false),
                "nothing on every block");
        mineOne(h, p, stack, Blocks.STONE);
        for (BlockPos q : List.of(side, above, other)) h.assertBlockPresent(Blocks.AIR, q);
        h.assertBlockPresent(Blocks.WATER, behind);
        long work = LaserDrillMath.workCost(LaserDrillMath.cost(u(), 0, false), 3 * LaserDrillConfig.moduleCosts().liquidVoid(), 0);
        h.assertTrue(work > 0, "it costs something");
        h.assertValueEqual(full - energy(stack), block + work, "the stone, and three blocks cleared");

        h.assertTrue(LaserDrillWorld.voidable(Blocks.WATER.defaultBlockState()) && LaserDrillWorld.voidable(flowing(Blocks.LAVA)), "water and lava");
        h.assertTrue(!LaserDrillWorld.voidable(Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true)), "not a waterlogged block");
        h.assertTrue(!LaserDrillWorld.voidable(Blocks.STONE.defaultBlockState()), "not stone");

        h.assertTrue(LaserModules.setOn(stack, LaserModules.LIQUID_VOID, false), "switches off");
        h.setBlock(side, Blocks.WATER);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertBlockPresent(Blocks.WATER, side);
        h.succeed();
    }

    /** #417: the same with lava: a source and flowing lava in the area are cleared, the lava behind stays. */
    static void liquidVoidLava(GameTestHelper h) {
        ItemStack stack = areaDrill("drake_laser_liquid_void");
        FakePlayer p = player(h, stack);
        BlockPos side = new BlockPos(3, 2, 4), other = new BlockPos(5, 2, 4), behind = new BlockPos(4, 2, 5);
        h.setBlock(side, Blocks.LAVA);
        h.setBlock(other, flowing(Blocks.LAVA));
        h.setBlock(behind, Blocks.LAVA);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertBlockPresent(Blocks.AIR, side);
        h.assertBlockPresent(Blocks.AIR, other);
        h.assertBlockPresent(Blocks.LAVA, behind);
        h.succeed();
    }

    /**
     * #417: Freeze and Liquid Void both on: Freeze wins, the water in the area turns to packed ice and the lava to stone
     * (the center is obsidian, so nothing breaks in the one tick); with Freeze switched off, Void clears them.
     */
    static void liquidVoidFreezeWins(GameTestHelper h) {
        ItemStack stack = areaDrill("drake_laser_freeze", "drake_laser_liquid_void");
        FakePlayer p = player(h, stack);
        BlockPos side = new BlockPos(3, 2, 4), other = new BlockPos(5, 2, 4), behind = new BlockPos(4, 2, 5);
        h.setBlock(side, Blocks.WATER);
        h.setBlock(other, Blocks.LAVA);
        h.setBlock(behind, Blocks.WATER);
        aim(h, p, new BlockPos(4, 2, 4));
        h.setBlock(new BlockPos(4, 2, 4), Blocks.OBSIDIAN);
        LaserDrillItem.drillTick(p, stack);
        LaserDrillWorld.Done d = LaserDrills.of(p).lastWorld;
        h.assertValueEqual(d.frozen(), 2, "Freeze took both");
        h.assertValueEqual(d.voided(), 0, "nothing voided");
        h.assertBlockPresent(Blocks.PACKED_ICE, side);
        h.assertBlockPresent(Blocks.STONE, other);
        h.assertBlockPresent(Blocks.WATER, behind);

        h.assertTrue(LaserModules.setOn(stack, LaserModules.FREEZE, false), "Freeze off");
        h.setBlock(side, Blocks.WATER);
        h.setBlock(other, Blocks.LAVA);
        h.setBlock(behind, Blocks.WATER);
        h.setBlock(new BlockPos(4, 2, 4), Blocks.OBSIDIAN);
        LaserDrillItem.drillTick(p, stack);
        d = LaserDrills.of(p).lastWorld;
        h.assertValueEqual(d.voided(), 2, "Void cleared both");
        h.assertValueEqual(d.frozen(), 0, "nothing frozen");
        h.assertBlockPresent(Blocks.AIR, side);
        h.assertBlockPresent(Blocks.AIR, other);
        h.assertBlockPresent(Blocks.WATER, behind);
        h.succeed();
    }

    /**
     * #417: Tank Link and Liquid Void: the linked Rift Tank takes the water source first; the flowing water (which a tank
     * never takes) is voided.
     */
    static void liquidVoidTankFirst(GameTestHelper h) {
        BlockPos tankAt = new BlockPos(7, 1, 7);
        h.setBlock(tankAt, Tanks.block(0));
        TankTile tank = h.getBlockEntity(tankAt, TankTile.class);
        // a key of its own: channels are shared by key across every test
        tank.keyForTest(DyeColor.BLUE.getId(), DyeColor.ORANGE.getId(), DyeColor.BLACK.getId());
        h.startSequence().thenIdle(2).thenExecute(() -> {
            ItemStack stack = areaDrill("drake_laser_tank_link", "drake_laser_liquid_void");
            FakePlayer p = player(h, stack);
            h.assertTrue(LaserDrillTank.use(p, stack, h.absolutePos(tankAt)), "linked");
            TankChannels.Channel ch = tank.channel();
            BlockPos source = new BlockPos(3, 2, 4), flow = new BlockPos(5, 2, 4);
            h.setBlock(source, Blocks.WATER);
            h.setBlock(flow, flowing(Blocks.WATER));
            aim(h, p, new BlockPos(4, 2, 4));
            h.setBlock(new BlockPos(4, 2, 4), Blocks.OBSIDIAN);
            LaserDrillItem.drillTick(p, stack);
            LaserDrillWorld.Done d = LaserDrills.of(p).lastWorld;
            h.assertValueEqual(d.pulled(), 1, "the tank took the source");
            h.assertValueEqual(d.voided(), 1, "Void cleared the flowing water");
            h.assertBlockPresent(Blocks.AIR, source);
            h.assertBlockPresent(Blocks.AIR, flow);
            h.assertValueEqual(ch.store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true), 1000L, "a bucket in the channel");
            h.assertTrue(LaserDrillTank.use(p, stack, h.absolutePos(tankAt)), "unlinked");
        }).thenSucceed();
    }

    /** #417: a claim (any mod cancelling the break event) keeps its water: Liquid Void clears like breaking. */
    static void liquidVoidClaim(GameTestHelper h) {
        ItemStack stack = areaDrill("drake_laser_liquid_void");
        FakePlayer p = player(h, stack);
        BlockPos side = new BlockPos(3, 2, 4);
        h.setBlock(side, Blocks.WATER);
        h.setBlock(new BlockPos(4, 2, 4), Blocks.OBSIDIAN);
        aim(h, p, new BlockPos(4, 2, 4));
        LaserDrillGameTests.claimed(p.getUUID(), true);
        try {
            LaserDrillItem.drillTick(p, stack);
            h.assertBlockPresent(Blocks.WATER, side);
            h.assertValueEqual(LaserDrills.of(p).lastWorld.voided(), 0, "nothing voided in the claim");
        } finally {
            LaserDrillGameTests.claimed(p.getUUID(), false);
        }
        LaserDrillItem.drillTick(p, stack);
        h.assertBlockPresent(Blocks.AIR, side);
        h.succeed();
    }

    /**
     * Tank Link in a claim (any mod cancelling the break event, for this test's player only): the water source stays
     * and the channel gets nothing; outside the claim the same source is pulled.
     */
    static void tankLinkClaim(GameTestHelper h) {
        BlockPos tankAt = new BlockPos(7, 1, 7);
        h.setBlock(tankAt, Tanks.block(0));
        TankTile tank = h.getBlockEntity(tankAt, TankTile.class);
        // a key of its own: channels are shared by key across every test
        tank.keyForTest(DyeColor.WHITE.getId(), DyeColor.GRAY.getId(), DyeColor.PURPLE.getId());
        h.startSequence().thenIdle(2).thenExecute(() -> {
            ItemStack stack = areaDrill("drake_laser_tank_link");
            FakePlayer p = player(h, stack);
            h.assertTrue(LaserDrillTank.use(p, stack, h.absolutePos(tankAt)), "linked");
            TankChannels.Channel ch = tank.channel();
            BlockPos source = new BlockPos(3, 2, 4);
            h.setBlock(source, Blocks.WATER);
            h.setBlock(new BlockPos(4, 2, 4), Blocks.OBSIDIAN);
            aim(h, p, new BlockPos(4, 2, 4));
            LaserDrillGameTests.claimed(p.getUUID(), true);
            try {
                LaserDrillItem.drillTick(p, stack);
                h.assertBlockPresent(Blocks.WATER, source);
                h.assertValueEqual(LaserDrills.of(p).lastWorld.pulled(), 0, "nothing pulled in the claim");
                h.assertValueEqual(ch.store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true), 0L, "the channel got nothing");
            } finally {
                LaserDrillGameTests.claimed(p.getUUID(), false);
            }
            LaserDrillItem.drillTick(p, stack);
            h.assertBlockPresent(Blocks.AIR, source);
            h.assertValueEqual(ch.store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true), 1000L, "outside the claim: a bucket");
            h.assertTrue(LaserDrillTank.use(p, stack, h.absolutePos(tankAt)), "unlinked");
        }).thenSucceed();
    }

    /**
     * Freeze and Fill Holes never put a block where an armor stand is: the water it stands in stays water, the gap it
     * stands in stays open (no cobblestone used); a free spot beside it is frozen and filled as usual.
     */
    static void freezeFillEntity(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_freeze", "drake_laser_fill");
        FakePlayer p = player(h, stack);
        p.getInventory().add(new ItemStack(Items.COBBLESTONE, 1));
        BlockPos wet = new BlockPos(3, 2, 6), dry = new BlockPos(5, 2, 6), gap = new BlockPos(3, 2, 7), open = new BlockPos(5, 2, 7);
        h.setBlock(wet, Blocks.WATER);
        h.setBlock(dry, Blocks.WATER);
        ArmorStand stand = h.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 2, 6));
        ArmorStand other = h.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 2, 7));
        int filled;
        boolean frozenWet, frozenDry;
        try {
            frozenWet = LaserDrillWorld.freeze(h.getLevel(), p, h.absolutePos(wet), h.getBlockState(wet));
            frozenDry = LaserDrillWorld.freeze(h.getLevel(), p, h.absolutePos(dry), h.getBlockState(dry));
            filled = LaserDrillWorld.fill(h.getLevel(), p, LaserDrills.of(p), 1, List.of(h.absolutePos(gap), h.absolutePos(open)), false);
        } finally {
            stand.discard();
            other.discard();
        }
        h.assertTrue(!frozenWet, "not frozen around the stand");
        h.assertBlockPresent(Blocks.WATER, wet);
        h.assertTrue(frozenDry, "the free water froze");
        h.assertBlockPresent(Blocks.PACKED_ICE, dry);
        h.assertValueEqual(filled, 1, "one filled");
        h.assertBlockPresent(Blocks.AIR, gap);
        h.assertTrue(!h.getBlockState(open).isAir(), "the free gap is filled");
        h.assertValueEqual(p.getInventory().countItem(Items.COBBLESTONE), 0, "the one cobblestone used there");
        h.succeed();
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
        p.snapTo(p.getX(), p.getY(), p.getZ(), -90F, 0F); // along +x: 4.5 blocks of air to the test's barrier wall
        // #473: no Range setting any more: a 4-block beam for this player, so the test's barrier walls are out of reach
        // (#484: on the player, not the shared config)
        LaserDrillMath.Tuning t = u();
        int[] range = t.range().clone();
        range[0] = 4;
        LaserDrills.State st = LaserDrills.of(p);
        st.testTuning = new LaserDrillMath.Tuning(t.maxSize(), range, t.speed(), t.energyPerBlock(), t.capacity(), t.receive(),
                t.ticksPerHardness(), t.mineTileEntities(), t.veinLimit());
        boolean air = LaserDrillPing.wants(h.getLevel(), p, stack);
        p.setShiftKeyDown(false);
        boolean notSneaking = LaserDrillPing.wants(h.getLevel(), p, stack);
        p.setShiftKeyDown(true);
        st.testTuning = null;
        h.assertTrue(air, "the air: a ping");
        h.assertTrue(!notSneaking, "not sneaking: no ping");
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

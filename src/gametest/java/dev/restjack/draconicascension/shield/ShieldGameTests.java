package dev.restjack.draconicascension.shield;

import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;
import java.util.UUID;

/**
 * #500 step 1: the Shield Gauntlet's core on a fake player standing in the middle of a 9 x 9 room with the gauntlet in
 * its off hand (the GameTest server has no Curios; {@link ShieldService.State#testCurios} stands in for its slots).
 * Each test gives the player its own numbers ({@link ShieldService.State#testTuning}, never the shared config, #484).
 * A call of {@link ShieldService#tick} is one shield tick (the server calls it from the player tick).
 */
public final class ShieldGameTests {
    private ShieldGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("shield_mob_kept_out", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::mobKeptOut),
                new DAGameTests.Test("shield_projectiles_stopped", DAGameTests.AIR_9x5x9, 60, ShieldGameTests::projectilesStopped),
                new DAGameTests.Test("shield_activates_then_standby", DAGameTests.AIR_9x5x9, 120, ShieldGameTests::activatesThenStandby),
                new DAGameTests.Test("shield_drain", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::drain),
                new DAGameTests.Test("shield_no_energy_no_shield", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::noEnergyNoShield),
                new DAGameTests.Test("shield_no_stacking", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::noStacking),
                new DAGameTests.Test("shield_block_list_passes", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::blockListPasses));
    }

    /** The room's middle block (relative). */
    static final BlockPos MID = new BlockPos(4, 1, 4);
    static final long FULL = 100_000;

    /** Small, test-only numbers: radius 3 / 4 / 5, standby 10 / 20 / 30, active 100 / 200 / 300 a tick, active 10 ticks. */
    static ShieldMath.Tuning tuning() {
        return new ShieldMath.Tuning(new int[]{3, 4, 5}, new long[]{FULL, FULL, FULL}, new long[]{10, 20, 30}, new long[]{100, 200, 300}, 10, false);
    }

    static ItemStack gauntlet(int tier, long energy) {
        ItemStack s = new ItemStack(ShieldGauntlets.ITEM_LIST.get(tier).get());
        s.set(ShieldGauntlets.OP.get(), energy);
        return s;
    }

    /** A fake player on a stone floor in the middle of the room, {@code offhand} in its off hand, with test numbers. */
    static FakePlayer wearer(GameTestHelper h, ItemStack offhand) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-shield-" + id.toString().substring(0, 6)));
        BlockPos abs = h.absolutePos(MID);
        p.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0F, 0F);
        p.setItemInHand(InteractionHand.OFF_HAND, offhand);
        ShieldService.of(p).testTuning = tuning();
        ShieldService.of(p).testBlockList = ShieldRules.BlockList.NONE;
        return p;
    }

    /** Sideways distance from the player to the middle of {@code e}. */
    static double flat(FakePlayer p, Entity e) {
        Vec3 c = e.getBoundingBox().getCenter();
        double dx = c.x - p.getX(), dz = c.z - p.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, int x) {
        return h.spawnWithNoFreeWill(type, new BlockPos(x, 1, MID.getZ()));
    }

    /** A zombie one block away is pushed out to the edge (radius 3) in one shield tick. */
    static void mobKeptOut(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(0, FULL));
        Zombie z = mob(h, EntityType.ZOMBIE, 5);
        h.assertTrue(flat(p, z) < 2, "the zombie starts inside");
        ShieldService.tick(p);
        h.assertValueEqual(ShieldService.of(p).mode(), ShieldMath.Mode.STANDBY, "standby");
        h.assertTrue(flat(p, z) >= 3, "pushed out to the edge: " + flat(p, z));
        h.succeed();
    }

    /** An arrow from one side and a snowball from the other stop at the edge; the shield turns active. */
    static void projectilesStopped(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(0, FULL));
        Entity arrow = h.spawn(EntityType.ARROW, new Vec3(0.2, 1.9, 4.5));
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(0.6, 0, 0);
        Entity snowball = h.spawn(EntityType.SNOWBALL, new Vec3(8.8, 1.9, 4.5));
        snowball.setNoGravity(true);
        snowball.setDeltaMovement(-0.6, 0, 0);
        h.onEachTick(() -> ShieldService.tick(p));
        h.succeedWhen(() -> {
            h.assertTrue(arrow.isRemoved(), "the arrow stopped");
            h.assertTrue(snowball.isRemoved(), "the snowball stopped");
            h.assertTrue(ShieldService.of(p).blocked >= 2, "both counted");
            h.assertValueEqual(ShieldService.of(p).mode(), ShieldMath.Mode.ACTIVE, "a stop makes it active");
        });
    }

    /** A stopped arrow makes it active, back to standby after the active time; a melee hit makes it active again. */
    static void activatesThenStandby(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(0, FULL));
        ShieldService.State s = ShieldService.of(p);
        Entity arrow = h.spawn(EntityType.ARROW, new Vec3(0.2, 1.9, 4.5));
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(0.6, 0, 0);
        Zombie z = mob(h, EntityType.ZOMBIE, 8);
        h.onEachTick(() -> ShieldService.tick(p));
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(s.mode(), ShieldMath.Mode.ACTIVE, "active after the arrow"))
                .thenWaitUntil(() -> h.assertValueEqual(s.mode(), ShieldMath.Mode.STANDBY, "back to standby"))
                .thenExecute(() -> {
                    h.assertTrue(ShieldService.onMelee(p, p.damageSources().mobAttack(z), h.getLevel().getGameTime()), "a melee hit wakes it");
                    h.assertValueEqual(s.mode(), ShieldMath.Mode.ACTIVE, "active at once");
                })
                .thenWaitUntil(() -> h.assertValueEqual(s.mode(), ShieldMath.Mode.STANDBY, "and back to standby"))
                .thenSucceed();
    }

    /** Five standby ticks take 5 x 10, then three active ticks 3 x 100, from the gauntlet. */
    static void drain(GameTestHelper h) {
        ItemStack g = gauntlet(0, FULL);
        FakePlayer p = wearer(h, g);
        ShieldService.State s = ShieldService.of(p);
        Zombie z = mob(h, EntityType.ZOMBIE, 8); // outside radius 3: never pushed
        for (int i = 0; i < 5; i++) ShieldService.tick(p);
        h.assertValueEqual(s.stored(), FULL - 50, "standby drain");
        h.assertTrue(ShieldService.onMelee(p, p.damageSources().mobAttack(z), h.getLevel().getGameTime()), "active");
        for (int i = 0; i < 3; i++) ShieldService.tick(p);
        h.assertValueEqual(s.mode(), ShieldMath.Mode.ACTIVE, "still active (the same game tick)");
        h.assertValueEqual(s.stored(), FULL - 50 - 300, "active drain");
        ShieldService.commit(s);
        h.assertValueEqual(ShieldEnergy.stored(g), FULL - 350, "written to the stack");
        h.succeed();
    }

    /** An empty gauntlet: no shield, the zombie stays. A charger tops it up: the shield is up and pushes it out. */
    static void noEnergyNoShield(GameTestHelper h) {
        ItemStack g = gauntlet(0, 0);
        FakePlayer p = wearer(h, g);
        Zombie z = mob(h, EntityType.ZOMBIE, 5);
        double before = flat(p, z);
        ShieldService.tick(p);
        h.assertValueEqual(ShieldService.of(p).mode(), ShieldMath.Mode.OFF, "no energy, no shield");
        h.assertTrue(Math.abs(flat(p, z) - before) < 1e-6, "the zombie was not moved");
        h.assertTrue(EnergyUtils.isEnergyItem(g), "an energy item for chargers");
        h.assertValueEqual(EnergyUtils.insertEnergy(g, 1_000, false), 1_000L, "a charger fills it");
        h.assertValueEqual(EnergyUtils.extractEnergy(g, 1_000, false), 0L, "nothing can drain it from outside");
        ShieldService.tick(p);
        h.assertValueEqual(ShieldService.of(p).mode(), ShieldMath.Mode.STANDBY, "charged: up");
        h.assertTrue(flat(p, z) >= 3, "and the zombie is pushed out");
        h.succeed();
    }

    /** Wyvern and Chaotic in two Curios slots, Draconic in the off hand: only the Chaotic one works and drains. */
    static void noStacking(GameTestHelper h) {
        ItemStack wyvern = gauntlet(0, FULL), draconic = gauntlet(1, FULL), chaotic = gauntlet(2, FULL);
        FakePlayer p = wearer(h, draconic);
        ShieldService.State s = ShieldService.of(p);
        ItemStackHandler curios = new ItemStackHandler(2);
        curios.setStackInSlot(0, wyvern);
        curios.setStackInSlot(1, chaotic);
        s.testCurios = curios;
        for (int i = 0; i < 3; i++) ShieldService.tick(p);
        ShieldService.commit(s);
        h.assertTrue(s.stack() == chaotic, "the Chaotic one works");
        h.assertValueEqual(s.radius(), 5F, "with its radius");
        h.assertValueEqual(ShieldEnergy.stored(chaotic), FULL - 3 * 30, "it drains");
        h.assertValueEqual(ShieldEnergy.stored(wyvern), FULL, "the Wyvern one doesn't");
        h.assertValueEqual(ShieldEnergy.stored(draconic), FULL, "the Draconic one doesn't");
        h.succeed();
    }

    /** With zombies on the block list a zombie stays inside, while a skeleton is pushed out. */
    static void blockListPasses(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(0, FULL));
        ShieldService.of(p).testBlockList = ShieldRules.parse(List.of("minecraft:zombie"));
        Zombie z = mob(h, EntityType.ZOMBIE, 5);
        Mob sk = mob(h, EntityType.SKELETON, 3);
        double before = flat(p, z);
        ShieldService.tick(p);
        h.assertTrue(Math.abs(flat(p, z) - before) < 1e-6, "the listed zombie walks in");
        h.assertTrue(flat(p, sk) >= 3, "the skeleton is pushed out");
        h.succeed();
    }
}

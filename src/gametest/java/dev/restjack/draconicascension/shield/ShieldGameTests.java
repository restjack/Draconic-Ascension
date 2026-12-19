package dev.restjack.draconicascension.shield;

import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.rift.RiftData;
import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * #500 steps 1 to 3: the Shield Gauntlet's core (step 2's reflect, pulse, overload, low power and friends; step 3's planted
 * dome, fall and lava cover, Rift charging, armor top-up and broken look) on a fake player standing in the middle of a 9 x 9 room with the gauntlet in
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
                new DAGameTests.Test("shield_block_list_passes", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::blockListPasses),
                // step 2
                new DAGameTests.Test("shield_reflect_hits_shooter", DAGameTests.AIR_9x5x9, 60, ShieldGameTests::reflectHitsShooter),
                new DAGameTests.Test("shield_reflect_costs_energy", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::reflectCostsEnergy),
                new DAGameTests.Test("shield_pulse_pushes_out", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::pulsePushesOut),
                new DAGameTests.Test("shield_pulse_on_hit", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::pulseOnHit),
                new DAGameTests.Test("shield_overload_breaks_then_back", DAGameTests.AIR_9x5x9, 100, ShieldGameTests::overloadBreaks),
                new DAGameTests.Test("shield_low_power_warns_once", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::lowPowerOnce),
                new DAGameTests.Test("shield_friends_pass", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::friendsPass),
                // step 3
                new DAGameTests.Test("shield_planted_keeps_mobs_out", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::plantedKeepsMobsOut),
                new DAGameTests.Test("shield_plant_pick_up", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::plantPickUp),
                new DAGameTests.Test("shield_fall_blocked_for_energy", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::fallBlocked),
                new DAGameTests.Test("shield_lava_covered_then_runs_out", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::lavaCovered),
                new DAGameTests.Test("shield_rift_charging_worn", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::riftCharging),
                new DAGameTests.Test("shield_armor_top_up", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::armorTopUp),
                new DAGameTests.Test("shield_broken_state", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::brokenState),
                // #501
                new DAGameTests.Test("shield_off_hand_without_curios", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::offHandWithoutCurios),
                new DAGameTests.Test("shield_curios_slot_only", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::curiosSlotOnly),
                new DAGameTests.Test("shield_spare_look_cleared", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::spareLookCleared),
                new DAGameTests.Test("shield_creative_tabs_full_copies", DAGameTests.AIR_5x4x5, 20, ShieldGameTests::creativeFullCopies),
                // #506
                new DAGameTests.Test("shield_edge_hurts_hostile", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::edgeHurtsHostile),
                new DAGameTests.Test("shield_edge_spares_friends", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::edgeSparesFriends),
                new DAGameTests.Test("shield_settings_packet", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::settingsPacket),
                new DAGameTests.Test("shield_smaller_drains_less", DAGameTests.AIR_9x5x9, 40, ShieldGameTests::smallerDrainsLess),
                // #509
                new DAGameTests.Test("shield_blast_outside_held", DAGameTests.AIR_9x5x9, 20, ShieldGameTests::blastOutsideHeld),
                new DAGameTests.Test("shield_blast_inside_held", DAGameTests.AIR_9x5x9, 20, ShieldGameTests::blastInsideHeld),
                new DAGameTests.Test("shield_big_blast_breaks", DAGameTests.AIR_9x5x9, 20, ShieldGameTests::bigBlastBreaks),
                new DAGameTests.Test("shield_outgoing_shots", DAGameTests.AIR_9x5x9, 20, ShieldGameTests::outgoingShots),
                new DAGameTests.Test("shield_planted_traps_mob", DAGameTests.AIR_9x5x9, 100, ShieldGameTests::plantedTrapsMob),
                new DAGameTests.Test("shield_planted_drops_after_time", DAGameTests.AIR_9x5x9, 100, ShieldGameTests::plantedDropsAfterTime),
                new DAGameTests.Test("shield_no_charge_all_through", DAGameTests.AIR_9x5x9, 20, ShieldGameTests::noChargeAllThrough),
                new DAGameTests.Test("shield_planted_in_air_full_sphere", DAGameTests.AIR_9x5x9, 20, ShieldGameTests::plantedInAirFullSphere),
                // #602: the Drake gauntlet
                new DAGameTests.Test("shield_drake_dome_radius", DAGameTests.AIR_9x5x9, 20, ShieldGameTests::drakeDomeRadius),
                new DAGameTests.Test("shield_drake_charge_use", DAGameTests.AIR_9x5x9, 20, ShieldGameTests::drakeChargeUse),
                new DAGameTests.Test("shield_drake_holds_creeper_blast", DAGameTests.AIR_9x5x9, 20, ShieldGameTests::drakeHoldsCreeper),
                new DAGameTests.Test("shield_drake_breaks_on_tnt", DAGameTests.AIR_9x5x9, 20, ShieldGameTests::drakeBreaksOnTnt),
                new DAGameTests.Test("shield_drake_plant_15s", DAGameTests.AIR_9x5x9, 360, ShieldGameTests::drakePlant15s),
                new DAGameTests.Test("shield_old_ids_keep_tier", DAGameTests.AIR_9x5x9, 20, ShieldGameTests::oldIdsKeepTier));
    }

    /** The room's middle block (relative). */
    static final BlockPos MID = new BlockPos(4, 1, 4);
    static final long FULL = 100_000;

    /** Small, test-only numbers: radius 2 / 3 / 4 / 5, standby 5 / 10 / 20 / 30, active 50 / 100 / 200 / 300 a tick (Drake to Chaotic), active 10 ticks. */
    static ShieldMath.Tuning tuning() {
        return new ShieldMath.Tuning(new int[]{2, 3, 4, 5}, new long[]{FULL, FULL, FULL, FULL}, new long[]{5, 10, 20, 30}, new long[]{50, 100, 200, 300}, 10, false);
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
        ShieldService.of(p).testCombat = combat(false, 0, 1_000, 0);
        ShieldService.of(p).testUtility = utility(32, false);
        ShieldService.of(p).testEdge = edge(false); // #506: only the edge tests hurt mobs
        ShieldService.of(p).testDeflect = deflect(false, false, 0, 0); // #509: blasts held; no outgoing stop, no trap, no time limit
        return p;
    }

    /**
     * #509 test numbers: blasts held for 1,000 / 2,000 / 3,000 a point of power, over 6 power breaks it; outgoing shots
     * stopped as given (My shots pass allowed); a planted dome traps mobs as given (never players), lasts {@code plantTicks}
     * (0: no limit), then {@code cooldown} ticks before the next.
     */
    static ShieldMath.Deflect deflect(boolean outgoing, boolean trap, int plantTicks, int cooldown) {
        return new ShieldMath.Deflect(true, new long[]{500, 1_000, 2_000, 3_000}, new float[]{6, 6, 6, 6}, outgoing, true, trap, false,
                new int[]{plantTicks, plantTicks, plantTicks, plantTicks}, cooldown);
    }

    /** #506 test numbers: edge damage {@code on} or off on the "server", 2 / 3 / 4 damage for 500 / 700 / 900 a hit, a 20-tick cooldown. */
    static ShieldMath.Edge edge(boolean on) {
        return new ShieldMath.Edge(on, new float[]{1, 2, 3, 4}, new long[]{300, 500, 700, 900}, 20);
    }

    /**
     * Step 3 test numbers: a planted dome picked up beyond {@code plantRange}, drain x1.5 while planted; fall cover 1,000
     * a point; fire cover 100 a tick for 5 ticks; the armor top-up as given, keeping 50% in the chestpiece.
     */
    static ShieldMath.Utility utility(int plantRange, boolean armor) {
        return new ShieldMath.Utility(plantRange, 150, true, 1_000, true, 100, 5, armor, 50);
    }

    /**
     * Step 2 test numbers: reflect allowed (5,000 / 7,000 a projectile), pulse 1,000 / 2,000 / 3,000 with a 20-tick
     * cooldown, {@code pulseOnHit} as given, {@code maxHits} hits in 40 ticks, a hit of {@code heavy} or more breaks it
     * (0: never), 10 ticks broken, the low-power line at {@code lowPercent}, friends pass.
     */
    static ShieldMath.Combat combat(boolean pulseOnHit, int lowPercent, int maxHits, float heavy) {
        return new ShieldMath.Combat(true, new long[]{0, 0, 5_000, 7_000}, new long[]{500, 1_000, 2_000, 3_000}, 20, pulseOnHit,
                new int[]{maxHits, maxHits, maxHits, maxHits}, 40, new float[]{heavy, heavy, heavy, heavy}, new int[]{10, 10, 10, 10}, lowPercent, true, true);
    }

    /** Test numbers with no drain at all, so a test sees only the step 2 costs. Radius 3 for every tier. */
    static ShieldMath.Tuning noDrain(boolean pvp) {
        return new ShieldMath.Tuning(new int[]{3, 3, 3, 3}, new long[]{FULL, FULL, FULL, FULL}, new long[]{0, 0, 0, 0}, new long[]{0, 0, 0, 0}, 10, pvp);
    }

    /** An arrow from {@code owner} at the given room spot, flying sideways at {@code vx} without gravity. */
    static Arrow arrow(GameTestHelper h, Entity owner, double x, double vx) {
        Arrow a = h.spawn(EntityType.ARROW, new Vec3(x, 1.9, 4.5));
        a.setNoGravity(true);
        a.setOwner(owner);
        a.setDeltaMovement(vx, 0, 0);
        return a;
    }

    static Wolf wolf(GameTestHelper h, int x, int z, Player owner) {
        Wolf w = h.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(x, 1, z));
        if (owner != null) {
            w.setTame(true, false);
            w.setOwner(owner);
        }
        return w;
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
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        Zombie z = mob(h, EntityType.ZOMBIE, 5);
        h.assertTrue(flat(p, z) < 2, "the zombie starts inside");
        ShieldService.tick(p);
        h.assertValueEqual(ShieldService.of(p).mode(), ShieldMath.Mode.STANDBY, "standby");
        h.assertTrue(flat(p, z) >= 3, "pushed out to the edge: " + flat(p, z));
        h.succeed();
    }

    /** An arrow from one side and a snowball from the other stop at the edge; the shield turns active. */
    static void projectilesStopped(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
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
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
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
        ItemStack g = gauntlet(ShieldMath.WYVERN, FULL);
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
        ItemStack g = gauntlet(ShieldMath.WYVERN, 0);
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
        ItemStack wyvern = gauntlet(ShieldMath.WYVERN, FULL), draconic = gauntlet(ShieldMath.DRACONIC, FULL), chaotic = gauntlet(ShieldMath.CHAOTIC, FULL);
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
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.of(p).testBlockList = ShieldRules.parse(List.of("minecraft:zombie"));
        Zombie z = mob(h, EntityType.ZOMBIE, 5);
        Mob sk = mob(h, EntityType.SKELETON, 3);
        double before = flat(p, z);
        ShieldService.tick(p);
        h.assertTrue(Math.abs(flat(p, z) - before) < 1e-6, "the listed zombie walks in");
        h.assertTrue(flat(p, sk) >= 3, "the skeleton is pushed out");
        h.succeed();
    }

    // ------------------------------------------------------------------ step 2

    /** A Draconic gauntlet with reflect on sends a skeleton's arrow back; the arrow is the wearer's and hurts the skeleton. */
    static void reflectHitsShooter(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.DRACONIC, FULL);
        g.set(ShieldGauntlets.REFLECT.get(), true);
        FakePlayer p = wearer(h, g);
        ShieldService.of(p).testTuning = noDrain(false);
        Mob sk = mob(h, EntityType.SKELETON, 8); // 4 blocks off: outside radius 3, not pushed
        Arrow a = arrow(h, sk, 7.3, -0.6);
        h.onEachTick(() -> ShieldService.tick(p));
        h.succeedWhen(() -> {
            h.assertValueEqual(ShieldService.of(p).reflected, 1, "sent back once");
            h.assertTrue(a.getOwner() == p, "the arrow is the wearer's now");
            DamageSource last = sk.getLastDamageSource();
            h.assertTrue(last != null && last.getEntity() == p, "the skeleton was hit by its own arrow, as the wearer's");
        });
    }

    /** Reflect takes its cost; short of it, or on a Wyvern gauntlet, or turned off, the arrow is only stopped. */
    static void reflectCostsEnergy(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.DRACONIC, FULL);
        g.set(ShieldGauntlets.REFLECT.get(), true);
        FakePlayer p = wearer(h, g);
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        Mob sk = mob(h, EntityType.SKELETON, 8);
        Arrow a = arrow(h, sk, 7.3, -0.6);
        ShieldService.tick(p);
        h.assertFalse(a.isRemoved(), "reflected, not stopped");
        h.assertValueEqual(s.stored(), FULL - 5_000, "the Draconic reflect cost");
        a.discard();
        g.set(ShieldGauntlets.REFLECT.get(), false);
        Arrow b = arrow(h, sk, 7.3, -0.6);
        ShieldService.tick(p);
        h.assertTrue(b.isRemoved(), "reflect off: stopped");
        h.assertValueEqual(s.stored(), FULL - 5_000, "no cost");
        ItemStack wyvern = gauntlet(ShieldMath.WYVERN, FULL);
        wyvern.set(ShieldGauntlets.REFLECT.get(), true);
        p.setItemInHand(InteractionHand.OFF_HAND, wyvern);
        Arrow c = arrow(h, sk, 7.3, -0.6);
        ShieldService.tick(p);
        h.assertTrue(s.stack() == wyvern, "the Wyvern one works now");
        h.assertTrue(c.isRemoved(), "a Wyvern gauntlet can't reflect");
        ItemStack poor = gauntlet(ShieldMath.CHAOTIC, 6_000);
        poor.set(ShieldGauntlets.REFLECT.get(), true);
        p.setItemInHand(InteractionHand.OFF_HAND, poor);
        Arrow d = arrow(h, sk, 7.3, -0.6);
        ShieldService.tick(p);
        h.assertTrue(d.isRemoved(), "short of the Chaotic cost (7,000): stopped");
        h.assertValueEqual(s.reflected, 1, "one reflect in all");
        h.succeed();
    }

    /** The pulse key throws an untamed wolf out past the edge for its cost; the wearer's tamed wolf stays; then a cooldown. */
    static void pulsePushesOut(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        Wolf wild = wolf(h, 6, 4, null), pet = wolf(h, 2, 4, p);
        double petBefore = flat(p, pet);
        ShieldService.tick(p);
        h.assertTrue(flat(p, wild) < 2.5, "the standing shield leaves a neutral wolf: " + flat(p, wild));
        ShieldService.onKey(p, ShieldNet.Key.PULSE);
        h.assertValueEqual(s.pulses, 1, "pulsed");
        h.assertTrue(flat(p, wild) >= 3, "the wild wolf is out past the edge: " + flat(p, wild));
        h.assertTrue(wild.getDeltaMovement().x > 0.5, "and flying outward");
        h.assertTrue(Math.abs(flat(p, pet) - petBefore) < 1e-6, "the tamed wolf stays");
        h.assertValueEqual(s.stored(), FULL - 1_000, "the Wyvern pulse cost");
        ShieldService.onKey(p, ShieldNet.Key.PULSE);
        h.assertValueEqual(s.pulses, 1, "cooldown: no second pulse");
        h.assertValueEqual(s.stored(), FULL - 1_000, "and no cost");
        h.succeed();
    }

    /** With pulseOnHit, a melee hit that wakes the shield throws the wolf out by itself. */
    static void pulseOnHit(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testCombat = combat(true, 0, 1_000, 0);
        Wolf wild = wolf(h, 6, 4, null);
        Zombie z = mob(h, EntityType.ZOMBIE, 8);
        ShieldService.tick(p);
        h.assertTrue(ShieldService.onMelee(p, p.damageSources().mobAttack(z), h.getLevel().getGameTime()), "the hit wakes it");
        h.assertValueEqual(s.pulses, 1, "and a pulse went off");
        h.assertTrue(flat(p, wild) >= 3, "the wolf is out");
        h.succeed();
    }

    /** Three hits where two are allowed break it (off, no drain); it comes back after the break time; one heavy hit breaks it again. */
    static void overloadBreaks(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testCombat = combat(false, 0, 2, 30);
        Zombie z = mob(h, EntityType.ZOMBIE, 8);
        boolean[] ticking = {false};
        h.onEachTick(() -> {
            if (ticking[0]) ShieldService.tick(p);
        });
        h.startSequence()
                .thenExecute(() -> {
                    ShieldService.tick(p);
                    long now = h.getLevel().getGameTime();
                    for (int i = 0; i < 3; i++) ShieldService.onMelee(p, p.damageSources().mobAttack(z), 1, now);
                    h.assertValueEqual(s.breaks, 1, "broken");
                    h.assertValueEqual(s.mode(), ShieldMath.Mode.OFF, "off");
                    long before = s.stored();
                    ShieldService.tick(p);
                    h.assertValueEqual(s.mode(), ShieldMath.Mode.OFF, "still off");
                    h.assertValueEqual(s.stored(), before, "a broken shield uses nothing");
                    ticking[0] = true;
                })
                .thenWaitUntil(() -> h.assertValueEqual(s.mode(), ShieldMath.Mode.STANDBY, "back after the break time"))
                .thenExecute(() -> {
                    h.assertFalse(s.broken(), "no longer broken");
                    ShieldService.onMelee(p, p.damageSources().mobAttack(z), 30, h.getLevel().getGameTime());
                    h.assertValueEqual(s.breaks, 2, "one heavy hit breaks it");
                    h.assertValueEqual(s.mode(), ShieldMath.Mode.OFF, "off again");
                })
                .thenSucceed();
    }

    /** The charge drains under 50%: one warning, not one a tick. */
    static void lowPowerOnce(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL / 2 + 50)); // 10 a tick on standby: under the line after 6 ticks
        ShieldService.State s = ShieldService.of(p);
        s.testCombat = combat(false, 50, 1_000, 0);
        for (int i = 0; i < 5; i++) ShieldService.tick(p);
        h.assertValueEqual(s.lowWarnings, 0, "still over 50%");
        for (int i = 0; i < 30; i++) ShieldService.tick(p);
        h.assertValueEqual(s.lowWarnings, 1, "warned once");
        ItemStack low = gauntlet(ShieldMath.DRACONIC, 10);
        p.setItemInHand(InteractionHand.OFF_HAND, low);
        for (int i = 0; i < 5; i++) ShieldService.tick(p);
        h.assertValueEqual(s.lowWarnings, 1, "a gauntlet put on already low doesn't warn");
        h.succeed();
    }

    /**
     * Friends (a /rift party, DA's team rule; PvP on in the test numbers): a team mate's arrow passes, a stranger's is
     * stopped (where the server allows PvP); a team mate's tamed wolf stays through a pulse, a stranger's is thrown
     * out. With the gauntlet's friends set to nobody, the team mate's arrow is stopped too.
     */
    static void friendsPass(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.WYVERN, FULL);
        FakePlayer p = wearer(h, g);
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(true);
        FakePlayer mate = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "da-shield-mate"));
        FakePlayer stranger = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "da-shield-stranger"));
        RiftData d = RiftData.get(h.getLevel().getServer());
        UUID leader = p.getUUID();
        d.parties.put(leader, new HashSet<>(Set.of(p.getUUID(), mate.getUUID())));
        d.partyNames.put(leader, "shield test party");
        try {
            h.assertTrue(TeamAccess.sameTeam(h.getLevel().getServer(), leader, mate.getUUID()), "the party makes a team");
            Arrow fromMate = arrow(h, mate, 7.3, -0.6), fromStranger = arrow(h, stranger, 1.7, 0.6);
            ShieldService.tick(p);
            h.assertFalse(fromMate.isRemoved(), "the team mate's arrow passes");
            if (stranger.canHarmPlayer(p)) h.assertTrue(fromStranger.isRemoved(), "the stranger's arrow is stopped");
            fromMate.discard();
            fromStranger.discard();

            Wolf matePet = wolf(h, 4, 6, mate), strangerPet = wolf(h, 4, 2, stranger);
            double before = flat(p, matePet);
            ShieldService.onKey(p, ShieldNet.Key.PULSE);
            h.assertValueEqual(s.pulses, 1, "pulsed");
            h.assertTrue(Math.abs(flat(p, matePet) - before) < 1e-6, "the team mate's wolf stays");
            h.assertTrue(flat(p, strangerPet) >= 3, "the stranger's wolf is thrown out");

            ShieldService.onKey(p, ShieldNet.Key.FRIENDS); // team and pets -> pets only
            h.assertValueEqual(g.get(ShieldGauntlets.FRIENDS.get()), ShieldRules.Friends.PETS, "the options key: pets only");
            Arrow again = arrow(h, mate, 7.3, -0.6);
            ShieldService.tick(p);
            if (mate.canHarmPlayer(p)) h.assertTrue(again.isRemoved(), "pets only: the team mate's arrow is stopped now");
            ShieldService.onKey(p, ShieldNet.Key.REFLECT);
            h.assertFalse(Boolean.TRUE.equals(g.get(ShieldGauntlets.REFLECT.get())), "a Wyvern gauntlet can't turn reflect on");
        } finally {
            d.parties.remove(leader);
            d.partyNames.remove(leader);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ step 3

    /**
     * Planted in the middle, the dome keeps a zombie out of its own sphere while the wearer stands at the room's edge,
     * outside it: a zombie next to the wearer is not its business, nor is a hit on the wearer. It drains x1.5.
     */
    static void plantedKeepsMobsOut(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        ShieldService.tick(p);
        ShieldService.onKey(p, ShieldNet.Key.PLANT);
        h.assertTrue(s.planted() != null, "planted");
        Vec3 c = s.planted();
        BlockPos abs = h.absolutePos(BlockPos.ZERO);
        p.snapTo(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 4.5, 0F, 0F); // walks to the room's edge: 4 blocks off, outside radius 3
        Zombie inside = mob(h, EntityType.ZOMBIE, 5); // 1 block from the dome's middle
        Zombie byWearer = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1)); // 3 from the wearer, over 4 from the middle
        Vec3 byBefore = byWearer.position();
        long before = s.stored();
        ShieldService.tick(p);
        h.assertTrue(s.planted() == c, "still planted where it was");
        h.assertValueEqual(before - s.stored(), 15L, "planted standby drain: 10 x 150%");
        Vec3 m = inside.getBoundingBox().getCenter();
        h.assertTrue(Math.hypot(m.x - c.x, m.z - c.z) >= 3, "the zombie is pushed out of the planted sphere");
        h.assertTrue(byWearer.position().distanceTo(byBefore) < 1e-6, "the zombie by the wearer is left alone");
        h.assertFalse(ShieldService.onMelee(p, p.damageSources().mobAttack(byWearer), h.getLevel().getGameTime()), "a hit on the wearer outside the dome doesn't wake it");
        h.assertValueEqual(ShieldNet.dome(p, s).planted(), true, "the dome packet says planted");
        h.assertTrue(ShieldNet.dome(p, s).x() == c.x && ShieldNet.dome(p, s).z() == c.z, "at the planted middle");
        h.succeed();
    }

    /** The key plants it and picks it up again; walking past plantRange picks it up by itself; with no charge nothing is planted. */
    static void plantPickUp(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testUtility = utility(3, false);
        ShieldService.tick(p);
        ShieldService.onKey(p, ShieldNet.Key.PLANT);
        h.assertTrue(s.planted() != null, "planted");
        ShieldService.onKey(p, ShieldNet.Key.PLANT);
        h.assertTrue(s.planted() == null, "picked up by the key");
        ShieldService.onKey(p, ShieldNet.Key.PLANT);
        h.assertTrue(s.planted() != null, "planted again");
        BlockPos abs = h.absolutePos(BlockPos.ZERO);
        p.snapTo(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 4.5, 0F, 0F); // 4 blocks away, plantRange 3
        ShieldService.tick(p);
        h.assertTrue(s.planted() == null, "too far: picked up by itself");
        h.assertTrue(ShieldService.center(p, s).distanceTo(p.position()) < 2, "the sphere is around the wearer again");
        FakePlayer empty = wearer(h, gauntlet(ShieldMath.WYVERN, 0));
        ShieldService.tick(empty);
        ShieldService.onKey(empty, ShieldNet.Key.PLANT);
        h.assertTrue(ShieldService.of(empty).planted() == null, "no charge: nothing to plant");
        h.succeed();
    }

    /** A 10-point fall is taken for 10 x 1,000; with 4,500 left a second fall is taken in part (4.5 points). Not a hit. */
    static void fallBlocked(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        ShieldService.tick(p);
        long now = h.getLevel().getGameTime();
        h.assertValueEqual(ShieldService.cover(p, p.damageSources().fall(), 10F, now), 0F, "the fall is taken");
        h.assertValueEqual(s.stored(), FULL - 10_000, "for 1,000 a point");
        h.assertValueEqual(s.mode(), ShieldMath.Mode.STANDBY, "a fall doesn't wake the shield");
        ShieldService.commit(s);
        ShieldEnergy.set(s.stack(), 4_500);
        float left = ShieldService.cover(p, p.damageSources().fall(), 10F, now);
        h.assertTrue(Math.abs(left - 5.5F) < 1e-3, "short of energy it takes what it can pay for: " + left);
        h.assertValueEqual(s.stored(), 0L, "and the charge is spent");
        h.assertValueEqual(ShieldService.cover(p, p.damageSources().generic(), 3F, now), 3F, "other damage is left alone");
        h.succeed();
    }

    /** Lava contact is taken for 100 a tick for 5 ticks, then it runs out (one warning); 3 s out of the heat starts a new contact. */
    static void lavaCovered(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        ShieldService.tick(p);
        long now = h.getLevel().getGameTime();
        for (int i = 0; i < 5; i++) {
            h.assertValueEqual(ShieldService.cover(p, p.damageSources().lava(), 4F, now + i), 0F, "covered, tick " + i);
            h.assertValueEqual(ShieldService.cover(p, p.damageSources().onFire(), 1F, now + i), 0F, "burning in the same tick is covered too");
        }
        h.assertValueEqual(s.stored(), FULL - 500, "100 a tick, once a tick");
        h.assertValueEqual(ShieldService.cover(p, p.damageSources().lava(), 4F, now + 5), 4F, "the cover ran out");
        h.assertValueEqual(s.stored(), FULL - 500, "nothing taken once it ran out");
        long later = now + 5 + ShieldMath.FIRE_RESET_TICKS + 1;
        h.assertValueEqual(ShieldService.cover(p, p.damageSources().inFire(), 2F, later), 0F, "a new contact is covered again");
        h.assertValueEqual(s.fireCovered, 6, "six ticks covered in all");
        h.succeed();
    }

    /**
     * The Rift charge network fills a worn gauntlet with nothing added for it: a Creative Rift Charger under the wearer
     * charges the off-hand gauntlet like any worn item (the server's charging tick; a fake player gets it by hand).
     */
    static void riftCharging(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.WYVERN, 0);
        FakePlayer p = wearer(h, g);
        h.setBlock(new BlockPos(MID.getX(), 0, MID.getZ()), dev.restjack.draconicascension.riftcharge.RiftCharge.CREATIVE.get());
        h.succeedWhen(() -> {
            dev.restjack.draconicascension.riftcharge.ChargeService.chargeNow(p);
            h.assertTrue(ShieldEnergy.stored(g) > 0, "the charger filled the worn gauntlet");
        });
    }

    /** A worn Draconic chestpiece tops the gauntlet up, but never below its 50% reserve; with the top-up off nothing moves. */
    static void armorTopUp(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.WYVERN, 0);
        FakePlayer p = wearer(h, g);
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        ItemStack chest = new ItemStack(com.brandon3055.draconicevolution.init.DEContent.CHESTPIECE_DRACONIC.get());
        try (com.brandon3055.draconicevolution.api.capability.ModuleHost host = com.brandon3055.draconicevolution.api.capability.DECapabilities.getHost(chest)) {
            var e = com.brandon3055.draconicevolution.init.DEModules.DRACONIC_ENERGY.get().createEntity();
            e.setPos(0, 0);
            host.addModule(e, new com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext(chest, null, net.minecraft.world.entity.EquipmentSlot.CHEST));
        }
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, chest);
        var st = EnergyUtils.getStorage(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
        h.assertTrue(st != null && st.getMaxOPStored() > 0, "the chestpiece holds energy");
        st.modifyEnergyStored(st.getMaxOPStored());
        long cap = st.getMaxOPStored();
        ShieldService.tick(p);
        h.assertValueEqual(ShieldService.topUp(p, s), 0L, "the top-up is off in the test numbers");
        s.testUtility = utility(32, true);
        long got = ShieldService.topUp(p, s);
        h.assertTrue(got > 0, "topped up from the chestpiece");
        h.assertValueEqual(got, Math.min(FULL, Math.min(ShieldMath.receiveRate(FULL) * 20, cap - (cap + 1) / 2)), "at most a second's charge rate");
        h.assertValueEqual(ShieldEnergy.stored(g), got, "the gauntlet has it");
        var now = EnergyUtils.getStorage(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)); // a fresh view: one holds its own copy
        h.assertValueEqual(now.getOPStored(), cap - got, "the chestpiece lost it");
        now.modifyEnergyStored(-(now.getOPStored() - cap / 2)); // down to its reserve
        h.assertValueEqual(ShieldService.topUp(p, s), 0L, "never under the 50% reserve");
        h.succeed();
    }

    /** A broken shield says so: the dome packet has the broken flag and the tier's radius, the item's look the broken bit. */
    static void brokenState(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.WYVERN, FULL);
        FakePlayer p = wearer(h, g);
        ShieldService.State s = ShieldService.of(p);
        s.testCombat = combat(false, 0, 1_000, 5);
        Zombie z = mob(h, EntityType.ZOMBIE, 8);
        ShieldService.tick(p);
        ShieldService.onMelee(p, p.damageSources().mobAttack(z), 6, h.getLevel().getGameTime());
        h.assertTrue(s.broken(), "broken by a heavy hit");
        ShieldNet.Dome d = ShieldNet.dome(p, s);
        h.assertTrue(d.broken() && d.modeEnum() == ShieldMath.Mode.OFF, "the packet: off, broken");
        h.assertValueEqual(d.radius(), 3F, "with the tier's radius, for the grey dome");
        Integer look = g.get(ShieldGauntlets.MODE.get());
        h.assertTrue(look != null && (look & ShieldService.LOOK_BROKEN) != 0, "the tooltip reads broken, not off (no charge)");
        h.succeed();
    }

    // ------------------------------------------------------------------ #501: where it works, and no stale look

    /**
     * #501: the off hand works with no Curios at all (the GameTest server has none and no test slots are set): the shield
     * comes up, the item's look is set and the stack hashes as a client click does. Moved to the main hand it lets go:
     * Off, and the look is gone. Then a stale look on it in the inventory is dropped by its inventory tick.
     */
    static void offHandWithoutCurios(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.WYVERN, FULL);
        FakePlayer p = wearer(h, g);
        ShieldService.State s = ShieldService.of(p);
        h.assertTrue(s.testCurios == null && dev.restjack.draconicascension.riftcharge.ChargeService.curios(p) == null, "no Curios here");
        ShieldService.tick(p);
        h.assertValueEqual(s.mode(), ShieldMath.Mode.STANDBY, "the off hand works");
        h.assertTrue(s.stack() == g, "this gauntlet");
        h.assertTrue(g.has(ShieldGauntlets.MODE.get()), "the look is on the item");
        dev.restjack.draconicascension.ComponentHashGameTests.clickHash(h, g); // throws as the client did before #501
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.MAIN_HAND, g);
        ShieldService.tick(p);
        h.assertValueEqual(s.mode(), ShieldMath.Mode.OFF, "the main hand does not work");
        h.assertTrue(s.stack().isEmpty(), "let go");
        h.assertFalse(g.has(ShieldGauntlets.MODE.get()), "the look came off with it");
        g.set(ShieldGauntlets.MODE.get(), ShieldMath.Mode.ACTIVE.ordinal() | ShieldService.LOOK_PLANTED);
        g.inventoryTick(h.getLevel(), p, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        h.assertFalse(g.has(ShieldGauntlets.MODE.get()), "a stale look in the inventory is dropped");
        h.succeed();
    }

    /**
     * #501: a gauntlet in a Curios slot only (the off hand empty) works; its look goes back into the slot and hashes.
     * Taken out of the slot it lets go and the look is gone.
     */
    static void curiosSlotOnly(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.DRACONIC, FULL);
        FakePlayer p = wearer(h, ItemStack.EMPTY);
        ShieldService.State s = ShieldService.of(p);
        ItemStackHandler curios = new ItemStackHandler(1);
        curios.setStackInSlot(0, g);
        s.testCurios = curios;
        ShieldService.tick(p);
        h.assertValueEqual(s.mode(), ShieldMath.Mode.STANDBY, "the Curios slot works");
        h.assertTrue(s.stack() == g, "this gauntlet");
        h.assertTrue(curios.getStackInSlot(0).has(ShieldGauntlets.MODE.get()), "the look is on the item in the slot");
        dev.restjack.draconicascension.ComponentHashGameTests.clickHash(h, curios.getStackInSlot(0));
        curios.setStackInSlot(0, ItemStack.EMPTY);
        ShieldService.tick(p);
        h.assertValueEqual(s.mode(), ShieldMath.Mode.OFF, "taken off: off");
        h.assertFalse(g.has(ShieldGauntlets.MODE.get()), "and the look came off with it");
        h.succeed();
    }

    /**
     * #501: a spare gauntlet worn next to the working one never shows a mode: a Wyvern one in the off hand carrying an old
     * "active, planted" look (as from a save) loses it at the first scan, while the Chaotic one in the Curios slot works.
     */
    static void spareLookCleared(GameTestHelper h) {
        ItemStack wyvern = gauntlet(ShieldMath.WYVERN, FULL), chaotic = gauntlet(ShieldMath.CHAOTIC, FULL);
        wyvern.set(ShieldGauntlets.MODE.get(), ShieldMath.Mode.ACTIVE.ordinal() | ShieldService.LOOK_PLANTED);
        FakePlayer p = wearer(h, wyvern);
        ShieldService.State s = ShieldService.of(p);
        ItemStackHandler curios = new ItemStackHandler(1);
        curios.setStackInSlot(0, chaotic);
        s.testCurios = curios;
        ShieldService.tick(p);
        h.assertTrue(s.stack() == chaotic, "the Chaotic one works");
        h.assertTrue(chaotic.has(ShieldGauntlets.MODE.get()), "and shows its mode");
        h.assertFalse(wyvern.has(ShieldGauntlets.MODE.get()), "the spare one's old look is gone");
        h.succeed();
    }

    /**
     * #505: every creative tab with the gauntlet (vanilla Combat and DA's Items tab) shows each tier empty and, right
     * after it, a full copy (energy == capacity) that hashes like a click.
     */
    static void creativeFullCopies(GameTestHelper h) {
        var level = h.getLevel();
        var params = new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true, level.registryAccess());
        for (var key : List.of(net.minecraft.world.item.CreativeModeTabs.COMBAT,
                net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath(dev.restjack.draconicascension.DraconicAscension.MODID, "items")))) {
            var tab = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(key);
            tab.buildContents(params);
            List<ItemStack> shown = List.copyOf(tab.getDisplayItems());
            for (var holder : ShieldGauntlets.ITEM_LIST) {
                int at = -1;
                for (int i = 0; i < shown.size(); i++) if (shown.get(i).is(holder.get())) { at = i; break; }
                h.assertTrue(at >= 0 && at + 1 < shown.size(), holder.getId() + " missing in " + key.identifier());
                ItemStack empty = shown.get(at), full = shown.get(at + 1);
                h.assertValueEqual(ShieldEnergy.stored(empty), 0L, holder.getId() + " first copy empty in " + key.identifier());
                h.assertTrue(full.is(holder.get()), holder.getId() + " full copy right after the empty one in " + key.identifier());
                long cap = ShieldEnergy.capacity(full);
                h.assertTrue(cap > 0, "capacity > 0");
                h.assertValueEqual(ShieldEnergy.stored(full), cap, holder.getId() + " full copy in " + key.identifier());
                h.assertValueEqual(shown.stream().filter(st -> st.is(holder.get())).count(), 2L, holder.getId() + " shown twice in " + key.identifier());
                dev.restjack.draconicascension.ComponentHashGameTests.clickHash(h, full);
            }
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ #506

    /**
     * A zombie the edge pushes out takes a little damage (the Wyvern 2) for the edge cost, once: pushed in again in the
     * same tick it is not hurt again (cooldown), but it is pushed.
     */
    static void edgeHurtsHostile(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        s.testEdge = edge(true);
        Zombie z = mob(h, EntityType.ZOMBIE, 5);
        float max = z.getHealth();
        ShieldService.tick(p);
        h.assertTrue(flat(p, z) >= 3, "pushed out");
        h.assertTrue(z.getHealth() < max && z.getHealth() > max - 3, "hurt a little: " + z.getHealth());
        h.assertValueEqual(s.edgeHurt, 1, "one edge hit");
        h.assertValueEqual(s.stored(), FULL - 500, "the edge cost");
        DamageSource last = z.getLastDamageSource();
        h.assertTrue(last != null && last.is(ShieldGauntlets.EDGE_DAMAGE) && last.getEntity() == p, "DA's shield edge damage, from the wearer");
        float after = z.getHealth();
        BlockPos abs = h.absolutePos(new BlockPos(5, 1, MID.getZ()));
        z.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0F, 0F);
        ShieldService.tick(p);
        h.assertTrue(flat(p, z) >= 3, "pushed out again");
        h.assertValueEqual(z.getHealth(), after, "not hurt again within the cooldown");
        h.assertValueEqual(s.stored(), FULL - 500, "and nothing paid");
        h.succeed();
    }

    /**
     * Never hurt: the wearer's tamed wolf, a block-listed zombie; a skeleton is only pushed while the gauntlet has edge
     * damage off, or the server does. Nothing paid.
     */
    static void edgeSparesFriends(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.WYVERN, FULL);
        FakePlayer p = wearer(h, g);
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        s.testEdge = edge(true);
        s.testBlockList = ShieldRules.parse(List.of("minecraft:zombie"));
        Wolf pet = wolf(h, 5, 4, p);
        Zombie z = mob(h, EntityType.ZOMBIE, 3);
        float petMax = pet.getHealth(), zMax = z.getHealth();
        g.set(ShieldGauntlets.OPTIONS.get(), ShieldOptions.DEFAULT.withEdgeDamage(false));
        Mob sk = mob(h, EntityType.SKELETON, 6);
        float skMax = sk.getHealth();
        ShieldService.tick(p);
        h.assertTrue(flat(p, sk) >= 3, "the skeleton is pushed out");
        h.assertValueEqual(sk.getHealth(), skMax, "gauntlet's edge damage off: not hurt");
        g.set(ShieldGauntlets.OPTIONS.get(), ShieldOptions.DEFAULT);
        s.testEdge = edge(false);
        BlockPos abs = h.absolutePos(new BlockPos(5, 1, 2));
        sk.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0F, 0F);
        ShieldService.tick(p);
        h.assertTrue(flat(p, sk) >= 3, "pushed out again");
        h.assertValueEqual(sk.getHealth(), skMax, "server's edge damage off: not hurt");
        s.testEdge = edge(true);
        for (int i = 0; i < 3; i++) ShieldService.tick(p);
        h.assertValueEqual(pet.getHealth(), petMax, "the tamed wolf is never hurt");
        h.assertValueEqual(z.getHealth(), zMax, "the listed zombie is never hurt");
        h.assertValueEqual(s.edgeHurt, 0, "no edge hits");
        h.assertValueEqual(s.stored(), FULL, "nothing paid");
        h.succeed();
    }

    /**
     * The settings packet's handler: the size is kept up to the tier's radius (99 on a Wyvern gauntlet of radius 3 is
     * its full size), a smaller one works at once; reflect stays off on a Wyvern (and, #602, a Drake) gauntlet; friends and the look are
     * saved and hash like a click; the dome packet carries the look; switched off: no shield and no drain.
     */
    static void settingsPacket(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.WYVERN, FULL);
        FakePlayer p = wearer(h, g);
        ShieldService.State s = ShieldService.of(p);
        ShieldService.tick(p);
        h.assertTrue(ShieldService.applySettings(p, ShieldService.TARGET_WORN, ShieldOptions.DEFAULT.withRadius(99), true, ShieldRules.Friends.PETS),
                "taken");
        h.assertValueEqual(ShieldOptions.of(g).radius(), 0, "99 is more than radius 3: the full size");
        h.assertFalse(Boolean.TRUE.equals(g.get(ShieldGauntlets.REFLECT.get())), "no reflect on a Wyvern gauntlet");
        h.assertValueEqual(g.get(ShieldGauntlets.FRIENDS.get()), ShieldRules.Friends.PETS, "friends saved");
        ShieldService.tick(p);
        h.assertValueEqual(s.radius(), 3F, "full size");
        ShieldOptions look = new ShieldOptions(true, 2, false, false, ShieldMath.DomeLook.FAINT.ordinal(), false);
        ShieldService.applySettings(p, ShieldService.TARGET_WORN, look, false, ShieldRules.Friends.NONE);
        h.assertValueEqual(ShieldOptions.of(g), look, "the settings are saved on the gauntlet");
        ShieldService.tick(p);
        h.assertValueEqual(s.radius(), 2F, "smaller at once");
        ShieldNet.Dome dome = ShieldNet.dome(p, s);
        h.assertTrue(dome.groundOff(), "the dome packet says no ground ring");
        h.assertValueEqual(dome.ownLook(), ShieldMath.DomeLook.FAINT, "and the wearer's look");
        dev.restjack.draconicascension.ComponentHashGameTests.clickHash(h, g);
        ShieldService.applySettings(p, ShieldService.TARGET_WORN, look.withOn(false), false, ShieldRules.Friends.NONE);
        long before = s.stored();
        Zombie z = mob(h, EntityType.ZOMBIE, 5);
        double at = flat(p, z);
        for (int i = 0; i < 3; i++) ShieldService.tick(p);
        h.assertValueEqual(s.mode(), ShieldMath.Mode.OFF, "switched off: no shield");
        h.assertValueEqual(s.stored(), before, "and no drain");
        h.assertTrue(Math.abs(flat(p, z) - at) < 1e-6, "the zombie is not moved");
        int mode = g.getOrDefault(ShieldGauntlets.MODE.get(), 0);
        h.assertTrue((mode & ShieldService.LOOK_SWITCHED_OFF) != 0, "the tooltip says switched off");
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        ItemStack held = gauntlet(ShieldMath.CHAOTIC, FULL);
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        h.assertTrue(ShieldService.applySettings(p, ShieldService.TARGET_MAIN_HAND, ShieldOptions.DEFAULT.withRadius(4), true, ShieldRules.Friends.BOTH),
                "the main-hand gauntlet");
        h.assertValueEqual(ShieldOptions.of(held).radius(), 4, "size 4 of 5 kept on the Chaotic gauntlet in the main hand");
        h.assertTrue(Boolean.TRUE.equals(held.get(ShieldGauntlets.REFLECT.get())), "reflect on for a Chaotic gauntlet");
        // #602: a reflect-on packet for a Drake gauntlet is ignored (its screen greys the switch)
        ItemStack drake = gauntlet(ShieldMath.DRAKE, FULL);
        p.setItemInHand(InteractionHand.MAIN_HAND, drake);
        h.assertTrue(ShieldService.applySettings(p, ShieldService.TARGET_MAIN_HAND, ShieldOptions.DEFAULT, true, ShieldRules.Friends.BOTH),
                "the main-hand Drake gauntlet");
        h.assertFalse(Boolean.TRUE.equals(drake.get(ShieldGauntlets.REFLECT.get())), "no reflect on a Drake gauntlet");
        h.succeed();
    }

    /** A Draconic gauntlet (radius 4, standby 20 a tick) set to size 2 drains 20 x (2 / 4)^2 = 5 a tick. */
    static void smallerDrainsLess(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.DRACONIC, FULL);
        g.set(ShieldGauntlets.OPTIONS.get(), ShieldOptions.DEFAULT.withRadius(2));
        FakePlayer p = wearer(h, g);
        ShieldService.State s = ShieldService.of(p);
        for (int i = 0; i < 4; i++) ShieldService.tick(p);
        h.assertValueEqual(s.radius(), 2F, "size 2");
        h.assertValueEqual(s.stored(), FULL - 4 * 5, "a quarter of the drain");
        g.set(ShieldGauntlets.OPTIONS.get(), ShieldOptions.DEFAULT);
        for (int i = 0; i < 4; i++) ShieldService.tick(p);
        h.assertValueEqual(s.stored(), FULL - 4 * 5 - 4 * 20, "full size: the full drain");
        h.succeed();
    }

    // ------------------------------------------------------------------ #509

    /** A TNT-sized blast (power 4) at a room spot (relative), as nobody's. */
    static void blast(GameTestHelper h, double x, double y, double z, float power) {
        Vec3 at = h.absoluteVec(new Vec3(x, y, z));
        h.getLevel().explode(null, at.x, at.y, at.z, power, Level.ExplosionInteraction.TNT);
    }

    /** The floor blocks (y 0) whose middle is inside a sphere of {@code r} around the room spot {@code c}, or outside it. */
    static List<BlockPos> floor(Vec3 c, double r, boolean inside) {
        List<BlockPos> out = new java.util.ArrayList<>();
        for (int x = 0; x < 9; x++)
            for (int z = 0; z < 9; z++)
                if (ShieldMath.inside(x + 0.5, 0.5, z + 0.5, c.x, c.y, c.z, r) == inside) out.add(new BlockPos(x, 0, z));
        return out;
    }

    /** The wearer's middle as a room spot. */
    static Vec3 mid(GameTestHelper h, Player p) {
        return ShieldService.center(p, ShieldService.of(p)).subtract(Vec3.atLowerCornerOf(h.absolutePos(BlockPos.ZERO)));
    }

    /**
     * TNT just outside the shield (Wyvern, radius 3): no floor block inside breaks, the pig inside is not hurt or moved,
     * the block under the blast does break, and the shield pays 4 x 1,000 and turns active.
     */
    static void blastOutsideHeld(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        Mob pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 4));
        float max = pig.getHealth();
        Vec3 pigAt = pig.position();
        ShieldService.tick(p);
        Vec3 c = mid(h, p);
        blast(h, 1.0, 1.1, 4.5, 4F);
        for (BlockPos f : floor(c, 3, true)) h.assertTrue(h.getBlockState(f).is(Blocks.STONE), "inside the shield: " + f + " is still stone");
        h.assertFalse(h.getBlockState(new BlockPos(1, 0, 4)).is(Blocks.STONE), "the floor under the blast broke");
        h.assertValueEqual(pig.getHealth(), max, "the pig inside is not hurt");
        h.assertTrue(pig.position().distanceTo(pigAt) < 1e-6, "nor pushed");
        h.assertValueEqual(s.blastsHeld, 1, "one blast held");
        h.assertValueEqual(s.stored(), FULL - 4_000, "4 power x 1,000");
        h.assertValueEqual(s.mode(), ShieldMath.Mode.ACTIVE, "a blast is a hit");
        h.succeed();
    }

    /** TNT inside the shield: the floor right under it breaks, no floor block outside breaks, and a zombie outside is not hurt. */
    static void blastInsideHeld(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        Zombie z = mob(h, EntityType.ZOMBIE, 8);
        float max = z.getHealth();
        ShieldService.tick(p);
        Vec3 c = mid(h, p);
        h.assertFalse(ShieldMath.inside(z.getBoundingBox().getCenter().x - h.absolutePos(BlockPos.ZERO).getX(), c.y, c.z, c.x, c.y, c.z, 3), "the zombie is outside");
        blast(h, 3.0, 1.1, 4.5, 4F);
        h.assertFalse(h.getBlockState(new BlockPos(3, 0, 4)).is(Blocks.STONE), "inside, the blast works as normal");
        for (BlockPos f : floor(c, 3, false)) h.assertTrue(h.getBlockState(f).is(Blocks.STONE), "outside the shield: " + f + " is still stone");
        h.assertValueEqual(z.getHealth(), max, "the zombie outside is not hurt");
        h.assertValueEqual(s.blastsHeld, 1, "one blast held");
        h.assertValueEqual(s.stored(), FULL - 4_000, "paid");
        h.succeed();
    }

    /** A blast over the tier's 6 power breaks the shield and goes through: the pig inside is hurt, nothing is paid. */
    static void bigBlastBreaks(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        Mob pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 4));
        float max = pig.getHealth();
        ShieldService.tick(p);
        blast(h, 1.0, 1.1, 4.5, 7F);
        h.assertTrue(s.broken(), "broken");
        h.assertValueEqual(s.blastsThrough, 1, "went through");
        h.assertValueEqual(s.blastsHeld, 0, "not held");
        h.assertTrue(pig.isRemoved() || pig.getHealth() < max, "the pig inside is hurt");
        h.assertValueEqual(s.stored(), FULL, "nothing paid");
        h.succeed();
    }

    /**
     * Shots leaving from inside: with "My shots pass" off the wearer's arrow stops at the edge (not a hit on the shield);
     * on, it goes out; a stranger's arrow from inside stops either way; one flying inward is left alone; the server's
     * myShotsPass off stops the wearer's too; with stopOutgoing off everything goes out as before.
     */
    static void outgoingShots(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.WYVERN, FULL);
        FakePlayer p = wearer(h, g);
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        s.testDeflect = deflect(true, false, 0, 0);
        FakePlayer stranger = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "da-shield-stranger"));
        ShieldService.tick(p);
        g.set(ShieldGauntlets.OPTIONS.get(), ShieldOptions.DEFAULT.withMyShots(false));
        Arrow own = arrow(h, p, 7.3, 0.6), inward = arrow(h, p, 7.3, -0.6);
        ShieldService.tick(p);
        h.assertTrue(own.isRemoved(), "My shots pass off: the wearer's arrow stops at the edge");
        h.assertFalse(inward.isRemoved(), "an arrow flying inward is left alone");
        h.assertValueEqual(s.heldOut, 1, "one shot held in");
        h.assertValueEqual(s.blocked, 0, "the wearer's own shot is not a hit");
        h.assertValueEqual(s.mode(), ShieldMath.Mode.STANDBY, "and doesn't wake the shield");
        inward.discard();
        g.set(ShieldGauntlets.OPTIONS.get(), ShieldOptions.DEFAULT);
        Arrow out = arrow(h, p, 7.3, 0.6), strangers = arrow(h, stranger, 7.3, 0.6);
        ShieldService.tick(p);
        h.assertFalse(out.isRemoved(), "My shots pass on: the wearer's arrow goes out");
        h.assertTrue(strangers.isRemoved(), "a stranger's arrow from inside stops");
        out.discard();
        s.testDeflect = new ShieldMath.Deflect(true, new long[]{1, 1, 1, 1}, new float[]{6, 6, 6, 6}, true, false, false, false, new int[]{0, 0, 0, 0}, 0);
        Arrow serverOff = arrow(h, p, 7.3, 0.6);
        ShieldService.tick(p);
        h.assertTrue(serverOff.isRemoved(), "the server's myShotsPass off: stopped");
        s.testDeflect = deflect(false, false, 0, 0);
        Arrow free = arrow(h, stranger, 7.3, 0.6);
        ShieldService.tick(p);
        h.assertFalse(free.isRemoved(), "stopOutgoing off: it goes out as before");
        free.discard();
        h.succeed();
    }

    /** Distance from a room spot to the middle of {@code e}, sideways. */
    static double flatTo(GameTestHelper h, Vec3 c, Entity e) {
        Vec3 m = e.getBoundingBox().getCenter().subtract(Vec3.atLowerCornerOf(h.absolutePos(BlockPos.ZERO)));
        return Math.hypot(m.x - c.x, m.z - c.z);
    }

    /** Moves {@code e}'s feet to a room spot. */
    static void put(GameTestHelper h, Entity e, double x, double z) {
        Vec3 a = h.absoluteVec(new Vec3(x, 1, z));
        e.snapTo(a.x, a.y, a.z, 0F, 0F);
    }

    /**
     * A zombie inside a planted dome (radius 3, 40 ticks) is put back each time it reaches or passes the edge; the wearer
     * walks out and back freely. When the dome's time is up it can leave.
     */
    static void plantedTrapsMob(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        s.testDeflect = deflect(false, true, 40, 0);
        ShieldService.tick(p);
        ShieldService.onKey(p, ShieldNet.Key.PLANT);
        h.assertTrue(s.planted() != null, "planted");
        Vec3 c = mid(h, p);
        Zombie z = mob(h, EntityType.ZOMBIE, 5);
        ShieldService.tick(p);
        h.assertTrue(flatTo(h, c, z) < 1.5, "inside, left where it is");
        put(h, z, c.x + 2.9, c.z);
        ShieldService.tick(p);
        h.assertTrue(flatTo(h, c, z) <= 2.71, "at the edge: put back in, " + flatTo(h, c, z));
        put(h, z, c.x + 3.6, c.z);
        ShieldService.tick(p);
        h.assertTrue(flatTo(h, c, z) <= 2.71, "a step out: put back in, " + flatTo(h, c, z));
        h.assertTrue(s.keptIn >= 2, "kept in twice");
        put(h, p, c.x + 4, c.z);
        ShieldService.tick(p);
        h.assertTrue(Math.abs(p.getX() - h.absoluteVec(c).x - 4) < 1e-6, "the wearer walks out freely");
        put(h, p, c.x, c.z);
        h.onEachTick(() -> ShieldService.tick(p));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(s.planted() == null, "the dome's time is up"))
                .thenExecute(() -> {
                    put(h, z, c.x + 3.6, c.z);
                    ShieldService.tick(p);
                    h.assertTrue(flatTo(h, c, z) > 3.5, "the dome is gone: the zombie can leave, " + flatTo(h, c, z));
                })
                .thenSucceed();
    }

    /**
     * A planted dome of 20 ticks drops by itself after exactly that long, the dome packet counts down, and the next plant
     * waits out the 30-tick cooldown.
     */
    static void plantedDropsAfterTime(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        s.testDeflect = deflect(false, false, 20, 30);
        ShieldService.tick(p);
        long start = h.getLevel().getGameTime();
        ShieldService.onKey(p, ShieldNet.Key.PLANT);
        h.assertTrue(s.planted() != null, "planted");
        ShieldNet.Dome dome = ShieldNet.dome(p, s);
        h.assertValueEqual(dome.total(), 20, "the dome packet's time");
        h.assertValueEqual(dome.left(), 20, "all of it left");
        long[] ended = {0};
        h.onEachTick(() -> ShieldService.tick(p));
        h.startSequence()
                .thenExecuteAfter(10, () -> {
                    h.assertTrue(s.planted() != null, "still planted after 10 ticks");
                    int left = ShieldNet.dome(p, s).left();
                    h.assertTrue(left > 0 && left <= 10, "counting down: " + left);
                })
                .thenWaitUntil(() -> h.assertTrue(s.planted() == null, "dropped"))
                .thenExecute(() -> {
                    ended[0] = h.getLevel().getGameTime();
                    h.assertTrue(ended[0] - start >= 20 && ended[0] - start <= 21, "after its time: " + (ended[0] - start));
                    ShieldService.onKey(p, ShieldNet.Key.PLANT);
                    h.assertTrue(s.planted() == null, "cooldown: not planted again yet");
                })
                .thenWaitUntil(() -> {
                    ShieldService.onKey(p, ShieldNet.Key.PLANT);
                    h.assertTrue(s.planted() != null, "after the cooldown it plants");
                })
                .thenExecute(() -> h.assertTrue(h.getLevel().getGameTime() - ended[0] >= 30, "not before the cooldown"))
                .thenSucceed();
    }

    /** With no charge everything goes through: a blast hurts the pig inside, the wearer's arrow leaves, nothing is planted. */
    static void noChargeAllThrough(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.WYVERN, 0);
        FakePlayer p = wearer(h, g);
        ShieldService.State s = ShieldService.of(p);
        s.testDeflect = deflect(true, true, 40, 0);
        g.set(ShieldGauntlets.OPTIONS.get(), ShieldOptions.DEFAULT.withMyShots(false));
        Mob pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 4));
        float max = pig.getHealth();
        ShieldService.tick(p);
        h.assertValueEqual(s.mode(), ShieldMath.Mode.OFF, "no shield");
        Arrow own = arrow(h, p, 7.3, 0.6);
        ShieldService.tick(p);
        h.assertFalse(own.isRemoved(), "the wearer's arrow goes out");
        own.discard();
        ShieldService.onKey(p, ShieldNet.Key.PLANT);
        h.assertTrue(s.planted() == null, "nothing planted");
        blast(h, 1.0, 1.1, 4.5, 4F);
        h.assertValueEqual(s.blastsHeld, 0, "no blast held");
        h.assertTrue(pig.isRemoved() || pig.getHealth() < max, "the pig is hurt");
        h.succeed();
    }

    /**
     * The shield is a full sphere: planted in the air (the wearer 2.6 blocks up, no ground under the dome), it pushes a
     * zombie standing under it out sideways and stops an arrow shot straight up from below. The dome packet has no ground.
     */
    static void plantedInAirFullSphere(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = noDrain(false);
        put(h, p, 4.5, 4.5);
        Vec3 up = h.absoluteVec(new Vec3(4.5, 3.6, 4.5));
        p.snapTo(up.x, up.y, up.z, 0F, 0F);
        p.setOnGround(false);
        ShieldService.tick(p);
        ShieldService.onKey(p, ShieldNet.Key.PLANT);
        h.assertTrue(s.planted() != null, "planted in the air");
        h.assertValueEqual(ShieldNet.dome(p, s).drop(), 0F, "no ground under it: the client draws the whole sphere");
        Vec3 c = mid(h, p); // y 4.5: the sphere reaches down to 1.5
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 1, 4));
        put(h, z, c.x + 0.5, c.z);
        double zy = z.getY();
        Arrow a = h.spawn(EntityType.ARROW, new Vec3(c.x, 1.1, c.z));
        a.setNoGravity(true);
        a.setDeltaMovement(0, 0.6, 0);
        ShieldService.tick(p);
        h.assertTrue(a.isRemoved(), "the arrow from below stops at the bottom of the sphere");
        double dy = z.getBoundingBox().getCenter().y - h.absoluteVec(c).y;
        double ring = Math.sqrt(3.3 * 3.3 - dy * dy);
        h.assertTrue(flatTo(h, c, z) >= ring, "the zombie under the dome is pushed out sideways: " + flatTo(h, c, z) + " of " + ring);
        h.assertTrue(Math.abs(z.getY() - zy) < 1e-6, "at its own height");
        h.succeed();
    }

    // ------------------------------------------------------------------ #602: the Drake gauntlet

    /** The Drake numbers as shipped, on this player only (never the shared config): radius 2, 10 / 400 a tick. */
    static ShieldMath.Tuning drakeTuning() {
        return ShieldMath.Tuning.DEFAULT;
    }

    /** As {@link #noDrain}, with each tier's shipped radius (Drake 2). */
    static ShieldMath.Tuning shippedRadiusNoDrain() {
        return new ShieldMath.Tuning(ShieldMath.Tuning.DEFAULT.radius(), new long[]{FULL, FULL, FULL, FULL}, new long[]{0, 0, 0, 0},
                new long[]{0, 0, 0, 0}, 10, false);
    }

    /** A Drake dome is 2 blocks: a zombie one block away goes out to 2, not to Wyvern's 3; the dome packet says 2. */
    static void drakeDomeRadius(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.DRAKE, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = drakeTuning();
        Zombie z = mob(h, EntityType.ZOMBIE, 5);
        h.assertTrue(flat(p, z) < 2, "the zombie starts inside");
        ShieldService.tick(p);
        h.assertValueEqual(s.mode(), ShieldMath.Mode.STANDBY, "standby");
        h.assertValueEqual(s.radius(), 2F, "radius 2");
        h.assertValueEqual(ShieldNet.dome(p, s).radius(), 2F, "the dome packet's radius");
        h.assertValueEqual(ShieldNet.dome(p, s).tier(), ShieldMath.DRAKE, "the dome packet's tier");
        h.assertValueEqual(ShieldMath.look(ShieldNet.dome(p, s).tier()), 0, "drawn in DA's Drake colour");
        double d = flat(p, z);
        h.assertTrue(d >= 2 && d < 3, "pushed out to the Drake edge, not further: " + d);
        h.succeed();
    }

    /** Charge use at the shipped Drake numbers: 10 a tick on standby, 400 a tick active, written back to the stack. */
    static void drakeChargeUse(GameTestHelper h) {
        ItemStack g = gauntlet(ShieldMath.DRAKE, FULL);
        FakePlayer p = wearer(h, g);
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = drakeTuning();
        Zombie z = mob(h, EntityType.ZOMBIE, 8); // outside radius 2: never pushed
        for (int i = 0; i < 5; i++) ShieldService.tick(p);
        h.assertValueEqual(s.stored(), FULL - 50, "standby: 10 a tick");
        h.assertTrue(ShieldService.onMelee(p, p.damageSources().mobAttack(z), h.getLevel().getGameTime()), "active");
        for (int i = 0; i < 3; i++) ShieldService.tick(p);
        h.assertValueEqual(s.mode(), ShieldMath.Mode.ACTIVE, "still active");
        h.assertValueEqual(s.stored(), FULL - 50 - 1_200, "active: 400 a tick");
        ShieldService.commit(s);
        h.assertValueEqual(ShieldEnergy.stored(g), FULL - 1_250, "written to the stack");
        h.assertValueEqual(ShieldEnergy.capacity(g) > 0, true, "an energy item");
        h.assertValueEqual(ShieldMath.capacity(drakeTuning(), ShieldMath.DRAKE), 500_000L, "it holds 500k");
        h.succeed();
    }

    /**
     * A creeper-sized blast (power 3) just outside a Drake dome is held at the shipped Drake price: nothing inside breaks or
     * is hurt, and it pays 3 x 12,500.
     */
    static void drakeHoldsCreeper(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.DRAKE, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = shippedRadiusNoDrain();
        s.testDeflect = ShieldMath.Deflect.DEFAULT;
        Mob pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 4));
        float max = pig.getHealth();
        ShieldService.tick(p);
        h.assertValueEqual(s.radius(), 2F, "radius 2");
        Vec3 c = mid(h, p);
        blast(h, 1.5, 1.1, 4.5, 3F);
        for (BlockPos f : floor(c, 2, true)) h.assertTrue(h.getBlockState(f).is(Blocks.STONE), "inside the shield: " + f + " is still stone");
        h.assertValueEqual(pig.getHealth(), max, "the pig inside is not hurt");
        h.assertFalse(s.broken(), "not broken");
        h.assertValueEqual(s.blastsHeld, 1, "held");
        h.assertValueEqual(s.stored(), FULL - 37_500, "3 power x 12,500");
        h.succeed();
    }

    /** TNT (power 4) breaks a Drake dome and goes through: the pig inside is hurt, nothing is paid. */
    static void drakeBreaksOnTnt(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.DRAKE, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = shippedRadiusNoDrain();
        s.testDeflect = ShieldMath.Deflect.DEFAULT;
        Mob pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 4));
        float max = pig.getHealth();
        ShieldService.tick(p);
        blast(h, 1.5, 1.1, 4.5, 4F);
        h.assertTrue(s.broken(), "broken");
        h.assertValueEqual(s.blastsThrough, 1, "went through");
        h.assertValueEqual(s.blastsHeld, 0, "not held");
        h.assertTrue(pig.isRemoved() || pig.getHealth() < max, "the pig inside is hurt");
        h.assertValueEqual(s.stored(), FULL, "nothing paid");
        h.succeed();
    }

    /** A planted Drake dome lasts the shipped 15 s (300 ticks), not "until picked up", then comes back by itself. */
    static void drakePlant15s(GameTestHelper h) {
        FakePlayer p = wearer(h, gauntlet(ShieldMath.DRAKE, FULL));
        ShieldService.State s = ShieldService.of(p);
        s.testTuning = shippedRadiusNoDrain();
        s.testDeflect = ShieldMath.Deflect.DEFAULT;
        ShieldService.tick(p);
        long start = h.getLevel().getGameTime();
        ShieldService.onKey(p, ShieldNet.Key.PLANT);
        h.assertTrue(s.planted() != null, "planted");
        h.assertValueEqual(ShieldNet.dome(p, s).total(), 300, "15 s in the dome packet");
        h.onEachTick(() -> ShieldService.tick(p));
        h.startSequence()
                .thenExecuteAfter(200, () -> h.assertTrue(s.planted() != null, "still planted after 10 s"))
                .thenWaitUntil(() -> h.assertTrue(s.planted() == null, "dropped"))
                .thenExecute(() -> {
                    long took = h.getLevel().getGameTime() - start;
                    h.assertTrue(took >= 300 && took <= 301, "after 15 s: " + took);
                })
                .thenSucceed();
    }

    /** The old ids keep their tier after the Drake one came in below them, as items with saved charge and settings too. */
    static void oldIdsKeepTier(GameTestHelper h) {
        String[] ids = {"drake_shield_gauntlet", "wyvern_shield_gauntlet", "draconic_shield_gauntlet", "chaotic_shield_gauntlet"};
        int[] tiers = {ShieldMath.DRAKE, ShieldMath.WYVERN, ShieldMath.DRACONIC, ShieldMath.CHAOTIC};
        int[] radius = {2, 3, 5, 8};
        var ops = h.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        for (int i = 0; i < ids.length; i++) {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(dev.restjack.draconicascension.DraconicAscension.MODID, ids[i]));
            h.assertTrue(item instanceof ShieldGauntletItem g && g.tier == tiers[i], ids[i] + " keeps its tier");
            h.assertTrue(item == ShieldGauntlets.ITEM_LIST.get(tiers[i]).get(), ids[i] + " is ITEM_LIST " + tiers[i]);
            ItemStack old = new ItemStack(item);
            old.set(ShieldGauntlets.OP.get(), 12_345L);
            old.set(ShieldGauntlets.OPTIONS.get(), ShieldOptions.DEFAULT.withMyShots(false));
            var saved = ItemStack.CODEC.encodeStart(ops, old).getOrThrow();
            ItemStack back = ItemStack.CODEC.parse(ops, saved).getOrThrow();
            h.assertTrue(back.is(item), ids[i] + " loads as itself");
            h.assertValueEqual(ShieldEnergy.stored(back), 12_345L, ids[i] + " keeps its charge");
            h.assertValueEqual(ShieldOptions.of(back).myShots(), false, ids[i] + " keeps its settings");
            h.assertValueEqual(ShieldMath.radius(ShieldMath.Tuning.DEFAULT, ((ShieldGauntletItem) back.getItem()).tier), radius[i], ids[i] + " radius");
            h.assertValueEqual(ShieldMath.look(tiers[i]), i, ids[i] + " colour");
        }
        // a worn old Wyvern gauntlet works as Wyvern: radius 3
        FakePlayer p = wearer(h, gauntlet(ShieldMath.WYVERN, FULL));
        ShieldService.of(p).testTuning = ShieldMath.Tuning.DEFAULT;
        ShieldService.tick(p);
        h.assertValueEqual(ShieldService.of(p).radius(), 3F, "a worn Wyvern gauntlet is still radius 3");
        h.succeed();
    }
}

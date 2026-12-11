package dev.restjack.draconicascension.lance;

import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * #374: the Chaos Lance's shot ({@link ChaosLanceItem#fire}, what a right-click runs on the server) with a fake player
 * looking along a 20-block room at pigs standing on stone posts at its eye height: a hit in range takes
 * the tier's damage and the shot's energy, a pig out of range is not hit (the miss still costs), the cooldown refuses a
 * second shot until it is over, a lance short of one shot's charge does nothing, chargers fill it (and can't drain it),
 * and a Wyvern lance pierces two pigs in a line but not the third.
 */
public final class LanceGameTests {
    private LanceGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("lance_hits_in_range", DAGameTests.AIR_20x4x5, 40, LanceGameTests::hitsInRange),
                new DAGameTests.Test("lance_misses_out_of_range", DAGameTests.AIR_20x4x5, 40, LanceGameTests::missesOutOfRange),
                new DAGameTests.Test("lance_cooldown", DAGameTests.AIR_20x4x5, 80, LanceGameTests::cooldown),
                new DAGameTests.Test("lance_no_charge_then_charged", DAGameTests.AIR_20x4x5, 40, LanceGameTests::noChargeThenCharged),
                new DAGameTests.Test("lance_pierce", DAGameTests.AIR_20x4x5, 40, LanceGameTests::pierce));
    }

    static final int Z = 2;

    static LanceMath.Tuning u() {
        return LanceConfig.tuning();
    }

    /** A lance of {@code tier} holding {@code energy}. */
    static ItemStack lance(int tier, long energy) {
        ItemStack s = new ItemStack(ChaosLances.ITEM_LIST.get(tier).get());
        s.set(ChaosLances.OP.get(), energy);
        return s;
    }

    /** A fake player at one end, feet on the floor, holding {@code stack}; {@link #aim} turns it to a pig. */
    static FakePlayer shooter(GameTestHelper h, ItemStack stack) {
        for (int x = 0; x < 20; x++) h.setBlock(new BlockPos(x, 0, Z), Blocks.STONE);
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-lance-" + id.toString().substring(0, 6)));
        BlockPos abs = h.absolutePos(new BlockPos(0, 1, Z));
        p.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, -90F, 0F);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return p;
    }

    /** A pig on a stone post at {@code x}, so its body is at the player's eye height. */
    static Pig pig(GameTestHelper h, int x) {
        h.setBlock(new BlockPos(x, 1, Z), Blocks.STONE);
        return h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(x, 2, Z));
    }

    /** Turns the player to look at the middle of {@code target} (so the test does not depend on the structure's rotation). */
    static void aim(FakePlayer p, net.minecraft.world.entity.Entity target) {
        net.minecraft.world.phys.Vec3 d = target.getBoundingBox().getCenter().subtract(p.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        p.snapTo(p.getX(), p.getY(), p.getZ(), yaw, pitch);
    }

    static void near(GameTestHelper h, double value, double expected, String what) {
        h.assertTrue(Math.abs(value - expected) < 1e-3, what + ": expected " + expected + ", got " + value);
    }

    /** A Drake shot at a pig 8 blocks away: hit once for the Drake damage, one shot's energy gone. */
    static void hitsInRange(GameTestHelper h) {
        long full = LanceMath.capacity(u(), 0), cost = LanceMath.cost(u(), 0, false);
        ItemStack stack = lance(0, full);
        FakePlayer p = shooter(h, stack);
        Pig pig = pig(h, 8);
        aim(p, pig);
        float before = pig.getHealth();
        ChaosLanceItem.Shot shot = ChaosLanceItem.fire(p, stack);
        h.assertValueEqual(shot.result(), ChaosLanceItem.Result.FIRED, "fired");
        h.assertValueEqual(shot.hits(), 1, "one hit");
        near(h, pig.getHealth(), before - LanceMath.damage(u(), 0), "the pig took the Drake damage");
        h.assertValueEqual(LanceEnergy.stored(stack), full - cost, "one shot's energy");
        h.succeed();
    }

    /** A pig 19 blocks away is past the Drake lance's 16: not hit, and the miss still costs. */
    static void missesOutOfRange(GameTestHelper h) {
        h.assertTrue(LanceMath.range(u(), 0) < 18, "the test needs the default Drake range");
        long full = LanceMath.capacity(u(), 0), cost = LanceMath.cost(u(), 0, false);
        ItemStack stack = lance(0, full);
        FakePlayer p = shooter(h, stack);
        Pig pig = pig(h, 19);
        aim(p, pig);
        float before = pig.getHealth();
        ChaosLanceItem.Shot shot = ChaosLanceItem.fire(p, stack);
        h.assertValueEqual(shot.result(), ChaosLanceItem.Result.FIRED, "fired");
        h.assertValueEqual(shot.hits(), 0, "no hit");
        near(h, pig.getHealth(), before, "the far pig is untouched");
        h.assertValueEqual(LanceEnergy.stored(stack), full - cost, "a miss costs a shot too");
        h.succeed();
    }

    /** A second pull in the same tick is refused and costs nothing; after the cooldown it fires again. */
    static void cooldown(GameTestHelper h) {
        long full = LanceMath.capacity(u(), 0), cost = LanceMath.cost(u(), 0, false);
        ItemStack stack = lance(0, full);
        FakePlayer p = shooter(h, stack);
        Pig pig = pig(h, 8);
        aim(p, pig);
        h.assertValueEqual(ChaosLanceItem.fire(p, stack).result(), ChaosLanceItem.Result.FIRED, "first shot");
        float afterFirst = pig.getHealth();
        h.assertValueEqual(ChaosLanceItem.fire(p, stack).result(), ChaosLanceItem.Result.COOLDOWN, "second pull at once");
        h.assertValueEqual(LanceEnergy.stored(stack), full - cost, "the refused pull cost nothing");
        near(h, pig.getHealth(), afterFirst, "and did no damage");
        h.runAfterDelay(u().cooldown() - 1, () -> {
            h.assertValueEqual(ChaosLanceItem.fire(p, stack).result(), ChaosLanceItem.Result.COOLDOWN, "one tick before the end");
        });
        h.runAfterDelay(u().cooldown() + 1, () -> {
            // the first hit knocked it off its post: put it back
            net.minecraft.world.phys.Vec3 post = net.minecraft.world.phys.Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(8, 2, Z)));
            pig.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            pig.teleportTo(post.x, post.y, post.z);
            aim(p, pig);
            ChaosLanceItem.Shot shot = ChaosLanceItem.fire(p, stack);
            h.assertValueEqual(shot.result(), ChaosLanceItem.Result.FIRED, "after the cooldown");
            h.assertValueEqual(shot.hits(), 1, "hit again");
            h.assertValueEqual(LanceEnergy.stored(stack), full - 2 * cost, "two shots' energy");
            h.succeed();
        });
    }

    /**
     * One short of a shot: refused, nothing taken, no damage. Then a charger's insert (Brandon's Core's item energy, the
     * way Rift Chargers fill items) tops it up, nothing can be pulled out of it, and the shot goes.
     */
    static void noChargeThenCharged(GameTestHelper h) {
        long cost = LanceMath.cost(u(), 0, false);
        ItemStack stack = lance(0, cost - 1);
        FakePlayer p = shooter(h, stack);
        Pig pig = pig(h, 8);
        aim(p, pig);
        float before = pig.getHealth();
        h.assertValueEqual(ChaosLanceItem.fire(p, stack).result(), ChaosLanceItem.Result.NO_POWER, "one short");
        h.assertValueEqual(LanceEnergy.stored(stack), cost - 1, "nothing taken");
        near(h, pig.getHealth(), before, "no damage");
        h.assertTrue(EnergyUtils.isEnergyItem(stack), "an energy item for chargers");
        h.assertValueEqual(EnergyUtils.insertEnergy(stack, 10, false), 10L, "a charger fills it");
        h.assertValueEqual(EnergyUtils.extractEnergy(stack, 1_000, false), 0L, "nothing can drain it");
        h.assertValueEqual(EnergyUtils.getMaxEnergyStored(stack), LanceMath.capacity(u(), 0), "its capacity");
        ChaosLanceItem.Shot shot = ChaosLanceItem.fire(p, stack);
        h.assertValueEqual(shot.result(), ChaosLanceItem.Result.FIRED, "charged: fires");
        h.assertValueEqual(LanceEnergy.stored(stack), 9L, "what was left over");
        h.succeed();
    }

    /** A Wyvern lance pierces two pigs in a line (its default), nearest first; the third is untouched. */
    static void pierce(GameTestHelper h) {
        h.assertValueEqual(LanceMath.pierce(u(), 1), 2, "the test needs the default Wyvern pierce");
        ItemStack stack = lance(1, LanceMath.capacity(u(), 1));
        FakePlayer p = shooter(h, stack);
        Pig a = pig(h, 4), b = pig(h, 7), c = pig(h, 10);
        aim(p, c);
        float full = c.getHealth();
        ChaosLanceItem.Shot shot = ChaosLanceItem.fire(p, stack);
        h.assertValueEqual(shot.hits(), 2, "two hits");
        h.assertTrue(a.getHealth() < full || !a.isAlive(), "the nearest pig was hit");
        h.assertTrue(b.getHealth() < full || !b.isAlive(), "the second pig was hit");
        near(h, c.getHealth(), full, "the third pig is untouched");
        h.succeed();
    }
}

package dev.restjack.draconicascension.launchpad;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * #357: the Launch Pad. A pig really steps on a pad (stepOn): launched with the mobs-and-items switch on, left alone with
 * it off; energy taken once per launch and no launch without it (Creative needs none); the redstone strength mapping;
 * the per-entity cooldown; the fall guard set on a player's launch and cleared by a landing, other damage or its
 * timeout; the click settings. The switch is set per pad ({@link LaunchPadTile#flingAllForTest}), so tests running side
 * by side never see each other's setting.
 */
public final class LaunchPadGameTests {
    private LaunchPadGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("launch_pad_launches_mob_with_switch_on", DAGameTests.AIR_5x4x5, 100, LaunchPadGameTests::mobWithSwitchOn),
                new DAGameTests.Test("launch_pad_leaves_mob_with_switch_off", DAGameTests.AIR_5x4x5, 100, LaunchPadGameTests::mobWithSwitchOff),
                new DAGameTests.Test("launch_pad_energy_per_launch", DAGameTests.AIR_5x4x5, 100, LaunchPadGameTests::energyPerLaunch),
                new DAGameTests.Test("launch_pad_redstone_strength", DAGameTests.AIR_20x4x5, 60, LaunchPadGameTests::redstoneStrength),
                new DAGameTests.Test("launch_pad_cooldown", DAGameTests.AIR_5x4x5, 60, LaunchPadGameTests::cooldown),
                new DAGameTests.Test("launch_pad_fall_guard", DAGameTests.AIR_5x4x5, 60, LaunchPadGameTests::fallGuard),
                new DAGameTests.Test("launch_pad_click_settings", DAGameTests.AIR_5x4x5, 40, LaunchPadGameTests::clickSettings));
    }

    private static final BlockPos PAD = new BlockPos(2, 1, 2);

    static LaunchMath.Tuning u() {
        return LaunchConfig.tuning();
    }

    /** A pad of {@code tier} (4 = Creative) on a stone floor, aimed north at {@code angle}, holding {@code energy}. */
    static LaunchPadTile pad(GameTestHelper h, BlockPos at, int tier, int angle, int step, long energy, Boolean flingAll) {
        for (int x = 0; x < 5; x++)
            for (int z = 0; z < 5; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        LaunchPadBlock b = tier >= LaunchMath.TIERS ? LaunchPads.CREATIVE.get() : LaunchPads.BLOCK_LIST.get(tier).get();
        h.setBlock(at, b.defaultBlockState().setValue(LaunchPadBlock.FACING, Direction.NORTH)
                .setValue(LaunchPadBlock.ANGLE, angle).setValue(LaunchPadBlock.STRENGTH, step));
        LaunchPadTile t = h.getBlockEntity(at, LaunchPadTile.class);
        t.flingAllForTest = flingAll;
        t.energy.modifyEnergyStored(energy - t.energy.getOPStored());
        return t;
    }

    static FakePlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-pad-" + id.toString().substring(0, 6)));
    }

    static LaunchPadBlock.Result launch(GameTestHelper h, BlockPos at, net.minecraft.world.entity.Entity e) {
        BlockPos abs = h.absolutePos(at);
        return LaunchPadBlock.launch(h.getLevel(), abs, h.getLevel().getBlockState(abs), e);
    }

    /** Switch on: a pig standing on a Drake pad (straight up, step 1) flies, and the pad pays exactly one launch. */
    static void mobWithSwitchOn(GameTestHelper h) {
        long cost = LaunchMath.cost(u(), 0, false), full = cost * 5;
        LaunchPadTile t = pad(h, PAD, 0, 0, 1, full, true);
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, PAD.above());
        double top = h.absolutePos(PAD).getY() + 0.25;
        h.succeedWhen(() -> {
            h.assertTrue(pig.getY() > top + 0.6 && pig.getDeltaMovement().y > 0, "the pig flies up off the pad (y " + pig.getY() + ")");
            h.assertValueEqual(t.energy.getOPStored(), full - cost, "energy after one launch");
            pig.discard();
        });
    }

    /** Switch off (the default): a pig on a powered pad never leaves it and nothing is paid. */
    static void mobWithSwitchOff(GameTestHelper h) {
        long full = LaunchMath.cost(u(), 1, false) * 3;
        LaunchPadTile t = pad(h, PAD, 1, 0, 4, full, false);
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, PAD.above());
        double top = h.absolutePos(PAD).getY() + 0.25;
        double[] maxY = {Double.NEGATIVE_INFINITY};
        for (int d = 11; d < 60; d++) // after it has dropped onto the pad
            h.runAfterDelay(d, () -> maxY[0] = Math.max(maxY[0], pig.getY()));
        h.runAfterDelay(60, () -> {
            h.assertTrue(pig.onGround(), "the pig stands on the pad");
            h.assertTrue(maxY[0] < top + 0.1, "the pig never rose (max y " + maxY[0] + ", top " + top + ")");
            h.assertValueEqual(t.energy.getOPStored(), full, "no energy taken");
            h.assertValueEqual(launch(h, PAD, pig), LaunchPadBlock.Result.SKIPPED, "a direct launch with the switch off");
            h.succeed();
        });
    }

    /**
     * No energy: a pig on the pad stays (no launch, the result says no power); then exactly one launch's energy: it flies
     * once and the pad is empty. A Creative pad with no energy launches all the same.
     */
    static void energyPerLaunch(GameTestHelper h) {
        long cost = LaunchMath.cost(u(), 2, false);
        LaunchPadTile t = pad(h, PAD, 2, 0, 1, 0, true);
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, PAD.above());
        h.runAfterDelay(30, () -> {
            h.assertTrue(pig.getDeltaMovement().y <= 0.01, "no launch without energy");
            h.assertValueEqual(launch(h, PAD, pig), LaunchPadBlock.Result.NO_POWER, "the result with no energy");
            t.energy.modifyEnergyStored(cost); // and launch at once, before the pig's next step on the pad does
            h.assertValueEqual(launch(h, PAD, pig), LaunchPadBlock.Result.LAUNCHED, "one launch's energy launches");
        });
        h.runAfterDelay(31, () -> {
            h.assertValueEqual(t.energy.getOPStored(), 0L, "the launch took exactly its cost");
            h.assertTrue(pig.getDeltaMovement().y > 0.5, "the pig got its speed");
            pig.discard();
            BlockPos creative = new BlockPos(0, 1, 0);
            LaunchPadTile c = pad(h, creative, LaunchMath.TIERS, 0, 1, 0, true);
            Pig other = h.spawnWithNoFreeWill(EntityType.PIG, creative.above());
            h.assertValueEqual(launch(h, creative, other), LaunchPadBlock.Result.LAUNCHED, "Creative launches with no energy");
            h.assertValueEqual(c.energy.getOPStored(), 0L, "Creative took nothing");
            other.discard();
            h.succeed();
        });
    }

    /**
     * Redstone sets the strength: a Draconic pad (8 steps) clicked to step 2 launches at the top step with a redstone
     * block beside it, at step 5 with signal 8 from a dust line (8 x 8 / 15 rounded up), and at its own step 2 with none.
     */
    static void redstoneStrength(GameTestHelper h) {
        for (int x = 0; x < 20; x++)
            for (int z = 0; z < 5; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        int steps = LaunchMath.steps(u(), 2);
        BlockPos full = new BlockPos(1, 1, 0), dusty = new BlockPos(9, 1, 2), none = new BlockPos(1, 1, 4);
        pad(h, full, 2, 0, 2, 1_000_000, true);
        h.setBlock(full.west(), Blocks.REDSTONE_BLOCK);
        pad(h, dusty, 2, 0, 2, 1_000_000, true);
        h.setBlock(new BlockPos(0, 1, 2), Blocks.REDSTONE_BLOCK);
        for (int x = 1; x <= 8; x++) h.setBlock(new BlockPos(x, 1, 2), Blocks.REDSTONE_WIRE); // 8 dust: signal 8 into the pad
        pad(h, none, 2, 0, 2, 1_000_000, true);
        h.runAfterDelay(5, () -> {
            h.assertValueEqual(h.getLevel().getBestNeighborSignal(h.absolutePos(dusty)), 8, "signal into the dust pad");
            int[][] cases = {{0, steps}, {1, LaunchMath.redstoneStep(8, steps)}, {2, 2}};
            BlockPos[] pads = {full, dusty, none};
            h.assertValueEqual(LaunchMath.redstoneStep(8, steps), 5, "signal 8 of 8 steps");
            for (int[] c : cases) {
                Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, pads[c[0]].above(2));
                h.assertValueEqual(launch(h, pads[c[0]], pig), LaunchPadBlock.Result.LAUNCHED, "launch " + c[0]);
                double vy = pig.getDeltaMovement().y;
                h.assertTrue(Math.abs(vy - LaunchMath.speed(c[1])) < 1e-6, "pad " + c[0] + ": speed of step " + c[1] + ", got " + vy);
                pig.discard();
            }
            h.succeed();
        });
    }

    /** One entity: launched, then refused until the cooldown is over, paying once; another entity is not held back. */
    static void cooldown(GameTestHelper h) {
        long cost = LaunchMath.cost(u(), 3, false), full = cost * 10;
        LaunchPadTile t = pad(h, PAD, 3, 2, 3, full, true);
        Pig pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(0, 2, 0));
        Pig other = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 2, 4));
        h.assertValueEqual(launch(h, PAD, pig), LaunchPadBlock.Result.LAUNCHED, "first step");
        h.assertValueEqual(launch(h, PAD, pig), LaunchPadBlock.Result.COOLDOWN, "the same tick");
        h.assertValueEqual(launch(h, PAD, other), LaunchPadBlock.Result.LAUNCHED, "another pig is not held back");
        h.assertValueEqual(t.energy.getOPStored(), full - 2 * cost, "paid once per launch");
        int cd = u().cooldown();
        h.runAfterDelay(cd - 3, () -> h.assertValueEqual(launch(h, PAD, pig), LaunchPadBlock.Result.COOLDOWN, "just before the end"));
        h.runAfterDelay(cd + 3, () -> {
            h.assertValueEqual(launch(h, PAD, pig), LaunchPadBlock.Result.LAUNCHED, "after the cooldown");
            h.assertValueEqual(t.energy.getOPStored(), full - 3 * cost, "three launches paid");
            pig.discard();
            other.discard();
            h.succeed();
        });
    }

    /**
     * The fall guard: a player's launch sets it (a pig's does not); a landing (Minecraft's fall) clears it and does no
     * damage; any other damage clears it; it runs out at its timeout. Damage is checked on a pig (a fake player cannot
     * be hurt).
     */
    static void fallGuard(GameTestHelper h) {
        pad(h, PAD, 0, 0, 1, 50_000, true);
        FakePlayer p = player(h);
        h.assertValueEqual(launch(h, PAD, p), LaunchPadBlock.Result.LAUNCHED, "the player is launched");
        h.assertTrue(LaunchGuard.guarded(p), "the launch set the player's guard");
        p.causeFallDamage(30, 1, p.damageSources().fall());
        h.assertFalse(LaunchGuard.guarded(p), "landing cleared the player's guard");

        Pig mob = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(0, 2, 0));
        h.assertValueEqual(launch(h, PAD, mob), LaunchPadBlock.Result.LAUNCHED, "the pig is launched");
        h.assertFalse(LaunchGuard.guarded(mob), "mobs get no guard");

        LaunchGuard.guard(mob, 200);
        float hp = mob.getHealth();
        mob.causeFallDamage(30, 1, mob.damageSources().fall());
        h.assertValueEqual(mob.getHealth(), hp, "a guarded landing does no damage");
        h.assertFalse(LaunchGuard.guarded(mob), "the landing ended the guard");
        mob.causeFallDamage(8, 1, mob.damageSources().fall());
        h.assertTrue(mob.getHealth() < hp, "the next fall hurts");

        Pig hit = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 2, 4));
        LaunchGuard.guard(hit, 200);
        hit.hurtServer(h.getLevel(), hit.damageSources().generic(), 1);
        h.assertFalse(LaunchGuard.guarded(hit), "other damage ends the guard");

        Pig timed = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 2, 0));
        LaunchGuard.guard(timed, 2);
        h.assertTrue(LaunchGuard.guarded(timed), "guarded at first");
        h.runAfterDelay(4, () -> {
            h.assertFalse(LaunchGuard.guarded(timed), "the guard ran out");
            mob.discard();
            hit.discard();
            timed.discard();
            h.succeed();
        });
    }

    /** Right-click: the next strength step, wrapping; sneak + right-click: the next angle, wrapping; holding an item: nothing. */
    static void clickSettings(GameTestHelper h) {
        pad(h, PAD, 0, 0, 1, 0, null);
        FakePlayer p = player(h);
        int steps = LaunchMath.steps(u(), 0);
        for (int i = 2; i <= steps; i++) {
            click(h, p, false);
            h.assertValueEqual(state(h).getValue(LaunchPadBlock.STRENGTH), i, "strength after a click");
        }
        click(h, p, false);
        h.assertValueEqual(state(h).getValue(LaunchPadBlock.STRENGTH), 1, "strength wraps");
        for (int i = 1; i < LaunchMath.ANGLES.length; i++) {
            click(h, p, true);
            h.assertValueEqual(state(h).getValue(LaunchPadBlock.ANGLE), i, "angle after a sneak click");
        }
        click(h, p, true);
        h.assertValueEqual(state(h).getValue(LaunchPadBlock.ANGLE), 0, "angle wraps");
        p.setItemInHand(InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE));
        click(h, p, false);
        h.assertValueEqual(state(h).getValue(LaunchPadBlock.STRENGTH), 1, "holding a block: no change");
        h.succeed();
    }

    static BlockState state(GameTestHelper h) {
        return h.getBlockState(PAD);
    }

    static void click(GameTestHelper h, FakePlayer p, boolean sneak) {
        BlockPos abs = h.absolutePos(PAD);
        p.setShiftKeyDown(sneak);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        BlockState s = h.getLevel().getBlockState(abs);
        var held = p.getMainHandItem();
        boolean suppressed = sneak && !held.isEmpty(); // vanilla: sneaking with an item uses the item, not the block
        if (!suppressed && !s.useItemOn(held, h.getLevel(), p, InteractionHand.MAIN_HAND, hit).consumesAction())
            s.useWithoutItem(h.getLevel(), p, hit);
        p.setShiftKeyDown(false);
    }
}

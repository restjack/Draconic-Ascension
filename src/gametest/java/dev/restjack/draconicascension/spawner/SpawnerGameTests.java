package dev.restjack.draconicascension.spawner;

import com.brandon3055.brandonscore.lib.IRSSwitchable;
import com.brandon3055.draconicevolution.blocks.tileentity.TileStabilizedSpawner;
import com.brandon3055.draconicevolution.init.DEContent;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Soul Spawner tiers (#16): reading Draconic Evolution's spawner without changing it; the kits (swap in place, soul
 * kept, DE's core back, wrong steps refused, settings carried up); spawning with and without power; the local cap;
 * redstone; a refused PositionCheck (what Ward Crystals and claim mods do); the item keeping the soul; the despawn keep.
 * Part 2: the nearby cap, the per-dimension tick budget, the Creative Soul Spawner, the fusion upgrade's data carry.
 * <p>
 * Kits are used through {@code onItemUseFirst} with a {@link UseOnContext}, as the game calls it. Spawns are made with
 * {@link SoulSpawnerTile#trySpawn} so a test does not wait for the random delay.
 */
public final class SpawnerGameTests {
    private SpawnerGameTests() {}

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> list = new ArrayList<>();
        list.add(new DAGameTests.Test("soul_spawner_reads_de_spawner", DAGameTests.AIR_5x4x5, 40, SpawnerGameTests::readsDeSpawner));
        list.add(new DAGameTests.Test("soul_spawner_kit_swaps_de_spawner", DAGameTests.AIR_5x4x5, 40, SpawnerGameTests::kitSwapsDe));
        list.add(new DAGameTests.Test("soul_spawner_kit_refuses_wrong_step", DAGameTests.AIR_5x4x5, 40, SpawnerGameTests::kitRefuses));
        list.add(new DAGameTests.Test("soul_spawner_kit_steps_up_keeping_settings", DAGameTests.AIR_5x4x5, 40, SpawnerGameTests::kitStepsUp));
        list.add(new DAGameTests.Test("soul_spawner_spawns_with_power", DAGameTests.AIR_9x5x9, 40, SpawnerGameTests::spawnsWithPower));
        list.add(new DAGameTests.Test("soul_spawner_none_without_power", DAGameTests.AIR_9x5x9, 40, SpawnerGameTests::noPower));
        list.add(new DAGameTests.Test("soul_spawner_local_cap", DAGameTests.AIR_9x5x9, 40, SpawnerGameTests::localCap));
        list.add(new DAGameTests.Test("soul_spawner_redstone_modes", DAGameTests.AIR_5x4x5, 60, SpawnerGameTests::redstone));
        list.add(new DAGameTests.Test("soul_spawner_position_check_refuses", DAGameTests.AIR_9x5x9, 40, SpawnerGameTests::positionCheckRefuses));
        list.add(new DAGameTests.Test("soul_spawner_item_keeps_soul", DAGameTests.AIR_5x4x5, 40, SpawnerGameTests::itemKeepsSoul));
        list.add(new DAGameTests.Test("soul_spawner_soul_in_and_out", DAGameTests.AIR_5x4x5, 40, SpawnerGameTests::soulInAndOut));
        list.add(new DAGameTests.Test("soul_spawner_keeps_mobs_from_despawning", DAGameTests.AIR_5x4x5, 40, SpawnerGameTests::despawnKeep));
        // part 2
        list.add(new DAGameTests.Test("soul_spawner_nearby_cap", DAGameTests.AIR_9x5x9, 40, SpawnerGameTests::nearbyCap));
        list.add(new DAGameTests.Test("soul_spawner_tick_budget", DAGameTests.AIR_9x5x9, 40, SpawnerGameTests::tickBudget));
        list.add(new DAGameTests.Test("soul_spawner_creative_needs_no_power", DAGameTests.AIR_9x5x9, 40, SpawnerGameTests::creative));
        list.add(new DAGameTests.Test("soul_spawner_fusion_upgrade_keeps_data", DAGameTests.AIR_5x4x5, 40, SpawnerGameTests::fusionCarries));
        list.addAll(SpawnerScreenGameTests.tests()); // #227
        list.addAll(SpawnerCapGameTests.tests()); // #314
        list.addAll(SpawnerUpgradeGameTests.tests()); // #313
        return list;
    }

    // ------------------------------------------------------------------ helpers

    static ServerPlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-test-" + id.toString().substring(0, 8)));
    }

    static ItemStack kit(int tier, int count) {
        return new ItemStack(SoulSpawners.KITS.get(tier).get(), count);
    }

    static Block block(int tier) {
        return SoulSpawners.BLOCK_LIST.get(tier).get();
    }

    /** Uses the item on the block at {@code pos} (relative) as the game does: onItemUseFirst first. */
    static InteractionResult use(GameTestHelper h, ServerPlayer p, BlockPos pos, ItemStack stack) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos abs = h.absolutePos(pos);
        UseOnContext ctx = new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
        return stack.getItem().onItemUseFirst(stack, ctx);
    }

    static SoulSpawnerTile tile(GameTestHelper h, BlockPos pos) {
        return h.getBlockEntity(pos, SoulSpawnerTile.class);
    }

    /** A Soul Spawner of this tier with a soul and OP, on a stone floor (relative y 0) so mobs have ground. */
    static SoulSpawnerTile spawner(GameTestHelper h, BlockPos pos, int tier, EntityType<?> mob, long op) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        h.setBlock(pos, block(tier));
        SoulSpawnerTile t = tile(h, pos);
        t.setSoul(soul(mob));
        t.opStorage.modifyEnergyStored(op);
        return t;
    }

    /** A local or nearby cap no test reaches (#353): a test that counts sets it, so mobs next door can't cut a batch. */
    static final int OUT_OF_REACH = 1000;

    /**
     * A glowstone floor (relative y 0, 9 x 9; the spawner at 4, 1, 4), then {@code then} once the light engine has lit
     * the spawn area (#353). The engine works after the tick and lags when many tests run at once, so on the tick the
     * glowstone goes in, the spots still read dark and a zombie spawns "in the light". Waiting for the light keeps a test
     * from reading another test's load. {@code then} ends the test.
     */
    static void onLitGlowstone(GameTestHelper h, Runnable then) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.GLOWSTONE);
        h.startSequence().thenWaitUntil(() -> {
            for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) for (int y = 0; y <= 2; y++) {
                if (x == 4 && z == 4) continue; // the spawner's column (no spawn spot)
                BlockPos p = new BlockPos(x, y, z);
                int light = h.getLevel().getBrightness(LightLayer.BLOCK, h.absolutePos(p));
                h.assertTrue(light >= 13, "the glowstone's light not there yet at " + p + ": " + light);
            }
        }).thenExecute(then);
    }

    /**
     * Removes this test's mobs of a class at once (#353). {@code killAllEntitiesOfClass} leaves the dead mobs in place for
     * their 20-tick death, and a dead mob still blocks a spawn spot, so a test that spawns again in the same tick gets
     * fewer free spots each time.
     */
    static void removeAll(GameTestHelper h, Class<? extends Entity> type) {
        h.getLevel().getEntitiesOfClass(type, h.getBounds().inflate(1), e -> !(e instanceof Player)).forEach(Entity::discard);
    }

    static boolean is(GameTestHelper h, BlockPos pos, Block b) {
        return h.getBlockState(pos).getBlock() == b;
    }

    /** A Mob Soul of this mob type (DE's own item). */
    static ItemStack soul(EntityType<?> type) {
        ItemStack soul = new ItemStack(DEContent.MOB_SOUL.get());
        DEContent.MOB_SOUL.get().setEntity(BuiltInRegistries.ENTITY_TYPE.getKey(type), soul);
        return soul;
    }

    /** Places DE's spawner with a core tier (ordinal) and a soul. */
    static TileStabilizedSpawner deSpawner(GameTestHelper h, BlockPos pos, int tier, ItemStack soul) {
        h.setBlock(pos, DEContent.STABILIZED_SPAWNER.get());
        TileStabilizedSpawner t = h.getBlockEntity(pos, TileStabilizedSpawner.class);
        t.spawnerTier.set(TileStabilizedSpawner.SpawnerTier.values()[tier]);
        t.mobSoul.set(soul.copy());
        return t;
    }

    /** DeSpawnerRead gives the tier, a copy of the soul, the redstone flag and the delay; DE's tile is unchanged. */
    static void readsDeSpawner(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        TileStabilizedSpawner t = deSpawner(h, pos, 2, soul(EntityType.ZOMBIE));
        t.isPowered.set(true);
        t.spawnDelay.set((short) 123);
        h.assertTrue(DeSpawnerRead.isDeSpawner(h.getBlockState(pos).getBlock()), "DE's spawner not recognised");
        DeSpawnerRead r = DeSpawnerRead.of(t);
        h.assertTrue(r != null, "no read");
        h.assertValueEqual(r.tier(), 2, "tier");
        h.assertTrue(r.hasSoul() && r.soul().is(DEContent.MOB_SOUL.get()), "soul");
        h.assertValueEqual(DEContent.MOB_SOUL.get().getEntity(r.soul()), BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.ZOMBIE), "soul mob");
        h.assertTrue(r.powered(), "redstone flag");
        h.assertValueEqual(r.delay(), 123, "delay");
        // the read is a copy: changing it leaves DE's tile alone
        r.soul().setCount(0);
        h.assertTrue(!t.mobSoul.get().isEmpty(), "the read emptied DE's soul");
        h.assertValueEqual(t.spawnerTier.get(), TileStabilizedSpawner.SpawnerTier.DRACONIC, "DE's tier changed");
        h.assertTrue(t.isPowered.get(), "DE's redstone flag changed");
        h.assertTrue(DeSpawnerRead.of(null) == null, "a read of nothing");
        h.assertFalse(DeSpawnerRead.isDeSpawner(net.minecraft.world.level.block.Blocks.SPAWNER), "vanilla's spawner is not DE's");
        h.succeed();
    }

    // ------------------------------------------------------------------ kits

    /**
     * The Wyvern kit on DE's spawner of every core tier: a Wyvern Soul Spawner in place with the same soul, DE's rule
     * (a signal stops it), DE's core back in the player's inventory, the kit used up and nothing dropped.
     */
    static void kitSwapsDe(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        for (int de = 0; de < 4; de++) {
            deSpawner(h, pos, de, soul(EntityType.ZOMBIE));
            ServerPlayer p = player(h);
            ItemStack kits = kit(0, 2);
            h.assertValueEqual(use(h, p, pos, kits), InteractionResult.SUCCESS, "kit on DE tier " + de);
            h.assertTrue(is(h, pos, block(0)), "not a Wyvern Soul Spawner after DE tier " + de);
            SoulSpawnerTile t = tile(h, pos);
            h.assertValueEqual(t.mobId(), BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.ZOMBIE), "soul after DE tier " + de);
            h.assertValueEqual(t.getRSMode(), IRSSwitchable.RSMode.ACTIVE_LOW, "redstone rule");
            h.assertValueEqual(kits.getCount(), 1, "kits left");
            String core = SpawnerLogic.deCore(de);
            h.assertTrue(p.getInventory().contains(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().equals(core)), "no " + core + " back");
            h.assertTrue(t.owner.get() != null && t.owner.get().equals(p.getUUID()), "the kit user owns it");
        }
        // an empty DE spawner works too
        deSpawner(h, pos, 0, ItemStack.EMPTY);
        h.assertValueEqual(use(h, player(h), pos, kit(0, 1)), InteractionResult.SUCCESS, "kit on an empty DE spawner");
        h.assertTrue(tile(h, pos).soul.get().isEmpty(), "an empty spawner got a soul");
        h.assertEntityNotPresent(EntityType.ITEM);
        h.succeed();
    }

    /** Wrong steps are refused and change nothing: Draconic and Chaotic kits on DE's spawner, a kit on its own tier or higher. */
    static void kitRefuses(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        ServerPlayer p = player(h);
        deSpawner(h, pos, 3, soul(EntityType.ZOMBIE));
        for (int k = 1; k <= 2; k++) {
            ItemStack kits = kit(k, 1);
            h.assertValueEqual(use(h, p, pos, kits), InteractionResult.FAIL, "kit " + k + " on DE's spawner");
            h.assertValueEqual(kits.getCount(), 1, "a refused kit was used up");
            h.assertTrue(DeSpawnerRead.isDeSpawner(h.getBlockState(pos).getBlock()), "DE's spawner changed");
        }
        for (int have = 0; have < 3; have++) {
            for (int k = 0; k < 3; k++) {
                if (k == have + 1) continue;
                h.setBlock(pos, block(have));
                tile(h, pos).setSoul(soul(EntityType.ZOMBIE));
                ItemStack kits = kit(k, 1);
                h.assertValueEqual(use(h, p, pos, kits), InteractionResult.FAIL, "kit " + k + " on tier " + have);
                h.assertTrue(is(h, pos, block(have)), "tier " + have + " changed by kit " + k);
                h.assertValueEqual(kits.getCount(), 1, "a refused kit was used up");
            }
        }
        // not a spawner at all: the kit does nothing
        h.setBlock(pos, Blocks.STONE);
        h.assertValueEqual(use(h, p, pos, kit(0, 1)), InteractionResult.PASS, "kit on stone");
        h.succeed();
    }

    /** Wyvern to Draconic to Chaotic: soul, OP, redstone mode, count and owner stay; a fresh block entity each step. */
    static void kitStepsUp(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        ServerPlayer p = player(h);
        h.setBlock(pos, block(0));
        SoulSpawnerTile t = tile(h, pos);
        t.setSoul(soul(EntityType.SKELETON));
        t.opStorage.modifyEnergyStored(123_456);
        t.setRSMode(IRSSwitchable.RSMode.ACTIVE_HIGH);
        t.spawned.set(42L);
        t.owner.placed(p);
        for (int k = 1; k <= 2; k++) {
            ItemStack kits = kit(k, 1);
            h.assertValueEqual(use(h, p, pos, kits), InteractionResult.SUCCESS, "kit " + k);
            h.assertTrue(is(h, pos, block(k)), "tier after kit " + k);
            SoulSpawnerTile now = tile(h, pos);
            h.assertTrue(now != t, "the old block entity was kept (it caches its tier)");
            h.assertValueEqual(now.tier(), k, "the new tile's tier");
            h.assertValueEqual(now.mobId(), BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.SKELETON), "soul after kit " + k);
            h.assertValueEqual(now.opStorage.getOPStored(), 123_456L, "OP after kit " + k);
            h.assertValueEqual(now.getRSMode(), IRSSwitchable.RSMode.ACTIVE_HIGH, "redstone mode after kit " + k);
            h.assertValueEqual(now.spawned.get(), 42L, "count after kit " + k);
            h.assertTrue(p.getUUID().equals(now.owner.get()), "owner after kit " + k);
            h.assertTrue(kits.isEmpty(), "kit " + k + " not used up");
            t = now;
        }
        h.assertEntityNotPresent(EntityType.ITEM);
        h.succeed();
    }

    // ------------------------------------------------------------------ spawning

    /** With OP, a spawn makes up to a batch of cows in the area and pays 10 health x 50 OP each at Wyvern (cows: no other test uses them). */
    static void spawnsWithPower(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4);
        SoulSpawnerTile t = spawner(h, pos, 0, EntityType.COW, 1_000_000);
        SoulSpawnerTile.SpawnResult r = t.trySpawn(h.getLevel());
        h.assertValueEqual(r.status(), SpawnerLogic.ST_RUNNING, "status");
        h.assertTrue(r.made() > 0 && r.made() <= SpawnerConfig.tuning().perSpawn()[0], "made " + r.made());
        long cost = SpawnerLogic.spawnCost(10F, SpawnerConfig.tuning().opPerHealth()[0]);
        h.assertValueEqual(t.opStorage.getOPStored(), 1_000_000L - cost * r.made(), "OP paid");
        h.assertValueEqual(t.spawned.get(), (long) r.made(), "count");
        AABB area = t.spawnArea();
        List<Cow> pigs = h.getLevel().getEntitiesOfClass(Cow.class, area);
        h.assertValueEqual(pigs.size(), r.made(), "pigs in the spawn area");
        for (Cow pig : pigs)
            h.assertTrue(pig.getPersistentData().getLongOr(SoulSpawnerTile.SPAWNED_AT, -1L) >= 0, "a pig without the spawn mark");
        h.killAllEntitiesOfClass(Cow.class);
        h.succeed();
    }

    /** Too little OP for one mob: nothing spawns and the status says low power. */
    static void noPower(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4);
        SoulSpawnerTile t = spawner(h, pos, 0, EntityType.SHEEP, 100);
        SoulSpawnerTile.SpawnResult r = t.trySpawn(h.getLevel());
        h.assertValueEqual(r.made(), 0, "made without power");
        h.assertValueEqual(r.status(), SpawnerLogic.ST_NO_POWER, "status");
        h.assertValueEqual(t.opStorage.getOPStored(), 100L, "OP spent");
        h.assertEntityNotPresent(EntityType.SHEEP);
        // no soul: nothing, waiting
        t.setSoul(ItemStack.EMPTY);
        h.assertValueEqual(t.trySpawn(h.getLevel()).status(), SpawnerLogic.ST_NO_SOUL, "status with no soul");
        h.succeed();
    }

    /** The local cap: with the tier's cap of pigs already near, it waits (capped) and makes none. */
    static void localCap(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4);
        SoulSpawnerTile t = spawner(h, pos, 0, EntityType.PIG, 1_000_000);
        int cap = SpawnerConfig.tuning().localCap()[0];
        for (int i = 0; i < cap; i++) h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1 + i % 7, 1, 1 + (i / 7) % 7));
        SoulSpawnerTile.SpawnResult r = t.trySpawn(h.getLevel());
        h.assertValueEqual(r.status(), SpawnerLogic.ST_CAPPED, "status at the cap");
        h.assertValueEqual(r.made(), 0, "made at the cap");
        h.assertValueEqual(h.getLevel().getEntitiesOfClass(Pig.class, t.capArea()).size(), cap, "pigs");
        h.killAllEntitiesOfClass(Pig.class);
        h.succeed();
    }

    /**
     * #227: the three redstone modes. A new spawner is Always on (runs with a signal); With signal runs only with one,
     * Without signal (DE's rule) only without; a saved Always off loads as Always on.
     */
    static void redstone(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, block(0));
        SoulSpawnerTile t = tile(h, pos);
        t.setSoul(soul(EntityType.PIG));
        h.assertValueEqual(t.redstoneCode(), 0, "a new spawner's mode");
        h.setBlock(pos.east(), Blocks.REDSTONE_BLOCK);
        h.runAfterDelay(5, () -> {
            h.assertValueEqual(t.gate(), SpawnerLogic.ST_RUNNING, "Always on with a signal");
            t.setRedstone(1);
            h.assertValueEqual(t.gate(), SpawnerLogic.ST_RUNNING, "With signal, with a signal");
            t.setRedstone(2);
            h.assertValueEqual(t.gate(), SpawnerLogic.ST_OFF, "Without signal, with a signal");
            h.assertValueEqual(t.trySpawn(h.getLevel()).made(), 0, "spawned while off");
            t.setRedstone(3);
            h.assertValueEqual(t.redstoneCode(), 0, "Always off is not offered: Always on");
            h.setBlock(pos.east(), Blocks.AIR);
        });
        h.runAfterDelay(15, () -> {
            h.assertValueEqual(t.gate(), SpawnerLogic.ST_RUNNING, "Always on, no signal");
            t.setRedstone(1);
            h.assertValueEqual(t.gate(), SpawnerLogic.ST_OFF, "With signal, no signal");
            t.setRedstone(2);
            h.assertValueEqual(t.gate(), SpawnerLogic.ST_RUNNING, "Without signal, no signal");
            h.succeed();
        });
    }

    /** Areas (absolute) where the test listener refuses every spawner spawn, as a Ward Crystal set to block spawners does. */
    private static final List<AABB> REFUSE = new CopyOnWriteArrayList<>();
    private static volatile boolean listening;

    private static void refuseIn(AABB abs) {
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener((MobSpawnEvent.PositionCheck e) -> {
                if (e.getSpawnType() != net.minecraft.world.entity.EntitySpawnReason.SPAWNER) return;
                for (AABB a : REFUSE) if (a.contains(e.getX(), e.getY(), e.getZ())) e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            });
        }
        REFUSE.add(abs);
    }

    /** A PositionCheck that says FAIL (Ward Crystals, claim mods) stops every spawn; no OP is spent. */
    static void positionCheckRefuses(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4);
        SoulSpawnerTile t = spawner(h, pos, 0, EntityType.CHICKEN, 1_000_000);
        AABB area = h.getBounds().inflate(2);
        refuseIn(area);
        try {
            SoulSpawnerTile.SpawnResult r = t.trySpawn(h.getLevel());
            h.assertValueEqual(r.made(), 0, "made in a refused area");
            h.assertValueEqual(r.status(), SpawnerLogic.ST_NO_ROOM, "status in a refused area (#227)");
            h.assertValueEqual(t.opStorage.getOPStored(), 1_000_000L, "OP spent in a refused area");
            h.assertEntityNotPresent(EntityType.CHICKEN);
        } finally {
            REFUSE.remove(area);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ item, soul, despawn

    /** Broken, it drops its item with the soul, OP and redstone mode; placed again they come back. */
    static void itemKeepsSoul(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1), again = new BlockPos(3, 1, 3);
        h.setBlock(pos, block(1));
        SoulSpawnerTile t = tile(h, pos);
        t.setSoul(soul(EntityType.CREEPER));
        t.opStorage.modifyEnergyStored(5_000);
        t.setRSMode(IRSSwitchable.RSMode.ACTIVE_HIGH);
        List<ItemStack> drops = Block.getDrops(h.getBlockState(pos), h.getLevel(), h.absolutePos(pos), t);
        h.assertValueEqual(drops.size(), 1, "drops");
        ItemStack item = drops.getFirst();
        h.assertTrue(item.is(block(1).asItem()) && item.get(SoulSpawners.SPAWNER_DATA.get()) != null, "item without its data");
        h.setBlock(again, block(1));
        SoulSpawnerTile placed = tile(h, again);
        placed.applyComponentsFromItemStack(item);
        h.assertValueEqual(placed.mobId(), BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.CREEPER), "soul from the item");
        h.assertValueEqual(placed.opStorage.getOPStored(), 5_000L, "OP from the item");
        h.assertValueEqual(placed.getRSMode(), IRSSwitchable.RSMode.ACTIVE_HIGH, "redstone mode from the item");
        // an untouched spawner's item stacks (no data)
        h.setBlock(pos, block(2));
        ItemStack plain = Block.getDrops(h.getBlockState(pos), h.getLevel(), h.absolutePos(pos), tile(h, pos)).getFirst();
        h.assertTrue(plain.get(SoulSpawners.SPAWNER_DATA.get()) == null, "a fresh spawner's item has data");
        h.assertTrue(plain.get(DataComponents.CUSTOM_DATA) == null, "a fresh spawner's item has custom data");
        h.succeed();
    }

    /** A Mob Soul goes in (the old one comes back), a spawn egg makes a soul, sneak + empty hand takes it out. */
    static void soulInAndOut(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, block(0));
        SoulSpawnerTile t = tile(h, pos);
        ServerPlayer p = player(h);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(h.absolutePos(pos)), Direction.UP, h.absolutePos(pos), false);
        p.setItemInHand(InteractionHand.MAIN_HAND, soul(EntityType.ZOMBIE));
        h.assertValueEqual(t.onBlockUse(h.getBlockState(pos), p, InteractionHand.MAIN_HAND, hit), InteractionResult.SUCCESS, "soul in");
        h.assertValueEqual(t.mobId(), BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.ZOMBIE), "soul");
        h.assertTrue(p.getMainHandItem().isEmpty(), "the soul stayed in the hand");
        p.setItemInHand(InteractionHand.MAIN_HAND, soul(EntityType.SPIDER));
        t.onBlockUse(h.getBlockState(pos), p, InteractionHand.MAIN_HAND, hit);
        h.assertValueEqual(t.mobId(), BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.SPIDER), "swapped soul");
        h.assertTrue(p.getInventory().contains(s -> s.is(DEContent.MOB_SOUL.get())
                && BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.ZOMBIE).equals(DEContent.MOB_SOUL.get().getEntity(s))), "the old soul did not come back");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COW_SPAWN_EGG));
        t.onBlockUse(h.getBlockState(pos), p, InteractionHand.MAIN_HAND, hit);
        h.assertValueEqual(t.mobId(), BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.COW), "soul from a spawn egg");
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        t.onBlockUse(h.getBlockState(pos), p, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(t.soul.get().isEmpty(), "soul still in");
        h.assertTrue(p.getMainHandItem().is(DEContent.MOB_SOUL.get()), "the soul is not in the hand");
        // a stranger may not change it (the shared owner rule)
        t.setSoul(soul(EntityType.PIG));
        ServerPlayer other = player(h);
        other.setItemInHand(InteractionHand.MAIN_HAND, soul(EntityType.ZOMBIE));
        h.assertValueEqual(t.onBlockUse(h.getBlockState(pos), other, InteractionHand.MAIN_HAND, hit), InteractionResult.FAIL, "a stranger");
        h.assertValueEqual(t.mobId(), BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.PIG), "a stranger changed the soul");
        h.succeed();
    }

    /** A mob a Soul Spawner made is kept from despawning for keepSeconds; other mobs are left alone. */
    static void despawnKeep(GameTestHelper h) {
        Pig ours = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1)), other = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 3));
        long now = h.getLevel().getGameTime();
        ours.getPersistentData().putLong(SoulSpawnerTile.SPAWNED_AT, now);
        MobDespawnEvent kept = NeoForge.EVENT_BUS.post(new MobDespawnEvent(ours, h.getLevel()));
        h.assertValueEqual(kept.getResult(), MobDespawnEvent.Result.DENY, "our new mob");
        MobDespawnEvent free = NeoForge.EVENT_BUS.post(new MobDespawnEvent(other, h.getLevel()));
        h.assertValueEqual(free.getResult(), MobDespawnEvent.Result.DEFAULT, "another mob");
        ours.getPersistentData().putLong(SoulSpawnerTile.SPAWNED_AT, now - SpawnerConfig.tuning().keepSeconds() * 20L - 1);
        MobDespawnEvent old = NeoForge.EVENT_BUS.post(new MobDespawnEvent(ours, h.getLevel()));
        h.assertValueEqual(old.getResult(), MobDespawnEvent.Result.DEFAULT, "our mob after keepSeconds");
        h.killAllEntitiesOfClass(Pig.class);
        h.succeed();
    }

    // ------------------------------------------------------------------ part 2

    /**
     * The nearby cap: with maxMobsNearby mobs of another kind around, it waits (capped) and makes none. The extra mobs
     * are removed in the same tick, so no other test's spawner ever sees them.
     */
    static void nearbyCap(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4);
        SoulSpawnerTile t = spawner(h, pos, 0, EntityType.RABBIT, 1_000_000);
        int cap = SpawnerConfig.tuning().maxMobsNearby();
        List<net.minecraft.world.entity.Mob> crowd = new ArrayList<>();
        for (int i = 0; i < cap; i++)
            crowd.add(h.spawnWithNoFreeWill(EntityType.GOAT, new BlockPos(1 + i % 7, 1, 1 + (i / 7) % 7)));
        try {
            SoulSpawnerTile.SpawnResult r = t.trySpawn(h.getLevel());
            h.assertValueEqual(r.status(), SpawnerLogic.ST_CAPPED, "status with a crowd nearby");
            h.assertValueEqual(r.made(), 0, "made with a crowd nearby");
            h.assertValueEqual(t.opStorage.getOPStored(), 1_000_000L, "OP spent while capped");
        } finally {
            crowd.forEach(net.minecraft.world.entity.Entity::discard);
        }
        h.assertEntityNotPresent(EntityType.RABBIT);
        h.succeed();
    }

    /**
     * The per-dimension tick budget: with this tick's budget used up, a spawn makes none, keeps its OP and says it ran
     * out (so the tile tries again next tick). The budget is then given back for the rest of this tick.
     */
    static void tickBudget(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4);
        SoulSpawnerTile t = spawner(h, pos, 0, EntityType.MOOSHROOM, 1_000_000);
        var level = h.getLevel();
        long now = level.getGameTime();
        int max = SpawnerConfig.tuning().maxSpawnsPerTick();
        SpawnerLogic.TickBudget budget = SoulSpawnerTile.budget(level);
        budget.take(now, max, max);
        try {
            SoulSpawnerTile.SpawnResult r = t.trySpawn(level);
            h.assertValueEqual(r.made(), 0, "made with no budget left");
            h.assertValueEqual(r.status(), SpawnerLogic.ST_RUNNING, "status with no budget left");
            h.assertTrue(r.budgetOut(), "the result says the budget ran out");
            h.assertValueEqual(t.opStorage.getOPStored(), 1_000_000L, "OP spent with no budget");
        } finally {
            budget.take(now - 1, 0, max); // resets it: the budget is whole again for this tick
        }
        h.assertValueEqual(budget.left(now, max), max, "budget given back");
        h.assertEntityNotPresent(EntityType.MOOSHROOM);
        h.succeed();
    }

    /** The Creative Soul Spawner: Chaotic numbers, spawns with no OP, keeps its buffer full but puts no OP on its item. */
    static void creative(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4);
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        h.setBlock(pos, SoulSpawners.CREATIVE.get());
        SoulSpawnerTile t = tile(h, pos);
        h.assertTrue(t.creative() && t.tier() == SpawnerLogic.CHAOTIC, "creative, on Chaotic numbers");
        t.setSoul(soul(EntityType.LLAMA));
        h.assertValueEqual(t.opStorage.getOPStored(), 0L, "starts empty");
        SoulSpawnerTile.SpawnResult r = t.trySpawn(h.getLevel());
        h.assertValueEqual(r.status(), SpawnerLogic.ST_RUNNING, "status");
        h.assertTrue(r.made() > 0 && r.made() <= SpawnerConfig.tuning().perSpawn()[SpawnerLogic.CHAOTIC], "made " + r.made());
        // a kit never takes it (it is not on the ladder)
        ItemStack kits = kit(2, 1);
        h.assertValueEqual(use(h, player(h), pos, kits), InteractionResult.FAIL, "Chaotic kit on the Creative spawner");
        h.assertValueEqual(kits.getCount(), 1, "a refused kit was used up");
        t.setSoul(ItemStack.EMPTY); // no more spawns while it waits for the buffer check
        h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, h.getBounds().inflate(2), e -> e.getType() == EntityType.LLAMA)
                .forEach(net.minecraft.world.entity.Entity::discard);
        h.succeedWhen(() -> {
            h.assertTrue(t.opStorage.getOPStored() == t.opStorage.getMaxOPStored(), "buffer kept full, got " + t.opStorage.getOPStored());
            ItemStack item = Block.getDrops(h.getBlockState(pos), h.getLevel(), h.absolutePos(pos), t).getFirst();
            var data = item.get(SoulSpawners.SPAWNER_DATA.get());
            h.assertTrue(data != null && data.copyTag().getLongOr("e", -1L) == 0L, "the item carries its settings but no OP");
        });
    }

    /**
     * The fusion upgrade (lower Soul Spawner as catalyst, next kit as ingredient): the result item gets the catalyst's
     * soul, OP and settings, and placing it brings them back. (The recipes are behind the switch, so this checks the
     * item's data carry, which is what DE's fusion calls.)
     */
    static void fusionCarries(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1), again = new BlockPos(3, 1, 3);
        h.setBlock(pos, block(0));
        SoulSpawnerTile t = tile(h, pos);
        t.setSoul(soul(EntityType.WITCH));
        t.opStorage.modifyEnergyStored(77_000);
        t.setRSMode(IRSSwitchable.RSMode.ACTIVE_HIGH);
        ItemStack catalyst = Block.getDrops(h.getBlockState(pos), h.getLevel(), h.absolutePos(pos), t).getFirst();
        h.assertTrue(SoulSpawners.ITEM_LIST.get(1).get() instanceof com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer,
                "the Draconic item takes data from a fusion catalyst");
        ItemStack result = new ItemStack(block(1).asItem());
        SoulSpawners.carry(catalyst, result);
        h.setBlock(again, block(1));
        SoulSpawnerTile placed = tile(h, again);
        placed.applyComponentsFromItemStack(result);
        h.assertValueEqual(placed.tier(), 1, "tier");
        h.assertValueEqual(placed.mobId(), BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.WITCH), "soul carried");
        h.assertValueEqual(placed.opStorage.getOPStored(), 77_000L, "OP carried");
        h.assertValueEqual(placed.getRSMode(), IRSSwitchable.RSMode.ACTIVE_HIGH, "redstone mode carried");
        // a fresh catalyst carries nothing
        ItemStack plain = new ItemStack(block(2).asItem());
        SoulSpawners.carry(new ItemStack(block(1).asItem()), plain);
        h.assertTrue(plain.get(SoulSpawners.SPAWNER_DATA.get()) == null, "data from nothing");
        h.succeed();
    }
}

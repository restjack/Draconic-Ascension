package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.restjack.draconicascension.companion.CompanionGameTests.companions;
import static dev.restjack.draconicascension.companion.CompanionGameTests.floor;
import static dev.restjack.draconicascension.companion.CompanionGameTests.place;
import static dev.restjack.draconicascension.companion.CompanionGameTests.player;

/**
 * #613 part 3: the death and regrowth loop. A death drops one Dormant Crystal Core with the same data and no item; the
 * core never despawns and survives lava and fire; one that falls into the void is kept for its offline owner; in water
 * next to glowstone dust it becomes a Crystal Seed (data kept, one glowstone used); the seed regrows the same companion
 * in a powered Companion Charger, and not without power; a copy of a live or moved-on companion is refused; healing by
 * an amethyst shard and next to a charger. Each test has its own FakePlayer and fresh companion ids.
 */
public final class CompanionLoopGameTests {
    private CompanionLoopGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("companion_death_drops_core", DAGameTests.AIR_5x4x5, 40, CompanionLoopGameTests::deathDropsCore),
                new DAGameTests.Test("companion_core_survives_lava_fire", DAGameTests.AIR_5x4x5, 100, CompanionLoopGameTests::coreSurvivesLava),
                new DAGameTests.Test("companion_core_void_return", DAGameTests.AIR_5x4x5, 40, CompanionLoopGameTests::coreVoidReturn),
                new DAGameTests.Test("companion_core_ritual_seed", DAGameTests.AIR_5x4x5, 100, CompanionLoopGameTests::ritualMakesSeed),
                new DAGameTests.Test("companion_seed_regrows", DAGameTests.AIR_5x4x5, 100, CompanionLoopGameTests::seedRegrows),
                new DAGameTests.Test("companion_charger_needs_power", DAGameTests.AIR_5x4x5, 60, CompanionLoopGameTests::chargerNeedsPower),
                new DAGameTests.Test("companion_copy_refused", DAGameTests.AIR_5x4x5, 100, CompanionLoopGameTests::copyRefused),
                new DAGameTests.Test("companion_heal_by_shard", DAGameTests.AIR_5x4x5, 20, CompanionLoopGameTests::healByShard),
                new DAGameTests.Test("companion_heal_near_charger", DAGameTests.AIR_9x5x9, 160, CompanionLoopGameTests::healNearCharger));
    }

    private static final BlockPos CHARGER = new BlockPos(2, 1, 2);

    /** Data for a companion owned by {@code p} that is not on the world's list yet. */
    static CompanionData data(FakePlayer p, String name, CompanionRules.Role role) {
        return new CompanionData(UUID.randomUUID(), 0, 0F, name, Optional.of(p.getUUID()), p.getName().getString(), role);
    }

    static ItemEntity drop(GameTestHelper h, ItemStack stack, Vec3 rel) {
        Vec3 at = h.absoluteVec(rel);
        ItemEntity e = new ItemEntity(h.getLevel(), at.x, at.y, at.z, stack);
        e.setDeltaMovement(Vec3.ZERO);
        h.getLevel().addFreshEntity(e);
        return e;
    }

    static List<ItemEntity> items(GameTestHelper h, int size, net.minecraft.world.item.Item item) {
        AABB box = new AABB(Vec3.atLowerCornerOf(h.absolutePos(BlockPos.ZERO)), Vec3.atLowerCornerOf(h.absolutePos(new BlockPos(size, 6, size))));
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, box.inflate(1), e -> e.isAlive() && e.getItem().is(item));
    }

    static CompanionChargerTile charger(GameTestHelper h, BlockPos rel) {
        h.setBlock(rel, Companions.CHARGER.get());
        return h.getBlockEntity(rel, CompanionChargerTile.class);
    }

    static void fill(CompanionChargerTile t) {
        t.opStorage.modifyEnergyStored(t.opStorage.getMaxOPStored() - t.opStorage.getOPStored());
    }

    /** A death drops one core with the same id, name, role and owner (full health next time), and no companion item. */
    static void deathDropsCore(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        c.setCustomName(Component.literal("Shardy"));
        c.setRole(CompanionRules.Role.FIGHTER);
        UUID id = c.companionId();
        c.kill(h.getLevel());
        h.succeedWhen(() -> {
            List<ItemEntity> cores = items(h, 5, Companions.CORE.get());
            h.assertValueEqual(cores.size(), 1, "cores dropped");
            h.assertValueEqual(items(h, 5, Companions.ITEM.get()).size(), 0, "companion items dropped");
            CompanionData d = cores.get(0).getItem().get(Companions.DATA.get());
            h.assertTrue(d != null && d.id().equals(id), "the core holds the same id");
            h.assertValueEqual(d.name(), "Shardy", "same name");
            h.assertValueEqual(d.role(), CompanionRules.Role.FIGHTER, "same role");
            h.assertValueEqual(d.owner().orElse(null), p.getUUID(), "same owner");
            h.assertValueEqual(d.health(), 0F, "full health when it regrows");
            h.assertValueEqual(cores.get(0).getAge(), -32768, "never despawns");
            CompanionIdRules.Entry e = CompanionIds.get(h.getLevel().getServer()).entry(id);
            h.assertTrue(e != null && e.state() == CompanionIdRules.State.CORE && e.gen() == d.gen(), "the list says core, at the core's generation");
            cores.forEach(ItemEntity::discard);
        });
    }

    /** A core in lava floats and stays; fire and explosions can't hurt it; it never despawns. */
    static void coreSurvivesLava(GameTestHelper h) {
        floor(h, 5);
        for (int x = 0; x < 5; x++)
            for (int z = 0; z < 5; z++)
                h.setBlock(new BlockPos(x, 1, z), x == 0 || z == 0 || x == 4 || z == 4 ? Blocks.STONE : Blocks.LAVA);
        FakePlayer p = player(h);
        ItemEntity core = drop(h, CompanionLoop.stack(CompanionLoop.CORE, data(p, "", CompanionRules.Role.FOLLOW)), new Vec3(2.5, 1.2, 2.5));
        ServerLevel level = h.getLevel();
        h.assertFalse(core.hurtServer(level, level.damageSources().inFire(), 10F), "fire can't hurt it");
        h.assertFalse(core.hurtServer(level, level.damageSources().explosion(null, null), 50F), "an explosion can't hurt it");
        h.assertTrue(core.fireImmune(), "fire immune");
        h.runAfterDelay(80, () -> {
            h.assertTrue(core.isAlive(), "still there after 80 ticks in lava");
            h.assertValueEqual(core.getAge(), -32768, "never despawns");
            core.discard();
            h.succeed();
        });
    }

    /** A core falling below the world with its owner away is kept on the world's list for their next login. */
    static void coreVoidReturn(GameTestHelper h) {
        FakePlayer p = player(h);
        CompanionData d = data(p, "Lost", CompanionRules.Role.FOLLOW);
        ServerLevel level = h.getLevel();
        Vec3 top = h.absoluteVec(new Vec3(2.5, 1, 2.5));
        ItemEntity core = new ItemEntity(level, top.x, level.getMinY() - 20, top.z, CompanionLoop.stack(CompanionLoop.CORE, d));
        level.addFreshEntity(core);
        h.succeedWhen(() -> {
            h.assertTrue(core.isRemoved(), "taken out of the void");
            List<CompanionIds.Pending> kept = CompanionIds.get(level.getServer()).takePending(p.getUUID());
            h.assertValueEqual(kept.size(), 1, "kept for the owner");
            h.assertValueEqual(kept.get(0).kind(), CompanionLoop.CORE, "as a core");
            h.assertValueEqual(kept.get(0).data(), d, "with the same data");
        });
    }

    /** A core in water next to two glowstone dust becomes a seed with the same data; one dust is used. */
    static void ritualMakesSeed(GameTestHelper h) {
        floor(h, 5);
        for (int x = 0; x < 5; x++)
            for (int z = 0; z < 5; z++) h.setBlock(new BlockPos(x, 1, z), x == 0 || z == 0 || x == 4 || z == 4 ? Blocks.STONE : Blocks.WATER);
        FakePlayer p = player(h);
        CompanionData d = data(p, "Shardy", CompanionRules.Role.GUARD);
        ItemEntity core = drop(h, CompanionLoop.stack(CompanionLoop.CORE, d), new Vec3(2.5, 1.2, 2.5));
        ItemEntity dust = drop(h, new ItemStack(Items.GLOWSTONE_DUST, 2), new Vec3(2.8, 1.2, 2.2));
        h.succeedWhen(() -> {
            h.assertTrue(core.getItem().is(Companions.SEED.get()), "the core turned into a seed");
            CompanionData s = core.getItem().get(Companions.DATA.get());
            h.assertTrue(s != null && s.id().equals(d.id()), "same id");
            h.assertValueEqual(s.name(), "Shardy", "same name");
            h.assertValueEqual(s.role(), CompanionRules.Role.GUARD, "same role");
            h.assertValueEqual(s.owner(), d.owner(), "same owner");
            h.assertValueEqual(dust.getItem().getCount(), 1, "one glowstone dust used");
            h.assertTrue(core.getItem().getCount() == 1, "one seed");
            core.discard();
            dust.discard();
        });
    }

    /** A seed in a powered charger regrows the same companion (id, name, role, owner) on top at full health. */
    static void seedRegrows(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CompanionData d = data(p, "Shardy", CompanionRules.Role.FIGHTER);
        CompanionChargerTile t = charger(h, CHARGER);
        fill(t);
        ItemStack seed = CompanionLoop.stack(CompanionLoop.SEED, d);
        t.insert(p, seed);
        h.assertTrue(seed.isEmpty(), "the seed went in");
        h.assertTrue(t.held() != null && t.held().id().equals(d.id()), "the charger holds it");
        t.progressTo(CompanionChargerTile.regrowTicks() - 5); // the last few ticks run for real, with power
        long before = t.opStorage.getOPStored();
        h.succeedWhen(() -> {
            List<CrystalCompanion> out = companions(h, 5);
            h.assertValueEqual(out.size(), 1, "regrown companions");
            CrystalCompanion c = out.get(0);
            h.assertValueEqual(c.companionId(), d.id(), "same id");
            h.assertValueEqual(c.getCustomName() == null ? "" : c.getCustomName().getString(), "Shardy", "same name");
            h.assertValueEqual(c.role(), CompanionRules.Role.FIGHTER, "same role");
            h.assertTrue(c.ownedBy(p), "same owner");
            h.assertValueEqual(c.getHealth(), c.getMaxHealth(), "full health");
            h.assertTrue(c.blockPosition().equals(h.absolutePos(CHARGER.above())), "on top of the charger");
            h.assertTrue(t.held() == null, "the seed is used up");
            h.assertTrue(t.opStorage.getOPStored() < before, "it took power");
            CompanionIdRules.Entry e = CompanionIds.get(h.getLevel().getServer()).entry(d.id());
            h.assertTrue(e != null && e.state() == CompanionIdRules.State.ALIVE && e.gen() == c.gen(), "the list says out");
            c.discard();
        });
    }

    /** No power: the seed stays in and nothing grows. */
    static void chargerNeedsPower(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CompanionChargerTile t = charger(h, CHARGER);
        t.insert(p, CompanionLoop.stack(CompanionLoop.SEED, data(p, "", CompanionRules.Role.FOLLOW)));
        t.progressTo(CompanionChargerTile.regrowTicks() - 5);
        h.runAfterDelay(40, () -> {
            h.assertValueEqual(companions(h, 5).size(), 0, "nothing regrown");
            h.assertTrue(t.held() != null, "the seed is still in");
            h.assertValueEqual(t.progress(), CompanionChargerTile.regrowTicks() - 5, "no progress without power");
            h.assertValueEqual(t.status(), CompanionChargerTile.Status.NO_POWER, "waiting for power");
            h.succeed();
        });
    }

    /**
     * A copied seed or core of a live companion is refused (the charger and the ritual), and so is an old copy of one
     * that moved on.
     */
    static void copyRefused(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        CompanionData live = c.toData(0F);
        // a seed copy into a powered charger at (0, 1, 0)
        CompanionChargerTile t = charger(h, new BlockPos(0, 1, 0));
        fill(t);
        ItemStack seed = CompanionLoop.stack(CompanionLoop.SEED, live);
        t.insert(p, seed);
        h.assertValueEqual(seed.getCount(), 1, "the copied seed is refused and kept");
        h.assertTrue(t.held() == null, "the charger stays empty");
        // an old copy: the list moved on past it (a core at the next generation), so the copy one behind is refused
        CompanionData other = data(p, "", CompanionRules.Role.FOLLOW);
        long gen = CompanionIds.get(h.getLevel().getServer()).move(other, CompanionIdRules.State.CORE, null);
        ItemStack stale = CompanionLoop.stack(CompanionLoop.SEED, other.withGen(gen - 1, 0F));
        t.insert(p, stale);
        h.assertValueEqual(stale.getCount(), 1, "an old copy is refused");
        h.assertTrue(t.held() == null, "the charger stays empty");
        // a core copy of the live companion in water with glowstone: stays a core
        for (int x = 2; x < 5; x++)
            for (int z = 2; z < 5; z++) h.setBlock(new BlockPos(x, 1, z), x == 3 && z == 3 ? Blocks.WATER : Blocks.STONE);
        ItemEntity core = drop(h, CompanionLoop.stack(CompanionLoop.CORE, live), new Vec3(3.5, 1.2, 3.5));
        ItemEntity dust = drop(h, new ItemStack(Items.GLOWSTONE_DUST, 2), new Vec3(3.5, 1.3, 3.5));
        h.runAfterDelay(60, () -> {
            h.assertTrue(core.getItem().is(Companions.CORE.get()), "the copied core stays a core");
            h.assertValueEqual(dust.getItem().getCount(), 2, "no glowstone used");
            h.assertTrue(c.isAlive(), "the real companion is untouched");
            core.discard();
            dust.discard();
            c.discard();
            h.succeed();
        });
    }

    /** An amethyst shard heals a hurt companion by 4 and is used; at full health it is not. */
    static void healByShard(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        c.setHealth(10F);
        ItemStack shards = new ItemStack(Items.AMETHYST_SHARD, 2);
        p.setItemInHand(InteractionHand.MAIN_HAND, shards);
        h.assertTrue(c.mobInteract(p, InteractionHand.MAIN_HAND).consumesAction(), "eats the shard");
        h.assertValueEqual(c.getHealth(), 10F + CompanionRules.SHARD_HEAL, "healed by 4");
        h.assertValueEqual(shards.getCount(), 1, "one shard used");
        c.setHealth(c.getMaxHealth());
        c.mobInteract(p, InteractionHand.MAIN_HAND);
        h.assertValueEqual(shards.getCount(), 1, "no shard used at full health");
        h.assertFalse(c.isOrderedToSit(), "a shard is not an order");
        c.discard();
        h.succeed();
    }

    /** A powered charger heals a companion on top fast (every second) and one a few blocks away slowly (every 5 s). */
    static void healNearCharger(GameTestHelper h) {
        floor(h, 9);
        FakePlayer p = player(h);
        CompanionChargerTile t = charger(h, new BlockPos(4, 1, 4));
        fill(t);
        CrystalCompanion top = CompanionGameTests.place(h, p, new BlockPos(4, 1, 4)), near = CompanionGameTests.place(h, p, new BlockPos(1, 0, 4));
        for (CrystalCompanion c : List.of(top, near)) {
            c.setOrderedToSit(true);
            c.setInSittingPose(true);
            c.setHealth(10F);
        }
        h.assertTrue(t.onTop(top), "the first one stands on the charger");
        h.assertFalse(t.onTop(near), "the second one does not");
        h.succeedWhen(() -> {
            h.assertTrue(top.getHealth() >= 14F, "on top: healed a point a second");
            h.assertTrue(near.getHealth() > 10F, "near: healed slowly");
            h.assertTrue(near.getHealth() < top.getHealth(), "slower than on top");
            h.assertTrue(t.opStorage.getOPStored() < t.opStorage.getMaxOPStored(), "healing takes power");
            top.discard();
            near.discard();
        });
    }
}

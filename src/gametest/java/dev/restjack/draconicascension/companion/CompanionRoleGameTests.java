package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;

import static dev.restjack.draconicascension.companion.CompanionGameTests.companions;
import static dev.restjack.draconicascension.companion.CompanionGameTests.floor;
import static dev.restjack.draconicascension.companion.CompanionGameTests.player;
import static dev.restjack.draconicascension.companion.CompanionGameTests.use;

/**
 * #613 part 2: the Crystal Companion's roles. A sword, shield or bone sets the role (owner only); the role survives a
 * pick-up and a save; a Fighter bites a zombie that hurts its owner or that its owner hits; it never goes for a player,
 * a pet, a villager or a creeper; a guard bites a hostile in its area, stays in the area, ignores one outside it and
 * walks back when moved out. Owners are FakePlayers (not in the level, so mobs never go for them); a FakePlayer does
 * not tick, so its tick count is set by hand before each hurt, as the owner goals compare hurt times.
 */
public final class CompanionRoleGameTests {
    private CompanionRoleGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("companion_role_items", DAGameTests.AIR_5x4x5, 40, CompanionRoleGameTests::roleItems),
                new DAGameTests.Test("companion_role_kept_on_pick_up", DAGameTests.AIR_9x5x9, 40, CompanionRoleGameTests::roleKeptOnPickUp),
                new DAGameTests.Test("companion_role_save_load", DAGameTests.AIR_5x4x5, 40, CompanionRoleGameTests::roleSaveLoad),
                new DAGameTests.Test("companion_fighter_defends_owner", DAGameTests.AIR_9x5x9, 200, CompanionRoleGameTests::fighterDefendsOwner),
                new DAGameTests.Test("companion_fighter_joins_owner", DAGameTests.AIR_9x5x9, 200, CompanionRoleGameTests::fighterJoinsOwner),
                new DAGameTests.Test("companion_fighter_filter", DAGameTests.AIR_9x5x9, 200, CompanionRoleGameTests::fighterFilter),
                new DAGameTests.Test("companion_guard_attacks_in_area", DAGameTests.AIR_32x4x32, 300, CompanionRoleGameTests::guardAttacksInArea),
                new DAGameTests.Test("companion_guard_returns", DAGameTests.AIR_32x4x32, 400, CompanionRoleGameTests::guardReturns));
    }

    /** {@code p} right-clicks {@code c} with {@code stack} in the main hand. */
    static void order(CrystalCompanion c, FakePlayer p, ItemStack stack) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        c.mobInteract(p, InteractionHand.MAIN_HAND);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /** A new companion placed by {@code p} on the floor block at {@code on}, in a test box {@code size} wide. */
    static CrystalCompanion placeAt(GameTestHelper h, FakePlayer p, BlockPos on, int size) {
        ItemStack stack = new ItemStack(Companions.ITEM.get());
        return placeItem(h, p, stack, on, size);
    }

    static CrystalCompanion placeItem(GameTestHelper h, FakePlayer p, ItemStack stack, BlockPos on, int size) {
        h.assertTrue(use(h, p, stack, on).consumesAction(), "the item places a companion");
        BlockPos at = h.absolutePos(on.above());
        for (CrystalCompanion c : companions(h, size))
            if (!c.isRemoved() && c.blockPosition().equals(at)) return c;
        throw new AssertionError("no companion at " + on.above());
    }

    static Vec3 point(CrystalCompanion c) {
        return Vec3.atBottomCenterOf(c.guardPos());
    }

    static void roleItems(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h), stranger = player(h);
        CrystalCompanion c = placeAt(h, p, new BlockPos(2, 0, 2), 5);
        h.assertValueEqual(c.role(), CompanionRules.Role.FOLLOW, "a new companion follows");
        h.assertTrue(c.guardPos() == null, "no guard point");

        c.setOrderedToSit(true);
        order(c, p, new ItemStack(Items.IRON_SWORD));
        h.assertValueEqual(c.role(), CompanionRules.Role.FIGHTER, "a sword: Fighter");
        h.assertFalse(c.isOrderedToSit(), "a role order stands it up");

        order(c, p, new ItemStack(Items.SHIELD));
        h.assertValueEqual(c.role(), CompanionRules.Role.GUARD, "a shield: Guard area");
        h.assertValueEqual(c.guardPos(), c.blockPosition(), "guards where it stands");
        h.assertTrue(c.hasHome() && c.getHomePosition().equals(c.guardPos()), "the guard area is its home");
        h.assertValueEqual(c.getHomeRadius(), CompanionConfig.guardRadius(), "the guard radius");

        order(c, stranger, new ItemStack(Items.IRON_SWORD));
        h.assertValueEqual(c.role(), CompanionRules.Role.GUARD, "a stranger's sword changes nothing");

        order(c, p, new ItemStack(Items.STICK));
        h.assertValueEqual(c.role(), CompanionRules.Role.GUARD, "another item changes nothing");

        order(c, p, new ItemStack(Items.BONE));
        h.assertValueEqual(c.role(), CompanionRules.Role.FOLLOW, "a bone: Follow");
        h.assertTrue(c.guardPos() == null, "no guard point after Follow");
        h.assertFalse(c.hasHome(), "no home after Follow");
        c.discard();
        h.succeed();
    }

    /** The role goes onto the item and comes back when placed; a guard placed again guards where it is placed. */
    static void roleKeptOnPickUp(GameTestHelper h) {
        floor(h, 9);
        FakePlayer p = player(h);
        CrystalCompanion c = placeAt(h, p, new BlockPos(2, 0, 2), 9);
        order(c, p, new ItemStack(Items.IRON_SWORD));
        ItemStack item = pickUp(h, c, p);
        h.assertValueEqual(item.get(Companions.DATA.get()).role(), CompanionRules.Role.FIGHTER, "the item keeps Fighter");
        CrystalCompanion again = placeItem(h, p, item, new BlockPos(6, 0, 6), 9);
        h.assertValueEqual(again.role(), CompanionRules.Role.FIGHTER, "Fighter after placing");

        order(again, p, new ItemStack(Items.SHIELD));
        item = pickUp(h, again, p);
        h.assertValueEqual(item.get(Companions.DATA.get()).role(), CompanionRules.Role.GUARD, "the item keeps Guard area");
        CrystalCompanion guard = placeItem(h, p, item, new BlockPos(2, 0, 6), 9);
        h.assertValueEqual(guard.role(), CompanionRules.Role.GUARD, "Guard area after placing");
        h.assertValueEqual(guard.guardPos(), h.absolutePos(new BlockPos(2, 1, 6)), "guards where it was placed");
        h.assertTrue(guard.hasHome(), "with its area");
        guard.discard();
        h.succeed();
    }

    static ItemStack pickUp(GameTestHelper h, CrystalCompanion c, FakePlayer p) {
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        c.mobInteract(p, InteractionHand.MAIN_HAND);
        p.setShiftKeyDown(false);
        h.assertTrue(c.isRemoved(), "picked up");
        for (ItemStack s : p.getInventory().getNonEquipmentItems())
            if (s.is(Companions.ITEM.get())) {
                ItemStack out = s.copy();
                s.setCount(0);
                return out;
            }
        throw new AssertionError("no item in the inventory");
    }

    /** The role and the guard point survive a save and a load of the creature. */
    static void roleSaveLoad(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = placeAt(h, p, new BlockPos(2, 0, 2), 5);
        order(c, p, new ItemStack(Items.SHIELD));
        CrystalCompanion back = reload(h, c);
        h.assertValueEqual(back.role(), CompanionRules.Role.GUARD, "Guard area after a load");
        h.assertValueEqual(back.guardPos(), c.guardPos(), "the same guard point");
        h.assertTrue(back.hasHome() && back.getHomePosition().equals(c.guardPos()), "the area is back");

        order(c, p, new ItemStack(Items.IRON_SWORD));
        back = reload(h, c);
        h.assertValueEqual(back.role(), CompanionRules.Role.FIGHTER, "Fighter after a load");
        h.assertTrue(back.guardPos() == null && !back.hasHome(), "no guard point or area");
        c.discard();
        h.succeed();
    }

    static CrystalCompanion reload(GameTestHelper h, CrystalCompanion c) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, h.getLevel().registryAccess());
        c.saveWithoutId(out);
        CompoundTag tag = out.buildResult();
        CrystalCompanion back = Companions.TYPE.get().create(h.getLevel(), EntitySpawnReason.LOAD);
        h.assertTrue(back != null, "a new creature");
        back.load(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), tag));
        return back;
    }

    static Zombie zombie(GameTestHelper h, BlockPos at) {
        Zombie z = h.spawn(EntityType.ZOMBIE, at);
        z.setNoAi(true); // stands still and never hits back; still a target
        return z;
    }

    /** A zombie hurts the owner: the Fighter bites it. */
    static void fighterDefendsOwner(GameTestHelper h) {
        floor(h, 9);
        FakePlayer p = player(h);
        CrystalCompanion c = placeAt(h, p, new BlockPos(3, 0, 3), 9);
        order(c, p, new ItemStack(Items.IRON_SWORD));
        Zombie z = zombie(h, new BlockPos(6, 1, 6));
        p.tickCount = 100;
        p.setLastHurtByMob(z);
        h.succeedWhen(() -> {
            h.assertTrue(z.getLastHurtByMob() == c, "the zombie was bitten by the companion");
            // about the bite's damage (a zombie's armour takes a little off)
            h.assertTrue(z.getHealth() <= z.getMaxHealth() - (float) CompanionConfig.damage() * 0.8F || z.isDeadOrDying(), "for its damage");
            c.discard();
            z.discard();
        });
    }

    /** The owner hits a zombie: the Fighter joins in. */
    static void fighterJoinsOwner(GameTestHelper h) {
        floor(h, 9);
        FakePlayer p = player(h);
        CrystalCompanion c = placeAt(h, p, new BlockPos(3, 0, 3), 9);
        order(c, p, new ItemStack(Items.IRON_SWORD));
        Zombie z = zombie(h, new BlockPos(6, 1, 6));
        p.tickCount = 100;
        p.setLastHurtMob(z);
        h.succeedWhen(() -> {
            h.assertTrue(z.getLastHurtByMob() == c, "the zombie was bitten by the companion");
            c.discard();
            z.discard();
        });
    }

    /**
     * A Fighter never goes for another player, a tamed wolf (another player's or its owner's), a villager or a creeper:
     * not when they hurt its owner, not when its owner hits them, and not when a target is set directly.
     */
    static void fighterFilter(GameTestHelper h) {
        floor(h, 9);
        FakePlayer p = player(h), other = player(h);
        CrystalCompanion c = placeAt(h, p, new BlockPos(4, 0, 4), 9);
        order(c, p, new ItemStack(Items.IRON_SWORD));
        Wolf strayPet = h.spawn(EntityType.WOLF, new BlockPos(1, 1, 7));
        strayPet.setTame(true, false);
        strayPet.setOwner(other);
        Wolf ownPet = h.spawn(EntityType.WOLF, new BlockPos(7, 1, 1));
        ownPet.setTame(true, false);
        ownPet.setOwner(p);
        Villager v = h.spawn(EntityType.VILLAGER, new BlockPos(7, 1, 7));
        Creeper cr = h.spawn(EntityType.CREEPER, new BlockPos(1, 1, 1));
        List<LivingEntity> never = List.of(other, strayPet, ownPet, v, cr);
        for (LivingEntity e : never) {
            if (e instanceof net.minecraft.world.entity.Mob m) m.setNoAi(true);
            h.assertFalse(c.mayTarget(e), "the filter refuses " + e.getType());
            c.setTarget(e);
            h.assertTrue(c.getTarget() == null, "no target set on " + e.getType());
        }
        h.onEachTick(() -> h.assertTrue(c.getTarget() == null, "never a target, had " + c.getTarget()));
        for (int i = 0; i < never.size(); i++) {
            LivingEntity e = never.get(i);
            int at = 10 + i * 20;
            h.runAfterDelay(at, () -> {
                p.tickCount = at;
                p.setLastHurtByMob(e);
            });
            h.runAfterDelay(at + 10, () -> {
                p.tickCount = at + 10;
                p.setLastHurtMob(e);
            });
        }
        h.runAfterDelay(10 + never.size() * 20 + 20, () -> {
            for (LivingEntity e : never) h.assertFalse(e.getLastHurtByMob() == c, "never bitten: " + e.getType());
            for (LivingEntity e : never) if (!(e instanceof FakePlayer)) e.discard();
            c.discard();
            h.succeed();
        });
    }

    /**
     * Guard area: placed in the middle of a 32 block box with its owner in a corner (far enough that a follower would
     * jump to them). It bites a zombie inside its area, never goes for one outside it, and never leaves the area.
     */
    static void guardAttacksInArea(GameTestHelper h) {
        floor(h, 32);
        FakePlayer p = player(h);
        CrystalCompanion c = placeAt(h, p, new BlockPos(16, 0, 16), 32);
        order(c, p, new ItemStack(Items.SHIELD));
        int r = CompanionConfig.guardRadius();
        Vec3 point = point(c);
        Zombie near = zombie(h, new BlockPos(16 + Math.min(5, r - 1), 1, 16));
        Zombie far = zombie(h, new BlockPos(Math.max(0, 16 - r - 6), 1, 16));
        double stay = (r + 3) * (r + 3);
        h.onEachTick(() -> {
            h.assertTrue(c.distanceToSqr(point) <= stay, "stays in its area (" + Math.sqrt(c.distanceToSqr(point)) + " blocks out)");
            h.assertTrue(c.getTarget() != far, "never goes for a mob outside its area");
            h.assertFalse(c.distanceToSqr(p) < 4, "never goes to its owner");
        });
        h.succeedWhen(() -> {
            h.assertTrue(near.getLastHurtByMob() == c, "the zombie in the area was bitten");
            h.assertFalse(far.getLastHurtByMob() == c, "the zombie outside was not");
            c.discard();
            near.discard();
            far.discard();
        });
    }

    /** Moved out of its area (as a knock-back or a lead would), a guard walks back to its point. */
    static void guardReturns(GameTestHelper h) {
        floor(h, 32);
        FakePlayer p = player(h);
        CrystalCompanion c = placeAt(h, p, new BlockPos(20, 0, 16), 32);
        order(c, p, new ItemStack(Items.SHIELD));
        int r = CompanionConfig.guardRadius();
        Vec3 point = point(c);
        BlockPos out = h.absolutePos(new BlockPos(Math.max(1, 20 - r - 5), 1, 16));
        c.teleportTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5);
        h.assertTrue(c.distanceToSqr(point) > r * r, "moved out of its area");
        h.succeedWhen(() -> {
            h.assertTrue(c.distanceToSqr(point) < r * r, "back in its area (" + Math.sqrt(c.distanceToSqr(point)) + " blocks out)");
            h.assertValueEqual(c.role(), CompanionRules.Role.GUARD, "still guarding");
            h.assertValueEqual(c.guardPos(), BlockPos.containing(point), "the same point");
            c.discard();
        });
    }
}

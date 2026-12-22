package dev.restjack.draconicascension.companion;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * #613 part 1: the Crystal Companion. Placed from its item it is tame and owned by the player; right-click sits and
 * stands; shift-right-click picks it up as the same item (id, name, health) and removes it, with no way to have both;
 * a stranger can neither pick it up nor place it; the per-player limit; it never drowns; a death drops its item; the
 * item data survives a save. Every player is a new FakePlayer with its own id, so tests running side by side never
 * count each other's companions.
 */
public final class CompanionGameTests {
    private CompanionGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("companion_place_tamed", DAGameTests.AIR_5x4x5, 40, CompanionGameTests::placeTamed),
                new DAGameTests.Test("companion_sit_toggle", DAGameTests.AIR_5x4x5, 40, CompanionGameTests::sitToggle),
                new DAGameTests.Test("companion_pick_up_keeps_data", DAGameTests.AIR_5x4x5, 40, CompanionGameTests::pickUpKeepsData),
                new DAGameTests.Test("companion_no_duplicate", DAGameTests.AIR_5x4x5, 40, CompanionGameTests::noDuplicate),
                new DAGameTests.Test("companion_stranger_refused", DAGameTests.AIR_5x4x5, 40, CompanionGameTests::strangerRefused),
                new DAGameTests.Test("companion_limit_per_player", DAGameTests.AIR_9x5x9, 40, CompanionGameTests::limitPerPlayer),
                new DAGameTests.Test("companion_never_drowns", DAGameTests.AIR_5x4x5, 200, CompanionGameTests::neverDrowns),
                new DAGameTests.Test("companion_death_drops_item", DAGameTests.AIR_5x4x5, 40, CompanionGameTests::deathDropsItem),
                new DAGameTests.Test("companion_data_round_trip", DAGameTests.AIR_5x4x5, 20, CompanionGameTests::dataRoundTrip));
    }

    private static final BlockPos FLOOR = new BlockPos(2, 0, 2);

    static FakePlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-pet-" + id.toString().substring(0, 6)));
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(FLOOR.above()));
        p.snapTo(at.x, at.y, at.z, 0, 0);
        return p;
    }

    static void floor(GameTestHelper h, int size) {
        for (int x = 0; x < size; x++)
            for (int z = 0; z < size; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    /** The player right-clicks the top of the floor block at {@code on} with {@code stack} in the main hand. */
    static InteractionResult use(GameTestHelper h, FakePlayer p, ItemStack stack, BlockPos on) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos abs = h.absolutePos(on);
        return stack.getItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false)));
    }

    static List<CrystalCompanion> companions(GameTestHelper h, int size) {
        AABB box = new AABB(Vec3.atLowerCornerOf(h.absolutePos(BlockPos.ZERO)), Vec3.atLowerCornerOf(h.absolutePos(new BlockPos(size, 6, size))));
        return h.getLevel().getEntitiesOfClass(CrystalCompanion.class, box.inflate(1));
    }

    /** Placed from a new item by a player and so owned by them. */
    static CrystalCompanion place(GameTestHelper h, FakePlayer p) {
        ItemStack stack = new ItemStack(Companions.ITEM.get());
        h.assertTrue(use(h, p, stack, FLOOR).consumesAction(), "the item places a companion");
        h.assertTrue(stack.isEmpty(), "the item is used up");
        List<CrystalCompanion> all = companions(h, 5);
        h.assertValueEqual(all.size(), 1, "companions out");
        return all.get(0);
    }

    static void placeTamed(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        h.assertTrue(c.isTame(), "tame");
        h.assertTrue(c.ownedBy(p), "owned by the player who placed it");
        h.assertValueEqual(c.getHealth(), c.getMaxHealth(), "full health");
        h.assertValueEqual(c.getMaxHealth(), CompanionRules.BASE_HEALTH, "max health");
        h.assertTrue(c.isPersistenceRequired(), "never despawns");
        c.discard();
        h.succeed();
    }

    static void sitToggle(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        c.mobInteract(p, InteractionHand.MAIN_HAND);
        h.assertTrue(c.isOrderedToSit() && c.isInSittingPose(), "sits after a right-click");
        c.mobInteract(p, InteractionHand.MAIN_HAND);
        h.assertFalse(c.isOrderedToSit() || c.isInSittingPose(), "stands after another");
        h.assertFalse(c.isRemoved(), "a plain right-click never picks it up");
        c.discard();
        h.succeed();
    }

    /** Shift-right-click: the same id, name and health come back as one item, and the creature is gone. */
    static void pickUpKeepsData(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        UUID id = c.companionId();
        c.setCustomName(Component.literal("Shardy"));
        c.setHealth(17F);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        c.mobInteract(p, InteractionHand.MAIN_HAND);
        p.setShiftKeyDown(false);
        h.assertTrue(c.isRemoved(), "the creature leaves the world");
        h.assertValueEqual(companions(h, 5).stream().filter(e -> !e.isRemoved()).count(), 0L, "companions left");
        int found = 0;
        ItemStack item = ItemStack.EMPTY;
        for (ItemStack s : p.getInventory().getNonEquipmentItems())
            if (s.is(Companions.ITEM.get())) {
                found += s.getCount();
                item = s;
            }
        h.assertValueEqual(found, 1, "items in the inventory");
        CompanionData d = item.get(Companions.DATA.get());
        h.assertTrue(d != null, "the item holds the data");
        h.assertValueEqual(d.id(), id, "same id");
        h.assertValueEqual(d.name(), "Shardy", "same name");
        h.assertValueEqual(d.health(), 17F, "same health");
        h.assertValueEqual(d.owner().orElse(null), p.getUUID(), "same owner");
        // and back out: the same creature
        CrystalCompanion again = null;
        h.assertTrue(use(h, p, item, FLOOR).consumesAction(), "places again");
        for (CrystalCompanion e : companions(h, 5)) if (!e.isRemoved()) again = e;
        h.assertTrue(again != null, "out again");
        h.assertValueEqual(again.companionId(), id, "same id after placing");
        h.assertValueEqual(again.getHealth(), 17F, "same health after placing");
        h.assertValueEqual(again.getCustomName() == null ? "" : again.getCustomName().getString(), "Shardy", "same name after placing");
        h.assertTrue(item.isEmpty(), "the item is used up");
        again.discard();
        h.succeed();
    }

    /** A copy of an item whose creature is already out is refused: one id, one creature. */
    static void noDuplicate(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        ItemStack stack = new ItemStack(Companions.ITEM.get());
        stack.set(Companions.DATA.get(), CompanionData.fresh());
        ItemStack copy = stack.copy();
        h.assertTrue(use(h, p, stack, FLOOR).consumesAction(), "the first places");
        h.assertFalse(use(h, p, copy, new BlockPos(1, 0, 1)).consumesAction(), "the copy is refused");
        h.assertValueEqual(copy.getCount(), 1, "the refused copy is kept");
        h.assertValueEqual(companions(h, 5).size(), 1, "companions out");
        companions(h, 5).forEach(CrystalCompanion::discard);
        h.succeed();
    }

    /** Another player can't pick it up, give it orders, or place the owner's item. */
    static void strangerRefused(GameTestHelper h) {
        floor(h, 5);
        FakePlayer owner = player(h), stranger = player(h);
        CrystalCompanion c = place(h, owner);
        stranger.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        stranger.setShiftKeyDown(true);
        c.mobInteract(stranger, InteractionHand.MAIN_HAND);
        h.assertFalse(c.isRemoved(), "a stranger can't pick it up");
        h.assertTrue(stranger.getInventory().getNonEquipmentItems().stream().noneMatch(s -> s.is(Companions.ITEM.get())), "the stranger got nothing");
        stranger.setShiftKeyDown(false);
        c.mobInteract(stranger, InteractionHand.MAIN_HAND);
        h.assertFalse(c.isOrderedToSit(), "a stranger can't make it sit");
        // the owner's item in a stranger's hand
        ItemStack item = c.toItem(c.getHealth());
        c.discard();
        h.assertFalse(use(h, stranger, item, FLOOR).consumesAction(), "a stranger can't place the owner's companion");
        h.assertValueEqual(item.getCount(), 1, "the item is kept");
        h.succeed();
    }

    static void limitPerPlayer(GameTestHelper h) {
        floor(h, 9);
        FakePlayer p = player(h);
        int limit = CompanionConfig.maxPerPlayer();
        if (limit <= 0 || limit > 8) {
            h.succeed(); // no limit, or one this box can't show
            return;
        }
        for (int i = 0; i < limit; i++)
            h.assertTrue(use(h, p, new ItemStack(Companions.ITEM.get()), new BlockPos(1 + i % 7, 0, 1 + i / 7 * 2)).consumesAction(), "companion " + (i + 1));
        ItemStack extra = new ItemStack(Companions.ITEM.get());
        h.assertFalse(use(h, p, extra, new BlockPos(7, 0, 7)).consumesAction(), "one more than the limit is refused");
        h.assertValueEqual(extra.getCount(), 1, "the refused item is kept");
        // another player has their own limit
        h.assertTrue(use(h, player(h), new ItemStack(Companions.ITEM.get()), new BlockPos(7, 0, 7)).consumesAction(), "another player may place one");
        companions(h, 9).forEach(CrystalCompanion::discard);
        h.succeed();
    }

    /** Held under water by a glass lid for 150 ticks: its air never runs out and it takes no damage. */
    static void neverDrowns(GameTestHelper h) {
        floor(h, 5);
        for (int x = 0; x < 5; x++)
            for (int z = 0; z < 5; z++) {
                h.setBlock(new BlockPos(x, 1, z), Blocks.WATER);
                h.setBlock(new BlockPos(x, 2, z), Blocks.WATER);
                h.setBlock(new BlockPos(x, 3, z), Blocks.GLASS);
            }
        CrystalCompanion c = h.spawn(Companions.TYPE.get(), new BlockPos(2, 1, 2));
        float full = c.getHealth();
        h.runAfterDelay(150, () -> {
            h.assertTrue(c.isAlive(), "alive");
            h.assertTrue(c.isUnderWater(), "still under water");
            h.assertValueEqual(c.getAirSupply(), c.getMaxAirSupply(), "air");
            h.assertValueEqual(c.getHealth(), full, "health");
            c.discard();
            h.succeed();
        });
    }

    /** Until part 3's core: a death drops its item with the same id, and it never despawns. */
    static void deathDropsItem(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        UUID id = c.companionId();
        c.kill(h.getLevel());
        h.succeedWhen(() -> {
            List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, c.getBoundingBox().inflate(3),
                    e -> e.getItem().is(Companions.ITEM.get()));
            h.assertValueEqual(drops.size(), 1, "dropped items");
            CompanionData d = drops.get(0).getItem().get(Companions.DATA.get());
            h.assertTrue(d != null && d.id().equals(id), "the drop holds the same id");
            h.assertValueEqual(d.health(), 0F, "full health on the next place");
            h.assertValueEqual(drops.get(0).getAge(), -32768, "never despawns (unlimited lifetime)");
            drops.forEach(ItemEntity::discard);
        });
    }

    /** The item data survives a save: the game's codec, as an item in a chest or inventory is written. */
    static void dataRoundTrip(GameTestHelper h) {
        CompanionData d = new CompanionData(UUID.randomUUID(), 0, 12.5F, "Shardy", Optional.of(UUID.randomUUID()), "Owner", CompanionRules.Role.FIGHTER);
        ItemStack stack = new ItemStack(Companions.ITEM.get());
        stack.set(Companions.DATA.get(), d);
        var ops = h.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag tag = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
        ItemStack back = ItemStack.CODEC.parse(ops, tag).getOrThrow();
        h.assertValueEqual(back.get(Companions.DATA.get()), d, "data after a save");
        CompanionData fresh = CompanionData.fresh();
        h.assertValueEqual(CompanionData.CODEC.parse(NbtOps.INSTANCE, CompanionData.CODEC.encodeStart(NbtOps.INSTANCE, fresh).getOrThrow()).getOrThrow(), fresh, "a new item's data");
        h.succeed();
    }
}

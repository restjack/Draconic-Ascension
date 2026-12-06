package dev.restjack.draconicascension.injector;

import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.draconicevolution.blocks.machines.CraftingInjector;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingInjector;
import com.brandon3055.draconicevolution.init.DEContent;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * Injector Upgrade Kits (issue #6): the upgrade in place (facing, item, mode kept; the core relinks), wrong or same
 * tier refused, a crafting core refused, the kit used up (not in creative) and adventure mode.
 * <p>
 * The kit is used through {@code onItemUseFirst} with a {@link UseOnContext}, as the game calls it before the block's
 * own right-click. A fake player stands in for the player; the overlay messages and the sound are in-game checks.
 */
public final class InjectorKitGameTests {
    private InjectorKitGameTests() {}

    /** Kits by the tier they make: 1 Wyvern, 2 Draconic, 3 Chaotic. */
    static ItemStack kit(int tier, int count) {
        return new ItemStack(InjectorKits.KITS.get(tier - 1).get(), count);
    }

    static final List<Block> INJECTORS = List.of(DEContent.BASIC_CRAFTING_INJECTOR.get(), DEContent.WYVERN_CRAFTING_INJECTOR.get(),
            DEContent.AWAKENED_CRAFTING_INJECTOR.get(), DEContent.CHAOTIC_CRAFTING_INJECTOR.get());

    public static List<DAGameTests.Test> tests() {
        String s = DAGameTests.AIR_5x4x5;
        return List.of(
                new DAGameTests.Test("injector_kit_upgrades_in_place", s, 40, InjectorKitGameTests::upgradesInPlace),
                new DAGameTests.Test("injector_kit_refuses_wrong_tier", s, 40, InjectorKitGameTests::refusesWrongTier),
                new DAGameTests.Test("injector_kit_refuses_same_or_higher_tier", s, 40, InjectorKitGameTests::refusesSameTier),
                new DAGameTests.Test("injector_kit_used_up", s, 40, InjectorKitGameTests::usedUp),
                new DAGameTests.Test("injector_kit_waits_for_crafting_core", DAGameTests.AIR_9x5x9, 40, InjectorKitGameTests::waitsForCore),
                new DAGameTests.Test("injector_kit_adventure_mode_does_nothing", s, 40, InjectorKitGameTests::adventure));
    }

    // ------------------------------------------------------------------ tests

    /** Drake to Chaotic, one kit a step: facing, item and single-item mode kept every step, nothing dropped. */
    static void upgradesInPlace(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        place(h, pos, 0, Direction.NORTH);
        TileFusionCraftingInjector t = tile(h, pos);
        t.singleItem.set(true);
        t.setInjectorStack(new ItemStack(Items.DIAMOND));
        ServerPlayer p = player(h);
        for (int tier = 1; tier <= 3; tier++) {
            ItemStack kits = kit(tier, 2);
            h.assertValueEqual(use(h, p, pos, kits), InteractionResult.SUCCESS, "kit " + tier + " result");
            assertInjector(h, pos, tier, Direction.NORTH);
            TileFusionCraftingInjector now = tile(h, pos);
            h.assertTrue(now != t, "the old block entity was kept (it caches its tier)");
            h.assertValueEqual(now.getInjectorTier(), TechLevel.VALUES[tier], "the new tile's tier");
            h.assertTrue(now.getInjectorStack().is(Items.DIAMOND) && now.getInjectorStack().getCount() == 1, "item inside after kit " + tier);
            h.assertTrue(now.singleItem.get(), "single item mode after kit " + tier);
            h.assertValueEqual(kits.getCount(), 1, "kits left after kit " + tier);
            t = now;
        }
        // stack mode and a full stack carry over too (empty it first: DE drops an injector's item when it is replaced)
        t.setInjectorStack(ItemStack.EMPTY);
        place(h, pos, 0, Direction.EAST);
        t = tile(h, pos);
        t.singleItem.set(false);
        t.setInjectorStack(new ItemStack(Items.COBBLESTONE, 64));
        h.assertValueEqual(use(h, p, pos, kit(1, 1)), InteractionResult.SUCCESS, "stack mode kit result");
        assertInjector(h, pos, 1, Direction.EAST);
        h.assertFalse(tile(h, pos).singleItem.get(), "stack mode became single item");
        h.assertValueEqual(tile(h, pos).getInjectorStack().getCount(), 64, "stack inside after the kit");
        h.assertEntityNotPresent(EntityType.ITEM);
        h.succeed();
    }

    /** A kit only takes the tier just below it: Draconic and Chaotic kits on a Drake injector are refused. */
    static void refusesWrongTier(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        place(h, pos, 0, Direction.UP);
        tile(h, pos).setInjectorStack(new ItemStack(Items.DIAMOND));
        ServerPlayer p = player(h);
        for (int tier = 2; tier <= 3; tier++) {
            ItemStack kits = kit(tier, 1);
            h.assertValueEqual(use(h, p, pos, kits), InteractionResult.FAIL, "kit " + tier + " on a Drake injector");
            h.assertValueEqual(kits.getCount(), 1, "a refused kit was used up");
            assertInjector(h, pos, 0, Direction.UP);
        }
        h.assertTrue(tile(h, pos).getInjectorStack().is(Items.DIAMOND), "the item left a refused injector");
        h.assertTrue(p.getMainHandItem().getItem() instanceof InjectorKits.Kit, "a refused kit went into the injector");
        h.succeed();
    }

    /** A kit on an injector of its own tier, or higher, is refused. */
    static void refusesSameTier(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        ServerPlayer p = player(h);
        for (int have = 1; have <= 3; have++) {
            for (int tier = 1; tier <= have; tier++) {
                place(h, pos, have, Direction.SOUTH);
                ItemStack kits = kit(tier, 1);
                h.assertValueEqual(use(h, p, pos, kits), InteractionResult.FAIL, "kit " + tier + " on injector " + have);
                h.assertValueEqual(kits.getCount(), 1, "a refused kit was used up");
                assertInjector(h, pos, have, Direction.SOUTH);
                h.assertTrue(tile(h, pos).getInjectorStack().isEmpty(), "a refused kit went into the injector");
            }
        }
        h.succeed();
    }

    /** The last kit in a stack is used up and the hand is empty; in creative the kit stays. */
    static void usedUp(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        place(h, pos, 0, Direction.UP);
        ServerPlayer p = player(h);
        h.assertValueEqual(use(h, p, pos, kit(1, 1)), InteractionResult.SUCCESS, "kit result");
        h.assertTrue(p.getMainHandItem().isEmpty(), "the last kit was not used up");
        assertInjector(h, pos, 1, Direction.UP);

        ServerPlayer creative = player(h);
        creative.getAbilities().instabuild = true;
        ItemStack kits = kit(2, 1);
        h.assertValueEqual(use(h, creative, pos, kits), InteractionResult.SUCCESS, "creative kit result");
        h.assertValueEqual(kits.getCount(), 1, "creative used the kit up");
        assertInjector(h, pos, 2, Direction.UP);
        h.succeed();
    }

    /**
     * An injector whose core is crafting is refused (the craft is not cancelled, the item stays). When the core is
     * idle the kit works and the core lists the new injector at once.
     */
    static void waitsForCore(GameTestHelper h) {
        BlockPos corePos = new BlockPos(2, 1, 4), pos = new BlockPos(6, 1, 4); // 4 apart on X; DE needs more than 2
        h.setBlock(corePos, DEContent.CRAFTING_CORE.get());
        place(h, pos, 0, Direction.WEST); // faces the core
        tile(h, pos).setInjectorStack(new ItemStack(Items.DIAMOND));
        TileFusionCraftingCore core = h.getBlockEntity(corePos, TileFusionCraftingCore.class);
        core.updateInjectors();
        h.assertTrue(tile(h, pos).getCore() == core, "the injector is not linked to the core");

        ServerPlayer p = player(h);
        ItemStack kits = kit(1, 2);
        crafting(core).set(true); // the core's own tick would cancel a craft with no recipe, so check in this tick
        h.assertValueEqual(use(h, p, pos, kits), InteractionResult.FAIL, "kit on a crafting core's injector");
        h.assertValueEqual(kits.getCount(), 2, "a refused kit was used up");
        assertInjector(h, pos, 0, Direction.WEST);
        h.assertTrue(core.isCrafting(), "the kit cancelled the craft");
        h.assertTrue(tile(h, pos).getInjectorStack().is(Items.DIAMOND), "the item left a busy injector");

        crafting(core).set(false);
        h.assertValueEqual(use(h, p, pos, kits), InteractionResult.SUCCESS, "kit on an idle core's injector");
        assertInjector(h, pos, 1, Direction.WEST);
        TileFusionCraftingInjector now = tile(h, pos);
        h.assertTrue(core.getInjectors().contains(now), "the core did not relink the new injector");
        h.assertTrue(now.getCore() == core, "the new injector does not know its core");
        h.assertValueEqual(core.getMinimumTier(), TechLevel.WYVERN, "the core's injector tier");
        h.succeed();
    }

    /** In adventure mode (no building) the kit is a plain item: the injector is not changed by it. */
    static void adventure(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        place(h, pos, 0, Direction.UP);
        ServerPlayer p = player(h);
        p.getAbilities().mayBuild = false;
        ItemStack kits = kit(1, 1);
        h.assertValueEqual(use(h, p, pos, kits), InteractionResult.PASS, "kit in adventure mode");
        h.assertValueEqual(kits.getCount(), 1, "adventure mode used the kit up");
        assertInjector(h, pos, 0, Direction.UP);
        h.succeed();
    }

    // ------------------------------------------------------------------ helpers

    static ServerPlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-test-" + id.toString().substring(0, 8)));
    }

    static void place(GameTestHelper h, BlockPos pos, int tier, Direction facing) {
        h.setBlock(pos, INJECTORS.get(tier).defaultBlockState().setValue(CraftingInjector.FACING, facing));
    }

    static TileFusionCraftingInjector tile(GameTestHelper h, BlockPos pos) {
        return h.getBlockEntity(pos, TileFusionCraftingInjector.class);
    }

    static void assertInjector(GameTestHelper h, BlockPos pos, int tier, Direction facing) {
        var state = h.getBlockState(pos);
        h.assertTrue(state.is(INJECTORS.get(tier)), "expected injector tier " + tier + ", found " + state.getBlock());
        h.assertValueEqual(state.getValue(CraftingInjector.FACING), facing, "injector facing");
    }

    /** Right-click the block at {@code pos} (test-relative) with {@code kit} in the main hand. */
    static InteractionResult use(GameTestHelper h, ServerPlayer p, BlockPos pos, ItemStack kit) {
        p.setItemInHand(InteractionHand.MAIN_HAND, kit);
        BlockPos abs = h.absolutePos(pos);
        UseOnContext ctx = new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
        return kit.getItem().onItemUseFirst(kit, ctx);
    }

    /** DE's core keeps its crafting flag private; a real craft needs a recipe and power, so the test sets the flag. */
    static ManagedBool crafting(TileFusionCraftingCore core) {
        try {
            var f = TileFusionCraftingCore.class.getDeclaredField("crafting");
            f.setAccessible(true);
            return (ManagedBool) f.get(core);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("DE's fusion core has no crafting flag", e);
        }
    }
}

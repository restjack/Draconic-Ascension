package dev.restjack.draconicascension.ward;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * #662: the Ward Crystal's food store keeps the food that went in and gives back exactly that; it takes whole items
 * only; feeding eats whole items; a store saved as points before #662 turns once into cooked beef and dried kelp; food
 * with eat effects is refused, and such food already stored is kept, never fed, and dropped when broken.
 * #665: sneak + right-click with an empty hand asks first and resets only on a second click within 3 seconds.
 */
public final class WardFoodGameTests {
    private WardFoodGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("ward_food_back_as_put_in", DAGameTests.AIR_5x4x5, 40, WardFoodGameTests::backAsPutIn),
                new DAGameTests.Test("ward_food_effects_refused", DAGameTests.AIR_5x4x5, 20, WardFoodGameTests::effectFoodRefused),
                new DAGameTests.Test("ward_food_old_effect_food_kept", DAGameTests.AIR_5x4x5, 40, WardFoodGameTests::oldEffectFoodKept),
                new DAGameTests.Test("ward_food_whole_items_only", DAGameTests.AIR_5x4x5, 20, WardFoodGameTests::wholeItems),
                new DAGameTests.Test("ward_food_feeds_whole_items", DAGameTests.AIR_5x4x5, 20, WardFoodGameTests::feedsWhole),
                new DAGameTests.Test("ward_food_old_points_convert", DAGameTests.AIR_5x4x5, 20, WardFoodGameTests::oldPoints),
                new DAGameTests.Test("ward_reset_asks_first", DAGameTests.AIR_5x4x5, 200, WardFoodGameTests::resetAsksFirst));
    }

    private static final BlockPos AT = new BlockPos(2, 1, 2);

    private static WardCrystalTile place(GameTestHelper h, int tier) {
        h.setBlock(AT, WardCrystals.BLOCK_LIST.get(tier).get());
        return h.getBlockEntity(AT, WardCrystalTile.class);
    }

    private static FakePlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-w-" + id.toString().substring(0, 6)));
    }

    private static int dropped(GameTestHelper h, net.minecraft.world.item.Item item) {
        int n = 0;
        for (var e : h.getEntities(EntityType.ITEM)) if (e.getItem().is(item)) n += e.getItem().getCount();
        return n;
    }

    /** Carrots, a baked potato and a golden carrot go in; breaking the crystal drops those same items, nothing else. */
    static void backAsPutIn(GameTestHelper h) {
        WardCrystalTile w = place(h, 0);
        h.assertTrue(w.insertFood(new ItemStack(Items.CARROT, 2)).isEmpty(), "carrots taken");
        h.assertTrue(w.insertFood(new ItemStack(Items.BAKED_POTATO)).isEmpty(), "baked potato taken");
        h.assertTrue(w.insertFood(new ItemStack(Items.GOLDEN_CARROT)).isEmpty(), "golden carrot taken");
        h.assertTrue(w.insertFood(new ItemStack(Items.CARROT, 3)).isEmpty(), "more carrots");
        h.assertValueEqual(w.foodStacks().size(), 3, "the same food stacks together");
        h.assertValueEqual(w.foodPoints(), 5 * 3 + 5 + 6, "the points are the food's own worth");
        h.destroyBlock(AT);
        h.succeedWhen(() -> {
            h.assertValueEqual(dropped(h, Items.CARROT), 5, "the carrots come back");
            h.assertValueEqual(dropped(h, Items.BAKED_POTATO), 1, "the baked potato comes back");
            h.assertValueEqual(dropped(h, Items.GOLDEN_CARROT), 1, "the golden carrot comes back as itself");
            h.assertValueEqual(dropped(h, Items.COOKED_BEEF) + dropped(h, Items.DRIED_KELP), 0, "no beef or kelp made up");
        });
    }

    /** #662: food whose eating does more than hunger and saturation is refused by hand, hopper and pipe; plain food is taken. */
    static void effectFoodRefused(GameTestHelper h) {
        WardCrystalTile w = place(h, 0);
        for (var item : List.of(Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.CHORUS_FRUIT, Items.ROTTEN_FLESH, Items.SPIDER_EYE,
                Items.PUFFERFISH, Items.POISONOUS_POTATO, Items.CHICKEN)) {
            ItemStack st = new ItemStack(item);
            h.assertTrue(WardCrystalTile.hasEatEffects(st), item + " has eat effects");
            h.assertValueEqual(WardCrystalTile.foodValue(st), 0, item + " is worth nothing to the crystal");
            h.assertTrue(WardCrystalTile.refusedForEffects(st), item + " gets the effects refusal");
            h.assertValueEqual(w.insertFood(st).getCount(), 1, item + " refused");
            h.assertTrue(!w.foodInput.isValid(0, net.neoforged.neoforge.transfer.item.ItemResource.of(st)), item + " refused by a hopper or pipe");
        }
        for (var item : List.of(Items.SUSPICIOUS_STEW, Items.HONEY_BOTTLE, Items.MUSHROOM_STEW)) // bowl or bottle: the old rule
            h.assertValueEqual(w.insertFood(new ItemStack(item)).getCount(), 1, item + " refused");
        h.assertTrue(WardCrystalTile.hasEatEffects(new ItemStack(Items.HONEY_BOTTLE)), "honey clears poison: an eat effect");
        h.assertTrue(!WardCrystalTile.refusedForEffects(new ItemStack(Items.HONEY_BOTTLE)), "a bottle food keeps the bowl / bottle rule");
        for (var item : List.of(Items.BREAD, Items.COOKED_BEEF, Items.APPLE, Items.CARROT, Items.DRIED_KELP, Items.GOLDEN_CARROT, Items.COOKIE)) {
            h.assertTrue(!WardCrystalTile.hasEatEffects(new ItemStack(item)), item + " is plain food");
            h.assertTrue(w.insertFood(new ItemStack(item)).isEmpty(), item + " taken");
        }
        h.assertValueEqual(w.foodStacks().size(), 7, "only the plain food is stored");
        h.succeed();
    }

    /**
     * #662: effect food stored before this change is kept (never deleted), counts for no points, is never fed (its
     * effect is not lost silently), and drops as itself when the crystal is broken.
     */
    static void oldEffectFoodKept(GameTestHelper h) {
        WardCrystalTile w = place(h, 0);
        var ops = net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE, h.getLevel().registryAccess());
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        for (ItemStack s : List.of(new ItemStack(Items.GOLDEN_APPLE, 3), new ItemStack(Items.BREAD, 2), new ItemStack(Items.ROTTEN_FLESH, 4))) {
            CompoundTag e = new CompoundTag();
            e.store("item", ItemStack.CODEC, ops, s);
            list.add(e);
        }
        CompoundTag old = new CompoundTag();
        old.put("wc_food", list);
        w.readExtraNBT(old);
        h.assertValueEqual(w.foodStacks().size(), 3, "every stored stack kept");
        h.assertValueEqual(w.foodPoints(), 10, "only the bread counts");
        FakePlayer p = player(h);
        p.getFoodData().setFoodLevel(0);
        w.feed(p, new WardLife.Tuning(true, 0, true, 0, 640)); // free feeding, passed in: the global config is not touched
        h.assertValueEqual(p.getFoodData().getFoodLevel(), 10, "fed the 2 bread only");
        h.assertValueEqual(w.foodPoints(), 0, "no points left");
        List<ItemStack> s = w.foodStacks();
        h.assertTrue(s.size() == 2 && s.get(0).is(Items.GOLDEN_APPLE) && s.get(0).getCount() == 3 && s.get(1).is(Items.ROTTEN_FLESH) && s.get(1).getCount() == 4,
                "the golden apples and rotten flesh are still there: " + s);
        CompoundTag now = new CompoundTag();
        w.writeExtraNBT(now);
        h.assertValueEqual(now.getList("wc_food").map(net.minecraft.nbt.ListTag::size).orElse(0), 2, "and saved again");
        h.destroyBlock(AT);
        h.succeedWhen(() -> {
            h.assertValueEqual(dropped(h, Items.GOLDEN_APPLE), 3, "the golden apples come back");
            h.assertValueEqual(dropped(h, Items.ROTTEN_FLESH), 4, "the rotten flesh comes back");
        });
    }

    /** An almost-full store refuses an item worth more than the room left, instead of eating it for less. */
    static void wholeItems(GameTestHelper h) {
        WardCrystalTile w = place(h, 0);
        int cap = w.foodCapacity();
        ItemStack kelp = new ItemStack(Items.DRIED_KELP, 64);
        while (w.foodPoints() < cap - 3) {
            int before = w.foodPoints();
            ItemStack rest = w.insertFood(kelp.copyWithCount(Math.min(64, cap - 3 - w.foodPoints())));
            h.assertTrue(rest.isEmpty() && w.foodPoints() > before, "kelp fills the store");
        }
        h.assertValueEqual(w.foodPoints(), cap - 3, "3 points of room left");
        h.assertValueEqual(w.insertFood(new ItemStack(Items.COOKED_BEEF)).getCount(), 1, "a steak (8) does not fit in 3: refused");
        h.assertValueEqual(w.foodPoints(), cap - 3, "nothing taken");
        h.assertValueEqual(w.insertFood(new ItemStack(Items.DRIED_KELP, 5)).getCount(), 2, "3 of 5 kelp fit");
        h.assertValueEqual(w.foodPoints(), cap, "full");
        h.succeed();
    }

    /** A player at 10 food: the steak (8) is eaten whole, not the bread; at 18 nothing more fits and they heal, so it stops. */
    static void feedsWhole(GameTestHelper h) {
        WardCrystalTile w = place(h, 0);
        w.insertFood(new ItemStack(Items.BREAD, 2));
        w.insertFood(new ItemStack(Items.COOKED_BEEF));
        FakePlayer p = player(h);
        p.getFoodData().setFoodLevel(10);
        w.feed(p, new WardLife.Tuning(true, 0, true, 0, 640)); // free feeding, passed in: the global config is not touched
        h.assertValueEqual(p.getFoodData().getFoodLevel(), 18, "the steak eaten");
        h.assertValueEqual(w.foodPoints(), 10, "the 2 bread left");
        h.assertTrue(w.foodStacks().size() == 1 && w.foodStacks().get(0).is(Items.BREAD) && w.foodStacks().get(0).getCount() == 2, "2 bread in the store");
        p.getFoodData().setFoodLevel(12);
        w.feed(p, new WardLife.Tuning(true, 0, true, 0, 640));
        h.assertValueEqual(p.getFoodData().getFoodLevel(), 20, "8 missing: one bread (5), then the other below 18 (capped at 20)");
        h.assertValueEqual(w.foodPoints(), 0, "the store is empty");
        h.succeed();
    }

    /** A crystal saved as points (before #662): 21 points load as 2 cooked beef and 5 dried kelp, saved as items from then on. */
    static void oldPoints(GameTestHelper h) {
        WardCrystalTile w = place(h, 0);
        CompoundTag old = new CompoundTag();
        old.putInt("wc_foodp", 21);
        old.putFloat("wc_foodsat", 9.5F);
        w.readExtraNBT(old);
        h.assertValueEqual(w.foodPoints(), 21, "the same points");
        List<ItemStack> s = w.foodStacks();
        h.assertTrue(s.size() == 2 && s.get(0).is(Items.COOKED_BEEF) && s.get(0).getCount() == 2 && s.get(1).is(Items.DRIED_KELP) && s.get(1).getCount() == 5,
                "2 cooked beef and 5 dried kelp: " + s);
        CompoundTag now = new CompoundTag();
        w.writeExtraNBT(now);
        h.assertTrue(now.contains("wc_food") && !now.contains("wc_foodp"), "saved as items now");
        WardCrystalTile again = place(h, 1);
        again.readExtraNBT(now);
        h.assertValueEqual(again.foodPoints(), 21, "the items load back");
        h.assertValueEqual(again.foodStacks().size(), 2, "as the same stacks");
        h.succeed();
    }

    /** The first sneak-click only asks (settings kept); a second within 3 s resets; after the wait a click asks again. */
    static void resetAsksFirst(GameTestHelper h) {
        WardCrystalTile w = place(h, 3);
        FakePlayer p = player(h), other = player(h);
        CompoundTag own = new CompoundTag();
        own.putString("wc_owner", p.getUUID().toString());
        w.readExtraNBT(own);
        w.addOpts(WardLogic.OXYGEN);
        p.setShiftKeyDown(true);
        other.setShiftKeyDown(true);
        Runnable click = () -> w.onBlockUse(h.getBlockState(AT), p, InteractionHand.MAIN_HAND, null);
        h.startSequence()
                .thenExecute(() -> {
                    click.run();
                    h.assertTrue(WardLogic.has(w.opts(), WardLogic.OXYGEN), "the first sneak-click keeps the settings");
                })
                .thenIdle(WardCrystalTile.RESET_CONFIRM_TICKS + 2)
                .thenExecute(() -> {
                    click.run();
                    h.assertTrue(WardLogic.has(w.opts(), WardLogic.OXYGEN), "after the wait a click asks again");
                    w.resetArmed(other); // another player's click does not confirm this one's
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    click.run();
                    h.assertTrue(WardLogic.has(w.opts(), WardLogic.OXYGEN), "another player's click in between: asks again");
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    click.run();
                    h.assertTrue(!WardLogic.has(w.opts(), WardLogic.OXYGEN), "the second sneak-click within 3 s resets");
                })
                .thenSucceed();
    }
}

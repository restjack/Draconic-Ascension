package dev.restjack.draconicascension.disenchanter;

import com.brandon3055.brandonscore.lib.IRSSwitchable;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.enchanter.EnchanterRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * #499 step 1: the Disenchanter on the server. Each tier (Wyvern wears the item, Draconic leaves it, Chaotic also resets
 * the anvil repair cost), pick one and All, a datapack enchantment (the test pack's {@code dagametest:deep_pull}, which
 * no code names), curses kept and allowed, the deny list, over-max levels kept and allowed, energy and XP cost, item
 * input and output with Auto, and the Control stopping it (also with a signal that was there before the block).
 * <p>
 * Step 2: Split level (Wyvern, with wear), Drop level for XP (Chaotic, repair cost reset; and with Auto, as orbs at the
 * block), the book splitter with three enchantments (Draconic, a datapack one among them), a curse kept on a book, a
 * datapack enchantment split, a one-enchantment book split by level (Chaotic), an emptied book back as a plain book,
 * and the server's mode switches.
 * <p>
 * Step 3: the liquid XP cost from the block's tank and from a Rift Tank next to it, Drop level putting its XP back as
 * liquid (the rest to the player), the block's own filter (skip curses, keep Mending; Auto passes a kept-only item on),
 * the computer setters refused on a block no player owns, and Feed Enchanter teaching an Enchanter next to it.
 * <p>
 * #504: Store and Take XP by hand (the shared XP panel's request): store one level and all of it, take one level and all
 * of it, refused for a player who is not the owner or on their team, and Store stopping at the tank's room. Each runs on
 * a different cost type, as it works with every one.
 * <p>
 * Tests that need other rules set them on their own block ({@link DisenchanterTile#testTuning}), never in the shared
 * config (#484, GameTestSharedConfigTest).
 */
public final class DisenchanterGameTests {
    private DisenchanterGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("disenchanter_all_draconic", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::allDraconic),
                new DAGameTests.Test("disenchanter_one_wyvern", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::oneWyvern),
                new DAGameTests.Test("disenchanter_chaotic_repair_cost", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::chaotic),
                new DAGameTests.Test("disenchanter_datapack", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::datapack),
                new DAGameTests.Test("disenchanter_curses", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::curses),
                new DAGameTests.Test("disenchanter_deny_list", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::denyList),
                new DAGameTests.Test("disenchanter_over_max", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::overMax),
                new DAGameTests.Test("disenchanter_energy_cost", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::energyCost),
                new DAGameTests.Test("disenchanter_xp_cost", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::xpCost),
                new DAGameTests.Test("disenchanter_item_io", DAGameTests.AIR_5x4x5, 200, DisenchanterGameTests::itemIo),
                new DAGameTests.Test("disenchanter_control_stop", DAGameTests.AIR_5x4x5, 100, DisenchanterGameTests::controlStop),
                new DAGameTests.Test("disenchanter_signal_first", DAGameTests.AIR_5x4x5, 60, DisenchanterGameTests::signalFirst),
                new DAGameTests.Test("disenchanter_split_level", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::splitLevel),
                new DAGameTests.Test("disenchanter_drop_level", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::dropLevel),
                new DAGameTests.Test("disenchanter_drop_auto_orbs", DAGameTests.AIR_5x4x5, 200, DisenchanterGameTests::dropAutoOrbs),
                new DAGameTests.Test("disenchanter_book_splitter", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::bookSplitter),
                new DAGameTests.Test("disenchanter_book_curse", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::bookCurse),
                new DAGameTests.Test("disenchanter_split_datapack", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::splitDatapack),
                new DAGameTests.Test("disenchanter_split_book_chaotic", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::splitBookChaotic),
                new DAGameTests.Test("disenchanter_book_emptied", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::bookEmptied),
                new DAGameTests.Test("disenchanter_mode_switches", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::modeSwitches),
                new DAGameTests.Test("disenchanter_liquid_xp_cost", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::liquidCost),
                new DAGameTests.Test("disenchanter_liquid_xp_rift_tank", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::liquidTank),
                new DAGameTests.Test("disenchanter_drop_to_liquid", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::dropToLiquid),
                new DAGameTests.Test("disenchanter_block_filter", DAGameTests.AIR_5x4x5, 200, DisenchanterGameTests::blockFilter),
                new DAGameTests.Test("disenchanter_computer_owner", DAGameTests.AIR_5x4x5, 20, DisenchanterGameTests::computerOwner),
                new DAGameTests.Test("disenchanter_feeds_enchanter", DAGameTests.AIR_5x4x5, 100, DisenchanterGameTests::feedsEnchanter),
                new DAGameTests.Test("disenchanter_xp_store_some", DAGameTests.AIR_5x4x5, 20, DisenchanterGameTests::xpStoreSome),
                new DAGameTests.Test("disenchanter_xp_store_all", DAGameTests.AIR_5x4x5, 20, DisenchanterGameTests::xpStoreAll),
                new DAGameTests.Test("disenchanter_xp_take_some", DAGameTests.AIR_5x4x5, 20, DisenchanterGameTests::xpTakeSome),
                new DAGameTests.Test("disenchanter_xp_take_all", DAGameTests.AIR_5x4x5, 20, DisenchanterGameTests::xpTakeAll),
                new DAGameTests.Test("disenchanter_xp_not_owner", DAGameTests.AIR_5x4x5, 20, DisenchanterGameTests::xpNotOwner),
                new DAGameTests.Test("disenchanter_xp_store_capped", DAGameTests.AIR_5x4x5, 20, DisenchanterGameTests::xpStoreCapped),
                // #602: the Drake Disenchanter
                new DAGameTests.Test("disenchanter_drake_one_a_press", DAGameTests.AIR_5x4x5, 20, DisenchanterGameTests::drakeOneAPress),
                new DAGameTests.Test("disenchanter_drake_no_split", DAGameTests.AIR_5x4x5, 20, DisenchanterGameTests::drakeNoSplit),
                new DAGameTests.Test("disenchanter_drake_auto", DAGameTests.AIR_5x4x5, 300, DisenchanterGameTests::drakeAuto),
                new DAGameTests.Test("disenchanter_drake_no_power", DAGameTests.AIR_5x4x5, 20, DisenchanterGameTests::drakeNoPower),
                new DAGameTests.Test("disenchanter_drake_feeds_no_drake_enchanter", DAGameTests.AIR_5x4x5, 60, DisenchanterGameTests::drakeEnchanterNotFed),
                new DAGameTests.Test("disenchanter_old_ids_keep_tier", DAGameTests.AIR_5x4x5, 20, DisenchanterGameTests::oldIdsKeepTier),
                new DAGameTests.Test("disenchanter_drake_config", DAGameTests.AIR_5x4x5, 20, DisenchanterGameTests::drakeConfig));
    }

    static final BlockPos AT = new BlockPos(2, 1, 2);

    /** #602: a Drake Disenchanter on the default numbers (set on the block, never in the shared config), store full, 16 books. */
    static DisenchanterTile drake(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRAKE);
        t.testTuning = DisenchantLogic.Tuning.DEFAULT;
        t.energy.setCapacity(DisenchantLogic.buffer(t.testTuning, DisenchantLogic.DRAKE));
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        return t;
    }

    static int enchantCount(ItemStack s) {
        return s.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).size();
    }

    /** A Disenchanter of {@code tier} with a full store and 16 plain books. */
    static DisenchanterTile block(GameTestHelper h, int tier) {
        h.setBlock(AT, Disenchanters.BLOCK_LIST.get(tier).get().defaultBlockState());
        DisenchanterTile t = h.getBlockEntity(AT, DisenchanterTile.class);
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        t.items.setStackInSlot(DisenchanterTile.SLOT_BOOKS, new ItemStack(Items.BOOK, 16));
        return t;
    }

    static FakePlayer player(GameTestHelper h, int levels) {
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-dis-" + id.toString().substring(0, 6)));
        p.setExperienceLevels(levels);
        return p;
    }

    static Holder<Enchantment> ench(GameTestHelper h, ResourceKey<Enchantment> key) {
        return h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    static Holder<Enchantment> ench(GameTestHelper h, String id) {
        Holder<Enchantment> e = EnchanterRules.byId(h.getLevel().registryAccess(), id);
        if (e == null) throw new IllegalStateException("no enchantment " + id);
        return e;
    }

    /** A diamond sword with these enchantments (holder, level, holder, level, ...), set straight on the component. */
    static ItemStack sword(Object... pairs) {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            @SuppressWarnings("unchecked") Holder<Enchantment> e = (Holder<Enchantment>) pairs[i];
            m.set(e, (Integer) pairs[i + 1]);
        }
        s.set(DataComponents.ENCHANTMENTS, m.toImmutable());
        return s;
    }

    static ItemStack in(DisenchanterTile t) {
        return t.items.getStackInSlot(DisenchanterTile.SLOT_IN);
    }

    /** The enchanted books in the book outputs. */
    static List<ItemStack> books(DisenchanterTile t) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < DisenchanterTile.BOOK_OUTS; i++) {
            ItemStack s = t.items.getStackInSlot(DisenchanterTile.SLOT_BOOK_OUT + i);
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    /** The level of {@code e} stored on one of the output books with only that enchantment, or 0. */
    static int bookLevel(DisenchanterTile t, Holder<Enchantment> e) {
        for (ItemStack b : books(t)) {
            ItemEnchantments st = b.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
            if (b.is(Items.ENCHANTED_BOOK) && st.size() == 1 && st.getLevel(e) > 0) return st.getLevel(e);
        }
        return 0;
    }

    static int level(ItemStack s, Holder<Enchantment> e) {
        return s.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(e);
    }

    static void ok(GameTestHelper h, String refusal, String what) {
        h.assertTrue(refusal == null, what + ": refused (" + refusal + ")");
    }

    /**
     * Draconic, All: Sharpness V and Unbreaking III come off onto two books (one each, at their levels), two plain books
     * used, the energy taken is the cost (5 x 1 + 3 x 2 points), the sword keeps its damage and its repair cost.
     */
    static void allDraconic(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        var sharp = ench(h, Enchantments.SHARPNESS);
        var unb = ench(h, Enchantments.UNBREAKING);
        ItemStack s = sword(sharp, 5, unb, 3);
        s.setDamageValue(10);
        s.set(DataComponents.REPAIR_COST, 7);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, s);
        long start = t.energy.getOPStored();
        long cost = DisenchantLogic.cost(t.tuning(), List.of(DisenchanterTile.ench(sharp, 5), DisenchanterTile.ench(unb, 3))).op();
        h.assertValueEqual(cost, t.tuning().opPerPoint() * 11, "11 points");
        ok(h, t.pull(player(h, 0)), "pull all");
        ItemStack after = in(t);
        h.assertTrue(after.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty(), "no enchantments left");
        h.assertValueEqual(after.getDamageValue(), 10, "Draconic: the damage is left as it was");
        h.assertValueEqual(after.get(DataComponents.REPAIR_COST), 7, "Draconic: the repair cost is left as it was");
        h.assertValueEqual(books(t).size(), 2, "two books");
        h.assertValueEqual(bookLevel(t, sharp), 5, "a Sharpness V book");
        h.assertValueEqual(bookLevel(t, unb), 3, "an Unbreaking III book");
        h.assertValueEqual(t.books(), 14, "two plain books used");
        h.assertValueEqual(start - t.energy.getOPStored(), cost, "energy taken = the cost");
        h.succeed();
    }

    /** Wyvern, one picked: only Sharpness comes off; Unbreaking stays; the sword takes a tenth of its durability as wear. */
    static void oneWyvern(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.WYVERN);
        var sharp = ench(h, Enchantments.SHARPNESS);
        var unb = ench(h, Enchantments.UNBREAKING);
        FakePlayer p = player(h, 0);
        ok(h, t.setTarget(p, "minecraft:sharpness"), "pick Sharpness");
        ItemStack s = sword(sharp, 4, unb, 2);
        int max = s.getMaxDamage();
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, s);
        ok(h, t.pull(p), "pull one");
        ItemStack after = in(t);
        h.assertValueEqual(level(after, sharp), 0, "Sharpness pulled");
        h.assertValueEqual(level(after, unb), 2, "Unbreaking stays");
        h.assertValueEqual(bookLevel(t, sharp), 4, "a Sharpness IV book");
        h.assertValueEqual(books(t).size(), 1, "one book");
        h.assertValueEqual(after.getDamageValue(), (int) Math.ceil(max * t.tuning().wyvernDamage()), "Wyvern: a tenth of the durability worn");
        h.assertValueEqual(t.pull(p), "not_on_item", "a second pull: the item has no Sharpness now");
        h.succeed();
    }

    /** Chaotic: the item keeps its damage and its repair cost goes back to 0. */
    static void chaotic(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.CHAOTIC);
        var sharp = ench(h, Enchantments.SHARPNESS);
        ItemStack s = sword(sharp, 3);
        s.setDamageValue(25);
        s.set(DataComponents.REPAIR_COST, 15);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, s);
        ok(h, t.pull(player(h, 0)), "pull");
        h.assertValueEqual(in(t).getDamageValue(), 25, "Chaotic: no wear");
        h.assertValueEqual(in(t).getOrDefault(DataComponents.REPAIR_COST, -1), 0, "Chaotic: the repair cost is reset");
        h.assertValueEqual(bookLevel(t, sharp), 3, "a Sharpness III book");
        h.succeed();
    }

    /** A datapack enchantment (the test pack's, which no code knows) is pulled like any other, at its anvil cost. */
    static void datapack(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        var deep = ench(h, "dagametest:deep_pull");
        ItemStack s = sword(deep, 2);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, s);
        long start = t.energy.getOPStored();
        ok(h, t.pull(player(h, 0)), "pull the datapack enchantment");
        h.assertValueEqual(bookLevel(t, deep), 2, "a Deep Pull II book");
        h.assertValueEqual(level(in(t), deep), 0, "gone from the sword");
        h.assertValueEqual(start - t.energy.getOPStored(), t.tuning().opPerPoint() * 2 * 4, "level 2 x anvil cost 4 points");
        h.succeed();
    }

    /** Curses stay on by default (All takes the rest); with curses allowed on this block they come off too. */
    static void curses(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        var sharp = ench(h, Enchantments.SHARPNESS);
        var vanish = ench(h, Enchantments.VANISHING_CURSE);
        FakePlayer p = player(h, 0);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 2, vanish, 1));
        ok(h, t.pull(p), "pull all, curse kept");
        h.assertValueEqual(level(in(t), vanish), 1, "the curse stays");
        h.assertValueEqual(bookLevel(t, sharp), 2, "Sharpness came off");
        h.assertValueEqual(bookLevel(t, vanish), 0, "no curse book");
        h.assertValueEqual(t.pull(p), "refused", "only the curse is left: refused");
        h.assertValueEqual(t.stateOf(in(t)), DisenchantLogic.State.REFUSED, "state: the server keeps it");
        t.testTuning = t.tuning().withFilters(true, List.of(), List.of(), false);
        ok(h, t.pull(p), "curses allowed on this block");
        h.assertValueEqual(level(in(t), vanish), 0, "the curse came off");
        h.assertValueEqual(bookLevel(t, vanish), 1, "a curse book");
        h.succeed();
    }

    /** The deny list keeps Sharpness on (All takes the rest; picking Sharpness alone is refused). */
    static void denyList(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.testTuning = DisenchanterConfig.tuning().withFilters(false, List.of(), List.of("minecraft:sharpness"), false);
        var sharp = ench(h, Enchantments.SHARPNESS);
        var unb = ench(h, Enchantments.UNBREAKING);
        FakePlayer p = player(h, 0);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 5, unb, 1));
        ok(h, t.setTarget(p, "minecraft:sharpness"), "pick Sharpness");
        h.assertValueEqual(t.pull(p), "refused", "Sharpness is on the deny list");
        h.assertValueEqual(books(t).size(), 0, "no book");
        ok(h, t.setTarget(p, DisenchantLogic.ALL), "pick All");
        ok(h, t.pull(p), "All");
        h.assertValueEqual(level(in(t), sharp), 5, "Sharpness stays");
        h.assertValueEqual(bookLevel(t, unb), 1, "Unbreaking came off");
        h.succeed();
    }

    /** Sharpness X (over the max of V) stays by default; allowed on this block it comes off at X. */
    static void overMax(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        var sharp = ench(h, Enchantments.SHARPNESS);
        FakePlayer p = player(h, 0);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 10));
        h.assertValueEqual(t.pull(p), "refused", "over the max: kept by default");
        h.assertValueEqual(level(in(t), sharp), 10, "still Sharpness X");
        t.testTuning = t.tuning().withFilters(false, List.of(), List.of(), true);
        ok(h, t.pull(p), "over-max allowed on this block");
        h.assertValueEqual(bookLevel(t, sharp), 10, "a Sharpness X book");
        h.succeed();
    }

    /** Energy cost: with too little stored nothing happens; with enough, the cost is taken. */
    static void energyCost(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        var sharp = ench(h, Enchantments.SHARPNESS);
        FakePlayer p = player(h, 30);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 5));
        long cost = t.tuning().opPerPoint() * 5;
        t.energy.modifyEnergyStored(cost - 1 - t.energy.getOPStored());
        h.assertValueEqual(t.pull(p), "no_power", "one short");
        h.assertValueEqual(level(in(t), sharp), 5, "nothing pulled");
        h.assertValueEqual(t.books(), 16, "no book used");
        t.energy.modifyEnergyStored(1);
        ok(h, t.pull(p), "now it can pay");
        h.assertValueEqual(t.energy.getOPStored(), 0L, "the whole cost taken");
        h.assertValueEqual(p.experienceLevel, 30, "energy cost: no XP taken");
        h.succeed();
    }

    /**
     * XP cost (on this block): the player who presses Pull pays the levels (5 points = 5 levels), the energy stays; a
     * player with too few levels is refused; with Auto on it waits for a player.
     */
    static void xpCost(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.testTuning = DisenchanterConfig.tuning().withCost(DisenchantLogic.CostType.XP);
        var sharp = ench(h, Enchantments.SHARPNESS);
        FakePlayer poor = player(h, 4);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 5));
        long energy = t.energy.getOPStored();
        h.assertValueEqual(t.pull(poor), "no_xp", "4 levels are too few");
        h.assertValueEqual(poor.experienceLevel, 4, "nothing taken");
        poor.setExperienceLevels(12);
        ok(h, t.pull(poor), "12 levels");
        h.assertValueEqual(poor.experienceLevel, 7, "5 levels taken");
        h.assertValueEqual(t.energy.getOPStored(), energy, "XP cost: no energy taken");
        h.assertValueEqual(bookLevel(t, sharp), 5, "the book");
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 1));
        t.auto.set(true);
        h.runAfterDelay(5, () -> {
            h.assertValueEqual(t.stateNow(), DisenchantLogic.State.NEEDS_PLAYER, "Auto with an XP cost waits");
            h.assertValueEqual(level(in(t), sharp), 1, "nothing pulled by Auto");
            h.succeed();
        });
    }

    /**
     * Item I/O: pipes put plain books into the book slot, an item only while Auto is on, nothing into the outputs. With
     * Auto on the sword is pulled and goes on to the output, a stick (nothing to pull) passes on, and pipes take the
     * sword and the books out.
     */
    static void itemIo(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.CHAOTIC);
        t.items.setStackInSlot(DisenchanterTile.SLOT_BOOKS, ItemStack.EMPTY);
        var sharp = ench(h, Enchantments.SHARPNESS);
        ItemStack s = sword(sharp, 3);
        try (var tx = Transaction.openRoot()) {
            h.assertValueEqual(t.automation.insert(ItemResource.of(new ItemStack(Items.BOOK)), 8, tx), 8, "plain books go in");
            h.assertValueEqual(t.automation.insert(ItemResource.of(s), 1, tx), 0, "no item while Auto is off");
            h.assertValueEqual(t.automation.insert(DisenchanterTile.SLOT_OUT, ItemResource.of(s), 1, tx), 0, "nothing into the output");
            tx.commit();
        }
        h.assertValueEqual(t.books(), 8, "into the book slot");
        t.auto.set(true);
        try (var tx = Transaction.openRoot()) {
            h.assertValueEqual(t.automation.insert(ItemResource.of(s), 1, tx), 1, "with Auto on the sword goes in");
            tx.commit();
        }
        h.succeedWhen(() -> {
            ItemStack out = t.items.getStackInSlot(DisenchanterTile.SLOT_OUT);
            h.assertTrue(out.is(Items.DIAMOND_SWORD), "the sword went on to the output");
            h.assertValueEqual(level(out, sharp), 0, "pulled");
            h.assertTrue(t.outPulled.get(), "the output says pulled");
            h.assertValueEqual(bookLevel(t, sharp), 3, "the book");
            h.assertTrue(in(t).isEmpty(), "the input is free");
            try (var tx = Transaction.openRoot()) {
                h.assertValueEqual(t.automation.extract(ItemResource.of(out), 1, tx), 1, "a pipe takes the sword");
                h.assertValueEqual(t.automation.extract(ItemResource.of(books(t).getFirst()), 1, tx), 1, "a pipe takes the book");
                h.assertValueEqual(t.automation.extract(ItemResource.of(new ItemStack(Items.BOOK)), 1, tx), 0, "not the plain books");
            }
        });
    }

    /**
     * The Control: "needs a signal" with none stops Pull and Auto (nothing pulled, nothing moved on); a redstone block
     * next to it lets Auto run.
     */
    static void controlStop(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        var sharp = ench(h, Enchantments.SHARPNESS);
        FakePlayer p = player(h, 0);
        t.setRSMode(IRSSwitchable.RSMode.ACTIVE_HIGH);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 2));
        long e = t.energy.getOPStored();
        h.runAfterDelay(3, () -> {
            h.assertValueEqual(t.pull(p), "off", "the Control stops a Pull");
            h.assertValueEqual(t.stateNow(), DisenchantLogic.State.OFF, "state off");
            h.assertTrue(DisenchantLogic.offLine(true, t.getRSMode().index).key().endsWith(".idle.needs_signal"),
                    "the line says the Control panel's words");
            t.auto.set(true);
            h.runAfterDelay(10, () -> {
                h.assertValueEqual(level(in(t), sharp), 2, "Auto stopped too");
                h.assertTrue(t.items.getStackInSlot(DisenchanterTile.SLOT_OUT).isEmpty(), "nothing moved on");
                h.assertValueEqual(t.energy.getOPStored(), e, "no energy used");
                h.setBlock(AT.west(), Blocks.REDSTONE_BLOCK);
                h.succeedWhen(() -> h.assertTrue(t.items.getStackInSlot(DisenchanterTile.SLOT_OUT).is(Items.DIAMOND_SWORD),
                        "with a signal Auto pulled and moved it on"));
            });
        });
    }

    /** #488: placed next to a redstone block that was already there, it reads the signal on its own (SignalRecheck). */
    static void signalFirst(GameTestHelper h) {
        h.setBlock(AT.west(), Blocks.REDSTONE_BLOCK);
        h.setBlock(AT, Disenchanters.BLOCK_LIST.get(DisenchantLogic.WYVERN).get().defaultBlockState());
        DisenchanterTile t = h.getBlockEntity(AT, DisenchanterTile.class);
        t.setRSMode(IRSSwitchable.RSMode.ACTIVE_LOW); // runs only without a signal
        h.succeedWhen(() -> h.assertFalse(t.isTileEnabled(), "it saw the signal and stopped"));
    }

    // ------------------------------------------------------------------ step 2: modes and books

    /** An enchanted book storing these enchantments (holder, level, ...). */
    static ItemStack book(Object... pairs) {
        ItemStack s = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            @SuppressWarnings("unchecked") Holder<Enchantment> e = (Holder<Enchantment>) pairs[i];
            m.set(e, (Integer) pairs[i + 1]);
        }
        s.set(DataComponents.STORED_ENCHANTMENTS, m.toImmutable());
        return s;
    }

    static int stored(ItemStack s, Holder<Enchantment> e) {
        return s.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(e);
    }

    static void mode(GameTestHelper h, DisenchanterTile t, FakePlayer p, DisenchantLogic.Mode m) {
        ok(h, t.setMode(p, m), "mode " + m.key());
        h.assertValueEqual(t.modeNow(), m, "the mode is set");
    }

    /**
     * Wyvern, Split level on Sharpness: the sword keeps Sharpness IV and Unbreaking III, a Sharpness I book comes out,
     * one plain book used, one level's points paid (1), and the Wyvern wear for one enchantment.
     */
    static void splitLevel(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.WYVERN);
        var sharp = ench(h, Enchantments.SHARPNESS);
        var unb = ench(h, Enchantments.UNBREAKING);
        FakePlayer p = player(h, 0);
        mode(h, t, p, DisenchantLogic.Mode.SPLIT);
        ok(h, t.setTarget(p, "minecraft:sharpness"), "pick Sharpness");
        ItemStack s = sword(sharp, 5, unb, 3);
        int max = s.getMaxDamage();
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, s);
        long start = t.energy.getOPStored();
        ok(h, t.pull(p), "split");
        h.assertValueEqual(level(in(t), sharp), 4, "Sharpness V became IV");
        h.assertValueEqual(level(in(t), unb), 3, "Unbreaking stays");
        h.assertValueEqual(bookLevel(t, sharp), 1, "a Sharpness I book");
        h.assertValueEqual(books(t).size(), 1, "one book");
        h.assertValueEqual(t.books(), 15, "one plain book used");
        h.assertValueEqual(start - t.energy.getOPStored(), t.tuning().opPerPoint(), "one level of Sharpness: 1 point");
        h.assertValueEqual(in(t).getDamageValue(), (int) Math.ceil(max * t.tuning().wyvernDamage()), "Wyvern wear in Split level too");
        h.succeed();
    }

    /**
     * Chaotic, Drop level, All: Sharpness V to IV and Unbreaking III to II, no book, no plain book used, no energy; the
     * player gets 5 XP a point of the dropped levels (5 + 6 points = 55 XP); the repair cost goes back to 0.
     */
    static void dropLevel(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.CHAOTIC);
        var sharp = ench(h, Enchantments.SHARPNESS);
        var unb = ench(h, Enchantments.UNBREAKING);
        FakePlayer p = player(h, 0);
        mode(h, t, p, DisenchantLogic.Mode.DROP);
        ItemStack s = sword(sharp, 5, unb, 3);
        s.set(DataComponents.REPAIR_COST, 9);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, s);
        long energy = t.energy.getOPStored();
        int xpBefore = p.totalExperience;
        ok(h, t.pull(p), "drop");
        h.assertValueEqual(level(in(t), sharp), 4, "Sharpness IV");
        h.assertValueEqual(level(in(t), unb), 2, "Unbreaking II");
        h.assertValueEqual(books(t).size(), 0, "no book");
        h.assertValueEqual(t.books(), 16, "no plain book used");
        h.assertValueEqual(t.energy.getOPStored(), energy, "Drop level is free");
        h.assertValueEqual(p.totalExperience - xpBefore, (int) Math.round(t.tuning().dropXp() * 11), "XP back: 5 a point, 11 points");
        h.assertValueEqual(in(t).getOrDefault(DataComponents.REPAIR_COST, -1), 0, "Chaotic: the repair cost is reset");
        h.succeed();
    }

    /**
     * Drop level with Auto and an XP cost (on this block): Drop costs nothing, so Auto runs without a player; Unbreaking
     * II goes in two steps, the XP comes out as orbs at the block, and the bare sword moves on to the output.
     */
    static void dropAutoOrbs(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.testTuning = DisenchanterConfig.tuning().withCost(DisenchantLogic.CostType.XP);
        var unb = ench(h, Enchantments.UNBREAKING);
        mode(h, t, player(h, 0), DisenchantLogic.Mode.DROP);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(unb, 2));
        t.auto.set(true);
        BlockPos abs = h.absolutePos(AT);
        h.succeedWhen(() -> {
            ItemStack out = t.items.getStackInSlot(DisenchanterTile.SLOT_OUT);
            h.assertTrue(out.is(Items.DIAMOND_SWORD), "the sword moved on");
            h.assertValueEqual(level(out, unb), 0, "both levels dropped");
            h.assertValueEqual(books(t).size(), 0, "no books");
            h.assertTrue(!h.getLevel().getEntitiesOfClass(ExperienceOrb.class, new AABB(abs).inflate(3)).isEmpty(), "XP orbs at the block");
        });
    }

    /**
     * Draconic, Pull on an enchanted book with three enchantments (a datapack one too): three single-enchantment books
     * at their levels; the emptied book comes back as a plain book (16 - 3 + 1); the cost is the three's points.
     */
    static void bookSplitter(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        var sharp = ench(h, Enchantments.SHARPNESS);
        var unb = ench(h, Enchantments.UNBREAKING);
        var deep = ench(h, "dagametest:deep_pull");
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, book(sharp, 5, unb, 3, deep, 2));
        long start = t.energy.getOPStored();
        ok(h, t.pull(player(h, 0)), "split the book");
        List<ItemStack> out = books(t);
        h.assertValueEqual(out.size(), 3, "three books");
        for (ItemStack b : out)
            h.assertValueEqual(b.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).size(), 1, "one enchantment each");
        h.assertValueEqual(bookLevel(t, sharp), 5, "Sharpness V");
        h.assertValueEqual(bookLevel(t, unb), 3, "Unbreaking III");
        h.assertValueEqual(bookLevel(t, deep), 2, "Deep Pull II");
        h.assertTrue(in(t).isEmpty(), "the source book is used up");
        h.assertValueEqual(t.books(), 14, "three plain books used, the emptied one back");
        h.assertValueEqual(start - t.energy.getOPStored(), t.tuning().opPerPoint() * (5 + 6 + 8), "5 + 6 + 8 points");
        h.succeed();
    }

    /**
     * A book with Sharpness III and Curse of Vanishing: Pull takes Sharpness and leaves the curse on the book; a second
     * Pull says the book holds one enchantment; Split level on the curse is refused (curses stay by default).
     */
    static void bookCurse(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        var sharp = ench(h, Enchantments.SHARPNESS);
        var vanish = ench(h, Enchantments.VANISHING_CURSE);
        FakePlayer p = player(h, 0);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, book(sharp, 3, vanish, 1));
        ok(h, t.pull(p), "split the book");
        h.assertValueEqual(bookLevel(t, sharp), 3, "a Sharpness III book");
        h.assertValueEqual(bookLevel(t, vanish), 0, "no curse book");
        h.assertTrue(in(t).is(Items.ENCHANTED_BOOK), "the source book stays");
        h.assertValueEqual(stored(in(t), vanish), 1, "with the curse on it");
        h.assertValueEqual(stored(in(t), sharp), 0, "and nothing else");
        h.assertValueEqual(t.pull(p), "single", "one enchantment left: nothing to split");
        h.assertValueEqual(t.stateOf(in(t)), DisenchantLogic.State.SINGLE, "state: single");
        mode(h, t, p, DisenchantLogic.Mode.SPLIT);
        ok(h, t.setTarget(p, "minecraft:vanishing_curse"), "pick the curse");
        h.assertValueEqual(t.pull(p), "refused", "Split level on a curse: refused");
        h.assertValueEqual(stored(in(t), vanish), 1, "the curse stays");
        h.succeed();
    }

    /** A datapack enchantment split by level: Deep Pull III becomes II on the sword plus a Deep Pull I book, at 4 points. */
    static void splitDatapack(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        var deep = ench(h, "dagametest:deep_pull");
        FakePlayer p = player(h, 0);
        mode(h, t, p, DisenchantLogic.Mode.SPLIT);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(deep, 3));
        long start = t.energy.getOPStored();
        ok(h, t.pull(p), "split the datapack enchantment");
        h.assertValueEqual(level(in(t), deep), 2, "Deep Pull II left");
        h.assertValueEqual(bookLevel(t, deep), 1, "a Deep Pull I book");
        h.assertValueEqual(start - t.energy.getOPStored(), t.tuning().opPerPoint() * 4, "one level x anvil cost 4");
        ok(h, t.pull(p), "again");
        h.assertValueEqual(level(in(t), deep), 1, "Deep Pull I left");
        h.assertValueEqual(t.pull(p), "min_level", "level I: nothing to split off");
        h.assertValueEqual(t.stateOf(in(t)), DisenchantLogic.State.MIN_LEVEL, "state: use Pull");
        h.succeed();
    }

    /** Chaotic, Split level on a one-enchantment book: the book keeps Sharpness III, a Sharpness I book comes out, its repair cost resets. */
    static void splitBookChaotic(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.CHAOTIC);
        var sharp = ench(h, Enchantments.SHARPNESS);
        FakePlayer p = player(h, 0);
        mode(h, t, p, DisenchantLogic.Mode.SPLIT);
        ItemStack b = book(sharp, 4);
        b.set(DataComponents.REPAIR_COST, 3);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, b);
        ok(h, t.pull(p), "split a level off the book");
        h.assertValueEqual(stored(in(t), sharp), 3, "the book keeps Sharpness III");
        h.assertValueEqual(bookLevel(t, sharp), 1, "a Sharpness I book");
        h.assertValueEqual(in(t).getOrDefault(DataComponents.REPAIR_COST, -1), 0, "Chaotic: the book's repair cost is reset");
        h.succeed();
    }

    /**
     * Drop level on a Mending I book: nothing is left, so it turns back into a plain book in the book slot. With the book
     * slot full the plain book stays in the item slot instead.
     */
    static void bookEmptied(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        var mending = ench(h, Enchantments.MENDING);
        FakePlayer p = player(h, 0);
        mode(h, t, p, DisenchantLogic.Mode.DROP);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, book(mending, 1));
        int xp = p.totalExperience;
        ok(h, t.pull(p), "drop the last level");
        h.assertTrue(in(t).isEmpty(), "the item slot is free");
        h.assertValueEqual(t.books(), 17, "back as a plain book");
        h.assertValueEqual(p.totalExperience - xp, (int) Math.round(t.tuning().dropXp() * mending.value().getAnvilCost()),
                "Mending I: its anvil cost in points");
        t.items.setStackInSlot(DisenchanterTile.SLOT_BOOKS, new ItemStack(Items.BOOK, 64));
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, book(mending, 1));
        ok(h, t.pull(p), "again, the book slot full");
        h.assertTrue(in(t).is(Items.BOOK), "the plain book stays in the item slot");
        h.succeed();
    }

    /** The server's switches (on this block): Split and Drop off are refused, books off refuses a book in Pull too. */
    static void modeSwitches(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.testTuning = DisenchanterConfig.tuning().withModes(false, false, false);
        var sharp = ench(h, Enchantments.SHARPNESS);
        var unb = ench(h, Enchantments.UNBREAKING);
        FakePlayer p = player(h, 0);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 5));
        mode(h, t, p, DisenchantLogic.Mode.SPLIT);
        h.assertValueEqual(t.pull(p), "mode_off", "Split level off");
        mode(h, t, p, DisenchantLogic.Mode.DROP);
        h.assertValueEqual(t.pull(p), "mode_off", "Drop level off");
        h.assertValueEqual(t.stateOf(in(t)), DisenchantLogic.State.MODE_OFF, "state: mode off");
        h.assertValueEqual(level(in(t), sharp), 5, "nothing changed");
        mode(h, t, p, DisenchantLogic.Mode.PULL);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, book(sharp, 5, unb, 3));
        h.assertValueEqual(t.pull(p), "books_off", "books off");
        h.assertValueEqual(books(t).size(), 0, "no books made");
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 5));
        ok(h, t.pull(p), "Pull on an item still works");
        h.succeed();
    }

    // ------------------------------------------------------------------ step 3

    /**
     * Liquid XP cost (on this block): Sharpness V is 5 points, 5 levels, 55 XP from level 0; it comes from the block's
     * tank, no energy and no player XP. With 10 XP left the next pull is refused and the state says so.
     */
    static void liquidCost(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.testTuning = DisenchanterConfig.tuning().withCost(DisenchantLogic.CostType.LIQUID_XP);
        var sharp = ench(h, Enchantments.SHARPNESS);
        FakePlayer p = player(h, 30);
        t.xp.set(100);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 5));
        long energy = t.energy.getOPStored();
        ok(h, t.pull(p), "pull with liquid XP");
        h.assertValueEqual(bookLevel(t, sharp), 5, "a Sharpness V book");
        h.assertValueEqual(t.xp.get(), 100L - 55L, "55 XP (5 levels from 0) from the tank");
        h.assertValueEqual(t.energy.getOPStored(), energy, "no energy taken");
        h.assertValueEqual(p.experienceLevel, 30, "no player XP taken");
        t.xp.set(10);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 5));
        h.assertValueEqual(t.stateOf(in(t)), DisenchantLogic.State.NO_LIQUID, "state: not enough liquid XP");
        h.assertValueEqual(t.pull(p), "no_liquid", "refused");
        h.assertValueEqual(t.xp.get(), 10L, "nothing taken");
        h.assertValueEqual(level(in(t), sharp), 5, "the sword keeps Sharpness V");
        h.succeed();
    }

    /**
     * Liquid XP from a Rift Tank next to it: its own tank holds 20, the tank's channel 1,000 on a side set Both. The pull
     * takes the 20 first and 35 from the channel. A side set In gives nothing.
     */
    static void liquidTank(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.testTuning = DisenchanterConfig.tuning().withCost(DisenchantLogic.CostType.LIQUID_XP);
        BlockPos at = AT.east();
        h.setBlock(at, dev.restjack.draconicascension.tank.Tanks.block(0));
        var tank = h.getBlockEntity(at, dev.restjack.draconicascension.tank.TankTile.class);
        tank.keyForTest(net.minecraft.world.item.DyeColor.PURPLE.getId(), net.minecraft.world.item.DyeColor.ORANGE.getId(),
                net.minecraft.world.item.DyeColor.LIME.getId());
        tank.sideForTest(net.minecraft.core.Direction.WEST, dev.restjack.draconicascension.tank.TankLogic.IN);
        var sharp = ench(h, Enchantments.SHARPNESS);
        FakePlayer p = player(h, 0);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    var ch = tank.channel();
                    h.assertTrue(ch != null, "the tank is linked");
                    ch.xp = 1_000;
                    t.xp.set(20);
                    t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 5));
                    h.assertValueEqual(t.liquidReach(), 20L, "an In side gives no XP");
                    h.assertValueEqual(t.pull(p), "no_liquid", "not enough without the tank");
                    tank.sideForTest(net.minecraft.core.Direction.WEST, dev.restjack.draconicascension.tank.TankLogic.BOTH);
                    h.assertValueEqual(t.liquidReach(), 1_020L, "its tank and the Rift Tank");
                    ok(h, t.pull(p), "pull with the tank's XP");
                    h.assertValueEqual(t.xp.get(), 0L, "its own XP first");
                    h.assertValueEqual(ch.xp, 1_000L - 35L, "the rest from the channel");
                    h.assertValueEqual(bookLevel(t, sharp), 5, "a Sharpness V book");
                })
                .thenSucceed();
    }

    /**
     * Drop level with the liquid XP cost and a 30 XP tank: Sharpness V to IV and Unbreaking III to II give 55 XP; 30 go
     * into the tank as liquid, the other 25 to the player who pressed.
     */
    static void dropToLiquid(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.testTuning = DisenchanterConfig.tuning().withCost(DisenchantLogic.CostType.LIQUID_XP).withXpTank(30);
        var sharp = ench(h, Enchantments.SHARPNESS);
        var unb = ench(h, Enchantments.UNBREAKING);
        FakePlayer p = player(h, 0);
        mode(h, t, p, DisenchantLogic.Mode.DROP);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 5, unb, 3));
        int before = p.totalExperience;
        ok(h, t.pull(p), "drop");
        h.assertValueEqual(level(in(t), sharp), 4, "Sharpness IV");
        h.assertValueEqual(t.xp.get(), 30L, "the tank is filled first");
        h.assertValueEqual(p.totalExperience - before, (int) Math.round(t.tuning().dropXp() * 11) - 30, "the rest to the player");
        t.xp.set(0);
        t.testTuning = t.testTuning.withXpTank(1_000);
        ok(h, t.pull(p), "drop again, room for all");
        h.assertValueEqual(t.xp.get(), (long) Math.round(t.tuning().dropXp() * (4 + 4)), "IV to III and II to I: 8 points, all as liquid");
        h.succeed();
    }

    /**
     * The block's own filter: with curses allowed by the server (on this block), Skip curses still keeps Vanishing on, and
     * Mending on the keep list stays; All pulls only Sharpness. Picking Mending is refused. With Auto the sword, left
     * with only kept ones, moves on to the output.
     */
    static void blockFilter(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.testTuning = DisenchanterConfig.tuning().withFilters(true, List.of(), List.of(), false);
        var sharp = ench(h, Enchantments.SHARPNESS);
        var mending = ench(h, Enchantments.MENDING);
        var vanish = ench(h, Enchantments.VANISHING_CURSE);
        FakePlayer p = player(h, 0);
        ok(h, t.setFilter(p, new DisenchantLogic.Filter(true, List.of("minecraft:mending"))), "set the filter");
        h.assertTrue(DisenchantLogic.Filter.decode(t.filter.get()).listed("minecraft:mending"), "saved on the block");
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 5, mending, 1, vanish, 1));
        ok(h, t.pull(p), "pull all");
        h.assertValueEqual(books(t).size(), 1, "one book");
        h.assertValueEqual(bookLevel(t, sharp), 5, "Sharpness pulled");
        h.assertValueEqual(level(in(t), mending), 1, "Mending kept");
        h.assertValueEqual(level(in(t), vanish), 1, "the curse kept");
        ok(h, t.setTarget(p, "minecraft:mending"), "pick Mending");
        h.assertValueEqual(t.pull(p), "refused", "a kept one is refused");
        ok(h, t.setTarget(p, DisenchantLogic.ALL), "back to All");
        h.assertValueEqual(t.stateOf(in(t)), DisenchantLogic.State.REFUSED, "only kept ones left");
        t.auto.set(true);
        h.succeedWhen(() -> {
            ItemStack out = t.items.getStackInSlot(DisenchanterTile.SLOT_OUT);
            h.assertTrue(out.is(Items.DIAMOND_SWORD), "Auto moved the sword on");
            h.assertValueEqual(level(out, mending), 1, "with Mending");
            h.assertValueEqual(level(out, vanish), 1, "and the curse");
        });
    }

    /** Computers: every setter is refused on a block no player owns and changes nothing; once owned they work. */
    static void computerOwner(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        String no = dev.restjack.draconicascension.compat.ComputerAccess.NO_OWNER;
        h.assertValueEqual(t.computerMode("split"), no, "mode: no owner");
        h.assertValueEqual(t.computerTarget("minecraft:sharpness"), no, "target: no owner");
        h.assertValueEqual(t.computerAuto(true), no, "auto: no owner");
        h.assertValueEqual(t.computerFilter(true, List.of("minecraft:mending")), no, "filter: no owner");
        h.assertValueEqual(t.computerRedstone("always_off"), no, "redstone: no owner");
        h.assertValueEqual(t.modeNow(), DisenchantLogic.Mode.PULL, "mode kept");
        h.assertValueEqual(t.target.get(), DisenchantLogic.ALL, "target kept");
        h.assertFalse(t.auto.get(), "Auto kept");
        h.assertTrue(t.filterNow().empty(), "filter kept");
        h.assertValueEqual(t.getRSMode(), IRSSwitchable.RSMode.ALWAYS_ACTIVE, "redstone kept");

        t.owner.placed(player(h, 0));
        h.assertTrue(t.computerMode("split") == null, "owned: mode set");
        h.assertValueEqual(t.modeNow(), DisenchantLogic.Mode.SPLIT, "Split level");
        h.assertTrue(t.computerMode("sideways") != null, "an unknown mode is refused");
        h.assertValueEqual(t.modeNow(), DisenchantLogic.Mode.SPLIT, "and changes nothing");
        h.assertTrue(t.computerTarget("minecraft:sharpness") == null, "owned: target set");
        h.assertValueEqual(t.target.get(), "minecraft:sharpness", "target");
        h.assertTrue(t.computerAuto(true) == null && t.auto.get(), "owned: Auto on");
        h.assertTrue(t.computerFilter(true, List.of("minecraft:mending")) == null, "owned: filter set");
        h.assertTrue(t.filterNow().skipCurses() && t.filterNow().listed("minecraft:mending"), "filter");
        h.assertTrue(t.computerRedstone("always_off") == null, "owned: redstone set");
        h.assertValueEqual(t.getRSMode(), IRSSwitchable.RSMode.NEVER_ACTIVE, "always_off");
        h.succeed();
    }

    /**
     * Feed Enchanter: a Draconic Enchanter next to it, both owned by one player. A pulled Mending book goes into the
     * Enchanter's library and leaves the output; a curse book (curses allowed on this block) teaches nothing and stays.
     */
    static void feedsEnchanter(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.testTuning = DisenchanterConfig.tuning().withFilters(true, List.of(), List.of(), false);
        BlockPos at = AT.north();
        h.setBlock(at, dev.restjack.draconicascension.enchanter.Enchanters.BLOCK_LIST.get(1).get());
        var e = h.getBlockEntity(at, dev.restjack.draconicascension.enchanter.EnchanterTile.class);
        FakePlayer p = player(h, 0);
        e.owner.placed(p);
        var mending = ench(h, Enchantments.MENDING);
        var vanish = ench(h, Enchantments.VANISHING_CURSE);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(mending, 1, vanish, 1));
        ok(h, t.pull(p), "pull all"); // claims the Disenchanter for p
        h.assertValueEqual(books(t).size(), 2, "two books");
        h.assertValueEqual(e.library().level("minecraft:mending"), 0, "nothing learned while Feed Enchanter is off");
        ok(h, t.setFeed(p, true), "Feed Enchanter on");
        h.succeedWhen(() -> {
            h.assertValueEqual(e.library().level("minecraft:mending"), 1, "the Enchanter learned Mending");
            h.assertValueEqual(bookLevel(t, mending), 0, "the Mending book was used");
            h.assertValueEqual(bookLevel(t, vanish), 1, "the curse book stays for pipes");
        });
    }

    // ------------------------------------------------------------------ #504: Store and Take by hand

    static long points(FakePlayer p) {
        return dev.restjack.draconicascension.ui.XpMath.playerPoints(p.experienceLevel, p.experienceProgress);
    }

    /** Store 1 level (energy cost): level 10 to 9, the 25 points of that level into the tank (and claims the block). */
    static void xpStoreSome(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.testTuning = DisenchanterConfig.tuning().withCost(DisenchantLogic.CostType.ENERGY);
        FakePlayer p = player(h, 10);
        ok(h, t.xpRequest(p, dev.restjack.draconicascension.ui.XpMath.STORE, dev.restjack.draconicascension.ui.XpMath.CLICK_LEVELS), "store 1 level");
        h.assertValueEqual(p.experienceLevel, 9, "player down to level 9");
        h.assertValueEqual(t.xp.get(), 25L, "the tank holds level 9 to 10's 25 points");
        h.assertValueEqual(t.owner.get(), p.getUUID(), "the block is now the player's");
        h.succeed();
    }

    /** Store all of it (XP levels cost): level 10 is 160 points, all into the tank, the player at 0. */
    static void xpStoreAll(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.testTuning = DisenchanterConfig.tuning().withCost(DisenchantLogic.CostType.XP);
        FakePlayer p = player(h, 10);
        ok(h, t.xpRequest(p, dev.restjack.draconicascension.ui.XpMath.STORE, dev.restjack.draconicascension.ui.XpMath.ALL), "store all");
        h.assertValueEqual(t.xp.get(), 160L, "160 points (level 10) in the tank");
        h.assertValueEqual(points(p), 0L, "the player has none left");
        h.succeed();
    }

    /** Take 1 level (liquid XP cost): 7 points from 1,000 take the player from level 0 to 1. */
    static void xpTakeSome(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.testTuning = DisenchanterConfig.tuning().withCost(DisenchantLogic.CostType.LIQUID_XP);
        FakePlayer p = player(h, 0);
        t.xp.set(1_000);
        ok(h, t.xpRequest(p, dev.restjack.draconicascension.ui.XpMath.TAKE, dev.restjack.draconicascension.ui.XpMath.CLICK_LEVELS), "take 1 level");
        h.assertValueEqual(p.experienceLevel, 1, "player at level 1");
        h.assertValueEqual(t.xp.get(), 993L, "7 points taken from the tank");
        h.succeed();
    }

    /** Take all of it: the tank's 100 points go to the player and the tank is empty. */
    static void xpTakeAll(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.WYVERN);
        FakePlayer p = player(h, 0);
        t.xp.set(100);
        ok(h, t.xpRequest(p, dev.restjack.draconicascension.ui.XpMath.TAKE, dev.restjack.draconicascension.ui.XpMath.ALL), "take all");
        h.assertValueEqual(t.xp.get(), 0L, "the tank is empty");
        h.assertValueEqual(points(p), 100L, "the player got all 100 points");
        h.succeed();
    }

    /** Another player's block: Store and Take are refused and nothing moves either way. */
    static void xpNotOwner(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.owner.placed(player(h, 0));
        FakePlayer other = player(h, 10);
        t.xp.set(500);
        h.assertValueEqual(t.xpRequest(other, dev.restjack.draconicascension.ui.XpMath.STORE, dev.restjack.draconicascension.ui.XpMath.ALL), "locked", "store refused");
        h.assertValueEqual(t.xpRequest(other, dev.restjack.draconicascension.ui.XpMath.TAKE, dev.restjack.draconicascension.ui.XpMath.ALL), "locked", "take refused");
        h.assertValueEqual(t.xp.get(), 500L, "the tank kept its XP");
        h.assertValueEqual(other.experienceLevel, 10, "the player kept theirs");
        h.assertValueEqual(points(other), dev.restjack.draconicascension.ui.XpMath.totalXp(10), "and gained none");
        h.succeed();
    }

    /** Store all into a nearly full tank (50 points on this block, 20 in it): only the 30 that fit move. */
    static void xpStoreCapped(GameTestHelper h) {
        DisenchanterTile t = block(h, DisenchantLogic.DRACONIC);
        t.testTuning = DisenchanterConfig.tuning().withXpTank(50);
        FakePlayer p = player(h, 10);
        t.xp.set(20);
        ok(h, t.xpRequest(p, dev.restjack.draconicascension.ui.XpMath.STORE, dev.restjack.draconicascension.ui.XpMath.ALL), "store all");
        h.assertValueEqual(t.xp.get(), 50L, "the tank is full at 50");
        h.assertValueEqual(points(p), 160L - 30L, "only 30 points left the player");
        h.succeed();
    }

    // ------------------------------------------------------------------ #602: the Drake Disenchanter

    /**
     * #602: a Drake one with "All" (its "Next one") takes one enchantment a press: one book, the energy of that one only,
     * and a fifth of the durability worn each time. The second press takes the other; a third finds nothing.
     */
    static void drakeOneAPress(GameTestHelper h) {
        DisenchanterTile t = drake(h);
        h.assertValueEqual(t.tier(), DisenchantLogic.DRAKE, "a Drake Disenchanter");
        h.assertValueEqual(t.target.get(), DisenchantLogic.ALL, "a new block: All (Next one)");
        var sharp = ench(h, Enchantments.SHARPNESS);
        var unb = ench(h, Enchantments.UNBREAKING);
        FakePlayer p = player(h, 0);
        ItemStack s = sword(sharp, 4, unb, 2);
        int max = s.getMaxDamage(), wear = (int) Math.ceil(max * 0.2);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, s);
        DisenchantLogic.Plan plan = t.planFor(in(t));
        h.assertValueEqual(plan.pulled().size(), 1, "the plan takes one");
        long start = t.energy.getOPStored(), cost = DisenchantLogic.cost(t.tuning(), plan).op();
        ok(h, t.pull(p), "first press");
        h.assertValueEqual(books(t).size(), 1, "one book");
        h.assertValueEqual(enchantCount(in(t)), 1, "one enchantment left on the sword");
        h.assertValueEqual(start - t.energy.getOPStored(), cost, "energy taken = that one's cost");
        h.assertValueEqual(in(t).getDamageValue(), wear, "Drake: a fifth of the durability worn");
        h.assertValueEqual(t.books(), 15, "one plain book used");
        ok(h, t.pull(p), "second press");
        h.assertValueEqual(books(t).size(), 2, "two books now");
        h.assertValueEqual(enchantCount(in(t)), 0, "nothing left");
        h.assertValueEqual(bookLevel(t, sharp), 4, "a Sharpness IV book");
        h.assertValueEqual(bookLevel(t, unb), 2, "an Unbreaking II book");
        h.assertValueEqual(in(t).getDamageValue(), 2 * wear, "worn twice");
        h.assertValueEqual(t.pull(p), "nothing", "a third press: nothing on it");
        h.succeed();
    }

    /** #602: the Drake one has no Split level: refused, its state says so, nothing taken; Drop level still works (one a press). */
    static void drakeNoSplit(GameTestHelper h) {
        DisenchanterTile t = drake(h);
        var sharp = ench(h, Enchantments.SHARPNESS);
        var unb = ench(h, Enchantments.UNBREAKING);
        FakePlayer p = player(h, 0);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 4, unb, 2));
        ok(h, t.setMode(p, DisenchantLogic.Mode.SPLIT), "Split level can be picked (the state says why it waits)");
        h.assertValueEqual(t.stateOf(in(t)), DisenchantLogic.State.TIER_MODE_OFF, "the state: no Split level on this tier");
        long start = t.energy.getOPStored();
        h.assertValueEqual(t.pull(p), "tier_mode_off", "Split level refused");
        h.assertValueEqual(level(in(t), sharp), 4, "Sharpness untouched");
        h.assertValueEqual(books(t).size(), 0, "no book");
        h.assertValueEqual(t.energy.getOPStored(), start, "no energy taken");
        ok(h, t.setMode(p, DisenchantLogic.Mode.DROP), "Drop level");
        ok(h, t.pull(p), "Drop level works");
        h.assertValueEqual(level(in(t), sharp) + level(in(t), unb), 4 + 2 - 1, "one level of one enchantment dropped");
        h.succeed();
    }

    /** #602: Auto on a Drake one with power takes the sword's two enchantments one press at a time, then moves it on. */
    static void drakeAuto(GameTestHelper h) {
        DisenchanterTile t = drake(h);
        var sharp = ench(h, Enchantments.SHARPNESS);
        var unb = ench(h, Enchantments.UNBREAKING);
        long start = t.energy.getOPStored();
        long cost = DisenchantLogic.cost(t.tuning(), List.of(DisenchanterTile.ench(sharp, 3), DisenchanterTile.ench(unb, 1))).op();
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 3, unb, 1));
        t.auto.set(true);
        h.succeedWhen(() -> {
            ItemStack out = t.items.getStackInSlot(DisenchanterTile.SLOT_OUT);
            h.assertTrue(out.is(Items.DIAMOND_SWORD), "the sword went on to the output");
            h.assertValueEqual(enchantCount(out), 0, "both pulled");
            h.assertValueEqual(books(t).size(), 2, "two books");
            h.assertValueEqual(start - t.energy.getOPStored(), cost, "energy used: both pulls");
        });
    }

    /** #602: a Drake one with too little energy waits and takes nothing. */
    static void drakeNoPower(GameTestHelper h) {
        DisenchanterTile t = drake(h);
        t.energy.modifyEnergyStored(-t.energy.getOPStored());
        var sharp = ench(h, Enchantments.SHARPNESS);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(sharp, 2));
        h.assertValueEqual(t.stateOf(in(t)), DisenchantLogic.State.NO_POWER, "waiting for energy");
        h.assertValueEqual(t.pull(player(h, 0)), "no_power", "refused");
        h.assertValueEqual(level(in(t), sharp), 2, "Sharpness stays");
        h.succeed();
    }

    /** #602 step 2: a Drake Enchanter learns no books, so Feed Enchanter leaves the books in the outputs. */
    static void drakeEnchanterNotFed(GameTestHelper h) {
        DisenchanterTile t = drake(h);
        BlockPos at = AT.north();
        h.setBlock(at, dev.restjack.draconicascension.enchanter.Enchanters.BLOCK_LIST.get(dev.restjack.draconicascension.enchanter.EnchanterLogic.DRAKE).get());
        var e = h.getBlockEntity(at, dev.restjack.draconicascension.enchanter.EnchanterTile.class);
        h.assertValueEqual(e.tier(), dev.restjack.draconicascension.enchanter.EnchanterLogic.DRAKE, "a Drake Enchanter");
        FakePlayer p = player(h, 0);
        e.owner.placed(p);
        var mending = ench(h, Enchantments.MENDING);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, sword(mending, 1));
        ok(h, t.pull(p), "pull Mending");
        ok(h, t.setFeed(p, true), "Feed Enchanter on");
        h.runAfterDelay(3 * DisenchanterTile.FEED_TICKS, () -> {
            h.assertValueEqual(t.feedEnchanters(), 0, "nothing fed");
            h.assertValueEqual(bookLevel(t, mending), 1, "the Mending book stays for pipes");
            h.assertValueEqual(e.library().level("minecraft:mending"), 0, "the Drake Enchanter learned nothing");
            h.succeed();
        });
    }

    /** #602: the four ids (old ones too) keep their tier, placed and as items, with their store. */
    static void oldIdsKeepTier(GameTestHelper h) {
        String[] ids = {"drake_disenchanter", "wyvern_disenchanter", "draconic_disenchanter", "chaotic_disenchanter"};
        int[] tiers = {DisenchantLogic.DRAKE, DisenchantLogic.WYVERN, DisenchantLogic.DRACONIC, DisenchantLogic.CHAOTIC};
        for (int i = 0; i < ids.length; i++) {
            var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("draconicascension", ids[i]));
            h.assertTrue(block instanceof DisenchanterBlock b && b.tier == tiers[i], ids[i] + " block keeps its tier");
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("draconicascension", ids[i]));
            h.assertTrue(item instanceof net.minecraft.world.item.BlockItem bi && bi.getBlock() == block, ids[i] + " item places its block");
            BlockPos at = new BlockPos(i, 1, 0);
            h.setBlock(at, block.defaultBlockState());
            DisenchanterTile t = h.getBlockEntity(at, DisenchanterTile.class);
            t.testTuning = DisenchantLogic.Tuning.DEFAULT;
            h.assertValueEqual(t.tier(), tiers[i], ids[i] + " placed keeps its tier");
            h.assertValueEqual(DisenchantLogic.TIER_NAMES[t.tier()] + "_disenchanter", ids[i], "the computer name matches the id");
            h.assertValueEqual(DisenchantLogic.buffer(t.tuning(), t.tier()), DisenchantLogic.Tuning.DEFAULT.buffer()[tiers[i]], ids[i] + " keeps its store");
            h.assertValueEqual(DisenchantLogic.pullsAll(t.tuning(), t.tier()), tiers[i] != DisenchantLogic.DRAKE, ids[i] + " All");
        }
        h.succeed();
    }

    /** #602: the [disenchanter.drake] section and the new keys are in the server config with the approved defaults. */
    static void drakeConfig(GameTestHelper h) {
        var spec = dev.restjack.draconicascension.ConfigFiles.SERVER;
        Object[][] want = {{List.of("disenchanter", "drakeDamage"), 0.2}, {List.of("disenchanter", "wyvernDamage"), 0.1},
                {List.of("disenchanter", "drake", "bufferOP"), 250_000L}, {List.of("disenchanter", "drake", "inputPerTick"), 12_500L},
                {List.of("disenchanter", "drake", "ticksPerPull"), 80}, {List.of("disenchanter", "drake", "pullAll"), false},
                {List.of("disenchanter", "drake", "splitLevel"), false}, {List.of("disenchanter", "wyvern", "bufferOP"), 1_000_000L},
                {List.of("disenchanter", "wyvern", "ticksPerPull"), 40}, {List.of("disenchanter", "wyvern", "pullAll"), true},
                {List.of("disenchanter", "wyvern", "splitLevel"), true}, {List.of("disenchanter", "chaotic", "bufferOP"), 16_000_000L}};
        for (Object[] w : want) {
            @SuppressWarnings("unchecked") List<String> path = (List<String>) w[0];
            Object v = spec.getSpec().get(path);
            h.assertTrue(v instanceof net.neoforged.neoforge.common.ModConfigSpec.ValueSpec vs && w[1].equals(vs.getDefault()),
                    w[0] + " default " + w[1] + ": " + (v instanceof net.neoforged.neoforge.common.ModConfigSpec.ValueSpec vs2 ? vs2.getDefault() : v));
        }
        h.succeed();
    }
}

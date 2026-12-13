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
                new DAGameTests.Test("disenchanter_mode_switches", DAGameTests.AIR_5x4x5, 40, DisenchanterGameTests::modeSwitches));
    }

    static final BlockPos AT = new BlockPos(2, 1, 2);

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
}

package dev.restjack.draconicascension.enchanter;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * #422: the Draconic Enchanter on the server. Enchant: a sword goes past the vanilla max on Chaotic, OP and XP points
 * are taken exactly; the refusals (cap, blocked Fortune, a clash, an unsupported pick, treasure, no XP, no power, a
 * stranger) change nothing. Book merge: two equal levels make the next one up to the tier's cap, a clashing enchantment
 * is left out, the book is used up and the price is paid; a book merges into a book too. #433: the picker's rows (grey
 * ones with their reason) and DA's own description for every vanilla enchantment. #434: the price is paid over time
 * (a job; the tests feed the buffer and step it by hand), learning books (no XP for learned levels), cancel gives
 * everything back, and the learned library survives a break, a place, the tier upgrade and an old save. #435: Auto runs
 * the job list on each item (learned levels only, no XP) and passes on what no job fits; pipe sides (all Off by default)
 * and hoppers; redstone control holds the work; an old save loads with Auto off, no list, every side Off, its three
 * slots in place.
 */
public final class EnchanterGameTests {
    private EnchanterGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("enchanter_enchants_past_vanilla_max", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::enchantPastMax),
                new DAGameTests.Test("enchanter_refusals_change_nothing", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::refusals),
                new DAGameTests.Test("enchanter_merges_books", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::mergeBooks),
                new DAGameTests.Test("enchanter_list_rows", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::listRows),
                new DAGameTests.Test("enchanter_learns_books", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::learnBooks),
                new DAGameTests.Test("enchanter_keeps_library", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::keepsLibrary),
                // #435 automation
                new DAGameTests.Test("enchanter_auto_runs_list", DAGameTests.AIR_5x4x5, 200, EnchanterGameTests::autoRunsList),
                new DAGameTests.Test("enchanter_auto_passes_refused", DAGameTests.AIR_5x4x5, 100, EnchanterGameTests::autoPassesRefused),
                new DAGameTests.Test("enchanter_pipe_sides", DAGameTests.AIR_5x4x5, 40, EnchanterGameTests::pipeSides),
                new DAGameTests.Test("enchanter_hoppers", DAGameTests.AIR_5x4x5, 300, EnchanterGameTests::hoppers),
                new DAGameTests.Test("enchanter_redstone_stops", DAGameTests.AIR_5x4x5, 200, EnchanterGameTests::redstoneStops),
                new DAGameTests.Test("enchanter_auto_old_save", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::autoOldSave),
                // #602: the Drake Enchanter
                new DAGameTests.Test("enchanter_drake_three_at_most", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::drakeThreeAtMost),
                new DAGameTests.Test("enchanter_drake_merge_limit", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::drakeMergeLimit),
                new DAGameTests.Test("enchanter_drake_no_books", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::drakeNoBooks),
                new DAGameTests.Test("enchanter_drake_uses_power", DAGameTests.AIR_5x4x5, 40, EnchanterGameTests::drakeUsesPower),
                new DAGameTests.Test("enchanter_old_ids_keep_tier", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::oldIdsKeepTier),
                new DAGameTests.Test("enchanter_drake_config", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::drakeConfig));
    }

    private static final BlockPos AT = new BlockPos(2, 1, 2);

    static EnchanterTile enchanter(GameTestHelper h, BlockPos at, int tier, long energy) {
        h.setBlock(at, Enchanters.BLOCK_LIST.get(tier).get());
        EnchanterTile t = h.getBlockEntity(at, EnchanterTile.class);
        t.opStorage.modifyEnergyStored(energy - t.opStorage.getOPStored());
        return t;
    }

    static FakePlayer player(GameTestHelper h, int levels) {
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-ench-" + id.toString().substring(0, 6)));
        p.setExperienceLevels(levels);
        return p;
    }

    static Holder<Enchantment> ench(GameTestHelper h, String id) {
        Holder<Enchantment> e = EnchanterRules.byId(h.getLevel().registryAccess(), id);
        if (e == null) throw new IllegalStateException("no enchantment " + id);
        return e;
    }

    /** A request that must go through: null, else the refusal's key in the message. */
    static void ok(GameTestHelper h, String refusal, String what) {
        h.assertTrue(refusal == null, what + ": refused (" + refusal + ")");
    }

    static int level(ItemStack s, Holder<Enchantment> e) {
        return EnchanterRules.current(s).getLevel(e);
    }

    /**
     * #434: feeds the buffer full and steps the job by hand until it is done (the world's ticks are not needed); returns
     * the OP added, so a test can check the price to the point.
     */
    static long feed(GameTestHelper h, EnchanterTile t) {
        long added = 0;
        for (int i = 0; i < 50 && t.working(); i++) {
            long before = t.opStorage.getOPStored();
            t.opStorage.modifyEnergyStored(t.opStorage.getMaxOPStored() - before);
            added += t.opStorage.getOPStored() - before;
            t.work();
        }
        h.assertTrue(!t.working(), "the job finished");
        return added;
    }

    /**
     * Chaotic: Sharpness V to VII on a sword (3.7G, more than the buffer: paid over time); the OP and the XP points are
     * the price, to the point. VIII is refused.
     */
    static void enchantPastMax(GameTestHelper h) {
        EnchanterTile t = enchanter(h, AT, EnchanterLogic.CHAOTIC, 1_000_000_000L);
        Holder<Enchantment> sharp = ench(h, "minecraft:sharpness");
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, EnchanterRules.enchanted(new ItemStack(Items.DIAMOND_SWORD), sharp, 5));
        FakePlayer p = player(h, 60);
        EnchanterLogic.Cost cost = EnchanterLogic.enchantCost(t.tuning(), 5, 7, 5, EnchanterRules.weight(sharp));
        long op = t.opStorage.getOPStored(), xp = EnchanterTile.points(p);
        h.assertTrue(cost.op() > 0 && cost.xp() > 0, "a price");

        ok(h, t.enchant(p, "minecraft:sharpness", 7), "Sharpness VII on Chaotic");
        h.assertTrue(t.working(), "a job: the price is more than the buffer");
        h.assertValueEqual(t.opStorage.getOPStored(), 0L, "the buffer went into the job");
        h.assertValueEqual(EnchanterTile.points(p), xp - cost.xp(), "XP points taken at the start");
        h.assertTrue(!t.slotFree(EnchanterTile.TARGET_SLOT) && t.slotFree(EnchanterTile.BOOK_SLOT), "the Item slot is locked");
        h.assertValueEqual(level(t.items.getStackInSlot(EnchanterTile.TARGET_SLOT), sharp), 5, "not yet changed");
        long added = feed(h, t);
        ItemStack sword = t.items.getStackInSlot(EnchanterTile.TARGET_SLOT);
        h.assertValueEqual(level(sword, sharp), 7, "the sword's Sharpness");
        h.assertTrue(sword.is(Items.DIAMOND_SWORD), "still the sword");
        h.assertValueEqual(t.opStorage.getOPStored(), op + added - cost.op(), "OP taken");
        h.assertValueEqual(EnchanterTile.points(p), xp - cost.xp(), "XP points taken");
        h.assertValueEqual(t.done.get(), 1L, "one enchant counted");
        h.assertTrue(t.statusOk.get(), "the status is a success");
        h.assertValueEqual(t.accessOwner(), p.getUUID(), "the first user claims it");

        h.assertValueEqual(t.enchant(p, "minecraft:sharpness", 8), EnchanterRules.AT_CAP, "VIII is past the Chaotic cap");
        h.assertValueEqual(t.enchant(p, "minecraft:sharpness", 7), EnchanterRules.AT_CAP, "already at the cap");
        h.assertValueEqual(level(t.items.getStackInSlot(EnchanterTile.TARGET_SLOT), sharp), 7, "unchanged");

        // a plain book becomes an enchanted book; a full buffer finishes at once
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, new ItemStack(Items.BOOK));
        t.opStorage.modifyEnergyStored(t.opStorage.getMaxOPStored());
        ok(h, t.enchant(p, "minecraft:efficiency", 6), "Efficiency VI on a book");
        h.assertTrue(!t.working(), "paid at once from the buffer");
        ItemStack book = t.items.getStackInSlot(EnchanterTile.TARGET_SLOT);
        h.assertTrue(book.is(Items.ENCHANTED_BOOK), "the book is an enchanted book");
        h.assertValueEqual(level(book, ench(h, "minecraft:efficiency")), 6, "its stored level");
        h.succeed();
    }

    /** Every refusal leaves the item, the OP and the XP as they were. */
    static void refusals(GameTestHelper h) {
        EnchanterTile t = enchanter(h, AT, EnchanterLogic.CHAOTIC, 200_000_000L);
        FakePlayer p = player(h, 60);
        Holder<Enchantment> sharp = ench(h, "minecraft:sharpness");
        ItemStack sword = EnchanterRules.enchanted(new ItemStack(Items.DIAMOND_SWORD), sharp, 3);
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, sword.copy());
        long op = t.opStorage.getOPStored(), xp = EnchanterTile.points(p);
        h.assertValueEqual(t.enchant(p, "minecraft:smite", 1), EnchanterRules.CONFLICT, "Smite clashes with Sharpness");
        h.assertValueEqual(t.enchant(p, "minecraft:efficiency", 1), EnchanterRules.NOT_SUPPORTED, "Efficiency on a sword");
        h.assertValueEqual(t.enchant(p, "minecraft:mending", 1), EnchanterRules.NOT_OFFERED, "Mending is treasure");
        h.assertValueEqual(t.enchant(p, "minecraft:sharpness", 3), EnchanterRules.NOT_HIGHER, "the level it has");
        h.assertValueEqual(t.enchant(p, "nosuchmod:zap", 1), EnchanterRules.NOT_OFFERED, "an unknown id");
        h.assertTrue(ItemStack.matches(t.items.getStackInSlot(EnchanterTile.TARGET_SLOT), sword), "the sword is unchanged");

        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, new ItemStack(Items.DIAMOND_PICKAXE));
        h.assertValueEqual(t.enchant(p, "minecraft:fortune", 4), EnchanterRules.AT_CAP, "Fortune is blocked at III");
        h.assertValueEqual(t.opStorage.getOPStored(), op, "no OP taken");
        h.assertValueEqual(EnchanterTile.points(p), xp, "no XP taken");
        h.assertTrue(!t.statusOk.get(), "the status is a refusal");

        // no XP; then (#434) an empty Enchanter starts the job and waits; busy; Cancel gives everything back
        FakePlayer poor = player(h, 0);
        t.owner.placed(poor);
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, new ItemStack(Items.DIAMOND_SWORD));
        h.assertValueEqual(t.enchant(poor, "minecraft:sharpness", 1), "no_xp", "a player with no XP");
        h.assertTrue(!t.working(), "no job");
        t.opStorage.modifyEnergyStored(-t.opStorage.getOPStored());
        poor.setExperienceLevels(30);
        long had = EnchanterTile.points(poor);
        ok(h, t.enchant(poor, "minecraft:sharpness", 1), "an empty Enchanter starts");
        h.assertTrue(t.working() && t.job().paid() == 0, "waiting for OP");
        h.assertTrue(EnchanterTile.points(poor) < had, "the XP is taken at the start");
        t.opStorage.modifyEnergyStored(1_000_000L);
        t.work();
        h.assertValueEqual(t.job().paid(), 1_000_000L, "a part paid");
        h.assertValueEqual(t.enchant(poor, "minecraft:unbreaking", 1), "busy", "one job at a time");
        h.assertValueEqual(t.merge(poor), "busy", "no merge while working");
        h.assertValueEqual(t.cancel(player(h, 0)), "locked", "a stranger can't cancel");
        ok(h, t.cancel(poor), "cancel");
        h.assertTrue(!t.working(), "no job after cancel");
        h.assertValueEqual(t.opStorage.getOPStored(), 1_000_000L, "the OP paid is back in the buffer");
        h.assertValueEqual(EnchanterTile.points(poor), had, "the XP is back");
        h.assertValueEqual(t.cancel(poor), "not_working", "nothing to cancel");
        h.assertValueEqual(level(t.items.getStackInSlot(EnchanterTile.TARGET_SLOT), sharp), 0, "nothing put on");

        // a stranger: refused before anything else
        t.opStorage.modifyEnergyStored(100_000_000L);
        FakePlayer stranger = player(h, 60);
        h.assertValueEqual(t.enchant(stranger, "minecraft:sharpness", 1), "locked", "a stranger");
        h.assertValueEqual(t.merge(stranger), "locked", "a stranger's merge");
        h.assertValueEqual(level(t.items.getStackInSlot(EnchanterTile.TARGET_SLOT), sharp), 0, "nothing put on");
        h.assertValueEqual(t.done.get(), 0L, "nothing done");
        h.succeed();
    }

    /**
     * Draconic: a Sharpness V sword and a book of Sharpness V, Smite V and Unbreaking III: Sharpness VI (two V, held to
     * the Draconic cap), Unbreaking III, Smite left out; the book is gone and the plan's price is paid. Wyvern: two V
     * stay V, so nothing to merge. Chaotic: a book of Protection IV into a book of Protection IV makes Protection V.
     */
    static void mergeBooks(GameTestHelper h) {
        EnchanterTile t = enchanter(h, AT, EnchanterLogic.DRACONIC, 100_000_000L);
        FakePlayer p = player(h, 60);
        Holder<Enchantment> sharp = ench(h, "minecraft:sharpness"), smite = ench(h, "minecraft:smite"), unb = ench(h, "minecraft:unbreaking");
        ItemStack book = EnchanterRules.enchanted(new ItemStack(Items.ENCHANTED_BOOK), sharp, 5);
        book = EnchanterRules.enchanted(book, smite, 5);
        book = EnchanterRules.enchanted(book, unb, 3);
        ItemStack sword = EnchanterRules.enchanted(new ItemStack(Items.DIAMOND_SWORD), sharp, 5);
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, sword);
        t.items.setStackInSlot(EnchanterTile.BOOK_SLOT, book);
        EnchanterLogic.Tuning u = t.tuning();
        EnchanterLogic.Cost cost = EnchanterLogic.mergeCost(u, 5, 6, 5, EnchanterRules.weight(sharp))
                .plus(EnchanterLogic.mergeCost(u, 0, 3, 3, EnchanterRules.weight(unb)));
        long op = t.opStorage.getOPStored(), xp = EnchanterTile.points(p);

        ok(h, t.merge(p), "the merge");
        h.assertTrue(t.working() && !t.slotFree(EnchanterTile.BOOK_SLOT), "a merge job (more than the buffer) locks the book");
        h.assertValueEqual(t.learn(p), "busy", "the book can't be learned while it is merged");
        long added = feed(h, t);
        ItemStack out = t.items.getStackInSlot(EnchanterTile.TARGET_SLOT);
        h.assertValueEqual(level(out, sharp), 6, "two Sharpness V make VI on Draconic");
        h.assertValueEqual(level(out, unb), 3, "Unbreaking III went across");
        h.assertValueEqual(level(out, smite), 0, "Smite clashes and is left out");
        h.assertTrue(t.items.getStackInSlot(EnchanterTile.BOOK_SLOT).isEmpty(), "the book is used up");
        h.assertValueEqual(t.opStorage.getOPStored(), op + added - cost.op(), "OP taken");
        h.assertValueEqual(EnchanterTile.points(p), xp - cost.xp(), "XP points taken");
        h.assertValueEqual(t.merge(p), EnchanterRules.NO_BOOK, "no book left");

        // Wyvern: held at the vanilla max, so the same book has nothing to give a Sharpness V sword with Unbreaking III
        BlockPos w = new BlockPos(0, 1, 0);
        EnchanterTile wy = enchanter(h, w, EnchanterLogic.WYVERN, 10_000_000L);
        wy.items.setStackInSlot(EnchanterTile.TARGET_SLOT, EnchanterRules.enchanted(sword, unb, 3));
        wy.items.setStackInSlot(EnchanterTile.BOOK_SLOT, EnchanterRules.enchanted(new ItemStack(Items.ENCHANTED_BOOK), sharp, 5));
        h.assertValueEqual(wy.merge(p), EnchanterRules.NOTHING_TO_MERGE, "two V stay V on Wyvern");
        h.assertTrue(!wy.items.getStackInSlot(EnchanterTile.BOOK_SLOT).isEmpty(), "the book stays");

        // Chaotic: book into book
        BlockPos c = new BlockPos(4, 1, 4);
        EnchanterTile ch = enchanter(h, c, EnchanterLogic.CHAOTIC, 100_000_000L);
        Holder<Enchantment> prot = ench(h, "minecraft:protection");
        ch.items.setStackInSlot(EnchanterTile.TARGET_SLOT, EnchanterRules.enchanted(new ItemStack(Items.ENCHANTED_BOOK), prot, 4));
        ch.items.setStackInSlot(EnchanterTile.BOOK_SLOT, EnchanterRules.enchanted(new ItemStack(Items.ENCHANTED_BOOK), prot, 4));
        ok(h, ch.merge(p), "book into book");
        feed(h, ch);
        ItemStack merged = ch.items.getStackInSlot(EnchanterTile.TARGET_SLOT);
        h.assertTrue(merged.is(Items.ENCHANTED_BOOK), "still a book");
        h.assertValueEqual(level(merged, prot), 5, "two Protection IV make V");
        h.succeed();
    }

    /**
     * #433: the drop-down list's rows on a Chaotic Enchanter. A Sharpness V sword: Sharpness usable (to VII), Smite grey
     * (clashes with Sharpness), Mending grey (treasure is off), no curses, nothing a sword can't hold; usable rows first.
     * Sharpness VII: at the top. A Looting III sword: Looting kept at its vanilla max (blocked). A stack of two: no rows.
     * Every vanilla enchantment has DA's own description in en_us.json.
     */
    static void listRows(GameTestHelper h) {
        var reg = h.getLevel().registryAccess();
        EnchanterLogic.Tuning u = EnchanterLogic.Tuning.DEFAULT;
        int ch = EnchanterLogic.CHAOTIC;
        Holder<Enchantment> sharp = ench(h, "minecraft:sharpness"), looting = ench(h, "minecraft:looting");
        List<EnchanterRules.Choice> rows = EnchanterRules.entries(reg, EnchanterRules.enchanted(new ItemStack(Items.DIAMOND_SWORD), sharp, 5), u, ch);
        java.util.Map<String, EnchanterRules.Choice> by = new java.util.HashMap<>();
        for (EnchanterRules.Choice c : rows) by.put(EnchanterRules.id(c.enchantment()), c);
        h.assertTrue(by.containsKey("minecraft:sharpness") && by.get("minecraft:sharpness").usable(), "Sharpness can go on");
        h.assertValueEqual(by.get("minecraft:sharpness").cap(), 7, "Sharpness up to VII on Chaotic");
        EnchanterRules.Choice smite = by.get("minecraft:smite");
        h.assertTrue(smite != null && EnchanterRules.CONFLICT.equals(smite.why()), "Smite is grey: it clashes");
        h.assertTrue(smite.clash() != null && smite.clash().equals(sharp), "Smite clashes with Sharpness");
        h.assertTrue(by.containsKey("minecraft:mending") && EnchanterRules.NOT_OFFERED.equals(by.get("minecraft:mending").why()),
                "Mending is grey: treasure is off");
        h.assertTrue(!by.containsKey("minecraft:vanishing_curse"), "no curses");
        h.assertTrue(!by.containsKey("minecraft:efficiency"), "nothing a sword can't hold");
        boolean grey = false;
        for (EnchanterRules.Choice c : rows) {
            if (!c.usable()) grey = true;
            else h.assertTrue(!grey, "usable rows first: " + EnchanterRules.id(c.enchantment()));
        }
        h.assertValueEqual(EnchanterRules.choices(reg, EnchanterRules.enchanted(new ItemStack(Items.DIAMOND_SWORD), sharp, 5), u, ch).size(),
                (int) rows.stream().filter(EnchanterRules.Choice::usable).count(), "choices are the usable rows");

        List<EnchanterRules.Choice> top = EnchanterRules.entries(reg, EnchanterRules.enchanted(new ItemStack(Items.DIAMOND_SWORD), sharp, 7), u, ch);
        h.assertTrue(top.stream().anyMatch(c -> c.enchantment().equals(sharp) && EnchanterRules.AT_CAP.equals(c.why())), "Sharpness VII is at the top");
        List<EnchanterRules.Choice> loot = EnchanterRules.entries(reg, EnchanterRules.enchanted(new ItemStack(Items.DIAMOND_SWORD), looting, 3), u, ch);
        h.assertTrue(loot.stream().anyMatch(c -> c.enchantment().equals(looting) && EnchanterRules.BLOCKED.equals(c.why())),
                "Looting III is kept at its vanilla max");
        h.assertTrue(EnchanterRules.entries(reg, new ItemStack(Items.DIAMOND_SWORD, 2), u, ch).isEmpty(), "a stack of two: no rows");

        // DA's own text for every vanilla enchantment (the game's list, so a new one shows up here)
        com.google.gson.JsonObject lang;
        try (var in = EnchanterGameTests.class.getResourceAsStream("/assets/draconicascension/lang/en_us.json")) {
            h.assertTrue(in != null, "en_us.json on the class path");
            lang = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        List<String> missing = new java.util.ArrayList<>();
        reg.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).listElements().forEach(e -> {
            String id = EnchanterRules.id(e);
            if (id.startsWith("minecraft:") && !lang.has(EnchantText.ownKey(id))) missing.add(id);
        });
        h.assertTrue(missing.isEmpty(), "vanilla enchantments with no DA description: " + missing);
        h.succeed();
    }

    /**
     * #434: Learn book. A book of Sharpness III, Unbreaking II and Curse of Vanishing teaches Sharpness III and
     * Unbreaking II (no curse) and is used up; a Sharpness II book teaches nothing and stays; a Sharpness V book raises
     * it. Then Sharpness I to III on a sword costs no XP and 1.5x the OP, to the point, paid over time on a Wyvern.
     */
    static void learnBooks(GameTestHelper h) {
        EnchanterTile t = enchanter(h, AT, EnchanterLogic.WYVERN, 0L);
        FakePlayer p = player(h, 30);
        Holder<Enchantment> sharp = ench(h, "minecraft:sharpness"), unb = ench(h, "minecraft:unbreaking"), curse = ench(h, "minecraft:vanishing_curse");
        h.assertValueEqual(t.learn(p), EnchanterRules.NO_BOOK, "no book");
        ItemStack book = EnchanterRules.enchanted(EnchanterRules.enchanted(EnchanterRules.enchanted(new ItemStack(Items.ENCHANTED_BOOK), sharp, 3), unb, 2), curse, 1);
        t.items.setStackInSlot(EnchanterTile.BOOK_SLOT, book);
        ok(h, t.learn(p), "learn the book");
        h.assertTrue(t.items.getStackInSlot(EnchanterTile.BOOK_SLOT).isEmpty(), "the book is used up");
        EnchanterLibrary lib = t.library();
        h.assertValueEqual(lib.level("minecraft:sharpness"), 3, "Sharpness III learned");
        h.assertValueEqual(lib.level("minecraft:unbreaking"), 2, "Unbreaking II learned");
        h.assertTrue(!lib.knows("minecraft:vanishing_curse"), "no curse");
        h.assertTrue(t.statusOk.get(), "a success");

        t.items.setStackInSlot(EnchanterTile.BOOK_SLOT, EnchanterRules.enchanted(new ItemStack(Items.ENCHANTED_BOOK), sharp, 2));
        h.assertValueEqual(t.learn(p), "nothing_to_learn", "a lower book teaches nothing");
        h.assertTrue(!t.items.getStackInSlot(EnchanterTile.BOOK_SLOT).isEmpty(), "and stays");
        t.items.setStackInSlot(EnchanterTile.BOOK_SLOT, EnchanterRules.enchanted(new ItemStack(Items.ENCHANTED_BOOK), sharp, 5));
        ok(h, t.learn(p), "a higher book");
        h.assertValueEqual(t.library().level("minecraft:sharpness"), 5, "raised to V");
        h.assertValueEqual(t.library().size(), 2, "two known");

        ItemStack sword = EnchanterRules.enchanted(new ItemStack(Items.DIAMOND_SWORD), unb, 1);
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, sword);
        EnchanterLogic.Tuning u = t.tuning();
        EnchanterLogic.Cost cost = EnchanterRules.enchantCost(sword, sharp, 3, u, t.library());
        h.assertValueEqual(cost.xp(), 0L, "learned: no XP");
        h.assertValueEqual(cost.op(), EnchanterLogic.enchantCost(u, 0, 3, 5, 1, 5, 1).op(), "learned price with the work cost");
        h.assertTrue(cost.op() > EnchanterLogic.enchantCost(u, 0, 3, 5, 1).op(), "more OP than unlearned");
        long xp = EnchanterTile.points(p);
        ok(h, t.enchant(p, "minecraft:sharpness", 3), "Sharpness III, learned");
        long added = feed(h, t);
        h.assertValueEqual(added - t.opStorage.getOPStored(), cost.op(), "the OP, to the point");
        h.assertValueEqual(EnchanterTile.points(p), xp, "no XP taken");
        h.assertValueEqual(level(t.items.getStackInSlot(EnchanterTile.TARGET_SLOT), sharp), 3, "Sharpness III on");
        h.succeed();
    }

    /**
     * #434: the library and a running job's OP travel on the block item. The drops (as an explosion reads them: before
     * the block goes) carry the library and the stored plus paid OP; breaking gives the job's XP back as orbs; placing
     * the item again restores both; the fusion upgrade to Chaotic carries them; an old save (no job, no library) loads.
     */
    static void keepsLibrary(GameTestHelper h) {
        EnchanterTile t = enchanter(h, AT, EnchanterLogic.DRACONIC, 1_000_000L);
        FakePlayer p = player(h, 30);
        EnchanterLibrary lib = EnchanterLibrary.of(java.util.Map.of("minecraft:sharpness", 5, "minecraft:thorns", 2));
        t.setLibrary(lib);
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, new ItemStack(Items.DIAMOND_SWORD));
        ok(h, t.enchant(p, "minecraft:knockback", 1), "a job that waits"); // Knockback I: 8M, not learned
        h.assertTrue(t.working() && t.job().paid() == 1_000_000L && t.job().xp() > 0, "1M paid, XP taken");

        net.minecraft.server.level.ServerLevel level = h.getLevel();
        BlockPos abs = h.absolutePos(AT);
        List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(abs), level, abs, level.getBlockEntity(abs));
        ItemStack drop = drops.stream().filter(s -> s.getItem() instanceof Enchanters.EnchanterItem).findFirst().orElse(ItemStack.EMPTY);
        h.assertTrue(!drop.isEmpty(), "the Enchanter drops");
        net.minecraft.nbt.CompoundTag data = drop.get(Enchanters.DATA.get()).copyTag();
        h.assertValueEqual(EnchanterTile.library(data), lib, "the library on the item");
        h.assertValueEqual(data.getLongOr("e", 0L), 1_000_000L, "the job's paid OP on the item");

        h.setBlock(AT, net.minecraft.world.level.block.Blocks.AIR);
        h.assertTrue(!level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, new net.minecraft.world.phys.AABB(abs).inflate(2)).isEmpty(),
                "the job's XP drops as orbs");

        BlockPos b = new BlockPos(0, 1, 0);
        h.setBlock(b, Enchanters.BLOCK_LIST.get(EnchanterLogic.DRACONIC).get());
        EnchanterTile back = h.getBlockEntity(b, EnchanterTile.class);
        back.applyComponentsFromItemStack(drop);
        h.assertValueEqual(back.library(), lib, "placed again: the library is back");
        h.assertValueEqual(back.opStorage.getOPStored(), 1_000_000L, "and the OP");
        h.assertTrue(!back.working(), "no job");

        // the fusion upgrade: the lower tier is the catalyst; its data goes onto the result
        ItemStack chaotic = new ItemStack(Enchanters.ITEM_LIST.get(EnchanterLogic.CHAOTIC).get());
        com.brandon3055.draconicevolution.api.crafting.IFusionInventory inv = (com.brandon3055.draconicevolution.api.crafting.IFusionInventory)
                java.lang.reflect.Proxy.newProxyInstance(EnchanterGameTests.class.getClassLoader(),
                        new Class<?>[]{com.brandon3055.draconicevolution.api.crafting.IFusionInventory.class},
                        (proxy, m, args) -> m.getName().equals("getCatalystStack") ? drop : null);
        ((Enchanters.EnchanterItem) chaotic.getItem()).transferIngredientData(chaotic, inv, level.registryAccess());
        BlockPos c = new BlockPos(4, 1, 4);
        h.setBlock(c, Enchanters.BLOCK_LIST.get(EnchanterLogic.CHAOTIC).get());
        EnchanterTile up = h.getBlockEntity(c, EnchanterTile.class);
        up.applyComponentsFromItemStack(chaotic);
        h.assertValueEqual(up.library(), lib, "upgraded: the library carried over");

        // an old save: only "en" (energy and owner), no job, no library
        BlockPos o = new BlockPos(0, 1, 4);
        EnchanterTile old = enchanter(h, o, EnchanterLogic.WYVERN, 0L);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag(), en = new net.minecraft.nbt.CompoundTag();
        en.putLong("e", 5_000L);
        tag.put("en", en);
        old.readExtraNBT(tag);
        h.assertValueEqual(old.opStorage.getOPStored(), 5_000L, "old save: the OP");
        h.assertTrue(!old.working() && old.library().isEmpty(), "old save: idle, nothing learned");
        h.succeed();
    }

    // ------------------------------------------------------------------ #435 automation

    static ItemStack target(EnchanterTile t) {
        return t.items.getStackInSlot(EnchanterTile.TARGET_SLOT);
    }

    static ItemStack output(EnchanterTile t) {
        return t.items.getStackInSlot(EnchanterTile.OUTPUT_SLOT);
    }

    /** An Auto Enchanter (Chaotic, full buffer) that knows Sharpness V and Unbreaking III, with a job list. */
    static EnchanterTile auto(GameTestHelper h, BlockPos at, EnchanterQueue list) {
        EnchanterTile t = enchanter(h, at, EnchanterLogic.CHAOTIC, 1_000_000_000L);
        t.setLibrary(EnchanterLibrary.of(java.util.Map.of("minecraft:sharpness", 5, "minecraft:unbreaking", 3, "minecraft:smite", 5)));
        t.setQueue(list);
        t.auto.set(true);
        return t;
    }

    static EnchanterQueue swordList() {
        return EnchanterQueue.EMPTY.with("minecraft:sharpness", 5).with("minecraft:smite", 5).with("minecraft:unbreaking", 3);
    }

    /**
     * Auto runs the list on a sword: Sharpness V, then Smite is skipped (it clashes with Sharpness), then Unbreaking III;
     * the sword goes on to the output, the OP paid is the list's price to the point, and no XP is involved (every job
     * holds none).
     */
    static void autoRunsList(GameTestHelper h) {
        EnchanterTile t = auto(h, AT, swordList());
        Holder<Enchantment> sharp = ench(h, "minecraft:sharpness"), unb = ench(h, "minecraft:unbreaking"), smite = ench(h, "minecraft:smite");
        EnchanterLogic.Tuning u = t.tuning();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        EnchanterLogic.Cost price = EnchanterRules.enchantCost(sword, sharp, 5, u, t.library())
                .plus(EnchanterRules.enchantCost(EnchanterRules.enchanted(sword, sharp, 5), unb, 3, u, t.library()));
        h.assertValueEqual(price.xp(), 0L, "learned levels: no XP");
        h.assertTrue(price.op() < t.opStorage.getMaxOPStored(), "the buffer holds the whole list");
        long start = t.opStorage.getOPStored();
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, sword);
        h.onEachTick(() -> h.assertTrue(t.job().xp() == 0, "an Auto job holds no XP"));
        h.succeedWhen(() -> {
            ItemStack out = output(t);
            h.assertTrue(out.is(Items.DIAMOND_SWORD), "the sword went on to the output");
            h.assertTrue(target(t).isEmpty(), "the Item slot is free again");
            h.assertValueEqual(level(out, sharp), 5, "Sharpness V");
            h.assertValueEqual(level(out, unb), 3, "Unbreaking III");
            h.assertValueEqual(level(out, smite), 0, "Smite skipped: it clashes");
            h.assertValueEqual(t.done.get(), 2L, "two jobs done");
            h.assertTrue(t.outDone.get(), "the output says done");
            h.assertValueEqual(start - t.opStorage.getOPStored(), price.op(), "the list's price, to the point");
        });
    }

    /**
     * Refused items are passed on: a stick (no job fits) goes straight to the output and says so; with the output full
     * the next item waits in the Item slot untouched; a sword whose levels are already there passes untouched too.
     */
    static void autoPassesRefused(GameTestHelper h) {
        EnchanterTile t = auto(h, AT, swordList());
        long e = t.opStorage.getOPStored();
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, new ItemStack(Items.STICK));
        h.runAfterDelay(3, () -> {
            h.assertTrue(output(t).is(Items.STICK), "the stick went on");
            h.assertTrue(!t.outDone.get(), "passed on, not done");
            h.assertValueEqual(t.opStorage.getOPStored(), e, "no OP used");
            ItemStack done = EnchanterRules.enchanted(EnchanterRules.enchanted(new ItemStack(Items.IRON_SWORD), ench(h, "minecraft:sharpness"), 5),
                    ench(h, "minecraft:unbreaking"), 3);
            t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, done.copy());
            h.runAfterDelay(3, () -> {
                h.assertTrue(ItemStack.matches(target(t), done), "output full: it waits untouched");
                h.assertTrue(!t.working(), "no job for it");
                t.items.setStackInSlot(EnchanterTile.OUTPUT_SLOT, ItemStack.EMPTY);
                h.runAfterDelay(3, () -> {
                    h.assertTrue(ItemStack.matches(output(t), done), "then it goes on untouched");
                    h.assertValueEqual(t.opStorage.getOPStored(), e, "still no OP used");
                    h.assertValueEqual(t.done.get(), 0L, "nothing done");
                    h.succeed();
                });
            });
        });
    }

    /**
     * Pipe sides: every side is Off at first (pipes see nothing, as before #435). In takes items into the Item slot
     * only while Auto is on; Out gives from the output only; Both does both; nothing goes into the output, the Book or
     * the Battery slot.
     */
    static void pipeSides(GameTestHelper h) {
        EnchanterTile t = enchanter(h, AT, EnchanterLogic.CHAOTIC, 0L);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            h.assertValueEqual(t.side(d.get3DDataValue()), dev.restjack.draconicascension.MachineSides.OFF, "default Off: " + d);
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                h.assertValueEqual(t.itemsFor(d).insert(net.neoforged.neoforge.transfer.item.ItemResource.of(sword), 1, tx), 0, "Off: nothing in, " + d);
            }
        }
        t.setRSMode(com.brandon3055.brandonscore.lib.IRSSwitchable.RSMode.NEVER_ACTIVE); // nothing moves on while the test looks
        t.setSide(net.minecraft.core.Direction.UP.get3DDataValue(), dev.restjack.draconicascension.MachineSides.IN);
        t.setSide(net.minecraft.core.Direction.DOWN.get3DDataValue(), dev.restjack.draconicascension.MachineSides.OUT);
        t.setSide(net.minecraft.core.Direction.EAST.get3DDataValue(), dev.restjack.draconicascension.MachineSides.BOTH);
        var res = net.neoforged.neoforge.transfer.item.ItemResource.of(sword);
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            h.assertValueEqual(t.itemsFor(net.minecraft.core.Direction.UP).insert(res, 1, tx), 0, "Auto off: In takes nothing");
        }
        t.auto.set(true);
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            h.assertValueEqual(t.itemsFor(net.minecraft.core.Direction.DOWN).insert(res, 1, tx), 0, "Out: no input");
            h.assertValueEqual(t.itemsFor(net.minecraft.core.Direction.UP).insert(EnchanterTile.OUTPUT_SLOT, res, 1, tx), 0, "never into the output");
            h.assertValueEqual(t.itemsFor(net.minecraft.core.Direction.UP).insert(EnchanterTile.BOOK_SLOT,
                    net.neoforged.neoforge.transfer.item.ItemResource.of(new ItemStack(Items.ENCHANTED_BOOK)), 1, tx), 0, "never into the Book slot");
            h.assertValueEqual(t.itemsFor(net.minecraft.core.Direction.UP).insert(res, 1, tx), 1, "In, Auto on: into the Item slot");
            tx.commit();
        }
        h.assertTrue(target(t).is(Items.IRON_SWORD), "in the Item slot");
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            h.assertValueEqual(t.itemsFor(net.minecraft.core.Direction.EAST).extract(res, 1, tx), 0, "the Item slot is not taken from");
        }
        t.items.setStackInSlot(EnchanterTile.OUTPUT_SLOT, new ItemStack(Items.STICK));
        var stick = net.neoforged.neoforge.transfer.item.ItemResource.of(new ItemStack(Items.STICK));
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            h.assertValueEqual(t.itemsFor(net.minecraft.core.Direction.UP).extract(stick, 1, tx), 0, "In: no output");
            h.assertValueEqual(t.itemsFor(net.minecraft.core.Direction.NORTH).extract(stick, 1, tx), 0, "Off: no output");
            h.assertValueEqual(t.itemsFor(net.minecraft.core.Direction.DOWN).extract(stick, 1, tx), 1, "Out: output");
        }
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            h.assertValueEqual(t.itemsFor(net.minecraft.core.Direction.EAST).extract(stick, 1, tx), 1, "Both: output");
        }
        h.succeed();
    }

    /**
     * The issue's done-when: a hopper over the Enchanter (top side In) feeds an iron sword and a stick; a hopper under
     * it (bottom side Out) takes the sword out enchanted by the list and the stick passed on.
     */
    static void hoppers(GameTestHelper h) {
        EnchanterTile t = auto(h, AT, swordList());
        t.setSide(net.minecraft.core.Direction.UP.get3DDataValue(), dev.restjack.draconicascension.MachineSides.IN);
        t.setSide(net.minecraft.core.Direction.DOWN.get3DDataValue(), dev.restjack.draconicascension.MachineSides.OUT);
        h.setBlock(AT.above(), net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.HopperBlock.FACING, net.minecraft.core.Direction.DOWN));
        h.setBlock(AT.below(), net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.HopperBlock.FACING, net.minecraft.core.Direction.EAST));
        var feed = h.getBlockEntity(AT.above(), net.minecraft.world.level.block.entity.HopperBlockEntity.class);
        var take = h.getBlockEntity(AT.below(), net.minecraft.world.level.block.entity.HopperBlockEntity.class);
        feed.setItem(0, new ItemStack(Items.IRON_SWORD));
        feed.setItem(1, new ItemStack(Items.STICK));
        Holder<Enchantment> sharp = ench(h, "minecraft:sharpness"), unb = ench(h, "minecraft:unbreaking");
        h.succeedWhen(() -> {
            ItemStack sword = ItemStack.EMPTY;
            boolean stick = false;
            for (int i = 0; i < take.getContainerSize(); i++) {
                ItemStack s = take.getItem(i);
                if (s.is(Items.IRON_SWORD)) sword = s;
                if (s.is(Items.STICK)) stick = true;
            }
            h.assertTrue(sword.is(Items.IRON_SWORD), "the sword came out at the bottom");
            h.assertValueEqual(level(sword, sharp), 5, "with Sharpness V");
            h.assertValueEqual(level(sword, unb), 3, "and Unbreaking III");
            h.assertTrue(stick, "the stick (no job fits) passed through");
            h.assertTrue(feed.isEmpty(), "the feeding hopper is empty");
            h.assertTrue(target(t).isEmpty() && output(t).isEmpty(), "nothing left in the Enchanter");
        });
    }

    /**
     * Redstone control "needs a signal" with no signal: Auto starts nothing and moves nothing on, and a running job is
     * not paid; a redstone block next to it lets it work: the sword comes out enchanted.
     */
    static void redstoneStops(GameTestHelper h) {
        EnchanterTile t = auto(h, AT, swordList());
        t.setRSMode(com.brandon3055.brandonscore.lib.IRSSwitchable.RSMode.ACTIVE_HIGH);
        long e = t.opStorage.getOPStored();
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, new ItemStack(Items.DIAMOND_SWORD));
        h.runAfterDelay(10, () -> {
            h.assertTrue(!t.working(), "no signal: no job started");
            h.assertTrue(target(t).is(Items.DIAMOND_SWORD) && output(t).isEmpty(), "no signal: nothing moved on");
            h.assertValueEqual(t.opStorage.getOPStored(), e, "no OP used");
            // a job that is running holds too (a manual one here: Auto off, a player with XP)
            t.auto.set(false);
            FakePlayer p = player(h, 60);
            t.opStorage.modifyEnergyStored(-t.opStorage.getOPStored());
            ok(h, t.enchant(p, "minecraft:sharpness", 1), "a manual job");
            t.opStorage.modifyEnergyStored(t.opStorage.getMaxOPStored());
            h.runAfterDelay(5, () -> {
                h.assertTrue(t.working() && t.job().paid() == 0, "no signal: the job is not paid");
                t.auto.set(true);
                h.setBlock(AT.west(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK);
                h.succeedWhen(() -> {
                    h.assertTrue(output(t).is(Items.DIAMOND_SWORD), "with a signal: done and moved on");
                    h.assertValueEqual(level(output(t), ench(h, "minecraft:sharpness")), 5, "Sharpness V");
                });
            });
        });
    }

    /**
     * An Enchanter saved before #435: Auto off, no job list, every side Off (pipes saw nothing before), and its three
     * slots (Item, Book, Battery) load in their places with the new output slot empty and usable.
     */
    static void autoOldSave(GameTestHelper h) {
        EnchanterTile t = enchanter(h, AT, EnchanterLogic.WYVERN, 0L);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag(), en = new net.minecraft.nbt.CompoundTag();
        en.putLong("e", 5_000L);
        tag.put("en", en);
        t.readExtraNBT(tag);
        h.assertTrue(!t.auto.get(), "old save: Auto off");
        h.assertTrue(t.queue().isEmpty(), "old save: no job list");
        h.assertValueEqual(t.sides.get(), dev.restjack.draconicascension.MachineSides.ALL_OFF, "old save: every side Off");
        h.assertTrue(t.getRSMode() == com.brandon3055.brandonscore.lib.IRSSwitchable.RSMode.ALWAYS_ACTIVE, "old save: redstone always on");

        // the old three-slot inventory, as an Enchanter before #435 saved it
        com.brandon3055.draconicevolution.inventory.ManagedItemHandler old = new com.brandon3055.draconicevolution.inventory.ManagedItemHandler(t, 3);
        old.setStackInSlot(EnchanterTile.TARGET_SLOT, new ItemStack(Items.DIAMOND_SWORD));
        old.setStackInSlot(EnchanterTile.BOOK_SLOT, new ItemStack(Items.ENCHANTED_BOOK));
        old.setStackInSlot(EnchanterTile.BATTERY_SLOT, new ItemStack(Items.STICK));
        t.items.deserializeNBT(old.serializeNBT());
        t.items.loadPending();
        h.assertValueEqual(t.items.getSlots(), 4, "four slots now");
        h.assertTrue(target(t).is(Items.DIAMOND_SWORD), "old save: the Item slot");
        h.assertTrue(t.items.getStackInSlot(EnchanterTile.BOOK_SLOT).is(Items.ENCHANTED_BOOK), "old save: the Book slot");
        h.assertTrue(t.items.getStackInSlot(EnchanterTile.BATTERY_SLOT).is(Items.STICK), "old save: the Battery slot");
        h.assertTrue(output(t).isEmpty(), "the new output slot is empty");
        t.items.setStackInSlot(EnchanterTile.OUTPUT_SLOT, new ItemStack(Items.IRON_SWORD));
        h.assertTrue(output(t).is(Items.IRON_SWORD), "and usable");
        h.assertTrue(!t.working(), "idle: nothing moved by itself");
        h.succeed();
    }

    // ------------------------------------------------------------------ #602: the Drake Enchanter

    /** A Drake Enchanter at {@code at} on the default numbers (#432: set on the block, never in the shared config). */
    static EnchanterTile drake(GameTestHelper h, BlockPos at, long energy) {
        EnchanterTile t = enchanter(h, at, EnchanterLogic.DRAKE, 0L);
        t.testTuning = EnchanterLogic.Tuning.DEFAULT;
        t.opStorage.modifyEnergyStored(energy - t.opStorage.getOPStored());
        return t;
    }

    /**
     * #602: a Drake Enchanter puts three enchantments on a bare iron sword, then refuses a fourth new one ("too_many",
     * nothing taken) while raising one already on it still works; the list shows the new ones grey with that reason. It
     * stops at the vanilla max (Sharpness VI refused).
     */
    static void drakeThreeAtMost(GameTestHelper h) {
        EnchanterTile t = drake(h, AT, 0L);
        h.assertValueEqual(t.tier(), EnchanterLogic.DRAKE, "a Drake Enchanter");
        FakePlayer p = player(h, 60);
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, new ItemStack(Items.IRON_SWORD));
        for (String id : List.of("minecraft:sharpness", "minecraft:unbreaking", "minecraft:knockback")) {
            ok(h, t.enchant(p, id, 1), id + " I");
            feed(h, t);
        }
        ItemStack sword = t.items.getStackInSlot(EnchanterTile.TARGET_SLOT).copy();
        h.assertValueEqual(EnchanterRules.current(sword).keySet().size(), 3, "three enchantments on it");
        long op = t.opStorage.getOPStored(), xp = EnchanterTile.points(p);
        h.assertValueEqual(t.enchant(p, "minecraft:fire_aspect", 1), EnchanterRules.TOO_MANY, "a fourth new one is refused");
        h.assertValueEqual(t.enchant(p, "minecraft:looting", 1), EnchanterRules.TOO_MANY, "any fourth new one");
        h.assertTrue(!t.working(), "no job");
        h.assertTrue(ItemStack.matches(t.items.getStackInSlot(EnchanterTile.TARGET_SLOT), sword), "the sword is unchanged");
        h.assertValueEqual(t.opStorage.getOPStored(), op, "no OP taken");
        h.assertValueEqual(EnchanterTile.points(p), xp, "no XP taken");
        var rows = EnchanterRules.entries(h.getLevel().registryAccess(), sword, t.tuning(), EnchanterLogic.DRAKE);
        for (var r : rows) {
            boolean on = EnchanterRules.current(sword).getLevel(r.enchantment()) > 0;
            h.assertTrue(on || r.why() != null, "a new enchantment is offered on a full item: " + EnchanterRules.id(r.enchantment()));
        }
        h.assertTrue(rows.stream().anyMatch(r -> EnchanterRules.TOO_MANY.equals(r.why())), "the list says why (too_many)");
        // raising one already on it still works, up to the vanilla max
        ok(h, t.enchant(p, "minecraft:sharpness", 3), "Sharpness I to III");
        feed(h, t);
        h.assertValueEqual(level(t.items.getStackInSlot(EnchanterTile.TARGET_SLOT), ench(h, "minecraft:sharpness")), 3, "Sharpness III");
        h.assertValueEqual(t.enchant(p, "minecraft:sharpness", 6), EnchanterRules.AT_CAP, "Drake stops at the vanilla max");
        // a Wyvern Enchanter has no such limit
        EnchanterTile wy = enchanter(h, new BlockPos(0, 1, 0), EnchanterLogic.WYVERN, 0L);
        wy.testTuning = EnchanterLogic.Tuning.DEFAULT;
        wy.items.setStackInSlot(EnchanterTile.TARGET_SLOT, sword.copy());
        ok(h, wy.enchant(p, "minecraft:fire_aspect", 1), "Wyvern adds a fourth");
        h.succeed();
    }

    /** #602: a book merge on a Drake Enchanter raises what is on the item and leaves out new ones past 3. */
    static void drakeMergeLimit(GameTestHelper h) {
        EnchanterTile t = drake(h, AT, 4_000_000L);
        FakePlayer p = player(h, 60);
        Holder<Enchantment> sharp = ench(h, "minecraft:sharpness"), unb = ench(h, "minecraft:unbreaking"), kb = ench(h, "minecraft:knockback"),
                fire = ench(h, "minecraft:fire_aspect");
        ItemStack sword = EnchanterRules.enchanted(EnchanterRules.enchanted(EnchanterRules.enchanted(new ItemStack(Items.IRON_SWORD), sharp, 2), unb, 1), kb, 1);
        ItemStack book = EnchanterRules.enchanted(EnchanterRules.enchanted(new ItemStack(Items.ENCHANTED_BOOK), sharp, 2), fire, 2);
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, sword);
        t.items.setStackInSlot(EnchanterTile.BOOK_SLOT, book);
        EnchanterRules.Merge plan = EnchanterRules.merge(sword, book, t.tuning(), EnchanterLogic.DRAKE);
        h.assertValueEqual(plan.steps().size(), 1, "only Sharpness is raised");
        h.assertValueEqual(plan.skipped(), 1, "Fire Aspect is left out");
        ok(h, t.merge(p), "the merge");
        feed(h, t);
        ItemStack out = t.items.getStackInSlot(EnchanterTile.TARGET_SLOT);
        h.assertValueEqual(level(out, sharp), 3, "two Sharpness II make III");
        h.assertValueEqual(level(out, fire), 0, "no fourth enchantment");
        h.assertValueEqual(EnchanterRules.current(out).keySet().size(), 3, "still three");
        h.succeed();
    }

    /**
     * #602: a Drake Enchanter learns no books: Learn book is refused and the book stays, a Disenchanter's feed is turned
     * down, Auto can't be switched on and pipes put nothing in; the library stays empty.
     */
    static void drakeNoBooks(GameTestHelper h) {
        EnchanterTile t = drake(h, AT, 4_000_000L);
        FakePlayer p = player(h, 60);
        h.assertTrue(!t.learnsBooks(), "Drake learns no books");
        ItemStack book = EnchanterRules.enchanted(new ItemStack(Items.ENCHANTED_BOOK), ench(h, "minecraft:sharpness"), 3);
        t.items.setStackInSlot(EnchanterTile.BOOK_SLOT, book.copy());
        h.assertValueEqual(t.learn(p), EnchanterTile.NO_LEARNING, "Learn book is refused");
        h.assertTrue(ItemStack.matches(t.items.getStackInSlot(EnchanterTile.BOOK_SLOT), book), "the book stays");
        h.assertTrue(!t.learnFromMachine(book.copy(), p.getUUID()), "a Disenchanter's feed is turned down");
        h.assertTrue(t.library().isEmpty(), "nothing learned");
        h.assertValueEqual(t.setAuto(p, true), EnchanterTile.NO_LEARNING, "no Auto");
        h.assertTrue(!t.auto.get(), "Auto stays off");
        h.assertTrue(t.setAuto(p, false) == null, "switching it off is fine");
        t.setSide(net.minecraft.core.Direction.UP.get3DDataValue(), dev.restjack.draconicascension.MachineSides.IN);
        t.auto.set(true); // forced on (as by an old setting): pipes still put nothing in
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            int moved = t.itemsFor(net.minecraft.core.Direction.UP).insert(net.neoforged.neoforge.transfer.item.ItemResource.of(new ItemStack(Items.IRON_SWORD)), 1, tx);
            h.assertValueEqual(moved, 0, "pipes put nothing in");
        }
        // a Wyvern Enchanter learns the same book
        EnchanterTile wy = enchanter(h, new BlockPos(0, 1, 0), EnchanterLogic.WYVERN, 0L);
        wy.testTuning = EnchanterLogic.Tuning.DEFAULT;
        wy.items.setStackInSlot(EnchanterTile.BOOK_SLOT, book.copy());
        ok(h, wy.learn(p), "Wyvern learns it");
        h.succeed();
    }

    /**
     * #602: a Drake Enchanter has a 4M store and takes 16k a tick. Empty, an enchant starts and waits for power; fed, it
     * finishes and takes exactly the price in OP (100%: the plain price) and XP.
     */
    static void drakeUsesPower(GameTestHelper h) {
        EnchanterTile t = drake(h, AT, 0L);
        h.assertValueEqual(t.opStorage.getMaxOPStored(), 4_000_000L, "the Drake store");
        h.assertValueEqual(t.opStorage.maxReceive(), 16_000L, "the Drake input");
        FakePlayer p = player(h, 60);
        Holder<Enchantment> sharp = ench(h, "minecraft:sharpness");
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, new ItemStack(Items.IRON_SWORD));
        EnchanterLogic.Cost cost = EnchanterRules.enchantCost(new ItemStack(Items.IRON_SWORD), sharp, 2, t.tuning(), EnchanterLibrary.EMPTY,
                EnchanterLogic.DRAKE);
        h.assertValueEqual(cost, EnchanterLogic.enchantCost(t.tuning(), 0, 2, 5, EnchanterRules.weight(sharp)), "the plain price (100%)");
        h.assertTrue(cost.op() > t.opStorage.getMaxOPStored(), "more than the store: paid over time");
        long xp = EnchanterTile.points(p);
        ok(h, t.enchant(p, "minecraft:sharpness", 2), "Sharpness II");
        h.assertTrue(t.working() && t.job().paid() == 0, "no power: it waits");
        h.assertValueEqual(EnchanterTile.points(p), xp - cost.xp(), "XP taken at the start");
        h.runAfterDelay(10, () -> {
            h.assertTrue(t.working(), "still waiting with no power");
            h.assertValueEqual(level(t.items.getStackInSlot(EnchanterTile.TARGET_SLOT), sharp), 0, "nothing put on yet");
            long added = feed(h, t);
            h.assertValueEqual(level(t.items.getStackInSlot(EnchanterTile.TARGET_SLOT), sharp), 2, "Sharpness II");
            h.assertValueEqual(t.opStorage.getOPStored(), added - cost.op(), "OP taken: the price");
            h.succeed();
        });
    }

    /** #602 (MIGRATIONS.md way 2): the old ids keep their tier, placed and as items; the new id is Drake. */
    static void oldIdsKeepTier(GameTestHelper h) {
        String[] ids = {"drake_enchanter", "wyvern_enchanter", "draconic_enchanter", "chaotic_enchanter"};
        int[] tiers = {EnchanterLogic.DRAKE, EnchanterLogic.WYVERN, EnchanterLogic.DRACONIC, EnchanterLogic.CHAOTIC};
        long[] store = EnchanterLogic.Tuning.DEFAULT.buffer();
        for (int i = 0; i < ids.length; i++) {
            var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("draconicascension", ids[i]));
            h.assertTrue(block instanceof EnchanterBlock b && b.tier == tiers[i], ids[i] + " block keeps its tier");
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("draconicascension", ids[i]));
            h.assertTrue(item instanceof net.minecraft.world.item.BlockItem bi && bi.getBlock() == block, ids[i] + " item places its block");
            BlockPos at = new BlockPos(i, 1, 0);
            h.setBlock(at, block.defaultBlockState());
            EnchanterTile t = h.getBlockEntity(at, EnchanterTile.class);
            h.assertValueEqual(t.tier(), tiers[i], ids[i] + " placed keeps its tier");
            h.assertValueEqual(EnchanterLogic.TIER_NAMES[t.tier()] + "_enchanter", ids[i], "the computer name matches the id");
            h.assertValueEqual(t.opStorage.getMaxOPStored(), store[tiers[i]], ids[i] + " keeps its store");
        }
        h.succeed();
    }

    /** #602: the [enchanter.drake] section and the new keys are in the server config with the approved defaults. */
    static void drakeConfig(GameTestHelper h) {
        var spec = dev.restjack.draconicascension.ConfigFiles.SERVER;
        Object[][] want = {{"drake", "levelsAboveMax", 0}, {"drake", "bufferOP", 4_000_000L}, {"drake", "inputPerTick", 16_000L},
                {"drake", "costPercent", 100}, {"drake", "maxEnchantments", 3}, {"drake", "learnBooks", false},
                {"wyvern", "levelsAboveMax", 0}, {"wyvern", "bufferOP", 16_000_000L}, {"wyvern", "costPercent", 100},
                {"wyvern", "maxEnchantments", 0}, {"wyvern", "learnBooks", true}, {"chaotic", "levelsAboveMax", 2}};
        for (Object[] w : want) {
            Object v = spec.getSpec().get(List.of("enchanter", (String) w[0], (String) w[1]));
            h.assertTrue(v instanceof net.neoforged.neoforge.common.ModConfigSpec.ValueSpec vs && w[2].equals(vs.getDefault()),
                    "enchanter." + w[0] + "." + w[1] + " default " + w[2] + ": " + (v instanceof net.neoforged.neoforge.common.ModConfigSpec.ValueSpec vs2 ? vs2.getDefault() : v));
        }
        h.succeed();
    }
}

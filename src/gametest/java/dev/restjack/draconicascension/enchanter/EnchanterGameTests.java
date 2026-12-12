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
 * ones with their reason) and DA's own description for every vanilla enchantment.
 */
public final class EnchanterGameTests {
    private EnchanterGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("enchanter_enchants_past_vanilla_max", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::enchantPastMax),
                new DAGameTests.Test("enchanter_refusals_change_nothing", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::refusals),
                new DAGameTests.Test("enchanter_merges_books", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::mergeBooks),
                new DAGameTests.Test("enchanter_list_rows", DAGameTests.AIR_5x4x5, 20, EnchanterGameTests::listRows));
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

    /** Chaotic: Sharpness V to VII on a sword; the OP and the XP points are the price, to the point. VIII is refused. */
    static void enchantPastMax(GameTestHelper h) {
        EnchanterTile t = enchanter(h, AT, EnchanterLogic.CHAOTIC, 200_000_000L);
        Holder<Enchantment> sharp = ench(h, "minecraft:sharpness");
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, EnchanterRules.enchanted(new ItemStack(Items.DIAMOND_SWORD), sharp, 5));
        FakePlayer p = player(h, 60);
        EnchanterLogic.Cost cost = EnchanterLogic.enchantCost(t.tuning(), 5, 7, 5, EnchanterRules.weight(sharp));
        long op = t.opStorage.getOPStored(), xp = EnchanterTile.points(p);
        h.assertTrue(cost.op() > 0 && cost.xp() > 0, "a price");

        ok(h, t.enchant(p, "minecraft:sharpness", 7), "Sharpness VII on Chaotic");
        ItemStack sword = t.items.getStackInSlot(EnchanterTile.TARGET_SLOT);
        h.assertValueEqual(level(sword, sharp), 7, "the sword's Sharpness");
        h.assertTrue(sword.is(Items.DIAMOND_SWORD), "still the sword");
        h.assertValueEqual(t.opStorage.getOPStored(), op - cost.op(), "OP taken");
        h.assertValueEqual(EnchanterTile.points(p), xp - cost.xp(), "XP points taken");
        h.assertValueEqual(t.done.get(), 1L, "one enchant counted");
        h.assertTrue(t.statusOk.get(), "the status is a success");
        h.assertValueEqual(t.accessOwner(), p.getUUID(), "the first user claims it");

        h.assertValueEqual(t.enchant(p, "minecraft:sharpness", 8), EnchanterRules.AT_CAP, "VIII is past the Chaotic cap");
        h.assertValueEqual(t.enchant(p, "minecraft:sharpness", 7), EnchanterRules.AT_CAP, "already at the cap");
        h.assertValueEqual(level(t.items.getStackInSlot(EnchanterTile.TARGET_SLOT), sharp), 7, "unchanged");

        // a plain book becomes an enchanted book
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, new ItemStack(Items.BOOK));
        ok(h, t.enchant(p, "minecraft:efficiency", 6), "Efficiency VI on a book");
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

        // no XP, then no power
        FakePlayer poor = player(h, 0);
        t.owner.placed(poor);
        t.items.setStackInSlot(EnchanterTile.TARGET_SLOT, new ItemStack(Items.DIAMOND_SWORD));
        h.assertValueEqual(t.enchant(poor, "minecraft:sharpness", 1), "no_xp", "a player with no XP");
        t.opStorage.modifyEnergyStored(-t.opStorage.getOPStored());
        poor.setExperienceLevels(30);
        h.assertValueEqual(t.enchant(poor, "minecraft:sharpness", 1), "no_power", "an empty Enchanter");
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
        ItemStack out = t.items.getStackInSlot(EnchanterTile.TARGET_SLOT);
        h.assertValueEqual(level(out, sharp), 6, "two Sharpness V make VI on Draconic");
        h.assertValueEqual(level(out, unb), 3, "Unbreaking III went across");
        h.assertValueEqual(level(out, smite), 0, "Smite clashes and is left out");
        h.assertTrue(t.items.getStackInSlot(EnchanterTile.BOOK_SLOT).isEmpty(), "the book is used up");
        h.assertValueEqual(t.opStorage.getOPStored(), op - cost.op(), "OP taken");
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
}

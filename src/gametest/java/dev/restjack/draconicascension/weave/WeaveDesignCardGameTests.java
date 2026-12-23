package dev.restjack.draconicascension.weave;

import com.google.gson.JsonObject;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * #318: the Weave Design Card and the Crystal Binder's saved designs. A sneak-click writes a card (one off a stack of
 * blanks) and a sneak-click in the air wipes it; a card written by one player pastes on another player's crystal (and
 * not on a crystal that player may not edit); a version 1 design on a card still pastes to the same world sides; the
 * saved designs: save, rename, paste, delete, full at 8, To card and From card, and the Binder's own design stays; the
 * copy recipe.
 */
public final class WeaveDesignCardGameTests {
    private WeaveDesignCardGameTests() {}

    private static final int BLUE = DyeColor.BLUE.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_design_card_write", DAGameTests.AIR_9x5x9, 20, WeaveDesignCardGameTests::write),
                new DAGameTests.Test("weave_design_card_share", DAGameTests.AIR_9x5x9, 20, WeaveDesignCardGameTests::share),
                new DAGameTests.Test("weave_design_card_old_design", DAGameTests.AIR_9x5x9, 20, WeaveDesignCardGameTests::oldDesign),
                new DAGameTests.Test("weave_design_saved_list", DAGameTests.AIR_9x5x9, 20, WeaveDesignCardGameTests::savedList),
                new DAGameTests.Test("weave_design_card_copy_recipe", DAGameTests.AIR_9x5x9, 20, WeaveDesignCardGameTests::copyRecipe));
    }

    private static ItemStack cards(int n) {
        return new ItemStack(Weave.DESIGN_CARD.get(), n);
    }

    private static ItemStack binder() {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("draconicevolution:crystal_binder")));
    }

    private static void act(WeaveTile t, ServerPlayer p, String a) {
        act(t, p, a, -1, null, null);
    }

    private static void act(WeaveTile t, ServerPlayer p, String a, int i, String n, String v) {
        JsonObject m = new JsonObject();
        m.addProperty("a", a);
        if (i >= 0) m.addProperty("i", i);
        if (n != null) m.addProperty("n", n);
        if (v != null) m.addProperty("v", v);
        t.action(p, m);
    }

    /** The player's written design cards (hands and inventory). */
    private static List<ItemStack> written(ServerPlayer p) {
        List<ItemStack> out = new ArrayList<>();
        var inv = p.getInventory();
        for (int k = 0; k < inv.getContainerSize(); k++) if (WeaveDesignCardItem.written(inv.getItem(k))) out.add(inv.getItem(k));
        return out;
    }

    /** Sneak + right-click {@code t}'s top with what {@code p} holds in the main hand. */
    private static void sneakClick(GameTestHelper h, ServerPlayer p, WeaveTile t) {
        p.setShiftKeyDown(true);
        BlockPos at = t.getBlockPos();
        UseOnContext ctx = new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        p.getMainHandItem().getItem().useOn(ctx);
        p.setShiftKeyDown(false);
    }

    /** A stack of 3 blank cards, sneak-click an I/O: one written card in the inventory, 2 blank in the hand; sneak in the air wipes it. */
    static void write(GameTestHelper h) {
        BlockPos aAt = new BlockPos(2, 1, 2);
        WeaveTile a = WeaveGameTests.place(h, true, 1, aAt);
        a.test().sideModeForTest(WeaveSides.ITEMS, Direction.SOUTH, WeaveSides.MODE_IN, BLUE, BLUE);
        ServerPlayer p = WeaveGameTests.player(h);
        p.setItemInHand(InteractionHand.MAIN_HAND, cards(3));
        sneakClick(h, p, a);
        h.assertTrue(p.getMainHandItem().getCount() == 2 && !WeaveDesignCardItem.written(p.getMainHandItem()), "two blank cards stay in the hand");
        List<ItemStack> w = written(p);
        h.assertTrue(w.size() == 1 && w.get(0).getCount() == 1, "one written card: " + w);
        CompoundTag d = WeaveDesignCardItem.design(w.get(0));
        h.assertTrue(d != null && d.getIntOr("v", 0) == WeaveDesign.VERSION && d.getIntOr("ns", 0) == 1 && d.contains("pf"), "the card's design: " + d);

        ItemStack card = w.get(0).copy();
        w.get(0).setCount(0);
        p.setItemInHand(InteractionHand.MAIN_HAND, card);
        p.setShiftKeyDown(true);
        Weave.DESIGN_CARD.get().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        p.setShiftKeyDown(false);
        h.assertTrue(WeaveDesignCardItem.isCard(p.getMainHandItem()) && !WeaveDesignCardItem.written(p.getMainHandItem()), "wiped");
        h.succeed();
    }

    /**
     * Player A owns I/O a (items In south, blue) and writes a card from it. Player B, on another team, can't copy A's
     * crystal, but pastes A's card on B's own crystal b; B can't paste it on A's crystal c.
     */
    static void share(GameTestHelper h) {
        BlockPos aAt = new BlockPos(1, 1, 1), bAt = new BlockPos(5, 1, 1), cAt = new BlockPos(1, 1, 5);
        WeaveTile a = WeaveGameTests.place(h, true, 1, aAt);
        WeaveTile b = WeaveGameTests.place(h, true, 1, bAt);
        WeaveTile c = WeaveGameTests.place(h, true, 1, cAt);
        ServerPlayer pa = WeaveGameTests.player(h), pb = WeaveGameTests.player(h);
        a.test().ownerForTest(pa.getUUID());
        c.test().ownerForTest(pa.getUUID());
        b.test().ownerForTest(pb.getUUID());
        a.test().sideModeForTest(WeaveSides.ITEMS, Direction.SOUTH, WeaveSides.MODE_IN, BLUE, BLUE);

        pb.setItemInHand(InteractionHand.MAIN_HAND, cards(1));
        sneakClick(h, pb, a);
        h.assertTrue(!WeaveDesignCardItem.written(pb.getMainHandItem()), "B may not copy A's crystal");

        pa.setItemInHand(InteractionHand.MAIN_HAND, cards(1));
        act(a, pa, "dcopy"); // Copy in Settings with a card in the hand writes the card
        h.assertTrue(WeaveDesignCardItem.written(pa.getMainHandItem()), "A's card written by Copy");
        h.assertTrue(pa.getInventory().getContainerSize() > 0 && Weave.binderOf(pa, false).isEmpty(), "no Binder needed");

        pb.setItemInHand(InteractionHand.MAIN_HAND, pa.getMainHandItem().copy()); // handed over
        act(b, pb, "dpaste");
        WeaveTestAccess.DirState in = b.test().dirState(WeaveSides.ITEMS, Direction.SOUTH, WeaveSides.IN);
        h.assertTrue(in.on() && in.colour() == BLUE, "pasted on B's crystal: " + in);
        act(c, pb, "dpaste");
        h.assertTrue(!c.test().dirState(WeaveSides.ITEMS, Direction.SOUTH, WeaveSides.IN).on(), "not on A's crystal");
        h.succeed();
    }

    /** A version 1 design (no player facing) on a card pastes to the same world sides, whichever way the player faces. */
    static void oldDesign(GameTestHelper h) {
        BlockPos aAt = new BlockPos(1, 1, 1), bAt = new BlockPos(5, 1, 5);
        WeaveTile a = WeaveGameTests.place(h, true, 1, aAt);
        WeaveTile b = WeaveGameTests.place(h, true, 1, bAt);
        a.test().sideModeForTest(WeaveSides.ITEMS, Direction.SOUTH, WeaveSides.MODE_IN, BLUE, BLUE);
        ServerPlayer p = WeaveGameTests.player(h);
        p.setYRot(180); // facing north
        CompoundTag d = a.designs.copyDesign(p);
        d.remove("pf");
        d.putInt("v", 1);
        ItemStack card = cards(1);
        card.set(Weave.DESIGN.get(), CustomData.of(d));
        p.setItemInHand(InteractionHand.MAIN_HAND, card);
        p.setYRot(-90); // facing east: a version 2 design would turn
        act(b, p, "dpaste");
        h.assertTrue(b.test().dirState(WeaveSides.ITEMS, Direction.SOUTH, WeaveSides.IN).on(), "the same world side");
        h.assertTrue(!b.test().dirState(WeaveSides.ITEMS, Direction.WEST, WeaveSides.IN).on(), "not turned");
        h.succeed();
    }

    /** The Binder's saved designs: save, rename, paste, delete, full at 8, To card and From card; the Binder's own design stays. */
    static void savedList(GameTestHelper h) {
        BlockPos aAt = new BlockPos(1, 1, 1), bAt = new BlockPos(5, 1, 1);
        WeaveTile a = WeaveGameTests.place(h, true, 1, aAt);
        WeaveTile b = WeaveGameTests.place(h, true, 1, bAt);
        a.test().sideModeForTest(WeaveSides.ITEMS, Direction.SOUTH, WeaveSides.MODE_IN, BLUE, BLUE);
        ServerPlayer p = WeaveGameTests.player(h);
        p.setItemInHand(InteractionHand.MAIN_HAND, binder());
        ItemStack bind = p.getMainHandItem();
        act(a, p, "dcopy"); // the Binder's own design, as before #318
        h.assertTrue(Weave.design(bind) != null, "the Binder's design");

        act(a, p, "lsave", -1, null, "Smelter");
        act(a, p, "lsave", -1, null, "");
        List<WeaveDesignCardItem.Nbt> l = Weave.designList(bind);
        h.assertTrue(l.size() == 2 && l.get(0).str("dn", "").equals("Smelter") && l.get(1).str("dn", "").equals("Design 1"), "two saved: " + names(l));
        h.assertTrue(l.get(0).num("ns", 0) == 1 && l.get(0).num("v", 0) == WeaveDesign.VERSION, "the design itself");

        act(a, p, "lren", 0, "Smelter", "Furnace row");
        act(a, p, "lren", 1, "Design 1", "furnace ROW"); // taken: refused
        l = Weave.designList(bind);
        h.assertTrue(names(l).equals(List.of("Furnace row", "Design 1")), "renamed: " + names(l));

        act(b, p, "lpaste", 0, "Furnace row", null);
        h.assertTrue(b.test().dirState(WeaveSides.ITEMS, Direction.SOUTH, WeaveSides.IN).on(), "pasted from the list");

        act(a, p, "ldel", 1, "Smelter", null); // a stale row: nothing
        h.assertTrue(Weave.designList(bind).size() == 2, "a stale delete does nothing");
        act(a, p, "ldel", 1, "Design 1", null);
        h.assertTrue(names(Weave.designList(bind)).equals(List.of("Furnace row")), "deleted");

        for (int k = 2; k <= WeaveDesignCard.LIST_MAX + 1; k++) act(a, p, "lsave", -1, null, "D" + k);
        l = Weave.designList(bind);
        h.assertTrue(l.size() == WeaveDesignCard.LIST_MAX && !names(l).contains("D" + (WeaveDesignCard.LIST_MAX + 1)), "full at 8: " + names(l));

        p.getInventory().add(cards(2));
        act(a, p, "lcard", 0, "Furnace row", null);
        List<ItemStack> w = written(p);
        h.assertTrue(w.size() == 1 && "Furnace row".equals(WeaveDesignCardItem.design(w.get(0)).getStringOr("dn", "")), "To card");
        act(a, p, "ldel", 0, "Furnace row", null);
        act(a, p, "lfrom");
        l = Weave.designList(bind);
        h.assertTrue(l.size() == WeaveDesignCard.LIST_MAX && names(l).get(l.size() - 1).equals("Furnace row"), "From card: " + names(l));
        h.assertTrue(Weave.design(bind) != null, "the Binder's own design is untouched");
        h.succeed();
    }

    private static List<String> names(List<WeaveDesignCardItem.Nbt> l) {
        return l.stream().map(e -> e.str("dn", "")).toList();
    }

    /** A written card and two blank cards make two copies, and the written card stays; two written cards make nothing. */
    static void copyRecipe(GameTestHelper h) {
        ItemStack src = cards(1);
        CompoundTag d = new CompoundTag();
        d.putInt("v", WeaveDesign.VERSION);
        d.putString("dn", "Smelter");
        src.set(Weave.DESIGN.get(), CustomData.of(d));
        List<ItemStack> grid = new ArrayList<>(List.of(src, cards(1), cards(1), ItemStack.EMPTY));
        CraftingInput in = CraftingInput.of(2, 2, grid);
        WeaveDesignCopyRecipe r = WeaveDesignCopyRecipe.INSTANCE;
        h.assertTrue(r.matches(in, h.getLevel()), "matches");
        ItemStack out = r.assemble(in);
        h.assertTrue(out.getCount() == 2 && "Smelter".equals(WeaveDesignCardItem.design(out).getStringOr("dn", "")), "two copies: " + out);
        h.assertTrue(r.getRemainingItems(in).stream().filter(WeaveDesignCardItem::written).count() == 1, "the written card stays");
        h.assertTrue(!r.matches(CraftingInput.of(2, 1, List.of(src, src.copy())), h.getLevel()), "two written cards: no recipe");
        h.assertTrue(!r.matches(CraftingInput.of(2, 1, List.of(src, binder())), h.getLevel()), "another item: no recipe");
        h.succeed();
    }
}

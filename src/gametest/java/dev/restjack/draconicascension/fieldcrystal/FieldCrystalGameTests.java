package dev.restjack.draconicascension.fieldcrystal;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardCrystals;
import dev.restjack.draconicascension.ward.WardIndex;
import dev.restjack.draconicascension.ward.WardLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.UUID;

/**
 * #110: Oxygen and Food moved from the Field Crystal to the Ward Crystal. An old Field Crystal (its old saved keys) hands
 * its stored food and its switches on, and nothing is lost: copied from {@code MigrationGameTests.removedSlot}.
 */
public final class FieldCrystalGameTests {
    private FieldCrystalGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("field_crystal_old_food_moves_to_ward", DAGameTests.AIR_32x4x32, 200, FieldCrystalGameTests::foodToWard),
                new DAGameTests.Test("field_crystal_old_food_drops_without_ward", DAGameTests.AIR_5x4x5, 100, FieldCrystalGameTests::foodDrops),
                new DAGameTests.Test("field_crystal_old_item_settings_load", DAGameTests.AIR_5x4x5, 40, FieldCrystalGameTests::oldItem),
                new DAGameTests.Test("ward_crystal_food_store", DAGameTests.AIR_5x4x5, 100, FieldCrystalGameTests::wardFood));
    }

    private static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-000000000110");

    /** An old Field Crystal's saved data: food points stored, Oxygen and Food on, owned by {@code owner}. */
    private static CompoundTag oldData(int foodPoints, UUID owner) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("fc_oxy", true);
        t.putBoolean("fc_food", true);
        t.putInt("fc_foodp", foodPoints);
        t.putFloat("fc_foodsat", 9.5F);
        if (owner != null) t.putString("fc_owner", owner.toString());
        return t;
    }

    /** A placed old block: the stored food goes into the same owner's Ward Crystal in this chunk, and its switches turn on. */
    static void foodToWard(GameTestHelper h) {
        // two blocks in one chunk, whatever chunk the test lands in
        BlockPos wardAbs = h.absolutePos(new BlockPos(8, 1, 8));
        BlockPos fieldAbs = (wardAbs.getX() & 15) == 15 ? wardAbs.west() : wardAbs.east();
        BlockPos ward = wardAbs.subtract(h.absolutePos(BlockPos.ZERO)), field = fieldAbs.subtract(h.absolutePos(BlockPos.ZERO));
        h.setBlock(ward, WardCrystals.BLOCK_LIST.get(2).get());
        CompoundTag wt = new CompoundTag();
        wt.putString("wc_owner", OWNER.toString());
        h.getBlockEntity(ward, WardCrystalTile.class).readExtraNBT(wt);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(java.util.Arrays.asList(WardIndex.at(h.getLevel(), wardAbs.getX() >> 4, wardAbs.getZ() >> 4))
                        .contains(h.getBlockEntity(ward, WardCrystalTile.class)), "the ward joins the index"))
                .thenExecute(() -> {
                    h.setBlock(field, FieldCrystals.BLOCK_LIST.get(2).get());
                    h.getBlockEntity(field, FieldCrystalTile.class).readExtraNBT(oldData(13, OWNER));
                })
                .thenWaitUntil(() -> h.assertTrue(h.getBlockEntity(ward, WardCrystalTile.class).foodPoints() == 13,
                        "the ward holds the 13 food points, got " + h.getBlockEntity(ward, WardCrystalTile.class).foodPoints()))
                .thenExecute(() -> {
                    WardCrystalTile w = h.getBlockEntity(ward, WardCrystalTile.class);
                    h.assertTrue(WardLogic.has(w.opts(), WardLogic.OXYGEN) && WardLogic.has(w.opts(), WardLogic.FOOD), "Oxygen and Food carried over");
                    h.assertTrue(h.getEntities(EntityType.ITEM).isEmpty(), "nothing dropped when the ward took it all");
                    CompoundTag saved = new CompoundTag();
                    h.getBlockEntity(field, FieldCrystalTile.class).writeExtraNBT(saved);
                    h.assertTrue(!saved.contains("fc_foodp") && !saved.contains("fc_oxy") && !saved.contains("fc_food"),
                            "the Field Crystal no longer keeps the old values");
                })
                .thenSucceed();
    }

    /** No Ward Crystal of the same owner here (this one has no owner): the food drops on the block as cooked beef and dried kelp worth the same points. */
    static void foodDrops(GameTestHelper h) {
        BlockPos field = new BlockPos(2, 1, 2);
        h.setBlock(field, FieldCrystals.BLOCK_LIST.get(0).get());
        h.getBlockEntity(field, FieldCrystalTile.class).readExtraNBT(oldData(21, null));
        h.succeedWhen(() -> {
            int points = 0;
            for (var e : h.getEntities(EntityType.ITEM)) {
                ItemStack s = e.getItem();
                if (s.is(Items.COOKED_BEEF)) points += 8 * s.getCount();
                else if (s.is(Items.DRIED_KELP)) points += s.getCount();
            }
            h.assertTrue(points == 21, "21 food points dropped as food, got " + points);
        });
    }

    /** An item from before #110 with "oxy" / "food" in its settings still places and keeps its other settings. */
    static void oldItem(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 1, 2);
        h.setBlock(at, FieldCrystals.BLOCK_LIST.get(1).get());
        FieldCrystalTile t = h.getBlockEntity(at, FieldCrystalTile.class);
        CompoundTag old = new CompoundTag();
        old.putIntArray("rad", new int[]{3, 2, 1});
        old.putBoolean("area", true);
        old.putBoolean("oxy", true);
        old.putBoolean("food", true);
        t.readItemSettings(old);
        CompoundTag now = t.itemSettings();
        h.assertTrue(now.getBooleanOr("area", false), "other settings kept");
        h.assertTrue(!now.contains("oxy") && !now.contains("food"), "Oxygen / Food are not Field Crystal settings any more");
        h.succeed();
    }

    /** The Ward Crystal takes food (as hoppers and pipes do), refuses non-food, and drops its store as food when broken. */
    static void wardFood(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 1, 2);
        h.setBlock(at, WardCrystals.BLOCK_LIST.get(0).get());
        WardCrystalTile w = h.getBlockEntity(at, WardCrystalTile.class);
        ItemStack bread = new ItemStack(Items.BREAD, 3);
        ItemStack rest = w.insertFood(bread);
        h.assertTrue(rest.isEmpty(), "all bread taken");
        h.assertTrue(w.foodPoints() == 15, "3 bread = 15 points, got " + w.foodPoints());
        h.assertTrue(w.insertFood(new ItemStack(Items.STONE, 4)).getCount() == 4, "not food: refused");
        h.assertTrue(w.insertFood(new ItemStack(Items.MUSHROOM_STEW)).getCount() == 1, "food that leaves a bowl: refused");
        h.destroyBlock(at);
        h.succeedWhen(() -> {
            int points = 0;
            for (var e : h.getEntities(EntityType.ITEM)) {
                ItemStack s = e.getItem();
                if (s.is(Items.COOKED_BEEF)) points += 8 * s.getCount();
                else if (s.is(Items.DRIED_KELP)) points += s.getCount();
            }
            h.assertTrue(points == 15, "the 15 stored points dropped as food, got " + points);
        });
    }
}

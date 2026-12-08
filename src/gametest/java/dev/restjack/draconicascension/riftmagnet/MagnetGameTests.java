package dev.restjack.draconicascension.riftmagnet;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.gadget.GadgetConfig;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.rift.api.RiftApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.Arrays;
import java.util.List;

import static dev.restjack.draconicascension.riftmagnet.MagnetLogic.*;

/**
 * Rift Magnet Drake tier (#121): the code moved to the DA tier scale (0 Drake .. 3 Chaotic), so these check that the old
 * Wyvern / Draconic / Chaotic ids still are their tier, placed from an old save or from an item with saved data, keep
 * their settings, that the Drake magnet's settings, XP and energy carry up to Wyvern, and that a magnet draws from a
 * Rift channel as its own tier (the #145 bug: a Wyvern magnet drew as Drake).
 */
public final class MagnetGameTests {
    private MagnetGameTests() {}

    private static final BlockPos AT = new BlockPos(2, 1, 2);

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("magnet_old_ids_keep_tier", DAGameTests.AIR_5x4x5, 40, MagnetGameTests::oldIdsKeepTier),
                new DAGameTests.Test("magnet_old_saves_keep_settings", DAGameTests.AIR_5x4x5, 40, MagnetGameTests::oldSavesKeepSettings),
                new DAGameTests.Test("magnet_drake_upgrade_keeps", DAGameTests.AIR_5x4x5, 40, MagnetGameTests::drakeUpgradeKeeps),
                new DAGameTests.Test("magnet_draws_as_own_tier", DAGameTests.AIR_5x4x5, 40, MagnetGameTests::drawsAsOwnTier));
    }

    private static Block byId(GameTestHelper h, String path) {
        Identifier id = Identifier.fromNamespaceAndPath("draconicascension", path);
        h.assertTrue(BuiltInRegistries.BLOCK.containsKey(id), "block not registered: " + path);
        return BuiltInRegistries.BLOCK.getValue(id);
    }

    private static MagnetTile fresh(GameTestHelper h, Block block) {
        h.setBlock(AT, Blocks.AIR);
        h.setBlock(AT, block);
        return h.getBlockEntity(AT, MagnetTile.class);
    }

    /** Settings as an old magnet saved them ("mg" in the world, the same tag in the item's rift_magnet_data). A box that fits Drake's reach. */
    private static CompoundTag oldSettings() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("rad", new int[]{3, 1, 2});
        t.putIntArray("off", new int[]{1, 0, -1});
        t.putBoolean("on", true);
        t.putBoolean("items", false);
        t.putBoolean("xpon", true);
        t.putBoolean("area", true);
        t.putInt("red", RS_HIGH);
        t.putInt("fmode", FILTER_DENY);
        ListTag f = new ListTag();
        f.add(StringTag.valueOf("minecraft:cobblestone"));
        f.add(StringTag.valueOf("#minecraft:logs")); // an entry saved before #120
        t.put("filter", f);
        t.putInt("push", 0b100001); // down and east
        return t;
    }

    private static void assertSettings(GameTestHelper h, String what, MagnetTile t) {
        h.assertTrue(Arrays.equals(t.radius(), new int[]{3, 1, 2}) && Arrays.equals(t.offset(), new int[]{1, 0, -1}),
                what + ": box kept, got " + Arrays.toString(t.radius()) + " " + Arrays.toString(t.offset()));
        h.assertTrue(t.enabled() && !t.pullItems() && t.pullXp() && t.showArea(), what + ": switches kept");
        h.assertTrue(t.redstone() == RS_HIGH, what + ": redstone kept, got " + t.redstone());
        h.assertTrue(t.filterMode() == FILTER_DENY && t.filter().equals(List.of("minecraft:cobblestone", "#minecraft:logs")),
                what + ": filter kept, got " + t.filter());
        h.assertTrue(t.settings().getIntOr("push", -1) == 0b100001, what + ": push sides kept");
    }

    /** Every magnet id is its tier by name: the old ids did not move when Drake came in below Wyvern. */
    static void oldIdsKeepTier(GameTestHelper h) {
        h.assertTrue(Gadgets.MAGNETS.size() == 4, "four magnet tiers");
        for (int tier = DRAKE; tier <= CHAOTIC; tier++) {
            String path = TIER_NAMES.get(tier) + "_rift_magnet";
            Block block = byId(h, path);
            h.assertTrue(block == Gadgets.MAGNETS.get(tier).get(), path + " is MAGNETS.get(" + tier + ")");
            MagnetTile t = fresh(h, block);
            h.assertTrue(t.tier() == tier, path + ": tier " + tier + ", got " + t.tier());
            h.assertTrue(t.range() == MagnetTile.maxRange(tier), path + ": a new magnet's box is its own tier's reach");
            h.assertTrue(t.energy.getMaxOPStored() == GadgetConfig.get(GadgetConfig.MAGNET_BUFFER[tier]), path + ": buffer of its own tier");
        }
        // the old tiers' numbers did not move (same defaults as before #121)
        h.assertTrue(GadgetConfig.MAGNET_RANGE[WYVERN].getDefault() == 8 && GadgetConfig.MAGNET_RANGE[DRACONIC].getDefault() == 16
                && GadgetConfig.MAGNET_RANGE[CHAOTIC].getDefault() == 32, "old reaches 8 / 16 / 32");
        h.assertTrue(GadgetConfig.MAGNET_XP_TANK[WYVERN].getDefault() == 50_000 && GadgetConfig.MAGNET_XP_TANK[CHAOTIC].getDefault() == 1_500_000, "old XP tanks");
        h.assertTrue(GadgetConfig.MAGNET_RANGE[DRAKE].getDefault() == 4, "Drake reach 4");
        h.assertTrue(GadgetConfig.MAGNET_XP_TANK[DRAKE].getDefault() == 10_000, "Drake XP tank 10,000");
        h.succeed();
    }

    /** An old placed magnet (world save) and an old magnet item with saved data: tier and settings as before. */
    static void oldSavesKeepSettings(GameTestHelper h) {
        for (int tier = WYVERN; tier <= CHAOTIC; tier++) {
            String path = TIER_NAMES.get(tier) + "_rift_magnet";
            Block block = byId(h, path);

            MagnetTile placed = fresh(h, block);
            CompoundTag save = new CompoundTag();
            save.put("mg", oldSettings());
            save.putInt("mg_xp", 12_345);
            placed.readExtraNBT(save);
            h.assertTrue(placed.tier() == tier, path + " (placed): tier kept");
            assertSettings(h, path + " (placed)", placed);
            h.assertTrue(placed.xp() == 12_345, path + " (placed): XP kept");

            MagnetTile fromItem = fresh(h, block);
            ItemStack item = new ItemStack(block.asItem());
            CompoundTag data = oldSettings();
            data.putInt("xp", 23_456);
            data.putLong("e", 500_000L);
            item.set(Gadgets.MAGNET_DATA.get(), CustomData.of(data));
            fromItem.applyComponentsFromItemStack(item);
            h.assertTrue(fromItem.tier() == tier, path + " (item): tier kept");
            assertSettings(h, path + " (item)", fromItem);
            h.assertTrue(fromItem.xp() == 23_456, path + " (item): XP kept, got " + fromItem.xp());
            h.assertTrue(fromItem.energy.getOPStored() == 500_000L, path + " (item): energy kept");
        }
        h.succeed();
    }

    /** The Wyvern Fusion takes the Drake magnet as its catalyst: its settings, XP and energy land on the Wyvern magnet. */
    static void drakeUpgradeKeeps(GameTestHelper h) {
        Block drakeBlock = Gadgets.MAGNETS.get(DRAKE).get(), wyvernBlock = Gadgets.MAGNETS.get(WYVERN).get();
        MagnetTile drake = fresh(h, drakeBlock);
        ItemStack drakeItem = new ItemStack(drakeBlock.asItem());
        CompoundTag d = oldSettings();
        d.putInt("xp", 9_000);
        d.putLong("e", 200_000L);
        drakeItem.set(Gadgets.MAGNET_DATA.get(), CustomData.of(d));
        drake.applyComponentsFromItemStack(drakeItem);
        h.assertTrue(drake.xp() == 9_000, "Drake tank holds 9,000 XP");
        var data = drake.collectComponents().get(Gadgets.MAGNET_DATA.get());
        h.assertTrue(data != null, "a changed Drake magnet carries its data on the item");

        ItemStack result = new ItemStack(wyvernBlock.asItem());
        result.set(Gadgets.MAGNET_DATA.get(), data); // what GadgetItem.transferIngredientData does
        MagnetTile wyvern = fresh(h, wyvernBlock);
        wyvern.applyComponentsFromItemStack(result);
        h.assertTrue(wyvern.tier() == WYVERN, "the result is a Wyvern magnet");
        assertSettings(h, "Drake to Wyvern", wyvern);
        h.assertTrue(wyvern.xp() == 9_000, "XP carried up, got " + wyvern.xp());
        h.assertTrue(wyvern.energy.getOPStored() == 200_000L, "energy carried up, got " + wyvern.energy.getOPStored());
        h.succeed();
    }

    /** #145: a magnet asks the Rift for power as a crystal of its own tier (a Wyvern magnet as Wyvern, not Drake). */
    static void drawsAsOwnTier(GameTestHelper h) {
        for (int tier = DRAKE; tier <= CHAOTIC; tier++) {
            MagnetTile t = fresh(h, Gadgets.MAGNETS.get(tier).get());
            RiftApi.Access a = t.riftAccess();
            h.assertTrue(a.tier() == tier, TIER_NAMES.get(tier) + " magnet draws as Rift tier " + tier + ", got " + a.tier());
            h.assertTrue(RiftLogic.TIER_NAMES[a.tier()].equals(TIER_NAMES.get(tier)), TIER_NAMES.get(tier) + " magnet draws as a "
                    + RiftLogic.TIER_NAMES[a.tier()] + " crystal");
            h.assertTrue(a.purpose() == RiftApi.Purpose.MAGNET && !a.upgrade(), "a magnet draw, no Dimensional Upgrade");
        }
        h.succeed();
    }
}

package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.CHEST;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.chest;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.drillWith;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.floorCount;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.mineOne;

/**
 * #375 part 4: the Laser Filter module routes each drop. Void: a cobblestone box (or its tag, or everything else) and
 * the cobblestone is gone; Keep: the cobblestone skips the linked chest and lands at the feet; Chest: everything else
 * kept, the cobblestone still goes to the chest. Off (the wheel) or without the module, the boxes do nothing. The
 * screen's edits (set, action, tag, preset, clear, boxes past the tier), the drill's Filter switch, and fusion keeping
 * the boxes.
 */
public final class LaserFilterGameTests {
    private LaserFilterGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_filter_void", DAGameTests.AIR_9x5x9, 40, LaserFilterGameTests::voids),
                new DAGameTests.Test("laser_filter_keep", DAGameTests.AIR_9x5x9, 40, LaserFilterGameTests::keep),
                new DAGameTests.Test("laser_filter_chest", DAGameTests.AIR_9x5x9, 40, LaserFilterGameTests::chestRule),
                new DAGameTests.Test("laser_filter_off", DAGameTests.AIR_9x5x9, 40, LaserFilterGameTests::off),
                new DAGameTests.Test("laser_filter_smelt", DAGameTests.AIR_9x5x9, 40, LaserFilterGameTests::beforeSmelt),
                new DAGameTests.Test("laser_filter_edits", DAGameTests.AIR_5x4x5, 40, LaserFilterGameTests::edits));
    }

    static final String FILTER = "drake_laser_filter", LINK = "drake_laser_rift_link";

    private static void set(GameTestHelper h, ItemStack drill, int slot, String item, int action) {
        h.assertTrue(LaserFilters.edit(drill, LaserFilters.E_SET, slot, 0, item), "set box " + slot);
        LaserFilters.edit(drill, LaserFilters.E_ACTION, slot, action, "");
        h.assertValueEqual(LaserFilters.filter(drill).rule(slot).action(), action, "box " + slot + " action");
    }

    /** Void: a cobblestone box voids it; then its tag does; then everything else does. */
    static void voids(GameTestHelper h) {
        ItemStack stack = drillWith(0, FILTER);
        FakePlayer p = player(h, stack);
        set(h, stack, 0, "minecraft:cobblestone", LaserFilter.VOID);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(floorCount(h, p, Items.COBBLESTONE), 0, "item box: voided");
        // the box as its tag (c:cobblestones is the first, c: tags come first)
        h.assertTrue(LaserFilters.edit(stack, LaserFilters.E_TAG, 0, 1, ""), "next tag");
        h.assertTrue(LaserFilters.filter(stack).rule(0).isTag(), "the box names a tag now");
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(floorCount(h, p, Items.COBBLESTONE), 0, "tag box: voided");
        // everything else
        LaserFilters.edit(stack, LaserFilters.E_CLEAR_ALL, 0, 0, "");
        LaserFilters.edit(stack, LaserFilters.E_OTHER, 0, LaserFilter.VOID, "");
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(floorCount(h, p, Items.COBBLESTONE), 0, "everything else: voided");
        set(h, stack, 3, "minecraft:cobblestone", LaserFilter.KEEP);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(floorCount(h, p, Items.COBBLESTONE), 1, "a Keep box wins over everything else");
        h.succeed();
    }

    /** Keep: with a linked chest, a Keep box sends the cobblestone to the feet, not the chest. */
    static void keep(GameTestHelper h) {
        ItemStack stack = drillWith(0, FILTER, LINK);
        FakePlayer p = player(h, stack);
        ChestBlockEntity chest = chest(h);
        h.assertTrue(LaserDrillLink.use(p, stack, h.absolutePos(CHEST), Direction.UP), "linked");
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(chest.countItem(Items.COBBLESTONE), 1, "no boxes: the usual way, into the chest");
        set(h, stack, 0, "minecraft:cobblestone", LaserFilter.KEEP);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(chest.countItem(Items.COBBLESTONE), 1, "Keep: not into the chest");
        h.assertValueEqual(floorCount(h, p, Items.COBBLESTONE), 1, "Keep: at the feet");
        h.succeed();
    }

    /** Chest: everything else kept, a Chest box still sends cobblestone to the chest; diamond ore's diamond stays out. */
    static void chestRule(GameTestHelper h) {
        ItemStack stack = drillWith(0, FILTER, LINK);
        FakePlayer p = player(h, stack);
        ChestBlockEntity chest = chest(h);
        LaserDrillLink.use(p, stack, h.absolutePos(CHEST), Direction.UP);
        LaserFilters.edit(stack, LaserFilters.E_OTHER, 0, LaserFilter.KEEP, "");
        set(h, stack, 0, "minecraft:cobblestone", LaserFilter.CHEST);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(chest.countItem(Items.COBBLESTONE), 1, "Chest box: into the chest");
        mineOne(h, p, stack, Blocks.DIAMOND_ORE);
        h.assertValueEqual(chest.countItem(Items.DIAMOND), 0, "everything else Keep: the diamond skips the chest");
        h.assertValueEqual(floorCount(h, p, Items.DIAMOND), 1, "at the feet");
        h.succeed();
    }

    /** The wheel's Filter off, or the module out: the boxes do nothing; the boxes stay on the drill. */
    static void off(GameTestHelper h) {
        ItemStack stack = drillWith(0, FILTER);
        FakePlayer p = player(h, stack);
        set(h, stack, 0, "minecraft:cobblestone", LaserFilter.VOID);
        h.assertTrue(LaserDrillNet.set(stack, 0, LaserDrillMath.K_FILTER, 0), "Filter off on the wheel");
        h.assertTrue(!LaserFilters.filter(stack).on(), "kept off");
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(floorCount(h, p, Items.COBBLESTONE), 1, "off: not voided");
        h.assertTrue(LaserDrillNet.set(stack, 0, LaserDrillMath.K_FILTER, 1), "Filter on");

        ItemStack plain = drillWith(0);
        LaserFilters.setFilter(plain, LaserFilters.filter(stack));
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, plain);
        mineOne(h, p, plain, Blocks.STONE);
        h.assertValueEqual(floorCount(h, p, Items.COBBLESTONE), 2, "no module: the boxes do nothing");
        h.assertTrue(!LaserDrillNet.set(plain, 0, LaserDrillMath.K_FILTER, 0), "no module: no Filter switch");
        h.assertValueEqual(LaserFilters.filter(plain).count(9), 1, "the boxes stay on the drill");
        h.succeed();
    }

    /** The filter sees the drops as mined: a cobblestone box voids it even with Smelt (which would make stone). */
    static void beforeSmelt(GameTestHelper h) {
        ItemStack stack = drillWith(2, FILTER, "draconic_laser_smelt");
        FakePlayer p = player(h, stack);
        set(h, stack, 0, "minecraft:cobblestone", LaserFilter.VOID);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(floorCount(h, p, Items.STONE), 0, "voided before Smelt");
        h.assertValueEqual(floorCount(h, p, Items.COBBLESTONE), 0, "no cobblestone either");
        set(h, stack, 1, "minecraft:raw_iron", LaserFilter.KEEP);
        mineOne(h, p, stack, Blocks.IRON_ORE);
        h.assertValueEqual(floorCount(h, p, Items.IRON_INGOT), 1, "a Keep drop is still smelted");
        h.succeed();
    }

    /** The screen's edits as the server keeps them; boxes per tier; fusion keeps the filter. */
    static void edits(GameTestHelper h) {
        ItemStack drake = drillWith(0, FILTER);
        h.assertTrue(!LaserFilters.edit(drake, LaserFilters.E_SET, 9, 0, "minecraft:dirt"), "box 10 isn't on a Drake drill");
        h.assertTrue(!LaserFilters.edit(drake, LaserFilters.E_SET, 0, 0, "minecraft:no_such_item"), "unknown item");
        h.assertTrue(!LaserFilters.edit(drake, LaserFilters.E_SET, 0, 0, "minecraft:air"), "air");
        h.assertTrue(!LaserFilters.edit(drake, LaserFilters.E_CLEAR, 0, 0, ""), "empty box: nothing to clear");
        h.assertTrue(!LaserFilters.edit(drake, LaserFilters.E_ACTION, 0, LaserFilter.KEEP, ""), "empty box: no action");
        h.assertTrue(LaserFilters.edit(drake, LaserFilters.E_SET, 0, 0, "minecraft:dirt"), "dirt in box 1");
        h.assertValueEqual(LaserFilters.filter(drake).rule(0).action(), LaserFilter.VOID, "a new box voids");
        h.assertTrue(!LaserFilters.edit(drake, LaserFilters.E_ACTION, 0, 5, ""), "bad action");
        h.assertTrue(LaserFilters.edit(drake, LaserFilters.E_PRESET, 0, 0, ""), "preset");
        h.assertValueEqual(LaserFilters.filter(drake).count(9), 6, "dirt was there: five more");
        h.assertTrue(!LaserFilters.edit(drake, LaserFilters.E_PRESET, 0, 0, ""), "preset twice: nothing new");
        h.assertTrue(LaserFilters.edit(drake, LaserFilters.E_CLEAR, 0, 0, ""), "clear box 1");
        h.assertTrue(LaserFilters.filter(drake).rule(0) == null, "box 1 empty");
        h.assertTrue(LaserFilters.edit(drake, LaserFilters.E_CLEAR_ALL, 0, 0, ""), "clear all");
        h.assertValueEqual(LaserFilters.filter(drake).rules().size(), 0, "all empty");
        h.assertTrue(!LaserFilters.edit(new ItemStack(Items.STONE), LaserFilters.E_PRESET, 0, 0, ""), "not a drill");

        ItemStack chaotic = drillWith(3, FILTER);
        h.assertTrue(LaserFilters.edit(chaotic, LaserFilters.E_SET, 26, 0, "minecraft:dirt"), "box 27 on a Chaotic drill");
        // Item / Tag: cobblestone steps to its first tag (c: tags first) and back
        LaserFilters.edit(chaotic, LaserFilters.E_SET, 0, 0, "minecraft:cobblestone");
        h.assertTrue(LaserFilters.edit(chaotic, LaserFilters.E_TAG, 0, 1, ""), "to a tag");
        h.assertValueEqual(LaserFilters.filter(chaotic).rule(0).tag(), LaserFilters.tags(Items.COBBLESTONE).get(0), "its first tag");
        h.assertTrue(LaserFilters.filter(chaotic).rule(0).tag().startsWith("c:"), "a c: tag first");
        h.assertTrue(LaserFilters.edit(chaotic, LaserFilters.E_TAG, 0, -1, ""), "back");
        h.assertTrue(!LaserFilters.filter(chaotic).rule(0).isTag(), "the item again");

        // the filter goes into a stack's saved data and back
        ItemStack copy = chaotic.copy();
        h.assertValueEqual(LaserFilters.filter(copy), LaserFilters.filter(chaotic), "copied with the drill");
        h.assertValueEqual(LaserFilters.decide(LaserFilters.filter(chaotic), 3, new ItemStack(Items.DIRT)), LaserFilter.VOID, "box 27 counts on Chaotic");
        h.assertValueEqual(LaserFilters.decide(LaserFilters.filter(chaotic), 0, new ItemStack(Items.DIRT)), LaserFilter.CHEST, "not on Drake");
        h.succeed();
    }
}
